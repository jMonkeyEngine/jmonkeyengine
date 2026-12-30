/*
 * Copyright (c) 2009-2021 jMonkeyEngine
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
package com.jme3.opengl;

import com.jme3.asset.AssetKey;
import com.jme3.asset.AssetNotFoundException;
import com.jme3.asset.CloneableSmartAsset;
import com.jme3.asset.TextureKey;
import com.jme3.export.*;
import com.jme3.image.Texture;
import com.jme3.util.PlaceholderAssets;
import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.formats.Format;
import com.jme3.image.AddressMode;
import com.jme3.image.BorderColor;
import com.jme3.image.ColorSwizzle;
import com.jme3.image.FilterMode;
import com.jme3.image.MipmapMode;
import com.jme3.image.AbstractImageView;
import com.jme3.image.GpuImage;
import com.jme3.image.ImageView;
import com.jme3.image.Sampler;
import com.jme3.pipeline.CompareOp;
import com.jme3.util.Flag;

import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * <code>Texture</code> defines a texture object to be used to display an
 * image on a piece of geometry. The image to be displayed is defined by the
 * <code>Image</code> class. All attributes required for texture mapping are
 * contained within this class. This includes mipmapping if desired,
 * magnificationFilter options, apply options and correction options. Default
 * values are as follows: minificationFilter - NearestNeighborNoMipMaps,
 * magnificationFilter - NearestNeighbor, wrap - EdgeClamp on S,T and R, apply -
 * Modulate, environment - None.
 *
 * @see GlImage
 * @author Mark Powell
 * @author Joshua Slack
 * @version $Id: Texture.java 4131 2009-03-19 20:15:28Z blaine.dev $
 */
public abstract class GlTexture extends AbstractImageView implements Texture, CloneableSmartAsset, Savable, Cloneable {

    /**
     * Legacy texture types.
     *
     * @deprecated superseded by {@link ImageView.Type}
     */
    @Deprecated
    public enum Type {

        /**
         * Two dimensional texture (default). A rectangle.
         */
        TwoDimensional,

        /**
         * An array of two-dimensional textures.
         */
        TwoDimensionalArray,

        /**
         * Three-dimensional texture. (A cube)
         */
        ThreeDimensional,

        /**
         * A set of 6 TwoDimensional textures arranged as faces of a cube facing
         * inwards.
         */
        CubeMap;
    }

    /**
     * Legacy minification filters, combining the texel filter and the mipmap filter.
     *
     * @deprecated superseded by {@link FilterMode} and {@link MipmapMode}
     */
    @Deprecated
    public enum MinFilter {

        /**
         * Nearest neighbor interpolation is the fastest and crudest filtering
         * method - it simply uses the color of the texel closest to the pixel
         * center for the pixel color. While fast, this results in aliasing and
         * shimmering during minification. (GL equivalent: GL_NEAREST)
         */
        NearestNoMipMaps(false),

        /**
         * In this method the four nearest texels to the pixel center are
         * sampled (at texture level 0), and their colors are combined by
         * weighted averages. Though smoother, without mipmaps it suffers the
         * same aliasing and shimmering problems as nearest
         * NearestNeighborNoMipMaps. (GL equivalent: GL_LINEAR)
         */
        BilinearNoMipMaps(false),

        /**
         * Same as NearestNeighborNoMipMaps except that instead of using samples
         * from texture level 0, the closest mipmap level is chosen based on
         * distance. This reduces the aliasing and shimmering significantly, but
         * does not help with blockiness. (GL equivalent:
         * GL_NEAREST_MIPMAP_NEAREST)
         */
        NearestNearestMipMap(true),

        /**
         * Same as BilinearNoMipMaps except that instead of using samples from
         * texture level 0, the closest mipmap level is chosen based on
         * distance. By using mipmapping we avoid the aliasing and shimmering
         * problems of BilinearNoMipMaps. (GL equivalent:
         * GL_LINEAR_MIPMAP_NEAREST)
         */
        BilinearNearestMipMap(true),

