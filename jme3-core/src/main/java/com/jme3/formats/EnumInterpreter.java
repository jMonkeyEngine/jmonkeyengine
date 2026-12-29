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
import com.jme3.pipeline.*;
import com.jme3.shader.ShaderStage;
import com.jme3.pipeline.StencilOp;
import com.jme3.shader.shaderc.ShaderType;
import com.jme3.util.Flag;

/**
 * Translates graphics-API-agnostic enums and flags into the values of a particular API, such as
 * Vulkan or OpenGL.
 *
 * <p>Every method throws {@link UnsupportedOperationException} by default, so an implementation
 * only overrides the translations its API supports.
 */
public interface EnumInterpreter {

    /**
     * Maps agnostic bits to API bits: each set bit {@code i} of {@code flag} contributes {@code
     * table[i]}.
     *
     * @param flag agnostic bits
     * @param table API bits for each agnostic bit index
     * @return API bits
     */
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
     *
     * @param flag API bits
     * @param table API bits for each agnostic bit index
     * @return agnostic bits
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

    /**
     * Translates {@link ShaderType} to the API value.
     *
     * @param type value to translate
     * @return API value
     * @throws UnsupportedOperationException if the API has no equivalent
     */
    default int getShaderTypeEnum(ShaderType type) {
        throw new UnsupportedOperationException(type.name());
    }

    /**
     * Translates {@link Format} to the API value.
     *
     * @param fmt value to translate
     * @return API value
     * @throws UnsupportedOperationException if the API has no equivalent
     */
    default int getFormatEnum(Format fmt) {
        throw new UnsupportedOperationException(fmt.name());
    }

    /**
     * Translates {@link Topology} to the API value.
     *
     * @param topology value to translate
     * @return API value
     * @throws UnsupportedOperationException if the API has no equivalent
     */
    default int getTopologyEnum(Topology topology) {
        throw new UnsupportedOperationException(topology.name());
    }

    /**
     * Translates {@link IndexType} to the API value.
     *
     * @param type value to translate
     * @return API value
     * @throws UnsupportedOperationException if the API has no equivalent
     */
    default int getIndexTypeEnum(IndexType type) {
        throw new UnsupportedOperationException(type.name());
    }

    /**
     * Translates {@link GpuImage.Load} to the API value.
     *
     * @param load value to translate
     * @return API value
     * @throws UnsupportedOperationException if the API has no equivalent
     */
    default int getImageLoadEnum(GpuImage.Load load) {
        throw new UnsupportedOperationException(load.name());
    }

    /**
     * Translates {@link GpuImage.Store} to the API value.
     *
     * @param store value to translate
     * @return API value
     * @throws UnsupportedOperationException if the API has no equivalent
     */
    default int getImageStoreEnum(GpuImage.Store store) {
        throw new UnsupportedOperationException(store.name());
    }

    /**
     * Translates {@link ColorSwizzle.Component} to the API value.
     *
     * @param component value to translate
     * @return API value
     * @throws UnsupportedOperationException if the API has no equivalent
     */
    default int getColorSwizzleEnum(ColorSwizzle.Component component) {
        throw new UnsupportedOperationException(component.name());
    }

    /**
     * Translates {@link ImageView.Type} to the API value.
     *
     * @param type value to translate
     * @return API value
     * @throws UnsupportedOperationException if the API has no equivalent
     */
    default int getImageViewTypeEnum(ImageView.Type type) {
        throw new UnsupportedOperationException(type.name());
    }

    /**
     * Translates {@link StencilOp} to the API value.
     *
     * @param op value to translate
     * @return API value
     * @throws UnsupportedOperationException if the API has no equivalent
     */
    default int getStencilOpEnum(StencilOp op) {
        throw new UnsupportedOperationException(op.name());
    }

    /**
     * Translates {@link DescriptorType} to the API value.
     *
     * @param type value to translate
     * @return API value
     * @throws UnsupportedOperationException if the API has no equivalent
     */
    default int getDescriptorTypeEnum(DescriptorType type) {
        throw new UnsupportedOperationException(type.name());
    }

    /**
     * Translates {@link InputRate} to the API value.
     *
     * @param rate value to translate
     * @return API value
     * @throws UnsupportedOperationException if the API has no equivalent
     */
    default int getInputRateEnum(InputRate rate) {
        throw new UnsupportedOperationException(rate.name());
    }

    /**
     * Translates {@link BorderColor} to the API value.
     *
     * @param color value to translate
     * @return API value
     * @throws UnsupportedOperationException if the API has no equivalent
     */
    default int getBorderColorEnum(BorderColor color) {
        throw new UnsupportedOperationException(color.name());
    }

