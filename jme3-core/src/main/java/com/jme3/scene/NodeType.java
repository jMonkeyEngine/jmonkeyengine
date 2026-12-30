package com.jme3.scene;

import com.jme3.camera.ViewPort;
import com.jme3.commands.CommandBuffer;
import com.jme3.scene.controls.Control;

/**
 * Defines what a {@link Node} is, such as text or a particle emitter, as opposed to a
 * {@link Control}, which defines what a node does. A node has at most one type, which
 * cannot be changed or removed once assigned. A type belongs to at most one node.
 *
 * @see Scene#setNodeType(int, NodeType)
 * @see Scene#getNodeType(int, Class)
 */
public interface NodeType {

    /**
     * Returns the node this type is assigned to.
     *
     * @return node, or null if unassigned
     */
    Node getNode();

    /**
     * Called once when this type is assigned to {@code node}. If {@code node} is already
     * attached to the scene, {@link #onSceneAttached()} is not called for it.
     *
     * @param node node of this type
     */
    default void onAssigned(Node node) {}

    /**
     * Updates this type. Called once per {@link Scene#update(float) scene update} while
     * {@code node} is attached to the scene.
     *
     * @param tpf time per frame
     */
    default void update(float tpf) {}

    /**
     * Called each time a {@link ViewPort} renders the scene while the node of this type is
     * attached to it, whether or not the node is visible to the viewport's camera. It is
     * called before the viewport culls the scene and records any draw commands, so it may
     * prepare the node for that particular view. World transforms and bounds are not
     * recomputed before culling, so transform changes made here are only seen by later
     * renders. The node is not passed, to avoid creating a {@link Node} per call; keep the
     * node given to {@link #onAssigned(Node)} if it is needed.
     *
     * @param cmd command buffer the viewport is recording into
     * @param vp viewport rendering the scene
     */
    default void render(CommandBuffer cmd, ViewPort vp) {}

    /**
     * Called when {@code node}'s world transform is recomputed during
     * {@link Scene#updateStates()}.
     */
    default void onTransformChanged() {}

    /**
     * Called when {@code node}'s world bounds are recomputed during
     * {@link Scene#updateStates()}.
     */
    default void onBoundsChanged() {}

    /**
     * Called when {@code node}'s parent changes.
     *
     * @param oldParent former parent, or negative if there was no former parent
     */
    default void onParentChanged(int oldParent) {}

    /**
     * Called when {@code node} becomes attached to the scene, either as a root or as a
     * descendent of a root.
     */
    default void onSceneAttached() {}

    /**
     * Called when {@code node} is detached from the scene.
     */
    default void onSceneDetached() {}

    /**
     * Called when {@code node} is destroyed. This type no longer belongs to any node
     * afterwards. If {@code node} was attached, {@link #onSceneDetached()} is called
     * first.
     */
    default void onDestroyed() {}

}
