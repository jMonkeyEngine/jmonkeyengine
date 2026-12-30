package com.jme3.shader;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a {@link Shader} method as the entry point of a stage.
 *
 * <p>A shader compiled under a name uses the entry points whose {@link #tags()} contain that name,
 * at most one per stage. An entry point declared in a subclass replaces an inherited one for the
 * same stage. Parameters annotated with {@link Attr}, {@link In} or {@link Out} become the stage's
 * inputs and outputs.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface EntryPoint {

    /**
     * Stage this method is the entry point of.
     *
     * @return stage
     */
    ShaderStage stage();

    /**
     * Names of the shaders this entry point belongs to.
     *
     * @return tags
     */
    String[] tags() default {"default"};

}
