package com.jme3.opengl;

import com.jme3.math.IntVector;
import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.vulkan.MemoryProp;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.devices.LogicalDevice;
import com.jme3.vulkan.formats.Format;
import com.jme3.vulkan.images.ColorSwizzle;
import com.jme3.vulkan.images.newimage.EngineImage;
import com.jme3.vulkan.images.newimage.ImageInfo;
import com.jme3.vulkan.images.newimage.ImageView;
import com.jme3.vulkan.images.newimage.QueueOwnership;
import com.jme3.vulkan.util.Flag;

import java.util.logging.Level;
import java.util.logging.Logger;

import static org.lwjgl.opengl.GL45.*;

/**
 * {@link EngineImage} backed by an OpenGL texture, created by {@link GlEngine#createImage}.
 * <p>
 * Views that see the whole image as its own type and format share the image's texture. Other
 * views are OpenGL texture views where the context supports them (OpenGL 4.3 or
 * {@code ARB_texture_view}); without them such views also share the image's texture, so they
 * see all of it.
 * <p>
 * Images can be created off the engine's thread, for example by asset loaders: the texture is
 * then created on the engine's thread before it is first used there.
 */
public class GlEngineImage implements EngineImage {

    private static final Logger LOGGER = Logger.getLogger(GlEngineImage.class.getName());
    private static boolean warnedViews = false;

    private final GlEngine engine;
    private final ImageInfo info;
    private final GlName name;
    private final int target;
    private final GlEnums.TexFormat format;
    private final boolean immutable;
    private final ResourceLifecycle lifecycle;
    private Layout layout;
    // owned by OpenGL's single emulated queue family once used
    private final QueueOwnership ownership = new QueueOwnership(false);

    GlEngineImage(GlEngine engine, ImageInfo info) {
        this.engine = engine;
        this.info = new ImageInfo(info);
        this.layout = info.getLayout();
        GlCaps caps = engine.getCaps();
        format = GlEnums.texFormat(info.getFormat());
        target = targetOf(info);
        immutable = caps.textureStorage && (info.getSamples() <= 1 || caps.atLeast(430));
        name = new GlName(engine, this::createTexture);
        // the destroyer must not reference this, or the leak backstop could never see it
        GlName nm = name;
        lifecycle = new ResourceLifecycle(this, () -> nm.delete(n -> {
            if (n != 0) {
                engine.unregisterTexture(n);
                engine.getFramebuffers().forgetTexture(n);
                engine.getState().forgetTexture(n);
                glDeleteTextures(n);
            }
        }));
        engine.getLifecycle().addDependent(lifecycle);
    }

    /**
     * Creates the texture, on the engine's thread.
     *
     * @return its name
     */
    private int createTexture() {
        IntVector size = info.getSize();
        int levels = info.getMipLevels(), layers = info.getArrayLayers(), samples = info.getSamples();
        int name = glGenTextures();
        engine.getState().activeTexture(0);
        glBindTexture(target, name);
        engine.getState().textureBoundExternally(0, target, name);
        boolean multisample = samples > 1;
        if (immutable) {
            allocateImmutable(size, levels, layers, samples);
        } else {
            allocateMutable(size, levels, layers, samples);
        }
        if (!multisample) {
            // without these a texture with fewer levels than its size allows is incomplete
            glTexParameteri(target, GL_TEXTURE_BASE_LEVEL, 0);
            glTexParameteri(target, GL_TEXTURE_MAX_LEVEL, levels - 1);
            glTexParameteri(target, GL_TEXTURE_MIN_FILTER, levels > 1 ? GL_LINEAR_MIPMAP_LINEAR : GL_LINEAR);
        }
        engine.registerTexture(name, target, format.internal, levels);
        engine.checkError("creating " + info.getFormat() + " image");
        return name;
    }

