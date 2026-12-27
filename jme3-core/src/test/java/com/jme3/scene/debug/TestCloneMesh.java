/*
 * Copyright (c) 2021 jMonkeyEngine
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
package com.jme3.scene.debug;

import com.jme3.asset.AssetManager;
import com.jme3.asset.DesktopAssetManager;
import com.jme3.export.binary.BinaryExporter;
import com.jme3.math.Vector3f;
import com.jme3.mesh.shape.Arrow;
import com.jme3.mesh.shape.Grid;
import com.jme3.mesh.shape.WireBox;
import com.jme3.mesh.shape.WireSphere;
import com.jme3.util.clone.Cloner;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

/**
 * Test cloning/saving/loading debug meshes of various types.
 *
 * @author Stephen Gold sgold@sonic.net
 */
public class TestCloneMesh {
    // *************************************************************************
    // new methods exposed

    /**
     * Test cloning/saving/loading an Arrow.
     */
    @Test
    public void testCloneArrow() {
        Arrow arrow = new Arrow(new Vector3f(1f, 1f, 1f));

        Arrow deepClone = Cloner.deepClone(arrow);
        Assertions.assertNotNull(deepClone);
        Assertions.assertNotEquals(deepClone, arrow);

        AssetManager assetManager = new DesktopAssetManager();
        Arrow saveAndLoad = BinaryExporter.saveAndLoad(assetManager, arrow);
        Assertions.assertNotNull(saveAndLoad);
        Assertions.assertNotEquals(deepClone, saveAndLoad);
    }

    /**
     * Test cloning/saving/loading a Grid.
     */
    @Test
    public void testCloneGrid() {
        Grid grid = new Grid(5, 5, 1f);

        Grid deepClone = Cloner.deepClone(grid);
        Assertions.assertNotNull(deepClone);
        Assertions.assertNotEquals(deepClone, grid);

        AssetManager assetManager = new DesktopAssetManager();
        Grid saveAndLoad = BinaryExporter.saveAndLoad(assetManager, grid);
        Assertions.assertNotNull(saveAndLoad);
        Assertions.assertNotEquals(deepClone, saveAndLoad);
    }

    /**
     * Test cloning/saving/loading a WireBox.
     */
    @Test
    public void testCloneWireBox() {
        WireBox box = new WireBox(0.5f, 0.5f, 0.5f);

        WireBox deepClone = Cloner.deepClone(box);
        Assertions.assertNotNull(deepClone);
        Assertions.assertNotEquals(deepClone, box);

        AssetManager assetManager = new DesktopAssetManager();
        WireBox saveAndLoad = BinaryExporter.saveAndLoad(assetManager, box);
        Assertions.assertNotNull(saveAndLoad);
        Assertions.assertNotEquals(deepClone, saveAndLoad);
    }

    /**
     * Test cloning/saving/loading a WireSphere.
     */
    @Test
    public void testCloneWireSphere() {
        WireSphere sphere = new WireSphere(1f);

        WireSphere deepClone = Cloner.deepClone(sphere);
        Assertions.assertNotNull(deepClone);
        Assertions.assertNotEquals(deepClone, sphere);

        AssetManager assetManager = new DesktopAssetManager();
        WireSphere saveAndLoad
                = BinaryExporter.saveAndLoad(assetManager, sphere);
        Assertions.assertNotNull(saveAndLoad);
        Assertions.assertNotEquals(deepClone, saveAndLoad);
    }

    /**
     * Test cloning/saving/loading a WireFrustum.
     */
    @Test
    public void testIssue1462() {
        Vector3f[] vertices = new Vector3f[8];
        for (int vertexIndex = 0; vertexIndex < 8; vertexIndex++) {
            vertices[vertexIndex] = new Vector3f();
        }
        WireFrustum wireFrustum = new WireFrustum(vertices);
        WireFrustum deepClone = Cloner.deepClone(wireFrustum);
        Assertions.assertNotNull(deepClone);
        Assertions.assertNotEquals(deepClone, wireFrustum);

        AssetManager assetManager = new DesktopAssetManager();
        WireFrustum saveAndLoad
                = BinaryExporter.saveAndLoad(assetManager, wireFrustum);
        Assertions.assertNotNull(saveAndLoad);
        Assertions.assertNotEquals(deepClone, saveAndLoad);
    }
}
