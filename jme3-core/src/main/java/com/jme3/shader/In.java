package com.jme3.shader;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks an entry point parameter as an input varying of a non-vertex stage, or, on a shader
 * function parameter together with {@link Out}, as an {@code inout} parameter.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.PARAMETER)
public @interface In {

    /**
     * Location of the varying.
     *
     * @return varying location
     */
    int value() default -1;

}
