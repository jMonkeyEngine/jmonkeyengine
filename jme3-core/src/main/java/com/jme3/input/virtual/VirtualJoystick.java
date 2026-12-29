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
package com.jme3.input.virtual;

import com.jme3.asset.AssetKey;
import com.jme3.asset.AssetManager;
import com.jme3.font.BitmapFont;
import com.jme3.font.BitmapText;
import com.jme3.input.*;
import com.jme3.input.controls.JoyAxisTrigger;
import com.jme3.input.controls.JoyButtonTrigger;
import com.jme3.input.controls.MouseAxisTrigger;
import com.jme3.input.controls.TouchTrigger;
import com.jme3.input.event.InputEvent;
import com.jme3.input.event.JoyAxisEvent;
import com.jme3.input.event.JoyButtonEvent;
import com.jme3.input.virtual.VirtualJoystickLayout.Element;
import com.jme3.input.virtual.VirtualJoystickTheme.TextureKey;
import com.jme3.math.FastMath;
import com.jme3.system.AppSettings;
import com.jme3.system.JmeSystem;
import com.jme3.image.Texture;
import com.jme3.scene.Picture;
import com.jme3.memory.MemoryAllocator;
import com.jme3.scene.Node;
import com.jme3.scene.Scene;
import com.jme3.input.JoyInput;
import com.jme3.input.MouseInput;
import com.jme3.input.TouchInput;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;

/**
 * A joystick implementation driven by on-screen controls.
 */
public class VirtualJoystick extends AbstractJoystick {

    private static final int AXIS_LEFT_X = 0;
    private static final int AXIS_LEFT_Y = 1;
    private static final int AXIS_RIGHT_X = 2;
    private static final int AXIS_RIGHT_Y = 3;
    private static final int AXIS_LEFT_TRIGGER = 4;
    private static final int AXIS_RIGHT_TRIGGER = 5;
    private static final int AXIS_POV_X_ID = 6;

    private final Map<String, JoystickAxis> axesByLogicalId = new HashMap<>();
    private final Map<String, JoystickButton> buttonsByLogicalId = new HashMap<>();
    private final Map<Integer, Capture> captures = new HashMap<>();
    private ArrayDeque<InputEvent> events = new ArrayDeque<>();
    private ArrayDeque<InputEvent> readyEvents = new ArrayDeque<>();
    private final float[] axisValues = new float[7];
    private final boolean[] buttonValues = new boolean[16];
    private final Object inputLock = new Object();
    private final Element.BoundsSnapshot inputBounds = new Element.BoundsSnapshot();

    private JoystickAxis xAxis;
    private JoystickAxis yAxis;
    private JoystickAxis povXAxis;
    private volatile boolean enabled = true;
    private volatile int buttonStateMask;
    private volatile boolean hasEvents;
    private volatile VirtualJoystickTheme theme = new VirtualJoystickTheme();
    private volatile VirtualJoystickLayout layout = new VirtualJoystickDynamicLayout(true);
    private volatile int visualWidth;
    private volatile int visualHeight;
    private Node visualRoot;
    private VirtualJoystickLayout visualLayout; // layout whose elements own visuals
    private BitmapFont font;

    /**
     * Creates a virtual joystick.
     *
     * @param inputManager input manager it reports to
     * @param joyInput joystick input it belongs to
     * @param joyId joystick id
     */
    public VirtualJoystick(InputManager inputManager, JoyInput joyInput, int joyId) {
        super(inputManager, joyInput, joyId, "Virtual Joystick");
        addAxes();
        addButtons(inputManager);
        releaseAllLocked(0L);
    }

    /**
     * Returns true if this joystick accepts pointer input.
     *
     * @return true if enabled
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Enables or disables pointer processing for this joystick.
     *
     * @param enabled true to accept pointer input
     */
    public void setEnabled(boolean enabled) {
        synchronized (inputLock) {
            this.enabled = enabled;
            if (!enabled) {
                releaseAllLocked(0L);
            }
        }
    }

