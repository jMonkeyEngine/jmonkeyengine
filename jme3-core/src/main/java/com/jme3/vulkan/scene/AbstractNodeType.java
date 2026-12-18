package com.jme3.vulkan.scene;

public abstract class AbstractNodeType implements NodeType {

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

    protected abstract void assigned();

    protected abstract void destroyed();

}
