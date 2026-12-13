package com.jme3.vulkan.render;

import com.jme3.renderer.ViewPort;

public interface Bucket {

    int Opaque = 0;
    int Sky = 1;
    int Transparent = 2;
    int Gui = 3;

    int compare(ViewPort vp, int a, int b);

}
