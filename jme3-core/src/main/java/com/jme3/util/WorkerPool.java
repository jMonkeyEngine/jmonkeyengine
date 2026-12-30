package com.jme3.util;

import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.ForkJoinWorkerThread;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Splits loops over index ranges across a fixed set of worker threads, for per-frame work that
 * takes a millisecond or two and must be finished before the frame goes on.
 *
 * <p>{@link #forRange} hands the range out in chunks, which the calling thread works on too, and
 * returns once every chunk is done. It waits for the chunks rather than for the workers, so a
 * worker that is slow to wake up costs nothing if the others have already taken every chunk.
 * Writes made by a chunk are visible to the caller when {@code forRange} returns.</p>
 *
 * <p>Workers are daemon threads, so the pool needs no shutdown.</p>
 */
public final class WorkerPool {

    /**
     * Work on the indices {@code [from, to)} of a range.
     */
    @FunctionalInterface
    public interface RangeTask {

        /**
         * Processes a range of work items.
         *
         * @param from first index of the chunk
         * @param to index after the last index of the chunk
         */
        void run(int from, int to);

    }

    private static final WorkerPool SHARED = new WorkerPool(Runtime.getRuntime().availableProcessors() - 1);

    /**
     * Number of chunks per thread, so threads that finish early can take over work from threads
     * that are slow or were preempted.
     */
    private static final int CHUNKS_PER_THREAD = 4;

    private final ForkJoinPool pool;
    private final int workers;

    /**
     * Creates a worker pool.
     *
     * @param workers number of worker threads, besides the calling thread; zero or less runs
     *                everything on the calling thread
     */
    public WorkerPool(int workers) {
        this.workers = Math.max(workers, 0);
        if (this.workers > 0) {
            AtomicInteger names = new AtomicInteger();
            pool = new ForkJoinPool(this.workers, p -> {
                ForkJoinWorkerThread t = ForkJoinPool.defaultForkJoinWorkerThreadFactory.newThread(p);
                t.setName("jME3 Worker-" + names.incrementAndGet());
                t.setDaemon(true);
                return t;
            }, null, false);
        } else {
            pool = null;
        }
    }

    /**
     * Gets the pool shared by the engine, with one worker per processor besides the calling
     * thread.
     *
     * @return shared pool
     */
    public static WorkerPool shared() {
        return SHARED;
    }

    /**
     * Returns the parallelism.
     *
     * @return number of threads that work on a range, counting the calling thread
     */
    public int getParallelism() {
        return workers + 1;
    }

    /**
     * Runs {@code task} over {@code [0, count)} in chunks of at least {@code minChunk} indices,
     * on the workers and the calling thread, and returns once every chunk is done. A range of
     * fewer than two chunks runs on the calling thread alone.
     *
     * <p>Chunks run concurrently in no particular order, so the task must be safe to run on
     * several threads at once over different indices.</p>
     *
     * @param count number of indices
     * @param minChunk least number of indices worth handing to another thread (at least 1)
     * @param task work on a chunk
     * @throws RuntimeException the first exception or error a chunk threw, once every chunk is
     *         done; the other chunks still run
     */
    public void forRange(int count, int minChunk, RangeTask task) {
        int threads = Math.min(getParallelism(), count / Math.max(minChunk, 1));
        if (threads <= 1) {
            if (count > 0) {
                task.run(0, count);
            }
            return;
        }
        int chunkSize = Math.max(minChunk, (count + threads * CHUNKS_PER_THREAD - 1) / (threads * CHUNKS_PER_THREAD));
        Job job = new Job(task, count, chunkSize);
        for (int i = 1; i < threads; i++) {
            pool.execute(job::work);
        }
        job.work();
        job.await();
    }

    /**
     * One {@link #forRange} call: the chunks left to take and the chunks left to finish.
     */
    private static final class Job {

        private final RangeTask task;
        private final int count, chunkSize, chunks;
        private final AtomicInteger nextChunk = new AtomicInteger();
        private final AtomicInteger doneChunks = new AtomicInteger();
        private final AtomicReference<Throwable> error = new AtomicReference<>();

        private Job(RangeTask task, int count, int chunkSize) {
            this.task = task;
            this.count = count;
            this.chunkSize = chunkSize;
            this.chunks = (count + chunkSize - 1) / chunkSize;
        }

        /**
         * Takes and runs chunks until none are left.
         */
        private void work() {
            for (int c; (c = nextChunk.getAndIncrement()) < chunks; ) {
                int from = c * chunkSize;
                try {
                    task.run(from, Math.min(from + chunkSize, count));
                } catch (Throwable t) {
                    error.compareAndSet(null, t);
                } finally {
                    // the increment publishes the chunk's writes to the thread awaiting the job
                    doneChunks.incrementAndGet();
                }
            }
        }

        /**
         * Waits for the chunks other threads took, which are short, so it spins.
         */
        private void await() {
            while (doneChunks.get() < chunks) {
                Thread.onSpinWait();
            }
            Throwable t = error.get();
            if (t instanceof RuntimeException) {
                throw (RuntimeException)t;
            } else if (t instanceof Error) {
                throw (Error)t;
            } else if (t != null) {
                throw new RuntimeException(t);
            }
        }

    }

}
