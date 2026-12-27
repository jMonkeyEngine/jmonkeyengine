package com.jme3.scene.controls;

import com.jme3.renderer.ViewPort;
import com.jme3.commands.CommandBuffer;
import com.jme3.scene.Node;
import com.jme3.scene.NodeType;
import com.jme3.scene.Scene;

/**
 * Custom logic attached to a {@link Node}. A controller controls at most one node at a time,
 * but a node may have any number of controllers.
 *
 * @see Scene#addControl(int, Control)
 * @see Scene#updateControls(float)
 */
@FunctionalInterface
public interface Control {

    /**
     * Updates this controller. Called once per {@link Scene#updateControls(float) update}
     * while {@code node} is attached to the scene.
     *
     * @param node node controlled by this controller
     * @param tpf time per frame
     */
    void update(Node node, float tpf);

    /**
     * Called each time a {@link ViewPort} renders the scene while the controlled node is
     * attached to it, whether or not the node is visible to the viewport's camera. Called
     * before the node's {@link NodeType#render(CommandBuffer, ViewPort) type}, and before the
     * viewport culls the scene and records any draw commands. The controlled node is not
     * passed, to avoid creating a {@link Node} per call; keep the node given to
     * {@link #onAttached(Node)} if it is needed.
     *
     * @param cmd command buffer the viewport is recording into
     * @param vp viewport rendering the scene
     * @see Scene#preRender(CommandBuffer, ViewPort)
     */
    default void render(CommandBuffer cmd, ViewPort vp) {}

    /**
     * Called when this controller is added to {@code node}.
     *
     * @param node node now controlled by this controller
     */
    default void onAttached(Node node) {}

    /**
     * Called when this controller is removed from {@code node}, including when {@code node}
     * is destroyed.
     *
     * @param node node no longer controlled by this controller
     */
    default void onDetached(Node node) {}

}