    /**
     * Translates {@link AddressMode} to the API value.
     *
     * @param mode value to translate
     * @return API value
     * @throws UnsupportedOperationException if the API has no equivalent
     */
    default int getAddressModeEnum(AddressMode mode) {
        throw new UnsupportedOperationException(mode.name());
    }

    /**
     * Translates {@link FilterMode} to the API value.
     *
     * @param mode value to translate
     * @return API value
     * @throws UnsupportedOperationException if the API has no equivalent
     */
    default int getFilterModeEnum(FilterMode mode) {
        throw new UnsupportedOperationException(mode.name());
    }

    /**
     * Translates {@link MipmapMode} to the API value.
     *
     * @param mode value to translate
     * @return API value
     * @throws UnsupportedOperationException if the API has no equivalent
     */
    default int getMipmapModeEnum(MipmapMode mode) {
        throw new UnsupportedOperationException(mode.name());
    }

    /**
     * Translates {@link GpuImage.Type} to the API value.
     *
     * @param type value to translate
     * @return API value
     * @throws UnsupportedOperationException if the API has no equivalent
     */
    default int getImageTypeEnum(GpuImage.Type type) {
        throw new UnsupportedOperationException(type.name());
    }

    /**
     * Translates {@link GpuImage.Layout} to the API value.
     *
     * @param layout value to translate
     * @return API value
     * @throws UnsupportedOperationException if the API has no equivalent
     */
    default int getImageLayoutEnum(GpuImage.Layout layout) {
        throw new UnsupportedOperationException(layout.name());
    }

    /**
     * Translates {@link GpuImage.Tiling} to the API value.
     *
     * @param tiling value to translate
     * @return API value
     * @throws UnsupportedOperationException if the API has no equivalent
     */
    default int getImageTilingEnum(GpuImage.Tiling tiling) {
        throw new UnsupportedOperationException(tiling.name());
    }

    /**
     * Translates {@link BlendFactor} to the API value.
     *
     * @param factor value to translate
     * @return API value
     * @throws UnsupportedOperationException if the API has no equivalent
     */
    default int getBlendFactorEnum(BlendFactor factor) {
        throw new UnsupportedOperationException(factor.name());
    }

    /**
     * Translates {@link BlendOp} to the API value.
     *
     * @param op value to translate
     * @return API value
     * @throws UnsupportedOperationException if the API has no equivalent
     */
    default int getBlendOpEnum(BlendOp op) {
        throw new UnsupportedOperationException(op.name());
    }

    /**
     * Translates {@link CompareOp} to the API value.
     *
     * @param op value to translate
     * @return API value
     * @throws UnsupportedOperationException if the API has no equivalent
     */
    default int getCompareOpEnum(CompareOp op) {
        throw new UnsupportedOperationException(op.name());
    }

    /**
     * Translates {@link FaceWinding} to the API value.
     *
     * @param winding value to translate
     * @return API value
     * @throws UnsupportedOperationException if the API has no equivalent
     */
    default int getFaceWindingEnum(FaceWinding winding) {
        throw new UnsupportedOperationException(winding.name());
    }

    /**
     * Translates {@link LogicOp} to the API value.
     *
     * @param op value to translate
     * @return API value
     * @throws UnsupportedOperationException if the API has no equivalent
     */
    default int getLogicOpEnum(LogicOp op) {
        throw new UnsupportedOperationException(op.name());
    }

    /**
     * Translates {@link PolygonMode} to the API value.
     *
     * @param mode value to translate
     * @return API value
     * @throws UnsupportedOperationException if the API has no equivalent
     */
    default int getPolygonModeEnum(PolygonMode mode) {
        throw new UnsupportedOperationException(mode.name());
    }

    /**
     * Translates {@link PipelineBindPoint} to the API value.
     *
     * @param point value to translate
     * @return API value
     * @throws UnsupportedOperationException if the API has no equivalent
     */
    default int getPipelineBindPointEnum(PipelineBindPoint point) {
        throw new UnsupportedOperationException(point.name());
    }

    /**
     * Translates {@link DynamicState} to the API value.
     *
     * @param state value to translate
     * @return API value
     * @throws UnsupportedOperationException if the API has no equivalent
     */
    default int getDynamicStateEnum(DynamicState state) {
        throw new UnsupportedOperationException(state.name());
    }

    /**
     * Translates {@link CommandBuffer.Level} to the API value.
     *
     * @param level value to translate
     * @return API value
     * @throws UnsupportedOperationException if the API has no equivalent
     */
    default int getCommandBufferLevelEnum(CommandBuffer.Level level) {
        throw new UnsupportedOperationException(level.name());
    }

    /**
     * Translates {@link CullMode} flags to API bits.
     *
     * @param mode flags to translate
     * @return API bits
     * @throws UnsupportedOperationException if the API has no equivalent
     */
    default int getCullModeFlag(Flag<CullMode> mode) {
        throw new UnsupportedOperationException("Unrecognized flag: " + mode.bits());
    }

