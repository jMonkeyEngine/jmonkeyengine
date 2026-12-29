package com.jme3.pipeline.graphics;

import com.jme3.material.PipelineKey;
import com.jme3.pipeline.CompareOp;
import com.jme3.pipeline.graphics.StencilTest;

import java.util.Objects;

/**
 * Groups the render-state parameters that determine how a draw interacts with the depth
 * buffer: whether depth testing/writing is enabled, which comparison rejects a fragment, and
 * whether a depth bias is applied (not the bias value itself - that's dynamic state, see
 * {@link PipelineKey}). Mirrors {@link ColorBlendAttachment}
 * and {@link StencilTest} in bundling several related pipeline-identity fields into one value.
 */
public class DepthTest {

    private boolean testEnabled = true;
    private boolean writeEnabled = true;
    private CompareOp compareOp = CompareOp.LessOrEqual;
    private boolean biasEnabled = false;

    /**
     * Creates a depth test.
     */
    public DepthTest() {}

    /**
     * Creates a depth test.
     *
     * @param testEnabled true to test depth
     * @param writeEnabled true to write depth
     * @param compareOp comparison of the depth test
     * @param biasEnabled true to apply depth bias
     */
    public DepthTest(boolean testEnabled, boolean writeEnabled, CompareOp compareOp, boolean biasEnabled) {
        this.testEnabled = testEnabled;
        this.writeEnabled = writeEnabled;
        this.compareOp = compareOp;
        this.biasEnabled = biasEnabled;
    }

    /**
     * Sets the test enabled.
     *
     * @param testEnabled test enabled
     */
    public void setTestEnabled(boolean testEnabled) {
        this.testEnabled = testEnabled;
    }

    /**
     * Sets the write enabled.
     *
     * @param writeEnabled write enabled
     */
    public void setWriteEnabled(boolean writeEnabled) {
        this.writeEnabled = writeEnabled;
    }

    /**
     * Sets the compare op.
     *
     * @param compareOp compare op
     */
    public void setCompareOp(CompareOp compareOp) {
        this.compareOp = compareOp;
    }

    /**
     * Sets the bias enabled.
     *
     * @param biasEnabled bias enabled
     */
    public void setBiasEnabled(boolean biasEnabled) {
        this.biasEnabled = biasEnabled;
    }

    /**
     * Tests whether this is test enabled.
     *
     * @return true if test enabled
     */
    public boolean isTestEnabled() {
        return testEnabled;
    }

    /**
     * Tests whether this is write enabled.
     *
     * @return true if write enabled
     */
    public boolean isWriteEnabled() {
        return writeEnabled;
    }

    /**
     * Returns the compare op.
     *
     * @return compare op
     */
    public CompareOp getCompareOp() {
        return compareOp;
    }

    /**
     * Tests whether this is bias enabled.
     *
     * @return true if bias enabled
     */
    public boolean isBiasEnabled() {
        return biasEnabled;
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;
        DepthTest that = (DepthTest)o;
        return testEnabled == that.testEnabled
                && writeEnabled == that.writeEnabled
                && biasEnabled == that.biasEnabled
                && compareOp == that.compareOp;
    }

    @Override
    public int hashCode() {
        return Objects.hash(testEnabled, writeEnabled, compareOp, biasEnabled);
    }

}
