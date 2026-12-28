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
package com.jme3.web.audio;

import com.jme3.audio.AudioData;
import com.jme3.audio.AudioParam;
import com.jme3.audio.AudioRenderer;
import com.jme3.audio.AudioSource;
import com.jme3.audio.AudioSource.Status;
import com.jme3.audio.AudioStream;
import com.jme3.audio.Environment;
import com.jme3.audio.Filter;
import com.jme3.audio.Listener;
import com.jme3.audio.ListenerParam;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.util.NativeObject;
import com.jme3.web.WebBinds;
import com.jme3.web.WebBindsAsync;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.teavm.jso.JSObject;
import org.teavm.jso.core.JSArray;
import org.teavm.jso.typedarrays.Float32Array;

/**
 * Plays buffered and streamed sources through Web Audio.
 */
public class WebAudioRenderer implements AudioRenderer {
    private static final int SAMPLE_RATE = 44100;
    private static final int POSITIONAL_CHUNKS_PER_SECOND = 16;
    private static final int MUSIC_CHUNKS_PER_SECOND = 4;
    private static final int POSITIONAL_CHUNKS = 6;
    private static final int MUSIC_CHUNKS = MUSIC_CHUNKS_PER_SECOND * 4;
    private static final long REFILL_BUDGET_NS = 1_000_000;
    private long audioTick;

    private final AtomicInteger idCounter = new AtomicInteger(1);
    private final Map<Integer, AudioSource> audioSourceIdMap = new HashMap<>();
    private final Map<AudioData, Integer> audioDataIds = new WeakHashMap<>();
    private final Set<Integer> otherIds = new HashSet<>();
    private final Map<Integer, Runnable> freeMap = new ConcurrentHashMap<>();
    private int ctxId = NativeObject.INVALID_ID;
    private JSObject audioEndListener;
    private JSObject audioChunkListener;
    private final Map<Integer, StreamPlayback> streams = new HashMap<>();
    private boolean disposed;
    private Environment environment;
    private Listener listener;
    private boolean listenerDirty;
    private boolean listenerTransformValid;
    private final Vector3f listenerLocation = new Vector3f();
    private final Quaternion listenerRotation = new Quaternion();
    private final Vector3f listenerDirection = new Vector3f();
    private final Vector3f listenerUp = new Vector3f();

    private static final class StreamPlayback {
        private final AudioStream data;
        private final int frameBytes;
        private final byte[] pcm;
        private final int queueLimit;
        private int pending;
        private int bytes;
        private long playedFrames;
        private boolean finished;
        private long lastRefillTick;

        private StreamPlayback(AudioStream data, boolean positional) {
            this.data = data;
            frameBytes = data.getChannels() * (data.getBitsPerSample() / 8);
            int rate = positional ? POSITIONAL_CHUNKS_PER_SECOND : MUSIC_CHUNKS_PER_SECOND;
            pcm = new byte[Math.max(1, data.getSampleRate() / rate) * frameBytes];
            queueLimit = positional ? POSITIONAL_CHUNKS : MUSIC_CHUNKS;
        }
    }

    @Override
    public void initialize() {
        if (audioEndListener != null) {
            return;
        }
        disposed = false;
        audioChunkListener = WebBinds.addAudioChunkListener((context, channel, frames) -> {
            if (disposed || context != ctxId) {
                return;
            }
            StreamPlayback stream = streams.get(channel);
            if (stream == null) {
                return;
            }
            stream.pending--;
            stream.playedFrames += frames;
        });
        audioEndListener = WebBinds.addAudioEndListener((ctxId, srcId) -> {
            // End events may already be queued when the renderer is disposed.
            if (disposed || ctxId != this.ctxId) {
                return;
            }
            AudioSource src = audioSourceIdMap.get(srcId);
            if (src == null) {
                return;
            }
            if (src.getChannel() == srcId && src.getStatus() == AudioSource.Status.Paused) {
                return;
            }
            // An instance finishing must not stop another playback of this node.
            if (src.getChannel() == srcId) {
                src.setStatus(Status.Stopped);
                src.setChannel(-1);
            }
            Runnable free = freeMap.remove(srcId);
            if (free != null) {
                free.run();
            }
        });
    }

