package com.jme3.shader.shaderc;

import com.jme3.asset.AssetKey;
import com.jme3.shader.ShaderStage;

import java.nio.ByteBuffer;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Key of a shader compiled to SPIR-V, with preprocessor defines.
 */
public class ShaderKey extends AssetKey<ByteBuffer> {

    private final ShaderStage stage;
    private final Map<String, String> defines = new HashMap<>();

    /**
     * Creates a key.
     *
     * @param stage shader stage
     * @param name asset path
     */
    public ShaderKey(ShaderStage stage, String name) {
        super(name);
        this.stage = stage;
    }

    /**
     * Sets a define.
     *
     * @param name define name
     * @param value value
     */
    public void setDefine(String name, String value) {
        defines.put(name, value);
    }

    /**
     * Sets several defines.
     *
     * @param defines defines to add
     */
    public void setDefines(Map<String, String> defines) {
        this.defines.putAll(defines);
    }

    /**
     * Returns the stage.
     *
     * @return stage
     */
    public ShaderStage getStage() {
        return stage;
    }

    /**
     * Returns the defines.
     *
     * @return defines
     */
    public Map<String, String> getDefines() {
        return Collections.unmodifiableMap(defines);
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;
        if (!super.equals(o)) return false;
        ShaderKey shaderKey = (ShaderKey)o;
        return stage == shaderKey.stage && Objects.equals(defines, shaderKey.defines);
    }

    @Override
    public int hashCode() {
        return Objects.hash(super.hashCode(), stage, defines);
    }

}
