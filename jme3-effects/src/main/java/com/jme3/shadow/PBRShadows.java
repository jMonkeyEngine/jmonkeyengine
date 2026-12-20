package com.jme3.shadow;

import com.jme3.vulkan.material.shader.ShaderStage;
import com.jme3.vulkan.shadergen.*;
import com.jme3.vulkan.shadergen.impl.PBR;
import com.jme3.vulkan.shadergen.vars.*;

import static com.jme3.vulkan.shadergen.struct.ShaderStructs.var;

/**
 * The {@link PBR} shader, with entry points rendering shadows. Nodes cast shadows with the
 * {@value ShadowLibrary#PRE_SHADOW} entry points, which are PBR's own
 * {@link com.jme3.vulkan.shadergen.impl.InstancedShader#DEPTH depth} entry points, and receive them
 * with the {@value ShadowLibrary#POST_SHADOW} entry points, which read instances as the default
 * ones do and compute shadows with the {@link #getShadows() shadow library}.
 * <p>
 * The values pushed before each draw are a {@link ShadowDrawConstants}, which adds the index of
 * the shadow pass being rendered.
 */
@ShadingLangs(glsl = 460)
public class PBRShadows extends PBR {

    private final PushConstants<ShadowDrawConstants> constants = Global.pushConstants(new ShadowDrawConstants());
    private final ShadowLibrary shadows = new ShadowLibrary();

    /**
     * @param name tag of the entry points to compile
     */
    public PBRShadows(String name) {
        super(name);
    }

    /**
     * Transforms receivers with the same expression as the default vertex stage, so they meet the
     * scene's depth, and passes on their world position and normal.
     */
    @EntryPoint(stage = ShaderStage.Vertex, tags = ShadowLibrary.POST_SHADOW)
    public void postShadowVertex(@Attr(loc=0, name="position") Vec3 position,
                                 @Attr(loc=2, name="normal") Vec3 normal,
                                 @Attr(loc=4, name="boneIndex") IVec4 boneIndex,
                                 @Attr(loc=5, name="boneWeight") Vec4 boneWeight,
                                 @Out(0) Vec3 outWorldPosition,
                                 @Out(1) Vec3 outWorldNormal) {
        Mat4 model = modelMatrix(instance(), boneIndex, boneWeight);
        Vec4 worldPosition = model.mult(new Vec4(position, 1f)).declare();
        gl.clipPosition.set(viewProjection().mult(worldPosition));
        outWorldPosition.set(worldPosition.xyz());
        // only the side of the light the normal faces matters, so it need not be normalized
        outWorldNormal.set(model.mult(new Vec4(normal, 0f)).xyz());
    }

    /**
     * Outputs how lit the fragment is, discarding it if it may face away from the light.
     */
    @EntryPoint(stage = ShaderStage.Fragment, tags = ShadowLibrary.POST_SHADOW)
    public void postShadowFragment(@In(0) Vec3 worldPosition,
                                   @In(1) Vec3 worldNormal,
                                   @Out(0) Vec4 fragColor) {
        Int pass = var(getPushConstants().use().shadowPass).declare();
        shadows.discardBackFace(pass, worldNormal, worldPosition);
        fragColor.set(shadows.getShadowColor(shadows.computeShadow(pass, worldPosition)));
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
