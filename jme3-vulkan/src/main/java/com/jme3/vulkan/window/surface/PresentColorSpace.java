package com.jme3.vulkan.window.surface;

import com.jme3.util.IntEnum;
import org.lwjgl.vulkan.KHRSurface;

public enum PresentColorSpace implements IntEnum<PresentColorSpace> {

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
