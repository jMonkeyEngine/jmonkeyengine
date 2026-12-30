/*
 * Copyright (c) 2009-2020 jMonkeyEngine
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
package com.jme3.font.plugins;

import com.jme3.asset.*;
import com.jme3.backend.Engine;
import com.jme3.font.BitmapCharacter;
import com.jme3.font.BitmapCharacterSet;
import com.jme3.font.BitmapFont;
import com.jme3.image.AddressMode;
import com.jme3.image.BasicTexture;
import com.jme3.image.GpuImage;
import com.jme3.image.FilterMode;
import com.jme3.image.ImageKey;
import com.jme3.image.MipmapMode;
import com.jme3.image.Sampler;
import com.jme3.image.SamplerInfo;
import com.jme3.image.Texture;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * Loads {@link BitmapFont}s from the text format of the AngelCode Bitmap Font Generator.
 * <p>
 * Each page of the font is loaded as an {@link GpuImage} with an {@link ImageKey}, from the file
 * the page names, relative to the font's folder, and becomes a {@link Texture} of a view of the image
 * and a bilinear sampler without mipmaps created by the engine. How the pages are drawn (blending,
 * vertex colors) is up to whatever renders the font's text, e.g. {@link com.jme3.font.BitmapText}.
 * <p>
 * Engines register the loader for the {@code fnt} extension, since the views and samplers are their
 * own. The views and sampler live as long as the engine.
 */
public class BitmapFontLoader implements AssetLoader {

    private final Engine engine;
    // shared by the pages of a font, created with the first page
    private Sampler sampler;

    /**
     * Creates a loader.
     *
     * @param engine engine to create the views and sampler of the font's pages with
     */
    public BitmapFontLoader(Engine engine) {
        this.engine = engine;
    }

    private BitmapFont load(AssetManager assetManager, String folder, InputStream in) throws IOException {
        BitmapCharacterSet charSet = new BitmapCharacterSet();
        Texture[] pages = null;
        BitmapFont font = new BitmapFont();
        font.setCharSet(charSet);

        BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        String regex = "[\\s=]+";
        String line;
        while ((line = reader.readLine()) != null) {
            String[] tokens = line.trim().split(regex);
            switch (tokens[0]) {
                case "info":
                    // Get rendered size
                    for (int i = 1; i < tokens.length - 1; i++) {
                        if (tokens[i].equals("size")) {
                            charSet.setRenderedSize(Integer.parseInt(tokens[i + 1]));
                        }
                    }
                    break;
                case "common":
                    // Fill out BitmapCharacterSet fields
                    for (int i = 1; i < tokens.length - 1; i++) {
                        String token = tokens[i];
                        if (token.equals("lineHeight")) {
                            charSet.setLineHeight(Integer.parseInt(tokens[i + 1]));
                        } else if (token.equals("base")) {
                            charSet.setBase(Integer.parseInt(tokens[i + 1]));
                        } else if (token.equals("scaleW")) {
                            charSet.setWidth(Integer.parseInt(tokens[i + 1]));
                        } else if (token.equals("scaleH")) {
                            charSet.setHeight(Integer.parseInt(tokens[i + 1]));
                        } else if (token.equals("pages")) {
                            // number of texture pages
                            pages = new Texture[Integer.parseInt(tokens[i + 1])];
                        }
                    }
                    break;
                case "page": {
                    int index = -1;
                    Texture tex = null;

                    for (int i = 1; i < tokens.length - 1; i++) {
                        String token = tokens[i];
                        if (token.equals("id")) {
                            index = Integer.parseInt(tokens[i + 1]);
                        } else if (token.equals("file")) {
                            tex = loadPage(assetManager, folder, tokens[i + 1]);
                        }
                    }
                    if (pages == null || index < 0 || index >= pages.length) {
                        throw new IOException("Font page " + index + " is not one of the "
                                + (pages == null ? 0 : pages.length) + " pages the font declares.");
                    }
                    pages[index] = tex;
                    break;
                }
                case "char": {
                    // New BitmapCharacter
                    BitmapCharacter ch = new BitmapCharacter();
                    for (int i = 1; i < tokens.length - 1; i++) {
                        String token = tokens[i];
                        switch (token) {
                            case "id":
                                charSet.addCharacter(Integer.parseInt(tokens[i + 1]), ch);
                                break;
                            case "x":
                                ch.setX(Integer.parseInt(tokens[i + 1]));
                                break;
                            case "y":
                                ch.setY(Integer.parseInt(tokens[i + 1]));
                                break;
                            case "width":
                                ch.setWidth(Integer.parseInt(tokens[i + 1]));
                                break;
                            case "height":
                                ch.setHeight(Integer.parseInt(tokens[i + 1]));
                                break;
                            case "xoffset":
                                ch.setXOffset(Integer.parseInt(tokens[i + 1]));
                                break;
                            case "yoffset":
                                ch.setYOffset(Integer.parseInt(tokens[i + 1]));
                                break;
                            case "xadvance":
                                ch.setXAdvance(Integer.parseInt(tokens[i + 1]));
                                break;
                            case "page":
                                ch.setPage(Integer.parseInt(tokens[i + 1]));
                                break;
                        }
                    }
                    break;
                }
                case "kerning": {
                    // Build kerning list
                    int index = 0;
                    int second = 0;
                    int amount = 0;

                    for (int i = 1; i < tokens.length - 1; i++) {
                        if (tokens[i].equals("first")) {
                            index = Integer.parseInt(tokens[i + 1]);
                        } else if (tokens[i].equals("second")) {
                            second = Integer.parseInt(tokens[i + 1]);
                        } else if (tokens[i].equals("amount")) {
                            amount = Integer.parseInt(tokens[i + 1]);
                        }
                    }

                    // kerning for characters the font does not have is ignored
                    BitmapCharacter ch = charSet.getCharacter(index);
                    if (ch != null) {
                        ch.addKerning(second, amount);
                    }
                    break;
                }
            }
        }

        if (pages == null) {
            throw new IOException("The font does not declare its pages.");
        }
        for (int i = 0; i < pages.length; i++) {
            if (pages[i] == null) {
                throw new IOException("Font page " + i + " is missing.");
            }
        }
        // after the pages are loaded, since the font sizes its character set's pages by them
        font.setPages(pages);
        return font;
    }

    /**
     * Loads one page of the font, sampled bilinearly without mipmaps, since glyphs are drawn close to
     * their size.
     *
     * @param folder the font's folder, which the file is relative to
     * @param file the file the page names, which may be quoted
     */
    private Texture loadPage(AssetManager assetManager, String folder, String file) {
        if (file.length() >= 2 && file.startsWith("\"") && file.endsWith("\"")) {
            file = file.substring(1, file.length() - 1);
        }
        // shared with other loads of the same image, so the font must not destroy it
        GpuImage image = assetManager.loadImmutable(new ImageKey(folder + file, true));
        if (sampler == null) {
            sampler = engine.createSampler(new SamplerInfo()
                    .setMinFilter(FilterMode.Linear)
                    .setMagFilter(FilterMode.Linear)
                    .setMipmapMode(MipmapMode.Nearest)
                    .setMaxLod(0f)
                    .setEdgeMode(AddressMode.ClampToEdge, AddressMode.ClampToEdge));
        }
        return new BasicTexture(engine.createImageView(image), sampler);
    }

    @Override
    public BitmapFont load(AssetInfo info) throws IOException {
        try (InputStream in = info.openStream()) {
            return load(info.getManager(), info.getKey().getFolder(), in);
        }
    }

}