    /**
     * @return texture target for an image of {@code info}
     */
    static int targetOf(ImageInfo info) {
        int layers = info.getArrayLayers();
        boolean ms = info.getSamples() > 1;
        switch (info.getType()) {
            case OneDemensional: return layers > 1 ? GL_TEXTURE_1D_ARRAY : GL_TEXTURE_1D;
            case ThreeDimensional: return GL_TEXTURE_3D;
            default:
                if (info.getCreateFlags().contains(Create.CubeCompatible) && layers % 6 == 0 && !ms) {
                    return layers == 6 ? GL_TEXTURE_CUBE_MAP : GL_TEXTURE_CUBE_MAP_ARRAY;
                }
                if (layers > 1) {
                    return ms ? GL_TEXTURE_2D_MULTISAMPLE_ARRAY : GL_TEXTURE_2D_ARRAY;
                }
                return ms ? GL_TEXTURE_2D_MULTISAMPLE : GL_TEXTURE_2D;
        }
    }

    private void allocateImmutable(IntVector size, int levels, int layers, int samples) {
        switch (target) {
            case GL_TEXTURE_1D: glTexStorage1D(target, levels, format.internal, size.x); break;
            case GL_TEXTURE_1D_ARRAY: glTexStorage2D(target, levels, format.internal, size.x, layers); break;
            case GL_TEXTURE_2D:
            case GL_TEXTURE_CUBE_MAP: glTexStorage2D(target, levels, format.internal, size.x, size.y); break;
            case GL_TEXTURE_2D_ARRAY:
            case GL_TEXTURE_CUBE_MAP_ARRAY: glTexStorage3D(target, levels, format.internal, size.x, size.y, layers); break;
            case GL_TEXTURE_3D: glTexStorage3D(target, levels, format.internal, size.x, size.y, size.z); break;
            case GL_TEXTURE_2D_MULTISAMPLE: glTexStorage2DMultisample(target, samples, format.internal, size.x, size.y, true); break;
            case GL_TEXTURE_2D_MULTISAMPLE_ARRAY: glTexStorage3DMultisample(target, samples, format.internal, size.x, size.y, layers, true); break;
            default: throw new IllegalStateException();
        }
    }

    private void allocateMutable(IntVector size, int levels, int layers, int samples) {
        if (target == GL_TEXTURE_2D_MULTISAMPLE) {
            glTexImage2DMultisample(target, samples, format.internal, size.x, size.y, true);
            return;
        }
        if (target == GL_TEXTURE_2D_MULTISAMPLE_ARRAY) {
            glTexImage3DMultisample(target, samples, format.internal, size.x, size.y, layers, true);
            return;
        }
        for (int level = 0; level < levels; level++) {
            int w = Math.max(1, size.x >> level), h = Math.max(1, size.y >> level), d = Math.max(1, size.z >> level);
            switch (target) {
                case GL_TEXTURE_1D: texImage(GL_TEXTURE_1D, 1, level, w, 1, 1); break;
                case GL_TEXTURE_1D_ARRAY: texImage(target, 2, level, w, layers, 1); break;
                case GL_TEXTURE_2D: texImage(target, 2, level, w, h, 1); break;
                case GL_TEXTURE_CUBE_MAP:
                    for (int face = 0; face < 6; face++) {
                        texImage(GL_TEXTURE_CUBE_MAP_POSITIVE_X + face, 2, level, w, h, 1);
                    }
                    break;
                case GL_TEXTURE_2D_ARRAY:
                case GL_TEXTURE_CUBE_MAP_ARRAY: texImage(target, 3, level, w, h, layers); break;
                case GL_TEXTURE_3D: texImage(target, 3, level, w, h, d); break;
                default: throw new IllegalStateException();
            }
        }
    }

