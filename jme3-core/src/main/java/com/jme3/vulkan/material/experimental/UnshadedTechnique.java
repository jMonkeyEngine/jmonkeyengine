package com.jme3.vulkan.material.experimental;

import com.jme3.backend.Engine;
import com.jme3.math.ColorRGBA;
import com.jme3.renderer.ViewPort;
import com.jme3.texture.Texture;
import com.jme3.util.struct.Struct;
import com.jme3.util.struct.StructList;
import com.jme3.vulkan.frames.FrameCycle;
import com.jme3.vulkan.mesh.CommonAttributes;
import com.jme3.vulkan.scene.Scene;
import com.jme3.vulkan.scene.pipes.StructPipe;
import com.jme3.vulkan.scene.properties.*;
import com.jme3.vulkan.shadergen.impl.Unshaded;


/**
 * Renders nodes tagged {@code "unshaded"} with a color made from the mesh's vertex colors, the
 * node's {@link BaseColor} and its {@link ColorMap}, each used only if present. A node's
 * {@link AlphaDiscardThreshold} discards fragments with less alpha, and its {@link Desaturation}
 * blends the color toward gray.
 * <p>
 * Nodes are drawn instanced, as {@link InstancedTechnique} describes. Nodes with different color
 * maps are drawn in separate runs, each with descriptor sets of the color map's own, so the
 * technique renders at most as many different color maps as it has descriptor keys.
 */
public class UnshadedTechnique extends InstancedTechnique<Unshaded> {

    public static final String TAG = "unshaded";

    /**
     * @param scene scene to render
     * @param engine engine to create resources with
     * @param frames cycle of frames in flight
     * @param memberCount number of nodes the material and instance buffers initially have room
     *                    for, and number of different color maps that can be rendered
     */
    public UnshadedTechnique(Scene scene, Engine engine, FrameCycle frames, int memberCount) {
        this(scene, engine, frames, memberCount, "default", memberCount);
    }

    /**
     * Creates a technique rendering nodes tagged {@code "unshaded"} with other entry points of
     * the {@link Unshaded} shader, e.g. to render shadows.
     *
     * @param scene scene to render
     * @param engine engine to create resources with
     * @param frames cycle of frames in flight
     * @param memberCount number of nodes the material and instance buffers initially have room for
     * @param shaderTag tag of the shader's entry points to render with
     * @param descriptorKeyCount number of {@link #getDescriptorKey descriptor keys} to allocate
     *                           descriptor sets for
     */
    protected UnshadedTechnique(Scene scene, Engine engine, FrameCycle frames, int memberCount, String shaderTag, int descriptorKeyCount) {
        super(scene, engine, frames, new Unshaded(shaderTag), TAG, memberCount, descriptorKeyCount,
                materialPipe(scene, engine, memberCount, MaterialPipe.class, new Material(), MaterialPipe::new));
    }

    @Override
    protected void specialize(ViewPort vp, int node) {
        shader.VERTEX_COLOR.set(scene.getMesh(node).containsVertexAttribute(CommonAttributes.color));
        shader.COLOR.set(scene.hasProperty(BaseColor.class, node));
        shader.COLORMAP.set(scene.hasProperty(ColorMap.class, node));
        shader.DISCARD_ALPHA.set(scene.hasProperty(AlphaDiscardThreshold.class, node));
        shader.DESATURATE.set(scene.hasProperty(Desaturation.class, node));
    }

    @Override
    protected boolean canInstance(int node, int next) {
        return colorMap(node) == colorMap(next);
    }

    /**
     * @return a key per color map, so runs with different color maps bind different descriptor sets
     */
    @Override
    protected Object getDescriptorKey(ViewPort vp, int node) {
        return new TextureKey(super.getDescriptorKey(vp, node), colorMap(node));
    }

    @Override
    protected void setDescriptors(ViewPort vp, Object key, int node) {
        super.setDescriptors(vp, key, node);
        setIfUsed(shader.colorMap, key, colorMap(node));
    }

    private Texture colorMap(int node) {
        return scene.getProperty(ColorMap.class, node, null);
    }

    /**
     * A node's material. In std430 it is {@value Unshaded#MATERIAL_VECTORS} vec4, which is how
     * the shader reads it.
     */
    public static class Material extends Struct {
        public final Field<ColorRGBA> color = add(new Field<>(new ColorRGBA()));
        public final Field<ColorRGBA> glow = add(new Field<>(new ColorRGBA()));
        public final Field<Float> alphaDiscard = add(new Field<>(0f));
        public final Field<Float> desaturation = add(new Field<>(0f));
    }

    public static class MaterialPipe extends StructPipe<Material> {

        private MaterialPipe(Scene scene, StructList<Material> array) {
            super(scene, array);
            map(BaseColor.class, p -> p.color);
            map(GlowColor.class, p -> p.glow);
            map(AlphaDiscardThreshold.class, p -> p.alphaDiscard);
            map(Desaturation.class, p -> p.desaturation);
        }

    }

    /**
     * Descriptor key of the runs drawn with a color map, by identity of the texture.
     */
    private static final class TextureKey {

        private final Object base;
        private final Texture texture;

        private TextureKey(Object base, Texture texture) {
            this.base = base;
            this.texture = texture;
        }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof TextureKey)) return false;
            TextureKey k = (TextureKey)o;
            return base.equals(k.base) && texture == k.texture;
        }

        @Override
        public int hashCode() {
            return 31 * base.hashCode() + System.identityHashCode(texture);
        }

    }

}
