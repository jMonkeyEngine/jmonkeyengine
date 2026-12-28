import Binds from "./WebBindsHub.js";

const instances = {};

// Resume the clock without losing source offsets, queued PCM or deliberate pauses.
function resumeContext(ctx, gesture = false) {
    if (
        Binds.firstFrame ||
        window.document.hidden ||
        (ctx.state !== "suspended" && ctx.state !== "interrupted")
    )
        return;
    // Autoplay policy can leave a resume promise pending until the next real gesture.
    if (!gesture && ctx.jme.resuming) return;
    const request = ctx.resume();
    ctx.jme.resuming = request;
    const settled = () => {
        if (ctx.jme.resuming === request) ctx.jme.resuming = null;
    };
    request.then(settled, settled);
}

function restoreAudio() {
    for (const ctx of Object.values(instances)) resumeContext(ctx);
}

function createAudioContext(sampleRate, id) {
    const options = {
        sampleRate,
        latencyHint: "interactive",
    };
    const Context = window.AudioContext || window.webkitAudioContext;
    const ctx = new Context(options);
    if (Binds.firstFrame) ctx.suspend();
    ctx.jme = {};
    ctx.jme.buffers = {};
    ctx.jme.sources = {};
    ctx.jme.convolver = null;
    ctx.jme.rolloff = 0;
    ctx.jme.listenerPosition = [0, 0, 0];

    instances[id] = ctx;
    // Safari can report an interruption after the visibility event has fired.
    ctx.onstatechange = () => {
        if (ctx.state === "interrupted") resumeContext(ctx);
    };
}

function freeAudioContext(id) {
    const ctx = instances[id];
    if (ctx) {
        ctx.onstatechange = null;
        ctx.jme.convolver?.disconnect();
        for (const src of Object.values(ctx.jme.sources)) {
            if (src.stream) {
                discardStreamNodes(src.stream);
                src.input.disconnect();
            } else if (src.node) {
                if (src.started) src.node.stop();
                src.node.disconnect();
            }
            if (src.panner) src.panner.disconnect();
            src.send?.disconnect();
            src.gain.disconnect();
        }
        ctx.jme.sources = {};
        ctx.jme.buffers = {};
        ctx.close();
        delete instances[id];
    }
}

function createAudioBuffer(ctxId, id, f32channelData, lengthInSamples, sampleRate) {
    const numChannels = f32channelData.length;
    const ctx = instances[ctxId];
    if (!ctx) throw new Error("Invalid context id");
    const audioBuffer = ctx.createBuffer(numChannels, lengthInSamples, sampleRate);
    for (let c = 0; c < numChannels; c++) {
        audioBuffer.copyToChannel(f32channelData[c], c, 0);
    }
    ctx.jme.buffers[id] = audioBuffer;
}

function freeAudioBuffer(ctxId, bufId) {
    const ctx = instances[ctxId];
    if (!ctx) throw new Error("Invalid context id");
    if (ctx.jme.buffers[bufId]) {
        delete ctx.jme.buffers[bufId];
    }
}

function createAudioSource(ctxId, id, streamed) {
    const ctx = instances[ctxId];
    if (!ctx) throw new Error("Invalid context id");
    ctx.jme.sources[id] = {
        node: streamed ? null : ctx.createBufferSource(),
        input: streamed ? ctx.createGain() : null,
        stream: streamed ? { chunks: [], end: 0, finished: false, primed: false } : null,
        panner: ctx.createPanner(),
        gain: ctx.createGain(),
        reverb: false,
        send: null,

        loop: false,
        offset: 0,
        lastTime: 0,
        maxDistance: 10000,
        refDistance: 1,
        direction: [1, 0, 0],
        velocity: [0, 0, 0],
        position: [0, 0, 0],
        coneInnerAngle: 360,
        coneOuterAngle: 0,
        coneOuterGain: 0,
        pitch: 1,
        volume: 1,
        duration: 0,
        positional: false,
        started: false,
        reconnectionNeeded: true,
    };
    // Only the auxiliary send changes when the room or reverb setting changes.
    ctx.jme.sources[id].gain.connect(ctx.destination);
}

