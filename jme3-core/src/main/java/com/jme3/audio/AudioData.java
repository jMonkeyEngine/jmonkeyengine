/*
 * Copyright (c) 2009-2012 jMonkeyEngine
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

import com.jme3.util.destruction.Destructable;
import com.jme3.util.destruction.ResourceLifecycle;

/**
 * <code>AudioData</code> is an abstract representation
 * of audio data. There are two ways to handle audio data, short audio files
 * are to be stored entirely in memory, while long audio files (music) are
 * streamed from the hard drive as they are played.
 *
 * @author Kirill Vainer
 */
public abstract class AudioData implements Destructable {

    /** Samples per second. */
    protected int sampleRate;
    /** Number of channels. */
    protected int channels;
    /** Bits per sample of one channel. */
    protected int bitsPerSample;
    /** Native id, or -1 if no native object exists. */
    protected int id = -1;
    /** True if the native object needs updating. */
    protected boolean updateNeeded = true;
    private final Handle handle = new Handle();
    // the destroyer must not reference this, or the leak backstop could never see it
    private final ResourceLifecycle lifecycle = new ResourceLifecycle(this, handle::delete);

    /**
     * Whether audio data is fully buffered or streamed.
     */
    public enum DataType {
        /** Fully buffered in memory. */
        Buffer,
        /** Streamed from an input stream. */
        Stream
    }

    /**
     * Holds the logic deleting the audio renderer's native objects, which is set by the renderer
     * when it creates them, so the lifecycle's destroyer can reach it without referencing the data.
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
     * Creates an audio data.
     */
    public AudioData() {}

    @Override
    public ResourceLifecycle getLifecycle() {
        return lifecycle;
    }

    /**
     * Sets the logic deleting the native objects the audio renderer created for this data, which
     * runs when this data is {@link #destroy() destroyed}, unless {@link #resetObject()} is
     * called first. Called by the audio renderer.
     *
     * @param deleter deletes the native objects; must not reference this data
     */
    public void setDeleter(Runnable deleter) {
        handle.deleter = deleter;
    }

    /**
     * Forgets the native objects without deleting them, e.g. after the audio renderer deleted
     * them itself. They are created again on the next update.
     */
    public void resetObject() {
        id = -1;
        handle.deleter = null;
        setUpdateNeeded();
    }

    /**
     * Returns the native id.
     *
     * @return the native id, or -1 if no native object is created yet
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
     * Marks the native objects as needing to be updated from this data.
     */
    public void setUpdateNeeded() {
        updateNeeded = true;
    }

    /**
     * Marks the native objects as up to date. Called by the audio renderer.
     */
    public void clearUpdateNeeded() {
        updateNeeded = false;
    }

    /**
     * Tests whether the native object needs updating.
     *
     * @return true if the native objects need to be updated from this data
     */
    public boolean isUpdateNeeded() {
        return updateNeeded;
    }

    /**
     * Returns the data type.
     *
     * @return The data type, either <code>Buffer</code> or <code>Stream</code>.
     */
    public abstract DataType getDataType();

    /**
     * Returns the duration.
     *
     * @return the duration in seconds of the audio clip.
     */
    public abstract float getDuration();

    /**
     * Returns the bits per sample.
     *
     * @return Bits per single sample from a channel.
     */
    public int getBitsPerSample() {
        return bitsPerSample;
    }

    /**
     * Returns the channels.
     *
     * @return Number of channels. 1 for mono, 2 for stereo, etc.
     */
    public int getChannels() {
        return channels;
    }

    /**
     * Returns the sample rate.
     *
     * @return The sample rate, or how many samples per second.
     */
    public int getSampleRate() {
        return sampleRate;
    }

    /**
     * Sets the format of the audio data.
     * @param channels # of channels, 1 = mono, 2 = stereo
     * @param bitsPerSample Bits per sample, e.g 8 bits, 16 bits.
     * @param sampleRate Sample rate, 44100, 22050, etc.
     */
    public void setupFormat(int channels, int bitsPerSample, int sampleRate) {
        if (id != -1)
            throw new IllegalStateException("Already set up");

        this.channels = channels;
        this.bitsPerSample = bitsPerSample;
        this.sampleRate = sampleRate;
    }

}
