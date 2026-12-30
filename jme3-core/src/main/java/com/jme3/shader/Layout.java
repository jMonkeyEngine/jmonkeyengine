package com.jme3.shader;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Names the memory layout of a field's block. Not currently read by the shader generator.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface Layout {

    /**
     * Name of the layout.
     *
     * @return layout name
     */
    String value() default "std140";

}