    /**
     * Returns the theme.
     *
     * @return theme
     */
    public VirtualJoystickTheme getTheme() {
        return theme;
    }

    /**
     * Sets the theme.
     *
     * @param theme theme, or null for the default
     */
    public void setTheme(VirtualJoystickTheme theme) {
        this.theme = theme == null ? new VirtualJoystickTheme() : theme;
        this.theme.markUpdateNeeded();
    }

    /**
     * Returns the layout.
     *
     * @return layout
     */
    public VirtualJoystickLayout getLayout() {
        return layout;
    }

    /**
     * Sets the layout.
     *
     * @param layout layout
     */
    public void setLayout(VirtualJoystickLayout layout) {
        synchronized (inputLock) {
            releaseAllLocked(0L);
            this.layout = layout == null ? new VirtualJoystickDynamicLayout(true) : layout;
            this.layout.markUpdateNeeded();
        }
    }

    /**
     * Creates a layout by name.
     *
     * @param layout layout name, such as {@link AppSettings#VIRTUAL_JOYSTICK_LAYOUT_XBOX}
     * @return layout
     */
    @Deprecated
    public static VirtualJoystickLayout createLayout(String layout) {
        if (AppSettings.VIRTUAL_JOYSTICK_LAYOUT_XBOX.equalsIgnoreCase(layout)) {
            return new VirtualJoystickXboxLayout();
        }
        return new VirtualJoystickDynamicLayout(true);
    }

    @Override
    public void rumble(float amountHigh, float amountLow, float duration) {
        if (JmeSystem.isDeviceRumbleSupported()) {
            JmeSystem.rumble(amountHigh, amountLow, duration);
        }
    }

    @Override
    public void stopRumble() {
        JmeSystem.stopRumble();
    }

    /**
     * Processes a pointer-down event.
     *
     * @param pointerId pointer id
     * @param x x position
     * @param y y position
     * @param time event time
     * @return true if the pointer was captured by a virtual control
     */
    public boolean onPointerDown(int pointerId, float x, float y, long time) {
        synchronized (inputLock) {
            Capture existingCapture = captures.get(pointerId);
            if (!enabled || existingCapture != null) {
                return existingCapture != null;
            }

            for (Element element : layout.getAxisElements()) {
                if (element.visible && element.contains(x, y)) {
                    captures.put(pointerId, new Capture(element, true));
                    updateAxisCapture(element, x, y, time);
                    return true;
                }
            }

            for (Element element : layout.getButtons()) {
                if (element.visible && element.contains(x, y)) {
                    captures.put(pointerId, new Capture(element, false));
                    if (isToggleButton(element.id)) {
                        pressButton(element.id, !isButtonPressed(element.id), time);
                    } else {
                        pressButton(element.id, true, time);
                    }
                    return true;
                }
            }

            return false;
        }
    }

    /**
     * Processes a pointer-down event in normalized surface coordinates.
     *
     * @param pointerId the pointer identifier
     * @param x the horizontal position, relative to the left edge
     * @param y the vertical position, relative to the bottom edge
     * @param time the input event time
     * @return true if the pointer was captured by a virtual control
     */
    public boolean onNormalizedPointerDown(int pointerId, float x, float y, long time) {
        synchronized (inputLock) {
            return visualWidth > 0 && visualHeight > 0
                    && onPointerDown(pointerId, x * visualWidth, y * visualHeight, time);
        }
    }

    /**
     * Processes a pointer-move event.
     *
     * @param pointerId pointer id
     * @param x x position
     * @param y y position
     * @param time event time
     * @return true if the pointer is captured by a virtual control
     */
    public boolean onPointerMove(int pointerId, float x, float y, long time) {
        synchronized (inputLock) {
            Capture capture = captures.get(pointerId);
            if (capture == null) {
                return false;
            }
            if (capture.axis) {
                updateAxisCapture(capture.element, x, y, time);
            }
            return true;
        }
    }

