package com.jme3.commands;

import com.jme3.descriptors.DescriptorType;
import com.jme3.math.Vector4i;
import com.jme3.memory.MemoryProp;
import com.jme3.pipeline.Access;
import com.jme3.pipeline.graphics.DepthTest;
import com.jme3.camera.ViewPortArea;
import com.jme3.mesh.Mesh;
import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.buffer.BufferCopy;
import com.jme3.buffer.GpuBuffer;
import com.jme3.memory.MemAccess;
import com.jme3.descriptors.DescriptorSet;
import com.jme3.formats.Format;
import com.jme3.image.BufferImageCopy;
import com.jme3.image.ImageCopy;
import com.jme3.image.QueueOwnership;
import com.jme3.image.GpuImage;
import com.jme3.shader.ShaderStage;
import com.jme3.mesh.VertexInput;
import com.jme3.pipeline.Pipeline;
import com.jme3.pipeline.PipelineStage;
import com.jme3.pipeline.fbo.FrameBuffer;
import com.jme3.pipeline.fbo.LoadStorePolicy;
import com.jme3.shader.PushConstants;
import com.jme3.util.struct.ShadeableStruct;
import com.jme3.sync.Fence;
import com.jme3.sync.Semaphore;
import com.jme3.sync.TimelineSemaphore;
import com.jme3.util.Flag;
import com.jme3.formats.EnumInterpreter;

import java.nio.ByteBuffer;
import java.util.Collections;
import java.util.Map;
import java.util.function.Function;

/**
 * Records and submits a sequence of GPU commands.
 * <p>
 * A command buffer moves through a simple lifecycle: {@link #beginRecording()} opens it
 * for recording {@code cmd*} commands, {@link #endRecording()} closes it,
 * {@link #submit()} sends it to the device, and once the device finishes executing it,
 * it becomes eligible to be {@link #reset()} and recorded again. {@link #isRecording()}
 * and {@link #isExecuting()} reflect where in this lifecycle the buffer currently is.
 * <p>
 * {@code cmd*} methods that take a {@link GpuBuffer} or {@link GpuImage} register it with
 * {@link #useResource} so that its use by this command buffer is ordered against its other uses.
 */
public interface CommandBuffer {

    /**
     * Decides whether a buffer copy runs on the host.
     *
     * @param src source buffer
     * @param dst destination buffer
     * @param location where the copy is asked to run
     * @return true to copy on the host
     * @throws IllegalArgumentException if the copy cannot run where required
     */
    static boolean isPerformHostBufferCopy(GpuBuffer src, GpuBuffer dst, OpLocation location) {
        boolean hostAble = src.isHostAccessible() && dst.isHostAccessible();
        boolean hostOp = hostAble && (location.isHostBiased() || (location == OpLocation.DontCare
                && src.getMemoryProperties().contains(MemoryProp.HostCached)
                && !dst.getMemoryProperties().contains(MemoryProp.HostCached)));
        if (hostOp && location == OpLocation.Device) {
            throw new IllegalArgumentException("Unable to perform copy operation on device.");
        }
        if (!hostOp && location == OpLocation.Host) {
            throw new IllegalArgumentException("Unable to perform copy operation on host.");
        }
        return hostOp;
    }

    /**
     * Level at which a command buffer is allocated.
     */
    enum Level {

        /**
         * Submitted directly to a queue.
         */
        Primary,

        /**
         * Only executable from within a {@link #Primary} command buffer.
         */
        Secondary;

        /**
         * Translates this level to an API value.
         *
         * @param interpreter API interpreter
         * @return API value
         */
        public int getEnum(EnumInterpreter interpreter) {
            return interpreter.getCommandBufferLevelEnum(this);
        }

    }

