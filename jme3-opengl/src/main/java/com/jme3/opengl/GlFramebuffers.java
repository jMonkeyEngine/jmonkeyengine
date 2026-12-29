package com.jme3.opengl;

import com.jme3.image.GpuImage;
import com.jme3.image.ImageView;

import java.util.*;

import static org.lwjgl.opengl.GL45.*;

/**
 * Framebuffer objects of an OpenGL engine, cached by their attachments, and the resolution of
 * engine images and views to OpenGL textures.
 */
public class GlFramebuffers {

    /**
     * An OpenGL texture, or a level and layer range of one.
     */
    public static final class Tex {

        /** Texture name and target, the mip level, and the first layer and number of layers. */
        public final int name, target, level, layer, layers;
        /** Formats of the texture. */
        public final GlEnums.TexFormat format;

        Tex(int name, int target, int level, int layer, int layers, GlEnums.TexFormat format) {
            this.name = name;
            this.target = target;
            this.level = level;
            this.layer = layer;
            this.layers = layers;
            this.format = format;
        }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof Tex)) return false;
            Tex t = (Tex)o;
            return name == t.name && target == t.target && level == t.level && layer == t.layer && layers == t.layers;
        }

        @Override
        public int hashCode() {
            return Objects.hash(name, target, level, layer, layers);
        }

    }

    private final GlEngine engine;
    private final Map<List<Object>, Integer> cache = new HashMap<>();
    private int scratchRead, scratchDraw;

    GlFramebuffers(GlEngine engine) {
        this.engine = engine;
    }

    /**
     * Returns the texture target of an image.
     *
     * @param img an image of the engine, or a {@code GlImage}
     * @return texture target of the image's texture
     */
    public static int targetOf(GpuImage img) {
        if (img instanceof GlGpuImage) {
            return ((GlGpuImage)img).getTarget();
        }
        int layers = img.getArrayLayers();
        boolean ms = img.getSamples() > 1;
        switch (img.getType()) {
            case OneDemensional: return layers > 1 ? GL_TEXTURE_1D_ARRAY : GL_TEXTURE_1D;
            case ThreeDimensional: return GL_TEXTURE_3D;
            default:
                if (img.getCreateFlags().contains(GpuImage.Create.CubeCompatible) && layers % 6 == 0 && !ms) {
                    return layers == 6 ? GL_TEXTURE_CUBE_MAP : GL_TEXTURE_CUBE_MAP_ARRAY;
                }
                if (layers > 1) return ms ? GL_TEXTURE_2D_MULTISAMPLE_ARRAY : GL_TEXTURE_2D_ARRAY;
                return ms ? GL_TEXTURE_2D_MULTISAMPLE : GL_TEXTURE_2D;
        }
    }

    /**
     * Resolves a whole image, creating and uploading the texture of a {@code GlImage} first.
     *
     * @param img image of the engine, or a {@code GlImage}
     * @return the image's texture
     */
    public Tex resolve(GpuImage img) {
        int target = targetOf(img);
        int name = prepare(img, target);
        return new Tex(name, target, 0, 0, img.getArrayLayers(), GlEnums.texFormat(img.getFormat()));
    }

    /**
     * Resolves a view to the texture and range a framebuffer attaches.
     *
     * @param view view of an image of the engine, or of a {@code GlImage}
     * @return the viewed texture and range
     */
    public Tex resolve(ImageView view) {
        GpuImage img = view.getImage();
        // a GlImage's texture takes the target it is first used with, which its views decide
        int imageTarget = img instanceof GlImage
                ? GlEnums.viewTarget(view.getType(), img.getSamples()) : targetOf(img);
        int imageName = prepare(img, imageTarget);
        long handle = view.getHandle();
        if (handle == 0 || handle == imageName) {
            // the view shares the image's texture, so its range selects part of it
            return new Tex(imageName, imageTarget, view.getBaseMipLevel(), view.getBaseArrayLayer(),
                    view.getArrayLayers(), GlEnums.texFormat(img.getFormat()));
        }
        GlEngine.TextureRef ref = engine.findTexture(handle);
        int target = ref != null ? ref.target : GlEnums.viewTarget(view.getType(), img.getSamples());
        return new Tex((int)handle, target, 0, 0, view.getArrayLayers(), GlEnums.texFormat(view.getFormat()));
    }

    /**
     * Makes sure the texture of {@code img} exists and is up to date.
     *
     * @return the texture's name
     */
    private int prepare(GpuImage img, int target) {
        if (img instanceof GlImage) {
            GlImage gi = (GlImage)img;
            if (gi.getHandle() == 0 || gi.isUpdateNeeded()) {
                engine.getState().activeTexture(0);
                gi.update(target);
                engine.getState().textureBoundExternally(0, target, (int)gi.getHandle());
            }
        }
        return (int)img.getHandle();
    }

    /**
     * Gets the framebuffer with the given attachments, creating it on first use.
     *
     * @param colors color attachments, in order
     * @param depthStencil depth and/or stencil attachment, or null
     * @param depthPoint attachment point of {@code depthStencil}
     * @return the framebuffer's name
     */
    public int get(List<Tex> colors, Tex depthStencil, int depthPoint) {
        List<Object> key = new ArrayList<>(colors);
        key.add(depthStencil);
        key.add(depthPoint);
        Integer fbo = cache.get(key);
        if (fbo != null) {
            return fbo;
        }
        int id = glGenFramebuffers();
        engine.getState().bindFramebuffer(id);
        for (int i = 0; i < colors.size(); i++) {
            attach(GL_COLOR_ATTACHMENT0 + i, colors.get(i));
        }
        if (depthStencil != null) {
            attach(depthPoint, depthStencil);
        }
        if (colors.isEmpty()) {
            glDrawBuffer(GL_NONE);
            glReadBuffer(GL_NONE);
        } else {
            int[] buffers = new int[colors.size()];
            for (int i = 0; i < buffers.length; i++) {
                buffers[i] = GL_COLOR_ATTACHMENT0 + i;
            }
            glDrawBuffers(buffers);
            glReadBuffer(GL_COLOR_ATTACHMENT0);
        }
        checkComplete();
        cache.put(key, id);
        return id;
    }

    /**
     * Attaches one texture to a scratch framebuffer, for copies, reads and blits.
     *
     * @param read true for the read framebuffer, false for the draw framebuffer
     * @param point attachment point
     * @param tex texture to attach, at its level and first layer
     * @return the framebuffer's name, bound to its target
     */
    public int scratch(boolean read, int point, Tex tex) {
        int target = read ? GL_READ_FRAMEBUFFER : GL_DRAW_FRAMEBUFFER;
        int id;
        if (read) {
            if (scratchRead == 0) scratchRead = glGenFramebuffers();
            id = scratchRead;
            engine.getState().bindReadFramebuffer(id);
        } else {
            if (scratchDraw == 0) scratchDraw = glGenFramebuffers();
            id = scratchDraw;
            engine.getState().bindDrawFramebuffer(id);
        }
        // only one attachment is used at a time
        for (int p : new int[] {GL_COLOR_ATTACHMENT0, GL_DEPTH_ATTACHMENT, GL_STENCIL_ATTACHMENT}) {
            glFramebufferTexture2D(target, p, GL_TEXTURE_2D, 0, 0);
        }
        attachSingle(target, point, tex, tex.layer);
        if (point == GL_COLOR_ATTACHMENT0) {
            if (read) glReadBuffer(GL_COLOR_ATTACHMENT0);
            else glDrawBuffer(GL_COLOR_ATTACHMENT0);
        } else {
            if (read) glReadBuffer(GL_NONE);
            else glDrawBuffer(GL_NONE);
        }
        return id;
    }

    private void attach(int point, Tex tex) {
        boolean arrayed = tex.target == GL_TEXTURE_2D_ARRAY || tex.target == GL_TEXTURE_CUBE_MAP_ARRAY
                || tex.target == GL_TEXTURE_3D || tex.target == GL_TEXTURE_CUBE_MAP
                || tex.target == GL_TEXTURE_2D_MULTISAMPLE_ARRAY || tex.target == GL_TEXTURE_1D_ARRAY;
        if (arrayed && tex.layers > 1 && tex.layer == 0 && engine.getCaps().geometryShaders) {
            // layered attachment, for rendering to several layers at once
            glFramebufferTexture(GL_FRAMEBUFFER, point, tex.name, tex.level);
        } else {
            attachSingle(GL_FRAMEBUFFER, point, tex, tex.layer);
        }
    }

    private static void attachSingle(int fbTarget, int point, Tex tex, int layer) {
        switch (tex.target) {
            case GL_TEXTURE_CUBE_MAP:
                glFramebufferTexture2D(fbTarget, point, GL_TEXTURE_CUBE_MAP_POSITIVE_X + layer, tex.name, tex.level);
                break;
            case GL_TEXTURE_2D:
            case GL_TEXTURE_2D_MULTISAMPLE:
                glFramebufferTexture2D(fbTarget, point, tex.target, tex.name, tex.level);
                break;
            case GL_TEXTURE_1D:
                glFramebufferTexture1D(fbTarget, point, tex.target, tex.name, tex.level);
                break;
            default:
                glFramebufferTextureLayer(fbTarget, point, tex.name, tex.level, layer);
                break;
        }
    }

    private static void checkComplete() {
        int status = glCheckFramebufferStatus(GL_FRAMEBUFFER);
        if (status != GL_FRAMEBUFFER_COMPLETE) {
            String reason;
            switch (status) {
                case GL_FRAMEBUFFER_INCOMPLETE_ATTACHMENT: reason = "incomplete attachment"; break;
                case GL_FRAMEBUFFER_INCOMPLETE_MISSING_ATTACHMENT: reason = "missing attachment"; break;
                case GL_FRAMEBUFFER_UNSUPPORTED: reason = "unsupported attachment formats"; break;
                case GL_FRAMEBUFFER_INCOMPLETE_MULTISAMPLE: reason = "attachments differ in samples"; break;
                case GL_FRAMEBUFFER_INCOMPLETE_LAYER_TARGETS: reason = "attachments differ in layering"; break;
                default: reason = "status 0x" + Integer.toHexString(status); break;
            }
            throw new IllegalStateException("Framebuffer is incomplete: " + reason + ".");
        }
    }

    /**
     * Deletes the framebuffers that attach texture {@code name}, which is being deleted. Called
     * on the engine's thread.
     */
    void forgetTexture(int name) {
        boolean any = false;
        for (Iterator<Map.Entry<List<Object>, Integer>> it = cache.entrySet().iterator(); it.hasNext();) {
            Map.Entry<List<Object>, Integer> e = it.next();
            for (Object o : e.getKey()) {
                if (o instanceof Tex && ((Tex)o).name == name) {
                    glDeleteFramebuffers(e.getValue());
                    it.remove();
                    any = true;
                    break;
                }
            }
        }
        if (any) {
            engine.getState().forgetFramebuffers();
        }
    }

    void destroy() {
        for (int id : cache.values()) {
            glDeleteFramebuffers(id);
        }
        cache.clear();
        if (scratchRead != 0) glDeleteFramebuffers(scratchRead);
        if (scratchDraw != 0) glDeleteFramebuffers(scratchDraw);
        scratchRead = scratchDraw = 0;
        engine.getState().forgetFramebuffers();
    }

}
