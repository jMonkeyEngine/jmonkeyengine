package com.jme3.scene.properties;

import com.jme3.mesh.Mesh;
import com.jme3.scene.InheritMode;
import com.jme3.util.collections.DynamicObjectArray;
import com.jme3.mesh.lod.LodSelector;
import com.jme3.scene.Scene;

/**
 * Per-node {@link LodSelector} that selects which LOD of the node's mesh is drawn, overriding the
 * mesh's {@link Mesh#getLodSelector() default selector}. Nodes without one use the
 * mesh's, and draw LOD 0 if the mesh has none either. Suffixed {@code Type}, like
 * {@link CullModeType}, since {@link LodSelector} is already the name of the value this holds.
 * <p>
 * Selectors keep no state, so one can be shared by many nodes, e.g. by
 * {@link InheritMode#Push pushing} it from a common parent.
 */
public class LodSelectorType extends Property<LodSelector> {

    /**
     * Creates the property for a scene.
     *
     * @param scene scene of the nodes
     */
    public LodSelectorType(Scene scene) {
        super(scene, () -> new DynamicObjectArray<>(scene.getNodeCapacity()));
    }

}
