package com.jme3.image;

import com.jme3.math.IntVector;
import com.jme3.util.Flag;

import java.util.ArrayList;
import java.util.Collection;

public class BufferImageCopy {

    private final Collection<Region> regions = new ArrayList<>();

    public BufferImageCopy add(int bufferOffset, IntVector imageOffset, IntVector imageSize, int imageMipLevel, int imageBaseLayer, int imageLayerCount, Flag<GpuImage.Aspect> aspects) {
        // imageOffset = zero = tightly packed buffer
        regions.add(new Region(bufferOffset, IntVector.ZERO, imageOffset, imageSize, imageMipLevel, imageBaseLayer, imageLayerCount, aspects));
        return this;
    }

    public BufferImageCopy add(int bufferOffset, IntVector imageSize, Flag<GpuImage.Aspect> aspects) {
        regions.add(new Region(bufferOffset, IntVector.ZERO, IntVector.ZERO, imageSize, 0, 0, 1, aspects));
        return this;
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

        private final int bufferOffset;
        private final IntVector bufferTexels;
        private final IntVector imageOffset, imageSize;
        private final int imageMipLevel, imageBaseLayer, imageLayerCount;
        private final Flag<GpuImage.Aspect> aspects;

        public Region(int bufferOffset, IntVector bufferTexels, IntVector imageOffset, IntVector imageSize, int imageMipLevel, int imageBaseLayer, int imageLayerCount, Flag<GpuImage.Aspect> aspects) {
            this.bufferOffset = bufferOffset;
            this.bufferTexels = bufferTexels;
            this.imageOffset = imageOffset;
            this.imageSize = imageSize;
            this.imageMipLevel = imageMipLevel;
            this.imageBaseLayer = imageBaseLayer;
            this.imageLayerCount = imageLayerCount;
            this.aspects = aspects;
        }

        /**
         * Returns the buffer offset.
         *
         * @return buffer offset
         */
        public int getBufferOffset() {
            return bufferOffset;
        }

        /**
         * Returns the buffer texels.
         *
         * @return buffer texels
         */
        public IntVector getBufferTexels() {
            return bufferTexels;
        }

        /**
         * Returns the image offset.
         *
         * @return image offset
         */
        public IntVector getImageOffset() {
            return imageOffset;
        }

        /**
         * Returns the image size.
         *
         * @return image size
         */
        public IntVector getImageSize() {
            return imageSize;
        }

        /**
         * Returns the image mip level.
         *
         * @return image mip level
         */
        public int getImageMipLevel() {
            return imageMipLevel;
        }

        /**
         * Returns the image base layer.
         *
         * @return image base layer
         */
        public int getImageBaseLayer() {
            return imageBaseLayer;
        }

        /**
         * Returns the image layer count.
         *
         * @return image layer count
         */
        public int getImageLayerCount() {
            return imageLayerCount;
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