        /**
         * Similar to NearestNeighborNoMipMaps except that instead of using
         * samples from texture level 0, a sample is chosen from each of the
         * closest (by distance) two mipmap levels. A weighted average of these
         * two samples is returned. (GL equivalent: GL_NEAREST_MIPMAP_LINEAR)
         */
        NearestLinearMipMap(true),

        /**
         * Trilinear filtering is a remedy to a common artifact seen in
         * mipmapped bilinearly filtered images: an abrupt and very noticeable
         * change in quality at boundaries where the renderer switches from one
         * mipmap level to the next. Trilinear filtering solves this by doing a
         * texture lookup and bilinear filtering on the two closest mipmap
         * levels (one higher and one lower quality), and then linearly
         * interpolating the results. This results in a smooth degradation of
         * texture quality as distance from the viewer increases, rather than a
         * series of sudden drops. Of course, closer than Level 0 there is only
         * one mipmap level available, and the algorithm reverts to bilinear
         * filtering (GL equivalent: GL_LINEAR_MIPMAP_LINEAR)
         */
        Trilinear(true);

        private final boolean usesMipMapLevels;

        MinFilter(boolean usesMipMapLevels) {
            this.usesMipMapLevels = usesMipMapLevels;
        }

        /**
         * Tests whether the filter samples mip levels.
         *
         * @return true if mip levels are used
         */
        public boolean usesMipMapLevels() {
            return usesMipMapLevels;
        }

        /**
         * Converts sampler filters to a legacy minification filter.
         *
         * @param filter texel filter
         * @param mipmap mipmap filter
         * @return matching legacy filter
         */
        public static MinFilter of(FilterMode filter, MipmapMode mipmap) {
            if (filter == FilterMode.Linear) {
                if (mipmap == MipmapMode.Linear) return Trilinear;
                else return BilinearNearestMipMap;
            } else if (filter == FilterMode.Nearest) {
                if (mipmap == MipmapMode.Linear) return Trilinear;
                else return NearestNearestMipMap;
            } else if (mipmap == MipmapMode.Linear) return NearestLinearMipMap;
            else return NearestNearestMipMap;
        }

    }

    /**
     * Legacy magnification filters.
     *
     * @deprecated superseded by {@link FilterMode}
     */
    @Deprecated
    public enum MagFilter {

        /**
         * Nearest neighbor interpolation is the fastest and crudest filtering
         * mode - it simply uses the color of the texel closest to the pixel
         * center for the pixel color. While fast, this results in texture
         * 'blockiness' during magnification. (GL equivalent: GL_NEAREST)
         */
        Nearest,

        /**
         * In this mode the four nearest texels to the pixel center are sampled
         * (at the closest mipmap level), and their colors are combined by
         * weighted average according to distance. This removes the 'blockiness'
         * seen during magnification, as there is now a smooth gradient of color
         * change from one texel to the next, instead of an abrupt jump as the
         * pixel center crosses the texel boundary. (GL equivalent: GL_LINEAR)
         */
        Bilinear;

        /**
         * Converts a sampler filter to a legacy magnification filter.
         *
         * @param filter texel filter
         * @return matching legacy filter
         */
        public static MagFilter of(FilterMode filter) {
            if (filter == FilterMode.Linear) return Bilinear;
            else return Nearest;
        }

    }

    /**
     * Legacy texture wrap modes.
     *
     * @deprecated superseded by {@link AddressMode}
     */
    @Deprecated
    public enum WrapMode {
        /**
         * Only the fractional portion of the coordinate is considered.
         */
        Repeat,

        /**
         * Only the fractional portion of the coordinate is considered, but if
         * the integer portion is odd, we'll use 1 - the fractional portion.
         * (Introduced around OpenGL1.4) Falls back on Repeat if not supported.
         */
        MirroredRepeat,

