package com.jme3.shader;

import com.jme3.shader.vars.Var;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Describes the GLSL array a {@link com.jme3.shader.vars.Var var} element stands for, such as a
 * shader function parameter declared as an {@link com.jme3.shader.vars.Array1D}.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.PARAMETER)
public @interface ArraySpec {

    /**
     * Type of the array's elements.
     *
     * @return element type
     */
    Class<? extends Var> type();

    /**
     * Size of each dimension of the array.
     *
     * @return dimension sizes
     */
    int[] sizes();

}
