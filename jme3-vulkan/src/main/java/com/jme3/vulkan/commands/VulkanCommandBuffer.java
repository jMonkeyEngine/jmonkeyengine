package com.jme3.vulkan.commands;

import com.jme3.buffer.BufferCopy;
import com.jme3.buffer.DataBuffer;
import com.jme3.buffer.GpuBuffer;
import com.jme3.commands.CommandBuffer;
import com.jme3.commands.CommandCycleListener;
import com.jme3.commands.CommandPool;
import com.jme3.commands.OpLocation;
import com.jme3.descriptors.DescriptorSet;
import com.jme3.formats.Format;
import com.jme3.image.BufferImageCopy;
import com.jme3.image.GpuImage;
import com.jme3.image.ImageCopy;
import com.jme3.math.ColorRGBA;
import com.jme3.memory.MemAccess;
import com.jme3.mesh.IdxBuffer;
import com.jme3.mesh.Mesh;
import com.jme3.mesh.VertexInput;
import com.jme3.pipeline.Access;
import com.jme3.pipeline.Pipeline;
import com.jme3.pipeline.PipelineStage;
import com.jme3.pipeline.fbo.FrameBuffer;
import com.jme3.pipeline.fbo.LoadStorePolicy;
import com.jme3.pipeline.fbo.RenderTarget;
import com.jme3.shader.ShaderStage;
import com.jme3.sync.Fence;
import com.jme3.sync.Semaphore;
import com.jme3.sync.TimelineSemaphore;
import com.jme3.util.Flag;
import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.util.struct.Struct;
import com.jme3.util.struct.StructArray;
import com.jme3.vulkan.VulkanEnums;
import com.jme3.vulkan.sync.VulkanTimelineSemaphore;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.LongBuffer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Function;
import java.util.logging.Logger;

import static com.jme3.vulkan.VulkanUtils.check;
import static org.lwjgl.vulkan.VK14.*;

/**
 * Vulkan {@link CommandBuffer}, allocated from a {@link VulkanCommandPool}.
 *
 * <p>Each submission signals a timeline semaphore of the buffer, which tells when the submission
 * completes. Resources used by the recorded commands are kept alive until then, and {@link
 * CommandCycleListener}s are notified on a shared notifier thread once it completes. Buffer and
 * image accesses are ordered between submissions with semaphores; barriers within one command
 * buffer must be recorded explicitly.
 */
public class VulkanCommandBuffer implements CommandBuffer {

    private static final Logger LOGGER = Logger.getLogger(VulkanCommandBuffer.class.getName());

