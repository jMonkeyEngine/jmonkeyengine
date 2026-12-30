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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jme3.asset.DesktopAssetManager;
import com.jme3.material.RenderState;
import com.jme3.scene.Mesh;
import com.jme3.scene.VertexBuffer;
import com.jme3.shader.Shader;
import com.jme3.system.NullRenderer;
import com.jme3.texture.FrameBuffer;
import com.jme3.texture.FrameBuffer.FrameBufferTarget;
import com.jme3.texture.Image.Format;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Exercises the real blit material and its technique selection without a GL context.
 */
class FrameBufferBlitTest {
    private final RecordingRenderer renderer = new RecordingRenderer();
    private final RenderManager manager = new RenderManager(renderer);
    private final DesktopAssetManager assets = new DesktopAssetManager(true);
    private final FrameBuffer source = buffer(1);
    private final FrameBuffer destination = buffer(1);

    @BeforeEach
    void initialize() {
        renderer.initialize();
        source.setTargetIndex(1);
        destination.setMultiTarget(true);
    }

    private static FrameBuffer buffer(int samples) {
        FrameBuffer buffer = new FrameBuffer(32, 24, samples);
        for (int i = 0; i < 3; i++) {
            buffer.addColorTarget(FrameBufferTarget.newTarget(new Texture2D(32, 24, samples, Format.RGBA8)));
        }
        buffer.setDepthTarget(FrameBufferTarget.newTarget(new Texture2D(32, 24, samples, Format.Depth24)));
        return buffer;
    }

    @Test
    void defaultBlitIgnoresCurrentSelectionsAndLeavesDepthAlone() {
        manager.blitFrameBufferWithShader(assets, source, destination);
        assertSame(source.getColorTarget(0).getTexture(), renderer.color);
        assertSame(destination, renderer.drawBuffer);
        assertEquals(0, renderer.drawIndex);
        assertFalse(renderer.defines.contains("COPY_DEPTH"));
        assertFalse(renderer.defines.contains("BLIT_SRGB"));
        assertFalse(renderer.defines.contains("RESOLVE_MS"));
        assertFalse(renderer.state.isDepthTest());
        assertFalse(renderer.state.isDepthWrite());
        assertEquals(1, source.getTargetIndex());
        assertTrue(destination.isMultiTarget());
        assertNull(renderer.current);
    }

    @Test
    void shaderCopiesDifferentAttachmentsAndResetsAllOptionalFeatures() {
        FrameBuffer multisampled = buffer(4);
        manager.blitFrameBufferWithShader(assets, multisampled, destination, 1, 2, true, true, 4);
        assertSame(multisampled.getColorTarget(1).getTexture(), renderer.color);
        assertSame(multisampled.getDepthTarget().getTexture(), renderer.depth);
        assertEquals(2, renderer.drawIndex);
        assertTrue(renderer.defines.contains("BOUND_DRAW_BUFFER 2"));
        assertTrue(renderer.defines.contains("RESOLVE_MS 4"));
        assertTrue(renderer.defines.contains("COPY_DEPTH"));
        assertTrue(renderer.defines.contains("BLIT_SRGB"));
        assertTrue(renderer.state.isDepthTest());
        assertTrue(renderer.state.isDepthWrite());
        assertEquals(RenderState.TestFunction.Always, renderer.state.getDepthFunc());
        assertTrue(destination.isMultiTarget());

        Mesh quad = renderer.mesh;
        // An unconfigured asset manager cannot load the material again.
        manager.blitFrameBufferWithShader(new DesktopAssetManager(false), source, destination, false, 1);
        assertSame(quad, renderer.mesh);
        assertSame(source.getColorTarget(0).getTexture(), renderer.color);
        assertFalse(renderer.defines.contains("COPY_DEPTH"));
        assertFalse(renderer.defines.contains("RESOLVE_MS"));
        assertFalse(renderer.defines.contains("BLIT_SRGB"));
        assertFalse(renderer.state.isDepthWrite());
        assertFalse(renderer.state.isDepthTest());
    }

