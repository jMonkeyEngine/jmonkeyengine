package com.jme3.shadow;

import com.jme3.vulkan.material.shader.ShaderStage;
import com.jme3.vulkan.shadergen.*;
import com.jme3.vulkan.shadergen.impl.Unshaded;
import com.jme3.vulkan.shadergen.vars.*;

import static com.jme3.vulkan.shadergen.struct.ShaderStructs.var;

/**
 * The {@link Unshaded} shader, with entry points rendering shadows. Nodes cast shadows with the
 * {@value ShadowLibrary#PRE_SHADOW} entry points, which are Unshaded's own
 * {@link com.jme3.vulkan.shadergen.impl.InstancedShader#DEPTH depth} entry points, and receive them
 * with the {@value ShadowLibrary#POST_SHADOW} entry points, which compute shadows with the
 * {@link #getShadows() shadow library} and discard the same fragments as the default entry points
 * do. Meshes have no normals, so shadows are not kept off faces turned away from the light,
 * whatever the renderer's {@link AbstractShadowRenderer#setRenderBackFacesShadows back face
 * shadows} setting.
 * <p>
 * The values pushed before each draw are a {@link ShadowDrawConstants}, which adds the index of
 * the shadow pass being rendered.
 */
@ShadingLangs(glsl = 460)
public class UnshadedShadows extends Unshaded {

    private final PushConstants<ShadowDrawConstants> constants = Global.pushConstants(new ShadowDrawConstants());
    private final ShadowLibrary shadows = new ShadowLibrary();

    /**
     * @param name tag of the entry points to compile
     */
    public UnshadedShadows(String name) {
        super(name);
    }

    /**
     * Transforms receivers as the default vertex stage does, so they meet the scene's depth, and
     * passes on their world position.
     */
    @EntryPoint(stage = ShaderStage.Vertex, tags = ShadowLibrary.POST_SHADOW)
    public void postShadowVertex(@Attr(loc=0, name="position") Vec3 position,
                                 @Attr(loc=1, name="texCoord") Vec2 texCoord,
                                 @Attr(loc=2, name="boneIndex") IVec4 boneIndex,
                                 @Attr(loc=3, name="boneWeight") Vec4 boneWeight,
                                 @Attr(loc=4, name="color") Vec4 color,
                                 @Out(0) Vec2 outTexCoord,
                                 @Out(1) Vec4 outColor,
                                 @Out(2) Int outMaterial,
                                 @Out(3) Vec3 outWorldPosition) {
        Int instance = instance();
        Vec4 worldPosition = transformVertex(instance, position, boneIndex, boneWeight);
        outTexCoord.set(texCoord);
        outColor.set(color);
        outMaterial.set(materialIndex(instance));
        outWorldPosition.set(worldPosition.xyz());
    }

    /**
     * Outputs how lit the fragment is, discarding the fragments the default fragment stage
     * discards.
     */
    @EntryPoint(stage = ShaderStage.Fragment, tags = ShadowLibrary.POST_SHADOW)
    public void postShadowFragment(@In(0) Vec2 texCoord,
                                   @In(1) Vec4 vertColor,
                                   @In(2) Int material,
                                   @In(3) Vec3 worldPosition,
                                   @Out(0) Vec4 fragColor) {
        If(DISCARD_ALPHA.use(), () -> {
            computeColor(texCoord, vertColor, material);
        });
        fragColor.set(shadows.getShadowColor(shadows.computeShadow(var(getPushConstants().use().shadowPass), worldPosition)));
    }

    /**
     * @return the push constants, of {@link ShadowDrawConstants}
     */
    @Override
    public PushConstants<ShadowDrawConstants> getPushConstants() {
        return constants;
    }

    /**
     * @return the shadow library the post shadow entry points compute shadows with
     */
    public ShadowLibrary getShadows() {
        return shadows;
    }

}
