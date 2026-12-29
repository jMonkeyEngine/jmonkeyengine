/*
 * Copyright (c) 2009-2023 jMonkeyEngine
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

import com.jme3.math.*;
import com.jme3.camera.ViewPort;
import com.jme3.mesh.Mesh;
import com.jme3.util.TempVars;
import com.jme3.util.collections.IntList;
import com.jme3.util.struct.StructArray;
import com.jme3.util.struct.Std430Struct;
import com.jme3.util.struct.StructList;
import com.jme3.util.struct.ValueArray;
import com.jme3.buffer.BufferType;
import com.jme3.memory.MemoryAllocator;
import com.jme3.buffer.BufferDescription;
import com.jme3.buffer.GpuBuffer;
import com.jme3.memory.MemoryTracker;
import com.jme3.memory.ExactMemoryTracker;
import com.jme3.commands.CommandBuffer;
import com.jme3.mesh.CommonAttributes;
import com.jme3.scene.controls.Control;
import com.jme3.scene.InheritMode;
import com.jme3.scene.Node;
import com.jme3.scene.Scene;
import com.jme3.scene.properties.BoneMatrices;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The Skinning control deforms a model according to an armature, It handles the
 * computation of the deformation matrices and performs the transformations on
 * the mesh
 * <p>
 * It can perform software skinning or Hardware skinning. Hardware skinning writes the skinning
 * matrices to a range of the {@link #getBoneMatrixBuffer(MemoryAllocator) bone matrix buffer}
 * shared by all controls using the same allocator, and pushes that range to the controlled
 * node's subtree as the {@link BoneMatrices} property, for techniques to read. Software skinning transforms the bind
 * pose ({@link CommonAttributes#bindPosition}, {@link CommonAttributes#bindNormal}, and
 * {@link CommonAttributes#bindTangent}) of each target mesh on the CPU, so it only deforms
 * meshes that have those attributes.
 *
 * @author Rémy Bouquet Based on SkeletonControl by Kirill Vainer
 */
public class SkinningControl implements Control {

    private static final Logger logger = Logger.getLogger(SkinningControl.class.getName());

    /**
     * Maximum number of joints supported by hardware skinning.
     */
    private static final int MAX_HW_JOINTS = 255;

    /**
     * Bone matrix buffer of each allocator used by a hardware-skinned control.
     */
    private static final Map<MemoryAllocator, BoneMatrixBuffer> boneMatrixBuffers = new IdentityHashMap<>();

    private final MemoryAllocator allocator;
    private Node node;

    /**
     * The armature of the model.
     */
    private final Armature armature;

    /**
     * Ids of the nodes in the controlled subtree whose meshes are deformed by this control.
     */
    private final IntList targets = new IntList();

    /**
     * Used to track when a mesh was updated. Meshes are only updated once per frame, however
     * many viewports render them.
     */
    private boolean wasMeshUpdated = false;

    /**
     * User wishes to use hardware skinning if available.
     */
    private boolean hwSkinningDesired = true;

    /**
     * Hardware skinning is currently being used.
     */
    private boolean hwSkinningEnabled = false;

    /**
     * Software skinning has warned that a target mesh has no bind pose to deform.
     */
    private boolean warnedNoBindPose = false;

    /**
     * Index of this control's first matrix in the bone matrix buffer, or -1 if this control
     * holds no range of it.
     */
    private int boneMatrixStart = -1;

    /**
     * Creates an armature control. The list of targets will be acquired
     * automatically when the control is attached to a node.
     *
     * @param armature the armature
     * @param allocator allocator of the bone matrix buffer used for hardware skinning
     */
    public SkinningControl(Armature armature, MemoryAllocator allocator) {
        if (armature == null) {
            throw new IllegalArgumentException("armature cannot be null");
        }
        this.armature = armature;
        this.allocator = allocator;
    }

    /**
     * Gets the buffer holding the skinning matrices of every hardware-skinned control using
     * {@code allocator}, as std430 {@code mat4} elements, for binding as a storage buffer. The
     * description covers every matrix in use, and its buffer is replaced when it grows, so it
     * should be bound by description rather than by its current buffer.
     *
     * @param allocator allocator the controls were created with
     * @return the bone matrix buffer, or null if no control using {@code allocator} has been
     * hardware skinned
     * @see BoneMatrices
     */
    public static BufferDescription getBoneMatrixBuffer(MemoryAllocator allocator) {
        BoneMatrixBuffer buffer = boneMatrixBuffers.get(allocator);
        return buffer != null ? buffer.matrices : null;
    }

