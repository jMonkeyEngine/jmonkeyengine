package com.jme3.shader;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declares the output of a mesh shader entry point: the kind of primitive it emits and the most
 * vertices and primitives one workgroup can emit. Required on every mesh shader entry point.
 * The counts must not exceed the device's {@code maxMeshOutputVertices} and
 * {@code maxMeshOutputPrimitives}.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface MeshOutput {

    /**
     * Kind of primitive a mesh shader emits.
     */
    enum Primitive {

        /**
         * Points.
         */
        Points("points"),
        /**
         * Lines.
         */
        Lines("lines"),
        /**
         * Triangles.
         */
        Triangles("triangles");

        private final String glsl;

        Primitive(String glsl) {
            this.glsl = glsl;
        }

        /**
         * Returns the glsl.
         *
         * @return glsl
         */
        public String getGlsl() {
            return glsl;
        }

    }

    /**
     * Most vertices one workgroup can emit.
     *
     * @return most vertices a workgroup emits
     */
    int maxVertices();

    /**
     * Most primitives one workgroup can emit.
     *
     * @return most primitives a workgroup emits
     */
    int maxPrimitives();

    /**
     * Kind of primitive emitted.
     *
     * @return kind of primitive emitted, which selects the index array written
     */
    Primitive primitive() default Primitive.Triangles;

}
