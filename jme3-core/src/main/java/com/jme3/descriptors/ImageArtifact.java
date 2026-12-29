package com.jme3.descriptors;

import com.jme3.image.GpuImage;

import java.util.Objects;

/**
 * Snapshot of an image view, sampler, and layout bound to an image descriptor.
 */
public final class ImageArtifact {

    private final long view, sampler;
    private final GpuImage.Layout layout;

    /**
     * Creates an artifact.
     *
     * @param view native image view handle
     * @param sampler native sampler handle
     * @param layout image layout
     */
    public ImageArtifact(long view, long sampler, GpuImage.Layout layout) {
        this.view = view;
        this.sampler = sampler;
        this.layout = layout;
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;
        ImageArtifact that = (ImageArtifact) o;
        return view == that.view && sampler == that.sampler && layout == that.layout;
    }

    @Override
    public int hashCode() {
        return Objects.hash(view, sampler, layout);
    }

    /**
     * Returns the view.
     *
     * @return view
     */
    public long getView() {
        return view;
    }

    /**
     * Returns the sampler.
     *
     * @return sampler
     */
    public long getSampler() {
        return sampler;
    }

    /**
     * Returns the layout.
     *
     * @return layout
     */
    public GpuImage.Layout getLayout() {
        return layout;
    }

}
