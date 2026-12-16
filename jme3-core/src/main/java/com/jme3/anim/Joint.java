/*
 * Copyright (c) 2009-2021 jMonkeyEngine
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are
 * met:
 *
 * * Redistributions of source code must retain the above copyright
 *   notice, this list of conditions and the following disclaimer.
 *
 * * Redistributions in binary form must reproduce the above copyright
 *   notice, this list of conditions and the following disclaimer in the
 *   documentation and/or other materials provided with the distribution.
 *
 * * Neither the name of 'jMonkeyEngine' nor the names of its contributors
 *   may be used to endorse or promote products derived from this software
 *   without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS
 * "AS IS" AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED
 * TO, THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR
 * PURPOSE ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR
 * CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL,
 * EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO,
 * PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR
 * PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF
 * LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING
 * NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.jme3.anim;

import com.jme3.anim.util.HasLocalTransform;
import com.jme3.anim.util.JointModelTransform;
import com.jme3.math.Matrix4f;
import com.jme3.math.Quaternion;
import com.jme3.math.Transform;
import com.jme3.math.Vector3f;
import com.jme3.util.collections.SafeArrayList;
import com.jme3.vulkan.scene.InheritMode;
import com.jme3.vulkan.scene.Node;
import com.jme3.vulkan.scene.Scene;
import com.jme3.vulkan.scene.properties.BoneMatrices;

import java.util.List;

/**
 * A Joint is the basic component of an armature designed to perform skeletal animation
 * Created by Nehon on 15/12/2017.
 */
public class Joint implements HasLocalTransform {

    // this class is unnecessarily coupled to the geometry it controls through SkinningControl.
    // Refactor to remove this coupling.

    private String name;
    private int id;
    private Joint parent;
    private SafeArrayList<Joint> children = new SafeArrayList<>(Joint.class);

    /**
     * The attachment node.
     */
    private Node attachedNode;

    /**
     * The transform of the joint in local space. Relative to its parent.
     * Or relative to the model's origin for the root joint.
     */
    private Transform localTransform = new Transform();

    /**
     * The initial transform of the joint in local space. Relative to its parent.
     * Or relative to the model's origin for the root joint.
     * this transform is the transform applied when the armature is loaded.
     *
     * @deprecated not used anywhere useful
     */
    @Deprecated
    private Transform initialTransform = new Transform();

    /**
     * The transform of the joint in model space. Relative to the origin of the model.
     * this is either a MatrixJointModelTransform or a SeparateJointModelTransform
     */
    private final Transform jointModelTransform = new Transform();

    /**
     * The matrix used to transform affected vertices position into the joint model space.
     * Used for skinning.
     */
    private Matrix4f inverseModelBindMatrix = new Matrix4f();

    /**
     * Instantiate a nameless Joint.
     */
    public Joint() {
    }

    /**
     * Instantiate a Joint with the specified name.
     *
     * @param name the desired name
     */
    public Joint(String name) {
        this.name = name;
    }

    /**
     * Updates world transforms for this bone and its children.
     */
    public final void update() {
        this.updateTransforms();

        for (Joint child : children.getArray()) {
            child.update();
        }
    }

    /**
     * Updates the model transforms for this bone and for the attachments node
     * if not null.
     * <p>
     * The model transform of this bone is computed by combining the parent's
     * model transform with this bone's local transform.
     */
    public final void updateTransforms() {
        jointModelTransform.set(localTransform);
        if (parent != null) {
            jointModelTransform.combineWithParent(parent.getModelTransform());
        }
        if (attachedNode != null) {
            attachedNode.setTransform(jointModelTransform);
        }
    }

    /**
     * Stores the skinning transform in the specified Matrix4f.
     * The skinning transform applies the animation of the bone to a vertex.
     * <p>
     * This assumes that the world transforms for the entire bone hierarchy
     * have already been computed, otherwise this method will return undefined
     * results.
     *
     * @param outTransform storage for the result (modified)
     */
    protected void getOffsetTransform(Matrix4f outTransform) {
        jointModelTransform.toTransformMatrix(outTransform).mult(inverseModelBindMatrix, outTransform);
    }

    /**
     * Sets the current localTransform as the Bind transform.
     */
    protected void saveBindPose() {
        //Note that the whole Armature must be updated before calling this method.
        // Preserve the complete model matrix, including shear from nonuniform scale.
        inverseModelBindMatrix.loadIdentity();
        jointModelTransform.getOffsetTransform(inverseModelBindMatrix, Matrix4f.IDENTITY);
        inverseModelBindMatrix.invertLocal();
    }

    /**
     * Sets the current local transforms as the initial transform.
     */
    protected void saveInitialPose() {
        initialTransform.set(localTransform);
    }

    /**
     * Sets the local transform with the bind transforms
     */
    public void applyBindPose() {
        localTransform.fromTransformMatrix(inverseModelBindMatrix.invert());
        if (parent != null) {
            localTransform.combineWithParent(parent.getModelTransform().invert());
        }
        updateTransforms();

        for (Joint child : children.getArray()) {
            child.applyBindPose();
        }
    }

