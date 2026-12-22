package com.jme3.vulkan.scene;

/**
 * Handles a type of component for a {@link com.jme3.vulkan.scene.Scene}.
 */
public interface Component {

    default void transfer(Scene dst, int[] nodeMap) {}

    /**
     * Called when {@code node} is destroyed. Node ids are reused, so any data stored for
     * {@code node} should be cleared.
     *
     * @param node destroyed node id
     */
    default void onNodeDestroyed(int node) {}

    /**
     * Called when the parent of {@code node} changes.
     *
     * @param node node id
     * @param oldParent id of the former parent, or a null id if {@code node} had no parent
     */
    default void onParentChanged(int node, int oldParent) {}

    /**
     * Called when {@code node} becomes attached to the scene, either as a root or as a
     * descendent of a root.
     *
     * @param node node id
     */
    default void onNodeAttached(int node) {}

    /**
     * Called when {@code node} is detached from the scene.
     *
     * @param node node id
     */
    default void onNodeDetached(int node) {}

}
