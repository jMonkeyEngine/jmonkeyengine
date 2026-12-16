package com.jme3.asset;

import java.util.function.Consumer;

public interface Asset <T> {

    default T get() {
        return get(30_000);
    }

    T get(long millis);

    Asset<T> accept(Consumer<T> action);

    boolean isAvailable();

}
