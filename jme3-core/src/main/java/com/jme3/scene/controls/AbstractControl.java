package com.jme3.scene.controls;

import com.jme3.scene.Node;

public abstract class AbstractControl implements Control {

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

    protected abstract void attached();

    protected abstract void detached();

}
