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
package com.jme3.scene;

import com.jme3.bounding.BoundingVolume;
import com.jme3.math.Triangle;
import com.jme3.math.Vector3f;
import com.jme3.util.struct.*;
import com.jme3.vulkan.buffer.IdxBuffer;
import com.jme3.vulkan.mesh.lod.LodSelector;
import com.jme3.vulkan.scene.properties.LodSelectorType;
import com.jme3.vulkan.mesh.VertexAttr;
import com.jme3.vulkan.mesh.CommonAttributes;
import com.jme3.vulkan.pipeline.FaceWinding;
import com.jme3.vulkan.pipeline.Topology;
import org.checkerframework.checker.nullness.qual.Nullable;

import com.jme3.scene.mesh.MorphTarget;

import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * Stores the vertex, index, and instance data for drawing indexed meshes.
 *
 * @author codex
 */
public interface Mesh {

    void setIndexBuffer(IdxBuffer buffer);

    /**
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
     * @return default LOD selector, or null if nodes without their own selector draw LOD 0
     * @see #setLodSelector(LodSelector)
     */
    LodSelector getLodSelector();

    void addVertexBuffer(StructArray<? extends Struct> vertexBuffer);

    void addInstanceBuffer(StructArray<? extends Struct> instanceBuffer);

    Collection<StructArray<? extends Struct>> getVertexBuffers();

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

    default boolean containsVertexAttribute(String name) {
        for (StructArray<? extends Struct> vb : getVertexBuffers()) {
            for (StructField f : vb.getStruct().getFields()) {
                VertexAttr<?> a = (VertexAttr<?>)f;
                if (a.getName().equals(name)) return true;
            }
        }
        return false;
    }

    default boolean containsInstanceAttribute(String name) {
        for (StructArray<? extends Struct> vb : getInstanceBuffers()) {
            for (StructField f : vb.getStruct().getFields()) {
                VertexAttr<?> a = (VertexAttr<?>)f;
                if (a.getName().equals(name)) return true;
            }
        }
        return false;
    }

    default int getVertexCount() {
        return getVertexBuffers().stream().findAny().map(StructArray::length).orElse(0);
    }

    default int getInstanceCount() {
        return getInstanceBuffers().stream().findAny().map(StructArray::length).orElse(0);
    }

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

    void setTopology(Topology topology);

    void setFaceWinding(FaceWinding winding);

    void setPrimitiveRestart(boolean primitiveRestart);

    BoundingVolume getBounds();

    Topology getTopology();

    FaceWinding getFaceWinding();

    boolean isPrimitiveRestart();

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
     * @return true if this mesh has at least one morph target
     */
    default boolean hasMorphTargets() {
        return !getMorphTargets().isEmpty();
    }

    Triangle getTriangle(int triangleIndex, Triangle store);

    default boolean isBoneAnimated() {
        return containsVertexAttribute(CommonAttributes.boneIndex) || containsVertexAttribute(CommonAttributes.HWBoneIndex);
    }

}
