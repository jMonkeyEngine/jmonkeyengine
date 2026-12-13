/*
 * Copyright (c) 2024 jMonkeyEngine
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

import com.jme3.collision.CollisionResults;
import com.jme3.math.FastMath;
import com.jme3.math.Ray;
import com.jme3.math.Vector3f;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

/**
 * Test cases for the BoundingBox class.
 *
 * @author Stephen Gold
 */
public class TestBoundingBox {
    /**
     * Verify distanceToEdge() for points inside and outside a non-origin box.
     */
    @Test
    public void testDistanceToEdge() {
        BoundingBox box = new BoundingBox(new Vector3f(3f, -2f, 7f), 5f, 9f, 13f);

        Assertions.assertEquals(0f, box.distanceToEdge(new Vector3f(4f, 0f, 9f)), 0f);
        Assertions.assertEquals(0f, box.distanceToEdge(new Vector3f(8f, -2f, 7f)), 0f);
        Assertions.assertEquals(3f, box.distanceToEdge(new Vector3f(11f, -2f, 7f)), 0f);
        Assertions.assertEquals(6f, box.distanceToEdge(new Vector3f(10f, -15f, 24f)), FastMath.ZERO_TOLERANCE);
    }

    /**
     * Verify that rounding near a corner does not make a ray miss a flat box.
     */
    @Test
    public void testRayHitsFlatBoxCornerDespiteRounding() {
        BoundingBox box = new BoundingBox(new Vector3f(3.1f, -2.7f, 0f), 2.3f, 1.7f, 0f);
        // Rounded unit ray aimed at the box corner (5.4f, -1f, 0f).
        Ray ray = new Ray(
                new Vector3f(-64.89913940429688f, 22.252037048339844f, 51.55126953125f),
                new Vector3f(0.7791723608970642f, -0.2577178478240967f, -0.571377158164978f));

        CollisionResults results = new CollisionResults();
        Assertions.assertEquals(1, box.collideWith(ray, results));
        Assertions.assertEquals(1, results.size());
        Assertions.assertTrue(
                box.distanceToEdge(results.getClosestCollision().getContactPoint()) < 1e-4f);

        // Exercise the opposite clipping direction as well.
        ray.setOrigin(new Vector3f(-64.89913940429688f, 22.252037048339844f, -51.55126953125f));
        ray.setDirection(new Vector3f(0.7791723608970642f, -0.2577178478240967f, 0.571377158164978f));
        Assertions.assertEquals(1, box.collideWith(ray));

        // A larger offset remains a miss.
        ray.setOrigin(new Vector3f(-64.88913940429688f, 22.252037048339844f, -51.55126953125f));
        Assertions.assertEquals(0, box.collideWith(ray));
    }

    /**
     * Verify that tolerance for flat-box clipping does not admit a parallel ray
     * that is outside the box's plane.
     */
    @Test
    public void testParallelRayOutsideFlatBoxPlaneDoesNotCollide() {
        BoundingBox box = new BoundingBox(Vector3f.ZERO, 1f, 1f, 0f);
        Ray ray = new Ray(new Vector3f(0f, 0f, 0.0000001f), Vector3f.UNIT_X);

        Assertions.assertEquals(0, box.collideWith(ray));
    }

    /**
     * Verify that clipping tolerance does not admit a ray that starts just
     * outside a slab and travels away from the box (entire interval behind
     * the ray origin).
     */
    @Test
    public void testRayOutsideBoxTravellingAwayDoesNotCollide() {
        BoundingBox box = new BoundingBox(Vector3f.ZERO, 1f, 1f, 1f);
        // Exit distance is about -5e-7, within the 1e-6 relative tolerance.
        Ray ray = new Ray(new Vector3f(1.0000005f, 0f, 0f), Vector3f.UNIT_X);

        Assertions.assertEquals(0, box.collideWith(ray));
    }

