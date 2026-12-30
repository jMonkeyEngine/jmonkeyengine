package com.jme3.material;

import com.jme3.camera.ViewPort;
import com.jme3.commands.CommandBuffer;
import com.jme3.scene.RenderList;
import com.jme3.scene.TagListener;

/**
 * Renders the scene nodes it selects, such as the nodes carrying a tag.
 */
public interface ShadingTechnique extends TagListener {

    /**
     * Tests whether this technique renders a node.
     *
     * @param node node id
     * @return true if selected
     */
    boolean select(int node);

    /**
     * Records the drawing of nodes.
     *
     * @param cmd command buffer to record to
     * @param vp view port rendered
     * @param nodes selected nodes to draw
     */
    void render(CommandBuffer cmd, ViewPort vp, RenderList.Section nodes);

}