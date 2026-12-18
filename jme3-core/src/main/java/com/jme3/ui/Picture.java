/*
 * Copyright (c) 2009-2023 jMonkeyEngine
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
package com.jme3.ui;

import com.jme3.asset.AssetManager;
import com.jme3.asset.TextureKey;
import com.jme3.math.ColorRGBA;
import com.jme3.scene.shape.Quad;
import com.jme3.texture.Texture;
import com.jme3.vulkan.alloc.MemoryAllocator;
import com.jme3.vulkan.scene.CullHint;
import com.jme3.vulkan.scene.Node;
import com.jme3.vulkan.scene.NodeType;
import com.jme3.vulkan.scene.properties.BaseColor;
import com.jme3.vulkan.scene.properties.ColorMap;

/**
 * A <code>Picture</code> is a node type representing a 2D image drawn on the screen.
 * It can be used to represent sprites or other background elements.
 * <p>
 * Every setter only takes effect once the picture is {@link #onAssigned(Node) assigned} to
 * a node, and is applied to the node at that point if it was called before.
 *
 * @author Kirill Vainer
 */
public class Picture implements NodeType {

    private final MemoryAllocator allocator;
    private final boolean flipY;
    private float width  = 1f;
    private float height = 1f;
    private float x = 0f;
    private float y = 0f;
    private Texture texture;
    private Node node;

    /**
     * Creates a picture.
     * 
     * By default, a picture's width and height are 1,
     * and its position is 0, 0.
     *
     * @param flipY If true, the Y coordinates of the texture will be flipped.
     */
    public Picture(MemoryAllocator allocator, boolean flipY){
        this.allocator = allocator;
        this.flipY = flipY;
    }

    /**
     * Creates a picture.
     * By default, a picture's width and height are 1,
     * and its position is 0, 0.
     * The image texture coordinates will not be flipped.
     */
    public Picture(MemoryAllocator allocator) {
        this(allocator, false);
    }

    @Override
    public Node getNode() {
        return node;
    }

    @Override
    public void onAssigned(Node node) {
        this.node = node;
        node.setMesh(new Quad(allocator, 1, 1, flipY));
        node.setCullHint(CullHint.Never);
        node.setTag("gui");
        node.setScale(width, height, 1f);
        node.setTranslation(x, y, node.getLocalTranslation().getZ());
        if (texture != null) {
            applyTexture();
        }
    }

    @Override
    public void onDestroyed() {
        node = null;
    }

    /**
     * Return the height of the picture.
     *
     * @return the height (in pixels)
     */
    public float getHeight() {
        return height;
    }

    /**
     * Return the width of the picture.
     *
     * @return the width (in pixels)
     */
    public float getWidth() {
        return width;
    }

    /**
     * Set the width in pixels of the picture, if the width
     * does not match the texture's width, then the texture will
     * be scaled to fit the picture.
     * 
     * @param width the width to set.
     */
    public void setWidth(float width){
        this.width = width;
        if (node != null) {
            node.setScale(width, height, 1f);
        }
    }

    /**
     * Set the height in pixels of the picture, if the height
     * does not match the texture's height, then the texture will
     * be scaled to fit the picture.
     * 
     * @param height the height to set.
     */
    public void setHeight(float height){
        this.height = height;
        if (node != null) {
            node.setScale(width, height, 1f);
        }
    }

    /**
     * Set the position of the picture in pixels.
     * The origin (0, 0) is at the bottom-left of the screen.
     * 
     * @param x The x coordinate
     * @param y The y coordinate
     */
    public void setPosition(float x, float y){
        this.x = x;
        this.y = y;
        if (node != null) {
            node.setTranslation(x, y, node.getLocalTranslation().getZ());
        }
    }

    /**
     * Set the image to put on the picture.
     * 
     * @param assetManager The {@link AssetManager} to use to load the image.
     * @param imgName The image name.
     * @param useAlpha If true, the picture will appear transparent and allow
     * objects behind it to appear through. If false, the transparent
     * portions will be the image's color at that pixel.
     */
    public void setImage(AssetManager assetManager, String imgName, boolean useAlpha){
        TextureKey key = new TextureKey(imgName, true);
        Texture tex = assetManager.loadImmutable(key);
        setTexture(tex, useAlpha);
    }

    /**
     * Set the texture to put on the picture.
     *
     * @param tex The texture
     * @param useAlpha If true, the picture will appear transparent and allow
     * objects behind it to appear through. If false, the transparent
     * portions will be the image's color at that pixel.
     */
    public void setTexture(Texture tex, boolean useAlpha) {
        texture = tex;
        //this.useAlpha = useAlpha;
        if (node != null) {
            applyTexture();
        }
    }

    private void applyTexture() {
        node.set(BaseColor.class, ColorRGBA.White);
        node.set(ColorMap.class, texture);
        //node.set(Blend.class, useAlpha ? Alpha : Off);
    }

}
