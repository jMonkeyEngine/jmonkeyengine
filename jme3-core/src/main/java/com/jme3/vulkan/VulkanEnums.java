package com.jme3.vulkan;

import com.jme3.vulkan.formats.EnumInterpreter;
import com.jme3.vulkan.formats.Format;
import com.jme3.vulkan.images.ColorSwizzle;
import com.jme3.vulkan.images.newimage.EngineImage;
import com.jme3.vulkan.images.newimage.ImageView;
import com.jme3.vulkan.mesh.IndexType;
import com.jme3.vulkan.pipeline.Topology;
import com.jme3.vulkan.shaderc.ShaderType;

import static org.lwjgl.vulkan.VK14.*;

public class VulkanEnums implements EnumInterpreter {

    public static VulkanEnums instance = new VulkanEnums();

    @Override
    public int getShaderTypeEnum(ShaderType type) {
        switch (type) {
            case Vertex: return VK_SHADER_STAGE_VERTEX_BIT;
            case Geometry: return VK_SHADER_STAGE_GEOMETRY_BIT;
            case TessellationEval: return VK_SHADER_STAGE_TESSELLATION_EVALUATION_BIT;
            case TessellationControl: return VK_SHADER_STAGE_TESSELLATION_CONTROL_BIT;
            case Fragment: return VK_SHADER_STAGE_FRAGMENT_BIT;
            case Compute: return VK_SHADER_STAGE_COMPUTE_BIT;
            default: throw new UnsupportedOperationException(type.name());
        }
    }

    @Override
    public int getFormatEnum(Format fmt) {
        switch (fmt) {
            case RGBA32_SFloat: return VK_FORMAT_R32G32B32A32_SFLOAT;
            case RGBA16_SFloat: return VK_FORMAT_R16G16B16A16_SFLOAT;
            case RGB32_SFloat: return VK_FORMAT_R32G32B32_SFLOAT;
            case RG32_SFloat: return VK_FORMAT_R32G32_SFLOAT;
            case R32_SFloat: return VK_FORMAT_R32_SFLOAT;
            case RG16_SFloat: return VK_FORMAT_R16G16_SFLOAT;
            case R16_SFloat: return VK_FORMAT_R16_SFLOAT;
            case RGBA32_SInt: return VK_FORMAT_R32G32B32A32_SINT;
            case RGB32_SInt: return VK_FORMAT_R32G32B32_SINT;
            case RG32_SInt: return VK_FORMAT_R32G32_SINT;
            case R32_SInt: return VK_FORMAT_R32_SINT;
            case R32_UInt: return VK_FORMAT_R32_UINT;
            case RGBA8_SRGB: return VK_FORMAT_R8G8B8A8_SRGB;
            case RGBA8_UNorm: return VK_FORMAT_R8G8B8A8_UNORM;
            case RG8_UNorm: return VK_FORMAT_R8G8_UNORM;
            case R8_SRGB: return VK_FORMAT_R8_SRGB;
            case R8_UNorm: return VK_FORMAT_R8_UNORM;
            case R8_SNorm: return VK_FORMAT_R8_SNORM;
            case R16_UNorm: return VK_FORMAT_R16_UNORM;
            case R16_SNorm: return VK_FORMAT_R16_SNORM;
            case BGR8_SRGB: return VK_FORMAT_B8G8R8_SRGB;
            case ABGR8_SRGB_Pack32: return VK_FORMAT_A8B8G8R8_SRGB_PACK32;
            case BGRA8_SRGB: return VK_FORMAT_B8G8R8A8_SRGB;
            case BGRA8_UNorm: return VK_FORMAT_B8G8R8A8_UNORM;
            case Depth32_SFloat: return VK_FORMAT_D32_SFLOAT;
            case Depth32_SFloat_Stencil8_UInt: return VK_FORMAT_D32_SFLOAT_S8_UINT;
            case Depth24_UNorm_Stencil8_UInt: return VK_FORMAT_D24_UNORM_S8_UINT;
            case Depth16_UNorm: return VK_FORMAT_D16_UNORM;
            case Depth16_UNorm_Stencil8_UInt: return VK_FORMAT_D16_UNORM_S8_UINT;
            default: throw new UnsupportedOperationException(fmt.name());
        }
    }