    private int getNextId() {
        int id;
        do {
            id = idCounter.incrementAndGet();
            if (otherIds.contains(id)) {
                id = NativeObject.INVALID_ID;
            } else if (audioSourceIdMap.containsKey(id)) {
                id = NativeObject.INVALID_ID;
            }
        } while (id == NativeObject.INVALID_ID || id == 0);
        return id;
    }

    private int getContextId() {
        if (ctxId != NativeObject.INVALID_ID) {
            return ctxId;
        }
        int id = getNextId();
        WebBinds.createAudioContext(SAMPLE_RATE, id);
        ctxId = id;
        return ctxId;
    }

    private int getAudioData(AudioData data) {
        boolean updateNeeded = data.isUpdateNeeded();
        Integer currentId = audioDataIds.get(data);
        int id = currentId != null ? currentId : NativeObject.INVALID_ID;

        if (id == NativeObject.INVALID_ID) {
            id = getNextId();
            audioDataIds.put(data, id);
            otherIds.add(id);
            data.setUpdateNeeded();
            updateNeeded = true;
        } else if (updateNeeded) {
            Runnable free = freeMap.remove(id);
            if (free != null) {
                free.run();
            }
        }
        if (updateNeeded) {
            otherIds.add(id);
            JSArray<Float32Array> f32 = WebAudioDataUtils.getF32Data(data, SAMPLE_RATE);
            int frameCount = f32.getLength() == 0 ? 0 : f32.get(0).getLength();
            WebBinds.createAudioBuffer(getContextId(), id, f32, frameCount, SAMPLE_RATE);
            final int fid = id;
            freeMap.put(id, () -> {
                WebBinds.freeAudioBuffer(getContextId(), fid);
                otherIds.remove(fid);
            });
            data.clearUpdateNeeded();
        }
        return id;
    }

    private int getAudioSourceChannel(AudioSource src, int channel) {
        if (channel == -1) {
            channel = getNextId();
            WebBinds.createAudioSource(getContextId(), channel, src.getAudioData() instanceof AudioStream);
            audioSourceIdMap.put(channel, src);
            final int fid = channel;
            freeMap.put(channel, () -> {
                StreamPlayback playback = streams.remove(fid);
                if (playback != null && !playback.data.isSeekable()) {
                    playback.data.close();
                }
                WebBinds.freeAudioSource(getContextId(), fid);
                audioSourceIdMap.remove(fid);
            });
        }
        return channel;
    }

    @Override
    public void updateSourceParam(AudioSource src, AudioParam param) {
        int srcId = src.getChannel();
        if (srcId == -1) {
            return;
        }
        updateSourceParam(src, param, srcId);
    }

