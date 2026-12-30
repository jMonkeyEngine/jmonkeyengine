package com.jme3.shader.vars;

import com.jme3.shader.struct.StructVar;

import java.lang.annotation.Annotation;
import java.lang.reflect.*;

/**
 * Value in generated GLSL code. Vars are written in Java, Groovy or Kotlin shader code and name a
 * GLSL expression, which the generator emits wherever the var is used. Concrete var classes have a
 * static {@code TYPE} field naming their GLSL type and a {@code (String)} constructor taking the
 * expression.
 */
public interface Var {

    /**
     * Creates a var of a class, naming an expression, through its {@code (String)} constructor.
     *
     * @param type var class
     * @param expression GLSL expression
     * @return new var
     * @throws IllegalArgumentException if {@code type} is not a var class
     */
    static Var createVariable(Class type, String expression) {
        if (!Var.class.isAssignableFrom(type)) {
            throw new IllegalArgumentException("Type must inherit from " + Var.class);
        }
        Object var = newInstance(type, new Class[] {String.class}, expression);
        if (var == null) {
            throw new RuntimeException("Failed to reflectively create " + type);
        }
        return (Var)var;
    }

    /**
     * Creates a var of a class for an annotated element, such as a struct member, through its
     * {@code (AnnotatedElement, String)} constructor, or its {@code (String)} constructor if it has
     * none.
     *
     * @param type var class
     * @param element element the var is made for
     * @param expression GLSL expression
     * @return new var
     * @throws IllegalArgumentException if {@code type} is not a var class
     */
    static Var createElementVariable(Class type, AnnotatedElement element, String expression) {
        if (!Var.class.isAssignableFrom(type)) {
            throw new IllegalArgumentException("Type must inherit from " + Var.class);
        }
        Object var = newInstance(type, new Class[] {AnnotatedElement.class, String.class}, element, expression);
        if (var == null) {
            var = newInstance(type, new Class[] {String.class}, expression);
        }
        if (var == null) {
            throw new RuntimeException("Failed to reflectively create " + type);
        }
        return (Var)var;
    }

    /**
     * Gets an annotation an element must have.
     *
     * @param <T> annotation type
     * @param p annotated element
     * @param type annotation class
     * @return the annotation
     * @throws IllegalStateException if the element lacks the annotation
     */
    static <T extends Annotation> T requireAnnotation(AnnotatedElement p, Class<T> type) {
        T a = p.getAnnotation(type);
        if (a == null) {
            throw new IllegalStateException("Element \"" + p + "\" must be annotated with " + type.getSimpleName());
        }
        return a;
    }

    /**
     * Creates an instance through a constructor, accessible or not.
     *
     * @param type class to instantiate
     * @param types parameter types of the constructor
     * @param args constructor arguments
     * @return new instance, or null if there is no such constructor
     */
    @SuppressWarnings("unchecked")
    static Object newInstance(Class type, Class[] types, Object... args) {
        try {
            Constructor c = type.getDeclaredConstructor(types);
            c.setAccessible(true);
            return c.newInstance(args);
        } catch (InvocationTargetException | InstantiationException | IllegalAccessException e) {
            throw new RuntimeException("Failed to reflectively create object.", e);
        } catch (NoSuchMethodException e) {
            return null;
        }
    }

    /**
     * Returns the GLSL type name of a var class: its static {@code TYPE} field, or the struct type
     * for struct vars.
     *
     * @param type var class, or {@code void.class}
     * @return GLSL type name
     */
    static String getVariableType(Class type) {
        if (type == void.class) {
            return "void";
        }
        if (StructVar.class.isAssignableFrom(type)) {
            // a struct's type is named after its class, and declared in the stage when first asked for
            Object struct = newInstance(type, new Class[] {String.class}, (Object)null);
            if (struct == null) {
                struct = newInstance(type, new Class[0]);
            }
            if (struct == null) {
                throw new IllegalStateException(type.getName() + " needs a no-arg or (String) constructor.");
            }
            return ((StructVar)struct).getType();
        }
        try {
            Field f = type.getDeclaredField("TYPE");
            if (!Modifier.isStatic(f.getModifiers())) {
                throw new IllegalStateException("\"TYPE\" field must be static in " + type);
            }
            return (String)f.get(null);
        } catch (NoSuchFieldException | IllegalAccessException e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * Returns the GLSL type of the value.
     *
     * @return GLSL type name
     */
    String getType();

    /**
     * Declares a new variable that stores the result of this variable.
     *
     * @return new variable
     */
    Var declare();

    /**
     * Declares a new variable with the given name that stores the result of
     * this variable.
     *
     * @param variableName new variable name
     * @return new  variable
     */
    Var declare(String variableName);

    /**
     * Creates a new variable of the same type that holds the given expression.
     *
     * @param exp expression
     * @return new variable
     */
    Var create(String exp);

}
