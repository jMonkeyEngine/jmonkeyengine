package com.jme3.opengl;

import com.jme3.formats.Format;
import com.jme3.image.AddressMode;
import com.jme3.image.BorderColor;
import com.jme3.image.ColorSwizzle;
import com.jme3.image.FilterMode;
import com.jme3.image.MipmapMode;
import com.jme3.image.ImageView;
import com.jme3.image.Sampler;
import com.jme3.mesh.IndexType;
import com.jme3.pipeline.*;
import com.jme3.pipeline.StencilOp;
import com.jme3.pipeline.graphics.ColorBlendAttachment;

import static org.lwjgl.opengl.ARBTextureCompressionBPTC.*;
import static org.lwjgl.opengl.EXTTextureCompressionS3TC.*;
import static org.lwjgl.opengl.GL45.*;

/**
 * Translations from the engine's (Vulkan valued) enums to OpenGL enums.
 */
public final class GlEnums {

    private GlEnums() {}

    /**
     * How an engine {@link Format} is stored in and transferred to an OpenGL texture.
     */
    public static final class TexFormat {

        /** Internal format of textures. */
        public final int internal;
        /** Pixel format and type of transfers; 0 for compressed formats. */
        public final int format, type;
        /** Whether the format is compressed. */
        public final boolean compressed;

        TexFormat(int internal, int format, int type) {
            this.internal = internal;
            this.format = format;
            this.type = type;
            this.compressed = false;
        }

        TexFormat(int compressedInternal) {
            this.internal = compressedInternal;
            this.format = 0;
            this.type = 0;
            this.compressed = true;
        }

    }

