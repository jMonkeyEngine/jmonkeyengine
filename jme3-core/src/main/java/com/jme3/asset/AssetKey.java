/*
 * Copyright (c) 2009-2021 jMonkeyEngine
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

import com.jme3.export.*;
import com.jme3.util.compile.Final;
import com.jme3.util.compile.FinalWriter;

import java.io.IOException;
import java.net.URI;
import java.util.Objects;

/**
 * <code>AssetKey</code> is a key that is used to
 * look up a resource from a cache.
 * This class should be immutable.
 *
 * @param <T> type of the asset
 */
public class AssetKey<T> implements Savable, Cloneable {

    @Final private String path;
    private transient String folder;
    private transient String extension;

    /**
     * Creates an asset key.
     */
    protected AssetKey() {}

    /**
     * Creates a key.
     *
     * @param path asset path, normalized
     */
    public AssetKey(String path) {
        this.path = sanitizePath(path);
    }

    @Override
    @SuppressWarnings("unchecked")
    public AssetKey<T> clone() {
        try {
            return (AssetKey<T>) super.clone();
        } catch (CloneNotSupportedException ex) {
            throw new AssertionError();
        }
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;
        AssetKey<?> key = (AssetKey<?>) o;
        return Objects.equals(path, key.path);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(path);
    }

    @Override
    public String toString() {
        return path;
    }

    @Override
    public void write(JmeExporter ex) throws IOException {
        OutputCapsule oc = ex.getCapsule(this);
        oc.write(path, "name", null);
    }

    @Override @FinalWriter
    public void read(JmeImporter im) throws IOException {
        InputCapsule ic = im.getCapsule(this);
        path = sanitizePath(ic.readString("name", null));
        extension = extractExtensionFromPath(path);
    }

    private static String sanitizePath(String path) {
        return URI.create(path).normalize().toString();
    }

    /**
     * Returns the extension of a path's file name.
     *
     * @param path path
     * @return extension without the dot, or an empty string if none
     */
    protected static String extractExtensionFromPath(String path) {
        int slash = path.lastIndexOf('/');
        String name = path.substring(slash + 1);
        int dot = name.lastIndexOf('.');
        if (dot <= 0) return "";
        return name.substring(dot + 1);
    }

    private static String extractFolderFromPath(String name) {
        int i = name.lastIndexOf('/');
        if (i <= 0 || i >= name.length() - 1) {
            return "";
        } else {
            return name.substring(0, i + 1);
        }
    }

    /**
     * Returns the asset path.
     *
     * @return The asset path
     */
    public String getPath() {
        return path;
    }

    /**
     *
     * @return asset path
     * @deprecated use {@link #getPath()} instead
     */
    @Deprecated
    public String getName() {
        return getPath();
    }

    /**
     * Returns the extension of the file name.
     *
     * @return The extension of the <code>AssetKey</code>'s name. For example,
     * the name "Interface/Logo/Monkey.png" has an extension of "png".
     */
    public String getExtension() {
        if (extension == null) {
            extension = extractExtensionFromPath(path);
        }
        return extension;
    }

    /**
     * Returns the folder of the asset.
     *
     * @return The folder in which the asset is located in.
     * E.g. if the {@link #getPath() name} is "Models/MyModel/MyModel.j3o"
     * then "Models/MyModel/" is returned.
     */
    public String getFolder() {
        if (folder == null)
            folder = extractFolderFromPath(path);

        return folder;
    }

}
