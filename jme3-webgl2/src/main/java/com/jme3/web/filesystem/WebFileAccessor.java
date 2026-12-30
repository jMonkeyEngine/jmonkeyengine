/*
 * Copyright (c) 2025-2026, jMonkeyEngine
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 *    list of conditions and the following disclaimer.
 *
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * 3. Neither the name of the copyright holder nor the names of its
 *    contributors may be used to endorse or promote products derived from
 *    this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDER OR CONTRIBUTORS BE LIABLE
 * FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL
 * DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR
 * SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER
 * CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY,
 * OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE
 * OF THIS SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.jme3.web.filesystem;

import java.io.IOException;
import java.util.Arrays;
import org.teavm.runtime.fs.VirtualFileAccessor;

/**
 * Buffers stream writes in the session view until an explicit flush or close.
 */
final class WebFileAccessor implements VirtualFileAccessor {
    private final WebFileSystem.Entry entry;
    private final boolean readable;
    private final boolean writable;
    private final boolean append;
    private int position;
    private boolean dirty;

    WebFileAccessor(WebFileSystem.Entry entry, boolean readable, boolean writable, boolean append) {
        this.entry = entry;
        this.readable = readable;
        this.writable = writable;
        this.append = append;
        if (append) {
            position = entry.length;
        } else if (writable && !readable) {
            // FileOutputStream truncates, RandomAccessFile keeps existing bytes.
            entry.length = 0;
            dirty = true;
        }
    }

    @Override
    public int read(byte[] buffer, int offset, int count) throws IOException {
        if (!readable) {
            throw new IOException("File is not open for reading");
        }
        int size = Math.max(0, Math.min(count, entry.length - position));
        if (size > 0) {
            System.arraycopy(entry.data, position, buffer, offset, size);
            position += size;
        }
        return size;
    }

    @Override
    public void write(byte[] buffer, int offset, int count) throws IOException {
        if (append) {
            position = entry.length;
        }
        if (count > Integer.MAX_VALUE - position) {
            throw new IOException("File too large");
        }
        resize(Math.max(entry.length, position + count));
        System.arraycopy(buffer, offset, entry.data, position, count);
        position += count;
    }

    @Override
    public void resize(int size) throws IOException {
        if (!writable || size < 0) {
            throw new IOException("Cannot resize file");
        }
        if (size > entry.data.length) {
            entry.data = Arrays.copyOf(entry.data, Math.max(size, entry.data.length * 2));
        }
        if (size > entry.length) {
            Arrays.fill(entry.data, entry.length, size, (byte) 0);
        }
        entry.length = size;
        position = Math.min(position, size);
        dirty = true;
    }

    @Override
    public int size() {
        return entry.length;
    }

    @Override
    public int tell() {
        return position;
    }

    @Override
    public void seek(int target) throws IOException {
        if (target < 0) {
            throw new IOException("Negative seek position");
        }
        position = target;
    }

    @Override
    public void skip(int amount) throws IOException {
        seek(position + amount);
    }

    @Override
    public void flush() throws IOException {
        if (dirty) {
            entry.flush();
            dirty = false;
        }
    }

    @Override
    public void close() throws IOException {
        flush();
    }
}
