package com.jme3.shader.vars;

import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.math.Vector4f;
import com.jme3.shader.ArraySpec;
import com.jme3.shader.ShaderLogic;

import java.lang.reflect.AnnotatedElement;

/**
 * GLSL array of vars of one type. Elements are accessed with {@link #index} and written with {@link
 * #set}; the element vars name the elements directly. The length is checked against constant
 * indices if known.
 *
 * @param <T> type of the elements
 */
public class Array1D <T extends Var> implements Var {

    /** Length of arrays whose length is not known, such as the last member of a storage buffer. */
    public static final int LENGTH_UNBOUNDED = -1;

    /**
     * Creates an array literal of ints.
     *
     * @param elements elements
     * @return array var
     */
    public static Array1D<Int> ints(int... elements) {
        Array1D<Int> a = new Array1D<>(Int.class, elements.length);
        StringBuilder expression = new StringBuilder("{");
        for (int i = 0; i < elements.length; i++) {
            if (i > 0) expression.append(',');
            expression.append(elements[i]);
        }
        a.exp = expression.append('}').toString();
        return a;
    }

    /**
     * Creates an array literal of uints.
     *
     * @param elements elements, as unsigned values
     * @return array var
     */
    public static Array1D<UInt> uints(int... elements) {
        Array1D<UInt> a = new Array1D<>(UInt.class, elements.length);
        StringBuilder expression = new StringBuilder("{");
        for (int i = 0; i < elements.length; i++) {
            if (i > 0) expression.append(',');
            expression.append(elements[i]);
        }
        a.exp = expression.append('}').toString();
        return a;
    }

    /**
     * Creates an array literal of floats.
     *
     * @param elements elements
     * @return array var
     */
    public static Array1D<Flt> floats(float... elements) {
        Array1D<Flt> a = new Array1D<>(Flt.class, elements.length);
        StringBuilder expression = new StringBuilder("{");
        for (int i = 0; i < elements.length; i++) {
            if (i > 0) expression.append(',');
            expression.append(elements[i]);
        }
        a.exp = expression.append('}').toString();
        return a;
    }

    /**
     * Creates an array literal of vec2s.
     *
     * @param elements elements
     * @return array var
     */
    public static Array1D<Vec2> vec2(Vector2f... elements) {
        Array1D<Vec2> a = new Array1D<>(Vec2.class, elements.length);
        StringBuilder expression = new StringBuilder("{");
        for (int i = 0; i < elements.length; i++) {
            if (i > 0) expression.append(',');
            expression.append("vec2(")
                    .append(elements[i].x).append(',')
                    .append(elements[i].y).append(')');
        }
        a.exp = expression.append('}').toString();
        return a;
    }

    /**
     * Creates an array literal of vec2s from consecutive pairs of floats.
     *
     * @param elements x and y of each element in turn
     * @return array var
     */
    public static Array1D<Vec2> vec2(float... elements) {
        Array1D<Vec2> a = new Array1D<>(Vec2.class, elements.length);
        StringBuilder expression = new StringBuilder("{");
        for (int i = 0; i < elements.length; i += 2) {
            if (i > 0) expression.append(',');
            expression.append("vec2(")
                    .append(elements[i]).append(',')
                    .append(elements[i + 1]).append(')');
        }
        a.exp = expression.append('}').toString();
        return a;
    }

    /**
     * Creates an array literal of ivec2s from consecutive pairs of ints.
     *
     * @param elements x and y of each element in turn
     * @return array var
     */
    public static Array1D<IVec2> ivec2(int... elements) {
        Array1D<IVec2> a = new Array1D<>(IVec2.class, elements.length);
        StringBuilder expression = new StringBuilder("{");
        for (int i = 0; i < elements.length; i += 2) {
            if (i > 0) expression.append(',');
            expression.append("ivec2(")
                    .append(elements[i]).append(',')
                    .append(elements[i + 1]).append(')');
        }
        a.exp = expression.append('}').toString();
        return a;
    }

