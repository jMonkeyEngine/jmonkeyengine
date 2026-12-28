package com.jme3.pipeline.fbo;

import com.jme3.image.GpuImage;

public class LoadStorePolicy {

    private GpuImage.Load colorLoad, depthLoad;
    private GpuImage.Store colorStore, depthStore;

    public LoadStorePolicy() {
        this(GpuImage.Load.Clear, GpuImage.Load.Clear, GpuImage.Store.Store, GpuImage.Store.Store);
    }

    public LoadStorePolicy(GpuImage.Load colorLoad, GpuImage.Load depthLoad, GpuImage.Store colorStore, GpuImage.Store depthStore) {
        this.colorLoad = colorLoad;
        this.depthLoad = depthLoad;
        this.colorStore = colorStore;
        this.depthStore = depthStore;
    }

    public GpuImage.Load getColorLoad() {
        return colorLoad;
    }

    public LoadStorePolicy setColorLoad(GpuImage.Load colorLoad) {
        this.colorLoad = colorLoad;
        return this;
    }

    public GpuImage.Load getDepthLoad() {
        return depthLoad;
    }

    public LoadStorePolicy setDepthLoad(GpuImage.Load depthLoad) {
        this.depthLoad = depthLoad;
        return this;
    }

    public GpuImage.Store getColorStore() {
        return colorStore;
    }

    public LoadStorePolicy setColorStore(GpuImage.Store colorStore) {
        this.colorStore = colorStore;
        return this;
    }

    public GpuImage.Store getDepthStore() {
        return depthStore;
    }

    public LoadStorePolicy setDepthStore(GpuImage.Store depthStore) {
        this.depthStore = depthStore;
        return this;
    }

}
