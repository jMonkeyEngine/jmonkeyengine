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
package com.jme3.web;

import org.teavm.interop.Async;
import org.teavm.interop.AsyncCallback;
import org.teavm.jso.dom.html.HTMLCanvasElement;

/**
 * Suspends the calling Java thread until a browser callback completes.
 */
public final class WebBindsAsync {
    private WebBindsAsync() {
    }

    @Async
    public static native void waitNextFrame();

    private static void waitNextFrame(AsyncCallback<Void> callback) {
        WebBinds.waitNextFrame(ignored -> callback.complete(null));
    }

    @Async
    public static native void delay(int millis);

    private static void delay(int millis, AsyncCallback<Void> callback) {
        WebBinds.runWithDelay(ignored -> callback.complete(null), millis);
    }

    @Async
    public static native HTMLCanvasElement getRenderTarget();

    private static void getRenderTarget(AsyncCallback<HTMLCanvasElement> callback) {
        WebBinds.getRenderTargetAsync((res) -> {
            callback.complete(res);
        }, (rej) -> {
            callback.error(new Exception(rej.stringValue()));
        });
    }

    @Async
    public static native Float getAudioPlaybackRate(int ctxId, int srcId);

    private static void getAudioPlaybackRate(int ctxId, int srcId, AsyncCallback<Float> callback) {
        WebBinds.getAudioPlaybackRateAsync(ctxId, srcId, (res) -> {
            callback.complete(res.floatValue());
        }, (rej) -> {
            callback.error(new Exception(rej.stringValue()));
        });
    }
}
