package com.jme3.scene;

import com.jme3.scene.properties.Property;

public interface PropertyListener <T> {

    void onPropertyChanged(Property<T> property, int node);

}
