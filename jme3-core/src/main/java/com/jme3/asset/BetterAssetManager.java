package com.jme3.asset;

import com.jme3.util.clone.JmeCloneable;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Supplier;
import java.util.logging.Logger;

public class BetterAssetManager implements AssetManager {

    private static final Logger logger = Logger.getLogger(BetterAssetManager.class.getName());

    private final ExecutorService threads = Executors.newCachedThreadPool();
    private final ThreadLocal<LoadingContext> context = ThreadLocal.withInitial(LoadingContext::new);
    private final Map<AssetKey, CompletableFuture<Object>> inProgress = new ConcurrentHashMap<>();
    private final List<Supplier<AssetLocator>> locators = new CopyOnWriteArrayList<>();
    private final Map<String, Supplier<AssetLoader>> loaders = new ConcurrentHashMap<>();
    private final Map<AssetKey, Object> cache = new ConcurrentHashMap<>();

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
    public <T> Asset<T> loadImmutableAsset(AssetKey<T> key) {
        // The canonical object is safe to share: mutable requests never receive it directly.
        Object cached = cache.get(key);
        if (cached != null) return new LoadedAsset<>((T)cached);
        return new FutureAsset<>((CompletableFuture<T>)loadShared(key));
    }

    @SuppressWarnings("unchecked")
    @Override
    public <T> Asset<T> loadMutableAsset(AssetKey<T> key, boolean cacheLoadedResult) {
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
        return new FutureAsset<>((CompletableFuture<T>)future);
    }

    /**
     * Loads the canonical (cached) instance of the asset, sharing one in-progress
     * load among concurrent callers. The result must never be handed to a mutable request.
     */
    private CompletableFuture<Object> loadShared(AssetKey<?> key) {
        return inProgress.computeIfAbsent(key, k -> CompletableFuture.supplyAsync(() -> {
            try {
                Object cached = cache.get(k); // a load may have finished between the caller's check and now
                if (cached != null) return cached;
                Object loaded = context.get().loadFromDisk(k);
                if (cache.put(k, loaded) != null) {
                    logger.severe("Immutable asset loaded from disk evicted cached asset.");
                }
                return loaded;
            } finally {
                // blocks until computeIfAbsent has inserted this future, so it is always removed
                inProgress.remove(k);
            }
        }, threads));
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

        public AssetInfo locate(AssetKey<?> key) {
            for (AssetLocator l : localLocators) {
                AssetInfo i = l.locate(key);
                if (i != null) return i;
            }
            if (localLoaders.size() < locators.size()) {
                for (ListIterator<Supplier<AssetLocator>> it = locators.listIterator(localLoaders.size()); it.hasNext();) {
                    AssetLocator l = it.next().get();
                    localLocators.add(l);
                    AssetInfo i = l.locate(key);
                    if (i != null) return i;
                }
            }
            throw new AssetNotFoundException(key.getPath());
        }

        public AssetLoader getLoader(String extension) {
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
