package com.jme3.util.struct;

import com.jme3.math.*;
import com.jme3.vulkan.shadergen.struct.ShaderStructs;
import com.jme3.vulkan.shadergen.vars.IVec2;
import com.jme3.vulkan.shadergen.vars.IVec3;
import com.jme3.vulkan.shadergen.vars.IVec4;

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
        default com.jme3.vulkan.shadergen.vars.Bool var() {
            return ShaderStructs.var(this);
        }
    }

    /** An {@code int}. */
    public interface Int extends ValueField<Integer> {
        default com.jme3.vulkan.shadergen.vars.Int var() {
            return ShaderStructs.var(this);
        }
    }

    /** A {@code float}. */
    public interface Float extends ValueField<java.lang.Float> {
        default com.jme3.vulkan.shadergen.vars.Flt var() {
            return ShaderStructs.var(this);
        }
    }

    /** A 64-bit integer. */
    public interface Long extends ValueField<java.lang.Long> {}

    /** A {@code vec2}. */
    public interface Vec2 extends ValueField<Vector2f> {
        default com.jme3.vulkan.shadergen.vars.Vec2 var() {
            return ShaderStructs.var(this);
        }
    }

    /** A {@code vec3}. */
    public interface Vec3 extends ValueField<Vector3f> {
        default com.jme3.vulkan.shadergen.vars.Vec3 var() {
            return ShaderStructs.var(this);
        }
    }

    /** A {@code vec4}. */
    public interface Vec4 extends ValueField<Vector4f> {
        default com.jme3.vulkan.shadergen.vars.Vec4 var() {
            return ShaderStructs.var(this);
        }
    }

    /** A {@code vec4} holding a color. */
    public interface Color extends ValueField<ColorRGBA> {
        default com.jme3.vulkan.shadergen.vars.Vec4 var() {
            return ShaderStructs.var(this);
        }
    }

    /** Four unsigned bytes holding a color, red first. */
    public interface Color8 extends ValueField<ColorRGBA8> {
        default com.jme3.vulkan.shadergen.vars.UInt var() {
            return ShaderStructs.var(this);
        }
    }

    /** An {@code ivec2}. */
    public interface Vec2i extends ValueField<Vector2i> {
        default IVec2 var() {
            return ShaderStructs.var(this);
        }
    }

    /** An {@code ivec3}. */
    public interface Vec3i extends ValueField<Vector3i> {
        default IVec3 var() {
            return ShaderStructs.var(this);
        }
    }

    /** An {@code ivec4}. */
    public interface Vec4i extends ValueField<Vector4i> {
        default IVec4 var() {
            return ShaderStructs.var(this);
        }
    }

    /** A {@code mat3}. */
    public interface Mat3 extends ValueField<Matrix3f> {
        default com.jme3.vulkan.shadergen.vars.Mat3 var() {
            return ShaderStructs.var(this);
        }
    }

    /** A {@code mat4}. */
    public interface Mat4 extends ValueField<Matrix4f> {
        default com.jme3.vulkan.shadergen.vars.Mat4 var() {
            return ShaderStructs.var(this);
        }
    }

}
