package com.jme3.scene;

import com.jme3.bounding.BoundingBox;
import com.jme3.collision.Collidable;
import com.jme3.collision.CollisionResults;
import com.jme3.math.Quaternion;
import com.jme3.math.Transform;
import com.jme3.math.Vector3f;
import com.jme3.mesh.Mesh;
import com.jme3.scene.controls.Control;
import com.jme3.scene.properties.Property;

import java.util.List;
import java.util.Set;

/**
 * Handle to a node of a {@link Scene}.
 *
 * <p>Nodes are stored by the scene in flat arrays and identified by an integer id; a {@code Node}
 * only pairs that id with its scene, and every method forwards to the scene. Handles are cheap to
 * create, and two handles to the same node behave identically.
 */
public class Node implements Collidable {

    private final Scene scene;
    private final int id;

    /**
     * Creates a handle to a node.
     *
     * @param scene scene the node belongs to
     * @param id id of the node within the scene
     */
    public Node(Scene scene, int id) {
        this.scene = scene;
        this.id = id;
    }

    @Override
    public int collideWith(Collidable other, CollisionResults results) {
        return scene.collideWith(id, other, results);
    }

    /**
     * Destroys this node, leaving its children without a parent.
     */
    public void destroy() {
        scene.destroyNode(id);
    }

    /**
     * Destroys this node and all of its descendants.
     */
    public void destroyTree() {
        scene.destroyTree(id);
    }

    private void requireSameScene(Node n) {
        assert scene == n.scene : "Nodes must belong to the same scene.";
    }

    /**
     * Returns the scene.
     *
     * @return scene
     */
    public Scene getScene() {
        return scene;
    }

    /**
     * Returns the ID.
     *
     * @return ID
     */
    public int getId() {
        return id;
    }

    /**
     * Returns the parent of this node.
     *
     * @return handle to the parent, or null if this node has none
     */
    public Node getParent() {
        int parent = scene.getParentId(id);
        return parent >= 0 ? new Node(scene, parent) : null;
    }

    /**
     * Tests whether this node has a parent.
     *
     * @return true if it has a parent
     */
    public boolean hasParent() {
        return scene.hasParent(id);
    }

    /**
     * Sets a property of this node.
     *
     * @param <T> type of the property value
     * @param type property type
     * @param value value to assign
     */
    public <T> void set(Class<? extends Property<T>> type, T value) {
        scene.getComponent(type).set(id, value);
    }

    /**
     * Sets a property of this node and how it is inherited.
     *
     * @param <T> type of the property value
     * @param type property type
     * @param value value to assign
     * @param inherit inherit mode of the property on this node
     */
    public <T> void set(Class<? extends Property<T>> type, T value, InheritMode inherit) {
        Property<T> p = scene.getComponent(type);
        p.setInheritMode(id, inherit);
        p.set(id, value);
    }

    /**
     * Gets a property of this node.
     *
     * @param <T> type of the property value
     * @param type property type
     * @return value of the property
     */
    public <T> T get(Class<? extends Property<T>> type) {
        return scene.getComponent(type).get(id);
    }

    /**
     * Gets this node's value for the property type {@code type}, or {@code defaultValue}
     * if this node has no value for it (it was never set, or was cleared).
     *
     * @param type property component type
     * @param defaultValue value to return if this node has no value for {@code type}
     * @return this node's value for {@code type}, or {@code defaultValue}
     * @param <T> property value type
     */
    public <T> T get(Class<? extends Property<T>> type, T defaultValue) {
        return scene.getProperty(type, id, defaultValue);
    }

    /**
     * Adds a tag to this node.
     *
     * @param tag tag to add
     */
    public void setTag(String tag) {
        scene.setTag(tag, id);
    }

    /**
     * Returns the mesh of this node.
     *
     * @return this node's mesh, own or inherited, or null if it has none
     * @see Scene#getMesh(int)
     */
    public Mesh getMesh() {
        return scene.getMesh(id);
    }

