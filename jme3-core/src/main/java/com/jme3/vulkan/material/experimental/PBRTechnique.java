package com.jme3.vulkan.material.experimental;

import com.jme3.backend.Engine;
import com.jme3.light.LightBuffer;
import com.jme3.light.Lights;
import com.jme3.light.PackedLightBuffer;
import com.jme3.math.ColorRGBA;
import com.jme3.renderer.ViewPort;
import com.jme3.scene.Mesh;
import com.jme3.texture.Texture;
import com.jme3.util.struct.StructList;
import com.jme3.vulkan.buffer.BufferDescription;
import com.jme3.vulkan.buffer.DataBuffer;
import com.jme3.vulkan.buffer.GpuBuffer;
import com.jme3.vulkan.frames.FrameCycle;
import com.jme3.vulkan.mesh.CommonAttributes;
import com.jme3.vulkan.scene.Scene;
import com.jme3.vulkan.scene.pipes.StructPipe;
import com.jme3.vulkan.scene.properties.*;
import com.jme3.vulkan.shadergen.impl.PBR;

import java.util.Objects;

/**
 * Renders nodes tagged {@code "pbr"} with the {@link PBR} shader, a port of the PBRLighting
 * material, lit by the scene's {@link Lights}, which must be held in a {@link PackedLightBuffer}.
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
 * textures with descriptor sets of its own; the technique renders at most as many different sets
 * of textures as it has descriptor keys.
 */
public class PBRTechnique extends InstancedTechnique<PBR, RenderKey<PBRTechnique.Key>> {

    public static final String TAG = "pbr";

    private final LightDescription lightDescription = new LightDescription();

    /**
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
     * @param descriptorKeyCount number of different descriptor keys to allocate descriptor sets for
     */
    protected PBRTechnique(Scene scene, Engine engine, FrameCycle frames, int memberCount, PBR shader, int descriptorKeyCount) {
        super(scene, engine, frames, shader, TAG, memberCount, descriptorKeyCount,
                materialPipe(scene, engine, memberCount, MaterialPipe.class, new PBR.Material(), MaterialPipe::new));
    }

    @Override
    protected RenderKey<Key> createRenderKey(ViewPort vp, int node) {
        Mesh mesh = scene.getMesh(node);
        PipelineKey pipeline = PipelineKey.create(scene.getNode(node), shader, layout, vp.getOutputFrameBuffer());
        Key key = new Key(getDescriptor(vp, node),
                scene.getProperty(ColorMap.class, node, null),
                scene.getProperty(NormalMap.class, node, null),
                scene.getProperty(MetallicRoughnessMap.class, node, null),
                scene.getProperty(EmissiveMap.class, node, null));
        return new RenderKey<>(shader, pipeline, key, mesh, selectLod(node, mesh));
    }

    /**
     * Gets what else, besides its textures, tells apart the descriptor sets {@code node} is drawn
     * with, e.g. the resources of an effect.
     *
     * @param vp viewport rendering the node
     * @param node node id
     * @return null unless overridden
     */
    protected Object getDescriptor(ViewPort vp, int node) {
        return null;
    }

    @Override
    protected void configureKey(ViewPort vp, int node, RenderKey<Key> key) {
        super.configureKey(vp, node, key);
        Key k = key.getDescriptor();
        key.specialize(shader.VERTEX_COLOR, key.getMesh().containsVertexAttribute(CommonAttributes.color));
        key.specialize(shader.BASECOLORMAP, k.baseColorMap != null);
        key.specialize(shader.NORMALMAP, k.normalMap != null);
        key.specialize(shader.METALLICROUGHNESSMAP, k.metallicRoughnessMap != null);
        key.specialize(shader.EMISSIVE, scene.hasProperty(Emissive.class, node));
        key.specialize(shader.EMISSIVEMAP, k.emissiveMap != null);
        key.specialize(shader.DISCARD_ALPHA, scene.hasProperty(AlphaDiscardThreshold.class, node));
    }

