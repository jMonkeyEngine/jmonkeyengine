package com.jme3.scene;

import com.jme3.math.Vector3f;
import com.jme3.camera.ViewPort;
import com.jme3.commands.CommandBuffer;
import com.jme3.material.ShadingTechnique;

import java.util.List;

/**
 * Renders a section of a {@link RenderList} with a list of shading techniques, in an order of its
 * own.
 */
public interface Bucket {

    /**
     * Renders the available nodes.
     *
     * @param cmd command buffer to record to
     * @param vp viewport being rendered
     * @param available nodes to render
     * @param techniques techniques that may render the nodes, in order of preference
     */
    void render(CommandBuffer cmd, ViewPort vp, RenderList.Section available, List<ShadingTechnique> techniques);

    /** Sorts nodes front to back, then lets each technique take and render the nodes it selects. */
    Bucket OPAQUE = (cmd, vp, available, techniques) -> {
        Vector3f vec1 = new Vector3f();
        Vector3f vec2 = new Vector3f();
        available.sort((a, b) -> {
            vp.getScene().getWorldTranslation(a, vec1);
            vp.getScene().getWorldTranslation(b, vec2);
            Vector3f camLoc = vp.getCamera().getLocation();
            return Float.compare(camLoc.distanceSquared(vec1), camLoc.distanceSquared(vec2));
        });
        for (ShadingTechnique t : techniques) {
            if (available.isEmpty()) {
                break;
            }
            t.render(cmd, vp, available.partition(t::select));
        }
    };

    /**
     * Sorts nodes back to front, and renders them one at a time, each with the first technique that
     * selects it.
     */
    Bucket TRANSPARENT = (cmd, vp, available, techniques) -> {
        Vector3f vec1 = new Vector3f();
        Vector3f vec2 = new Vector3f();
        available.sort((a, b) -> {
            vp.getScene().getWorldTranslation(a, vec1);
            vp.getScene().getWorldTranslation(b, vec2);
            Vector3f camLoc = vp.getCamera().getLocation();
            return Float.compare(camLoc.distanceSquared(vec2), camLoc.distanceSquared(vec1));
        });
        nodeLoop: while (!available.isEmpty()) {
            RenderList.Section s = available.take(1);
            for (ShadingTechnique t : techniques) {
                if (t.select(s.get(0))) {
                    t.render(cmd, vp, s);
                    continue nodeLoop;
                }
            }
            break;
        }
    };

}
