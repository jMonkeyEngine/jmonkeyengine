package com.jme3.backend;

import com.jme3.vulkan.images.newimage.EngineImage;
import com.jme3.vulkan.images.newimage.ImageView;
import com.jme3.vulkan.sync.Fence;
import com.jme3.vulkan.sync.Semaphore;

import java.util.Optional;

/**
 * Shows rendered frames to the user, for example on a window.
 *
 * <p>A frame acquires an image with {@link #acquireNextImage(Semaphore, Fence, long)},
 * renders to the returned view through a frame buffer of its own, and hands
 * the image back with {@link #present(EngineImage, Semaphore...)}. The
 * presenter supplies only the color image: any other targets, such as depth,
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
     * @return a color view of the acquired image, or empty if no image could
     *         be acquired this frame, in which case the frame should be skipped
     */
    Optional<ImageView> acquireNextImage(Semaphore signal, Fence fence, long timeoutMillis);

    default Optional<ImageView> acquireNextImage(Semaphore signal, long timeoutMillis) {
        return acquireNextImage(signal, null, timeoutMillis);
    }

    default Optional<ImageView> acquireNextImage(Fence fence, long timeoutMillis) {
        return acquireNextImage(null, fence, timeoutMillis);
    }

    /**
     * Presents an image acquired from this presenter.
     *
     * @param image the image to present: the image of the view returned by
     *              {@link #acquireNextImage(Semaphore, Fence, long)}
     * @param waits semaphores to wait on before presenting, typically signaled
     *              when rendering to the image completes
     * @throws IllegalArgumentException if the image was not acquired from this presenter
     */
    void present(EngineImage image, Semaphore... waits);

    /**
     * Destroys the presenter's resources, such as its swapchain. Must be called before the
     * engine's device is destroyed. Calling it again has no effect.
     */
    void destroy();

}
