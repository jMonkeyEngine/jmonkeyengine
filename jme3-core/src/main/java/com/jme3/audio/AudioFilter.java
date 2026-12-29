/*
 * Copyright (c) 2009-2025 jMonkeyEngine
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
package com.jme3.audio;

import com.jme3.export.JmeExporter;
import com.jme3.export.JmeImporter;
import com.jme3.export.Savable;
import com.jme3.util.clone.Cloner;
import com.jme3.util.destruction.Destructable;
import com.jme3.util.destruction.ResourceLifecycle;

import java.io.IOException;

/**
 * Filter applied to an audio source, such as a low pass filter.
 */
public abstract class AudioFilter implements Destructable, Savable {

    /** Native id, or -1 if no native filter exists. */
    protected int id = -1;
    /** True if the native filter needs updating. */
    protected boolean updateNeeded = true;
    private final Handle handle = new Handle();
    // the destroyer must not reference this, or the leak backstop could never see it
    private final ResourceLifecycle lifecycle = new ResourceLifecycle(this, handle::delete);

    /**
     * Holds the logic deleting the audio renderer's native filter, which is set by the renderer
     * when it creates it, so the lifecycle's destroyer can reach it without referencing the filter.
     */
    private static class Handle {

        private Runnable deleter;

        private void delete() {
            if (deleter != null) {
                deleter.run();
                deleter = null;
            }
        }

    }

    /**
     * Creates an audio filter.
     */
    public AudioFilter() {
        super();
    }

    @Override
    public ResourceLifecycle getLifecycle() {
        return lifecycle;
    }

    /**
     * Sets the logic deleting the native filter the audio renderer created for this filter, which
     * runs when this filter is {@link #destroy() destroyed}, unless {@link #resetObject()} is
     * called first. Called by the audio renderer.
     *
     * @param deleter deletes the native filter; must not reference this filter
     */
    public void setDeleter(Runnable deleter) {
        handle.deleter = deleter;
    }

    /**
     * Returns the native id.
     *
     * @return the native id, or -1 if no native filter is created yet
     */
    public int getId() {
        return id;
    }

    /**
     * Do not use. Called by the audio renderer.
     *
     * @param id the native id
     */
    public void setId(int id) {
        this.id = id;
    }

    /**
     * Marks the native filter as needing to be updated from this filter.
     */
    public void setUpdateNeeded() {
        updateNeeded = true;
    }

    /**
     * Marks the native filter as up to date. Called by the audio renderer.
     */
    public void clearUpdateNeeded() {
        updateNeeded = false;
    }

    /**
     * Tests whether the native filter needs updating.
     *
     * @return true if the native filter needs to be updated from this filter
     */
    public boolean isUpdateNeeded() {
        return updateNeeded;
    }

    @Override
    public void write(JmeExporter ex) throws IOException {
        // no-op
    }

    @Override
    public void read(JmeImporter im) throws IOException {
        // no-op
    }

    /**
     * Called internally by com.jme3.util.clone.Cloner. Do not call directly.
     *
     * @param cloner cloner doing the cloning
     * @param original filter this was cloned from
     */
    public void cloneFields(Cloner cloner, Object original) {
        // no-op
    }

    /**
     * Forgets the native filter without deleting it, e.g. after the audio renderer deleted
     * it itself. It is created again on the next update.
     */
    public void resetObject() {
        this.id = -1;
        handle.deleter = null;
        setUpdateNeeded();
    }

}
