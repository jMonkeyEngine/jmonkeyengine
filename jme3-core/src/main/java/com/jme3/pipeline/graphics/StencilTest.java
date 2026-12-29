package com.jme3.pipeline.graphics;

import com.jme3.pipeline.StencilOp;
import com.jme3.pipeline.CompareOp;

import java.util.Objects;

/**
 * Stencil test state of a graphics pipeline, with separate operations for front and back faces.
 */
public class StencilTest {

    // todo: these defaults are complete balderdash
    private boolean stencilTestEnabled = false;
    private CompareOp frontStencilCompareOp = CompareOp.Always;
    private StencilOp frontStencilFailOp = StencilOp.DecrementClamped;
    private StencilOp frontStencilDepthFailOp = StencilOp.DecrementClamped;
    private StencilOp frontStencilPassOp = StencilOp.DecrementClamped;
    private CompareOp backStencilCompareOp = CompareOp.Always;
    private StencilOp backStencilFailOp = StencilOp.DecrementClamped;
    private StencilOp backStencilDepthFailOp = StencilOp.DecrementClamped;
    private StencilOp backStencilPassOp = StencilOp.DecrementClamped;

    /**
     * Tests whether this is stencil test enabled.
     *
     * @return true if stencil test enabled
     */
    public boolean isStencilTestEnabled() {
        return stencilTestEnabled;
    }

    /**
     * Sets the stencil test enabled.
     *
     * @param stencilTestEnabled stencil test enabled
     */
    public void setStencilTestEnabled(boolean stencilTestEnabled) {
        this.stencilTestEnabled = stencilTestEnabled;
    }

    /**
     * Returns the front stencil compare op.
     *
     * @return front stencil compare op
     */
    public CompareOp getFrontStencilCompareOp() {
        return frontStencilCompareOp;
    }

    /**
     * Sets the front stencil compare op.
     *
     * @param frontStencilCompareOp front stencil compare op
     */
    public void setFrontStencilCompareOp(CompareOp frontStencilCompareOp) {
        this.frontStencilCompareOp = frontStencilCompareOp;
    }

    /**
     * Returns the front stencil fail op.
     *
     * @return front stencil fail op
     */
    public StencilOp getFrontStencilFailOp() {
        return frontStencilFailOp;
    }

    /**
     * Sets the front stencil fail op.
     *
     * @param frontStencilFailOp front stencil fail op
     */
    public void setFrontStencilFailOp(StencilOp frontStencilFailOp) {
        this.frontStencilFailOp = frontStencilFailOp;
    }

    /**
     * Returns the front stencil depth fail op.
     *
     * @return front stencil depth fail op
     */
    public StencilOp getFrontStencilDepthFailOp() {
        return frontStencilDepthFailOp;
    }

    /**
     * Sets the front stencil depth fail op.
     *
     * @param frontStencilDepthFailOp front stencil depth fail op
     */
    public void setFrontStencilDepthFailOp(StencilOp frontStencilDepthFailOp) {
        this.frontStencilDepthFailOp = frontStencilDepthFailOp;
    }

    /**
     * Returns the front stencil pass op.
     *
     * @return front stencil pass op
     */
    public StencilOp getFrontStencilPassOp() {
        return frontStencilPassOp;
    }

    /**
     * Sets the front stencil pass op.
     *
     * @param frontStencilPassOp front stencil pass op
     */
    public void setFrontStencilPassOp(StencilOp frontStencilPassOp) {
        this.frontStencilPassOp = frontStencilPassOp;
    }

    /**
     * Returns the back stencil compare op.
     *
     * @return back stencil compare op
     */
    public CompareOp getBackStencilCompareOp() {
        return backStencilCompareOp;
    }

    /**
     * Sets the back stencil compare op.
     *
     * @param backStencilCompareOp back stencil compare op
     */
    public void setBackStencilCompareOp(CompareOp backStencilCompareOp) {
        this.backStencilCompareOp = backStencilCompareOp;
    }

    /**
     * Returns the back stencil fail op.
     *
     * @return back stencil fail op
     */
    public StencilOp getBackStencilFailOp() {
        return backStencilFailOp;
    }

    /**
     * Sets the back stencil fail op.
     *
     * @param backStencilFailOp back stencil fail op
     */
    public void setBackStencilFailOp(StencilOp backStencilFailOp) {
        this.backStencilFailOp = backStencilFailOp;
    }

    /**
     * Returns the back stencil depth fail op.
     *
     * @return back stencil depth fail op
     */
    public StencilOp getBackStencilDepthFailOp() {
        return backStencilDepthFailOp;
    }

    /**
     * Sets the back stencil depth fail op.
     *
     * @param backStencilDepthFailOp back stencil depth fail op
     */
    public void setBackStencilDepthFailOp(StencilOp backStencilDepthFailOp) {
        this.backStencilDepthFailOp = backStencilDepthFailOp;
    }

    /**
     * Returns the back stencil pass op.
     *
     * @return back stencil pass op
     */
    public StencilOp getBackStencilPassOp() {
        return backStencilPassOp;
    }

    /**
     * Sets the back stencil pass op.
     *
     * @param backStencilPassOp back stencil pass op
     */
    public void setBackStencilPassOp(StencilOp backStencilPassOp) {
        this.backStencilPassOp = backStencilPassOp;
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;
        StencilTest that = (StencilTest) o;
        return stencilTestEnabled == that.stencilTestEnabled
                && frontStencilCompareOp == that.frontStencilCompareOp
                && frontStencilFailOp == that.frontStencilFailOp
                && frontStencilDepthFailOp == that.frontStencilDepthFailOp
                && frontStencilPassOp == that.frontStencilPassOp
                && backStencilCompareOp == that.backStencilCompareOp
                && backStencilFailOp == that.backStencilFailOp
                && backStencilDepthFailOp == that.backStencilDepthFailOp
                && backStencilPassOp == that.backStencilPassOp;
    }

    @Override
    public int hashCode() {
        return Objects.hash(stencilTestEnabled, frontStencilCompareOp, frontStencilFailOp, frontStencilDepthFailOp,
                frontStencilPassOp, backStencilCompareOp, backStencilFailOp, backStencilDepthFailOp, backStencilPassOp);
    }

}
