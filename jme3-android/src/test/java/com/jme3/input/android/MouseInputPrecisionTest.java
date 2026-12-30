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
package com.jme3.input.android;

import android.view.MotionEvent;
import android.view.View;
import com.jme3.input.RawInputListenerAdapter;
import com.jme3.input.event.MouseMotionEvent;
import com.jme3.input.event.TouchEvent;
import com.jme3.system.AppSettings;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MouseInputPrecisionTest {

    @Test
    void shouldAccumulateScaledCapturedMotionAndResetOnRelease() {
        AndroidInputHandler handler = mock(AndroidInputHandler.class);
        View view = mock(View.class);
        when(handler.getView()).thenReturn(view);
        when(view.getWidth()).thenReturn(100);
        when(view.getHeight()).thenReturn(100);
        AppSettings settings = new AppSettings(false);
        settings.setResolution(200, 50);

        AndroidMouseInput26 input = new AndroidMouseInput26(handler);
        input.loadSettings(settings);
        List<MouseMotionEvent> reported = new ArrayList<>();
        input.setInputListener(new RawInputListenerAdapter() {
            @Override
            public void onMouseMotionEvent(MouseMotionEvent event) {
                reported.add(event);
            }
        });
        MotionEvent motion = mock(MotionEvent.class);
        when(motion.getAction()).thenReturn(MotionEvent.ACTION_MOVE);
        when(motion.getX()).thenReturn(0.25f, 0.25f, -0.25f, -0.25f, 0.25f, 0.25f);
        when(motion.getY()).thenReturn(-1f, -1f, 1f, 1f, -1f, -1f);
        for (int i = 0; i < 5; i++) {
            input.onCapturedPointer(motion);
        }
        input.setCursorVisible(true);
        input.setCursorVisible(false);
        input.onCapturedPointer(motion);
        input.update();

        assertEquals(6, reported.size());
        assertEquals(List.of(0, 1, 0, -1, 0, 0), reported.stream().map(MouseMotionEvent::getDX).toList());
        assertEquals(List.of(0, -1, 0, 1, 0, 0), reported.stream().map(MouseMotionEvent::getDY).toList());
    }

    @Test
    void shouldReportSubpixelTouchMotionWhenItCrossesAPixel() {
        AndroidTouchInput input = new AndroidTouchInput(null);
        input.setSimulateMouse(true);
        TouchEvent touch = new TouchEvent();

        touch.set(TouchEvent.Type.MOVE, 10.75f, 20.25f, 0.5f, -0.5f);
        MouseMotionEvent first = (MouseMotionEvent) input.generateMouseEvent(touch);
        assertEquals(0, first.getDX());
        assertEquals(0, first.getDY());

        touch.set(TouchEvent.Type.MOVE, 11.25f, 19.75f, 0.5f, -0.5f);
        MouseMotionEvent second = (MouseMotionEvent) input.generateMouseEvent(touch);
        assertEquals(1, second.getDX());
        assertEquals(-1, second.getDY());
    }
}
