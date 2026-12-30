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
package com.jme3.scene;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.fail;

import com.jme3.asset.ModelKey;
import com.jme3.export.JmeExporter;
import com.jme3.export.binary.BinaryExporter;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Tests that exporting links never changes the live scene graph. */
class AssetLinkNodeExportTest {
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void failedExportKeepsTheOriginalChildren(boolean failInUserData) {
        AssetLinkNode node = new AssetLinkNode();
        IOException failure = new IOException("Cannot export model key");
        ModelKey key = new ModelKey("part.j3o") {
            @Override
            public void write(JmeExporter exporter) throws IOException {
                throw failure;
            }
        };
        Node child = new Node("part");
        node.attachLinkedChild(child, key);
        if (failInUserData) {
            // Spatial writes user data before AssetLinkNode writes its model keys.
            node.setUserData("key", key);
        }

        List<Spatial> children = node.getChildren();
        BinaryExporter exporter = new BinaryExporter();
        IOException thrown = assertThrows(IOException.class,
                () -> exporter.save(node, new ByteArrayOutputStream()));
        assertSame(failure, thrown);
        assertSame(children, node.getChildren());
        assertEquals(1, node.getQuantity());
        assertSame(child, node.getChild(0));
        assertSame(node, child.getParent());
    }

    @Test
    void exportWritesTheKeyWithoutHidingOrWritingTheChild() throws IOException {
        AssetLinkNode node = new AssetLinkNode();
        Node child = new Node("part") {
            @Override
            public void write(JmeExporter exporter) {
                fail("Linked children must not be serialized");
            }
        };
        ModelKey key = new ModelKey("part.j3o") {
            @Override
            public void write(JmeExporter exporter) throws IOException {
                assertSame(child, node.getChild(0));
                super.write(exporter);
            }
        };
        node.attachLinkedChild(child, key);
        new BinaryExporter().save(node, new ByteArrayOutputStream());
    }
}
