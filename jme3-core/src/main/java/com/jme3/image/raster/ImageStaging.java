/*
 * Copyright (c) 2009-2026 jMonkeyEngine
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
package com.jme3.image.raster;

import com.jme3.formats.Format;
import com.jme3.math.IntVector;
import com.jme3.buffer.BufferType;
import com.jme3.memory.MemoryAllocator;
import com.jme3.buffer.GpuBuffer;
import com.jme3.commands.CommandBuffer;
import com.jme3.commands.CommandPool;
import com.jme3.image.BufferImageCopy;
import com.jme3.image.GpuImage;
import com.jme3.util.Flag;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;

/**
 * A copy in host memory of a range of mip levels of an image on the device, of any engine, to
 * read and write with {@link ImageRaster rasters}. The copy is made by
 * {@link #download(CommandPool) downloading} the levels, and written back by
 * {@link #upload(CommandPool) uploading} them, both with the engine's transfer commands.
 * <p>
 * The copy holds every array layer of each level in the range, and every depth slice of 3D images.
 * Only formats {@link ImageRaster#isSupported(Format) rasters support}
 * may be staged.
 * <p>
 * Downloading and uploading wait for the transfer to finish, and leave the image in the layout it
 * was in. They must be called on the engine's thread where the engine has one, as OpenGL does.
 */
public class ImageStaging {

    private final GpuImage image;
    private final int baseLevel, levelCount;
    private final int slices;
    private final int texelBytes;
    private final int[] offsets;
    private final GpuBuffer buffer;
    private final ByteBuffer memory;
    // the command buffer the last download was recorded into, until it is completed
    private CommandBuffer downloadCmd;

    /**
     * Creates a staging copy of levels {@code baseLevel} to {@code baseLevel + levelCount - 1} of
     * {@code image}, with undefined contents until {@link #download(CommandPool) downloaded} or
     * written.
     *
     * @param allocator allocates the host visible buffer holding the copy
     * @param image image to stage
     * @param baseLevel first mip level to stage
     * @param levelCount number of mip levels to stage
     * @throws UnsupportedOperationException if rasters do not support the image's format
     * @throws IllegalArgumentException if the levels are out of the image's range, or the image is
     *                                  multisampled
     */
    public ImageStaging(MemoryAllocator allocator, GpuImage image, int baseLevel, int levelCount) {
        if (!ImageRaster.isSupported(image.getFormat())) {
            throw new UnsupportedOperationException("Images of format " + image.getFormat() + " cannot be staged.");
        }
        if (baseLevel < 0 || levelCount < 1 || baseLevel + levelCount > image.getMipLevels()) {
            throw new IllegalArgumentException("Levels " + baseLevel + " to " + (baseLevel + levelCount - 1)
                    + " are out of the image's " + image.getMipLevels() + " levels.");
        }
        if (image.getSamples() > 1) {
            throw new IllegalArgumentException("Multisampled images cannot be staged.");
        }
        this.image = image;
        this.baseLevel = baseLevel;
        this.levelCount = levelCount;
        this.texelBytes = ImageCodec.lookup(image.getFormat()).getBytes();
        this.slices = image.getArrayLayers();
        offsets = new int[levelCount + 1];
        long total = 0;
        for (int i = 0; i < levelCount; i++) {
            offsets[i] = (int)total;
            IntVector s = getLevelSize(baseLevel + i);
            total += (long)s.x * s.y * s.z * slices * texelBytes;
            if (total > Integer.MAX_VALUE) {
                throw new IllegalArgumentException("Staged levels are too large: " + total + " bytes.");
            }
        }
        offsets[levelCount] = (int)total;
        buffer = allocator.createBuffer(BufferType.Readback, (int)total,
                Flag.of(GpuBuffer.Role.TransferSrc, GpuBuffer.Role.TransferDst));
        memory = MemoryUtil.memByteBuffer(buffer.cache().getAddress(), (int)total);
    }

    /**
     * Returns the size of the level in texels, at least 1 in each dimension.
     *
     * @param level mip level of the image
     * @return size of the level in texels, at least 1 in each dimension
     */
    public IntVector getLevelSize(int level) {
        IntVector size = image.getSize();
        return new IntVector(Math.max(1, size.x >> level), Math.max(1, size.y >> level),
                image.getType() == GpuImage.Type.ThreeDimensional ? Math.max(1, size.z >> level) : 1);
    }

    /**
     * Gets the number of 2D slices of a staged level: its depth for 3D images, otherwise the
     * image's array layers.
     *
     * @param level staged mip level of the image
     * @return number of slices
     */
    public int getSliceCount(int level) {
        return getLevelSize(level).z * slices;
    }

    /**
     * Gets a raster of a 2D slice of a staged level.
     *
     * @param level staged mip level of the image
     * @param slice array layer, or depth slice of a 3D image
     * @param convertToLinear true to exchange colors in linear space if the image is sRGB encoded
     * @return raster over the staged copy
     * @throws IllegalArgumentException if the level is not staged or the slice is out of range
     */
    public ImageRaster getRaster(int level, int slice, boolean convertToLinear) {
        int i = level - baseLevel;
        if (i < 0 || i >= levelCount) {
            throw new IllegalArgumentException("Level " + level + " is not staged.");
        }
        IntVector s = getLevelSize(level);
        if (slice < 0 || slice >= s.z * slices) {
            throw new IllegalArgumentException("Slice " + slice + " is out of the level's " + (s.z * slices) + " slices.");
        }
        int offset = offsets[i] + slice * s.x * s.y * texelBytes;
        return new DefaultImageRaster(memory, offset, image.getFormat(), s.x, s.y, convertToLinear, false, null);
    }

