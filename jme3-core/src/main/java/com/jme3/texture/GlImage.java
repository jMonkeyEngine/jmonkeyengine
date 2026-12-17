/*
 * Copyright (c) 2009-2024 jMonkeyEngine
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are
 * met:
 *
 * * Redistributions of source code must retain the above copyright
 *   notice, this list of conditions and the following disclaimer.
 *
 * * Redistributions in binary form must reproduce the above copyright
 *   notice, this list of conditions and the following disclaimer in the
 *   documentation and/or other materials provided with the distribution.
 *
 * * Neither the name of 'jMonkeyEngine' nor the names of its contributors
 *   may be used to endorse or promote products derived from this software
 *   without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS
 * "AS IS" AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED
 * TO, THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR
 * PURPOSE ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR
 * CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL,
 * EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO,
 * PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR
 * PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF
 * LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING
 * NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.jme3.texture;

import com.jme3.export.InputCapsule;
import com.jme3.export.JmeExporter;
import com.jme3.export.JmeImporter;
import com.jme3.export.OutputCapsule;
import com.jme3.export.Savable;
import com.jme3.math.FastMath;
import com.jme3.texture.image.ColorSpace;
import com.jme3.texture.image.LastTextureState;
import com.jme3.math.IntVector;
import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.devices.LogicalDevice;
import com.jme3.vulkan.formats.Format;
import com.jme3.vulkan.images.newimage.EngineImage;
import com.jme3.vulkan.images.newimage.ImageView;
import com.jme3.vulkan.images.newimage.QueueOwnership;
import com.jme3.vulkan.MemoryProp;
import com.jme3.vulkan.OpenGLEnums;
import com.jme3.vulkan.util.Flag;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.lwjgl.opengl.GL45.*;

/**
 * <code>Image</code> defines a data format for a graphical image. The image
 * is defined by a format, a height and width, and the image data. The width and
 * height must be greater than 0. The data is contained in a byte buffer, and
 * should be packed before creation of the image object.
 * <p>
 * The image owns an OpenGL texture, which it creates and uploads its data to on the next
 * {@link #update(int)} after the image changes, and deletes when it is
 * {@link #destroy() destroyed}. Every OpenGL call is made by those methods, so they must be
 * called with an OpenGL context current, on the thread that owns it. The same holds for
 * {@link ResourceLifecycle#flush()} if the image is garbage-collected without being destroyed.
 *
 * @author Mark Powell
 * @author Joshua Slack
 * @version $Id: Image.java 4131 2009-03-19 20:15:28Z blaine.dev $
 */
public class GlImage implements EngineImage, Savable, Cloneable {

    // image attributes
    protected Format format;
    protected int width, height, depth;
    protected int[] mipMapSizes;
    protected ArrayList<ByteBuffer> data;
    protected int multiSamples = 1;
    protected ColorSpace colorSpace = null;
//    protected int mipOffset = 0;

    // attributes relating to GL object
    protected boolean mipsWereGenerated = false;
    protected boolean needGeneratedMips = false;
    protected LastTextureState lastTextureState = new LastTextureState();
    private boolean updateNeeded = true;
    private Handle handle;
    private EngineImage.Layout layout = EngineImage.Layout.Undefined;
    // owned by OpenGL's single emulated queue family once used
    private QueueOwnership ownership = new QueueOwnership(false);
    private ResourceLifecycle lifecycle;

    /**
     * Holds the OpenGL texture id, which is only generated on the first {@link #update(int)},
     * so the lifecycle's destroyer can reach it without referencing the image.
     */
    private static class Handle {

        private int id = 0;
        private boolean destroyed = false;

        private void delete() {
            if (id != 0) {
                glDeleteTextures(id);
                id = 0;
            }
            destroyed = true;
        }

    }

    private void initHandle() {
        Handle h = handle = new Handle();
        // the destroyer must not reference this, or the leak backstop could never see it
        lifecycle = new ResourceLifecycle(this, h::delete);
    }

    @Override
    public ResourceLifecycle getLifecycle() {
        return lifecycle;
    }

