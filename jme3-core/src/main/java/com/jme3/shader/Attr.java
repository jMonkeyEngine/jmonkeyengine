package com.jme3.shader;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a vertex entry point parameter as a vertex attribute input.
 *
 * <p>The attribute's location and name are recorded by the shader, so meshes can be bound to it
 * with {@link Shader#bindVertices}. Only allowed on vertex stages, and not together with {@link
 * Out}.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.PARAMETER)
public @interface Attr {

    /**
     * Location of the attribute.
     *
     * @return attribute location
     */
    int loc();

    /**
     * Name of the attribute; defaults to the parameter name.
     *
     * @return attribute name, or empty for the parameter name
     */
    String name() default "";

}
