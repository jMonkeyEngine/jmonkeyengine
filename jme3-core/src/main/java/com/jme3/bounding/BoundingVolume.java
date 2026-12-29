/*
 * Copyright (c) 2009-2024 jMonkeyEngine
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
package com.jme3.bounding;

import com.jme3.math.FastMath;
import com.jme3.math.Plane;
import com.jme3.math.Transform;
import com.jme3.math.Vector3f;
import com.jme3.util.struct.FieldArray;
import com.jme3.util.struct.ValueField;

/**
 * <code>BoundingVolume</code> defines an interface for dealing with
 * containment of a collection of points.
 *
 * @author Mark Powell
 * @version $Id: BoundingVolume.java,v 1.24 2007/09/21 15:45:32 nca Exp $
 */
public interface BoundingVolume {

    /**
     * Fits the volume around points.
     *
     * @param points points to contain
     */
    void setFromPoints(FieldArray<? extends ValueField<Vector3f>> points);

    /**
     * Transforms the volume in place.
     *
     * @param transform transform
     */
    void transform(Transform transform);

    /**
     * Returns which side of a plane the volume is on.
     *
     * @param plane plane
     * @return side
     */
    Plane.Side side(Plane plane);

    /**
     * Returns the squared distance from a point to the volume's surface.
     *
     * @param point point
     * @return squared distance
     */
    float distanceSqToEdge(Vector3f point);

    /**
     * Returns the distance from a point to the volume's surface.
     *
     * @param point point
     * @return distance
     */
    default float distanceToEdge(Vector3f point) {
        return FastMath.sqrt(distanceSqToEdge(point));
    }

    /**
     * Tests whether this volume intersects another.
     *
     * @param volume other volume
     * @return true if they intersect
     * @throws UnsupportedOperationException if the pair of volume types is not supported
     */
    default boolean intersects(BoundingVolume volume) {
        return VolumeUtils.intersect(this, volume);
    }

}