    /**
     * Gets the target to bind a texture of {@code type} to.
     *
     * @param type texture type
     * @param samples samples per pixel, more than 1 for a multisampled texture
     * @return OpenGL texture target
     */
    public static int getTarget(GlTexture.Type type, int samples) {
        switch (type) {
            case TwoDimensional: return samples > 1 ? GL_TEXTURE_2D_MULTISAMPLE : GL_TEXTURE_2D;
            case TwoDimensionalArray: return samples > 1 ? GL_TEXTURE_2D_MULTISAMPLE_ARRAY : GL_TEXTURE_2D_ARRAY;
            case ThreeDimensional: return GL_TEXTURE_3D;
            case CubeMap: return GL_TEXTURE_CUBE_MAP;
            default: throw new UnsupportedOperationException("Unsupported texture type: " + type);
        }
    }

    /**
     * Binds this image's texture to {@code type}'s target of the active texture unit, creating
     * it and uploading the image data first if the image changed since the last update.
     *
     * @param type type of texture the image is used as
     * @see #update(int)
     */
    public void update(GlTexture.Type type) {
        update(getTarget(type, multiSamples));
    }

    /**
     * Binds this image's texture to {@code target} of the active texture unit, creating it and
     * uploading the image data first if the image changed since the last update. Mipmaps are
     * generated after uploading if a texture {@link #isGeneratedMipmapsRequired() requires}
     * them and the data has none.
     * <p>
     * Must be called with an OpenGL context current. A texture always keeps the target it was
     * first bound to.
     *
     * @param target OpenGL texture target, such as {@code GL_TEXTURE_2D}
     * @throws IllegalStateException if this image was destroyed
     */
    public void update(int target) {
        if (handle.destroyed) {
            throw new IllegalStateException("Image was destroyed.");
        }
        if (handle.id == 0) {
            handle.id = glGenTextures();
            updateNeeded = true;
        }
        glBindTexture(target, handle.id);
        if (updateNeeded) {
            upload(target);
            updateNeeded = false;
        }
        if (needGeneratedMips && !mipsWereGenerated && !isMultisampleTarget(target)) {
            glGenerateMipmap(target);
            mipsWereGenerated = true;
        }
    }

    private static boolean isMultisampleTarget(int target) {
        return target == GL_TEXTURE_2D_MULTISAMPLE || target == GL_TEXTURE_2D_MULTISAMPLE_ARRAY;
    }

    /**
     * Allocates the bound texture at {@code target} and uploads every mip level of the data.
     */
    private void upload(int target) {
        int internal = OpenGLEnums.instance.getFormatEnum(format);
        int pixelFormat = OpenGLEnums.instance.getPixelFormat(format);
        int pixelType = OpenGLEnums.instance.getPixelType(format);
        int layers = getUploadLayers(target);
        if (isMultisampleTarget(target)) {
            if (target == GL_TEXTURE_2D_MULTISAMPLE) {
                glTexImage2DMultisample(target, multiSamples, internal, width, height, true);
            } else {
                glTexImage3DMultisample(target, multiSamples, internal, width, height, layers, true);
            }
            return;
        }
        // image rows are tightly packed
        glPixelStorei(GL_UNPACK_ALIGNMENT, 1);
        int levels = mipMapSizes != null ? mipMapSizes.length : 1;
        int offset = 0;
        for (int level = 0; level < levels; level++) {
            int w = Math.max(width >> level, 1);
            int h = Math.max(height >> level, 1);
            int size = mipMapSizes != null ? mipMapSizes[level] : -1;
            switch (target) {
                case GL_TEXTURE_2D:
                    glTexImage2D(target, level, internal, w, h, 0, pixelFormat, pixelType, slice(0, offset, size));
                    break;
                case GL_TEXTURE_CUBE_MAP:
                    for (int face = 0; face < 6; face++) {
                        glTexImage2D(GL_TEXTURE_CUBE_MAP_POSITIVE_X + face, level, internal, w, h, 0,
                                pixelFormat, pixelType, slice(face, offset, size));
                    }
                    break;
                case GL_TEXTURE_3D:
                case GL_TEXTURE_2D_ARRAY: {
                    int d = target == GL_TEXTURE_3D ? Math.max(layers >> level, 1) : layers;
                    if (data == null || data.size() <= 1) {
                        // a single buffer holds every slice or layer
                        glTexImage3D(target, level, internal, w, h, d, 0, pixelFormat, pixelType, slice(0, offset, size));
                    } else {
                        // one buffer per slice or layer
                        glTexImage3D(target, level, internal, w, h, d, 0, pixelFormat, pixelType, (ByteBuffer)null);
                        for (int z = 0; z < d && z < data.size(); z++) {
                            ByteBuffer s = slice(z, offset, size);
                            if (s != null) {
                                glTexSubImage3D(target, level, 0, 0, z, w, h, 1, pixelFormat, pixelType, s);
                            }
                        }
                    }
                    break;
                }
                default:
                    throw new UnsupportedOperationException("Unsupported texture target: " + target);
            }
            if (size > 0) {
                offset += size;
            }
        }
        if (mipMapSizes != null) {
            glTexParameteri(target, GL_TEXTURE_MAX_LEVEL, levels - 1);
        } else if (!needGeneratedMips) {
            // without mipmaps, mipmapped filtering would leave the texture incomplete
            glTexParameteri(target, GL_TEXTURE_MAX_LEVEL, 0);
        }
    }

