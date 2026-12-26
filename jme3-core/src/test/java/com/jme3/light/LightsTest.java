/*
 * Copyright (c) 2009-2026 jMonkeyEngine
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
package com.jme3.light;

import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.vulkan.scene.Scene;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class LightsTest {

    /**
     * Records every notification as a string.
     */
    private static class Recorder implements LightListener {

        final List<String> events = new ArrayList<>();

        @Override
        public void onLightAdded(Light light) {
            events.add("added " + light.getId());
        }

        @Override
        public void onLightChanged(Light light, Light.Property property) {
            events.add(property + " " + light.getId());
        }

        @Override
        public void onLightRemoved(Light light, int id) {
            assertFalse(light.isValid());
            events.add("removed " + id);
        }

    }

    @Test
    public void testProperties() {
        Lights lights = Lights.get(new Scene());
        Light spot = lights.createSpot()
                .setColor(new ColorRGBA(2f, 0.5f, 0.25f, 1f))
                .setPosition(1f, 2f, 3f)
                .setDirection(0f, -2f, 0f)
                .setRadius(10f)
                .setAngles(0.2f, 0.4f);
        assertEquals(Light.Type.Spot, spot.getType());
        assertEquals(new ColorRGBA(2f, 0.5f, 0.25f, 1f), spot.getColor());
        assertEquals(new Vector3f(1f, 2f, 3f), spot.getPosition());
        assertEquals(new Vector3f(0f, -1f, 0f), spot.getDirection(), "direction is normalized");
        assertEquals(10f, spot.getRadius());
        assertEquals(0.2f, spot.getInnerAngle());
        assertEquals(0.4f, spot.getOuterAngle());
    }

    @Test
    public void testListenersAreToldTheExactPropertyChanged() {
        Lights lights = Lights.get(new Scene());
        Recorder r = new Recorder();
        lights.addListener(r);
        Light light = lights.createPoint();
        light.setRadius(3f);
        light.setPosition(1f, 0f, 0f);
        light.setColor(ColorRGBA.Red);
        light.setDirection(0f, 1f, 0f);
        light.setAngles(0.1f, 0.2f);
        light.setType(Light.Type.Spot);
        light.remove();
        assertEquals(List.of("added 0", "Radius 0", "Position 0", "Color 0", "Direction 0", "Angles 0",
                "Type 0", "removed 0"), r.events);
    }

    @Test
    public void testUnchangedValuesAreNotReported() {
        Lights lights = Lights.get(new Scene());
        Light light = lights.createPoint().setRadius(3f).setPosition(1f, 2f, 3f);
        Recorder r = new Recorder();
        lights.addListener(r);
        r.events.clear();
        light.setRadius(3f);
        light.setPosition(1f, 2f, 3f);
        light.setDirection(0f, 0f, 5f); // normalizes to the default
        light.setType(Light.Type.Point);
        assertTrue(r.events.isEmpty(), r.events.toString());
    }

    @Test
    public void testAddedListenerIsToldOfPresentLights() {
        Lights lights = Lights.get(new Scene());
        lights.createAmbient();
        lights.createDirectional();
        Recorder r = new Recorder();
        lights.addListener(r);
        lights.addListener(r); // adding twice does nothing
        assertEquals(List.of("added 0", "added 1"), r.events);
        lights.removeListener(r);
        lights.createPoint();
        assertEquals(2, r.events.size());
    }

    @Test
    public void testIdsAreStableAndReused() {
        Lights lights = Lights.get(new Scene());
        Light a = lights.createPoint();
        Light b = lights.createPoint();
        Light c = lights.createPoint();
        assertEquals(3, lights.getIdCapacity());
        a.remove();
        assertFalse(a.isValid());
        assertThrows(IllegalStateException.class, a::getRadius);
        assertThrows(IllegalStateException.class, a::getId);
        assertEquals(1, b.getId());
        assertEquals(2, c.getId());
        assertEquals(2, lights.count());
        assertSame(c, lights.get(0), "the last light fills the gap");
        assertEquals(0, lights.createPoint().getId());
        a.remove(); // removing twice does nothing
        assertEquals(3, lights.count());
    }

    @Test
    public void testIteratorRemoval() {
        Lights lights = Lights.get(new Scene());
        for (int i = 1; i <= 4; i++) {
            lights.createPoint().setRadius(i);
        }
        for (Iterator<Light> it = lights.iterator(); it.hasNext();) {
            if (it.next().getRadius() % 2 == 0) {
                it.remove();
            }
        }
        List<Float> radii = new ArrayList<>();
        for (Light l : lights) {
            radii.add(l.getRadius());
        }
        assertEquals(2, radii.size());
        assertTrue(radii.contains(1f) && radii.contains(3f));
    }

    @Test
    public void testClear() {
        Lights lights = Lights.get(new Scene());
        Light a = lights.createAmbient();
        Light b = lights.createPoint();
        Recorder r = new Recorder();
        lights.addListener(r);
        r.events.clear();
        lights.clear();
        assertFalse(a.isValid() || b.isValid());
        assertEquals(0, lights.count());
        assertEquals(2, r.events.size());
    }

    @Test
    public void testValidation() {
        Lights lights = Lights.get(new Scene());
        assertThrows(UnsupportedOperationException.class, () -> lights.create(Light.Type.Probe));
        Light light = lights.createSpot();
        assertThrows(UnsupportedOperationException.class, () -> light.setType(Light.Type.Probe));
        assertThrows(IllegalArgumentException.class, () -> light.setDirection(Vector3f.ZERO));
        assertThrows(IllegalArgumentException.class, () -> light.setRadius(0f));
        assertThrows(IllegalArgumentException.class, () -> light.setAngles(0.5f, 0.4f));
        assertThrows(IllegalArgumentException.class, () -> light.setOuterAngle(FastMath.HALF_PI));
        light.setInnerAngle(0.1f);
        assertEquals(0.1f, light.getInnerAngle());
        assertEquals(FastMath.QUARTER_PI, light.getOuterAngle());
    }

    @Test
    public void testSceneComponent() {
        Scene scene = new Scene();
        Lights lights = Lights.get(scene);
        assertSame(lights, Lights.get(scene));
        assertSame(lights, scene.createPointLight().getLights());
        assertSame(lights, scene.createAmbientLight().getLights());
    }

    @Test
    public void testMergeCopiesLights() {
        Scene src = new Scene();
        Lights.get(src).createPoint().setRadius(4f).setColor(ColorRGBA.Green);
        Scene dst = new Scene();
        Lights.get(dst).createAmbient();
        Recorder r = new Recorder();
        Lights.get(dst).addListener(r);
        r.events.clear();
        dst.merge(src);
        Lights lights = Lights.get(dst);
        assertEquals(2, lights.count());
        Light copy = lights.get(1);
        assertEquals(Light.Type.Point, copy.getType());
        assertEquals(4f, copy.getRadius());
        assertEquals(ColorRGBA.Green, copy.getColor());
        assertEquals(List.of("added 1"), r.events);
        assertEquals(1, Lights.get(src).count(), "the source keeps its lights");
    }

}