        /**
         * coordinate will be clamped to [0,1]
         *
         * @deprecated Not supported by OpenGL 3
         */
        @Deprecated
        Clamp,
        /**
         * mirrors and clamps the texture coordinate, where mirroring and
         * clamping a value f computes:
         * <code>mirrorClamp(f) = min(1, max(1/(2*N),
         * abs(f)))</code> where N
         * is the size of the one-, two-, or three-dimensional texture image in
         * the direction of wrapping. (Introduced after OpenGL1.4) Falls back on
         * Clamp if not supported.
         *
         * @deprecated Not supported by OpenGL 3
         */
        @Deprecated
        MirrorClamp,

        /**
         * coordinate will be clamped to the range [-1/(2N), 1 + 1/(2N)] where N
         * is the size of the texture in the direction of clamping. Falls back
         * on Clamp if not supported.
         *
         * @deprecated Not supported by OpenGL 3 or OpenGL ES 2
         */
        @Deprecated
        BorderClamp,
        /**
         * Wrap mode MIRROR_CLAMP_TO_BORDER_EXT mirrors and clamps to border the
         * texture coordinate, where mirroring and clamping to border a value f
         * computes:
         * <code>mirrorClampToBorder(f) = min(1+1/(2*N), max(1/(2*N), abs(f)))</code>
         * where N is the size of the one-, two-, or three-dimensional texture
         * image in the direction of wrapping. (Introduced after OpenGL1.4)
         * Falls back on BorderClamp if not supported.
         *
         * @deprecated Not supported by OpenGL 3
         */
        @Deprecated
        MirrorBorderClamp,
        /**
         * coordinate will be clamped to the range [1/(2N), 1 - 1/(2N)] where N
         * is the size of the texture in the direction of clamping. Falls back
         * on Clamp if not supported.
         */
        EdgeClamp,

        /**
         * mirrors and clamps to edge the texture coordinate, where mirroring
         * and clamping to edge a value f computes:
         * <code>mirrorClampToEdge(f) = min(1-1/(2*N), max(1/(2*N), abs(f)))</code>
         * where N is the size of the one-, two-, or three-dimensional texture
         * image in the direction of wrapping. (Introduced after OpenGL1.4)
         * Falls back on EdgeClamp if not supported.
         *
         * @deprecated Not supported by OpenGL 3
         */
        @Deprecated
        MirrorEdgeClamp;

        /**
         * Converts an address mode to a legacy wrap mode.
         *
         * @param address address mode
         * @return matching legacy wrap mode
         */
        public static WrapMode of(AddressMode address) {
            if (address == AddressMode.Repeat) return Repeat;
            else if (address == AddressMode.MirroredRepeat) return MirroredRepeat;
            else if (address == AddressMode.ClampToBorder) return BorderClamp;
            else return EdgeClamp;
        }

    }

    /**
     * Texture coordinate axes for wrap modes.
     */
    public enum WrapAxis {
        /**
         * S wrapping (u or "horizontal" wrap)
         */
        S,
        /**
         * T wrapping (v or "vertical" wrap)
         */
        T,
        /**
         * R wrapping (w or "depth" wrap)
         */
        R;
    }

    /**
     * If this texture is a depth texture (the format is Depth*) then
     * this value may be used to compare the texture depth to the R texture
     * coordinate.
     */
    public enum ShadowCompareMode {
        /**
         * Shadow comparison mode is disabled.
         * Texturing is done normally.
         */
        Off,

        /**
         * {@code
         * Compares the 3rd texture coordinate R to the value
         * in this depth texture. If R <= texture value then result is 1.0,
         * otherwise, result is 0.0. If filtering is set to bilinear or trilinear
         * the implementation may sample the texture multiple times to provide
         * smoother results in the range [0, 1].}
         */
        LessOrEqual,

        /**
         * {@code
         * Compares the 3rd texture coordinate R to the value
         * in this depth texture. If R >= texture value then result is 1.0,
         * otherwise, result is 0.0. If filtering is set to bilinear or trilinear
         * the implementation may sample the texture multiple times to provide
         * smoother results in the range [0, 1].}
         */
        GreaterOrEqual
    }