    /**
     * Waits for submissions to complete to notify their {@link CommandCycleListener}s. Shared by
     * every command buffer, and only used by submissions that have listeners. Its threads are
     * daemons, so a submission that never completes cannot keep the JVM alive.
     */
    private static final ExecutorService COMPLETION_NOTIFIER = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "Vulkan command completion");
        t.setDaemon(true);
        return t;
    });

    private final VulkanCommandPool pool;
    private final VkCommandBuffer buffer;
    private final Collection<Sync> signals = new ArrayList<>();
    private final Collection<WaitSync> waits = new ArrayList<>();
    private final Collection<PendingAccess> pendingAccess = new ArrayList<>();
    private final Collection<CommandCycleListener> cycleListeners = new ArrayList<>();
    private final TimelineSemaphore completionSignal;
    private TimelineSemaphore.SignalEvent completionEvent;
    private boolean recording = false;
    private Pipeline boundPipeline;
    /**
     * True from submission until the submission is seen to have completed. Only cleared by
     * {@link #isExecuting()}, on the thread using this command buffer.
     */
    private boolean executing = false;

    /**
     * Wraps an allocated command buffer.
     *
     * @param pool pool the buffer was allocated from
     * @param buffer Vulkan command buffer
     */
    public VulkanCommandBuffer(VulkanCommandPool pool, VkCommandBuffer buffer) {
        this.pool = pool;
        this.buffer = buffer;
        this.completionSignal = new VulkanTimelineSemaphore(pool.getDevice());
    }

    /*-----------------*\
    | GRAPHICS COMMANDS |
    \*-----------------*/

    @Override
    public OpLocation cmdCopy(GpuBuffer src, GpuBuffer dst, BufferCopy copy, OpLocation location) {
        if (location == OpLocation.NoOp) {
            return location;
        }
        if (CommandBuffer.isPerformHostBufferCopy(src, dst, location)) {
            // regions are absolute: the caches are shared, so their positions may be anywhere; a
            // copy within one cache selects its destination region in a duplicate
            DataBuffer srcCache = src.cache().mark();
            DataBuffer dstCache = (dst.cache() == srcCache ? srcCache.duplicate() : dst.cache()).mark();
            for (BufferCopy.Region r : copy.getRegions()) {
                srcCache.region(r.getSrcOffset() + src.offset(), r.getSize());
                dstCache.region(r.getDstOffset() + dst.offset(), r.getSize());
                srcCache.copyTo(dstCache);
            }
            srcCache.reset();
            dstCache.reset();
            return OpLocation.Host;
        } else {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                VkBufferCopy.Buffer vkCopy = VkBufferCopy.calloc(copy.getRegions().size(), stack);
                for (BufferCopy.Region r : copy.getRegions()) {
                    vkCopy.get().set(r.getSrcOffset() + src.offset(), r.getDstOffset() + dst.offset(), r.getSize());
                }
                vkCmdCopyBuffer(buffer, src.getHandle(), dst.getHandle(), vkCopy.flip());
            }
            useResource(src.getLifecycle(), MemAccess.Read, PipelineStage.Transfer);
            useResource(dst.getLifecycle(), MemAccess.Write, PipelineStage.Transfer);
            return OpLocation.Device;
        }
    }

    @Override
    public void cmdBufferBarrier(GpuBuffer buffer, Flag<PipelineStage> srcStages,
                                 Flag<Access> srcAccess,
                                 Flag<PipelineStage> dstStages, Flag<Access> dstAccess) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkBufferMemoryBarrier.Buffer barrier = VkBufferMemoryBarrier.calloc(1, stack)
                    .sType$Default()
                    .srcAccessMask(VulkanEnums.instance.getAccessFlag(srcAccess))
                    .dstAccessMask(VulkanEnums.instance.getAccessFlag(dstAccess))
                    .srcQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED)
                    .dstQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED)
                    .buffer(buffer.getHandle())
                    .offset(buffer.offset())
                    .size(buffer.capacity());
            vkCmdPipelineBarrier(this.buffer, VulkanEnums.instance.getPipelineStageFlag(srcStages),
                    VulkanEnums.instance.getPipelineStageFlag(dstStages), 0, null,
                    barrier, null);
        }
    }

    @Override
    public int getQueueFamily() {
        return pool.getQueue().getFamilyIndex();
    }

    @Override
    public void cmdTransitionLayout(GpuImage image, GpuImage.Layout srcLayout, GpuImage.Layout dstLayout,
                                    Flag<PipelineStage> srcStages, Flag<PipelineStage> dstStages,
                                    int srcFamily, int dstFamily) {
        boolean transfer = CommandBuffer.isOwnershipTransfer(srcFamily, dstFamily);
        if (!transfer && srcLayout == dstLayout) {
            return;
        }
        boolean release = false, acquire = false;
        if (transfer) {
            int family = getQueueFamily();
            release = family == srcFamily;
            acquire = family == dstFamily;
            if (!release && !acquire) {
                throw new IllegalArgumentException("Command buffer of queue family " + family
                        + " cannot transfer an image from family " + srcFamily + " to family " + dstFamily + ".");
            }
        }
        // the release makes the owner's accesses available and waits for them, and the acquire
        // makes them visible to the new owner's accesses; the semaphore between the two
        // submissions, which the image's lifecycle inserts, orders the halves
        Flag<PipelineStage> waitStages = acquire ? Flag.of(PipelineStage.TopOfPipe) : srcStages;
        Flag<PipelineStage> blockStages = release ? Flag.of(PipelineStage.BottomOfPipe) : dstStages;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkImageMemoryBarrier.Buffer barrier = VkImageMemoryBarrier.calloc(1, stack)
                .sType$Default()
                .oldLayout(srcLayout.getEnum(VulkanEnums.instance))
                .newLayout(dstLayout.getEnum(VulkanEnums.instance))
                .srcQueueFamilyIndex(transfer ? srcFamily : VK_QUEUE_FAMILY_IGNORED)
                .dstQueueFamilyIndex(transfer ? dstFamily : VK_QUEUE_FAMILY_IGNORED)
                .image(image.getHandle())
                .srcAccessMask(acquire ? 0 : VulkanEnums.instance.getAccessFlag(srcLayout.getAccessHint()))
                .dstAccessMask(release ? 0 : VulkanEnums.instance.getAccessFlag(dstLayout.getAccessHint()));
            barrier.subresourceRange()
                .baseMipLevel(0)
                .levelCount(image.getMipLevels())
                .baseArrayLayer(0)
                .layerCount(image.getArrayLayers())
                .aspectMask(VulkanEnums.instance.getImageAspectFlag(image.getFormat().getAspects().getImageAspect()));
            vkCmdPipelineBarrier(buffer, VulkanEnums.instance.getPipelineStageFlag(waitStages), VulkanEnums.instance.getPipelineStageFlag(blockStages), 0, null, null, barrier);
        }
        useResource(image.getLifecycle(), MemAccess.Write, waitStages.add(blockStages));
    }

    @Override
    public void cmdCopy(GpuImage src, GpuImage dst, ImageCopy copy) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkImageCopy.Buffer imgCopy = VkImageCopy.calloc(copy.getRegions().size(), stack);
            for (ImageCopy.Region r : copy.getRegions()) {
                VkImageCopy c = imgCopy.get();
                c.srcOffset().set(r.getSrcOffset().x, r.getSrcOffset().y, r.getSrcOffset().z);
                c.dstOffset().set(r.getDstOffset().x, r.getDstOffset().y, r.getDstOffset().z);
                c.extent().set(r.getSize().x, r.getSize().y, r.getSize().z);
                c.srcSubresource()
                    .mipLevel(r.getSrcMipLevel())
                    .baseArrayLayer(r.getSrcBaseLayer())
                    .layerCount(r.getLayerCount())
                    .aspectMask(VulkanEnums.instance.getImageAspectFlag(r.getAspects()));
                c.dstSubresource()
                    .mipLevel(r.getDstMipLevel())
                    .baseArrayLayer(r.getDstBaseLayer())
                    .layerCount(r.getLayerCount())
                    .aspectMask(VulkanEnums.instance.getImageAspectFlag(r.getAspects()));
            }
            vkCmdCopyImage(buffer, src.getHandle(), src.getLayout().getEnum(VulkanEnums.instance), dst.getHandle(), dst.getLayout().getEnum(VulkanEnums.instance), imgCopy.flip());
        }
        useResource(src.getLifecycle(), MemAccess.Read, PipelineStage.Transfer);
        useResource(dst.getLifecycle(), MemAccess.Write, PipelineStage.Transfer);
    }

    @Override
    public void cmdResolveMultisampled(GpuImage src, GpuImage dst, ImageCopy copy) {
        if (copy.getRegions().size() != 1) {
            throw new IllegalArgumentException("Copy structure must contain only one copy region.");
        }
        ImageCopy.Region r = copy.getRegions().iterator().next();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkImageResolve.Buffer resolve = VkImageResolve.calloc(1, stack);
            resolve.srcOffset().set(r.getSrcOffset().x, r.getSrcOffset().y, r.getSrcOffset().z);
            resolve.dstOffset().set(r.getDstOffset().x, r.getDstOffset().y, r.getDstOffset().z);
            resolve.extent().set(r.getSize().x, r.getSize().y, r.getSize().z);
            resolve.srcSubresource()
                .mipLevel(r.getSrcMipLevel())
                .baseArrayLayer(r.getSrcBaseLayer())
                .layerCount(r.getLayerCount())
                .aspectMask(VulkanEnums.instance.getImageAspectFlag(r.getAspects()));
            resolve.dstSubresource()
                .mipLevel(r.getDstMipLevel())
                .baseArrayLayer(r.getDstBaseLayer())
                .layerCount(r.getLayerCount())
                .aspectMask(VulkanEnums.instance.getImageAspectFlag(r.getAspects()));
            vkCmdResolveImage(buffer, src.getHandle(), src.getLayout().getEnum(VulkanEnums.instance), dst.getHandle(), dst.getLayout().getEnum(VulkanEnums.instance), resolve);
        }
        useResource(src.getLifecycle(), MemAccess.Read, PipelineStage.Transfer);
        useResource(dst.getLifecycle(), MemAccess.Write, PipelineStage.Transfer);
    }

    @Override
    public void cmdGenerateMipmaps(GpuImage image) {
        if (!image.isMipmapGenerationSupported()) {
            throw new IllegalArgumentException("The device cannot generate the mip levels of " + image + ".");
        }
        GpuImage.Layout layout = image.getLayout();
        if (layout == GpuImage.Layout.Undefined || layout == GpuImage.Layout.PreInitialized) {
            throw new IllegalStateException("Mip levels can only be generated from defined contents.");
        }
        int levels = image.getMipLevels();
        if (levels <= 1) {
            return;
        }
        int layers = image.getArrayLayers();
        int aspect = VulkanEnums.instance.getImageAspectFlag(image.getFormat().getAspects().getImageAspect());
        boolean volume = image.getType() == GpuImage.Type.ThreeDimensional;
        int layoutStages = stagesOf(layout), layoutAccess = accessOf(layout);
        int transferRead = VK_ACCESS_TRANSFER_READ_BIT, transferWrite = VK_ACCESS_TRANSFER_WRITE_BIT;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            // level 0 is the source of level 1; the others are overwritten, so their contents
            // need not be kept, but accesses of them in the image's layout must finish first
            levelBarrier(stack, image, 0, 1, layout.getEnum(VulkanEnums.instance), VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,
                    layoutAccess, transferRead, layoutStages, VK_PIPELINE_STAGE_TRANSFER_BIT, aspect);
            levelBarrier(stack, image, 1, levels - 1, VK_IMAGE_LAYOUT_UNDEFINED, VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL,
                    0, transferWrite, layoutStages, VK_PIPELINE_STAGE_TRANSFER_BIT, aspect);
            int w = image.getSize().x, h = image.getSize().y, d = volume ? image.getSize().z : 1;
            VkImageBlit.Buffer blit = VkImageBlit.calloc(1, stack);
            for (int level = 1; level < levels; level++) {
                int nw = Math.max(1, w / 2), nh = Math.max(1, h / 2), nd = Math.max(1, d / 2);
                blit.srcOffsets(0).set(0, 0, 0);
                blit.srcOffsets(1).set(w, h, d);
                blit.srcSubresource().aspectMask(aspect).mipLevel(level - 1).baseArrayLayer(0).layerCount(layers);
                blit.dstOffsets(0).set(0, 0, 0);
                blit.dstOffsets(1).set(nw, nh, nd);
                blit.dstSubresource().aspectMask(aspect).mipLevel(level).baseArrayLayer(0).layerCount(layers);
                vkCmdBlitImage(buffer, image.getHandle(), VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,
                        image.getHandle(), VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL, blit, VK_FILTER_LINEAR);
                // the level just written is the source of the next
                levelBarrier(stack, image, level, 1, VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL, VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL,
                        transferWrite, transferRead, VK_PIPELINE_STAGE_TRANSFER_BIT, VK_PIPELINE_STAGE_TRANSFER_BIT, aspect);
                w = nw;
                h = nh;
                d = nd;
            }
            // every level returns to the layout the image is tracked in
            levelBarrier(stack, image, 0, levels, VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL, layout.getEnum(VulkanEnums.instance),
                    transferRead | transferWrite, layoutAccess, VK_PIPELINE_STAGE_TRANSFER_BIT, layoutStages, aspect);
        }
        useResource(image.getLifecycle(), MemAccess.ReadWrite, PipelineStage.Transfer);
    }

    private void levelBarrier(MemoryStack stack, GpuImage image, int baseLevel, int levelCount, int oldLayout,
                              int newLayout, int srcAccess, int dstAccess, int srcStages, int dstStages, int aspect) {
        VkImageMemoryBarrier.Buffer barrier = VkImageMemoryBarrier.calloc(1, stack)
                .sType$Default()
                .oldLayout(oldLayout)
                .newLayout(newLayout)
                .srcQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED)
                .dstQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED)
                .image(image.getHandle())
                .srcAccessMask(srcAccess)
                .dstAccessMask(dstAccess);
        barrier.subresourceRange()
                .baseMipLevel(baseLevel)
                .levelCount(levelCount)
                .baseArrayLayer(0)
                .layerCount(image.getArrayLayers())
                .aspectMask(aspect);
        vkCmdPipelineBarrier(buffer, srcStages, dstStages, 0, null, null, barrier);
    }

    /**
     * @return the stages images in {@code layout} are accessed in, or every stage if the layout
     *         does not say
     */
    private static int stagesOf(GpuImage.Layout layout) {
        int stages = VulkanEnums.instance.getPipelineStageFlag(layout.getStageHint());
        return stages != 0 ? stages : VK_PIPELINE_STAGE_ALL_COMMANDS_BIT;
    }

    /**
     * @return the accesses of images in {@code layout}, or any memory access if the layout does
     *         not say
     */
    private static int accessOf(GpuImage.Layout layout) {
        int access = VulkanEnums.instance.getAccessFlag(layout.getAccessHint());
        return access != 0 ? access : VK_ACCESS_MEMORY_READ_BIT | VK_ACCESS_MEMORY_WRITE_BIT;
    }

    private VkBufferImageCopy.Buffer populateBufferImageCopyInfo(MemoryStack stack, int bufferOffset, BufferImageCopy copy) {
        VkBufferImageCopy.Buffer bufImgCopy = VkBufferImageCopy.calloc(copy.getRegions().size(), stack);
        for (BufferImageCopy.Region r : copy.getRegions()) {
            VkBufferImageCopy c = bufImgCopy.get();
            c.bufferRowLength(r.getBufferTexels().x)
                    .bufferImageHeight(r.getBufferTexels().y)
                    .bufferOffset(bufferOffset + r.getBufferOffset());
            c.imageOffset().set(r.getImageOffset().x, r.getImageOffset().y, r.getImageOffset().z);
            c.imageExtent().set(r.getImageSize().x, r.getImageSize().y, r.getImageSize().z);
            c.imageSubresource()
                .mipLevel(r.getImageMipLevel())
                .baseArrayLayer(r.getImageBaseLayer())
                .layerCount(r.getImageLayerCount())
                .aspectMask(VulkanEnums.instance.getImageAspectFlag(r.getAspects()));
        }
        return bufImgCopy.flip();
    }

    @Override
    public void cmdCopy(GpuBuffer src, GpuImage dst, BufferImageCopy copy) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            vkCmdCopyBufferToImage(buffer, src.getHandle(), dst.getHandle(), dst.getLayout().getEnum(VulkanEnums.instance),
                    populateBufferImageCopyInfo(stack, src.offset(), copy));
        }
        useResource(src.getLifecycle(), MemAccess.Read, PipelineStage.Transfer);
        useResource(dst.getLifecycle(), MemAccess.Write, PipelineStage.Transfer);
    }

    @Override
    public void cmdCopy(GpuImage src, GpuBuffer dst, BufferImageCopy copy) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            vkCmdCopyImageToBuffer(buffer, src.getHandle(), src.getLayout().getEnum(VulkanEnums.instance), dst.getHandle(),
                    populateBufferImageCopyInfo(stack, dst.offset(), copy));
        }
        useResource(src.getLifecycle(), MemAccess.Read, PipelineStage.Transfer);
        useResource(dst.getLifecycle(), MemAccess.Write, PipelineStage.Transfer);
    }

    @Override
    public void cmdBindPipeline(Pipeline pipeline) {
        // keeps the pipeline (and its layout) from being destroyed while this command buffer may use it
        if (boundPipeline != pipeline) {
            useResource(pipeline.getLifecycle(), MemAccess.Read, PipelineStage.AllCommands);
            vkCmdBindPipeline(buffer, pipeline.getBindPoint().getEnum(VulkanEnums.instance), pipeline.getHandle());
            boundPipeline = pipeline;
        }
    }

    @Override
    public void cmdBindDescriptors(DescriptorSet... sets) {
        if (boundPipeline == null) {
            throw new IllegalStateException("No pipeline bound to bind descriptor sets against.");
        }
        int offsetCount = 0;
        for (DescriptorSet s : sets) {
            if (s != null) {
                offsetCount += s.getDynamicOffsetCount();
            }
        }
        // the offsets are taken now, as the sets may be shifted again for later draws
        int[] offsets = new int[offsetCount];
        try (MemoryStack stack = MemoryStack.stackPush()) {
            LongBuffer handles = stack.mallocLong(sets.length);
            IntBuffer dynamicOffsets = offsetCount > 0 ? stack.mallocInt(offsetCount) : null;
            // each run of consecutive non-null sets is bound with one call, with the dynamic
            // offsets of its sets in set order
            for (int i = 0; i < sets.length;) {
                if (sets[i] == null) {
                    i++;
                    continue;
                }
                int first = i, runOffsets = 0;
                handles.clear();
                for (; i < sets.length && sets[i] != null; i++) {
                    handles.put(sets[i].getHandle());
                    sets[i].getDynamicOffsets(offsets, runOffsets);
                    runOffsets += sets[i].getDynamicOffsetCount();
                }
                IntBuffer runBuffer = null;
                if (runOffsets > 0) {
                    dynamicOffsets.clear();
                    dynamicOffsets.put(offsets, 0, runOffsets).flip();
                    runBuffer = dynamicOffsets;
                }
                vkCmdBindDescriptorSets(buffer, boundPipeline.getBindPoint().getEnum(VulkanEnums.instance),
                        boundPipeline.getLayout().getHandle(), first, handles.flip(), runBuffer);
            }
        }
    }

    @Override
    public void cmdPushConstants(Flag<ShaderStage> stages, int offset, ByteBuffer data) {
        if (boundPipeline == null) {
            throw new IllegalStateException("No pipeline bound to push constants to.");
        }
        if (stages.bits() == 0) {
            throw new IllegalArgumentException("Push constants must be visible to at least one stage.");
        }
        if ((offset & 3) != 0 || (data.remaining() & 3) != 0) {
            throw new IllegalArgumentException("Push constant offset (" + offset + ") and size ("
                    + data.remaining() + ") must be multiples of 4.");
        }
        if (!data.isDirect()) {
            throw new IllegalArgumentException("Push constant data must be a direct buffer.");
        }
        vkCmdPushConstants(buffer, boundPipeline.getLayout().getHandle(), VulkanEnums.instance.getShaderStageFlag(stages), offset, data);
    }

    @Override
    public void cmdBindVertices(Mesh mesh, Function<String, Integer> attributeLocation, Map<Integer, Format> nullFormats, GpuBuffer nullBuffer) {
        List<StructArray<? extends Struct>> bound = VertexInput.getReferencedBuffers(attributeLocation, nullFormats, mesh);
        if (bound.isEmpty()) return;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            LongBuffer handles = stack.mallocLong(bound.size());
            LongBuffer offsets = stack.mallocLong(bound.size());
            for (StructArray<?> a : bound) {
                if (a == null) {
                    // the null binding: every attribute reads offset zero with zero stride
                    if (nullBuffer == null) {
                        throw new IllegalArgumentException("Mesh lacks attributes the shader reads, but no null buffer was given.");
                    }
                    useResource(nullBuffer.getLifecycle(), MemAccess.Read, PipelineStage.VertexInput);
                    handles.put(nullBuffer.getHandle());
                    offsets.put(nullBuffer.offset());
                    continue;
                }
                useResource(a.getBuffer().getLifecycle(), MemAccess.Read, PipelineStage.VertexInput);
                handles.put(a.getBuffer().getHandle());
                offsets.put(a.absoluteOffset());
            }
            vkCmdBindVertexBuffers(buffer, 0, handles.flip(), offsets.flip());
        }
    }

    @Override
    public void cmdDraw(Mesh mesh) {
        cmdDraw(mesh, mesh.getInstanceBuffers().isEmpty() ? 1 : mesh.getInstanceCount());
    }

    @Override
    public void cmdDraw(Mesh mesh, int instances) {
        cmdDraw(mesh, 0, instances);
    }

    @Override
    public void cmdDraw(Mesh mesh, int lod, int instances) {
        IdxBuffer idx = mesh.getIndexBuffer();
        if (idx != null) {
            // checked before recording, since a bad range would only fail on the GPU
            int count = idx.getIndexCount(lod);
            int first = idx.getFirstIndex(lod);
            GpuBuffer b = idx.getBuffer();
            useResource(b.getLifecycle(), MemAccess.Read, PipelineStage.VertexInput);
            vkCmdBindIndexBuffer(buffer, b.getHandle(), b.offset(), idx.getIndexType().getEnum(VulkanEnums.instance));
            vkCmdDrawIndexed(buffer, count, instances, first, 0, 0);
        } else {
            vkCmdDraw(buffer, mesh.getVertexCount(), instances, 0, 0);
        }
    }

    @Override
    public void cmdDraw(int vertexCount, int instanceCount) {
        vkCmdDraw(buffer, vertexCount, instanceCount, 0, 0);
    }

    @Override
    public void cmdSetViewport(float x, float y, float width, float height, float minDepth, float maxDepth) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkViewport.Buffer vp = VkViewport.calloc(1, stack)
                    .x(x).y(y).width(width).height(height)
                    .minDepth(minDepth).maxDepth(maxDepth);
            vkCmdSetViewport(buffer, 0, vp);
        }
    }

    @Override
    public void cmdSetScissor(int x, int y, int width, int height) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkRect2D.Buffer scissor = VkRect2D.calloc(1, stack);
            scissor.offset().set(x, y);
            scissor.extent().set(width, height);
            vkCmdSetScissor(buffer, 0, scissor);
        }
    }

    @Override
    public void cmdSetDepthBias(float constantFactor, float clamp, float slopeFactor) {
        vkCmdSetDepthBias(buffer, constantFactor, clamp, slopeFactor);
    }

    @Override
    public void cmdEndFrameBuffer() {
        vkCmdEndRendering(buffer);
    }

    @Override
    public void cmdBeginFrameBufferDynamic(FrameBuffer fb, LoadStorePolicy loadStore) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkRenderingInfo render = VkRenderingInfo.calloc(stack)
                    .sType(VK_STRUCTURE_TYPE_RENDERING_INFO)
                    .layerCount(1)
                    .flags(0);
            int w = Integer.MAX_VALUE;
            int h = Integer.MAX_VALUE;
            if (fb.getNumColorTargets() > 0) {
                VkRenderingAttachmentInfo.Buffer colors = VkRenderingAttachmentInfo.calloc(fb.getNumColorTargets(), stack);
                for (RenderTarget t : fb.getColorTargets()) {
                    if (t == null) {
                        throw new NullPointerException("Color target not defined.");
                    }
                    populateFboAttachment(colors.get().sType$Default(), loadStore.getColorLoad(), loadStore.getColorStore(), t);
                    t.transitionLayout(this);
                    w = Math.min(w, t.getView().getImage().getSize().x);
                    h = Math.min(h, t.getView().getImage().getSize().y);
                }
                render.pColorAttachments(colors.flip());
            }
            if (fb.getDepthStencilTarget() != null) {
                VkRenderingAttachmentInfo att = populateFboAttachment(VkRenderingAttachmentInfo.calloc(stack).sType$Default(),
                        loadStore.getDepthLoad(), loadStore.getDepthStore(), fb.getDepthStencilTarget());
                render.pDepthAttachment(att);
                if (fb.getDepthStencilTarget().getView().getAspects().contains(GpuImage.Aspect.Stencil)) {
                    render.pStencilAttachment(att);
                }
                fb.getDepthStencilTarget().transitionLayout(this);
                w = Math.min(w, fb.getDepthStencilTarget().getView().getImage().getSize().x);
                h = Math.min(h, fb.getDepthStencilTarget().getView().getImage().getSize().y);
            }
            render.renderArea().offset().set(0, 0);
            render.renderArea().extent().set(w, h);
            vkCmdBeginRendering(buffer, render);
        }
    }

    private static VkRenderingAttachmentInfo populateFboAttachment(VkRenderingAttachmentInfo attachment, GpuImage.Load load, GpuImage.Store store, RenderTarget target) {
        attachment.imageView(target.getView().getHandle()).imageLayout(target.getLayout().getEnum(VulkanEnums.instance));
        attachment.loadOp(load.getEnum(VulkanEnums.instance)).storeOp(store.getEnum(VulkanEnums.instance));
        if (target.getAspects().containsAny(GpuImage.Aspect.Color)) {
            ColorRGBA clear = target.getClearColor();
            attachment.clearValue().color().float32().put(clear.r).put(clear.g).put(clear.b).put(clear.a).flip();
        }
        if (target.getAspects().containsAny(GpuImage.Aspect.DepthStencil)) {
            attachment.clearValue().depthStencil().set(target.getClearDepth(), target.getClearStencil());
        }
        return attachment;
    }

    /*-------------------------*\
    | COMMAND BUFFER MANAGEMENT |
    \*-------------------------*/

    @Override
    public void beginRecording() {
        if (isExecuting()) {
            throw new IllegalStateException("Buffer is executing.");
        }
        if (recording) {
            return;
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkCommandBufferBeginInfo begin = VkCommandBufferBeginInfo.calloc(stack)
                    .sType(VK_STRUCTURE_TYPE_COMMAND_BUFFER_BEGIN_INFO);
            check(vkBeginCommandBuffer(buffer, begin), "Failed to begin command buffer");
            recording = true;
            boundPipeline = null;
        }
    }

    @Override
    public void endRecording() {
        if (isExecuting()) {
            throw new IllegalStateException("Buffer is executing.");
        }
        if (!recording) {
            return;
        }
        check(vkEndCommandBuffer(buffer), "Failed to end command buffer");
        recording = false;
    }

    @Override
    public void useResource(ResourceLifecycle lifecycle, MemAccess access, Flag<PipelineStage> stageMask) {
        if (isExecuting()) {
            throw new IllegalStateException("Buffer is executing.");
        }
        lifecycle.awaitPreviousAccesses(this, access, stageMask);
        pendingAccess.add(new PendingAccess(lifecycle, access));
    }

    @Override
    public void addListener(CommandCycleListener listener) {
        if (isExecuting()) {
            throw new IllegalStateException("Buffer is executing.");
        }
        cycleListeners.add(listener);
    }

    @Override
    public void submit() {
        submit(null);
    }

    @Override
    public void submit(Fence fence) {
        if (isExecuting()) {
            throw new IllegalStateException("Buffer is executing.");
        }
        if (recording) {
            throw new IllegalStateException("Buffer is recording.");
        }
        cycleListeners.forEach(CommandCycleListener::onCmdSubmit);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkSubmitInfo.Buffer submit = VkSubmitInfo.calloc(1, stack);
            populateSubmitInfo(stack, submit.get());
            pool.getQueue().submit(submit.flip(), fence);
        } finally {
            // the semaphores are consumed by this submission, whether or not it succeeded
            signals.clear();
            waits.clear();
        }
        for (PendingAccess p : pendingAccess) {
            p.record(this);
        }
        pendingAccess.clear();
        executing = true;
        completionEvent = completionSignal.createEvent();
        if (!cycleListeners.isEmpty()) {
            // handed off as a copy, so this buffer can be reset and reused while the listeners wait
            List<CommandCycleListener> listeners = new ArrayList<>(cycleListeners);
            cycleListeners.clear();
            TimelineSemaphore.SignalEvent event = completionEvent;
            COMPLETION_NOTIFIER.execute(() -> notifyCompletion(event, listeners));
        }
    }

    @Override
    public void awaitCompletion(long millis) {
        completionEvent.awaitSignal(millis);
    }

    /**
     * Fills a submit info with the buffer, its waits and its signals, including the completion
     * signal.
     *
     * @param stack memory stack to allocate on
     * @param info submit info to fill
     * @return {@code info}
     */
    protected VkSubmitInfo populateSubmitInfo(MemoryStack stack, VkSubmitInfo info) {
        VkTimelineSemaphoreSubmitInfo timelineSubmit = VkTimelineSemaphoreSubmitInfo.calloc(stack).sType$Default();
        info.sType$Default().pCommandBuffers(stack.pointers(buffer)).pNext(timelineSubmit);
        signal(completionSignal.incrementTargetPayload());
        if (!signals.isEmpty()) { // technically always true
            LongBuffer signalBuf = stack.mallocLong(signals.size());
            LongBuffer payloadBuf = stack.mallocLong(signals.size());
            for (Sync s : signals) {
                signalBuf.put(s.semaphore.getSemaphoreObject());
                payloadBuf.put(s.payload);
            }
            info.pSignalSemaphores(signalBuf.flip());
            timelineSubmit.pSignalSemaphoreValues(payloadBuf.flip());
        }
        if (!waits.isEmpty()) {
            LongBuffer waitBuf = stack.mallocLong(waits.size());
            IntBuffer dstStages = stack.mallocInt(waits.size());
            LongBuffer payloadBuf = stack.mallocLong(waits.size());
            for (WaitSync w : waits) {
                waitBuf.put(w.semaphore.getSemaphoreObject());
                dstStages.put(VulkanEnums.instance.getPipelineStageFlag(w.stageMask));
                payloadBuf.put(w.payload);
            }
            info.waitSemaphoreCount(waits.size())
                    .pWaitSemaphores(waitBuf.flip())
                    .pWaitDstStageMask(dstStages.flip());
            timelineSubmit.pWaitSemaphoreValues(payloadBuf.flip());
        }
        return info;
    }

    /**
     * Waits on a {@link #COMPLETION_NOTIFIER} thread for a submission to complete, then notifies
     * its listeners there.
     */
    private static void notifyCompletion(TimelineSemaphore.SignalEvent event, List<CommandCycleListener> listeners) {
        try {
            event.awaitSignal(Long.MAX_VALUE); // effectively unbounded
        } catch (RuntimeException e) {
            LOGGER.log(java.util.logging.Level.SEVERE, "Failed to wait for command buffer completion; listeners are not notified.", e);
            return;
        }
        for (CommandCycleListener l : listeners) {
            try {
                l.onCmdComplete();
            } catch (RuntimeException e) {
                LOGGER.log(java.util.logging.Level.SEVERE, "Command cycle listener failed.", e);
            }
        }
    }

    @Override
    public void reset() {
        if (isExecuting()) {
            throw new IllegalStateException("Buffer is executing.");
        }
        if (recording) {
            throw new IllegalStateException("Buffer is recording.");
        }
        if (!pool.getFlags().contains(CommandPool.Create.ResetCommandBuffer)) {
            throw new UnsupportedOperationException("Reseting is not supported by the allocating pool.");
        }
        pendingAccess.clear();
        signals.clear();
        waits.clear();
        vkResetCommandBuffer(buffer, 0);
    }

    @Override
    public void signal(Semaphore s) {
        signals.add(new Sync(s));
    }

    @Override
    public TimelineSemaphore.SignalEvent signalEvent(TimelineSemaphore s) {
        s.incrementTargetPayload();
        signals.add(new Sync(s));
        return s.createEvent();
    }

    @Override
    public void await(Semaphore s, Flag<PipelineStage> stageMask) {
        waits.add(new WaitSync(s, stageMask));
    }

    @Override
    public void await(Semaphore s) {
        await(s, PipelineStage.TopOfPipe);
    }

    /**
     * Blocks until this command buffer's {@link CommandQueue} is {@link CommandQueue#waitIdle() idle}.
     * It is recommended to use {@link Fence fences} or {@link TimelineSemaphore timeline
     * semaphores} instead, as this method is usually results in pipeline stalls.
     */
    public void queueWaitIdle() {
        pool.getQueue().waitIdle();
    }

    /**
     * Gets the {@link CommandPool} that created this command buffer.
     *
     * @return command pool
     */
    public VulkanCommandPool getPool() {
        return pool;
    }

    /**
     * Gets the native {@link VkCommandBuffer} handle.
     *
     * @return command buffer handle
     */
    public VkCommandBuffer getBuffer() {
        return buffer;
    }

    @Override
    public TimelineSemaphore getCompletionSignal() {
        return completionSignal;
    }

    @Override
    public boolean isRecording() {
        return recording;
    }

    @Override
    public boolean isExecuting() {
        if (executing && completionEvent.signaled()) {
            executing = false;
        }
        return executing;
    }

    @Override
    public long getHandle() {
        return buffer.address();
    }

    private static class Sync {

        public final Semaphore semaphore;
        public final long payload; // store the current payload in case it changes

        public Sync(Semaphore semaphore) {
            this.semaphore = semaphore;
            this.payload = semaphore.getTargetPayload();
        }

    }

    private static class WaitSync extends Sync {

        public final Flag<PipelineStage> stageMask;

        public WaitSync(Semaphore semaphore, Flag<PipelineStage> stageMask) {
            super(semaphore);
            this.stageMask = stageMask;
        }

    }

    private static class PendingAccess {

        public final ResourceLifecycle lifecycle;
        public final MemAccess access;

        public PendingAccess(ResourceLifecycle lifecycle, MemAccess access) {
            this.lifecycle = lifecycle;
            this.access = access;
        }

        public void record(CommandBuffer cmd) {
            lifecycle.recordDeviceAccess(cmd, access);
        }

    }

}

