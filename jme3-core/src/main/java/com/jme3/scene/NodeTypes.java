package com.jme3.scene;

import com.jme3.camera.ViewPort;
import com.jme3.commands.CommandBuffer;
import com.jme3.util.collections.DynamicObjectArray;

import java.util.BitSet;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/**
 * Component storing the {@link NodeType type} of each node in a scene.
 */
public class NodeTypes implements Component {

    private final Scene scene;
    private final DynamicObjectArray<NodeType> types = new DynamicObjectArray<>(64);
    private final Set<NodeType> assigned = Collections.newSetFromMap(new IdentityHashMap<>());
    private final BitSet typed = new BitSet();

    /**
     * Creates the node type component of a scene.
     *
     * @param scene scene
     */
    protected NodeTypes(Scene scene) {
        this.scene = scene;
    }


    /**
     * Assigns {@code type} to {@code node}.
     *
     * @param node node id
     * @param type type of {@code node}
     * @throws IllegalStateException if {@code node} already has a type, or {@code type} is
     * already assigned to a node
     */
    public void set(int node, NodeType type) {
        if (!types.isNull(node)) {
            throw new IllegalStateException("Node " + node + " already has a type.");
        }
        if (!assigned.add(type)) {
            throw new IllegalStateException("Node type is already assigned to a node.");
        }
        types.set(node, type);
        typed.set(node);
        type.onAssigned(scene.getNode(node));
    }

    /**
     * Returns the type of a node.
     *
     * @param node node id
     * @return type of {@code node}, or null if it has none
     */
    public NodeType get(int node) {
        return types.get(node);
    }

    /**
     * Returns the type of a node, if it is of a given class.
     *
     * @param node node id
     * @param type node type class
     * @return type of {@code node}, or null if it has none or it is not an instance of {@code type}
     * @param <T> node type
     */
    public <T extends NodeType> T get(int node, Class<T> type) {
        NodeType t = types.get(node);
        return type.isInstance(t) ? type.cast(t) : null;
    }

    /**
     * Updates the type of every node attached to the scene, parents before children.
     *
     * @param tpf time per frame
     */
    public void update(float tpf) {
        if (typed.isEmpty()) {
            return;
        }
        for (int node : scene.hierarchyOrdered()) {
            if (typed.get(node)) {
                types.get(node).update(tpf);
            }
        }
    }

    /**
     * Notifies the type of every node attached to the scene that {@code vp} is rendering
     * the scene, parents before children.
     *
     * @param cmd command buffer the viewport is recording into
     * @param vp viewport rendering the scene
     */
    public void render(CommandBuffer cmd, ViewPort vp) {
        if (typed.isEmpty()) {
            return;
        }
        for (int node : scene.hierarchyOrdered()) {
            if (typed.get(node)) {
                types.get(node).render(cmd, vp);
            }
        }
    }

    /**
     * Notifies the type of {@code node} that its world transform was recomputed.
     *
     * @param node node id
     */
    void onTransformChanged(int node) {
        NodeType t = types.get(node);
        if (t != null) t.onTransformChanged();
    }

    /**
     * Notifies the type of {@code node} that its world bounds were recomputed.
     *
     * @param node node id
     */
    void onBoundsChanged(int node) {
        NodeType t = types.get(node);
        if (t != null) t.onBoundsChanged();
    }

    @Override
    public void onParentChanged(int node, int oldParent) {
        NodeType t = types.get(node);
        if (t != null) t.onParentChanged(oldParent >= 0 ? oldParent : -1);
    }

    @Override
    public void onNodeAttached(int node) {
        NodeType t = types.get(node);
        if (t != null) t.onSceneAttached();
    }

    @Override
    public void onNodeDetached(int node) {
        NodeType t = types.get(node);
        if (t != null) t.onSceneDetached();
    }

    @Override
    public void onNodeDestroyed(int node) {
        NodeType t = types.get(node);
        if (t != null) {
            types.set(node, null);
            typed.clear(node);
            assigned.remove(t);
            t.onDestroyed();
        }
    }

}
