package com.jme3.asset;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;

public class FutureAsset<T> implements Asset<T> {

    private final CompletableFuture<T> future;

    public FutureAsset(CompletableFuture<T> future) {
        this.future = future;
    }

    @Override
    public T get(long millis) {
        try {
            return future.get(millis, TimeUnit.MILLISECONDS);
        } catch (InterruptedException | ExecutionException | TimeoutException e) {
            throw new RuntimeException("Failed to retrieve asset.", e);
        }
    }

    @Override
    public Asset<T> accept(Consumer<T> action) {
        future.thenAccept(action);
        return this;
    }

    @Override
    public boolean isAvailable() {
        return future.isDone();
    }

}