function freeAudioSource(ctxId, srcId) {
    const ctx = instances[ctxId];
    if (!ctx) throw new Error("Invalid context id");
    const src = ctx.jme.sources[srcId];
    if (src) {
        delete ctx.jme.sources[srcId];
        if (src.stream) {
            discardStreamNodes(src.stream);
            src.input.disconnect();
        }
        if (src.node && src.started) {
            src.node.stop();
        }
        if (src.node) src.node.disconnect();
        if (src.panner) src.panner.disconnect();
        src.send?.disconnect();
        src.gain.disconnect();
    }
}

function applyProperties(ctxId, srcId) {
    const ctx = instances[ctxId];
    if (!ctx) throw new Error("Invalid context id");
    const src = ctx.jme.sources[srcId];
    if (!src) throw new Error("Invalid source id");

    if (src.reconnectionNeeded) {
        const input = src.input || src.node;
        input.disconnect();
        src.panner.disconnect();
        if (src.positional) {
            input.connect(src.panner);
            src.panner.connect(src.gain);
        } else {
            input.connect(src.gain);
        }
        connectReverb(ctx, src);
        src.reconnectionNeeded = false;
    }

    src.panner.maxDistance = src.maxDistance;
    src.panner.refDistance = src.refDistance;
    src.panner.setOrientation(...src.direction);
    src.panner.setPosition(...src.position);
    // TODO velocity
    src.panner.coneInnerAngle = src.coneInnerAngle;
    src.panner.coneOuterAngle = src.coneOuterAngle;
    src.panner.coneOuterGain = src.coneOuterGain;
    src.gain.gain.value = src.volume;
    if (src.stream) return;

    if (src.duration) {
        src.node.loop = src.loop;
        src.node.loopEnd = src.duration;
        src.node.loopStart = 0;
    } else {
        src.node.loop = false;
    }
    src.node.playbackRate.value = src.pitch;

    if (src.node.buffer !== src.buffer) {
        src.node.buffer = src.buffer;
    }
}

function discardStreamNodes(stream) {
    for (const chunk of stream.chunks) {
        const node = chunk.node;
        if (!node) continue;
        chunk.node = null;
        node.stop();
        node.disconnect();
    }
    stream.end = 0;
}

function drainStream(ctxId, srcId, src) {
    const stream = src.stream;
    if (stream.finished && stream.chunks.length === 0 && src.started) {
        src.started = false;
        Binds.notify("audioSourceEnded", ctxId, srcId);
    }
}

function scheduleStream(ctxId, srcId, ctx, src) {
    const stream = src.stream;
    if (!src.started) return;
    if (!stream.primed && !stream.finished) {
        if (src.positional) {
            if (stream.chunks.length < 2) return;
        } else {
            const queuedSeconds = stream.chunks.reduce((sum, chunk) => sum + chunk.buffer.duration, 0);
            if (queuedSeconds < 0.999) return;
        }
    }
    // Prime the first start only. After an underrun the next PCM is already late.
    stream.primed = true;
    for (const chunk of stream.chunks) {
        if (chunk.node) continue;
        const node = ctx.createBufferSource();
        chunk.start = stream.end > ctx.currentTime ? stream.end : ctx.currentTime + 0.015;
        chunk.node = node;
        node.buffer = chunk.buffer;
        node.playbackRate.value = src.pitch;
        node.connect(src.input);
        stream.end = chunk.start + (chunk.buffer.duration - chunk.offset) / src.pitch;
        node.addEventListener(
            "ended",
            () => {
                if (chunk.node !== node || ctx.jme.sources[srcId] !== src) return;
                node.disconnect();
                stream.chunks.splice(stream.chunks.indexOf(chunk), 1);
                if (!stream.chunks.length) stream.end = 0;
                Binds.notify("audioChunkPlayed", ctxId, srcId, chunk.buffer.length);
                drainStream(ctxId, srcId, src);
            },
            { once: true }
        );
        node.start(chunk.start, chunk.offset);
    }
    drainStream(ctxId, srcId, src);
}

