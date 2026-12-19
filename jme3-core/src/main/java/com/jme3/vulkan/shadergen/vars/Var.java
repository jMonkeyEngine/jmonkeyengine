package com.jme3.vulkan.shadergen.vars;

import com.jme3.vulkan.shadergen.struct.StructVar;

import java.lang.annotation.Annotation;
import java.lang.reflect.*;

public interface Var {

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

    static <T extends Annotation> T requireAnnotation(AnnotatedElement p, Class<T> type) {
        T a = p.getAnnotation(type);
        if (a == null) {
            throw new IllegalStateException("Element \"" + p + "\" must be annotated with " + type.getSimpleName());
        }
        return a;
    }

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
