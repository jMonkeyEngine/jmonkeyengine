package com.jme3.shader;

import com.jme3.shader.vars.Var;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Sets the GLSL return type of a shader function, overriding the {@link com.jme3.shader.vars.Var
 * var} type the method returns.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface Return {

    /**
     * GLSL return type.
     *
     * @return return type
     */
    Class<? extends Var> value();

}