    /**
     * Copies {@code copy}'s regions from {@code src} to {@code dst}, performed either as
     * a direct host memory copy or as a recorded device copy command, depending on
     * {@code location} and whether the buffers are host- or device-accessible.
     * <p>
     * If performed on the device, both buffers are registered with {@link #useResource}
     * ({@code src} as {@link MemAccess#Read}, {@code dst} as {@link MemAccess#Write}). If
     * performed as a direct host memory copy, no such registration is made, so callers
     * must otherwise ensure no device operation concurrently accesses the same memory.
     *
     * @param src buffer to copy from
     * @param dst buffer to copy to
     * @param copy regions to copy
     * @param location where the copy should, or must, be performed; see {@link OpLocation}
     * @return the location the copy was actually performed at
     */
    OpLocation cmdCopy(GpuBuffer src, GpuBuffer dst, BufferCopy copy, OpLocation location);

    /**
     * Makes the accesses of {@code buffer} by {@code dstStages} in commands recorded after this
     * wait for its accesses by {@code srcStages} in commands recorded before it, and makes the
     * memory written by {@code srcAccess} visible to {@code dstAccess}. This orders accesses
     * within one submission; accesses by different submissions are ordered by
     * {@link #useResource} instead.
     * <p>
     * Graphics APIs that order buffer accesses themselves, such as OpenGL for copies, may record
     * nothing.
     *
     * @param buffer buffer whose accesses are ordered
     * @param srcStages stages of the earlier accesses
     * @param srcAccess kinds of the earlier accesses, of which writes are made visible; empty
     *                  to only wait for the earlier accesses, e.g. reads before a write
     * @param dstStages stages of the later accesses
     * @param dstAccess kinds of the later accesses
     */
    void cmdBufferBarrier(GpuBuffer buffer, Flag<PipelineStage> srcStages,
                          Flag<Access> srcAccess,
                          Flag<PipelineStage> dstStages, Flag<Access> dstAccess);

    /**
     * Records a device copy of {@code copy}'s regions from image {@code src} to image
     * {@code dst}.
     *
     * @param src image to copy from
     * @param dst image to copy to
     * @param copy regions to copy
     */
    void cmdCopy(GpuImage src, GpuImage dst, ImageCopy copy);

    /**
     * Records a device copy of {@code copy}'s regions from buffer {@code src} into image
     * {@code dst}. {@code src} is registered with {@link #useResource} as
     * {@link MemAccess#Read}.
     *
     * @param src buffer to copy from
     * @param dst image to copy to
     * @param copy regions to copy
     */
    void cmdCopy(GpuBuffer src, GpuImage dst, BufferImageCopy copy);

    /**
     * Records a device copy of {@code copy}'s regions from image {@code src} into buffer
     * {@code dst}. {@code dst} is registered with {@link #useResource} as
     * {@link MemAccess#Write}.
     *
     * @param src image to copy from
     * @param dst buffer to copy to
     * @param copy regions to copy
     */
    void cmdCopy(GpuImage src, GpuBuffer dst, BufferImageCopy copy);

    /**
     * Records a device command that resolves multisampled image {@code src} into
     * single-sampled image {@code dst}.
     *
     * @param src multisampled image to resolve from
     * @param dst image to resolve into
     * @param copy the single region to resolve; must contain exactly one region
     * @throws IllegalArgumentException if {@code copy} does not contain exactly one region
     */
    void cmdResolveMultisampled(GpuImage src, GpuImage dst, ImageCopy copy);

    /**
     * Records a pipeline barrier that transitions {@code image} from {@code srcLayout} to
     * {@code dstLayout}, synchronized with the {@link GpuImage.Layout#getStageHint() stage hints}
     * of the two layouts. Does nothing if the two layouts are the same.
     *
     * @param image image to transition
     * @param srcLayout layout {@code image} is currently in
     * @param dstLayout layout to transition {@code image} into
     */
    default void cmdTransitionLayout(GpuImage image, GpuImage.Layout srcLayout, GpuImage.Layout dstLayout) {
        cmdTransitionLayout(image, srcLayout, dstLayout, srcLayout.getStageHint(), dstLayout.getStageHint());
    }

