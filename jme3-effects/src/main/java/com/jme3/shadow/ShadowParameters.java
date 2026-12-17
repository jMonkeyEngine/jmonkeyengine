package com.jme3.shadow;

import com.jme3.math.Vector3f;
import com.jme3.math.Vector4f;

/**
 * Light-specific values an {@link AbstractShadowRenderer} computes its shadows with in
 * {@link ShadowLibrary}, set by the renderer's subclass each time shadows are rendered. Which
 * values are read depends on the type of light; values it does not read may be left as they are.
 */
public class ShadowParameters {

    private final Vector4f splits = new Vector4f();
    private final Vector3f lightPosition = new Vector3f();
    private final Vector3f lightDirection = new Vector3f();

    /**
     * Gets the distances from the camera, along its direction, at which each of up to four splits
     * of the view frustum ends, for a directional light's split shadow maps. Read by
     * {@link ShadowLibrary} for directional lights.
     *
     * @return the split distances (modifiable)
     */
    public Vector4f getSplits() {
        return splits;
    }

    /**
     * Gets the light's world position. Read by {@link ShadowLibrary} for point and spot lights.
     *
     * @return the light position (modifiable)
     */
    public Vector3f getLightPosition() {
        return lightPosition;
    }

    /**
     * Gets the direction the light shines in. Read by {@link ShadowLibrary} for directional and
     * spot lights.
     *
     * @return the light direction (modifiable)
     */
    public Vector3f getLightDirection() {
        return lightDirection;
    }

}
