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

import com.jme3.input.MouseInput;
import com.jme3.input.RawInputListener;
import com.jme3.input.TouchInput;
import com.jme3.input.event.MouseButtonEvent;
import com.jme3.input.event.MouseMotionEvent;
import com.jme3.input.event.TouchEvent;
import com.jme3.system.AppSettings;
import com.jme3.web.WebBinds;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.teavm.jso.dom.events.Event;
import org.teavm.jso.dom.events.EventListener;
import org.teavm.jso.dom.html.HTMLCanvasElement;

/**
 * Dispatches canvas touches and optional emulated mouse events.
 */
public class WebTouchInput implements TouchInput {
    private final Supplier<HTMLCanvasElement> canvasSupplier;
    private RawInputListener listener;
    private final WebJoyInput joyInput;
    private boolean initialized = false;
    private boolean simulateMouse;
    private boolean simulateKeyboard;
    private final boolean flipX;
    private final boolean flipY;
    @SuppressWarnings("rawtypes")
    private final EventListener webListener = new EventListener() {
        @Override
        public void handleEvent(Event evt) {
            handleWebEvent(evt);
        }
    };

    private static final class TouchStatus {
        private boolean undefinedPos = true;
        private int positionX;
        private int positionY;
        private boolean dispatched;
    }

    private final Map<Integer, TouchStatus> touchStatus = new HashMap<>();
    private int simulatedMousePointerId = -1;
    private final List<MouseMotionEvent> mouseMotionEvents = new ArrayList<>();
    private final List<MouseButtonEvent> mouseButtonEvents = new ArrayList<>();

    private final List<TouchEvent> touchEvents = new ArrayList<>();

    public WebTouchInput(Supplier<HTMLCanvasElement> canvasSupplier, AppSettings settings,
            WebJoyInput joyInput) {
        this.canvasSupplier = canvasSupplier;
        this.joyInput = joyInput;
        this.setSimulateMouse(settings.isEmulateMouse());
        this.setSimulateKeyboard(settings.isEmulateKeyboard());
        flipX = settings.isEmulateMouseFlipX();
        flipY = settings.isEmulateMouseFlipY();
    }

    @Override
    public void initialize() {
        WebBinds.addInputEventListener("touchstart", webListener);
        WebBinds.addInputEventListener("touchmove", webListener);
        WebBinds.addInputEventListener("touchcancel", webListener);
        WebBinds.addInputEventListener("touchend", webListener);
        WebBinds.addInputEventListener("inputreset", webListener);

        initialized = true;
    }

