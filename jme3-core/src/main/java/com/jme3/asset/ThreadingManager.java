/*
 * Copyright (c) 2009-2020 jMonkeyEngine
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

import java.util.concurrent.*;

/**
 * <code>ThreadingManager</code> manages the threads used to load content
 * within the Content Manager system. A pool of threads and a task queue
 * is used to load resource data and perform I/O while the application's
 * render thread is active.
 */
public class ThreadingManager {

    /** Pool of loading threads. */
    protected final ExecutorService executor =
            Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors(),
                    new LoadingThreadFactory());

    /** Asset manager assets are loaded with. */
    protected final AssetManager owner;
    /** Number given to the next loading thread. */
    protected int nextThreadId = 0;

    /**
     * Creates a threading manager.
     *
     * @param owner asset manager assets are loaded with
     */
    public ThreadingManager(AssetManager owner) {
        this.owner = owner;
    }

    /**
     * Creates low-priority daemon loading threads.
     */
    protected class LoadingThreadFactory implements ThreadFactory {
        @Override
        public Thread newThread(Runnable r) {
            Thread t = new Thread(r, "jME3-threadpool-" + (nextThreadId++));
            t.setDaemon(true);
            t.setPriority(Thread.MIN_PRIORITY);
            return t;
        }
    }

    /**
     * Task loading an asset.
     *
     * @param <T> type of the asset
     */
    protected class LoadingTask<T> implements Callable<T> {

        private final AssetKey<T> assetKey;

        /**
         * Creates a task.
         *
         * @param assetKey key of the asset
         */
        public LoadingTask(AssetKey<T> assetKey) {
            this.assetKey = assetKey;
        }

        @Override
        public T call() throws Exception {
            return owner.loadImmutable(assetKey);
        }
    }

    /**
     * Loads an asset on a loading thread.
     *
     * @param assetKey key of the asset
     * @param <T> type of the asset
     * @return future of the asset
     */
    public <T> Future<T> loadAsset(AssetKey<T> assetKey) {
        return executor.submit(new LoadingTask<>(assetKey));
    }

    /**
     * Tests whether the current thread is a loading thread.
     *
     * @return true if a loading thread
     */
    public static boolean isLoadingThread() {
        return Thread.currentThread().getName().startsWith("jME3-threadpool");
    }
}
