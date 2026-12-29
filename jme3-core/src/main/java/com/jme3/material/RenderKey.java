package com.jme3.material;

import com.jme3.mesh.Mesh;
import com.jme3.descriptors.DescriptorSetKeys;
import com.jme3.shader.DescriptorGlobal;
import com.jme3.pipeline.SpecializationConstants;
import com.jme3.shader.Shader;
import com.jme3.shader.Specialization;
import com.jme3.shader.SpecializationTarget;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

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
 * What the draw's descriptor resources depend on, such as textures, is held in
 * {@link #addDescriptor descriptor parts}, each added to the descriptor set whose resources it
 * determines, at most one per class in each set. Each technique in a chain of subclasses can add a
 * part of its own, to a set of its own or to one its superclass fills too, without the others
 * knowing about it. The parts of a set together {@link #getDescriptor() key that set}, separately
 * from the other sets, so draws differing only in one set's parts share every other set. Each part
 * is compared with {@code equals} and should only tell apart what its set's resources depend on.
 * Meshes are compared by identity.
 */
public class RenderKey implements SpecializationTarget {

    private static final Logger logger = Logger.getLogger(RenderKey.class.getName());

    private final Shader shader;
    private final PipelineKey pipeline;
    // descriptor parts by set and class; copied into immutable maps when sealed, since descriptor
    // set caches keep each set's parts as a key across frames
    private Map<Integer, Map<Class<?>, Object>> parts = new HashMap<>();
    private SetKeys descriptors;
    private final Mesh mesh;
    private final int lod;
    // encoded value of each constant set, by constant id; null once sealed
    private Map<Integer, Integer> specialization = new HashMap<>();
    private int hash;

    /**
     * Creates an unsealed key.
     *
     * @param shader shader drawn with, which numbers its specialization constants
     * @param pipeline key of the pipeline to draw with, whose specialization is replaced by the
     *                 constants set on this key when it is sealed
     * @param mesh mesh to draw
     * @param lod LOD of the mesh's index buffer to draw
     */
    public RenderKey(Shader shader, PipelineKey pipeline, Mesh mesh, int lod) {
        this.shader = Objects.requireNonNull(shader, "Shader cannot be null.");
        this.pipeline = Objects.requireNonNull(pipeline, "Pipeline key cannot be null.");
        this.mesh = Objects.requireNonNull(mesh, "Mesh cannot be null.");
        this.lod = lod;
    }

    /**
     * Adds a part of the key of descriptor set {@code set}: an object holding what some of the
     * set's resources depend on, such as a technique's textures or an effect's pass. Each
     * technique of a chain of subclasses may add a part of its own class to any set, e.g. by
     * overriding {@code createRenderKey}, including a set its superclass adds parts to as well,
     * for globals it adds to that set, and read it back with {@link #getDescriptor(int, Class)}.
     * Draws whose parts of a set are all equal share that set; a set without parts is shared by
     * every draw, so it must only hold resources that are the same for every draw.
     *
     * @param set number of the descriptor set the part keys, e.g. a descriptor global's
     *            {@link DescriptorGlobal#getSet() set}
     * @param part descriptor part, compared with {@code equals}; replaces any part of its class
     *             in {@code set}
     * @return this key
     * @throws IllegalStateException if this key is sealed
     * @throws IllegalArgumentException if {@code set} is negative
     */
    public RenderKey addDescriptor(int set, Object part) {
        checkOpen();
        Objects.requireNonNull(part, "Descriptor part cannot be null.");
        if (set < 0) {
            throw new IllegalArgumentException("Descriptor set must be at least 0: " + set);
        }
        if (parts.computeIfAbsent(set, s -> new HashMap<>()).put(part.getClass(), part) != null) {
            logger.log(Level.WARNING, "Replacing descriptor part of {0} in set {1}.",
                    new Object[] {part.getClass().getName(), set});
        }
        return this;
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
        descriptors = new SetKeys(parts);
        parts = null;
        hash = 31 * (31 * (31 * pipeline.hashCode() + descriptors.hashCode()) + System.identityHashCode(mesh)) + lod;
    }

    /**
     * Tests whether the key is sealed.
     *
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
     * Returns the shader.
     *
     * @return shader
     */
    public Shader getShader() {
        return shader;
    }

    /**
     * Returns the mesh.
     *
     * @return mesh
     */
    public Mesh getMesh() {
        return mesh;
    }

    /**
     * Returns the LOD.
     *
     * @return LOD
     */
    public int getLod() {
        return lod;
    }

    /**
     * Gets the descriptor part of class {@code type} {@link #addDescriptor added} to set
     * {@code set}.
     *
     * @param set descriptor set number
     * @param type exact class of the part
     * @param <T> part type
     * @return the part, or null if none of {@code type} was added to {@code set}
     */
    public <T> T getDescriptor(int set, Class<T> type) {
        Map<Integer, Map<Class<?>, Object>> sets = isSealed() ? descriptors.sets : parts;
        return type.cast(sets.getOrDefault(set, Map.of()).get(type));
    }

    /**
     * Gets the key of the descriptor sets to draw with, which keys each set by its
     * {@link #addDescriptor descriptor parts} alone: the immutable map of its parts by class,
     * empty for a set without parts. Pass it to
     * {@link DescriptorGlobal#set(Object, Object) descriptor globals},
     * which assign to their set under the set's key, and to {@link Shader#bindDescriptors}. It
     * equals the descriptor key of another render key whose parts are all equal.
     *
     * @return immutable descriptor key
     * @throws IllegalStateException if this key is not sealed
     */
    public DescriptorSetKeys getDescriptor() {
        checkSealed();
        return descriptors;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        RenderKey k = (RenderKey)o;
        checkSealed();
        k.checkSealed();
        return hash == k.hash && lod == k.lod && mesh == k.mesh && shader == k.shader
                && pipeline.equals(k.pipeline) && descriptors.equals(k.descriptors);
    }

    @Override
    public int hashCode() {
        checkSealed();
        return hash;
    }

    /**
     * The parts of each set of a sealed key.
     */
    private static final class SetKeys implements DescriptorSetKeys {

        private final Map<Integer, Map<Class<?>, Object>> sets;

        private SetKeys(Map<Integer, Map<Class<?>, Object>> parts) {
            Map<Integer, Map<Class<?>, Object>> copy = new HashMap<>();
            for (Map.Entry<Integer, Map<Class<?>, Object>> e : parts.entrySet()) {
                copy.put(e.getKey(), Map.copyOf(e.getValue()));
            }
            sets = Map.copyOf(copy);
        }

        @Override
        public Object forSet(int set) {
            return sets.getOrDefault(set, Map.of());
        }

        @Override
        public boolean equals(Object o) {
            return this == o || o instanceof SetKeys && sets.equals(((SetKeys)o).sets);
        }

        @Override
        public int hashCode() {
            return sets.hashCode();
        }

    }

}
