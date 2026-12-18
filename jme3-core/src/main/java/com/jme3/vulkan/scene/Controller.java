package com.jme3.vulkan.scene;

import com.jme3.renderer.ViewPort;
import com.jme3.vulkan.commands.CommandBuffer;

/**
 * Custom logic attached to a {@link Node}. A controller controls at most one node at a time,
 * but a node may have any number of controllers.
 *
 * @see Scene#addController(int, Controller)
 * @see Scene#updateControllers(float)
 */
@FunctionalInterface
public interface Controller {

    /**
     * Updates this controller. Called once per {@link Scene#updateControllers(float) update}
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
