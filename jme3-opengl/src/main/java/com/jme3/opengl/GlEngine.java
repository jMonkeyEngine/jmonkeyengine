package com.jme3.opengl;

import com.jme3.asset.AssetManager;
import com.jme3.asset.assimp.AssimpSceneLoader;
import com.jme3.backend.Engine;
import com.jme3.backend.FrameScheduler;
import com.jme3.backend.Presenter;
import com.jme3.buffer.BufferType;
import com.jme3.buffer.GpuBuffer;
import com.jme3.commands.CommandBuffer;
import com.jme3.commands.CommandPool;
import com.jme3.descriptors.DescriptorPlaceholders;
import com.jme3.descriptors.DescriptorPool;
import com.jme3.descriptors.DescriptorSetLayout;
import com.jme3.descriptors.PoolSize;
import com.jme3.font.plugins.BitmapFontLoader;
import com.jme3.formats.Format;
import com.jme3.image.*;
import com.jme3.memory.MemoryAllocator;
import com.jme3.opengl.asset.GlStbImageLoader;
import com.jme3.opengl.asset.GlWebpImageLoader;
import com.jme3.pipeline.PipelineLayout;
import com.jme3.pipeline.PushConstantRange;
import com.jme3.shader.ShaderModule;
import com.jme3.shader.ShaderStage;
import com.jme3.sync.BinarySemaphore;
import com.jme3.sync.Fence;
import com.jme3.sync.TimelineSemaphore;
import com.jme3.util.Flag;
import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.window.Window;

import java.lang.ref.WeakReference;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Level;
import java.util.logging.Logger;

import static org.lwjgl.opengl.GL11.*;

/**
 * {@link Engine} drawing with OpenGL through LWJGL 3, the port of {@code GLRenderer}. Each
 * distinct mode of OpenGL rendering is a subclass: {@link Gl2Engine} for OpenGL 2 contexts and
 * {@link Gl3Engine} for OpenGL 3.3 core and later, which uses OpenGL 4 features where the context
 * has them. {@link #create(GlWindow)} picks the subclass for the current context.
 * <p>
 * OpenGL has one thread a context is current on, and OpenGL commands only run on it. The engine
 * is created on that thread, and every OpenGL command buffer executes there when it is
 * {@link CommandBuffer#submit submitted}. Resources may be destroyed from any thread: their
 * OpenGL objects are then deleted the next time the engine runs on its thread.
 * <p>
 * Buffers and images can also be created, and command buffers submitted, from other threads,
 * so asset loaders can upload images as they do with Vulkan. Their OpenGL objects are created,
 * and the submitted commands executed, on the engine's thread before its next submission, which
 * OpenGL orders before everything submitted later.
 * <p>
 * OpenGL ES is not supported.
 */
public abstract class GlEngine implements Engine {

    /**
     * Index of the single queue family OpenGL emulates. OpenGL executes every command in order
     * on one context, as one queue would, so every command buffer of every pool belongs to this
     * family, and images never change owner.
     */
    public static final int QUEUE_FAMILY = 0;

    private static final Logger LOGGER = Logger.getLogger(GlEngine.class.getName());
    private static final AtomicLong IDS = new AtomicLong(1L << 32);

    /** Capabilities of the engine's context. */
    protected final GlCaps caps;
    /** Tracked state of the engine's context. */
    protected final GlState state;
    private final Thread glThread;
    private final java.util.Queue<Runnable> glTasks = new ConcurrentLinkedQueue<>();
    private final Map<Long, WeakReference<GlBuffer>> buffers = new ConcurrentHashMap<>();
    private final Map<Long, TextureRef> textures = new ConcurrentHashMap<>();
    private final Map<Long, WeakReference<Sampler>> samplers = new ConcurrentHashMap<>();
    private final ResourceLifecycle lifecycle;
    private final GlFramebuffers framebuffers;
    private DescriptorPlaceholders placeholders;
    private boolean checkErrors = false;

    /**
     * Creates an engine for the context current on this thread.
     *
     * @param caps capabilities of the context
     */
    protected GlEngine(GlCaps caps) {
        this.caps = caps;
        this.state = new GlState(caps);
        this.glThread = Thread.currentThread();
        this.lifecycle = new ResourceLifecycle(this, () -> {});
        this.framebuffers = new GlFramebuffers(this);
    }

