package com.jme3.vulkan;

import com.jme3.buffer.GpuBuffer;
import com.jme3.commands.CommandBuffer;
import com.jme3.commands.CommandPool;
import com.jme3.descriptors.DescriptorPool;
import com.jme3.descriptors.DescriptorType;
import com.jme3.formats.EnumInterpreter;
import com.jme3.formats.Format;
import com.jme3.image.*;
import com.jme3.memory.MemoryProp;
import com.jme3.mesh.IndexType;
import com.jme3.mesh.InputRate;
import com.jme3.pipeline.*;
import com.jme3.shader.ShaderStage;
import com.jme3.shader.shaderc.ShaderType;
import com.jme3.util.Flag;
import org.lwjgl.vulkan.KHRSharedPresentableImage;
import org.lwjgl.vulkan.KHRSwapchain;

import static org.lwjgl.vulkan.EXTMeshShader.VK_SHADER_STAGE_MESH_BIT_EXT;
import static org.lwjgl.vulkan.EXTMeshShader.VK_SHADER_STAGE_TASK_BIT_EXT;
import static org.lwjgl.vulkan.VK14.*;

/**
 * Converts engine enums and flags, such as formats, image roles and pipeline stages, to their
 * Vulkan values.
 */
public class VulkanEnums implements EnumInterpreter {

    /** Shared instance. */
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
    public int getImageLoadEnum(GpuImage.Load load) {
        switch (load) {
            case Clear: return VK_ATTACHMENT_LOAD_OP_CLEAR;
            case Load: return VK_ATTACHMENT_LOAD_OP_LOAD;
            case DontCare: return VK_ATTACHMENT_LOAD_OP_DONT_CARE;
            default: throw new UnsupportedOperationException(load.name());
        }
    }