    @Override
    public int getTopologyEnum(Topology topology) {
        switch (topology) {
            case LineList: return VK_PRIMITIVE_TOPOLOGY_LINE_LIST;
            case LineStrip: return VK_PRIMITIVE_TOPOLOGY_LINE_STRIP;
            case TriangleList: return VK_PRIMITIVE_TOPOLOGY_TRIANGLE_LIST;
            case PatchList: return VK_PRIMITIVE_TOPOLOGY_PATCH_LIST;
            case PointList: return VK_PRIMITIVE_TOPOLOGY_POINT_LIST;
            case LineListAdjacency: return VK_PRIMITIVE_TOPOLOGY_LINE_LIST_WITH_ADJACENCY;
            case LineStripAdjacency: return VK_PRIMITIVE_TOPOLOGY_LINE_STRIP_WITH_ADJACENCY;
            case TriangleFan: return VK_PRIMITIVE_TOPOLOGY_TRIANGLE_FAN;
            case TriangleListAdjacency: return VK_PRIMITIVE_TOPOLOGY_TRIANGLE_LIST_WITH_ADJACENCY;
            case TriangleStrip: return VK_PRIMITIVE_TOPOLOGY_TRIANGLE_STRIP;
            case TriangleStripAdjacency: return VK_PRIMITIVE_TOPOLOGY_TRIANGLE_STRIP_WITH_ADJACENCY;
            default: throw new UnsupportedOperationException(topology.name());
        }
    }

    @Override
    public int getStencilOpEnum(StencilOp op) {
        switch (op) {
            case Keep: return VK_STENCIL_OP_KEEP;
            case Zero: return VK_STENCIL_OP_ZERO;
            case Replace: return VK_STENCIL_OP_REPLACE;
            case IncrementClamped: return VK_STENCIL_OP_INCREMENT_AND_CLAMP;
            case DecrementClamped: return VK_STENCIL_OP_DECREMENT_AND_CLAMP;
            case Invert: return VK_STENCIL_OP_INVERT;
            case IncrementWrapped: return VK_STENCIL_OP_INCREMENT_AND_WRAP;
            case DecrementWrapped: return VK_STENCIL_OP_DECREMENT_AND_WRAP;
            default: throw new UnsupportedOperationException(op.name());
        }
    }

    @Override
    public int getIndexTypeEnum(IndexType type) {
        switch (type) {
            case UInt8: return VK_INDEX_TYPE_UINT8;
            case UInt16: return VK_INDEX_TYPE_UINT16;
            case UInt32: return VK_INDEX_TYPE_UINT32;
            default: throw new UnsupportedOperationException(type.name());
        }
    }

    @Override
    public int getImageLoadEnum(EngineImage.Load load) {
        switch (load) {
            case Clear: return VK_ATTACHMENT_LOAD_OP_CLEAR;
            case Load: return VK_ATTACHMENT_LOAD_OP_LOAD;
            case DontCare: return VK_ATTACHMENT_LOAD_OP_DONT_CARE;
            default: throw new UnsupportedOperationException(load.name());
        }
    }

    @Override
    public int getImageStoreEnum(EngineImage.Store store) {
        switch (store) {
            case Store: return VK_ATTACHMENT_STORE_OP_STORE;
            case DontCare: return VK_ATTACHMENT_STORE_OP_DONT_CARE;
            default: throw new UnsupportedOperationException(store.name());
        }
    }

    @Override
    public int getColorSwizzleEnum(ColorSwizzle.Component component) {
        switch (component) {
            case R: return VK_COMPONENT_SWIZZLE_R;
            case G: return VK_COMPONENT_SWIZZLE_G;
            case B: return VK_COMPONENT_SWIZZLE_B;
            case A: return VK_COMPONENT_SWIZZLE_A;
            case Zero: return VK_COMPONENT_SWIZZLE_ZERO;
            case One: return VK_COMPONENT_SWIZZLE_ONE;
            case Identity: return VK_COMPONENT_SWIZZLE_IDENTITY;
            default: throw new UnsupportedOperationException(component.name());
        }
    }

    @Override
    public int getImageViewTypeEnum(ImageView.Type type) {
        switch (type) {
            case OneDimensional: return VK_IMAGE_VIEW_TYPE_1D;
            case OneDimensionalArray: return VK_IMAGE_VIEW_TYPE_1D_ARRAY;
            case TwoDimensional: return VK_IMAGE_VIEW_TYPE_2D;
            case TwoDimensionalArray: return VK_IMAGE_VIEW_TYPE_2D_ARRAY;
            case ThreeDimensional: return VK_IMAGE_VIEW_TYPE_3D;
            case Cube: return VK_IMAGE_VIEW_TYPE_CUBE;
            case CubeArray: return VK_IMAGE_VIEW_TYPE_CUBE_ARRAY;
            default: throw new UnsupportedOperationException(type.name());
        }
    }
}
