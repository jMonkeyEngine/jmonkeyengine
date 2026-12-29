package com.jme3.scene;

import com.jme3.bounding.BoundingBox;
import com.jme3.collision.Collidable;
import com.jme3.collision.CollisionResults;
import com.jme3.light.Light;
import com.jme3.light.Lights;
import com.jme3.math.Matrix4f;
import com.jme3.math.Quaternion;
import com.jme3.math.Transform;
import com.jme3.math.Vector3f;
import com.jme3.camera.ViewPort;
import com.jme3.mesh.Mesh;
import com.jme3.scene.controls.Control;
import com.jme3.scene.controls.Controllers;
import com.jme3.util.collections.DynamicObjectArray;
import com.jme3.util.collections.IntList;
import com.jme3.commands.CommandBuffer;
import com.jme3.material.ShadingTechnique;
import com.jme3.scene.properties.Property;
import org.checkerframework.checker.nullness.qual.Nullable;

import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.util.*;
import java.util.function.Function;
import java.util.function.IntPredicate;
import java.util.function.Predicate;
import java.util.logging.Logger;
import java.util.stream.IntStream;

/**
 * A scene of spatials trees optimized for traversal and data retrieval.
 */
public class Scene implements Collidable, Iterable<Integer> {

    private static final Logger log = Logger.getLogger(Scene.class.getName());

    // fast-access node properties
    private static final int ORDER_INDEX = 0;   // type: hierarchy order index
    private static final int PARENT = 1;        // type: node index
    private static final int SIBLING = 2;       // type: node index
    private static final int FIRST_CHILD = 3;   // type: node index
    private static final int FLAGS = 4;         // misc boolean fields
    private static final int HINTS = 5;         // local cull hint, world cull hint, local bucket hint, world bucket hint (1 byte each)
    private static final int GEOMETRY = 6;      // type: geometric index
    private static final int UNUSED_NODE_INFO = 7;

    private static final int LOCAL_TRANSLATION_X = 0;
    private static final int LOCAL_TRANSLATION_Y = 1;
    private static final int LOCAL_TRANSLATION_Z = 2;
    private static final int LOCAL_ROTATION_X = 3;
    private static final int LOCAL_ROTATION_Y = 4;
    private static final int LOCAL_ROTATION_Z = 5;
    private static final int LOCAL_ROTATION_W = 6;
    private static final int LOCAL_SCALE_X = 7;
    private static final int LOCAL_SCALE_Y = 8;
    private static final int LOCAL_SCALE_Z = 9;
    private static final int WORLD_TRANSFORM = 10;
    private static final int WORLD_MATRIX = 20;
    private static final int BOUNDS_CENTER_X = 36;
    private static final int BOUNDS_CENTER_Y = 37;
    private static final int BOUNDS_CENTER_Z = 38;
    private static final int BOUNDS_EXTENT_X = 39;
    private static final int BOUNDS_EXTENT_Y = 40;
    private static final int BOUNDS_EXTENT_Z = 41;

    // refresh flags
    /** Node flag: ignore the parent's transform. */
    public static final int IGNORE_PARENT_TRANSFORM_BIT = 1;
    /** Node flag: ignore lights that are not attached to the node or its ancestors. */
    public static final int IGNORE_NONLOCAL_LIGHTS_BIT = 1 << 1;
    /** Node flag: ignore components inherited from the parent. */
    public static final int IGNORE_PARENT_COMPONENTS_BIT = 1 << 2;
    /** Node flag: the world transform needs refreshing. */
    public static final int TRANSFORM_REFRESH_BIT = 1 << 3;
    /** Node flag: the world bounds need refreshing. */
    public static final int BOUNDS_REFRESH_BIT = 1 << 4;
    /** Node flag: lights affecting the node need refreshing. */
    public static final int LIGHT_REFRESH_BIT = 1 << 5;         // only refresh lights with flag set
    /** Node flag: every light needs refreshing. */
    public static final int LIGHT_REFRESH_ALL_BIT = 1 << 6;     // refresh all lights
    /** Node flag: inherited components need refreshing. */
    public static final int COMPONENT_REFRESH_BIT = 1 << 7;
    private static final int CHILD_TRANSFORM_REFRESH_BIT = 1 << 8;
    private static final int CHILD_LIGHT_REFRESH_BIT = 1 << 9;
    private static final int CHILD_COMPONENT_REFRESH_BIT = 1 << 10;

    private static final int INFO_SIZE = 8;
    private static final int TRANSFORMS_SIZE = 42;

    private static final int NULL = -1;
    private static final int INHERIT = 0;

    private static final int HINT_MASK = 0xFF;
    private static final int LOCAL_CULL_HINT = 0;
    private static final int WORLD_CULL_HINT = 8;
    private static final int LOCAL_BUCKET_HINT = 16;
    private static final int WORLD_BUCKET_HINT = 24;

    private static final byte INHERIT_OFF = 0;
    private static final byte INHERIT_PULL = 1;
    private static final byte INHERIT_PUSH = 2;
    private static final byte INHERIT_OFF_IGNORE_PARENT = 3;
    private static final byte INHERIT_PUSH_IGNORE_PARENT = 4;

    private static final Map<Class<? extends Component>, Function<Scene, ? extends Component>> componentFactories = new HashMap<>();

    /**
     * Registers how scenes create a component type on demand.
     *
     * @param type component type
     * @param factory creates the component for a scene
     */
    public static void addComponentFactory(Class<? extends Component> type, Function<Scene, Component> factory) {
        componentFactories.put(type, factory);
    }

    private static int info(int node) {
        return node * INFO_SIZE;
    }

    private static int transforms(int node) {
        return node * TRANSFORMS_SIZE;
    }

    private static int localTransform(int node) {
        return transforms(node);
    }

    private static int worldTransform(int node) {
        return node * TRANSFORMS_SIZE + WORLD_TRANSFORM;
    }

    private static int worldMatrix(int node) {
        return node * TRANSFORMS_SIZE + WORLD_MATRIX;
    }

    private static int localTranslation(int node) {
        return transforms(node);
    }

    private static int localRotation(int node) {
        return node * TRANSFORMS_SIZE + LOCAL_ROTATION_X;
    }

    private static int localScale(int node) {
        return node * TRANSFORMS_SIZE + LOCAL_SCALE_X;
    }

    private static int worldTranslation(int node) {
        return node * TRANSFORMS_SIZE + WORLD_TRANSFORM + Transform.TRANSLATION_X;
    }

    private static int worldRotation(int node) {
        return node * TRANSFORMS_SIZE + WORLD_TRANSFORM + Transform.ROTATION_X;
    }

    private static int worldScale(int node) {
        return node * TRANSFORMS_SIZE + WORLD_TRANSFORM + Transform.SCALE_X;
    }

    private static int worldBounds(int node) {
        return node * TRANSFORMS_SIZE + BOUNDS_CENTER_X;
    }

    private int[] nodeInfo, hierarchyOrder;
    private float[] transforms;     // local transform, world transform, world bounds
    private final Map<Class<? extends Component>, Component> components = new HashMap<>();
    private final List<Component> componentList = new ArrayList<>(); // iterated by index, so components may be created during notifications
    private final Map<Class<? extends ShadingTechnique>, ShadingTechnique> techniques = new HashMap<>();
    private final Map<String, Tag> tags = new HashMap<>();
    private MeshType meshes; // cached, since meshes are looked up per node while rendering
    private Controllers controllers;
    private final IntList subtreeUpdateOrder = new IntList(); // reused by updateStates(int)
    private NodeTypes nodeTypes;

    private final BitSet usedOrderSlots = new BitSet();
    private final BitSet usedNodeSlots = new BitSet();

    /**
     * Creates a scene.
     */
    public Scene() {
        this(512, 256, 64);
    }

    /**
     * Creates a scene.
     *
     * @param nodeCapacity initial number of nodes
     * @param geometryCapacity initial number of geometric nodes
     * @param lightCapacity initial number of lights
     */
    public Scene(int nodeCapacity, int geometryCapacity, int lightCapacity) {
        assert nodeCapacity > 0 && geometryCapacity > 0 && lightCapacity > 0 : "Capacity must be positive.";
        nodeInfo = new int[nodeCapacity * INFO_SIZE];
        transforms = new float[nodeCapacity * TRANSFORMS_SIZE];
        hierarchyOrder = new int[nodeCapacity];
    }

    @Override
    public Iterator<Integer> iterator() {
        return new OrderedSceneIterator();
    }

    private static int[] grow(int[] array) {
        int[] temp = new int[array.length << 1];
        System.arraycopy(array, 0, temp, 0, array.length);
        return temp;
    }

