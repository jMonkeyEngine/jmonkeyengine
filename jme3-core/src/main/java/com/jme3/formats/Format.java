package com.jme3.formats;

import com.jme3.image.GpuImage;
import com.jme3.util.Flag;

import static com.jme3.formats.GlComponent.*;

/**
 * Graphics-API-agnostic pixel format of images and vertex attributes.
 *
 * <p>Each format records its size in bytes (per pixel, or per 4x4 block for block compressed
 * formats), its number of components, its numeric {@link Space}, its {@link Aspects}, and its
 * OpenGL component type. Use {@link #getEnum(EnumInterpreter)} and {@link #byEnum(EnumInterpreter,
 * int)} to convert to and from an API's format values.
 */
public enum Format {

    // todo: implement more formats

    /**
     * RGBA, 32 bits per channel, signed float.
     */
    RGBA32_SFloat(16, 4, Space.SFloat, Aspects.Color, GL_FLOAT),
    /**
     * RGBA, 16 bits per channel, signed float.
     */
    RGBA16_SFloat(8, 4, Space.SFloat, Aspects.Color, GL_HALF_FLOAT),
    /**
     * RGB, 32 bits per channel, signed float.
     */
    RGB32_SFloat(12, 3, Space.SFloat, Aspects.Color, GL_FLOAT),
    RGB16_SFloat(6, 3, Space.SFloat, Aspects.Color, GL_HALF_FLOAT),
    /**
     * RGB, 16 bits per channel, signed float.
     */
    RGB16_SFloat(6, 3, Space.SFloat, Aspects.Color, GL_FLOAT),
    /**
     * RG, 32 bits per channel, signed float.
     */
    RG32_SFloat(8, 2, Space.SFloat, Aspects.Color, GL_FLOAT),
    /**
     * R, 32 bits per channel, signed float.
     */
    R32_SFloat(4, 1, Space.SFloat, Aspects.Color, GL_FLOAT),
    /**
     * RGBA, 32 bits per channel, signed integer.
     */
    RGBA32_SInt(16, 4, Space.SInt, Aspects.Color, GL_INT),
    /**
     * RGB, 32 bits per channel, signed integer.
     */
    RGB32_SInt(12, 3, Space.SInt, Aspects.Color, GL_INT),
    /**
     * RG, 32 bits per channel, signed integer.
     */
    RG32_SInt(8, 2, Space.SInt, Aspects.Color, GL_INT),
    /**
     * R, 32 bits per channel, signed integer.
     */
    R32_SInt(4, 1, Space.SInt, Aspects.Color, GL_INT),
    /**
     * R, 32 bits per channel, unsigned integer.
     */
    R32_UInt(4, 1, Space.UInt, Aspects.Color, GL_UINT),

    /**
     * RG, 16 bits per channel, signed float.
     */
    RG16_SFloat(4, 2, Space.SFloat, Aspects.Color, GL_HALF_FLOAT),
    /**
     * R, 16 bits per channel, signed float.
     */
    R16_SFloat(2, 1, Space.SFloat, Aspects.Color, GL_HALF_FLOAT),

    /**
     * RGBA, 8 bits per channel, sRGB encoded.
     */
    RGBA8_SRGB(4, 4, Space.SRGB, Aspects.Color, GL_UBYTE),
    /**
     * RGBA, 8 bits per channel, unsigned normalized.
     */
    RGBA8_UNorm(4, 4, Space.UNorm, Aspects.Color, GL_UBYTE),
    /**
     * RGB, 8 bits per channel, sRGB encoded.
     */
    RGB8_SRGB(3, 3, Space.SRGB, Aspects.Color, GL_UBYTE),
    /**
     * RGB, 8 bits per channel, unsigned normalized.
     */
    RGB8_UNorm(3, 3, Space.UNorm, Aspects.Color, GL_UBYTE),
    /**
     * RG, 8 bits per channel, unsigned normalized.
     */
    RG8_UNorm(2, 2, Space.UNorm, Aspects.Color, GL_UBYTE),
    /**
     * R, 8 bits per channel, sRGB encoded.
     */
    R8_SRGB(1, 1, Space.SRGB, Aspects.Color, GL_UBYTE),
    /**
     * R, 8 bits per channel, unsigned normalized.
     */
    R8_UNorm(1, 1, Space.UNorm, Aspects.Color, GL_UBYTE),
    /**
     * R, 8 bits per channel, signed normalized.
     */
    R8_SNorm(1, 1, Space.SNorm, Aspects.Color, GL_BYTE),
    /**
     * R, 16 bits per channel, unsigned normalized.
     */
    R16_UNorm(2, 1, Space.UNorm, Aspects.Color, GL_SHORT),
    /**
     * R, 16 bits per channel, signed normalized.
     */
    R16_SNorm(2, 1, Space.SNorm, Aspects.Color, GL_SHORT),
    /**
     * BGR, 8 bits per channel, sRGB encoded.
     */
    BGR8_SRGB(3, 3, Space.SRGB, Aspects.Color, GL_UBYTE),
    /**
     * ABGR packed into 32 bits, 8 bits per channel, sRGB encoded.
     */
    ABGR8_SRGB_Pack32(4, 1, Space.SRGB, Aspects.Color, GL_UBYTE),
    /**
     * BGRA, 8 bits per channel, sRGB encoded.
     */
    BGRA8_SRGB(4, 4, Space.SRGB, Aspects.Color, GL_UBYTE),
    /**
     * BGRA, 8 bits per channel, unsigned normalized.
     */
    BGRA8_UNorm(4, 4, Space.UNorm, Aspects.Color, GL_UBYTE),

