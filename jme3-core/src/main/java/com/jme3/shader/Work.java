package com.jme3.shader;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declares the local workgroup size of a compute, task or mesh entry point.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface Work {

    /**
     * Workgroup size in x.
     *
     * @return size in x
     */
    int x() default 1;

    /**
     * Workgroup size in y.
     *
     * @return size in y
     */
    int y() default 1;

    /**
     * Workgroup size in z.
     *
     * @return size in z
     */
    int z() default 1;

}
