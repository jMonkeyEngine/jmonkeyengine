package com.jme3.shader;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks an entry point parameter as an output varying, or a shader function parameter as an {@code
 * out} parameter ({@code inout} together with {@link In}).
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.PARAMETER)
public @interface Out {

    /**
     * Location of the varying.
     *
     * @return varying location
     */
    int value() default -1;

}
