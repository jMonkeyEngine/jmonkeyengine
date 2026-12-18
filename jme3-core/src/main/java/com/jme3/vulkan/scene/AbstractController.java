package com.jme3.vulkan.scene;

public abstract class AbstractController implements Controller {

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
