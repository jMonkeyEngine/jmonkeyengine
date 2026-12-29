package com.jme3.camera;

import com.jme3.bounding.BoundingVolume;
import com.jme3.math.*;
import com.jme3.util.TempVars;

/**
 * Camera with an orthographic projection, defined by the frustum's left, right, top, bottom, near
 * and far planes.
 */
public class ParallelCamera extends ExtensionCamera {

    /** Index of the left frustum plane. */
    protected static final int LEFT = 0;
    /** Index of the right frustum plane. */
    protected static final int RIGHT = 1;
    /** Index of the bottom frustum plane. */
    protected static final int BOTTOM = 2;
    /** Index of the top frustum plane. */
    protected static final int TOP = 3;
    /** Index of the far frustum plane. */
    protected static final int FAR = 4;
    /** Index of the near frustum plane. */
    protected static final int NEAR = 5;
    /** Number of frustum planes. */
    protected static final int NUM_PLANES = 6;

    /** Frustum of the projection. */
    protected final Frustum frustum = new Frustum();
    /** View matrix. */
    protected final Matrix4f viewMatrix = new Matrix4f();
    /** Projection matrix. */
    protected final Matrix4f projectionMatrix = new Matrix4f();
    /** View-projection matrix. */
    protected final Matrix4f viewProjectionMatrix = new Matrix4f();

    /** True if the view matrix is out of date. */
    protected boolean viewChanged = true;
    /** True if the projection matrix is out of date. */
    protected boolean projectionChanged = true;
    /** True if the view-projection matrix is out of date. */
    protected boolean viewProjChanged = true;

    /**
     * Creates a parallel camera.
     */
    public ParallelCamera() {
        super();
    }

    /**
     * Creates a parallel extension of a camera.
     *
     * @param base camera to extend
     */
    public ParallelCamera(Camera base) {
        super(base);
    }

    @Override
    public void setLocation(float x, float y, float z) {
        base.setLocation(x, y, z);
        viewChanged = true;
    }

    @Override
    public void setRotation(Quaternion rotation) {
        base.setRotation(rotation);
        viewChanged = true;
    }

    @Override
    public Matrix4f getViewMatrix() {
        updateView();
        return viewMatrix;
    }

    @Override
    public Matrix4f getProjectionMatrix() {
        updateProjection();
        return projectionMatrix;
    }

    @Override
    public Matrix4f getViewProjectionMatrix() {
        updateViewProjection();
        return viewProjectionMatrix;
    }

    @Override
    public Camera.FrustumIntersect contains(BoundingVolume volume) {
        if (volume == null) {
            return Camera.FrustumIntersect.Inside;
        }
        int planeState = 0;
        updateView();
        Camera.FrustumIntersect result = Camera.FrustumIntersect.Inside;
        for (int i = 0; i < frustum.planes.length; i++) {
            int mask = 1 << i;
            if ((planeState & mask) == 0) switch (volume.side(frustum.planes[i])) {
                case Positive: planeState |= mask; break;
                case Negative: return Camera.FrustumIntersect.Outside;
                case None: result = Camera.FrustumIntersect.Intersects; break;
            }
        }
        return result;
    }

    @Override
    public void setNearDistance(float near) {
        base.setNearDistance(near);
        projectionChanged = true;
    }

    @Override
    public void setFarDistance(float far) {
        base.setFarDistance(far);
        projectionChanged = true;
    }

    @Override
    public Vector3f getWorldCoordinates(Vector3f screenPosition, Vector3f store) {
        store = Vector3f.storage(store);
        store.set(screenPosition).multLocal(2).addLocal(-1, -1, -1);
        float w = getViewProjectionMatrix().invert().multProj(store, store);
        store.multLocal(1f / w);
        return store;
    }

    @Override
    public Vector3f getScreenCoordinates(Vector3f worldPosition, Vector3f store) {
        store = Vector3f.storage(store);
        float w = getViewProjectionMatrix().multProj(worldPosition, store);
        store.divideLocal(w).addLocal(1f, 1f, 1f).multLocal(0.5f);
        return store;
    }

    /**
     * Recomputes the view-projection matrix, and the matrices it is made of, if out of date.
     */
    public void updateViewProjection() {
        updateView();
        if (viewProjChanged) {
            viewProjectionMatrix.set(getProjectionMatrix()).multLocal(getViewMatrix());
            viewProjChanged = false;
        }
    }

