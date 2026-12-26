package com.jme3.example;

import com.jme3.backend.Engine;
import com.jme3.math.Matrix4f;
import com.jme3.renderer.ViewPort;
import com.jme3.util.struct.Std430Struct;
import com.jme3.util.struct.StructList;
import com.jme3.vulkan.alloc.BufferType;
import com.jme3.vulkan.alloc.MemoryAllocator;
import com.jme3.vulkan.buffer.GpuBuffer;
import com.jme3.vulkan.frames.FrameCycle;
import com.jme3.vulkan.material.experimental.BasicShadingTechnique;
import com.jme3.vulkan.material.experimental.RenderKey;
import com.jme3.vulkan.material.shader.ShaderStage;
import com.jme3.vulkan.scene.Scene;
import com.jme3.vulkan.scene.pipes.StructPipe;
import com.jme3.vulkan.scene.properties.BaseColor;
import com.jme3.vulkan.shadergen.*;
import com.jme3.vulkan.shadergen.vars.Mat4;
import com.jme3.vulkan.shadergen.vars.Vec3;
import com.jme3.vulkan.shadergen.vars.Vec4;

public class HelloTechnique extends BasicShadingTechnique<HelloTechnique.HelloShader, Shader.Transforms> {

    public static final String TAG = "hello_shading";
    private final Matrix4f tmpMat = new Matrix4f();

    public HelloTechnique(Scene scene, Engine engine, FrameCycle frames, int descriptorKeyCount) {
        super(scene, engine, frames, new HelloShader(), TAG, descriptorKeyCount);
        scene.getComponent(MaterialPipe.class, s -> new MaterialPipe(s, engine));
    }

    @Override
    protected void setupKey(ViewPort vp, int node, RenderKey key) {
        // DescriptorKey determines what descriptor set is used on the set.
        // Here we require a different descriptor set for each node.
        key.addDescriptor(shader.material.getSet(), node);
    }

    @Override
    protected void setDescriptors(ViewPort vp, RenderKey key) {
        shader.material.setIfUsed(key.getDescriptor(), scene.getComponent(StructPipe.class));
    }

    @Override
    protected void writeConstants(ViewPort vp, int node, RenderKey key, Shader.Transforms constants) {
        constants.worldViewProjection.set(scene.getWorldMatrix(node, tmpMat).multLocal(vp.getCamera().getViewProjectionMatrix()));
    }

    public static class HelloShader extends Shader {

        public final Uniform<Material> material = Global.uniform(1, new Material());
        public final PushConstants<Transforms> push = Global.pushConstants(new Transforms());

        @EntryPoint(stage = ShaderStage.Vertex)
        public void myVertex(@Attr(loc=0, name="position") Vec3 pos) {
            Mat4 tMat = push.use().worldViewProjection.var();
            gl.clipPosition.set(tMat.mult(new Vec4(pos, 1.0f)));
        }

        @EntryPoint(stage = ShaderStage.Fragment)
        public void myFragment(@Out(0) Vec4 pixelColor) {
            pixelColor.set(material.use().color.var());
        }

    }

    public static class Material extends Std430Struct {
        public final ColorField color = add(new ColorField());
    }

    // maps scene properties -> the material struct
    public static class MaterialPipe extends StructPipe<Material> {
        public MaterialPipe(Scene scene, MemoryAllocator alloc) {
            super(scene, StructList.std430(new Material(), 10,
                    n -> alloc.createBuffer(BufferType.Dynamic, n, GpuBuffer.Role.Uniform)));
            map(BaseColor.class, m -> m.color);
        }
    }

}
