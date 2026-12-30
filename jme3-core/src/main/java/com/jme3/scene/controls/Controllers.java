package com.jme3.scene.controls;

import com.jme3.camera.ViewPort;
import com.jme3.commands.CommandBuffer;
import com.jme3.scene.Component;
import com.jme3.scene.Node;
import com.jme3.scene.Scene;
import com.jme3.util.collections.DynamicObjectArray;

import java.util.*;

/**
 * Component storing the {@link Control controllers} of each node in a scene.
 */
public class Controllers implements Component {

    private final Scene scene;
    private final DynamicObjectArray<List<Control>> controllers = new DynamicObjectArray<>(64);
    private final Map<Control, Integer> owners = new IdentityHashMap<>();
    private final BitSet controlled = new BitSet();

    /**
     * Creates the component.
     *
     * @param scene scene the component belongs to
     */
    protected Controllers(Scene scene) {
        this.scene = scene;
    }


    /**
     * Adds {@code controller} to {@code node}. Does nothing if {@code node} already has
     * {@code controller}.
     *
     * @param node node id
     * @param control controller to add
     * @return true if {@code controller} was added
     * @throws IllegalStateException if {@code controller} already controls another node
     */
    public boolean add(int node, Control control) {
        Integer owner = owners.get(control);
        if (owner != null) {
            if (owner == node) {
                return false;
            }
            throw new IllegalStateException("Controller already controls node " + owner + ".");
        }
        owners.put(control, node);
        controllers.computeIfNull(node, () -> new ArrayList<>(2)).add(control);
        controlled.set(node);
        control.onAttached(scene.getNode(node));
        return true;
    }

    /**
     * Removes {@code controller} from {@code node}.
     *
     * @param node node id
     * @param control controller to remove
     * @return true if {@code node} had {@code controller}
     */
    public boolean remove(int node, Control control) {
        Integer owner = owners.get(control);
        if (owner == null || owner != node) {
            return false;
        }
        owners.remove(control);
        List<Control> list = controllers.get(node);
        list.remove(control);
        if (list.isEmpty()) {
            controllers.set(node, null);
            controlled.clear(node);
        }
        control.onDetached(scene.getNode(node));
        return true;
    }

    /**
     * Removes {@code controller} from whichever node it controls.
     *
     * @param control controller to remove
     * @return true if {@code controller} controlled a node
     */
    public boolean remove(Control control) {
        Integer owner = owners.get(control);
        return owner != null && remove(owner, control);
    }

    /**
     * Removes all controllers from {@code node}.
     *
     * @param node node id
     */
    public void removeAll(int node) {
        List<Control> list = controllers.get(node);
        if (list == null) {
            return;
        }
        controllers.set(node, null);
        controlled.clear(node);
        Node n = scene.getNode(node);
        for (Control c : list) {
            owners.remove(c);
            c.onDetached(n);
        }
    }

    /**
     * Gets the node controlled by {@code controller}.
     *
     * @param control controller
     * @return id of the controlled node, or a null id if {@code controller} controls no node
     */
    public int getNode(Control control) {
        Integer owner = owners.get(control);
        return owner != null ? owner : -1;
    }

    /**
     * Gets the controllers of {@code node} in the order they were added.
     *
     * @param node node id
     * @return unmodifiable list of controllers
     */
    public List<Control> get(int node) {
        List<Control> list = controllers.get(node);
        return list != null ? Collections.unmodifiableList(list) : Collections.emptyList();
    }

    /**
     * Gets the first controller of {@code node} that is an instance of {@code type}.
     *
     * @param node node id
     * @param type controller type
     * @return first matching controller, or null if none match
     * @param <T> controller type
     */
    public <T extends Control> T get(int node, Class<T> type) {
        List<Control> list = controllers.get(node);
        if (list != null) for (Control c : list) {
            if (type.isInstance(c)) {
                return type.cast(c);
            }
        }
        return null;
    }

    /**
     * Updates the controllers of every node attached to the scene. Parents are updated before
     * their children, and each node's controllers in the order they were added.
     *
     * @param tpf time per frame
     */
    public void update(float tpf) {
        if (controlled.isEmpty()) {
            return;
        }
        for (int node : scene.hierarchyOrdered()) {
            if (!controlled.get(node)) {
                continue;
            }
            Node n = scene.getNode(node);
            for (Control c : controllers.get(node)) {
                Integer owner = owners.get(c);
                if (owner != null && owner == node) {
                    c.update(n, tpf);
                }
            }
        }
    }

    /**
     * Notifies the controllers of every node attached to the scene that {@code vp} is
     * rendering the scene. Parents are notified before their children, and each node's
     * controllers in the order they were added.
     *
     * @param cmd command buffer the viewport is recording into
     * @param vp viewport rendering the scene
     */
    public void render(CommandBuffer cmd, ViewPort vp) {
        if (controlled.isEmpty()) {
            return;
        }
        for (int node : scene.hierarchyOrdered()) {
            if (!controlled.get(node)) {
                continue;
            }
            List<Control> list = controllers.get(node);
            for (int i = 0; i < list.size(); i++) {
                Control c = list.get(i);
                Integer owner = owners.get(c);
                if (owner != null && owner == node) {
                    c.render(cmd, vp);
                }
            }
        }
    }

    @Override
    public void onNodeDestroyed(int node) {
        removeAll(node);
    }

}
