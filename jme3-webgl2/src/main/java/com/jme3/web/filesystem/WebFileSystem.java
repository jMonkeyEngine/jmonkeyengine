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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSClass;
import org.teavm.jso.JSModule;
import org.teavm.jso.JSObject;
import org.teavm.jso.JSProperty;
import org.teavm.jso.JSTopLevel;
import org.teavm.jso.core.JSArray;
import org.teavm.jso.core.JSPromise;
import org.teavm.jso.core.JSString;
import org.teavm.jso.typedarrays.Int8Array;
import org.teavm.runtime.fs.VirtualFile;
import org.teavm.runtime.fs.VirtualFileAccessor;
import org.teavm.runtime.fs.VirtualFileSystem;
import org.teavm.runtime.fs.VirtualFileSystemProvider;

/**
 * Session view of the game's private IndexedDB files. Reads use memory, while flush and close
 * wait for the modified file's transaction. Packaged resources use the asset loader separately.
 */
public final class WebFileSystem implements VirtualFileSystem {
    private static final Logger LOGGER = Logger.getLogger(WebFileSystem.class.getName());
    private final Map<String, Entry> files = new HashMap<>();
    private final Store store;

    private interface StoredFile extends JSObject {
        @JSProperty
        String getPath();

        @JSProperty
        Int8Array getData();

        @JSProperty
        double getModified();

        @JSProperty
        boolean isReadOnly();
    }

    private interface Store extends JSObject {
        JSPromise<JSArray<StoredFile>> load();

        JSPromise<JSObject> commit(JSArray<StoredFile> changes, JSArray<JSString> deleted);
    }

    @JSClass
    private static final class Bindings implements JSObject {
        private Bindings() {
        }

        @JSTopLevel
        @JSModule("./com/jme3/web/FileStore.js")
        private static native JSPromise<Store> openFileStore();
    }

    @JSBody(params = {"path", "data", "modified", "readOnly"},
            script = "return {path, data, modified, readOnly};")
    private static native StoredFile storedFile(String path, Int8Array data, double modified,
            boolean readOnly);

    /**
     * Mounts the store before user code runs. Browsers that deny storage keep the runtime's
     * temporary file system. A failed write after mounting is reported to the caller.
     */
    public static void install() {
        if (VirtualFileSystemProvider.getInstance() instanceof WebFileSystem) {
            return;
        }
        try {
            VirtualFileSystemProvider.setInstance(new WebFileSystem(Bindings.openFileStore().await()));
        } catch (RuntimeException e) {
            LOGGER.log(Level.WARNING, "IndexedDB unavailable. Saves will only last for this session.", e);
        }
    }

    private WebFileSystem(Store store) {
        this.store = store;
        files.put("/", new Entry("/", null));
        JSArray<StoredFile> saved = store.load().await();
        for (int i = 0; i < saved.getLength(); i++) {
            StoredFile item = saved.get(i);
            Int8Array data = item.getData();
            Entry entry = new Entry(item.getPath(), data == null ? null : data.copyToJavaArray());
            entry.modified = (long) item.getModified();
            entry.readOnly = item.isReadOnly();
            files.put(entry.path, entry);
        }
    }

    @Override
    public String getUserDir() {
        return "/";
    }

    @Override
    public VirtualFile getFile(String path) {
        return new Handle(canonicalize(path));
    }

    @Override
    public boolean isWindows() {
        return false;
    }

    @Override
    public String canonicalize(String path) {
        return path.startsWith("/") ? path : "/" + path;
    }

    @Override
    public String[] getRoots() {
        return new String[]{"/"};
    }

    private static String parent(String path) {
        int slash = path.lastIndexOf('/');
        return slash <= 0 ? "/" : path.substring(0, slash);
    }

    private void commit(JSArray<StoredFile> changes, JSArray<JSString> deleted) throws IOException {
        try {
            store.commit(changes, deleted).await();
        } catch (RuntimeException e) {
            throw new IOException("IndexedDB file transaction failed", e);
        }
    }

    private boolean tryCommit(JSArray<StoredFile> changes, JSArray<JSString> deleted) {
        try {
            commit(changes, deleted);
            return true;
        } catch (IOException e) {
            LOGGER.log(Level.WARNING, "Cannot update file system", e);
            return false;
        }
    }

    final class Entry {
        private String path;
        private long modified = System.currentTimeMillis();
        private boolean readOnly;
        byte[] data;
        int length;

        private Entry(String path, byte[] data) {
            this.path = path;
            this.data = data;
            length = data == null ? 0 : data.length;
        }

        private StoredFile snapshot(String target, long timestamp, boolean locked) {
            Int8Array bytes = null;
            if (data != null) {
                byte[] contents = length == data.length ? data : Arrays.copyOf(data, length);
                bytes = Int8Array.copyFromJavaArray(contents);
            }
            return storedFile(target, bytes, timestamp, locked);
        }

        void flush() throws IOException {
            // An unlinked file may still have an open stream. Never recreate it on close.
            if (files.get(path) == this) {
                modified = System.currentTimeMillis();
                JSArray<StoredFile> changes = new JSArray<>();
                changes.push(snapshot(path, modified, readOnly));
                commit(changes, new JSArray<>());
            }
        }
    }

