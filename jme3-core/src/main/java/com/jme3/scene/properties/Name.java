package com.jme3.scene.properties;

import com.jme3.scene.Scene;

/**
 * Name of a node.
 */
public class Name extends ObjectProperty<String> {
    /**
     * Creates the property for a scene.
     *
     * @param scene scene of the nodes
     */
    public Name(Scene scene) {
        super(scene);
    }
}
