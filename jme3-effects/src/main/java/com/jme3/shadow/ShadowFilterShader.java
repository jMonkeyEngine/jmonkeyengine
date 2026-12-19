package com.jme3.shadow;

import com.jme3.post.FilterShader;
import com.jme3.util.struct.StructLayout;
import com.jme3.vulkan.material.shader.ShaderStage;
import com.jme3.vulkan.shadergen.*;
import com.jme3.vulkan.shadergen.struct.StructVar;
import com.jme3.vulkan.shadergen.vars.*;

/**
 * Shader of an {@link AbstractShadowFilter}: computes the shadows over the whole scene from its
 * depth, and multiplies how lit each pixel is into the scene's color. Pixels at the far plane,
 * where nothing was rendered, are left as they are.
 * <p>
 * Without normals, the face a pixel belongs to is told from how its world position changes
 * across the screen, to keep shadows off faces turned away from the light when back face shadows
 * are off.
 */
@ShadingLangs(glsl = 460)
public class ShadowFilterShader extends FilterShader {

    public static class Constants extends StructVar {
        /**
         * Index of the {@link ShadowPass shadow pass} being rendered.
         */
        public final Field<Integer, Int> shadowPass = add(new Field<>(0, Int::new));
        /**
         * 1 to render shadows, 0 to leave the scene as it is, e.g. if the light cannot be seen.
         */
        public final Field<Integer, Int> enabled = add(new Field<>(0, Int::new));
        { setupLayout(StructLayout.std140); }
    }

    private final PushConstants<Constants> constants = Global.pushConstants(new Constants());
    private final ShadowLibrary shadows = new ShadowLibrary();

    @EntryPoint(stage = ShaderStage.Fragment)
    public void fragment(@In(0) Vec2 texCoord, @Out(0) Vec4 fragColor) {
        Vec4 color = getSceneTexture().use().sample(texCoord).declare();
        If(getPushConstants().use().enabled.use().eq(1), () -> {
            Flt depth = getDepthTexture().use().sample(texCoord).r().declare();
            Int pass = getPushConstants().use().shadowPass.use().declare();
            // texture coordinates start at the top left, where the scene's y is up
            Vec4 clip = new Vec4(String.format("vec4(%1$s.x*2.0-1.0,1.0-%1$s.y*2.0,%2$s,1.0)", texCoord, depth));
            Vec3 world = shadows.getWorldPosition(pass, clip).declare();
            // derivatives are taken before branching on depth, which differs between pixels
            Vec3 normal = new Vec3(String.format("cross(dFdx(%1$s),dFdy(%1$s))", world)).declare();
            If(normal.dot(shadows.getCameraLocation(pass).sub(world)).lt(0f), () -> {
                normal.set(normal.mult(new Vec3(-1f, -1f, -1f)));
            });
            If(depth.lt(1f).and(shadows.isBackFace(pass, normal, world).eq(False())), () -> {
                color.rgb().set(color.rgb().mult(new Vec3(shadows.computeShadow(pass, world))));
            });
        });
        fragColor.set(color);
    }

    /**
     * @return the push constants telling which shadow pass is rendered, which subclasses pushing
     *         more values may replace with push constants of their own subclass of {@link Constants}
     */
    @Override
    public PushConstants<? extends Constants> getPushConstants() {
        return constants;
    }

    /**
     * @return the shadow library computing the shadows
     */
    public ShadowLibrary getShadows() {
        return shadows;
    }

}
