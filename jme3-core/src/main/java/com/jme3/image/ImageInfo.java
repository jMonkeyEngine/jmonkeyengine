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

    public ImageInfo() {
    }

    public ImageInfo(GpuImage.Type type) {
        this.type = type;
    }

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

    public ImageInfo addRoles(Flag<GpuImage.Role> roles) {
        this.roles = this.roles.add(roles);
        return this;
    }

    public ImageInfo addCreateFlags(Flag<GpuImage.Create> createFlags) {
        this.createFlags = this.createFlags.add(createFlags);
        return this;
    }

    public ImageInfo useOptimalMipLevels() {
        mipLevels = COMPUTE_OPTIMAL_MIPS;
        return this;
    }

    public ImageInfo setCubeCompatible() {
        addCreateFlags(GpuImage.Create.CubeCompatible);
        return this;
    }

    public ImageInfo setType(GpuImage.Type type) {
        this.type = type;
        return this;
    }

    public ImageInfo setFormat(Format format) {
        this.format = format;
        return this;
    }

    public ImageInfo setLayout(GpuImage.Layout layout) {
        this.layout = layout;
        return this;
    }

    public ImageInfo setSize(IntVector size) {
        this.size.set(size);
        return this;
    }

    public ImageInfo setSize(int width, int height) {
        this.size.set(width, height);
        return this;
    }

    public ImageInfo setSize(int width, int height, int depth) {
        this.size.set(width, height, depth);
        return this;
    }

    public ImageInfo setSizeSquare(int size) {
        this.size.set(size, size);
        return this;
    }

    public ImageInfo setSizeCube(int size) {
        this.size.set(size, size, size);
        return this;
    }

    public ImageInfo setWidth(int width) {
        size.x = width;
        return this;
    }

    public ImageInfo setHeight(int height) {
        size.y = height;
        return this;
    }

    public ImageInfo setDepth(int depth) {
        size.z = depth;
        return this;
    }

    public ImageInfo setSamples(int samples) {
        this.samples = samples;
        return this;
    }

    public ImageInfo setMipLevels(int mipLevels) {
        this.mipLevels = mipLevels;
        return this;
    }

    public ImageInfo setArrayLayers(int arrayLayers) {
        this.arrayLayers = arrayLayers;
        return this;
    }

    public ImageInfo setTiling(GpuImage.Tiling tiling) {
        this.tiling = tiling;
        return this;
    }

    public ImageInfo setRoles(Flag<GpuImage.Role> roles) {
        this.roles = roles;
        return this;
    }

    public ImageInfo setCreateFlags(Flag<GpuImage.Create> createFlags) {
        this.createFlags = createFlags;
        return this;
    }

    public GpuImage.Type getType() {
        return type;
    }

    public Format getFormat() {
        return format;
    }

    public GpuImage.Layout getLayout() {
        return layout;
    }

    public IntVector getSize() {
        return size;
    }

    public int getSamples() {
        return samples;
    }

    public int getMipLevels() {
        if (mipLevels != COMPUTE_OPTIMAL_MIPS) {
            return mipLevels;
        }
        // floor(log2(largest dimension)) + 1, so the last level is 1x1x1
        return Integer.SIZE - Integer.numberOfLeadingZeros(Math.max(Math.max(size.x, size.y), size.z));
    }

    public int getArrayLayers() {
        return arrayLayers;
    }

    public GpuImage.Tiling getTiling() {
        return tiling;
    }

    public Flag<GpuImage.Role> getRoles() {
        return roles;
    }

    public Flag<GpuImage.Create> getCreateFlags() {
        return createFlags;
    }

}
