/*
 * Copyright (c) 2009-2023 jMonkeyEngine
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are
 * met:
 *
 * * Redistributions of source code must retain the above copyright
 *   notice, this list of conditions and the following disclaimer.
 *
 * * Redistributions in binary form must reproduce the above copyright
 *   notice, this list of conditions and the following disclaimer in the
 *   documentation and/or other materials provided with the distribution.
 *
 * * Neither the name of 'jMonkeyEngine' nor the names of its contributors
 *   may be used to endorse or promote products derived from this software
 *   without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS
 * "AS IS" AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED
 * TO, THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR
 * PURPOSE ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR
 * CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL,
 * EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO,
 * PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR
 * PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF
 * LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING
 * NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.jme3.math;

import com.jme3.export.*;
import com.jme3.util.TempVars;
import org.checkerframework.checker.nullness.qual.Nullable;

import java.io.IOException;

/**
 * A 3-D coordinate transform composed of translation, rotation, and scaling.
 * The order of application is: scale, then rotate, then translate.
 *
 * <p>Started July 16, 2004
 *
 * @author Jack Lindamood
 * @author Joshua Slack
 */
public final class Transform implements Savable, Cloneable, java.io.Serializable {

    /** Offset of the x translation in an array-packed transform. */
    public static final int TRANSLATION_X = 0;
    /** Offset of the y translation in an array-packed transform. */
    public static final int TRANSLATION_Y = 1;
    /** Offset of the z translation in an array-packed transform. */
    public static final int TRANSLATION_Z = 2;
    /** Offset of the rotation's x in an array-packed transform. */
    public static final int ROTATION_X = 3;
    /** Offset of the rotation's y in an array-packed transform. */
    public static final int ROTATION_Y = 4;
    /** Offset of the rotation's z in an array-packed transform. */
    public static final int ROTATION_Z = 5;
    /** Offset of the rotation's w in an array-packed transform. */
    public static final int ROTATION_W = 6;
    /** Offset of the x scale in an array-packed transform. */
    public static final int SCALE_X = 7;
    /** Offset of the y scale in an array-packed transform. */
    public static final int SCALE_Y = 8;
    /** Offset of the z scale in an array-packed transform. */
    public static final int SCALE_Z = 9;

    static final long serialVersionUID = 1;
    /**
     * Shared instance of the identity transform. Do not modify!
     */
    public static final Transform IDENTITY = new Transform();
    /**
     * Rotation component.
     */
    private Quaternion rot = new Quaternion();
    /**
     * Translation component: an offset for each local axis.
     */
    private Vector3f translation = new Vector3f();
    /**
     * Scaling component: a scale factor for each local axis.
     */
    private Vector3f scale = new Vector3f(1, 1, 1);

    /**
     * Instantiates a coordinate transform without scaling.
     *
     * @param translation the desired translation (not null, unaffected)
     * @param rot the desired rotation (not null, unaffected)
     */
    public Transform(Vector3f translation, Quaternion rot) {
        this.translation.set(translation);
        this.rot.set(rot);
    }

    /**
     * Instantiates a coordinate transform with scaling.
     *
     * @param translation the desired translation (not null, unaffected)
     * @param rot the desired rotation (not null, unaffected)
     * @param scale the desired scaling (not null, unaffected)
     */
    public Transform(Vector3f translation, Quaternion rot, Vector3f scale) {
        this(translation, rot);
        this.scale.set(scale);
    }

    /**
     * Instantiates a translation-only transform.
     *
     * @param translation the desired translation (not null, unaffected)
     */
    public Transform(Vector3f translation) {
        this(translation, Quaternion.IDENTITY);
    }

    /**
     * Instantiates a rotation-only transform.
     *
     * @param rot the desired rotation (not null, unaffected)
     */
    public Transform(Quaternion rot) {
        this(Vector3f.ZERO, rot);
    }

    /**
     * Instantiates an identity transform: no translation, no rotation, and no
     * scaling.
     */
    public Transform() {
        this(Vector3f.ZERO, Quaternion.IDENTITY);
    }

    /**
     * Sets the rotation component to the argument.
     *
     * @param rot the desired rotation value (not null, unaffected)
     * @return the (modified) current instance (for chaining)
     */
    public Transform setRotation(Quaternion rot) {
        assert Quaternion.isValidQuaternion(rot) : "Invalid rotation " + rot;
        this.rot.set(rot);
        return this;
    }

