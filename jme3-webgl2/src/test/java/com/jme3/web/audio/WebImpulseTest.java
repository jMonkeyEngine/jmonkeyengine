package com.jme3.web.audio;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jme3.audio.Environment;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class WebImpulseTest {
    private static final int RATE = 44100;

    @Test
    void presetsHaveDistinctStereoResponsesAndCopiesSoundTheSame() {
        Set<Integer> lengths = new HashSet<>();
        for (Environment room : new Environment[] {Environment.Garage, Environment.Dungeon,
                Environment.Cavern, Environment.AcousticLab, Environment.Closet}) {
            float[][] impulse = WebImpulse.generate(room, RATE);
            final float[][] copy = WebImpulse.generate(new Environment(room), RATE);
            assertEquals(2, impulse.length);
            assertTrue(lengths.add(impulse[0].length));
            assertFalse(Arrays.equals(impulse[0], impulse[1]));
            for (int i = 0; i < impulse.length; i++) {
                assertArrayEquals(impulse[i], copy[i]);
                assertEquals(Math.round(room.getReflectDelay() * RATE), firstArrival(impulse[i]));
                double energy = energy(impulse[i], 0, impulse[i].length);
                assertTrue(energy > 0 && Double.isFinite(energy));
            }
        }
    }

    @Test
    void customRoomHonorsDelaysGainAndDecay() {
        int rate = 48000;
        Environment room = new Environment(1, 1, 0.5f, 1, 1, 1, 0, 0.02f, 1, 0.01f);
        float[] response = WebImpulse.generate(room, rate)[0];
        int late = 1440;
        assertEquals(late, firstArrival(response));
        assertEquals(late + rate, response.length);
        double initial = energy(response, late, rate / 10);
        double halfway = energy(response, late + rate / 2, rate / 10);
        assertEquals(-30.0, 10 * Math.log10(halfway / initial), 1.0);

        room.setGain(0.25f);
        float[] quieter = WebImpulse.generate(room, rate)[0];
        assertEquals(initial / 4, energy(quieter, late, rate / 10), 1e-6);
        room.setGain(0);
        assertEquals(0, energy(WebImpulse.generate(room, rate)[0], 0, response.length));
    }

    @Test
    void earlyReflectionRespectsBrightnessEvenWithoutALateTail() {
        Environment room = new Environment(0, 0, 1, 0, 1, 1, 0.5f, 0, 0, 0);
        float[] dark = WebImpulse.generate(room, RATE)[0];
        assertEquals(0.25f, dark[0]);
        assertEquals(0.25f, dark[1]);
        room.setGainHf(1);
        float[] bright = WebImpulse.generate(room, RATE)[0];
        assertEquals(0.5f, bright[0]);
        assertEquals(0, bright[1]);
    }

    @Test
    void airAbsorptionCanLimitHighFrequencyDecay() {
        Environment room = new Environment(Environment.Garage);
        room.setDecayHFRatio(2);
        room.setAirAbsorbGainHf(0.9f);
        room.setDecayHfLimit(false);
        int unconstrained = WebImpulse.generate(room, RATE)[0].length;
        room.setDecayHfLimit(true);
        assertTrue(WebImpulse.generate(room, RATE)[0].length < unconstrained);
    }

    private static int firstArrival(float[] samples) {
        for (int i = 0; i < samples.length; i++) {
            if (samples[i] != 0) {
                return i;
            }
        }
        return -1;
    }

    private static double energy(float[] samples, int from, int count) {
        double energy = 0;
        for (int i = from; i < from + count; i++) {
            energy += samples[i] * samples[i];
        }
        return energy;
    }
}
