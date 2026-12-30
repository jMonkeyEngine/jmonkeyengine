import Binds from "./WebBindsHub.js";
export const setPageTitle = title => {
    Binds.fireEvent("setPageTitle", title);
};

export const reloadPage = () => {
    Binds.fireEvent("reloadPage");
};

export const requestFullscreenToggle = () => Binds.notify("requestFullscreenToggle");

let lastFullscreenRequest;
export const toggleFullscreen = v => {
    if (v === lastFullscreenRequest) return;
    Binds.fireEvent("toggleFullscreen", v);
    lastFullscreenRequest = v;
};

export const togglePointerLock = v => {
    Binds.fireEvent("togglePointerLock", v);
};

const pendingFrameWaits = []; // Alternating callback and monotonic deadline.
const readyFrameWaits = [];
let frameWaitTimer = null;
let frameWaitFlushing = false;
let nativeFrameRequest = null;
let frameContextLost = false;

Binds.addEventListener("webglcontextlost", () => {
    frameContextLost = true;
    if (nativeFrameRequest !== null) {
        globalThis.cancelAnimationFrame(nativeFrameRequest);
        nativeFrameRequest = null;
    }
});
Binds.addEventListener("webglcontextrestored", () => {
    frameContextLost = false;
    if (pendingFrameWaits.length > 0) requestFrameWake();
});

function completeFrameWaits(deadline) {
    if (frameWaitFlushing) return;
    frameWaitFlushing = true;
    let read = 0;
    while (read < pendingFrameWaits.length && pendingFrameWaits[read + 1] <= deadline) {
        readyFrameWaits.push(pendingFrameWaits[read]);
        read += 2;
    }
    pendingFrameWaits.copyWithin(0, read);
    pendingFrameWaits.length -= read;
    // Detach the batch before invoking callbacks: a resumed game loop can
    // immediately register another wait, which belongs to the next frame.
    for (let i = 0; i < readyFrameWaits.length; i++) {
        const callback = readyFrameWaits[i];
        readyFrameWaits[i] = null;
        try {
            callback();
        } catch (error) {
            console.error("Error in waitNextFrame callback", error);
        }
    }
    readyFrameWaits.length = 0;
    frameWaitFlushing = false;
}

function onNativeFrame() {
    nativeFrameRequest = null;
    completeFrameWaits(Infinity);
}

function frameWaitWatchdog() {
    frameWaitTimer = null;
    // A suspended native frame must not complete a later wait after this fallback.
    if (
        pendingFrameWaits.length > 0 &&
        pendingFrameWaits[1] <= performance.now() &&
        nativeFrameRequest !== null
    ) {
        globalThis.cancelAnimationFrame(nativeFrameRequest);
        nativeFrameRequest = null;
    }
    completeFrameWaits(performance.now());
    if (pendingFrameWaits.length > 0) {
        requestFrameWake();
        if (frameWaitTimer === null) {
            frameWaitTimer = setTimeout(
                frameWaitWatchdog,
                Math.max(0, pendingFrameWaits[1] - performance.now())
            );
        }
    }
}

function requestFrameWake() {
    if (!frameContextLost && nativeFrameRequest === null) {
        nativeFrameRequest = window.requestAnimationFrame(onNativeFrame);
    }
}

export const waitNextFrame = callback => {
    pendingFrameWaits.push(callback, performance.now() + 100);
    requestFrameWake();
    // One shared watchdog keeps hidden-tab shutdown/input progressing. Normal
    // frames leave it armed instead of allocating and cancelling a timer each time.
    if (frameWaitTimer === null) {
        frameWaitTimer = setTimeout(frameWaitWatchdog, Math.max(0, pendingFrameWaits[1] - performance.now()));
    }
};

export const getRenderTargetAsync = (res, rej) => {
    Binds.fireEvent("getRenderTarget").then(res, e => rej(String(e)));
};

export const addResizeRenderTargetListener = fun => {
    Binds.addEventListener("resizeRenderTarget", fun);
};

export const addInputEventListener = (event, fun) => {
    Binds.addEventListener(event, fun);
};

export const removeInputEventListener = (event, fun) => {
    Binds.removeEventListener(event, fun);
};

export const showSoftKeyboardAsync = (show, res, rej) => {
    Binds.fireEvent("showSoftKeyboard", Boolean(show)).then(
        value => res(Boolean(value)),
        error => rej(String(error))
    );
};

export const addNativeTextEditListener = listener => {
    Binds.addEventListener("nativeTextEdit", listener);
};

export const nativeTextEditor = (operation, session, value, start, end, secret, multiline) => {
    // notify, rather than request/response logging: these arguments may hold credentials.
    Binds.notify("nativeTextEditor", operation, session, value, start, end, secret, multiline);
};

export const refreshGamepads = () => {
    Binds.fireEvent("pollGamepads");
};

export const setGamepadRumble = (gamepadIndex, amountHigh, amountLow, durationMillis) => {
    Binds.fireEvent(
        "setGamepadRumble",
        Number(gamepadIndex),
        Number(amountHigh),
        Number(amountLow),
        Number(durationMillis)
    );
};