    /**
     * Creates an engine for the OpenGL context current on this thread: a {@link Gl3Engine} if the
     * context supports OpenGL 3.3, otherwise a {@link Gl2Engine}.
     *
     * @param window window whose context is current
     * @return engine for the context
     */
    public static GlEngine create(GlWindow window) {
        GlCaps caps = new GlCaps();
        if (caps.atLeast(330)) {
            return new Gl3Engine(caps);
        }
        return new Gl2Engine(caps);
    }

    /**
     * Creates an engine for the OpenGL context current on this thread, as {@link #create(GlWindow)}
     * does, and registers loaders creating its images and scenes with {@code assetManager}.
     *
     * @param window window whose context is current
     * @param assetManager asset manager to register the engine's loaders with
     * @return engine for the context
     */
    public static GlEngine create(GlWindow window, AssetManager assetManager) {
        GlEngine engine = create(window);
        assetManager.registerLoader(() -> new AssimpSceneLoader(engine), "gltf", "glb", "fbx", "stl");
        assetManager.registerLoader(GlStbImageLoader::new,
                "jpg", "jpeg", "png", "gif", "bmp", "tga", "psd", "hdr");
        assetManager.registerLoader(GlWebpImageLoader::new, "webp");
        assetManager.registerLoader(() -> new BitmapFontLoader(engine), "fnt");
        assetManager.registerLoader(GlKTXLoader::new, "ktx", "ktx2");
        return engine;
    }

    /**
     * The engine works with any OpenGL 2 or later context, and is created for one that exists.
     *
     * @return true
     */
    @Override
    public boolean isSupported() {
        return true;
    }

    /*-----------------*\
    | THREAD MANAGEMENT |
    \*-----------------*/

    /**
     * Tests whether this is the context's thread.
     *
     * @return true if called on the thread the engine's context is current on
     */
    public boolean isGlThread() {
        return Thread.currentThread() == glThread;
    }

    /**
     * Checks that this is the context's thread.
     *
     * @throws IllegalStateException if not called on the context's thread
     */
    public void checkGlThread() {
        if (Thread.currentThread() != glThread) {
            throw new IllegalStateException("OpenGL commands must run on the thread the context is current on ("
                    + glThread.getName() + "), not " + Thread.currentThread().getName() + ".");
        }
    }

    /**
     * Runs {@code task} now if called on the context's thread, otherwise the next time the engine
     * runs there. Used to delete OpenGL objects of resources destroyed on other threads.
     *
     * @param task task running OpenGL commands
     */
    public void runOnGlThread(Runnable task) {
        if (isGlThread()) {
            task.run();
        } else {
            glTasks.add(task);
        }
    }

    /**
     * Runs the tasks queued by {@link #runOnGlThread(Runnable)} from other threads. Called when
     * command buffers are submitted and frames presented.
     */
    public void runPendingTasks() {
        checkGlThread();
        for (Runnable r; (r = glTasks.poll()) != null;) {
            try {
                r.run();
            } catch (RuntimeException e) {
                LOGGER.log(Level.SEVERE, "Deferred OpenGL task failed.", e);
            }
        }
    }

    /**
     * Sets whether to check for errors after each command.
     *
     * @param checkErrors whether to check for OpenGL errors after every executed command, which
     *                    is slow but finds the failing command
     */
    public void setCheckErrors(boolean checkErrors) {
        this.checkErrors = checkErrors;
    }

    /**
     * Throws if error checking is on and OpenGL reports an error.
     *
     * @param what description of the commands just run
     */
    public void checkError(Object what) {
        if (checkErrors) {
            int err = glGetError();
            if (err != GL_NO_ERROR) {
                throw new IllegalStateException("OpenGL error 0x" + Integer.toHexString(err) + " after " + what);
            }
        }
    }

    /*----------*\
    | REGISTRIES |
    \*----------*/

    /**
     * Allocates a synthetic handle.
     *
     * @return a unique handle for objects that have no OpenGL name, beyond the range of names
     */
    public static long nextSyntheticHandle() {
        return IDS.getAndIncrement();
    }

    void registerBuffer(long handle, GlBuffer buffer) {
        buffers.put(handle, new WeakReference<>(buffer));
    }

