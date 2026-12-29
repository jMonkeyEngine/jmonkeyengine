/*
 * Copyright (c) 2009-2025 jMonkeyEngine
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

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * `MorphTarget` represents a single morph target within a `Mesh`.
 * A morph target holds a delta (difference) array for each vertex attribute it affects,
 * named as in {@link CommonAttributes} (e.g. `Position`,
 * `Normal`, `Tangent`). Each array holds three floats (x, y, z) per vertex, which, when added
 * to the mesh's corresponding attribute, create a deformed version of the mesh.
 * <p>
 * Morph targets are primarily used for facial animation or other mesh deformation effects.
 * Each `MorphTarget` can optionally have a name for identification and control.
 * <p>
 * The deltas are host data. {@link com.jme3.anim.MorphControl} copies them to the device when
 * it first morphs the mesh, so changes made afterward are not seen until the control
 * {@link com.jme3.anim.MorphControl#refreshTargets() refreshes} its targets.
 */
public class MorphTarget {

    /**
     * Delta arrays for each attribute this morph target affects.
     */
    private final Map<String, float[]> deltas = new LinkedHashMap<>();
    /**
     * An optional name for this morph target, useful for identification
     * and targeting in animations.
     */
    private String name;

    /**
     * Creates a morph target.
     */
    public MorphTarget() {
    }

    /**
     * Creates a new `MorphTarget` with the specified name.
     *
     * @param name The name of this morph target (can be null).
     */
    public MorphTarget(String name) {
        this.name = name;
    }

    /**
     * Sets the name of this morph target.
     *
     * @param name The new name for this morph target (can be null).
     */
    public void setName(String name) {
        this.name = name;
    }

    /**
     * Returns the name of this morph target.
     *
     * @return The name of this morph target, or null if not set.
     */
    public String getName() {
        return name;
    }

    /**
     * Sets the deltas of {@code attribute} for this morph target.
     *
     * @param attribute name of the vertex attribute the deltas apply to
     * @param deltas three floats (x, y, z) per vertex (alias created), or null to remove them
     */
    public void setDeltas(String attribute, float[] deltas) {
        if (deltas == null) {
            this.deltas.remove(attribute);
        } else {
            this.deltas.put(attribute, deltas);
        }
    }

    /**
     * Gets the deltas of {@code attribute} for this morph target.
     *
     * @param attribute name of the vertex attribute
     * @return three floats (x, y, z) per vertex (the pre-existing array), or null if this
     * target does not affect {@code attribute}
     */
    public float[] getDeltas(String attribute) {
        return deltas.get(attribute);
    }

    /**
     * Tests whether this target has deltas for an attribute.
     *
     * @param attribute name of the vertex attribute
     * @return true if this target has deltas for {@code attribute}
     */
    public boolean hasDeltas(String attribute) {
        return deltas.containsKey(attribute);
    }

    /**
     * Returns the attributes this target has deltas for.
     *
     * @return names of the attributes this target has deltas for, in the order they were set
     */
    public Set<String> getAttributes() {
        return Collections.unmodifiableSet(deltas.keySet());
    }

    /**
     * Returns the number of attributes this morph target has deltas for.
     *
     * @return The count of delta arrays in this morph target.
     */
    public int getNumBuffers() {
        return deltas.size();
    }

}