    /**
     * Sets the translation component to the argument.
     *
     * @param trans the desired offsets (not null, unaffected)
     * @return the (modified) current instance (for chaining)
     */
    public Transform setTranslation(Vector3f trans) {
        assert Vector3f.isValidVector(trans) : "Invalid translation " + trans;
        this.translation.set(trans);
        return this;
    }

    /**
     * Returns the translation component.
     *
     * @return the pre-existing instance (not null)
     */
    public Vector3f getTranslation() {
        return translation;
    }

    /**
     * Sets the scaling component to the argument.
     *
     * @param scale the desired scale factors (not null, unaffected)
     * @return the (modified) current instance (for chaining)
     */
    public Transform setScale(Vector3f scale) {
        assert Vector3f.isValidVector(scale) : "Invalid scale " + scale;
        this.scale.set(scale);
        return this;
    }

    /**
     * Sets the scaling component to the argument. This yields uniform scaling.
     *
     * @param scale the desired scale factor for all local axes
     * @return the (modified) current instance (for chaining)
     */
    public Transform setScale(float scale) {
        assert Float.isFinite(scale) : "Invalid scale " + scale;
        this.scale.set(scale, scale, scale);
        return this;
    }

    /**
     * Returns the scaling component.
     *
     * @return the pre-existing instance (not null)
     */
    public Vector3f getScale() {
        return scale;
    }

    /**
     * Copies the translation component to the argument. If the argument is
     * null, a new Vector3f is created to hold the value. Either way, the
     * current instance is unaffected, unless the argument is its scaling
     * component.
     *
     * @param trans storage for the result (modified if not null)
     * @return the translation offsets (either <code>trans</code> or a new
     *     Vector3f)
     */
    public Vector3f getTranslation(Vector3f trans) {
        if (trans == null) {
            trans = new Vector3f();
        }
        trans.set(this.translation);
        return trans;
    }

    /**
     * Copies the rotation component to the argument. If the argument is null, a
     * new Quaternion is created to hold the value. Either way, the current
     * instance is unaffected.
     *
     * @param quat storage for the result (modified if not null)
     * @return the rotation value (either <code>quat</code> or a new Quaternion)
     */
    public Quaternion getRotation(Quaternion quat) {
        if (quat == null) {
            quat = new Quaternion();
        }
        quat.set(rot);
        return quat;
    }

    /**
     * Returns the rotation component.
     *
     * @return the pre-existing instance (not null)
     */
    public Quaternion getRotation() {
        return rot;
    }

    /**
     * Copies the scaling component to the argument. If the argument is null, a
     * new Vector3f is created to hold the value. Either way, the current
     * instance is unaffected, unless the argument is its translation component.
     *
     * @param scale storage for the result (modified if not null)
     * @return the scale factors (either <code>scale</code> or a new Vector3f)
     */
    public Vector3f getScale(Vector3f scale) {
        if (scale == null) {
            scale = new Vector3f();
        }
        scale.set(this.scale);
        return scale;
    }

    /**
     * Interpolates quickly between the specified transforms, using
     * {@link Quaternion#nlerp(com.jme3.math.Quaternion, float)} and
     * {@link Vector3f#interpolateLocal(com.jme3.math.Vector3f, com.jme3.math.Vector3f, float)}.
     *
     * @param t1 the desired value when <code>delta</code>=0 (not null,
     *     unaffected unless it's <code>this</code>)
     * @param t2 the desired value when <code>delta</code>=1 (not null,
     *     unaffected unless it's <code>this</code>)
     * @param delta the fractional change amount
     */
    public void interpolateTransforms(Transform t1, Transform t2, float delta) {
        this.rot.set(t1.rot);
        this.rot.nlerp(t2.rot, delta);
        this.translation.interpolateLocal(t1.translation, t2.translation, delta);
        this.scale.interpolateLocal(t1.scale, t2.scale, delta);
    }

    /**
     * Combines with the argument and returns the (modified) current instance.
     * This method is used to combine Node and Spatial transforms.
     *
     * @param parent the parent transform (not null, {@code parent.rot.norm()}
     *     approximately equal to 1, unaffected unless it's <code>this</code>)
     * @return the (modified) current instance (for chaining)
     */
    public Transform combineWithParent(Transform parent) {
        //applying parent scale to local scale
        scale.multLocal(parent.scale);
        //applying parent rotation to local rotation.
        parent.rot.mult(rot, rot);
        //applying parent scale to local translation.
        translation.multLocal(parent.scale);
        //applying parent rotation to local translation, then applying parent translation to local translation.
        //Note that parent.rot.multLocal(translation) doesn't modify "parent.rot" but "translation"
        parent.rot
                .multLocal(translation)
                .addLocal(parent.translation);

        return this;
    }

