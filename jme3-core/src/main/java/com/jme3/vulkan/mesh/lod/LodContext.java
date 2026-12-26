package com.jme3.vulkan.mesh.lod;

import com.jme3.bounding.BoundingBox;
import com.jme3.bounding.BoundingSphere;
import com.jme3.bounding.BoundingVolume;
import com.jme3.math.FastMath;
import com.jme3.math.Matrix4f;
import com.jme3.math.Vector3f;
import com.jme3.renderer.ViewPort;
import com.jme3.renderer.camera.Camera;

/**
 * What a {@link LodSelector} selects a LOD from: the viewport being rendered and the world
 * bounds of the node being drawn.
 * <p>
 * Meant to be reused: {@link #setViewPort(ViewPort) set the viewport} once per viewport render,
 * then {@link #setBounds(BoundingVolume) the bounds} once per node.
 */
public class LodContext {

    private final Vector3f cameraLocation = new Vector3f();
    private final Vector3f tempExtent = new Vector3f();
    private float projectionScale;
    private boolean orthographic;
    private int screenHeight;
    private int lodBias;
    private float distance;
    private float radius;

    /**
     * Sets the viewport being rendered, from its camera and output size.
     *
     * @param vp viewport being rendered
     */
    public void setViewPort(ViewPort vp) {
        Camera cam = vp.getCamera();
        cameraLocation.set(cam.getLocation());
        Matrix4f proj = cam.getProjectionMatrix();
        // the projection's y scale; negated if the projection flips y
        projectionScale = FastMath.abs(proj.m11);
        // a perspective projection divides by depth (m32 = -1, m33 = 0), a parallel one does not
        orthographic = proj.m33 != 0f;
        screenHeight = vp.getOutputFrameBuffer().getArea().y;
    }

    /**
     * Sets the world bounds of the node being drawn.
     *
     * @param worldBounds world bounds of the node (box or sphere)
     * @throws UnsupportedOperationException if the bounds are not a box or sphere
     */
    public void setBounds(BoundingVolume worldBounds) {
        if (worldBounds instanceof BoundingBox) {
            BoundingBox box = (BoundingBox)worldBounds;
            distance = box.getCenter().distance(cameraLocation);
            radius = box.getExtent(tempExtent).length();
        } else if (worldBounds instanceof BoundingSphere) {
            BoundingSphere sphere = (BoundingSphere)worldBounds;
            distance = sphere.getCenter().distance(cameraLocation);
            radius = sphere.getRadius();
        } else {
            throw new UnsupportedOperationException("Cannot select LODs from " + worldBounds.getClass().getSimpleName() + " bounds.");
        }
    }

    /**
     * Sets a number of LODs to offset every selection by, e.g. positive to draw coarser LODs in
     * a shadow pass or at a lower quality setting. Selections stay within the index buffer's
     * LODs.
     *
     * @param lodBias LOD offset (default 0)
     */
    public void setLodBias(int lodBias) {
        this.lodBias = lodBias;
    }

    public int getLodBias() {
        return lodBias;
    }

    /**
     * Gets the distance from the camera to the center of the node's bounds.
     *
     * @return distance in world units
     */
    public float getDistance() {
        return distance;
    }

    /**
     * Gets the radius of a sphere enclosing the node's bounds.
     *
     * @return radius in world units
     */
    public float getBoundingRadius() {
        return radius;
    }

    /**
     * Gets the fraction of the screen height the node's bounding sphere covers: 1 when its
     * diameter spans the screen, and infinity when the camera is inside it. Independent of the
     * screen's resolution.
     *
     * @return screen coverage
     */
    public float getScreenCoverage() {
        if (orthographic) {
            // the screen spans 2 / scale world units
            return radius * projectionScale;
        }
        if (distance <= radius) {
            return Float.POSITIVE_INFINITY;
        }
        // approximates the depth of the sphere's center by its distance, which underestimates
        // coverage slightly toward the edges of the screen
        return radius * projectionScale / distance;
    }

    /**
     * Gets the approximate area of the screen the node's bounding sphere covers.
     *
     * @return area in pixels, or infinity when the camera is inside the sphere
     */
    public float getScreenArea() {
        float pixelRadius = getScreenCoverage() * screenHeight * 0.5f;
        return FastMath.PI * pixelRadius * pixelRadius;
    }

    /**
     * @return height of the viewport's output in pixels
     */
    public int getScreenHeight() {
        return screenHeight;
    }

}
