package com.jme3.material.unshaded;

import com.jme3.backend.Engine;
import com.jme3.backend.FrameCycle;
import com.jme3.image.Texture;
import com.jme3.material.InstancedTechnique;
import com.jme3.material.PipelineKey;
import com.jme3.material.RenderKey;
import com.jme3.mesh.CommonAttributes;
import com.jme3.mesh.Mesh;
import com.jme3.camera.ViewPort;
import com.jme3.scene.Scene;
import com.jme3.scene.pipes.StructPipe;
import com.jme3.scene.properties.*;
import com.jme3.util.struct.StructList;


/**
 * Renders nodes tagged {@code "unshaded"} with a color made from the mesh's vertex colors, the
 * node's {@link BaseColor} and its {@link ColorMap}, each used only if present. A node's
 * {@link AlphaDiscardThreshold} discards fragments with less alpha, and its {@link Desaturation}
 * blends the color toward gray.
 * <p>
 * Nodes are drawn instanced, as {@link InstancedTechnique} describes. Nodes with different color
 * maps have different {@link Key render keys}, so they are drawn separately, each color map with
 * a descriptor set of its own; the technique renders at most as many different color maps as it
 * has descriptor keys. Every draw shares the other descriptor sets.
 */
public class UnshadedTechnique extends InstancedTechnique<Unshaded> {

    /** Tag of the nodes this technique renders by default. */
    public static final String TAG = "unshaded";

    /**
     * Creates a technique rendering the default entry points.
     *
     * @param scene scene to render
     * @param engine engine to create resources with
     * @param frames cycle of frames in flight
     * @param memberCount number of nodes the material and instance buffers initially have room
     *                    for, and number of different color maps that can be rendered
     */
    public UnshadedTechnique(Scene scene, Engine engine, FrameCycle frames, int memberCount) {
        this(scene, engine, frames, memberCount, new Unshaded("default"), memberCount);
    }

    /**
     * Creates a technique rendering nodes tagged {@code "unshaded"} with another {@link Unshaded} shader:
     * other entry points of it, or of a subclass adding entry points.
     *
     * @param scene scene to render
     * @param engine engine to create resources with
     * @param frames cycle of frames in flight
     * @param memberCount number of nodes the material and instance buffers initially have room for
     * @param shader shader to render with, not yet compiled
     * @param descriptorKeyCount number of different keys each descriptor set is allocated for
     */
    protected UnshadedTechnique(Scene scene, Engine engine, FrameCycle frames, int memberCount, Unshaded shader, int descriptorKeyCount) {
        super(scene, engine, frames, shader, TAG, memberCount, descriptorKeyCount,
                materialPipe(scene, engine, memberCount, MaterialPipe.class, new Unshaded.Material(), MaterialPipe::new));
        watchProperties(ColorMap.class);
        watchPresence(BaseColor.class, AlphaDiscardThreshold.class, Desaturation.class);
    }

    @Override
    protected RenderKey createRenderKey(ViewPort vp, int node) {
        Mesh mesh = scene.getMesh(node);
        PipelineKey pipeline = PipelineKey.create(scene.getNode(node), shader, layout, vp.getOutputFrameBuffer());
        return new RenderKey(shader, pipeline, mesh, selectLod(node, mesh))
                .addDescriptor(shader.colorMap.getSet(), new Key(scene.getProperty(ColorMap.class, node, null)));
    }

    @Override
    protected void configureKey(ViewPort vp, int node, RenderKey key) {
        super.configureKey(vp, node, key);
        key.specialize(shader.VERTEX_COLOR, key.getMesh().containsVertexAttribute(CommonAttributes.color));
        key.specialize(shader.COLOR, scene.hasProperty(BaseColor.class, node));
        key.specialize(shader.COLORMAP, key.getDescriptor(shader.colorMap.getSet(), Key.class).colorMap != null);
        key.specialize(shader.DISCARD_ALPHA, scene.hasProperty(AlphaDiscardThreshold.class, node));
        key.specialize(shader.DESATURATE, scene.hasProperty(Desaturation.class, node));
    }

    @Override
    protected void setDescriptors(ViewPort vp, RenderKey key) {
        super.setDescriptors(vp, key);
        shader.colorMap.setIfUsed(key.getDescriptor(), key.getDescriptor(shader.colorMap.getSet(), Key.class).colorMap);
    }

    /**
     * Writes each node's {@link Unshaded.Material} from its properties.
     */
    public static class MaterialPipe extends StructPipe<Unshaded.Material> {
        private MaterialPipe(Scene scene, StructList<Unshaded.Material> array) {
            super(scene, array);
            map(BaseColor.class, p -> p.color);
            map(GlowColor.class, p -> p.glow);
            map(AlphaDiscardThreshold.class, p -> p.alphaDiscard);
            map(Desaturation.class, p -> p.desaturation);
        }
    }

    /**
     * This technique's descriptor part of the color map's descriptor set: the color map, by
     * identity.
     */
    public class Key {

        private final Texture colorMap; // add more texture fields as needed

        /**
         * Creates a key.
         *
         * @param colorMap color map, compared by identity
         */
        public Key(Texture colorMap) {
            this.colorMap = colorMap;
        }

        @Override
        public boolean equals(Object o) {
            if (o == null || getClass() != o.getClass()) return false;
            Key key = (Key) o;
            return !shader.colorMap.isUsed() || colorMap == key.colorMap;
        }

        @Override
        public int hashCode() {
            return System.identityHashCode(shader.colorMap.isUsed() ? colorMap : null);
        }

    }

}
