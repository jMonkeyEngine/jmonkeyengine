package com.jme3.opengl;

import com.jme3.asset.AssetManager;
import com.jme3.backend.Engine;
import com.jme3.backend.FrameScheduler;
import com.jme3.backend.Presenter;
import com.jme3.scene.asset.AssimpSceneLoader;
import com.jme3.texture.plugins.VulkanStbImageLoader;
import com.jme3.texture.plugins.VulkanWebpImageLoader;
import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.vulkan.FormatFeature;
import com.jme3.vulkan.alloc.BufferType;
import com.jme3.vulkan.alloc.MemoryAllocator;
import com.jme3.vulkan.buffer.GpuBuffer;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.commands.CommandPool;
import com.jme3.vulkan.descriptors.DescriptorPlaceholders;
import com.jme3.vulkan.descriptors.DescriptorPool;
import com.jme3.vulkan.descriptors.DescriptorSetLayout;
import com.jme3.vulkan.descriptors.PoolSize;
import com.jme3.vulkan.formats.Format;
import com.jme3.vulkan.images.ColorSwizzle;
import com.jme3.vulkan.images.newimage.EngineImage;
import com.jme3.vulkan.images.newimage.ImageInfo;
import com.jme3.vulkan.images.newimage.ImageView;
import com.jme3.vulkan.images.newimage.Sampler;
import com.jme3.vulkan.images.newimage.SamplerInfo;
import com.jme3.vulkan.material.shader.ShaderModule;
import com.jme3.vulkan.material.shader.ShaderStage;
import com.jme3.vulkan.pipeline.PipelineLayout;
import com.jme3.vulkan.pipeline.PushConstantRange;
import com.jme3.vulkan.sync.BinarySemaphore;
import com.jme3.vulkan.sync.Fence;
import com.jme3.vulkan.sync.TimelineSemaphore;
import com.jme3.vulkan.util.Flag;
import com.jme3.window.GlWindow;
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

import static org.lwjgl.opengl.GL11.glFinish;
import static org.lwjgl.opengl.GL11.glGetError;
import static org.lwjgl.opengl.GL11.GL_NO_ERROR;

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

    protected final GlCaps caps;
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
     * does, and registers loaders creating its images and scenes with {@code assetManager}, as
     * {@link com.jme3.backend.SimpleVulkanEngine} does.
     *
     * @param window window whose context is current
     * @param assetManager asset manager to register the engine's loaders with
     * @return engine for the context
     */
    public static GlEngine create(GlWindow window, AssetManager assetManager) {
        GlEngine engine = create(window);
        assetManager.registerLoader(() -> new AssimpSceneLoader(engine), "gltf", "glb", "fbx", "stl");
        assetManager.registerLoader(() -> new VulkanStbImageLoader(engine),
                "jpg", "jpeg", "png", "gif", "bmp", "tga", "psd", "hdr");
        assetManager.registerLoader(() -> new VulkanWebpImageLoader(engine), "webp");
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
     * @return true if called on the thread the engine's context is current on
     */
    public boolean isGlThread() {
        return Thread.currentThread() == glThread;
    }

    /**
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
     * @return whether buffers of {@code type} keep a host copy of their contents
     */
    protected abstract boolean hasHostShadow(BufferType type, Flag<GpuBuffer.Role> roles);

    @Override
    public EngineImage createImage(ImageInfo info) {
        return new GlEngineImage(this, info);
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
    public ImageView createImageView(EngineImage image, ImageView.Type type, Format format, ColorSwizzle swizzle,
                                     Flag<EngineImage.Aspect> aspects, int baseMipLevel, int mipLevels,
                                     int baseArrayLayer, int arrayLayers) {
        return new GlImageView(this, image, type, format, swizzle, aspects,
                baseMipLevel, mipLevels, baseArrayLayer, arrayLayers);
    }

    @Override
    public Optional<Format> findSupportedFormat(EngineImage.Tiling tiling, Flag<FormatFeature> features, Format... options) {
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
     * @return GLSL version shaders are cross compiled to
     */
    public abstract int getGlslVersion();

    /**
     * @return true if uniform buffers are emitted as plain uniforms, uploaded from the buffers'
     * host copies for each draw, instead of OpenGL uniform buffers
     */
    public abstract boolean isPlainUniformBuffers();

    /**
     * @return true if textures are sampled through sampler objects, instead of through the
     * texture's own parameters
     */
    public abstract boolean isSamplerObjects();

    /**
     * @return target to bind buffers to for uploads and downloads, which must not change vertex
     * array state
     */
    public abstract int getScratchBufferTarget();

    public GlCaps getCaps() {
        return caps;
    }

    public GlState getState() {
        return state;
    }

    public GlFramebuffers getFramebuffers() {
        return framebuffers;
    }

    public ResourceLifecycle getLifecycle() {
        return lifecycle;
    }

}