function chunkOffset(chunk, now, pitch) {
    if (!chunk.node) return chunk.offset;
    const elapsed = Math.max(0, now - chunk.start) * pitch;
    return Math.min(chunk.buffer.duration, chunk.offset + elapsed);
}

export function getPlayedFramesInQueue(ctxId, srcId) {
    const ctx = instances[ctxId];
    const src = ctx?.jme.sources[srcId];
    if (!src?.stream) return 0;
    const now = ctx.currentTime;
    let frames = 0;
    // A chunk can finish before its ended callback removes it and credits its frames to Java.
    for (const chunk of src.stream.chunks) {
        const offset = chunkOffset(chunk, now, src.pitch);
        if (offset < chunk.buffer.duration) {
            return frames + offset * chunk.buffer.sampleRate;
        }
        frames += chunk.buffer.length;
    }
    return frames;
}

function suspendStream(ctxId, srcId, ctx, src) {
    const stream = src.stream;
    const now = ctx.currentTime;
    for (const chunk of stream.chunks) {
        chunk.offset = chunkOffset(chunk, now, src.pitch);
    }
    discardStreamNodes(stream);
    stream.chunks = stream.chunks.filter(chunk => {
        if (chunk.offset < chunk.buffer.duration) return true;
        Binds.notify("audioChunkPlayed", ctxId, srcId, chunk.buffer.length);
        return false;
    });
}

function queueAudioChunk(ctxId, srcId, channels, sampleRate) {
    const ctx = instances[ctxId];
    const src = ctx?.jme.sources[srcId];
    if (!src?.stream) return;
    const buffer = ctx.createBuffer(channels.length, channels[0].length, sampleRate);
    channels.forEach((channel, i) => buffer.copyToChannel(channel, i, 0));
    src.stream.chunks.push({ buffer, offset: 0, node: null });
    scheduleStream(ctxId, srcId, ctx, src);
}

function finishAudioStream(ctxId, srcId) {
    const ctx = instances[ctxId];
    const src = ctx?.jme.sources[srcId];
    if (!src?.stream) return;
    src.stream.finished = true;
    scheduleStream(ctxId, srcId, ctx, src);
}

// Account for each interval at the pitch and loop setting that applied to it.
// The audio clock also stops when the browser suspends the context.
function updateBufferPosition(ctx, src) {
    if (src.stream || !src.started) return;
    const now = ctx.currentTime;
    const position = src.offset + (now - src.lastTime) * src.pitch;
    src.offset = src.loop && src.duration > 0 ? position % src.duration : Math.min(position, src.duration);
    src.lastTime = now;
}

export function getAudioPlaybackTime(ctxId, srcId) {
    const ctx = instances[ctxId];
    const src = ctx?.jme.sources[srcId];
    if (!src) return 0;
    updateBufferPosition(ctx, src);
    return src.offset;
}

function playAudioSource(ctxId, srcId) {
    const ctx = instances[ctxId];
    if (!ctx) throw new Error("Invalid context id");
    const src = ctx.jme.sources[srcId];
    if (!src) throw new Error("Invalid source id");
    applyProperties(ctxId, srcId);
    if (src.stream) {
        src.started = true;
        scheduleStream(ctxId, srcId, ctx, src);
        return;
    }
    src.lastTime = ctx.currentTime;
    src.node.start(0, src.offset);
    src.started = true;
    const playingNode = src.node;
    src.node.addEventListener(
        "ended",
        () => {
            // stop/pause replace the node; freeing a source/context retires it.
            if (instances[ctxId] !== ctx || ctx.jme.sources[srcId] !== src || src.node !== playingNode)
                return;
            src.started = false;
            src.offset = 0;
            Binds.notify("audioSourceEnded", ctxId, srcId);
        },
        { once: true }
    );
}

