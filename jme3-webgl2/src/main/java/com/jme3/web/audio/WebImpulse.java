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

import com.jme3.audio.Environment;
import java.util.Random;

/**
 * Approximates an EFX room with a stereo impulse response for Web Audio.
 * The direct sound has its own path, so the response contains reflections only.
 */
final class WebImpulse {
    private static final double SPEED_OF_SOUND = 343.0;
    private static final double LOG_RT60 = Math.log(0.001);

    private WebImpulse() {
    }

    /**
     * Synthesizes two repeatable, decorrelated channels at the context sample rate.
     * Delays and decay times are in seconds. Bound allocations even for malformed custom rooms.
     */
    static float[][] generate(Environment room, int sampleRate) {
        int first = Math.round(limit(room.getReflectDelay(), 0, 0.3f) * sampleRate);
        int late = first + Math.round(limit(room.getLateReverbDelay(), 0, 0.1f) * sampleRate);
        double decay = limit(room.getDecayTime(), 0.1f, 20);
        double trebleDecay = decay * limit(room.getDecayHFRatio(), 0.1f, 2);
        double absorption = limit(room.getAirAbsorbGainHf(), 0.892f, 1);
        if (room.isDecayHfLimit() && absorption < 1) {
            // Air absorption is an amplitude ratio per metre travelled.
            double airDecay = LOG_RT60 / (SPEED_OF_SOUND * Math.log(absorption));
            trebleDecay = Math.min(trebleDecay, airDecay);
        }

        int tail = (int) Math.ceil(sampleRate * Math.max(decay, trebleDecay));
        float[][] channels = new float[2][late + tail];
        for (int channel = 0; channel < channels.length; channel++) {
            Random random = new Random(0x4a4d4500L + channel);
            addReflections(channels[channel], room, random, first, late);
            addTail(channels[channel], room, random, late, sampleRate, decay, trebleDecay);
        }
        return channels;
    }

    private static void addReflections(float[] output, Environment room, Random random, int first, int late) {
        float gain = limit(room.getGain(), 0, 1) * limit(room.getReflectGain(), 0, 3.16f);
        float diffusion = limit(room.getDiffusion(), 0, 1);
        int taps = Math.min(late - first, 1 + Math.round(15 * limit(room.getDensity(), 0, 1)));
        // Keep the first arrival fixed. Scatter the other echoes before the diffuse tail.
        float level = gain / (float) Math.sqrt(1 + Math.max(0, taps - 1) * diffusion * diffusion);
        float brightness = limit(room.getGainHf(), 0, 1);
        addEcho(output, first, level, brightness);
        for (int i = 1; i < taps; i++) {
            int offset = (int) ((i + random.nextDouble()) * (late - first) / taps);
            float echo = random.nextBoolean() ? level * diffusion : -level * diffusion;
            addEcho(output, first + offset, echo, brightness);
        }
    }

    private static void addEcho(float[] output, int offset, float gain, float brightness) {
        // A two-tap filter preserves the low-frequency gain and attenuates the treble.
        float delayed = 0.5f * gain * (1 - brightness);
        output[offset] += gain - delayed;
        output[offset + 1] += delayed;
    }

    private static void addTail(float[] output, Environment room, Random random, int late, int rate,
            double decay, double trebleDecay) {
        // RT60 is a 60 dB amplitude drop. Compute the two per-sample multipliers only once.
        double lowStep = Math.exp(LOG_RT60 / (rate * decay));
        double highStep = Math.exp(LOG_RT60 / (rate * trebleDecay));
        double lowPass = Math.exp(-2 * Math.PI * 5000 / rate);
        double density = 0.05 + 0.95 * limit(room.getDensity(), 0, 1);
        double diffusion = limit(room.getDiffusion(), 0, 1);
        double probability = density * (0.1 + 0.9 * diffusion);
        double gain = limit(room.getGain(), 0, 1) * limit(room.getLateReverbGain(), 0, 10);
        // Scale the noise to constant energy for different decay times and sample rates.
        double low = gain * Math.sqrt(3 * (1 - lowStep * lowStep) / probability);
        double high = low * limit(room.getGainHf(), 0, 1);
        double filtered = 0;
        for (int i = late; i < output.length; i++) {
            double noise = random.nextDouble() < probability ? 2 * random.nextDouble() - 1 : 0;
            filtered += (1 - lowPass) * (noise - filtered);
            output[i] += (float) (filtered * low + (noise - filtered) * high);
            low *= lowStep;
            high *= highStep;
        }
    }

    private static float limit(float value, float min, float max) {
        return Float.isFinite(value) ? Math.max(min, Math.min(max, value)) : min;
    }
}
