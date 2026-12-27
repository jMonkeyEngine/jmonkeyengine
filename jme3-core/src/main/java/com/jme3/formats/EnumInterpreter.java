package com.jme3.formats;

import com.jme3.buffer.GpuBuffer;
import com.jme3.commands.CommandBuffer;
import com.jme3.commands.CommandPool;
import com.jme3.descriptors.DescriptorPool;
import com.jme3.descriptors.DescriptorType;
import com.jme3.image.*;
import com.jme3.memory.MemoryProp;
import com.jme3.mesh.IndexType;
import com.jme3.mesh.InputRate;
import com.jme3.shader.ShaderStage;
import com.jme3.vulkan.FormatFeature;
import com.jme3.vulkan.StencilOp;
import com.jme3.vulkan.pipeline.*;
import com.jme3.vulkan.shaderc.ShaderType;
import com.jme3.vulkan.util.Flag;

public interface EnumInterpreter {

    static int convert(int flag, int[] table) {
        int o = 0;
        for (;;) {
            int i = Integer.numberOfTrailingZeros(flag);
            if (i == Integer.SIZE) return o;
            o |= table[i];
            flag &= ~(1 << i);
        }
    }

    /**
     * Inverse of {@link #convert(int, int[])}: maps API-specific bits back to agnostic bits.
     * API bits that have no entry in {@code table} are dropped.
     */
    static int revert(int flag, int[] table) {
        int o = 0;
        for (int i = 0; i < table.length; i++) {
            if (table[i] != 0 && (flag & table[i]) == table[i]) {
                o |= 1 << i;
            }
        }
        return o;
    }

    default int getShaderTypeEnum(ShaderType type) {
        throw new UnsupportedOperationException(type.name());
    }

    default int getFormatEnum(Format fmt) {
        throw new UnsupportedOperationException(fmt.name());
    }

    default int getTopologyEnum(Topology topology) {
        throw new UnsupportedOperationException(topology.name());
    }

    default int getIndexTypeEnum(IndexType type) {
        throw new UnsupportedOperationException(type.name());
    }

    default int getImageLoadEnum(EngineImage.Load load) {
        throw new UnsupportedOperationException(load.name());
    }

    default int getImageStoreEnum(EngineImage.Store store) {
        throw new UnsupportedOperationException(store.name());
    }

    default int getColorSwizzleEnum(ColorSwizzle.Component component) {
        throw new UnsupportedOperationException(component.name());
    }

    default int getImageViewTypeEnum(ImageView.Type type) {
        throw new UnsupportedOperationException(type.name());
    }

    default int getStencilOpEnum(StencilOp op) {
        throw new UnsupportedOperationException(op.name());
    }

    default int getDescriptorTypeEnum(DescriptorType type) {
        throw new UnsupportedOperationException(type.name());
    }

    default int getInputRateEnum(InputRate rate) {
        throw new UnsupportedOperationException(rate.name());
    }

    default int getBorderColorEnum(BorderColor color) {
        throw new UnsupportedOperationException(color.name());
    }

    default int getAddressModeEnum(AddressMode mode) {
        throw new UnsupportedOperationException(mode.name());
    }

    default int getFilterModeEnum(FilterMode mode) {
        throw new UnsupportedOperationException(mode.name());
    }

    default int getMipmapModeEnum(MipmapMode mode) {
        throw new UnsupportedOperationException(mode.name());
    }

    default int getImageTypeEnum(EngineImage.Type type) {
        throw new UnsupportedOperationException(type.name());
    }

    default int getImageLayoutEnum(EngineImage.Layout layout) {
        throw new UnsupportedOperationException(layout.name());
    }

    default int getImageTilingEnum(EngineImage.Tiling tiling) {
        throw new UnsupportedOperationException(tiling.name());
    }

    default int getBlendFactorEnum(BlendFactor factor) {
        throw new UnsupportedOperationException(factor.name());
    }

    default int getBlendOpEnum(BlendOp op) {
        throw new UnsupportedOperationException(op.name());
    }

    default int getCompareOpEnum(CompareOp op) {
        throw new UnsupportedOperationException(op.name());
    }

    default int getFaceWindingEnum(FaceWinding winding) {
        throw new UnsupportedOperationException(winding.name());
    }

    default int getLogicOpEnum(LogicOp op) {
        throw new UnsupportedOperationException(op.name());
    }

    default int getPolygonModeEnum(PolygonMode mode) {
        throw new UnsupportedOperationException(mode.name());
    }

    default int getPipelineBindPointEnum(PipelineBindPoint point) {
        throw new UnsupportedOperationException(point.name());
    }

    default int getDynamicStateEnum(DynamicState state) {
        throw new UnsupportedOperationException(state.name());
    }

    default int getCommandBufferLevelEnum(CommandBuffer.Level level) {
        throw new UnsupportedOperationException(level.name());
    }

    default int getCullModeFlag(Flag<CullMode> mode) {
        throw new UnsupportedOperationException("Unrecognized flag: " + mode.bits());
    }

    default int getAccessFlag(Flag<Access> access) {
        throw new UnsupportedOperationException("Unrecognized flag: " + access.bits());
    }

    default int getPipelineStageFlag(Flag<PipelineStage> stage) {
        throw new UnsupportedOperationException("Unrecognized flag: " + stage.bits());
    }

    default int getColorComponentFlag(Flag<ColorComponent> components) {
        throw new UnsupportedOperationException("Unrecognized flag: " + components.bits());
    }

    default int getFormatFeatureFlag(Flag<FormatFeature> features) {
        throw new UnsupportedOperationException("Unrecognized flag: " + features.bits());
    }

    default int getMemoryPropFlag(Flag<MemoryProp> props) {
        throw new UnsupportedOperationException("Unrecognized flag: " + props.bits());
    }

    default int getShaderStageFlag(Flag<ShaderStage> stages) {
        throw new UnsupportedOperationException("Unrecognized flag: " + stages.bits());
    }

    default int getBufferRoleFlag(Flag<GpuBuffer.Role> roles) {
        throw new UnsupportedOperationException("Unrecognized flag: " + roles.bits());
    }

    default int getImageRoleFlag(Flag<EngineImage.Role> roles) {
        throw new UnsupportedOperationException("Unrecognized flag: " + roles.bits());
    }

    default int getImageCreateFlag(Flag<EngineImage.Create> create) {
        throw new UnsupportedOperationException("Unrecognized flag: " + create.bits());
    }

    default int getImageAspectFlag(Flag<EngineImage.Aspect> aspects) {
        throw new UnsupportedOperationException("Unrecognized flag: " + aspects.bits());
    }

    default int getCommandPoolCreateFlag(Flag<CommandPool.Create> create) {
        throw new UnsupportedOperationException("Unrecognized flag: " + create.bits());
    }

    default int getCommandPoolResetFlag(Flag<CommandPool.Reset> reset) {
        throw new UnsupportedOperationException("Unrecognized flag: " + reset.bits());
    }

    default int getDescriptorPoolCreateFlag(Flag<DescriptorPool.Create> create) {
        throw new UnsupportedOperationException("Unrecognized flag: " + create.bits());
    }

}
