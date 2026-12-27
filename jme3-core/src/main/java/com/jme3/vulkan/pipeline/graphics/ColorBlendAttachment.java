package com.jme3.vulkan.pipeline.graphics;

import com.jme3.vulkan.VulkanEnums;
import com.jme3.vulkan.pipeline.BlendFactor;
import com.jme3.vulkan.pipeline.BlendOp;
import com.jme3.vulkan.pipeline.ColorComponent;
import com.jme3.vulkan.util.Flag;
import org.lwjgl.vulkan.VkPipelineColorBlendAttachmentState;

import java.util.Objects;

public class ColorBlendAttachment implements Cloneable {

    public enum Mode {
        Off,
        Additive,
        PremultAlpha,
        AlphaAdditive,
        Screen,
        Color,
        Alpha,
        AlphaSumA,
        Modulate,
        ModulateX2,
        Exclusion,
        Custom
    }

    private Flag<ColorComponent> writeMask = ColorComponent.All;
    private BlendFactor srcColorFactor = BlendFactor.One;
    private BlendFactor dstColorFactor = BlendFactor.Zero;
    private BlendFactor srcAlphaFactor = BlendFactor.One;
    private BlendFactor dstAlphaFactor = BlendFactor.Zero;
    private BlendOp colorBlend = BlendOp.Add;
    private BlendOp alphaBlend = BlendOp.Add;
    private boolean enabled = true;

    public ColorBlendAttachment() {
        applyBlendMode(Mode.Off);
    }

    public ColorBlendAttachment(boolean enabled) {
        applyBlendMode(Mode.Off);
        this.enabled = enabled;
    }

    public ColorBlendAttachment(Mode mode) {
        applyBlendMode(mode);
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;
        ColorBlendAttachment that = (ColorBlendAttachment) o;
        // factors and blend ops do not matter if blending is not enabled
        return enabled == that.enabled && (!enabled || (
                Flag.equals(writeMask, that.writeMask)
                && srcColorFactor == that.srcColorFactor
                && dstColorFactor == that.dstColorFactor
                && srcAlphaFactor == that.srcAlphaFactor
                && dstAlphaFactor == that.dstAlphaFactor
                && colorBlend == that.colorBlend
                && alphaBlend == that.alphaBlend));
    }

    @Override
    public int hashCode() {
        // factors and blend ops do not matter if blending is not enabled
        return !enabled ? 0 : Objects.hash(writeMask, srcColorFactor, dstColorFactor, srcAlphaFactor, dstAlphaFactor, colorBlend, alphaBlend);
    }

    @Override
    public ColorBlendAttachment clone() {
        try {
            return (ColorBlendAttachment)super.clone();
        } catch (CloneNotSupportedException e) {
            throw new RuntimeException(e);
        }
    }

    public void fill(VkPipelineColorBlendAttachmentState struct) {
        struct.colorWriteMask(VulkanEnums.instance.getColorComponentFlag(writeMask))
                .srcColorBlendFactor(srcColorFactor.getEnum(VulkanEnums.instance))
                .dstColorBlendFactor(dstColorFactor.getEnum(VulkanEnums.instance))
                .srcAlphaBlendFactor(srcAlphaFactor.getEnum(VulkanEnums.instance))
                .dstAlphaBlendFactor(dstAlphaFactor.getEnum(VulkanEnums.instance))
                .colorBlendOp(colorBlend.getEnum(VulkanEnums.instance))
                .alphaBlendOp(alphaBlend.getEnum(VulkanEnums.instance))
                .blendEnable(enabled);
    }

    public void applyBlendMode(Mode mode) {
        switch (mode) {
            case Off: setEnabled(false); break;
            case Additive: {
                setSrcFactor(BlendFactor.One);
                setDstFactor(BlendFactor.One);
            } break;
            case PremultAlpha: {
                setSrcFactor(BlendFactor.One);
                setDstFactor(BlendFactor.OneMinusSrcAlpha);
            } break;
            case AlphaAdditive: {
                setSrcFactor(BlendFactor.SrcAlpha);
                setDstFactor(BlendFactor.One);
            } break;
            case Screen: case Color: {
                setSrcFactor(BlendFactor.One);
                setDstFactor(BlendFactor.OneMinusSrcColor);
            } break;
            case Alpha: {
                setSrcFactor(BlendFactor.SrcAlpha);
                setDstFactor(BlendFactor.OneMinusSrcAlpha);
            } break;
            case AlphaSumA: {
                setSrcColorFactor(BlendFactor.SrcAlpha);
                setDstColorFactor(BlendFactor.OneMinusSrcAlpha);
                setSrcAlphaFactor(BlendFactor.One);
                setDstAlphaFactor(BlendFactor.One);
            } break;
            case Modulate: {
                setSrcFactor(BlendFactor.DstColor);
                setDstFactor(BlendFactor.Zero);
            } break;
            case ModulateX2: {
                setSrcFactor(BlendFactor.DstColor);
                setDstFactor(BlendFactor.SrcColor);
            } break;
            case Exclusion: {
                setSrcFactor(BlendFactor.OneMinusDstColor);
                setDstFactor(BlendFactor.OneMinusSrcColor);
            } break;
            case Custom: throw new IllegalArgumentException("Not enough information to apply custom blend mode.");
        }
    }

    public void set(ColorBlendAttachment a) {
        writeMask = a.writeMask;
        srcColorFactor = a.srcColorFactor;
        srcAlphaFactor = a.srcAlphaFactor;
        dstColorFactor = a.dstColorFactor;
        dstAlphaFactor = a.dstAlphaFactor;
        colorBlend = a.colorBlend;
        alphaBlend = a.alphaBlend;
        enabled = a.enabled;
    }

    public void setWriteMask(Flag<ColorComponent> writeMask) {
        this.writeMask = writeMask;
    }

    public void setSrcFactor(BlendFactor srcFactor) {
        setSrcColorFactor(srcFactor);
        setSrcAlphaFactor(srcFactor);
    }

    public void setDstFactor(BlendFactor dstFactor) {
        setDstColorFactor(dstFactor);
        setDstAlphaFactor(dstFactor);
    }

    public void setSrcColorFactor(BlendFactor srcColorFactor) {
        this.srcColorFactor = srcColorFactor;
    }

    public void setDstColorFactor(BlendFactor dstColorFactor) {
        this.dstColorFactor = dstColorFactor;
    }

    public void setSrcAlphaFactor(BlendFactor srcAlphaFactor) {
        this.srcAlphaFactor = srcAlphaFactor;
    }

    public void setDstAlphaFactor(BlendFactor dstAlphaFactor) {
        this.dstAlphaFactor = dstAlphaFactor;
    }

    public void setBlend(BlendOp blend) {
        setColorBlend(blend);
        setAlphaBlend(blend);
    }

    public void setColorBlend(BlendOp colorBlend) {
        this.colorBlend = colorBlend;
    }

    public void setAlphaBlend(BlendOp alphaBlend) {
        this.alphaBlend = alphaBlend;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public Flag<ColorComponent> getWriteMask() {
        return writeMask;
    }

    public BlendFactor getSrcColorFactor() {
        return srcColorFactor;
    }

    public BlendFactor getDstColorFactor() {
        return dstColorFactor;
    }

    public BlendFactor getSrcAlphaFactor() {
        return srcAlphaFactor;
    }

    public BlendFactor getDstAlphaFactor() {
        return dstAlphaFactor;
    }

    public BlendOp getColorBlend() {
        return colorBlend;
    }

    public BlendOp getAlphaBlend() {
        return alphaBlend;
    }

    public boolean isEnabled() {
        return enabled;
    }

}