    private void switchToHardware(CommandBuffer cmd) {
        int count = armature.getJointCount();
        boneMatrixStart = boneMatrixBuffers.computeIfAbsent(allocator, BoneMatrixBuffer::new).acquire(count);
        node.set(BoneMatrices.class, new Vector2i(boneMatrixStart, count), InheritMode.Push);

        // software skinning may have deformed the meshes, which hardware skinning deforms from the bind pose
        Scene scene = node.getScene();
        for (int i = 0; i < targets.size(); i++) {
            restoreBindPose(cmd, scene.getMesh(targets.get(i)));
        }
    }

    private void switchToSoftware() {
        node.set(BoneMatrices.class, null);
        boneMatrixBuffers.get(allocator).release(boneMatrixStart, armature.getJointCount());
        boneMatrixStart = -1;
    }

    private boolean isHardwareSupported() {
        return armature.getJointCount() <= MAX_HW_JOINTS;
    }

    /**
     * Specifies if hardware skinning is preferred. If it is preferred and
     * supported, it shall be enabled.  If it's not preferred, or not
     * supported, then it shall be disabled.
     *
     * @param preferred true to prefer hardware skinning, false to prefer
     * software skinning (default=true)
     * @see #isHardwareSkinningUsed()
     */
    public void setHardwareSkinningPreferred(boolean preferred) {
        hwSkinningDesired = preferred;
    }

    /**
     * Tests whether hardware skinning is preferred.
     *
     * @return True if hardware skinning is preferable to software skinning.
     * Set to true by default.
     * @see #setHardwareSkinningPreferred(boolean)
     */
    public boolean isHardwareSkinningPreferred() {
        return hwSkinningDesired;
    }

    /**
     * Tests whether hardware skinning is in use.
     *
     * @return True is hardware skinning is activated and is currently used, false otherwise.
     */
    public boolean isHardwareSkinningUsed() {
        return hwSkinningEnabled;
    }

    @Override
    public void onAttached(Node node) {
        this.node = node;
        hwSkinningEnabled = false;
        wasMeshUpdated = false;
        updateTargets();
    }

    @Override
    public void onDetached(Node node) {
        if (hwSkinningEnabled) {
            switchToSoftware();
            hwSkinningEnabled = false;
        }
        targets.clear();
        this.node = null;
    }

    private void controlRenderSoftware(CommandBuffer cmd) {
        Matrix4f[] offsetMatrices = armature.computeSkinningMatrices();
        Scene scene = node.getScene();
        for (int i = 0; i < targets.size(); i++) {
            applySoftwareSkinning(cmd, scene.getMesh(targets.get(i)), offsetMatrices);
        }
    }

    private void controlRenderHardware(CommandBuffer cmd) {
        boneMatrixBuffers.get(allocator).write(cmd, boneMatrixStart, armature.computeSkinningMatrices());
    }

    @Override
    public void render(CommandBuffer cmd, ViewPort vp) {
        if (!wasMeshUpdated) {
            updateTargets();

            boolean useHardware = hwSkinningDesired && isHardwareSupported();
            if (useHardware && !hwSkinningEnabled) {
                switchToHardware(cmd);
                hwSkinningEnabled = true;
            } else if (!useHardware && hwSkinningEnabled) {
                switchToSoftware();
                hwSkinningEnabled = false;
            }

            if (hwSkinningEnabled) {
                controlRenderHardware(cmd);
            } else {
                controlRenderSoftware(cmd);
            }

            wasMeshUpdated = true;
        }
    }

    @Override
    public void update(Node node, float tpf) {
        wasMeshUpdated = false;
        armature.update();
    }

    /**
     * Access the attachments node of the named bone. If the bone doesn't
     * already have an attachments node, create one and attach it to the scene
     * graph. Models and effects attached to the attachments node will follow
     * the bone's motions.
     *
     * @param jointName the name of the joint
     * @return the attachments node of the joint
     * @throws IllegalStateException if this control is not attached to a node
     */
    public Node getAttachmentsNode(String jointName) {
        Joint b = armature.getJoint(jointName);
        if (b == null) {
            throw new IllegalArgumentException("Given bone name does not exist "
                    + "in the armature.");
        }
        if (node == null) {
            throw new IllegalStateException("Control is not attached to a node.");
        }

        Node n = b.getAttachmentsNode(node.getScene());
        node.attachChild(n);

        return n;
    }

    /**
     * returns the armature of this control
     *
     * @return the pre-existing instance
     */
    public Armature getArmature() {
        return armature;
    }

    /**
     * Enumerate the target meshes of this control.
     *
     * @return a new array
     * @deprecated useless and inefficient, use the targets list directly
     */
    @Deprecated
    public Mesh[] getTargets() {
        Mesh[] result = new Mesh[targets.size()];
        Scene scene = node.getScene();
        for (int i = 0; i < result.length; i++) {
            result[i] = scene.getMesh(targets.get(i));
        }
        return result;
    }

