package com.jme3.shader.struct;

import com.jme3.shader.Storage;
import com.jme3.shader.vars.*;
import com.jme3.util.struct.*;
import com.jme3.shader.ShaderLogic;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Modifier;
import java.util.*;

/**
 * Lets ordinary host-side structs, such as subclasses of {@link Std140Struct} and
 * {@link Std430Struct}, be used in generated shaders, so the same struct class both writes a
 * buffer on the host and declares and reads it in shaders.
 *
 * <p>A struct is declared in GLSL from its {@link Struct#getFields() fields}, in order, each named
 * after the Java field holding it, found by reflection. A field not held by any Java field of its
 * struct, e.g. one kept in a list, is named {@code m} followed by its index. The GLSL type of a
 * field comes from its {@link FieldKind kind}; nested structs, fixed-length {@link StructArray}s
 * and {@link RuntimeArrayField runtime-sized arrays} are supported too. A nested struct's type is
 * declared once per stage, named after its class.</p>
 *
 * <p>In shader code, a struct is reached through the global declaring it, e.g. a
 * {@link Storage}, whose {@code use()} returns a new instance of the
 * struct's class that stands for the block in the stage being generated. Its fields then give
 * shader expressions through the {@code var} overloads, and runtime-sized arrays give elements
 * through the {@code index} overloads:</p>
 * <pre>{@code
 * DrawConstants c = getPushConstants().use();
 * Int first = var(c.firstInstance);
 * Mat4 model = var(index(worldMatrices.use().matrices, instance));
 * }</pre>
 *
 * <p>Struct classes used this way, and the elements of their runtime-sized arrays, need a no-arg
 * constructor, which may be private.</p>
 */
public final class ShaderStructs {

    /**
     * Words GLSL reserves, which a Java field name might be; members named one get an underscore
     * appended.
     */
    private static final Set<String> RESERVED = new HashSet<>(Arrays.asList(
            "active", "asm", "attribute", "buffer", "cast", "centroid", "class", "coherent", "common",
            "const", "external", "extern", "filter", "fixed", "flat", "goto", "half", "highp", "in",
            "inline", "inout", "input", "interface", "invariant", "layout", "lowp", "mediump",
            "namespace", "noinline", "noperspective", "out", "output", "partition", "patch", "precise",
            "precision", "readonly", "resource", "restrict", "sample", "shared", "sizeof", "smooth",
            "struct", "subroutine", "superp", "template", "texture", "this", "typedef", "uniform",
            "union", "unsigned", "using", "varying", "volatile", "writeonly"));

    // the non-static fields of a class and its superclasses up to Struct, which may hold members
    private static final ClassValue<List<Field>> MEMBER_FIELDS = new ClassValue<List<Field>>() {
        @Override
        protected List<Field> computeValue(Class<?> type) {
            List<Field> fields = new ArrayList<>();
            for (Class<?> c = type; c != null && c != Struct.class && c != Object.class; c = c.getSuperclass()) {
                for (Field f : c.getDeclaredFields()) {
                    if (!Modifier.isStatic(f.getModifiers()) && StructField.class.isAssignableFrom(f.getType())) {
                        f.setAccessible(true);
                        fields.add(f);
                    }
                }
            }
            return fields;
        }
    };

    private ShaderStructs() {}

    /**
     * Gets the GLSL layout qualifier of {@code struct} as a uniform, storage or push constant block.
     *
     * @param struct block struct
     * @return {@code "std140"} or {@code "std430"}
     * @throws IllegalArgumentException if the struct's layout is not a GLSL block layout
     */
    public static String getBlockLayout(ShadeableStruct struct) {
        String layout = struct.getLayout();
        if (!"std140".equals(layout) && !"std430".equals(layout)) {
            throw new IllegalArgumentException(struct.getClass().getName() + " is laid out as "
                    + layout + ", which is not a GLSL block layout.");
        }
        return layout;
    }

    /**
     * Writes the member declarations of {@code struct}, {@code type name;} each, as the body of a
     * block or struct, declaring the types of nested structs first as needed.
     *
     * @param logic generator of the stage being generated
     * @param struct struct whose members are declared
     */
    public static void declareMembers(ShaderLogic logic, Struct struct) {
        for (String m : memberDeclarations(logic, struct)) {
            logic.add(m);
        }
    }