    /**
     * Records a pipeline barrier that transitions {@code image} from {@code srcLayout} to
     * {@code dstLayout}, waiting on {@code srcStages} before the transition and blocking
     * {@code dstStages} until it is done. Does nothing if the two layouts are the same.
     *
     * @param image image to transition
     * @param srcLayout layout {@code image} is currently in
     * @param dstLayout layout to transition {@code image} into
     * @param srcStages stages that must complete before the transition; must not be empty
     * @param dstStages stages that wait for the transition; must not be empty
     */
    default void cmdTransitionLayout(GpuImage image, GpuImage.Layout srcLayout, GpuImage.Layout dstLayout,
                                     Flag<PipelineStage> srcStages, Flag<PipelineStage> dstStages) {
        cmdTransitionLayout(image, srcLayout, dstLayout, srcStages, dstStages, QueueOwnership.NONE, QueueOwnership.NONE);
    }

    /**
     * Records a pipeline barrier that transitions {@code image} from {@code srcLayout} to
     * {@code dstLayout} and/or transfers its ownership from queue family {@code srcFamily} to
     * {@code dstFamily}, synchronized with the {@link GpuImage.Layout#getStageHint() stage hints}
     * of the two layouts.
     *
     * @param image image to transition
     * @param srcLayout layout {@code image} is currently in
     * @param dstLayout layout to transition {@code image} into
     * @param srcFamily family owning the image, or {@link QueueOwnership#NONE}
     * @param dstFamily family to transfer the image to, or {@link QueueOwnership#NONE}
     * @see #cmdTransitionLayout(GpuImage, GpuImage.Layout, GpuImage.Layout, Flag, Flag, int, int)
     */
    default void cmdTransitionLayout(GpuImage image, GpuImage.Layout srcLayout, GpuImage.Layout dstLayout,
                                     int srcFamily, int dstFamily) {
        cmdTransitionLayout(image, srcLayout, dstLayout, srcLayout.getStageHint(), dstLayout.getStageHint(),
                srcFamily, dstFamily);
    }

    /**
     * Records a pipeline barrier that transitions {@code image} from {@code srcLayout} to
     * {@code dstLayout}, and transfers its ownership from queue family {@code srcFamily} to
     * {@code dstFamily}, each only if necessary. Does nothing if neither is.
     * <p>
     * Ownership is transferred if both families are given, i.e. neither is
     * {@link QueueOwnership#NONE}, and they differ. A transfer takes two barriers, recorded with
     * the same arguments: the release, by a command buffer of {@code srcFamily}, then the acquire,
     * by one of {@code dstFamily}, which must wait for the release. Which of the two this records
     * depends on the family of this command buffer. The layout transition, if any, happens once,
     * between the two halves. The release waits on {@code srcStages}, and the acquire blocks
     * {@code dstStages}. Images normally do this themselves, through
     * {@link QueueOwnership}.
     * <p>
     * Otherwise, the barrier waits on {@code srcStages} before the transition and blocks
     * {@code dstStages} until it is done.
     *
     * @param image image to transition
     * @param srcLayout layout {@code image} is currently in
     * @param dstLayout layout to transition {@code image} into
     * @param srcStages stages that must complete before the transition; must not be empty
     * @param dstStages stages that wait for the transition; must not be empty
     * @param srcFamily family owning the image, or {@link QueueOwnership#NONE}
     * @param dstFamily family to transfer the image to, or {@link QueueOwnership#NONE}
     * @throws IllegalArgumentException if ownership is transferred, and this command buffer
     *                                  belongs to neither family
     */
    void cmdTransitionLayout(GpuImage image, GpuImage.Layout srcLayout, GpuImage.Layout dstLayout,
                             Flag<PipelineStage> srcStages, Flag<PipelineStage> dstStages,
                             int srcFamily, int dstFamily);

    /**
     * Tests whether a barrier from {@code srcFamily} to {@code dstFamily} transfers ownership,
     * i.e. both families are given and they differ.
     *
     * @param srcFamily family owning a resource, or {@link QueueOwnership#NONE}
     * @param dstFamily family to transfer it to, or {@link QueueOwnership#NONE}
     * @return true if ownership is transferred
     */
    static boolean isOwnershipTransfer(int srcFamily, int dstFamily) {
        return srcFamily != QueueOwnership.NONE && dstFamily != QueueOwnership.NONE && srcFamily != dstFamily;
    }