    /**
     * Recomputes the projection matrix if it is out of date.
     */
    public void updateProjection() {

        if (!projectionChanged) {
            return;
        }

        frustum.coeffLeft[0] = 1;
        frustum.coeffLeft[1] = 0;
        frustum.coeffRight[0] = -1;
        frustum.coeffRight[1] = 0;
        frustum.coeffBottom[0] = 1;
        frustum.coeffBottom[1] = 0;
        frustum.coeffTop[0] = -1;
        frustum.coeffTop[1] = 0;

        projectionMatrix.fromFrustum(getNearDistance(), getFarDistance(),
                frustum.left, frustum.right, frustum.top, frustum.bottom, true);
        // Vulkan clips depth from 0 to 1; y is flipped by the viewport instead (see
        // CommandBuffer.cmdSetViewPort) so that front faces keep their winding
        projectionMatrix.toZeroToOneDepth();
        projectionChanged = false;

        // The frame is affected by the frustum values, update it as well
        viewChanged = true;
        viewProjChanged = true;
    }

    /**
     * Recomputes the view matrix and frustum planes if out of date.
     */
    public void updateView() {

        updateProjection();

        if (!viewChanged) {
            return;
        }

        TempVars vars = TempVars.get();

        Vector3f left = getLeft(vars.vect1);
        Vector3f direction = getDirection(vars.vect2);
        Vector3f up = getUp(vars.vect3);

        float dirDotLocation = direction.dot(getLocation());

        // left plane
        Vector3f leftPlaneNormal = frustum.planes[LEFT].getNormal();
        leftPlaneNormal.x = left.x * frustum.coeffLeft[0];
        leftPlaneNormal.y = left.y * frustum.coeffLeft[0];
        leftPlaneNormal.z = left.z * frustum.coeffLeft[0];
        leftPlaneNormal.addLocal(direction.x * frustum.coeffLeft[1], direction.y
                * frustum.coeffLeft[1], direction.z * frustum.coeffLeft[1]);
        frustum.planes[LEFT].setConstant(getLocation().dot(leftPlaneNormal));

        // right plane
        Vector3f rightPlaneNormal = frustum.planes[RIGHT].getNormal();
        rightPlaneNormal.x = left.x * frustum.coeffRight[0];
        rightPlaneNormal.y = left.y * frustum.coeffRight[0];
        rightPlaneNormal.z = left.z * frustum.coeffRight[0];
        rightPlaneNormal.addLocal(direction.x * frustum.coeffRight[1], direction.y
                * frustum.coeffRight[1], direction.z * frustum.coeffRight[1]);
        frustum.planes[RIGHT].setConstant(getLocation().dot(rightPlaneNormal));

        // bottom plane
        Vector3f bottomPlaneNormal = frustum.planes[BOTTOM].getNormal();
        bottomPlaneNormal.x = up.x * frustum.coeffBottom[0];
        bottomPlaneNormal.y = up.y * frustum.coeffBottom[0];
        bottomPlaneNormal.z = up.z * frustum.coeffBottom[0];
        bottomPlaneNormal.addLocal(direction.x * frustum.coeffBottom[1], direction.y
                * frustum.coeffBottom[1], direction.z * frustum.coeffBottom[1]);
        frustum.planes[BOTTOM].setConstant(getLocation().dot(bottomPlaneNormal));

        // top plane
        Vector3f topPlaneNormal = frustum.planes[TOP].getNormal();
        topPlaneNormal.x = up.x * frustum.coeffTop[0];
        topPlaneNormal.y = up.y * frustum.coeffTop[0];
        topPlaneNormal.z = up.z * frustum.coeffTop[0];
        topPlaneNormal.addLocal(direction.x * frustum.coeffTop[1], direction.y
                * frustum.coeffTop[1], direction.z * frustum.coeffTop[1]);
        frustum.planes[TOP].setConstant(getLocation().dot(topPlaneNormal));

        frustum.planes[LEFT].setConstant(frustum.planes[LEFT].getConstant() + frustum.left);
        frustum.planes[RIGHT].setConstant(frustum.planes[RIGHT].getConstant() - frustum.right);
        frustum.planes[TOP].setConstant(frustum.planes[TOP].getConstant() - frustum.top);
        frustum.planes[BOTTOM].setConstant(frustum.planes[BOTTOM].getConstant() + frustum.bottom);

        // far plane
        frustum.planes[FAR].setNormal(left);
        frustum.planes[FAR].setNormal(-direction.x, -direction.y, -direction.z);
        frustum.planes[FAR].setConstant(-(dirDotLocation + getFarDistance()));

        // near plane
        frustum.planes[NEAR].setNormal(direction.x, direction.y, direction.z);
        frustum.planes[NEAR].setConstant(dirDotLocation + getNearDistance());

        viewMatrix.fromFrame(getLocation(), direction, up, left);
        viewChanged = false;

        vars.release();
        viewProjChanged = true;
    }

