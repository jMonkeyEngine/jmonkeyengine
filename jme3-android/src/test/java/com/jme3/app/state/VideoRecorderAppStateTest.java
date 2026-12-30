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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.graphics.Bitmap;
import com.jme3.app.Application;
import com.jme3.post.SceneProcessor;
import com.jme3.renderer.Camera;
import com.jme3.renderer.RenderManager;
import com.jme3.renderer.ViewPort;
import com.jme3.system.NullRenderer;
import com.jme3.texture.FrameBuffer;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

class VideoRecorderAppStateTest {

    @Test
    @Timeout(15)
    void failedReadRestoresTheSplitViewportAndReleasesTheBuffer(@TempDir Path directory) {
        CaptureRenderer renderer = new CaptureRenderer();
        RenderManager manager = new RenderManager(renderer);
        ViewPort view = manager.createPostView("gui", new Camera(5, 3));
        view.getCamera().setViewPort(0.5f, 1f, 0f, 1f);
        Application app = mock(Application.class);
        when(app.getRenderManager()).thenReturn(manager);
        VideoRecorderAppState recorder = new VideoRecorderAppState(directory.resolve("capture.avi").toFile());
        recorder.initialize(new AppStateManager(app), app);
        SceneProcessor processor = view.getProcessors().get(0);
        try (MockedStatic<Bitmap> bitmaps = mockStatic(Bitmap.class)) {
            Bitmap bitmap = mock(Bitmap.class);
            bitmaps.when(() -> Bitmap.createBitmap(10, 6, Bitmap.Config.RGB_565)).thenReturn(bitmap);
            manager.notifyReshape(5, 3, 10, 6);
            processor.preFrame(0f);
            FrameBuffer output = new FrameBuffer(15, 9, 1);
            view.setOutputFrameBuffer(output);
            manager.applyViewPort(view);
            renderer.failRead = true;

            assertThrows(IllegalStateException.class, () -> processor.postFrame(output));
            assertEquals(15 * 9 * 4, renderer.bytes);
            assertArrayEquals(new int[]{0, 0, 15, 9}, renderer.captureBounds);
            assertArrayEquals(new int[]{7, 0, 8, 9}, renderer.bounds);
        } finally {
            recorder.cleanup();
        }
    }

    @Test
    @Timeout(15)
    void captureResizesWithoutChangingTheEncodedFrameSize(@TempDir Path directory) {
        CaptureRenderer renderer = new CaptureRenderer();
        RenderManager manager = new RenderManager(renderer);
        ViewPort view = manager.createPostView("gui", new Camera(5, 3));
        view.getCamera().setViewPort(0.5f, 1f, 0f, 1f);
        Application app = mock(Application.class);
        when(app.getRenderManager()).thenReturn(manager);
        VideoRecorderAppState recorder = new VideoRecorderAppState(directory.resolve("capture.avi").toFile());
        recorder.initialize(new AppStateManager(app), app);
        SceneProcessor processor = view.getProcessors().get(0);
        Bitmap bitmap = mock(Bitmap.class);
        when(bitmap.getConfig()).thenReturn(Bitmap.Config.RGB_565);
        when(bitmap.compress(eq(Bitmap.CompressFormat.JPEG), anyInt(), any(OutputStream.class)))
                .thenReturn(true);

        try (MockedStatic<Bitmap> bitmaps = mockStatic(Bitmap.class)) {
            bitmaps.when(() -> Bitmap.createBitmap(10, 6, Bitmap.Config.RGB_565)).thenReturn(bitmap);
            for (int scale : new int[]{2, 3, 1, 2}) {
                int width = 5 * scale;
                int height = 3 * scale;
                manager.notifyReshape(5, 3, width, height);
                processor.preFrame(0f);
                manager.applyViewPort(view);
                processor.postFrame(null);

                assertEquals(width * height * 4, renderer.bytes);
                assertArrayEquals(new int[]{0, 0, width, height}, renderer.captureBounds);
                assertArrayEquals(new int[]{width / 2, 0, width - width / 2, height}, renderer.bounds);
            }
        } finally {
            recorder.cleanup();
        }

        ArgumentCaptor<int[]> frames = ArgumentCaptor.forClass(int[].class);
        verify(bitmap, times(4)).setPixels(frames.capture(), eq(0), eq(10), eq(0), eq(0), eq(10), eq(6));
        for (int[] frame : frames.getAllValues()) {
            assertEquals(0xff0000ff, frame[0], "top left should be blue");
            assertEquals(0xffff0000, frame[59], "bottom right should be red");
        }
        verify(bitmap, times(4)).compress(eq(Bitmap.CompressFormat.JPEG), anyInt(), any(OutputStream.class));
    }

    private static final class CaptureRenderer extends NullRenderer {
        private int[] bounds;
        private int[] captureBounds;
        private int bytes;
        private boolean failRead;

        @Override
        public void setViewPort(int x, int y, int width, int height) {
            bounds = new int[]{x, y, width, height};
        }

        @Override
        public void readFrameBuffer(FrameBuffer buffer, ByteBuffer pixels) {
            captureBounds = bounds;
            bytes = pixels.remaining();
            if (failRead) {
                throw new IllegalStateException("Frame read failed");
            }
            for (int y = 0; y < bounds[3]; y++) {
                for (int x = 0; x < bounds[2]; x++) {
                    boolean right = x >= bounds[2] / 2;
                    boolean top = y >= bounds[3] / 2;
                    pixels.put((byte) (right && !top ? 255 : 0));
                    pixels.put((byte) 0);
                    pixels.put((byte) (!right && top ? 255 : 0));
                    pixels.put((byte) 255);
                }
            }
        }
    }
}
