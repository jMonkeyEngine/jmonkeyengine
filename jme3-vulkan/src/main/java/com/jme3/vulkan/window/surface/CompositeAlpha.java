package com.jme3.vulkan.window.surface;

import com.jme3.util.Flag;

import static org.lwjgl.vulkan.KHRSurface.*;

/**
 * How the alpha of presented images is composited with other windows.
 */
public enum CompositeAlpha implements Flag<CompositeAlpha> {

    /**
     * Alpha is ignored; images are opaque.
     */
    Opaque(VK_COMPOSITE_ALPHA_OPAQUE_BIT_KHR),
    /**
     * Compositing is set by the native window system.
     */
    Inherit(VK_COMPOSITE_ALPHA_INHERIT_BIT_KHR),
    /**
     * Color is not premultiplied by alpha.
     */
    PostMultiplied(VK_COMPOSITE_ALPHA_POST_MULTIPLIED_BIT_KHR),
    /**
     * Color is premultiplied by alpha.
     */
    PreMultiplied(VK_COMPOSITE_ALPHA_PRE_MULTIPLIED_BIT_KHR);

    private final int vk;

    CompositeAlpha(int vk) {
        this.vk = vk;
    }

    @Override
    public int bits() {
        return vk;
    }

}
