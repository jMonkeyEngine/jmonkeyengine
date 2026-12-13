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
package com.jme3.font;

import com.jme3.math.ColorRGBA8;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.texture.Texture;
import com.jme3.util.struct.Struct;
import com.jme3.util.struct.StructLayout;
import com.jme3.util.struct.StructList;
import com.jme3.vulkan.alloc.BufferType;
import com.jme3.vulkan.alloc.MemoryAllocator;
import com.jme3.vulkan.buffer.GpuBuffer;
import com.jme3.vulkan.buffer.BasicIndexBuffer;
import com.jme3.vulkan.buffer.IdxBuffer;
import com.jme3.vulkan.mesh.BasicMesh;
import com.jme3.vulkan.mesh.CommonAttributes;
import com.jme3.vulkan.mesh.IndexType;
import com.jme3.vulkan.mesh.VertexAttr;
import com.jme3.vulkan.scene.AbstractNodeType;
import com.jme3.vulkan.scene.Node;
import com.jme3.vulkan.scene.properties.ColorMap;

import java.nio.ByteBuffer;

/**
 * One page per BitmapText Font Texture. Renders the letters of its owning {@link BitmapText}
 * that use its font page as one quad each.
 *
 * @author Lim, YongHoon
 */
class BitmapTextPage extends AbstractNodeType {

    private static final int VERTS_PER_QUAD = 4;
    private static final int INDICES_PER_QUAD = 6;

    private final int page;
    private final Texture texture;
    private final MemoryAllocator allocator;
    private final BasicMesh mesh = new BasicMesh();
    private Node node;
    private StructList<TextVertex> vertices;
    private int quadCapacity = -1; // quads the current index buffer holds

    // scratch arrays filled by LetterQuad#storeToArrays
    private final float[] pos = new float[VERTS_PER_QUAD * 3];
    private final float[] tc = new float[VERTS_PER_QUAD * 2];
    private final short[] idx = new short[INDICES_PER_QUAD];

    BitmapTextPage(BitmapFont font, int page, MemoryAllocator allocator) {
        if (font == null) {
            throw new IllegalArgumentException("font cannot be null.");
        }
        this.page = page;
        this.texture = font.getPage(page);
        if (texture == null) {
            throw new IllegalStateException("The font's texture was not found!");
        }
        this.allocator = allocator;
    }

    @Override
    protected void assigned() {
        vertices = new StructList<>(new TextVertex(), 64 * VERTS_PER_QUAD,
                bytes -> allocator.createBuffer(BufferType.Dynamic, bytes, GpuBuffer.Role.Vertex));
        vertices.setupLayout(StructLayout.optimal);
        mesh.addVertexBuffer(vertices);
        node.set(ColorMap.class, texture);
    }

    @Override
    protected void destroyed() {
        vertices.getBuffer().destroy();
        if (mesh.getIndexBuffer() != null) {
            mesh.getIndexBuffer().getBuffer().destroy();
        }
        this.node = null;
    }

    Texture getTexture() {
        return texture;
    }

    /**
     * @return true if this page has been assigned to a node and can be assembled
     */
    boolean isAssigned() {
        return node != null;
    }

    void assemble(Letters quads) {
        int quadCount = 0;
        quads.rewind();
        while (quads.nextCharacter()) {
            if (quads.isPrintable() && quads.getCharacterSetPage() == page) {
                quadCount++;
            }
        }
        if (quadCount == 0) {
            vertices.clear();
            node.setMesh(null); // nothing to draw on this page
            return;
        }

        vertices.clear();
        vertices.ensureLength(quadCount * VERTS_PER_QUAD);
        Vector3f p = new Vector3f();
        Vector2f t = new Vector2f();
        int quad = 0;
        quads.rewind();
        while (quads.nextCharacter()) {
            if (!quads.isPrintable() || quads.getCharacterSetPage() != page) {
                continue;
            }
            LetterQuad letter = quads.getQuad();
            letter.storeToArrays(pos, tc, idx, quad);
            for (int v = 0; v < VERTS_PER_QUAD; v++) {
                TextVertex vertex = vertices.index(quad * VERTS_PER_QUAD + v);
                vertex.position.set(p.set(pos[v * 3], pos[v * 3 + 1], pos[v * 3 + 2]));
                vertex.texCoord.set(t.set(tc[v * 2], tc[v * 2 + 1]));
                vertex.color.set(letter.getColor());
            }
            quad++;
        }
        vertices.getBuffer().flushCache();

        if (quadCount != quadCapacity) {
            // index data only depends on the quad count, so it is only rewritten when that changes
            updateIndices(quadCount);
        }

        mesh.updateBound();
        node.setMesh(mesh);
        node.getScene().forceBoundsRefresh(node.getId());
    }

    private void updateIndices(int quadCount) {
        IdxBuffer old = mesh.getIndexBuffer();
        IndexType type = quadCount * VERTS_PER_QUAD > 0xFFFF ? IndexType.UInt32 : IndexType.UInt16;
        GpuBuffer buffer = allocator.createBuffer(BufferType.Dynamic,
                quadCount * INDICES_PER_QUAD * type.getBytes(), GpuBuffer.Role.Index);
        ByteBuffer bytes = buffer.cache().getBytes();
        for (int q = 0, i = 0; q < quadCount; q++) {
            int base = q * VERTS_PER_QUAD;
            i = putIndex(bytes, type, i, base);
            i = putIndex(bytes, type, i, base + 1);
            i = putIndex(bytes, type, i, base + 2);
            i = putIndex(bytes, type, i, base);
            i = putIndex(bytes, type, i, base + 2);
            i = putIndex(bytes, type, i, base + 3);
        }
        buffer.flushCache();
        mesh.setIndexBuffer(new BasicIndexBuffer(type, buffer));
        quadCapacity = quadCount;
        if (old != null) {
            old.getBuffer().destroy();
        }
    }

    private static int putIndex(ByteBuffer bytes, IndexType type, int i, int index) {
        if (type == IndexType.UInt32) {
            bytes.putInt(i * Integer.BYTES, index);
        } else {
            bytes.putShort(i * Short.BYTES, (short)index);
        }
        return i + 1;
    }

    private static class TextVertex extends Struct {
        final VertexAttr<Vector3f> position = add(new VertexAttr<>(CommonAttributes.position, new Vector3f()));
        final VertexAttr<Vector2f> texCoord = add(new VertexAttr<>(CommonAttributes.texCoord, new Vector2f()));
        final VertexAttr<ColorRGBA8> color = add(new VertexAttr<>(CommonAttributes.color, new ColorRGBA8()));
    }

}
