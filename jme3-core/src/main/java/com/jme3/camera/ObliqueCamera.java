package com.jme3.camera;

import com.jme3.math.Matrix4f;
import com.jme3.math.Plane;
import com.jme3.math.Vector3f;
import com.jme3.math.Vector4f;
import com.jme3.util.TempVars;

/**
 * Camera extension which modifies the projection matrix to skew the near plane.
 * This technique is known as oblique near-plane clipping method introduced by
 * Eric Lengyel.
 */
public class ObliqueCamera extends ExtensionCamera {

    private Plane clipPlane;
    private Plane.Side side = Plane.Side.Positive;
    // inputs the override was last computed from; changing any of them recomputes it
    private final Matrix4f formerProjMatrix = new Matrix4f();
    private final Matrix4f formerViewMatrix = new Matrix4f();
    private boolean clipChanged = true;
    private final Matrix4f projOverride = new Matrix4f();
    private final Matrix4f viewProjOverride = new Matrix4f();

    /**
     * Creates an oblique camera.
     */
    public ObliqueCamera() {
        super();
    }

    /**
     * Creates an oblique extension of a camera.
     *
     * @param base camera to extend
     */
    public ObliqueCamera(Camera base) {
        super(base);
    }

    @Override
    public Matrix4f getProjectionMatrix() {
        updateProjection();
        return projOverride;
    }

    @Override
    public Matrix4f getViewProjectionMatrix() {
        updateProjection();
        return viewProjOverride;
    }

    /**
     * Recomputes the oblique projection if the base camera's projection or view, or the
     * clip plane, changed since it was last computed. The near plane is replaced by the
     * clip plane unless there is no clip plane or the camera is on the {@link #getClipPlaneSide()
     * clipped side} of it, in which case the base projection is used unchanged.
     */
    public void updateProjection() {
        Matrix4f currentProj = super.getProjectionMatrix();
        Matrix4f view = getViewMatrix();
        if (!clipChanged && currentProj.equals(formerProjMatrix) && view.equals(formerViewMatrix)) {
            return;
        }
        formerProjMatrix.set(currentProj);
        formerViewMatrix.set(view);
        clipChanged = false;
        projOverride.set(currentProj);
        if (clipPlane != null && clipPlane.whichSide(getLocation()) != side) {
            applyClipPlane(projOverride, view);
        }
        viewProjOverride.set(projOverride).multLocal(view);
    }

    private void applyClipPlane(Matrix4f p, Matrix4f view) {
        float sideFactor = side == Plane.Side.Negative ? -1 : 1;
        TempVars vars = TempVars.get();
        try {
            // the oblique near plane is derived for OpenGL's depth range, then remapped back
            p.toNegativeOneToOneDepth();

            Vector3f point = clipPlane.getNormal().mult(clipPlane.getConstant(), vars.vect1);
            Vector3f pp = view.mult(point, vars.vect2);
            Vector3f pn = view.multNormal(clipPlane.getNormal(), vars.vect3);
            Vector4f clipPlaneV = vars.vect4f1.set(pn.x * sideFactor, pn.y * sideFactor, pn.z * sideFactor,
                    -(pp.dot(pn)) * sideFactor);

            Vector4f v = vars.vect4f2.set(0, 0, 0, 0);
            v.x = (Math.signum(clipPlaneV.x) + p.m02) / p.m00;
            v.y = (Math.signum(clipPlaneV.y) + p.m12) / p.m11;
            v.z = -1.0f;
            v.w = (1.0f + p.m22) / p.m23;

            float dot = clipPlaneV.dot(v);
            Vector4f c = clipPlaneV.multLocal(2.0f / dot);

            p.m20 = c.x - p.m30;
            p.m21 = c.y - p.m31;
            p.m22 = c.z - p.m32;
            p.m23 = c.w - p.m33;
            p.toZeroToOneDepth();
        } finally {
            vars.release();
        }
    }

    /**
     * Sets the plane that replaces the near plane. The plane is copied.
     *
     * @param clipPlane clip plane, in world space, or null to clip with the regular near plane
     */
    public void setClipPlane(Plane clipPlane) {
        if (clipPlane == null) {
            this.clipPlane = null;
        } else {
            if (this.clipPlane == null) {
                this.clipPlane = new Plane();
            }
            // copied even if it is the plane returned by getClipPlane(), which may have been edited
            this.clipPlane.set(clipPlane);
        }
        clipChanged = true;
    }

    /**
     * Sets which side of the clip plane is kept.
     *
     * @param side side kept
     */
    public void setClipPlaneSide(Plane.Side side) {
        if (side != this.side) {
            this.side = side;
            clipChanged = true;
        }
    }

    /**
     * Returns the clip plane.
     *
     * @return clip plane
     */
    public Plane getClipPlane() {
        return clipPlane;
    }

    /**
     * Returns the clip plane side.
     *
     * @return clip plane side
     */
    public Plane.Side getClipPlaneSide() {
        return side;
    }

}