    private void updateSourceParam(AudioSource src, AudioParam param, int srcId) {
        switch (param) {
            case Position: {
                if (!src.isPositional()) {
                    return;
                }
                Vector3f pos = src.getPosition();
                WebBinds.setAudioPosition(getContextId(), srcId, pos.x, pos.y, pos.z);
                break;
            }
            case Velocity: {
                if (!src.isPositional()) {
                    return;
                }
                Vector3f vel = src.getVelocity();
                WebBinds.setAudioVelocity(getContextId(), srcId, vel.x, vel.y, vel.z);
                break;
            }
            case MaxDistance: {
                if (!src.isPositional()) {
                    return;
                }
                WebBinds.setAudioMaxDistance(getContextId(), srcId, src.getMaxDistance());
                break;
            }
            case RefDistance: {
                if (!src.isPositional()) {
                    return;
                }
                WebBinds.setAudioRefDistance(getContextId(), srcId, src.getRefDistance());
                break;
            }
            case ReverbEnabled: {
                WebBinds.setAudioReverb(getContextId(), srcId, src.isReverbEnabled());
                break;
            }
            case IsPositional: {
                WebBinds.setAudioPositional(getContextId(), srcId, src.isPositional());
                break;
            }
            case Direction: {
                if (!src.isDirectional()) {
                    return;
                }
                Vector3f dir = src.getDirection();
                WebBinds.setAudioDirection(getContextId(), srcId, dir.x, dir.y, dir.z);
                break;
            }
            case InnerAngle: {
                if (!src.isDirectional()) {
                    return;
                }
                WebBinds.setAudioConeInnerAngle(getContextId(), srcId, src.getInnerAngle());
                break;
            }
            case OuterAngle: {
                if (!src.isDirectional()) {
                    return;
                }
                WebBinds.setAudioConeOuterAngle(getContextId(), srcId, src.getOuterAngle());
                break;
            }
            case IsDirectional: {
                if (src.isDirectional()) {
                    updateSourceParam(src, AudioParam.Direction, srcId);
                    updateSourceParam(src, AudioParam.InnerAngle, srcId);
                    updateSourceParam(src, AudioParam.OuterAngle, srcId);
                    WebBinds.setAudioConeOuterGain(getContextId(), srcId, 0);
                } else {
                    WebBinds.setAudioConeInnerAngle(getContextId(), srcId, 360);
                    WebBinds.setAudioConeOuterAngle(getContextId(), srcId, 360);
                    WebBinds.setAudioConeOuterGain(getContextId(), srcId, 1);
                }
                break;
            }
            case Looping: {
                WebBinds.setAudioLoop(getContextId(), srcId, src.isLooping());
                break;
            }
            case Volume: {
                WebBinds.setAudioVolume(getContextId(), srcId, src.getVolume());
                break;
            }
            case Pitch: {
                WebBinds.setAudioPitch(getContextId(), srcId, src.getPitch());
                break;
            }
            default:
                // The Web Audio backend does not implement source filters.
                break;
        }
    }

    @Override
    public void setListener(Listener listener) {
        if (this.listener != null) {
            this.listener.setRenderer(null);
        }
        this.listener = listener;
        listenerDirty = listener != null;
        listenerTransformValid = false;
        if (listener != null) {
            listener.setRenderer(this);
        }
    }

    @Override
    public void deleteAudioData(AudioData ad) {
        Integer id = audioDataIds.remove(ad);
        if (id == null) {
            return;
        }
        Runnable free = freeMap.remove(id);
        if (free != null) {
            free.run();
        }
        otherIds.remove(id);
    }

    private void initPlayback(AudioSource src, int srcId) {
        for (AudioParam p : AudioParam.values()) {
            updateSourceParam(src, p, srcId);
        }
    }

    @Override
    public void playSourceInstance(AudioSource src) {
        if (src.getAudioData() instanceof AudioStream) {
            throw new IllegalStateException("Cannot play a streamed source as an instance");
        }
        int bufferId = getAudioData(src.getAudioData());
        int sourceId = getAudioSourceChannel(src, -1);
        initPlayback(src, sourceId);
        WebBinds.setAudioBuffer(getContextId(), sourceId, bufferId);
        WebBinds.playAudioSource(getContextId(), sourceId);
    }

    @Override
    public void playSource(AudioSource src) {
        if (src.getStatus() == AudioSource.Status.Playing) {
            return;
        }
        AudioData data = src.getAudioData();
        boolean streamed = data instanceof AudioStream;
        final int bufferId = streamed ? NativeObject.INVALID_ID : getAudioData(data);
        int sourceId = src.getChannel();
        if (sourceId == -1) {
            sourceId = getAudioSourceChannel(src, -1);
            src.setChannel(sourceId);
        }
        initPlayback(src, sourceId);
        src.setStatus(AudioSource.Status.Playing);
        if (streamed) {
            if (!streams.containsKey(sourceId)) {
                AudioStream stream = (AudioStream) data;
                if (!stream.isUpdateNeeded() && stream.isSeekable()) {
                    stream.setTime(0);
                }
                stream.clearUpdateNeeded();
                streams.put(sourceId, new StreamPlayback(stream, src.isPositional()));
            }
        } else {
            WebBinds.setAudioBuffer(getContextId(), sourceId, bufferId);
        }
        WebBinds.playAudioSource(getContextId(), sourceId);
    }