    /**
     * Processes a pointer-move event in normalized surface coordinates.
     *
     * @param pointerId the pointer identifier
     * @param x the horizontal position, relative to the left edge
     * @param y the vertical position, relative to the bottom edge
     * @param time the input event time
     * @return true if the pointer is captured by a virtual control
     */
    public boolean onNormalizedPointerMove(int pointerId, float x, float y, long time) {
        synchronized (inputLock) {
            return onPointerMove(pointerId, x * visualWidth, y * visualHeight, time);
        }
    }

    /**
     * Processes a pointer-up event.
     *
     * @param pointerId pointer id
     * @param x x position
     * @param y y position
     * @param time event time
     * @return true if the pointer was captured by a virtual control
     */
    public boolean onPointerUp(int pointerId, float x, float y, long time) {
        return onPointerUp(pointerId, time);
    }

    /**
     * Releases a captured pointer regardless of where it was released.
     *
     * @param pointerId the pointer identifier
     * @param time the input event time
     * @return true if the pointer was captured by a virtual control
     */
    public boolean onPointerUp(int pointerId, long time) {
        synchronized (inputLock) {
            Capture capture = captures.remove(pointerId);
            if (capture == null) {
                return false;
            }
            if (capture.axis) {
                centerAxisCapture(capture.element, time);
            } else if (!isToggleButton(capture.element.id)) {
                pressButton(capture.element.id, false, time);
            }
            return true;
        }
    }

    /**
     * Returns a bit mask of the pointer ids currently captured by an on-screen control,
     * bit <em>n</em> being set when pointer id <em>n</em> is captured.
     *
     * <p>Backends use this to tell apart the pointers this joystick owns from the ones that
     * should still reach the rest of the input pipeline, so that a finger on the on-screen
     * stick doesn't stop a second finger from being reported as an ordinary touch. Pointer
     * ids of 64 or above cannot be represented and are omitted; no platform jME supports
     * produces them.
     *
     * @return the captured pointer ids as a bit mask, 0 if none are captured
     */
    public long getCapturedPointerMask() {
        synchronized (inputLock) {
            long mask = 0L;
            for (Integer pointerId : captures.keySet()) {
                if (pointerId >= 0 && pointerId < Long.SIZE) {
                    mask |= 1L << pointerId;
                }
            }
            return mask;
        }
    }

    /**
     * Releases all active pointer captures.
     *
     * @param time event time
     * @return true if at least one pointer was captured
     */
    public boolean onPointerCancel(long time) {
        synchronized (inputLock) {
            boolean captured = !captures.isEmpty();
            releaseAllLocked(time);
            return captured;
        }
    }

    /**
     * Dispatches pending joystick events to the backend listener.
     *
     * @param listener listener that receives joystick events
     */
    public void dispatchEvents(RawInputListener listener) {
        if (!hasEvents) {
            return;
        }

        synchronized (inputLock) {
            if (!hasEvents) {
                return;
            }
            if (listener == null) {
                events.clear();
                hasEvents = false;
                return;
            }
            ArrayDeque<InputEvent> pendingEvents = events;
            events = readyEvents;
            readyEvents = pendingEvents;
            hasEvents = false;
        }

        InputEvent event;
        while ((event = readyEvents.poll()) != null) {
            if (event instanceof JoyAxisEvent) {
                listener.onJoyAxisEvent((JoyAxisEvent) event);
            } else if (event instanceof JoyButtonEvent) {
                listener.onJoyButtonEvent((JoyButtonEvent) event);
            }
        }
    }

