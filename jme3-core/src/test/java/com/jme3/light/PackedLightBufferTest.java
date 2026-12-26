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
import com.jme3.util.BufferUtils;
import com.jme3.vulkan.alloc.MemoryAllocator;
import com.jme3.vulkan.buffer.DataBuffer;
import com.jme3.vulkan.buffer.GpuBuffer;
import com.jme3.vulkan.frames.FrameCycle;
import com.jme3.vulkan.scene.Scene;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class PackedLightBufferTest {

    private static final float EPSILON = 1e-6f;

    private final List<GpuBuffer> created = new ArrayList<>();
    private int destroyed;
    private final MemoryAllocator allocator = (MemoryAllocator) Proxy.newProxyInstance(getClass().getClassLoader(),
            new Class<?>[] {MemoryAllocator.class}, (p, m, a) -> {
                if (m.getName().equals("createBuffer")) {
                    GpuBuffer b = buffer((Integer) a[1]);
                    created.add(b);
                    return b;
                }
                throw new UnsupportedOperationException(m.getName());
            });

    private GpuBuffer buffer(int capacity) {
        DataBuffer data = new DataBuffer(BufferUtils.createByteBuffer(capacity));
        return (GpuBuffer) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {GpuBuffer.class},
                (p, m, a) -> {
                    switch (m.getName()) {
                        case "cache": return data;
                        case "capacity": return capacity;
                        case "flushCache": return null;
                        case "destroy": destroyed++; return null;
                        case "hashCode": return System.identityHashCode(p);
                        case "equals": return p == a[0];
                        case "toString": return "FakeBuffer";
                        default: throw new UnsupportedOperationException(m.getName());
                    }
                });
    }

    private static float floatAt(GpuBuffer buffer, int light, int vec4, int component) {
        return buffer.cache().getBytes().getFloat(16 + light * 64 + vec4 * 16 + component * 4);
    }

    private static int count(GpuBuffer buffer) {
        return buffer.cache().getBytes().getInt(0);
    }

    private static GpuBuffer update(PackedLightBuffer buffer) {
        buffer.update(null);
        return buffer.getBuffer();
    }

    @Test
    public void testPropertiesAreWritten() {
        Lights lights = Lights.get(new Scene());
        PackedLightBuffer buffer = new PackedLightBuffer(allocator, new FrameCycle(1), 4);
        lights.addListener(buffer);
        lights.createSpot()
                .setColor(new ColorRGBA(2f, 0.5f, 0.25f, 1f))
                .setPosition(1f, 2f, 3f)
                .setDirection(0f, -2f, 0f)
                .setRadius(10f)
                .setAngles(0.2f, 0.4f);
        GpuBuffer device = update(buffer);
        assertEquals(1, count(device));
        assertEquals(16 + 64, buffer.size());
        assertEquals(2f, floatAt(device, 0, 0, 0));
        assertEquals(3f, floatAt(device, 0, 1, 2));
        assertEquals(10f, floatAt(device, 0, 1, 3));
        assertEquals(-1f, floatAt(device, 0, 2, 1));
        assertEquals(Light.Type.Spot.getId(), floatAt(device, 0, 2, 3));
        assertEquals(FastMath.cos(0.2f), floatAt(device, 0, 3, 0), EPSILON);
        assertEquals(FastMath.cos(0.4f), floatAt(device, 0, 3, 1), EPSILON);
    }

    @Test
    public void testLightsPresentWhenListeningArePacked() {
        Lights lights = Lights.get(new Scene());
        lights.createPoint().setRadius(4f);
        PackedLightBuffer buffer = new PackedLightBuffer(allocator, new FrameCycle(1), 4);
        lights.addListener(buffer);
        GpuBuffer device = update(buffer);
        assertEquals(1, count(device));
        assertEquals(4f, floatAt(device, 0, 1, 3));
    }

    @Test
    public void testOnlyTheChangedPropertyIsWritten() {
        Lights lights = Lights.get(new Scene());
        PackedLightBuffer buffer = new PackedLightBuffer(allocator, new FrameCycle(1), 4);
        lights.addListener(buffer);
        Light light = lights.createPoint().setRadius(5f);
        // a value written behind the light's back survives changes to its other properties
        buffer.getData().putFloat(16 + 16, 99f);
        light.setRadius(6f);
        GpuBuffer device = update(buffer);
        assertEquals(99f, floatAt(device, 0, 1, 0));
        assertEquals(6f, floatAt(device, 0, 1, 3));
    }

    @Test
    public void testRemovalKeepsLightsContiguous() {
        Lights lights = Lights.get(new Scene());
        PackedLightBuffer buffer = new PackedLightBuffer(allocator, new FrameCycle(1), 4);
        lights.addListener(buffer);
        Light a = lights.createPoint().setRadius(1f);
        Light b = lights.createPoint().setRadius(2f);
        Light c = lights.createPoint().setRadius(3f);
        a.remove();
        assertEquals(2, buffer.count());
        assertEquals(0, buffer.indexOf(c), "the last light fills the gap");
        assertEquals(1, buffer.indexOf(b));
        c.setRadius(7f);
        GpuBuffer device = update(buffer);
        assertEquals(2, count(device));
        assertEquals(7f, floatAt(device, 0, 1, 3));
        assertEquals(2f, floatAt(device, 1, 1, 3));
        // the new light may reuse a's id
        Light d = lights.createPoint().setRadius(8f);
        assertEquals(2, buffer.indexOf(d));
        assertEquals(8f, floatAt(update(buffer), 2, 1, 3));
    }

    @Test
    public void testGrowthKeepsLights() {
        Lights lights = Lights.get(new Scene());
        PackedLightBuffer buffer = new PackedLightBuffer(allocator, new FrameCycle(1), 1);
        lights.addListener(buffer);
        lights.createDirectional().setColor(new ColorRGBA(0.1f, 0.2f, 0.3f, 1f));
        update(buffer);
        for (int i = 0; i < 20; i++) {
            lights.createPoint().setRadius(i + 1);
        }
        assertTrue(buffer.capacity() >= 21);
        GpuBuffer device = update(buffer);
        assertTrue(device.capacity() >= 16 + 21 * 64);
        assertEquals(21, count(device));
        assertEquals(0.2f, floatAt(device, 0, 0, 1), EPSILON);
        assertEquals(20f, floatAt(device, 20, 1, 3));
    }

    @Test
    public void testOutgrownBufferIsDestroyedOnceItsFrameIsDone() {
        FrameCycle frames = new FrameCycle(1);
        Lights lights = Lights.get(new Scene());
        PackedLightBuffer buffer = new PackedLightBuffer(allocator, frames, 1);
        lights.addListener(buffer);
        lights.createPoint();
        update(buffer);
        lights.createPoint();
        update(buffer);
        assertEquals(0, destroyed, "draws recorded this frame may still read the outgrown buffer");
        frames.advance();
        update(buffer);
        assertEquals(1, destroyed);
    }

    @Test
    public void testEachFrameInFlightIsUpdated() {
        FrameCycle frames = new FrameCycle(2);
        Lights lights = Lights.get(new Scene());
        PackedLightBuffer buffer = new PackedLightBuffer(allocator, frames, 4);
        lights.addListener(buffer);
        Light light = lights.createPoint().setRadius(5f);
        GpuBuffer frame0 = update(buffer);
        frames.advance();
        GpuBuffer frame1 = update(buffer);
        assertNotSame(frame0, frame1);
        assertEquals(5f, floatAt(frame1, 0, 1, 3));
        light.setRadius(7f);
        assertSame(frame1, update(buffer));
        assertEquals(7f, floatAt(frame1, 0, 1, 3));
        assertEquals(5f, floatAt(frame0, 0, 1, 3), "frames in flight are not written to");
        frames.advance();
        assertSame(frame0, update(buffer));
        assertEquals(7f, floatAt(frame0, 0, 1, 3));
        assertEquals(2, created.size());
    }

    @Test
    public void testDifferentListenersKeepTheSameLights() {
        Lights lights = Lights.get(new Scene());
        PackedLightBuffer first = new PackedLightBuffer(allocator, new FrameCycle(1), 4);
        PackedLightBuffer second = new PackedLightBuffer(allocator, new FrameCycle(1), 4);
        lights.addListener(first);
        lights.createAmbient().setColor(new ColorRGBA(0.5f, 0f, 0f, 1f));
        lights.addListener(second);
        assertEquals(0.5f, floatAt(update(first), 0, 0, 0));
        assertEquals(0.5f, floatAt(update(second), 0, 0, 0));
    }

    @Test
    public void testClearAndDestroy() {
        Lights lights = Lights.get(new Scene());
        PackedLightBuffer buffer = new PackedLightBuffer(allocator, new FrameCycle(1), 2);
        lights.addListener(buffer);
        lights.createAmbient();
        update(buffer);
        lights.clear();
        assertEquals(0, count(update(buffer)));
        assertEquals(16, buffer.size());
        lights.removeListener(buffer);
        buffer.destroy();
        assertEquals(1, destroyed);
        assertThrows(IllegalStateException.class, buffer::getBuffer);
    }

    @Test
    public void testBufferMustBeUpdatedBeforeRead() {
        PackedLightBuffer buffer = new PackedLightBuffer(allocator, new FrameCycle(1), 1);
        assertThrows(IllegalStateException.class, buffer::getBuffer);
    }

}