    /**
     * The name of the texture (if loaded as a resource).
     */
    private String name = null;

    /**
     * The image stored in the texture
     */
    private GlImage image = null;

    /**
     * The texture key allows to reload a texture from a file
     * if needed.
     */
    private TextureKey key = null;

    private MinFilter minificationFilter = MinFilter.BilinearNoMipMaps;
    private MagFilter magnificationFilter = MagFilter.Bilinear;
    private ShadowCompareMode shadowCompareMode = ShadowCompareMode.Off;
    private int anisotropicFilter;
    private Sampler sampler = new StateSampler();

    /**
     * @return A cloned Texture object.
     */
    @Override
    public GlTexture clone(){
        try {
            GlTexture clone = (GlTexture) super.clone();
            // the sampler reads the settings of the texture it was created by
            clone.sampler = clone.new StateSampler();
            return clone;
        } catch (CloneNotSupportedException ex) {
            throw new AssertionError();
        }
    }

    /**
     * Returns the minification filter.
     *
     * @return the MinificationFilterMode of this texture.
     */
    public MinFilter getMinFilter() {
        return minificationFilter;
    }

    /**
     * Sets the minification filter.
     *
     * @param minificationFilter
     *            the new MinificationFilterMode for this texture.
     * @throws IllegalArgumentException
     *             if minificationFilter is null
     */
    public void setMinFilter(MinFilter minificationFilter) {
        if (minificationFilter == null) {
            throw new IllegalArgumentException(
                    "minificationFilter can not be null.");
        }
        this.minificationFilter = minificationFilter;
        if (minificationFilter.usesMipMapLevels() && image != null && !image.isGeneratedMipmapsRequired() && !image.hasMipmaps()) {
            image.setNeedGeneratedMipmaps();
        }
    }

    /**
     * Returns the magnification filter.
     *
     * @return the MagnificationFilterMode of this texture.
     */
    public MagFilter getMagFilter() {
        return magnificationFilter;
    }

    /**
     * Sets the magnification filter.
     *
     * @param magnificationFilter
     *            the new MagnificationFilter for this texture.
     * @throws IllegalArgumentException
     *             if magnificationFilter is null
     */
    public void setMagFilter(MagFilter magnificationFilter) {
        if (magnificationFilter == null) {
            throw new IllegalArgumentException(
                    "magnificationFilter can not be null.");
        }
        this.magnificationFilter = magnificationFilter;
    }

    /**
     * Returns the shadow compare mode.
     *
     * @return The ShadowCompareMode of this texture.
     * @see ShadowCompareMode
     */
    public ShadowCompareMode getShadowCompareMode(){
        return shadowCompareMode;
    }

    /**
     * Sets the shadow compare mode.
     *
     * @param compareMode
     *            the new ShadowCompareMode for this texture.
     * @throws IllegalArgumentException
     *             if compareMode is null
     * @see ShadowCompareMode
     */
    public void setShadowCompareMode(ShadowCompareMode compareMode){
        if (compareMode == null){
            throw new IllegalArgumentException(
                    "compareMode can not be null.");
        }
        this.shadowCompareMode = compareMode;
    }

    /**
     * <code>setImage</code> sets the image object that defines the texture.
     *
     * @param image
     *            the image that defines the texture.
     */
    public void setImage(GlImage image) {
        this.image = image;

        // Test if mipmap generation required.
        setMinFilter(getMinFilter());
    }

    /**
     * @param key The texture key that was used to load this texture
     */
    @Override
    public void setKey(AssetKey key){
        this.key = (TextureKey) key;
    }

    @Override
    public AssetKey getKey(){
        return this.key;
    }

    /**
     * Gets a sampler that reports this texture's current filtering, wrapping, shadow compare and
     * anisotropy settings. It has no graphics API object of its own (its handle is 0): OpenGL
     * command buffers find a sampler object matching its settings when the texture is bound.
     *
     * @return sampler of this texture's settings
     */
    @Override
    public Sampler getSampler() {
        return sampler;
    }

