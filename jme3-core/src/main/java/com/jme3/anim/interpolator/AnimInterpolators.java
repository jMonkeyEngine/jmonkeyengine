/*
 * Copyright (c) 2009-2021 jMonkeyEngine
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
package com.jme3.anim.interpolator;

import com.jme3.math.*;

import static com.jme3.anim.interpolator.FrameInterpolator.TrackDataReader;
import static com.jme3.anim.interpolator.FrameInterpolator.TrackTimeReader;

/**
 * Created by nehon on 15/04/17.
 */
public class AnimInterpolators {

    //Rotation interpolators

    /** Normalized linear interpolation of rotations. */
    public static final AnimInterpolator<Quaternion> NLerp = new AnimInterpolator<Quaternion>() {
        private Quaternion next = new Quaternion();

        @Override
        public Quaternion interpolate(float t, int currentIndex, TrackDataReader<Quaternion> data, TrackTimeReader times, Quaternion store) {
            data.getEntryClamp(currentIndex, store);
            data.getEntryClamp(currentIndex + 1, next);
            store.nlerp(next, t);
            return store;
        }
    };

    /** Spherical linear interpolation of rotations. */
    public static final AnimInterpolator<Quaternion> SLerp = new AnimInterpolator<Quaternion>() {
        private Quaternion next = new Quaternion();

        @Override
        public Quaternion interpolate(float t, int currentIndex, TrackDataReader<Quaternion> data, TrackTimeReader times, Quaternion store) {
            data.getEntryClamp(currentIndex, store);
            data.getEntryClamp(currentIndex + 1, next);
            //MathUtils.slerpNoInvert(store, next, t, store);
            MathUtils.slerp(store, next, t, store);
            return store;
        }
    };

    /** Spherical quadrangle interpolation of rotations. */
    public static final AnimInterpolator<Quaternion> SQuad = new AnimInterpolator<Quaternion>() {
        private Quaternion a = new Quaternion();
        private Quaternion b = new Quaternion();

        private Quaternion q0 = new Quaternion();
        private Quaternion q1 = new Quaternion();
        private Quaternion q2 = new Quaternion();
        private Quaternion q3 = new Quaternion();

        @Override
        public Quaternion interpolate(float t, int currentIndex, TrackDataReader<Quaternion> data, TrackTimeReader times, Quaternion store) {
            data.getEntryModSkip(currentIndex - 1, q0);
            data.getEntryModSkip(currentIndex, q1);
            data.getEntryModSkip(currentIndex + 1, q2);
            data.getEntryModSkip(currentIndex + 2, q3);
            MathUtils.squad(q0, q1, q2, q3, a, b, t, store);
            return store;
        }
    };

    //Position / Scale interpolators
    /** Linear interpolation of vectors. */
    public static final AnimInterpolator<Vector3f> LinearVec3f = new AnimInterpolator<Vector3f>() {
        private Vector3f next = new Vector3f();

        @Override
        public Vector3f interpolate(float t, int currentIndex, TrackDataReader<Vector3f> data, TrackTimeReader times, Vector3f store) {
            data.getEntryClamp(currentIndex, store);
            data.getEntryClamp(currentIndex + 1, next);
            store.interpolateLocal(next, t);
            return store;
        }
    };
    /**
     * CatmullRom interpolation
     */
    public static final CatmullRomInterpolator CatmullRom = new CatmullRomInterpolator();

    /**
     * Catmull-Rom spline interpolation of vectors.
     */
    public static class CatmullRomInterpolator extends AnimInterpolator<Vector3f> {
        final private Vector3f p0 = new Vector3f();
        final private Vector3f p1 = new Vector3f();
        final private Vector3f p2 = new Vector3f();
        final private Vector3f p3 = new Vector3f();
        private float tension = 0.7f;

        /**
         * Creates an interpolator.
         *
         * @param tension spline tension
         */
        public CatmullRomInterpolator(float tension) {
            this.tension = tension;
        }

        /**
         * Creates a catmull rom interpolator.
         */
        public CatmullRomInterpolator() {
        }

