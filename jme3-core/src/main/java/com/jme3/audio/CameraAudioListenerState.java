/*
 * Copyright (c) 2009-2016 jMonkeyEngine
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
package com.jme3.audio;

import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.camera.Camera;
import com.jme3.app.App;
import com.jme3.app.AppRunner;

/**
 * <code>AudioListenerState</code> updates the audio listener's position,
 * orientation, and velocity from a {@link Camera}.
 *
 * @author Kirill Vainer
 */
public class CameraAudioListenerState implements App {

    private final Camera camera;
    private final AudioListener audioListener;

    /**
     * Creates a state moving a listener with a camera.
     *
     * @param camera camera to follow
     * @param audioListener listener to move
     */
    public CameraAudioListenerState(Camera camera, AudioListener audioListener) {
        this.camera = camera;
        this.audioListener = audioListener;
    }

    @Override
    public void initialize(AppRunner runner) {

    }

    @Override
    public void requestClose(AppRunner runner) {

    }

    @Override
    public void destroy(AppRunner runner) {

    }

    @Override
    public void handleAppError(AppRunner runner, Thread thread, Throwable error) {

    }

    @Override
    public void update(AppRunner runner) {
        if (audioListener == null) {
            return;
        }

        Vector3f lastLocation = audioListener.getLocation();
        Vector3f currentLocation = camera.getLocation();
        Vector3f velocity = audioListener.getVelocity();

        if (!lastLocation.equals(currentLocation)) {
            velocity.set(currentLocation).subtractLocal(lastLocation);
            velocity.multLocal(1f / runner.getTimer().getTimePerFrame());
            audioListener.setLocation(currentLocation);
            audioListener.setVelocity(velocity);
        } else if (!velocity.equals(Vector3f.ZERO)) {
            audioListener.setVelocity(Vector3f.ZERO);
        }

        Quaternion lastRotation = audioListener.getRotation();
        Quaternion currentRotation = camera.getRotation();
        if (!lastRotation.equals(currentRotation)) {
            audioListener.setRotation(currentRotation);
        }
    }

}