    /**
     * The view always refers to the texture of the {@link #getImage() current image}, which
     * {@link #setImage(GlImage)} can replace after construction.
     *
     * @return OpenGL texture of the current image, or 0 if it has none or it was not created yet
     */
    @Override
    public long getHandle() {
        return image != null ? image.getHandle() : 0L;
    }

    /**
     * @return this texture, which is a view of its image
     */
    @Override
    public ImageView getView() {
        return this;
    }

    @Override
    public GlImage getImage() {
        return image;
    }

    /**
     * <code>setWrap</code> sets the wrap mode of this texture for a
     * particular axis.
     *
     * @param axis
     *            the texture axis to apply the wrap mode to.
     * @param mode
     *            the wrap mode for the given axis of the texture.
     * @throws IllegalArgumentException
     *             if axis or mode are null or invalid for this type of texture
     */
    public abstract void setWrap(WrapAxis axis, WrapMode mode);

    /**
     * <code>setWrap</code> sets the wrap mode of this texture for all axis.
     *
     * @param mode
     *            the wrap mode for the given axis of the texture.
     * @throws IllegalArgumentException
     *             if mode is null or invalid for this type of texture
     */
    public abstract void setWrap(WrapMode mode);

    /**
     * <code>getWrap</code> returns the wrap mode for a given coordinate axis
     * on this texture.
     *
     * @param axis
     *            the axis to return for
     * @return the wrap mode of the texture.
     * @throws IllegalArgumentException
     *             if axis is null or invalid for this type of texture
     */
    public abstract WrapMode getWrap(WrapAxis axis);

    @Override
    public void destroy() {
        super.destroy();
    }

    /**
     * Creates a texture viewing all of an image, with the view type matching the image.
     *
     * @param image image to view
     * @param name name of the texture, or null
     */
    public GlTexture(GlImage image, String name) {
        this(image, ImageView.Type.of(image), name);
    }

    /**
     * Creates a texture viewing all of an image.
     *
     * @param image image to view
     * @param type view type
     * @param name name of the texture, or null
     */
    public GlTexture(GlImage image, ImageView.Type type, String name) {
        this(image, type, image.getFormat().getAspects().getImageAspect(), name);
    }

    /**
     * Creates a texture viewing all mip levels and layers of some aspects of an image.
     *
     * @param image image to view
     * @param type view type
     * @param aspects aspects to view
     * @param name name of the texture, or null
     */
    public GlTexture(GlImage image, ImageView.Type type, Flag<GpuImage.Aspect> aspects, String name) {
        this(image, type, image.getFormat(), ColorSwizzle.NORMAL, aspects,
                0, image.getMipLevels(), 0, image.getArrayLayers(), name);
    }

    /**
     * Creates a texture viewing part of an image.
     *
     * @param image image to view
     * @param type view type
     * @param format format to view the image as
     * @param swizzle component swizzle
     * @param aspects aspects to view
     * @param baseMipLevel first mip level
     * @param mipLevels number of mip levels
     * @param baseArrayLayer first array layer
     * @param arrayLayers number of array layers
     * @param name name of the texture, or null
     */
    public GlTexture(GlImage image, ImageView.Type type, Format format, ColorSwizzle swizzle, Flag<GpuImage.Aspect> aspects, int baseMipLevel, int mipLevels, int baseArrayLayer, int arrayLayers, String name) {
        super(image, type, format, swizzle, aspects, baseMipLevel, mipLevels, baseArrayLayer, arrayLayers);
        this.name = name;
        // the texture belongs to the image, and the view refers to it directly
        register(() -> {});
    }

    /**
     * Returns the name of the texture.
     *
     * @return name, or null
     */
    public String getName() {
        return name;
    }

    /**
     * Sets the name of the texture.
     *
     * @param name name, or null
     */
    public void setName(String name) {
        this.name = name;
    }

