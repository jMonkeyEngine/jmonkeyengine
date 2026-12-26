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
import com.jme3.util.struct.OptimalStruct;
import com.jme3.util.struct.StructArray;
import com.jme3.util.struct.StructList;
import com.jme3.vulkan.alloc.BufferType;
import com.jme3.vulkan.alloc.MemoryAllocator;
import com.jme3.vulkan.buffer.BasicIndexBuffer;
import com.jme3.vulkan.buffer.GpuBuffer;
import com.jme3.vulkan.buffer.IdxBuffer;
import com.jme3.vulkan.commands.Commands;
import com.jme3.vulkan.mesh.BasicMesh;
import com.jme3.vulkan.mesh.CommonAttributes;
import com.jme3.vulkan.mesh.IndexType;
import com.jme3.vulkan.mesh.VertexAttr;
import com.jme3.vulkan.scene.AbstractNodeType;
import com.jme3.vulkan.scene.properties.ColorMap;

import java.nio.ByteBuffer;
import java.util.ArrayList;

/**
 * One page per BitmapText Font Texture. Renders the letters of its owning {@link BitmapText}
 * that use its font page as one quad each.
 *
 * <p>The owning text distributes its letters among its pages with {@link #clearQuads()} and
 * {@link #addQuad(LetterQuad)}, then marks the pages for a full rebuild ({@link #assemble()})
 * or a color-only refresh ({@link #updateColors()}). The work itself is done by
 * {@link #flush()} once this page is assigned to a node.</p>
 *
 * @author Lim, YongHoon
 */
class BitmapTextPage extends AbstractNodeType {

    private static final int VERTS_PER_QUAD = 4;
    private static final int INDICES_PER_QUAD = 6;

    private final Texture texture;
    private final MemoryAllocator allocator;
    private final BasicMesh mesh = new BasicMesh();
    private final ArrayList<LetterQuad> pageQuads = new ArrayList<>();
    private StructList<TextVertex> vertices;
    private int indexQuads = -1; // quads the current index buffer holds
    private boolean layoutDirty = true;
    private boolean colorsDirty = false;

    // scratch arrays filled by LetterQuad#storeToArrays
    private final float[] pos = new float[VERTS_PER_QUAD * 3];
    private final float[] tc = new float[VERTS_PER_QUAD * 2];
    private final Vector3f tempPos = new Vector3f();
    private final Vector2f tempTc = new Vector2f();
    private final ColorRGBA8 tempColor = new ColorRGBA8();

    BitmapTextPage(BitmapFont font, int page, MemoryAllocator allocator) {
        if (font == null) {
            throw new IllegalArgumentException("font cannot be null.");
        }
        this.texture = font.getPage(page);
        if (texture == null) {
            throw new IllegalStateException("The font's texture was not found!");
        }
        this.allocator = allocator;
    }

    @Override
    protected void assigned() {
        vertices = StructArray.listOptimal(new TextVertex(), 64 * VERTS_PER_QUAD,
                bytes -> allocator.createBuffer(BufferType.Dynamic, bytes, GpuBuffer.Role.Vertex));
        mesh.addVertexBuffer(vertices);
        node.set(ColorMap.class, texture);
        // whatever was assembled before assignment is built on the next flush
        layoutDirty = true;
    }

    @Override
    protected void destroyed() {
        vertices.getBuffer().destroy();
        vertices = null;
        IdxBuffer indices = mesh.getIndexBuffer();
        if (indices != null) {
            indices.getBuffer().destroy();
        }
        indexQuads = -1;
    }

    Texture getTexture() {
        return texture;
    }

    void clearQuads() {
        pageQuads.clear();
        layoutDirty = true;
    }

    void addQuad(LetterQuad quad) {
        pageQuads.add(quad);
        layoutDirty = true;
    }

    /**
     * Marks this page's mesh for a full rebuild from its quads.
     */
    void assemble() {
        layoutDirty = true;
    }

    /**
     * Marks this page's vertex colors for a refresh from its quads. Positions,
     * texture coordinates and indices are kept.
     */
    void updateColors() {
        colorsDirty = true;
    }

    /**
     * Applies the pending rebuild or color refresh, if this page is assigned to a node.
     */
    void flush() {
        if (node == null) {
            return;
        }
        if (layoutDirty) {
            rebuild();
        } else if (colorsDirty) {
            refreshColors();
        }
        layoutDirty = false;
        colorsDirty = false;
    }

    private void rebuild() {
        int quadCount = pageQuads.size();
        vertices.clear();
        if (quadCount == 0) {
            node.setMesh(null); // nothing to draw on this page
            return;
        }
        vertices.ensureLength(quadCount * VERTS_PER_QUAD);
        for (int q = 0; q < quadCount; q++) {
            LetterQuad letter = pageQuads.get(q);
            letter.storeToArrays(pos, tc);
            for (int v = 0; v < VERTS_PER_QUAD; v++) {
                TextVertex vertex = vertices.index(q * VERTS_PER_QUAD + v);
                vertex.position.getField().set(tempPos.set(pos[v * 3], pos[v * 3 + 1], pos[v * 3 + 2]));
                vertex.texCoord.getField().set(tempTc.set(tc[v * 2], tc[v * 2 + 1]));
                vertex.color.getField().set(letter.getColor());
            }
        }
        try (Commands.Session session = Commands.acquire()) {
            vertices.getBuffer().flushCache(session.get());
        }

        // index topology depends only on how many quads this page contains
        if (quadCount != indexQuads) {
            updateIndices(quadCount);
        }

        mesh.updateBound();
        node.setMesh(mesh);
        node.getScene().forceBoundsRefresh(node.getId());
    }

    private void refreshColors() {
        boolean changed = false;
        for (int q = 0; q < pageQuads.size(); q++) {
            ColorRGBA8 color = pageQuads.get(q).getColor();
            // all four vertices of a glyph share one color
            if (vertices.index(q * VERTS_PER_QUAD).color.getField().get(tempColor).equals(color)) {
                continue;
            }
            for (int v = 0; v < VERTS_PER_QUAD; v++) {
                vertices.index(q * VERTS_PER_QUAD + v).color.getField().set(color);
            }
            changed = true;
        }
        if (changed) {
            try (Commands.Session session = Commands.acquire()) {
                vertices.getBuffer().flushCache(session.get());
            }
        }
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
        try (Commands.Session session = Commands.acquire()) {
            buffer.flushCache(session.get());
        }
        mesh.setIndexBuffer(new BasicIndexBuffer(type, buffer));
        indexQuads = quadCount;
        if (old != null) {
            old.getBuffer().destroy();
        }
    }

    private static int putIndex(ByteBuffer bytes, IndexType type, int i, int index) {
        if (type == IndexType.UInt32) {
            bytes.putInt(i * Integer.BYTES, index);
        } else {
            bytes.putShort(i * Short.BYTES, (short) index);
        }
        return i + 1;
    }

    private static class TextVertex extends OptimalStruct {
        final VertexAttr<Vec3Field> position = add(new VertexAttr<>(CommonAttributes.position, new Vec3Field()));
        final VertexAttr<Vec2Field> texCoord = add(new VertexAttr<>(CommonAttributes.texCoord, new Vec2Field()));
        final VertexAttr<Color8Field> color = add(new VertexAttr<>(CommonAttributes.color, new Color8Field()));
    }

}
