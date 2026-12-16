package com.jme3.asset;

import java.util.function.Consumer;

public class LoadedAsset <T> implements Asset<T> {

    private final T asset;

    public LoadedAsset(T asset) {
        this.asset = asset;
    }

    @Override
    public T get(long millis) {
        return asset;
    }

    @Override
    public Asset<T> accept(Consumer<T> action) {
        action.accept(asset);
        return this;
    }

    @Override
    public boolean isAvailable() {
        return true;
    }

}
