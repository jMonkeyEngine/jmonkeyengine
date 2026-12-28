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
package com.jme3.web.input;

import com.jme3.cursors.plugins.JmeCursor;
import com.jme3.input.MouseInput;
import com.jme3.input.RawInputListener;
import com.jme3.input.event.MouseButtonEvent;
import com.jme3.input.event.MouseMotionEvent;
import com.jme3.web.WebBinds;
import java.util.ArrayList;
import java.util.List;
import org.teavm.jso.dom.events.Event;
import org.teavm.jso.dom.events.EventListener;
import org.teavm.jso.dom.events.MouseEvent;
import org.teavm.jso.dom.events.WheelEvent;

/**
 * Handles browser mouse input and pointer lock for the canvas.
 */
public class WebMouseInput implements MouseInput {
    private static final int MOUSE_POINTER_ID = -1;
    private boolean cursorVisible = true;
    private RawInputListener listener;
    private final WebJoyInput joyInput;
    private int positionX;
    private int positionY;
    private int wheelPos;
    private double wheelFraction;
    private boolean undefinedPos = true;
    private boolean initialized = false;
    private boolean pointerLockRequested = false;
    private final boolean[] pressedButtons = new boolean[3];
    private final List<MouseMotionEvent> mouseMotionEvents = new ArrayList<>();
    private final List<MouseButtonEvent> mouseButtonEvents = new ArrayList<>();
    @SuppressWarnings("rawtypes")
    private final EventListener webListener = new EventListener() {
        @Override
        public void handleEvent(Event evt) {
            handleWebEvent(evt);
        }
    };

    public WebMouseInput(WebJoyInput joyInput) {
        this.joyInput = joyInput;
    }

    @Override
    public void initialize() {
        WebBinds.addInputEventListener("mousemove", webListener);
        WebBinds.addInputEventListener("wheel", webListener);
        WebBinds.addInputEventListener("mousedown", webListener);
        WebBinds.addInputEventListener("mouseup", webListener);
        WebBinds.addInputEventListener("inputreset", webListener);
        WebBinds.togglePointerLock(false);

        initialized = true;
    }

    @Override
    public void destroy() {
        WebBinds.removeInputEventListener("mousemove", webListener);
        WebBinds.removeInputEventListener("wheel", webListener);
        WebBinds.removeInputEventListener("mousedown", webListener);
        WebBinds.removeInputEventListener("mouseup", webListener);
        WebBinds.removeInputEventListener("inputreset", webListener);
        pointerLockRequested = false;
        WebBinds.togglePointerLock(false);

        initialized = false;
    }

    @Override
    public boolean isInitialized() {
        return initialized;
    }

