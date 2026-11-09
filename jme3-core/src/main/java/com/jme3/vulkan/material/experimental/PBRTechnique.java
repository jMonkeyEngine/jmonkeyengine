package com.jme3.vulkan.material.experimental;

import com.jme3.backend.Engine;
import com.jme3.math.Matrix4f;
import com.jme3.renderer.ViewPort;
import com.jme3.util.natives.Destructor;
import com.jme3.util.struct.StructList;
import com.jme3.vulkan.buffer.DataBuffer;
import com.jme3.vulkan.buffer.GpuBuffer;
import com.jme3.vulkan.alloc.BufferType;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.pipeline.PipelineLayout;
import com.jme3.vulkan.pipeline.PipelineShader;
import com.jme3.vulkan.pipeline.graphics.GraphicsPipeline;
import com.jme3.vulkan.render.RenderList;
import com.jme3.vulkan.scene.Scene;
import com.jme3.vulkan.scene.components.*;
import com.jme3.vulkan.scene.pipes.StructPipe;
import com.jme3.vulkan.shadergen.impl.PBR;
import com.jme3.vulkan.shadergen.impl.PBR.Material;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Renders simple PBR materials using flat color, metallic, and roughness, and a normal texture.
 */
public class PBRTechnique implements ShadingTechnique {

    /**
     * Size of the zero buffer bound for missing vertex attributes: one 16-byte element, more than
     * the 4 bytes each null attribute reads.
     */
    private static final int NULL_VERTEX_BUFFER_SIZE = 16;

    private final Scene scene;
    private final PipelineLayout layout;
    private final List<PipelineShader> shaderStages = Collections.emptyList();
    private final PBR shader = new PBR();
    private final PBR.Transforms transforms = new PBR.Transforms();
    // read by every vertex attribute a mesh lacks; null attributes read 4 bytes at offset zero
    private final GpuBuffer nullVertexBuffer;

    private final Map<PipelineKey, GraphicsPipeline> pipelineCache = new HashMap<>();

    public PBRTechnique(Scene scene, Engine engine, int memberCount) {
        this.scene = scene;
        shader.compile(engine, memberCount);
        layout = engine.createPipelineLayout(shader.getSetLayouts(), shader.getPushConstantRanges());
        ByteBuffer transformData = MemoryUtil.memAlloc(transforms.size());
        transforms.bind(new DataBuffer(transformData));
        Destructor.run(transformData, () -> MemoryUtil.memFree(transformData));
        nullVertexBuffer = engine.createBuffer(BufferType.Streaming, NULL_VERTEX_BUFFER_SIZE, GpuBuffer.Role.Vertex);
        MemoryUtil.memSet(nullVertexBuffer.cache().getAddress(), 0, NULL_VERTEX_BUFFER_SIZE);
        nullVertexBuffer.flushCache();
    }

    @Override
    public boolean acceptNode(int node) {
        return scene.hasTag("pbr", node);
    }

    @Override
    public void render(CommandBuffer cmd, ViewPort vp, RenderList.Section nodes) {

        RenderList.Section sect = nodes.partition(n -> scene.hasTag("pbr", n) && scene.hasMesh(n));

        Matrix4f worldViewProj = new Matrix4f();

        for (int i = 0; i < sect.size(); i++) {
            int node = sect.get(i);

            // attributes the mesh lacks all read the null binding in formats fixed by the shader,
            // so meshes with the same buffer layouts share a pipeline whatever attributes they lack
            PipelineKey key = PipelineKey.create(scene.getNode(node), shader.getVertexAttributes()::get,
                    shader.getNullAttributeFormats());
            key.setPushConstants(layout.getPushConstantRanges());
            key.setAttachments(vp.getOutputFrameBuffer());

            GraphicsPipeline pipeline = pipelineCache.computeIfAbsent(key, k -> new GraphicsPipeline(layout, shaderStages, k));
            cmd.cmdBindPipeline(pipeline);

            transforms.worldViewProjection.set(scene.getWorldMatrix(node, worldViewProj)
                    .multLocal(vp.getCamera().getViewProjectionMatrix()));
            shader.getTransforms().set(cmd, transforms.cache().getBytes());

            shader.getMaterial().set(node, scene.getComponent(MaterialPipe.class).get(node));
            shader.getColorMap().setFrom(node, scene.getComponent(ColorMap.class));
            shader.getNormalMap().setFrom(node, scene.getComponent(NormalMap.class));
            shader.bindDescriptors(cmd, node);

            shader.draw(cmd, scene.getMesh(node), nullVertexBuffer);

        }
    }

    @Override
    public void tagAdded(Scene scene, int node, String tag) {}

    @Override
    public void tagRemoved(Scene scene, int node, String tag) {
        shader.releaseDescriptors(node);
    }

    private static class MaterialPipe extends StructPipe<Material> {

        private MaterialPipe(Scene scene, StructList<Material> array) {
            super(scene, array);
            map(BaseColor.class, p -> p.baseColor);
            map(Metallic.class, p -> p.metallic);
            map(Roughness.class, p -> p.roughness);
        }

    }

}