    /**
     * Gets the index of {@code node} within the scene. Children always have a higher
     * index than their parent. Nodes that are not attached to the scene have a null
     * scene order index.
     *
     * @param nodeId node id
     * @return scene order index
     */
    public int getHierarchyOrderIndex(int nodeId) {
        return nodeInfo[nodeId * INFO_SIZE];
    }

    /**
     * Gets the node described by {@code orderIndex} as a scene order index, or null.
     *
     * @param index scene order index
     * @return node at {@code orderIndex}, or null if no node exists at that point
     */
    public int getNodeAtHierarchyOrderIndex(int index) {
        if (usedOrderSlots.get(index)) return hierarchyOrder[index];
        else return NULL;
    }

    /**
     * Gets the parent of {@code node}, or a null id.
     *
     * @param node node id
     * @return parent id, or null if {@code node} has no parent
     */
    public int getParentId(int node) {
        return nodeInfo[node * INFO_SIZE + PARENT];
    }

    /**
     * Gets the id of the next sibling in line from {@code node}, or a null id.
     *
     * @param node node id
     * @return next sibling id, or null if there is no sibling next
     */
    public int getSiblingId(int node) {
        return nodeInfo[node * INFO_SIZE + SIBLING];
    }

    /**
     * Gets the first child of {@code node}, or a null id.
     *
     * @param node node id
     * @return first child id, or null if {@code node} has no children
     */
    public int getFirstChildId(int node) {
        return nodeInfo[node * INFO_SIZE + FIRST_CHILD];
    }

    /**
     * Gets the flag bit mask of {@code node}.
     *
     * @param node node
     * @return flags
     */
    public int getFlags(int node) {
        return nodeInfo[node * INFO_SIZE + FLAGS];
    }

    /**
     * Returns the cull hint set on a node.
     *
     * @param node node id
     * @return ordinal of the local {@link CullHint}
     */
    public int getLocalCullHint(int node) {
        return nodeInfo[node * INFO_SIZE + HINTS] & HINT_MASK;
    }

    /**
     * Returns the cull hint in effect on a node, after inheritance.
     *
     * @param node node id
     * @return ordinal of the world {@link CullHint}
     */
    public int getWorldCullHint(int node) {
        return (nodeInfo[node * INFO_SIZE + HINTS] >> WORLD_CULL_HINT) & HINT_MASK;
    }

    /**
     * Returns the geometric index of a node.
     *
     * @param node node id
     * @return geometric index, or negative if the node is not geometric
     */
    public int getGeometricId(int node) {
        return nodeInfo[node * INFO_SIZE + GEOMETRY];
    }

    /**
     * Tests whether a node ignores its parent's transform.
     *
     * @param node node id
     * @return true if ignored
     */
    public boolean isIgnoreParentTransform(int node) {
        return (nodeInfo[node * INFO_SIZE + FLAGS] & IGNORE_PARENT_TRANSFORM_BIT) != 0;
    }

    /**
     * Tests whether a node ignores non-local lights.
     *
     * @param node node id
     * @return true if ignored
     */
    public boolean isIgnoreNonLocalLights(int node) {
        return (nodeInfo[node * INFO_SIZE + FLAGS] & IGNORE_NONLOCAL_LIGHTS_BIT) != 0;
    }

    /**
     * Returns true if {@code node} is attached to the scene. A node is
     * attached if it is a scene root or is a descendent of a scene root.
     *
     * @param node node id
     * @return true if {@code node} is attached
     */
    public boolean isAttached(int node) {
        return nodeInfo[node * INFO_SIZE] >= 0;
    }

    /**
     * Returns true if {@code node} is a scene root.
     *
     * @param node node id
     * @return true if {@code node} is a scene root
     */
    public boolean isRoot(int node) {
        return nodeInfo[node * INFO_SIZE] >= 0 && nodeInfo[node * INFO_SIZE + PARENT] < 0;
    }

    /**
     * Returns true if {@code node} is a child of another node.
     *
     * @param node node id
     * @return true if {@code node} is a child
     */
    public boolean isChild(int node) {
        return nodeInfo[node * INFO_SIZE + PARENT] >= 0;
    }

    /**
     * Returns true if {@code node} has at least one child.
     *
     * @param node node id
     * @return true if {@code node} has a child
     */
    public boolean hasChildren(int node) {
        return nodeInfo[node * INFO_SIZE + FIRST_CHILD] >= 0;
    }

    /**
     * Tests whether a node has a parent.
     *
     * @param node node id
     * @return true if it has a parent
     */
    public boolean hasParent(int node) {
        return nodeInfo[node * INFO_SIZE + PARENT] >= 0;
    }

    /**
     * Tests whether a node is geometric.
     *
     * @param node node id
     * @return true if geometric
     */
    public boolean isGeometric(int node) {
        return nodeInfo[node * INFO_SIZE + GEOMETRY] >= 0;
    }

    /**
     * Returns the local translation of a node.
     *
     * @param node node id
     * @param store vector to store the result in, or null for a new one
     * @return the translation
     */
    public Vector3f getLocalTranslation(int node, @Nullable Vector3f store) {
        return Vector3f.extract(transforms, localTranslation(node), store);
    }

    /**
     * Returns the local rotation of a node.
     *
     * @param node node id
     * @param store quaternion to store the result in, or null for a new one
     * @return the rotation
     */
    public Quaternion getLocalRotation(int node, @Nullable Quaternion store) {
        return Quaternion.extract(transforms, localRotation(node), store);
    }

    /**
     * Returns the local scale of a node.
     *
     * @param node node id
     * @param store vector to store the result in, or null for a new one
     * @return the scale
     */
    public Vector3f getLocalScale(int node, @Nullable Vector3f store) {
        return Vector3f.extract(transforms, localScale(node), store);
    }

    /**
     * Returns the local transform of a node.
     *
     * @param node node id
     * @param store transform to store the result in, or null for a new one
     * @return the transform
     */
    public Transform getLocalTransform(int node, @Nullable Transform store) {
        return Transform.extract(transforms, localTransform(node), store);
    }

    /**
     * Returns the world translation of a node.
     *
     * @param node node id
     * @param store vector to store the result in, or null for a new one
     * @return the translation
     */
    public Vector3f getWorldTranslation(int node, @Nullable Vector3f store) {
        return Vector3f.extract(transforms, worldTranslation(node), store);
    }

    /**
     * Returns the world rotation of a node.
     *
     * @param node node id
     * @param store quaternion to store the result in, or null for a new one
     * @return the rotation
     */
    public Quaternion getWorldRotation(int node, @Nullable Quaternion store) {
        return Quaternion.extract(transforms, worldRotation(node), store);
    }

    /**
     * Returns the world scale of a node.
     *
     * @param node node id
     * @param store vector to store the result in, or null for a new one
     * @return the scale
     */
    public Vector3f getWorldScale(int node, @Nullable Vector3f store) {
        return Vector3f.extract(transforms, worldScale(node), store);
    }

    /**
     * Returns the world transform of a node.
     *
     * @param node node id
     * @param store transform to store the result in, or null for a new one
     * @return the transform
     */
    public Transform getWorldTransform(int node, @Nullable Transform store) {
        return Transform.extract(transforms, worldTransform(node), store);
    }

    /**
     * Returns the world bounds of a node.
     *
     * @param node node id
     * @param store box to store the result in, or null for a new one
     * @return the bounds
     */
    public BoundingBox getWorldBounds(int node, @Nullable BoundingBox store) {
        return BoundingBox.extractLiteral(transforms, worldBounds(node), store);
    }

    /**
     * Returns the world matrix of a node.
     *
     * @param node node id
     * @param store matrix to store the result in, or null for a new one
     * @return the matrix
     */
    public Matrix4f getWorldMatrix(int node, @Nullable Matrix4f store) {
        return Matrix4f.extract(transforms, worldMatrix(node), store);
    }

    /**
     * Returns true if {@code id} is a null id or index.
     *
     * @param id id to test
     * @return true if {@code id} is null
     */
    public static boolean isNull(int id) {
        return id < 0;
    }

    private void setHierarchyOrderIndex(int node, int index) {
        nodeInfo[node * INFO_SIZE] = index;
    }

    private void setParentId(int node, int parent) {
        nodeInfo[node * INFO_SIZE + PARENT] = parent;
    }

    private void setSiblingId(int node, int sibling) {
        nodeInfo[node * INFO_SIZE + SIBLING] = sibling;
    }

    private void setFirstChildId(int node, int firstChild) {
        nodeInfo[node * INFO_SIZE + FIRST_CHILD] = firstChild;
    }