    /**
     * Converts a format to OpenGL texture formats.
     *
     * @param f engine format
     * @return OpenGL storage and transfer formats of {@code f}
     * @throws UnsupportedOperationException if OpenGL has no equivalent
     */
    public static TexFormat texFormat(Format f) {
        switch (f) {
            case RGBA32_SFloat: return new TexFormat(GL_RGBA32F, GL_RGBA, GL_FLOAT);
            case RGBA16_SFloat: return new TexFormat(GL_RGBA16F, GL_RGBA, GL_HALF_FLOAT);
            case RGB32_SFloat: return new TexFormat(GL_RGB32F, GL_RGB, GL_FLOAT);
            case RGB16_SFloat: return new TexFormat(GL_RGB16F, GL_RGB, GL_HALF_FLOAT);
            case RG32_SFloat: return new TexFormat(GL_RG32F, GL_RG, GL_FLOAT);
            case R32_SFloat: return new TexFormat(GL_R32F, GL_RED, GL_FLOAT);
            case RG16_SFloat: return new TexFormat(GL_RG16F, GL_RG, GL_HALF_FLOAT);
            case R16_SFloat: return new TexFormat(GL_R16F, GL_RED, GL_HALF_FLOAT);
            case RGBA32_SInt: return new TexFormat(GL_RGBA32I, GL_RGBA_INTEGER, GL_INT);
            case RGB32_SInt: return new TexFormat(GL_RGB32I, GL_RGB_INTEGER, GL_INT);
            case RG32_SInt: return new TexFormat(GL_RG32I, GL_RG_INTEGER, GL_INT);
            case R32_SInt: return new TexFormat(GL_R32I, GL_RED_INTEGER, GL_INT);
            case R32_UInt: return new TexFormat(GL_R32UI, GL_RED_INTEGER, GL_UNSIGNED_INT);
            case RGBA8_SRGB: return new TexFormat(GL_SRGB8_ALPHA8, GL_RGBA, GL_UNSIGNED_BYTE);
            case RGBA8_UNorm: return new TexFormat(GL_RGBA8, GL_RGBA, GL_UNSIGNED_BYTE);
            case RGB8_SRGB: return new TexFormat(GL_SRGB8, GL_RGB, GL_UNSIGNED_BYTE);
            case RGB8_UNorm: return new TexFormat(GL_RGB8, GL_RGB, GL_UNSIGNED_BYTE);
            case RG8_UNorm: return new TexFormat(GL_RG8, GL_RG, GL_UNSIGNED_BYTE);
            // core OpenGL has no single channel sRGB format
            case R8_SRGB:
            case R8_UNorm: return new TexFormat(GL_R8, GL_RED, GL_UNSIGNED_BYTE);
            case BGR8_SRGB: return new TexFormat(GL_SRGB8, GL_BGR, GL_UNSIGNED_BYTE);
            case ABGR8_SRGB_Pack32: return new TexFormat(GL_SRGB8_ALPHA8, GL_RGBA, GL_UNSIGNED_INT_8_8_8_8_REV);
            case BGRA8_SRGB: return new TexFormat(GL_SRGB8_ALPHA8, GL_BGRA, GL_UNSIGNED_BYTE);
            case BGRA8_UNorm: return new TexFormat(GL_RGBA8, GL_BGRA, GL_UNSIGNED_BYTE);
            case RGB565_UNorm_Pack16: return new TexFormat(GL_RGB565, GL_RGB, GL_UNSIGNED_SHORT_5_6_5);
            case RGB5A1_UNorm_Pack16: return new TexFormat(GL_RGB5_A1, GL_RGBA, GL_UNSIGNED_SHORT_5_5_5_1);
            case BC1_RGB_UNorm: return new TexFormat(GL_COMPRESSED_RGB_S3TC_DXT1_EXT);
            case BC1_RGBA_UNorm: return new TexFormat(GL_COMPRESSED_RGBA_S3TC_DXT1_EXT);
            case BC2_UNorm: return new TexFormat(GL_COMPRESSED_RGBA_S3TC_DXT3_EXT);
            case BC3_UNorm: return new TexFormat(GL_COMPRESSED_RGBA_S3TC_DXT5_EXT);
            case BC4_UNorm: return new TexFormat(GL_COMPRESSED_RED_RGTC1);
            case BC4_SNorm: return new TexFormat(GL_COMPRESSED_SIGNED_RED_RGTC1);
            case BC5_UNorm: return new TexFormat(GL_COMPRESSED_RG_RGTC2);
            case BC5_SNorm: return new TexFormat(GL_COMPRESSED_SIGNED_RG_RGTC2);
            case BC6H_UFloat: return new TexFormat(GL_COMPRESSED_RGB_BPTC_UNSIGNED_FLOAT_ARB);
            case BC6H_SFloat: return new TexFormat(GL_COMPRESSED_RGB_BPTC_SIGNED_FLOAT_ARB);
            case BC7_UNorm: return new TexFormat(GL_COMPRESSED_RGBA_BPTC_UNORM_ARB);
            case BC7_SRGB: return new TexFormat(GL_COMPRESSED_SRGB_ALPHA_BPTC_UNORM_ARB);
            case ETC2_RGB8_UNorm: return new TexFormat(GL_COMPRESSED_RGB8_ETC2);
            case ETC2_RGB8A1_UNorm: return new TexFormat(GL_COMPRESSED_RGB8_PUNCHTHROUGH_ALPHA1_ETC2);
            case ETC2_RGBA8_UNorm: return new TexFormat(GL_COMPRESSED_RGBA8_ETC2_EAC);
            case Depth32_SFloat: return new TexFormat(GL_DEPTH_COMPONENT32F, GL_DEPTH_COMPONENT, GL_FLOAT);
            case Depth32_SFloat_Stencil8_UInt: return new TexFormat(GL_DEPTH32F_STENCIL8, GL_DEPTH_STENCIL, GL_FLOAT_32_UNSIGNED_INT_24_8_REV);
            case Depth24_UNorm_Stencil8_UInt: return new TexFormat(GL_DEPTH24_STENCIL8, GL_DEPTH_STENCIL, GL_UNSIGNED_INT_24_8);
            case Depth16_UNorm: return new TexFormat(GL_DEPTH_COMPONENT16, GL_DEPTH_COMPONENT, GL_UNSIGNED_SHORT);
            // OpenGL has no D16S8 format; the nearest with stencil is used for storage
            case Depth16_UNorm_Stencil8_UInt: return new TexFormat(GL_DEPTH24_STENCIL8, GL_DEPTH_STENCIL, GL_UNSIGNED_INT_24_8);
            default: throw new UnsupportedOperationException("OpenGL has no equivalent of format " + f);
        }
    }

