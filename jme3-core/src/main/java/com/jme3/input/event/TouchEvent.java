/*
 * Copyright (c) 2009-2012 jMonkeyEngine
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
package com.jme3.input.event;

/**
 * <code>TouchEvent</code> represents a single event from multi-touch input devices
 * @author larynx
 */
public class TouchEvent extends InputEvent {

    /**
     * Kinds of touch event.
     */
    public enum Type {

        /**
         * Touch down event, fields: posX, posY, pressure
         */
        DOWN,
        /**
         * Move/Drag event, fields: posX, posY, deltaX, deltaY, pressure
         */
        MOVE,
        /**
         * Touch up event, fields: posX, posY, pressure
         */
        UP,
        /**
         * Virtual keyboard or hardware key event down, fields: keyCode, characters
         */
        KEY_DOWN,
        /**
         * Virtual keyboard or hardware key event up, fields: keyCode, characters
         */
        KEY_UP,
        // Single finger gestures
        /** Fling gesture. */
        FLING,
        /** Tap gesture. */
        TAP,
        /** Double tap gesture. */
        DOUBLETAP,
        /** Long press gesture. */
        LONGPRESSED,
        /**
         * Finger started hovering over the screen without touching
         * Requires Android OS rev 14 or higher (Android 4.0 or higher)
         */
        HOVER_START,
        /**
         * Finger moved while still hovering over the screen without touching
         * Requires Android OS rev 14 or higher (Android 4.0 or higher)
         */
        HOVER_MOVE,
        /**
         * Finger was pulled away from the screen or touched the screen
         * Requires Android OS rev 14 or higher (Android 4.0 or higher)
         */
        HOVER_END,
        
        // Two finger scale events
        /**
         * Two finger scale event start, fields: posX/posY = getFocusX/Y, scaleFactor, scaleSpan  
         */
        SCALE_START,
        /**
         * Two finger scale event, fields: posX/posY = getFocusX/Y, scaleFactor, scaleSpan
         */
        SCALE_MOVE,
        /**
         * Two finger scale event end, fields: posX/posY = getFocusX/Y, scaleFactor, scaleSpan
         */
        SCALE_END,
        /**
         *  Scroll event 
         */
        SCROLL,
        /**
         * The user has performed a down MotionEvent and not performed a move or up yet. This event is commonly used to provide visual feedback to the user to let them know that their action has been recognized i.e. highlight an element.
         */
        SHOWPRESS,
        // Others
        /** Touch outside the window. */
        OUTSIDE,
        /** No event. */
        IDLE,
        /**
         * Virtual keyboard or hardware key event up, fields: keyCode, characters
         */
        KEY_MULTIPLE
    }
    private Type type = Type.IDLE;
    private int pointerId;
    private float posX;
    private float posY;
    private float deltaX;
    private float deltaY;
    private float pressure;
    
    // Used only with KEY* events
    private int keyCode;
    private String characters;
    // Used only with SCALE* events
    private float scaleFactor;
    private float scaleSpan;
    private float deltaScaleSpan;
    private boolean scaleSpanInProgress;

    /**
     * Creates an idle event.
     */
    public TouchEvent() {
        set(Type.IDLE, 0f, 0f, 0f, 0f);
    }

    /**
     * Creates an event.
     *
     * @param type event type
     * @param x x position
     * @param y y position
     * @param deltax change in x
     * @param deltay change in y
     */
    public TouchEvent(Type type, float x, float y, float deltax, float deltay) {
        set(type, x, y, deltax, deltay);
    }

    /**
     * Resets the event to a type, at the origin.
     *
     * @param type event type
     */
    public void set(Type type) {
        set(type, 0f, 0f, 0f, 0f);
    }

