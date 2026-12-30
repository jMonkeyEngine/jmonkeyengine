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
package com.jme3.renderer.opengl;

import static com.jme3.renderer.opengl.GLFbo.GL_COLOR_ATTACHMENT0_EXT;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jme3.renderer.RenderManager;
import com.jme3.renderer.RendererException;
import com.jme3.texture.FrameBuffer;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Checks native blit bindings and masks, including a nonzero window framebuffer.
 */
class GlRendererBlitTest extends FrameBufferTestSupport {

    @Test
    void nativeBlitSelectsExactlyOneTargetAndRestoresMrt() {
        FrameBuffer source = bufferedFramebuffer(2);
        FrameBuffer destination = bufferedFramebuffer(3);
        source.setTargetIndex(1);
        destination.setMultiTarget(true);
        renderer.setFrameBuffer(destination);

        RenderManager manager = new RenderManager(renderer);
        manager.blitFrameBuffer(source, destination);
        assertEquals(GL.GL_COLOR_BUFFER_BIT, driver.blitMask);
        assertEquals(GL_COLOR_ATTACHMENT0_EXT, driver.blitReadBuffer);
        assertEquals(List.of(GL_COLOR_ATTACHMENT0_EXT), driver.blitDrawBuffers);
        assertEquals(1, source.getTargetIndex());
        assertTrue(destination.isMultiTarget());

        source.setMultiTarget(true);
        manager.blitFrameBuffer(source, destination, 1, 2, true);
        assertEquals(GL.GL_COLOR_BUFFER_BIT | GL.GL_DEPTH_BUFFER_BIT, driver.blitMask);
        assertEquals(GL_COLOR_ATTACHMENT0_EXT + 1, driver.blitReadBuffer);
        assertEquals(List.of(GL_COLOR_ATTACHMENT0_EXT + 2), driver.blitDrawBuffers);
        assertTrue(source.isMultiTarget());
        assertTrue(destination.isMultiTarget());
        assertEquals(destination.getId(), driver.drawFramebuffer);
        assertEquals(3, driver.drawBuffers.get(destination.getId()).size());
        renderer.setFrameBuffer(source);
        assertEquals(GL_COLOR_ATTACHMENT0_EXT, driver.readBuffers.get(source.getId()));
    }

    @Test
    void windowBlitBypassesOverrideThenRestoresOffscreenPass() {
        initializeRenderer(77);
        RenderManager manager = new RenderManager(renderer);
        manager.notifyReshape(320, 240, 641, 481);
        FrameBuffer source = bufferedFramebuffer(1);
        FrameBuffer previous = bufferedFramebuffer(1);
        renderer.setMainFrameBufferOverride(source);
        renderer.setFrameBuffer(previous);
        renderer.setViewPort(1, 2, 5, 6);
        manager.blitFrameBuffer(source, null);
        assertEquals(77, driver.blitDrawFramebuffer);
        assertEquals(source.getId(), driver.blitReadFramebuffer);
        assertEquals(previous.getId(), driver.drawFramebuffer);
        assertEquals(previous.getId(), driver.readFramebuffer);
        assertSame(source, renderer.getMainFrameBufferOverride());
        assertEquals(1, driver.viewportX);
        assertEquals(5, driver.viewportWidth);
        assertFalse(renderer.getClipRect(new int[4]));
    }

    @Test
    void nativeFailureRestoresReadAndDrawBindingsAndPixelBounds() {
        FrameBuffer source = bufferedFramebuffer(2);
        FrameBuffer destination = bufferedFramebuffer(3);
        source.setMultiTarget(true);
        destination.setTargetIndex(1);
        FrameBuffer previous = bufferedFramebuffer(1);
        renderer.setFrameBuffer(previous);
        renderer.setViewPort(1, 2, 5, 6);
        renderer.setClipRect(2, 2, 3, 4);
        driver.failBlit = true;
        RenderManager manager = new RenderManager(renderer);

        assertThrows(RendererException.class, () ->
                manager.blitFrameBuffer(source, destination, 1, 2, false));

        assertSame(previous, renderer.getCurrentFrameBuffer());
        assertEquals(previous.getId(), driver.drawFramebuffer);
        assertEquals(previous.getId(), driver.readFramebuffer);
        assertTrue(source.isMultiTarget());
        assertEquals(1, destination.getTargetIndex());
        int[] pixels = new int[4];
        assertTrue(renderer.getViewPort(pixels));
        assertArrayEquals(new int[]{1, 2, 5, 6}, pixels);
        assertTrue(renderer.getClipRect(pixels));
        assertArrayEquals(new int[]{2, 2, 3, 4}, pixels);
    }
}
