package com.jme3.anim;

/**
 * Weights of a set of morph targets, one per target, as animated by a {@link MorphTrack} and
 * applied by a {@link MorphControl}. The weights are plain data, not tied to any node or mesh.
 * <p>
 * Each change increments the {@link #getVersion() version}, which is how a control detects that
 * the weights must be written again. Write through {@link #set(int, float)} or
 * {@link #set(float[])}, or call {@link #markChanged()} after modifying {@link #getWeights()}.
 */
public class MorphWeights {

    private final float[] weights;
    private int version = 0;

    /**
     * Creates zero weights.
     *
     * @param count number of morph targets (&ge;0)
     */
    public MorphWeights(int count) {
        weights = new float[count];
    }

    /**
     * Creates weights from an array.
     *
     * @param weights initial weights, one per morph target (copied)
     */
    public MorphWeights(float[] weights) {
        this.weights = weights.clone();
    }

    /**
     * Returns the number of morph targets.
     *
     * @return number of morph targets
     */
    public int getCount() {
        return weights.length;
    }

    /**
     * Returns a weight.
     *
     * @param i morph target index
     * @return weight of target {@code i}
     */
    public float get(int i) {
        return weights[i];
    }

    /**
     * Sets a weight.
     *
     * @param i morph target index
     * @param weight new weight of target {@code i}
     */
    public void set(int i, float weight) {
        weights[i] = weight;
        version++;
    }

    /**
     * Sets every weight.
     *
     * @param weights new weights, at least one per morph target (copied)
     */
    public void set(float[] weights) {
        System.arraycopy(weights, 0, this.weights, 0, this.weights.length);
        version++;
    }

    /**
     * Gets the weights array itself. Call {@link #markChanged()} after modifying it.
     *
     * @return the live weights array
     */
    public float[] getWeights() {
        return weights;
    }

    /**
     * Records that {@link #getWeights()} was modified directly.
     */
    public void markChanged() {
        version++;
    }

    /**
     * Returns the version.
     *
     * @return a number that changes whenever the weights change
     */
    public int getVersion() {
        return version;
    }

}