    /**
     * Sets the mesh of this node.
     *
     * @param mesh this node's own mesh, or null to remove it
     * @see Scene#setMesh(int, Mesh)
     */
    public void setMesh(Mesh mesh) {
        scene.setMesh(id, mesh);
    }

    /**
     * Tests whether this node has a mesh.
     *
     * @return true if this node has a mesh, own or inherited
     * @see Scene#hasMesh(int)
     */
    public boolean hasMesh() {
        return scene.hasMesh(id);
    }

    /**
     * Sets how this node's mesh is inherited.
     *
     * @param mode whether this node passes its mesh down to, or takes its mesh from, other nodes
     * @see Scene#setMeshInheritMode(int, InheritMode)
     */
    public void setMeshInheritMode(InheritMode mode) {
        scene.setMeshInheritMode(id, mode);
    }

    /**
     * Adds a control to this node.
     *
     * @param control controller to add
     * @return true if {@code controller} was added
     * @see Scene#addControl(int, Control)
     */
    public boolean addControl(Control control) {
        return scene.addControl(id, control);
    }

    /**
     * Removes a control from this node.
     *
     * @param control controller to remove
     * @return true if this node had {@code controller}
     * @see Scene#removeControl(int, Control)
     */
    public boolean removeControl(Control control) {
        return scene.removeControl(id, control);
    }

    /**
     * Returns the controls of this node.
     *
     * @return this node's controllers in the order they were added
     * @see Scene#getControls(int)
     */
    public List<Control> getControl() {
        return scene.getControls(id);
    }

    /**
     * Returns the first control of a type.
     *
     * @param type controller type
     * @param <T> control type
     * @return this node's first controller that is an instance of {@code type}, or null
     * @see Scene#getControl(int, Class)
     */
    public <T extends Control> T getControl(Class<T> type) {
        return scene.getControl(id, type);
    }

    /**
     * Assigns the type of this node.
     *
     * @param type type of this node
     * @see Scene#setNodeType(int, NodeType)
     */
    public void setType(NodeType type) {
        scene.setNodeType(id, type);
    }

    /**
     * Returns the type of this node.
     *
     * @return type of this node, or null if it has none
     * @see Scene#getNodeType(int)
     */
    public NodeType getType() {
        return scene.getNodeType(id);
    }

    /**
     * Returns the type of this node, if it is of a given class.
     *
     * @param type node type class
     * @param <T> node type class
     * @return type of this node, or null if it has none or it is not an instance of {@code type}
     * @see Scene#getNodeType(int, Class)
     */
    public <T extends NodeType> T getType(Class<T> type) {
        return scene.getNodeType(id, type);
    }

    /**
     * Tests the type of this node.
     *
     * @param type node type class
     * @return true if this node's type is an instance of {@code type}
     * @see Scene#isNodeType(int, Class)
     */
    public boolean is(Class<? extends NodeType> type) {
        return scene.isNodeType(id, type);
    }

    /**
     * Sets the cull hint of this node.
     *
     * @param hint cull hint
     */
    public void setCullHint(CullHint hint) {
        scene.setCullHint(id, hint);
    }

    /*=================*\
    |     TRANSFORM     |
    \*=================*/

    /**
     * Sets the local translation.
     *
     * @param translation translation
     */
    public void setTranslation(Vector3f translation) {
        scene.setTranslation(id, translation);
    }

    /**
     * Sets the local translation.
     *
     * @param x x translation
     * @param y y translation
     * @param z z translation
     */
    public void setTranslation(float x, float y, float z) {
        scene.setTranslation(id, x, y, z);
    }

    /**
     * Moves this node by a translation.
     *
     * @param translation translation to add
     */
    public void move(Vector3f translation) {
        scene.move(id, translation);
    }

    /**
     * Moves this node by a translation.
     *
     * @param x x to add
     * @param y y to add
     * @param z z to add
     */
    public void move(float x, float y, float z) {
        scene.move(id, x, y, z);
    }

