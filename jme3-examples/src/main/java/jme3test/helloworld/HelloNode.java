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

package jme3test.helloworld;

import com.jme3.example.SimpleApplication;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Quaternion;
import com.jme3.scene.shape.Box;
import com.jme3.vulkan.material.experimental.UnshadedTechnique;
import com.jme3.vulkan.scene.Node;
import com.jme3.vulkan.scene.properties.BaseColor;
import com.jme3.window.AppRunner;

/** Sample 2 - How to use nodes as handles to manipulate objects in the scene.
 * You can rotate, translate, and scale objects by manipulating their parent nodes.
 * Root nodes are special: only what is attached to a root node appears in the scene. */
public class HelloNode extends SimpleApplication {

    public static void main(String[] args){
        HelloNode app = new HelloNode();
        app.start();
    }

    @Override
    protected void simpleInit(AppRunner runner) {

        /* create a blue box at coordinates (1,-1,1) */
        Box box1 = new Box(engine, 1f, 1f, 1f);
        Node blue = scene.createNode();
        blue.setMesh(box1);
        blue.setTag(UnshadedTechnique.TAG);
        blue.setTranslation(1f, -1f, 1f);
        blue.set(BaseColor.class, ColorRGBA.Blue);

        /* create a red box at coordinates (1,3,1) */
        Box box2 = new Box(engine, 1f, 1f, 1f);
        Node red = scene.createNode();
        red.setMesh(box2);
        red.setTag(UnshadedTechnique.TAG);
        red.setTranslation(1f, 3f, 1f);
        red.set(BaseColor.class, ColorRGBA.Red);

        /* Create a pivot node at (0,0,0) and make it a root */
        Node pivot = scene.createRootNode();
        pivot.attachChild(blue);
        pivot.attachChild(red);

        /* Rotate the pivot node: Note that both boxes have rotated! */
        pivot.rotate(new Quaternion().fromAngles(.4f, .4f, 0f));

    }

    @Override
    protected void simpleUpdate(AppRunner runner) {
        // nothing to do here yet
    }

}