function pauseAudioSource(ctxId, srcId) {
    const ctx = instances[ctxId];
    if (!ctx) throw new Error("Invalid context id");
    const src = ctx.jme.sources[srcId];
    if (!src) throw new Error("Invalid source id");
    if (src.stream) {
        src.started = false;
        suspendStream(ctxId, srcId, ctx, src);
        return;
    }
    updateBufferPosition(ctx, src);
    if (src.started) src.node.stop(0);
    src.node.disconnect();
    src.node = ctx.createBufferSource();
    src.started = false;
    src.reconnectionNeeded = true;
}

function setAudioBuffer(ctxId, srcId, bufId) {
    const ctx = instances[ctxId];
    if (!ctx) throw new Error("Invalid context id");
    const src = ctx.jme.sources[srcId];
    if (!src) throw new Error("Invalid source id");
    const buf = ctx.jme.buffers[bufId];
    if (!buf) throw new Error("Invalid buffer id");
    src.buffer = buf;
    src.duration = buf.duration;
    applyProperties(ctxId, srcId);
}

function updateRoomGain(ctx, src) {
    if (!src.send) return;
    const [x, y, z] = ctx.jme.listenerPosition;
    const [sx, sy, sz] = src.position;
    const distance = Math.min(src.maxDistance, Math.hypot(sx - x, sy - y, sz - z));
    const ref = Math.max(0.001, src.refDistance);
    src.send.gain.value = ref / (ref + ctx.jme.rolloff * Math.max(0, distance - ref));
}

function connectReverb(ctx, src) {
    if (src.send) {
        src.gain.disconnect(src.send);
        src.send.disconnect();
        src.send = null;
    }
    if (src.reverb && src.positional && ctx.jme.convolver) {
        src.send = ctx.createGain();
        src.gain.connect(src.send);
        src.send.connect(ctx.jme.convolver);
        updateRoomGain(ctx, src);
    }
}

function setAudioReverb(ctxId, srcId, enabled) {
    const ctx = instances[ctxId];
    const src = ctx.jme.sources[srcId];
    if (src.reverb === enabled) return;
    src.reverb = enabled;
    connectReverb(ctx, src);
}

function setContextAudioEnv(ctxId, channels, rolloff) {
    const ctx = instances[ctxId];
    if (!ctx) throw new Error("Invalid context id");
    ctx.jme.convolver?.disconnect();
    ctx.jme.convolver = null;
    ctx.jme.rolloff = Number.isFinite(rolloff) ? Math.max(0, rolloff) : 0;
    if (channels) {
        const response = ctx.createBuffer(channels.length, channels[0].length, ctx.sampleRate);
        channels.forEach((samples, i) => response.copyToChannel(samples, i));
        const convolver = ctx.createConvolver();
        // Preserve the reflection and decay gains baked into the response.
        convolver.normalize = false;
        convolver.buffer = response;
        convolver.connect(ctx.destination);
        ctx.jme.convolver = convolver;
    }
    for (const src of Object.values(ctx.jme.sources)) {
        if (src.reverb) connectReverb(ctx, src);
    }
}

function setAudioLoop(ctxId, srcId, v) {
    const ctx = instances[ctxId];
    if (!ctx) throw new Error("Invalid context id");
    const src = ctx.jme.sources[srcId];
    if (!src) throw new Error("Invalid source id");
    updateBufferPosition(ctx, src);
    src.loop = v;
    applyProperties(ctxId, srcId);
}

function setAudioPositional(ctxId, srcId, v) {
    const ctx = instances[ctxId];
    if (!ctx) throw new Error("Invalid context id");
    const src = ctx.jme.sources[srcId];
    if (!src) throw new Error("Invalid source id");
    src.positional = v;
    src.reconnectionNeeded = true;
    applyProperties(ctxId, srcId);
}

