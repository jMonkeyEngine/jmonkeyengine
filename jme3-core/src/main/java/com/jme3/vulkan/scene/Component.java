package com.jme3.vulkan.scene;

/**
 * Handles a type of component for a {@link com.jme3.vulkan.scene.Scene}.
 */
public interface Component {

    /**
     * Merges this component with the like component from {@code src}.
     *
     * @param src source scene to merge from
     * @param nodes maps the nodes in {@code src} to the same nodes in this scene
     */
    default void merge(Scene src, int[] nodes) {}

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
