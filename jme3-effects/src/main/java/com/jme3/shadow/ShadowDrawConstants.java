package com.jme3.shadow;

import com.jme3.util.struct.StructLayout;
import com.jme3.vulkan.shadergen.impl.InstancedShader;
import com.jme3.vulkan.shadergen.vars.Int;

/**
 * The values pushed before each draw of an instanced shader rendering shadows: those of every
 * {@link InstancedShader}, and the index of the {@link ShadowPass shadow pass} being rendered,
 * which the {@link ShadowLibrary} methods take.
 *
 * @see PBRShadows
 * @see UnshadedShadows
 */
public class ShadowDrawConstants extends InstancedShader.DrawConstants {

    /**
     * Index of the {@link ShadowPass shadow pass} being rendered.
     */
    public final Field<Integer, Int> shadowPass = add(new Field<>(0, Int::new));
    { setupLayout(StructLayout.std140); }

    /**
     * Reads the index of the shadow pass being rendered, in the shader stage being generated.
     *
     * @param shader shader created with {@code ShadowDrawConstants::new} as its push constants
     * @return index of the shadow pass being rendered
     */
    public static Int shadowPass(InstancedShader shader) {
        return ((ShadowDrawConstants) shader.getConstants().use()).shadowPass.use();
    }

}
