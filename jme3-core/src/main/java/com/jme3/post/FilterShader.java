package com.jme3.post;

import com.jme3.shader.ShaderStage;
import com.jme3.shader.*;
import com.jme3.shader.vars.Int;
import com.jme3.shader.vars.Sampler2D;
import com.jme3.shader.vars.Vec2;

/**
 * Base shader of a {@link Filter.Pass}, which draws a single triangle covering the whole target.
 * <p>
 * The vertex stage is provided: it needs no vertex buffers and outputs the texture coordinate of
 * the fragment within the target at location 0, (0, 0) at the top left and (1, 1) at the bottom
 * right. Subclasses declare the fragment stage, taking that coordinate as {@code @In(0) Vec2},
 * and may sample the {@link #getSceneTexture() scene} and {@link #getDepthTexture() depth}
 * textures, which the {@link FilterPostProcessor} fills in. A pass only receives the textures its
 * shader uses.
 * <p>
 * Set 0 is reserved for the scene and depth textures; subclasses put their own descriptors in
 * set 1 or above, and may use push constants.
 */
public abstract class FilterShader extends Shader {

    /**
     * Descriptor set holding the scene and depth textures.
     */
    public static final int INPUT_SET = 0;

    private final Sampler<Sampler2D> sceneTexture = Global.sampler(INPUT_SET, new Sampler2D());
    private final Sampler<Sampler2D> depthTexture = Global.sampler(INPUT_SET, new Sampler2D());

    /**
     * Creates a filter shader.
     */
    public FilterShader() {}

    /**
     * Creates a filter shader.
     *
     * @param name name of the shader
     */
    public FilterShader(String name) {
        super(name);
    }

    /**
     * Generates a triangle that covers clip space from the vertex index, so it is drawn with
     * three vertices and no vertex buffers.
     *
     * @param outTexCoord texture coordinate passed on, from (0, 0) to (1, 1) across the target
     */
    @EntryPoint(stage = ShaderStage.Vertex)
    public void vertex(@Out(0) Vec2 outTexCoord) {
        Int i = gl.vertexIndex;
        // (0, 0), (2, 0), (0, 2): the half of the triangle past 1 is clipped away
        Vec2 texCoord = new Vec2(i.shiftLeft(1).mod(4).flt(), i.shiftRight(1).shiftLeft(1).flt());
        outTexCoord.set(texCoord);
        gl.clipPosition.set(texCoord.mult(new Vec2(2f, 2f)).sub(new Vec2(1f, 1f)).zw(0f, 1f));
    }

    /**
     * Gets the color texture of the scene, or of the previous filter if one was rendered before.
     *
     * @return scene texture sampler
     */
    public Sampler<Sampler2D> getSceneTexture() {
        return sceneTexture;
    }

    /**
     * Gets the depth texture of the scene. Reading depth requires a single-sampled scene.
     *
     * @return depth texture sampler
     */
    public Sampler<Sampler2D> getDepthTexture() {
        return depthTexture;
    }

}
