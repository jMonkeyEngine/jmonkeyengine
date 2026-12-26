package com.jme3.opengl;

import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.vulkan.sync.BinarySemaphore;

/**
 * Binary semaphore of an OpenGL engine. OpenGL runs commands in submission order on one queue,
 * and command buffers execute when submitted, so a binary semaphore orders nothing that is not
 * already ordered; it only identifies itself.
 */
public class GlBinarySemaphore implements BinarySemaphore {

    private final long id = GlEngine.nextSyntheticHandle();
    private final ResourceLifecycle lifecycle;

    GlBinarySemaphore(GlEngine engine) {
        lifecycle = new ResourceLifecycle(this, () -> {});
        engine.getLifecycle().addDependent(lifecycle);
    }

    @Override
    public long getSemaphoreObject() {
        return id;
    }

    @Override
    public ResourceLifecycle getLifecycle() {
        return lifecycle;
    }

}