    // 16-bit packed, with red in the most significant bits
    /**
     * RGB packed into 16 bits, 5, 6 and 5 bits per channel.
     */
    RGB565_UNorm_Pack16(2, 3, Space.UNorm, Aspects.Color, GL_UNKNOWN),
    /**
     * RGBA packed into 16 bits, 5 bits per color channel and 1 alpha bit.
     */
    RGB5A1_UNorm_Pack16(2, 4, Space.UNorm, Aspects.Color, GL_UNKNOWN),

    // block compressed: bytes are per 4x4 block of texels
    /**
     * BC1 compressed RGB.
     */
    BC1_RGB_UNorm(8, 3, Space.UNorm),
    /**
     * BC1 compressed RGBA with 1-bit alpha.
     */
    BC1_RGBA_UNorm(8, 4, Space.UNorm),
    /**
     * BC2 compressed RGBA.
     */
    BC2_UNorm(16, 4, Space.UNorm),
    /**
     * BC3 compressed RGBA.
     */
    BC3_UNorm(16, 4, Space.UNorm),
    /**
     * BC4 compressed single channel, unsigned normalized.
     */
    BC4_UNorm(8, 1, Space.UNorm),
    /**
     * BC4 compressed single channel, signed normalized.
     */
    BC4_SNorm(8, 1, Space.SNorm),
    /**
     * BC5 compressed two channels, unsigned normalized.
     */
    BC5_UNorm(16, 2, Space.UNorm),
    /**
     * BC5 compressed two channels, signed normalized.
     */
    BC5_SNorm(16, 2, Space.SNorm),
    /**
     * BC6H compressed RGB, unsigned float.
     */
    BC6H_UFloat(16, 3, Space.UFloat),
    /**
     * BC6H compressed RGB, signed float.
     */
    BC6H_SFloat(16, 3, Space.SFloat),
    /**
     * BC7 compressed RGBA, unsigned normalized.
     */
    BC7_UNorm(16, 4, Space.UNorm),
    /**
     * BC7 compressed RGBA, sRGB encoded.
     */
    BC7_SRGB(16, 4, Space.SRGB),
    /**
     * ETC2 compressed RGB.
     */
    ETC2_RGB8_UNorm(8, 3, Space.UNorm),
    /**
     * ETC2 compressed RGB with 1-bit alpha.
     */
    ETC2_RGB8A1_UNorm(8, 4, Space.UNorm),
    /**
     * ETC2 compressed RGBA.
     */
    ETC2_RGBA8_UNorm(16, 4, Space.UNorm),

    /**
     * 32-bit float depth.
     */
    Depth32_SFloat(4, 1, Space.SFloat, Aspects.Depth, GL_FLOAT),
    /**
     * 32-bit float depth and 8-bit stencil.
     */
    Depth32_SFloat_Stencil8_UInt(5, 2, Space.SFloat, Aspects.DepthStencil, GL_UNKNOWN),
    /**
     * 24-bit normalized depth and 8-bit stencil.
     */
    Depth24_UNorm_Stencil8_UInt(4, 2, Space.UNorm, Aspects.DepthStencil, GL_UNKNOWN),
    /**
     * 16-bit normalized depth.
     */
    Depth16_UNorm(2, 1, Space.UNorm, Aspects.Depth, GL_USHORT),
    /**
     * 16-bit normalized depth and 8-bit stencil.
     */
    Depth16_UNorm_Stencil8_UInt(3, 2, Space.UNorm, Aspects.DepthStencil, GL_UNKNOWN);

    /**
     * How component values are encoded.
     */
    public enum Space {

