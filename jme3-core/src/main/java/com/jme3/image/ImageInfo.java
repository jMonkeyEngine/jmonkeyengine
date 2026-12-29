package com.jme3.image;

import com.jme3.math.IntVector;
import com.jme3.formats.Format;
import com.jme3.util.Flag;

/**
 * Description of an image to create. Images copy the info they are created from, so an info
 * can be changed and reused afterward.
 */
public class ImageInfo {

    private static final int COMPUTE_OPTIMAL_MIPS = -1;

    private GpuImage.Type type = GpuImage.Type.TwoDimensional;
    private Format format = Format.RGBA8_SRGB;
    private GpuImage.Layout layout = GpuImage.Layout.Undefined;
    private final IntVector size = new IntVector(1, 1, 1);
    private int samples = 1;
    private int mipLevels = 1;
    private int arrayLayers = 1;
    private GpuImage.Tiling tiling = GpuImage.Tiling.Optimal;
    private Flag<GpuImage.Role> roles = Flag.empty();
    private Flag<GpuImage.Create> createFlags = Flag.empty();

    /**
     * Creates an image info.
     */
    public ImageInfo() {
    }

    /**
     * Creates an image info for an image type.
     *
     * @param type image type
     */
    public ImageInfo(GpuImage.Type type) {
        this.type = type;
    }

    /**
     * Creates a copy of an image info.
     *
     * @param info info to copy
     */
    public ImageInfo(ImageInfo info) {
        type = info.type;
        format = info.format;
        layout = info.layout;
        size.set(info.size);
        samples = info.samples;
        mipLevels = info.mipLevels;
        arrayLayers = info.arrayLayers;
        tiling = info.tiling;
        roles = info.roles;
        createFlags = info.createFlags;
    }

    /**
     * Adds uses of the image.
     *
     * @param roles uses to add
     * @return {@code this}
     */
    public ImageInfo addRoles(Flag<GpuImage.Role> roles) {
        this.roles = this.roles.add(roles);
        return this;
    }

    /**
     * Adds creation flags.
     *
     * @param createFlags flags to add
     * @return {@code this}
     */
    public ImageInfo addCreateFlags(Flag<GpuImage.Create> createFlags) {
        this.createFlags = this.createFlags.add(createFlags);
        return this;
    }

    /**
     * Uses as many mip levels as it takes to reduce the image to one texel.
     *
     * @return {@code this}
     */
    public ImageInfo useOptimalMipLevels() {
        mipLevels = COMPUTE_OPTIMAL_MIPS;
        return this;
    }

    /**
     * Allows cube map views of the image.
     *
     * @return {@code this}
     */
    public ImageInfo setCubeCompatible() {
        addCreateFlags(GpuImage.Create.CubeCompatible);
        return this;
    }

    /**
     * Sets the type.
     *
     * @param type type
     * @return this
     */
    public ImageInfo setType(GpuImage.Type type) {
        this.type = type;
        return this;
    }

    /**
     * Sets the format.
     *
     * @param format format
     * @return this
     */
    public ImageInfo setFormat(Format format) {
        this.format = format;
        return this;
    }

    /**
     * Sets the layout.
     *
     * @param layout layout
     * @return this
     */
    public ImageInfo setLayout(GpuImage.Layout layout) {
        this.layout = layout;
        return this;
    }

    /**
     * Sets the size.
     *
     * @param size size in texels
     * @return {@code this}
     */
    public ImageInfo setSize(IntVector size) {
        this.size.set(size);
        return this;
    }

    /**
     * Sets the width and height.
     *
     * @param width width in texels
     * @param height height in texels
     * @return {@code this}
     */
    public ImageInfo setSize(int width, int height) {
        this.size.set(width, height);
        return this;
    }

    /**
     * Sets the size.
     *
     * @param width width in texels
     * @param height height in texels
     * @param depth depth in texels
     * @return {@code this}
     */
    public ImageInfo setSize(int width, int height, int depth) {
        this.size.set(width, height, depth);
        return this;
    }

