/*
 * Copyright (c) 2009-2025 jMonkeyEngine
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
package com.jme3.input;

/**
 *  Represents a single button of a Joystick.
 *
 *  @author Paul Speed
 */
public interface JoystickButton {

    /** Logical id of button 0. */
    public static final String BUTTON_0 = "0";
    /** Logical id of button 1. */
    public static final String BUTTON_1 = "1";
    /** Logical id of button 2. */
    public static final String BUTTON_2 = "2";
    /** Logical id of button 3. */
    public static final String BUTTON_3 = "3";
    /** Logical id of button 4. */
    public static final String BUTTON_4 = "4";
    /** Logical id of button 5. */
    public static final String BUTTON_5 = "5";
    /** Logical id of button 6. */
    public static final String BUTTON_6 = "6";
    /** Logical id of button 7. */
    public static final String BUTTON_7 = "7";
    /** Logical id of button 8. */
    public static final String BUTTON_8 = "8";
    /** Logical id of button 9. */
    public static final String BUTTON_9 = "9";
    /** Logical id of button 10. */
    public static final String BUTTON_10 = "10";
    /** Logical id of button 11. */
    public static final String BUTTON_11 = "11";
    /** Logical id of button 12. */
    public static final String BUTTON_12 = "12";
    /** Logical id of button 13. */
    public static final String BUTTON_13 = "13";
    /** Logical id of button 14. */
    public static final String BUTTON_14 = "14";
    /** Logical id of button 15. */
    public static final String BUTTON_15 = "15";


    /** Logical id of the Xbox controller A button. */
    public static final String BUTTON_XBOX_A = BUTTON_2;
    /** Logical id of the Xbox controller B button. */
    public static final String BUTTON_XBOX_B = BUTTON_1;
    /** Logical id of the Xbox controller X button. */
    public static final String BUTTON_XBOX_X = BUTTON_3;
    /** Logical id of the Xbox controller Y button. */
    public static final String BUTTON_XBOX_Y = BUTTON_0;
    /** Logical id of the Xbox controller left bumper button. */
    public static final String BUTTON_XBOX_LB = BUTTON_4;
    /** Logical id of the Xbox controller right bumper button. */
    public static final String BUTTON_XBOX_RB = BUTTON_5;
    /** Logical id of the Xbox controller left trigger button. */
    public static final String BUTTON_XBOX_LT = BUTTON_6;
    /** Logical id of the Xbox controller right trigger button. */
    public static final String BUTTON_XBOX_RT = BUTTON_7;
    /** Logical id of the Xbox controller back button. */
    public static final String BUTTON_XBOX_BACK = BUTTON_8;
    /** Logical id of the Xbox controller start button. */
    public static final String BUTTON_XBOX_START = BUTTON_9;
    /** Logical id of the Xbox controller left stick press button. */
    public static final String BUTTON_XBOX_L3 = BUTTON_10;
    /** Logical id of the Xbox controller right stick press button. */
    public static final String BUTTON_XBOX_R3 = BUTTON_11;

    /** Logical id of the Xbox controller D-pad up button. */
    public static final String BUTTON_XBOX_DPAD_UP = BUTTON_12;
    /** Logical id of the Xbox controller D-pad down button. */
    public static final String BUTTON_XBOX_DPAD_DOWN = BUTTON_13;
    /** Logical id of the Xbox controller D-pad left button. */
    public static final String BUTTON_XBOX_DPAD_LEFT = BUTTON_14;
    /** Logical id of the Xbox controller D-pad right button. */
    public static final String BUTTON_XBOX_DPAD_RIGHT = BUTTON_15;


    /**
     * Assign the mapping name to receive events from the given button index
     * on the joystick.
     *
     * @param mappingName The mapping to receive joystick button events.
     */
    public void assignButton(String mappingName);
    
    /**
     *  Returns the joystick to which this axis object belongs.
     *
     * @return the pre-existing instance
     */
    public Joystick getJoystick(); 

    /**
     *  Returns the name of this joystick.
     *
     *  @return the name of this joystick.
     */
    public String getName(); 

    /**
     *  Returns the logical identifier of this joystick axis.
     *
     *  @return the logical identifier of this joystick.
     */
    public String getLogicalId(); 

    /**
     *  Returns the unique buttonId of this joystick axis within a given 
     *  InputManager context.
     *
     *  @return the buttonId of this joystick axis.
     */
    public int getButtonId(); 
}
