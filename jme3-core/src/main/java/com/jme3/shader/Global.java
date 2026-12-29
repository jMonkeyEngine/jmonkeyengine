package com.jme3.shader;

import com.jme3.descriptors.DescriptorType;
import com.jme3.util.struct.ShadeableStruct;
import com.jme3.shader.vars.Var;
import com.jme3.util.Flag;

/**
 * A value declared at shader scope, shared by every stage of a {@link Shader} that uses it. Each
 * global is identified within its shader by its {@link #getKey() location}; a global declared
 * by a shader hides any global at the same location declared by a shader it includes.
 * <p>
 * Only {@link DescriptorGlobal descriptor globals} occupy descriptor set bindings and have resources
 * assigned to them. Other kinds of globals, such as {@link PushConstants} and
 * {@link Specialization specialization constants}, are supplied to the shader in other ways.
 * <p>
 * Implementations normally extend {@link BlockGlobal}.
 *
 * @param <T> type of the value
 * @param <K> type of the key identifying the global
 */
public interface Global <K, T> {

    /**
     * Declares a uniform buffer in {@code set}, at the binding the shader assigns.
     *
     * @param <T> type of the declared value
     * @param set descriptor set number
     * @param value struct describing the buffer contents
     * @return uniform buffer global
     * @see DescriptorGlobal
     */
    static <T extends ShadeableStruct> Uniform<T> uniform(int set, T value) {
        return new Uniform<>(set, DescriptorGlobal.AUTO_BINDING, value);
    }

    /**
     * Declares a uniform buffer at a chosen binding of {@code set}.
     *
     * @param <T> type of the declared value
     * @param set descriptor set number
     * @param binding binding within the set
     * @param value struct describing the buffer contents
     * @return uniform buffer global
     */
    static <T extends ShadeableStruct> Uniform<T> uniform(int set, int binding, T value) {
        return new Uniform<>(set, binding, value);
    }

    /**
     * Declares a uniform buffer replacing {@code original}, in the original's set and binding.
     *
     * @param <T> type of the declared value
     * @param original global to replace
     * @param value struct describing the buffer contents
     * @return uniform buffer global
     * @see DescriptorGlobal#DescriptorGlobal(DescriptorType, int, DescriptorGlobal, int, Object)
     */
    static <T extends ShadeableStruct> Uniform<T> uniform(DescriptorGlobal<T> original, T value) {
        return new Uniform<>(original, original.getSet(), value);
    }

    /**
     * Declares a uniform buffer replacing {@code original}, in {@code set}. Unless that is the
     * original's set, the binding is assigned by the shader.
     *
     * @param <T> type of the declared value
     * @param original global to replace
     * @param set descriptor set number
     * @param value struct describing the buffer contents
     * @return uniform buffer global
     */
    static <T extends ShadeableStruct> Uniform<T> uniform(DescriptorGlobal<T> original, int set, T value) {
        return new Uniform<>(original, set, value);
    }

    /**
     * Declares a read-only storage buffer in {@code set}, at the binding the shader assigns.
     *
     * @param <T> type of the declared value
     * @param set descriptor set number
     * @param value struct describing the buffer contents
     * @return storage buffer global
     * @see Storage#Storage(int, int, ShadeableStruct, boolean)
     */
    static <T extends ShadeableStruct> Storage<T> storage(int set, T value) {
        return new Storage<>(set, DescriptorGlobal.AUTO_BINDING, value);
    }

    /**
     * Declares a storage buffer in {@code set}, at the binding the shader assigns.
     *
     * @param <T> type of the declared value
     * @param set descriptor set number
     * @param value struct describing the buffer contents
     * @param writable true if the shader may write to the buffer
     * @return storage buffer global
     */
    static <T extends ShadeableStruct> Storage<T> storage(int set, T value, boolean writable) {
        return new Storage<>(set, DescriptorGlobal.AUTO_BINDING, value, writable);
    }

    /**
     * Declares a read-only storage buffer at a chosen binding of {@code set}.
     *
     * @param <T> type of the declared value
     * @param set descriptor set number
     * @param binding binding within the set
     * @param value struct describing the buffer contents
     * @return storage buffer global
     */
    static <T extends ShadeableStruct> Storage<T> storage(int set, int binding, T value) {
        return new Storage<>(set, binding, value);
    }

    /**
     * Declares a storage buffer at a chosen binding of {@code set}.
     *
     * @param <T> type of the declared value
     * @param set descriptor set number
     * @param binding binding within the set
     * @param value struct describing the buffer contents
     * @param writable true if the shader may write to the buffer
     * @return storage buffer global
     */
    static <T extends ShadeableStruct> Storage<T> storage(int set, int binding, T value, boolean writable) {
        return new Storage<>(set, binding, value, writable);
    }

    /**
     * Declares a read-only storage buffer replacing {@code original}, in the original's set and binding.
     *
     * @param <T> type of the declared value
     * @param original global to replace
     * @param value struct describing the buffer contents
     * @return storage buffer global
     */
    static <T extends ShadeableStruct> Storage<T> storage(DescriptorGlobal<T> original, T value) {
        return new Storage<>(original, original.getSet(), value, false);
    }