    /**
     * Sets the width and height to the same size.
     *
     * @param size width and height in texels
     * @return {@code this}
     */
    public ImageInfo setSizeSquare(int size) {
        this.size.set(size, size);
        return this;
    }

    /**
     * Sets the width, height and depth to the same size.
     *
     * @param size width, height and depth in texels
     * @return {@code this}
     */
    public ImageInfo setSizeCube(int size) {
        this.size.set(size, size, size);
        return this;
    }

    /**
     * Sets the width.
     *
     * @param width width in texels
     * @return {@code this}
     */
    public ImageInfo setWidth(int width) {
        size.x = width;
        return this;
    }

    /**
     * Sets the height.
     *
     * @param height height in texels
     * @return {@code this}
     */
    public ImageInfo setHeight(int height) {
        size.y = height;
        return this;
    }

    /**
     * Sets the depth.
     *
     * @param depth depth in texels
     * @return {@code this}
     */
    public ImageInfo setDepth(int depth) {
        size.z = depth;
        return this;
    }

    /**
     * Sets the samples.
     *
     * @param samples samples
     * @return this
     */
    public ImageInfo setSamples(int samples) {
        this.samples = samples;
        return this;
    }

    /**
     * Sets the mip levels.
     *
     * @param mipLevels mip levels
     * @return this
     */
    public ImageInfo setMipLevels(int mipLevels) {
        this.mipLevels = mipLevels;
        return this;
    }

    /**
     * Sets the array layers.
     *
     * @param arrayLayers array layers
     * @return this
     */
    public ImageInfo setArrayLayers(int arrayLayers) {
        this.arrayLayers = arrayLayers;
        return this;
    }

    /**
     * Sets the tiling.
     *
     * @param tiling tiling
     * @return this
     */
    public ImageInfo setTiling(GpuImage.Tiling tiling) {
        this.tiling = tiling;
        return this;
    }

    /**
     * Sets the roles.
     *
     * @param roles roles
     * @return this
     */
    public ImageInfo setRoles(Flag<GpuImage.Role> roles) {
        this.roles = roles;
        return this;
    }

    /**
     * Sets the create flags.
     *
     * @param createFlags create flags
     * @return this
     */
    public ImageInfo setCreateFlags(Flag<GpuImage.Create> createFlags) {
        this.createFlags = createFlags;
        return this;
    }

    /**
     * Returns the type.
     *
     * @return type
     */
    public GpuImage.Type getType() {
        return type;
    }

    /**
     * Returns the format.
     *
     * @return format
     */
    public Format getFormat() {
        return format;
    }

    /**
     * Returns the layout.
     *
     * @return layout
     */
    public GpuImage.Layout getLayout() {
        return layout;
    }

    /**
     * Returns the size.
     *
     * @return size
     */
    public IntVector getSize() {
        return size;
    }

    /**
     * Returns the samples.
     *
     * @return samples
     */
    public int getSamples() {
        return samples;
    }

    /**
     * Returns the number of mip levels, computing it from the size if {@link
     * #useOptimalMipLevels()} was called.
     *
     * @return mip level count
     */
    public int getMipLevels() {
        if (mipLevels != COMPUTE_OPTIMAL_MIPS) {
            return mipLevels;
        }
        // floor(log2(largest dimension)) + 1, so the last level is 1x1x1
        return Integer.SIZE - Integer.numberOfLeadingZeros(Math.max(Math.max(size.x, size.y), size.z));
    }

    /**
     * Returns the array layers.
     *
     * @return array layers
     */
    public int getArrayLayers() {
        return arrayLayers;
    }

    /**
     * Returns the tiling.
     *
     * @return tiling
     */
    public GpuImage.Tiling getTiling() {
        return tiling;
    }

    /**
     * Returns the roles.
     *
     * @return roles
     */
    public Flag<GpuImage.Role> getRoles() {
        return roles;
    }

    /**
     * Returns the create flags.
     *
     * @return create flags
     */
    public Flag<GpuImage.Create> getCreateFlags() {
        return createFlags;
    }

}
