package com.jme3.opengl;

import com.jme3.formats.EnumInterpreter;
import com.jme3.formats.Format;
import com.jme3.mesh.IndexType;
import com.jme3.pipeline.Topology;

import static org.lwjgl.opengl.GL45.*;

/**
 * Converts engine enums, such as formats, to their OpenGL values.
 */
public class OpenGLEnums implements EnumInterpreter {
    
    /** Shared instance. */
    public static final OpenGLEnums instance = new OpenGLEnums();
    
    private OpenGLEnums() {}
    
    /**
     * Gets the OpenGL sized internal format of {@code fmt}, as used to allocate textures.
     *
     * @param fmt format
     * @return internal format
     * @throws UnsupportedOperationException if OpenGL has no equivalent of {@code fmt}
     */
    @Override
    public int getFormatEnum(Format fmt) {
        switch (fmt) {
            case RGBA32_SFloat: return GL_RGBA32F;
            case RGBA16_SFloat: return GL_RGBA16F;
            case RGB32_SFloat: return GL_RGB32F;
            case RG32_SFloat: return GL_RG32F;
            case R32_SFloat: return GL_R32F;
            case RGBA32_SInt: return GL_RGBA32I;
            case RGB32_SInt: return GL_RGB32I;
            case RG32_SInt: return GL_RG32I;
            case R32_SInt: return GL_R32I;
            case R32_UInt: return GL_R32UI;
            case RGBA8_SRGB: return GL_SRGB8_ALPHA8;
            case RGBA8_UNorm: return GL_RGBA8;
            // core OpenGL has no single-channel sRGB format
            case R8_SRGB: return GL_R8;
            case BGR8_SRGB: return GL_SRGB8;
            case ABGR8_SRGB_Pack32: return GL_SRGB8_ALPHA8;
            case BGRA8_SRGB: return GL_SRGB8_ALPHA8;
            case Depth32_SFloat: return GL_DEPTH_COMPONENT32F;
            case Depth32_SFloat_Stencil8_UInt: return GL_DEPTH32F_STENCIL8;
            case Depth24_UNorm_Stencil8_UInt: return GL_DEPTH24_STENCIL8;
            case Depth16_UNorm: return GL_DEPTH_COMPONENT16;
            default: throw new UnsupportedOperationException(fmt.name());
        }
    }

    /**
     * Gets the OpenGL pixel format that data of {@code fmt} is uploaded and read back in, such
     * as {@code GL_RGBA} or {@code GL_DEPTH_COMPONENT}.
     *
     * @param fmt format
     * @return pixel format
     * @throws UnsupportedOperationException if OpenGL has no equivalent of {@code fmt}
     */
    public int getPixelFormat(Format fmt) {
        switch (fmt) {
            case RGBA32_SFloat:
            case RGBA16_SFloat:
            case RGBA8_SRGB:
            case RGBA8_UNorm:
            // packed A8B8G8R8 is laid out as R, G, B, A bytes in little-endian memory
            case ABGR8_SRGB_Pack32: return GL_RGBA;
            case RGB32_SFloat: return GL_RGB;
            case RG32_SFloat: return GL_RG;
            case R32_SFloat:
            case R8_SRGB: return GL_RED;
            case RGBA32_SInt: return GL_RGBA_INTEGER;
            case RGB32_SInt: return GL_RGB_INTEGER;
            case RG32_SInt: return GL_RG_INTEGER;
            case R32_SInt:
            case R32_UInt: return GL_RED_INTEGER;
            case BGR8_SRGB: return GL_BGR;
            case BGRA8_SRGB: return GL_BGRA;
            case Depth32_SFloat:
            case Depth16_UNorm: return GL_DEPTH_COMPONENT;
            case Depth32_SFloat_Stencil8_UInt:
            case Depth24_UNorm_Stencil8_UInt: return GL_DEPTH_STENCIL;
            default: throw new UnsupportedOperationException(fmt.name());
        }
    }

    /**
     * Gets the OpenGL data type that data of {@code fmt} is uploaded and read back as, such as
     * {@code GL_UNSIGNED_BYTE}.
     *
     * @param fmt format
     * @return pixel data type
     * @throws UnsupportedOperationException if OpenGL has no equivalent of {@code fmt}
     */
    public int getPixelType(Format fmt) {
        switch (fmt) {
            case RGBA32_SFloat:
            case RGB32_SFloat:
            case RG32_SFloat:
            case R32_SFloat:
            case Depth32_SFloat: return GL_FLOAT;
            case RGBA16_SFloat: return GL_HALF_FLOAT;
            case RGBA32_SInt:
            case RGB32_SInt:
            case RG32_SInt:
            case R32_SInt: return GL_INT;
            case R32_UInt: return GL_UNSIGNED_INT;
            case RGBA8_SRGB:
            case RGBA8_UNorm:
            case R8_SRGB:
            case BGR8_SRGB:
            case ABGR8_SRGB_Pack32:
            case BGRA8_SRGB: return GL_UNSIGNED_BYTE;
            case Depth16_UNorm: return GL_UNSIGNED_SHORT;
            case Depth24_UNorm_Stencil8_UInt: return GL_UNSIGNED_INT_24_8;
            case Depth32_SFloat_Stencil8_UInt: return GL_FLOAT_32_UNSIGNED_INT_24_8_REV;
            default: throw new UnsupportedOperationException(fmt.name());
        }
    }

    @Override
    public int getTopologyEnum(Topology topology) {
        switch (topology) {
            case LineList: return GL_LINES;
            case LineStrip: return GL_LINE_STRIP;
            case LineLoop: return GL_LINE_LOOP;
            case TriangleList: return GL_TRIANGLES;
            case PatchList: return GL_PATCHES;
            case PointList: return GL_POINTS;
            case LineListAdjacency: return GL_LINES_ADJACENCY;
            case LineStripAdjacency: return GL_LINE_STRIP_ADJACENCY;
            case TriangleFan: return GL_TRIANGLE_FAN;
            case TriangleListAdjacency: return GL_TRIANGLES_ADJACENCY;
            case TriangleStrip: return GL_TRIANGLE_STRIP;
            case TriangleStripAdjacency: return GL_TRIANGLE_STRIP_ADJACENCY;
            default: throw new UnsupportedOperationException(topology.name());
        }
    }

    @Override
    public int getIndexTypeEnum(IndexType type) {
        switch (type) {
            case UInt8: return GL_UNSIGNED_BYTE;
            case UInt16: return GL_UNSIGNED_SHORT;
            case UInt32: return GL_UNSIGNED_INT;
            default: throw new UnsupportedOperationException(type.name());
        }
    }

}