    /**
     * Copies the bind pose of {@code mesh} into its position, normal, and tangent
     * attributes, undoing any software skinning.
     *
     * @param cmd command buffer the flushes are recorded into
     * @param mesh the mesh
     */
    private void restoreBindPose(CommandBuffer cmd, Mesh mesh) {
        if (!mesh.containsVertexAttribute(CommonAttributes.bindPosition)) {
            return;
        }
        GpuBuffer flushed = copyAttribute(cmd, mesh, CommonAttributes.bindPosition, CommonAttributes.position, new Vector3f(), null);
        if (mesh.containsVertexAttribute(CommonAttributes.bindNormal)) {
            flushed = copyAttribute(cmd, mesh, CommonAttributes.bindNormal, CommonAttributes.normal, new Vector3f(), flushed);
        }
        if (mesh.containsVertexAttribute(CommonAttributes.bindTangent)) {
            copyAttribute(cmd, mesh, CommonAttributes.bindTangent, CommonAttributes.tangent, new Vector4f(), flushed);
        }
    }

    /**
     * Copies every value of the {@code src} attribute into the {@code dst} attribute and
     * flushes the buffer holding {@code dst}, unless it is {@code flushed}.
     *
     * @return the buffer holding {@code dst}
     */
    private <T> GpuBuffer copyAttribute(CommandBuffer cmd, Mesh mesh, String src, String dst, T tmp, GpuBuffer flushed) {
        ValueArray<T> from = mesh.getVertexAttribute(src).values();
        ValueArray<T> to = mesh.getVertexAttribute(dst).values();
        for (int v = 0; v < to.length(); v++) {
            to.set(v, from.get(v, tmp));
        }
        GpuBuffer buffer = to.getStructArray().getBuffer();
        if (buffer != flushed) {
            buffer.flushCache(cmd);
        }
        return buffer;
    }

    /**
     * Specific method for skinning with tangents to avoid cluttering the
     * classic skinning calculation with null checks that would slow down the
     * process even if tangents don't have to be computed. Also the iteration
     * has additional indexes since tangent has 4 components instead of 3 for
     * pos and norm
     *
     * @param cmd            command buffer the flushes are recorded into
     * @param mesh           the mesh
     * @param offsetMatrices the offsetMatrices to apply
     */
    private void applySoftwareSkinning(CommandBuffer cmd, Mesh mesh, Matrix4f[] offsetMatrices) {

        if (!mesh.containsVertexAttribute(CommonAttributes.bindPosition)
                || !mesh.containsVertexAttribute(CommonAttributes.bindNormal)) {
            if (!warnedNoBindPose) {
                warnedNoBindPose = true;
                logger.log(Level.WARNING, "Cannot software skin a mesh without {0} and {1} attributes.",
                        new Object[]{CommonAttributes.bindPosition, CommonAttributes.bindNormal});
            }
            return;
        }

        TempVars vars = TempVars.get();

        ValueArray<Vector3f> pos = mesh.getVertexAttribute(CommonAttributes.position).values();
        ValueArray<Vector3f> norm = mesh.getVertexAttribute(CommonAttributes.normal).values();
        ValueArray<Vector4i> indices = mesh.getVertexAttribute(CommonAttributes.boneIndex).values();
        ValueArray<Vector4f> weight = mesh.getVertexAttribute(CommonAttributes.boneWeight).values();
        Vector3f p = vars.vect1;
        Vector3f n = vars.vect2;
        Vector4f w = vars.vect4f2;
        Vector4i i = vars.vect4i1;

        ValueArray<Vector3f> bindPos = mesh.getVertexAttribute(CommonAttributes.bindPosition).values();
        ValueArray<Vector3f> bindNorm = mesh.getVertexAttribute(CommonAttributes.bindNormal).values();

        Vector4f t = vars.vect4f1;
        ValueArray<Vector4f> tan = null;
        ValueArray<Vector4f> bindTan = null;
        if (mesh.containsVertexAttribute(CommonAttributes.tangent)
                && mesh.containsVertexAttribute(CommonAttributes.bindTangent)) {
            tan = mesh.getVertexAttribute(CommonAttributes.tangent).values();
            bindTan = mesh.getVertexAttribute(CommonAttributes.bindTangent).values();
        }

        for (int v = 0, vertexCount = mesh.getVertexCount(); v < vertexCount; v++) {
            weight.get(v, w);
            if (w.x == 0f) continue;
            indices.get(v, i);
            bindPos.get(v, p);
            bindNorm.get(v, n);
            if (tan != null) {
                bindTan.get(v, t);
            }
            float rx = 0, ry = 0, rz = 0, rnx = 0, rny = 0, rnz = 0, rtx = 0, rty = 0, rtz = 0;
            for (int boneWeightIndex = 0; boneWeightIndex < 4; boneWeightIndex++) {
                float boneWeight = w.get(boneWeightIndex);
                Matrix4f mat = offsetMatrices[i.get(boneWeightIndex)];
                // transform position
                rx += (mat.m00 * p.x + mat.m01 * p.y + mat.m02 * p.z + mat.m03) * boneWeight;
                ry += (mat.m10 * p.x + mat.m11 * p.y + mat.m12 * p.z + mat.m13) * boneWeight;
                rz += (mat.m20 * p.x + mat.m21 * p.y + mat.m22 * p.z + mat.m23) * boneWeight;
                // transform normal
                rnx += (n.x * mat.m00 + n.y * mat.m01 + n.z * mat.m02) * boneWeight;
                rny += (n.x * mat.m10 + n.y * mat.m11 + n.z * mat.m12) * boneWeight;
                rnz += (n.x * mat.m20 + n.y * mat.m21 + n.z * mat.m22) * boneWeight;
                // transform tangent (xyz only)
                if (tan != null) {
                    rtx += (t.x * mat.m00 + t.y * mat.m01 + t.z * mat.m02) * boneWeight;
                    rty += (t.x * mat.m10 + t.y * mat.m11 + t.z * mat.m12) * boneWeight;
                    rtz += (t.x * mat.m20 + t.y * mat.m21 + t.z * mat.m22) * boneWeight;
                }
            }
            pos.set(v, p.set(rx, ry, rz));
            norm.set(v, n.set(rnx, rny, rnz));
            if (tan != null) {
                tan.set(v, t.set(rtx, rty, rtz, t.w));
            }
        }
        vars.release();

        // position, normal, and tangent may share a vertex buffer
        GpuBuffer posBuffer = pos.getStructArray().getBuffer();
        GpuBuffer normBuffer = norm.getStructArray().getBuffer();
        posBuffer.flushCache(cmd);
        if (normBuffer != posBuffer) {
            normBuffer.flushCache(cmd);
        }
        if (tan != null) {
            GpuBuffer tanBuffer = tan.getStructArray().getBuffer();
            if (tanBuffer != posBuffer && tanBuffer != normBuffer) {
                tanBuffer.flushCache(cmd);
            }
        }
    }

