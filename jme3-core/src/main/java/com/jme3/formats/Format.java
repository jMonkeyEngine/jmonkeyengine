package com.jme3.formats;

import com.jme3.image.GpuImage;
import com.jme3.util.Flag;

import static com.jme3.formats.GlComponent.*;

public enum Format {

    // todo: implement more formats

    RGBA32_SFloat(16, 4, Space.SFloat, Aspects.Color, GL_FLOAT),
    RGBA16_SFloat(8, 4, Space.SFloat, Aspects.Color, GL_HALF_FLOAT),
    RGB32_SFloat(12, 3, Space.SFloat, Aspects.Color, GL_FLOAT),
    RGB16_SFloat(6, 3, Space.SFloat, Aspects.Color, GL_FLOAT),
    RG32_SFloat(8, 2, Space.SFloat, Aspects.Color, GL_FLOAT),
    R32_SFloat(4, 1, Space.SFloat, Aspects.Color, GL_FLOAT),
    RGBA32_SInt(16, 4, Space.SInt, Aspects.Color, GL_INT),
    RGB32_SInt(12, 3, Space.SInt, Aspects.Color, GL_INT),
    RG32_SInt(8, 2, Space.SInt, Aspects.Color, GL_INT),
    R32_SInt(4, 1, Space.SInt, Aspects.Color, GL_INT),
    R32_UInt(4, 1, Space.UInt, Aspects.Color, GL_UINT),

    RG16_SFloat(4, 2, Space.SFloat, Aspects.Color, GL_HALF_FLOAT),
    R16_SFloat(2, 1, Space.SFloat, Aspects.Color, GL_HALF_FLOAT),

    RGBA8_SRGB(4, 4, Space.SRGB, Aspects.Color, GL_UBYTE),
    RGBA8_UNorm(4, 4, Space.UNorm, Aspects.Color, GL_UBYTE),
    RGB8_SRGB(3, 3, Space.SRGB, Aspects.Color, GL_UBYTE),
    RGB8_UNorm(3, 3, Space.UNorm, Aspects.Color, GL_UBYTE),
    RG8_UNorm(2, 2, Space.UNorm, Aspects.Color, GL_UBYTE),
    R8_SRGB(1, 1, Space.SRGB, Aspects.Color, GL_UBYTE),
    R8_UNorm(1, 1, Space.UNorm, Aspects.Color, GL_UBYTE),
    R8_SNorm(1, 1, Space.SNorm, Aspects.Color, GL_BYTE),
    R16_UNorm(2, 1, Space.UNorm, Aspects.Color, GL_SHORT),
    R16_SNorm(2, 1, Space.SNorm, Aspects.Color, GL_SHORT),
    BGR8_SRGB(3, 3, Space.SRGB, Aspects.Color, GL_UBYTE),
    ABGR8_SRGB_Pack32(4, 1, Space.SRGB, Aspects.Color, GL_UBYTE),
    BGRA8_SRGB(4, 4, Space.SRGB, Aspects.Color, GL_UBYTE),
    BGRA8_UNorm(4, 4, Space.UNorm, Aspects.Color, GL_UBYTE),

    // 16-bit packed, with red in the most significant bits
    RGB565_UNorm_Pack16(2, 3, Space.UNorm, Aspects.Color, GL_UNKNOWN),
    RGB5A1_UNorm_Pack16(2, 4, Space.UNorm, Aspects.Color, GL_UNKNOWN),

    // block compressed: bytes are per 4x4 block of texels
    BC1_RGB_UNorm(8, 3, Space.UNorm),
    BC1_RGBA_UNorm(8, 4, Space.UNorm),
    BC2_UNorm(16, 4, Space.UNorm),
    BC3_UNorm(16, 4, Space.UNorm),
    BC4_UNorm(8, 1, Space.UNorm),
    BC4_SNorm(8, 1, Space.SNorm),
    BC5_UNorm(16, 2, Space.UNorm),
    BC5_SNorm(16, 2, Space.SNorm),
    BC6H_UFloat(16, 3, Space.UFloat),
    BC6H_SFloat(16, 3, Space.SFloat),
    BC7_UNorm(16, 4, Space.UNorm),
    BC7_SRGB(16, 4, Space.SRGB),
    ETC2_RGB8_UNorm(8, 3, Space.UNorm),
    ETC2_RGB8A1_UNorm(8, 4, Space.UNorm),
    ETC2_RGBA8_UNorm(16, 4, Space.UNorm),

    Depth32_SFloat(4, 1, Space.SFloat, Aspects.Depth, GL_FLOAT),
    Depth32_SFloat_Stencil8_UInt(5, 2, Space.SFloat, Aspects.DepthStencil, GL_UNKNOWN),
    Depth24_UNorm_Stencil8_UInt(4, 2, Space.UNorm, Aspects.DepthStencil, GL_UNKNOWN),
    Depth16_UNorm(2, 1, Space.UNorm, Aspects.Depth, GL_USHORT),
    Depth16_UNorm_Stencil8_UInt(3, 2, Space.UNorm, Aspects.DepthStencil, GL_UNKNOWN);

    public enum Space {

        Undefined(false),
        SFloat(false),
        UFloat(false),
        SNorm(true),
        UNorm(true),
        SInt(false),
        UInt(false),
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

    public enum Aspects {

        Color(true, false, false, GpuImage.Aspect.Color),
        Depth(false, true, false, GpuImage.Aspect.Depth),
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