    /**
     * Synchronizes the GUI nodes with the current joystick state. Must be called on the
     * thread that owns the scene of {@code parent}.
     *
     * <p>The controls are drawn in the order the scene's GUI rendering gives them; unlike
     * before the move to scenes, they are not kept on top by reattaching them last.
     * Call {@link #destroyVisuals()} to destroy the nodes this creates.</p>
     *
     * @param parent GUI node that should contain the controls
     * @param allocator allocates the buffers of the controls' meshes
     * @param assetManager asset manager used to load default textures
     * @param width GUI width in pixels
     * @param height GUI height in pixels
     * @param tpf time per frame
     */
    public void updateVisuals(Node parent, MemoryAllocator allocator, AssetManager assetManager,
                              int width, int height, float tpf) {
        if (parent == null || allocator == null || assetManager == null || width <= 0 || height <= 0) {
            return;
        }
        if (visualRoot != null && visualRoot.getScene() != parent.getScene()) {
            destroyVisuals();
        }
        if (visualRoot == null) {
            visualRoot = parent.getScene().createNode();
        }
        parent.attachChild(visualRoot);
        if (width != visualWidth || height != visualHeight) {
            synchronized (inputLock) {
                if (width != visualWidth || height != visualHeight) {
                    visualWidth = width;
                    visualHeight = height;
                    releaseAllLocked(0L);
                }
            }
        }

        if (!enabled) {
            if (!visualRoot.children().isEmpty()) {
                visualRoot.detachAllChildren();
            }
            return;
        }

        VirtualJoystickTheme currentTheme = theme;
        VirtualJoystickLayout currentLayout = layout;
        if (visualLayout != currentLayout) {
            // the layout was replaced: destroy the visuals of the previous one
            if (visualLayout != null) {
                clearVisuals(visualLayout);
            }
            visualLayout = currentLayout;
        }
        currentLayout.update(this);
        boolean themeUpdateNeeded = currentTheme.isUpdateNeeded();
        if (themeUpdateNeeded || currentLayout.isUpdateNeeded()) {
            clearVisuals(currentLayout);
            if (themeUpdateNeeded) {
                font = null;
            }
            currentTheme.clearUpdateNeeded();
            currentLayout.clearUpdateNeeded();
        }
        String fontPath = currentTheme.getFontPath();
        if (font == null && fontPath != null) {
            font = assetManager.loadImmutable(new AssetKey<BitmapFont>(fontPath));
        }

        float scale = currentLayout.getScale();

        for (Element element : currentLayout.getButtons()) {
            syncElement(element, allocator, assetManager, width, height, scale);
        }
        for (Element element : currentLayout.getAxisElements()) {
            syncElement(element, allocator, assetManager, width, height, scale);
        }
    }

    /**
     * Destroys the GUI nodes created by
     * {@link #updateVisuals(Node, MemoryAllocator, AssetManager, int, int, float)}. They are
     * created again by its next call. Must be called on the thread that owns their scene.
     */
    public void destroyVisuals() {
        if (visualRoot == null) {
            return;
        }
        if (visualLayout != null) {
            clearVisuals(visualLayout);
            visualLayout = null;
        }
        visualRoot.getScene().destroyTree(visualRoot.getId());
        visualRoot = null;
    }

    @Override
    public JoystickAxis getXAxis() {
        return xAxis;
    }

    @Override
    public JoystickAxis getYAxis() {
        return yAxis;
    }

    @Override
    public JoystickAxis getPovXAxis() {
        return povXAxis;
    }

    @Override
    public JoystickAxis getPovYAxis() {
        return null;
    }