    /**
     * Tests whether a format can be a texture.
     *
     * @param f engine format
     * @param caps context capabilities
     * @return true if textures of {@code f} can be created in the context
     */
    public static boolean isTexFormatSupported(Format f, GlCaps caps) {
        try {
            texFormat(f);
        } catch (UnsupportedOperationException e) {
            return false;
        }
        switch (f) {
            case BC1_RGB_UNorm: case BC1_RGBA_UNorm: case BC2_UNorm: case BC3_UNorm: return caps.s3tc;
            case BC4_UNorm: case BC4_SNorm: case BC5_UNorm: case BC5_SNorm: return caps.rgtc;
            case BC6H_UFloat: case BC6H_SFloat: case BC7_UNorm: case BC7_SRGB: return caps.bptc;
            case ETC2_RGB8_UNorm: case ETC2_RGB8A1_UNorm: case ETC2_RGBA8_UNorm: return caps.etc2;
            case Depth32_SFloat: case Depth32_SFloat_Stencil8_UInt: return caps.depth32F;
            case Depth24_UNorm_Stencil8_UInt: case Depth16_UNorm_Stencil8_UInt: return caps.packedDepthStencil;
            case RGBA16_SFloat: case RGB16_SFloat: case RG16_SFloat: case R16_SFloat: return caps.halfFloatTextures;
            case RGBA32_SFloat: case RGB32_SFloat: case RG32_SFloat: case R32_SFloat: return caps.floatTextures;
            case RGBA32_SInt: case RGB32_SInt: case RG32_SInt: case R32_SInt: case R32_UInt: return caps.integerTextures;
            case RGB565_UNorm_Pack16: return caps.atLeast(410) || caps.gl.GL_ARB_ES2_compatibility;
            default: return true;
        }
    }

    /**
     * Tests whether {@code glGenerateMipmap} can generate the levels of textures of format
     * {@code f}: it must be an uncompressed color format that is both color-renderable and
     * filterable. Integer formats are not filterable, and core OpenGL does not require
     * three-component sRGB or floating point formats to be color-renderable. {@code R8_SRGB} is
     * stored as {@code R8} (OpenGL has no single channel sRGB format), so its levels would be
     * filtered without decoding it.
     *
     * @param f format to test
     * @param caps capabilities of the context
     * @return true if the levels can be generated by OpenGL
     */
    public static boolean isMipmapGenerationSupported(Format f, GlCaps caps) {
        if (!caps.framebufferObject || f.isCompressed() || !f.getAspects().isColor() || !isTexFormatSupported(f, caps)) {
            return false;
        }
        switch (f.getSpace()) {
            case SInt: case UInt: return false;
            default: break;
        }
        switch (f) {
            case RGB8_SRGB: case BGR8_SRGB: case R8_SRGB: case RGB32_SFloat: case RGB16_SFloat: return false;
            default: return true;
        }
    }

    /**
     * Vertex attribute layout of a format: component count, component type, and whether it is
     * normalized or read as integers.
     */
    public static final class AttribFormat {

        /** Component count, and OpenGL component type. */
        public final int size, type;
        /** Whether integer components are normalized, and whether they are read as integers. */
        public final boolean normalized, integer;

        AttribFormat(int size, int type, boolean normalized, boolean integer) {
            this.size = size;
            this.type = type;
            this.normalized = normalized;
            this.integer = integer;
        }

    }

    /**
     * Converts a format to a vertex attribute layout.
     *
     * @param f vertex attribute format
     * @return OpenGL attribute layout of {@code f}
     * @throws UnsupportedOperationException if the format cannot be a vertex attribute
     */
    public static AttribFormat attribFormat(Format f) {
        if (f.isCompressed() || !f.getAspects().isColor() || f.getComponents() == 0
                || f.getBytes() % f.getComponents() != 0) {
            throw new UnsupportedOperationException("Format " + f + " cannot be a vertex attribute in OpenGL.");
        }
        int compBytes = f.getBytes() / f.getComponents();
        switch (f.getSpace()) {
            case SFloat:
            case UFloat:
                if (compBytes == 4) return new AttribFormat(f.getComponents(), GL_FLOAT, false, false);
                if (compBytes == 2) return new AttribFormat(f.getComponents(), GL_HALF_FLOAT, false, false);
                if (compBytes == 8) return new AttribFormat(f.getComponents(), GL_DOUBLE, false, false);
                break;
            case SInt: return new AttribFormat(f.getComponents(), signedType(compBytes), false, true);
            case UInt: return new AttribFormat(f.getComponents(), unsignedType(compBytes), false, true);
            case SNorm: return new AttribFormat(f.getComponents(), signedType(compBytes), true, false);
            case UNorm:
            case SRGB: return new AttribFormat(f.getComponents(), unsignedType(compBytes), true, false);
            default: break;
        }
        throw new UnsupportedOperationException("Format " + f + " cannot be a vertex attribute in OpenGL.");
    }

