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

import com.jme3.math.Vector4f;
import com.jme3.math.Vector4i;
import com.jme3.renderer.ViewPort;
import com.jme3.scene.Mesh;
import com.jme3.scene.mesh.MorphTarget;
import com.jme3.util.collections.IntList;
import com.jme3.util.struct.Std430Struct;
import com.jme3.vulkan.alloc.MemoryAllocator;
import com.jme3.vulkan.buffer.BufferDescription;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.commands.Commands;
import com.jme3.vulkan.mesh.CommonAttributes;
import com.jme3.vulkan.scene.Control;
import com.jme3.vulkan.scene.Node;
import com.jme3.vulkan.scene.Scene;
import com.jme3.vulkan.scene.properties.MorphState;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * A control that handles morph animation for the Position, Normal and Tangent attributes of
 * the meshes in the controlled node's subtree, using one set of {@link MorphWeights}.
 * <p>
 * Morphing is done on the GPU from two storage buffers shared by every control using the same
 * allocator: the {@link #getDeltaBuffer delta buffer}, holding the morph target deltas of each
 * morphed mesh once however many controls morph it, and the {@link #getWeightBuffer weight
 * buffer}, holding each control's weights. Each morphed node is given a {@link MorphState}
 * locating its data in those buffers, which shaders read to morph its vertices.
 * <p>
 * Only meshes with as many morph targets as there are weights are morphed. Targets are gathered
 * when the control is attached to a node; if morphed nodes are attached to or detached from the
 * subtree afterward, or their meshes' morph targets change, call {@link #refreshTargets()}.
 *
 * @author Rémy Bouquet
 */
public class MorphControl implements Control {

    private static final Logger logger = Logger.getLogger(MorphControl.class.getName());

    /**
     * Attributes a morph target can have deltas for, in the order they are stored per target.
     */
    private static final String[] ATTRIBUTES = {CommonAttributes.position, CommonAttributes.normal, CommonAttributes.tangent};

    /**
     * Morph buffers of each allocator used by a control.
     */
    private static final Map<MemoryAllocator, MorphBuffers> morphBuffers = new IdentityHashMap<>();

    private final MorphWeights weights;
    private final MemoryAllocator allocator;
    private Node node;
    private boolean approximateTangents = true;

    /**
     * Ids of the morphed nodes in the controlled subtree, and the delta range of each one's mesh.
     */
    private final IntList targets = new IntList();
    private final List<DeltaRange> targetDeltas = new ArrayList<>();

    /**
     * Index of this control's first weight in the weight buffer, or -1 if this control holds no
     * range of it.
     */
    private int weightStart = -1;
    /**
     * {@link MorphWeights#getVersion() Version} of the weights last written to the weight buffer.
     */
    private int writtenVersion;

    /**
     * Creates a morph control. The meshes to morph are gathered when the control is attached
     * to a node.
     *
     * @param weights weights of the morph targets
     * @param allocator allocator of the shared morph buffers
     */
    public MorphControl(MorphWeights weights, MemoryAllocator allocator) {
        if (weights == null) {
            throw new IllegalArgumentException("weights cannot be null");
        }
        this.weights = weights;
        this.allocator = allocator;
    }

    /**
     * Gets the buffer holding the morph target deltas of every mesh morphed by a control using
     * {@code allocator}, as std430 {@code vec4} elements whose {@code w} is zero, for binding as a
     * storage buffer. Its buffer is replaced when it grows, so it should be bound by description
     * rather than by its current buffer.
     *
     * @param allocator allocator the controls were created with
     * @return the delta buffer, or null if no control using {@code allocator} has been attached
     * @see MorphState
     */
    public static BufferDescription getDeltaBuffer(MemoryAllocator allocator) {
        MorphBuffers buffers = morphBuffers.get(allocator);
        return buffers != null ? buffers.deltas.deltas.getList() : null;
    }

    /**
     * Gets the buffer holding the weights of every control using {@code allocator}, as std430
     * {@code float} elements, for binding as a storage buffer. Its buffer is replaced when it
     * grows, so it should be bound by description rather than by its current buffer.
     *
     * @param allocator allocator the controls were created with
     * @return the weight buffer, or null if no control using {@code allocator} has been attached
     * @see MorphState
     */
    public static BufferDescription getWeightBuffer(MemoryAllocator allocator) {
        MorphBuffers buffers = morphBuffers.get(allocator);
        return buffers != null ? buffers.weights.getList() : null;
    }

    @Override
    public void onAttached(Node node) {
        this.node = node;
        MorphBuffers buffers = morphBuffers.computeIfAbsent(allocator, MorphBuffers::new);
        weightStart = buffers.weights.acquire(weights.getCount());
        // the new range holds stale weights
        writtenVersion = weights.getVersion() - 1;
        gatherTargets();
    }

    @Override
    public void onDetached(Node node) {
        releaseTargets();
        morphBuffers.get(allocator).weights.release(weightStart, weights.getCount());
        weightStart = -1;
        this.node = null;
    }

    @Override
    public void update(Node node, float tpf) {
    }

    @Override
    public void render(CommandBuffer cmd, ViewPort vp) {
        if (weights.getVersion() != writtenVersion) {
            SharedStructBuffer<Weight> buffer = morphBuffers.get(allocator).weights;
            float[] w = weights.getWeights();
            for (int i = 0; i < w.length; i++) {
                buffer.index(weightStart + i).value.set(w[i]);
            }
            buffer.flush(cmd);
            writtenVersion = weights.getVersion();
        }
    }

    /**
     * Gathers the morphed meshes in the controlled subtree again, uploading the deltas of any
     * mesh not yet morphed by a control. Call after morphed nodes are attached to or detached
     * from the subtree, or after the morph targets of a morphed mesh change.
     */
    public void refreshTargets() {
        if (node != null) {
            releaseTargets();
            gatherTargets();
        }
    }

    private void gatherTargets() {
        Scene scene = node.getScene();
        MorphState state = scene.getComponent(MorphState.class);
        MorphDeltas deltas = morphBuffers.get(allocator).deltas;
        for (int n : node.depthFirst()) {
            Mesh mesh = scene.getMesh(n);
            if (mesh == null || !mesh.hasMorphTargets()) {
                continue;
            }
            int count = mesh.getMorphTargets().size();
            if (count != weights.getCount()) {
                logger.log(Level.WARNING, "Cannot morph a mesh with {0} morph targets using {1} weights.",
                        new Object[]{count, weights.getCount()});
                continue;
            }
            DeltaRange range = deltas.acquire(mesh, getAttributeCount(mesh));
            targets.add(n);
            targetDeltas.add(range);
            state.set(n, new Vector4i(weightStart, range.start, count, range.attributes));
        }
    }

    private void releaseTargets() {
        MorphState state = node.getScene().getComponent(MorphState.class);
        MorphDeltas deltas = morphBuffers.get(allocator).deltas;
        for (int i = 0; i < targets.size(); i++) {
            state.set(targets.get(i), null);
            deltas.release(targetDeltas.get(i));
        }
        targets.clear();
        targetDeltas.clear();
    }

    /**
     * Counts the attributes stored per target for {@code mesh}: position, then normal if any
     * target has normal deltas, then tangent if any target has tangent deltas and tangents are
     * not approximated.
     */
    private int getAttributeCount(Mesh mesh) {
        int count = 1;
        for (MorphTarget t : mesh.getMorphTargets()) {
            if (!approximateTangents && t.hasDeltas(CommonAttributes.tangent)) {
                return 3;
            }
            if (t.hasDeltas(CommonAttributes.normal)) {
                count = 2;
            }
        }
        return count;
    }

    /**
     * Alter whether this Control approximates tangents. If true, tangent deltas are not
     * uploaded, leaving the shader to approximate morphed tangents.
     *
     * @param approximateTangents true to approximate tangents, false to morph them with the
     * targets' tangent deltas
     */
    public void setApproximateTangents(boolean approximateTangents) {
        if (this.approximateTangents != approximateTangents) {
            this.approximateTangents = approximateTangents;
            refreshTargets();
        }
    }

    /**
     * Test whether this Control approximates tangents.
     *
     * @return true if approximating tangents, false if morphing them with the targets'
     * tangent deltas
     */
    public boolean isApproximateTangents() {
        return approximateTangents;
    }

    /**
     * @return the weights applied by this control
     */
    public MorphWeights getWeights() {
        return weights;
    }

    /**
     * Shared morph buffers of one allocator.
     */
    private static class MorphBuffers {

        private final SharedStructBuffer<Weight> weights;
        private final MorphDeltas deltas;

        private MorphBuffers(MemoryAllocator allocator) {
            weights = new SharedStructBuffer<>(new Weight(), 256, allocator);
            deltas = new MorphDeltas(allocator);
        }

    }

    /**
     * Morph target deltas of every morphed mesh. A mesh's deltas are uploaded once for each
     * attribute count it is morphed with, and freed when no control morphs it anymore.
     */
    private static class MorphDeltas {

        private final SharedStructBuffer<Delta> deltas;
        // ranges of each mesh, by attribute count minus one
        private final Map<Mesh, DeltaRange[]> ranges = new IdentityHashMap<>();

        private MorphDeltas(MemoryAllocator allocator) {
            deltas = new SharedStructBuffer<>(new Delta(), 4096, allocator);
        }

        private DeltaRange acquire(Mesh mesh, int attributes) {
            DeltaRange[] meshRanges = ranges.computeIfAbsent(mesh, m -> new DeltaRange[ATTRIBUTES.length]);
            DeltaRange range = meshRanges[attributes - 1];
            if (range == null) {
                List<MorphTarget> targets = mesh.getMorphTargets();
                int vertices = mesh.getVertexCount();
                int count = vertices * targets.size() * attributes;
                range = new DeltaRange(mesh, deltas.acquire(count), count, attributes);
                upload(range.start, targets, vertices, attributes);
                meshRanges[attributes - 1] = range;
            }
            range.references++;
            return range;
        }

        private void release(DeltaRange range) {
            if (--range.references > 0) {
                return;
            }
            deltas.release(range.start, range.count);
            DeltaRange[] meshRanges = ranges.get(range.mesh);
            meshRanges[range.attributes - 1] = null;
            for (DeltaRange r : meshRanges) {
                if (r != null) {
                    return;
                }
            }
            ranges.remove(range.mesh);
        }

        /**
         * Writes the deltas of {@code targets} starting at {@code start}, laid out as
         * described by {@link MorphState}. Missing deltas are written as zero.
         */
        private void upload(int start, List<MorphTarget> targets, int vertices, int attributes) {
            Vector4f tmp = new Vector4f();
            int index = start;
            for (int v = 0; v < vertices; v++) {
                for (MorphTarget t : targets) {
                    for (int a = 0; a < attributes; a++) {
                        float[] d = t.getDeltas(ATTRIBUTES[a]);
                        int i = v * 3;
                        if (d != null && i + 2 < d.length) {
                            tmp.set(d[i], d[i + 1], d[i + 2], 0f);
                        } else {
                            tmp.set(0f, 0f, 0f, 0f);
                        }
                        deltas.index(index++).value.set(tmp);
                    }
                }
            }
            try (Commands.Session s = Commands.acquire()) {
                deltas.flush(s.get());
            }
        }

    }

    /**
     * Range of the delta buffer holding one mesh's deltas for one attribute count.
     */
    private static class DeltaRange {

        private final Mesh mesh;
        private final int start, count, attributes;
        private int references = 0;

        private DeltaRange(Mesh mesh, int start, int count, int attributes) {
            this.mesh = mesh;
            this.start = start;
            this.count = count;
            this.attributes = attributes;
        }

    }

    private static class Weight extends Std430Struct {
        final FloatField value = add(new FloatField());
    }

    private static class Delta extends Std430Struct {
        final Vec4Field value = add(new Vec4Field());
    }

}