    /**
     * Gets the index of the queue family this command buffer is submitted to, which resources
     * with exclusive sharing must belong to when used by it.
     *
     * @return queue family index
     */
    int getQueueFamily();

    /**
     * Generates mip levels 1 and up of every array layer of {@code image}, each filtered down from
     * the level before it, starting from level 0, which must hold the image's contents. Filtering
     * is linear, and done in linear color space for sRGB formats where the graphics API decodes
     * them, as Vulkan blits do. The image is left in its current
     * {@link GpuImage#getLayout() layout}, which must not be
     * {@link GpuImage.Layout#Undefined}. Does nothing if the image has a single level.
     *
     * @param image image to generate the levels of
     * @throws IllegalArgumentException if the device cannot
     *                                  {@link GpuImage#isMipmapGenerationSupported() generate}
     *                                  the image's levels
     * @throws IllegalStateException if the image is in the undefined layout
     */
    void cmdGenerateMipmaps(GpuImage image);

    /**
     * Binds a pipeline.
     *
     * @param pipeline pipeline
     */
    void cmdBindPipeline(Pipeline pipeline);

    /**
     * Binds {@code sets} to the layout of the most recently {@link #cmdBindPipeline bound pipeline},
     * {@code sets[i]} at set number {@code i}. Null elements are skipped, leaving whatever is bound
     * at that set number unchanged, so a shader's sets can be passed as-is even if some set numbers
     * have no bindings.
     * <p>
     * Sets with {@link DescriptorType#isDynamicOffsets() dynamic}
     * bindings are bound at the {@link DescriptorSet#getDynamicOffsets dynamic offsets} of the
     * resources assigned to them when this is called, so a set may be assigned other resources and
     * bound again for a later draw.
     *
     * @param sets sets to bind, indexed by set number
     * @throws IllegalStateException if no pipeline has been bound since recording began
     */
    void cmdBindDescriptors(DescriptorSet... sets);

    /**
     * Records the current values of {@code constants} as the push constants of the bound pipeline,
     * visible to every stage that uses them. The values are copied when recorded, so they may be
     * changed for the next draw right away. Their struct must be {@link com.jme3.util.struct.Struct#bind bound}
     * to a host-accessible buffer, through which its fields are written.
     *
     * @param constants push constants to record
     * @param <T> push constant struct type
     * @throws IllegalStateException if no pipeline has been bound since recording began, or the
     *                               values are not bound to a buffer
     */
    default <T extends ShadeableStruct> void cmdPushConstants(PushConstants<T> constants) {
        cmdPushConstants(constants, constants.getValue());
    }

    /**
     * Records {@code values} as the push constants of the bound pipeline, visible to every stage
     * that uses {@code constants}. The values are copied when recorded, so they may be changed for
     * the next draw right away. {@code values} must be {@link com.jme3.util.struct.Struct#bind bound}
     * to a host-accessible buffer, through which its fields are written.
     *
     * @param constants push constants to record
     * @param values values to record, of the same struct type as {@code constants}' value
     * @param <T> struct of the push constant values
     * @throws IllegalStateException if no pipeline has been bound since recording began, or
     *                               {@code values} is not bound to a buffer
     */
    default <T extends ShadeableStruct> void cmdPushConstants(PushConstants<T> constants, T values) {
        if (values.getBuffer() == null) {
            throw new IllegalStateException("Push constant values are not bound to a buffer.");
        }
        cmdPushConstants(constants.getStages(), 0, values.cache().getBytes());
    }

