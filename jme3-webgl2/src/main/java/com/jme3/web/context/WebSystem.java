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
package com.jme3.web.context;

import com.jme3.audio.AudioRenderer;
import com.jme3.system.AppSettings;
import com.jme3.system.JmeContext;
import com.jme3.system.JmeContext.Type;
import com.jme3.system.JmeSystemDelegate;
import com.jme3.system.Platform;
import com.jme3.util.BufferAllocatorFactory;
import com.jme3.util.res.Resources;
import com.jme3.web.WebBinds;
import com.jme3.web.audio.WebAudioRenderer;
import com.jme3.web.filesystem.WebFileSystem;
import com.jme3.web.filesystem.WebResourceLoader;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URL;
import java.nio.ByteBuffer;
import java.util.logging.Logger;

/**
 * Installs the browser resource loader and creates the display and audio backends.
 */
public class WebSystem extends JmeSystemDelegate {
    private static final Logger logger = Logger.getLogger(WebSystem.class.getName());
    private int softKeyboardRequest;

    public WebSystem() {
        WebFileSystem.install();
        System.setProperty(BufferAllocatorFactory.PROPERTY_BUFFER_ALLOCATOR_IMPLEMENTATION,
                HeapAllocator.class.getName());
        WebResourceLoader loader = new WebResourceLoader();
        Thread.currentThread().setContextClassLoader(loader);
        Resources.setResourceLoader(loader);
        setSettingsHandler((settings, load) -> true);
    }

    @Override
    public void writeImageFile(OutputStream outStream, String format, ByteBuffer imageData, int width,
            int height) throws IOException {
        throw new IOException("Image encoding is unavailable in the browser");
    }

    @Override
    public URL getPlatformAssetConfigURL() {
        return Resources.getResource("com/jme3/asset/Web.cfg");
    }

    @Override
    public JmeContext newContext(AppSettings settings, Type contextType) {
        if (contextType != Type.Display) {
            throw new UnsupportedOperationException("WebGL2 requires a display context");
        }
        initialize(settings);
        JmeContext context = new WebContext();
        context.setSettings(settings);
        return context;
    }

    @Override
    public AudioRenderer newAudioRenderer(AppSettings settings) {
        return new WebAudioRenderer();
    }

    @Override
    public void initialize(AppSettings settings) {
        initialized = true;
    }

    @Override
    public void showSoftKeyboard(boolean show) {
        int request = ++softKeyboardRequest;
        WebBinds.showSoftKeyboardAsync(show, nativeKeyboard -> {
            if (request != softKeyboardRequest) {
                return;
            }
            boolean hasNativeKeyboard = nativeKeyboard.booleanValue();
            if (show && !hasNativeKeyboard) {
                logger.info("Native web keyboard unavailable; no native text input.");
            }
        }, error -> {
            if (request != softKeyboardRequest) {
                return;
            }
            if (show) {
                logger.warning("Native web keyboard failed; " + error.stringValue());
            }
        });
    }

    @Override
    public Platform getPlatform() {
        return Platform.Web;
    }
}
