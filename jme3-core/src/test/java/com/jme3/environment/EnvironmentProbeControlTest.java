/*
 * Copyright (c) 2026 jMonkeyEngine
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
 * "AS IS" AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT
 * LIMITED TO, THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A
 * PARTICULAR PURPOSE ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER
 * OR CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL,
 * EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO,
 * PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR
 * PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF
 * LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING
 * NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.jme3.environment;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

import com.jme3.renderer.Camera;
import com.jme3.renderer.RenderManager;
import com.jme3.renderer.Renderer;
import com.jme3.renderer.ViewPort;
import com.jme3.system.NullRenderer;
import com.jme3.texture.FrameBuffer;
import org.junit.jupiter.api.Test;

class EnvironmentProbeControlTest {

    @Test
    void failedBakeRestoresTheSceneCameraAndPixelBounds() {
        Renderer renderer = spy(new NullRenderer());
        RenderManager manager = new RenderManager(renderer);
        Camera camera = new Camera(320, 240);
        ViewPort view = manager.createMainView("scene", camera);
        FrameBuffer output = new FrameBuffer(640, 480, 1);
        view.setOutputFrameBuffer(output);
        EnvironmentProbeControl probe = new EnvironmentProbeControl() {
            @Override
            void rebakeNow(RenderManager manager) {
                manager.setCamera(new Camera(128, 128), false);
                throw new IllegalStateException("test bake failure");
            }
        };

        assertThrows(IllegalStateException.class, () -> probe.render(manager, view));

        assertSame(camera, manager.getCurrentCamera());
        verify(renderer).setFrameBuffer(output);
        verify(renderer).setViewPort(0, 0, 640, 480);
        verify(renderer).setClipRect(0, 0, 640, 480);
    }
}