    /**
     * Records the remaining bytes of {@code data} as push constants of the bound pipeline, starting
     * at byte {@code offset}. The bytes are copied when recorded. {@code stages} must be exactly the
     * stages of the pipeline layout's push constant ranges that overlap the written bytes.
     *
     * @param stages stages the bytes are visible to
     * @param offset byte offset into the push constants, a multiple of 4
     * @param data direct buffer of the bytes to write, a multiple of 4 bytes long
     * @throws IllegalStateException if no pipeline has been bound since recording began
     * @throws IllegalArgumentException if {@code stages} is empty, or {@code offset} or the size is
     *                                  not a multiple of 4, or {@code data} is not direct
     */
    void cmdPushConstants(Flag<ShaderStage> stages, int offset, ByteBuffer data);

    /**
     * Binds the vertex and instance buffers of {@code mesh} at the binding indices the
     * {@link VertexInput#VertexInput(Function, Mesh) vertex input layout} built from the same
     * {@code attributeLocation} and {@code mesh} assigns them: vertex buffers first, then instance
     * buffers, skipping any buffer that contributes no attribute the shader consumes. Every bound
     * buffer's {@link GpuBuffer} is registered with {@link #useResource} as {@link MemAccess#Read}.
     *
     * @param mesh mesh whose buffers to bind
     * @param attributeLocation the same attribute location function the bound pipeline's vertex
     *                          input layout was built with
     */
    default void cmdBindVertices(Mesh mesh, Function<String, Integer> attributeLocation) {
        cmdBindVertices(mesh, attributeLocation, Collections.emptyMap(), null);
    }

    /**
     * Like {@link #cmdBindVertices(Mesh, Function)}, but for a vertex input layout
     * {@link VertexInput#VertexInput(Function, Map, Mesh) built with null formats}: if the layout
     * has a null binding, {@code nullBuffer} is bound there at offset zero and registered with
     * {@link #useResource} as {@link MemAccess#Read}.
     *
     * @param mesh mesh whose buffers to bind
     * @param attributeLocation the same attribute location function the bound pipeline's vertex
     *                          input layout was built with
     * @param nullFormats the same null formats the bound pipeline's vertex input layout was built with
     * @param nullBuffer zero-filled vertex buffer to bind at the null binding, at least as large as
     *                   the largest null format (or covered by robust buffer access); may be null
     *                   if {@code mesh} fills every location in {@code nullFormats}
     * @throws IllegalArgumentException if the layout has a null binding and {@code nullBuffer} is null
     */
    void cmdBindVertices(Mesh mesh, Function<String, Integer> attributeLocation, Map<Integer, Format> nullFormats, GpuBuffer nullBuffer);

    /**
     * Draws {@code mesh} once per instance (once if it has no instance buffers). If {@code mesh}
     * has an index buffer, it is bound, registered with {@link #useResource} as {@link MemAccess#Read},
     * and every index is drawn; otherwise every vertex is drawn. The mesh's vertex and instance
     * buffers must already be {@link #cmdBindVertices bound}.
     *
     * @param mesh mesh to draw
     */
    void cmdDraw(Mesh mesh);

    /**
     * Like {@link #cmdDraw(Mesh)}, but draws {@code mesh} {@code instanceCount} times, whatever
     * instance buffers it has, e.g. for instances whose data the shader reads from a storage buffer
     * by instance index.
     *
     * @param mesh mesh to draw
     * @param instanceCount number of instances to draw
     */
    void cmdDraw(Mesh mesh, int instanceCount);

    /**
     * Like {@link #cmdDraw(Mesh, int)}, but draws only the indices of {@code lod} if {@code mesh}
     * has an index buffer. Meshes without one have no LODs, and are drawn whole.
     *
     * @param mesh mesh to draw
     * @param lod LOD of the mesh's index buffer to draw
     * @param instanceCount number of instances to draw
     * @throws IndexOutOfBoundsException if {@code lod} is not a LOD of the mesh's index buffer
     */
    void cmdDraw(Mesh mesh, int lod, int instanceCount);

    /**
     * Draws {@code vertexCount} vertices {@code instanceCount} times without binding any vertex
     * or index buffers, for shaders that generate their vertices, e.g. from the vertex index.
     *
     * @param vertexCount number of vertices to draw
     * @param instanceCount number of instances to draw
     */
    void cmdDraw(int vertexCount, int instanceCount);