    private static List<String> memberDeclarations(ShaderLogic logic, Struct struct) {
        Map<StructField, String> names = getMemberNames(struct);
        List<String> declarations = new ArrayList<>(names.size());
        for (Map.Entry<StructField, String> e : names.entrySet()) {
            StructField f = e.getKey();
            String name = e.getValue();
            if (f instanceof RuntimeArrayField) {
                declarations.add(getType(logic, ((RuntimeArrayField<?>)f).getElement()) + ' ' + name + "[];");
            } else if (f instanceof StructArray) {
                StructArray<?> a = (StructArray<?>)f;
                declarations.add(getType(logic, a.getStruct()) + ' ' + name + '[' + a.length() + "];");
            } else {
                declarations.add(getType(logic, f) + ' ' + name + ';');
            }
        }
        return declarations;
    }

    /**
     * Gets the GLSL type of a plain field or struct. A struct's type is declared in the stage the
     * first time it is asked for.
     *
     * @param logic generator of the stage being generated
     * @param field field or struct
     * @return GLSL type name
     * @throws IllegalArgumentException if the field has no GLSL type
     */
    public static String getType(ShaderLogic logic, StructField field) {
        if (field instanceof Struct) {
            return declareStructType(logic, (Struct)field);
        }
        if (field instanceof FieldKind.Bool) return Bool.TYPE;
        if (field instanceof FieldKind.Int) return Int.TYPE;
        if (field instanceof FieldKind.Float) return Flt.TYPE;
        if (field instanceof FieldKind.Vec2) return Vec2.TYPE;
        if (field instanceof FieldKind.Vec3) return Vec3.TYPE;
        if (field instanceof FieldKind.Vec4 || field instanceof FieldKind.Color) return Vec4.TYPE;
        if (field instanceof FieldKind.Color8) return UInt.TYPE;
        if (field instanceof FieldKind.Vec2i) return IVec2.TYPE;
        if (field instanceof FieldKind.Vec3i) return IVec3.TYPE;
        if (field instanceof FieldKind.Vec4i) return IVec4.TYPE;
        if (field instanceof FieldKind.Mat3) return Mat3.TYPE;
        if (field instanceof FieldKind.Mat4) return Mat4.TYPE;
        throw new IllegalArgumentException(field.getClass().getName() + " has no GLSL type.");
    }

    /**
     * Gets the GLSL name of the struct type of {@code struct}'s class, declaring it in the stage
     * the first time it is asked for.
     */
    private static String declareStructType(ShaderLogic logic, Struct struct) {
        // nested classes' binary names contain '$', which GLSL identifiers cannot
        String type = struct.getClass().getName().replace('.', '_').replace('$', '_');
        if (logic.startBlock(struct.getClass())) {
            StringBuilder decl = new StringBuilder("struct ").append(type).append('{');
            for (String m : memberDeclarations(logic, struct)) {
                decl.append(m);
            }
            logic.add(decl.append("};").toString());
            logic.endBlock();
        }
        return type;
    }

    /**
     * Gets the GLSL names of the members of {@code struct}, in the order of its fields.
     *
     * @param struct struct
     * @return names by member, in order, compared by identity
     */
    public static Map<StructField, String> getMemberNames(Struct struct) {
        Map<StructField, String> byField = new IdentityHashMap<>();
        for (Field f : MEMBER_FIELDS.get(struct.getClass())) {
            try {
                Object value = f.get(struct);
                if (value != null) {
                    byField.putIfAbsent((StructField)value, f.getName());
                }
            } catch (IllegalAccessException e) {
                throw new IllegalStateException("Cannot read field " + f, e);
            }
        }
        Map<StructField, String> names = new LinkedHashMap<>();
        Set<String> used = new HashSet<>();
        List<StructField> members = struct.getFields();
        for (int i = 0; i < members.size(); i++) {
            StructField m = members.get(i);
            String name = byField.get(m);
            name = name == null ? "m" + i : RESERVED.contains(name) ? name + '_' : name;
            if (!used.add(name) || names.containsKey(m)) {
                throw new IllegalStateException("Member " + name + " of " + struct.getClass().getName()
                        + " is declared twice.");
            }
            names.put(m, name);
        }
        return names;
    }

