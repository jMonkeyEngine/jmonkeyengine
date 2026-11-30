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
package com.jme3.input.ios;

import com.jme3.input.RawInputListenerAdapter;
import com.jme3.input.event.MouseButtonEvent;
import com.jme3.input.event.MouseMotionEvent;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.ngengine.libjglios.core.LibJGLIOSInputBridge;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MouseInputPrecisionTest {

    @Test
    void shouldScaleNativeMouseCoordinates() {
        IosInputHandler input = new IosInputHandler();
        input.setInputSize(1000, 800, 500, 400);
        List<MouseMotionEvent> motion = new ArrayList<>();
        List<MouseButtonEvent> buttons = new ArrayList<>();
        input.setInputListener(new RawInputListenerAdapter() {
            @Override
            public void onMouseMotionEvent(MouseMotionEvent event) {
                motion.add(event);
            }

            @Override
            public void onMouseButtonEvent(MouseButtonEvent event) {
                buttons.add(event);
            }
        });
        input.dispatchBridgeEvent(new int[]{LibJGLIOSInputBridge.EVENT_MOUSE_MOTION},
                new float[]{0.75f, 0.75f, 0.5f, -0.5f}, 1);
        input.dispatchBridgeEvent(new int[]{LibJGLIOSInputBridge.EVENT_MOUSE_BUTTON, 1, 1},
                new float[]{0.75f, 0.75f}, 2);
        input.dispatchQueuedEvents();

        assertEquals(1, motion.size());
        assertEquals(1, motion.get(0).getDX());
        assertEquals(1, motion.get(0).getDY());
        assertEquals(2, motion.get(0).getX());
        assertEquals(799, motion.get(0).getY());
        assertEquals(1, buttons.size());
        assertEquals(motion.get(0).getX(), buttons.get(0).getX());
        assertEquals(motion.get(0).getY(), buttons.get(0).getY());
    }
}