    /**
     * Returns the anisotropic filtering level.
     *
     * @return the anisotropic filtering level for this texture. Default value
     * is 0 (use value from config),
     * 1 means 1x (no anisotropy), 2 means x2, 4 is x4, etc.
     */
    public int getAnisotropicFilter() {
        return anisotropicFilter;
    }

    /**
     * Sets the anisotropic filtering level; negative values are clamped to 0.
     *
     * @param level
     *            the anisotropic filtering level for this texture.
     */
    public void setAnisotropicFilter(int level) {
        anisotropicFilter = Math.max(0, level);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append(getClass().getSimpleName());
        sb.append("[name=").append(name);
        if (image != null) {
            sb.append(", image=").append(image.toString());
        }

        sb.append("]");
        return sb.toString();
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == null) {
            return false;
        }
        if (getClass() != obj.getClass()) {
            return false;
        }
        final GlTexture other = (GlTexture) obj;

        // NOTE: Since images are generally considered unique assets in jME3,
        // using the image's equals() implementation is not necessary here
        // (would be too slow)
        if (this.image != other.image) {
            return false;
        }
        if (this.minificationFilter != other.minificationFilter) {
            return false;
        }
        if (this.magnificationFilter != other.magnificationFilter) {
            return false;
        }
        if (this.shadowCompareMode != other.shadowCompareMode) {
            return false;
        }
        if (this.anisotropicFilter != other.anisotropicFilter) {
            return false;
        }
        return true;
    }

    @Override
    public int hashCode() {
        int hash = 5;
        // NOTE: Since images are generally considered unique assets in jME3,
        // using the image's hashCode() implementation is not necessary here
        // (would be too slow)
        hash = 67 * hash + (this.image != null ? System.identityHashCode(this.image) : 0);
        hash = 67 * hash + (this.minificationFilter != null ? this.minificationFilter.hashCode() : 0);
        hash = 67 * hash + (this.magnificationFilter != null ? this.magnificationFilter.hashCode() : 0);
        hash = 67 * hash + (this.shadowCompareMode != null ? this.shadowCompareMode.hashCode() : 0);
        hash = 67 * hash + this.anisotropicFilter;
        return hash;
    }

   /** Retrieve a basic clone of this Texture (ie, clone everything but the
     * image data, which is shared)
     *
     * @param rVal storage for the clone (not null, modified)
     * @return Texture
     *
     * @deprecated Use {@link GlTexture#clone()} instead.
     */
    @Deprecated
    public GlTexture createSimpleClone(GlTexture rVal) {
        rVal.setMinFilter(minificationFilter);
        rVal.setMagFilter(magnificationFilter);
        rVal.setShadowCompareMode(shadowCompareMode);
        rVal.setAnisotropicFilter(anisotropicFilter);
        rVal.setImage(image); // NOT CLONED.
        rVal.setKey(key);
        rVal.setName(name);
        return rVal;
    }

    /**
     * @return a new Texture
     * @deprecated Use {@link GlTexture#clone()} instead.
     */
    @Deprecated
    public abstract GlTexture createSimpleClone();

    @Override
    public void write(JmeExporter e) throws IOException {
        OutputCapsule capsule = e.getCapsule(this);
        capsule.write(name, "name", null);

        if (key == null){
            // no texture key is set, try to save image instead then
            capsule.write(image, "image", null);
        }else{
            capsule.write(key, "key", null);
        }

        capsule.write(anisotropicFilter, "anisotropicFilter", 1);
        capsule.write(minificationFilter, "minificationFilter",
                MinFilter.BilinearNoMipMaps);
        capsule.write(magnificationFilter, "magnificationFilter",
                MagFilter.Bilinear);
    }

    @Override
    public void read(JmeImporter importer) throws IOException {
        InputCapsule capsule = importer.getCapsule(this);
        name = capsule.readString("name", null);
        key = (TextureKey) capsule.readSavable("key", null);

        // load texture from key, if available
        if (key != null) {
            // key is available, so try the texture from there.
            try {
                GlTexture loadedTex = (GlTexture)importer.getAssetManager().loadImmutable(key);
                image = loadedTex.getImage();
            } catch (AssetNotFoundException ex){
                Logger.getLogger(GlTexture.class.getName()).log(Level.SEVERE, "Cannot locate texture {0}", key);
                image = (GlImage)PlaceholderAssets.getPlaceholderImage(importer.getAssetManager());
            }
        }else{
            // no key is set on the texture. Attempt to load an embedded image
            image = (GlImage) capsule.readSavable("image", null);
            if (image == null){
                // TODO: what to print out here? the texture has no key or data, there's no useful information ..
                // assume texture.name is set even though the key is null
                Logger.getLogger(GlTexture.class.getName())
                        .log(Level.SEVERE, "Cannot load embedded image {0}", toString());
            }
        }

        setAnisotropicFilter(capsule.readInt("anisotropicFilter", 1));
        setMinFilter(capsule.readEnum("minificationFilter",
                MinFilter.class,
                MinFilter.BilinearNoMipMaps));
        setMagFilter(capsule.readEnum("magnificationFilter",
                MagFilter.class, MagFilter.Bilinear));
    }
    /**
     * {@link Sampler} reading the settings of the enclosing texture each time it is asked.
     */
    private class StateSampler implements Sampler {

        @Override
        public long getHandle() {
            return 0;
        }

        @Override
        public MipmapMode getMipmapMode() {
            switch (minificationFilter) {
                case NearestLinearMipMap:
                case Trilinear: return MipmapMode.Linear;
                default: return MipmapMode.Nearest;
            }
        }

        @Override
        public FilterMode getMinFilter() {
            switch (minificationFilter) {
                case BilinearNoMipMaps:
                case BilinearNearestMipMap:
                case Trilinear: return FilterMode.Linear;
                default: return FilterMode.Nearest;
            }
        }

        @Override
        public FilterMode getMagFilter() {
            return magnificationFilter == MagFilter.Bilinear ? FilterMode.Linear : FilterMode.Nearest;
        }

        @Override
        public AddressMode[] getEdgeModes() {
            return new AddressMode[] {edgeMode(WrapAxis.S), edgeMode(WrapAxis.T), edgeMode(WrapAxis.R)};
        }

        private AddressMode edgeMode(WrapAxis axis) {
            WrapMode mode;
            try {
                mode = getWrap(axis);
            } catch (IllegalArgumentException e) {
                return AddressMode.ClampToEdge; // the texture type has no such axis
            }
            if (mode == null) {
                return AddressMode.ClampToEdge;
            }
            switch (mode) {
                case Repeat: return AddressMode.Repeat;
                case MirroredRepeat: return AddressMode.MirroredRepeat;
                case BorderClamp:
                case MirrorBorderClamp: return AddressMode.ClampToBorder;
                default: return AddressMode.ClampToEdge;
            }
        }

        @Override
        public float getAnisotropy() {
            return anisotropicFilter > 1 ? anisotropicFilter : Float.NaN;
        }

        @Override
        public BorderColor getBorderColor() {
            return BorderColor.FloatTransparentBlack;
        }

        @Override
        public CompareOp getCompare() {
            switch (shadowCompareMode) {
                case LessOrEqual: return CompareOp.LessOrEqual;
                case GreaterOrEqual: return CompareOp.GreaterOrEqual;
                default: return CompareOp.Always;
            }
        }

        @Override
        public float getLodBias() {
            return 0f;
        }

        @Override
        public float getMinLod() {
            return 0f;
        }

        @Override
        public float getMaxLod() {
            return minificationFilter.usesMipMapLevels() ? 1000f : 0.25f;
        }

        @Override
        public boolean isUnnormalizedCoords() {
            return false;
        }

        @Override
        public ResourceLifecycle getLifecycle() {
            // has no object of its own, so it lives as long as the texture
            return GlTexture.this.getLifecycle();
        }

    }

}
