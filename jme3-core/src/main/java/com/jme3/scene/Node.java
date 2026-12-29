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

public class Node implements Collidable {

    private final Scene scene;
    private final int id;

    public Node(Scene scene, int id) {
        this.scene = scene;
        this.id = id;
    }

    @Override
    public int collideWith(Collidable other, CollisionResults results) {
        return scene.collideWith(id, other, results);
    }

    public void destroy() {
        scene.destroyNode(id);
    }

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

    public Node getParent() {
        int parent = scene.getParentId(id);
        return parent >= 0 ? new Node(scene, parent) : null;
    }

    public boolean hasParent() {
        return scene.hasParent(id);
    }

    public <T> void set(Class<? extends Property<T>> type, T value) {
        scene.getComponent(type).set(id, value);
    }

    public <T> void set(Class<? extends Property<T>> type, T value, InheritMode inherit) {
        Property<T> p = scene.getComponent(type);
        p.setInheritMode(id, inherit);
        p.set(id, value);
    }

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

    public void setTag(String tag) {
        scene.setTag(tag, id);
    }

    /**
     * @return this node's mesh, own or inherited, or null if it has none
     * @see Scene#getMesh(int)
     */
    public Mesh getMesh() {
        return scene.getMesh(id);
    }

    /**
     * @param mesh this node's own mesh, or null to remove it
     * @see Scene#setMesh(int, Mesh)
     */
    public void setMesh(Mesh mesh) {
        scene.setMesh(id, mesh);
    }

    /**
     * @return true if this node has a mesh, own or inherited
     * @see Scene#hasMesh(int)
     */
    public boolean hasMesh() {
        return scene.hasMesh(id);
    }

    /**
     * @param mode whether this node passes its mesh down to, or takes its mesh from, other nodes
     * @see Scene#setMeshInheritMode(int, InheritMode)
     */
    public void setMeshInheritMode(InheritMode mode) {
        scene.setMeshInheritMode(id, mode);
    }

    /**
     * @param control controller to add
     * @return true if {@code controller} was added
     * @see Scene#addControl(int, Control)
     */
    public boolean addControl(Control control) {
        return scene.addControl(id, control);
    }

    /**
     * @param control controller to remove
     * @return true if this node had {@code controller}
     * @see Scene#removeControl(int, Control)
     */
    public boolean removeControl(Control control) {
        return scene.removeControl(id, control);
    }

    /**
     * @return this node's controllers in the order they were added
     * @see Scene#getControls(int)
     */
    public List<Control> getControl() {
        return scene.getControls(id);
    }

    /**
     * @param type controller type
     * @return this node's first controller that is an instance of {@code type}, or null
     * @see Scene#getControl(int, Class)
     */
    public <T extends Control> T getControl(Class<T> type) {
        return scene.getControl(id, type);
    }

    /**
     * @param type type of this node
     * @see Scene#setNodeType(int, NodeType)
     */
    public void setType(NodeType type) {
        scene.setNodeType(id, type);
    }

    /**
     * @return type of this node, or null if it has none
     * @see Scene#getNodeType(int)
     */
    public NodeType getType() {
        return scene.getNodeType(id);
    }

    /**
     * @param type node type class
     * @return type of this node, or null if it has none or it is not an instance of {@code type}
     * @see Scene#getNodeType(int, Class)
     */
    public <T extends NodeType> T getType(Class<T> type) {
        return scene.getNodeType(id, type);
    }

    /**
     * @param type node type class
     * @return true if this node's type is an instance of {@code type}
     * @see Scene#isNodeType(int, Class)
     */
    public boolean is(Class<? extends NodeType> type) {
        return scene.isNodeType(id, type);
    }

    public void setCullHint(CullHint hint) {
        scene.setCullHint(id, hint);
    }

    /*=================*\
    |     TRANSFORM     |
    \*=================*/

    public void setTranslation(Vector3f translation) {
        scene.setTranslation(id, translation);
    }

    public void setTranslation(float x, float y, float z) {
        scene.setTranslation(id, x, y, z);
    }

    public void move(Vector3f translation) {
        scene.move(id, translation);
    }