    private void setGeometricId(int node, int geometricId) {
        nodeInfo[node * INFO_SIZE + GEOMETRY] = geometricId;
    }

    private void setFlags(int node, int flags) {
        nodeInfo[node * INFO_SIZE + FLAGS] = flags;
    }

    /**
     * Sets flags of a node, keeping the flags already set.
     *
     * @param node node id
     * @param flags flags to set
     */
    public void addFlags(int node, int flags) {
        nodeInfo[node * INFO_SIZE + FLAGS] |= flags;
    }

    private int createNodeId() {
        int id = usedNodeSlots.nextClearBit(0);
        usedNodeSlots.set(id);
        int index = id * INFO_SIZE;
        if (index + INFO_SIZE > nodeInfo.length) {
            nodeInfo = grow(nodeInfo);
        }
        while (transforms(id + 1) > transforms.length) {
            transforms = Arrays.copyOf(transforms, transforms.length << 1);
        }
        // a slot may be reused from a destroyed node, and an unset transform would have zero
        // scale and a zero rotation, so every new node starts at the identity transform
        Transform.inject(transforms, localTransform(id), Transform.IDENTITY);
        setHierarchyOrderIndex(id, NULL); // not attached to a root node
        nodeInfo[index + PARENT] = NULL;
        nodeInfo[index + SIBLING] = NULL;
        nodeInfo[index + FIRST_CHILD] = NULL;
        nodeInfo[index + FLAGS] = TRANSFORM_REFRESH_BIT | BOUNDS_REFRESH_BIT | LIGHT_REFRESH_ALL_BIT;
        nodeInfo[index + HINTS] = 0;
        nodeInfo[index + GEOMETRY] = NULL;
        return id;
    }

    /**
     * Creates a new blank node that is not attached to the scene.
     *
     * @return id of created node
     */
    public Node createNode() {
        return new Node(this, createNodeId());
    }

    /**
     * Creates a new node that is not attached to the scene, and assigns {@code type} to it.
     *
     * @param type type of the node
     * @param <T> node type class
     * @return created node
     * @see #setNodeType(int, NodeType)
     */
    public <T extends NodeType> T createNode(T type) {
        Node node = createNode();
        setNodeType(node.getId(), type);
        return type;
    }

    /**
     * Creates a node and makes it a root.
     *
     * @return handle to the node
     */
    public Node createRootNode() {
        Node n = createNode();
        n.makeRoot();
        return n;
    }

    /**
     * Tests whether a node id is in use.
     *
     * @param node node id
     * @return true if the node exists
     */
    public boolean nodeExists(int node) {
        return usedNodeSlots.get(node);
    }

    /**
     * Returns a handle to a node.
     *
     * @param id node id
     * @return handle
     */
    public Node getNode(int id) {
        return new Node(this, id);
    }

    /**
     * Destroys {@code node}. All children of {@code node} are detached from {@code node}
     * and the scene but are not destroyed.
     *
     * @param node id of node to destroy
     */
    public void destroyNode(int node) {
        detach(node);
        for (Component component : componentList) {
            component.onNodeDestroyed(node);
        }
        for (int i = getFirstChildId(node); i >= 0;) {
            int next = getSiblingId(i);
            setParentId(i, NULL);
            setSiblingId(i, NULL);
            setFlags(i, TRANSFORM_REFRESH_BIT | BOUNDS_REFRESH_BIT | LIGHT_REFRESH_ALL_BIT);
            notifyParentChanged(i, node);
            i = next;
        }
        setFirstChildId(node, NULL);
    }

    /**
     * Destroys {@code node} and all descendents of {@code node}.
     *
     * @param node id of tree source node
     */
    public void destroyTree(int node) {
        detach(node);
        for (int i : depthFirst(node)) {
            for (Component component : componentList) {
                component.onNodeDestroyed(i);
            }
            usedNodeSlots.clear(i);
            clearAllTags(i);
        }
    }

    /**
     * Forms a parent-child relationship between {@code parent} and {@code child}, if
     * it does not already exist.
     *
     * @param parent id of node to attach to
     * @param child id of node to be attached
     * @return true if the relationship was formed, false if it already existed
     */
    public boolean attachChild(int parent, int child) {
        int oldParent = getParentId(child);
        if (oldParent == parent) {
            return false;
        }
        boolean wasAttached = isAttached(child);
        unlinkFromParent(child);
        int firstChild = getFirstChildId(parent);
        if (firstChild >= 0) {
            setSiblingId(child, firstChild);
        }
        setFirstChildId(parent, child);
        setParentId(child, parent);
        nodeInfo[child * INFO_SIZE + FLAGS] |= TRANSFORM_REFRESH_BIT | LIGHT_REFRESH_ALL_BIT;
        nodeInfo[parent * INFO_SIZE + FLAGS] |= BOUNDS_REFRESH_BIT;
        notifyParentChanged(child, oldParent);
        boolean attached = isAttached(parent);
        if (wasAttached && attached) {
            // moved within the scene: reorder silently, since attachment did not change
            releaseOrderSlots(child, false);
            assignOrderSlots(child, false);
        } else if (wasAttached) {
            releaseOrderSlots(child, true);
        } else if (attached) {
            assignOrderSlots(child, true);
        }
        return true;
    }

    /**
     * Attaches {@code node} to the scene as a root, detaching it from its parent if it has one.
     *
     * @param node id of node to attach
     * @return true if {@code node} was not already a scene root
     */
    public boolean makeRoot(int node) {
        boolean changed = detachChildToRoot(node);
        if (!isAttached(node)) {
            addFlags(node, LIGHT_REFRESH_BIT);
            assignOrderSlots(node, true);
            changed = true;
        }
        return changed;
    }

    /**
     * Removes the parent-child connection of {@code child}. If {@code child} was a child
     * of an attached node, {@code child} becomes a scene root. If {@code child} was not a child
     * of another node, this method does not make {@code child} a scene root.
     *
     * @param child id of node to detach
     * @return true if {@code child} was detached from a parent
     */
    public boolean detachChildToRoot(int child) {
        int parent = unlinkFromParent(child);
        if (parent < 0) {
            return false;
        }
        notifyParentChanged(child, parent);
        return true;
    }

    /**
     * Detaches {@code node} from its parent and the scene.
     *
     * @param node id of node to detach
     */
    public void detach(int node) {
        int parent = unlinkFromParent(node);
        if (parent >= 0) {
            notifyParentChanged(node, parent);
        }
        if (isAttached(node)) {
            releaseOrderSlots(node, true);
        }
    }

    /**
     * Detaches all children of {@code parent} from {@code parent} and the scene.
     *
     * @param parent id of parent node
     */
    public void detachAllChildren(int parent) {
        for (int i = getFirstChildId(parent); i >= 0;) {
            int next = getSiblingId(i);
            setParentId(i, NULL);
            setSiblingId(i, NULL);
            addFlags(i, TRANSFORM_REFRESH_BIT | LIGHT_REFRESH_BIT);
            notifyParentChanged(i, parent);
            if (isAttached(i)) {
                releaseOrderSlots(i, true);
            }
            i = next;
        }
        setFirstChildId(parent, NULL);
        addFlags(parent, BOUNDS_REFRESH_BIT);
    }

    /**
     * Removes {@code child} from its parent's child list without notifying components.
     *
     * @param child id of node to unlink
     * @return id of the former parent, or a null id if {@code child} had no parent
     */
    private int unlinkFromParent(int child) {
        int childInfo = child * INFO_SIZE;
        int parent = nodeInfo[childInfo + PARENT];
        if (parent < 0) {
            return NULL;
        }
        int parentInfo = parent * INFO_SIZE;
        int prev = nodeInfo[parentInfo + FIRST_CHILD] * INFO_SIZE;
        if (childInfo == prev) {
            nodeInfo[parentInfo + FIRST_CHILD] = nodeInfo[prev + SIBLING];
        } else for (int i = nodeInfo[prev + SIBLING] * INFO_SIZE; i >= 0; prev = i, i = nodeInfo[i + SIBLING] * INFO_SIZE) {
            if (childInfo == i) {
                nodeInfo[prev + SIBLING] = nodeInfo[i + SIBLING];
                break;
            }
        }
        nodeInfo[childInfo + PARENT] = NULL;
        nodeInfo[childInfo + SIBLING] = NULL;
        nodeInfo[childInfo + FLAGS] |= TRANSFORM_REFRESH_BIT | LIGHT_REFRESH_BIT;
        nodeInfo[parentInfo + FLAGS] |= BOUNDS_REFRESH_BIT;
        return parent;
    }