    @Test
    void selectedDepthCopyToWindowUsesThePhysicalSizeAndSourceSamples() {
        manager.notifyReshape(320, 240, 641, 481);
        FrameBuffer multisampled = buffer(4);
        renderer.setMainFrameBufferOverride(multisampled);

        manager.blitFrameBufferWithShader(assets, multisampled, null, 2, 0, true);

        assertNull(renderer.drawBuffer);
        assertArrayEquals(new int[]{0, 0, 641, 481}, renderer.drawViewport);
        assertSame(multisampled.getColorTarget(2).getTexture(), renderer.color);
        assertSame(multisampled.getDepthTarget().getTexture(), renderer.depth);
        assertTrue(renderer.defines.contains("RESOLVE_MS 4"));
        assertTrue(renderer.defines.contains("COPY_DEPTH"));
        assertFalse(renderer.defines.contains("BLIT_SRGB"));
        assertSame(multisampled, renderer.override);
        assertSame(multisampled, renderer.current);
    }

    @Test
    void presentationPreservesSplitScreenAndIndependentScissorBehindAnOverride() {
        Camera camera = new Camera(320, 240);
        camera.setViewPort(0.5f, 1f, 0f, 1f);
        renderer.setMainFrameBufferOverride(source);
        renderer.setFrameBuffer(destination);
        manager.setCamera(camera, true, 641, 481);
        renderer.setClipRect(330, 15, 101, 30);

        manager.blitFrameBufferWithShader(assets, source, 320, 240, true);

        assertNull(renderer.drawBuffer);
        assertArrayEquals(new int[]{0, 0, 320, 240}, renderer.drawViewport);
        assertSame(camera, manager.getCurrentCamera());
        assertSame(source, renderer.override);
        assertSame(destination, renderer.current);
        assertArrayEquals(new int[]{320, 0, 321, 481}, renderer.viewport);
        assertArrayEquals(new int[]{330, 15, 101, 30}, renderer.clip);
    }

    @Test
    void drawFailureRestoresOverrideAndForcedStateWithoutEnablingScissor() {
        RenderState forced = new RenderState();
        manager.setForcedRenderState(forced);
        Camera camera = new Camera(320, 240);
        renderer.setMainFrameBufferOverride(source);
        manager.setCamera(camera, false, 640, 480);
        renderer.clearClipRect();
        renderer.fail = true;

        assertThrows(RendererException.class, () ->
                manager.blitFrameBufferWithShader(assets, source, destination, 2, 1, false, true, 1));

        assertSame(camera, manager.getCurrentCamera());
        assertSame(forced, manager.getForcedRenderState());
        assertSame(source, renderer.override);
        assertSame(source, renderer.current);
        assertTrue(destination.isMultiTarget());
        assertEquals(1, source.getTargetIndex());
        assertNull(renderer.clip);
        assertArrayEquals(new int[]{0, 0, 640, 480}, renderer.viewport);
    }

    @Test
    void rejectsInvalidSelectionsAndAliasedImagesBeforeBinding() {
        assertThrows(IllegalArgumentException.class, () ->
                manager.blitFrameBuffer(source, null, 0, 1, false));
        assertThrows(IllegalArgumentException.class, () -> manager.blitFrameBuffer(source, source));
        assertThrows(IllegalArgumentException.class, () ->
                manager.blitFrameBufferWithShader(assets, source, destination, -1, 0, false, false, 1));
        assertThrows(IllegalArgumentException.class, () ->
                manager.blitFrameBufferWithShader(assets, source, destination, 0, 3, false, false, 1));
        assertThrows(IllegalArgumentException.class, () ->
                manager.blitFrameBufferWithShader(assets, source, destination, false, 4));

        Texture2D alias = new Texture2D(source.getColorTarget(0).getTexture().getImage());
        destination.addColorTarget(FrameBufferTarget.newTarget(alias));
        assertThrows(IllegalArgumentException.class, () ->
                manager.blitFrameBufferWithShader(assets, source, destination));
        assertNull(renderer.current);
        assertNull(renderer.mesh);
    }

    @Test
    void rejectsRenderbuffersAndUnsupportedDepthOrMultisampleSampling() {
        FrameBuffer renderbuffer = new FrameBuffer(32, 24, 1);
        renderbuffer.addColorTarget(FrameBufferTarget.newTarget(Format.RGBA8));
        assertThrows(IllegalArgumentException.class, () ->
                manager.blitFrameBufferWithShader(assets, renderbuffer, destination));
        assertThrows(IllegalArgumentException.class, () ->
                manager.blitFrameBufferWithShader(assets, source, renderbuffer, 0, 0, true, false, 1));
        renderer.getCaps().remove(Caps.TextureMultisample);
        assertThrows(UnsupportedOperationException.class, () ->
                manager.blitFrameBufferWithShader(assets, buffer(4), destination));
        renderer.getCaps().remove(Caps.OpenGLES30);
        assertThrows(UnsupportedOperationException.class, () ->
                manager.blitFrameBufferWithShader(assets, source, destination, 0, 0, true, false, 1));
        manager.blitFrameBufferWithShader(assets, source, destination);
        assertFalse(renderer.defines.contains("COPY_DEPTH"));
    }

