package com.jme3.shader;

import com.jme3.memory.MemoryAllocator;
import com.jme3.descriptors.BindingLogic;
import com.jme3.descriptors.DescriptorPlaceholders;
import com.jme3.descriptors.DescriptorType;
import com.jme3.scene.properties.Property;

/**
 * A {@link Global} read through descriptors: it occupies a binding in a descriptor set, and
 * resources are assigned to its descriptors per key.
 *
 * <p>The set is always chosen by the global. The binding can be chosen too, but is normally left
 * {@link #AUTO_BINDING automatic}: when the shader is compiled, each automatic global used is
 * given the lowest binding in its set that no other global used by the shader occupies, in the
 * order the globals are first used. Bindings chosen by hand are reserved first, and two used
 * globals choosing the same binding in the same set fail compilation.</p>
 *
 * <p>A descriptor global can replace another within a shader by being created from it, taking over
 * the original's {@link DescriptorId key}, so that code using the original, such as a library's,
 * reads the replacement instead. The replacement may be in another set than the original.</p>
 *
 * @param <T> type of the value
 */
public abstract class DescriptorGlobal <T> extends BlockGlobal<DescriptorId, T> {

    /**
     * Binding requested to have one assigned by the shader.
     */
    public static final int AUTO_BINDING = -1;

    private DescriptorType type;
    private final int descriptorCount;
    private final int set;
    private final int requestedBinding;

    /**
     * Creates a new descriptor global.
     *
     * @param type descriptor type
     * @param descriptorCount number of descriptors in the binding, at least 1
     * @param set descriptor set the global is bound in, at least 0
     * @param binding binding within the set, or {@link #AUTO_BINDING} to have one assigned
     * @param value value declared by this global
     * @throws IllegalArgumentException if {@code set} or {@code binding} is invalid, or
     *                                  {@code descriptorCount} is less than 1
     */
    protected DescriptorGlobal(DescriptorType type, int descriptorCount, int set, int binding, T value) {
        this(new DescriptorId(), type, descriptorCount, set, binding, value);
    }

    /**
     * Creates a descriptor global replacing {@code original} in any shader that declares both. If
     * it is in the original's set, it requests the same binding as the original; otherwise its
     * binding is automatic.
     *
     * @param type descriptor type
     * @param descriptorCount number of descriptors in the binding, at least 1
     * @param original descriptor global to replace
     * @param set descriptor set the global is bound in, at least 0
     * @param value value declared by this global, of the original's value type
     * @throws IllegalArgumentException if {@code set} is invalid, {@code descriptorCount} is less
     *                                  than 1, or {@code value} is not of the original's value type
     */
    protected DescriptorGlobal(DescriptorType type, int descriptorCount, DescriptorGlobal<?> original, int set, T value) {
        this(original.getKey(), type, descriptorCount, set,
                set == original.getSet() ? original.getRequestedBinding() : AUTO_BINDING, value);
        // code using the original reads this global's value as the original's type
        if (!original.getValue().getClass().isInstance(value)) {
            throw new IllegalArgumentException("Value of type " + value.getClass().getName()
                    + " cannot override a value of type " + original.getValue().getClass().getName() + ".");
        }
    }

    private DescriptorGlobal(DescriptorId key, DescriptorType type, int descriptorCount, int set, int binding, T value) {
        super(key, value);
        if (set < 0) {
            throw new IllegalArgumentException("Descriptor set must be at least 0: " + set);
        }
        if (binding < AUTO_BINDING) {
            throw new IllegalArgumentException("Binding must be at least 0, or AUTO_BINDING: " + binding);
        }
        if (descriptorCount < 1) {
            throw new IllegalArgumentException("Descriptor count must be at least 1: " + descriptorCount);
        }
        this.type = type;
        this.descriptorCount = descriptorCount;
        this.set = set;
        this.requestedBinding = binding;
    }

