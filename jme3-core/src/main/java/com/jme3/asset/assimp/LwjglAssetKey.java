/*
 Copyright (c) 2023-2026 Stephen Gold

 Redistribution and use in source and binary forms, with or without
 modification, are permitted provided that the following conditions are met:

 1. Redistributions of source code must retain the above copyright notice, this
    list of conditions and the following disclaimer.

 2. Redistributions in binary form must reproduce the above copyright notice,
    this list of conditions and the following disclaimer in the documentation
    and/or other materials provided with the distribution.

 3. Neither the name of the copyright holder nor the names of its
    contributors may be used to endorse or promote products derived from
    this software without specific prior written permission.

 THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDER OR CONTRIBUTORS BE LIABLE
 FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL
 DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR
 SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER
 CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY,
 OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE
 OF THIS SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.jme3.asset.assimp;

import com.jme3.asset.AssetKey;
import com.jme3.asset.ModelKey;
import com.jme3.math.Matrix4f;
import com.jme3.vulkan.util.Flag;
import org.lwjgl.assimp.AIMatrix4x4;
import org.lwjgl.assimp.AIPropertyStore;
import org.lwjgl.assimp.Assimp;

import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.logging.Logger;

/**
 * A custom AssetKey for the lwjgl-assimp based loader.
 *
 * @author Stephen Gold sgold@sonic.net
 */
public class LwjglAssetKey extends ModelKey {
    // *************************************************************************
    // constants and loggers

    /**
     * default scale factor for use with the {@code GLOBAL_SCALE}
     * post-processing flag
     */
    final public static float defaultGlobalScale = 1f;
    /**
     * default post-processing flags
     */
    final public static Flag<AssimpProcessFlag> defaultFlags = Flag.of(
            AssimpProcessFlag.CALC_TANGENT_SPACE,
            AssimpProcessFlag.JOIN_IDENTICAL_VERTICES,
            AssimpProcessFlag.TRIANGULATE,
            AssimpProcessFlag.GEN_NORMALS,
            AssimpProcessFlag.VALIDATE_DATA_STRUCTURE,
            AssimpProcessFlag.REMOVE_REDUNDANT_MATERIALS,
            AssimpProcessFlag.SORT_BY_PTYPE);
    /**
     * message logger for this class
     */
    final private static Logger logger
            = Logger.getLogger(LwjglAssetKey.class.getName());
    /**
     * default options for loading non-embedded textures
     */
    // *************************************************************************
    // fields

    /**
     * post-processing flags, to be passed to
     * {@code aiImportFileExWithProperties()}
     */
    final private Flag<AssimpProcessFlag> flags;
    /**
     * map from config property names to float values, used to generate property
     * stores
     */
    private Map<String, Float> floatProperties = new TreeMap<>();
    /**
     * map from config property names to integer values, used to generate
     * property stores
     */
    private Map<String, Integer> intProperties = new TreeMap<>();
    /**
     * map from config property names to 4x4 matrix values, used to generate
     * property stores
     */
    private Map<String, Matrix4f> matrixProperties = new TreeMap<>();
    // *************************************************************************
    // constructors

    /**
     * Instantiate a key based on a generic AssetKey.
     *
     * @param assetKey the AssetKey to use (not null, unaffected)
     */
    public LwjglAssetKey(AssetKey<?> assetKey) {
        this(assetKey.getPath());
    }

    /**
     * Instantiate a key with the default texture loader and post-processing
     * flags.
     *
     * @param assetPath the name of (path to) the asset (not null)
     */
    public LwjglAssetKey(String assetPath) {
        this(assetPath, defaultFlags);
    }

    /**
     * Instantiate a key with the specified specified texture loader,
     * post-processing flags, and global scale factor.
     *
     * @param assetPath the name of (path to) the asset (not null)
     * @param flags the desired post-processing flag values, ORed together
     * (default=0x942b)
     * @param globalScale the desired scale factor, effective only if
     * {@code GLOBAL_SCALE} is set in the post‑processing flags (default=1)
     */
    public LwjglAssetKey(String assetPath, Flag<AssimpProcessFlag> flags, float globalScale) {
        super(assetPath);
        this.flags = flags;
        floatProperties.put(Assimp.AI_CONFIG_GLOBAL_SCALE_FACTOR_KEY, globalScale);
    }

    /**
     * Instantiate a key with the specified texture loader and post-processing
     * flags.
     *
     * @param assetPath the name of (path to) the asset (not null)
     * @param flags the desired post-processing flags
     */
    public LwjglAssetKey(String assetPath, Flag<AssimpProcessFlag> flags) {
        super(assetPath);
        this.flags = flags;
        floatProperties.put(Assimp.AI_CONFIG_GLOBAL_SCALE_FACTOR_KEY, defaultGlobalScale);
    }

    // *************************************************************************
    // new methods exposed