    /**
     * Creates an array literal of uvec2s from consecutive pairs of ints.
     *
     * @param elements x and y of each element in turn
     * @return array var
     */
    public static Array1D<UVec2> uvec2(int... elements) {
        Array1D<UVec2> a = new Array1D<>(UVec2.class, elements.length);
        StringBuilder expression = new StringBuilder("{");
        for (int i = 0; i < elements.length; i += 2) {
            if (i > 0) expression.append(',');
            expression.append("uvec2(")
                    .append(elements[i]).append(',')
                    .append(elements[i + 1]).append(')');
        }
        a.exp = expression.append('}').toString();
        return a;
    }

    /**
     * Creates an array literal of vec3s.
     *
     * @param elements elements
     * @return array var
     */
    public static Array1D<Vec3> vec3(Vector3f... elements) {
        Array1D<Vec3> a = new Array1D<>(Vec3.class, elements.length);
        StringBuilder expression = new StringBuilder("{");
        for (int i = 0; i < elements.length; i++) {
            if (i > 0) expression.append(',');
            expression.append("vec3(")
                    .append(elements[i].x).append(',')
                    .append(elements[i].y).append(',')
                    .append(elements[i].z).append(')');
        }
        a.exp = expression.append('}').toString();
        return a;
    }

    /**
     * Creates an array literal of vec3s from consecutive triples of floats.
     *
     * @param elements x, y and z of each element in turn
     * @return array var
     */
    public static Array1D<Vec3> vec3(float... elements) {
        Array1D<Vec3> a = new Array1D<>(Vec3.class, elements.length);
        StringBuilder expression = new StringBuilder("{");
        for (int i = 0; i < elements.length; i += 3) {
            if (i > 0) expression.append(',');
            expression.append("vec3(")
                    .append(elements[i]).append(',')
                    .append(elements[i + 1]).append(',')
                    .append(elements[i + 2]).append(')');
        }
        a.exp = expression.append('}').toString();
        return a;
    }

    /**
     * Creates an array literal of ivec3s from consecutive triples of ints.
     *
     * @param elements x, y and z of each element in turn
     * @return array var
     */
    public static Array1D<IVec3> ivec3(int... elements) {
        Array1D<IVec3> a = new Array1D<>(IVec3.class, elements.length);
        StringBuilder expression = new StringBuilder("{");
        for (int i = 0; i < elements.length; i += 3) {
            if (i > 0) expression.append(',');
            expression.append("ivec3(")
                    .append(elements[i]).append(',')
                    .append(elements[i + 1]).append(',')
                    .append(elements[i + 2]).append(')');
        }
        a.exp = expression.append('}').toString();
        return a;
    }

    /**
     * Creates an array literal of uvec3s from consecutive triples of ints.
     *
     * @param elements x, y and z of each element in turn
     * @return array var
     */
    public static Array1D<UVec3> uvec3(int... elements) {
        Array1D<UVec3> a = new Array1D<>(UVec3.class, elements.length);
        StringBuilder expression = new StringBuilder("{");
        for (int i = 0; i < elements.length; i += 3) {
            if (i > 0) expression.append(',');
            expression.append("uvec3(")
                    .append(elements[i]).append(',')
                    .append(elements[i + 1]).append(',')
                    .append(elements[i + 2]).append(')');
        }
        a.exp = expression.append('}').toString();
        return a;
    }

    /**
     * Creates an array literal of vec4s.
     *
     * @param elements elements
     * @return array var
     */
    public static Array1D<Vec4> vec4(Vector4f... elements) {
        Array1D<Vec4> a = new Array1D<>(Vec4.class, elements.length);
        StringBuilder expression = new StringBuilder("{");
        for (int i = 0; i < elements.length; i++) {
            if (i > 0) expression.append(',');
            expression.append("vec4(")
                    .append(elements[i].x).append(',')
                    .append(elements[i].y).append(',')
                    .append(elements[i].z).append(',')
                    .append(elements[i].w).append(')');
        }
        a.exp = expression.append('}').toString();
        return a;
    }

