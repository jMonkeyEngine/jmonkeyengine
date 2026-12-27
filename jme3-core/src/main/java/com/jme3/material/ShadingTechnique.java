package com.jme3.material;

import com.jme3.renderer.ViewPort;
import com.jme3.commands.CommandBuffer;
import com.jme3.vulkan.render.RenderList;
import com.jme3.scene.TagListener;

public interface ShadingTechnique extends TagListener {

    boolean select(int node);

    void render(CommandBuffer cmd, ViewPort vp, RenderList.Section nodes);

}