    /**
     * Creates a new instance of {@code prototype}'s class, standing for {@code expression} in the
     * stage being generated: the expression of each of its members, recursively, is the
     * expression of the struct followed by the member's name.
     *
     * @param prototype struct of the class to create
     * @param expression GLSL expression naming the struct, e.g. a block instance
     * @param <T> struct type
     * @return new struct standing for {@code expression}
     */
    public static <T extends StructField> T reference(T prototype, String expression) {
        T ref = newInstance(prototype);
        name(logic(), ref, expression);
        return ref;
    }

    private static void name(ShaderLogic logic, StructField field, String expression) {
        logic.setExpression(field, expression);
        if (field instanceof Struct) {
            for (Map.Entry<StructField, String> e : getMemberNames((Struct)field).entrySet()) {
                name(logic, e.getKey(), expression + '.' + e.getValue());
            }
        }
    }

    /**
     * Creates a new instance of the class of {@code prototype} with its no-arg constructor.
     *
     * @param prototype instance of the class to create
     * @param <T> type
     * @return new instance
     * @throws IllegalStateException if the class has no no-arg constructor
     */
    @SuppressWarnings("unchecked")
    public static <T> T newInstance(T prototype) {
        Class<?> type = prototype.getClass();
        try {
            Constructor<?> c = type.getDeclaredConstructor();
            c.setAccessible(true);
            return (T)c.newInstance();
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException(type.getName() + " needs a no-arg constructor to be used in shaders"
                    + (type.isMemberClass() && !Modifier.isStatic(type.getModifiers()) ? ", so it must be a static class." : "."), e);
        } catch (InvocationTargetException | InstantiationException | IllegalAccessException e) {
            throw new IllegalStateException("Failed to create " + type.getName() + ".", e);
        }
    }

    /**
     * Gets the GLSL expression naming {@code member} in the stage being generated.
     *
     * @param member struct, field or array
     * @return GLSL expression
     * @throws IllegalStateException if {@code member} is not part of a struct used in the stage
     */
    public static String expression(StructField member) {
        String exp = logic().getExpression(member);
        if (exp == null) {
            throw new IllegalStateException(member.getClass().getName() + " is not part of a struct used in this stage."
                    + " Shader code must use the struct returned by its global's use(), or by index().");
        }
        return exp;
    }

    private static ShaderLogic logic() {
        ShaderLogic logic = ShaderLogic.get();
        if (logic == null) {
            throw new IllegalStateException("No shader stage is being generated.");
        }
        return logic;
    }

    /**
     * Reads a field in shader code.
     *
     * @param field field of a struct used in the stage
     * @return expression of the field
     */
    public static Bool var(FieldKind.Bool field) {
        return new Bool(expression(field));
    }

    /**
     * Reads a field in shader code.
     *
     * @param field field of a struct used in the stage
     * @return expression of the field
     */
    public static Int var(FieldKind.Int field) {
        return new Int(expression(field));
    }

    /**
     * Reads a field in shader code.
     *
     * @param field field of a struct used in the stage
     * @return expression of the field
     */
    public static Flt var(FieldKind.Float field) {
        return new Flt(expression(field));
    }

    /**
     * Reads a field in shader code.
     *
     * @param field field of a struct used in the stage
     * @return expression of the field
     */
    public static Vec2 var(FieldKind.Vec2 field) {
        return new Vec2(expression(field));
    }

    /**
     * Reads a field in shader code.
     *
     * @param field field of a struct used in the stage
     * @return expression of the field
     */
    public static Vec3 var(FieldKind.Vec3 field) {
        return new Vec3(expression(field));
    }

    /**
     * Reads a field in shader code.
     *
     * @param field field of a struct used in the stage
     * @return expression of the field
     */
    public static Vec4 var(FieldKind.Vec4 field) {
        return new Vec4(expression(field));
    }

    /**
     * Reads a field in shader code.
     *
     * @param field field of a struct used in the stage
     * @return expression of the field
     */
    public static Vec4 var(FieldKind.Color field) {
        return new Vec4(expression(field));
    }

