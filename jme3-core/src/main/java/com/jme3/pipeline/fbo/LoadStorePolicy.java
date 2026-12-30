package com.jme3.pipeline.fbo;

import com.jme3.image.GpuImage;

/**
 * What happens to the contents of a frame buffer's targets when rendering begins and ends.
 */
public class LoadStorePolicy {

    private GpuImage.Load colorLoad, depthLoad;
    private GpuImage.Store colorStore, depthStore;

    /**
     * Creates a load store policy.
     */
    public LoadStorePolicy() {
        this(GpuImage.Load.Clear, GpuImage.Load.Clear, GpuImage.Store.Store, GpuImage.Store.Store);
    }

    /**
     * Creates a policy.
     *
     * @param colorLoad load operation of color targets
     * @param depthLoad load operation of the depth/stencil target
     * @param colorStore store operation of color targets
     * @param depthStore store operation of the depth/stencil target
     */
    public LoadStorePolicy(GpuImage.Load colorLoad, GpuImage.Load depthLoad, GpuImage.Store colorStore, GpuImage.Store depthStore) {
        this.colorLoad = colorLoad;
        this.depthLoad = depthLoad;
        this.colorStore = colorStore;
        this.depthStore = depthStore;
    }

    /**
     * Returns the color load.
     *
     * @return color load
     */
    public GpuImage.Load getColorLoad() {
        return colorLoad;
    }

    /**
     * Sets the color load.
     *
     * @param colorLoad color load
     * @return this
     */
    public LoadStorePolicy setColorLoad(GpuImage.Load colorLoad) {
        this.colorLoad = colorLoad;
        return this;
    }

    /**
     * Returns the depth load.
     *
     * @return depth load
     */
    public GpuImage.Load getDepthLoad() {
        return depthLoad;
    }

    /**
     * Sets the depth load.
     *
     * @param depthLoad depth load
     * @return this
     */
    public LoadStorePolicy setDepthLoad(GpuImage.Load depthLoad) {
        this.depthLoad = depthLoad;
        return this;
    }

    /**
     * Returns the color store.
     *
     * @return color store
     */
    public GpuImage.Store getColorStore() {
        return colorStore;
    }

    /**
     * Sets the color store.
     *
     * @param colorStore color store
     * @return this
     */
    public LoadStorePolicy setColorStore(GpuImage.Store colorStore) {
        this.colorStore = colorStore;
        return this;
    }

    /**
     * Returns the depth store.
     *
     * @return depth store
     */
    public GpuImage.Store getDepthStore() {
        return depthStore;
    }

    /**
     * Sets the depth store.
     *
     * @param depthStore depth store
     * @return this
     */
    public LoadStorePolicy setDepthStore(GpuImage.Store depthStore) {
        this.depthStore = depthStore;
        return this;
    }

}