    /**
     * Sets the event.
     *
     * @param type event type
     * @param x x position
     * @param y y position
     * @param deltax change in x
     * @param deltay change in y
     */
    public void set(Type type, float x, float y, float deltax, float deltay) {
        this.type = type;
        this.posX = x;
        this.posY = y;
        this.deltaX = deltax;
        this.deltaY = deltay;
        pointerId = 0;
        pressure = 0;
        keyCode = 0;
        scaleFactor = 0;
        scaleSpan = 0;
        deltaScaleSpan = 0;
        scaleSpanInProgress = false;
        characters = "";
        consumed = false;
    }

    /**
     * Returns the type of touch event.
     * 
     * @return the type of touch event.
     */
    public Type getType() {
        return type;
    }

    /**
     * Returns {@code x}.
     *
     * @return x
     */
    public float getX() {
        return posX;
    }

    /**
     * Returns {@code y}.
     *
     * @return y
     */
    public float getY() {
        return posY;
    }

    /**
     * Returns the delta x.
     *
     * @return delta x
     */
    public float getDeltaX() {
        return deltaX;
    }

    /**
     * Returns the delta y.
     *
     * @return delta y
     */
    public float getDeltaY() {
        return deltaY;
    }
    
    /**
     * Returns the pressure.
     *
     * @return pressure
     */
    public float getPressure() 
    {
        return pressure;
    }
    
    /**
     * Sets the pressure.
     *
     * @param pressure pressure
     */
    public void setPressure(float pressure) 
    {
        this.pressure = pressure;
    }
    
    /**
     * Returns the pointer ID.
     *
     * @return pointer ID
     */
    public int getPointerId() 
    {
        return pointerId;
    }

    /**
     * Sets the pointer ID.
     *
     * @param pointerId pointer ID
     */
    public void setPointerId(int pointerId) {
        this.pointerId = pointerId;
    }

    /**
     * Returns the key code.
     *
     * @return key code
     */
    public int getKeyCode() {
        return keyCode;
    }

    /**
     * Sets the key code.
     *
     * @param keyCode key code
     */
    public void setKeyCode(int keyCode) {
        this.keyCode = keyCode;
    }

    /**
     * Returns the characters.
     *
     * @return characters
     */
    public String getCharacters() {
        return characters;
    }

    /**
     * Sets the characters.
     *
     * @param characters characters
     */
    public void setCharacters(String characters) {
        this.characters = characters;
    }

    /**
     * Returns the scale factor.
     *
     * @return scale factor
     */
    public float getScaleFactor() {
        return scaleFactor;
    }

    /**
     * Sets the scale factor.
     *
     * @param scaleFactor scale factor
     */
    public void setScaleFactor(float scaleFactor) {
        this.scaleFactor = scaleFactor;
    }

    /**
     * Returns the scale span.
     *
     * @return scale span
     */
    public float getScaleSpan() {
        return scaleSpan;
    }

    /**
     * Sets the scale span.
     *
     * @param scaleSpan scale span
     */
    public void setScaleSpan(float scaleSpan) {
        this.scaleSpan = scaleSpan;
    }
    
    /**
     * Returns the delta scale span.
     *
     * @return delta scale span
     */
    public float getDeltaScaleSpan() {
        return deltaScaleSpan;
    }
    
    /**
     * Sets the delta scale span.
     *
     * @param deltaScaleSpan delta scale span
     */
    public void setDeltaScaleSpan(float deltaScaleSpan) {
        this.deltaScaleSpan = deltaScaleSpan;
    }
    
    /**
     * Returns the scale span in progress flag.
     *
     * @return scale span in progress flag
     */
    public boolean isScaleSpanInProgress() {
        return scaleSpanInProgress;
    }
    
    /**
     * Sets the scale span in progress.
     *
     * @param scaleSpanInProgress scale span in progress
     */
    public void setScaleSpanInProgress(boolean scaleSpanInProgress) {
        this.scaleSpanInProgress = scaleSpanInProgress;
    }

    @Override
    public String toString(){
        return "TouchEvent(PointerId="+pointerId+", Type="+type+
                ", X="+posX+", Y="+posY+", DX="+deltaX+", DY="+deltaY+
                ", ScaleSpan="+scaleSpan+", dScaleSpan="+deltaScaleSpan+")";
    }
    
}