    private void handleWebEvent(Event evt) {
        if (listener == null) {
            return;
        }
        if ("inputreset".equals(evt.getType())) {
            releaseInputState();
            return;
        }
        if (evt.getType().equals("mousemove")) {
            MouseEvent ev = (MouseEvent) evt;

            int deltaX;
            int deltaY;

            if (isLocked() && !undefinedPos) { // captured pointer mode
                deltaX = (int) ev.getMovementX();
                deltaY = (int) ev.getMovementY();
                positionX += deltaX;
                positionY += deltaY;
            } else {
                int x = (int) ev.getClientX();
                int y = (int) ev.getClientY();

                deltaX = undefinedPos ? 0 : x - positionX;
                deltaY = undefinedPos ? 0 : y - positionY;
                positionX = x;
                positionY = y;
                undefinedPos = false;
            }

            MouseMotionEvent mme = new MouseMotionEvent((int) positionX, (int) positionY, (int) deltaX,
                    (int) deltaY, 0, 0);
            mme.setTime(getInputTimeNanos());
            if (onPointerMove(positionX, positionY, mme.getTime())) {
                return;
            }
            mouseMotionEvents.add(mme);
        } else if (evt.getType().equals("wheel")) {
            WheelEvent ev = (WheelEvent) evt;
            if (!isLocked()) {
                updatePointerPosition((MouseEvent) evt);
            }
            // DOM deltas are positive downward; MouseMotionEvent is positive upward.
            wheelFraction -= ev.getDeltaY();
            int wheelDelta = (int) wheelFraction;
            if (wheelDelta == 0) {
                return;
            }
            wheelFraction -= wheelDelta;
            wheelPos += wheelDelta;

            MouseMotionEvent mme = new MouseMotionEvent(positionX, positionY, 0, 0, wheelPos, wheelDelta);
            mme.setTime(getInputTimeNanos());

            mouseMotionEvents.add(mme);
        } else if (evt.getType().equals("mousedown")) {
            MouseEvent ev = (MouseEvent) evt;
            updatePointerPosition(ev);
            int button = ev.getButton();
            boolean isPressed = true;
            int jmeButton = KeyMapper.jsMouseButtonToJme(button);
            if (jmeButton != -1) {
                long time = getInputTimeNanos();
                if (onPointerDown(positionX, positionY, time)) {
                    return;
                }
                MouseButtonEvent mbe = new MouseButtonEvent(jmeButton, isPressed, (int) positionX,
                        (int) positionY);
                mbe.setTime(time);

                mouseButtonEvents.add(mbe);
                pressedButtons[jmeButton] = true;
            }
        } else if (evt.getType().equals("mouseup")) {
            MouseEvent ev = (MouseEvent) evt;
            updatePointerPosition(ev);
            int button = ev.getButton();
            boolean isPressed = false;
            int jmeButton = KeyMapper.jsMouseButtonToJme(button);
            if (jmeButton != -1) {
                long time = getInputTimeNanos();
                if (onPointerUp(positionX, positionY, time)) {
                    return;
                }
                MouseButtonEvent mbe = new MouseButtonEvent(jmeButton, isPressed, (int) positionX,
                        (int) positionY);
                mbe.setTime(time);

                mouseButtonEvents.add(mbe);
                pressedButtons[jmeButton] = false;
            }
        }
    }

    private void updatePointerPosition(MouseEvent event) {
        positionX = (int) event.getClientX();
        positionY = (int) event.getClientY();
        undefinedPos = false;
    }

    private boolean onPointerDown(float x, float y, long time) {
        return joyInput != null && joyInput.onPointerDown(MOUSE_POINTER_ID, x, y, time);
    }

    private boolean onPointerMove(float x, float y, long time) {
        return joyInput != null && joyInput.onPointerMove(MOUSE_POINTER_ID, x, y, time);
    }

    private boolean onPointerUp(float x, float y, long time) {
        return joyInput != null && joyInput.onPointerUp(MOUSE_POINTER_ID, x, y, time);
    }

    private void releaseInputState() {
        wheelFraction = 0;
        long time = getInputTimeNanos();
        if (joyInput != null) {
            joyInput.onPointerCancel(time);
        }
        for (int button = 0; button < pressedButtons.length; button++) {
            if (!pressedButtons[button]) {
                continue;
            }
            MouseButtonEvent event = new MouseButtonEvent(button, false, positionX, positionY);
            event.setTime(time);
            mouseButtonEvents.add(event);
            pressedButtons[button] = false;
        }
        undefinedPos = true;
    }

    private boolean isLocked() {
        return !cursorVisible;
    }

    @Override
    public void update() {
        boolean lock = !cursorVisible;
        if (lock != pointerLockRequested) {
            pointerLockRequested = lock;
            undefinedPos = true;
            WebBinds.togglePointerLock(lock);
        }

        for (MouseMotionEvent mme : mouseMotionEvents) {
            if (listener != null) {
                listener.onMouseMotionEvent(mme);
            }
        }
        mouseMotionEvents.clear();

        for (MouseButtonEvent mbe : mouseButtonEvents) {
            if (listener != null) {
                listener.onMouseButtonEvent(mbe);
            }
        }
        mouseButtonEvents.clear();
    }

    @Override
    public void setInputListener(RawInputListener listener) {
        this.listener = listener;
    }

    @Override
    public long getInputTimeNanos() {
        return System.nanoTime();
    }

    @Override
    public void setCursorVisible(boolean visible) {
        cursorVisible = visible;
    }

    @Override
    public int getButtonCount() {
        return 3;
    }

    @Override
    public void setNativeCursor(JmeCursor cursor) {
        // unsupported
    }
}