    /**
     * Sets the local rotation.
     *
     * @param rotation rotation
     */
    public void setRotation(Quaternion rotation) {
        scene.setRotation(id, rotation);
    }

    /**
     * Rotates this node by a rotation.
     *
     * @param rotation rotation to apply
     */
    public void rotate(Quaternion rotation) {
        scene.rotate(id, rotation);
    }

    /**
     * Sets the local scale.
     *
     * @param scale scale
     */
    public void setScale(Vector3f scale) {
        scene.setScale(id, scale);
    }

    /**
     * Sets the local scale.
     *
     * @param x x scale
     * @param y y scale
     * @param z z scale
     */
    public void setScale(float x, float y, float z) {
        scene.setScale(id, x, y, z);
    }

    /**
     * Sets the local scale uniformly.
     *
     * @param scale scale on every axis
     */
    public void setScale(float scale) {
        scene.setScale(id, scale);
    }

    /**
     * Multiplies the local scale.
     *
     * @param scale factors
     */
    public void scale(Vector3f scale) {
        scene.scale(id, scale);
    }

    /**
     * Multiplies the local scale.
     *
     * @param x x factor
     * @param y y factor
     * @param z z factor
     */
    public void scale(float x, float y, float z) {
        scene.scale(id, x, y, z);
    }

    /**
     * Multiplies the local scale uniformly.
     *
     * @param scale factor
     */
    public void scale(float scale) {
        scene.scale(id, scale);
    }

    /**
     * Sets the local transform.
     *
     * @param transform transform
     */
    public void setTransform(Transform transform) {
        scene.setTransform(id, transform);
    }

    /**
     * Returns the local translation.
     *
     * @return new vector
     */
    public Vector3f getLocalTranslation() {
        return scene.getLocalTranslation(id, null);
    }

    /**
     * Returns the local translation.
     *
     * @param store vector to store the result in, or null for a new one
     * @return the translation
     */
    public Vector3f getLocalTranslation(Vector3f store) {
        return scene.getLocalTranslation(id, store);
    }

    /**
     * Returns the local rotation.
     *
     * @return new quaternion
     */
    public Quaternion getLocalRotation() {
        return scene.getLocalRotation(id, null);
    }

    /**
     * Returns the local rotation.
     *
     * @param store quaternion to store the result in, or null for a new one
     * @return the rotation
     */
    public Quaternion getLocalRotation(Quaternion store) {
        return scene.getLocalRotation(id, store);
    }

    /**
     * Returns the local scale.
     *
     * @return new vector
     */
    public Vector3f getLocalScale() {
        return scene.getLocalScale(id, null);
    }

    /**
     * Returns the local scale.
     *
     * @param store vector to store the result in, or null for a new one
     * @return the scale
     */
    public Vector3f getLocalScale(Vector3f store) {
        return scene.getLocalScale(id, store);
    }

    /**
     * Returns the local transform.
     *
     * @return new transform
     */
    public Transform getLocalTransform() {
        return scene.getLocalTransform(id, null);
    }

    /**
     * Returns the local transform.
     *
     * @param store transform to store the result in, or null for a new one
     * @return the transform
     */
    public Transform getLocalTransform(Transform store) {
        return scene.getLocalTransform(id, store);
    }

    /**
     * Returns the world translation.
     *
     * @return new vector
     */
    public Vector3f getWorldTranslation() {
        return scene.getWorldTranslation(id, null);
    }

    /**
     * Returns the world translation.
     *
     * @param store vector to store the result in, or null for a new one
     * @return the translation
     */
    public Vector3f getWorldTranslation(Vector3f store) {
        return scene.getWorldTranslation(id, store);
    }

    /**
     * Returns the world rotation.
     *
     * @return new quaternion
     */
    public Quaternion getWorldRotation() {
        return scene.getWorldRotation(id, null);
    }

    /**
     * Returns the world rotation.
     *
     * @param store quaternion to store the result in, or null for a new one
     * @return the rotation
     */
    public Quaternion getWorldRotation(Quaternion store) {
        return scene.getWorldRotation(id, store);
    }

