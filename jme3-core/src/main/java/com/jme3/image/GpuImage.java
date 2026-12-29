package com.jme3.image;

import com.jme3.commands.CommandBuffer;
import com.jme3.formats.EnumInterpreter;
import com.jme3.formats.Format;
import com.jme3.math.IntVector;
import com.jme3.memory.MemoryAllocator;
import com.jme3.memory.MemoryProp;
import com.jme3.pipeline.Access;
import com.jme3.pipeline.PipelineStage;
import com.jme3.util.Flag;
import com.jme3.util.destruction.Destructable;

/**
 * An image on the device. Every image in the engine, whether allocated from a
 * {@link MemoryAllocator} or owned by a swapchain, implements this
 * interface.
 * <p>
 * Images are {@link Destructable}: resources created from an image, such as {@link ImageView
 * image views}, register as dependents of its {@link #getLifecycle() lifecycle}, so destroying
 * the image destroys them first.
 */
public interface GpuImage extends Destructable {

    /**
     * Flags an image is created with.
     */
    enum Create implements Flag<Create> {

        /** Views may use formats other than the image's, if compatible. */
        MutableFormat,
        /** Cube map views can be created from the image. */
        CubeCompatible,
        /** Sparse memory may alias other sparse images. */
        SparseAliased,
        /** Memory is bound sparsely. */
        SparseBinding,
        /** Memory is partially resident. */
        SparseResidency;

        @Override
        public int bits() {
            return 1 << ordinal();
        }

    }

    /**
     * Ways an image is used.
     */
    enum Role implements Flag<Role> {

        /** Destination of transfers. */
        TransferDst,
        /** Source of transfers. */
        TransferSrc,
        /** Color attachment. */
        ColorAttachment,
        /** Sampled by shaders. */
        Sampled,
        /** Storage image of shaders. */
        Storage,
        /** Depth/stencil attachment. */
        DepthStencilAttachment,
        /** Input attachment. */
        InputAttachment,
        /** Attachment whose contents need not leave tile memory. */
        TransientAttachment;

        @Override
        public int bits() {
            return 1 << ordinal();
        }

    }

    /**
     * Dimensionality of an image.
     */
    enum Type {

        /** One-dimensional. */
        OneDemensional,
        /** Two-dimensional. */
        TwoDimensional,
        /** Three-dimensional. */
        ThreeDimensional;

        /**
         * Returns the graphics API value of this type.
         *
         * @param interpreter translates engine enums to graphics API values
         * @return API value
         */
        public int getEnum(EnumInterpreter interpreter) {
            return interpreter.getImageTypeEnum(this);
        }

    }

    /**
     * Layout of an image's memory, together with the accesses and stages that use it during
     * transitions.
     */
    enum Layout {

        /**
         * Undefined contents; only valid as the layout transitioned from.
         */
        Undefined(Flag.empty(), PipelineStage.TopOfPipe),
        /**
         * Supports every use, possibly slower.
         */
        General(Flag.empty(), Flag.empty()), // not sure how this layout should be treated for transitions
        /** Preinitialized by the host; only valid as the layout transitioned from. */
        PreInitialized,
        /** Read-only use of any kind. */
        ReadOnlyOptimal,
        /**
         * Color attachment.
         */
        ColorAttachmentOptimal(Flag.of(Access.ColorAttachmentRead, Access.ColorAttachmentWrite), PipelineStage.ColorAttachmentOutput),
        /**
         * Depth/stencil attachment.
         */
        DepthStencilAttachmentOptimal(Flag.of(Access.DepthStencilAttachmentRead, Access.DepthStencilAttachmentWrite), PipelineStage.EarlyFragmentTests),
        /**
         * Read-only depth/stencil attachment.
         */
        DepthStencilReadOnlyOptimal(Access.DepthStencilAttachmentRead, PipelineStage.EarlyFragmentTests),
        /**
         * Transfer source.
         */
        TransferSrcOptimal(Access.TransferRead, PipelineStage.Transfer),
        /**
         * Transfer destination.
         */
        TransferDstOptimal(Access.TransferWrite, PipelineStage.Transfer),
        /**
         * Read-only use in shaders.
         */
        ShaderReadOnlyOptimal(Access.ShaderRead, PipelineStage.FragmentShader),
        // presentation is ordered by semaphores, not access masks; the stage is where a frame
        // waits for its acquired image, so transitions out of this layout chain with that wait
        /**
         * Presentation to a surface.
         */
        PresentSrc(Flag.empty(), PipelineStage.ColorAttachmentOutput),
        /** Shared presentation, allowing access while presented. */
        SharedPresent;