    /**
     * Translates {@link Access} flags to API bits.
     *
     * @param access flags to translate
     * @return API bits
     * @throws UnsupportedOperationException if the API has no equivalent
     */
    default int getAccessFlag(Flag<Access> access) {
        throw new UnsupportedOperationException("Unrecognized flag: " + access.bits());
    }

    /**
     * Translates {@link PipelineStage} flags to API bits.
     *
     * @param stage flags to translate
     * @return API bits
     * @throws UnsupportedOperationException if the API has no equivalent
     */
    default int getPipelineStageFlag(Flag<PipelineStage> stage) {
        throw new UnsupportedOperationException("Unrecognized flag: " + stage.bits());
    }

    /**
     * Translates {@link ColorComponent} flags to API bits.
     *
     * @param components flags to translate
     * @return API bits
     * @throws UnsupportedOperationException if the API has no equivalent
     */
    default int getColorComponentFlag(Flag<ColorComponent> components) {
        throw new UnsupportedOperationException("Unrecognized flag: " + components.bits());
    }

    /**
     * Translates {@link FormatFeature} flags to API bits.
     *
     * @param features flags to translate
     * @return API bits
     * @throws UnsupportedOperationException if the API has no equivalent
     */
    default int getFormatFeatureFlag(Flag<FormatFeature> features) {
        throw new UnsupportedOperationException("Unrecognized flag: " + features.bits());
    }

    /**
     * Translates {@link MemoryProp} flags to API bits.
     *
     * @param props flags to translate
     * @return API bits
     * @throws UnsupportedOperationException if the API has no equivalent
     */
    default int getMemoryPropFlag(Flag<MemoryProp> props) {
        throw new UnsupportedOperationException("Unrecognized flag: " + props.bits());
    }

    /**
     * Translates {@link ShaderStage} flags to API bits.
     *
     * @param stages flags to translate
     * @return API bits
     * @throws UnsupportedOperationException if the API has no equivalent
     */
    default int getShaderStageFlag(Flag<ShaderStage> stages) {
        throw new UnsupportedOperationException("Unrecognized flag: " + stages.bits());
    }

    /**
     * Translates {@link GpuBuffer.Role} flags to API bits.
     *
     * @param roles flags to translate
     * @return API bits
     * @throws UnsupportedOperationException if the API has no equivalent
     */
    default int getBufferRoleFlag(Flag<GpuBuffer.Role> roles) {
        throw new UnsupportedOperationException("Unrecognized flag: " + roles.bits());
    }

    /**
     * Translates {@link GpuImage.Role} flags to API bits.
     *
     * @param roles flags to translate
     * @return API bits
     * @throws UnsupportedOperationException if the API has no equivalent
     */
    default int getImageRoleFlag(Flag<GpuImage.Role> roles) {
        throw new UnsupportedOperationException("Unrecognized flag: " + roles.bits());
    }

    /**
     * Translates {@link GpuImage.Create} flags to API bits.
     *
     * @param create flags to translate
     * @return API bits
     * @throws UnsupportedOperationException if the API has no equivalent
     */
    default int getImageCreateFlag(Flag<GpuImage.Create> create) {
        throw new UnsupportedOperationException("Unrecognized flag: " + create.bits());
    }

    /**
     * Translates {@link GpuImage.Aspect} flags to API bits.
     *
     * @param aspects flags to translate
     * @return API bits
     * @throws UnsupportedOperationException if the API has no equivalent
     */
    default int getImageAspectFlag(Flag<GpuImage.Aspect> aspects) {
        throw new UnsupportedOperationException("Unrecognized flag: " + aspects.bits());
    }

    /**
     * Translates {@link CommandPool.Create} flags to API bits.
     *
     * @param create flags to translate
     * @return API bits
     * @throws UnsupportedOperationException if the API has no equivalent
     */
    default int getCommandPoolCreateFlag(Flag<CommandPool.Create> create) {
        throw new UnsupportedOperationException("Unrecognized flag: " + create.bits());
    }

    /**
     * Translates {@link CommandPool.Reset} flags to API bits.
     *
     * @param reset flags to translate
     * @return API bits
     * @throws UnsupportedOperationException if the API has no equivalent
     */
    default int getCommandPoolResetFlag(Flag<CommandPool.Reset> reset) {
        throw new UnsupportedOperationException("Unrecognized flag: " + reset.bits());
    }

    /**
     * Translates {@link DescriptorPool.Create} flags to API bits.
     *
     * @param create flags to translate
     * @return API bits
     * @throws UnsupportedOperationException if the API has no equivalent
     */
    default int getDescriptorPoolCreateFlag(Flag<DescriptorPool.Create> create) {
        throw new UnsupportedOperationException("Unrecognized flag: " + create.bits());
    }

}