    @Override
    public void pauseSource(AudioSource src) {
        if (src.getStatus() == AudioSource.Status.Paused) {
            return;
        }
        if (src.getChannel() == -1) {
            return;
        }
        src.setStatus(AudioSource.Status.Paused);
        WebBinds.pauseAudioSource(getContextId(), src.getChannel());
    }

    @Override
    public void stopSource(AudioSource src) {
        if (src.getStatus() == AudioSource.Status.Stopped) {
            return;
        }
        if (src.getChannel() == -1) {
            return;
        }
        src.setStatus(AudioSource.Status.Stopped);
        int channel = src.getChannel();
        src.setChannel(-1);
        Runnable free = freeMap.remove(channel);
        if (free != null) {
            free.run();
        }
    }

    @Override
    public void pauseAll() {
        for (Entry<Integer, AudioSource> e : audioSourceIdMap.entrySet()) {
            AudioSource src = e.getValue();
            if (src.getStatus() == AudioSource.Status.Playing) {
                pauseSource(src);
            }
        }
    }

    @Override
    public void resumeAll() {
        for (Entry<Integer, AudioSource> e : audioSourceIdMap.entrySet()) {
            AudioSource src = e.getValue();
            if (src.getStatus() == AudioSource.Status.Paused) {
                playSource(src);
            }
        }
    }

    @Override
    public void update(float tpf) {
        if (disposed) {
            return;
        }
        ++audioTick;
        long start = 0;
        for (int i = 0, max = Math.min(4, streams.size()); i < max; i++) {
            StreamPlayback stream = null;
            int channel = -1;
            for (Entry<Integer, StreamPlayback> entry : streams.entrySet()) {
                StreamPlayback next = entry.getValue();
                AudioSource source = audioSourceIdMap.get(entry.getKey());
                if (source.getStatus() != Status.Playing || next.finished || next.lastRefillTick == audioTick
                        || next.pending >= next.queueLimit) {
                    continue;
                }
                if (stream == null || next.pending < stream.pending
                        || (next.pending == stream.pending && next.lastRefillTick < stream.lastRefillTick)) {
                    stream = next;
                    channel = entry.getKey();
                }
            }
            if (stream == null) {
                break;
            }
            if (i == 0) {
                start = System.nanoTime();
            }
            stream.lastRefillTick = audioTick;
            AudioSource src = audioSourceIdMap.get(channel);
            AudioStream data = stream.data;
            boolean loop = src.isLooping() && data.isSeekable();
            boolean rewound = data.isEOF() && loop;
            if (rewound) {
                data.setTime(0);
            }
            int read = data.readSamples(stream.pcm, stream.bytes, stream.pcm.length - stream.bytes);
            if (read > 0) {
                stream.bytes += read;
            }
            int size = stream.bytes - stream.bytes % stream.frameBytes;
            if (size > 0) {
                stream.pending++;
                WebBinds.queueAudioChunk(ctxId, channel,
                        WebAudioDataUtils.getStreamChunk(data, stream.pcm, size), data.getSampleRate());
                stream.bytes -= size;
                System.arraycopy(stream.pcm, size, stream.pcm, 0, stream.bytes);
            } else if (read < 0 && (!loop || rewound)) {
                stream.finished = true;
                WebBinds.finishAudioStream(ctxId, channel);
            }
            // Don't let refilling a second stream compound a slow decode on the render thread.
            if (System.nanoTime() - start >= REFILL_BUDGET_NS) {
                break;
            }
        }
        if (!listenerDirty || listener == null) {
            return;
        }
        listenerDirty = false;
        Vector3f position = listener.getLocation();
        Quaternion rotation = listener.getRotation();
        if (listenerTransformValid && listenerLocation.equals(position)
                && listenerRotation.equals(rotation)) {
            return;
        }
        listenerLocation.set(position);
        listenerRotation.set(rotation);
        listenerRotation.getRotationColumn(2, listenerDirection);
        listenerRotation.getRotationColumn(1, listenerUp);
        sendListenerTransform(listenerLocation, listenerDirection, listenerUp);
        listenerTransformValid = true;
    }