    /**
     * Sets the dynamic viewport of the bound pipeline.
     *
     * @param x left edge in pixels
     * @param y edge in pixels that clip-space y = -1 maps to: the top edge, or the bottom
     *          edge if {@code height} is negative
     * @param width width in pixels
     * @param height height in pixels, negative to flip the viewport vertically
     * @param minDepth depth that clip-space depth 0 maps to
     * @param maxDepth depth that clip-space depth 1 maps to
     */
    void cmdSetViewport(float x, float y, float width, float height, float minDepth, float maxDepth);

    /**
     * Sets the dynamic scissor rectangle of the bound pipeline. Fragments outside it are discarded.
     *
     * @param x left edge in pixels
     * @param y top edge in pixels
     * @param width width in pixels
     * @param height height in pixels
     */
    void cmdSetScissor(int x, int y, int width, int height);

    /**
     * Sets the dynamic depth bias of the bound pipeline, which must have its
     * {@link DepthTest#setBiasEnabled(boolean) bias enabled}.
     * Each fragment's depth is offset by {@code slopeFactor} times the polygon's depth slope plus
     * {@code constantFactor} times the smallest resolvable depth difference.
     *
     * @param constantFactor constant depth offset, in units of the smallest resolvable depth difference
     * @param clamp largest (or, if negative, smallest) offset allowed, or 0 to not clamp
     * @param slopeFactor factor of the polygon's depth slope
     */
    void cmdSetDepthBias(float constantFactor, float clamp, float slopeFactor);

    /**
     * Sets the scissor.
     *
     * @param scissor x, y, width and height
     */
    default void cmdSetScissor(Vector4i scissor) {
        cmdSetScissor(scissor.x, scissor.y, scissor.z, scissor.w);
    }

    /**
     * Disables the scissor by covering everything.
     */
    default void cmdDisableScissor() {
        cmdSetScissor(0, 0, Integer.MAX_VALUE, Integer.MAX_VALUE);
    }

    /**
     * Sets the dynamic viewport and scissor of the bound pipeline to the pixels {@code area}
     * covers.
     * <p>
     * The viewport is flipped vertically (a negative height starting from the bottom edge), so
     * that clip space y points up as in OpenGL and camera projections need no y flip. Flipping
     * y in the projection instead would mirror every triangle, reversing its winding.
     *
     * @param area area to render to
     */
    default void cmdSetViewPort(ViewPortArea area) {
        cmdSetViewport(area.getViewX(), area.getViewY() + area.getViewHeight(), area.getViewWidth(), -area.getViewHeight(),
                area.getMinDepth(), area.getMaxDepth());
        cmdSetScissor((int)area.getViewX(), (int)area.getViewY(), (int)area.getViewWidth(), (int)area.getViewHeight());
    }

    /**
     * Begins rendering to a frame buffer with dynamic rendering.
     *
     * @param fb frame buffer
     * @param loadStore load and store operations of the attachments
     */
    void cmdBeginFrameBufferDynamic(FrameBuffer fb, LoadStorePolicy loadStore);

    /**
     * Ends rendering to the frame buffer most recently begun with
     * {@link #cmdBeginFrameBufferDynamic(FrameBuffer, LoadStorePolicy)}.
     */
    void cmdEndFrameBuffer();

    /**
     * Opens this command buffer for recording. Subsequent {@code cmd*} calls are recorded
     * into it until {@link #endRecording()} is called. Does nothing if already recording.
     *
     * @throws IllegalStateException if this command buffer is currently executing
     */
    void beginRecording();

    /**
     * Closes this command buffer to further recording, after which it may be
     * {@link #submit() submitted}. Does nothing if not currently recording.
     *
     * @throws IllegalStateException if this command buffer is currently executing
     */
    void endRecording();

