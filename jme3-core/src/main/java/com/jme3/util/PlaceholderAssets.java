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
package com.jme3.util;

import com.jme3.asset.AssetManager;
import com.jme3.asset.TextureKey;
import com.jme3.audio.AudioBuffer;
import com.jme3.audio.AudioData;
import com.jme3.math.ColorRGBA;
import com.jme3.mesh.shape.Box;
import com.jme3.image.GpuImage;
import com.jme3.image.ImageData;
import com.jme3.memory.MemoryAllocator;
import com.jme3.formats.Format;
import com.jme3.material.unshaded.UnshadedTechnique;
import com.jme3.scene.Node;
import com.jme3.scene.Scene;
import com.jme3.scene.properties.BaseColor;

import java.nio.ByteBuffer;

/**
 * Placeholder assets used when an asset fails to load.
 */
public class PlaceholderAssets {
    
    /**
     * Checkerboard of white and red squares
     */
    private static final byte[] imageData = {
        (byte)0xFF, (byte)0xFF, (byte)0xFF,
        (byte)0xFF, (byte)0x00, (byte)0x00,
        (byte)0xFF, (byte)0xFF, (byte)0xFF,
        (byte)0xFF, (byte)0x00, (byte)0x00,
        
        (byte)0xFF, (byte)0x00, (byte)0x00,
        (byte)0xFF, (byte)0xFF, (byte)0xFF,
        (byte)0xFF, (byte)0x00, (byte)0x00,
        (byte)0xFF, (byte)0xFF, (byte)0xFF,
        
        (byte)0xFF, (byte)0xFF, (byte)0xFF,
        (byte)0xFF, (byte)0x00, (byte)0x00,
        (byte)0xFF, (byte)0xFF, (byte)0xFF,
        (byte)0xFF, (byte)0x00, (byte)0x00,
        
        (byte)0xFF, (byte)0x00, (byte)0x00,
        (byte)0xFF, (byte)0xFF, (byte)0xFF,
        (byte)0xFF, (byte)0x00, (byte)0x00,
        (byte)0xFF, (byte)0xFF, (byte)0xFF,
    };
    
    /**
     * A private constructor to inhibit instantiation of this class.
     */
    private PlaceholderAssets() {
    }

    /**
     * Creates a 4x4 checkerboard of white and red texels in host memory, which can be uploaded to
     * any engine with {@link com.jme3.image.ImageUploader}.
     *
     * @return placeholder image data
     * @deprecated prefer {@link #getPlaceholderImage(AssetManager)}
     */
    @Deprecated
    public static ImageData getPlaceholderImage(){
        ByteBuffer tempData = BufferUtils.createByteBuffer(3 * 4 * 4);
        tempData.put(imageData).flip();
        return new ImageData(tempData, 4, 4, Format.RGB8_SRGB);
    }

    /**
     * Loads the "missing texture" image with {@code assetManager}. The image belongs to the engine
     * whose loaders are registered with {@code assetManager}.
     *
     * @param assetManager asset manager to load the image with
     * @return placeholder image
     */
    public static GpuImage getPlaceholderImage(AssetManager assetManager){
        return assetManager.loadImmutable(new TextureKey("Common/Textures/MissingTexture.png")).getImage();
    }
    
    /**
     * Creates a magenta unshaded box node.
     *
     * @param allocator allocates the box mesh
     * @param scene scene to create the node in
     * @return node
     */
    public static Node getPlaceholderModel(MemoryAllocator allocator, Scene scene) {
        Node node = scene.createNode();
        node.setTag(UnshadedTechnique.TAG);
        node.setMesh(new Box(allocator, 1, 1, 1));
        node.set(BaseColor.class, ColorRGBA.Magenta);
        return node;
    }
    
    /**
     * Creates a silent one-sample audio clip.
     *
     * @return audio data
     */
    public static AudioData getPlaceholderAudio(){
        AudioBuffer audioBuf = new AudioBuffer();
        audioBuf.setupFormat(1, 8, 44100);
        ByteBuffer bb = BufferUtils.createByteBuffer(1);
        bb.put((byte)0).flip();
        audioBuf.updateData(bb);
        return audioBuf;
    }
    
}
