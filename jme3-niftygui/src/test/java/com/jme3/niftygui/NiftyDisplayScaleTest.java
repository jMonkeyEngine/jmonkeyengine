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
package com.jme3.niftygui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.jme3.asset.AssetKey;
import com.jme3.asset.AssetManager;
import com.jme3.material.MaterialDef;
import com.jme3.renderer.Camera;
import com.jme3.renderer.RenderManager;
import com.jme3.renderer.Renderer;
import com.jme3.renderer.ViewPort;
import com.jme3.shader.VarType;
import com.jme3.system.NullRenderer;
import de.lessvoid.nifty.Nifty;
import org.junit.jupiter.api.Test;

class NiftyDisplayScaleTest {

    @Test
    void layoutStaysLogicalAndClipsUsePhysicalViewportCoordinates() {
        Renderer renderer = spy(new NullRenderer());
        RenderManager manager = new RenderManager(renderer);
        Camera camera = new Camera(320, 240);
        camera.setViewPort(0.5f, 1f, 0f, 1f);
        ViewPort view = manager.createPostView("gui", camera);
        manager.notifyReshape(320, 240, 960, 720);

        NiftyJmeDisplay display = new NiftyJmeDisplay();
        display.assetManager = mock(AssetManager.class);
        MaterialDef unshaded = new MaterialDef(display.assetManager, "unshaded");
        unshaded.addMaterialParam(VarType.Boolean, "VertexColor", false);
        when(display.assetManager.loadAsset(new AssetKey<MaterialDef>("Common/MatDefs/Misc/Unshaded.j3md")))
                .thenReturn(unshaded);
        display.nifty = mock(Nifty.class);
        display.inputSys = new InputSystemJme(null);
        display.renderDev = new RenderDeviceJme(display);
        display.initialize(manager, view);
        display.reshape(view, 960, 720);

        assertEquals(320, display.getWidth());
        assertEquals(240, display.getHeight());
        display.renderDev.enableClip(20, 10, 100, 50);
        verify(renderer).setClipRect(510, 570, 120, 120);
    }
}