    private void texImage(int target, int dims, int level, int w, int h, int d) {
        if (format.compressed) {
            int size = compressedSize(info.getFormat(), w, h, d);
            switch (dims) {
                case 1: nglCompressedTexImage1D(target, level, format.internal, w, 0, size, 0L); break;
                case 2: nglCompressedTexImage2D(target, level, format.internal, w, h, 0, size, 0L); break;
                default: nglCompressedTexImage3D(target, level, format.internal, w, h, d, 0, size, 0L); break;
            }
        } else {
            switch (dims) {
                case 1: nglTexImage1D(target, level, format.internal, w, 0, format.format, format.type, 0L); break;
                case 2: nglTexImage2D(target, level, format.internal, w, h, 0, format.format, format.type, 0L); break;
                default: nglTexImage3D(target, level, format.internal, w, h, d, 0, format.format, format.type, 0L); break;
            }
        }
    }

    /**
     * @return bytes of a {@code w} by {@code h} by {@code d} region of a block compressed format
     */
    static int compressedSize(Format f, int w, int h, int d) {
        return ((w + 3) / 4) * ((h + 3) / 4) * d * f.getBytes();
    }

    /**
     * Creates the OpenGL object behind {@code view}, a view of this image. A view that sees all
     * of the image as it is shares the image's texture; others are texture views, where OpenGL
     * supports them.
     *
     * @param view view of this image, whose properties are all set
     * @return the view's backing, which does not reference {@code view}
     */
    GlImageView.Backing createViewBacking(ImageView view) {
        if (sharesTexture(view)) {
            return new SharedView(name);
        }
        if (!immutable || !engine.getCaps().textureView) {
            if (!warnedViews) {
                warnedViews = true;
                LOGGER.log(Level.WARNING, "OpenGL texture views are unavailable; partial or reformatted image views see the whole image.");
            }
            return new SharedView(name);
        }
        return new TextureView(engine, this, view);
    }

    private boolean sharesTexture(ImageView view) {
        int viewTarget = GlEnums.viewTarget(view.getType(), info.getSamples());
        return viewTarget == target && view.getFormat() == info.getFormat()
                && view.getBaseMipLevel() == 0 && view.getMipLevels() >= info.getMipLevels()
                && view.getBaseArrayLayer() == 0 && view.getArrayLayers() >= info.getArrayLayers()
                && isIdentity(view.getSwizzle());
    }

    private static boolean isIdentity(ColorSwizzle s) {
        return isIdentity(s.getR(), ColorSwizzle.Component.R) && isIdentity(s.getG(), ColorSwizzle.Component.G)
                && isIdentity(s.getB(), ColorSwizzle.Component.B) && isIdentity(s.getA(), ColorSwizzle.Component.A);
    }

    private static boolean isIdentity(ColorSwizzle.Component c, ColorSwizzle.Component self) {
        return c == ColorSwizzle.Component.Identity || c == self;
    }

    /**
     * View sharing the image's texture.
     */
    private static final class SharedView implements GlImageView.Backing {

        private final GlName name;

        SharedView(GlName name) {
            this.name = name;
        }

        @Override
        public long getHandle() {
            return name.get();
        }

        @Override
        public void destroy() {
            // the texture belongs to the image
        }

    }

    /**
     * View that is an OpenGL texture view, created on the engine's thread when first asked for
     * its handle.
     */
    private static final class TextureView implements GlImageView.Backing {

        private final GlEngine engine;
        private final GlName imageName;
        private final int target, internal, minLevel, levels, minLayer, layers;
        private final int[] swizzle;
        private int name = 0;
        private boolean destroyed = false;

        TextureView(GlEngine engine, GlEngineImage image, ImageView view) {
            this.engine = engine;
            this.imageName = image.name;
            this.target = GlEnums.viewTarget(view.getType(), image.getSamples());
            this.internal = GlEnums.texFormat(view.getFormat()).internal;
            this.minLevel = view.getBaseMipLevel();
            this.levels = Math.min(view.getMipLevels(), image.getMipLevels() - minLevel);
            this.minLayer = view.getBaseArrayLayer();
            this.layers = Math.min(view.getArrayLayers(), image.getArrayLayers() - minLayer);
            ColorSwizzle s = view.getSwizzle();
            swizzle = new int[] {GlEnums.swizzle(s.getR(), GL_RED), GlEnums.swizzle(s.getG(), GL_GREEN),
                    GlEnums.swizzle(s.getB(), GL_BLUE), GlEnums.swizzle(s.getA(), GL_ALPHA)};
        }

