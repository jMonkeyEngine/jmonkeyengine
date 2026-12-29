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

import com.jme3.web.context.WebContext.CanvasResizeHandler;
import org.teavm.jso.JSClass;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSModule;
import org.teavm.jso.JSObject;
import org.teavm.jso.JSTopLevel;
import org.teavm.jso.core.JSArray;
import org.teavm.jso.core.JSBoolean;
import org.teavm.jso.core.JSNumber;
import org.teavm.jso.core.JSPromise;
import org.teavm.jso.core.JSString;
import org.teavm.jso.core.JSUndefined;
import org.teavm.jso.dom.events.EventListener;
import org.teavm.jso.dom.html.HTMLCanvasElement;
import org.teavm.jso.function.JSConsumer;
import org.teavm.jso.typedarrays.Float32Array;

/**
 * Imports browser services shared by the WebGL2 context, input and audio backends.
 */
@JSClass
public final class WebBinds implements JSObject {
    private WebBinds() {
    }

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native void setPageTitle(String title);

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native void reloadPage();

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native void toggleFullscreen(boolean v);

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native void requestFullscreenToggle();

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native void togglePointerLock(boolean v);

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native void addResizeRenderTargetListener(CanvasResizeHandler fun);

    /**
     * Maps browser input to the logical dimensions of the game camera.
     */
    @JSTopLevel
    @JSModule("./com/jme3/web/Window.js")
    public static native void setCanvasInputSize(HTMLCanvasElement canvas, int width, int height);

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native void addInputEventListener(String event, EventListener fun);

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native void removeInputEventListener(String event, EventListener fun);

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native void showSoftKeyboardAsync(boolean show, JSConsumer<JSBoolean> resolve,
            JSConsumer<JSString> reject);

    /**
     * Receives text and selection updates from the browser input method.
     */
    @JSFunctor
    public interface NativeTextEdit extends JSObject {
        void edit(int session, String value, int start, int end, boolean done);
    }

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native void addNativeTextEditListener(NativeTextEdit listener);

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native void nativeTextEditor(String operation, int session, String value, int start,
            int end, boolean secret, boolean multiline);

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native void refreshGamepads();

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native void setGamepadRumble(int gamepadIndex, float amountHigh, float amountLow,
            int durationMillis);

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    static native void waitNextFrame(JSConsumer<JSUndefined> callback);

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    static native void getRenderTargetAsync(JSConsumer<HTMLCanvasElement> resolve,
            JSConsumer<JSString> reject);

    // audio binds

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native void createAudioContext(int sampleRate, int id);

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native void freeAudioContext(int ctxId);

    // Audio buffer management
    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native void createAudioBuffer(int ctxId, int id, JSArray<Float32Array> f32channelData,
            int lengthInSamples, int sampleRate);

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native void freeAudioBuffer(int ctxId, int bufId);

    // Audio source management
    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native void createAudioSource(int ctxId, int id, boolean streamed);

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native void freeAudioSource(int ctxId, int srcId);

    // Source property setters
    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native void setAudioBuffer(int ctxId, int srcId, int bufId);

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native void queueAudioChunk(int ctxId, int srcId, JSArray<Float32Array> channels,
            int sampleRate);

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native void finishAudioStream(int ctxId, int srcId);

    /**
     * Reports the number of frames consumed from a streamed buffer.
     */
    @JSFunctor
    public interface AudioChunkEvent extends JSObject {
        void onAudioChunkPlayed(int ctxId, int srcId, int frames);
    }

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native JSObject addAudioChunkListener(AudioChunkEvent fun);

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native void removeAudioChunkListener(JSObject listener);

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native void setAudioPositional(int ctxId, int srcId, boolean v);

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native void setAudioReverb(int ctxId, int srcId, boolean enabled);

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native void setContextAudioEnv(int ctxId, JSArray<Float32Array> channels, float rolloff);

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native void setAudioPosition(int ctxId, int srcId, float x, float y, float z);

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native void setAudioVelocity(int ctxId, int srcId, float x, float y, float z);

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native void setAudioMaxDistance(int ctxId, int srcId, float v);

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native void setAudioRefDistance(int ctxId, int srcId, float v);

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native void setAudioDirection(int ctxId, int srcId, float x, float y, float z);

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native void setAudioConeInnerAngle(int ctxId, int srcId, float v);

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native void setAudioConeOuterAngle(int ctxId, int srcId, float v);

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native void setAudioConeOuterGain(int ctxId, int srcId, float v);

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native void setAudioLoop(int ctxId, int srcId, boolean v);

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native void setAudioPitch(int ctxId, int srcId, float v);

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native void setAudioVolume(int ctxId, int srcId, float v);

    // Playback control
    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native void playAudioSource(int ctxId, int srcId);

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native void pauseAudioSource(int ctxId, int srcId);

    // Getters
    /**
     * Gets the current position in a buffered sound.
     *
     * @param ctxId the audio context ID
     * @param srcId the source ID
     * @return the position in seconds, or zero if the source is unavailable
     */
    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native float getAudioPlaybackTime(int ctxId, int srcId);

    /**
     * Gets the playback progress of stream chunks still in the Web Audio queue.
     *
     * @param ctxId the audio context ID
     * @param srcId the source ID
     * @return the number of source frames played but not yet reported by the chunk listener
     */
    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native double getPlayedFramesInQueue(int ctxId, int srcId);

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    static native void getAudioPlaybackRateAsync(int ctxId, int srcId, JSConsumer<JSNumber> resolve,
            JSConsumer<JSString> reject);

    /**
     * Signals the end of one source instance.
     */
    @JSFunctor
    public interface AudioEndEvent extends JSObject {
        void onAudioEnd(int ctxId, int srcId);
    }

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native JSObject addAudioEndListener(AudioEndEvent fun);

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native void removeAudioEndListener(JSObject listener);

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native void setAudioContextListener(int ctxId, float px, float py, float pz, float dx,
            float dy, float dz, float ux, float uy, float uz);

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native void pingFrontEnd();

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    public static native JSPromise<JSObject> firstFrame();

    @JSTopLevel
    @JSModule("./com/jme3/web/WebBinds.js")
    static native void runWithDelay(JSConsumer<Void> callback, int msDelay);
}