    /**
     * Creates an array literal of vec4s from consecutive groups of four floats.
     *
     * @param elements x, y, z and w of each element in turn
     * @return array var
     */
    public static Array1D<Vec4> vec4(float... elements) {
        Array1D<Vec4> a = new Array1D<>(Vec4.class, elements.length);
        StringBuilder expression = new StringBuilder("{");
        for (int i = 0; i < elements.length; i++) {
            if (i > 0) expression.append(',');
            expression.append("vec4(")
                    .append(elements[i]).append(',')
                    .append(elements[i + 1]).append(',')
                    .append(elements[i + 2]).append(',')
                    .append(elements[i + 3]).append(')');
        }
        a.exp = expression.append('}').toString();
        return a;
    }

    /**
     * Creates an array literal of ivec4s from consecutive groups of four ints.
     *
     * @param elements x, y, z and w of each element in turn
     * @return array var
     */
    public static Array1D<IVec4> ivec4(int... elements) {
        Array1D<IVec4> a = new Array1D<>(IVec4.class, elements.length);
        StringBuilder expression = new StringBuilder("{");
        for (int i = 0; i < elements.length; i++) {
            if (i > 0) expression.append(',');
            expression.append("ivec4(")
                    .append(elements[i]).append(',')
                    .append(elements[i + 1]).append(',')
                    .append(elements[i + 2]).append(',')
                    .append(elements[i + 3]).append(')');
        }
        a.exp = expression.append('}').toString();
        return a;
    }

    /**
     * Creates an array literal of uvec4s from consecutive groups of four ints.
     *
     * @param elements x, y, z and w of each element in turn
     * @return array var
     */
    public static Array1D<UVec4> uvec4(int... elements) {
        Array1D<UVec4> a = new Array1D<>(UVec4.class, elements.length);
        StringBuilder expression = new StringBuilder("{");
        for (int i = 0; i < elements.length; i++) {
            if (i > 0) expression.append(',');
            expression.append("uvec4(")
                    .append(elements[i]).append(',')
                    .append(elements[i + 1]).append(',')
                    .append(elements[i + 2]).append(',')
                    .append(elements[i + 3]).append(')');
        }
        a.exp = expression.append('}').toString();
        return a;
    }

    private final ShaderLogic logic = ShaderLogic.get();
    private final Class<T> component;
    private final String componentType;
    private final int length;
    private String exp;

    /**
     * Creates an array literal of vars, which must all have the same class.
     *
     * @param elements elements
     * @throws IllegalArgumentException if the elements' classes differ
     */
    @SuppressWarnings("unchecked")
    public Array1D(Var... elements) {
        component = (Class<T>)elements[0].getClass();
        componentType = Var.getVariableType(component);
        length = elements.length;
        StringBuilder expression = new StringBuilder("{");
        for (int i = 0; i < elements.length; i++) {
            if (elements[i].getClass() != component) {
                throw new IllegalArgumentException("Each array element must have the same type.");
            }
            if (i > 0) {
                expression.append(',');
            }
            expression.append(elements[i]);
        }
        exp = expression.append('}').toString();
    }

    /**
     * Creates an array var with an empty expression.
     *
     * @param component class of the elements
     * @param length array length, or {@link #LENGTH_UNBOUNDED}
     */
    public Array1D(Class<T> component, int length) {
        this.exp = "";
        this.component = component;
        this.componentType = Var.getVariableType(component);
        this.length = length;
    }

    /**
     * Creates a var naming an array.
     *
     * @param exp GLSL expression
     * @param component class of the elements
     * @param length array length, or {@link #LENGTH_UNBOUNDED}
     */
    public Array1D(String exp, Class<T> component, int length) {
        this.exp = exp;
        this.component = component;
        this.componentType = Var.getVariableType(component);
        this.length = length;
    }

    /**
     * Creates a var naming an array described by the {@link ArraySpec} of an element, such as a
     * struct member.
     *
     * @param el element annotated with {@link ArraySpec}
     * @param exp GLSL expression
     * @throws IllegalStateException if the element has no {@link ArraySpec}
     */
    @SuppressWarnings("unchecked")
    public Array1D(AnnotatedElement el, String exp) {
        this.exp = exp;
        ArraySpec args = Var.requireAnnotation(el, ArraySpec.class);
        component = (Class<T>)args.type();
        componentType = Var.getVariableType(component);
        length = args.sizes()[0];
    }

    @Override
    public String getType() {
        return componentType + "[]";
    }

    @Override
    public Array1D<T> declare() {
        return declare(logic.generateUniqueName());
    }