    /**
     * Verify that equals() behaves as expected.
     */
    @Test
    public void testEquals() {
        BoundingBox bb1 = new BoundingBox(new Vector3f(3f, 4f, 5f), 0f, 1f, 2f);
        BoundingBox bb2
                = new BoundingBox(new Vector3f(3f, 4f, 5f), -0f, 1f, 2f);

        BoundingBox bb3 = new BoundingBox(new Vector3f(3f, 0f, 2f), 9f, 8f, 7f);
        BoundingBox bb4
                = new BoundingBox(new Vector3f(3f, -0f, 2f), 9f, 8f, 7f);

        BoundingBox bb5 = new BoundingBox(new Vector3f(4f, 5f, 6f), 9f, 8f, 7f);
        BoundingBox bb6 = (BoundingBox) bb5.clone();
        bb6.setCheckPlane(1);

        // Clones are equal to their base instances:
        Assertions.assertEquals(bb1, bb1.clone());
        Assertions.assertEquals(bb2, bb2.clone());
        Assertions.assertEquals(bb3, bb3.clone());
        Assertions.assertEquals(bb4, bb4.clone());
        Assertions.assertEquals(bb5, bb5.clone());
        Assertions.assertEquals(bb6, bb6.clone());

        Assertions.assertNotEquals(bb1, bb2); // because their extents differ
        Assertions.assertNotEquals(bb3, bb4); // because their centers differ
        Assertions.assertEquals(bb5, bb6); // because check planes are ignored
    }

    /**
     * Verify that merge() still modifies the original BoundingBox in place
     * (deprecated behavior preserved for backward compatibility).
     */
    @Test
    @SuppressWarnings("deprecation")
    public void testMergeModifiesReceiver() {
        BoundingBox bb1 = new BoundingBox(new Vector3f(0f, 0f, 0f), 1f, 1f, 1f);
        BoundingBox bb2 = new BoundingBox(new Vector3f(4f, 0f, 0f), 1f, 1f, 1f);

        BoundingBox bb1Before = (BoundingBox) bb1.clone();

        BoundingVolume result = bb1.merge(bb2);

        // merge() delegates to mergeLocal(), so bb1 IS modified.
        Assertions.assertNotEquals(bb1Before, bb1);

        // The result is the same object as bb1.
        Assertions.assertSame(bb1, result);
    }

    /**
     * Verify that mergeWith() does not modify the original bounding box, and
     * that the returned box contains both inputs.
     */
    @Test
    public void testMergeWithDoesNotModifyReceiver() {
        BoundingBox bb1 = new BoundingBox(new Vector3f(0f, 0f, 0f), 1f, 1f, 1f);
        BoundingBox bb2 = new BoundingBox(new Vector3f(4f, 0f, 0f), 1f, 1f, 1f);

        // Record the original state of bb1 before merging.
        BoundingBox bb1Before = (BoundingBox) bb1.clone();

        BoundingVolume result = bb1.mergeWith(bb2);

        // bb1 must be unmodified.
        Assertions.assertEquals(bb1Before, bb1);

        // The result must be a different object than bb1.
        Assertions.assertNotSame(bb1, result);

        // The result must contain both inputs' centers.
        Assertions.assertTrue(result instanceof BoundingBox);
        BoundingBox merged = (BoundingBox) result;
        Assertions.assertTrue(merged.contains(bb2.getCenter()));
        Assertions.assertTrue(merged.contains(bb1.getCenter()));
    }

    /**
     * Verify that isSimilar() behaves as expected.
     */
    @Test
    public void testIsSimilar() {
        BoundingBox bb1 = new BoundingBox(new Vector3f(3f, 4f, 5f), 0f, 1f, 2f);
        BoundingBox bb2
                = new BoundingBox(new Vector3f(3f, 4f, 5f), 0f, 1.1f, 2f);

        BoundingBox bb3 = new BoundingBox(new Vector3f(3f, 4f, 2f), 9f, 8f, 7f);
        BoundingBox bb4
                = new BoundingBox(new Vector3f(3f, 3.9f, 2f), 9f, 8f, 7f);

        BoundingBox bb5 = new BoundingBox(new Vector3f(4f, 5f, 6f), 9f, 8f, 7f);
        BoundingBox bb6 = (BoundingBox) bb5.clone();
        bb6.setCheckPlane(1);

        Assertions.assertFalse(bb1.isSimilar(bb2, 0.09999f));
        Assertions.assertTrue(bb1.isSimilar(bb2, 0.10001f));

        Assertions.assertFalse(bb3.isSimilar(bb4, 0.09999f));
        Assertions.assertTrue(bb3.isSimilar(bb4, 0.10001f));

        Assertions.assertTrue(bb5.isSimilar(bb6, 0f)); // check planes are ignored
    }
}
