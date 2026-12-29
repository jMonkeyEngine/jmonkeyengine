package com.jme3.shader;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declares the shading language versions a {@link Shader} is written for. The generator uses {@link
 * #glsl()}, defaulting to GLSL 460.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface ShadingLangs {

    /**
     * GLSL version.
     *
     * @return version, or -1 if unspecified
     */
    int glsl() default -1;

    /**
     * HLSL version.
     *
     * @return version, or -1 if unspecified
     */
    int hlsl() default -1;

    /**
     * Slang version.
     *
     * @return version, or -1 if unspecified
     */
    int slang() default -1;

    /**
     * SPIR-V version.
     *
     * @return version, or -1 if unspecified
     */
    int spirv() default -1;

}