    private static int signedType(int bytes) {
        switch (bytes) {
            case 1: return GL_BYTE;
            case 2: return GL_SHORT;
            case 4: return GL_INT;
            default: throw new UnsupportedOperationException(bytes + " byte integer attributes.");
        }
    }

    private static int unsignedType(int bytes) {
        switch (bytes) {
            case 1: return GL_UNSIGNED_BYTE;
            case 2: return GL_UNSIGNED_SHORT;
            case 4: return GL_UNSIGNED_INT;
            default: throw new UnsupportedOperationException(bytes + " byte integer attributes.");
        }
    }

    /**
     * Converts a comparison operation.
     *
     * @param op comparison operation
     * @return OpenGL comparison function
     */
    public static int compareOp(CompareOp op) {
        switch (op) {
            case Never: return GL_NEVER;
            case Less: return GL_LESS;
            case Equal: return GL_EQUAL;
            case LessOrEqual: return GL_LEQUAL;
            case Greater: return GL_GREATER;
            case NotEqual: return GL_NOTEQUAL;
            case GreaterOrEqual: return GL_GEQUAL;
            default: return GL_ALWAYS;
        }
    }

    /**
     * Converts a stencil operation.
     *
     * @param op stencil operation
     * @return OpenGL stencil operation
     */
    public static int stencilOp(StencilOp op) {
        switch (op) {
            case Zero: return GL_ZERO;
            case Replace: return GL_REPLACE;
            case IncrementClamped: return GL_INCR;
            case DecrementClamped: return GL_DECR;
            case Invert: return GL_INVERT;
            case IncrementWrapped: return GL_INCR_WRAP;
            case DecrementWrapped: return GL_DECR_WRAP;
            default: return GL_KEEP;
        }
    }

    /**
     * Converts a blend factor.
     *
     * @param f blend factor
     * @return OpenGL blend factor
     */
    public static int blendFactor(BlendFactor f) {
        switch (f) {
            case Zero: return GL_ZERO;
            case One: return GL_ONE;
            case SrcColor: return GL_SRC_COLOR;
            case OneMinusSrcColor: return GL_ONE_MINUS_SRC_COLOR;
            case DstColor: return GL_DST_COLOR;
            case OneMinusDstColor: return GL_ONE_MINUS_DST_COLOR;
            case SrcAlpha: return GL_SRC_ALPHA;
            case OneMinusSrcAlpha: return GL_ONE_MINUS_SRC_ALPHA;
            case DstAlpha: return GL_DST_ALPHA;
            case OneMinusDstAlpha: return GL_ONE_MINUS_DST_ALPHA;
            case ConstantColor: return GL_CONSTANT_COLOR;
            case OneMinusConstantColor: return GL_ONE_MINUS_CONSTANT_COLOR;
            case ConstantAlpha: return GL_CONSTANT_ALPHA;
            case OneMinusConstantAlpha: return GL_ONE_MINUS_CONSTANT_ALPHA;
            case SrcAlphaSaturate: return GL_SRC_ALPHA_SATURATE;
            case Src1Color: return GL_SRC1_COLOR;
            case OneMinusSrc1Color: return GL_ONE_MINUS_SRC1_COLOR;
            case Src1Alpha: return GL_SRC1_ALPHA;
            case OneMinusSrc1Alpha: return GL_ONE_MINUS_SRC1_ALPHA;
            default: throw new UnsupportedOperationException("Blend factor " + f);
        }
    }

    /**
     * Converts a blend operation.
     *
     * @param op blend operation
     * @return OpenGL blend equation
     */
    public static int blendOp(BlendOp op) {
        switch (op) {
            case Subtract: return GL_FUNC_SUBTRACT;
            case ReverseSubtract: return GL_FUNC_REVERSE_SUBTRACT;
            case Min: return GL_MIN;
            case Max: return GL_MAX;
            default: return GL_FUNC_ADD;
        }
    }

    /**
     * Converts a logic operation.
     *
     * @param op logic operation
     * @return OpenGL logic operation
     */
    public static int logicOp(LogicOp op) {
        switch (op) {
            case Clear: return GL_CLEAR;
            case And: return GL_AND;
            case AndReverse: return GL_AND_REVERSE;
            case AndInverted: return GL_AND_INVERTED;
            case None: return GL_NOOP;
            case Xor: return GL_XOR;
            case Or: return GL_OR;
            case Nor: return GL_NOR;
            case Equivalent: return GL_EQUIV;
            case Invert: return GL_INVERT;
            case OrReverse: return GL_OR_REVERSE;
            case CopyInverted: return GL_COPY_INVERTED;
            case OrInverted: return GL_OR_INVERTED;
            case Nand: return GL_NAND;
            case Set: return GL_SET;
            default: return GL_COPY;
        }
    }

