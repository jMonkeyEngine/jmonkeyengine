package com.jme3.shadow;

import com.jme3.renderer.ViewPort;
import com.jme3.renderer.ViewPortArea;
import com.jme3.renderer.camera.Camera;

/**
 * A viewport an {@link AbstractShadowRenderer} renders a pass of its shadows with: a shadow map
 * from one of its shadow cameras, or the shadows over the scene from the scene's camera. The
 * techniques it is rendered with read the {@link #getShadowPass() pass} to render it.
 */
public class ShadowViewPort extends ViewPort {

    private final ShadowPass pass;

    /**
     * @param cam camera to render from
     * @param area area of the output framebuffer to render to
     * @param pass pass being rendered
     */
    public ShadowViewPort(Camera cam, ViewPortArea area, ShadowPass pass) {
        super(cam, area);
        this.pass = pass;
    }

    /**
     * @return the shadow pass this viewport renders
     */
    public ShadowPass getShadowPass() {
        return pass;
    }

    /**
     * Gets the shadow pass {@code vp} renders, for techniques that only render shadow passes.
     *
     * @param vp viewport being rendered
     * @return the viewport's shadow pass
     * @throws IllegalArgumentException if {@code vp} is not a shadow viewport
     */
    public static ShadowPass passOf(ViewPort vp) {
        if (!(vp instanceof ShadowViewPort)) {
            throw new IllegalArgumentException("Shadow techniques can only render the viewports of a shadow renderer.");
        }
        return ((ShadowViewPort) vp).pass;
    }

}