    /**
     * Returns the world scale.
     *
     * @return new vector
     */
    public Vector3f getWorldScale() {
        return scene.getWorldScale(id, null);
    }

    /**
     * Returns the world scale.
     *
     * @param store vector to store the result in, or null for a new one
     * @return the scale
     */
    public Vector3f getWorldScale(Vector3f store) {
        return scene.getWorldScale(id, store);
    }

    /**
     * Returns the world transform.
     *
     * @return new transform
     */
    public Transform getWorldTransform() {
        return scene.getWorldTransform(id, null);
    }

    /**
     * Returns the world transform.
     *
     * @param store transform to store the result in, or null for a new one
     * @return the transform
     */
    public Transform getWorldTransform(Transform store) {
        return scene.getWorldTransform(id, store);
    }

    /**
     * Returns the world bounds.
     *
     * @return new bounding box
     */
    public BoundingBox getWorldBounds() {
        return scene.getWorldBounds(id, null);
    }

    /**
     * Returns the world bounds.
     *
     * @param store box to store the result in, or null for a new one
     * @return the bounds
     */
    public BoundingBox getWorldBounds(BoundingBox store) {
        return scene.getWorldBounds(id, store);
    }

    /*=================*\
    |      LIGHTS       |
    \*=================*/

    /**
     * Not implemented; does nothing.
     */
    public void addLight() {}

    /*=================*\
    |       FLAGS       |
    \*=================*/

    /**
     * Sets whether this node ignores its parent's transform.
     *
     * @param ignore true to ignore the parent transform
     */
    public void setIgnoreParentTransform(boolean ignore) {
        scene.setIgnoreParentTransform(id, ignore);
    }

    /**
     * Tests whether this node ignores its parent's transform.
     *
     * @return true if ignored
     */
    public boolean isIgnoreParentTransform() {
        return scene.isIgnoreParentTransform(id);
    }

    /**
     * Sets whether this node ignores lights that are not attached to it or its ancestors.
     *
     * @param ignore true to ignore non-local lights
     */
    public void setIgnoreNonLocalLights(boolean ignore) {
        scene.setIgnoreNonLocalLights(id, ignore);
    }

    /**
     * Tests whether this node ignores non-local lights.
     *
     * @return true if ignored
     */
    public boolean isIgnoreNonLocalLights() {
        return scene.isIgnoreNonLocalLights(id);
    }

    /*=================*\
    |       GRAPH       |
    \*=================*/

    /**
     * Attaches a node as a child of this node.
     *
     * @param node node of the same scene to attach
     */
    public void attachChild(Node node) {
        requireSameScene(node);
        scene.attachChild(id, node.id);
    }

    /**
     * Detaches every child of this node.
     */
    public void detachAllChildren() {
        scene.detachAllChildren(id);
    }

    /**
     * Makes this node a root of the scene.
     */
    public void makeRoot() {
        scene.makeRoot(id);
    }

    /**
     * Detaches this node from its parent.
     */
    public void detach() {
        scene.detach(id);
    }

    /**
     * Returns the ids of this node's children.
     *
     * @return child ids
     */
    public Set<Integer> children() {
        return scene.children(id);
    }

    /**
     * Tests whether this node is a root of the scene.
     *
     * @return true if a root
     */
    public boolean isRoot() {
        return scene.isRoot(id);
    }

    /**
     * Iterates over this node's subtree depth first.
     *
     * @param skipOrigin true to skip this node itself
     * @return iterator of node ids
     */
    public Scene.DepthFirstIterator depthFirst(boolean skipOrigin) {
        return scene.depthFirst(id, skipOrigin);
    }

    /**
     * Iterates over this node's subtree depth first, starting with this node.
     *
     * @return iterator of node ids
     */
    public Scene.DepthFirstIterator depthFirst() {
        return scene.depthFirst(id);
    }

}