    /**
     * Gets how many slices (3D) or layers (arrays) the image has.
     */
    private int getUploadLayers(int target) {
        if (target == GL_TEXTURE_3D) {
            return Math.max(depth, 1);
        }
        if (data != null && data.size() > 1) {
            return data.size();
        }
        return Math.max(depth, 1);
    }

    /**
     * Gets the bytes of one mip level of data buffer {@code index}, or null if there is no
     * such buffer.
     *
     * @param size size of the level in bytes, or negative for the rest of the buffer
     */
    private ByteBuffer slice(int index, int offset, int size) {
        if (data == null || index >= data.size() || data.get(index) == null) {
            return null;
        }
        ByteBuffer d = data.get(index).duplicate();
        d.position(offset);
        if (size >= 0) {
            d.limit(offset + size);
        }
        return d.slice();
    }

    /**
     * Marks the image data as changed, so it is uploaded on the next {@link #update(int)}.
     */
    public void setUpdateNeeded() {
        updateNeeded = true;
    }

    /**
     * Marks the image data as uploaded, e.g. after the texture was rendered to, so the next
     * {@link #update(int)} doesn't overwrite it.
     */
    public void clearUpdateNeeded() {
        updateNeeded = false;
    }

    /**
     * @return true if the image data is uploaded on the next {@link #update(int)}
     */
    public boolean isUpdateNeeded() {
        return updateNeeded;
    }

    /**
     * Not supported: OpenGL images don't belong to a Vulkan device.
     *
     * @throws UnsupportedOperationException always
     */
    @Override
    public LogicalDevice<?> getDevice() {
        throw new UnsupportedOperationException("OpenGL images don't belong to a Vulkan device.");
    }

    /**
     * @return OpenGL texture id, or 0 if the texture is not created yet
     */
    @Override
    public long getHandle() {
        return handle.id;
    }

    @Override
    public EngineImage.Type getType() {
        return depth > 1 ? EngineImage.Type.ThreeDimensional : EngineImage.Type.TwoDimensional;
    }

    /**
     * OpenGL has no image layouts, but the layout last {@link #transitionLayout transitioned to}
     * is kept, so code written for any graphics API can track it.
     *
     * @return layout last transitioned to
     */
    @Override
    public EngineImage.Layout getLayout() {
        return layout;
    }

    @Override
    public IntVector getSize() {
        return new IntVector(width, height, Math.max(depth, 1));
    }

    @Override
    public int getSamples() {
        return multiSamples;
    }

    @Override
    public int getMipLevels() {
        return mipMapSizes != null ? mipMapSizes.length : 1;
    }

    /**
     * @return number of data buffers for array and cube map images (each buffer is one layer
     * or face), or 1 for 3D images, whose buffers are depth slices
     */
    @Override
    public int getArrayLayers() {
        return depth > 1 || data == null ? 1 : Math.max(data.size(), 1);
    }