        private final Flag<Access> access;
        private final Flag<PipelineStage> stage;

        Layout() {
            access = Flag.empty();
            stage = Flag.empty();
        }

        Layout(Flag<Access> access, Flag<PipelineStage> stage) {
            this.access = access;
            this.stage = stage;
        }

        /**
         * Returns the graphics API value of this layout.
         *
         * @param interpreter translates engine enums to graphics API values
         * @return API value
         */
        public int getEnum(EnumInterpreter interpreter) {
            return interpreter.getImageLayoutEnum(this);
        }

        /**
         * Returns the access hint.
         *
         * @return access hint
         */
        public Flag<Access> getAccessHint() {
            return access;
        }

        /**
         * Returns the stage hint.
         *
         * @return stage hint
         */
        public Flag<PipelineStage> getStageHint() {
            return stage;
        }

    }

    /**
     * Arrangement of texels in an image's memory.
     */
    enum Tiling {

        /** Device-optimal arrangement. */
        Optimal,
        /** Rows laid out linearly. */
        Linear;

        /**
         * Returns the graphics API value of this tiling.
         *
         * @param interpreter translates engine enums to graphics API values
         * @return API value
         */
        public int getEnum(EnumInterpreter interpreter) {
            return interpreter.getImageTilingEnum(this);
        }

    }

    /**
     * What happens to an attachment's contents when a render pass begins.
     */
    enum Load {

        /** Clears the contents. */
        Clear,
        /** Loads the previous contents. */
        Load,
        /** Leaves the contents undefined. */
        DontCare;

        /**
         * Returns the graphics API value of this operation.
         *
         * @param interpreter translates engine enums to graphics API values
         * @return API value
         */
        public int getEnum(EnumInterpreter interpreter) {
            return interpreter.getImageLoadEnum(this);
        }

    }

    /**
     * What happens to an attachment's contents when a render pass ends.
     */
    enum Store {

        /** Stores the contents. */
        Store,
        /** Leaves the contents undefined. */
        DontCare;

        /**
         * Returns the graphics API value of this operation.
         *
         * @param interpreter translates engine enums to graphics API values
         * @return API value
         */
        public int getEnum(EnumInterpreter interpreter) {
            return interpreter.getImageStoreEnum(this);
        }

    }

    /**
     * Aspects of an image's data.
     */
    enum Aspect implements Flag<Aspect> {

        /** Color data. */
        Color,
        /** Depth data. */
        Depth,
        /** Stencil data. */
        Stencil,
        /** Sparse metadata. */
        MetaData,
        /**
         * Depth and stencil data together.
         */
        DepthStencil(0b0110);

        private final int bits;

        Aspect() {
            this.bits = 1 << ordinal();
        }

        Aspect(int bits) {
            this.bits = bits;
        }

        @Override
        public int bits() {
            return bits;
        }

    }

    /**
     * Returns the graphics API handle of the image.
     *
     * @return handle
     */
    long getHandle();

    /**
     * Returns the image type.
     *
     * @return type
     */
    Type getType();

    /**
     * Returns the image format.
     *
     * @return format
     */
    Format getFormat();

    /**
     * Gets the current internal memory layout of this image on the device. Images must
     * be in the correct layout for the tasks it is being used for. To change the layout
     * on the fly, use {@link #transitionLayout(CommandBuffer, Layout)}.
     *
     * @return current memory layout
     */
    Layout getLayout();

    /**
     * Gets the 3D size in pixels of this image. For unused dimensions, the size is 1.
     *
     * @return size in pixels
     */
    IntVector getSize();

    /**
     * Gets the number of samples per pixel in this image.
     *
     * @return samples per pixel
     */
    int getSamples();

    /**
     * Gets the number of mipmap levels in this image.
     *
     * @return mipmap levels
     */
    int getMipLevels();

