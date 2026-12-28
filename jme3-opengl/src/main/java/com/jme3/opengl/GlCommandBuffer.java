package com.jme3.opengl;

import com.jme3.commands.CommandPool;
import com.jme3.descriptors.DescriptorType;
import com.jme3.math.ColorRGBA;
import com.jme3.math.IntVector;
import com.jme3.mesh.Mesh;
import com.jme3.pipeline.*;
import com.jme3.image.Texture;
import com.jme3.util.destruction.Destructable;
import com.jme3.util.destruction.Destructor;
import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.util.struct.Struct;
import com.jme3.util.struct.StructArray;
import com.jme3.buffer.BufferCopy;
import com.jme3.buffer.DataBuffer;
import com.jme3.buffer.GpuBuffer;
import com.jme3.mesh.IdxBuffer;
import com.jme3.image.BufferImageCopy;
import com.jme3.commands.CommandBuffer;
import com.jme3.commands.CommandCycleListener;
import com.jme3.image.ImageCopy;
import com.jme3.commands.OpLocation;
import com.jme3.descriptors.BufferArtifact;
import com.jme3.descriptors.DescriptorSet;
import com.jme3.descriptors.ImageArtifact;
import com.jme3.formats.Format;
import com.jme3.image.GpuImage;
import com.jme3.image.ImageView;
import com.jme3.image.Sampler;
import com.jme3.material.PipelineKey;
import com.jme3.shader.ShaderStage;
import com.jme3.mesh.InputRate;
import com.jme3.memory.MemAccess;
import com.jme3.pipeline.graphics.DepthTest;
import com.jme3.pipeline.graphics.StencilTest;
import com.jme3.pipeline.fbo.FrameBuffer;
import com.jme3.pipeline.fbo.LoadStorePolicy;
import com.jme3.pipeline.fbo.RenderTarget;
import com.jme3.pipeline.graphics.ColorBlendAttachment;
import com.jme3.mesh.VertexInput;
import com.jme3.sync.Fence;
import com.jme3.sync.Semaphore;
import com.jme3.sync.TimelineSemaphore;
import com.jme3.util.Flag;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.*;
import java.util.function.Function;
import java.util.logging.Logger;

import static org.lwjgl.opengl.GL45.*;

/**
 * {@link CommandBuffer} of an OpenGL engine, the port of the drawing half of {@code GLRenderer}.
 * <p>
 * OpenGL has no command buffers, so commands are recorded as operations that issue their OpenGL
 * commands when the buffer is {@link #submit(Fence) submitted}, which must happen on the engine's
 * thread. Pipeline state, descriptor sets, push constants and vertex buffers are applied for each
 * draw, through a {@link GlState} that skips redundant changes. The OpenGL driver orders the
 * commands of a submission after those of earlier submissions, so a submission is complete, as
 * far as the engine's synchronization is concerned, as soon as it has issued its commands.
 * <p>
 * Each mode of OpenGL rendering has a subclass that implements what the modes do differently:
 * binding descriptors, applying sampler state, copying buffers, clearing attachments, primitive
 * restart and vertex array objects.
 */
public abstract class GlCommandBuffer implements CommandBuffer {

    private static final Logger LOGGER = Logger.getLogger(GlCommandBuffer.class.getName());
    private static boolean warnedWait = false;

    /**
     * Recorded operation.
     */
    protected interface Op {
        /**
         * Issues the operation to OpenGL.
         */
        void run();
    }

    /**
     * Vertex buffer bound to a binding.
     */
    protected static final class VertexBuffer {

        final GlBuffer buffer;
        final long offset;
        /** True for the null buffer, which attributes read with zero stride. */
        final boolean nullBuffer;

        VertexBuffer(GlBuffer buffer, long offset, boolean nullBuffer) {
            this.buffer = buffer;
            this.offset = offset;
            this.nullBuffer = nullBuffer;
        }

    }

    /** Pool the buffer was allocated from. */
    protected final GlCommandPool pool;
    /** Engine the buffer records for. */
    protected final GlEngine engine;
    /** Capabilities of the engine's context. */
    protected final GlCaps caps;
    /** Tracked context state, which skips redundant changes. */
    protected final GlState state;
    private final List<Op> ops = new ArrayList<>();
    private final List<Semaphore> signals = new ArrayList<>();
    private final List<Long> signalPayloads = new ArrayList<>();
    private final List<Semaphore> waits = new ArrayList<>();
    private final List<Long> waitPayloads = new ArrayList<>();
    private final List<ResourceLifecycle> pendingLifecycles = new ArrayList<>();
    private final List<MemAccess> pendingAccesses = new ArrayList<>();
    private final List<CommandCycleListener> listeners = new ArrayList<>();
    private final GlTimelineSemaphore completion;
    private TimelineSemaphore.SignalEvent completionEvent;
    private boolean recording = false;
    private boolean pipelineBoundWhileRecording = false;

    // state while executing
    /** Pipeline bound while executing. */
    protected GlPipeline pipeline;
    /** Program of the bound pipeline. */
    protected GlProgram program;
    /** Descriptor sets bound while executing, by set index. */
    protected final List<GlDescriptorSet> sets = new ArrayList<>();
    // dynamic offsets of each bound set, taken when it was bound
    /** Dynamic offsets of each bound set, taken when it was bound. */
    protected final List<int[]> setOffsets = new ArrayList<>();
    /** Vertex buffers bound while executing, by binding. */
    protected final List<VertexBuffer> vertexBuffers = new ArrayList<>();
    /** Push constant data, uploaded to the program before draws. */
    protected final ByteBuffer pushData = MemoryUtil.memCalloc(256);
    /** Incremented each time {@link #pushData} changes. */
    protected long pushVersion = 0;
    /** Whether storage buffers are bound for the current draw. */
    protected boolean storageBound = false;
    /** Storage buffers bound for the current draw. */
    protected final List<GlBuffer> storageBuffers = new ArrayList<>();
    private float vpX, vpY, vpW, vpH = -1f, vpMin = 0f, vpMax = 1f;
    private boolean viewportSet = false;
    private int scX, scY, scW = Integer.MAX_VALUE, scH = Integer.MAX_VALUE;
    private float biasConstant, biasClamp, biasSlope;
    private GlPipeline appliedPipeline;
    private boolean appliedFlip;
    private final Set<Integer> enabledAttribs = new HashSet<>();
    private Object vertexSignature;
    private List<GlFramebuffers.Tex> currentColors = Collections.emptyList();
    private GlFramebuffers.Tex currentDepth;
    private int currentDepthPoint;
    private LoadStorePolicy currentPolicy;

    /**
     * Creates a command buffer.
     *
     * @param pool pool the buffer is allocated from
     */
    protected GlCommandBuffer(GlCommandPool pool) {
        this.pool = pool;
        this.engine = pool.getEngine();
        this.caps = engine.getCaps();
        this.state = engine.getState();
        this.completion = new GlTimelineSemaphore(engine, 0L);
        ByteBuffer p = pushData;
        // the push constant buffer is freed once the command buffer is unreachable
        Destructor.run(this, () -> MemoryUtil.memFree(p));
    }

    private void record(Op op) {
        if (!recording) {
            throw new IllegalStateException("Buffer is not recording.");
        }
        ops.add(op);
    }

