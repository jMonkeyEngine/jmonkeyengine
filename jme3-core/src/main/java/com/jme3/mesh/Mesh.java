/*
 * Copyright (c) 2009-2022 jMonkeyEngine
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
package com.jme3.mesh;

import com.jme3.bounding.BoundingVolume;
import com.jme3.math.Triangle;
import com.jme3.math.Vector3f;
import com.jme3.util.struct.*;
import com.jme3.mesh.lod.LodSelector;
import com.jme3.scene.properties.LodSelectorType;
import com.jme3.pipeline.FaceWinding;
import com.jme3.pipeline.Topology;
import org.checkerframework.checker.nullness.qual.Nullable;

import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * Stores the vertex, index, and instance data for drawing indexed meshes.
 *
 * @author codex
 */
public interface Mesh {

    /**
     * Sets the index buffer.
     *
     * @param buffer index buffer, or null to draw without indices
     */
    void setIndexBuffer(IdxBuffer buffer);

    /**
     * Returns the index buffer.
     *
     * @return index buffer, or null if this mesh is drawn without indices
     */
    IdxBuffer getIndexBuffer();

    /**
     * Sets the selector that chooses which LOD of the {@link #getIndexBuffer() index buffer} to
     * draw, for nodes that do not set their own {@link LodSelectorType selector}. Selectors keep
     * no state, so this can be shared by every node rendering the mesh.
     *
     * @param selector default LOD selector, or null to draw LOD 0 by default
     */
    void setLodSelector(@Nullable LodSelector selector);

    /**
     * Returns the default LOD selector.
     *
     * @return default LOD selector, or null if nodes without their own selector draw LOD 0
     * @see #setLodSelector(LodSelector)
     */
    LodSelector getLodSelector();

    /**
     * Adds a buffer advancing per vertex.
     *
     * @param vertexBuffer buffer
     */
    void addVertexBuffer(StructArray<? extends Struct> vertexBuffer);

    /**
     * Adds a buffer advancing per instance.
     *
     * @param instanceBuffer buffer
     */
    void addInstanceBuffer(StructArray<? extends Struct> instanceBuffer);

    /**
     * Returns the per-vertex buffers.
     *
     * @return vertex buffers
     */
    Collection<StructArray<? extends Struct>> getVertexBuffers();

    /**
     * Returns the per-instance buffers.
     *
     * @return instance buffers
     */
    Collection<StructArray<? extends Struct>> getInstanceBuffers();

    /**
     * Gets the fields {@link VertexAttr#getField() carried} by the vertex attribute named
     * {@code name}, one per vertex, e.g. to read its values with {@link FieldArray#values()}.
     *
     * @param name attribute name
     * @param <F> type of the field the attribute carries
     * @return fields of the attribute
     * @throws NullPointerException if no vertex buffer has the attribute
     */
    @SuppressWarnings("unchecked")
    default <F extends StructField> FieldArray<F> getVertexAttribute(String name) {
        for (StructArray<? extends Struct> vb : getVertexBuffers()) {
            int i = 0;
            for (StructField f : vb.getStruct().getFields()) {
                VertexAttr<?> attr = (VertexAttr<?>)f;
                if (attr.getName().equals(name)) {
                    int fieldIndex = i; // avoid "lamda variable must be final" compile error
                    return vb.field(s -> (F)((VertexAttr<?>)s.getFields().get(fieldIndex)).getField());
                }
                i++;
            }
        }
        throw new NullPointerException("Attribute not found: " + name);
    }

    /**
     * Gets the fields {@link VertexAttr#getField() carried} by the instance attribute named
     * {@code name}, one per instance, e.g. to read its values with {@link FieldArray#values()}.
     *
     * @param name attribute name
     * @param <F> type of the field the attribute carries
     * @return fields of the attribute
     * @throws NullPointerException if no instance buffer has the attribute
     */
    @SuppressWarnings("unchecked")
    default <F extends StructField> FieldArray<F> getInstanceAttribute(String name) {
        for (StructArray<? extends Struct> vb : getInstanceBuffers()) {
            int i = 0;
            for (StructField f : vb.getStruct().getFields()) {
                VertexAttr<?> attr = (VertexAttr<?>)f;
                if (attr.getName().equals(name)) {
                    int fieldIndex = i; // avoid "lamda variable must be final" compile error
                    return vb.field(s -> (F)((VertexAttr<?>)s.getFields().get(fieldIndex)).getField());
                }
                i++;
            }
        }
        throw new NullPointerException("Attribute not found: " + name);
    }

