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
package com.jme3.app.state;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.jme3.app.Application;
import com.jme3.post.SceneProcessor;
import com.jme3.renderer.Camera;
import com.jme3.renderer.RenderManager;
import com.jme3.renderer.ViewPort;
import com.jme3.system.NullRenderer;
import com.jme3.texture.FrameBuffer;
import com.jme3.texture.Image;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VideoRecorderAppStateTest {

    @Test
    void captureFollowsScaleChangesWhileRecording(@TempDir Path directory) throws IOException {
        CaptureRenderer renderer = new CaptureRenderer();
        RenderManager manager = new RenderManager(renderer);
        ViewPort view = manager.createPostView("gui", new Camera(32, 24));
        view.getCamera().setViewPort(0.5f, 1f, 0f, 1f);
        Application app = mock(Application.class);
        when(app.getRenderManager()).thenReturn(manager);
        Path video = directory.resolve("capture.avi");
        VideoRecorderAppState recorder = new VideoRecorderAppState(video.toFile());
        recorder.initialize(new AppStateManager(app), app);
        SceneProcessor processor = view.getProcessors().get(0);
        try {
            for (int scale : new int[]{2, 3, 1, 2}) {
                int width = 32 * scale;
                int height = 24 * scale;
                manager.notifyReshape(32, 24, width, height);
                processor.preFrame(0f);
                manager.applyViewPort(view);
                processor.postFrame(null);

                assertEquals(width * height * 4, renderer.bytes);
                assertArrayEquals(new int[]{0, 0, width, height}, renderer.captureBounds);
                assertArrayEquals(new int[]{width / 2, 0, width / 2, height}, renderer.bounds);
            }
        } finally {
            recorder.cleanup();
        }

        // Decode the MJPEG chunks to check orientation, channel order and the fixed AVI size.
        byte[] data = Files.readAllBytes(video);
        int movie = new String(data, StandardCharsets.ISO_8859_1).indexOf("movi");
        assertTrue(movie >= 0);
        ByteBuffer chunks = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
        chunks.position(movie + 4);
        for (int i = 0; i < 4; i++) {
            assertEquals("00db", new String(data, chunks.position(), 4, StandardCharsets.US_ASCII));
            chunks.position(chunks.position() + 4);
            int size = chunks.getInt();
            BufferedImage frame = ImageIO.read(new ByteArrayInputStream(data, chunks.position(), size));
            assertEquals(64, frame.getWidth());
            assertEquals(48, frame.getHeight());
            assertTrue((frame.getRGB(8, 8) & 0xff) > 230, "top left should be blue");
            assertTrue((frame.getRGB(56, 40) >> 16 & 0xff) > 230, "bottom right should be red");
            chunks.position(chunks.position() + size);
        }
    }

    private static final class CaptureRenderer extends NullRenderer {
        private int[] bounds;
        private int[] captureBounds;
        private int bytes;

        @Override
        public void setViewPort(int x, int y, int width, int height) {
            bounds = new int[]{x, y, width, height};
        }

        @Override
        public void readFrameBufferWithFormat(FrameBuffer buffer, ByteBuffer pixels, Image.Format format) {
            captureBounds = bounds;
            bytes = pixels.remaining();
            ByteBuffer bgra = pixels.duplicate().order(ByteOrder.LITTLE_ENDIAN);
            for (int y = 0; y < bounds[3] && bgra.hasRemaining(); y++) {
                for (int x = 0; x < bounds[2] && bgra.hasRemaining(); x++) {
                    boolean right = x >= bounds[2] / 2;
                    boolean top = y >= bounds[3] / 2;
                    int color = top ? 0xff0000ff : 0xffff0000;
                    bgra.putInt(right == top ? 0xff000000 : color);
                }
            }
        }
    }
}
