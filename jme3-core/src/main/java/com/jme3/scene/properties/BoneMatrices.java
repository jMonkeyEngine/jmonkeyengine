package com.jme3.scene.properties;

import com.jme3.math.Vector2i;
import com.jme3.util.collections.DynamicObjectArray;
import com.jme3.scene.Scene;

/**
 * Range of the {@link com.jme3.anim.SkinningControl#getBoneMatrixBuffer bone matrix buffer}
 * holding the skinning matrices that deform a node's mesh: {@code x} is the index of the first
 * matrix and {@code y} is the number of matrices, one per joint. A null value means the mesh is
 * not hardware skinned.
 * <p>
 * Values are compared by equality to detect changes, so set a new vector rather than modifying
 * one already set.
 *
 * @see com.jme3.anim.SkinningControl
 */
public class BoneMatrices extends Property<Vector2i> {

    /**
     * Creates the property for a scene.
     *
     * @param scene scene of the nodes
     */
    public BoneMatrices(Scene scene) {
        super(scene, () -> new DynamicObjectArray<>(scene.getNodeCapacity()));
    }

}