    /**
     * Converts a cull mode.
     *
     * @param mode cull mode
     * @return the face to cull, or 0 if culling is disabled
     */
    public static int cullFace(CullMode mode) {
        switch (mode) {
            case Back: return GL_BACK;
            case Front: return GL_FRONT;
            case FrontAndBack: return GL_FRONT_AND_BACK;
            default: return 0;
        }
    }

    /**
     * Converts a polygon mode.
     *
     * @param mode polygon mode
     * @return OpenGL polygon mode
     */
    public static int polygonMode(PolygonMode mode) {
        switch (mode) {
            case Line: return GL_LINE;
            case Point: return GL_POINT;
            default: return GL_FILL;
        }
    }

    /**
     * Converts an address mode.
     *
     * @param mode address mode
     * @return OpenGL wrap mode
     */
    public static int wrap(AddressMode mode) {
        switch (mode) {
            case Repeat: return GL_REPEAT;
            case MirroredRepeat: return GL_MIRRORED_REPEAT;
            case ClampToBorder: return GL_CLAMP_TO_BORDER;
            default: return GL_CLAMP_TO_EDGE;
        }
    }

    /**
     * Converts filters to an OpenGL minification filter.
     *
     * @param filter texel filter
     * @param mipmap mipmap filter
     * @param mipmapped whether the texture has mipmaps
     * @return OpenGL minification filter
     */
    public static int minFilter(FilterMode filter, MipmapMode mipmap, boolean mipmapped) {
        boolean linear = filter == FilterMode.Linear;
        if (!mipmapped) {
            return linear ? GL_LINEAR : GL_NEAREST;
        }
        if (mipmap == MipmapMode.Linear) {
            return linear ? GL_LINEAR_MIPMAP_LINEAR : GL_NEAREST_MIPMAP_LINEAR;
        }
        return linear ? GL_LINEAR_MIPMAP_NEAREST : GL_NEAREST_MIPMAP_NEAREST;
    }

    /**
     * Converts a filter to an OpenGL magnification filter.
     *
     * @param filter texel filter
     * @return OpenGL magnification filter
     */
    public static int magFilter(FilterMode filter) {
        return filter == FilterMode.Linear ? GL_LINEAR : GL_NEAREST;
    }

    /**
     * Converts a border color.
     *
     * @param color border color
     * @return color as four floats
     */
    public static float[] borderColor(BorderColor color) {
        switch (color) {
            case FloatOpaqueBlack:
            case IntOpaqueBlack: return new float[] {0f, 0f, 0f, 1f};
            case FloatOpaqueWhite:
            case IntOpaqueWhite: return new float[] {1f, 1f, 1f, 1f};
            default: return new float[] {0f, 0f, 0f, 0f};
        }
    }

    /**
     * Converts a swizzle component.
     *
     * @param c swizzle component
     * @param identity OpenGL channel used for the identity component
     * @return OpenGL swizzle value
     */
    public static int swizzle(ColorSwizzle.Component c, int identity) {
        switch (c) {
            case R: return GL_RED;
            case G: return GL_GREEN;
            case B: return GL_BLUE;
            case A: return GL_ALPHA;
            case Zero: return GL_ZERO;
            case One: return GL_ONE;
            default: return identity;
        }
    }

    /**
     * Converts a topology.
     *
     * @param t primitive topology
     * @return OpenGL primitive mode
     */
    public static int topology(Topology t) {
        switch (t) {
            case LineList: return GL_LINES;
            case LineStrip: return GL_LINE_STRIP;
            case LineLoop: return GL_LINE_LOOP;
            case PatchList: return GL_PATCHES;
            case PointList: return GL_POINTS;
            case LineListAdjacency: return GL_LINES_ADJACENCY;
            case LineStripAdjacency: return GL_LINE_STRIP_ADJACENCY;
            case TriangleFan: return GL_TRIANGLE_FAN;
            case TriangleListAdjacency: return GL_TRIANGLES_ADJACENCY;
            case TriangleStrip: return GL_TRIANGLE_STRIP;
            case TriangleStripAdjacency: return GL_TRIANGLE_STRIP_ADJACENCY;
            default: return GL_TRIANGLES;
        }
    }

