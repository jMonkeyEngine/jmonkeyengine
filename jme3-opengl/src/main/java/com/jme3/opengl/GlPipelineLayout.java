package com.jme3.opengl;

import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.descriptors.DescriptorSetLayout;
import com.jme3.descriptors.DescriptorType;
import com.jme3.material.PipelineKey;
import com.jme3.shader.ShaderModule;
import com.jme3.pipeline.Pipeline;
import com.jme3.pipeline.PipelineLayout;
import com.jme3.pipeline.PushConstantRange;

import java.util.*;

/**
 * Pipeline layout of an OpenGL engine. OpenGL has flat binding points per kind of resource
 * instead of descriptor sets, so the layout assigns each descriptor binding a range of binding
 * points: uniform buffer bindings, shader storage buffer bindings, texture units and image units
 * are each numbered through the bindings of set 0, then set 1 and so on, in binding order.
 * Pipelines created with the layout bind their shaders' resources to the same points.
 */
public class GlPipelineLayout implements PipelineLayout {

    /**
     * Kind of OpenGL binding point a descriptor uses.
     */
    public enum Kind {
        /** Uniform buffer binding point. */
        UniformBuffer,
        /** Shader storage buffer binding point. */
        StorageBuffer,
        /** Texture unit. */
        Texture,
        /** Image unit. */
        Image
    }

    /**
     * Binding points of one descriptor binding.
     */
    public static final class Slot {

        /**
         * Set and binding of the descriptor, its descriptor count, and the first binding point of
         * its kind.
         */
        public final int set, binding, count, unit;
        /** Kind of binding point. */
        public final Kind kind;
        /** Descriptor type of the binding. */
        public final DescriptorType type;

        Slot(int set, int binding, int count, int unit, Kind kind, DescriptorType type) {
            this.set = set;
            this.binding = binding;
            this.count = count;
            this.unit = unit;
            this.kind = kind;
            this.type = type;
        }

    }

    private final GlEngine engine;
    private final long id = GlEngine.nextSyntheticHandle();
    private final List<DescriptorSetLayout> setLayouts;
    private final List<PushConstantRange> pushConstants;
    private final Map<Long, Slot> slots = new HashMap<>();
    private final List<List<Slot>> slotsBySet = new ArrayList<>();
    private final int pushConstantSize;
    private final ResourceLifecycle lifecycle;

    GlPipelineLayout(GlEngine engine, List<DescriptorSetLayout> setLayouts, List<PushConstantRange> pushConstants) {
        this.engine = engine;
        this.setLayouts = Collections.unmodifiableList(new ArrayList<>(setLayouts));
        this.pushConstants = Collections.unmodifiableList(new ArrayList<>(pushConstants));
        int[] next = new int[Kind.values().length];
        for (int set = 0; set < setLayouts.size(); set++) {
            List<Slot> inSet = new ArrayList<>();
            DescriptorSetLayout l = setLayouts.get(set);
            if (l != null) {
                for (Map.Entry<Integer, DescriptorSetLayout.Binding> e : new TreeMap<>(l.getBindings()).entrySet()) {
                    DescriptorSetLayout.Binding b = e.getValue();
                    Kind kind = kindOf(b.getType());
                    Slot s = new Slot(set, e.getKey(), b.getDescriptors(), next[kind.ordinal()], kind, b.getType());
                    next[kind.ordinal()] += b.getDescriptors();
                    slots.put(key(set, e.getKey()), s);
                    inSet.add(s);
                }
            }
            slotsBySet.add(Collections.unmodifiableList(inSet));
        }
        GlCaps caps = engine.getCaps();
        check(next[Kind.Texture.ordinal()], caps.maxTextureUnits, "texture units");
        if (!engine.isPlainUniformBuffers()) {
            check(next[Kind.UniformBuffer.ordinal()], caps.maxUniformBufferBindings, "uniform buffer bindings");
        }
        if (next[Kind.StorageBuffer.ordinal()] > 0) {
            check(next[Kind.StorageBuffer.ordinal()], caps.maxStorageBufferBindings, "shader storage buffer bindings");
        }
        if (next[Kind.Image.ordinal()] > 0) {
            check(next[Kind.Image.ordinal()], caps.maxImageUnits, "image units");
        }
        int size = 0;
        for (PushConstantRange r : pushConstants) {
            size = Math.max(size, r.getEnd());
        }
        pushConstantSize = size;
        lifecycle = new ResourceLifecycle(this, () -> {});
        engine.getLifecycle().addDependent(lifecycle);
    }

    private static void check(int used, int max, String what) {
        if (used > max) {
            throw new UnsupportedOperationException("Pipeline layout needs " + used + " " + what
                    + ", but the OpenGL context has " + max + ".");
        }
    }

    /**
     * Returns the kind of binding point a descriptor type uses.
     *
     * @param type descriptor type
     * @return kind of binding point the type uses
     * @throws UnsupportedOperationException for types OpenGL cannot bind
     */
    public static Kind kindOf(DescriptorType type) {
        switch (type) {
            case UniformBuffer:
            case UniformBufferDynamic: return Kind.UniformBuffer;
            case StorageBuffer:
            case StorageBufferDynamic: return Kind.StorageBuffer;
            case CombinedImageSampler: return Kind.Texture;
            case StorageImage: return Kind.Image;
            default:
                // separate samplers and images have no OpenGL equivalent without combining them in
                // the shader; texel buffers and input attachments are not supported either
                throw new UnsupportedOperationException("OpenGL engines do not support " + type + " descriptors.");
        }
    }

    static long key(int set, int binding) {
        return ((long)set << 32) | (binding & 0xFFFFFFFFL);
    }

    /**
     * Returns the binding points of a binding.
     *
     * @param set set index
     * @param binding binding index
     * @return binding points of {@code binding} of {@code set}, or null if the layout has no such
     * binding
     */
    public Slot getSlot(int set, int binding) {
        return slots.get(key(set, binding));
    }

    /**
     * Returns the binding points of each binding of a set.
     *
     * @param set set index
     * @return binding points of each binding of {@code set}, in binding order
     */
    public List<Slot> getSlots(int set) {
        return set < slotsBySet.size() ? slotsBySet.get(set) : Collections.emptyList();
    }

    /**
     * Returns the push constant size.
     *
     * @return size in bytes covering every push constant range
     */
    public int getPushConstantSize() {
        return pushConstantSize;
    }

    /**
     * Returns the engine the layout belongs to.
     *
     * @return engine
     */
    public GlEngine getEngine() {
        return engine;
    }

    @Override
    public long getHandle() {
        return id;
    }

    @Override
    public List<DescriptorSetLayout> getSetLayouts() {
        return setLayouts;
    }

    @Override
    public List<PushConstantRange> getPushConstantRanges() {
        return pushConstants;
    }

    @Override
    public Pipeline createGraphicsPipeline(Collection<? extends ShaderModule> shaders, PipelineKey key) {
        return new GlPipeline(this, shaders, key);
    }

    @Override
    public ResourceLifecycle getLifecycle() {
        return lifecycle;
    }

}
