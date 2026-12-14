package com.jme3.vulkan.material.experimental;

import com.jme3.renderer.ViewPort;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.render.Bucket;
import com.jme3.vulkan.render.RenderList;
import com.jme3.vulkan.scene.TagListener;

public interface ShadingTechnique extends TagListener {

    /**
     * Renders the nodes it takes from {@code nodes}, which are one bucket's nodes, sorted by that
     * bucket's {@link Bucket}. Unless the bucket {@link Bucket#preservesOrder(ViewPort, int)
     * preserves order}, the technique should reorder the nodes it takes for efficient rendering,
     * e.g. grouping nodes that share a pipeline and mesh, ideally keeping the bucket's order
     * within each group. The order left in the section is kept by the viewport as the start of
     * the next frame's sort.
     *
     * @param cmd command buffer to record into
     * @param nodes node ids to render
     */
    void render(CommandBuffer cmd, ViewPort vp, RenderList.Section nodes);

}