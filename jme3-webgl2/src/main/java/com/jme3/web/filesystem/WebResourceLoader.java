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

import com.jme3.util.res.ResourceLoader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLStreamHandler;
import java.util.Collections;
import java.util.Enumeration;
import org.teavm.jso.JSBody;
import org.teavm.jso.core.JSPromise;
import org.teavm.jso.typedarrays.Int8Array;

/**
 * Resolves only files listed by the Web Image build.
 */
public final class WebResourceLoader extends ClassLoader implements ResourceLoader {
    @JSBody(params = "name", script = "return globalThis.jmeAssets.get(name) || null;")
    private static native String lookup(String name);

    @JSBody(params = "url",
            script = "const b = globalThis.jmeCachedAsset(url); return b ? new Int8Array(b) : null;")
    private static native Int8Array cached(String url);

    @JSBody(params = "url", script = "return globalThis.jmeReadAsset(url).then(b => new Int8Array(b));")
    private static native JSPromise<Int8Array> fetch(String url);

    private static final URLStreamHandler HANDLER = new URLStreamHandler() {
        @Override
        protected URLConnection openConnection(URL url) {
            return new URLConnection(url) {
                @Override
                public void connect() {
                    connected = true;
                }

                @Override
                public InputStream getInputStream() throws IOException {
                    try {
                        connect();
                        String path = url.toExternalForm();
                        Int8Array bytes = cached(path);
                        if (bytes == null) {
                            bytes = fetch(path).await();
                        }
                        return new ByteArrayInputStream(bytes.copyToJavaArray());
                    } catch (RuntimeException e) {
                        throw new IOException("Cannot fetch " + url, e);
                    }
                }
            };
        }
    };

    @Override
    public URL getResource(String name) {
        return getResource(name, null);
    }

    @Override
    public InputStream getResourceAsStream(String name) {
        return getResourceAsStream(name, null);
    }

    @Override
    public URL getResource(String name, Class<?> parent) {
        if (name.startsWith("/")) {
            name = name.substring(1);
        } else if (parent != null) {
            String type = parent.getName();
            name = type.substring(0, type.lastIndexOf('.') + 1).replace('.', '/') + name;
        }
        String url = lookup(name);
        try {
            return url == null ? null : new URL(null, url, HANDLER);
        } catch (MalformedURLException e) {
            throw new IllegalArgumentException(url, e);
        }
    }

    @Override
    public InputStream getResourceAsStream(String name, Class<?> parent) {
        URL resource = getResource(name, parent);
        try {
            return resource == null ? null : resource.openStream();
        } catch (IOException e) {
            return null;
        }
    }

    @Override
    public Enumeration<URL> getResources(String name) {
        URL resource = getResource(name, null);
        return resource == null ? Collections.emptyEnumeration()
                : Collections.enumeration(Collections.singleton(resource));
    }
}
