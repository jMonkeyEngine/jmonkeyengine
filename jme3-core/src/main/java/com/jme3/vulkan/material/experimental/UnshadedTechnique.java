package com.jme3.vulkan.material.experimental;

import com.jme3.anim.SkinningControl;
import com.jme3.backend.Engine;
import com.jme3.math.Matrix4f;
import com.jme3.math.Vector2i;
import com.jme3.renderer.ViewPort;
import com.jme3.scene.Mesh;
import com.jme3.util.struct.StructList;
import com.jme3.vulkan.alloc.BufferType;
import com.jme3.vulkan.alloc.MemoryAllocator;
import com.jme3.vulkan.buffer.GpuBuffer;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.frames.FrameCycle;
import com.jme3.vulkan.mesh.CommonAttributes;
import com.jme3.vulkan.render.RenderList;
import com.jme3.vulkan.scene.Scene;
import com.jme3.vulkan.scene.pipes.StructPipe;
import com.jme3.vulkan.scene.properties.*;
import com.jme3.vulkan.shadergen.Shader;
import com.jme3.vulkan.shadergen.impl.Unshaded;
import com.jme3.vulkan.shadergen.impl.Unshaded.Material;

/**
 * Renders nodes tagged {@code "unshaded"} with a color made from the mesh's vertex colors, the
 * node's {@link BaseColor} and its {@link ColorMap}, each used only if present. A node's
 * {@link AlphaDiscardThreshold} discards fragments with less alpha, and its {@link Desaturation}
 * blends the color toward gray.
 */
public class UnshadedTechnique extends AbstractShadingTechnique<Unshaded> {

    public static final String TAG = "unshaded";

    private final Shader.Transforms transforms = MemoryAllocator.malloc(new Shader.Transforms());
    private final MaterialPipe materials;

    public UnshadedTechnique(Scene scene, Engine engine, FrameCycle frames, int memberCount) {
        super(scene, engine, frames, new Unshaded(), TAG, memberCount);
        materials = scene.getComponent(MaterialPipe.class, s -> {
            StructList<Material> list = new StructList<>(new Material(), memberCount,
                    bytes -> engine.createBuffer(BufferType.Dynamic, bytes, GpuBuffer.Role.Uniform));
            list.setupLayout(shader.material.getLayout(), engine.getMinUniformOffsetAlignment());
            return new MaterialPipe(s, list);
        });
    }

    @Override
    public void render(CommandBuffer cmd, ViewPort vp, RenderList.Section nodes) {

        RenderList.Section render = take(nodes);

        // every material is given a slot before any is bound, since the material buffer is
        // replaced if a new slot makes it grow
        for (int i = 0; i < render.size(); i++) {
            materials.get(render.get(i));
        }
        materials.getArray().getBuffer().flushCache();

        Matrix4f worldViewProj = new Matrix4f();

        for (int i = 0; i < render.size(); i++) {
            int node = render.get(i);

            Mesh mesh = scene.getMesh(node);
            Vector2i bones = scene.getProperty(BoneMatrices.class, node, Vector2i.ZERO);
            boolean skinned = bones.y > 0;

            shader.resetSpecializationValues();
            shader.SKINNING.set(skinned);
            shader.VERTEX_COLOR.set(mesh.containsVertexAttribute(CommonAttributes.color));
            shader.COLOR.set(scene.hasProperty(BaseColor.class, node));
            shader.COLORMAP.set(scene.hasProperty(ColorMap.class, node));
            shader.DISCARD_ALPHA.set(scene.hasProperty(AlphaDiscardThreshold.class, node));
            shader.DESATURATE.set(scene.hasProperty(Desaturation.class, node));

            bindPipeline(cmd, createPipelineKey(vp, node));

            transforms.worldViewProjection.set(vp.getCamera().getViewProjectionMatrix().mult(scene.getWorldMatrix(node, worldViewProj), worldViewProj));
            transforms.firstBone.set(skinned ? bones.x : 0);
            shader.transforms.set(cmd, transforms.cache().getBytes());

            shader.material.set(0, node, materials.get(node));
            shader.colorMap.setFrom(node, scene.getComponent(ColorMap.class));
            shader.boneMatrices.set(0, node, SkinningControl.getBoneMatrixBuffer(engine));
            shader.bindDescriptors(cmd, node);

            draw(cmd, mesh);

        }

    }

    @Override
    public void tagRemoved(Scene scene, int node, String tag) {
        shader.releaseDescriptors(node);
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

}
