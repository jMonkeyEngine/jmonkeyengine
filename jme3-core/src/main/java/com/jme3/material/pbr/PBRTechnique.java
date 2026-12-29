package com.jme3.material.pbr;

import com.jme3.backend.Engine;
import com.jme3.backend.FrameCycle;
import com.jme3.commands.CommandBuffer;
import com.jme3.image.Texture;
import com.jme3.light.Lights;
import com.jme3.light.PackedLightBuffer;
import com.jme3.material.InstancedTechnique;
import com.jme3.material.PipelineKey;
import com.jme3.material.RenderBucket;
import com.jme3.material.RenderKey;
import com.jme3.math.ColorRGBA;
import com.jme3.mesh.CommonAttributes;
import com.jme3.mesh.Mesh;
import com.jme3.camera.ViewPort;
import com.jme3.scene.Scene;
import com.jme3.scene.pipes.StructPipe;
import com.jme3.scene.properties.*;
import com.jme3.util.struct.StructList;

import java.util.List;

/**
 * Renders nodes tagged {@code "pbr"} with the {@link PBR} shader, a port of the PBRLighting
 * material, lit by the scene's {@link Lights}.
 * <p>
 * A node's material is made from its {@link BaseColor}, {@link Metallic}, {@link Roughness},
 * {@link Emissive}, {@link EmissivePower}, {@link EmissiveIntensity},
 * {@link AlphaDiscardThreshold} and {@link NormalType}, defaulting as the PBRLighting material
 * does, and textured by its {@link ColorMap} as the base color map, its {@link NormalMap}, its
 * {@link MetallicRoughnessMap} and its {@link EmissiveMap}, each used only if present. Vertex
 * colors multiply the base color if the mesh has them.
 * <p>
 * Nodes are drawn instanced, as {@link InstancedTechnique} describes. Nodes with different
 * textures have different {@link Key render keys}, so they are drawn separately, each set of
 * textures with a descriptor set {@value PBR#TEXTURE_SET} of its own; the technique renders at
 * most as many different sets of textures as it has descriptor keys. Every draw shares the other
 * descriptor sets.
 * <p>
 * If its shader lights anything, the technique keeps the scene's lights in a
 * {@link PackedLightBuffer} of its own, {@link Lights#addListener listening} to them, and brings
 * the buffer up to date each frame before drawing.
 */
public class PBRTechnique extends InstancedTechnique<PBR> {

    /** Tag of the nodes this technique renders by default. */
    public static final String TAG = "pbr";

    private static final int INITIAL_LIGHT_CAPACITY = 8;

    // null if the shader lights nothing, e.g. rendering only depth
    private final PackedLightBuffer lights;

    /**
     * Creates a technique rendering the default entry points.
     *
     * @param scene scene to render
     * @param engine engine to create resources with
     * @param frames cycle of frames in flight
     * @param memberCount number of nodes the material and instance buffers initially have room
     *                    for, and number of different sets of textures that can be rendered
     */
    public PBRTechnique(Scene scene, Engine engine, FrameCycle frames, int memberCount) {
        this(scene, engine, frames, memberCount, new PBR("default"), memberCount);
    }

    /**
     * Creates a technique rendering nodes tagged {@code "pbr"} with another {@link PBR} shader:
     * other entry points of it, or of a subclass adding entry points.
     *
     * @param scene scene to render
     * @param engine engine to create resources with
     * @param frames cycle of frames in flight
     * @param memberCount number of nodes the material and instance buffers initially have room for
     * @param shader shader to render with, not yet compiled
     * @param descriptorKeyCount number of different keys each descriptor set is allocated for
     */
    protected PBRTechnique(Scene scene, Engine engine, FrameCycle frames, int memberCount, PBR shader, int descriptorKeyCount) {
        super(scene, engine, frames, shader, TAG, memberCount, descriptorKeyCount,
                materialPipe(scene, engine, memberCount, MaterialPipe.class, new PBR.Material(), MaterialPipe::new));
        watchProperties(ColorMap.class, NormalMap.class, MetallicRoughnessMap.class, EmissiveMap.class);
        watchPresence(Emissive.class, AlphaDiscardThreshold.class);
        if (shader.getLights().isUsed()) {
            lights = new PackedLightBuffer(engine, frames, INITIAL_LIGHT_CAPACITY);
            Lights.get(scene).addListener(lights);
        } else {
            lights = null;
        }
    }

    @Override
    protected void renderBuckets(CommandBuffer cmd, ViewPort vp, List<RenderBucket> buckets) {
        if (lights != null) {
            lights.update(cmd);
        }
        super.renderBuckets(cmd, vp, buckets);
    }

