package com.jme3.mesh.lod;

import com.jme3.mesh.IdxBuffer;

/**
 * Selects LODs by how much of the screen height a node covers: each LOD has a minimum
 * {@link LodContext#getScreenCoverage() screen coverage}, and the most detailed LOD whose
 * minimum is met is selected.
 * <p>
 * Coverage is independent of resolution and accounts for the camera's field of view, so the
 * same thresholds suit any viewport.
 */
public class ScreenCoverageSelector implements LodSelector {

    private final float[] minCoverages;

    /**
     * Creates a selector choosing LODs by the screen height a node covers.
     *
     * @param minCoverages minimum screen coverage of each LOD, from LOD 0 on, not increasing;
     *                     e.g. {@code 0.5f, 0.2f, 0.05f} draws LOD 0 while a node covers at
     *                     least half the screen height. LODs past the last value are used
     *                     whatever the coverage, and any coverage selects the last LOD if
     *                     none is met.
     * @throws IllegalArgumentException if the coverages increase
     */
    public ScreenCoverageSelector(float... minCoverages) {
        for (int i = 1; i < minCoverages.length; i++) {
            if (minCoverages[i] > minCoverages[i - 1]) {
                throw new IllegalArgumentException("Minimum coverages must not increase: LOD " + i
                        + " needs " + minCoverages[i] + ", more than LOD " + (i - 1) + ".");
            }
        }
        this.minCoverages = minCoverages.clone();
    }

    @Override
    public int selectLevel(IdxBuffer indices, LodContext ctx) {
        float coverage = ctx.getScreenCoverage();
        int levels = indices.getNumLodLevels();
        for (int i = 0; i < levels && i < minCoverages.length; i++) {
            if (coverage >= minCoverages[i]) {
                return i;
            }
        }
        return Math.min(minCoverages.length, levels - 1);
    }

}