    /**
     * Updates the lists of animation targets.
     */
    private void updateTargets() {
        targets.clear();
        Scene scene = node.getScene();
        for (int n : node.depthFirst()) {
            Mesh m = scene.getMesh(n);
            if (m != null && m.isBoneAnimated()) {
                targets.add(n);
            }
        }
    }

    /**
     * Bone matrices of every hardware-skinned control using one allocator. Each control holds
     * a contiguous range of matrices, one per joint, while it uses hardware skinning.
     */
    private static class BoneMatrixBuffer {

        private static final int INITIAL_CAPACITY = 256;

        private final StructList<BoneMatrix> matrices;

        /**
         * Ranges of {@link #matrices} acquired by controls, in matrices. Everything else
         * within the length of {@link #matrices} is free.
         */
        private final MemoryTracker used = new ExactMemoryTracker();

        private BoneMatrixBuffer(MemoryAllocator allocator) {
            matrices = StructArray.listStd430(new BoneMatrix(), INITIAL_CAPACITY,
                    bytes -> allocator.createBuffer(BufferType.Dynamic, bytes, GpuBuffer.Role.Storage));
        }

        /**
         * Acquires the first free range large enough for {@code count} matrices, extending
         * the length of the buffer if there is none.
         *
         * @return index of the first matrix of the range
         */
        private int acquire(int count) {
            // the gap before each used range, or after the last one
            int start = 0;
            for (MemoryTracker.Island i : used) {
                if (i.getStart() - start >= count) {
                    break;
                }
                start = i.getEnd();
            }
            used.add(start, count);
            matrices.ensureLength(start + count);
            return start;
        }

        private void release(int start, int count) {
            used.remove(start, count);
        }

        private void write(CommandBuffer cmd, int start, Matrix4f[] values) {
            for (int i = 0; i < values.length; i++) {
                matrices.index(start + i).matrix.set(values[i]);
            }
            matrices.getBuffer().flushCache(cmd);
        }

    }

    private static class BoneMatrix extends Std430Struct {

        final Mat4Field matrix = add(new Mat4Field());

    }

}
