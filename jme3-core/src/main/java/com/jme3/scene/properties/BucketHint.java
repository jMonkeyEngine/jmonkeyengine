package com.jme3.scene.properties;

import com.jme3.scene.Scene;

/**
 * Name of the render bucket a node is drawn in, such as {@code "gui"}.
 */
public class BucketHint extends ObjectProperty<String> {
    /**
     * Creates the property for a scene.
     *
     * @param scene scene of the nodes
     */
    public BucketHint(Scene scene) {
        super(scene);
    }
}
