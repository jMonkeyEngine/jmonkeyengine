/*
 Copyright (c) 2023-2026 Stephen Gold

 Redistribution and use in source and binary forms, with or without
 modification, are permitted provided that the following conditions are met:

 1. Redistributions of source code must retain the above copyright notice, this
    list of conditions and the following disclaimer.

 2. Redistributions in binary form must reproduce the above copyright notice,
    this list of conditions and the following disclaimer in the documentation
    and/or other materials provided with the distribution.

 3. Neither the name of the copyright holder nor the names of its
    contributors may be used to endorse or promote products derived from
    this software without specific prior written permission.

 THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDER OR CONTRIBUTORS BE LIABLE
 FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL
 DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR
 SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER
 CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY,
 OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE
 OF THIS SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.jme3.asset.assimp;

import com.jme3.asset.AssetInfo;
import com.jme3.asset.AssetKey;
import com.jme3.asset.AssetLoader;
import com.jme3.backend.Engine;
import com.jme3.commands.Commands;
import com.jme3.scene.Scene;
import org.lwjgl.assimp.AIFileIO;
import org.lwjgl.assimp.AIPropertyStore;
import org.lwjgl.assimp.AIScene;
import org.lwjgl.assimp.Assimp;

import java.io.IOException;

/**
 * A versatile loader for model/scene assets based on lwjgl-assimp. Each asset is loaded into
 * its own {@link Scene}, which can be {@link Scene#merge merged} into the scene it is rendered
 * in.
 *
 * <p>Files the asset refers to (other parts of the model, textures) are located through the
 * asset manager, relative to the asset's folder. Keys other than {@link LwjglAssetKey} are
 * loaded with {@link LwjglAssetKey#defaultFlags the default post-processing flags}.</p>
 *
 * <p>The loaded scene's buffers and images are uploaded to the device through a
 * {@link Commands#acquire() command session}: either the session already open on the loading
 * thread, or a temporary one, in which case the uploads have completed when loading returns.</p>
 *
 * @author Stephen Gold sgold@sonic.net
 * @see SceneBuilder
 */
final public class AssimpSceneLoader implements AssetLoader {

    private final Engine engine;

    /**
     * Creates a loader.
     *
     * @param engine creates the buffers, images and samplers of loaded scenes
     */
    public AssimpSceneLoader(Engine engine) {
        this.engine = engine;
    }

    @Override
    public Scene load(AssetInfo assetInfo) throws IOException {
        AssetKey<?> assetKey = assetInfo.getKey();
        LwjglAssetKey key;
        if (assetKey instanceof LwjglAssetKey) {
            key = (LwjglAssetKey) assetKey;
        } else {
            key = new LwjglAssetKey(assetKey);
        }
        return loadScene(assetInfo, key);
    }

    /**
     * Load an asset using lwjgl-assimp and an AssetManager-based virtual
     * filesystem.
     *
     * @param info the located asset (not null)
     * @param assetKey the asset key (not null, unaffected)
     * @return a new scene (not null)
     * @throws IOException if lwjgl-assimp fails to import an asset or if the
     * imported asset cannot be converted to a scene
     */
    private Scene loadScene(AssetInfo info, LwjglAssetKey assetKey) throws IOException {
        // Create a temporary virtual filesystem:
        AssetFileSystem tempFileSystem = new AssetFileSystem(info.getManager());
        AIScene aiScene;
        try {
            AIFileIO aiFileIo = tempFileSystem.getAccess();
            String filename = assetKey.getName();
            AIPropertyStore propertyStore = assetKey.createPropertyStore();
            try {
                aiScene = Assimp.aiImportFileExWithProperties(filename, assetKey.flags(), aiFileIo, propertyStore);
            } finally {
                Assimp.aiReleasePropertyStore(propertyStore);
            }
            if (aiScene == null || aiScene.mRootNode() == null) {
                Assimp.aiReleaseImport(aiScene);
                throw new IOException(String.format("Assimp failed to import an asset from %s:%n %s",
                        filename, Assimp.aiGetErrorString()));
            }
        } finally {
            // everything is read during the import
            tempFileSystem.destroy();
        }
        try {
            return new SceneBuilder(aiScene, assetKey, info.getManager(), engine).build();
        } finally {
            Assimp.aiReleaseImport(aiScene);
        }
    }

}
