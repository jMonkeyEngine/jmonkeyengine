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

}