        /**
         * Unknown encoding.
         */
        Undefined(false),
        /**
         * Signed float.
         */
        SFloat(false),
        /**
         * Unsigned float.
         */
        UFloat(false),
        /**
         * Signed normalized integer, read as [-1, 1].
         */
        SNorm(true),
        /**
         * Unsigned normalized integer, read as [0, 1].
         */
        UNorm(true),
        /**
         * Signed integer.
         */
        SInt(false),
        /**
         * Unsigned integer.
         */
        UInt(false),
        /**
         * sRGB encoded, read as linear [0, 1].
         */
        SRGB(true);

        private final boolean normalized;

        Space(boolean normalized) {
            this.normalized = normalized;
        }

        /**
         * Tests whether this is normalized.
         *
         * @return true if normalized
         */
        public boolean isNormalized() {
            return normalized;
        }

    }

    /**
     * Which aspects of an image a format holds.
     */
    public enum Aspects {

        /**
         * Color only.
         */
        Color(true, false, false, GpuImage.Aspect.Color),
        /**
         * Depth only.
         */
        Depth(false, true, false, GpuImage.Aspect.Depth),
        /**
         * Depth and stencil.
         */
        DepthStencil(false, true, true, GpuImage.Aspect.DepthStencil);

        private final boolean color, depth, stencil;
        private final Flag<GpuImage.Aspect> imageAspect;

        Aspects(boolean color, boolean depth, boolean stencil, Flag<GpuImage.Aspect> imageAspect) {
            this.color = color;
            this.depth = depth;
            this.stencil = stencil;
            this.imageAspect = imageAspect;
        }

        /**
         * Returns the color flag.
         *
         * @return color flag
         */
        public boolean isColor() {
            return color;
        }

        /**
         * Returns the depth flag.
         *
         * @return depth flag
         */
        public boolean isDepth() {
            return depth;
        }

        /**
         * Returns the stencil flag.
         *
         * @return stencil flag
         */
        public boolean isStencil() {
            return stencil;
        }

        /**
         * Returns the image aspect.
         *
         * @return image aspect
         */
        public Flag<GpuImage.Aspect> getImageAspect() {
            return imageAspect;
        }
    }

    private final int bytes;
    private final int components;
    private final Space space;
    private final Aspects aspects;
    private final int glComponent;
    private final boolean compressed;

    Format(int bytes, int components, Space space, Aspects aspects, int glComponent) {
        this(bytes, components, space, aspects, glComponent, false);
    }

    /**
     * Block compressed color format, whose blocks are 4x4 texels.
     */
    Format(int blockBytes, int components, Space space) {
        this(blockBytes, components, space, Aspects.Color, GL_UNKNOWN, true);
    }

    Format(int bytes, int components, Space space, Aspects aspects, int glComponent, boolean compressed) {
        this.bytes = bytes;
        this.components = components;
        this.space = space;
        this.aspects = aspects;
        this.glComponent = glComponent;
        this.compressed = compressed;
    }

    /**
     * Translates this format to an API value.
     *
     * @param interpreter API interpreter
     * @return API value
     * @throws UnsupportedOperationException if the API has no equivalent
     */
    public int getEnum(EnumInterpreter interpreter) {
        return interpreter.getFormatEnum(this);
    }

    /**
     * Gets the bytes per texel, or for {@link #isCompressed() compressed} formats, the bytes per
     * 4x4 block of texels.
     *
     * @return bytes per texel or block
     */
    public int getBytes() {
        return bytes;
    }

    /**
     * Gets the bits per texel, which for {@link #isCompressed() compressed} formats is the
     * average over a block.
     *
     * @return bits per texel
     */
    public int getBitsPerPixel() {
        return compressed ? bytes * 8 / 16 : bytes * 8;
    }

    /**
     * Tests whether this format is block compressed.
     *
     * @return true if this format is block compressed
     */
    public boolean isCompressed() {
        return compressed;
    }

    /**
     * Returns the components.
     *
     * @return components
     */
    public int getComponents() {
        return components;
    }

    /**
     * Returns the space.
     *
     * @return space
     */
    public Space getSpace() {
        return space;
    }

    /**
     * Returns the aspects.
     *
     * @return aspects
     */
    public Aspects getAspects() {
        return aspects;
    }

    /**
     * Returns the OpenGL component.
     *
     * @return OpenGL component
     */
    public int getGlComponent() {
        return glComponent;
    }

    /**
     * Finds the format with an API value.
     *
     * @param interpreter API interpreter
     * @param enm API value
     * @return format
     * @throws IllegalArgumentException if no format has the value
     */
    public static Format byEnum(EnumInterpreter interpreter, int enm) {
        for (Format f : values()) {
            int e;
            try {
                e = f.getEnum(interpreter);
            } catch (UnsupportedOperationException ex) {
                continue; // no equivalent in this graphics API, so it cannot be the one sought
            }
            if (e == enm) return f;
        }
        throw new IllegalArgumentException("Format enum " + enm + " is not supported.");
    }

}