function setAudioPosition(ctxId, srcId, x, y, z) {
    const ctx = instances[ctxId];
    if (!ctx) throw new Error("Invalid context id");
    const src = ctx.jme.sources[srcId];
    if (!src) throw new Error("Invalid source id");
    src.position = [x, y, z];
    updateRoomGain(ctx, src);
    applyProperties(ctxId, srcId);
}

function setAudioVelocity(ctxId, srcId, x, y, z) {
    const ctx = instances[ctxId];
    if (!ctx) throw new Error("Invalid context id");
    const src = ctx.jme.sources[srcId];
    if (!src) throw new Error("Invalid source id");
    src.velocity = [x, y, z];
    applyProperties(ctxId, srcId);
}

function setAudioMaxDistance(ctxId, srcId, v) {
    const ctx = instances[ctxId];
    if (!ctx) throw new Error("Invalid context id");
    const src = ctx.jme.sources[srcId];
    if (!src) throw new Error("Invalid source id");
    src.maxDistance = v;
    updateRoomGain(ctx, src);
    applyProperties(ctxId, srcId);
}

function setAudioRefDistance(ctxId, srcId, v) {
    const ctx = instances[ctxId];
    if (!ctx) throw new Error("Invalid context id");
    const src = ctx.jme.sources[srcId];
    if (!src) throw new Error("Invalid source id");
    src.refDistance = v;
    updateRoomGain(ctx, src);
    applyProperties(ctxId, srcId);
}

function setAudioDirection(ctxId, srcId, x, y, z) {
    const ctx = instances[ctxId];
    if (!ctx) throw new Error("Invalid context id");
    const src = ctx.jme.sources[srcId];
    if (!src) throw new Error("Invalid source id");
    src.direction = [x, y, z];
    applyProperties(ctxId, srcId);
}

function setAudioConeInnerAngle(ctxId, srcId, v) {
    const ctx = instances[ctxId];
    if (!ctx) throw new Error("Invalid context id");
    const src = ctx.jme.sources[srcId];
    if (!src) throw new Error("Invalid source id");
    src.coneInnerAngle = v;
    applyProperties(ctxId, srcId);
}

function setAudioConeOuterAngle(ctxId, srcId, v) {
    const ctx = instances[ctxId];
    if (!ctx) throw new Error("Invalid context id");
    const src = ctx.jme.sources[srcId];
    if (!src) throw new Error("Invalid source id");
    src.coneOuterAngle = v;
    applyProperties(ctxId, srcId);
}

function setAudioConeOuterGain(ctxId, srcId, v) {
    const ctx = instances[ctxId];
    if (!ctx) throw new Error("Invalid context id");
    const src = ctx.jme.sources[srcId];
    if (!src) throw new Error("Invalid source id");
    src.coneOuterGain = v;
    applyProperties(ctxId, srcId);
}

function setAudioPitch(ctxId, srcId, v) {
    const ctx = instances[ctxId];
    if (!ctx) throw new Error("Invalid context id");
    const src = ctx.jme.sources[srcId];
    if (!src) throw new Error("Invalid source id");
    if (src.stream && src.pitch !== v) {
        suspendStream(ctxId, srcId, ctx, src);
        src.pitch = v;
        scheduleStream(ctxId, srcId, ctx, src);
        return;
    }
    updateBufferPosition(ctx, src);
    src.pitch = v;
    applyProperties(ctxId, srcId);
}

function setAudioVolume(ctxId, srcId, v) {
    const ctx = instances[ctxId];
    if (!ctx) throw new Error("Invalid context id");
    const src = ctx.jme.sources[srcId];
    if (!src) throw new Error("Invalid source id");
    src.volume = v;
    applyProperties(ctxId, srcId);
}

function getAudioPlaybackRate(ctxId, srcId) {
    const ctx = instances[ctxId];
    if (!ctx) throw new Error("Invalid context id");
    const src = ctx.jme.sources[srcId];
    if (!src) throw new Error("Invalid source id");
    return src.node.playbackRate.value;
}

