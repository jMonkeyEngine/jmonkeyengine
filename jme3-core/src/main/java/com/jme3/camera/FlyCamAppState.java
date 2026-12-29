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
package com.jme3.camera;

import com.jme3.input.FlyByCamera;
import com.jme3.input.InputManager;
import com.jme3.app.App;
import com.jme3.app.AppRunner;

/**
 *  Manages a FlyByCamera.
 * <p>
 * The FlyByCamera is registered with the state's input manager when the state is initialized,
 * and unregistered when it is destroyed. Without an input manager, the camera is not
 * controlled.
 *
 * @author Paul Speed
 */
public class FlyCamAppState implements App {

    private FlyByCamera flyCam;
    private InputManager inputManager;
    // whether the controller is registered with the input manager, if there is one
    private boolean initialized = false;

    /**
     * Creates a state controlling {@code cam} with input from {@code inputManager}.
     *
     * @param cam the camera to control (not null)
     * @param inputManager the input controlling the camera, or null for none
     */
    public FlyCamAppState(Camera cam, InputManager inputManager) {
        this(new FlyByCamera(cam), inputManager);
    }

    /**
     * Creates a state managing {@code flyCam} with input from {@code inputManager}.
     *
     * @param flyCam the controller to manage (not null)
     * @param inputManager the input controlling the camera, or null for none
     */
    public FlyCamAppState(FlyByCamera flyCam, InputManager inputManager) {
        this.flyCam = flyCam;
        this.inputManager = inputManager;
    }

    /**
     * Sets the controller to manage. If the state is initialized, the replaced controller is
     * unregistered from the input manager, and {@code cam} is registered in its place.
     *
     * @param cam the controller to manage (not null)
     */
    public void setCamera(FlyByCamera cam) {
        unregister();
        this.flyCam = cam;
        register();
    }

    /**
     * Returns the camera.
     *
     * @return camera
     */
    public FlyByCamera getCamera() {
        return flyCam;
    }

    /**
     * Sets the input controlling the camera. If the state is initialized, the controller is
     * unregistered from the replaced input manager, and registered with {@code inputManager}.
     *
     * @param inputManager the input controlling the camera, or null for none
     */
    public void setInputManager(InputManager inputManager) {
        unregister();
        this.inputManager = inputManager;
        register();
    }

    /**
     * Returns the input manager.
     *
     * @return the input controlling the camera, or null for none
     */
    public InputManager getInputManager() {
        return inputManager;
    }

    /**
     * Enables or disables the camera's controller. While disabled, it ignores input.
     *
     * @param enabled true to enable, false to disable
     */
    public void setEnabled(boolean enabled) {
        flyCam.setEnabled(enabled);
    }

    /**
     * Tests whether the fly camera is enabled.
     *
     * @return true if the camera's controller is enabled
     */
    public boolean isEnabled() {
        return flyCam.isEnabled();
    }

    @Override
    public void initialize(AppRunner runner) {
        initialized = true;
        register();
    }

    /**
     * Does nothing: the camera is moved as input arrives.
     */
    @Override
    public void update(AppRunner runner) {
    }

    @Override
    public void requestClose(AppRunner runner) {
    }

    @Override
    public void destroy(AppRunner runner) {
        unregister();
        initialized = false;
    }

    @Override
    public void handleAppError(AppRunner runner, Thread thread, Throwable error) {
    }

    private void register() {
        if (initialized && inputManager != null) {
            flyCam.registerWithInput(inputManager);
        }
    }

    private void unregister() {
        if (initialized && inputManager != null) {
            flyCam.unregisterInput();
        }
    }
}
