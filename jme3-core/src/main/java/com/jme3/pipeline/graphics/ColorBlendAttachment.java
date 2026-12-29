package com.jme3.pipeline.graphics;

import com.jme3.pipeline.BlendFactor;
import com.jme3.pipeline.BlendOp;
import com.jme3.pipeline.ColorComponent;
import com.jme3.util.Flag;

import java.util.Objects;

/**
 * Blending of one color attachment of a graphics pipeline.
 */
public class ColorBlendAttachment implements Cloneable {

    /**
     * Common blend configurations.
     */
    public enum Mode {
        /** Blending disabled. */
        Off,
        /** Source plus destination. */
        Additive,
        /** Premultiplied alpha: source plus destination weighted by 1 minus source alpha. */
        PremultAlpha,
        /** Source weighted by its alpha, plus destination. */
        AlphaAdditive,
        /** Screen: source plus destination weighted by 1 minus source color. */
        Screen,
        /** Same as {@link #Screen}. */
        Color,
        /** Standard alpha blending. */
        Alpha,
        /** Alpha blending of color, with alphas summed. */
        AlphaSumA,
        /** Source multiplied by destination. */
        Modulate,
        /** Source multiplied by destination, doubled. */
        ModulateX2,
        /** Exclusion. */
        Exclusion,
        /** Factors set individually; cannot be applied with {@link #applyBlendMode}. */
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

    /**
     * Creates an attachment with blending disabled.
     */
    public ColorBlendAttachment() {
        applyBlendMode(Mode.Off);
    }

    /**
     * Creates an attachment with the factors of {@link Mode#Off}, enabled or not.
     *
     * @param enabled true to enable blending
     */
    public ColorBlendAttachment(boolean enabled) {
        applyBlendMode(Mode.Off);
        this.enabled = enabled;
    }

    /**
     * Creates an attachment with a blend mode.
     *
     * @param mode blend mode
     */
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

    /**
     * Applies a blend mode, setting the blend factors.
     *
     * @param mode blend mode
     * @throws IllegalArgumentException if the mode is {@link Mode#Custom}
     */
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

    /**
     * Copies another attachment.
     *
     * @param a attachment to copy
     */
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

    /**
     * Sets the write mask.
     *
     * @param writeMask write mask
     */
    public void setWriteMask(Flag<ColorComponent> writeMask) {
        this.writeMask = writeMask;
    }

    /**
     * Sets the source factor of both color and alpha.
     *
     * @param srcFactor source factor
     */
    public void setSrcFactor(BlendFactor srcFactor) {
        setSrcColorFactor(srcFactor);
        setSrcAlphaFactor(srcFactor);
    }

    /**
     * Sets the destination factor of both color and alpha.
     *
     * @param dstFactor destination factor
     */
    public void setDstFactor(BlendFactor dstFactor) {
        setDstColorFactor(dstFactor);
        setDstAlphaFactor(dstFactor);
    }

    /**
     * Sets the src color factor.
     *
     * @param srcColorFactor src color factor
     */
    public void setSrcColorFactor(BlendFactor srcColorFactor) {
        this.srcColorFactor = srcColorFactor;
    }

    /**
     * Sets the dst color factor.
     *
     * @param dstColorFactor dst color factor
     */
    public void setDstColorFactor(BlendFactor dstColorFactor) {
        this.dstColorFactor = dstColorFactor;
    }

    /**
     * Sets the src alpha factor.
     *
     * @param srcAlphaFactor src alpha factor
     */
    public void setSrcAlphaFactor(BlendFactor srcAlphaFactor) {
        this.srcAlphaFactor = srcAlphaFactor;
    }

    /**
     * Sets the dst alpha factor.
     *
     * @param dstAlphaFactor dst alpha factor
     */
    public void setDstAlphaFactor(BlendFactor dstAlphaFactor) {
        this.dstAlphaFactor = dstAlphaFactor;
    }

    /**
     * Sets the blend operation of both color and alpha.
     *
     * @param blend blend operation
     */
    public void setBlend(BlendOp blend) {
        setColorBlend(blend);
        setAlphaBlend(blend);
    }

    /**
     * Sets the color blend.
     *
     * @param colorBlend color blend
     */
    public void setColorBlend(BlendOp colorBlend) {
        this.colorBlend = colorBlend;
    }

    /**
     * Sets the alpha blend.
     *
     * @param alphaBlend alpha blend
     */
    public void setAlphaBlend(BlendOp alphaBlend) {
        this.alphaBlend = alphaBlend;
    }

    /**
     * Sets the enabled.
     *
     * @param enabled enabled
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    /**
     * Returns the write mask.
     *
     * @return write mask
     */
    public Flag<ColorComponent> getWriteMask() {
        return writeMask;
    }

    /**
     * Returns the src color factor.
     *
     * @return src color factor
     */
    public BlendFactor getSrcColorFactor() {
        return srcColorFactor;
    }

    /**
     * Returns the dst color factor.
     *
     * @return dst color factor
     */
    public BlendFactor getDstColorFactor() {
        return dstColorFactor;
    }

    /**
     * Returns the src alpha factor.
     *
     * @return src alpha factor
     */
    public BlendFactor getSrcAlphaFactor() {
        return srcAlphaFactor;
    }

    /**
     * Returns the dst alpha factor.
     *
     * @return dst alpha factor
     */
    public BlendFactor getDstAlphaFactor() {
        return dstAlphaFactor;
    }

    /**
     * Returns the color blend.
     *
     * @return color blend
     */
    public BlendOp getColorBlend() {
        return colorBlend;
    }

    /**
     * Returns the alpha blend.
     *
     * @return alpha blend
     */
    public BlendOp getAlphaBlend() {
        return alphaBlend;
    }

    /**
     * Tests whether this is enabled.
     *
     * @return true if enabled
     */
    public boolean isEnabled() {
        return enabled;
    }

}
