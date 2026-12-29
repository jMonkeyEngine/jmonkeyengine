package com.jme3.image;

import com.jme3.math.Vector2i;
import com.jme3.math.IntVector;
import com.jme3.util.Flag;

import java.util.ArrayList;
import java.util.Collection;

public class ImageCopy {

    private final Collection<Region> regions = new ArrayList<>();

    public ImageCopy add(Vector2i srcOffset, Vector2i dstOffset, Vector2i size, int srcMipLevel, int dstMipLevel, int srcBaseLayer, int dstBaseLayer, int layerCount, Flag<GpuImage.Aspect> aspects) {
        regions.add(new Region(srcOffset.toVector3(0), dstOffset.toVector3(0), size.toVector3(1), srcMipLevel, dstMipLevel, srcBaseLayer, dstBaseLayer, layerCount, aspects));
        return this;
    }

    public ImageCopy add(int width, int height, Flag<GpuImage.Aspect> aspects) {
        regions.add(new Region(IntVector.ZERO, IntVector.ZERO, new IntVector(width, height, 1), 0, 0, 0, 0, 1, aspects));
        return this;
    }

    public ImageCopy add(Vector2i size, Flag<GpuImage.Aspect> aspects) {
        return add(size.x, size.y, aspects);
    }

    public ImageCopy add(IntVector srcOffset, IntVector dstOffset, IntVector size, int srcMipLevel, int dstMipLevel, int srcBaseLayer, int dstBaseLayer, int layerCount, Flag<GpuImage.Aspect> aspects) {
        regions.add(new Region(srcOffset, dstOffset, size, srcMipLevel, dstMipLevel, srcBaseLayer, dstBaseLayer, layerCount, aspects));
        return this;
    }

    public ImageCopy add(IntVector size, Flag<GpuImage.Aspect> aspects) {
        regions.add(new Region(IntVector.ZERO, IntVector.ZERO, size, 0, 0, 0, 0, 1, aspects));
        return this;
    }

    public ImageCopy add(int width, int height, int depth, Flag<GpuImage.Aspect> aspects) {
        return add(new IntVector(width, height, depth), aspects);
    }

    /**
     * Returns the regions.
     *
     * @return regions
     */
    public Collection<Region> getRegions() {
        return regions;
    }

    public static class Region {

        private final IntVector srcOffset, dstOffset, size;
        private final int srcMipLevel, dstMipLevel, srcBaseLayer, dstBaseLayer, layerCount;
        private final Flag<GpuImage.Aspect> aspects;

        public Region(IntVector srcOffset, IntVector dstOffset, IntVector size, int srcMipLevel, int dstMipLevel, int srcBaseLayer, int dstBaseLayer, int layerCount, Flag<GpuImage.Aspect> aspects) {
            this.srcOffset = srcOffset;
            this.dstOffset = dstOffset;
            this.size = size;
            this.srcMipLevel = srcMipLevel;
            this.dstMipLevel = dstMipLevel;
            this.srcBaseLayer = srcBaseLayer;
            this.dstBaseLayer = dstBaseLayer;
            this.layerCount = layerCount;
            this.aspects = aspects;
        }

        /**
         * Returns the src offset.
         *
         * @return src offset
         */
        public IntVector getSrcOffset() {
            return srcOffset;
        }

        /**
         * Returns the dst offset.
         *
         * @return dst offset
         */
        public IntVector getDstOffset() {
            return dstOffset;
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
         * Returns the src mip level.
         *
         * @return src mip level
         */
        public int getSrcMipLevel() {
            return srcMipLevel;
        }

        /**
         * Returns the dst mip level.
         *
         * @return dst mip level
         */
        public int getDstMipLevel() {
            return dstMipLevel;
        }

        /**
         * Returns the src base layer.
         *
         * @return src base layer
         */
        public int getSrcBaseLayer() {
            return srcBaseLayer;
        }

        /**
         * Returns the dst base layer.
         *
         * @return dst base layer
         */
        public int getDstBaseLayer() {
            return dstBaseLayer;
        }

        /**
         * Returns the layer count.
         *
         * @return layer count
         */
        public int getLayerCount() {
            return layerCount;
        }

        /**
         * Returns the aspects.
         *
         * @return aspects
         */
        public Flag<GpuImage.Aspect> getAspects() {
            return aspects;
        }

    }

}