    /**
     * Sets the translation component to the specified values.
     *
     * @param x the desired X offset
     * @param y the desired Y offset
     * @param z the desired Z offset
     * @return the (modified) current instance (for chaining)
     */
    public Transform setTranslation(float x, float y, float z) {
        assert Float.isFinite(x) && Float.isFinite(y) && Float.isFinite(z) : "Invalid translation " + x + ", " + y + ", " + z;
        translation.set(x, y, z);
        return this;
    }

    /**
     * Sets the scaling component to the specified values.
     *
     * @param x the desired X scale factor
     * @param y the desired Y scale factor
     * @param z the desired Z scale factor
     * @return the (modified) current instance (for chaining)
     */
    public Transform setScale(float x, float y, float z) {
        assert Float.isFinite(x) && Float.isFinite(y) && Float.isFinite(z) : "Invalid scale " + x + ", " + y + ", " + z;
        scale.set(x, y, z);
        return this;
    }

    /**
     * Transforms the specified coordinates and returns the result in
     * <code>store</code>. If the <code>store</code> is null, a new Vector3f is
     * created to hold the value. Either way, the current instance is
     * unaffected, unless <code>store</code> is its translation or scaling.
     * <p>
     * The transform's quaternion is assumed to be normalized. No error checking
     * is performed; the caller should ensure that {@code rot.norm()} is
     * approximately equal to 1.
     *
     * @param in the coordinates to transform (not null, unaffected)
     * @param store storage for the result (modified if not null)
     * @return the transformed coordinates (either <code>store</code> or a new
     *     Vector3f)
     */
    public Vector3f transformVector(final Vector3f in, Vector3f store) {
        if (store == null) {
            store = new Vector3f();
        }

        // multiply with scale first, then rotate, finally translate (cf.
        // Eberly)
        return rot.mult(store.set(in).multLocal(scale), store).addLocal(translation);
    }

    /**
     * Applies the inverse transform to the specified coordinates and returns
     * the result in <code>store</code>. If the <code>store</code> is null, a
     * new Vector3f is created to hold the value. Either way, the current
     * instance is unaffected, unless <code>store</code> is its translation or
     * scaling.
     * <p>
     * The transform's quaternion is assumed to be normalized. No error checking
     * is performed; the caller should ensure that {@code rot.norm()} is
     * approximately equal to 1.
     *
     * @param in the coordinates to transform (not null, unaffected unless it's
     *     <code>store</code>)
     * @param store storage for the result (modified if not null)
     * @return the transformed coordinates (either <code>store</code> or a new
     *     Vector3f)
     */
    public Vector3f transformInverseVector(final Vector3f in, Vector3f store) {
        if (store == null) {
            store = new Vector3f();
        }

        // The author of this code should've looked above and taken the inverse of that,
        // but for some reason, they didn't.
//        in.subtract(translation, store).divideLocal(scale);
//        rot.inverse().mult(store, store);
        in.subtract(translation, store);
        rot.inverse().mult(store, store);
        store.divideLocal(scale);

        return store;
    }

    /**
     * Creates an equivalent transform matrix. The current instance is
     * unaffected.
     *
     * @return a new Matrix4f
     */
    public Matrix4f toTransformMatrix() {
        return toTransformMatrix(null);
    }

    /**
     * Converts to an equivalent transform matrix. The current instance is
     * unaffected.
     *
     * @param store storage for the result (modified if not null)
     * @return a transform matrix (either <code>store</code> or a new Matrix4f)
     */
    public Matrix4f toTransformMatrix(Matrix4f store) {
        if (store == null) {
            store = new Matrix4f();
        }
        store.setTranslation(translation);
        rot.toTransformMatrix(store);
        store.setScale(scale);
        return store;
    }

