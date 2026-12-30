package com.jme3.asset.ktx;

import com.jme3.formats.Format;

import java.nio.ByteBuffer;

/**
 * Texels of a KTX file, read by a {@link KTXLoader} and handed to its subclass to create an image
 * of its graphics API from.
 * <p>
 * The texels are tightly packed, rows from the top, in one buffer ordered by mip level, then array
 * layer, then cube face, then depth slice. A level therefore holds {@link #getImageCount()} images
 * of {@link #getImageSize(int)} bytes each, starting at {@link #getLevelOffset(int)}. For block
 * compressed formats, rows are rows of 4x4 blocks.
 */
public final class KTXData {

    private final Format format;
    private final int dimensions, width, height, depth, levels, layers, faces;
    private final boolean array;
    private final ByteBuffer data;
    private final int[] levelOffsets, imageSizes;

    /**
     * Creates texture data.
     *
     * @param format texel format
     * @param dimensions number of dimensions: 1, 2 or 3
     * @param width width of mip level 0
     * @param height height of mip level 0
     * @param depth depth of mip level 0
     * @param levels number of mip levels
     * @param layers number of array layers
     * @param faces number of faces, 6 for cube maps
     * @param array true if an array texture
     * @param data texel data
     * @param levelOffsets offset of each mip level in {@code data}
     * @param imageSizes size of one image of each mip level
     */
    public KTXData(Format format, int dimensions, int width, int height, int depth, int levels, int layers, int faces,
                   boolean array, ByteBuffer data, int[] levelOffsets, int[] imageSizes) {
        this.format = format;
        this.dimensions = dimensions;
        this.width = width;
        this.height = height;
        this.depth = depth;
        this.levels = levels;
        this.layers = layers;
        this.faces = faces;
        this.array = array;
        this.data = data;
        this.levelOffsets = levelOffsets;
        this.imageSizes = imageSizes;
    }

    /**
     * Returns the format.
     *
     * @return format of the texels
     */
    public Format getFormat() {
        return format;
    }

    /**
     * Returns the number of dimensions.
     *
     * @return number of dimensions of the texture: 1, 2 or 3
     */
    public int getDimensions() {
        return dimensions;
    }

    /**
     * Returns the width.
     *
     * @return width of mip level 0 in texels
     */
    public int getWidth() {
        return width;
    }

    /**
     * Returns the height.
     *
     * @return height of mip level 0 in texels, 1 for 1D textures
     */
    public int getHeight() {
        return height;
    }

    /**
     * Returns the depth.
     *
     * @return depth of mip level 0 in texels, 1 for 1D and 2D textures
     */
    public int getDepth() {
        return depth;
    }

    /**
     * Returns the width of a mip level.
     *
     * @param level mip level
     * @return width of {@code level} in texels
     */
    public int getWidth(int level) {
        return Math.max(1, width >> level);
    }

    /**
     * Returns the height of a mip level.
     *
     * @param level mip level
     * @return height of {@code level} in texels
     */
    public int getHeight(int level) {
        return Math.max(1, height >> level);
    }

    /**
     * Returns the depth of a mip level.
     *
     * @param level mip level
     * @return depth of {@code level} in texels
     */
    public int getDepth(int level) {
        return Math.max(1, depth >> level);
    }

    /**
     * Returns the number of mip levels.
     *
     * @return number of mip levels
     */
    public int getMipLevels() {
        return levels;
    }

    /**
     * Returns the number of array layers.
     *
     * @return number of array layers, 1 if the texture is not an array
     */
    public int getLayers() {
        return layers;
    }

    /**
     * Returns the number of faces.
     *
     * @return number of faces: 6 for cube maps, otherwise 1
     */
    public int getFaces() {
        return faces;
    }

    /**
     * Tests whether the texture is a cube map.
     *
     * @return true if the texture is a cube map or cube map array
     */
    public boolean isCube() {
        return faces == 6;
    }

    /**
     * Tests whether the texture is an array.
     *
     * @return true if the texture is an array texture, even of a single layer
     */
    public boolean isArray() {
        return array;
    }

    /**
     * Returns the number of images per mip level.
     *
     * @return number of images in each mip level: layers times faces
     */
    public int getImageCount() {
        return layers * faces;
    }

    /**
     * Gets the size of one image of a mip level: one face of one layer, including every depth
     * slice of 3D textures.
     *
     * @param level mip level
     * @return size of one image of {@code level} in bytes
     */
    public int getImageSize(int level) {
        return imageSizes[level];
    }

    /**
     * Returns the size of a mip level.
     *
     * @param level mip level
     * @return size of every image of {@code level} in bytes
     */
    public int getLevelSize(int level) {
        return imageSizes[level] * getImageCount();
    }

    /**
     * Returns the offset of a mip level.
     *
     * @param level mip level
     * @return offset of the first image of {@code level} in {@link #getData()}
     */
    public int getLevelOffset(int level) {
        return levelOffsets[level];
    }

    /**
     * Returns the texel data.
     *
     * @return every texel, from position 0 to the limit, which is the total size
     */
    public ByteBuffer getData() {
        return data;
    }

}