    /**
     * Gets the number of array layers in this image. OpenGL images
     * may interpret this property to be the same as the height or depth
     * property, depending on the property type.
     *
     * @return array layers
     */
    int getArrayLayers();

    /**
     * Gets the tiling mode of this image. {@link Tiling#Optimal} allows the device
     * drivers to make significant optimizations for the image and is almost always
     * the correct tiling mode to use. It is not recommended to use {@link Tiling#Linear}
     * except when needing to directly interact with image memory on the host.
     *
     * @return tiling mode
     */
    Tiling getTiling();

    /**
     * Gets the roles this image is allowed to fill.
     *
     * @return image roles
     */
    Flag<Role> getRoles();

    /**
     * Gets the flags this image was created with.
     *
     * @return create flags
     */
    Flag<Create> getCreateFlags();

    /**
     * Gets the properties of the memory backing this image.
     *
     * @return memory properties
     */
    Flag<MemoryProp> getMemoryProperties();

    /**
     * Transitions the layout of this image from its current layout to {@code layout}.
     * Images must be in the correct layout for the task it is being used in.
     * <p>
     * First takes ownership of this image for the {@link CommandBuffer#getQueueFamily() queue
     * family} of {@code cmd}, as {@link QueueOwnership#acquire} describes: if another family
     * owns it, that family must have {@link #releaseOwnership released} it to the family of
     * {@code cmd}, unless the image's contents are {@link Layout#Undefined undefined}.
     *
     * @param cmd command buffer
     * @param layout layout to transition to
     * @throws IllegalStateException if another queue family owns this image, and has not
     *                               released it to the family of {@code cmd}
     */
    void transitionLayout(CommandBuffer cmd, Layout layout);

    /**
     * Gets the queue family that owns this image, i.e. whose queues may use it. Images shared
     * concurrently between families, and images no queue has used yet, report
     * {@link QueueOwnership#NONE}. OpenGL emulates a single queue family, which owns every image
     * once used.
     *
     * @return owning queue family index, or {@link QueueOwnership#NONE}
     */
    int getQueueFamily();

    /**
     * Records with {@code cmd}, a command buffer of the {@link #getQueueFamily() owning family},
     * the release of this image to {@code dstFamily}, which takes ownership when a command buffer
     * of that family next {@link #transitionLayout transitions} the image. That command buffer must
     * be recorded after {@code cmd} is submitted, so it waits for the release. This image stays in
     * its current layout, and must not be used by the owning family afterward.
     * <p>
     * Does nothing if this image is shared concurrently, or already belongs to {@code dstFamily}.
     *
     * @param cmd command buffer of the owning family
     * @param dstFamily queue family index to transfer this image to
     * @throws IllegalArgumentException if {@code cmd} does not belong to the owning family
     * @throws IllegalStateException if this image was already released to another family
     */
    void releaseOwnership(CommandBuffer cmd, int dstFamily);

    /**
     * Tests whether the device can {@link #generateMipmaps generate} the mip levels of this image
     * from its first level. That requires a single sampled, uncompressed color image with the
     * {@link Role#TransferSrc} and {@link Role#TransferDst} roles, whose format the device can
     * filter linearly and write to, e.g. by blitting in Vulkan or rendering in OpenGL.
     * <p>
     * Images that cannot have their levels generated by the device may have them generated on the
     * host, as {@link com.jme3.util.MipMapGenerator} does.
     *
     * @return true if {@link CommandBuffer#cmdGenerateMipmaps(GpuImage)} supports this image
     */
    boolean isMipmapGenerationSupported();

    /**
     * Records the generation of mip levels 1 and up of every array layer of this image, each
     * filtered down from the level before it, starting from level 0. The image is left in its
     * current {@link #getLayout() layout}, which must not be {@link Layout#Undefined}.
     *
     * @param cmd command buffer to record into
     * @throws IllegalArgumentException if the device cannot
     *                                  {@link #isMipmapGenerationSupported() generate} the levels
     * @see CommandBuffer#cmdGenerateMipmaps(GpuImage)
     */
    default void generateMipmaps(CommandBuffer cmd) {
        cmd.cmdGenerateMipmaps(this);
    }

}