    /**
     * Computes matrix4 {@code i2}, stored row-major, from transform {@code i1}.
     *
     * @param d1 transform data array
     * @param i1 transform index
     * @param d2 target matrix4 data array
     * @param i2 target matrix4 index
     */
    public static void matrix(float[] d1, int i1, float[] d2, int i2) {
        // translation
        d2[i2 + 3] = d1[i1 + TRANSLATION_X];
        d2[i2 + 7] = d1[i1 + TRANSLATION_Y];
        d2[i2 + 11] = d1[i1 + TRANSLATION_Z];
        // bottom row of an affine transform
        d2[i2 + 12] = 0f;
        d2[i2 + 13] = 0f;
        d2[i2 + 14] = 0f;
        d2[i2 + 15] = 1f;
        // rotation
        Quaternion.matrix(d1, i1 + ROTATION_X, d2, i2);
        // scale
        Matrix4f.scale(d2, i2, d1[i1 + SCALE_X], d1[i1 + SCALE_Y], d1[i1 + SCALE_Z]);
    }

    /**
     * Sets the current instance from a transform matrix. Any reflection or shear in the
     * matrix is lost -- in other words, it may not be possible to recreate the
     * original matrix from the result.
     *
     * <p>After this method is invoked, all components of {@code scale} will be
     * non-negative, even if {@code mat} includes reflection.
     *
     * @param mat the input matrix (not null, unaffected)
     */
    public void fromTransformMatrix(Matrix4f mat) {
        TempVars vars = TempVars.get();
        translation.set(mat.toTranslationVector(vars.vect1));
        rot.set(mat.toRotationQuat(vars.quat1));
        scale.set(mat.toScaleVector(vars.vect2));
        vars.release();
    }

    /**
     * Returns the inverse. The current instance is unaffected.
     *
     * <p>Assumes (but does not verify) that the scale factors are all positive.
     * If any component of {@code scale} is negative or zero, the result is
     * undefined.
     *
     * @return a new Transform
     */
    public Transform invert() {
        Transform t = new Transform();
        t.fromTransformMatrix(toTransformMatrix().invertLocal());
        return t;
    }

    /**
     * Sets the current instance to the identity transform: translation=(0,0,0)
     * scaling=(1,1,1) rotation=(0,0,0,1).
     */
    public void loadIdentity() {
        translation.set(0, 0, 0);
        scale.set(1, 1, 1);
        rot.set(0, 0, 0, 1);
    }

    /**
     * Tests for exact identity. The current instance is unaffected.
     *
     * @return true if equal to {@link #IDENTITY}, otherwise false
     */
    public boolean isIdentity() {
        return translation.x == 0f && translation.y == 0f && translation.z == 0f
                && scale.x == 1f && scale.y == 1f && scale.z == 1f
                && rot.w == 1f && rot.x == 0f && rot.y == 0f && rot.z == 0f;
    }

    /**
     * Returns a hash code. If two transforms have identical values, they
     * will have the same hash code. The current instance is unaffected.
     *
     * @return a 32-bit value for use in hashing
     */
    @Override
    public int hashCode() {
        int hash = 7;
        hash = 89 * hash + rot.hashCode();
        hash = 89 * hash + translation.hashCode();
        hash = 89 * hash + scale.hashCode();
        return hash;
    }

    /**
     * Tests for exact equality with the argument, distinguishing -0 from 0. If
     * {@code obj} is null, false is returned. Either way, the current instance
     * is unaffected.
     *
     * @param obj the object to compare (may be null, unaffected)
     * @return true if {@code this} and {@code obj} have identical values,
     *     otherwise false
     */
    @Override
    public boolean equals(Object obj) {
        if (obj == null) {
            return false;
        }
        if (getClass() != obj.getClass()) {
            return false;
        }
        final Transform other = (Transform) obj;
        return this.translation.equals(other.translation)
                && this.scale.equals(other.scale)
                && this.rot.equals(other.rot);
    }

    /**
     * Returns a string representation of the transform, which is unaffected.
     * For example, the identity transform is represented by:
     * <pre>
     * Transform[ 0.0, 0.0, 0.0]
     * [ 0.0, 0.0, 0.0, 1.0]
     * [ 1.0 , 1.0, 1.0]
     * </pre>
     *
     * @return the string representation (not null, not empty)
     */
    @Override
    public String toString() {
        return getClass().getSimpleName()
                + "[ " + translation.x + ", " + translation.y + ", " + translation.z + "]\n"
                + "[ " + rot.x + ", " + rot.y + ", " + rot.z + ", " + rot.w + "]\n"
                + "[ " + scale.x + " , " + scale.y + ", " + scale.z + "]";
    }

