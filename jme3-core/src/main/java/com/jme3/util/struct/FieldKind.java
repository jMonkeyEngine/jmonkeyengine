package com.jme3.util.struct;

import com.jme3.math.*;
import com.jme3.shader.struct.ShaderStructs;
import com.jme3.shader.vars.*;

/**
 * Names the kind of value a field holds independently of its layout, so code that cares about
 * the kind but not the layout, such as shader generation, can tell, for example, a
 * {@link Std140Struct.Vec3Field} and a {@link Std430Struct.Vec3Field} apart from a float field
 * with ordinary overloads.
 *
 * <p>The kinds are nested in this class rather than in {@link ValueField}, since member types
 * are inherited through interfaces: nested in {@code ValueField}, {@code Float} and {@code Long}
 * would hide {@code java.lang.Float} and {@code java.lang.Long} in every field class.</p>
 */
public final class FieldKind {

    private FieldKind() {}

    /** A {@code bool}. */
    public interface Bool extends ValueField<Boolean> {
        /**
         * Creates a shader var reading this field.
         *
         * @return shader var
         */
        default com.jme3.shader.vars.Bool var() {
            return ShaderStructs.var(this);
        }
    }

    /** An {@code int}. */
    public interface Int extends ValueField<Integer> {
        /**
         * Creates a shader var reading this field.
         *
         * @return shader var
         */
        default com.jme3.shader.vars.Int var() {
            return ShaderStructs.var(this);
        }
    }

    /** A {@code float}. */
    public interface Float extends ValueField<java.lang.Float> {
        /**
         * Creates a shader var reading this field.
         *
         * @return shader var
         */
        default Flt var() {
            return ShaderStructs.var(this);
        }
    }

    /** A 64-bit integer. */
    public interface Long extends ValueField<java.lang.Long> {}

    /** A {@code vec2}. */
    public interface Vec2 extends ValueField<Vector2f> {
        /**
         * Creates a shader var reading this field.
         *
         * @return shader var
         */
        default com.jme3.shader.vars.Vec2 var() {
            return ShaderStructs.var(this);
        }
    }

    /** A {@code vec3}. */
    public interface Vec3 extends ValueField<Vector3f> {
        /**
         * Creates a shader var reading this field.
         *
         * @return shader var
         */
        default com.jme3.shader.vars.Vec3 var() {
            return ShaderStructs.var(this);
        }
    }

    /** A {@code vec4}. */
    public interface Vec4 extends ValueField<Vector4f> {
        /**
         * Creates a shader var reading this field.
         *
         * @return shader var
         */
        default com.jme3.shader.vars.Vec4 var() {
            return ShaderStructs.var(this);
        }
    }

    /** A {@code vec4} holding a color. */
    public interface Color extends ValueField<ColorRGBA> {
        /**
         * Creates a shader var reading this field.
         *
         * @return shader var
         */
        default com.jme3.shader.vars.Vec4 var() {
            return ShaderStructs.var(this);
        }
    }

    /** Four unsigned bytes holding a color, red first. */
    public interface Color8 extends ValueField<ColorRGBA8> {
        /**
         * Creates a shader var reading this field.
         *
         * @return shader var
         */
        default UInt var() {
            return ShaderStructs.var(this);
        }
    }

    /** An {@code ivec2}. */
    public interface Vec2i extends ValueField<Vector2i> {
        /**
         * Creates a shader var reading this field.
         *
         * @return shader var
         */
        default IVec2 var() {
            return ShaderStructs.var(this);
        }
    }

    /** An {@code ivec3}. */
    public interface Vec3i extends ValueField<Vector3i> {
        /**
         * Creates a shader var reading this field.
         *
         * @return shader var
         */
        default IVec3 var() {
            return ShaderStructs.var(this);
        }
    }

    /** An {@code ivec4}. */
    public interface Vec4i extends ValueField<Vector4i> {
        /**
         * Creates a shader var reading this field.
         *
         * @return shader var
         */
        default IVec4 var() {
            return ShaderStructs.var(this);
        }
    }

    /** A {@code mat3}. */
    public interface Mat3 extends ValueField<Matrix3f> {
        /**
         * Creates a shader var reading this field.
         *
         * @return shader var
         */
        default com.jme3.shader.vars.Mat3 var() {
            return ShaderStructs.var(this);
        }
    }

    /** A {@code mat4}. */
    public interface Mat4 extends ValueField<Matrix4f> {
        /**
         * Creates a shader var reading this field.
         *
         * @return shader var
         */
        default com.jme3.shader.vars.Mat4 var() {
            return ShaderStructs.var(this);
        }
    }

}