    @Override
    protected RenderKey createRenderKey(ViewPort vp, int node) {
        Mesh mesh = scene.getMesh(node);
        PipelineKey pipeline = PipelineKey.create(scene.getNode(node), shader, layout, vp.getOutputFrameBuffer());
        Key key = new Key(scene.getProperty(ColorMap.class, node),
                scene.getProperty(NormalMap.class, node),
                scene.getProperty(MetallicRoughnessMap.class, node),
                scene.getProperty(EmissiveMap.class, node));
        return new RenderKey(shader, pipeline, mesh, selectLod(node, mesh)).addDescriptor(PBR.TEXTURE_SET, key);
    }

    @Override
    protected void configureKey(ViewPort vp, int node, RenderKey key) {
        super.configureKey(vp, node, key);
        Key k = key.getDescriptor(PBR.TEXTURE_SET, Key.class);
        key.specialize(shader.VERTEX_COLOR, key.getMesh().containsVertexAttribute(CommonAttributes.color));
        key.specialize(shader.BASECOLORMAP, k.baseColorMap != null);
        key.specialize(shader.NORMALMAP, k.normalMap != null);
        key.specialize(shader.METALLICROUGHNESSMAP, k.metallicRoughnessMap != null);
        key.specialize(shader.EMISSIVE, scene.hasProperty(Emissive.class, node));
        key.specialize(shader.EMISSIVEMAP, k.emissiveMap != null);
        key.specialize(shader.DISCARD_ALPHA, scene.hasProperty(AlphaDiscardThreshold.class, node));
    }

    @Override
    protected void setDescriptors(ViewPort vp, RenderKey key) {
        super.setDescriptors(vp, key);
        Object d = key.getDescriptor();
        Key k = key.getDescriptor(PBR.TEXTURE_SET, Key.class);
        if (lights != null) {
            shader.getLights().set(d, lights);
        }
        shader.baseColorMap.setIfUsed(d, k.baseColorMap);
        shader.normalMap.setIfUsed(d, k.normalMap);
        shader.metallicRoughnessMap.setIfUsed(d, k.metallicRoughnessMap);
        shader.emissiveMap.setIfUsed(d, k.emissiveMap);
    }

    /**
     * Writes each node's {@link PBR.Material} from its properties, defaulting as the PBRLighting
     * material does.
     */
    public static class MaterialPipe extends StructPipe<PBR.Material> {

        private MaterialPipe(Scene scene, StructList<PBR.Material> array) {
            super(scene, array);
            map(BaseColor.class, m -> m.baseColor, ColorRGBA.White);
            map(Emissive.class, m -> m.emissive, ColorRGBA.Black);
            map(Metallic.class, m -> m.metallic, 1f);
            map(Roughness.class, m -> m.roughness, 1f);
            map(EmissivePower.class, m -> m.emissivePower, 3f);
            map(EmissiveIntensity.class, m -> m.emissiveIntensity, 2f);
            map(AlphaDiscardThreshold.class, m -> m.alphaDiscard, 0f);
            map(NormalType.class, m -> m.normalType, -1f);
        }

    }

    /**
     * This technique's descriptor part of descriptor set {@value PBR#TEXTURE_SET}: the textures of
     * a node, by identity. Textures the shader does not use are not told apart.
     */
    private class Key {

        private final Texture baseColorMap;
        private final Texture normalMap;
        private final Texture metallicRoughnessMap;
        private final Texture emissiveMap;

        public Key(Texture baseColorMap, Texture normalMap, Texture metallicRoughnessMap, Texture emissiveMap) {
            this.baseColorMap = baseColorMap;
            this.normalMap = normalMap;
            this.metallicRoughnessMap = metallicRoughnessMap;
            this.emissiveMap = emissiveMap;
        }

        @Override
        public boolean equals(Object o) {
            if (o == null || getClass() != o.getClass()) return false;
            Key k = (Key)o;
            return (!shader.baseColorMap.isUsed() || baseColorMap == k.baseColorMap)
                    && (!shader.normalMap.isUsed() || normalMap == k.normalMap)
                    && (!shader.metallicRoughnessMap.isUsed() || metallicRoughnessMap == k.metallicRoughnessMap)
                    && (!shader.emissiveMap.isUsed() || emissiveMap == k.emissiveMap);
        }

        @Override
        public int hashCode() {
            int h = System.identityHashCode(shader.baseColorMap.isUsed() ? baseColorMap : null);
            h = 31 * h + System.identityHashCode(shader.normalMap.isUsed() ? normalMap : null);
            h = 31 * h + System.identityHashCode(shader.metallicRoughnessMap.isUsed() ? metallicRoughnessMap : null);
            h = 31 * h + System.identityHashCode(shader.emissiveMap.isUsed() ? emissiveMap : null);
            return h;
        }

    }

}
