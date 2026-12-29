package com.jme3.scene;

/**
 * Base {@link NodeType} that keeps the node it is assigned to.
 */
public abstract class AbstractNodeType implements NodeType {

    /** Node this type is assigned to, or null if none. */
    protected Node node;

    @Override
    public Node getNode() {
        return node;
    }

    @Override
    public void onAssigned(Node node) {
        this.node = node;
        assigned();
    }

    @Override
    public void onDestroyed() {
        destroyed();
        this.node = null;
    }

    /**
     * Called once this type is assigned to {@link #node}.
     */
    protected abstract void assigned();

    /**
     * Called when the node this type is assigned to is destroyed, before {@link #node} is cleared.
     */
    protected abstract void destroyed();

}