    /**
     * Tests whether any axis or button is mapped.
     *
     * @return true if something is mapped
     */
    public boolean hasInputBindings() {
        for (JoystickAxis axis : getAxes()) {
            if (isAxisBound(axis.getLogicalId())) {
                return true;
            }
        }
        for (JoystickButton button : getButtons()) {
            if (isButtonBound(button.getLogicalId())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Tests whether an axis is mapped.
     *
     * @param logicalId logical id of the axis
     * @return true if mapped
     */
    public boolean isAxisBound(String logicalId) {
        JoystickAxis axis = axesByLogicalId.get(logicalId);
        if (axis == null) {
            return false;
        }
        InputManager manager = getInputManager();
        return manager != null
                && (manager.hasTriggerMapping(JoyAxisTrigger.joyAxisHash(getJoyId(), axis.getAxisId(), false))
                || manager.hasTriggerMapping(JoyAxisTrigger.joyAxisHash(getJoyId(), axis.getAxisId(), true)));
    }

    /**
     * Tests whether a button is mapped.
     *
     * @param logicalId logical id of the button
     * @return true if mapped
     */
    public boolean isButtonBound(String logicalId) {
        JoystickButton button = buttonsByLogicalId.get(logicalId);
        if (button == null) {
            return false;
        }
        InputManager manager = getInputManager();
        return manager != null
                && manager.hasTriggerMapping(JoyButtonTrigger.joyButtonHash(getJoyId(), button.getButtonId()));
    }

    /**
     * Tests whether touch, or simulated mouse movement, is mapped for looking around.
     *
     * @return true if mapped
     */
    public boolean hasPointerLookBindings() {
        InputManager manager = getInputManager();
        if (manager == null) {
            return false;
        }
        boolean mouseLook = hasMouseAxisBinding(manager, MouseInput.AXIS_X)
                && hasMouseAxisBinding(manager, MouseInput.AXIS_Y);
        boolean touchLook = manager.hasTriggerMapping(TouchTrigger.touchHash(TouchInput.ALL));
        return touchLook || (mouseLook && manager.isSimulateMouse());
    }

    private boolean hasMouseAxisBinding(InputManager manager, int axis) {
        return manager.hasTriggerMapping(MouseAxisTrigger.mouseAxisHash(axis, false))
                || manager.hasTriggerMapping(MouseAxisTrigger.mouseAxisHash(axis, true));
    }

    private void addAxes() {
        xAxis = addAxis(AXIS_LEFT_X, "LEFT THUMB STICK (X)", JoystickAxis.AXIS_XBOX_LEFT_THUMB_STICK_X);
        yAxis = addAxis(AXIS_LEFT_Y, "LEFT THUMB STICK (Y)", JoystickAxis.AXIS_XBOX_LEFT_THUMB_STICK_Y);
        addAxis(AXIS_RIGHT_X, "RIGHT THUMB STICK (X)", JoystickAxis.AXIS_XBOX_RIGHT_THUMB_STICK_X);
        addAxis(AXIS_RIGHT_Y, "RIGHT THUMB STICK (Y)", JoystickAxis.AXIS_XBOX_RIGHT_THUMB_STICK_Y);
        addAxis(AXIS_LEFT_TRIGGER, "LEFT TRIGGER", JoystickAxis.AXIS_XBOX_LEFT_TRIGGER);
        addAxis(AXIS_RIGHT_TRIGGER, "RIGHT TRIGGER", JoystickAxis.AXIS_XBOX_RIGHT_TRIGGER);
        povXAxis = addAxis(AXIS_POV_X_ID, JoystickAxis.POV_X, JoystickAxis.POV_X);
    }

    private JoystickAxis addAxis(int id, String name, String logicalId) {
        JoystickAxis axis = new DefaultJoystickAxis(getInputManager(), this, id, name, logicalId, true, false, 0f);
        axesByLogicalId.put(logicalId, axis);
        super.addAxis(axis);
        return axis;
    }

    private void addButtons(InputManager inputManager) {
        addButton(inputManager, 0, "A", JoystickButton.BUTTON_XBOX_A);
        addButton(inputManager, 1, "B", JoystickButton.BUTTON_XBOX_B);
        addButton(inputManager, 2, "X", JoystickButton.BUTTON_XBOX_X);
        addButton(inputManager, 3, "Y", JoystickButton.BUTTON_XBOX_Y);
        addButton(inputManager, 4, "LB", JoystickButton.BUTTON_XBOX_LB);
        addButton(inputManager, 5, "RB", JoystickButton.BUTTON_XBOX_RB);
        addButton(inputManager, 6, "LT", JoystickButton.BUTTON_XBOX_LT);
        addButton(inputManager, 7, "RT", JoystickButton.BUTTON_XBOX_RT);
        addButton(inputManager, 8, "BACK", JoystickButton.BUTTON_XBOX_BACK);
        addButton(inputManager, 9, "START", JoystickButton.BUTTON_XBOX_START);
        addButton(inputManager, 10, "L3", JoystickButton.BUTTON_XBOX_L3);
        addButton(inputManager, 11, "R3", JoystickButton.BUTTON_XBOX_R3);
        addButton(inputManager, 12, "D-PAD UP", JoystickButton.BUTTON_XBOX_DPAD_UP);
        addButton(inputManager, 13, "D-PAD DOWN", JoystickButton.BUTTON_XBOX_DPAD_DOWN);
        addButton(inputManager, 14, "D-PAD LEFT", JoystickButton.BUTTON_XBOX_DPAD_LEFT);
        addButton(inputManager, 15, "D-PAD RIGHT", JoystickButton.BUTTON_XBOX_DPAD_RIGHT);
    }

    private void addButton(InputManager inputManager, int id, String name, String logicalId) {
        JoystickButton button = new DefaultJoystickButton(inputManager, this, id, name, logicalId);
        buttonsByLogicalId.put(logicalId, button);
        super.addButton(button);
    }

    private void updateAxisCapture(Element element, float x, float y, long time) {
        element.copyBoundsTo(inputBounds);
        float radius = inputBounds.size * 0.5f;
        if (radius <= 0f) {
            return;
        }
        float dx = x - inputBounds.x;
        float dy = y - inputBounds.y;
        float length = FastMath.sqrt(dx * dx + dy * dy);
        if (length > radius && length > 0f) {
            dx *= radius / length;
            dy *= radius / length;
        }

        float valueX = FastMath.clamp(dx / radius, -1f, 1f);
        float valueY = FastMath.clamp(dy / radius, -1f, 1f);
        element.nubX = valueX;
        element.nubY = valueY;

        setAxisValue(element.id, valueX, time);
        setAxisValue(element.yAxisLogicalId, -valueY, time);
    }

    private void centerAxisCapture(Element element, long time) {
        element.nubX = 0f;
        element.nubY = 0f;
        setAxisValue(element.id, 0f, time);
        setAxisValue(element.yAxisLogicalId, 0f, time);
    }

    private void pressButton(String logicalId, boolean pressed, long time) {
        JoystickButton button = buttonsByLogicalId.get(logicalId);
        if (button == null) {
            return;
        }
        int buttonId = button.getButtonId();
        if (buttonValues[buttonId] == pressed) {
            return;
        }
        buttonValues[buttonId] = pressed;
        if (pressed) {
            buttonStateMask |= 1 << buttonId;
        } else {
            buttonStateMask &= ~(1 << buttonId);
        }
        JoyButtonEvent event = new JoyButtonEvent(button, pressed);
        event.setTime(time);
        enqueueEvent(event);

        if (JoystickButton.BUTTON_XBOX_LT.equals(logicalId)) {
            setAxisValue(JoystickAxis.AXIS_XBOX_LEFT_TRIGGER, pressed ? 1f : 0f, time);
        } else if (JoystickButton.BUTTON_XBOX_RT.equals(logicalId)) {
            setAxisValue(JoystickAxis.AXIS_XBOX_RIGHT_TRIGGER, pressed ? 1f : 0f, time);
        } else if (isDpad(logicalId)) {
            updatePovXAxis(time);
        }
    }

    private boolean isButtonPressed(String logicalId) {
        JoystickButton button = buttonsByLogicalId.get(logicalId);
        return button != null && buttonValues[button.getButtonId()];
    }

    private boolean isToggleButton(String logicalId) {
        return JoystickButton.BUTTON_XBOX_L3.equals(logicalId)
                || JoystickButton.BUTTON_XBOX_R3.equals(logicalId);
    }

    private boolean isDpad(String logicalId) {
        return JoystickButton.BUTTON_XBOX_DPAD_UP.equals(logicalId)
                || JoystickButton.BUTTON_XBOX_DPAD_DOWN.equals(logicalId)
                || JoystickButton.BUTTON_XBOX_DPAD_LEFT.equals(logicalId)
                || JoystickButton.BUTTON_XBOX_DPAD_RIGHT.equals(logicalId);
    }

    private void updatePovXAxis(long time) {
        float x = 0f;
        if (buttonValues[buttonsByLogicalId.get(JoystickButton.BUTTON_XBOX_DPAD_LEFT).getButtonId()]) {
            x -= 1f;
        }
        if (buttonValues[buttonsByLogicalId.get(JoystickButton.BUTTON_XBOX_DPAD_RIGHT).getButtonId()]) {
            x += 1f;
        }
        setAxisValue(JoystickAxis.POV_X, x, time);
    }

    private void setAxisValue(String logicalId, float value, long time) {
        JoystickAxis axis = axesByLogicalId.get(logicalId);
        if (axis == null) {
            return;
        }
        value = FastMath.clamp(value, -1f, 1f);
        int axisId = axis.getAxisId();
        if (axisValues[axisId] == value) {
            return;
        }
        axisValues[axisId] = value;
        JoyAxisEvent event = new JoyAxisEvent(axis, value, value);
        event.setTime(time);
        enqueueEvent(event);
    }

    private void enqueueEvent(InputEvent event) {
        events.add(event);
        hasEvents = true;
    }

    private void releaseAllLocked(long time) {
        captures.clear();
        for (Element element : layout.getAxisElements()) {
            centerAxisCapture(element, time);
        }
        for (String logicalId : buttonsByLogicalId.keySet()) {
            pressButton(logicalId, false, time);
        }
    }

    private void syncElement(Element element, MemoryAllocator allocator, AssetManager assetManager,
                             int width, int height, float scale) {
        if (element == null) {
            return;
        }
        if (!element.visible) {
            if (element.node != null && element.node.hasParent()) {
                element.node.detach();
            }
            return;
        }
        if (element.node == null) {
            createVisual(element, allocator, assetManager);
        }
        // attaching to the current parent does nothing
        visualRoot.attachChild(element.node);
        JoystickButton button = buttonsByLogicalId.get(element.id);
        boolean pressed = button != null && (buttonStateMask & (1 << button.getButtonId())) != 0;
        element.sync(width, height, scale, pressed);
    }

    private void createVisual(Element element, MemoryAllocator allocator, AssetManager assetManager) {
        Scene scene = visualRoot.getScene();
        element.node = scene.createNode();
        element.base = scene.createNode(new Picture(allocator));
        TextureKey baseTextureKey;
        TextureKey nubTextureKey;
        TextureKey iconTextureKey;
        String label;
        baseTextureKey = element.textureKey;
        nubTextureKey = element.nubTextureKey;
        iconTextureKey = element.iconTextureKey;
        label = element.label;
        element.base.setTexture(texture(assetManager, baseTextureKey), true);
        element.node.attachChild(element.base.getNode());

        if (nubTextureKey != null) {
            element.nub = scene.createNode(new Picture(allocator));
            element.nub.setTexture(texture(assetManager, nubTextureKey), true);
            element.node.attachChild(element.nub.getNode());
        }

        if (iconTextureKey != null) {
            element.icon = scene.createNode(new Picture(allocator));
            element.icon.setTexture(texture(assetManager, iconTextureKey), true);
            element.node.attachChild(element.icon.getNode());
        }

        if (font != null && !label.isEmpty()) {
            element.text = scene.createNode(new BitmapText(font, allocator));
            element.text.setText(label);
            element.node.attachChild(element.text.getNode());
        }
    }

    private Texture texture(AssetManager assetManager, TextureKey textureKey) {
        String texturePath = theme.getTexture(textureKey);
        if (texturePath == null) {
            throw new IllegalStateException("No virtual joystick texture bound for key: " + textureKey);
        }
        return assetManager.loadImmutable(new com.jme3.asset.TextureKey(texturePath, true));
    }

    private void clearVisuals(VirtualJoystickLayout layout) {
        // each element destroys its own nodes, including ones detached from the root
        for (Element element : layout.getButtons()) {
            element.clearVisuals();
        }
        for (Element element : layout.getAxisElements()) {
            element.clearVisuals();
        }
    }

    private static final class Capture {
        final Element element;
        final boolean axis;

        Capture(Element element, boolean axis) {
            this.element = element;
            this.axis = axis;
        }
    }
}
