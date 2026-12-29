package com.jme3.mesh.lod;

import com.jme3.mesh.IdxBuffer;

/**
 * Selects LODs by the {@link LodContext#getDistance() distance} from the camera to a node: each
 * LOD has a maximum distance, and the most detailed LOD within its maximum is selected.
 * <p>
 * Simpler than {@link ScreenCoverageSelector}, but ignores the node's size and the camera's
 * field of view, so distances suit nodes of a similar size, such as terrain or foliage.
 */
public class DistanceSelector implements LodSelector {

    private final float[] maxDistances;

    /**
     * Creates a selector choosing LODs by camera distance.
     *
     * @param maxDistances maximum distance of each LOD, from LOD 0 on, not decreasing; e.g.
     *                     {@code 20f, 50f, 100f} draws LOD 0 within 20 units of the camera.
     *                     LODs past the last value are used at any distance, and any distance
     *                     selects the last LOD if none is within range.
     * @throws IllegalArgumentException if the distances decrease
     */
    public DistanceSelector(float... maxDistances) {
        for (int i = 1; i < maxDistances.length; i++) {
            if (maxDistances[i] < maxDistances[i - 1]) {
                throw new IllegalArgumentException("Maximum distances must not decrease: LOD " + i
                        + " allows " + maxDistances[i] + ", less than LOD " + (i - 1) + ".");
            }
        }
        this.maxDistances = maxDistances.clone();
    }

    @Override
    public int selectLevel(IdxBuffer indices, LodContext ctx) {
        float distance = ctx.getDistance();
        int levels = indices.getNumLodLevels();
        for (int i = 0; i < levels && i < maxDistances.length; i++) {
            if (distance <= maxDistances[i]) {
                return i;
            }
        }
        return Math.min(maxDistances.length, levels - 1);
    }

}