    /**
     * Returns the frustum.
     *
     * @return frustum
     */
    public Frustum getFrustum() {
        return frustum;
    }

    /**
     * Bounds of a camera's projection, at the near plane.
     */
    public class Frustum {

        /** Left bound. */
        protected float left = -0.5f;
        /** Right bound. */
        protected float right = 0.5f;
        /** Top bound. */
        protected float top = 0.5f;
        /** Bottom bound. */
        protected float bottom = -0.5f;

        /** Planes of the frustum, in world space. */
        protected final Plane[] planes = new Plane[NUM_PLANES];
        /** Unused; culling tracks plane state locally. */
        protected int planeState = 0;

        /** Coefficients of the left plane's normal. */
        protected final float[] coeffLeft = new float[2];
        /** Coefficients of the right plane's normal. */
        protected final float[] coeffRight = new float[2];
        /** Coefficients of the bottom plane's normal. */
        protected final float[] coeffBottom = new float[2];
        /** Coefficients of the top plane's normal. */
        protected final float[] coeffTop = new float[2];
        
        private Frustum() {
            for (int i = 0; i < planes.length; i++) {
                planes[i] = new Plane();
            }
        }

        /**
         * Sets every bound.
         *
         * @param near near distance
         * @param far far distance
         * @param left left bound
         * @param right right bound
         * @param top top bound
         * @param bottom bottom bound
         */
        public void set(float near, float far, float left, float right, float top, float bottom) {
            base.setNearDistance(near);
            base.setFarDistance(far);
            this.left = left;
            this.right = right;
            this.top = top;
            this.bottom = bottom;
            projectionChanged = true;
        }

        /**
         * Sets the left and right bounds symmetrically.
         *
         * @param horizontal right bound; the left bound is its negative
         */
        public void setHorizontal(float horizontal) {
            this.right = horizontal;
            this.left = -horizontal;
            projectionChanged = true;
        }

        /**
         * Sets the top and bottom bounds symmetrically.
         *
         * @param vertical top bound; the bottom bound is its negative
         */
        public void setVertical(float vertical) {
            this.top = vertical;
            this.bottom = -vertical;
            projectionChanged = true;
        }

        /**
         * Sets the near distance.
         *
         * @param near near distance
         */
        public void setNear(float near) {
            setNearDistance(near);
        }

        /**
         * Sets the far distance.
         *
         * @param far far distance
         */
        public void setFar(float far) {
            setFarDistance(far);
        }

        /**
         * Sets the left bound.
         *
         * @param left left bound
         */
        public void setLeft(float left) {
            this.left = left;
            projectionChanged = true;
        }

        /**
         * Sets the right bound.
         *
         * @param right right bound
         */
        public void setRight(float right) {
            this.right = right;
            projectionChanged = true;
        }

        /**
         * Sets the top bound.
         *
         * @param top top bound
         */
        public void setTop(float top) {
            this.top = top;
            projectionChanged = true;
        }

        /**
         * Sets the bottom bound.
         *
         * @param bottom bottom bound
         */
        public void setBottom(float bottom) {
            this.bottom = bottom;
            projectionChanged = true;
        }

        /**
         * Returns the near distance.
         *
         * @return near distance
         */
        public float getNear() {
            return base.getNearDistance();
        }

        /**
         * Returns the far distance.
         *
         * @return far distance
         */
        public float getFar() {
            return base.getFarDistance();
        }

        /**
         * Returns the left.
         *
         * @return left
         */
        public float getLeft() {
            return left;
        }

        /**
         * Returns the right.
         *
         * @return right
         */
        public float getRight() {
            return right;
        }

        /**
         * Returns the top.
         *
         * @return top
         */
        public float getTop() {
            return top;
        }

        /**
         * Returns the bottom.
         *
         * @return bottom
         */
        public float getBottom() {
            return bottom;
        }

    }

}
