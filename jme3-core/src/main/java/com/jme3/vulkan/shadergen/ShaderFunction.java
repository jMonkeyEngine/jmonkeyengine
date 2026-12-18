package com.jme3.vulkan.shadergen;

import com.jme3.vulkan.shadergen.vars.Var;

import java.io.Serializable;

/**
 * A method reference to a shader function: a method of a {@link Shader} that generates the body
 * of a GLSL function, passed to {@link Shader}'s typed {@code call} methods instead of the
 * method's name, e.g. {@code call(this::_brdf, n, l)}. The compiler checks the arguments against
 * the method's parameters.
 * <p>
 * Each interface is serializable only so the method it refers to can be found through its
 * {@link java.lang.invoke.SerializedLambda}; shader functions are never actually serialized.
 * Only method references are accepted, never lambda expressions, since the referenced method is
 * what is compiled into the GLSL function.
 * <p>
 * {@code FuncN} refers to a function of N parameters returning a value, {@code ProcN} to one
 * returning nothing.
 */
public interface ShaderFunction extends Serializable {

    @FunctionalInterface
    interface Func0 <R extends Var> extends ShaderFunction {
        R apply();
    }

    @FunctionalInterface
    interface Proc0 extends ShaderFunction {
        void apply();
    }

    @FunctionalInterface
    interface Func1 <A extends Var, R extends Var> extends ShaderFunction {
        R apply(A a);
    }

    @FunctionalInterface
    interface Proc1 <A extends Var> extends ShaderFunction {
        void apply(A a);
    }

    @FunctionalInterface
    interface Func2 <A extends Var, B extends Var, R extends Var> extends ShaderFunction {
        R apply(A a, B b);
    }

    @FunctionalInterface
    interface Proc2 <A extends Var, B extends Var> extends ShaderFunction {
        void apply(A a, B b);
    }

    @FunctionalInterface
    interface Func3 <A extends Var, B extends Var, C extends Var, R extends Var> extends ShaderFunction {
        R apply(A a, B b, C c);
    }

    @FunctionalInterface
    interface Proc3 <A extends Var, B extends Var, C extends Var> extends ShaderFunction {
        void apply(A a, B b, C c);
    }

    @FunctionalInterface
    interface Func4 <A extends Var, B extends Var, C extends Var, D extends Var, R extends Var> extends ShaderFunction {
        R apply(A a, B b, C c, D d);
    }

    @FunctionalInterface
    interface Proc4 <A extends Var, B extends Var, C extends Var, D extends Var> extends ShaderFunction {
        void apply(A a, B b, C c, D d);
    }

    @FunctionalInterface
    interface Func5 <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, R extends Var> extends ShaderFunction {
        R apply(A a, B b, C c, D d, E e);
    }

    @FunctionalInterface
    interface Proc5 <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var> extends ShaderFunction {
        void apply(A a, B b, C c, D d, E e);
    }

    @FunctionalInterface
    interface Func6 <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, F extends Var, R extends Var> extends ShaderFunction {
        R apply(A a, B b, C c, D d, E e, F f);
    }

    @FunctionalInterface
    interface Proc6 <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, F extends Var> extends ShaderFunction {
        void apply(A a, B b, C c, D d, E e, F f);
    }

    @FunctionalInterface
    interface Func7 <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, F extends Var, G extends Var, R extends Var> extends ShaderFunction {
        R apply(A a, B b, C c, D d, E e, F f, G g);
    }

    @FunctionalInterface
    interface Proc7 <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, F extends Var, G extends Var> extends ShaderFunction {
        void apply(A a, B b, C c, D d, E e, F f, G g);
    }

    @FunctionalInterface
    interface Func8 <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, F extends Var, G extends Var, H extends Var, R extends Var> extends ShaderFunction {
        R apply(A a, B b, C c, D d, E e, F f, G g, H h);
    }

    @FunctionalInterface
    interface Proc8 <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, F extends Var, G extends Var, H extends Var> extends ShaderFunction {
        void apply(A a, B b, C c, D d, E e, F f, G g, H h);
    }

    @FunctionalInterface
    interface Func9 <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, F extends Var, G extends Var, H extends Var, I extends Var, R extends Var> extends ShaderFunction {
        R apply(A a, B b, C c, D d, E e, F f, G g, H h, I i);
    }

    @FunctionalInterface
    interface Proc9 <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, F extends Var, G extends Var, H extends Var, I extends Var> extends ShaderFunction {
        void apply(A a, B b, C c, D d, E e, F f, G g, H h, I i);
    }

    @FunctionalInterface
    interface Func10 <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, F extends Var, G extends Var, H extends Var, I extends Var, J extends Var, R extends Var> extends ShaderFunction {
        R apply(A a, B b, C c, D d, E e, F f, G g, H h, I i, J j);
    }

    @FunctionalInterface
    interface Proc10 <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, F extends Var, G extends Var, H extends Var, I extends Var, J extends Var> extends ShaderFunction {
        void apply(A a, B b, C c, D d, E e, F f, G g, H h, I i, J j);
    }

    @FunctionalInterface
    interface Func11 <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, F extends Var, G extends Var, H extends Var, I extends Var, J extends Var, K extends Var, R extends Var> extends ShaderFunction {
        R apply(A a, B b, C c, D d, E e, F f, G g, H h, I i, J j, K k);
    }

    @FunctionalInterface
    interface Proc11 <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, F extends Var, G extends Var, H extends Var, I extends Var, J extends Var, K extends Var> extends ShaderFunction {
        void apply(A a, B b, C c, D d, E e, F f, G g, H h, I i, J j, K k);
    }

    @FunctionalInterface
    interface Func12 <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, F extends Var, G extends Var, H extends Var, I extends Var, J extends Var, K extends Var, L extends Var, R extends Var> extends ShaderFunction {
        R apply(A a, B b, C c, D d, E e, F f, G g, H h, I i, J j, K k, L l);
    }

    @FunctionalInterface
    interface Proc12 <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, F extends Var, G extends Var, H extends Var, I extends Var, J extends Var, K extends Var, L extends Var> extends ShaderFunction {
        void apply(A a, B b, C c, D d, E e, F f, G g, H h, I i, J j, K k, L l);
    }

}
