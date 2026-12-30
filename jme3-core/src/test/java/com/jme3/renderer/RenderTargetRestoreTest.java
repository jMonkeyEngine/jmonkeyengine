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
package com.jme3.renderer;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.jme3.app.state.ScreenshotAppState;
import com.jme3.asset.DesktopAssetManager;
import com.jme3.effect.ParticleEmitter;
import com.jme3.effect.ParticleMesh;
import com.jme3.light.DirectionalLight;
import com.jme3.material.Material;
import com.jme3.math.Vector3f;
import com.jme3.scene.Geometry;
import com.jme3.shadow.DirectionalLightShadowRenderer;
import com.jme3.system.NullRenderer;
import com.jme3.texture.FrameBuffer;
import java.io.File;
import java.nio.ByteBuffer;
import org.junit.jupiter.api.Test;

class RenderTargetRestoreTest {
    private final RecordingRenderer renderer = new RecordingRenderer();
    private final RenderManager manager = new RenderManager(renderer);
    private final Camera camera = new Camera(320, 240);
    private final ViewPort view = manager.createMainView("scene", camera);

    @Test
    void shadowsRestoreThePhysicalViewportAndClipRect() {
        manager.notifyReshape(320, 240, 640, 480);
        DirectionalLightShadowRenderer shadows = new DirectionalLightShadowRenderer(
                new DesktopAssetManager(true), 128, 1);
        shadows.setLight(new DirectionalLight(new Vector3f(-1, -2, -3).normalizeLocal()));
        shadows.initialize(manager, view);

        manager.applyViewPort(view);
        shadows.postQueue(view.getQueue());
        assertSame(camera, manager.getCurrentCamera());
        renderer.assertBounds(0, 0, 640, 480);

        camera.setViewPort(0.5f, 1f, 0f, 1f);
        view.setOutputFrameBuffer(new FrameBuffer(800, 600, 1));
        manager.applyViewPort(view);
        shadows.postQueue(view.getQueue());
        renderer.assertBounds(400, 0, 400, 600);
        assertEquals(320, camera.getWidth());
        assertEquals(240, camera.getHeight());
    }

    @Test
    void sameCameraReappliesTheViewportAfterABufferSwitchAndClipReset() {
        camera.setViewPort(0.5f, 1f, 0f, 1f);
        manager.notifyReshape(320, 240, 640, 480);
        manager.applyViewPort(view);
        renderer.setViewPort(0, 0, 640, 480);
        renderer.clearClipRect();

        view.setOutputFrameBuffer(new FrameBuffer(640, 480, 1));
        manager.applyViewPort(view);

        renderer.assertBounds(320, 0, 320, 480);
    }

    @Test
    void blitRestoresTheSplitViewportAfterBindingTheApplicationOverride() {
        FrameBuffer target = new FrameBuffer(641, 480, 1);
        camera.setViewPort(0.5f, 1f, 0f, 1f);
        RenderManager blit = new RenderManager(renderer) {
            @Override
            public void renderGeometry(Geometry geometry) {
                renderer.assertBounds(0, 0, 320, 240);
            }
        };
        blit.setCamera(camera, false, target.getWidth(), target.getHeight());

        blit.renderFrameBufferBlit(new Geometry(), new Camera(320, 240), target);

        assertSame(target, renderer.override);
        assertSame(camera, blit.getCurrentCamera());
        renderer.assertBounds(320, 0, 321, 480);
    }

    @Test
    void blitRestoresTheOriginalTargetEvenWhenDrawingFails() {
        RenderManager failing = new RenderManager(renderer) {
            @Override
            public void renderGeometry(Geometry geometry) {
                renderer.assertBounds(0, 0, 160, 120);
                throw new IllegalStateException("test draw failure");
            }
        };
        failing.setCamera(camera, false, 640, 480);
        Camera temporary = new Camera(160, 120);
        assertThrows(IllegalStateException.class,
                () -> failing.renderFrameBufferBlit(new Geometry(), temporary, null));
        assertSame(camera, failing.getCurrentCamera());
        renderer.assertBounds(0, 0, 640, 480);
    }

    @Test
    void pointSpriteSizesUseTheRenderedWidth() {
        camera.setViewPort(0.25f, 0.5f, 0f, 1f);
        view.setOutputFrameBuffer(new FrameBuffer(800, 600, 1));
        ParticleEmitter emitter = new ParticleEmitter("point", ParticleMesh.Type.Point, 1);
        Material material = new Material(new DesktopAssetManager(true), "Common/MatDefs/Misc/Particle.j3md");
        emitter.setMaterial(material);

        emitter.runControlRender(manager, view);

        assertEquals(camera.getProjectionMatrix().m00 * 100f,
                (float) material.getParam("Quadratic").getValue());
    }

    @Test
    void screenshotReadsAllPixelsAndRestoresTheSplitViewport() {
        manager.notifyReshape(320, 240, 641, 481);
        camera.setViewPort(0.5f, 1f, 0f, 1f);
        manager.applyViewPort(view);
        ScreenshotAppState screenshot = new ScreenshotAppState("") {
            @Override
            protected void writeImageFile(File file) {
                // Only the framebuffer read is under test.
            }
        };
        screenshot.initialize(manager, view);
        screenshot.takeScreenshot();
        screenshot.postFrame(null);
        assertEquals(641 * 481 * 4, renderer.bytesRead);
        renderer.assertBounds(320, 0, 321, 481);
    }

    private static final class RecordingRenderer extends NullRenderer {
        private int[] viewport;
        private int[] clipRect;
        private int bytesRead;
        private FrameBuffer override;

        @Override
        public void setMainFrameBufferOverride(FrameBuffer buffer) {
            override = buffer;
            if (buffer != null) {
                // GLRenderer sets the full viewport when binding an offscreen framebuffer.
                setViewPort(0, 0, buffer.getWidth(), buffer.getHeight());
            }
        }

        @Override
        public void setViewPort(int x, int y, int width, int height) {
            viewport = new int[]{x, y, width, height};
        }

        @Override
        public void setClipRect(int x, int y, int width, int height) {
            clipRect = new int[]{x, y, width, height};
        }

        @Override
        public void clearClipRect() {
            clipRect = null;
        }

        @Override
        public void readFrameBuffer(FrameBuffer buffer, ByteBuffer pixels) {
            assertArrayEquals(new int[]{0, 0, 641, 481}, viewport);
            bytesRead = pixels.remaining();
        }

        private void assertBounds(int x, int y, int width, int height) {
            int[] expected = {x, y, width, height};
            assertArrayEquals(expected, viewport);
            assertArrayEquals(expected, clipRect);
        }
    }
}