    public void move(float x, float y, float z) {
        scene.move(id, x, y, z);
    }

    public void setRotation(Quaternion rotation) {
        scene.setRotation(id, rotation);
    }

    public void rotate(Quaternion rotation) {
        scene.rotate(id, rotation);
    }

    public void setScale(Vector3f scale) {
        scene.setScale(id, scale);
    }

    public void setScale(float x, float y, float z) {
        scene.setScale(id, x, y, z);
    }

    public void setScale(float scale) {
        scene.setScale(id, scale);
    }

    public void scale(Vector3f scale) {
        scene.scale(id, scale);
    }

    public void scale(float x, float y, float z) {
        scene.scale(id, x, y, z);
    }

    public void scale(float scale) {
        scene.scale(id, scale);
    }

    public void setTransform(Transform transform) {
        scene.setTransform(id, transform);
    }

    public Vector3f getLocalTranslation() {
        return scene.getLocalTranslation(id, null);
    }

    public Vector3f getLocalTranslation(Vector3f store) {
        return scene.getLocalTranslation(id, store);
    }

    public Quaternion getLocalRotation() {
        return scene.getLocalRotation(id, null);
    }

    public Quaternion getLocalRotation(Quaternion store) {
        return scene.getLocalRotation(id, store);
    }

    public Vector3f getLocalScale() {
        return scene.getLocalScale(id, null);
    }

    public Vector3f getLocalScale(Vector3f store) {
        return scene.getLocalScale(id, store);
    }

    public Transform getLocalTransform() {
        return scene.getLocalTransform(id, null);
    }

    public Transform getLocalTransform(Transform store) {
        return scene.getLocalTransform(id, store);
    }

    public Vector3f getWorldTranslation() {
        return scene.getWorldTranslation(id, null);
    }

    public Vector3f getWorldTranslation(Vector3f store) {
        return scene.getWorldTranslation(id, store);
    }

    public Quaternion getWorldRotation() {
        return scene.getWorldRotation(id, null);
    }

    public Quaternion getWorldRotation(Quaternion store) {
        return scene.getWorldRotation(id, store);
    }

    public Vector3f getWorldScale() {
        return scene.getWorldScale(id, null);
    }

    public Vector3f getWorldScale(Vector3f store) {
        return scene.getWorldScale(id, store);
    }

    public Transform getWorldTransform() {
        return scene.getWorldTransform(id, null);
    }

    public Transform getWorldTransform(Transform store) {
        return scene.getWorldTransform(id, store);
    }

    public BoundingBox getWorldBounds() {
        return scene.getWorldBounds(id, null);
    }

    public BoundingBox getWorldBounds(BoundingBox store) {
        return scene.getWorldBounds(id, store);
    }

    /*=================*\
    |      LIGHTS       |
    \*=================*/

    public void addLight() {}

    /*=================*\
    |       FLAGS       |
    \*=================*/

    public void setIgnoreParentTransform(boolean ignore) {
        scene.setIgnoreParentTransform(id, ignore);
    }

    public boolean isIgnoreParentTransform() {
        return scene.isIgnoreParentTransform(id);
    }

    public void setIgnoreNonLocalLights(boolean ignore) {
        scene.setIgnoreNonLocalLights(id, ignore);
    }

    public boolean isIgnoreNonLocalLights() {
        return scene.isIgnoreNonLocalLights(id);
    }

    /*=================*\
    |       GRAPH       |
    \*=================*/

    public void attachChild(Node node) {
        requireSameScene(node);
        scene.attachChild(id, node.id);
    }

    public void detachAllChildren() {
        scene.detachAllChildren(id);
    }

    public void makeRoot() {
        scene.makeRoot(id);
    }

    public void detach() {
        scene.detach(id);
    }

    public Set<Integer> children() {
        return scene.children(id);
    }

    public boolean isRoot() {
        return scene.isRoot(id);
    }

    public Scene.DepthFirstIterator depthFirst(boolean skipOrigin) {
        return scene.depthFirst(id, skipOrigin);
    }

    public Scene.DepthFirstIterator depthFirst() {
        return scene.depthFirst(id);
    }

}