// audio
export { getAudioPlaybackTime, getPlayedFramesInQueue } from "./AudioRenderer.js";

export const addAudioEndListener = fun => {
    Binds.addEventListener("audioSourceEnded", fun);
    return fun;
};

export const removeAudioEndListener = fun => {
    Binds.removeEventListener("audioSourceEnded", fun);
};

export const createAudioContext = (sampleRate, id) => {
    Binds.notify("createAudioContext", sampleRate, id);
};

export const freeAudioContext = id => {
    Binds.notify("freeAudioContext", id);
};

export const createAudioBuffer = (ctxId, id, f32channelData, lengthInSamples, sampleRate) => {
    Binds.notify("createAudioBuffer", ctxId, id, f32channelData, lengthInSamples, sampleRate);
};

export const freeAudioBuffer = (ctxId, bufId) => {
    Binds.notify("freeAudioBuffer", ctxId, bufId);
};

export const createAudioSource = (ctxId, id, streamed) => {
    Binds.notify("createAudioSource", ctxId, id, streamed);
};

export const freeAudioSource = (ctxId, srcId) => {
    Binds.notify("freeAudioSource", ctxId, srcId);
};

export const setAudioBuffer = (ctxId, srcId, bufId) => {
    Binds.notify("setAudioBuffer", ctxId, srcId, bufId);
};

export const queueAudioChunk = (ctxId, srcId, channels, sampleRate) =>
    Binds.notify("queueAudioChunk", ctxId, srcId, channels, sampleRate);
export const finishAudioStream = (ctxId, srcId) => Binds.notify("finishAudioStream", ctxId, srcId);
export const addAudioChunkListener = fun => {
    Binds.addEventListener("audioChunkPlayed", fun);
    return fun;
};
export const removeAudioChunkListener = fun => Binds.removeEventListener("audioChunkPlayed", fun);

export const setAudioPositional = (ctxId, srcId, v) => {
    Binds.notify("setAudioPositional", ctxId, srcId, v);
};

export const setAudioReverb = (ctxId, srcId, enabled) => {
    Binds.notify("setAudioReverb", ctxId, srcId, enabled);
};

export const setContextAudioEnv = (ctxId, channels, rolloff) => {
    Binds.notify("setContextAudioEnv", ctxId, channels, rolloff);
};

export const setAudioPosition = (ctxId, srcId, x, y, z) => {
    Binds.notify("setAudioPosition", ctxId, srcId, x, y, z);
};

export const setAudioVelocity = (ctxId, srcId, x, y, z) => {
    Binds.notify("setAudioVelocity", ctxId, srcId, x, y, z);
};

export const setAudioMaxDistance = (ctxId, srcId, v) => {
    Binds.notify("setAudioMaxDistance", ctxId, srcId, v);
};

export const setAudioRefDistance = (ctxId, srcId, v) => {
    Binds.notify("setAudioRefDistance", ctxId, srcId, v);
};

export const setAudioDirection = (ctxId, srcId, x, y, z) => {
    Binds.notify("setAudioDirection", ctxId, srcId, x, y, z);
};

export const setAudioConeInnerAngle = (ctxId, srcId, v) => {
    Binds.notify("setAudioConeInnerAngle", ctxId, srcId, v);
};

export const setAudioConeOuterAngle = (ctxId, srcId, v) => {
    Binds.notify("setAudioConeOuterAngle", ctxId, srcId, v);
};

export const setAudioConeOuterGain = (ctxId, srcId, v) => {
    Binds.notify("setAudioConeOuterGain", ctxId, srcId, v);
};

export const setAudioLoop = (ctxId, srcId, v) => {
    Binds.notify("setAudioLoop", ctxId, srcId, v);
};

export const setAudioPitch = (ctxId, srcId, v) => {
    Binds.notify("setAudioPitch", ctxId, srcId, v);
};

export const setAudioVolume = (ctxId, srcId, v) => {
    Binds.notify("setAudioVolume", ctxId, srcId, v);
};

export const getAudioPlaybackRateAsync = (ctxId, srcId, res, rej) => {
    Binds.fireEvent("getAudioPlaybackRate", ctxId, srcId).then(res, e => rej(String(e)));
};

export const playAudioSource = (ctxId, srcId) => {
    Binds.notify("playAudioSource", ctxId, srcId);
};

export const pauseAudioSource = (ctxId, srcId) => {
    Binds.notify("pauseAudioSource", ctxId, srcId);
};

export const setAudioContextListener = (ctxId, px, py, pz, dx, dy, dz, ux, uy, uz) => {
    Binds.notify("setAudioContextListener", ctxId, px, py, pz, 0, 0, 0, dx, dy, dz, ux, uy, uz);
};

// Pause after the first frame while the launcher waits for Play.
export const firstFrame = () => Binds.firstFrame?.() ?? null;

export const pingFrontEnd = () => {
    Binds.fireEvent("ping");
};

export const runWithDelay = (f, t) => {
    setTimeout(f, t);
};