    @Override
    public void updateListenerParam(Listener listener, ListenerParam param) {
        // Position and rotation are commonly assigned separately every frame.
        // Flush their final state once during the audio tick; unchanged assignments
        // avoid temporary direction and up vectors.
        if (listener == this.listener
                && (param == ListenerParam.Position || param == ListenerParam.Rotation)) {
            listenerDirty = true;
        }
    }

    private void sendListenerTransform(Vector3f pos, Vector3f dir, Vector3f up) {
        WebBinds.setAudioContextListener(getContextId(), pos.x, pos.y, pos.z, dir.x, dir.y, dir.z, up.x, up.y,
                up.z);
    }

    @Override
    public float getSourcePlaybackTime(AudioSource src) {
        if (src.getChannel() == -1) {
            return 0;
        }
        double duration = 0;
        if (src.getAudioData() instanceof AudioStream) {
            StreamPlayback stream = streams.get(src.getChannel());
            if (stream == null) {
                return 0;
            }
            float time = (float) stream.playedFrames / stream.data.getSampleRate();
            float length = stream.data.getDuration();
            return src.isLooping() && length > 0 ? time % length : time;
        } else if (src.getAudioData() instanceof com.jme3.audio.AudioBuffer) {
            com.jme3.audio.AudioBuffer buffer = (com.jme3.audio.AudioBuffer) src.getAudioData();
            duration = buffer.getDuration();
        } else {
            throw new UnsupportedOperationException("Unimplemented method 'getSourcePlaybackTime' for "
                    + src.getAudioData().getClass().getName());
        }

        float playBackRate = WebBindsAsync.getAudioPlaybackRate(getContextId(), src.getChannel());
        return (float) (playBackRate * duration);
    }

    @Override
    public void deleteFilter(Filter filter) {
    }

    /**
     * Applies a synthesized room response to positional sources with reverb enabled.
     * Reapply a mutable environment after editing its parameters.
     *
     * @param env room parameters, or null to disable the reverb send
     */
    @Override
    public void setEnvironment(Environment env) {
        if (env == null) {
            if (environment != null) {
                WebBinds.setContextAudioEnv(getContextId(), null, 0);
                environment = null;
            }
        } else if (!env.equals(environment)) {
            float[][] impulse = WebImpulse.generate(env, SAMPLE_RATE);
            WebBinds.setContextAudioEnv(getContextId(), WebAudioDataUtils.toChannels(impulse),
                    env.getRoomRolloffFactor());
            // Environment is mutable. Rebuild when a caller edits and reapplies the same object.
            environment = new Environment(env);
        }
    }

    @Override
    public void cleanup() {
        disposed = true;
        environment = null;
        if (listener != null) {
            listener.setRenderer(null);
        }
        listener = null;
        listenerDirty = false;
        listenerTransformValid = false;
        if (audioEndListener != null) {
            WebBinds.removeAudioEndListener(audioEndListener);
            audioEndListener = null;
        }
        if (audioChunkListener != null) {
            WebBinds.removeAudioChunkListener(audioChunkListener);
            audioChunkListener = null;
        }
        Runnable[] cleanupActions = freeMap.values().toArray(new Runnable[0]);
        freeMap.clear();
        for (Runnable cleanupAction : cleanupActions) {
            cleanupAction.run();
        }
        audioSourceIdMap.clear();
        audioDataIds.clear();
        otherIds.clear();
        if (ctxId != NativeObject.INVALID_ID) {
            WebBinds.freeAudioContext(ctxId);
            ctxId = NativeObject.INVALID_ID;
        }
    }
}
