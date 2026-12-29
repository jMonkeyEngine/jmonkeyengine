package com.jme3.bounding;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Intersection and merge operations between pairs of bounding volume types.
 */
public class VolumeUtils {

    private static final Map<VolumeRelation, Intersect<BoundingVolume, BoundingVolume>> relations = new HashMap<>();

    /**
     * Tests whether two volumes intersect.
     *
     * @param v1 first volume
     * @param v2 second volume
     * @return true if they intersect
     * @throws UnsupportedOperationException if the pair of types is not supported
     */
    public static boolean intersect(BoundingVolume v1, BoundingVolume v2) {
        VolumeRelation r = new VolumeRelation(v1.getClass(), v2.getClass());
        Intersect<BoundingVolume, BoundingVolume> i = relations.get(r);
        if (i != null) {
            return i.intersect(v1, v2);
        }
        i = relations.get(r.flip());
        if (i != null) {
            return i.intersect(v2, v1);
        }
        throw new UnsupportedOperationException("Intersection between " + v1.getClass() + " and " + v2.getClass() + " is not supported.");
    }

    /**
     * Merges a volume into another.
     *
     * @param v1 volume to merge into
     * @param v2 volume to merge
     * @param store volume to store the result in
     * @param <T> type of the result
     * @return the merged volume
     * @throws UnsupportedOperationException if the pair of types is not supported
     */
    @SuppressWarnings("unchecked")
    public static <T extends BoundingVolume> T merge(T v1, BoundingVolume v2, T store) {
        VolumeRelation r = new VolumeRelation(v1.getClass(), v2.getClass());
        Intersect i = relations.get(r);
        if (i != null) {
            return (T)i.merge1(v1, v2, store);
        }
        i = relations.get(r.flip());
        if (i != null) {
            return (T)i.merge2(v1, v2, store);
        }
        throw new UnsupportedOperationException("Merging " + v2.getClass() + " into " + v1.getClass() + " is not supported.");
    }

    private interface Intersect <V1 extends BoundingVolume, V2 extends BoundingVolume> {

        boolean intersect(V1 v1, V2 v2);

        V1 merge1(V1 v1, V2 v2, V1 store);

        V2 merge2(V2 v2, V1 v1, V2 store);

    }

    private static class VolumeRelation {

        private final Class<? extends BoundingVolume> volume1, volume2;

        public VolumeRelation(Class<? extends BoundingVolume> volume1, Class<? extends BoundingVolume> volume2) {
            this.volume1 = volume1;
            this.volume2 = volume2;
        }

        @Override
        public boolean equals(Object o) {
            if (o == null || getClass() != o.getClass()) return false;
            VolumeRelation that = (VolumeRelation) o;
            return volume1 == that.volume1 && volume2 == that.volume2;
        }

        @Override
        public int hashCode() {
            return Objects.hash(volume1, volume2);
        }

        public VolumeRelation flip() {
            return new VolumeRelation(volume2, volume1);
        }

    }

}