    /**
     * Converts an index type.
     *
     * @param type index type
     * @return OpenGL index type
     */
    public static int indexType(IndexType type) {
        switch (type) {
            case UInt8: return GL_UNSIGNED_BYTE;
            case UInt16: return GL_UNSIGNED_SHORT;
            default: return GL_UNSIGNED_INT;
        }
    }

    /**
     * Returns the texture target for a view.
     *
     * @param type view type
     * @param samples samples per texel of the viewed image
     * @return texture target of a view of {@code type}
     */
    public static int viewTarget(ImageView.Type type, int samples) {
        switch (type) {
            case OneDimensional: return GL_TEXTURE_1D;
            case OneDimensionalArray: return GL_TEXTURE_1D_ARRAY;
            case TwoDimensional: return samples > 1 ? GL_TEXTURE_2D_MULTISAMPLE : GL_TEXTURE_2D;
            case TwoDimensionalArray: return samples > 1 ? GL_TEXTURE_2D_MULTISAMPLE_ARRAY : GL_TEXTURE_2D_ARRAY;
            case ThreeDimensional: return GL_TEXTURE_3D;
            case Cube: return GL_TEXTURE_CUBE_MAP;
            case CubeArray: return GL_TEXTURE_CUBE_MAP_ARRAY;
            default: throw new UnsupportedOperationException("View type " + type);
        }
    }

    /**
     * Sets sampler parameters on a sampler object or a texture, through {@code target}.
     */
    public interface ParamTarget {

        /**
         * Sets an integer parameter.
         *
         * @param pname parameter name
         * @param value value
         */
        void parameter(int pname, int value);

        /**
         * Sets a float parameter.
         *
         * @param pname parameter name
         * @param value value
         */
        void parameter(int pname, float value);

        /**
         * Sets a float vector parameter.
         *
         * @param pname parameter name
         * @param value values
         */
        void parameter(int pname, float[] value);

    }

    /**
     * Applies the state of {@code s} through {@code target}.
     *
     * @param s sampler state
     * @param target where to apply it
     * @param caps context capabilities
     * @param mipmapped whether the sampled texture has more than one mip level, which only matters
     *                  for textures without sampler objects
     */
    public static void applySampler(Sampler s, ParamTarget target, GlCaps caps, boolean mipmapped) {
        target.parameter(GL_TEXTURE_MIN_FILTER, minFilter(s.getMinFilter(), s.getMipmapMode(), mipmapped));
        target.parameter(GL_TEXTURE_MAG_FILTER, magFilter(s.getMagFilter()));
        AddressMode[] edges = s.getEdgeModes();
        target.parameter(GL_TEXTURE_WRAP_S, wrap(edges[Sampler.U_AXIS]));
        target.parameter(GL_TEXTURE_WRAP_T, wrap(edges[Sampler.V_AXIS]));
        target.parameter(GL_TEXTURE_WRAP_R, wrap(edges[Sampler.W_AXIS]));
        target.parameter(GL_TEXTURE_BORDER_COLOR, borderColor(s.getBorderColor()));
        target.parameter(GL_TEXTURE_LOD_BIAS, s.getLodBias());
        target.parameter(GL_TEXTURE_MIN_LOD, Float.isNaN(s.getMinLod()) ? -1000f : s.getMinLod());
        target.parameter(GL_TEXTURE_MAX_LOD, Float.isNaN(s.getMaxLod()) ? 1000f : s.getMaxLod());
        if (s.getCompare() == CompareOp.Always) {
            target.parameter(GL_TEXTURE_COMPARE_MODE, GL_NONE);
        } else {
            target.parameter(GL_TEXTURE_COMPARE_MODE, GL_COMPARE_REF_TO_TEXTURE);
            target.parameter(GL_TEXTURE_COMPARE_FUNC, compareOp(s.getCompare()));
        }
        if (caps.anisotropicFiltering) {
            float a = Float.isNaN(s.getAnisotropy()) ? 1f : Math.min(Math.max(1f, s.getAnisotropy()), caps.maxAnisotropy);
            target.parameter(org.lwjgl.opengl.EXTTextureFilterAnisotropic.GL_TEXTURE_MAX_ANISOTROPY_EXT, a);
        }
    }

    /**
     * Tests whether an attachment blends.
     *
     * @param blend blend state of a color attachment
     * @return true if it blends
     */
    public static boolean blends(ColorBlendAttachment blend) {
        return blend != null && blend.isEnabled();
    }

}
