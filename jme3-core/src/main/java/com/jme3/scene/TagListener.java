package com.jme3.scene;

/**
 * Notified when tags are added to or removed from nodes.
 */
public interface TagListener {

    /**
     * Called after a tag is added to a node.
     *
     * @param scene scene of the node
     * @param node node id
     * @param tag tag added
     */
    void tagAdded(Scene scene, int node, String tag);

    /**
     * Called after a tag is removed from a node.
     *
     * @param scene scene of the node
     * @param node node id
     * @param tag tag removed
     */
    void tagRemoved(Scene scene, int node, String tag);

}