    @Override
    protected void setDescriptors(ViewPort vp, RenderKey<Key> key) {
        super.setDescriptors(vp, key);
        Key k = key.getDescriptor();
        // shaders not lighting anything, e.g. rendering only depth, need no lights in the scene
        if (shader.getLights().isUsed()) {
            lightDescription.lights = getLightBuffer();
            shader.getLights().set(k, lightDescription);
        }
        shader.baseColorMap.setIfUsed(k, k.baseColorMap);
        shader.normalMap.setIfUsed(k, k.normalMap);
        shader.metallicRoughnessMap.setIfUsed(k, k.metallicRoughnessMap);
        shader.emissiveMap.setIfUsed(k, k.emissiveMap);
    }

    /**
     * @return the buffer holding the scene's lights
     * @throws IllegalStateException if the scene has no lights, or they are not held in a
     *                               {@link PackedLightBuffer}
     */
    private PackedLightBuffer getLightBuffer() {
        LightBuffer buffer = Lights.get(scene).getBuffer();
        if (!(buffer instanceof PackedLightBuffer)) {
            throw new IllegalStateException(getClass().getSimpleName() + " needs lights held in a "
                    + PackedLightBuffer.class.getSimpleName() + ", not " + buffer.getClass().getName() + ".");
        }
        return (PackedLightBuffer)buffer;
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
     * A render key's descriptor: the textures of a node, by identity, and whatever
     * {@link #getDescriptor} adds. Textures the shader does not use are not told apart.
     */
    public class Key {

        private final Object descriptor;
        private final Texture baseColorMap;
        private final Texture normalMap;
        private final Texture metallicRoughnessMap;
        private final Texture emissiveMap;

        public Key(Object descriptor, Texture baseColorMap, Texture normalMap, Texture metallicRoughnessMap, Texture emissiveMap) {
            this.descriptor = descriptor;
            this.baseColorMap = baseColorMap;
            this.normalMap = normalMap;
            this.metallicRoughnessMap = metallicRoughnessMap;
            this.emissiveMap = emissiveMap;
        }

        /**
         * @return what {@link #getDescriptor} gave for the node
         */
        public Object getDescriptor() {
            return descriptor;
        }

        @Override
        public boolean equals(Object o) {
            if (o == null || getClass() != o.getClass()) return false;
            Key k = (Key)o;
            return Objects.equals(descriptor, k.descriptor)
                    && (!shader.baseColorMap.isUsed() || baseColorMap == k.baseColorMap)
                    && (!shader.normalMap.isUsed() || normalMap == k.normalMap)
                    && (!shader.metallicRoughnessMap.isUsed() || metallicRoughnessMap == k.metallicRoughnessMap)
                    && (!shader.emissiveMap.isUsed() || emissiveMap == k.emissiveMap);
        }

        @Override
        public int hashCode() {
            int h = Objects.hashCode(descriptor);
            h = 31 * h + System.identityHashCode(shader.baseColorMap.isUsed() ? baseColorMap : null);
            h = 31 * h + System.identityHashCode(shader.normalMap.isUsed() ? normalMap : null);
            h = 31 * h + System.identityHashCode(shader.metallicRoughnessMap.isUsed() ? metallicRoughnessMap : null);
            h = 31 * h + System.identityHashCode(shader.emissiveMap.isUsed() ? emissiveMap : null);
            return h;
        }

    }

    /**
     * Describes the current frame's device buffer of a {@link PackedLightBuffer} to the light
     * storage descriptor: its header and every light. The device buffer differs between frames
     * in flight, and is replaced when it grows, which the descriptor sets notice and rewrite.
     */
    private static class LightDescription implements BufferDescription {

        private PackedLightBuffer lights;

        @Override
        public GpuBuffer getBuffer() {
            return lights.getBuffer();
        }

        @Override
        public int offset() {
            return 0;
        }

        @Override
        public int size() {
            return lights.getDataSize();
        }

        @Override
        public DataBuffer cache() {
            throw new UnsupportedOperationException("Lights are written through their light buffer.");
        }

        @Override
        public void bind(GpuBuffer buffer, int offset) {
            throw new UnsupportedOperationException("Light buffers bind their own device buffers.");
        }

        @Override
        public void unbind() {
            throw new UnsupportedOperationException("Light buffers bind their own device buffers.");
        }

    }

}
