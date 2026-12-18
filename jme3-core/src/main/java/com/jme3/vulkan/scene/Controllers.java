package com.jme3.vulkan.scene;

import com.jme3.renderer.ViewPort;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.util.collections.DynamicObjectArray;

import java.util.*;

/**
 * Component storing the {@link Controller controllers} of each node in a scene.
 */
public class Controllers implements Component {

    private final Scene scene;
    private final DynamicObjectArray<List<Controller>> controllers = new DynamicObjectArray<>(64);
    private final Map<Controller, Integer> owners = new IdentityHashMap<>();
    private final BitSet controlled = new BitSet();

    protected Controllers(Scene scene) {
        this.scene = scene;
    }


    /**
     * Adds {@code controller} to {@code node}. Does nothing if {@code node} already has
     * {@code controller}.
     *
     * @param node node id
     * @param controller controller to add
     * @return true if {@code controller} was added
     * @throws IllegalStateException if {@code controller} already controls another node
     */
    public boolean add(int node, Controller controller) {
        Integer owner = owners.get(controller);
        if (owner != null) {
            if (owner == node) {
                return false;
            }
            throw new IllegalStateException("Controller already controls node " + owner + ".");
        }
        owners.put(controller, node);
        controllers.computeIfNull(node, () -> new ArrayList<>(2)).add(controller);
        controlled.set(node);
        controller.onAttached(scene.getNode(node));
        return true;
    }

    /**
     * Removes {@code controller} from {@code node}.
     *
     * @param node node id
     * @param controller controller to remove
     * @return true if {@code node} had {@code controller}
     */
    public boolean remove(int node, Controller controller) {
        Integer owner = owners.get(controller);
        if (owner == null || owner != node) {
            return false;
        }
        owners.remove(controller);
        List<Controller> list = controllers.get(node);
        list.remove(controller);
        if (list.isEmpty()) {
            controllers.set(node, null);
            controlled.clear(node);
        }
        controller.onDetached(scene.getNode(node));
        return true;
    }

    /**
     * Removes {@code controller} from whichever node it controls.
     *
     * @param controller controller to remove
     * @return true if {@code controller} controlled a node
     */
    public boolean remove(Controller controller) {
        Integer owner = owners.get(controller);
        return owner != null && remove(owner, controller);
    }

    /**
     * Removes all controllers from {@code node}.
     *
     * @param node node id
     */
    public void removeAll(int node) {
        List<Controller> list = controllers.get(node);
        if (list == null) {
            return;
        }
        controllers.set(node, null);
        controlled.clear(node);
        Node n = scene.getNode(node);
        for (Controller c : list) {
            owners.remove(c);
            c.onDetached(n);
        }
    }

    /**
     * Gets the node controlled by {@code controller}.
     *
     * @param controller controller
     * @return id of the controlled node, or a null id if {@code controller} controls no node
     */
    public int getNode(Controller controller) {
        Integer owner = owners.get(controller);
        return owner != null ? owner : -1;
    }

    /**
     * Gets the controllers of {@code node} in the order they were added.
     *
     * @param node node id
     * @return unmodifiable list of controllers
     */
    public List<Controller> get(int node) {
        List<Controller> list = controllers.get(node);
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
    public <T extends Controller> T get(int node, Class<T> type) {
        List<Controller> list = controllers.get(node);
        if (list != null) for (Controller c : list) {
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
            for (Controller c : controllers.get(node)) {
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
            List<Controller> list = controllers.get(node);
            for (int i = 0; i < list.size(); i++) {
                Controller c = list.get(i);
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