    @Override
    public void update() {
        for (TouchEvent te : touchEvents) {
            if (listener != null) {
                listener.onTouchEvent(te);
            }
        }
        touchEvents.clear();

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
    public void destroy() {
        WebBinds.removeInputEventListener("touchstart", webListener);
        WebBinds.removeInputEventListener("touchmove", webListener);
        WebBinds.removeInputEventListener("touchcancel", webListener);
        WebBinds.removeInputEventListener("touchend", webListener);
        WebBinds.removeInputEventListener("inputreset", webListener);
        cancelInputState();

        initialized = false;
    }

    @Override
    public boolean isInitialized() {
        return initialized;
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
    public void setSimulateMouse(boolean simulate) {
        simulateMouse = simulate;
    }

    @Override
    public boolean isSimulateMouse() {
        return simulateMouse;
    }

    @Override
    public void setSimulateKeyboard(boolean simulate) {
        simulateKeyboard = simulate;
    }

    @Override
    public boolean isSimulateKeyboard() {
        return simulateKeyboard;
    }

    @Override
    public void setOmitHistoricEvents(boolean dontSendHistory) {
    }

    private TouchStatus getTouchStatus(int pointerId) {
        TouchStatus status = touchStatus.get(pointerId);
        if (status == null) {
            status = new TouchStatus();
            touchStatus.put(pointerId, status);
        }
        return status;
    }

    private void scheduleEvent(TouchEvent.Type t, BrowserTouchEvent ev, boolean simulateMouse) {
        int nTouches = ev.getNumChangedTouches();
        HTMLCanvasElement canvas = canvasSupplier.get();
        for (int i = 0; i < nTouches; i++) {
            BrowserTouch touch = ev.getChangedTouch(i);
            int pointerId = (int) touch.getIdentifier();
            TouchStatus s = getTouchStatus(pointerId);
            if (t == TouchEvent.Type.DOWN) {
                s.undefinedPos = true;
            }
            int x = touch.getClientX();
            int y = touch.getClientY();

            final int deltaX = s.undefinedPos ? 0 : x - s.positionX;
            final int deltaY = s.undefinedPos ? 0 : y - s.positionY;

            s.positionX = x;
            s.positionY = y;
            s.undefinedPos = false;

            long time = getInputTimeNanos();
            boolean consumed = false;
            if (joyInput != null) {
                if (t == TouchEvent.Type.DOWN) {
                    consumed = joyInput.onPointerDown(pointerId, x, y, time);
                } else if (t == TouchEvent.Type.MOVE) {
                    consumed = joyInput.onPointerMove(pointerId, x, y, time);
                } else if (t == TouchEvent.Type.UP) {
                    consumed = joyInput.onPointerUp(pointerId, x, y, time);
                }
            }
            if (consumed) {
                if (t == TouchEvent.Type.UP) {
                    touchStatus.remove(pointerId);
                    if (simulatedMousePointerId == pointerId) {
                        simulatedMousePointerId = -1;
                    }
                }
                continue;
            }
            s.dispatched = true;
            TouchEvent te = new TouchEvent(t, x, y, deltaX, deltaY);
            te.setTime(time);
            te.setPressure(touch.getForce());
            te.setPointerId(pointerId);
            touchEvents.add(te);

            if (simulateMouse && t == TouchEvent.Type.DOWN && simulatedMousePointerId < 0) {
                simulatedMousePointerId = pointerId;
            }
            if (simulateMouse && simulatedMousePointerId == pointerId) {
                if (canvas != null) {
                    if (flipX) {
                        x = canvas.getClientWidth() - x;
                    }
                    if (flipY) {
                        y = canvas.getClientHeight() - y;
                    }
                }
                if (t == TouchEvent.Type.DOWN) {
                    MouseButtonEvent mev = new MouseButtonEvent(MouseInput.BUTTON_LEFT, true, x, y);
                    mev.setTime(time);
                    mouseButtonEvents.add(mev);
                } else if (t == TouchEvent.Type.UP) {
                    MouseButtonEvent mev = new MouseButtonEvent(MouseInput.BUTTON_LEFT, false, x, y);
                    mev.setTime(time);
                    mouseButtonEvents.add(mev);
                } else if (t == TouchEvent.Type.MOVE) {
                    int mouseDx = canvas != null && flipX ? -deltaX : deltaX;
                    int mouseDy = canvas != null && flipY ? -deltaY : deltaY;
                    MouseMotionEvent mev = new MouseMotionEvent(x, y, mouseDx, mouseDy, 0, 0);
                    mev.setTime(time);

                    mouseMotionEvents.add(mev);
                }
            }

            if (t == TouchEvent.Type.UP) {
                touchStatus.remove(pointerId);
                if (simulatedMousePointerId == pointerId) {
                    simulatedMousePointerId = -1;
                }
            }
        }
    }

    private void handleWebEvent(Event evt) {
        if (evt.getType().equals("inputreset")) {
            cancelInputState();
            return;
        }

        if (evt.getType().equals("touchstart")) {
            scheduleEvent(TouchEvent.Type.DOWN, (BrowserTouchEvent) evt, this.isSimulateMouse());
        } else if (evt.getType().equals("touchcancel")) {
            scheduleEvent(TouchEvent.Type.UP, (BrowserTouchEvent) evt, this.isSimulateMouse());
        } else if (evt.getType().equals("touchend")) {
            scheduleEvent(TouchEvent.Type.UP, (BrowserTouchEvent) evt, this.isSimulateMouse());
        } else if (evt.getType().equals("touchmove")) {
            scheduleEvent(TouchEvent.Type.MOVE, (BrowserTouchEvent) evt, this.isSimulateMouse());
        }
    }

    private void cancelInputState() {
        long time = getInputTimeNanos();
        if (joyInput != null) {
            joyInput.onPointerCancel(time);
        }
        if (simulatedMousePointerId >= 0) {
            TouchStatus status = touchStatus.get(simulatedMousePointerId);
            int x = status != null ? status.positionX : 0;
            int y = status != null ? status.positionY : 0;
            MouseButtonEvent event = new MouseButtonEvent(MouseInput.BUTTON_LEFT, false, x, y);
            event.setTime(time);
            mouseButtonEvents.add(event);
        }
        // Release all active fingers on focus loss. A release outside the viewport
        // clears UI captures without clicking the button that originally received DOWN.
        for (Map.Entry<Integer, TouchStatus> entry : touchStatus.entrySet()) {
            if (!entry.getValue().dispatched) {
                continue;
            }
            TouchEvent up = new TouchEvent(TouchEvent.Type.UP, -1, -1, 0, 0);
            up.setPointerId(entry.getKey());
            up.setTime(time);
            touchEvents.add(up);
        }
        touchStatus.clear();
        simulatedMousePointerId = -1;
    }
}
