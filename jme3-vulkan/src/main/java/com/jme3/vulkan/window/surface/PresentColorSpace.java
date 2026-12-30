package com.jme3.vulkan.window.surface;

import com.jme3.util.IntEnum;
import org.lwjgl.vulkan.KHRSurface;

/**
 * Color spaces of presented images.
 */
public enum PresentColorSpace implements IntEnum<PresentColorSpace> {

    /**
     * sRGB nonlinear color space.
     */
    SrgbNonlinear(KHRSurface.VK_COLOR_SPACE_SRGB_NONLINEAR_KHR);

    private final int vkEnum;

    PresentColorSpace(int vkEnum) {
        this.vkEnum = vkEnum;
    }

    @Override
    public int getEnum() {
        return vkEnum;
    }

}
