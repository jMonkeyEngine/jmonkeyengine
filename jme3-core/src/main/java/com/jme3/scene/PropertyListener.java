package com.jme3.scene;

import com.jme3.scene.properties.Property;

/**
 * Notified when a {@link Property} of a node changes.
 *
 * @param <T> type of the property value
 */
public interface PropertyListener <T> {

    /**
     * Called after a property of a node changes.
     *
     * @param property property that changed
     * @param node id of the node
     */
    void onPropertyChanged(Property<T> property, int node);

}