    /**
     * Copies all 3 components from the argument.
     *
     * @param transform The Transform to copy (not null, unaffected)
     * @return the (modified) current instance (for chaining)
     */
    public Transform set(Transform transform) {
        this.translation.set(transform.translation);
        this.rot.set(transform.rot);
        this.scale.set(transform.scale);
        return this;
    }

    /**
     * Serializes to the argument, for example when saving to a J3O file. The
     * current instance is unaffected.
     *
     * @param e (not null)
     * @throws IOException from the exporter
     */
    @Override
    public void write(JmeExporter e) throws IOException {
        OutputCapsule capsule = e.getCapsule(this);
        capsule.write(rot, "rot", Quaternion.IDENTITY);
        capsule.write(translation, "translation", Vector3f.ZERO);
        capsule.write(scale, "scale", Vector3f.UNIT_XYZ);
    }

    /**
     * De-serializes from the argument, for example when loading from a J3O
     * file.
     *
     * @param importer (not null)
     * @throws IOException from the importer
     */
    @Override
    public void read(JmeImporter importer) throws IOException {
        InputCapsule capsule = importer.getCapsule(this);

        rot.set((Quaternion) capsule.readSavable("rot", Quaternion.IDENTITY));
        translation.set((Vector3f) capsule.readSavable("translation", Vector3f.ZERO));
        scale.set((Vector3f) capsule.readSavable("scale", Vector3f.UNIT_XYZ));
    }

    /**
     * Creates a copy. The current instance is unaffected.
     *
     * @return a new instance, equivalent to the current one
     */
    @Override
    public Transform clone() {
        try {
            Transform tq = (Transform) super.clone();
            tq.rot = rot.clone();
            tq.scale = scale.clone();
            tq.translation = translation.clone();
            return tq;
        } catch (CloneNotSupportedException e) {
            throw new AssertionError();
        }
    }

    /**
     * Returns {@code store}, or a new transform if it is null.
     *
     * @param store transform to return, or null
     * @return {@code store} or a new transform
     */
    public static Transform storage(Transform store) {
        return store != null ? store : new Transform();
    }

    /**
     * Computes transform {@code i3} as a world transform of transform {@code i2} relative to transform {@code i1}.
     *
     * @param d1 first input transform data array
     * @param i1 first input transform index
     * @param d2 second input transform data array
     * @param i2 second input transform index
     * @param d3 output transform data array
     * @param i3 output transform index
     */
    public static void combineWithParent(float[] d1, int i1, float[] d2, int i2, float[] d3, int i3) {
        Vector3f.mult(d1, i1 + SCALE_X, d2, i2 + SCALE_X, d3, i3 + SCALE_X);
        Quaternion.multQuat(d1, i1 + ROTATION_X, d2, i2 + ROTATION_X, d3, i3 + ROTATION_X);
        Vector3f.mult(d2, i2 + TRANSLATION_X, d1, i1 + SCALE_X, d3, i3 + TRANSLATION_X);
        Quaternion.multVector3(d1, i1 + ROTATION_X, d3, i3 + TRANSLATION_X, d3, i3 + TRANSLATION_X);
        Vector3f.add(d1, i1 + TRANSLATION_X, d3, i3 + TRANSLATION_X, d3, i3 + TRANSLATION_X);
    }

    /**
     * Copies transform {@code i1} to transform {@code i2}.
     *
     * @param d1 input transform data array
     * @param i1 input transform index
     * @param d2 output transform data array
     * @param i2 output transform index
     */
    public static void copy(float[] d1, int i1, float[] d2, int i2) {
        System.arraycopy(d1, i1, d2, i2, 10);
    }

    /**
     * Reads an array-packed transform.
     *
     * @param d data array
     * @param i index of the transform
     * @param store transform to store the result in, or null for a new one
     * @return the transform read
     */
    public static Transform extract(float[] d, int i, @Nullable Transform store) {
        store = storage(store);
        Vector3f.extract(d, i, store.getTranslation());
        Quaternion.extract(d, i + ROTATION_X, store.getRotation());
        Vector3f.extract(d, i + SCALE_X, store.getScale());
        return store;
    }

    /**
     * Writes a transform into an array.
     *
     * @param d data array
     * @param i index of the transform
     * @param t transform to write
     */
    public static void inject(float[] d, int i, Transform t) {
        Vector3f.inject(d, i, t.translation);
        Quaternion.inject(d, i + ROTATION_X, t.rot);
        Vector3f.inject(d, i + SCALE_X, t.scale);
    }

}