    /**
     * Reads a packed color field in shader code.
     *
     * @param field field of a struct used in the stage
     * @return the color's four bytes as a {@code uint}, red in the lowest byte, e.g. for
     *         {@code unpackUnorm4x8}
     */
    public static UInt var(FieldKind.Color8 field) {
        return new UInt(expression(field));
    }

    /**
     * Reads a field in shader code.
     *
     * @param field field of a struct used in the stage
     * @return expression of the field
     */
    public static IVec2 var(FieldKind.Vec2i field) {
        return new IVec2(expression(field));
    }

    /**
     * Reads a field in shader code.
     *
     * @param field field of a struct used in the stage
     * @return expression of the field
     */
    public static IVec3 var(FieldKind.Vec3i field) {
        return new IVec3(expression(field));
    }

    /**
     * Reads a field in shader code.
     *
     * @param field field of a struct used in the stage
     * @return expression of the field
     */
    public static IVec4 var(FieldKind.Vec4i field) {
        return new IVec4(expression(field));
    }

    /**
     * Reads a field in shader code.
     *
     * @param field field of a struct used in the stage
     * @return expression of the field
     */
    public static Mat3 var(FieldKind.Mat3 field) {
        return new Mat3(expression(field));
    }

    /**
     * Reads a field in shader code.
     *
     * @param field field of a struct used in the stage
     * @return expression of the field
     */
    public static Mat4 var(FieldKind.Mat4 field) {
        return new Mat4(expression(field));
    }

    /**
     * Gets the element of a runtime-sized array at shader index {@code i}: a new instance of the
     * element's class standing for {@code array[i]}, to pass to {@code var} or, for a struct, to
     * read the fields of.
     *
     * @param array runtime-sized array field
     * @param i index
     * @param <E> element type
     * @return the element
     */
    public static <E extends StructField> E index(RuntimeArrayField<E> array, Int i) {
        return reference(array.getElement(), expression(array) + '[' + i + ']');
    }

    /**
     * Gets the element of a runtime-sized array at a shader index.
     *
     * @param array runtime-sized array field
     * @param i index
     * @param <E> element type
     * @return the element
     */
    public static <E extends StructField> E index(RuntimeArrayField<E> array, UInt i) {
        return reference(array.getElement(), expression(array) + '[' + i + ']');
    }

    /**
     * Gets the element of a runtime-sized array at a constant index.
     *
     * @param array runtime-sized array field
     * @param i index
     * @param <E> element type
     * @return the element
     */
    public static <E extends StructField> E index(RuntimeArrayField<E> array, int i) {
        return reference(array.getElement(), expression(array) + '[' + i + ']');
    }

    /**
     * Returns the length of a runtime-sized array.
     *
     * @param array runtime-sized array field
     * @return number of elements of the runtime-sized array in the bound buffer
     */
    public static Int length(RuntimeArrayField<?> array) {
        return new Int(expression(array) + ".length()");
    }

    /**
     * Gets the element of a fixed-length array member at shader index {@code i}.
     *
     * @param array array member
     * @param i index
     * @param <E> element type
     * @return the element
     */
    public static <E extends Struct> E index(StructArray<E> array, Int i) {
        return reference(array.getStruct(), expression(array) + '[' + i + ']');
    }

    /**
     * Gets the element of a fixed-length array member at a shader index.
     *
     * @param array array member
     * @param i index
     * @param <E> element type
     * @return the element
     */
    public static <E extends Struct> E index(StructArray<E> array, UInt i) {
        return reference(array.getStruct(), expression(array) + '[' + i + ']');
    }

    /**
     * Gets the element of a fixed-length array member at a constant index.
     *
     * @param array array member
     * @param i index
     * @param <E> element type
     * @return the element
     */
    public static <E extends Struct> E index(StructArray<E> array, int i) {
        return reference(array.getStruct(), expression(array) + '[' + i + ']');
    }

    /**
     * Returns the length of a fixed-length array member.
     *
     * @param array array member
     * @return constant length
     */
    public static Int length(StructArray<?> array) {
        return new Int(array.length());
    }

}
