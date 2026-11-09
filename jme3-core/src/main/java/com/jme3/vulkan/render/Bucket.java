package com.jme3.vulkan.render;

import com.jme3.renderer.ViewPort;

public interface Bucket {

    int compare(ViewPort vp, int a, int b);

}
