package com.jme3.vulkan.mesh.attributes;

public class AttributeMapping {

    private final String name;
    private final int location;

    public AttributeMapping(String name, int location) {
        this.name = name;
        this.location = location;
    }

    public String getName() {
        return name;
    }

    public int getLocation() {
        return location;
    }

}
