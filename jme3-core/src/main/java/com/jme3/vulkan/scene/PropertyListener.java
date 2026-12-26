package com.jme3.vulkan.scene;

import com.jme3.vulkan.scene.properties.Property;

public interface PropertyListener <T> {

    void onPropertyChanged(Property<T> property, int node);

}