    /**
     * Registers {@code listener} to be notified when this command buffer is submitted and
     * when it completes on the device.
     *
     * @param listener listener to notify
     */
    void addListener(CommandCycleListener listener);

    /**
     * Registers {@code lifecycle} as about to be accessed by this command buffer with the
     * given {@code access}. Inserts a wait on whatever earlier access it would race with
     * (per {@link ResourceLifecycle}'s read/write rules), and arranges for this command
     * buffer to become the new most recent access once it has actually been submitted, so
     * callers never need to call {@link ResourceLifecycle#awaitPreviousAccesses} or
     * {@link ResourceLifecycle#recordDeviceAccess} themselves.
     * <p>
     * Must be called while recording, before {@link #submit()}.
     *
     * @param lifecycle tracks the resource's accesses and destruction
     * @param access the kind of access this command buffer will perform
     * @param stageMask pipeline stage(s) of this command buffer that perform this access
     */
    void useResource(ResourceLifecycle lifecycle, MemAccess access, Flag<PipelineStage> stageMask);

    /**
     * Submits this command buffer to the device for execution, signaling {@code fence}
     * once it completes.
     *
     * @param fence fence to signal on completion, or null to signal none
     * @throws IllegalStateException if this command buffer is currently executing or recording
     */
    void submit(Fence fence);

    /**
     * Equivalent to {@link #submit(Fence) submit(null)}.
     */
    default void submit() {
        submit(null);
    }

    /**
     * Waits for the last submission to complete.
     *
     * @param millis maximum time to wait, in milliseconds
     */
    void awaitCompletion(long millis);

    /**
     * Resets this command buffer so it can be recorded again, discarding anything
     * previously recorded into it.
     *
     * @throws IllegalStateException if this command buffer is currently executing or recording
     * @throws UnsupportedOperationException if the allocating pool does not support
     * resetting individual command buffers
     */
    void reset();

    /**
     * Arranges for {@code s} to be signaled once this command buffer completes on the
     * device. Must be called before {@link #submit()}.
     *
     * @param s semaphore to signal
     */
    void signal(Semaphore s);

    /**
     * Convenience for {@link #signal(Semaphore)} on a {@link TimelineSemaphore}: increments
     * {@code s}'s target payload, signals it, and returns an event for that payload value,
     * which will be reached once this command buffer completes.
     *
     * @param s timeline semaphore to signal
     * @return event signaled once this command buffer completes
     */
    default TimelineSemaphore.SignalEvent signalEvent(TimelineSemaphore s) {
        s.incrementTargetPayload();
        signal(s);
        return s.createEvent();
    }

    /**
     * Arranges for this command buffer to wait on {@code s} before executing the pipeline
     * stage(s) in {@code stageMask}. Must be called before {@link #submit()}.
     *
     * @param s semaphore to wait on
     * @param stageMask pipeline stage(s) that must wait for {@code s}
     */
    void await(Semaphore s, Flag<PipelineStage> stageMask);

    /**
     * Equivalent to {@link #await(Semaphore, Flag) await(s, PipelineStage.TopOfPipe)},
     * waiting before any work in this command buffer begins.
     *
     * @param s semaphore to wait on
     */
    default void await(Semaphore s) {
        await(s, PipelineStage.TopOfPipe);
    }

    /**
     * Gets the {@link TimelineSemaphore} signaled when this command buffer completes on
     * the device. The same instance is reused across however many times this command
     * buffer is recorded, submitted, and reset; its target payload is incremented on
     * every {@link #submit()}.
     *
     * @return this command buffer's completion signal
     */
    TimelineSemaphore getCompletionSignal();

    /**
     * Returns true if this command buffer is currently open for recording, i.e.
     * {@link #beginRecording()} has been called without a matching {@link #endRecording()}.
     *
     * @return true if recording
     */
    boolean isRecording();

    /**
     * Returns true if this command buffer has been submitted and has not yet completed
     * on the device.
     *
     * @return true if executing
     */
    boolean isExecuting();

    /**
     * Returns the native handle.
     *
     * @return handle
     */
    long getHandle();

}