        @Override
        public Vector3f interpolate(float t, int currentIndex, TrackDataReader<Vector3f> data, TrackTimeReader times, Vector3f store) {
            data.getEntryModSkip(currentIndex - 1, p0);
            data.getEntryModSkip(currentIndex, p1);
            data.getEntryModSkip(currentIndex + 1, p2);
            data.getEntryModSkip(currentIndex + 2, p3);

            FastMath.interpolateCatmullRom(t, tension, p0, p1, p2, p3, store);
            return store;
        }
    }

    //Time Interpolators

    /**
     * Eases the interpolation fraction with an {@link EaseFunction}.
     */
    public static class TimeInterpolator extends AnimInterpolator<Float> {
        final private EaseFunction ease;

        /**
         * Creates an interpolator.
         *
         * @param ease easing applied to the fraction
         */
        public TimeInterpolator(EaseFunction ease) {
            this.ease = ease;
        }

        @Override
        public Float interpolate(float t, int currentIndex, TrackDataReader<Float> data, TrackTimeReader times, Float store) {
            return ease.apply(t);
        }
    }

    //in
    /** Quadratic ease in. */
    public static final TimeInterpolator easeInQuad = new TimeInterpolator(Easing.inQuad);
    /** Cubic ease in. */
    public static final TimeInterpolator easeInCubic = new TimeInterpolator(Easing.inCubic);
    /** Quartic ease in. */
    public static final TimeInterpolator easeInQuart = new TimeInterpolator(Easing.inQuart);
    /** Quintic ease in. */
    public static final TimeInterpolator easeInQuint = new TimeInterpolator(Easing.inQuint);
    /** Bounce ease in. */
    public static final TimeInterpolator easeInBounce = new TimeInterpolator(Easing.inBounce);
    /** Elastic ease in. */
    public static final TimeInterpolator easeInElastic = new TimeInterpolator(Easing.inElastic);

    //out
    /** Quadratic ease out. */
    public static final TimeInterpolator easeOutQuad = new TimeInterpolator(Easing.outQuad);
    /** Cubic ease out. */
    public static final TimeInterpolator easeOutCubic = new TimeInterpolator(Easing.outCubic);
    /** Quartic ease out. */
    public static final TimeInterpolator easeOutQuart = new TimeInterpolator(Easing.outQuart);
    /** Quintic ease out. */
    public static final TimeInterpolator easeOutQuint = new TimeInterpolator(Easing.outQuint);
    /** Bounce ease out. */
    public static final TimeInterpolator easeOutBounce = new TimeInterpolator(Easing.outBounce);
    /** Elastic ease out. */
    public static final TimeInterpolator easeOutElastic = new TimeInterpolator(Easing.outElastic);

    //inout
    /** Quadratic ease in and out. */
    public static final TimeInterpolator easeInOutQuad = new TimeInterpolator(Easing.inOutQuad);
    /** Cubic ease in and out. */
    public static final TimeInterpolator easeInOutCubic = new TimeInterpolator(Easing.inOutCubic);
    /** Quartic ease in and out. */
    public static final TimeInterpolator easeInOutQuart = new TimeInterpolator(Easing.inOutQuart);
    /** Quintic ease in and out. */
    public static final TimeInterpolator easeInOutQuint = new TimeInterpolator(Easing.inOutQuint);
    /** Bounce ease in and out. */
    public static final TimeInterpolator easeInOutBounce = new TimeInterpolator(Easing.inOutBounce);
    /** Elastic ease in and out. */
    public static final TimeInterpolator easeInOutElastic = new TimeInterpolator(Easing.inOutElastic);

    //extra
    /** Smoothstep easing. */
    public static final TimeInterpolator smoothStep = new TimeInterpolator(Easing.smoothStep);
    /** Smootherstep easing. */
    public static final TimeInterpolator smootherStep = new TimeInterpolator(Easing.smootherStep);

    /** Constant easing. */
    public static final TimeInterpolator constant = new TimeInterpolator(Easing.constant);

    /**
     * A private constructor to inhibit instantiation of this class.
     */
    private AnimInterpolators() {
    }
}
