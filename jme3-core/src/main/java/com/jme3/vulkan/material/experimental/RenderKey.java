package com.jme3.vulkan.material.experimental;

import com.jme3.scene.Mesh;
import com.jme3.vulkan.pipeline.SpecializationConstants;
import com.jme3.vulkan.shadergen.Shader;
import com.jme3.vulkan.shadergen.Specialization;
import com.jme3.vulkan.shadergen.SpecializationTarget;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * What a node needs to be drawn: the pipeline, including the values of the shader's
 * specialization constants, the mesh and its LOD. Nodes with equal keys are put in the same
 * {@link RenderBucket} and drawn together, e.g. with one instanced draw.
 * <p>
 * A key is built in two steps. While it is open, its {@link #getPipeline() pipeline key} may be
 * changed and its specialization constants {@link #specialize set}; constants not set keep
 * the default their shader declared, whatever values were given to the shader itself. Once
 * {@link #seal() sealed}, which the technique does before bucketing it, the constants are put in the
 * pipeline key and the key can no longer change, so it can be compared and hashed.
 * <p>
 * The {@link #getDescriptor() descriptor} holds what the draw's descriptor resources depend on,
 * such as textures, and keys the descriptor sets drawn with, so it is compared with
 * {@code equals} and should only tell apart what the descriptors depend on. Meshes are compared
 * by identity.
 */
public class RenderKey <D> implements SpecializationTarget {

    private final Shader shader;
    private final PipelineKey pipeline;
    private final D descriptor;
    private final Mesh mesh;
    private final int lod;
    // encoded value of each constant set, by constant id; null once sealed
    private Map<Integer, Integer> specialization = new HashMap<>();
    private int hash;

    /**
     * @param shader shader drawn with, which numbers its specialization constants
     * @param pipeline key of the pipeline to draw with, whose specialization is replaced by the
     *                 constants set on this key when it is sealed
     * @param descriptor key of the descriptor sets to draw with, holding what their resources
     *                   depend on; may be null, e.g. if they depend on nothing that differs
     *                   between draws
     * @param mesh mesh to draw
     * @param lod LOD of the mesh's index buffer to draw
     */
    public RenderKey(Shader shader, PipelineKey pipeline, D descriptor, Mesh mesh, int lod) {
        this.shader = Objects.requireNonNull(shader, "Shader cannot be null.");
        this.pipeline = Objects.requireNonNull(pipeline, "Pipeline key cannot be null.");
        this.descriptor = descriptor;
        this.mesh = Objects.requireNonNull(mesh, "Mesh cannot be null.");
        this.lod = lod;
    }

    /**
     * Gives {@code constant} the value {@code value} in the pipeline this key draws with. Does
     * nothing if the shader doesn't use the constant, since it can't affect the pipeline.
     *
     * @param constant specialization constant, or one it overrides or is overridden by
     * @param value value, as {@link SpecializationConstants#encode(String, Object) accepted} for the
     *              constant's type
     * @throws IllegalStateException if this key is sealed
     * @throws IllegalArgumentException if {@code value} doesn't suit the constant's type
     */
    @Override
    public void specialize(Specialization<?> constant, Object value) {
        checkOpen();
        int id = shader.getSpecializationId(constant);
        if (id >= 0) {
            specialization.put(id, SpecializationConstants.encode(constant.getValue().getType(), value));
        }
    }

    /**
     * Puts the constants set into the pipeline key and fixes this key, so it can be compared and
     * hashed. Does nothing if already sealed.
     */
    void seal() {
        if (specialization == null) {
            return;
        }
        pipeline.setSpecialization(SpecializationConstants.of(specialization));
        specialization = null;
        hash = 31 * (31 * (31 * pipeline.hashCode() + Objects.hashCode(descriptor)) + System.identityHashCode(mesh)) + lod;
    }

    /**
     * @return true if this key is sealed
     */
    public boolean isSealed() {
        return specialization == null;
    }

    private void checkOpen() {
        if (isSealed()) {
            throw new IllegalStateException("Render key is sealed.");
        }
    }

    private void checkSealed() {
        if (!isSealed()) {
            throw new IllegalStateException("Render key must be sealed to be compared or hashed.");
        }
    }

    /**
     * Gets the key of the pipeline to draw with. It may be changed while this key is open, e.g. to
     * set up a pass's render state, but must not be once it is sealed.
     *
     * @return pipeline key
     */
    public PipelineKey getPipeline() {
        return pipeline;
    }

    /**
     * Gets the key of the descriptor sets to draw with, which holds what their resources depend on.
     * Null is a key like any other: draws with null descriptors share descriptor sets.
     *
     * @return descriptor key, or null
     */
    public D getDescriptor() {
        return descriptor;
    }

    public Shader getShader() {
        return shader;
    }

    public Mesh getMesh() {
        return mesh;
    }

    public int getLod() {
        return lod;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        RenderKey k = (RenderKey)o;
        checkSealed();
        k.checkSealed();
        return hash == k.hash && lod == k.lod && mesh == k.mesh && shader == k.shader
                && pipeline.equals(k.pipeline) && Objects.equals(descriptor, k.descriptor);
    }

    @Override
    public int hashCode() {
        checkSealed();
        return hash;
    }

}