    void unregisterBuffer(long handle) {
        buffers.remove(handle);
    }

    /**
     * Finds a buffer by name.
     *
     * @param handle OpenGL buffer name, as given by {@link GpuBuffer#getHandle()}
     * @return the engine's buffer of that name, or null
     */
    public GlBuffer findBuffer(long handle) {
        WeakReference<GlBuffer> r = buffers.get(handle);
        return r != null ? r.get() : null;
    }

    /**
     * What a texture name refers to, so descriptor artifacts holding only the name can be bound.
     */
    public static final class TextureRef {

        /** Texture target, internal format and mip level count. */
        public final int target, internalFormat, levels;

        TextureRef(int target, int internalFormat, int levels) {
            this.target = target;
            this.internalFormat = internalFormat;
            this.levels = levels;
        }

    }

    void registerTexture(long name, int target, int internalFormat, int levels) {
        textures.put(name, new TextureRef(target, internalFormat, levels));
    }

    void unregisterTexture(long name) {
        textures.remove(name);
    }

    /**
     * Finds a texture by name.
     *
     * @param name OpenGL texture name
     * @return what the texture is, or null if the engine did not create it
     */
    public TextureRef findTexture(long name) {
        return textures.get(name);
    }

    void registerSampler(long handle, Sampler sampler) {
        samplers.put(handle, new WeakReference<>(sampler));
    }

    void unregisterSampler(long handle) {
        samplers.remove(handle);
    }

    /**
     * Finds a sampler by handle.
     *
     * @param handle handle of a sampler created by {@link #createSampler(SamplerInfo)}
     * @return the sampler, or null
     */
    public Sampler findSampler(long handle) {
        WeakReference<Sampler> r = samplers.get(handle);
        return r != null ? r.get() : null;
    }

    /*--------------*\
    | ENGINE OBJECTS |
    \*--------------*/

    @Override
    public GpuBuffer createBuffer(BufferType type, int capacity, Flag<GpuBuffer.Role> roles) {
        return new GlBuffer(this, type, capacity, roles, hasHostShadow(type, roles));
    }

    /**
     * Tests whether buffers keep a host copy.
     *
     * @param type buffer type
     * @param roles roles of the buffer
     * @return whether buffers of {@code type} keep a host copy of their contents
     */
    protected abstract boolean hasHostShadow(BufferType type, Flag<GpuBuffer.Role> roles);

    @Override
    public GpuImage createImage(ImageInfo info) {
        return new GlGpuImage(this, info);
    }

    /**
     * Creates a {@link BufferType#Streaming streaming} buffer of its own, destroyed once
     * {@code cmd} has executed, which on OpenGL is when it is submitted.
     */
    @Override
    public GpuBuffer allocateStaging(CommandBuffer cmd, int capacity) {
        if (!cmd.isRecording()) {
            throw new IllegalStateException("Command buffer is not recording.");
        }
        return MemoryAllocator.destroyOnCompletion(cmd,
                createBuffer(BufferType.Streaming, capacity, Flag.of(GpuBuffer.Role.TransferSrc)));
    }

    @Override
    public int getMinUniformOffsetAlignment() {
        return caps.uniformBufferOffsetAlignment;
    }

    @Override
    public int getMinStorageOffsetAlignment() {
        return caps.storageBufferOffsetAlignment;
    }

    @Override
    public Presenter createPresenter(FrameScheduler scheduler, Window window) {
        if (!(window instanceof GlWindow)) {
            throw new IllegalArgumentException("OpenGL engines present to GlWindows, not " + window.getClass().getName());
        }
        return new GlPresenter(this, scheduler, (GlWindow)window);
    }

    @Override
    public CommandPool createCommandPool(Engine.Queue queue, Flag<CommandPool.Create> flags) {
        // OpenGL has one queue, so compute commands run in order with graphics commands
        return new GlCommandPool(this, flags);
    }

    /**
     * Creates a command buffer of the engine's mode.
     *
     * @param pool pool allocating the buffer
     * @return the command buffer
     */
    protected abstract GlCommandBuffer createCommandBuffer(GlCommandPool pool);

    @Override
    public BinarySemaphore createSemaphore() {
        return new GlBinarySemaphore(this);
    }

