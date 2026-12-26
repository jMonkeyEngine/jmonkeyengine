/*
 * Copyright (c) 2009-2021 jMonkeyEngine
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
package com.jme3.app.state;

import com.jme3.app.Application;
import com.jme3.renderer.ViewPort;
import com.jme3.vulkan.commands.CommandBuffer;

/**
 * AppState represents continuously executing code inside the main loop.
 * 
 * An <code>AppState</code> can track when it is attached to the 
 * {@link AppStateManager} or when it is detached. 
 * 
 * <code>AppState</code>s are initialized in the render thread, upon a call to 
 * {@link AppState#initialize(com.jme3.app.state.AppStateManager, com.jme3.app.Application) }
 * and are de-initialized upon a call to {@link AppState#cleanup()}. 
 * Implementations should return the correct value with a call to 
 * {@link AppState#isInitialized() } as specified above.
 * 
 * <ul>
 * <li>If a detached AppState is attached then <code>initialize()</code> will be called
 * on the following render pass.
 * </li>
 * <li>If an attached AppState is detached then <code>cleanup()</code> will be called
 * on the following render pass.
 * </li>
 * <li>If you attach an already-attached <code>AppState</code> then the second attach
 * is a no-op and will return false.
 * </li>
 * <li>If you both attach and detach an <code>AppState</code> within one frame then
 * neither <code>initialize()</code> or <code>cleanup()</code> will be called,
 * although if either is called both will be.
 * </li>
 * <li>If you both detach and then re-attach an <code>AppState</code> within one frame
 * then on the next update pass its <code>cleanup()</code> and <code>initialize()</code>
 * methods will be called in that order.
 * </li>
 * </ul>
 * @author Kirill Vainer
 */
@Deprecated
public interface AppState {

    void initialize(AppStateManager stateManager, Application app);

    void attached(AppStateManager stateManager);

    void detached(AppStateManager stateManager);

    void update(float tpf);

    void render(CommandBuffer cmd, ViewPort vp);

    void cleanup();

}