function setAudioContextListener(ctxId, posX, posY, posZ, velX, velY, velZ, dirX, dirY, dirZ, upX, upY, upZ) {
    const ctx = instances[ctxId];
    if (!ctx) throw new Error("Invalid context id");
    ctx.jme.listenerPosition = [posX, posY, posZ];
    if (ctx.jme.convolver && ctx.jme.rolloff > 0) {
        for (const src of Object.values(ctx.jme.sources)) updateRoomGain(ctx, src);
    }
    const listener = ctx.listener;
    if (listener.positionX) {
        listener.positionX.value = posX;
        listener.positionY.value = posY;
        listener.positionZ.value = posZ;
    } else if (listener.setPosition) {
        listener.setPosition(posX, posY, posZ);
    }

    if (listener.forwardX && listener.upX) {
        listener.forwardX.value = dirX;
        listener.forwardY.value = dirY;
        listener.forwardZ.value = dirZ;
        listener.upX.value = upX;
        listener.upY.value = upY;
        listener.upZ.value = upZ;
    } else if (listener.setOrientation) {
        listener.setOrientation(dirX, dirY, dirZ, upX, upY, upZ);
    }
}

function bind() {
    window.document.addEventListener("visibilitychange", restoreAudio);
    window.addEventListener("pageshow", restoreAudio);
    window.addEventListener("focus", restoreAudio);
    // A user gesture may still be required after an OS interruption or autoplay.
    const resumeAudio = event => {
        if (!event.isTrusted) return;
        for (const ctx of Object.values(instances)) resumeContext(ctx, true);
    };
    for (const type of ["touchend", "pointerup", "click", "keydown"]) {
        window.addEventListener(type, resumeAudio, { capture: true, passive: true });
    }
    Binds.addEventListener("createAudioContext", createAudioContext);
    Binds.addEventListener("freeAudioContext", freeAudioContext);
    Binds.addEventListener("createAudioBuffer", createAudioBuffer);
    Binds.addEventListener("freeAudioBuffer", freeAudioBuffer);
    Binds.addEventListener("createAudioSource", createAudioSource);
    Binds.addEventListener("freeAudioSource", freeAudioSource);
    Binds.addEventListener("setAudioBuffer", setAudioBuffer);
    Binds.addEventListener("setAudioPositional", setAudioPositional);
    Binds.addEventListener("setAudioReverb", setAudioReverb);
    Binds.addEventListener("setContextAudioEnv", setContextAudioEnv);
    Binds.addEventListener("setAudioPosition", setAudioPosition);
    Binds.addEventListener("setAudioVelocity", setAudioVelocity);
    Binds.addEventListener("setAudioMaxDistance", setAudioMaxDistance);
    Binds.addEventListener("setAudioRefDistance", setAudioRefDistance);
    Binds.addEventListener("setAudioDirection", setAudioDirection);
    Binds.addEventListener("setAudioConeInnerAngle", setAudioConeInnerAngle);
    Binds.addEventListener("setAudioConeOuterAngle", setAudioConeOuterAngle);
    Binds.addEventListener("setAudioConeOuterGain", setAudioConeOuterGain);
    Binds.addEventListener("setAudioLoop", setAudioLoop);
    Binds.addEventListener("setAudioPitch", setAudioPitch);
    Binds.addEventListener("setAudioVolume", setAudioVolume);
    Binds.addEventListener("getAudioPlaybackRate", getAudioPlaybackRate);
    Binds.addEventListener("playAudioSource", playAudioSource);
    Binds.addEventListener("pauseAudioSource", pauseAudioSource);
    Binds.addEventListener("queueAudioChunk", queueAudioChunk);
    Binds.addEventListener("finishAudioStream", finishAudioStream);
    Binds.addEventListener("setAudioContextListener", setAudioContextListener);
}

export default {
    restoreAudio,
    bind,
};