    /**
     * Copies the staged levels of the image into host memory, and waits for the copy to finish.
     *
     * @param pool pool to allocate the transfer commands from
     * @return this staging
     * @throws IllegalStateException if the image has no defined contents, being in the
     *                               {@link GpuImage.Layout#Undefined undefined} layout
     * @throws IllegalArgumentException if the image cannot be a {@link GpuImage.Role#TransferSrc
     *                                  transfer source}
     */
    public ImageStaging download(CommandPool pool) {
        CommandBuffer cmd = pool.allocate(CommandBuffer.Level.Primary);
        cmd.beginRecording();
        recordDownload(cmd);
        cmd.endRecording();
        cmd.submit();
        cmd.awaitCompletion(Long.MAX_VALUE); // effectively unbounded
        completeDownload();
        return this;
    }

    /**
     * Records copying the staged levels of the image into host memory, leaving the image in the
     * layout it is in when recorded. Once {@code cmd} has finished executing,
     * {@link #completeDownload()} must be called before the copy is read.
     *
     * @param cmd command buffer to record into, with no frame buffer being rendered to
     * @return this staging
     * @throws IllegalStateException if the image has no defined contents, being in the
     *                               {@link GpuImage.Layout#Undefined undefined} layout
     * @throws IllegalArgumentException if the image cannot be a {@link GpuImage.Role#TransferSrc
     *                                  transfer source}
     */
    public ImageStaging recordDownload(CommandBuffer cmd) {
        GpuImage.Layout layout = image.getLayout();
        if (layout == GpuImage.Layout.Undefined) {
            throw new IllegalStateException("The image has no contents to download.");
        }
        if (!image.getRoles().contains(GpuImage.Role.TransferSrc)) {
            throw new IllegalArgumentException("The image cannot be downloaded without the TransferSrc role.");
        }
        image.transitionLayout(cmd, GpuImage.Layout.TransferSrcOptimal);
        cmd.cmdCopy(image, buffer, regions());
        image.transitionLayout(cmd, layout);
        downloadCmd = cmd;
        return this;
    }

    /**
     * Makes the copy a {@link #recordDownload recorded download} wrote visible to the host. Must
     * be called after the command buffer has finished executing, and before the copy is read.
     *
     * @return this staging
     * @throws IllegalStateException if no download was recorded since the last was completed
     */
    public ImageStaging completeDownload() {
        if (downloadCmd == null) {
            throw new IllegalStateException("No download was recorded.");
        }
        buffer.invalidateCache(downloadCmd);
        downloadCmd = null;
        return this;
    }

    /**
     * Copies the staged levels from host memory into the image, and waits for the copy to finish.
     * The image is left in the layout it was in, or in
     * {@link GpuImage.Layout#TransferDstOptimal} if that was
     * {@link GpuImage.Layout#Undefined undefined}.
     *
     * @param pool pool to allocate the transfer commands from
     * @return this staging
     * @throws IllegalArgumentException if the image cannot be a {@link GpuImage.Role#TransferDst
     *                                  transfer destination}
     */
    public ImageStaging upload(CommandPool pool) {
        if (!image.getRoles().contains(GpuImage.Role.TransferDst)) {
            throw new IllegalArgumentException("The image cannot be uploaded to without the TransferDst role.");
        }
        GpuImage.Layout layout = image.getLayout();
        CommandBuffer cmd = pool.allocate(CommandBuffer.Level.Primary);
        cmd.beginRecording();
        buffer.flushCache(cmd);
        image.transitionLayout(cmd, GpuImage.Layout.TransferDstOptimal);
        cmd.cmdCopy(buffer, image, regions());
        if (layout != GpuImage.Layout.Undefined && layout != GpuImage.Layout.PreInitialized) {
            image.transitionLayout(cmd, layout);
        }
        cmd.endRecording();
        cmd.submit();
        cmd.awaitCompletion(Long.MAX_VALUE); // effectively unbounded
        return this;
    }

    private BufferImageCopy regions() {
        BufferImageCopy copy = new BufferImageCopy();
        for (int i = 0; i < levelCount; i++) {
            copy.add(offsets[i], IntVector.ZERO, getLevelSize(baseLevel + i), baseLevel + i, 0, slices,
                    image.getFormat().getAspects().getImageAspect());
        }
        return copy;
    }

    /**
     * Returns the staged image.
     *
     * @return the staged image
     */
    public GpuImage getImage() {
        return image;
    }

    /**
     * Returns the first staged mip level.
     *
     * @return first staged mip level
     */
    public int getBaseLevel() {
        return baseLevel;
    }

    /**
     * Returns the number of staged mip levels.
     *
     * @return number of staged mip levels
     */
    public int getLevelCount() {
        return levelCount;
    }

    /**
     * Destroys the host visible buffer holding the copy. Rasters of the copy must not be used
     * afterward.
     */
    public void destroy() {
        buffer.destroy();
    }

}
