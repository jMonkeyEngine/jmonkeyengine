/*
 * Copyright (c) 2009-2023 jMonkeyEngine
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

import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.util.logging.Logger;

/**
 * <code>AudioStream</code> is an implementation of AudioData that acquires the
 * audio from an InputStream. Audio can be streamed from network, hard drive
 * etc. It is assumed the data coming from the input stream is uncompressed.
 *
 * @author Kirill Vainer
 */
public class AudioStream extends AudioData implements Closeable {

    private final static Logger logger = Logger.getLogger(AudioStream.class.getName());
    /** Stream the audio is read from. */
    protected InputStream in;
    /** Duration in seconds, or -1 if unknown. */
    protected float duration = -1f;
    /** True while the stream is open. */
    protected boolean open = false;
    /** True once the stream is at its end. */
    protected boolean eof = false;
    /** Native ids of the buffers the stream is queued in. */
    protected int[] ids;

    /** Bytes of buffers unqueued since the playback position was last computed. */
    protected int unqueuedBuffersBytes = 0;
    
    /**
     * Creates an audio stream.
     */
    public AudioStream() {
        super();
    }

    /**
     * Sets the stream to read and its duration.
     *
     * @param in stream
     * @param duration duration in seconds, or -1 if unknown
     * @throws IllegalStateException if the stream is already set
     */
    public void updateData(InputStream in, float duration) {
        if (id != -1 || this.in != null) {
            throw new IllegalStateException("Data already set!");
        }

        this.in = in;
        this.duration = duration;
        open = true;
    }

    /**
     * Reads samples from the stream. The format of the data depends on the
     * getSampleRate(), getChannels(), getBitsPerSample() values.
     *
     * @param buf Buffer where to read the samples
     * @param offset The offset in the buffer where to read samples
     * @param length The length inside the buffer where to read samples
     * @return number of bytes read.
     */
    public int readSamples(byte[] buf, int offset, int length) {
        if (!open || eof) {
            return -1;
        }

        try {
            int totalRead = in.read(buf, offset, length);
            if (totalRead < 0) {
                eof = true;
            }
            return totalRead;
        } catch (IOException ex) {
            ex.printStackTrace();
            eof = true;
            return -1;
        }
    }

    /**
     * Reads samples from the stream.
     *
     * @see AudioStream#readSamples(byte[], int, int)
     * @param buf Buffer where to read the samples
     * @return number of bytes read.
     */
    public int readSamples(byte[] buf) {
        return readSamples(buf, 0, buf.length);
    }

    @Override
    public float getDuration() {
        return duration;
    }

    @Override
    public int getId() {
        throw new RuntimeException("Don't use getId() on streams");
    }

    @Override
    public void setId(int id) {
        throw new RuntimeException("Don't use setId() on streams");
    }

    /**
     * Allocates the native buffer ids.
     *
     * @param count number of buffers
     */
    public void initIds(int count) {
        ids = new int[count];
    }

    /**
     * Returns a native buffer id.
     *
     * @param index buffer index
     * @return id
     */
    public int getId(int index) {
        return ids[index];
    }

    /**
     * Sets a native buffer id.
     *
     * @param index buffer index
     * @param id id
     */
    public void setId(int index, int id) {
        ids[index] = id;
    }

    /**
     * Returns the ids.
     *
     * @return ids
     */
    public int[] getIds() {
        return ids;
    }

    /**
     * Sets the ids.
     *
     * @param ids ids
     */
    public void setIds(int[] ids) {
        this.ids = ids;
    }

    @Override
    public DataType getDataType() {
        return DataType.Stream;
    }

    @Override
    public void resetObject() {
        super.resetObject();
        ids = null;
    }
    
    /**
     * Returns the EOF flag.
     *
     * @return EOF flag
     */
    public boolean isEOF() {
        return eof;
    }
    
    /**
     * Closes the stream, releasing all data relating to it. 
     * Reading from the stream will return eof.
     */
    @Override
    public void close() {
        if (in != null && open) {
            try {
                in.close();
            } catch (IOException ex) {
            }
            open = false;
        } else {
            throw new RuntimeException("AudioStream is already closed!");
        }
    }
    
    /**
     * Tests whether the stream can seek.
     *
     * @return true if seekable
     */
    public boolean isSeekable() {
        return in instanceof SeekableStream;
    }

    /**
     * Returns the unqueued buffer bytes.
     *
     * @return unqueued buffer bytes
     */
    public int getUnqueuedBufferBytes() {
        return unqueuedBuffersBytes;
    }

    /**
     * Sets the unqueued buffer bytes.
     *
     * @param unqueuedBuffers unqueued buffer bytes
     */
    public void setUnqueuedBufferBytes(int unqueuedBuffers) {
        this.unqueuedBuffersBytes = unqueuedBuffers;
    }
    
    /**
     * Seeks to a time, if the stream can seek.
     *
     * @param time time in seconds
     */
    public void setTime(float time) {
        if (in instanceof SeekableStream) {
            ((SeekableStream) in).setTime(time);
            eof = false;
            
            // TODO: when we actually support seeking, this will need to be properly set.
            unqueuedBuffersBytes = 0; 
        } else {
            throw new IllegalStateException(
                    "Cannot use setTime on a stream that "
                    + "is not seekable. You must load the file "
                    + "with the streamCache option set to true");
        }
    }
}
