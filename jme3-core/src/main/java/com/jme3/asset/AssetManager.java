/*
 * Copyright (c) 2009-2021 jMonkeyEngine
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are
 * met:
 *
 * * Redistributions of source code must retain the above copyright
 *   notice, this list of conditions and the following disclaimer.
 *
 * * Redistributions in binary form must reproduce the above copyright
 *   notice, this list of conditions and the following disclaimer in the
 *   documentation and/or other materials provided with the distribution.
 *
 * * Neither the name of 'jMonkeyEngine' nor the names of its contributors
 *   may be used to endorse or promote products derived from this software
 *   without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS
 * "AS IS" AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED
 * TO, THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR
 * PURPOSE ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR
 * CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL,
 * EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO,
 * PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR
 * PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF
 * LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING
 * NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.jme3.asset;

import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * Locates, loads and caches assets.
 * <p>
 * An asset is identified by an {@link AssetKey}. To load it, the manager asks its registered
 * {@link AssetLocator}s to find the asset's data, then passes that data to the
 * {@link AssetLoader} registered for the key's {@link AssetKey#getExtension() extension}.
 * <p>
 * Assets are requested in one of two ways, and the method chosen fully states whether the
 * caller intends to modify the result:
 * <ul>
 *     <li>{@link #loadImmutableAsync(AssetKey)} returns a shared instance that the caller must
 *     not modify.</li>
 *     <li>{@link #loadMutableAsync(AssetKey, boolean)} returns an instance that belongs to the
 *     caller alone and may be freely modified.</li>
 * </ul>
 * Loading is asynchronous: both methods return an {@link CompletableFuture} immediately, which provides the
 * loaded object once it is ready. A failure to locate or load the asset is reported when the
 * object is retrieved from the {@code CompletableFuture}.
 */
public interface AssetManager {

    /**
     * Registers a loader for the given file extensions. If a loader is already registered for
     * an extension, it is replaced.
     * <p>
     * The supplier may be called more than once, for example once per loading thread, so it
     * should return a new loader each time. A loader instance is not used by more than one
     * thread at a time, so it does not need to be thread-safe.
     *
     * @param supplier creates instances of the loader
     * @param extensions the extensions the loader handles, without the leading dot (e.g.
     * {@code "png"}), matched exactly against {@link AssetKey#getExtension()}
     */
    void registerLoader(Supplier<AssetLoader> supplier, String... extensions);

    /**
     * Registers a locator. Locators are asked to find an asset in the order they were
     * registered, and the first one that finds it is used.
     * <p>
     * The supplier may be called more than once, for example once per loading thread, so it
     * should return a new locator each time. A locator instance is not used by more than one
     * thread at a time, so it does not need to be thread-safe.
     *
     * @param supplier creates instances of the locator
     */
    void registerLocator(Supplier<AssetLocator> supplier);

    /**
     * Loads an asset for read-only use.
     * <p>
     * All immutable requests for the same key share a single instance, which is cached. The
     * asset is read from its source only if it is not already cached or being loaded. The
     * caller must not modify the returned object, since any change would be seen by every other
     * user of the asset and by later loads of the same key.
     *
     * @param key the key of the asset to load
     * @return an {@code Asset} that provides the shared instance once it is loaded
     * @param <T> the asset type
     * @see #loadMutableAsync(AssetKey, boolean)
     */
    <T> CompletableFuture<T> loadImmutableAsync(AssetKey<T> key);

    /**
     * Loads an asset for read-only use, waiting for it.
     *
     * @param key the key of the asset to load
     * @param <T> the asset type
     * @return the shared instance
     */
    default <T> T loadImmutable(AssetKey<T> key) {
        return loadImmutableAsync(key).join();
    }

    /**
     * Loads an asset that the caller may modify.
     * <p>
     * Every call returns a separate instance that is never given to any other request, so
     * changes to it do not affect any other user of the asset. If the asset is cached (or
     * {@code cacheLoadedResult} is true), the instance is a copy of the cached asset, made with
     * {@link com.jme3.util.clone.JmeCloneable#jmeClone()}. If the asset cannot be copied, it is
     * read from its source again instead.
     *
     * @param key the key of the asset to load
     * @param cacheLoadedResult if the asset is not already cached, whether to cache it, so later
     * requests can copy it instead of reading it again. The cached instance is the one shared
     * by {@link #loadImmutableAsync(AssetKey)}; the caller receives a copy of it.
     * @return an {@code Asset} that provides the caller's own instance once it is loaded
     * @param <T> the asset type
     * @see #loadImmutableAsync(AssetKey)
     */
    <T> CompletableFuture<T> loadMutableAsync(AssetKey<T> key, boolean cacheLoadedResult);

    /**
     * Loads an asset that the caller may modify, caching it if it is not already cached.
     * Equivalent to {@code loadMutableAsset(key, true)}.
     *
     * @param key the key of the asset to load
     * @return an {@code Asset} that provides the caller's own instance once it is loaded
     * @param <T> the asset type
     * @see #loadMutableAsync(AssetKey, boolean)
     */
    default <T> CompletableFuture<T> loadMutableAsync(AssetKey<T> key) {
        return loadMutableAsync(key, true);
    }

    /**
     * Loads an asset that the caller may modify, waiting for it.
     *
     * @param key the key of the asset to load
     * @param cacheLoadedResult true to cache the asset if not already cached
     * @param <T> the asset type
     * @return the caller's own instance
     */
    default <T> T loadMutable(AssetKey<T> key, boolean cacheLoadedResult) {
        return loadMutableAsync(key, cacheLoadedResult).join();
    }

    /**
     * Loads an asset that the caller may modify, caching it, waiting for it.
     *
     * @param key the key of the asset to load
     * @param <T> the asset type
     * @return the caller's own instance
     */
    default <T> T loadMutable(AssetKey<T> key) {
        return loadMutableAsync(key, true).join();
    }

    /**
     * Locates an asset with the registered locators.
     *
     * @param key identifies the asset
     * @return located asset, or null if not found
     */
    AssetInfo locate(AssetKey<?> key);

    /**
     * Loads an asset from {@code stream} instead of locating it, with the loader registered for
     * the extension of {@code key}. Useful for data embedded in another asset, such as images
     * inside a model file. The asset is loaded on the calling thread and is not cached.
     *
     * @param key key describing the asset; its path selects the loader by extension, and is
     *            otherwise only used for messages and relative paths
     * @param stream data of the asset, which the loader reads and closes
     * @return the loaded asset
     * @param <T> the asset type
     * @throws IOException if the loader fails to read the asset
     * @throws AssetLoadException if no loader is registered for the extension
     */
    <T> T loadFromStream(AssetKey<T> key, InputStream stream) throws IOException;

    /**
     * Removes the cached asset for {@code key}, so the next load of that key reads it from
     * its source again.
     * <p>
     * If a load of {@code key} is in progress when this is called, its result is not cached.
     * Requests already waiting on that load still receive the asset.
     * <p>
     * The returned object is the shared instance given out by {@link #loadImmutableAsync(AssetKey)},
     * and it may still be in use by anything that loaded it that way. Do not modify it, or release
     * its native or GPU resources, unless you know nothing else still references it. Objects
     * returned by {@link #loadMutableAsync(AssetKey, boolean)} are separate copies and are
     * unaffected by this method.
     *
     * @param key the key of the asset to forget
     * @return the asset that was cached for {@code key}, or an empty {@code Optional} if none was
     * @param <T> the asset type
     */
    <T> Optional<T> forget(AssetKey<T> key);

}
