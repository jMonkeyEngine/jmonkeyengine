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

import com.jme3.asset.plugins.ClasspathLocator;
import com.jme3.audio.plugins.OGGLoader;
import com.jme3.audio.plugins.WAVLoader;
import com.jme3.util.clone.JmeCloneable;

import java.io.IOException;
import java.io.InputStream;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import java.util.logging.Logger;

/**
 * <code>AssetManager</code> is the primary method for managing and loading
 * assets inside jME.
 *
 * @author Kirill Vainer
 */
public class DesktopAssetManager implements AssetManager {

    private static final Logger logger = Logger.getLogger(DesktopAssetManager.class.getName());

    private static final AtomicInteger THREAD_COUNT = new AtomicInteger();

    // daemon threads, so idle loader threads don't keep the application alive after it ends
    private final ExecutorService threads = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "jME asset loader " + THREAD_COUNT.incrementAndGet());
        t.setDaemon(true);
        return t;
    });
    private final ThreadLocal<LoadingContext> context = ThreadLocal.withInitial(LoadingContext::new);
    private final Map<AssetKey, CompletableFuture<Object>> inProgress = new ConcurrentHashMap<>();
    private final List<Supplier<AssetLocator>> locators = new CopyOnWriteArrayList<>();
    private final Map<String, Supplier<AssetLoader>> loaders = new ConcurrentHashMap<>();
    private final Map<AssetKey, Object> cache = new ConcurrentHashMap<>();

    /**
     * Creates an asset manager that locates assets on the classpath.
     */
    public DesktopAssetManager() {
        registerLocator(ClasspathLocator::new);
        registerLoader(WAVLoader::new, "wav");
        registerLoader(OGGLoader::new, "ogg");
    }

    @Override
    public void registerLoader(Supplier<AssetLoader> supplier, String... extensions) {
        for (String e : extensions) {
            if (loaders.put(e, supplier) != null) {
                logger.info("Replacing asset loader for extension: " + e);
            }
        }
    }

    @Override
    public void registerLocator(Supplier<AssetLocator> supplier) {
        locators.add(supplier);
    }

    @SuppressWarnings("unchecked")
    @Override
    public <T> CompletableFuture<T> loadImmutableAsync(AssetKey<T> key) {
        // The canonical object is safe to share: mutable requests never receive it directly.
        Object cached = cache.get(key);
        if (cached != null) return CompletableFuture.completedFuture((T)cached);
        return (CompletableFuture<T>)loadShared(key);
    }

    @SuppressWarnings("unchecked")
    @Override
    public <T> CompletableFuture<T> loadMutableAsync(AssetKey<T> key, boolean cacheLoadedResult) {
        // Every mutable request gets its own future and its own object; never the shared canonical object.
        Object cached = cache.get(key);
        CompletableFuture<Object> future;
        if (cached != null) {
            future = CompletableFuture.supplyAsync(() -> copyOrLoadPrivate(key, cached), threads);
        } else if (cacheLoadedResult) {
            future = loadShared(key).thenApplyAsync(obj -> copyOrLoadPrivate(key, obj), threads);
        } else {
            future = CompletableFuture.supplyAsync(() -> context.get().loadFromDisk(key), threads);
        }
        return (CompletableFuture<T>)future;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T loadFromStream(AssetKey<T> key, InputStream stream) throws IOException {
        AssetInfo info = new AssetInfo(this, key) {
            @Override
            public InputStream openStream() {
                return stream;
            }
        };
        return (T) context.get().getLoader(key.getExtension()).load(info);
    }

    @Override
    public AssetInfo locate(AssetKey<?> key) {
        return context.get().locate(key);
    }

    @SuppressWarnings("unchecked")
    @Override
    public <T> Optional<T> forget(AssetKey<T> key) {
        Object[] removed = new Object[1];
        // Locks the key's entry in inProgress, making this atomic with respect to a shared load
        // publishing its result (see loadShared). Removing the in-progress future tells that load
        // not to cache its result; callers already waiting on it still receive the object.
        inProgress.compute(key, (k, f) -> {
            removed[0] = cache.remove(k);
            return null;
        });
        return Optional.ofNullable((T)removed[0]);
    }

    /**
     * Loads the canonical (cached) instance of the asset, sharing one in-progress
     * load among concurrent callers. The result must never be handed to a mutable request.
     */
    private CompletableFuture<Object> loadShared(AssetKey<?> key) {
        CompletableFuture<Object> future = new CompletableFuture<>();
        CompletableFuture<Object> existing = inProgress.putIfAbsent(key, future);
        if (existing != null) return existing;
        try {
            threads.execute(() -> {
                try {
                    Object cached = cache.get(key); // a load may have finished between the caller's check and now
                    if (cached == null) {
                        Object loaded = context.get().loadFromDisk(key);
                        // Publish atomically with respect to forgetAsset(): only cache the result if this
                        // load is still the registered one, i.e. the asset was not forgotten meanwhile.
                        inProgress.computeIfPresent(key, (k, f) -> {
                            if (f != future) return f;
                            if (cache.put(k, loaded) != null) {
                                logger.severe("Immutable asset loaded from disk evicted cached asset.");
                            }
                            return null;
                        });
                        cached = loaded;
                    }
                    inProgress.remove(key, future);
                    future.complete(cached);
                } catch (Throwable t) {
                    inProgress.remove(key, future);
                    future.completeExceptionally(t);
                }
            });
        } catch (RejectedExecutionException e) {
            inProgress.remove(key, future);
            future.completeExceptionally(e);
        }
        return future;
    }

    private Object copyOrLoadPrivate(AssetKey<?> key, Object shared) {
        Object copy = copyOf(shared);
        if (copy != null) return copy;
        logger.warning("Unable to copy cached asset for mutable request. Loading asset from disk.");
        return context.get().loadFromDisk(key);
    }

    private static Object copyOf(Object obj) {
        return obj instanceof JmeCloneable ? ((JmeCloneable) obj).jmeClone() : null;
    }

    private class LoadingContext {

        private final List<AssetLocator> localLocators = new ArrayList<>();
        private final Map<String, AssetLoader> localLoaders = new HashMap<>();

        public Object loadFromDisk(AssetKey<?> key) {
            try {
                return getLoader(key.getExtension()).load(locate(key));
            } catch (IOException e) {
                throw new RuntimeException("Failed to load located asset: " + key, e);
            }
        }

        private AssetInfo locate(AssetKey<?> key) {
            for (AssetLocator l : localLocators) {
                AssetInfo i = l.locate(key);
                if (i != null) return attach(i);
            }
            if (localLocators.size() < locators.size()) {
                for (ListIterator<Supplier<AssetLocator>> it = locators.listIterator(localLocators.size()); it.hasNext();) {
                    AssetLocator l = it.next().get();
                    localLocators.add(l);
                    AssetInfo i = l.locate(key);
                    if (i != null) return attach(i);
                }
            }
            throw new AssetNotFoundException(key.getPath());
        }

        /**
         * Gives loaders access to this manager through the located info, for loading the
         * assets an asset depends on.
         */
        private AssetInfo attach(AssetInfo info) {
            if (info.manager == null) {
                info.manager = DesktopAssetManager.this;
            }
            return info;
        }

        private AssetLoader getLoader(String extension) {
            AssetLoader l = localLoaders.get(extension);
            if (l != null) return l;
            Supplier<AssetLoader> sup = loaders.get(extension);
            if (sup != null) {
                l = sup.get();
                localLoaders.put(extension, l);
                return l;
            }
            throw new AssetLoadException("No asset loader registered for extension: " + extension);
        }

    }

}