    /**
     * Kotlin and Groovy operator; same as {@link #set}.
     *
     * @param descriptor operand
     * @param resource operand
     */
    public void set(int descriptor, Object resource) {
        set(descriptor, 0, resource);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #getShader}.
     *
     * @param descriptor operand
     * @param key operand
     * @param resource operand
     */
    public void set(int descriptor, Object key, Object resource) {
        getShader().setDescriptorResource(this, descriptor, key, resource);
    }

    /**
     * Assigns {@code resource} to this global for {@code key}, like {@link #set(Object, Object)},
     * if the shader it is registered with uses it. Does nothing if no compiled stage uses it, if
     * another global overrides it, or if it is not registered with a shader, e.g. because it
     * belongs to a library no compiled shader includes.
     *
     * @param key key the resource belongs to, e.g. a descriptor key
     * @param resource resource
     * @return true if the resource was assigned
     */
    public boolean setIfUsed(Object key, Object resource) {
        if (!isRegistered() || getBinding() < 0) {
            return false;
        }
        set(key, resource);
        return true;
    }

    /**
     * Tests whether this global is registered with a shader that uses it.
     *
     * @return true if used
     */
    public boolean isUsed() {
        return isRegistered() && getBinding() >= 0;
    }

    /**
     * Kotlin and Groovy operator; same as {@link #set}.
     *
     * @param key operand
     * @param resource operand
     */
    public void set(Object key, Object resource) {
        set(0, key, resource);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #set}.
     *
     * @param resource operand
     */
    public void set(Object resource) {
        set(0, 0, resource);
    }

    /**
     * Same as {@link #set}.
     *
     * @param descriptor operand
     * @param node operand
     * @param property operand
     */
    public void setFrom(int descriptor, int node, Property<?> property) {
        set(descriptor, node, property.get(node));
    }

    /**
     * Same as {@link #set}.
     *
     * @param node operand
     * @param property operand
     */
    public void setFrom(int node, Property<?> property) {
        set(0, node, property.get(node));
    }

    /**
     * Makes this a dynamic uniform or storage buffer descriptor, if it is a uniform or storage
     * buffer, so that its set can be shifted along a buffer instead of being written again. Must be
     * called before the shader is compiled.
     * <p>
     * The descriptor of a dynamic buffer is written with the buffer and the size of the region
     * assigned to it, but not with the region's offset in the buffer, which is instead given as a
     * dynamic offset whenever the set is {@link Shader#bindDescriptors bound}. Assigning a region of
     * the same size in the same buffer to a key whose set holds another region therefore writes
     * nothing, and keeps the set even while a frame in flight reads it: the set is bound at the new
     * region's offset from then on. To have draws reading different regions of one buffer, e.g.
     * a block per node, share a single set, key the set by the buffer rather than by the region,
     * and assign each draw's region before {@link Shader#bindDescriptors binding} for it. The
     * offset of each region within its buffer must be a multiple of the device's
     * {@link MemoryAllocator#getMinUniformOffsetAlignment() uniform} or
     * {@link MemoryAllocator#getMinStorageOffsetAlignment() storage} buffer
     * offset alignment.
     * <p>
     * Has no effect on other types, or on a global already dynamic. Devices only guarantee 8
     * dynamic uniform buffers and 4 dynamic storage buffers among the sets of a pipeline layout.
     *
     * @throws IllegalStateException if the shader this global is registered with is compiled
     */
    public void makeDynamic() {
        if (isRegistered() && getShader().isCompiled()) {
            throw new IllegalStateException("Descriptor global at " + getKey()
                    + " cannot be made dynamic once its shader is compiled.");
        }
        if (type == DescriptorType.UniformBuffer) {
            type = DescriptorType.UniformBufferDynamic;
        } else if (type == DescriptorType.StorageBuffer) {
            type = DescriptorType.StorageBufferDynamic;
        }
    }

    /**
     * Gets the logic that turns the resource mapped to this global into the artifact
     * written to its descriptors. Descriptors without a resource are written with
     * {@code placeholders}.
     *
     * @param placeholders placeholder resources for descriptors without a resource
     * @return binding logic for this global's descriptor type
     * @throws UnsupportedOperationException if this global's type has no logic yet
     */
    public BindingLogic getBindingLogic(DescriptorPlaceholders placeholders) {
        switch (type) {
            case UniformBuffer:
            case StorageBuffer:
                return placeholders.buffers();
            case UniformBufferDynamic:
                return placeholders.dynamicUniformBuffers();
            case StorageBufferDynamic:
                return placeholders.dynamicStorageBuffers();
            case CombinedImageSampler:
                return placeholders.textures();
        }
        throw new UnsupportedOperationException("No binding logic for descriptor type " + type + ".");
    }

    /**
     * Returns the type.
     *
     * @return type
     */
    public DescriptorType getType() {
        return type;
    }

    /**
     * Tests whether descriptors are bound with dynamic offsets.
     *
     * @return true if this global's descriptors are bound with dynamic offsets
     * @see #makeDynamic()
     */
    public boolean isDynamic() {
        return type.isDynamicOffsets();
    }

    /**
     * Returns the descriptor count.
     *
     * @return descriptor count
     */
    public int getDescriptorCount() {
        return descriptorCount;
    }

    /**
     * Returns the descriptor set number.
     *
     * @return descriptor set this global is bound in
     */
    public int getSet() {
        return set;
    }

    /**
     * Returns the binding in the shader this global is registered with.
     *
     * @return binding this global occupies within its descriptor set in the shader it is
     *         registered with, or -1 if that shader does not use it
     * @throws IllegalStateException if this global is not registered with a shader
     * @see Shader#getBinding(DescriptorGlobal)
     */
    public int getBinding() {
        return getShader().getBinding(this);
    }

    /**
     * Returns the binding requested at creation.
     *
     * @return binding chosen for this global, or {@link #AUTO_BINDING} if the shader assigns one
     */
    public int getRequestedBinding() {
        return requestedBinding;
    }

    /**
     * Writes the binding of this global into generated code. The binding is only known once every
     * stage is generated, so a placeholder is written that the shader replaces then.
     *
     * @param logic generator of the stage being generated
     * @return text to write in place of the binding number
     */
    protected String bindingReference(ShaderLogic logic) {
        return logic.getSource().bindingPlaceholder(this);
    }

}
