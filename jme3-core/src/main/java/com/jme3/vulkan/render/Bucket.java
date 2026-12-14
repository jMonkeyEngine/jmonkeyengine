package com.jme3.vulkan.render;

import com.jme3.renderer.ViewPort;

public interface Bucket {

    int Opaque = 0;
    int Sky = 1;
    int Transparent = 2;
    int Gui = 3;

    int compare(ViewPort vp, int a, int b);

    /**
     * Returns true if techniques must render this bucket's nodes in the order it sorts them, e.g.
     * back to front so blending composes correctly. Otherwise techniques may reorder the nodes
     * they render, e.g. to group nodes sharing a pipeline and mesh into fewer draws, which
     * keeps the bucket's order only within each group.
     *
     * @return false by default
     */
    default boolean preservesOrder() {
        return false;
    }

    /**
     * Returns true if techniques must render nodes with world bucket hint {@code hint} in the order
     * {@code vp} sorted them: if the bucket registered for the hint
     * {@link #preservesOrder() preserves order}, or, if none is registered, if the hint is
     * {@link #Transparent} or {@link #Gui}, whose nodes are layered in the order they are given.
     *
     * @param vp viewport rendering the nodes
     * @param hint world bucket hint of the nodes
     * @return true if the nodes must not be reordered
     */
    static boolean preservesOrder(ViewPort vp, int hint) {
        Bucket bucket = vp.getBuckets().get(hint);
        if (bucket != null) {
            return bucket.preservesOrder();
        }
        return hint == Transparent || hint == Gui;
    }

}