    /**
     * Declares a storage buffer replacing {@code original}, in the original's set and binding.
     *
     * @param <T> type of the declared value
     * @param original global to replace
     * @param value struct describing the buffer contents
     * @param writable true if the shader may write to the buffer
     * @return storage buffer global
     */
    static <T extends ShadeableStruct> Storage<T> storage(DescriptorGlobal<T> original, T value, boolean writable) {
        return new Storage<>(original, original.getSet(), value, writable);
    }

    /**
     * Declares a storage buffer replacing {@code original}, in {@code set}. Unless that is the
     * original's set, the binding is assigned by the shader.
     *
     * @param <T> type of the declared value
     * @param original global to replace
     * @param set descriptor set number
     * @param value struct describing the buffer contents
     * @param writable true if the shader may write to the buffer
     * @return storage buffer global
     */
    static <T extends ShadeableStruct> Storage<T> storage(DescriptorGlobal<T> original, int set, T value, boolean writable) {
        return new Storage<>(original, set, value, writable);
    }

    /**
     * Declares a combined image sampler in {@code set}, at the binding the shader assigns.
     *
     * @param <T> type of the declared value
     * @param set descriptor set number
     * @param value var of the sampler type
     * @return sampler global
     * @see DescriptorGlobal
     */
    static <T extends Var> Sampler<T> sampler(int set, T value) {
        return new Sampler<>(set, DescriptorGlobal.AUTO_BINDING, value);
    }

    /**
     * Declares a combined image sampler at a chosen binding of {@code set}.
     *
     * @param <T> type of the declared value
     * @param set descriptor set number
     * @param binding binding within the set
     * @param value var of the sampler type
     * @return sampler global
     */
    static <T extends Var> Sampler<T> sampler(int set, int binding, T value) {
        return new Sampler<>(set, binding, value);
    }

    /**
     * Declares a combined image sampler replacing {@code original}, in the original's set and binding.
     *
     * @param <T> type of the declared value
     * @param original global to replace
     * @param value var of the sampler type
     * @return sampler global
     */
    static <T extends Var> Sampler<T> sampler(DescriptorGlobal<T> original, T value) {
        return new Sampler<>(original, original.getSet(), value);
    }

    /**
     * Declares a combined image sampler replacing {@code original}, in {@code set}. Unless that is
     * the original's set, the binding is assigned by the shader.
     *
     * @param <T> type of the declared value
     * @param original global to replace
     * @param set descriptor set number
     * @param value var of the sampler type
     * @return sampler global
     */
    static <T extends Var> Sampler<T> sampler(DescriptorGlobal<T> original, int set, T value) {
        return new Sampler<>(original, set, value);
    }

    /**
     * Creates the push constants global. On OpenGL it is declared as a uniform block at
     * {@link PushConstants#DEFAULT_GL_BINDING}.
     *
     * @param <T> type of the declared value
     * @param value struct describing the push constant contents
     * @return push constants global
     * @see PushConstants
     */
    static <T extends ShadeableStruct> PushConstants<T> pushConstants(T value) {
        return new PushConstants<>(value);
    }

    /**
     * Creates the push constants global, declared on OpenGL as a uniform block at {@code glBinding}.
     *
     * @param <T> type of the declared value
     * @param glBinding uniform block binding used on OpenGL
     * @param value struct describing the push constant contents
     * @return push constants global
     * @see PushConstants
     */
    static <T extends ShadeableStruct> PushConstants<T> pushConstants(int glBinding, T value) {
        return new PushConstants<>(glBinding, value);
    }

    /**
     * Declares a specialization constant. Its {@code constant_id} is assigned by the shader using it.
     *
     * @param value default value of the constant
     * @param <T> type of the constant
     * @return the constant
     * @see Specialization
     */
    static <T extends Var> Specialization<T> specialization(T value) {
        return new Specialization<>(value);
    }

    /**
     * Declares a specialization constant replacing {@code original} in shaders declaring both, for
     * example to change the default of a constant declared by an imported library. The original
     * must already be created, so a library field must be initialized before this is called.
     *
     * @param original constant to replace, whose key is taken over
     * @param value default value of the constant, of the same type as the original's
     * @param <T> type of the constant
     * @return the constant
     * @see Specialization#Specialization(Specialization, Var)
     */
    static <T extends Var> Specialization<T> specialization(Specialization<?> original, T value) {
        return new Specialization<>(original, value);
    }

    /**
     * Declares this global in the stage being generated, if it isn't already, and references it.
     * Must be called while a stage is being generated.
     *
     * @return reference to this global's value in generated code
     */
    T use();

    /**
     * Declares this global in the stage {@code logic} is generating, if it isn't already. Called by
     * the shader that registered this global; use {@link #use()} instead.
     *
     * @param logic generator of the stage being compiled
     * @return reference to this global's value in generated code
     */
    T compile(ShaderLogic logic);

    /**
     * Registers this global with the shader that declares it. Called by {@link Shader} when compiling.
     *
     * @param shader shader the global belongs to
     */
    void setShader(Shader shader);

    /**
     * Returns the key identifying this global within its shader.
     *
     * @return location identifying this global within its shader
     */
    K getKey();

    /**
     * Returns the declared value, through which the shader reads or writes the global.
     *
     * @return value declared by this global
     */
    T getValue();

    /**
     * Returns the stages that use this global.
     *
     * @return stages that use this global
     */
    Flag<ShaderStage> getStages();

}
