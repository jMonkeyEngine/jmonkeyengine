package com.jme3.mesh.lod;

import com.jme3.mesh.IdxBuffer;

/**
 * Selects LODs by a budget of triangles per pixel: the budget is the node's
 * {@link LodContext#getScreenArea() area on the screen} times the triangles allowed per pixel,
 * and the most detailed LOD within the budget is selected, or the least detailed if none is.
 * This is the rule {@code LodControl} used, with the area measured from the bounding sphere
 * rather than the bounding box.
 * <p>
 * Needs no per-LOD thresholds, since each LOD's triangle count is read from the index buffer,
 * counted as a triangle list: three indices per triangle.
 */
public class TrianglesPerPixelSelector implements LodSelector {

    private final float trianglesPerPixel;

    /**
     * Creates a selector choosing LODs by triangle density on screen.
     *
     * @param trianglesPerPixel triangles allowed per pixel the node covers; higher values
     *                          select more detailed LODs
     * @throws IllegalArgumentException if not positive
     */
    public TrianglesPerPixelSelector(float trianglesPerPixel) {
        if (!(trianglesPerPixel > 0f)) {
            throw new IllegalArgumentException("Triangles per pixel must be positive, got " + trianglesPerPixel + ".");
        }
        this.trianglesPerPixel = trianglesPerPixel;
    }

    @Override
    public int selectLevel(IdxBuffer indices, LodContext ctx) {
        float budget = ctx.getScreenArea() * trianglesPerPixel;
        int levels = indices.getNumLodLevels();
        for (int i = 0; i < levels; i++) {
            if (indices.getIndexCount(i) / 3 <= budget) {
                return i;
            }
        }
        return levels - 1;
    }

    /**
     * Returns the triangles per pixel.
     *
     * @return triangles per pixel
     */
    public float getTrianglesPerPixel() {
        return trianglesPerPixel;
    }

}
