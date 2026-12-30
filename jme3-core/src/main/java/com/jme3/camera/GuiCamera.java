package com.jme3.camera;

import com.jme3.bounding.BoundingBox;
import com.jme3.bounding.BoundingVolume;
import com.jme3.math.FastMath;
import com.jme3.math.Matrix4f;
import com.jme3.math.Vector3f;

/**
 * Camera for rendering a GUI with an orthographic projection, where one unit is one pixel and (0,
 * 0) is the bottom left corner.
 */
public class GuiCamera extends ExtensionCamera {

    private final float width, height;
    private final Matrix4f orthoMatrix = new Matrix4f();
    private final BoundingBox bound = new BoundingBox();
    private boolean orthoChanged = true;
    private boolean boundChanged = true;

    /**
     * Creates a GUI camera over a new base camera.
     *
     * @param width screen width in pixels
     * @param height screen height in pixels
     */
    public GuiCamera(float width, float height) {
        super();
        this.width = width;
        this.height = height;
    }

    /**
     * Creates a GUI camera.
     *
     * @param base camera to extend
     * @param width screen width in pixels
     * @param height screen height in pixels
     */
    public GuiCamera(Camera base, float width, float height) {
        super(base);
        this.width = width;
        this.height = height;
    }

    @Override
    public Matrix4f getViewMatrix() {
        return Matrix4f.IDENTITY;
    }

    @Override
    public Matrix4f getProjectionMatrix() {
        updateOrtho();
        return orthoMatrix;
    }

    @Override
    public Matrix4f getViewProjectionMatrix() {
        updateOrtho();
        return orthoMatrix;
    }

    @Override
    public Camera.FrustumIntersect contains(BoundingVolume volume) {
        updateBound();
        return volume == null || bound.intersects(volume)
                ? Camera.FrustumIntersect.Intersects
                : Camera.FrustumIntersect.Outside;
    }

    @Override
    public Vector3f getWorldCoordinates(Vector3f screenPosition, Vector3f store) {
        store = Vector3f.storage(store);
        store.x = FastMath.interpolateLinear(screenPosition.x, bound.getCenter().x - bound.getXExtent(), bound.getCenter().x + bound.getXExtent());
        store.y = FastMath.interpolateLinear(screenPosition.y, bound.getCenter().y - bound.getYExtent(), bound.getCenter().y + bound.getYExtent());
        store.z = FastMath.interpolateLinear(screenPosition.z, bound.getCenter().z - bound.getZExtent(), bound.getCenter().z + bound.getZExtent());
        return store;
    }

    @Override
    public Vector3f getScreenCoordinates(Vector3f worldPosition, Vector3f store) {
        store = Vector3f.storage(store);
        store.x = getInterpolationFactor(worldPosition.x, bound.getCenter().x - bound.getXExtent(), bound.getCenter().x + bound.getXExtent());
        store.y = getInterpolationFactor(worldPosition.y, bound.getCenter().y - bound.getYExtent(), bound.getCenter().y + bound.getYExtent());
        store.z = getInterpolationFactor(worldPosition.z, bound.getCenter().z - bound.getZExtent(), bound.getCenter().z + bound.getZExtent());
        return store;
    }

    private static float getInterpolationFactor(float x, float min, float max) {
        return FastMath.clamp((x - min) / (max - min), 0, 1);
    }

    /**
     * Recomputes the orthographic matrix if it is out of date.
     */
    public void updateOrtho() {
        if (!orthoChanged) return;
        orthoMatrix.loadIdentity();
        orthoMatrix.setTranslation(-1f, -1f, 0f);
        orthoMatrix.setScale(2f / width, 2f / height, 0f);
        orthoChanged = false;
    }

    /**
     * Recomputes the bounds of the screen if they are out of date.
     */
    public void updateBound() {
        if (!boundChanged) return;
        float xExtent = Math.max(0f, width / 2f);
        float yExtent = Math.max(0f, height / 2f);
        bound.setCenter(xExtent, yExtent, 0);
        bound.setXExtent(xExtent);
        bound.setYExtent(yExtent);
        bound.setZExtent(Float.MAX_VALUE);
        boundChanged = false;
    }

}