    @Override
    public TimelineSemaphore createTimelineSemaphore(long initialPayload) {
        return new GlTimelineSemaphore(this, initialPayload);
    }

    @Override
    public Fence createFence(boolean signaled) {
        return new GlFence(this, signaled);
    }

    @Override
    public DescriptorSetLayout.Builder createDescriptorSetLayout() {
        return new DescriptorSetLayout.AbstractBuilder() {
            @Override
            protected DescriptorSetLayout create(Map<Integer, DescriptorSetLayout.Binding> bindings) {
                return new GlDescriptorSetLayout(GlEngine.this, bindings);
            }
        };
    }

    @Override
    public DescriptorPool createDescriptorPool(int sets, Flag<DescriptorPool.Create> flags, PoolSize... sizes) {
        return new GlDescriptorPool(this, sets, flags);
    }

    @Override
    public DescriptorPlaceholders getDescriptorPlaceholders() {
        if (placeholders == null) {
            placeholders = new DescriptorPlaceholders(this);
        }
        return placeholders;
    }

    @Override
    public PipelineLayout createPipelineLayout(List<DescriptorSetLayout> descriptors, List<PushConstantRange> pushConstants) {
        return new GlPipelineLayout(this, descriptors, pushConstants);
    }

    @Override
    public ShaderModule createShaderModule(ShaderStage stage, String source) {
        return new GlShaderModule(this, stage, source);
    }

    @Override
    public Sampler createSampler(SamplerInfo info) {
        checkGlThread();
        return new GlSampler(this, info);
    }

    @Override
    public ImageView createImageView(GpuImage image, ImageView.Type type, Format format, ColorSwizzle swizzle,
                                     Flag<GpuImage.Aspect> aspects, int baseMipLevel, int mipLevels,
                                     int baseArrayLayer, int arrayLayers) {
        return new GlImageView(this, image, type, format, swizzle, aspects,
                baseMipLevel, mipLevels, baseArrayLayer, arrayLayers);
    }

    @Override
    public Optional<Format> findSupportedFormat(GpuImage.Tiling tiling, Flag<FormatFeature> features, Format... options) {
        for (Format f : options) {
            if (GlEnums.isTexFormatSupported(f, caps)) {
                return Optional.of(f);
            }
        }
        return Optional.empty();
    }

    @Override
    public void waitIdle() {
        checkGlThread();
        runPendingTasks();
        glFinish();
    }

    @Override
    public void destroy() {
        checkGlThread();
        if (placeholders != null) {
            placeholders.destroy();
            placeholders = null;
        }
        framebuffers.destroy();
        lifecycle.destroy();
        ResourceLifecycle.flush();
        runPendingTasks();
    }

    /*----------------*\
    | MODE PROPERTIES  |
    \*----------------*/

    /**
     * Returns the GLSL target version.
     *
     * @return GLSL version shaders are cross compiled to
     */
    public abstract int getGlslVersion();

    /**
     * Tests whether uniform buffers are emulated with plain uniforms.
     *
     * @return true if uniform buffers are emitted as plain uniforms, uploaded from the buffers'
     * host copies for each draw, instead of OpenGL uniform buffers
     */
    public abstract boolean isPlainUniformBuffers();

    /**
     * Tests whether sampler objects are used.
     *
     * @return true if textures are sampled through sampler objects, instead of through the
     * texture's own parameters
     */
    public abstract boolean isSamplerObjects();

    /**
     * Returns the scratch buffer target.
     *
     * @return target to bind buffers to for uploads and downloads, which must not change vertex
     * array state
     */
    public abstract int getScratchBufferTarget();

    /**
     * Returns the capabilities of the context.
     *
     * @return capabilities
     */
    public GlCaps getCaps() {
        return caps;
    }

    /**
     * Returns the tracked state of the context.
     *
     * @return context state
     */
    public GlState getState() {
        return state;
    }

    /**
     * Returns the framebuffer cache.
     *
     * @return framebuffers
     */
    public GlFramebuffers getFramebuffers() {
        return framebuffers;
    }

    /**
     * Returns the engine's resource lifecycle.
     *
     * @return resource lifecycle
     */
    public ResourceLifecycle getLifecycle() {
        return lifecycle;
    }

}
