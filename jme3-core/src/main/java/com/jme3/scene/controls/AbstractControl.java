package com.jme3.scene.controls;

import com.jme3.scene.Node;

/**
 * {@link Control} attached to at most one node at a time.
 *
 * <p>Subclasses implement {@link #attached()} and {@link #detached()}, during which {@link #node}
 * is the node.
 */
public abstract class AbstractControl implements Control {

    /** Node the control is attached to, or null. */
    protected Node node;

    @Override
    public void onAttached(Node node) {
        if (this.node != null) {
            throw new IllegalStateException();
        }
        this.node = node;
        attached();
    }

    @Override
    public void onDetached(Node node) {
        if (this.node != node) {
            throw new IllegalArgumentException();
        }
        detached();
        this.node = null;
    }

    /**
     * Called after the control is attached to {@link #node}.
     */
    protected abstract void attached();

    /**
     * Called before the control is detached from {@link #node}.
     */
    protected abstract void detached();

}