    /**
     * Create and configure a collection of import properties to be passed to
     * {@code aiImportFileExWithProperties()}.
     *
     * @return a new instance (the caller should invoke
     * {@code aiReleasePropertyStore} on it)
     */
    AIPropertyStore createPropertyStore() {
        AIPropertyStore result = Assimp.aiCreatePropertyStore();

        for (Map.Entry<String, Float> entry : floatProperties.entrySet()) {
            String key = entry.getKey();
            float value = entry.getValue();
            Assimp.aiSetImportPropertyFloat(result, key, value);
        }

        for (Map.Entry<String, Integer> entry : intProperties.entrySet()) {
            String key = entry.getKey();
            int value = entry.getValue();
            Assimp.aiSetImportPropertyInteger(result, key, value);
        }

        for (Map.Entry<String, Matrix4f> entry : matrixProperties.entrySet()) {
            String key = entry.getKey();
            Matrix4f jmeMatrix = entry.getValue();
            AIMatrix4x4 aiMatrix = ConversionUtils.convertMatrix(jmeMatrix);
            Assimp.aiSetImportPropertyMatrix(result, key, aiMatrix);
        }

        return result;
    }

    /**
     * Return the float value of the specified import property, if any.
     *
     * @param name the name of the property (not {@code null})
     * @return the value, or {@code null} if no float value is set
     */
    public Float findFloatProperty(String name) {
        Float result = floatProperties.get(name);
        return result;
    }

    /**
     * Return the integer value of the specified import property, if any.
     *
     * @param name the name of the property (not {@code null})
     * @return the value, or {@code null} if no integer value is set
     */
    public Integer findIntegerProperty(String name) {
        Integer result = intProperties.get(name);
        return result;
    }

    /**
     * Return the matrix value of the specified import property, if any.
     *
     * @param name the name of the property (not {@code null})
     * @return a copy of the value, or {@code null} if no matrix value is set
     */
    public Matrix4f findMatrixProperty(String name) {
        Matrix4f alias = matrixProperties.get(name);
        Matrix4f result = (alias == null) ? null : alias.clone();

        return result;
    }

    /**
     * Return the post-processing flags to be passed to
     * {@code aiImportFileExWithProperties()}.
     *
     * @return flag values, ORed together
     */
    public int flags() {
        return flags.bits();
    }

    /**
     * Return the post-processing flags to be passed to
     * {@code aiImportFileExWithProperties()}.
     *
     * @return post-processing flags (not null)
     */
    public Flag<AssimpProcessFlag> getProcessFlags() {
        return flags;
    }

    /**
     * Sets a floating-point import property.
     *
     * @param name name of the property, e.g. {@link Assimp#AI_CONFIG_GLOBAL_SCALE_FACTOR_KEY}
     * @param value value of the property, or null to remove it
     */
    public void setFloatProperty(String name, Float value) {
        if (value == null) {
            floatProperties.remove(name);
        } else {
            floatProperties.put(name, value);
        }
    }

    /**
     * Sets an integer import property.
     *
     * @param name name of the property
     * @param value value of the property, or null to remove it
     */
    public void setIntegerProperty(String name, Integer value) {
        if (value == null) {
            intProperties.remove(name);
        } else {
            intProperties.put(name, value);
        }
    }

    /**
     * Sets a matrix import property.
     *
     * @param name name of the property
     * @param value value of the property (copied), or null to remove it
     */
    public void setMatrixProperty(String name, Matrix4f value) {
        if (value == null) {
            matrixProperties.remove(name);
        } else {
            matrixProperties.put(name, value.clone());
        }
    }

    /**
     * Return the scale factor for use with the {@code GLOBAL_SCALE}
     * post-processing flag.
     *
     * @return scale factor
     */
    public float getGlobalScale() {
        Float result
                = findFloatProperty(Assimp.AI_CONFIG_GLOBAL_SCALE_FACTOR_KEY);
        if (result == null) {
            result = defaultGlobalScale;
        }

        return result;
    }

    // *************************************************************************
    // ModelKey methods

    /**
     * Duplicate this key.
     *
     * @return a new instance (not null)
     */
    @Override
    public LwjglAssetKey clone() {
        LwjglAssetKey result = (LwjglAssetKey) super.clone();

        result.floatProperties = new TreeMap<String, Float>();
        result.floatProperties.putAll(floatProperties);

        result.intProperties = new TreeMap<String, Integer>();
        result.intProperties.putAll(intProperties);

        result.matrixProperties = new TreeMap<String, Matrix4f>();
        Set<Map.Entry<String, Matrix4f>> entrySet
                = matrixProperties.entrySet();
        for (Map.Entry<String, Matrix4f> entry : entrySet) {
            String key = entry.getKey();
            Matrix4f copy = entry.getValue().clone();
            result.matrixProperties.put(key, copy);
        }

        return result;
    }

    /**
     * Test for equivalence with another Object.
     *
     * @param other the object to compare to (may be null, unaffected)
     * @return true if the objects are equivalent, otherwise false
     */
    @Override
    public boolean equals(Object other) {
        boolean result;
        if (other == this) {
            result = true;
        } else if (other == null || getClass() != other.getClass()) {
            result = false;
        } else {
            LwjglAssetKey otherKey = (LwjglAssetKey) other;
            result = super.equals(otherKey)
                    && (flags() == otherKey.flags())
                    && floatProperties.equals(otherKey.floatProperties)
                    && intProperties.equals(otherKey.intProperties)
                    && matrixProperties.equals(otherKey.matrixProperties);
        }

        return result;
    }

    /**
     * Generate the hash code for the key.
     *
     * @return a 32-bit value for use in hashing
     */
    @Override
    public int hashCode() {
        int result = 5;
        result = 31 * result + super.hashCode();
        result = 31 * result + flags();
        result = 31 * result + floatProperties.hashCode();
        result = 31 * result + intProperties.hashCode();
        result = 31 * result + matrixProperties.hashCode();

        return result;
    }
}