    /**
     * Tests whether a vertex buffer has an attribute.
     *
     * @param name attribute name
     * @return true if found
     */
    default boolean containsVertexAttribute(String name) {
        for (StructArray<? extends Struct> vb : getVertexBuffers()) {
            for (StructField f : vb.getStruct().getFields()) {
                VertexAttr<?> a = (VertexAttr<?>)f;
                if (a.getName().equals(name)) return true;
            }
        }
        return false;
    }

    /**
     * Tests whether an instance buffer has an attribute.
     *
     * @param name attribute name
     * @return true if found
     */
    default boolean containsInstanceAttribute(String name) {
        for (StructArray<? extends Struct> vb : getInstanceBuffers()) {
            for (StructField f : vb.getStruct().getFields()) {
                VertexAttr<?> a = (VertexAttr<?>)f;
                if (a.getName().equals(name)) return true;
            }
        }
        return false;
    }

    /**
     * Returns the number of vertices, the length of any vertex buffer.
     *
     * @return vertex count, or 0 without vertex buffers
     */
    default int getVertexCount() {
        return getVertexBuffers().stream().findAny().map(StructArray::length).orElse(0);
    }

    /**
     * Returns the number of instances, the length of any instance buffer.
     *
     * @return instance count, or 0 without instance buffers
     */
    default int getInstanceCount() {
        return getInstanceBuffers().stream().findAny().map(StructArray::length).orElse(0);
    }

    /**
     * Returns the number of triangles, assuming a triangle list.
     *
     * @return index count, or vertex count without indices, divided by 3
     */
    default int getTriangleCount() {
        IdxBuffer idx = getIndexBuffer();
        return idx != null ? idx.getIndexCount() / 3 : getVertexCount() / 3;
    }

    /**
     * Gets this mesh's required position data: the vertex buffer containing
     * {@link CommonAttributes#position}, paired with that attribute itself via
     * {@link FieldArray}. Every mesh is required to have position data, so
     * implementations must guarantee this never returns null.
     *
     * @return position field array
     */
    FieldArray<? extends ValueField<Vector3f>> getPosition();

    /**
     * Sets the primitive topology.
     *
     * @param topology topology
     */
    void setTopology(Topology topology);

    /**
     * Sets which winding is front facing.
     *
     * @param winding winding
     */
    void setFaceWinding(FaceWinding winding);

    /**
     * Sets whether a special index value restarts strip primitives.
     *
     * @param primitiveRestart true to enable
     */
    void setPrimitiveRestart(boolean primitiveRestart);

    /**
     * Returns the model space bounds.
     *
     * @return bounds
     */
    BoundingVolume getBounds();

    /**
     * Returns the primitive topology.
     *
     * @return topology
     */
    Topology getTopology();

    /**
     * Returns which winding is front facing.
     *
     * @return winding
     */
    FaceWinding getFaceWinding();

    /**
     * Tests whether primitive restart is enabled.
     *
     * @return true if enabled
     */
    boolean isPrimitiveRestart();

    /**
     * Returns the number of LOD levels of the index buffer.
     *
     * @return LOD count
     */
    int getNumLodLevels();

    /**
     * Gets the morph targets of this mesh, in the order their weights are given.
     *
     * @return unmodifiable list of morph targets, empty if this mesh has none
     */
    default List<MorphTarget> getMorphTargets() {
        return Collections.emptyList();
    }

    /**
     * Adds a morph target to this mesh.
     *
     * @param target target to add
     * @throws UnsupportedOperationException if this mesh does not support morph targets
     */
    default void addMorphTarget(MorphTarget target) {
        throw new UnsupportedOperationException("Mesh does not support morph targets.");
    }

    /**
     * Removes every morph target from this mesh.
     */
    default void clearMorphTargets() {}

    /**
     * Tests whether this mesh has morph targets.
     *
     * @return true if this mesh has at least one morph target
     */
    default boolean hasMorphTargets() {
        return !getMorphTargets().isEmpty();
    }

    /**
     * Reads a triangle.
     *
     * @param triangleIndex triangle index
     * @param store triangle to store the result in, or null for a new one
     * @return the triangle
     */
    Triangle getTriangle(int triangleIndex, Triangle store);

    /**
     * Tests whether the mesh has bone indices for skinning.
     *
     * @return true if bone animated
     */
    default boolean isBoneAnimated() {
        return containsVertexAttribute(CommonAttributes.boneIndex) || containsVertexAttribute(CommonAttributes.HWBoneIndex);
    }

}