    /**
     * Finds the engine buffer holding a buffer.
     *
     * @param b buffer of the engine, or a buffer within one
     * @return the engine buffer holding {@code b}
     */
    protected GlBuffer glBuffer(GpuBuffer b) {
        if (b instanceof GlBuffer) {
            return (GlBuffer)b;
        }
        GlBuffer g = engine.findBuffer(b.getHandle());
        if (g == null) {
            throw new IllegalArgumentException("Buffer " + b + " is not a buffer of this OpenGL engine.");
        }
        return g;
    }

    /*-----------------*\
    | GRAPHICS COMMANDS |
    \*-----------------*/

    /**
     * Records nothing: OpenGL orders buffer copies against the commands after them itself.
     */
    @Override
    public void cmdBufferBarrier(GpuBuffer buffer, Flag<PipelineStage> srcStages,
                                 Flag<Access> srcAccess,
                                 Flag<PipelineStage> dstStages, Flag<Access> dstAccess) {}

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
        }
        GlBuffer s = glBuffer(src), d = glBuffer(dst);
        int so = src.offset(), dO = dst.offset();
        List<BufferCopy.Region> regions = new ArrayList<>(copy.getRegions());
        record(() -> {
            s.sync();
            d.sync();
            for (BufferCopy.Region r : regions) {
                copyBuffer(s, so + r.getSrcOffset(), d, dO + r.getDstOffset(), r.getSize());
            }
        });
        useResource(src.getLifecycle(), MemAccess.Read, PipelineStage.Transfer);
        useResource(dst.getLifecycle(), MemAccess.Write, PipelineStage.Transfer);
        return OpLocation.Device;
    }

    @Override
    public void cmdCopy(GpuImage src, GpuImage dst, ImageCopy copy) {
        List<ImageCopy.Region> regions = new ArrayList<>(copy.getRegions());
        record(() -> copyImage(src, dst, regions, false));
        useResource(src.getLifecycle(), MemAccess.Read, PipelineStage.Transfer);
        useResource(dst.getLifecycle(), MemAccess.Write, PipelineStage.Transfer);
    }

    @Override
    public void cmdResolveMultisampled(GpuImage src, GpuImage dst, ImageCopy copy) {
        if (copy.getRegions().size() != 1) {
            throw new IllegalArgumentException("Copy structure must contain only one copy region.");
        }
        List<ImageCopy.Region> regions = new ArrayList<>(copy.getRegions());
        record(() -> copyImage(src, dst, regions, true));
        useResource(src.getLifecycle(), MemAccess.Read, PipelineStage.Transfer);
        useResource(dst.getLifecycle(), MemAccess.Write, PipelineStage.Transfer);
    }

    @Override
    public void cmdCopy(GpuBuffer src, GpuImage dst, BufferImageCopy copy) {
        GlBuffer s = glBuffer(src);
        int base = src.offset();
        List<BufferImageCopy.Region> regions = new ArrayList<>(copy.getRegions());
        record(() -> uploadImage(s, base, dst, regions));
        useResource(src.getLifecycle(), MemAccess.Read, PipelineStage.Transfer);
        useResource(dst.getLifecycle(), MemAccess.Write, PipelineStage.Transfer);
    }

    @Override
    public void cmdCopy(GpuImage src, GpuBuffer dst, BufferImageCopy copy) {
        GlBuffer d = glBuffer(dst);
        int base = dst.offset();
        List<BufferImageCopy.Region> regions = new ArrayList<>(copy.getRegions());
        record(() -> downloadImage(src, d, base, regions));
        useResource(src.getLifecycle(), MemAccess.Read, PipelineStage.Transfer);
        useResource(dst.getLifecycle(), MemAccess.Write, PipelineStage.Transfer);
    }

    /**
     * OpenGL emulates a single queue family, {@link GlEngine#QUEUE_FAMILY}, so images never
     * change owner, and only the layout transition is recorded.
     *
     * @throws IllegalArgumentException if ownership is transferred, which takes a family
     *                                  other than OpenGL's
     */
    @Override
    public void cmdTransitionLayout(GpuImage image, GpuImage.Layout srcLayout, GpuImage.Layout dstLayout,
                                    Flag<PipelineStage> srcStages, Flag<PipelineStage> dstStages,
                                    int srcFamily, int dstFamily) {
        if (CommandBuffer.isOwnershipTransfer(srcFamily, dstFamily)) {
            throw new IllegalArgumentException("OpenGL has a single queue family, " + GlEngine.QUEUE_FAMILY
                    + ", so images cannot be transferred from family " + srcFamily + " to family " + dstFamily + ".");
        }
        if (srcLayout == dstLayout) {
            return;
        }
        // OpenGL orders texture and framebuffer accesses itself; only shader image and storage
        // accesses, which images in the general layout take part in, need an explicit barrier
        if (caps.imageLoadStore && (srcLayout == GpuImage.Layout.General || dstLayout == GpuImage.Layout.General)) {
            record(() -> glMemoryBarrier(GL_ALL_BARRIER_BITS));
        }
        useResource(image.getLifecycle(), MemAccess.Write, srcStages.add(dstStages));
    }

    /**
     * @return {@link GlEngine#QUEUE_FAMILY}, the single queue family OpenGL emulates
     */
    @Override
    public int getQueueFamily() {
        return GlEngine.QUEUE_FAMILY;
    }

    @Override
    public void cmdGenerateMipmaps(GpuImage image) {
        if (!image.isMipmapGenerationSupported()) {
            throw new IllegalArgumentException("OpenGL cannot generate the mip levels of " + image + ".");
        }
        GpuImage.Layout layout = image.getLayout();
        if (layout == GpuImage.Layout.Undefined || layout == GpuImage.Layout.PreInitialized) {
            throw new IllegalStateException("Mip levels can only be generated from defined contents.");
        }
        if (image.getMipLevels() <= 1) {
            return;
        }
        record(() -> generateMipmaps(image));
        useResource(image.getLifecycle(), MemAccess.ReadWrite, PipelineStage.Transfer);
    }

    private void generateMipmaps(GpuImage image) {
        GlFramebuffers.Tex t = engine.getFramebuffers().resolve(image);
        if (caps.atLeast(450)) {
            glGenerateTextureMipmap(t.name);
        } else {
            state.bindTexture(0, t.target, t.name);
            glGenerateMipmap(t.target);
        }
    }

    @Override
    public void cmdBindPipeline(Pipeline pipeline) {
        if (!(pipeline instanceof GlPipeline)) {
            throw new IllegalArgumentException("OpenGL command buffers bind pipelines of an OpenGL engine.");
        }
        useResource(((Destructable)pipeline).getLifecycle(), MemAccess.Read, PipelineStage.AllCommands);
        GlPipeline p = (GlPipeline)pipeline;
        pipelineBoundWhileRecording = true;
        record(() -> this.pipeline = p);
    }

    @Override
    public void cmdBindDescriptors(DescriptorSet... sets) {
        if (!pipelineBoundWhileRecording) {
            throw new IllegalStateException("No pipeline bound to bind descriptor sets against.");
        }
        GlDescriptorSet[] bound = new GlDescriptorSet[sets.length];
        int[][] offsets = new int[sets.length][];
        for (int i = 0; i < sets.length; i++) {
            if (sets[i] != null && !(sets[i] instanceof GlDescriptorSet)) {
                throw new IllegalArgumentException("OpenGL command buffers bind descriptor sets of an OpenGL engine.");
            }
            bound[i] = (GlDescriptorSet)sets[i];
            if (bound[i] != null) {
                // taken now, as the set may be shifted again for draws recorded later
                offsets[i] = new int[bound[i].getDynamicOffsetCount()];
                bound[i].getDynamicOffsets(offsets[i], 0);
            }
        }
        record(() -> {
            for (int i = 0; i < bound.length; i++) {
                if (bound[i] == null) continue;
                while (this.sets.size() <= i) {
                    this.sets.add(null);
                    this.setOffsets.add(null);
                }
                this.sets.set(i, bound[i]);
                this.setOffsets.set(i, offsets[i]);
            }
        });
    }

    @Override
    public void cmdPushConstants(Flag<ShaderStage> stages, int offset, ByteBuffer data) {
        if (!pipelineBoundWhileRecording) {
            throw new IllegalStateException("No pipeline bound to push constants to.");
        }
        if (stages.bits() == 0) {
            throw new IllegalArgumentException("Push constants must be visible to at least one stage.");
        }
        if ((offset & 3) != 0 || (data.remaining() & 3) != 0) {
            throw new IllegalArgumentException("Push constant offset (" + offset + ") and size ("
                    + data.remaining() + ") must be multiples of 4.");
        }
        if (offset + data.remaining() > pushData.capacity()) {
            throw new IllegalArgumentException("Push constants beyond " + pushData.capacity() + " bytes.");
        }
        byte[] bytes = new byte[data.remaining()];
        data.duplicate().get(bytes);
        record(() -> {
            for (int i = 0; i < bytes.length; i++) {
                pushData.put(offset + i, bytes[i]);
            }
            pushVersion++;
        });
    }

    @Override
    public void cmdBindVertices(Mesh mesh, Function<String, Integer> attributeLocation, Map<Integer, Format> nullFormats, GpuBuffer nullBuffer) {
        List<StructArray<? extends Struct>> bound = VertexInput.getReferencedBuffers(attributeLocation, nullFormats, mesh);
        List<VertexBuffer> buffers = new ArrayList<>(bound.size());
        for (StructArray<?> a : bound) {
            if (a == null) {
                if (nullBuffer == null) {
                    throw new IllegalArgumentException("Mesh lacks attributes the shader reads, but no null buffer was given.");
                }
                useResource(nullBuffer.getLifecycle(), MemAccess.Read, PipelineStage.VertexInput);
                buffers.add(new VertexBuffer(glBuffer(nullBuffer), nullBuffer.offset(), true));
                continue;
            }
            useResource(a.getBuffer().getLifecycle(), MemAccess.Read, PipelineStage.VertexInput);
            buffers.add(new VertexBuffer(glBuffer(a.getBuffer()), a.absoluteOffset(), false));
        }
        if (buffers.isEmpty()) {
            return;
        }
        record(() -> {
            vertexBuffers.clear();
            vertexBuffers.addAll(buffers);
        });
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
            int count = idx.getIndexCount(lod), first = idx.getFirstIndex(lod);
            GpuBuffer b = idx.getBuffer();
            useResource(b.getLifecycle(), MemAccess.Read, PipelineStage.VertexInput);
            GlBuffer g = glBuffer(b);
            int type = GlEnums.indexType(idx.getIndexType());
            long offset = b.offset() + (long)first * idx.getIndexType().getBytes();
            record(() -> drawIndexed(g, offset, count, type, instances));
        } else {
            int count = mesh.getVertexCount();
            record(() -> drawArrays(count, instances));
        }
    }

    @Override
    public void cmdDraw(int vertexCount, int instanceCount) {
        record(() -> drawArrays(vertexCount, instanceCount));
    }

    @Override
    public void cmdSetViewport(float x, float y, float width, float height, float minDepth, float maxDepth) {
        record(() -> {
            vpX = x; vpY = y; vpW = width; vpH = height; vpMin = minDepth; vpMax = maxDepth;
            viewportSet = true;
        });
    }

    @Override
    public void cmdSetScissor(int x, int y, int width, int height) {
        record(() -> {
            scX = x; scY = y; scW = width; scH = height;
        });
    }

    @Override
    public void cmdSetDepthBias(float constantFactor, float clamp, float slopeFactor) {
        record(() -> {
            biasConstant = constantFactor; biasClamp = clamp; biasSlope = slopeFactor;
        });
    }

    @Override
    public void cmdBeginFrameBufferDynamic(FrameBuffer fb, LoadStorePolicy loadStore) {
        List<RenderTarget> colors = new ArrayList<>(fb.getColorTargets());
        RenderTarget depth = fb.getDepthStencilTarget();
        for (RenderTarget t : colors) {
            t.transitionLayout(this);
        }
        if (depth != null) {
            depth.transitionLayout(this);
        }
        LoadStorePolicy policy = new LoadStorePolicy(loadStore.getColorLoad(), loadStore.getDepthLoad(),
                loadStore.getColorStore(), loadStore.getDepthStore());
        record(() -> beginFramebuffer(colors, depth, policy));
    }

    @Override
    public void cmdEndFrameBuffer() {
        record(this::endFramebuffer);
    }

    /*-----------*\
    | EXECUTION   |
    \*-----------*/

    private void beginFramebuffer(List<RenderTarget> colors, RenderTarget depth, LoadStorePolicy policy) {
        GlFramebuffers fbs = engine.getFramebuffers();
        List<GlFramebuffers.Tex> colorTex = new ArrayList<>(colors.size());
        for (RenderTarget t : colors) {
            colorTex.add(fbs.resolve(t.getView()));
        }
        GlFramebuffers.Tex depthTex = depth != null ? fbs.resolve(depth.getView()) : null;
        int depthPoint = 0;
        if (depth != null) {
            Flag<GpuImage.Aspect> a = depth.getAspects();
            boolean d = a.contains(GpuImage.Aspect.Depth), s = a.contains(GpuImage.Aspect.Stencil);
            depthPoint = d && s ? GL_DEPTH_STENCIL_ATTACHMENT : s ? GL_STENCIL_ATTACHMENT : GL_DEPTH_ATTACHMENT;
        }
        int fbo = fbs.get(colorTex, depthTex, depthPoint);
        state.bindFramebuffer(fbo);
        currentColors = colorTex;
        currentDepth = depthTex;
        currentDepthPoint = depthPoint;
        currentPolicy = policy;
        boolean clearColor = policy.getColorLoad() == GpuImage.Load.Clear && !colors.isEmpty();
        boolean clearDepth = policy.getDepthLoad() == GpuImage.Load.Clear && depth != null;
        if (clearColor || clearDepth) {
            // clears cover the whole attachments and are subject to write masks and scissors
            state.enable(GL_SCISSOR_TEST, false);
            state.colorMask(0xF);
            state.depthMask(true);
            glStencilMask(0xFF);
            clearAttachments(clearColor ? colors : Collections.emptyList(), clearDepth ? depth : null);
        }
        if (caps.gl.OpenGL43) {
            List<Integer> discard = new ArrayList<>();
            if (policy.getColorLoad() == GpuImage.Load.DontCare) {
                for (int i = 0; i < colors.size(); i++) discard.add(GL_COLOR_ATTACHMENT0 + i);
            }
            if (policy.getDepthLoad() == GpuImage.Load.DontCare && depth != null) discard.add(depthPoint);
            invalidate(discard);
        }
        engine.checkError("beginning framebuffer");
    }

    private void endFramebuffer() {
        if (currentPolicy != null && caps.gl.OpenGL43) {
            List<Integer> discard = new ArrayList<>();
            if (currentPolicy.getColorStore() == GpuImage.Store.DontCare) {
                for (int i = 0; i < currentColors.size(); i++) discard.add(GL_COLOR_ATTACHMENT0 + i);
            }
            if (currentPolicy.getDepthStore() == GpuImage.Store.DontCare && currentDepth != null) {
                discard.add(currentDepthPoint);
            }
            invalidate(discard);
        }
        currentPolicy = null;
    }

    private static void invalidate(List<Integer> attachments) {
        if (!attachments.isEmpty()) {
            int[] a = new int[attachments.size()];
            for (int i = 0; i < a.length; i++) a[i] = attachments.get(i);
            glInvalidateFramebuffer(GL_FRAMEBUFFER, a);
        }
    }

    /**
     * Applies everything a draw needs: program, fixed function state, viewport, descriptors,
     * push constants and vertex attributes.
     */
    private void prepareDraw() {
        if (pipeline == null) {
            throw new IllegalStateException("No pipeline bound to draw with.");
        }
        boolean flipped = !viewportSet || vpH < 0f;
        program = pipeline.getProgram(flipped);
        state.useProgram(program.id);
        applyViewport(flipped);
        if (appliedPipeline != pipeline || appliedFlip != flipped) {
            applyPipelineState(pipeline.getKey(), flipped);
            appliedPipeline = pipeline;
            appliedFlip = flipped;
        }
        state.enable(GL_SCISSOR_TEST, true);
        state.scissor(scX, scY, Math.max(0, scW), Math.max(0, scH));
        state.polygonOffset(biasSlope, biasConstant, biasClamp);
        storageBound = false;
        storageBuffers.clear();
        bindDescriptors(program);
        program.uploadPushConstants(pushData, this, pushVersion);
        setupVertexAttributes(pipeline.getKey().getVertexInput());
    }

    private void finishDraw() {
        if (storageBound) {
            for (GlBuffer b : storageBuffers) {
                b.markDeviceWritten();
            }
            glMemoryBarrier(GL_ALL_BARRIER_BITS);
        }
        engine.checkError("drawing");
    }

    private void applyViewport(boolean flipped) {
        if (!viewportSet) {
            return;
        }
        int x = Math.round(vpX), w = Math.round(vpW);
        int y, h;
        if (vpH < 0f) {
            // Vulkan's flipped viewport (x, y + h, w, -h) covers the rows y to y + h
            y = Math.round(vpY + vpH);
            h = Math.round(-vpH);
        } else {
            y = Math.round(vpY);
            h = Math.round(vpH);
        }
        if (caps.clipControl) {
            // the upper left origin maps clip space like a flipped Vulkan viewport, the lower
            // left origin like an unflipped one; both with Vulkan's [0, 1] depth
            state.clipOrigin(flipped ? GL_UPPER_LEFT : GL_LOWER_LEFT);
        }
        state.viewport(x, y, w, h);
        state.depthRange(vpMin, vpMax);
    }

    private void applyPipelineState(PipelineKey key, boolean flipped) {
        // OpenGL keeps the facing of clip space triangles with the upper left origin; any other
        // mapping flips them relative to Vulkan's framebuffer space facing
        boolean ccw = key.getWinding() != FaceWinding.Clockwise;
        boolean sameFacing = caps.clipControl && flipped;
        state.frontFace(ccw == sameFacing ? GL_CCW : GL_CW);
        state.cullFace(key.getCullMode() != null ? GlEnums.cullFace(key.getCullMode()) : 0);
        state.polygonMode(key.getPolygonMode() != null ? GlEnums.polygonMode(key.getPolygonMode()) : GL_FILL);

        DepthTest dt = key.getDepthTest();
        boolean test = dt != null && dt.isTestEnabled(), write = dt != null && dt.isWriteEnabled();
        // OpenGL only writes depth with the depth test enabled
        state.enable(GL_DEPTH_TEST, test || write);
        state.depthFunc(test ? GlEnums.compareOp(dt.getCompareOp()) : GL_ALWAYS);
        state.depthMask(write);
        boolean bias = dt != null && dt.isBiasEnabled();
        state.enable(GL_POLYGON_OFFSET_FILL, bias);
        state.enable(GL_POLYGON_OFFSET_LINE, bias);
        state.enable(GL_POLYGON_OFFSET_POINT, bias);

        StencilTest st = key.getStencil();
        boolean stencil = st != null && st.isStencilTestEnabled();
        state.enable(GL_STENCIL_TEST, stencil);
        if (stencil) {
            state.stencil(GL_FRONT, GlEnums.compareOp(st.getFrontStencilCompareOp()), GlEnums.stencilOp(st.getFrontStencilFailOp()),
                    GlEnums.stencilOp(st.getFrontStencilDepthFailOp()), GlEnums.stencilOp(st.getFrontStencilPassOp()));
            state.stencil(GL_BACK, GlEnums.compareOp(st.getBackStencilCompareOp()), GlEnums.stencilOp(st.getBackStencilFailOp()),
                    GlEnums.stencilOp(st.getBackStencilDepthFailOp()), GlEnums.stencilOp(st.getBackStencilPassOp()));
        }

        ColorBlendAttachment blend = key.getBlend();
        boolean blends = GlEnums.blends(blend);
        state.enable(GL_BLEND, blends);
        if (blends) {
            state.blendFunc(GlEnums.blendFactor(blend.getSrcColorFactor()), GlEnums.blendFactor(blend.getDstColorFactor()),
                    GlEnums.blendFactor(blend.getSrcAlphaFactor()), GlEnums.blendFactor(blend.getDstAlphaFactor()));
            state.blendEquation(GlEnums.blendOp(blend.getColorBlend()), GlEnums.blendOp(blend.getAlphaBlend()));
        }
        Flag<ColorComponent> mask = key.getColorWriteMask();
        state.colorMask(mask != null ? mask.bits() & 0xF : 0xF);

        if (caps.depthClamp) {
            state.enable(GL_DEPTH_CLAMP, key.isDepthClamp());
        }
        if (caps.gl.OpenGL30) {
            state.enable(GL_RASTERIZER_DISCARD, key.isRasterizerDiscard());
        }
        LogicOp logic = key.getLogicOp();
        state.enable(GL_COLOR_LOGIC_OP, logic != null);
        if (logic != null) {
            state.logicOp(GlEnums.logicOp(logic));
        }
        state.enable(GL_MULTISAMPLE, key.getSamples() > 1);
    }

    private void setupVertexAttributes(VertexInput vi) {
        bindVertexArray();
        if (vi == null) {
            return;
        }
        List<Object> signature = new ArrayList<>(vertexBuffers.size() * 2 + 1);
        signature.add(vi);
        for (VertexBuffer vb : vertexBuffers) {
            vb.buffer.sync();
            signature.add(vb.buffer.getName());
            signature.add(vb.offset);
        }
        if (signature.equals(vertexSignature)) {
            return;
        }
        vertexSignature = signature;
        Map<Integer, VertexInput.BindingEntry> bindings = new HashMap<>();
        for (VertexInput.BindingEntry b : vi.getBindings()) {
            bindings.put(b.getIndex(), b);
        }
        Set<Integer> used = new HashSet<>();
        for (VertexInput.AttributeEntry a : vi.getAttributes()) {
            int loc = a.getLocation();
            VertexInput.BindingEntry b = bindings.get(a.getBinding());
            VertexBuffer vb = a.getBinding() < vertexBuffers.size() ? vertexBuffers.get(a.getBinding()) : null;
            if (b == null || vb == null || vb.nullBuffer || b.getStride() == 0) {
                // zero stride reads the same value for every vertex, which OpenGL expresses as a
                // disabled array with a current value; the null buffer holds zeros
                glDisableVertexAttribArray(loc);
                glVertexAttrib4f(loc, 0f, 0f, 0f, 1f);
                continue;
            }
            GlEnums.AttribFormat f = GlEnums.attribFormat(a.getFormat());
            glBindBuffer(GL_ARRAY_BUFFER, vb.buffer.getName());
            long pointer = vb.offset + a.getOffset();
            if (f.integer && caps.gl.OpenGL30) {
                glVertexAttribIPointer(loc, f.size, f.type, b.getStride(), pointer);
            } else {
                glVertexAttribPointer(loc, f.size, f.type, f.normalized, b.getStride(), pointer);
            }
            setVertexDivisor(loc, b.getRate() == InputRate.Instance ? 1 : 0);
            glEnableVertexAttribArray(loc);
            used.add(loc);
        }
        for (Integer loc : enabledAttribs) {
            if (!used.contains(loc)) {
                glDisableVertexAttribArray(loc);
            }
        }
        enabledAttribs.clear();
        enabledAttribs.addAll(used);
        glBindBuffer(GL_ARRAY_BUFFER, 0);
    }

    private void drawIndexed(GlBuffer indices, long offset, int count, int type, int instances) {
        prepareDraw();
        indices.sync();
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, indices.getName());
        applyPrimitiveRestart(pipeline.getKey().isPrimitiveRestart(), type);
        int mode = GlEnums.topology(pipeline.getKey().getTopology());
        if (instances == 1) {
            glDrawElements(mode, count, type, offset);
        } else {
            if (!caps.instancing) {
                throw new UnsupportedOperationException("The OpenGL context does not support instancing.");
            }
            glDrawElementsInstanced(mode, count, type, offset, instances);
        }
        finishDraw();
    }

    private void drawArrays(int count, int instances) {
        prepareDraw();
        applyPrimitiveRestart(false, GL_UNSIGNED_INT);
        int mode = GlEnums.topology(pipeline.getKey().getTopology());
        if (instances == 1) {
            glDrawArrays(mode, 0, count);
        } else {
            if (!caps.instancing) {
                throw new UnsupportedOperationException("The OpenGL context does not support instancing.");
            }
            glDrawArraysInstanced(mode, 0, count, instances);
        }
        finishDraw();
    }

    /**
     * Binds the texture of a descriptor to a texture unit, with the sampler state of the
     * descriptor.
     *
     * @param unit texture unit
     * @param value value the descriptor was updated to
     * @param artifact artifact the descriptor's binding logic emitted
     */
    protected void bindTexture(int unit, Object value, Object artifact) {
        int name, target;
        Sampler sampler = null;
        boolean mipmapped = true;
        if (value instanceof Texture) {
            Texture t = (Texture)value;
            ImageView view = t.getView();
            GlFramebuffers.Tex tex = engine.getFramebuffers().resolve(view);
            name = tex.name;
            target = tex.target;
            sampler = t.getSampler();
            GpuImage img = view.getImage();
            if (img instanceof GlImage) {
                GlImage gi = (GlImage)img;
                mipmapped = gi.hasMipmaps() || gi.isMipmapsGenerated();
            }
        } else if (artifact instanceof ImageArtifact) {
            ImageArtifact a = (ImageArtifact)artifact;
            name = (int)a.getView();
            GlEngine.TextureRef ref = engine.findTexture(a.getView());
            if (ref == null) {
                throw new IllegalStateException("Descriptor refers to texture " + a.getView() + ", which the engine does not know.");
            }
            target = ref.target;
            sampler = engine.findSampler(a.getSampler());
        } else {
            return; // unbound descriptor
        }
        state.bindTexture(unit, target, name);
        if (!mipmapped && state.textureParams(-name - 1, Boolean.TRUE)) {
            // a texture without mipmaps is incomplete with mipmapped filtering unless its
            // levels are clamped, which samplers cannot do
            glTexParameteri(target, GL_TEXTURE_MAX_LEVEL, 0);
        }
        if (sampler != null) {
            applySampler(unit, target, name, sampler);
        }
    }

    /**
     * Binds the image of a storage image descriptor to an image unit.
     *
     * @param unit image unit to bind to
     * @param value texture or image view of the descriptor
     * @param artifact descriptor artifact holding the access and format
     */
    protected void bindImage(int unit, Object value, Object artifact) {
        int name, internal;
        if (value instanceof Texture) {
            GlFramebuffers.Tex tex = engine.getFramebuffers().resolve(((Texture)value).getView());
            name = tex.name;
            internal = tex.format.internal;
        } else if (artifact instanceof ImageArtifact) {
            name = (int)((ImageArtifact)artifact).getView();
            GlEngine.TextureRef ref = engine.findTexture(name);
            if (ref == null) {
                return;
            }
            internal = ref.internalFormat;
        } else {
            return;
        }
        glBindImageTexture(unit, name, 0, true, 0, GL_READ_WRITE, internal);
        storageBound = true;
    }

    /**
     * Binds the buffer range of a shader storage buffer descriptor.
     *
     * @param unit binding point
     * @param artifact buffer artifact of the descriptor
     */
    protected void bindStorageBuffer(int unit, Object artifact) {
        bindStorageBuffer(unit, artifact, 0);
    }

    /**
     * Binds the buffer region of {@code artifact}, moved by {@code dynamicOffset}, as the shader
     * storage buffer at {@code unit}.
     *
     * @param unit binding point
     * @param artifact buffer artifact of the descriptor
     * @param dynamicOffset dynamic offset added to the region, in bytes
     */
    protected void bindStorageBuffer(int unit, Object artifact, long dynamicOffset) {
        if (!(artifact instanceof BufferArtifact)) {
            return;
        }
        BufferArtifact a = (BufferArtifact)artifact;
        GlBuffer b = engine.findBuffer(a.getHandle());
        if (b == null) {
            return;
        }
        b.sync();
        glBindBufferRange(GL_SHADER_STORAGE_BUFFER, unit, b.getName(), a.getOffset() + dynamicOffset, a.getRange());
        storageBound = true;
        storageBuffers.add(b);
    }

    private void uploadImage(GlBuffer src, int base, GpuImage dst, List<BufferImageCopy.Region> regions) {
        src.sync();
        GlFramebuffers.Tex t = engine.getFramebuffers().resolve(dst);
        state.bindTexture(0, t.target, t.name);
        glBindBuffer(GL_PIXEL_UNPACK_BUFFER, src.getName());
        glPixelStorei(GL_UNPACK_ALIGNMENT, 1);
        Format format = dst.getFormat();
        for (BufferImageCopy.Region r : regions) {
            int[] transfer = transfer(format, t.format, r.getAspects());
            IntVector o = r.getImageOffset(), s = r.getImageSize(), texels = r.getBufferTexels();
            int rowLength = texels != null ? texels.x : 0, imageHeight = texels != null ? texels.y : 0;
            glPixelStorei(GL_UNPACK_ROW_LENGTH, t.format.compressed ? 0 : rowLength);
            glPixelStorei(GL_UNPACK_IMAGE_HEIGHT, t.format.compressed ? 0 : imageHeight);
            long off = base + r.getBufferOffset();
            int level = r.getImageMipLevel(), layer = r.getImageBaseLayer(), layers = Math.max(1, r.getImageLayerCount());
            int layerBytes = layerBytes(format, t.format, rowLength > 0 ? rowLength : s.x, imageHeight > 0 ? imageHeight : s.y, transfer);
            switch (t.target) {
                case GL_TEXTURE_1D:
                    if (t.format.compressed) nglCompressedTexSubImage1D(t.target, level, o.x, s.x, t.format.internal, layerBytes, off);
                    else nglTexSubImage1D(t.target, level, o.x, s.x, transfer[0], transfer[1], off);
                    break;
                case GL_TEXTURE_1D_ARRAY:
                    nglTexSubImage2D(t.target, level, o.x, layer, s.x, layers, transfer[0], transfer[1], off);
                    break;
                case GL_TEXTURE_2D:
                    if (t.format.compressed) nglCompressedTexSubImage2D(t.target, level, o.x, o.y, s.x, s.y, t.format.internal, layerBytes, off);
                    else nglTexSubImage2D(t.target, level, o.x, o.y, s.x, s.y, transfer[0], transfer[1], off);
                    break;
                case GL_TEXTURE_CUBE_MAP:
                    for (int i = 0; i < layers; i++) {
                        int face = GL_TEXTURE_CUBE_MAP_POSITIVE_X + layer + i;
                        long faceOff = off + (long)i * layerBytes;
                        if (t.format.compressed) nglCompressedTexSubImage2D(face, level, o.x, o.y, s.x, s.y, t.format.internal, layerBytes, faceOff);
                        else nglTexSubImage2D(face, level, o.x, o.y, s.x, s.y, transfer[0], transfer[1], faceOff);
                    }
                    break;
                case GL_TEXTURE_3D:
                    if (t.format.compressed) nglCompressedTexSubImage3D(t.target, level, o.x, o.y, o.z, s.x, s.y, s.z, t.format.internal, layerBytes * s.z, off);
                    else nglTexSubImage3D(t.target, level, o.x, o.y, o.z, s.x, s.y, s.z, transfer[0], transfer[1], off);
                    break;
                case GL_TEXTURE_2D_ARRAY:
                case GL_TEXTURE_CUBE_MAP_ARRAY:
                    if (t.format.compressed) nglCompressedTexSubImage3D(t.target, level, o.x, o.y, layer, s.x, s.y, layers, t.format.internal, layerBytes * layers, off);
                    else nglTexSubImage3D(t.target, level, o.x, o.y, layer, s.x, s.y, layers, transfer[0], transfer[1], off);
                    break;
                default:
                    throw new UnsupportedOperationException("Cannot upload to multisampled images.");
            }
        }
        glPixelStorei(GL_UNPACK_ROW_LENGTH, 0);
        glPixelStorei(GL_UNPACK_IMAGE_HEIGHT, 0);
        glPixelStorei(GL_UNPACK_ALIGNMENT, 4);
        glBindBuffer(GL_PIXEL_UNPACK_BUFFER, 0);
        engine.checkError("uploading image");
    }

    private void downloadImage(GpuImage src, GlBuffer dst, int base, List<BufferImageCopy.Region> regions) {
        dst.sync();
        GlFramebuffers.Tex t = engine.getFramebuffers().resolve(src);
        Format format = src.getFormat();
        glBindBuffer(GL_PIXEL_PACK_BUFFER, dst.getName());
        glPixelStorei(GL_PACK_ALIGNMENT, 1);
        for (BufferImageCopy.Region r : regions) {
            int[] transfer = transfer(format, t.format, r.getAspects());
            IntVector o = r.getImageOffset(), s = r.getImageSize(), texels = r.getBufferTexels();
            int rowLength = texels != null ? texels.x : 0, imageHeight = texels != null ? texels.y : 0;
            glPixelStorei(GL_PACK_ROW_LENGTH, rowLength);
            glPixelStorei(GL_PACK_IMAGE_HEIGHT, imageHeight);
            long off = base + r.getBufferOffset();
            int level = r.getImageMipLevel(), layer = r.getImageBaseLayer(), layers = Math.max(1, r.getImageLayerCount());
            boolean threeD = t.target == GL_TEXTURE_3D;
            int z = threeD ? o.z : layer, depth = threeD ? s.z : layers;
            int layerBytes = layerBytes(format, t.format, rowLength > 0 ? rowLength : s.x, imageHeight > 0 ? imageHeight : s.y, transfer);
            if (t.format.compressed) {
                if (!caps.gl.OpenGL45) {
                    throw new UnsupportedOperationException("Reading compressed images needs OpenGL 4.5.");
                }
                nglGetCompressedTextureSubImage(t.name, level, o.x, o.y, z, s.x, s.y, depth, layerBytes * depth, off);
            } else if (caps.gl.OpenGL45) {
                nglGetTextureSubImage(t.name, level, o.x, o.y, z, s.x, s.y, depth, transfer[0], transfer[1], layerBytes * depth, off);
            } else {
                int point = attachmentPoint(r.getAspects());
                for (int i = 0; i < depth; i++) {
                    GlFramebuffers.Tex slice = new GlFramebuffers.Tex(t.name, t.target, level, z + i, 1, t.format);
                    engine.getFramebuffers().scratch(true, point, slice);
                    glReadPixels(o.x, o.y, s.x, s.y, transfer[0], transfer[1], off + (long)i * layerBytes);
                }
            }
        }
        glPixelStorei(GL_PACK_ROW_LENGTH, 0);
        glPixelStorei(GL_PACK_IMAGE_HEIGHT, 0);
        glPixelStorei(GL_PACK_ALIGNMENT, 4);
        glBindBuffer(GL_PIXEL_PACK_BUFFER, 0);
        dst.markDeviceWritten();
        engine.checkError("downloading image");
    }

    private void copyImage(GpuImage src, GpuImage dst, List<ImageCopy.Region> regions, boolean resolve) {
        GlFramebuffers fbs = engine.getFramebuffers();
        GlFramebuffers.Tex s = fbs.resolve(src), d = fbs.resolve(dst);
        for (ImageCopy.Region r : regions) {
            IntVector so = r.getSrcOffset(), dOff = r.getDstOffset(), size = r.getSize();
            boolean s3 = s.target == GL_TEXTURE_3D, d3 = d.target == GL_TEXTURE_3D;
            int layers = Math.max(1, r.getLayerCount());
            if (!resolve && caps.copyImage) {
                glCopyImageSubData(s.name, s.target, r.getSrcMipLevel(), so.x, so.y, s3 ? so.z : r.getSrcBaseLayer(),
                        d.name, d.target, r.getDstMipLevel(), dOff.x, dOff.y, d3 ? dOff.z : r.getDstBaseLayer(),
                        size.x, size.y, s3 ? size.z : layers);
                continue;
            }
            // blits copy raw values only without sRGB conversion, and ignore scissors
            state.enable(GL_SCISSOR_TEST, false);
            if (caps.framebufferSrgb) state.enable(GL_FRAMEBUFFER_SRGB, false);
            int point = attachmentPoint(r.getAspects());
            int mask = blitMask(r.getAspects());
            int depth = s3 ? size.z : layers;
            for (int i = 0; i < depth; i++) {
                fbs.scratch(true, point, new GlFramebuffers.Tex(s.name, s.target, r.getSrcMipLevel(),
                        (s3 ? so.z : r.getSrcBaseLayer()) + i, 1, s.format));
                fbs.scratch(false, point, new GlFramebuffers.Tex(d.name, d.target, r.getDstMipLevel(),
                        (d3 ? dOff.z : r.getDstBaseLayer()) + i, 1, d.format));
                glBlitFramebuffer(so.x, so.y, so.x + size.x, so.y + size.y,
                        dOff.x, dOff.y, dOff.x + size.x, dOff.y + size.y, mask, GL_NEAREST);
            }
            if (caps.framebufferSrgb) state.enable(GL_FRAMEBUFFER_SRGB, true);
        }
        engine.checkError(resolve ? "resolving image" : "copying image");
    }

    private static int attachmentPoint(Flag<GpuImage.Aspect> aspects) {
        boolean d = aspects.contains(GpuImage.Aspect.Depth), s = aspects.contains(GpuImage.Aspect.Stencil);
        if (d && s) return GL_DEPTH_STENCIL_ATTACHMENT;
        if (d) return GL_DEPTH_ATTACHMENT;
        if (s) return GL_STENCIL_ATTACHMENT;
        return GL_COLOR_ATTACHMENT0;
    }

    private static int blitMask(Flag<GpuImage.Aspect> aspects) {
        int mask = 0;
        if (aspects.contains(GpuImage.Aspect.Depth)) mask |= GL_DEPTH_BUFFER_BIT;
        if (aspects.contains(GpuImage.Aspect.Stencil)) mask |= GL_STENCIL_BUFFER_BIT;
        return mask != 0 ? mask : GL_COLOR_BUFFER_BIT;
    }

    /**
     * Pixel transfer format and type for one aspect of a format: Vulkan copies the depth and
     * stencil of packed formats separately.
     *
     * @return format, type and bytes per texel
     */
    private static int[] transfer(Format format, GlEnums.TexFormat tf, Flag<GpuImage.Aspect> aspects) {
        if (format.getAspects().isStencil() && !aspects.contains(GpuImage.Aspect.Depth)) {
            return new int[] {GL_STENCIL_INDEX, GL_UNSIGNED_BYTE, 1};
        }
        if (format.getAspects().isStencil() && !aspects.contains(GpuImage.Aspect.Stencil)) {
            switch (format) {
                case Depth32_SFloat_Stencil8_UInt: return new int[] {GL_DEPTH_COMPONENT, GL_FLOAT, 4};
                case Depth16_UNorm_Stencil8_UInt: return new int[] {GL_DEPTH_COMPONENT, GL_UNSIGNED_SHORT, 2};
                default: return new int[] {GL_DEPTH_COMPONENT, GL_UNSIGNED_INT, 4};
            }
        }
        return new int[] {tf.format, tf.type, format.getBytes()};
    }

    private static int layerBytes(Format format, GlEnums.TexFormat tf, int rowTexels, int rows, int[] transfer) {
        if (tf.compressed) {
            return GlGpuImage.compressedSize(format, rowTexels, rows, 1);
        }
        return rowTexels * rows * transfer[2];
    }

    /*-------------------------*\
    | MODE SPECIFIC OPERATIONS  |
    \*-------------------------*/

    /**
     * Binds the resources of the bound descriptor sets for {@code program}.
     *
     * @param program program to bind the descriptors for
     */
    protected abstract void bindDescriptors(GlProgram program);

    /**
     * Gets the dynamic offset descriptor {@code element} of {@code slot} was bound with, which
     * buffer descriptors of a {@link DescriptorType#isDynamicOffsets()
     * dynamic} type add to the offset of their artifact.
     *
     * @param slot slot of a bound set
     * @param element descriptor of the slot
     * @return dynamic offset in bytes, or 0 if the slot's type has no dynamic offsets
     */
    protected long dynamicOffset(GlPipelineLayout.Slot slot, int element) {
        if (!slot.type.isDynamicOffsets()) {
            return 0;
        }
        int index = sets.get(slot.set).getDynamicOffsetIndex(slot.binding);
        return Integer.toUnsignedLong(setOffsets.get(slot.set)[index + element]);
    }

    /**
     * Applies sampler state to the texture bound to {@code unit}.
     *
     * @param unit texture unit
     * @param target texture target
     * @param texture texture name
     * @param sampler sampler state to apply
     */
    protected abstract void applySampler(int unit, int target, int texture, Sampler sampler);

    /**
     * Sets the instance divisor of a vertex attribute.
     *
     * @param location attribute location
     * @param divisor instance divisor, or 0 to advance per vertex
     */
    protected abstract void setVertexDivisor(int location, int divisor);

    /**
     * Copies between buffers on the device, both synced.
     *
     * @param src source buffer
     * @param srcOffset offset in {@code src}, in bytes
     * @param dst destination buffer
     * @param dstOffset offset in {@code dst}, in bytes
     * @param size bytes to copy
     */
    protected abstract void copyBuffer(GlBuffer src, int srcOffset, GlBuffer dst, int dstOffset, int size);

    /**
     * Clears attachments of the bound framebuffer to their clear values, with write masks enabled
     * and the scissor test disabled.
     *
     * @param colors color targets to clear, at their attachment index
     * @param depth depth/stencil target to clear, or null
     */
    protected abstract void clearAttachments(List<RenderTarget> colors, RenderTarget depth);

    /**
     * Enables or disables primitive restart for indices of {@code indexType}.
     *
     * @param enable whether to enable primitive restart
     * @param indexType OpenGL index type, which sets the restart index
     */
    protected abstract void applyPrimitiveRestart(boolean enable, int indexType);

    /**
     * Binds the vertex array object vertex attributes are set up in, if the mode has one.
     */
    protected abstract void bindVertexArray();

    /**
     * Returns the clear color of a render target.
     *
     * @param t render target
     * @return clear color of a target, as four floats
     */
    protected static float[] clearColor(RenderTarget t) {
        ColorRGBA c = t.getClearColor();
        return c != null ? new float[] {c.r, c.g, c.b, c.a} : new float[] {0f, 0f, 0f, 0f};
    }

    /*-------------------------*\
    | COMMAND BUFFER MANAGEMENT |
    \*-------------------------*/

    @Override
    public void beginRecording() {
        if (recording) {
            return;
        }
        // beginning implicitly resets the buffer, as in Vulkan
        ops.clear();
        pendingLifecycles.clear();
        pendingAccesses.clear();
        recording = true;
        pipelineBoundWhileRecording = false;
    }

    @Override
    public void endRecording() {
        recording = false;
    }

    @Override
    public void addListener(CommandCycleListener listener) {
        listeners.add(listener);
    }

    @Override
    public void useResource(ResourceLifecycle lifecycle, MemAccess access, Flag<PipelineStage> stageMask) {
        lifecycle.awaitPreviousAccesses(this, access, stageMask);
        pendingLifecycles.add(lifecycle);
        pendingAccesses.add(access);
    }

    /**
     * Executes the recorded commands. On the engine's thread they have executed when this
     * returns. From another thread, such as an asset loader's, they are handed to the engine's
     * thread to execute before its next submission, and this buffer may be reset or recorded
     * again at once.
     */
    @Override
    public void submit(Fence fence) {
        if (recording) {
            throw new IllegalStateException("Buffer is recording.");
        }
        if (!engine.isGlThread()) {
            submitDeferred(fence);
            return;
        }
        engine.runPendingTasks();
        listeners.forEach(CommandCycleListener::onCmdSubmit);
        try {
            checkWaits();
            resetExecutionState();
            for (Op op : ops) {
                op.run();
            }
            completion.incrementTargetPayload();
            completion.signal(completion.getTargetPayload());
            for (int i = 0; i < signals.size(); i++) {
                signal(signals.get(i), signalPayloads.get(i));
            }
            if (fence instanceof GlFence) {
                ((GlFence)fence).submitted();
            }
        } finally {
            // the semaphores are consumed by this submission, whether or not it succeeded
            signals.clear();
            signalPayloads.clear();
            waits.clear();
            waitPayloads.clear();
            program = null;
            pipeline = null;
        }
        for (int i = 0; i < pendingLifecycles.size(); i++) {
            pendingLifecycles.get(i).recordDeviceAccess(this, pendingAccesses.get(i));
        }
        pendingLifecycles.clear();
        pendingAccesses.clear();
        completionEvent = completion.createEvent();
        if (!listeners.isEmpty()) {
            List<CommandCycleListener> notify = new ArrayList<>(listeners);
            listeners.clear();
            for (CommandCycleListener l : notify) {
                try {
                    l.onCmdComplete();
                } catch (RuntimeException e) {
                    LOGGER.log(java.util.logging.Level.SEVERE, "Command cycle listener failed.", e);
                }
            }
        }
    }

    /**
     * Hands what was recorded and the submission's semaphores, listeners and resource accesses
     * to a buffer of their own, which the engine's thread submits before its next submission.
     * The recorded commands stay in this buffer, so it can be submitted again as it is.
     */
    private void submitDeferred(Fence fence) {
        GlCommandBuffer exec = engine.createCommandBuffer(pool);
        exec.ops.addAll(ops);
        exec.signals.addAll(signals);
        exec.signalPayloads.addAll(signalPayloads);
        exec.waits.addAll(waits);
        exec.waitPayloads.addAll(waitPayloads);
        exec.pendingLifecycles.addAll(pendingLifecycles);
        exec.pendingAccesses.addAll(pendingAccesses);
        exec.listeners.addAll(listeners);
        signals.clear();
        signalPayloads.clear();
        waits.clear();
        waitPayloads.clear();
        pendingLifecycles.clear();
        pendingAccesses.clear();
        listeners.clear();
        // see awaitCompletion
        completionEvent = null;
        engine.runOnGlThread(() -> exec.submit(fence));
    }

    private void resetExecutionState() {
        sets.clear();
        setOffsets.clear();
        vertexBuffers.clear();
        viewportSet = false;
        scX = scY = 0;
        scW = scH = Integer.MAX_VALUE;
        biasConstant = biasClamp = biasSlope = 0f;
        appliedPipeline = null;
        vertexSignature = null;
        currentPolicy = null;
        pushVersion++;
        if (caps.framebufferSrgb) {
            // Vulkan always encodes writes to sRGB attachments
            state.enable(GL_FRAMEBUFFER_SRGB, true);
        }
        if (caps.seamlessCubeMap) {
            state.enable(GL_TEXTURE_CUBE_MAP_SEAMLESS, true);
        }
    }

    private void checkWaits() {
        for (int i = 0; i < waits.size(); i++) {
            Semaphore s = waits.get(i);
            long payload = waitPayloads.get(i);
            boolean signaled;
            if (s instanceof TimelineSemaphore.SignalEvent) {
                signaled = ((TimelineSemaphore.SignalEvent)s).signaled();
            } else if (s instanceof TimelineSemaphore) {
                signaled = ((TimelineSemaphore)s).getNativePayload() >= payload;
            } else {
                signaled = true; // binary semaphores order nothing in OpenGL
            }
            if (!signaled && !warnedWait) {
                warnedWait = true;
                LOGGER.log(java.util.logging.Level.WARNING, "A command buffer waits for a semaphore that is not signaled yet. OpenGL "
                        + "executes submissions in order, so waiting for later submissions is not supported.");
            }
        }
    }

    private static void signal(Semaphore s, long payload) {
        if (s instanceof GlTimelineSemaphore) {
            ((GlTimelineSemaphore)s).signal(payload);
        } else if (s instanceof TimelineSemaphore.SignalEvent) {
            TimelineSemaphore t = ((TimelineSemaphore.SignalEvent)s).getSemaphore();
            if (t instanceof GlTimelineSemaphore) {
                ((GlTimelineSemaphore)t).signal(payload);
            }
        }
    }

    /**
     * On the engine's thread, waits for the commands to complete. After a submission from
     * another thread, returns at once: the commands execute on the engine's thread before
     * anything submitted there later, so whatever that later work uses them for sees them
     * completed. Waiting instead could deadlock with the engine's thread waiting on this one, as
     * it does for assets loaded synchronously. The submission's listeners run once its commands
     * actually execute.
     */
    @Override
    public void awaitCompletion(long millis) {
        if (engine.isGlThread()) {
            engine.runPendingTasks();
        }
        if (completionEvent != null) {
            completionEvent.awaitSignal(millis);
        }
    }

    @Override
    public void reset() {
        if (recording) {
            throw new IllegalStateException("Buffer is recording.");
        }
        if (!pool.getFlags().contains(CommandPool.Create.ResetCommandBuffer)) {
            throw new UnsupportedOperationException("Reseting is not supported by the allocating pool.");
        }
        resetFromPool();
    }

    /**
     * Resets the buffer for its pool, which may reset buffers whatever its flags.
     */
    void resetFromPool() {
        ops.clear();
        pendingLifecycles.clear();
        pendingAccesses.clear();
        signals.clear();
        signalPayloads.clear();
        waits.clear();
        waitPayloads.clear();
        recording = false;
    }

    @Override
    public void signal(Semaphore s) {
        signals.add(s);
        signalPayloads.add(s.getTargetPayload());
    }

    @Override
    public void await(Semaphore s, Flag<PipelineStage> stageMask) {
        waits.add(s);
        waitPayloads.add(s.getTargetPayload());
    }

    @Override
    public TimelineSemaphore getCompletionSignal() {
        return completion;
    }

    @Override
    public boolean isRecording() {
        return recording;
    }

    /**
     * Submissions issue all their commands before {@link #submit} returns, after which OpenGL
     * orders everything that follows after them.
     *
     * @return false
     */
    @Override
    public boolean isExecuting() {
        return false;
    }

    /**
     * Returns the pool the buffer was allocated from.
     *
     * @return command pool
     */
    public GlCommandPool getPool() {
        return pool;
    }

}
