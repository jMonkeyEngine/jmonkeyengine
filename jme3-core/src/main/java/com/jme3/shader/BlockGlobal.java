package com.jme3.shader;

import com.jme3.shader.vars.Var;
import com.jme3.util.Flag;

/**
 * Base {@link Global} that is declared once per stage, in its own block of generated code.
 * Subclasses only write the declaration.
 *
 * @param <T> type of the value
 * @param <K> type of the key identifying the global
 */
public abstract class BlockGlobal<K, T> implements Global<K, T> {

    private final K key;
    private final T value;
    private Shader shader;
    private Flag<ShaderStage> stages = Flag.empty();
    private T ref;

    /**
     * Creates a global.
     *
     * @param key key identifying the global within its shader
     * @param value declared value
     */
    public BlockGlobal(K key, T value) {
        this.key = key;
        this.value = value;
    }

    @Override
    @SuppressWarnings("unchecked")
    public T use() {
        ShaderLogic logic = ShaderLogic.get();
        return (T)logic.getSource().useGlobalByLocation(key).compile(logic);
    }

    @Override
    @SuppressWarnings("unchecked")
    public T compile(ShaderLogic logic) {
        if (logic.startBlock(this)) {
            stages = stages.add(logic.getStage());
            ref = createReference(value, logic.generateUniqueName());
            compile(logic, value, ref);
            logic.endBlock();
        }
        return ref;
    }

    /**
     * Creates what code using this global in the stage being generated gets from {@link #use()}:
     * a value of the same type as this global's, naming {@code name}. By default, the value must
     * be a {@link Var}, which creates it.
     *
     * @param value value declared by this global
     * @param name name of the declared value in generated code
     * @return reference to the value in generated code
     */
    @SuppressWarnings("unchecked")
    protected T createReference(T value, String name) {
        return (T)((Var)value).create(name);
    }

    /**
     * Writes the declaration of this global.
     *
     * @param logic generator of the stage being compiled
     * @param value value declared by this global
     * @param ref reference to the value in generated code
     */
    protected abstract void compile(ShaderLogic logic, T value, T ref);

    @Override
    public void setShader(Shader shader) {
        this.shader = shader;
    }

    /**
     * Returns true if this global is registered with a shader. A global is not if no shader
     * declaring it has been compiled, or if it is hidden by another global at the same location.
     *
     * @return true if registered
     */
    protected boolean isRegistered() {
        return shader != null;
    }

    /**
     * Returns the shader this global is registered with.
     *
     * @return shader this global is registered with
     * @throws IllegalStateException if this global is not registered with a shader
     */
    protected Shader getShader() {
        if (shader == null) {
            throw new IllegalStateException("Global at " + key + " is not registered with a shader.");
        }
        return shader;
    }

    @Override
    public K getKey() {
        return key;
    }

    @Override
    public T getValue() {
        return value;
    }

    @Override
    public Flag<ShaderStage> getStages() {
        return stages;
    }

}
