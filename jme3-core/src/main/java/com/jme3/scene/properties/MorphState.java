package com.jme3.scene.properties;

import com.jme3.math.Vector4i;
import com.jme3.util.collections.DynamicObjectArray;
import com.jme3.scene.Scene;

/**
 * Where the morph data of a node's mesh is held in the buffers managed by
 * {@link com.jme3.anim.MorphControl}. A null value means the mesh is not morphed.
 * <ul>
 * <li>{@code x}: index of the first weight in the
 * {@link com.jme3.anim.MorphControl#getWeightBuffer weight buffer}.</li>
 * <li>{@code y}: index of the first delta in the
 * {@link com.jme3.anim.MorphControl#getDeltaBuffer delta buffer}.</li>
 * <li>{@code z}: number of morph targets, and so of weights.</li>
 * <li>{@code w}: number of attributes each target has a delta for: 1 for position, 2 for
 * position and normal, 3 for position, normal, and tangent.</li>
 * </ul>
 * The delta of attribute {@code a} of target {@code t} for vertex {@code v} is at
 * {@code y + (v * z + t) * w + a}. A vertex is morphed by adding the delta of each attribute
 * multiplied by the target's weight, summed over every target.
 * <p>
 * Values are compared by equality to detect changes, so set a new vector rather than modifying
 * one already set.
 *
 * @see com.jme3.anim.MorphControl
 */
public class MorphState extends Property<Vector4i> {

    /**
     * Creates the property for a scene.
     *
     * @param scene scene of the nodes
     */
    public MorphState(Scene scene) {
        super(scene, () -> new DynamicObjectArray<>(scene.getNodeCapacity()));
    }
}
