package com.jme3.vulkan.mesh.lod;

import com.jme3.vulkan.buffer.IdxBuffer;

/**
 * Selects which LOD of an {@link IdxBuffer} to draw a node with.
 * <p>
 * Selection is a function of the index buffer and of a {@link LodContext} describing the node
 * and viewport being drawn: selectors keep no record of what they selected, so one selector,
 * and the index buffer it serves, can be shared by any number of nodes and viewports.
 */
public interface LodSelector {

    /**
     * Selects the LOD to draw a node with, offset by the context's
     * {@link LodContext#getLodBias() LOD bias}.
     *
     * @param indices index buffer whose LODs to select from
     * @param ctx node and viewport being drawn
     * @return LOD to draw, from 0 to {@link IdxBuffer#getNumLodLevels()} minus one
     */
    default int select(IdxBuffer indices, LodContext ctx) {
        int level = selectLevel(indices, ctx) + ctx.getLodBias();
        return Math.max(0, Math.min(level, indices.getNumLodLevels() - 1));
    }

    /**
     * Selects the LOD to draw a node with, before the context's LOD bias is applied.
     *
     * @param indices index buffer whose LODs to select from
     * @param ctx node and viewport being drawn
     * @return LOD to draw; values outside the buffer's LODs are clamped
     */
    int selectLevel(IdxBuffer indices, LodContext ctx);

}
