package com.jme3.vulkan.util;

import com.jme3.scene.Spatial;

@Deprecated
public interface SceneIterationListener {

    void push(Spatial spatial);

    void pop();

}