    @Override
    public EngineImage.Tiling getTiling() {
        return EngineImage.Tiling.Optimal;
    }

    @Override
    public Flag<EngineImage.Role> getRoles() {
        return Flag.of(EngineImage.Role.Sampled, EngineImage.Role.TransferDst);
    }

    @Override
    public Flag<EngineImage.Create> getCreateFlags() {
        return Flag.empty();
    }

    @Override
    public Flag<MemoryProp> getMemoryProperties() {
        return Flag.empty();
    }

    /**
     * Records the transition with {@code cmd}, which for OpenGL command buffers is at most a memory
     * barrier, and keeps {@code layout} as this image's layout.
     *
     * @param cmd command buffer
     * @param layout layout to transition to
     */
    @Override
    public void transitionLayout(CommandBuffer cmd, EngineImage.Layout layout) {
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

    /**
     * The mip levels of this image are generated from its host data, by
     * {@link com.jme3.util.MipMapGenerator#generateMipMaps(GlImage)}, or by OpenGL when the texture
     * is uploaded if a texture {@link #isGeneratedMipmapsRequired() requires} them, not by
     * command buffers.
     *
     * @return false
     */
    @Override
    public boolean isMipmapGenerationSupported() {
        return false;
    }

    /**
     * Creates a view object that refers to this image's OpenGL texture. The texture is created
     * lazily by {@link #update(int)}, so the view's handle is only nonzero once it has been.
     * <p>
     * The texture is allocated with mutable storage, which OpenGL cannot create texture views of,
     * so a view always sees the whole texture, whatever range or format it was created with.
     *
     * @param view view of this image
     * @return the native view
     */
    @Override
    public ImageView.Native createNativeView(ImageView view) {
        Handle h = handle;
        return new ImageView.Native() {
            @Override
            public long getHandle() {
                return h.id;
            }
            @Override
            public void destroy() {
                // the texture belongs to the image
            }
        };
    }

    /**
     * Internal use only.
     * The renderer stores the texture state set from the last texture,
     * so it doesn't have to change it unless necessary. 
     * 
     * @return The image parameter state.
     */
    public LastTextureState getLastTextureState() {
        return lastTextureState;
    }
    
    /**
     * Internal use only. 
     * The renderer marks which images have generated mipmaps in VRAM
     * and which do not, so it can generate them as needed.
     * 
     * @param generated If mipmaps were generated or not.
     */
    public void setMipmapsGenerated(boolean generated) {
        this.mipsWereGenerated = generated;
    }
    
    /**
     * Internal use only.
     * Check if the renderer has generated mipmaps for this image in VRAM
     * or not.
     * 
     * @return If mipmaps were generated already.
     */
    public boolean isMipmapsGenerated() {
        return mipsWereGenerated;
    }
    
    /**
     * (Package private) Called by {@link GlTexture} when
     * {@link #isMipmapsGenerated() } is false in order to generate
     * mipmaps for this image.
     */
    void setNeedGeneratedMipmaps() {
        needGeneratedMips = true;
    }
    
    /**
     * @return True if the image needs to have mipmaps generated
     * for it (as requested by the texture). This stays true even
     * after mipmaps have been generated.
     */
    public boolean isGeneratedMipmapsRequired() {
        return needGeneratedMips;
    }
    
    /**
     * Determine if the image is NPOT.
     *
     * @return if the image is a non-power-of-2 image, e.g. having dimensions
     * that are not powers of 2.
     */
    public boolean isNPOT() {
        return width != 0 && height != 0
                && (!FastMath.isPowerOfTwo(width) || !FastMath.isPowerOfTwo(height));
    }
    
    /**
     * Forgets the OpenGL texture without deleting it, e.g. after the OpenGL context was lost
     * along with every texture in it. The texture is created again on the next update.
     */
    public void resetObject() {
        handle.id = 0;
        this.mipsWereGenerated = false;
        this.lastTextureState.reset();
        setUpdateNeeded();
    }

    /**
     * @return A shallow clone of this image. The data is not cloned. The clone has its own
     * OpenGL texture, created on its first update.
     */
    @Override
    public GlImage clone(){
        GlImage clone;
        try {
            clone = (GlImage) super.clone();
        } catch (CloneNotSupportedException e) {
            throw new AssertionError(e);
        }
        clone.initHandle();
        clone.layout = EngineImage.Layout.Undefined;
        clone.ownership = new QueueOwnership(false);
        clone.mipMapSizes = mipMapSizes != null ? mipMapSizes.clone() : null;
        clone.data = data != null ? new ArrayList<>(data) : null;
        clone.lastTextureState = new LastTextureState();
        clone.mipsWereGenerated = mipMapSizes != null;
        clone.setUpdateNeeded();
        return clone;
    }

    /**
     * Constructor instantiates a new <code>Image</code> object. All values
     * are undefined.
     */
    public GlImage() {
        data = new ArrayList<ByteBuffer>(1);
        initHandle();
    }

    /**
     * Constructor instantiates a new <code>Image</code> object. The
     * attributes of the image are defined during construction.
     *
     * @param format
     *            the data format of the image.
     * @param width
     *            the width of the image.
     * @param height
     *            the height of the image.
     * @param depth
     *            the desired image depth
     * @param data
     *            the image data.
     * @param mipMapSizes
     *            the array of mipmap sizes, or null for no mipmaps.
     * @param colorSpace 
     *            the colorSpace of the image      
     */
    public GlImage(Format format, int width, int height, int depth, ArrayList<ByteBuffer> data,
                   int[] mipMapSizes, ColorSpace colorSpace) {
        
        this();

        if (mipMapSizes != null) {
            if (mipMapSizes.length <= 1) {
                mipMapSizes = null;
            } else {
                needGeneratedMips = false;
                mipsWereGenerated = true;
            }
        }

        setFormat(format);
        this.width = width;
        this.height = height;
        this.data = data;
        this.depth = depth;
        this.mipMapSizes = mipMapSizes;
        this.colorSpace = colorSpace;
    }

    /**
     * @see #GlImage(Format, int, int, int, java.util.ArrayList, int[], com.jme3.texture.image.ColorSpace)
     * @param format the desired data format
     * @param width the desired width (in pixels)
     * @param height the desired height (in pixels)
     * @param depth the desired image depth
     * @param data the image data to use
     * @param mipMapSizes the desired mipmap sizes, or null for no mipmaps
     * @deprecated use {@link #GlImage(Format, int, int, int, java.util.ArrayList, int[], com.jme3.texture.image.ColorSpace)}
     */
     @Deprecated
     public GlImage(Format format, int width, int height, int depth, ArrayList<ByteBuffer> data,
                    int[] mipMapSizes) {
         this(format, width, height, depth, data, mipMapSizes, ColorSpace.Linear);
     }
    
    /**
     * Constructor instantiates a new <code>Image</code> object. The
     * attributes of the image are defined during construction.
     *
     * @param format
     *            the data format of the image.
     * @param width
     *            the width of the image.
     * @param height
     *            the height of the image.
     * @param data
     *            the image data.
     * @param mipMapSizes
     *            the array of mipmap sizes, or null for no mipmaps.
     * @param colorSpace 
     *            the colorSpace of the image    
     */
    public GlImage(Format format, int width, int height, ByteBuffer data,
                   int[] mipMapSizes, ColorSpace colorSpace) {

        this();

        if (mipMapSizes != null) {
            if (mipMapSizes.length <= 1) {
                mipMapSizes = null;
            } else {
                needGeneratedMips = false;
                mipsWereGenerated = true;
            }
        }

        setFormat(format);
        this.width = width;
        this.height = height;
        if (data != null){
            this.data = new ArrayList<ByteBuffer>(1);
            this.data.add(data);
        }
        this.mipMapSizes = mipMapSizes;
        this.colorSpace = colorSpace;
    }
    
    /**
     * @see #GlImage(Format, int, int, java.nio.ByteBuffer, int[], com.jme3.texture.image.ColorSpace)
     * @param format the desired data format
     * @param width the desired width (in pixels)
     * @param height the desired height (in pixels)
     * @param data the image data to use
     * @param mipMapSizes the desired mipmap sizes, or null for no mipmaps
     * @deprecated use {@link #GlImage(Format, int, int, java.nio.ByteBuffer, int[], com.jme3.texture.image.ColorSpace)}
     */
    @Deprecated
    public GlImage(Format format, int width, int height, ByteBuffer data,
                   int[] mipMapSizes) {
        this(format, width, height, data, mipMapSizes, ColorSpace.Linear);
    }
       
    /**
     * Constructor instantiates a new <code>Image</code> object. The
     * attributes of the image are defined during construction.
     *
     * @param format
     *            the data format of the image.
     * @param width
     *            the width of the image.
     * @param height
     *            the height of the image.
     * @param depth
     *            the desired image depth
     * @param data
     *            the image data.
     * @param colorSpace 
     *            the colorSpace of the image  
     */
    public GlImage(Format format, int width, int height, int depth, ArrayList<ByteBuffer> data, ColorSpace colorSpace) {
        this(format, width, height, depth, data, null, colorSpace);
    }
    
    /**
     * @see #GlImage(Format, int, int, int, java.util.ArrayList, com.jme3.texture.image.ColorSpace)
     * @param format the desired data format
     * @param width the desired width (in pixels)
     * @param height the desired height (in pixels)
     * @param depth the desired image depth
     * @param data the image data to use
     * @deprecated use {@link #GlImage(Format, int, int, int, java.util.ArrayList, com.jme3.texture.image.ColorSpace)}
     */
    @Deprecated
    public GlImage(Format format, int width, int height, int depth, ArrayList<ByteBuffer> data) {
        this(format, width, height, depth, data, ColorSpace.Linear);
    }

    /**
     * Constructor instantiates a new <code>Image</code> object. The
     * attributes of the image are defined during construction.
     *
     * @param format
     *            the data format of the image.
     * @param width
     *            the width of the image.
     * @param height
     *            the height of the image.
     * @param data
     *            the image data.
     * @param colorSpace 
     *            the colorSpace of the image  
     */
    public GlImage(Format format, int width, int height, ByteBuffer data, ColorSpace colorSpace) {
        this(format, width, height, data, null, colorSpace);
    }
    
    
    /**
     * @see #GlImage(Format, int, int, java.nio.ByteBuffer, com.jme3.texture.image.ColorSpace)
     * @param format the desired data format
     * @param width the desired width (in pixels)
     * @param height the desired height (in pixels)
     * @param data the image data
     * @deprecated use {@link #GlImage(Format, int, int, java.nio.ByteBuffer, com.jme3.texture.image.ColorSpace)}
     */
    @Deprecated
    public GlImage(Format format, int width, int height, ByteBuffer data) {
        this(format, width, height, data, null, ColorSpace.Linear);
    }


    /**
     * @return The number of samples (for multisampled textures).
     * @see GlImage#setMultiSamples(int)
     */
    public int getMultiSamples() {
        return multiSamples;
    }

    /**
     * @param multiSamples Set the number of samples to use for this image,
     * setting this to a value higher than 1 turns this image/texture
     * into a multisample texture (on OpenGL3.1 and higher).
     */
    public void setMultiSamples(int multiSamples) {
        if (multiSamples <= 0) {
            throw new IllegalArgumentException("multiSamples must be > 0");
        }

        if (multiSamples > 1) {
            if (getData(0) != null) {
                throw new IllegalArgumentException("Cannot upload data as multisample texture");
            }

            if (hasMipmaps()) {
                throw new IllegalArgumentException("Multisample textures do not support mipmaps");
            }
        }

        this.multiSamples = multiSamples;
    }

    /**
     * <code>setData</code> sets the data that makes up the image. This data
     * is packed into an array of <code>ByteBuffer</code> objects.
     *
     * @param data
     *            the data that contains the image information.
     */
    public void setData(ArrayList<ByteBuffer> data) {
        this.data = data;
        setUpdateNeeded();
    }

    /**
     * <code>setData</code> sets the data that makes up the image. This data
     * is packed into a single <code>ByteBuffer</code>.
     *
     * @param data
     *            the data that contains the image information.
     */
    public void setData(ByteBuffer data) {
        this.data = new ArrayList<ByteBuffer>(1);
        this.data.add(data);
        setUpdateNeeded();
    }

    public void addData(ByteBuffer data) {
        if (this.data == null)
            this.data = new ArrayList<ByteBuffer>(1);
        this.data.add(data);
        setUpdateNeeded();
    }

    public void setData(int index, ByteBuffer data) {
        if (index >= 0) {
            while (this.data.size() <= index) {
                this.data.add(null);
            }
            this.data.set(index, data);
            setUpdateNeeded();
        } else {
            throw new IllegalArgumentException("index must be greater than or equal to 0.");
        }
    }

    /**
     * @return null
     * @deprecated This feature is no longer used by the engine
     */
    @Deprecated
    public Object getEfficentData(){
        return null;
    }

    /**
     * Sets the mipmap sizes stored in this image's data buffer. Mipmaps are
     * stored sequentially, and the first mipmap is the main image data. To
     * specify no mipmaps, pass null and this will automatically be expanded
     * into a single mipmap of the full
     *
     * @param mipMapSizes
     *            the mipmap sizes array, or null for a single image map.
     */
    public void setMipMapSizes(int[] mipMapSizes) {
        if (mipMapSizes != null && mipMapSizes.length <= 1)
            mipMapSizes = null;

        this.mipMapSizes = mipMapSizes;

        if (mipMapSizes != null) {
             needGeneratedMips = false;
             mipsWereGenerated = false;
        } else {
             needGeneratedMips = true;
             mipsWereGenerated = false;
        }

        setUpdateNeeded();
    }

    /**
     * <code>setHeight</code> sets the height value of the image. It is
     * typically a good idea to try to keep this as a multiple of 2.
     *
     * @param height
     *            the height of the image.
     */
    public void setHeight(int height) {
        this.height = height;
        setUpdateNeeded();
    }

    /**
     * <code>setDepth</code> sets the depth value of the image. It is
     * typically a good idea to try to keep this as a multiple of 2. This is
     * used for 3d images.
     *
     * @param depth
     *            the depth of the image.
     */
    public void setDepth(int depth) {
        this.depth = depth;
        setUpdateNeeded();
    }

    /**
     * <code>setWidth</code> sets the width value of the image. It is
     * typically a good idea to try to keep this as a multiple of 2.
     *
     * @param width
     *            the width of the image.
     */
    public void setWidth(int width) {
        this.width = width;
        setUpdateNeeded();
    }

    /**
     * <code>setFormat</code> sets the image format for this image.
     *
     * @param format
     *            the image format (not null)
     * @throws IllegalArgumentException
     *             if format is null
     * @see Format
     */
    public void setFormat(Format format) {
        if (format == null) {
            throw new IllegalArgumentException("format may not be null.");
        }

        this.format = format;
        setUpdateNeeded();
    }

    /**
     * <code>getFormat</code> returns the image format for this image.
     *
     * @return the image format.
     * @see Format
     * @deprecated use {@link #getFormat()}
     */
    @Deprecated
    public Format getGlFormat() {
        return format;
    }

    @Override
    public Format getFormat() {
        return format;
    }

    /**
     * @return OpenGL texture id, or 0 if the texture is not created yet
     */
    public long getId() {
        return handle.id;
    }

    /**
     * <code>getWidth</code> returns the width of this image.
     *
     * @return the width of this image.
     */
    public int getWidth() {
        return width;
    }

    /**
     * <code>getHeight</code> returns the height of this image.
     *
     * @return the height of this image.
     */
    public int getHeight() {
        return height;
    }

    /**
     * <code>getDepth</code> returns the depth of this image (for 3d images).
     *
     * @return the depth of this image.
     */
    public int getDepth() {
        return depth;
    }

    /**
     * <code>getData</code> returns the data for this image. If the data is
     * undefined, null will be returned.
     *
     * @return the data for this image.
     */
    public List<ByteBuffer> getData() {
        return data;
    }

    /**
     * <code>getData</code> returns the data for this image. If the data is
     * undefined, null will be returned.
     *
     * @param index index of the data buffer to access
     * @return the data for this image.
     */
    public ByteBuffer getData(int index) {
        if (data.size() > index)
            return data.get(index);
        else
            return null;
    }

    /**
     * Returns whether the image data contains mipmaps.
     *
     * @return true if the image data contains mipmaps, false if not.
     */
    public boolean hasMipmaps() {
        return mipMapSizes != null;
    }

    /**
     * Returns the mipmap sizes for this image.
     *
     * @return the mipmap sizes for this image.
     */
    public int[] getMipMapSizes() {
        return mipMapSizes;
    }

    public void setColorSpace(ColorSpace colorSpace) {
        this.colorSpace = colorSpace;
    }

    public ColorSpace getColorSpace() {
        return colorSpace;
    }

    @Override
    public String toString(){
        StringBuilder sb = new StringBuilder();
        sb.append(getClass().getSimpleName());
        sb.append("[size=").append(width).append("x").append(height);

        if (depth > 1)
            sb.append("x").append(depth);

        sb.append(", format=").append(format.name());

        if (hasMipmaps())
            sb.append(", mips");

        if (handle.id != 0)
            sb.append(", id=").append(handle.id);

        sb.append("]");
        
        return sb.toString();
    }

    @Override
    public boolean equals(Object other) {
        if (other == this) {
            return true;
        }
        if (!(other instanceof GlImage)) {
            return false;
        }
        GlImage that = (GlImage) other;
        if (this.getGlFormat() != that.getGlFormat())
            return false;
        if (this.getWidth() != that.getWidth())
            return false;
        if (this.getHeight() != that.getHeight())
            return false;
        if (this.getData() != null && !this.getData().equals(that.getData()))
            return false;
        if (this.getData() == null && that.getData() != null)
            return false;
        if (this.getMipMapSizes() != null
                && !Arrays.equals(this.getMipMapSizes(), that.getMipMapSizes()))
            return false;
        if (this.getMipMapSizes() == null && that.getMipMapSizes() != null)
            return false;
        if (this.getMultiSamples() != that.getMultiSamples())
            return false;
        
        return true;
    }

    @Override
    public int hashCode() {
        int hash = 7;
        hash = 97 * hash + (this.format != null ? this.format.hashCode() : 0);
        hash = 97 * hash + this.width;
        hash = 97 * hash + this.height;
        hash = 97 * hash + this.depth;
        hash = 97 * hash + Arrays.hashCode(this.mipMapSizes);
        hash = 97 * hash + (this.data != null ? this.data.hashCode() : 0);
        hash = 97 * hash + this.multiSamples;
        return hash;
    }

    @Override
    public void write(JmeExporter e) throws IOException {
        OutputCapsule capsule = e.getCapsule(this);
        capsule.write(format, "format", Format.RGBA8_UNorm);
        capsule.write(width, "width", 0);
        capsule.write(height, "height", 0);
        capsule.write(depth, "depth", 0);
        capsule.write(mipMapSizes, "mipMapSizes", null);
        capsule.write(multiSamples, "multiSamples", 1);
        capsule.writeByteBufferArrayList(data, "data", null);
        capsule.write(colorSpace, "colorSpace", null);
    }

    @Override
    public void read(JmeImporter importer) throws IOException {
        InputCapsule capsule = importer.getCapsule(this);
        format = capsule.readEnum("format", Format.class, Format.RGBA8_UNorm);
        width = capsule.readInt("width", 0);
        height = capsule.readInt("height", 0);
        depth = capsule.readInt("depth", 0);
        mipMapSizes = capsule.readIntArray("mipMapSizes", null);
        multiSamples = capsule.readInt("multiSamples", 1);
        data = capsule.readByteBufferArrayList("data", null);
        colorSpace = capsule.readEnum("colorSpace", ColorSpace.class, null);
        if (mipMapSizes != null) {
            needGeneratedMips = false;
            mipsWereGenerated = true;
        }
    }

}
