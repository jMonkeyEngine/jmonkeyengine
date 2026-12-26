package com.jme3.vulkan.material.experimental;

import com.jme3.renderer.ViewPort;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.render.RenderList;
import com.jme3.vulkan.scene.TagListener;

public interface ShadingTechnique extends TagListener {

    boolean select(int node);

    void render(CommandBuffer cmd, ViewPort vp, RenderList.Section nodes);

}