    /**
     * Sets the local transform with the initial transform
     */
    protected void applyInitialPose() {
        setLocalTransform(initialTransform);
        updateTransforms();

        for (Joint child : children.getArray()) {
            child.applyInitialPose();
        }
    }

    /**
     * Access the accumulated model transform.
     *
     * @return the pre-existing instance
     */
    protected Transform getJointModelTransform() {
        return jointModelTransform;
    }

    /**
     * Replace the accumulated model transform.
     *
     * @param jointModelTransform the transform to use (alias created)
     */
    @Deprecated
    protected void setJointModelTransform(JointModelTransform jointModelTransform) { }

    /**
     * Access the local translation vector.
     *
     * @return the pre-existing vector
     */
    public Vector3f getLocalTranslation() {
        return localTransform.getTranslation();
    }

    /**
     * Access the local rotation.
     *
     * @return the pre-existing Quaternion
     */
    public Quaternion getLocalRotation() {
        return localTransform.getRotation();
    }

    /**
     * Access the local scale vector.
     *
     * @return the pre-existing vector
     */
    public Vector3f getLocalScale() {
        return localTransform.getScale();
    }

    /**
     * Alter the local translation vector.
     *
     * @param translation the desired offset vector (not null, unaffected)
     */
    public void setLocalTranslation(Vector3f translation) {
        localTransform.setTranslation(translation);
    }

    /**
     * Alter the local rotation.
     *
     * @param rotation the desired rotation (not null, unaffected)
     */
    public void setLocalRotation(Quaternion rotation) {
        localTransform.setRotation(rotation);
    }

    /**
     * Alter the local scale vector.
     *
     * @param scale the desired scale factors (not null, unaffected)
     */
    public void setLocalScale(Vector3f scale) {
        localTransform.setScale(scale);
    }

    /**
     * Add the specified Joint as a child.
     *
     * @param child the Joint to add (not null, modified)
     */
    public void addChild(Joint child) {
        children.add(child);
        child.parent = this;
    }

    /**
     * Alter the name.
     *
     * @param name the desired name
     */
    public void setName(String name) {
        this.name = name;
    }

    /**
     * Alter the local transform.
     *
     * @param localTransform the desired Transform (not null, unaffected)
     */
    @Override
    public void setLocalTransform(Transform localTransform) {
        this.localTransform.set(localTransform);
    }

    /**
     * Replace the inverse model bind matrix.
     *
     * @param inverseModelBindMatrix the matrix to use (alias created)
     */
    public void setInverseModelBindMatrix(Matrix4f inverseModelBindMatrix) {
        this.inverseModelBindMatrix = inverseModelBindMatrix;
    }

    /**
     * Determine the name.
     *
     * @return the name
     */
    public String getName() {
        return name;
    }

    /**
     * Access the parent joint.
     *
     * @return the pre-existing instance, or null if this is a root joint
     */
    public Joint getParent() {
        return parent;
    }

    /**
     * Access the list of child joints.
     *
     * @return the pre-existing list
     */
    public List<Joint> getChildren() {
        return children;
    }

    /**
     * Access the attachments node of this joint. If this joint doesn't already
     * have an attachments node, create one. Models and effects attached to the
     * attachments node will follow this bone's motions.
     *
     * @param scene scene to create the attachments node in
     * @return the attachments node (not null)
     */
    protected Node getAttachmentsNode(Scene scene) {
        if (attachedNode == null) {
            attachedNode = scene.createNode();
            //attachedNode.setUserData("AttachedBone", this); // userdata abuse
            //We don't want the node to have bone matrices set by a parent node so we force them to null
            attachedNode.set(BoneMatrices.class, null, InheritMode.OffIgnoreParent);
        }
        return attachedNode;
    }

    /**
     * Access the initial transform.
     *
     * @return the pre-existing instance
     */
    @Deprecated
    public Transform getInitialTransform() {
        return initialTransform;
    }

    /**
     * Access the local transform.
     *
     * @return the pre-existing instance
     */
    @Override
    public Transform getLocalTransform() {
        return localTransform;
    }

    /**
     * Determine the model transform.
     *
     * @return a shared instance
     */
    public Transform getModelTransform() {
        return jointModelTransform;
    }

    /**
     * Determine the inverse model bind matrix.
     *
     * @return the pre-existing instance
     */
    public Matrix4f getInverseModelBindMatrix() {
        return inverseModelBindMatrix;
    }

    /**
     * Determine this joint's index in the Armature that contains it.
     *
     * @return an index (&ge;0)
     */
    public int getId() {
        return id;
    }

    /**
     * Alter this joint's index in the Armature that contains it.
     *
     * @param id the desired index (&ge;0)
     */
    public void setId(int id) {
        this.id = id;
    }

}
