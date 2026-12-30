package com.jme3.backend;

import com.jme3.sync.Fence;
import com.jme3.sync.Semaphore;

import java.util.Optional;

/**
 * Shows rendered frames to the user, for example on a window.
 *
 * <p>A frame acquires a {@link PresentTarget} with
 * {@link #acquireNextImage(Semaphore, Fence, long)}, renders to its view through a
 * frame buffer of its own, signals its render-complete semaphore when rendering
 * finishes, and hands it back with {@link #present(PresentTarget, Semaphore...)}.
 * The presenter supplies only the color image: any other targets, such as depth,
 * belong to the frame.</p>
 *
 * <p>A presenter may be unavailable for a while, for example while its window
 * is being recreated. Frames should skip presenting while
 * {@link #isAvailable()} returns false.</p>
 */
public interface Presenter {

    /**
     * Returns true if images can currently be acquired and presented.
     *
     * @return true if available
     */
    boolean isAvailable();

    /**
     * Acquires the next image to render to. The image's size can change
     * between acquisitions, for example when the window is resized, so
     * targets that must match it should be checked against each acquired
     * image.
     *
     * @param signal semaphore signaled when the image can be rendered to (may be null)
     * @param fence fence signaled when the image can be rendered to (may be null)
     * @param timeoutMillis maximum time to wait for an image
     * @return the acquired target, or empty if no image could be acquired this
     *         frame, in which case the frame should be skipped
     */
    Optional<PresentTarget> acquireNextImage(Semaphore signal, Fence fence, long timeoutMillis);

    /**
     * Acquires the next image, signaling a semaphore.
     *
     * @param signal semaphore signaled when the image can be rendered to
     * @param timeoutMillis maximum time to wait
     * @return acquired target, or empty
     */
    default Optional<PresentTarget> acquireNextImage(Semaphore signal, long timeoutMillis) {
        return acquireNextImage(signal, null, timeoutMillis);
    }

    /**
     * Acquires the next image, signaling a fence.
     *
     * @param fence fence signaled when the image can be rendered to
     * @param timeoutMillis maximum time to wait
     * @return acquired target, or empty
     */
    default Optional<PresentTarget> acquireNextImage(Fence fence, long timeoutMillis) {
        return acquireNextImage(null, fence, timeoutMillis);
    }

    /**
     * Presents a target acquired from this presenter once its
     * {@link PresentTarget#getRenderCompleteSync() render-complete semaphore} is signaled.
     *
     * @param target the target returned by {@link #acquireNextImage(Semaphore, Fence, long)}
     * @param waits additional semaphores to wait on before presenting
     * @throws IllegalArgumentException if the target was not acquired from this presenter
     */
    void present(PresentTarget target, Semaphore... waits);

}