    private final class Handle implements VirtualFile {
        private final String path;

        private Handle(String path) {
            this.path = path;
        }

        @Override
        public String getName() {
            return path.substring(path.lastIndexOf('/') + 1);
        }

        @Override
        public boolean isDirectory() {
            Entry file = files.get(path);
            return file != null && file.data == null;
        }

        @Override
        public boolean isFile() {
            Entry file = files.get(path);
            return file != null && file.data != null;
        }

        @Override
        public String[] listFiles() {
            if (!isDirectory()) {
                return null;
            }
            List<String> children = new ArrayList<>();
            for (String child : files.keySet()) {
                if (!child.equals("/") && parent(child).equals(path)) {
                    children.add(child.substring(child.lastIndexOf('/') + 1));
                }
            }
            return children.toArray(new String[0]);
        }

        @Override
        public VirtualFileAccessor createAccessor(boolean readable, boolean writable, boolean append) {
            if (!isFile() || (writable && !canWrite())) {
                return null;
            }
            return new WebFileAccessor(files.get(path), readable, writable, append);
        }

        private String childPath(String name) {
            if (!isDirectory() || !canWrite() || name.isEmpty() || name.indexOf('/') >= 0
                    || name.equals(".") || name.equals("..")) {
                return null;
            }
            return path.equals("/") ? "/" + name : path + "/" + name;
        }

        private boolean create(String name, byte[] data) throws IOException {
            String target = childPath(name);
            if (target == null || files.containsKey(target)) {
                return false;
            }
            Entry entry = new Entry(target, data);
            JSArray<StoredFile> changes = new JSArray<>();
            changes.push(entry.snapshot(target, entry.modified, false));
            commit(changes, new JSArray<>());
            files.put(target, entry);
            return true;
        }

        @Override
        public boolean createFile(String name) throws IOException {
            return create(name, new byte[0]);
        }

        @Override
        public boolean createDirectory(String name) {
            try {
                return create(name, null);
            } catch (IOException e) {
                LOGGER.log(Level.WARNING, "Cannot create directory " + name, e);
                return false;
            }
        }

        @Override
        public boolean delete() {
            if (path.equals("/") || !exists() || files.get(parent(path)).readOnly
                    || (isDirectory() && listFiles().length != 0)) {
                return false;
            }
            JSArray<JSString> deleted = new JSArray<>();
            deleted.push(JSString.valueOf(path));
            if (!tryCommit(new JSArray<>(), deleted)) {
                return false;
            }
            files.remove(path);
            return true;
        }

        @Override
        public boolean adopt(VirtualFile source, String name) {
            String target = childPath(name);
            if (!(source instanceof Handle) || target == null || !source.exists()) {
                return false;
            }
            String from = ((Handle) source).path;
            if (from.equals("/") || target.startsWith(from + "/") || files.get(parent(from)).readOnly) {
                return false;
            }
            Entry previous = files.get(target);
            if (previous != null && (previous.data == null || source.isDirectory())) {
                return false;
            }
            Map<String, Entry> moved = new HashMap<>();
            JSArray<StoredFile> changes = new JSArray<>();
            JSArray<JSString> deleted = new JSArray<>();
            for (Entry entry : files.values()) {
                if (entry.path.equals(from) || entry.path.startsWith(from + "/")) {
                    String destination = target + entry.path.substring(from.length());
                    moved.put(destination, entry);
                    deleted.push(JSString.valueOf(entry.path));
                    changes.push(entry.snapshot(destination, entry.modified, entry.readOnly));
                }
            }
            if (!tryCommit(changes, deleted)) {
                return false;
            }
            for (Map.Entry<String, Entry> move : moved.entrySet()) {
                Entry entry = move.getValue();
                files.remove(entry.path);
                entry.path = move.getKey();
                files.put(entry.path, entry);
            }
            return true;
        }

        @Override
        public boolean canRead() {
            return files.containsKey(path);
        }

        @Override
        public boolean canWrite() {
            Entry file = files.get(path);
            return file != null && !file.readOnly;
        }

        @Override
        public long lastModified() {
            Entry file = files.get(path);
            return file == null ? 0 : file.modified;
        }

        private boolean update(long timestamp, boolean locked) {
            Entry entry = files.get(path);
            if (entry == null) {
                return false;
            }
            JSArray<StoredFile> changes = new JSArray<>();
            changes.push(entry.snapshot(path, timestamp, locked));
            if (!tryCommit(changes, new JSArray<>())) {
                return false;
            }
            entry.modified = timestamp;
            entry.readOnly = locked;
            return true;
        }

        @Override
        public boolean setLastModified(long timestamp) {
            return canWrite() && update(timestamp, false);
        }

        @Override
        public boolean setReadOnly(boolean readOnly) {
            return update(lastModified(), readOnly);
        }

        @Override
        public int length() {
            Entry file = files.get(path);
            return file == null ? 0 : file.length;
        }
    }
}