    /**
     * Gives {@code node} and its descendents hierarchy order slots, attaching them to the scene.
     * Each node is placed after its parent if its parent is attached. Nodes that are already
     * attached, along with their descendents, are skipped.
     *
     * @param node id of subtree root
     * @param notify true to notify components of each newly attached node
     */
    private void assignOrderSlots(int node, boolean notify) {
        DepthFirstIterator it = depthFirst(node);
        for (int i : it) {
            if (isAttached(i)) {
                // attached by a component notified earlier in this traversal
                it.skipChildren();
                continue;
            }
            int parent = getParentId(i);
            int index = usedOrderSlots.nextClearBit(parent >= 0 && isAttached(parent) ? getHierarchyOrderIndex(parent) + 1 : 0);
            usedOrderSlots.set(index);
            setHierarchyOrderIndex(i, index);
            while (index >= hierarchyOrder.length) {
                hierarchyOrder = grow(hierarchyOrder);
            }
            hierarchyOrder[index] = i;
            if (notify) for (Component component : componentList) {
                component.onNodeAttached(i);
            }
        }
    }

    /**
     * Releases the hierarchy order slots of {@code node} and its descendents, detaching them
     * from the scene. Nodes that are already detached, along with their descendents, are skipped.
     *
     * @param node id of subtree root
     * @param notify true to notify components of each detached node
     */
    private void releaseOrderSlots(int node, boolean notify) {
        DepthFirstIterator it = depthFirst(node);
        for (int i : it) {
            if (!isAttached(i)) {
                // detached by a component notified earlier in this traversal
                it.skipChildren();
                continue;
            }
            usedOrderSlots.clear(getHierarchyOrderIndex(i));
            setHierarchyOrderIndex(i, NULL); // not attached to a root node
            if (notify) for (Component component : componentList) {
                component.onNodeDetached(i);
            }
        }
    }

    private void notifyParentChanged(int node, int oldParent) {
        for (Component component : componentList) {
            component.onParentChanged(node, oldParent);
        }
    }

    /**
     * Forces {@code node} to recompute transforms.
     *
     * @param node node to force
     */
    public void forceTransformRefresh(int node) {
        nodeInfo[node * INFO_SIZE + FLAGS] |= TRANSFORM_REFRESH_BIT;
    }

    /**
     * Forces {@code node} to recompute bounds.
     *
     * @param node node to force
     */
    public void forceBoundsRefresh(int node) {
        nodeInfo[node * INFO_SIZE + FLAGS] |= BOUNDS_REFRESH_BIT;
    }

    /**
     * Forces {@code node} to recompute lights.
     *
     * @param node nodes
     */
    public void forceLightRefresh(int node) {
        nodeInfo[node * INFO_SIZE + FLAGS] |= LIGHT_REFRESH_BIT;
    }

    /**
     * Sets the cull hint of a node.
     *
     * @param node node id
     * @param hint cull hint
     */
    public void setCullHint(int node, CullHint hint) {
        setCullHint(node, hint.ordinal());
    }

    private void setCullHint(int node, int hint) {
        nodeInfo[node * INFO_SIZE + HINTS] = (nodeInfo[node * INFO_SIZE + HINTS] & HINT_MASK) | hint;
    }

    private void setWorldCullHint(int node, int hint) {
        nodeInfo[node * INFO_SIZE + HINTS] = (nodeInfo[node * INFO_SIZE + HINTS] & (HINT_MASK << WORLD_CULL_HINT)) | (hint << WORLD_CULL_HINT);
    }

    /**
     * Sets the local translation of a node.
     *
     * @param node node id
     * @param translation translation
     */
    public void setTranslation(int node, Vector3f translation) {
        Vector3f.inject(transforms, localTranslation(node), translation);
        addFlags(node, TRANSFORM_REFRESH_BIT);
    }

    /**
     * Sets the local translation of a node.
     *
     * @param node node id
     * @param x x translation
     * @param y y translation
     * @param z z translation
     */
    public void setTranslation(int node, float x, float y, float z) {
        Vector3f.inject(transforms, localTranslation(node), x, y, z);
        addFlags(node, TRANSFORM_REFRESH_BIT);
    }

    /**
     * Moves a node by a translation.
     *
     * @param node node id
     * @param translation translation to add
     */
    public void move(int node, Vector3f translation) {
        Vector3f.add(transforms, localTranslation(node), transforms, localTranslation(node), translation);
        addFlags(node, TRANSFORM_REFRESH_BIT);
    }

    /**
     * Moves a node by a translation.
     *
     * @param node node id
     * @param x x to add
     * @param y y to add
     * @param z z to add
     */
    public void move(int node, float x, float y, float z) {
        Vector3f.add(transforms, localTranslation(node), transforms, localTranslation(node), x, y, z);
        addFlags(node, TRANSFORM_REFRESH_BIT);
    }

    /**
     * Sets the local rotation of a node.
     *
     * @param node node id
     * @param rotation rotation
     */
    public void setRotation(int node, Quaternion rotation) {
        Quaternion.inject(transforms, localRotation(node), rotation);
        addFlags(node, TRANSFORM_REFRESH_BIT);
    }

    /**
     * Rotates a node.
     *
     * @param node node id
     * @param rotation rotation to apply
     */
    public void rotate(int node, Quaternion rotation) {
        Quaternion.multQuat(transforms, localRotation(node), transforms, localRotation(node), rotation);
        addFlags(node, TRANSFORM_REFRESH_BIT);
    }

    /**
     * Sets the local scale of a node.
     *
     * @param node node id
     * @param scale scale
     */
    public void setScale(int node, Vector3f scale) {
        Vector3f.inject(transforms, localScale(node), scale);
        addFlags(node, TRANSFORM_REFRESH_BIT);
    }

    /**
     * Sets the local scale of a node.
     *
     * @param node node id
     * @param x x scale
     * @param y y scale
     * @param z z scale
     */
    public void setScale(int node, float x, float y, float z) {
        Vector3f.inject(transforms, localScale(node), x, y, z);
        addFlags(node, TRANSFORM_REFRESH_BIT);
    }

    /**
     * Sets the local scale of a node uniformly.
     *
     * @param node node id
     * @param scale scale on every axis
     */
    public void setScale(int node, float scale) {
        Vector3f.inject(transforms, localScale(node), scale, scale, scale);
        addFlags(node, TRANSFORM_REFRESH_BIT);
    }

    /**
     * Multiplies the local scale of a node.
     *
     * @param node node id
     * @param scale factors
     */
    public void scale(int node, Vector3f scale) {
        Vector3f.mult(transforms, localScale(node), transforms, localScale(node), scale);
        addFlags(node, TRANSFORM_REFRESH_BIT);
    }

    /**
     * Multiplies the local scale of a node.
     *
     * @param node node id
     * @param x x factor
     * @param y y factor
     * @param z z factor
     */
    public void scale(int node, float x, float y, float z) {
        Vector3f.mult(transforms, localScale(node), transforms, localScale(node), x, y, z);
        addFlags(node, TRANSFORM_REFRESH_BIT);
    }

    /**
     * Multiplies the local scale of a node uniformly.
     *
     * @param node node id
     * @param scalar factor
     */
    public void scale(int node, float scalar) {
        Vector3f.mult(transforms, localScale(node), transforms, localScale(node), scalar);
        addFlags(node, TRANSFORM_REFRESH_BIT);
    }

    /**
     * Sets the local transform of a node.
     *
     * @param node node id
     * @param transform transform
     */
    public void setTransform(int node, Transform transform) {
        Transform.inject(transforms, localTransform(node), transform);
    }

    /**
     * Sets {@code node} to ignore the transform of its parent when computing transforms.
     *
     * @param node node to set
     * @param ignore true to ignore, false to incorporate
     */
    public void setIgnoreParentTransform(int node, boolean ignore) {
        int flags = getFlags(node);
        if (ignore) {
            flags |= IGNORE_PARENT_TRANSFORM_BIT;
        } else {
            flags &= ~IGNORE_PARENT_TRANSFORM_BIT;
        }
        setFlags(node, flags | TRANSFORM_REFRESH_BIT);
    }

    /**
     * Sets {@code node} to ignore global lights and lights from its parent.
     *
     * @param node node to set
     * @param ignore true to ignore, false to incorporate
     */
    public void setIgnoreNonLocalLights(int node, boolean ignore) {
        int flags = getFlags(node);
        if (ignore) {
            flags |= IGNORE_NONLOCAL_LIGHTS_BIT;
        } else {
            flags &= ~IGNORE_NONLOCAL_LIGHTS_BIT;
        }
        setFlags(node, flags | LIGHT_REFRESH_ALL_BIT);
    }