    @Override
    public int getImageStoreEnum(GpuImage.Store store) {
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

    @Override
    public int getDescriptorTypeEnum(DescriptorType type) {
        switch (type) {
            case UniformBuffer: return VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER;
            case UniformBufferDynamic: return VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER_DYNAMIC;
            case StorageBuffer: return VK_DESCRIPTOR_TYPE_STORAGE_BUFFER;
            case StorageBufferDynamic: return VK_DESCRIPTOR_TYPE_STORAGE_BUFFER_DYNAMIC;
            case CombinedImageSampler: return VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER;
            case Sampler: return VK_DESCRIPTOR_TYPE_SAMPLER;
            case SampledImage: return VK_DESCRIPTOR_TYPE_SAMPLED_IMAGE;
            case InputAttachment: return VK_DESCRIPTOR_TYPE_INPUT_ATTACHMENT;
            case StorageImage: return VK_DESCRIPTOR_TYPE_STORAGE_IMAGE;
            case StorageTexelBuffer: return VK_DESCRIPTOR_TYPE_STORAGE_TEXEL_BUFFER;
            case UniformTexelBuffer: return VK_DESCRIPTOR_TYPE_UNIFORM_TEXEL_BUFFER;
            default: throw new UnsupportedOperationException(type.name());
        }
    }

    @Override
    public int getInputRateEnum(InputRate rate) {
        switch (rate) {
            case Vertex: return VK_VERTEX_INPUT_RATE_VERTEX;
            case Instance: return VK_VERTEX_INPUT_RATE_INSTANCE;
            default: throw new UnsupportedOperationException(rate.name());
        }
    }

    @Override
    public int getBorderColorEnum(BorderColor color) {
        switch (color) {
            case FloatOpaqueBlack: return VK_BORDER_COLOR_FLOAT_OPAQUE_BLACK;
            case FloatOpaqueWhite: return VK_BORDER_COLOR_FLOAT_OPAQUE_WHITE;
            case FloatTransparentBlack: return VK_BORDER_COLOR_FLOAT_TRANSPARENT_BLACK;
            case IntOpaqueBlack: return VK_BORDER_COLOR_INT_OPAQUE_BLACK;
            case IntOpaqueWhite: return VK_BORDER_COLOR_INT_OPAQUE_WHITE;
            case IntTransparentBlack: return VK_BORDER_COLOR_INT_TRANSPARENT_BLACK;
            default: throw new UnsupportedOperationException(color.name());
        }
    }

    @Override
    public int getAddressModeEnum(AddressMode mode) {
        switch (mode) {
            case ClampToBorder: return VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_BORDER;
            case ClampToEdge: return VK_SAMPLER_ADDRESS_MODE_CLAMP_TO_EDGE;
            case Repeat: return VK_SAMPLER_ADDRESS_MODE_REPEAT;
            case MirroredRepeat: return VK_SAMPLER_ADDRESS_MODE_MIRRORED_REPEAT;
            default: throw new UnsupportedOperationException(mode.name());
        }
    }

    @Override
    public int getFilterModeEnum(FilterMode mode) {
        switch (mode) {
            case Linear: return VK_FILTER_LINEAR;
            case Nearest: return VK_FILTER_NEAREST;
            default: throw new UnsupportedOperationException(mode.name());
        }
    }

    @Override
    public int getMipmapModeEnum(MipmapMode mode) {
        switch (mode) {
            case Linear: return VK_SAMPLER_MIPMAP_MODE_LINEAR;
            case Nearest: return VK_SAMPLER_MIPMAP_MODE_NEAREST;
            default: throw new UnsupportedOperationException(mode.name());
        }
    }

    @Override
    public int getImageTypeEnum(GpuImage.Type type) {
        switch (type) {
            case OneDemensional: return VK_IMAGE_TYPE_1D;
            case TwoDimensional: return VK_IMAGE_TYPE_2D;
            case ThreeDimensional: return VK_IMAGE_TYPE_3D;
            default: throw new UnsupportedOperationException(type.name());
        }
    }

    @Override
    public int getImageLayoutEnum(GpuImage.Layout layout) {
        switch (layout) {
            case Undefined: return VK_IMAGE_LAYOUT_UNDEFINED;
            case General: return VK_IMAGE_LAYOUT_GENERAL;
            case PreInitialized: return VK_IMAGE_LAYOUT_PREINITIALIZED;
            case ReadOnlyOptimal: return VK_IMAGE_LAYOUT_READ_ONLY_OPTIMAL;
            case ColorAttachmentOptimal: return VK_IMAGE_LAYOUT_COLOR_ATTACHMENT_OPTIMAL;
            case DepthStencilAttachmentOptimal: return VK_IMAGE_LAYOUT_DEPTH_STENCIL_ATTACHMENT_OPTIMAL;
            case DepthStencilReadOnlyOptimal: return VK_IMAGE_LAYOUT_DEPTH_STENCIL_READ_ONLY_OPTIMAL;
            case TransferSrcOptimal: return VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL;
            case TransferDstOptimal: return VK_IMAGE_LAYOUT_TRANSFER_DST_OPTIMAL;
            case ShaderReadOnlyOptimal: return VK_IMAGE_LAYOUT_SHADER_READ_ONLY_OPTIMAL;
            case PresentSrc: return KHRSwapchain.VK_IMAGE_LAYOUT_PRESENT_SRC_KHR;
            case SharedPresent: return KHRSharedPresentableImage.VK_IMAGE_LAYOUT_SHARED_PRESENT_KHR;
            default: throw new UnsupportedOperationException(layout.name());
        }
    }

    @Override
    public int getImageTilingEnum(GpuImage.Tiling tiling) {
        switch (tiling) {
            case Optimal: return VK_IMAGE_TILING_OPTIMAL;
            case Linear: return VK_IMAGE_TILING_LINEAR;
            default: throw new UnsupportedOperationException(tiling.name());
        }
    }

    @Override
    public int getBlendFactorEnum(BlendFactor factor) {
        switch (factor) {
            case Zero: return VK_BLEND_FACTOR_ZERO;
            case One: return VK_BLEND_FACTOR_ONE;
            case ConstantColor: return VK_BLEND_FACTOR_CONSTANT_COLOR;
            case ConstantAlpha: return VK_BLEND_FACTOR_CONSTANT_ALPHA;
            case DstColor: return VK_BLEND_FACTOR_DST_COLOR;
            case DstAlpha: return VK_BLEND_FACTOR_DST_ALPHA;
            case OneMinusConstantColor: return VK_BLEND_FACTOR_ONE_MINUS_CONSTANT_COLOR;
            case OneMinusConstantAlpha: return VK_BLEND_FACTOR_ONE_MINUS_CONSTANT_ALPHA;
            case OneMinusDstColor: return VK_BLEND_FACTOR_ONE_MINUS_DST_COLOR;
            case OneMinusDstAlpha: return VK_BLEND_FACTOR_ONE_MINUS_DST_ALPHA;
            case OneMinusSrcColor: return VK_BLEND_FACTOR_ONE_MINUS_SRC_COLOR;
            case OneMinusSrcAlpha: return VK_BLEND_FACTOR_ONE_MINUS_SRC_ALPHA;
            case OneMinusSrc1Color: return VK_BLEND_FACTOR_ONE_MINUS_SRC1_COLOR;
            case OneMinusSrc1Alpha: return VK_BLEND_FACTOR_ONE_MINUS_SRC1_ALPHA;
            case SrcColor: return VK_BLEND_FACTOR_SRC_COLOR;
            case SrcAlpha: return VK_BLEND_FACTOR_SRC_ALPHA;
            case Src1Color: return VK_BLEND_FACTOR_SRC1_COLOR;
            case Src1Alpha: return VK_BLEND_FACTOR_SRC1_ALPHA;
            case SrcAlphaSaturate: return VK_BLEND_FACTOR_SRC_ALPHA_SATURATE;
            default: throw new UnsupportedOperationException(factor.name());
        }
    }

    @Override
    public int getBlendOpEnum(BlendOp op) {
        switch (op) {
            case Add: return VK_BLEND_OP_ADD;
            case Min: return VK_BLEND_OP_MIN;
            case Max: return VK_BLEND_OP_MAX;
            case Subtract: return VK_BLEND_OP_SUBTRACT;
            case ReverseSubtract: return VK_BLEND_OP_REVERSE_SUBTRACT;
            default: throw new UnsupportedOperationException(op.name());
        }
    }

    @Override
    public int getCompareOpEnum(CompareOp op) {
        switch (op) {
            case LessOrEqual: return VK_COMPARE_OP_LESS_OR_EQUAL;
            case Always: return VK_COMPARE_OP_ALWAYS;
            case Equal: return VK_COMPARE_OP_EQUAL;
            case Greater: return VK_COMPARE_OP_GREATER;
            case Less: return VK_COMPARE_OP_LESS;
            case GreaterOrEqual: return VK_COMPARE_OP_GREATER_OR_EQUAL;
            case Never: return VK_COMPARE_OP_NEVER;
            case NotEqual: return VK_COMPARE_OP_NOT_EQUAL;
            default: throw new UnsupportedOperationException(op.name());
        }
    }

    @Override
    public int getFaceWindingEnum(FaceWinding winding) {
        switch (winding) {
            case Clockwise: return VK_FRONT_FACE_CLOCKWISE;
            case CounterClockwise: return VK_FRONT_FACE_COUNTER_CLOCKWISE;
            default: throw new UnsupportedOperationException(winding.name());
        }
    }

    @Override
    public int getLogicOpEnum(LogicOp op) {
        switch (op) {
            case Copy: return VK_LOGIC_OP_COPY;
            case And: return VK_LOGIC_OP_AND;
            case Or: return VK_LOGIC_OP_OR;
            case None: return VK_LOGIC_OP_NO_OP;
            case Clear: return VK_LOGIC_OP_CLEAR;
            case AndInverted: return VK_LOGIC_OP_AND_INVERTED;
            case AndReverse: return VK_LOGIC_OP_AND_REVERSE;
            case CopyInverted: return VK_LOGIC_OP_COPY_INVERTED;
            case Equivalent: return VK_LOGIC_OP_EQUIVALENT;
            case Invert: return VK_LOGIC_OP_INVERT;
            case Nand: return VK_LOGIC_OP_NAND;
            case Nor: return VK_LOGIC_OP_NOR;
            case OrInverted: return VK_LOGIC_OP_OR_INVERTED;
            case OrReverse: return VK_LOGIC_OP_OR_REVERSE;
            case Set: return VK_LOGIC_OP_SET;
            case Xor: return VK_LOGIC_OP_XOR;
            default: throw new UnsupportedOperationException(op.name());
        }
    }

    @Override
    public int getPolygonModeEnum(PolygonMode mode) {
        switch (mode) {
            case Fill: return VK_POLYGON_MODE_FILL;
            case Line: return VK_POLYGON_MODE_LINE;
            case Point: return VK_POLYGON_MODE_POINT;
            default: throw new UnsupportedOperationException(mode.name());
        }
    }

    @Override
    public int getPipelineBindPointEnum(PipelineBindPoint point) {
        switch (point) {
            case Graphics: return VK_PIPELINE_BIND_POINT_GRAPHICS;
            case Compute: return VK_PIPELINE_BIND_POINT_COMPUTE;
            default: throw new UnsupportedOperationException(point.name());
        }
    }

    @Override
    public int getDynamicStateEnum(DynamicState state) {
        switch (state) {
            case ViewPort: return VK_DYNAMIC_STATE_VIEWPORT;
            case Scissor: return VK_DYNAMIC_STATE_SCISSOR;
            case LineWidth: return VK_DYNAMIC_STATE_LINE_WIDTH;
            case DepthBias: return VK_DYNAMIC_STATE_DEPTH_BIAS;
            case BlendConstants: return VK_DYNAMIC_STATE_BLEND_CONSTANTS;
            case DepthBounds: return VK_DYNAMIC_STATE_DEPTH_BOUNDS;
            case DepthBoundsTest: return VK_DYNAMIC_STATE_DEPTH_BOUNDS_TEST_ENABLE;
            case CompareMask: return VK_DYNAMIC_STATE_STENCIL_COMPARE_MASK;
            case WriteMask: return VK_DYNAMIC_STATE_STENCIL_WRITE_MASK;
            case StencilReference: return VK_DYNAMIC_STATE_STENCIL_REFERENCE;
            case CullMode: return VK_DYNAMIC_STATE_CULL_MODE;
            case PrimitiveRestart: return VK_DYNAMIC_STATE_PRIMITIVE_RESTART_ENABLE;
            case DepthTest: return VK_DYNAMIC_STATE_DEPTH_TEST_ENABLE;
            case DepthWrite: return VK_DYNAMIC_STATE_DEPTH_WRITE_ENABLE;
            case RasterizerDiscard: return VK_DYNAMIC_STATE_RASTERIZER_DISCARD_ENABLE;
            case StencilTest: return VK_DYNAMIC_STATE_STENCIL_TEST_ENABLE;
            case DepthCompare: return VK_DYNAMIC_STATE_DEPTH_COMPARE_OP;
            case DepthBiasEnabled: return VK_DYNAMIC_STATE_DEPTH_BIAS_ENABLE;
            case Topology: return VK_DYNAMIC_STATE_PRIMITIVE_TOPOLOGY;
            default: throw new UnsupportedOperationException(state.name());
        }
    }

    @Override
    public int getCommandBufferLevelEnum(CommandBuffer.Level level) {
        switch (level) {
            case Primary: return VK_COMMAND_BUFFER_LEVEL_PRIMARY;
            case Secondary: return VK_COMMAND_BUFFER_LEVEL_SECONDARY;
            default: throw new UnsupportedOperationException(level.name());
        }
    }

    private static final int[] cullMode = {
            VK_CULL_MODE_NONE,
            VK_CULL_MODE_BACK_BIT,
            VK_CULL_MODE_FRONT_BIT,
            VK_CULL_MODE_FRONT_AND_BACK};

    @Override
    public int getCullModeFlag(Flag<CullMode> mode) {
        return EnumInterpreter.convert(mode.bits(), cullMode);
    }

    private static final int[] access = {
            VK_ACCESS_COLOR_ATTACHMENT_WRITE_BIT,
            VK_ACCESS_COLOR_ATTACHMENT_READ_BIT,
            VK_ACCESS_HOST_WRITE_BIT,
            VK_ACCESS_HOST_READ_BIT,
            VK_ACCESS_INDEX_READ_BIT,
            VK_ACCESS_DEPTH_STENCIL_ATTACHMENT_WRITE_BIT,
            VK_ACCESS_DEPTH_STENCIL_ATTACHMENT_READ_BIT,
            VK_ACCESS_INDIRECT_COMMAND_READ_BIT,
            VK_ACCESS_INPUT_ATTACHMENT_READ_BIT,
            VK_ACCESS_MEMORY_WRITE_BIT,
            VK_ACCESS_MEMORY_READ_BIT,
            VK_ACCESS_SHADER_WRITE_BIT,
            VK_ACCESS_SHADER_READ_BIT,
            VK_ACCESS_TRANSFER_WRITE_BIT,
            VK_ACCESS_TRANSFER_READ_BIT,
            VK_ACCESS_UNIFORM_READ_BIT,
            VK_ACCESS_VERTEX_ATTRIBUTE_READ_BIT};

    @Override
    public int getAccessFlag(Flag<Access> flag) {
        return EnumInterpreter.convert(flag.bits(), access);
    }

    private static final int[] pipelineStage = {
            VK_PIPELINE_STAGE_TOP_OF_PIPE_BIT,
            VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT,
            VK_PIPELINE_STAGE_ALL_COMMANDS_BIT,
            VK_PIPELINE_STAGE_ALL_GRAPHICS_BIT,
            VK_PIPELINE_STAGE_EARLY_FRAGMENT_TESTS_BIT,
            VK_PIPELINE_STAGE_BOTTOM_OF_PIPE_BIT,
            VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT,
            VK_PIPELINE_STAGE_DRAW_INDIRECT_BIT,
            VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT,
            VK_PIPELINE_STAGE_GEOMETRY_SHADER_BIT,
            VK_PIPELINE_STAGE_HOST_BIT,
            VK_PIPELINE_STAGE_LATE_FRAGMENT_TESTS_BIT,
            VK_PIPELINE_STAGE_TESSELLATION_CONTROL_SHADER_BIT,
            VK_PIPELINE_STAGE_TESSELLATION_EVALUATION_SHADER_BIT,
            VK_PIPELINE_STAGE_TRANSFER_BIT,
            VK_PIPELINE_STAGE_VERTEX_INPUT_BIT,
            VK_PIPELINE_STAGE_VERTEX_SHADER_BIT};

    @Override
    public int getPipelineStageFlag(Flag<PipelineStage> flag) {
        return EnumInterpreter.convert(flag.bits(), pipelineStage);
    }

    private static final int[] colorComponent = {
            VK_COLOR_COMPONENT_R_BIT,
            VK_COLOR_COMPONENT_G_BIT,
            VK_COLOR_COMPONENT_B_BIT,
            VK_COLOR_COMPONENT_A_BIT};

    @Override
    public int getColorComponentFlag(Flag<ColorComponent> flag) {
        return EnumInterpreter.convert(flag.bits(), colorComponent);
    }

    private static final int[] formatFeature = {
            VK_FORMAT_FEATURE_DEPTH_STENCIL_ATTACHMENT_BIT,
            VK_FORMAT_FEATURE_BLIT_DST_BIT,
            VK_FORMAT_FEATURE_BLIT_SRC_BIT,
            VK_FORMAT_FEATURE_COLOR_ATTACHMENT_BIT,
            VK_FORMAT_FEATURE_COLOR_ATTACHMENT_BLEND_BIT,
            VK_FORMAT_FEATURE_SAMPLED_IMAGE_BIT,
            VK_FORMAT_FEATURE_SAMPLED_IMAGE_FILTER_LINEAR_BIT,
            VK_FORMAT_FEATURE_STORAGE_IMAGE_ATOMIC_BIT,
            VK_FORMAT_FEATURE_STORAGE_IMAGE_BIT,
            VK_FORMAT_FEATURE_STORAGE_TEXEL_BUFFER_ATOMIC_BIT,
            VK_FORMAT_FEATURE_STORAGE_TEXEL_BUFFER_BIT,
            VK_FORMAT_FEATURE_UNIFORM_TEXEL_BUFFER_BIT,
            VK_FORMAT_FEATURE_VERTEX_BUFFER_BIT};

    @Override
    public int getFormatFeatureFlag(Flag<FormatFeature> flag) {
        return EnumInterpreter.convert(flag.bits(), formatFeature);
    }

    private static final int[] memoryProp = {
            VK_MEMORY_PROPERTY_DEVICE_LOCAL_BIT,
            VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT,
            VK_MEMORY_PROPERTY_HOST_COHERENT_BIT,
            VK_MEMORY_PROPERTY_HOST_CACHED_BIT};

    @Override
    public int getMemoryPropFlag(Flag<MemoryProp> flag) {
        return EnumInterpreter.convert(flag.bits(), memoryProp);
    }

    /**
     * Converts Vulkan memory property flags.
     *
     * @param vkFlags {@code VkMemoryPropertyFlags}
     * @return the corresponding memory properties; Vulkan properties with no {@link MemoryProp} are dropped
     */
    public Flag<MemoryProp> getMemoryProps(int vkFlags) {
        return Flag.of(EnumInterpreter.revert(vkFlags, memoryProp));
    }

    private static final int[] shaderStage = {
            VK_SHADER_STAGE_VERTEX_BIT,
            VK_SHADER_STAGE_GEOMETRY_BIT,
            VK_SHADER_STAGE_TESSELLATION_EVALUATION_BIT,
            VK_SHADER_STAGE_TESSELLATION_CONTROL_BIT,
            VK_SHADER_STAGE_FRAGMENT_BIT,
            VK_SHADER_STAGE_COMPUTE_BIT,
            VK_SHADER_STAGE_TASK_BIT_EXT,
            VK_SHADER_STAGE_MESH_BIT_EXT};

    @Override
    public int getShaderStageFlag(Flag<ShaderStage> flag) {
        if (flag.contains(ShaderStage.All)) {
            return VK_SHADER_STAGE_ALL;
        }
        return EnumInterpreter.convert(flag.bits(), shaderStage);
    }

    private static final int[] bufferRole = {
            VK_BUFFER_USAGE_UNIFORM_BUFFER_BIT,
            VK_BUFFER_USAGE_INDEX_BUFFER_BIT,
            VK_BUFFER_USAGE_STORAGE_BUFFER_BIT,
            VK_BUFFER_USAGE_STORAGE_TEXEL_BUFFER_BIT,
            VK_BUFFER_USAGE_INDIRECT_BUFFER_BIT,
            VK_BUFFER_USAGE_TRANSFER_DST_BIT,
            VK_BUFFER_USAGE_TRANSFER_SRC_BIT,
            VK_BUFFER_USAGE_UNIFORM_TEXEL_BUFFER_BIT,
            VK_BUFFER_USAGE_VERTEX_BUFFER_BIT};

    @Override
    public int getBufferRoleFlag(Flag<GpuBuffer.Role> flag) {
        return EnumInterpreter.convert(flag.bits(), bufferRole);
    }

    private static final int[] imageRole = {
            VK_IMAGE_USAGE_TRANSFER_DST_BIT,
            VK_IMAGE_USAGE_TRANSFER_SRC_BIT,
            VK_IMAGE_USAGE_COLOR_ATTACHMENT_BIT,
            VK_IMAGE_USAGE_SAMPLED_BIT,
            VK_IMAGE_USAGE_STORAGE_BIT,
            VK_IMAGE_USAGE_DEPTH_STENCIL_ATTACHMENT_BIT,
            VK_IMAGE_USAGE_INPUT_ATTACHMENT_BIT,
            VK_IMAGE_USAGE_TRANSIENT_ATTACHMENT_BIT};

    @Override
    public int getImageRoleFlag(Flag<GpuImage.Role> flag) {
        return EnumInterpreter.convert(flag.bits(), imageRole);
    }

    private static final int[] imageCreate = {
            VK_IMAGE_CREATE_MUTABLE_FORMAT_BIT,
            VK_IMAGE_CREATE_CUBE_COMPATIBLE_BIT,
            VK_IMAGE_CREATE_SPARSE_ALIASED_BIT,
            VK_IMAGE_CREATE_SPARSE_BINDING_BIT,
            VK_IMAGE_CREATE_SPARSE_RESIDENCY_BIT};

    @Override
    public int getImageCreateFlag(Flag<GpuImage.Create> flag) {
        return EnumInterpreter.convert(flag.bits(), imageCreate);
    }

    private static final int[] imageAspect = {
            VK_IMAGE_ASPECT_COLOR_BIT,
            VK_IMAGE_ASPECT_DEPTH_BIT,
            VK_IMAGE_ASPECT_STENCIL_BIT,
            VK_IMAGE_ASPECT_METADATA_BIT};

    @Override
    public int getImageAspectFlag(Flag<GpuImage.Aspect> flag) {
        return EnumInterpreter.convert(flag.bits(), imageAspect);
    }

    private static final int[] commandPoolCreate = {
            VK_COMMAND_POOL_CREATE_TRANSIENT_BIT,
            VK_COMMAND_POOL_CREATE_RESET_COMMAND_BUFFER_BIT,
            VK_COMMAND_POOL_CREATE_PROTECTED_BIT};

    @Override
    public int getCommandPoolCreateFlag(Flag<CommandPool.Create> flag) {
        return EnumInterpreter.convert(flag.bits(), commandPoolCreate);
    }

    private static final int[] commandPoolReset = {
            VK_COMMAND_POOL_RESET_RELEASE_RESOURCES_BIT};

    @Override
    public int getCommandPoolResetFlag(Flag<CommandPool.Reset> flag) {
        return EnumInterpreter.convert(flag.bits(), commandPoolReset);
    }

    private static final int[] descriptorPoolCreate = {
            VK_DESCRIPTOR_POOL_CREATE_FREE_DESCRIPTOR_SET_BIT};

    @Override
    public int getDescriptorPoolCreateFlag(Flag<DescriptorPool.Create> flag) {
        return EnumInterpreter.convert(flag.bits(), descriptorPoolCreate);
    }

}