    @Override
    public Array1D<T> declare(String variableName) {
        String exp = this.exp;
        if (exp.isEmpty()) {
            logic.add("%s %s[%d];", componentType, this.exp = variableName, length);
        } else {
            logic.add("%s %s[%d]=%s;", componentType, this.exp = variableName, length, exp);
        }
        return null;
    }

    @Override
    public Array1D<T> create(String exp) {
        return new Array1D<>(exp, component, length);
    }

    /**
     * Returns {@code this[i]}, which names the element directly.
     *
     * @param i index
     * @return var naming the element
     * @throws IndexOutOfBoundsException if the length is known and {@code i} is not less than it
     */
    @SuppressWarnings("unchecked")
    public T index(int i) {
        if (length >= 0 && i >= length) {
            throw new IndexOutOfBoundsException("Index " + i + " out of bounds for length " + length);
        }
        return (T)Var.createVariable(component, String.format("%s[%d]", exp, i));
    }

    /**
     * Returns {@code this[i]}, which names the element directly.
     *
     * @param i index
     * @return var naming the element
     */
    @SuppressWarnings("unchecked")
    public T index(Int i) {
        return (T)Var.createVariable(component, String.format("%s[%s]", exp, i));
    }

    /**
     * Returns {@code this[i]}, which names the element directly.
     *
     * @param i index
     * @return var naming the element
     */
    @SuppressWarnings("unchecked")
    public T index(UInt i) {
        return (T)Var.createVariable(component, String.format("%s[%s]", exp, i));
    }

    /**
     * Returns {@code this.length()}.
     *
     * @return length of the array
     */
    public Int length() {
        return new Int(String.format("%s.length()", exp));
    }

    /*------------------------*\
    | OPERATOR OVERLOADING     |
    \*------------------------*/

    // Named for Kotlin's and Groovy's operator conventions, e.g. a + b calls plus(b) in both;
    // Groovy 6 also calls the ...Assign methods for compound assignments, which earlier Groovy
    // versions write as a = a.plus(b) instead. Results are values, as those of the named methods.

    /**
     * Kotlin and Groovy operator; same as {@link #index}.
     *
     * @param i index
     * @return result
     */
    public T get(int i) {
        return index(i);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #index}.
     *
     * @param i index
     * @return result
     */
    public T getAt(int i) {
        return index(i);
    }

    /**
     * Emits {@code this[i]=element;}.
     *
     * @param i index
     * @param element value to write
     */
    public void set(int i, T element) {
        ShaderLogic.get().add(String.format("%s[%s]=%s;", exp, i, element));
    }

    /**
     * Kotlin and Groovy operator; same as {@link #set}.
     *
     * @param i index
     * @param element operand
     */
    public void putAt(int i, T element) {
        set(i, element);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #index}.
     *
     * @param i index
     * @return result
     */
    public T get(Int i) {
        return index(i);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #index}.
     *
     * @param i index
     * @return result
     */
    public T getAt(Int i) {
        return index(i);
    }

    /**
     * Emits {@code this[i]=element;}.
     *
     * @param i index
     * @param element value to write
     */
    public void set(Int i, T element) {
        ShaderLogic.get().add(String.format("%s[%s]=%s;", exp, i, element));
    }

    /**
     * Kotlin and Groovy operator; same as {@link #set}.
     *
     * @param i index
     * @param element operand
     */
    public void putAt(Int i, T element) {
        set(i, element);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #index}.
     *
     * @param i index
     * @return result
     */
    public T get(UInt i) {
        return index(i);
    }

    /**
     * Kotlin and Groovy operator; same as {@link #index}.
     *
     * @param i index
     * @return result
     */
    public T getAt(UInt i) {
        return index(i);
    }

    /**
     * Emits {@code this[i]=element;}.
     *
     * @param i index
     * @param element value to write
     */
    public void set(UInt i, T element) {
        ShaderLogic.get().add(String.format("%s[%s]=%s;", exp, i, element));
    }

    /**
     * Kotlin and Groovy operator; same as {@link #set}.
     *
     * @param i index
     * @param element operand
     */
    public void putAt(UInt i, T element) {
        set(i, element);
    }

}