    /**
     * Updates node states that are interdependent on states in other related nodes.
     */
    public void updateStates() {
        for (int i = usedOrderSlots.nextSetBit(0); i >= 0; i = usedOrderSlots.nextSetBit(i + 1)) {
            int n = hierarchyOrder[i];
            updateTransform(n);
            updateCullHint(n);
        }
        for (int i = usedOrderSlots.previousSetBit(Integer.MAX_VALUE); i >= 0; i = usedOrderSlots.previousSetBit(i - 1)) {
            updateWorldBounds(hierarchyOrder[i]);
        }
    }

    /**
     * Updates the states of {@code node} and its descendants, and the world bounds of its
     * ancestors, so that changes made to {@code node} since the last {@link #updateStates()}
     * are visible without updating the whole scene, e.g. to a controller changing its node
     * while the scene is being rendered. The ancestors' own transforms and hints must already
     * be up to date.
     *
     * @param node node id
     */
    public void updateStates(int node) {
        subtreeUpdateOrder.clear();
        for (int i : depthFirst(node)) {
            updateTransform(i);
            updateCullHint(i);
            subtreeUpdateOrder.add(i);
        }
        // a descendant always follows its ancestors depth first, so in reverse children come first
        for (int i = subtreeUpdateOrder.size() - 1; i >= 0; i--) {
            updateWorldBounds(subtreeUpdateOrder.get(i));
        }
        for (int p = getParentId(node); p >= 0; p = getParentId(p)) {
            updateWorldBounds(p);
        }
    }

    private void updateTransform(int id) {
        int flags = getFlags(id);
        int parent = getParentId(id);
        if ((flags & TRANSFORM_REFRESH_BIT) != 0 || (parent >= 0 && (getFlags(parent) & CHILD_TRANSFORM_REFRESH_BIT) != 0)) {
            if (parent >= 0 && (flags & IGNORE_PARENT_TRANSFORM_BIT) == 0) {
                Transform.combineWithParent(
                        transforms, worldTransform(parent),
                        transforms, localTransform(id),
                        transforms, worldTransform(id));
            } else {
                Transform.copy(transforms, localTransform(id), transforms, worldTransform(id));
            }
            Transform.matrix(transforms, worldTransform(id), transforms, worldMatrix(id));
            if (isGeometric(id)) {
                flags |= BOUNDS_REFRESH_BIT;
            }
            flags &= ~TRANSFORM_REFRESH_BIT;
            flags |= CHILD_TRANSFORM_REFRESH_BIT;
            if (nodeTypes != null) {
                nodeTypes.onTransformChanged(id);
            }
        } else {
            flags &= ~CHILD_TRANSFORM_REFRESH_BIT;
        }
        setFlags(id, flags);
    }

    private void updateCullHint(int id) {
        int parent = getParentId(id);
        int localCull = getLocalCullHint(id);
        if (localCull == 0 && parent >= 0) {
            setWorldCullHint(id, getWorldCullHint(parent));
        } else {
            setWorldCullHint(id, localCull);
        }
    }

    private void updateWorldBounds(int id) {
        int flags = getFlags(id);
        if ((flags & BOUNDS_REFRESH_BIT) != 0) {
            BoundingBox.makeNull(transforms, worldBounds(id)); // merging with a null box will just copy the non-null box
            Mesh mesh = getMesh(id);
            if (mesh != null) {
                BoundingBox.inject(transforms, worldBounds(id), mesh.getBounds());
                BoundingBox.transform(transforms, worldTransform(id), transforms, worldBounds(id), transforms, worldBounds(id));
            }
            for (int c : children(id)) {
                BoundingBox.merge(transforms, worldBounds(c), transforms, worldBounds(id), transforms, worldBounds(id));
            }
            int parent = getParentId(id);
            if (parent >= 0) {
                addFlags(parent, BOUNDS_REFRESH_BIT);
            }
            flags &= ~BOUNDS_REFRESH_BIT;
            flags |= LIGHT_REFRESH_ALL_BIT; // bound changed, recompute culling for all lights
            if (nodeTypes != null) {
                nodeTypes.onBoundsChanged(id);
            }
        }
        setFlags(id, flags);
    }

    /**
     * Copies every node of another scene into this one, with its hierarchy, transforms, flags, tags
     * and components.
     *
     * @param scene scene to copy from
     */
    public void merge(Scene scene) {
        int[] map = new int[scene.usedNodeSlots.previousSetBit(Integer.MAX_VALUE) + 1];
        for (int src : scene) {
            int dst = createNodeId();
            map[src] = dst;
            System.arraycopy(scene.transforms, worldTransform(src), transforms, worldTransform(dst), TRANSFORMS_SIZE);
            setFlags(dst, scene.getFlags(src));
            nodeInfo[dst * INFO_SIZE + HINTS] = scene.nodeInfo[src * INFO_SIZE + HINTS];
            int parent = scene.getParentId(src);
            if (parent >= 0) {
                parent = map[parent];
                nodeInfo[dst * INFO_SIZE + PARENT] = parent;
                setSiblingId(dst, getFirstChildId(parent));
                setFirstChildId(parent, dst);
            }
            for (Map.Entry<String, Tag> e : scene.tags.entrySet()) {
                if (e.getValue().taggedNodes.get(src)) {
                    setTag(e.getKey(), dst);
                }
            }
        }
        for (Class<? extends Component> c : scene.components.keySet()) {
            getComponent(c).merge(scene, map);
        }
    }

    /**
     * Gets a component, creating it with its registered factory if this scene lacks it.
     *
     * @param <T> component type
     * @param type component type
     * @return the component
     */
    public <T extends Component> T getComponent(Class<T> type) {
        return getComponent(type, null);
    }

    /**
     * Gets {@code node}'s value for the property type {@code type}, or {@code defaultValue}
     * if {@code node} has no value for it (it was never set, or was cleared).
     *
     * @param type property component type
     * @param node node id
     * @param defaultValue value to return if {@code node} has no value for {@code type}
     * @return {@code node}'s value for {@code type}, or {@code defaultValue}
     * @param <T> property value type
     */
    public <T> T getProperty(Class<? extends Property<T>> type, int node, T defaultValue) {
        Property<T> property = getComponent(type);
        return property == null || property.isNull(node) ? defaultValue : property.get(node);
    }

    /**
     * Gets a property of a node.
     *
     * @param <T> type of the property value
     * @param type property type
     * @param node node id
     * @return value of the property
     */
    public <T> T getProperty(Class<? extends Property<T>> type, int node) {
        return getProperty(type, node, null);
    }

    /**
     * Tests whether a node has a non-null value of a property.
     *
     * @param type property type
     * @param node node id
     * @return true if the node has the property
     */
    public boolean hasProperty(Class<? extends Property> type, int node) {
        Property property = getComponent(type);
        return property != null && !property.isNull(node);
    }

    /**
     * Gets the mesh {@code node} renders: its own mesh, or the one it inherits from an ancestor
     * if its mesh {@link #setMeshInheritMode inherit mode} says so.
     *
     * @param node node id
     * @return {@code node}'s mesh, or null if it has none
     */
    public Mesh getMesh(int node) {
        return meshes().get(node);
    }

    /**
     * Sets {@code node}'s own mesh.
     *
     * @param node node id
     * @param mesh mesh, or null to remove {@code node}'s mesh
     */
    public void setMesh(int node, @Nullable Mesh mesh) {
        meshes().set(node, mesh);
    }

    /**
     * Checks whether {@code node} has a mesh to render, either its own or an inherited one.
     * Nodes without one are not rendered.
     *
     * @param node node id
     * @return true if {@code node} has a mesh
     */
    public boolean hasMesh(int node) {
        return !meshes().isNull(node);
    }

    /**
     * Registers {@code listener} to be notified whenever the mesh a node renders changes, whether
     * its own mesh changed or the one it inherits.
     *
     * @param listener listener to notify
     */
    public void addMeshListener(PropertyListener<Mesh> listener) {
        meshes().addListener(listener);
    }

    /**
     * Sets whether {@code node} passes its mesh down to, or takes its mesh from, other nodes.
     *
     * @param node node id
     * @param mode inherit mode
     */
    public void setMeshInheritMode(int node, InheritMode mode) {
        meshes().setInheritMode(node, mode);
    }

    private MeshType meshes() {
        if (meshes == null) {
            meshes = getComponent(MeshType.class);
        }
        return meshes;
    }

    /**
     * Creates a directional light.
     *
     * @return new light
     */
    public Light createDirectionalLight() {
        return Lights.get(this).createDirectional();
    }

    /**
     * Creates a point light.
     *
     * @return new light
     */
    public Light createPointLight() {
        return Lights.get(this).createPoint();
    }

