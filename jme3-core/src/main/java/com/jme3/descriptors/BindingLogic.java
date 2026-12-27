package com.jme3.descriptors;

import com.jme3.texture.Texture;
import com.jme3.buffer.BufferDescription;
import com.jme3.vulkan.descriptors.*;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkWriteDescriptorSet;

import java.util.List;

/**
 * Supplies the resources bound to one layout binding. Each time a {@link DescriptorSet}
 * is {@link DescriptorSet#update() updated}, {@link #emit} is called for every
 * descriptor of the binding; any artifact not {@link Object#equals equal} to the one
 * currently bound in that set is then written with {@link #populate}.
 * <p>
 * Artifacts should therefore be immutable snapshots of what the device needs, such as
 * {@link BufferArtifact} or {@link ImageArtifact}, rather than the live resource:
 * a resource that changed internally (e.g. reallocated its buffer) would otherwise
 * still compare equal to itself.
 *
 * @param <T> artifact type
 */
public interface BindingLogic<E, T> {

    T emit(E value);

    /**
     * Fills in the resource info of {@code write} for a run of consecutive descriptors.
     * Everything else about {@code write} is filled in by the caller.
     *
     * @param stack     stack to allocate resource info on
     * @param write     write being populated
     * @param artifacts artifacts of the run, in descriptor order (elements may be null)
     */
    void populate(MemoryStack stack, VkWriteDescriptorSet write, List<T> artifacts);

    static BindingLogic<BufferDescription, BufferArtifact> buffers() {
        return new BufferBindingLogic();
    }

    /**
     * Writes descriptors without a texture as null, which requires the {@code nullDescriptor} feature.
     *
     * @see DescriptorPlaceholders#textures()
     */
    BindingLogic<Texture, ImageArtifact> TEXTURE = new TextureBindingLogic();

    /**
     * Writes descriptors without a buffer as null, which requires the {@code nullDescriptor} feature.
     *
     * @see DescriptorPlaceholders#buffers()
     */
    BindingLogic<BufferDescription, BufferArtifact> BUFFER = new BufferBindingLogic();

}
