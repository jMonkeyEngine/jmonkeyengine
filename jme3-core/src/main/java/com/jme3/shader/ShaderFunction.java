package com.jme3.shader;

import com.jme3.shader.vars.Var;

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

    /**
     * Reference to a shader function taking 0 arguments and returning a value.
     *
     * @param <R> return type
     */
    @FunctionalInterface
    interface Func0 <R extends Var> extends ShaderFunction {
        /**
         * Calls the shader function.
         *
         * @return result
         */
        R apply();
    }

    /**
     * Reference to a shader function taking 0 arguments and returning nothing.
     */
    @FunctionalInterface
    interface Proc0 extends ShaderFunction {
        /**
         * Calls the shader function.
         */
        void apply();
    }

    /**
     * Reference to a shader function taking 1 argument and returning a value.
     *
     * @param <A> type of argument {@code a}
     * @param <R> return type
     */
    @FunctionalInterface
    interface Func1 <A extends Var, R extends Var> extends ShaderFunction {
        /**
         * Calls the shader function.
         *
         * @param a argument
         * @return result
         */
        R apply(A a);
    }

    /**
     * Reference to a shader function taking 1 argument and returning nothing.
     *
     * @param <A> type of argument {@code a}
     */
    @FunctionalInterface
    interface Proc1 <A extends Var> extends ShaderFunction {
        /**
         * Calls the shader function.
         *
         * @param a argument
         */
        void apply(A a);
    }

    /**
     * Reference to a shader function taking 2 arguments and returning a value.
     *
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     * @param <R> return type
     */
    @FunctionalInterface
    interface Func2 <A extends Var, B extends Var, R extends Var> extends ShaderFunction {
        /**
         * Calls the shader function.
         *
         * @param a argument
         * @param b argument
         * @return result
         */
        R apply(A a, B b);
    }

    /**
     * Reference to a shader function taking 2 arguments and returning nothing.
     *
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     */
    @FunctionalInterface
    interface Proc2 <A extends Var, B extends Var> extends ShaderFunction {
        /**
         * Calls the shader function.
         *
         * @param a argument
         * @param b argument
         */
        void apply(A a, B b);
    }

    /**
     * Reference to a shader function taking 3 arguments and returning a value.
     *
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     * @param <C> type of argument {@code c}
     * @param <R> return type
     */
    @FunctionalInterface
    interface Func3 <A extends Var, B extends Var, C extends Var, R extends Var> extends ShaderFunction {
        /**
         * Calls the shader function.
         *
         * @param a argument
         * @param b argument
         * @param c argument
         * @return result
         */
        R apply(A a, B b, C c);
    }

    /**
     * Reference to a shader function taking 3 arguments and returning nothing.
     *
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     * @param <C> type of argument {@code c}
     */
    @FunctionalInterface
    interface Proc3 <A extends Var, B extends Var, C extends Var> extends ShaderFunction {
        /**
         * Calls the shader function.
         *
         * @param a argument
         * @param b argument
         * @param c argument
         */
        void apply(A a, B b, C c);
    }

    /**
     * Reference to a shader function taking 4 arguments and returning a value.
     *
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     * @param <C> type of argument {@code c}
     * @param <D> type of argument {@code d}
     * @param <R> return type
     */
    @FunctionalInterface
    interface Func4 <A extends Var, B extends Var, C extends Var, D extends Var, R extends Var> extends ShaderFunction {
        /**
         * Calls the shader function.
         *
         * @param a argument
         * @param b argument
         * @param c argument
         * @param d argument
         * @return result
         */
        R apply(A a, B b, C c, D d);
    }

    /**
     * Reference to a shader function taking 4 arguments and returning nothing.
     *
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     * @param <C> type of argument {@code c}
     * @param <D> type of argument {@code d}
     */
    @FunctionalInterface
    interface Proc4 <A extends Var, B extends Var, C extends Var, D extends Var> extends ShaderFunction {
        /**
         * Calls the shader function.
         *
         * @param a argument
         * @param b argument
         * @param c argument
         * @param d argument
         */
        void apply(A a, B b, C c, D d);
    }

    /**
     * Reference to a shader function taking 5 arguments and returning a value.
     *
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     * @param <C> type of argument {@code c}
     * @param <D> type of argument {@code d}
     * @param <E> type of argument {@code e}
     * @param <R> return type
     */
    @FunctionalInterface
    interface Func5 <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, R extends Var> extends ShaderFunction {
        /**
         * Calls the shader function.
         *
         * @param a argument
         * @param b argument
         * @param c argument
         * @param d argument
         * @param e argument
         * @return result
         */
        R apply(A a, B b, C c, D d, E e);
    }

    /**
     * Reference to a shader function taking 5 arguments and returning nothing.
     *
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     * @param <C> type of argument {@code c}
     * @param <D> type of argument {@code d}
     * @param <E> type of argument {@code e}
     */
    @FunctionalInterface
    interface Proc5 <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var> extends ShaderFunction {
        /**
         * Calls the shader function.
         *
         * @param a argument
         * @param b argument
         * @param c argument
         * @param d argument
         * @param e argument
         */
        void apply(A a, B b, C c, D d, E e);
    }

    /**
     * Reference to a shader function taking 6 arguments and returning a value.
     *
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     * @param <C> type of argument {@code c}
     * @param <D> type of argument {@code d}
     * @param <E> type of argument {@code e}
     * @param <F> type of argument {@code f}
     * @param <R> return type
     */
    @FunctionalInterface
    interface Func6 <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, F extends Var, R extends Var> extends ShaderFunction {
        /**
         * Calls the shader function.
         *
         * @param a argument
         * @param b argument
         * @param c argument
         * @param d argument
         * @param e argument
         * @param f argument
         * @return result
         */
        R apply(A a, B b, C c, D d, E e, F f);
    }

    /**
     * Reference to a shader function taking 6 arguments and returning nothing.
     *
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     * @param <C> type of argument {@code c}
     * @param <D> type of argument {@code d}
     * @param <E> type of argument {@code e}
     * @param <F> type of argument {@code f}
     */
    @FunctionalInterface
    interface Proc6 <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, F extends Var> extends ShaderFunction {
        /**
         * Calls the shader function.
         *
         * @param a argument
         * @param b argument
         * @param c argument
         * @param d argument
         * @param e argument
         * @param f argument
         */
        void apply(A a, B b, C c, D d, E e, F f);
    }

    /**
     * Reference to a shader function taking 7 arguments and returning a value.
     *
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     * @param <C> type of argument {@code c}
     * @param <D> type of argument {@code d}
     * @param <E> type of argument {@code e}
     * @param <F> type of argument {@code f}
     * @param <G> type of argument {@code g}
     * @param <R> return type
     */
    @FunctionalInterface
    interface Func7 <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, F extends Var, G extends Var, R extends Var> extends ShaderFunction {
        /**
         * Calls the shader function.
         *
         * @param a argument
         * @param b argument
         * @param c argument
         * @param d argument
         * @param e argument
         * @param f argument
         * @param g argument
         * @return result
         */
        R apply(A a, B b, C c, D d, E e, F f, G g);
    }

    /**
     * Reference to a shader function taking 7 arguments and returning nothing.
     *
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     * @param <C> type of argument {@code c}
     * @param <D> type of argument {@code d}
     * @param <E> type of argument {@code e}
     * @param <F> type of argument {@code f}
     * @param <G> type of argument {@code g}
     */
    @FunctionalInterface
    interface Proc7 <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, F extends Var, G extends Var> extends ShaderFunction {
        /**
         * Calls the shader function.
         *
         * @param a argument
         * @param b argument
         * @param c argument
         * @param d argument
         * @param e argument
         * @param f argument
         * @param g argument
         */
        void apply(A a, B b, C c, D d, E e, F f, G g);
    }

    /**
     * Reference to a shader function taking 8 arguments and returning a value.
     *
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     * @param <C> type of argument {@code c}
     * @param <D> type of argument {@code d}
     * @param <E> type of argument {@code e}
     * @param <F> type of argument {@code f}
     * @param <G> type of argument {@code g}
     * @param <H> type of argument {@code h}
     * @param <R> return type
     */
    @FunctionalInterface
    interface Func8 <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, F extends Var, G extends Var, H extends Var, R extends Var> extends ShaderFunction {
        /**
         * Calls the shader function.
         *
         * @param a argument
         * @param b argument
         * @param c argument
         * @param d argument
         * @param e argument
         * @param f argument
         * @param g argument
         * @param h argument
         * @return result
         */
        R apply(A a, B b, C c, D d, E e, F f, G g, H h);
    }

    /**
     * Reference to a shader function taking 8 arguments and returning nothing.
     *
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     * @param <C> type of argument {@code c}
     * @param <D> type of argument {@code d}
     * @param <E> type of argument {@code e}
     * @param <F> type of argument {@code f}
     * @param <G> type of argument {@code g}
     * @param <H> type of argument {@code h}
     */
    @FunctionalInterface
    interface Proc8 <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, F extends Var, G extends Var, H extends Var> extends ShaderFunction {
        /**
         * Calls the shader function.
         *
         * @param a argument
         * @param b argument
         * @param c argument
         * @param d argument
         * @param e argument
         * @param f argument
         * @param g argument
         * @param h argument
         */
        void apply(A a, B b, C c, D d, E e, F f, G g, H h);
    }

    /**
     * Reference to a shader function taking 9 arguments and returning a value.
     *
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     * @param <C> type of argument {@code c}
     * @param <D> type of argument {@code d}
     * @param <E> type of argument {@code e}
     * @param <F> type of argument {@code f}
     * @param <G> type of argument {@code g}
     * @param <H> type of argument {@code h}
     * @param <I> type of argument {@code i}
     * @param <R> return type
     */
    @FunctionalInterface
    interface Func9 <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, F extends Var, G extends Var, H extends Var, I extends Var, R extends Var> extends ShaderFunction {
        /**
         * Calls the shader function.
         *
         * @param a argument
         * @param b argument
         * @param c argument
         * @param d argument
         * @param e argument
         * @param f argument
         * @param g argument
         * @param h argument
         * @param i argument
         * @return result
         */
        R apply(A a, B b, C c, D d, E e, F f, G g, H h, I i);
    }

    /**
     * Reference to a shader function taking 9 arguments and returning nothing.
     *
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     * @param <C> type of argument {@code c}
     * @param <D> type of argument {@code d}
     * @param <E> type of argument {@code e}
     * @param <F> type of argument {@code f}
     * @param <G> type of argument {@code g}
     * @param <H> type of argument {@code h}
     * @param <I> type of argument {@code i}
     */
    @FunctionalInterface
    interface Proc9 <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, F extends Var, G extends Var, H extends Var, I extends Var> extends ShaderFunction {
        /**
         * Calls the shader function.
         *
         * @param a argument
         * @param b argument
         * @param c argument
         * @param d argument
         * @param e argument
         * @param f argument
         * @param g argument
         * @param h argument
         * @param i argument
         */
        void apply(A a, B b, C c, D d, E e, F f, G g, H h, I i);
    }

    /**
     * Reference to a shader function taking 10 arguments and returning a value.
     *
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     * @param <C> type of argument {@code c}
     * @param <D> type of argument {@code d}
     * @param <E> type of argument {@code e}
     * @param <F> type of argument {@code f}
     * @param <G> type of argument {@code g}
     * @param <H> type of argument {@code h}
     * @param <I> type of argument {@code i}
     * @param <J> type of argument {@code j}
     * @param <R> return type
     */
    @FunctionalInterface
    interface Func10 <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, F extends Var, G extends Var, H extends Var, I extends Var, J extends Var, R extends Var> extends ShaderFunction {
        /**
         * Calls the shader function.
         *
         * @param a argument
         * @param b argument
         * @param c argument
         * @param d argument
         * @param e argument
         * @param f argument
         * @param g argument
         * @param h argument
         * @param i argument
         * @param j argument
         * @return result
         */
        R apply(A a, B b, C c, D d, E e, F f, G g, H h, I i, J j);
    }

    /**
     * Reference to a shader function taking 10 arguments and returning nothing.
     *
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     * @param <C> type of argument {@code c}
     * @param <D> type of argument {@code d}
     * @param <E> type of argument {@code e}
     * @param <F> type of argument {@code f}
     * @param <G> type of argument {@code g}
     * @param <H> type of argument {@code h}
     * @param <I> type of argument {@code i}
     * @param <J> type of argument {@code j}
     */
    @FunctionalInterface
    interface Proc10 <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, F extends Var, G extends Var, H extends Var, I extends Var, J extends Var> extends ShaderFunction {
        /**
         * Calls the shader function.
         *
         * @param a argument
         * @param b argument
         * @param c argument
         * @param d argument
         * @param e argument
         * @param f argument
         * @param g argument
         * @param h argument
         * @param i argument
         * @param j argument
         */
        void apply(A a, B b, C c, D d, E e, F f, G g, H h, I i, J j);
    }

    /**
     * Reference to a shader function taking 11 arguments and returning a value.
     *
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     * @param <C> type of argument {@code c}
     * @param <D> type of argument {@code d}
     * @param <E> type of argument {@code e}
     * @param <F> type of argument {@code f}
     * @param <G> type of argument {@code g}
     * @param <H> type of argument {@code h}
     * @param <I> type of argument {@code i}
     * @param <J> type of argument {@code j}
     * @param <K> type of argument {@code k}
     * @param <R> return type
     */
    @FunctionalInterface
    interface Func11 <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, F extends Var, G extends Var, H extends Var, I extends Var, J extends Var, K extends Var, R extends Var> extends ShaderFunction {
        /**
         * Calls the shader function.
         *
         * @param a argument
         * @param b argument
         * @param c argument
         * @param d argument
         * @param e argument
         * @param f argument
         * @param g argument
         * @param h argument
         * @param i argument
         * @param j argument
         * @param k argument
         * @return result
         */
        R apply(A a, B b, C c, D d, E e, F f, G g, H h, I i, J j, K k);
    }

    /**
     * Reference to a shader function taking 11 arguments and returning nothing.
     *
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     * @param <C> type of argument {@code c}
     * @param <D> type of argument {@code d}
     * @param <E> type of argument {@code e}
     * @param <F> type of argument {@code f}
     * @param <G> type of argument {@code g}
     * @param <H> type of argument {@code h}
     * @param <I> type of argument {@code i}
     * @param <J> type of argument {@code j}
     * @param <K> type of argument {@code k}
     */
    @FunctionalInterface
    interface Proc11 <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, F extends Var, G extends Var, H extends Var, I extends Var, J extends Var, K extends Var> extends ShaderFunction {
        /**
         * Calls the shader function.
         *
         * @param a argument
         * @param b argument
         * @param c argument
         * @param d argument
         * @param e argument
         * @param f argument
         * @param g argument
         * @param h argument
         * @param i argument
         * @param j argument
         * @param k argument
         */
        void apply(A a, B b, C c, D d, E e, F f, G g, H h, I i, J j, K k);
    }

    /**
     * Reference to a shader function taking 12 arguments and returning a value.
     *
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     * @param <C> type of argument {@code c}
     * @param <D> type of argument {@code d}
     * @param <E> type of argument {@code e}
     * @param <F> type of argument {@code f}
     * @param <G> type of argument {@code g}
     * @param <H> type of argument {@code h}
     * @param <I> type of argument {@code i}
     * @param <J> type of argument {@code j}
     * @param <K> type of argument {@code k}
     * @param <L> type of argument {@code l}
     * @param <R> return type
     */
    @FunctionalInterface
    interface Func12 <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, F extends Var, G extends Var, H extends Var, I extends Var, J extends Var, K extends Var, L extends Var, R extends Var> extends ShaderFunction {
        /**
         * Calls the shader function.
         *
         * @param a argument
         * @param b argument
         * @param c argument
         * @param d argument
         * @param e argument
         * @param f argument
         * @param g argument
         * @param h argument
         * @param i argument
         * @param j argument
         * @param k argument
         * @param l argument
         * @return result
         */
        R apply(A a, B b, C c, D d, E e, F f, G g, H h, I i, J j, K k, L l);
    }

    /**
     * Reference to a shader function taking 12 arguments and returning nothing.
     *
     * @param <A> type of argument {@code a}
     * @param <B> type of argument {@code b}
     * @param <C> type of argument {@code c}
     * @param <D> type of argument {@code d}
     * @param <E> type of argument {@code e}
     * @param <F> type of argument {@code f}
     * @param <G> type of argument {@code g}
     * @param <H> type of argument {@code h}
     * @param <I> type of argument {@code i}
     * @param <J> type of argument {@code j}
     * @param <K> type of argument {@code k}
     * @param <L> type of argument {@code l}
     */
    @FunctionalInterface
    interface Proc12 <A extends Var, B extends Var, C extends Var, D extends Var, E extends Var, F extends Var, G extends Var, H extends Var, I extends Var, J extends Var, K extends Var, L extends Var> extends ShaderFunction {
        /**
         * Calls the shader function.
         *
         * @param a argument
         * @param b argument
         * @param c argument
         * @param d argument
         * @param e argument
         * @param f argument
         * @param g argument
         * @param h argument
         * @param i argument
         * @param j argument
         * @param k argument
         * @param l argument
         */
        void apply(A a, B b, C c, D d, E e, F f, G g, H h, I i, J j, K k, L l);
    }

}