    /**
     * Creates a spot light.
     *
     * @return new light
     */
    public Light createSpotLight() {
        return Lights.get(this).createSpot();
    }

    /**
     * Creates an ambient light.
     *
     * @return new light
     */
    public Light createAmbientLight() {
        return Lights.get(this).createAmbient();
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
    public boolean addControl(int node, Control control) {
        return controllers().add(node, control);
    }

    /**
     * Removes {@code controller} from {@code node}.
     *
     * @param node node id
     * @param control controller to remove
     * @return true if {@code node} had {@code controller}
     */
    public boolean removeControl(int node, Control control) {
        return controllers().remove(node, control);
    }

    /**
     * Gets the controllers of {@code node} in the order they were added.
     *
     * @param node node id
     * @return unmodifiable list of controllers
     */
    public List<Control> getControls(int node) {
        return controllers().get(node);
    }

    /**
     * Gets the first controller of {@code node} that is an instance of {@code type}.
     *
     * @param node node id
     * @param type controller type
     * @return first matching controller, or null if none match
     * @param <T> controller type
     */
    public <T extends Control> T getControl(int node, Class<T> type) {
        return controllers().get(node, type);
    }

    /**
     * Updates the controllers of every node attached to the scene.
     *
     * @param tpf time per frame
     * @see Controllers#update(float)
     */
    public void updateControls(float tpf) {
        controllers().update(tpf);
    }

    /**
     * Updates the controllers and then the {@link NodeType types} of every node attached to the
     * scene, so types see changes made by controllers in the same update.
     *
     * @param tpf time per frame
     */
    public void update(float tpf) {
        updateControls(tpf);
        if (nodeTypes != null) {
            nodeTypes.update(tpf);
        }
    }

    /**
     * Notifies the {@link Control controllers} and then the {@link NodeType types} of every
     * node attached to the scene that {@code vp} is rendering the scene. Called by {@link ViewPort#render(CommandBuffer,
     * java.util.Collection) ViewPort.render} before it culls the scene.
     *
     * @param cmd command buffer the viewport is recording into
     * @param vp viewport rendering the scene
     * @see Control#render(CommandBuffer, ViewPort)
     * @see NodeType#render(CommandBuffer, ViewPort)
     */
    public void preRender(CommandBuffer cmd, ViewPort vp) {
        if (controllers != null) {
            controllers.render(cmd, vp);
        }
        if (nodeTypes != null) {
            nodeTypes.render(cmd, vp);
        }
    }

    private Controllers controllers() {
        if (controllers == null) {
            controllers = getComponent(Controllers.class);
        }
        return controllers;
    }

    /**
     * Assigns {@code type} to {@code node}. A node's type cannot be changed or removed once
     * assigned; it is discarded only when the node is destroyed.
     *
     * @param node node id
     * @param type type of {@code node}
     * @throws IllegalStateException if {@code node} already has a type, or {@code type} is
     * already assigned to a node
     */
    public void setNodeType(int node, NodeType type) {
        nodeTypes().set(node, type);
    }

    /**
     * Gets the type of {@code node}.
     *
     * @param node node id
     * @return type of {@code node}, or null if it has none
     */
    public NodeType getNodeType(int node) {
        return nodeTypes().get(node);
    }

    /**
     * Gets the type of {@code node} if it is an instance of {@code type}.
     *
     * @param node node id
     * @param type node type class
     * @return type of {@code node}, or null if it has none or it is not an instance of {@code type}
     * @param <T> node type
     */
    public <T extends NodeType> T getNodeType(int node, Class<T> type) {
        return nodeTypes().get(node, type);
    }

    /**
     * Returns true if {@code node} has a type that is an instance of {@code type}.
     *
     * @param node node id
     * @param type node type class
     * @return true if {@code node} is of {@code type}
     */
    public boolean isNodeType(int node, Class<? extends NodeType> type) {
        return nodeTypes().get(node, type) != null;
    }

    private NodeTypes nodeTypes() {
        if (nodeTypes == null) {
            nodeTypes = getComponent(NodeTypes.class);
        }
        return nodeTypes;
    }

    /**
     * Gets a component, creating it if this scene lacks it.
     *
     * @param <T> component type
     * @param type component type
     * @param factory creates the component, or null to use the registered factory
     * @return the component
     */
    @SuppressWarnings("unchecked")
    public <T extends Component> T getComponent(Class<T> type, @Nullable Function<Scene, ? extends Component> factory) {
        Component t = components.get(type);
        if (t == null) {
            if (factory == null) {
                factory = componentFactories.get(type);
            }
            if (factory != null) {
                t = factory.apply(this);
            } else try {
                Constructor c = type.getDeclaredConstructor(Scene.class);
                c.setAccessible(true);
                t = (Component)c.newInstance(this);
            } catch (InstantiationException | IllegalAccessException | InvocationTargetException e) {
                throw new RuntimeException("Failed to invoke constructor for " + type, e);
            } catch (NoSuchMethodException e) {
                try {
                    Constructor c = type.getDeclaredConstructor();
                    c.setAccessible(true);
                    t = (Component)c.newInstance();
                } catch (InvocationTargetException | InstantiationException | IllegalAccessException ex) {
                    throw new RuntimeException("Failed to invoke parameterless constructor for " + type, ex);
                } catch (NoSuchMethodException ex) {
                    throw new RuntimeException(type + " does not have an parameterless constructor or a constructor accepting "
                            + Scene.class + ". Register a builder directly or add a usable constructor.", e);
                }
            }
            if (t == null) {
                throw new NullPointerException("Produced component for " + type + " is null.");
            }
            components.put(type, t);
            componentList.add(t);
        }
        return (T)t;
    }

    /**
     * Gets a shading technique, computing it if this scene lacks it.
     *
     * @param <T> technique type
     * @param type technique type
     * @param compute creates the technique; its class must be {@code type}
     * @return the technique
     */
    @SuppressWarnings("unchecked")
    public <T extends ShadingTechnique> T getOrCreateTechnique(Class<T> type, Function<Scene, T> compute) {
        T technique = (T)techniques.get(type);
        if (technique == null) {
            technique = compute.apply(this);
            if (technique.getClass() != type) {
                throw new IllegalStateException("Created technique type must match the queried type.");
            }
            techniques.put(type, technique);
        }
        return technique;
    }

    /**
     * Gets a shading technique.
     *
     * @param <T> technique type
     * @param type technique type
     * @return the technique, or null if this scene has none of that type
     */
    @SuppressWarnings("unchecked")
    public <T extends ShadingTechnique> T getTechnique(Class<T> type) {
        return (T)techniques.get(type);
    }

    /**
     * Returns true if {@code node} currently has {@code tag}.
     *
     * @param tag tag name
     * @param node node id
     * @return true if tagged
     */
    public boolean hasTag(String tag, int node) {
        Tag t = tags.get(tag);
        return t != null && t.taggedNodes.get(node);
    }

    /**
     * Tags {@code node} with {@code tag}, notifying every {@link TagListener} registered
     * for {@code tag} via {@link TagListener#tagAdded} if {@code node} was not already
     * tagged. Does nothing if {@code node} already has {@code tag}.
     *
     * @param tag tag name
     * @param node node id
     */
    public void setTag(String tag, int node) {
        Tag t = tags.computeIfAbsent(tag, k -> new Tag());
        if (!t.taggedNodes.get(node)) {
            t.taggedNodes.set(node);
            for (TagListener l : t.listeners) {
                l.tagAdded(this, node, tag);
            }
        }
    }

    /**
     * Removes {@code tag} from {@code node}, notifying every {@link TagListener} registered
     * for {@code tag} via {@link TagListener#tagRemoved} if {@code node} was tagged. Does
     * nothing if {@code node} does not have {@code tag}.
     *
     * @param tag tag name
     * @param node node id
     */
    public void clearTag(String tag, int node) {
        Tag t = tags.get(tag);
        if (t != null && t.taggedNodes.get(node)) {
            t.taggedNodes.clear(node);
            for (TagListener l : t.listeners) {
                l.tagRemoved(this, node, tag);
            }
        }
    }

    /**
     * Registers {@code listener} to be notified when {@code tag} is added to or removed
     * from any node.
     *
     * @param tag tag name
     * @param listener listener to notify
     */
    public void addTagListener(String tag, TagListener listener) {
        tags.computeIfAbsent(tag, k -> new Tag()).listeners.add(listener);
    }

    /**
     * Unregisters {@code listener} from {@code tag}. Does nothing if {@code listener} was
     * not registered for {@code tag}.
     *
     * @param tag tag name
     * @param listener listener to unregister
     */
    public void removeTagListener(String tag, TagListener listener) {
        Tag t = tags.get(tag);
        if (t != null) {
            t.listeners.remove(listener);
        }
    }

    /**
     * Removes every tag currently on {@code node}, notifying listeners for each one that
     * was actually present. Node ids are recycled by {@link #createNode()}, so this must
     * run before a destroyed node's id can be reused - otherwise a brand new node could
     * appear to already carry whatever tags the previous occupant of its id had.
     *
     * @param node node id
     */
    private void clearAllTags(int node) {
        for (Map.Entry<String, Tag> e : tags.entrySet()) {
            Tag t = e.getValue();
            if (t.taggedNodes.get(node)) {
                t.taggedNodes.clear(node);
                for (TagListener l : t.listeners) {
                    l.tagRemoved(this, node, e.getKey());
                }
            }
        }
    }

    @Override
    public int collideWith(Collidable other, CollisionResults results) {
        throw new UnsupportedOperationException();
    }

    /**
     * Not implemented.
     *
     * @param node node id
     * @param other collidable to collide with
     * @param results results to add to
     * @return never returns
     * @throws UnsupportedOperationException always
     */
    public int collideWith(int node, Collidable other, CollisionResults results) {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates a group of nodes from this scene where each node in the group satisfies {@code filter}
     *
     * @param filter filters nodes to be in the group
     * @return node group
     */
    public Group createGroup(Predicate<Integer> filter) {
        Group subset = new Group();
        for (int i : unordered()) {
            if (filter.test(i)) {
                subset.members.set(i);
            }
        }
        return subset;
    }

    /**
     * Creates a group containing all nodes that exist in the scene (nodes do not have to be attached).
     *
     * @return node group
     */
    public Group createGroup() {
        Group set = new Group();
        set.members.or(usedNodeSlots);
        return set;
    }

    /**
     * Creates a group of nodes from this scene where each node in the group satisfies {@code filter}
     * and all its ancestors are also in the group.
     *
     * @param filter node filter
     * @return group
     */
    public Group createHierarchalGroup(IntPredicate filter) {
        Group subset = new Group();
        for (int i : hierarchyOrdered()) {
            int parent = getParentId(i);
            if ((parent < 0 || subset.members.get(parent)) && filter.test(i)) {
                subset.members.set(i);
            }
        }
        return subset;
    }

    /**
     * Creates a new group containing no nodes.
     *
     * @return enpty node group
     */
    public Group createEmptyGroup() {
        return new Group();
    }

    /**
     * Returns the number of nodes the scene has room for.
     *
     * @return node capacity
     */
    public int getNodeCapacity() {
        return nodeInfo.length / INFO_SIZE;
    }

    /**
     * Gets the set of child nodes of {@code parent}. Modifying the set modifies the scene
     * graph and vise versa.
     *
     * @param parent id of parent node
     * @return child set
     */
    public Set<Integer> children(int parent) {
        return new Children(parent);
    }

    /**
     * Creates an iterable that iterates over each descendant of {@code origin}
     * in a depth-first visitation pattern.
     *
     * @param origin id of origin node
     * @return depth-first iterable
     */
    public DepthFirstIterator depthFirst(int origin) {
        return new DepthFirstIterator(origin, false);
    }

    /**
     * Creates an iterable that iterates over each descendent of {@code origin}
     * in a depth-first visitation pattern.
     *
     * @param origin id of origin node
     * @param skipOrigin true to have the iterator skip the origin node
     * @return depth-first iterable
     */
    public DepthFirstIterator depthFirst(int origin, boolean skipOrigin) {
        return new DepthFirstIterator(origin, skipOrigin);
    }

    /**
     * Creates an iterable that iterates over each node attached to the scene, where all
     * nodes are guaranteed to be visited after their parent.
     *
     * @return ordered scene iterable
     */
    public OrderedSceneIterator hierarchyOrdered() {
        return new OrderedSceneIterator();
    }

    /**
     * Creates an iterable that iterates over each node attached to the scene, where all
     * nodes are guaranteed to be visited after their children.
     *
     * @return ordered scene iterable
     */
    public OrderedSceneIterator hierarchyOrderedReverse() {
        return new OrderedSceneIterator(false);
    }

    /**
     * Creates an iterable that iterates over each node attached to the scene
     * in an arbitrary order.
     *
     * @return unordered scene iterable
     */
    public UnorderedSceneIterator unordered() {
        return new UnorderedSceneIterator();
    }

    private static class Tag {

        private final BitSet taggedNodes = new BitSet();
        private final Collection<TagListener> listeners = new ArrayList<>(2);

    }

    /**
     * Set of node ids within this scene.
     */
    public class Group implements Set<Integer> {

        private final BitSet members = new BitSet();

        /**
         * Creates a group.
         */
        protected Group() {}

        @Override
        public int size() {
            return members.cardinality();
        }

        @Override
        public boolean isEmpty() {
            return members.isEmpty();
        }

        @Override
        public boolean contains(Object o) {
            if (o == null || o.getClass() != Integer.class) {
                return false;
            }
            return members.get((Integer)o);
        }

        /**
         * Checks membership without boxing {@code node}.
         *
         * @param node node id
         * @return true if {@code node} is in this group
         */
        public boolean contains(int node) {
            return node >= 0 && members.get(node);
        }

        @Override
        public GroupIterator iterator() {
            return new GroupIterator(this);
        }

        @Override
        public Object[] toArray() {
            throw new UnsupportedOperationException();
        }

        @Override
        public <T> T[] toArray(T[] a) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean add(Integer integer) {
            if (!members.get(integer)) {
                members.set(integer);
                return true;
            }
            return false;
        }

        @Override
        public boolean remove(Object o) {
            if (o == null || o.getClass() != Integer.class) {
                return false;
            }
            int i = (Integer)o;
            boolean present = members.get(i);
            members.clear(i);
            return present;
        }

        @Override
        public boolean containsAll(Collection<?> c) {
            for (Object o : c) {
                if (!contains(o)) return false;
            }
            return true;
        }

        @Override
        public boolean addAll(Collection<? extends Integer> c) {
            boolean changed = false;
            for (int i : c) {
                changed = changed || !members.get(i);
                members.set(i);
            }
            return changed;
        }

        @Override
        public boolean retainAll(Collection<?> c) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean removeAll(Collection<?> c) {
            boolean changed = false;
            for (Object o : c) {
                changed = remove(o) | changed;
            }
            return changed;
        }

        @Override
        public void clear() {
            members.clear();
        }

        /**
         * Returns an IntStream of all nodes in this group.
         *
         * @return int stream
         */
        public IntStream intStream() {
            return members.stream();
        }

        /**
         * Adds filtered nodes from this group to a new group.
         *
         * @param filter filters nodes
         * @return new group containing the filtered nodes
         */
        public Group filter(IntPredicate filter) {
            Group target = new Group();
            for (int i = members.nextSetBit(0); i >= 0; i = members.nextSetBit(i + 1)) {
                if (filter.test(i)) {
                    target.members.set(i);
                }
            }
            return target;
        }

        /**
         * Moves filtered nodes from this group to a new group.
         *
         * @param filter filters nodes
         * @return group containing the filtered nodes
         */
        public Group transfer(IntPredicate filter) {
            Group target = new Group();
            for (int i = members.nextSetBit(0); i >= 0; i = members.nextSetBit(i + 1)) {
                if (!filter.test(i)) {
                    members.clear(i);
                    target.members.set(i);
                }
            }
            return target;
        }

        /**
         * Removes the nodes {@code filter} accepts from this group.
         *
         * @param filter accepts the nodes to remove
         * @return true if any node was removed
         */
        public boolean removeIf(IntPredicate filter) {
            boolean changed = false;
            for (int i = members.nextSetBit(0); i >= 0; i = members.nextSetBit(i + 1)) {
                if (filter.test(i)) {
                    members.clear(i);
                    changed = true;
                }
            }
            return changed;
        }

        /**
         * Creates a copy of this group.
         *
         * @return group copy
         */
        public Group copy() {
            Group g = new Group();
            g.members.or(members);
            return g;
        }

        /**
         * Copies the members to a list, in ascending order.
         *
         * @return list of node ids
         */
        public IntList toList() {
            IntList list = new IntList(members.cardinality());
            for (int i = members.nextSetBit(0); i >= 0; i = members.nextSetBit(i + 1)) {
                list.add(i);
            }
            return list;
        }

        /**
         * Returns the scene of this group.
         *
         * @return scene
         */
        public Scene getScene() {
            return Scene.this;
        }

    }

    private static class MeshType extends Property<Mesh> {

        protected MeshType(Scene scene) {
            super(scene, () -> new DynamicObjectArray<>(128));
        }


    }

    /**
     * Iterator over the members of a group.
     */
    public static class GroupIterator implements Iterable<Integer>, Iterator<Integer> {

        private final Group set;
        private int nextIndex;
        private int currentIndex = -1;

        /**
         * Creates an iterator.
         *
         * @param set group to iterate
         */
        protected GroupIterator(Group set) {
            this.set = set;
            computeNextIndex();
        }

        @Override
        public Iterator<Integer> iterator() {
            return this;
        }

        @Override
        public boolean hasNext() {
            return nextIndex >= 0;
        }

        @Override
        public Integer next() {
            currentIndex = nextIndex;
            computeNextIndex();
            return currentIndex;
        }

        @Override
        public void remove() {
            set.members.clear(currentIndex);
        }

        private void computeNextIndex() {
            nextIndex = set.members.nextSetBit(currentIndex + 1);
        }

    }

    private class Children implements Set<Integer> {

        private final int parent;

        private Children(int parent) {
            this.parent = parent;
        }

        @Override
        public int size() {
            int size = 0;
            for (int node = getFirstChildId(parent); node >= 0; node = getSiblingId(node)) {
                size++;
            }
            return size;
        }

        @Override
        public boolean isEmpty() {
            return !hasChildren(parent);
        }

        @Override
        public boolean contains(Object o) {
            if (o == null || o.getClass() != Integer.class) {
                return false;
            }
            int n = (int)o;
            for (int node = getFirstChildId(parent); node >= 0; node = getSiblingId(node)) {
                if (n == node) return true;
            }
            return false;
        }

        @Override
        public Iterator<Integer> iterator() {
            return new IteratorImpl();
        }

        @Override
        public Integer[] toArray() {
            Integer[] array = new Integer[size()];
            for (int node = getFirstChildId(parent), i = 0; node >= 0; node = getSiblingId(node), i++) {
                array[i] = node;
            }
            return array;
        }

        @Override @SuppressWarnings({"unchecked", "WrapperTypeMayBePrimitive"})
        public <T> T[] toArray(T[] a) {
            int size = size();
            if (a.length < size) {
                a = (T[])Array.newInstance(a.getClass().getComponentType(), size);
            }
            for (Integer node = getFirstChildId(parent), i = 0; node >= 0; node = getSiblingId(node), i++) {
                a[i] = (T)node;
            }
            return a;
        }

        @Override
        public boolean add(Integer integer) {
            return attachChild(parent, integer);
        }

        @Override
        public boolean remove(Object o) {
            if (o == null || o.getClass() != Integer.class) {
                return false;
            }
            int node = (int)o;
            if (getParentId(node) != parent) {
                return false;
            }
            detach(node);
            return true;
        }

        @Override
        public boolean containsAll(Collection<?> c) {
            for (int node = getFirstChildId(parent); node >= 0; node = getSiblingId(node)) {
                if (!c.contains(node)) return false;
            }
            return true;
        }

        @Override
        public boolean addAll(Collection<? extends Integer> c) {
            boolean changed = false;
            for (int node : c) {
                changed = attachChild(parent, node) | changed;
            }
            return changed;
        }

        @Override
        public boolean retainAll(Collection<?> c) {
            boolean changed = false;
            for (int node = getFirstChildId(parent); node >= 0;) {
                int next = getSiblingId(node);
                if (!c.contains(node)) {
                    detach(node);
                    changed = true;
                }
                node = next;
            }
            return changed;
        }

        @Override
        public boolean removeAll(Collection<?> c) {
            boolean changed = false;
            for (int node = getFirstChildId(parent); node >= 0;) {
                int next = getSiblingId(node);
                if (c.contains(node)) {
                    detach(node);
                    changed = true;
                }
                node = next;
            }
            return changed;
        }

        @Override
        public void clear() {
            detachAllChildren(parent);
        }

        public class IteratorImpl implements Iterator<Integer> {

            private int next = getFirstChildId(parent);
            private int current = NULL;

            @Override
            public boolean hasNext() {
                return next >= 0;
            }

            @Override
            public Integer next() {
                current = next;
                next = getSiblingId(next);
                return current;
            }

            @Override
            public void remove() {
                detach(current);
            }

        }

    }

    /**
     * Iterator over a subtree, depth first.
     */
    public class DepthFirstIterator implements Iterable<Integer>, Iterator<Integer> {

        private final int origin;
        private int next;
        private int current = NULL;
        private int nextDepth = 0;
        private int currentDepth = -1;

        private DepthFirstIterator(int origin, boolean skipOrigin) {
            this.origin = origin;
            this.next = origin;
            if (skipOrigin && hasNext()) {
                next();
            }
        }

        @Override
        public Iterator<Integer> iterator() {
            return this;
        }

        @Override
        public boolean hasNext() {
            return next >= 0;
        }

        @Override
        public Integer next() {
            current = next;
            currentDepth = nextDepth;
            int child = getFirstChildId(next);
            if (child >= 0) {
                next = child;
                nextDepth++;
            } else {
                next = nextSibling(next);
            }
            return current;
        }

        @Override
        public void remove() {
            skipChildren();
            detach(current);
        }

        private int nextSibling(int node) {
            nextDepth = currentDepth;
            while (node != origin && node >= 0) {
                int sib = getSiblingId(node);
                if (sib >= 0) return sib;
                node = getParentId(node);
                nextDepth--;
            }
            return NULL;
        }

        /**
         * Skips the children of the current node.
         */
        public void skipChildren() {
            next = nextSibling(current);
        }

        /**
         * Destroys the current node and skips its children.
         */
        public void destroy() {
            skipChildren();
            destroyNode(current);
        }

        /**
         * Destroys the current node and its descendants.
         */
        public void destroyTree() {
            skipChildren();
            Scene.this.destroyTree(current);
        }

        /**
         * Returns the depth.
         *
         * @return depth
         */
        public int getDepth() {
            return currentDepth;
        }

    }

    /**
     * Iterator over every node in hierarchy order.
     */
    public class OrderedSceneIterator implements Iterable<Integer>, Iterator<Integer> {

        private final boolean forward;
        private int nextIndex;
        private int currentIndex = NULL;

        private OrderedSceneIterator() {
            this(true);
        }

        private OrderedSceneIterator(boolean forward) {
            this.forward = forward;
            nextIndex = forward ? usedOrderSlots.nextSetBit(0) : usedOrderSlots.length() - 1;
        }

        @Override
        public Iterator<Integer> iterator() {
            return this;
        }

        @Override
        public boolean hasNext() {
            return nextIndex >= 0;
        }

        @Override
        public Integer next() {
            currentIndex = nextIndex;
            computeNextIndex();
            return hierarchyOrder[currentIndex];
        }

        @Override
        public void remove() {
            detach(hierarchyOrder[currentIndex]);
            computeNextIndex();
        }

        private void computeNextIndex() {
            nextIndex = forward ? usedOrderSlots.nextSetBit(currentIndex + 1)
                                : usedOrderSlots.previousSetBit(currentIndex - 1);
        }

        /**
         * Destroys the current node.
         */
        public void destroy() {
            destroyNode(hierarchyOrder[currentIndex]);
            computeNextIndex();
        }

        /**
         * Destroys the current node and its descendants.
         */
        public void destroyTree() {
            Scene.this.destroyTree(hierarchyOrder[currentIndex]);
            computeNextIndex();
        }

    }

    /**
     * Iterator over every node, in no particular order.
     */
    public class UnorderedSceneIterator implements Iterable<Integer>, Iterator<Integer> {

        private int nextIndex;
        private int currentIndex = NULL;

        private UnorderedSceneIterator() {
            computeNextIndex();
        }

        @Override
        public Iterator<Integer> iterator() {
            return this;
        }

        @Override
        public boolean hasNext() {
            return nextIndex >= 0;
        }

        @Override
        public Integer next() {
            currentIndex = nextIndex;
            computeNextIndex();
            return currentIndex;
        }

        @Override
        public void remove() {
            detach(currentIndex);
            computeNextIndex();
        }

        private void computeNextIndex() {
            do {
                nextIndex = usedOrderSlots.nextSetBit(Math.max(0, currentIndex + 1));
            } while (nextIndex >= 0 && nodeInfo[nextIndex] >= 0);
        }

        /**
         * Destroys the current node.
         */
        public void destroy() {
            destroyNode(currentIndex);
            computeNextIndex();
        }

        /**
         * Destroys the current node and its descendants.
         */
        public void destroyTree() {
            Scene.this.destroyTree(currentIndex);
            computeNextIndex();
        }

    }

}
