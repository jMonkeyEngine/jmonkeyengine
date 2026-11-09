package com.jme3.vulkan.pipeline.framebuffer;

import com.jme3.vulkan.images.newimage.EngineImage;

public class LoadStorePolicy {

    private EngineImage.Load colorLoad, depthLoad;
    private EngineImage.Store colorStore, depthStore;

    public LoadStorePolicy() {
        this(EngineImage.Load.Clear, EngineImage.Load.Clear, EngineImage.Store.Store, EngineImage.Store.Store);
    }

    public LoadStorePolicy(EngineImage.Load colorLoad, EngineImage.Load depthLoad, EngineImage.Store colorStore, EngineImage.Store depthStore) {
        this.colorLoad = colorLoad;
        this.depthLoad = depthLoad;
        this.colorStore = colorStore;
        this.depthStore = depthStore;
    }

    public EngineImage.Load getColorLoad() {
        return colorLoad;
    }

    public LoadStorePolicy setColorLoad(EngineImage.Load colorLoad) {
        this.colorLoad = colorLoad;
        return this;
    }

    public EngineImage.Load getDepthLoad() {
        return depthLoad;
    }

    public LoadStorePolicy setDepthLoad(EngineImage.Load depthLoad) {
        this.depthLoad = depthLoad;
        return this;
    }

    public EngineImage.Store getColorStore() {
        return colorStore;
    }

    public LoadStorePolicy setColorStore(EngineImage.Store colorStore) {
        this.colorStore = colorStore;
        return this;
    }

    public EngineImage.Store getDepthStore() {
        return depthStore;
    }

    public LoadStorePolicy setDepthStore(EngineImage.Store depthStore) {
        this.depthStore = depthStore;
        return this;
    }

}