    @Test
    void rejectsUnsupportedFormatsMipLevelsAndNativeResolves() {
        FrameBuffer integer = new FrameBuffer(32, 24, 1);
        integer.addColorTarget(FrameBufferTarget.newTarget(new Texture2D(32, 24, Format.RGBA8UI)));
        assertThrows(IllegalArgumentException.class, () ->
                manager.blitFrameBufferWithShader(assets, integer, destination));
        FrameBuffer mip = new FrameBuffer(32, 24, 1);
        mip.addColorTarget(FrameBufferTarget.newTarget(new Texture2D(64, 48, Format.RGBA8)).level(1));
        assertThrows(IllegalArgumentException.class, () ->
                manager.blitFrameBufferWithShader(assets, mip, destination));

        FrameBuffer smaller = new FrameBuffer(16, 12, 1);
        smaller.addColorTarget(FrameBufferTarget.newTarget(Format.RGBA8));
        smaller.setDepthTarget(FrameBufferTarget.newTarget(Format.Depth16));
        assertThrows(IllegalArgumentException.class, () -> manager.blitFrameBuffer(buffer(4), smaller));
        assertThrows(IllegalArgumentException.class, () ->
                manager.blitFrameBuffer(source, smaller, 0, 0, true));
        renderer.getCaps().remove(Caps.FrameBufferBlit);
        assertThrows(UnsupportedOperationException.class, () -> manager.blitFrameBuffer(source, destination));
    }

    private static final class RecordingRenderer extends NullRenderer {
        private FrameBuffer override;
        private FrameBuffer current;
        private FrameBuffer drawBuffer;
        private int drawIndex;
        private int[] viewport = new int[4];
        private int[] clip;
        private int[] drawViewport;
        private Texture color;
        private Texture depth;
        private String defines;
        private RenderState state;
        private Mesh mesh;
        private boolean fail;

        @Override
        public void setMainFrameBufferOverride(FrameBuffer buffer) {
            override = buffer;
            if (current == null) {
                setFrameBuffer(buffer);
            }
        }

        @Override
        public FrameBuffer getMainFrameBufferOverride() {
            return override;
        }

        @Override
        public FrameBuffer getCurrentFrameBuffer() {
            return override == null ? current : override;
        }

        @Override
        public void setFrameBuffer(FrameBuffer buffer) {
            current = buffer == null ? override : buffer;
            if (current != null) {
                setViewPort(0, 0, current.getWidth(), current.getHeight());
            }
        }

        @Override
        public void setViewPort(int x, int y, int width, int height) {
            viewport = new int[]{x, y, width, height};
        }

        @Override
        public boolean getViewPort(int[] store) {
            System.arraycopy(viewport, 0, store, 0, 4);
            return true;
        }

        @Override
        public void setClipRect(int x, int y, int width, int height) {
            clip = new int[]{x, y, width, height};
        }

        @Override
        public boolean getClipRect(int[] store) {
            if (clip == null) {
                return false;
            }
            System.arraycopy(clip, 0, store, 0, 4);
            return true;
        }

        @Override
        public void clearClipRect() {
            clip = null;
        }

        @Override
        public void applyRenderState(RenderState renderState) {
            state = renderState;
        }

        @Override
        public void setTexture(int unit, Texture texture) {
            if (texture.getImage().getFormat().isDepthFormat()) {
                depth = texture;
            } else {
                color = texture;
            }
        }

        @Override
        public void setShader(Shader shader) {
            defines = shader.getSources().iterator().next().getDefines();
        }

        @Override
        public void renderMesh(Mesh geometry, int lod, int count, VertexBuffer[] instanceData) {
            assertNull(clip);
            assertNull(override);
            drawBuffer = current;
            drawIndex = current == null ? 0 : current.getTargetIndex();
            drawViewport = viewport;
            mesh = geometry;
            if (fail) {
                throw new RendererException("Simulated draw failure");
            }
        }
    }
}