        @Override
        public synchronized long getHandle() {
            if (name == 0 && !destroyed) {
                engine.checkGlThread();
                name = glGenTextures();
                glTextureView(name, target, imageName.get(), internal, minLevel, levels, minLayer, layers);
                engine.getState().activeTexture(0);
                glBindTexture(target, name);
                engine.getState().textureBoundExternally(0, target, name);
                if (target != GL_TEXTURE_2D_MULTISAMPLE && target != GL_TEXTURE_2D_MULTISAMPLE_ARRAY) {
                    glTexParameteriv(target, GL_TEXTURE_SWIZZLE_RGBA, swizzle);
                }
                engine.registerTexture(name, target, internal, levels);
            }
            return name;
        }

        @Override
        public synchronized void destroy() {
            destroyed = true;
            int n = name;
            name = 0;
            if (n != 0) {
                engine.unregisterTexture(n);
                engine.runOnGlThread(() -> {
                    engine.getFramebuffers().forgetTexture(n);
                    engine.getState().forgetTexture(n);
                    glDeleteTextures(n);
                });
            }
        }

    }

    /**
     * @return engine that created this image
     */
    GlEngine getEngine() {
        return engine;
    }

    /**
     * @return texture target of the image's texture
     */
    public int getTarget() {
        return target;
    }

    /**
     * @return OpenGL storage and transfer formats of the image
     */
    public GlEnums.TexFormat getTexFormat() {
        return format;
    }

    /**
     * Not available: OpenGL images belong to no Vulkan device.
     *
     * @return null
     */
    @Override
    public LogicalDevice<?> getDevice() {
        return null;
    }

    @Override
    public long getHandle() {
        return name.get();
    }

    @Override
    public Type getType() {
        return info.getType();
    }

    @Override
    public Format getFormat() {
        return info.getFormat();
    }

    @Override
    public Layout getLayout() {
        return layout;
    }

    @Override
    public IntVector getSize() {
        return info.getSize();
    }

    @Override
    public int getSamples() {
        return info.getSamples();
    }

    @Override
    public int getMipLevels() {
        return info.getMipLevels();
    }

    @Override
    public int getArrayLayers() {
        return info.getArrayLayers();
    }

    @Override
    public Tiling getTiling() {
        return info.getTiling();
    }

    @Override
    public Flag<Role> getRoles() {
        return info.getRoles();
    }

    @Override
    public Flag<Create> getCreateFlags() {
        return info.getCreateFlags();
    }

    @Override
    public Flag<MemoryProp> getMemoryProperties() {
        return Flag.of(MemoryProp.DeviceLocal);
    }

    /**
     * Records the transition with {@code cmd}, which in OpenGL is at most a memory barrier, and
     * keeps {@code layout} as the image's layout.
     */
    @Override
    public boolean isMipmapGenerationSupported() {
        return info.getSamples() == 1
                && info.getRoles().contains(Flag.of(Role.TransferSrc, Role.TransferDst))
                && GlEnums.isMipmapGenerationSupported(info.getFormat(), engine.getCaps());
    }

    @Override
    public void transitionLayout(CommandBuffer cmd, Layout layout) {
        ownership.acquire(cmd, this, this.layout);
        cmd.cmdTransitionLayout(this, this.layout, layout);
        this.layout = layout;
    }

    @Override
    public int getQueueFamily() {
        return ownership.getFamily();
    }

    @Override
    public void releaseOwnership(CommandBuffer cmd, int dstFamily) {
        ownership.release(cmd, this, layout, dstFamily);
    }

    @Override
    public ResourceLifecycle getLifecycle() {
        return lifecycle;
    }

}
