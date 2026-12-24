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
package com.jme3.scene.asset;

import com.jme3.asset.AssetManager;
import com.jme3.asset.AssetNotFoundException;
import com.jme3.backend.Engine;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.renderer.ViewPort;
import com.jme3.texture.ImageTexture;
import com.jme3.texture.Texture;
import com.jme3.math.IntVector;
import com.jme3.vulkan.commands.Commands;
import com.jme3.vulkan.formats.Format;
import com.jme3.vulkan.images.AddressMode;
import com.jme3.vulkan.images.FilterMode;
import com.jme3.vulkan.images.BufferImageCopy;
import com.jme3.vulkan.images.ImageKey;
import com.jme3.vulkan.buffer.GpuBuffer;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.util.Flag;
import com.jme3.vulkan.images.newimage.EngineImage;
import com.jme3.vulkan.images.newimage.ImageInfo;
import com.jme3.vulkan.images.newimage.SamplerInfo;
import com.jme3.vulkan.material.experimental.PBRTechnique;
import com.jme3.vulkan.material.experimental.UnshadedTechnique;
import com.jme3.vulkan.pipeline.CullMode;
import com.jme3.vulkan.pipeline.graphics.ColorBlendAttachment;
import com.jme3.vulkan.scene.Node;
import com.jme3.vulkan.scene.Scene;
import com.jme3.vulkan.scene.properties.*;
import org.lwjgl.assimp.*;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletionException;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Converts a scene imported by lwjgl-assimp into a new {@link Scene}.
 *
 * <p>The converted scene has one root node, named after the asset, whose only child is the
 * converted Assimp root node. Every Assimp node becomes a node with the same {@link Name name}
 * and local transform. A node referencing one mesh renders that mesh itself; a node referencing
 * several gets a child per mesh. Meshes referenced by more than one node are shared.</p>
 *
 * <p>Materials become node properties read by {@link PBRTechnique}, or by
 * {@link UnshadedTechnique} for unlit materials, and each mesh node is tagged for its technique.
 * The techniques themselves are not created, since they belong to the scene the result is
 * rendered in.</p>
 *
 * <p>Texture files, and image files embedded in the scene, are decoded by the image loader
 * registered with the asset manager for their extension, which receives an {@link ImageKey}
 * {@link ImageKey#isSrgb() asking} for linear data for normal and metallic-roughness maps.</p>
 *
 * <p>Not converted: animations, skins, morph targets, cameras and lights. Nodes they refer to
 * are still converted.</p>
 *
 * @author Stephen Gold sgold@sonic.net
 */
class SceneBuilder {

    final private static Logger logger = Logger.getLogger(SceneBuilder.class.getName());

    /**
     * a useful key found in scene metadata
     */
    final private static String keySourceAssetFormat = "SourceAsset_Format";
    /**
     * a useful key found in scene metadata
     */
    final private static String keySourceAssetFormatVersion = "SourceAsset_FormatVersion";

    private final AIScene aiScene;
    private final LwjglAssetKey key;
    private final AssetManager assetManager;
    private final Engine engine;
    private final boolean flipImages;
    private final Scene scene = new Scene();
    private final Map<String, EngineImage> images = new HashMap<>();
    private final Map<TextureKey, Texture> textures = new HashMap<>();
    private final Map<SamplerKey, com.jme3.vulkan.images.newimage.Sampler> samplers = new HashMap<>();
    private AssimpMesh[] meshes;
    private MaterialData[] materials;
    private boolean zUp = false;

    /**
     * @param aiScene imported scene, which must stay valid while {@link #build()} runs
     * @param key key the scene was loaded with
     * @param assetManager locates textures the scene refers to
     * @param engine creates the scene's buffers, images and samplers
     */
    SceneBuilder(AIScene aiScene, LwjglAssetKey key, AssetManager assetManager, Engine engine) {
        this.aiScene = aiScene;
        this.key = key;
        this.assetManager = assetManager;
        this.engine = engine;
        // Assimp puts v = 0 at the bottom of an image, unless it was asked to flip coordinates
        this.flipImages = (key.flags() & Assimp.aiProcess_FlipUVs) == 0;
    }

    /**
     * Converts the imported scene. Outside a {@link Commands command session}, the buffers and
     * images are uploaded by the time this returns; inside one, they are recorded into the
     * session's command buffer.
     *
     * @return new scene holding the converted nodes
     * @throws IOException if the scene's metadata or materials cannot be converted
     */
    Scene build() throws IOException {
        processFlagsAndMetadata();
        warnUnsupported();
        try (Commands.Session s = Commands.acquire()) {
            convertMaterials();
            convertMeshes();
            Node root = scene.createRootNode();
            String sceneName = aiScene.mName().dataString();
            root.set(Name.class, sceneName.isEmpty() ? key.getName() : sceneName);
            Node converted = convertSubtree(aiScene.mRootNode());
            root.attachChild(converted);
            if (zUp) {
                // rotate to JMonkeyEngine's Y-up orientation, leaving the root free for the user
                converted.rotate(new Quaternion().fromAngles(-FastMath.HALF_PI, 0f, 0f));
            }
        }
        return scene;
    }

    private void warnUnsupported() {
        warnIgnored(aiScene.mNumAnimations(), "animation");
        warnIgnored(aiScene.mNumCameras(), "camera");
        warnIgnored(aiScene.mNumLights(), "light");
    }

    private static void warnIgnored(int count, String what) {
        if (count > 0) {
            logger.log(Level.WARNING, "Ignoring {0} {1}{2}.", new Object[] {count, what, count == 1 ? "" : "s"});
        }
    }

    private void convertMeshes() {
        int count = aiScene.mNumMeshes();
        meshes = new AssimpMesh[count];
        for (int i = 0; i < count; i++) {
            AIMesh aiMesh = AIMesh.create(aiScene.mMeshes().get(i));
            String name = aiMesh.mName().dataString();
            if (aiMesh.mNumBones() > 0) {
                logger.log(Level.WARNING, "Mesh \"{0}\" is skinned; it is converted in its bind pose.", name);
            }
            if (aiMesh.mNumAnimMeshes() > 0) {
                logger.log(Level.WARNING, "Ignoring the morph targets of mesh \"{0}\".", name);
            }
            meshes[i] = new AssimpMesh(engine, aiMesh);
        }
    }

    private Node convertSubtree(AINode aiNode) {
        Node node = scene.createNode();
        String name = aiNode.mName().dataString();
        node.set(Name.class, name);
        node.setTransform(ConversionUtils.convertTransform(aiNode.mTransformation()));

        int numMeshes = aiNode.mNumMeshes();
        IntBuffer meshIndices = aiNode.mMeshes();
        if (numMeshes == 1) {
            applyMesh(node, meshIndices.get(0));
        } else for (int i = 0; i < numMeshes; i++) {
            int index = meshIndices.get(i);
            Node child = scene.createNode();
            String meshName = AIMesh.create(aiScene.mMeshes().get(index)).mName().dataString();
            child.set(Name.class, meshName.isEmpty() ? name + "-mesh" + i : meshName);
            applyMesh(child, index);
            node.attachChild(child);
        }

        int numChildren = aiNode.mNumChildren();
        if (numChildren > 0) {
            org.lwjgl.PointerBuffer children = aiNode.mChildren();
            for (int i = 0; i < numChildren; i++) {
                node.attachChild(convertSubtree(AINode.create(children.get(i))));
            }
        }
        return node;
    }

    private void applyMesh(Node node, int meshIndex) {
        node.setMesh(meshes[meshIndex]);
        int material = AIMesh.create(aiScene.mMeshes().get(meshIndex)).mMaterialIndex();
        materials[material].apply(node);
    }

    // *************************************************************************
    // materials

    private void convertMaterials() throws IOException {
        int count = aiScene.mNumMaterials();
        materials = new MaterialData[count];
        for (int i = 0; i < count; i++) {
            materials[i] = convertMaterial(AIMaterial.create(aiScene.mMaterials().get(i)));
        }
    }

    private MaterialData convertMaterial(AIMaterial aiMaterial) throws IOException {
        MaterialData m = new MaterialData();
        Integer shading = getInteger(aiMaterial, Assimp.AI_MATKEY_SHADING_MODEL);
        m.unlit = shading != null && shading == Assimp.aiShadingMode_Unlit;

        ColorRGBA base = getColor(aiMaterial, Assimp.AI_MATKEY_BASE_COLOR);
        if (base == null) {
            base = getColor(aiMaterial, Assimp.AI_MATKEY_COLOR_DIFFUSE);
        }
        Float opacity = getFloat(aiMaterial, Assimp.AI_MATKEY_OPACITY);
        if (opacity != null && opacity < 1f) {
            if (base == null) {
                base = ColorRGBA.White.clone();
            }
            base.a *= opacity;
        }
        m.baseColor = base;
        m.colorMap = loadTexture(aiMaterial, true, Assimp.aiTextureType_BASE_COLOR, Assimp.aiTextureType_DIFFUSE);

        Float metallic = getFloat(aiMaterial, Assimp.AI_MATKEY_METALLIC_FACTOR);
        Float roughness = getFloat(aiMaterial, Assimp.AI_MATKEY_ROUGHNESS_FACTOR);
        if (metallic == null && roughness == null) {
            // not a PBR material: treat it as a dielectric with a roughness matching its shininess
            Float shininess = getFloat(aiMaterial, Assimp.AI_MATKEY_SHININESS);
            metallic = 0f;
            roughness = shininess != null && shininess > 0f
                    ? FastMath.sqrt(2f / (shininess + 2f)) : 1f;
        }
        m.metallic = metallic != null ? metallic : 1f;
        m.roughness = roughness != null ? roughness : 1f;
        m.metallicRoughnessMap = loadTexture(aiMaterial, false, Assimp.aiTextureType_GLTF_METALLIC_ROUGHNESS);
        if (m.metallicRoughnessMap == null) {
            // a map shared by both slots has the glTF layout: roughness in green, metalness in blue
            String metal = getTexturePath(aiMaterial, Assimp.aiTextureType_METALNESS);
            if (metal != null && metal.equals(getTexturePath(aiMaterial, Assimp.aiTextureType_DIFFUSE_ROUGHNESS))) {
                m.metallicRoughnessMap = loadTexture(aiMaterial, false, Assimp.aiTextureType_METALNESS);
            } else if (metal != null) {
                logger.log(Level.WARNING, "Ignoring separate metalness and roughness maps of material \"{0}\".",
                        getString(aiMaterial, Assimp.AI_MATKEY_NAME));
            }
        }
        m.normalMap = loadTexture(aiMaterial, false, Assimp.aiTextureType_NORMALS);

        m.emissiveMap = loadTexture(aiMaterial, true, Assimp.aiTextureType_EMISSIVE, Assimp.aiTextureType_EMISSION_COLOR);
        ColorRGBA emissive = getColor(aiMaterial, Assimp.AI_MATKEY_COLOR_EMISSIVE);
        if (emissive != null && emissive.r == 0f && emissive.g == 0f && emissive.b == 0f) {
            emissive = null;
        }
        if (emissive == null && m.emissiveMap != null) {
            emissive = ColorRGBA.White.clone();
        }
        if (emissive != null) {
            Float intensity = getFloat(aiMaterial, Assimp.AI_MATKEY_EMISSIVE_INTENSITY);
            if (intensity != null) {
                emissive.multLocal(intensity);
            }
            emissive.a = 1f;
        }
        m.emissive = emissive;

        Integer twoSided = getInteger(aiMaterial, Assimp.AI_MATKEY_TWOSIDED);
        m.twoSided = twoSided != null && twoSided != 0;

        String alphaMode = getString(aiMaterial, Assimp.AI_MATKEY_GLTF_ALPHAMODE);
        if ("MASK".equals(alphaMode)) {
            Float cutoff = getFloat(aiMaterial, Assimp.AI_MATKEY_GLTF_ALPHACUTOFF);
            m.alphaCutoff = cutoff != null ? cutoff : 0.5f;
        } else if ("BLEND".equals(alphaMode)) {
            m.blend = true;
        } else if (alphaMode == null) {
            m.blend = m.baseColor != null && m.baseColor.a < 1f;
        }
        return m;
    }

    private static ColorRGBA getColor(AIMaterial material, String key) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            AIColor4D color = AIColor4D.malloc(stack);
            if (Assimp.aiGetMaterialColor(material, key, 0, 0, color) != Assimp.aiReturn_SUCCESS) {
                return null;
            }
            return ConversionUtils.convertColor(color);
        }
    }

    private static Float getFloat(AIMaterial material, String key) {
        float[] value = new float[1];
        if (Assimp.aiGetMaterialFloatArray(material, key, 0, 0, value, new int[] {1}) != Assimp.aiReturn_SUCCESS) {
            return null;
        }
        return value[0];
    }

    private static Integer getInteger(AIMaterial material, String key) {
        int[] value = new int[1];
        if (Assimp.aiGetMaterialIntegerArray(material, key, 0, 0, value, new int[] {1}) != Assimp.aiReturn_SUCCESS) {
            return null;
        }
        return value[0];
    }

    private static String getString(AIMaterial material, String key) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            AIString string = AIString.malloc(stack);
            if (Assimp.aiGetMaterialString(material, key, 0, 0, string) != Assimp.aiReturn_SUCCESS) {
                return null;
            }
            return string.dataString();
        }
    }

    private static String getTexturePath(AIMaterial material, int type) {
        if (Assimp.aiGetMaterialTextureCount(material, type) == 0) {
            return null;
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            AIString path = AIString.malloc(stack);
            if (Assimp.aiGetMaterialTexture(material, type, 0, path, (IntBuffer)null, null, null, null, null, null)
                    != Assimp.aiReturn_SUCCESS) {
                return null;
            }
            return path.dataString();
        }
    }

    // *************************************************************************
    // textures

    /**
     * Loads the first texture of the first of {@code types} the material has.
     *
     * @return texture, or null if the material has none of those types, or it cannot be loaded
     */
    private Texture loadTexture(AIMaterial material, boolean srgb, int... types) throws IOException {
        for (int type : types) {
            if (Assimp.aiGetMaterialTextureCount(material, type) == 0) {
                continue;
            }
            try (MemoryStack stack = MemoryStack.stackPush()) {
                AIString path = AIString.malloc(stack);
                IntBuffer uvIndex = stack.ints(0);
                IntBuffer mapModes = stack.ints(Assimp.aiTextureMapMode_Wrap, Assimp.aiTextureMapMode_Wrap);
                if (Assimp.aiGetMaterialTexture(material, type, 0, path, null, uvIndex, null, null, mapModes, null)
                        != Assimp.aiReturn_SUCCESS) {
                    continue;
                }
                if (uvIndex.get(0) != 0) {
                    logger.log(Level.WARNING, "Texture \"{0}\" uses texture coordinate set {1}, but only the first set is used.",
                            new Object[] {path.dataString(), uvIndex.get(0)});
                }
                EngineImage image = loadImage(path.dataString(), srgb);
                if (image == null) {
                    return null;
                }
                SamplerKey sampler = new SamplerKey(addressMode(mapModes.get(0)), addressMode(mapModes.get(1)));
                return textures.computeIfAbsent(new TextureKey(image, sampler), k -> new ImageTexture(
                        engine.createImageView(image), samplers.computeIfAbsent(sampler, this::createSampler)));
            }
        }
        return null;
    }

    private com.jme3.vulkan.images.newimage.Sampler createSampler(SamplerKey key) {
        return engine.createSampler(new SamplerInfo()
                .setMinFilter(FilterMode.Linear)
                .setMagFilter(FilterMode.Linear)
                .setEdgeMode(key.u, key.v));
    }

    private static AddressMode addressMode(int aiMapMode) {
        switch (aiMapMode) {
            case Assimp.aiTextureMapMode_Clamp: return AddressMode.ClampToEdge;
            case Assimp.aiTextureMapMode_Mirror: return AddressMode.MirroredRepeat;
            case Assimp.aiTextureMapMode_Decal: return AddressMode.ClampToBorder;
            default: return AddressMode.Repeat;
        }
    }

    /**
     * Loads the image at {@code path}: an image embedded in the scene, or an asset relative to
     * the scene's folder. Image files are decoded by the image loader registered with the asset
     * manager for their extension, with an {@link ImageKey}.
     *
     * @return image, or null if it cannot be loaded, which is logged as a warning
     */
    private EngineImage loadImage(String path, boolean srgb) {
        String cacheKey = path + (srgb ? "|srgb" : "|linear");
        EngineImage image = images.get(cacheKey);
        if (image != null || images.containsKey(cacheKey)) {
            return image;
        }
        images.put(cacheKey, null); // not tried again if it fails
        try {
            AITexture embedded = Assimp.aiGetEmbeddedTexture(aiScene, path);
            if (embedded == null) {
                // shared with other loads of the same image, so the scene must not destroy it
                image = assetManager.loadImmutable(new ImageKey(resolve(path), flipImages, srgb));
            } else if (embedded.mHeight() == 0) {
                image = loadEmbeddedFile(embedded, srgb);
            } else {
                image = uploadTexels(embedded, srgb);
            }
        } catch (IOException | RuntimeException e) {
            Throwable cause = e instanceof CompletionException && e.getCause() != null ? e.getCause() : e;
            if (cause instanceof AssetNotFoundException) {
                logger.log(Level.WARNING, "Texture \"{0}\" of {1} was not found.", new Object[] {cause.getMessage(), key.getName()});
            } else {
                // e.g. asset keys are URIs, so paths with characters such as spaces cannot be loaded
                logger.log(Level.WARNING, "Cannot load texture \"" + path + "\" of " + key.getName() + ".", cause);
            }
            return null;
        }
        images.put(cacheKey, image);
        return image;
    }

    /**
     * Loads an image file embedded in the scene, such as a png in a glb file.
     */
    private EngineImage loadEmbeddedFile(AITexture texture, boolean srgb) throws IOException {
        // mWidth is the size in bytes of the file, and the hint its extension
        byte[] bytes = new byte[texture.mWidth()];
        MemoryUtil.memByteBuffer(texture.pcData().address(), bytes.length).get(bytes);
        String name = key.getFolder() + "embedded" + images.size() + "." + texture.achFormatHintString();
        return assetManager.loadFromStream(new ImageKey(name, flipImages, srgb), new ByteArrayInputStream(bytes));
    }

    /**
     * Uploads an uncompressed image embedded in the scene, whose texels are b, g, r, a bytes.
     */
    private EngineImage uploadTexels(AITexture texture, boolean srgb) {
        int width = texture.mWidth();
        int height = texture.mHeight();
        int size = width * height * 4;
        CommandBuffer cmd = Commands.get();
        GpuBuffer staging = engine.allocateStaging(cmd, size);
        ByteBuffer texels = MemoryUtil.memByteBuffer(texture.pcData().address(), size);
        long dst = staging.cache().getAddress();
        for (int y = 0; y < height; y++) {
            int row = (flipImages ? height - 1 - y : y) * width * 4;
            MemoryUtil.memCopy(MemoryUtil.memAddress(texels, row), dst + (long)y * width * 4, width * 4L);
        }
        staging.flushCache(cmd);
        EngineImage image = engine.createImage(new ImageInfo(EngineImage.Type.TwoDimensional)
                .setSize(width, height, 1)
                .setFormat(srgb ? Format.BGRA8_SRGB : Format.BGRA8_UNorm)
                .setTiling(EngineImage.Tiling.Optimal)
                .setRoles(Flag.of(EngineImage.Role.TransferDst, EngineImage.Role.Sampled)));
        image.transitionLayout(cmd, EngineImage.Layout.TransferDstOptimal);
        cmd.cmdCopy(staging, image, new BufferImageCopy().add(0, new IntVector(width, height, 1), EngineImage.Aspect.Color));
        image.transitionLayout(cmd, EngineImage.Layout.ShaderReadOnlyOptimal);
        return image;
    }

    /**
     * Resolves a texture path from a scene file to an asset path, relative to the scene's folder.
     */
    private String resolve(String path) {
        String p = path.replace('\\', '/');
        if (p.startsWith("file://")) {
            p = p.substring("file://".length());
        }
        if (p.startsWith("/") || (p.length() > 1 && p.charAt(1) == ':')) {
            // absolute paths from the authoring machine: look for the file next to the scene
            p = p.substring(p.lastIndexOf('/') + 1);
        }
        while (p.startsWith("./")) {
            p = p.substring(2);
        }
        return reducePath(key.getFolder() + p);
    }

    /**
     * Removes "." segments, and ".." segments along with the segments they cancel.
     */
    private static String reducePath(String path) {
        java.util.ArrayDeque<String> segments = new java.util.ArrayDeque<>();
        for (String s : path.split("/")) {
            if (s.isEmpty() || s.equals(".")) {
                continue;
            }
            if (s.equals("..") && !segments.isEmpty() && !segments.peekLast().equals("..")) {
                segments.removeLast();
            } else {
                segments.addLast(s);
            }
        }
        return String.join("/", segments);
    }

    // *************************************************************************
    // metadata

    /**
     * Process the flags and metadata of the AIScene.
     *
     * @throws IOException if the metadata can't be processed
     */
    private void processFlagsAndMetadata() throws IOException {
        int sceneFlags = aiScene.mFlags() & ~Assimp.AI_SCENE_FLAGS_NON_VERBOSE_FORMAT;
        if ((sceneFlags & Assimp.AI_SCENE_FLAGS_INCOMPLETE) != 0) {
            logger.log(Level.WARNING, "\"{0}\" is not a complete scene; only its nodes and meshes are converted.",
                    key.getName());
        }
        AIMetaData metadata = aiScene.mMetaData();
        if (metadata == null) {
            return;
        }
        Map<String, Object> map = ConversionUtils.convertMetadata(metadata);
        Object assetFormat = map.get(keySourceAssetFormat);
        if (assetFormat instanceof String) {
            String format = (String)assetFormat;
            if (format.startsWith("Blender 3D")) {
                zUp = true;
            } else if (format.contains("FBX")) {
                Object version = map.get(keySourceAssetFormatVersion);
                if (version instanceof String) {
                    switch ((String)version) {
                        case "7100": case "7200": case "7300": case "7400": break;
                        default: logger.log(Level.WARNING, "Unsupported FBX version: \"{0}\"", version);
                    }
                }
            }
        }
    }

    // *************************************************************************
    // nested classes

    /**
     * Node properties converted from an Assimp material.
     */
    private static class MaterialData {

        private boolean unlit, twoSided, blend;
        private ColorRGBA baseColor, emissive;
        private Texture colorMap, normalMap, metallicRoughnessMap, emissiveMap;
        private float metallic, roughness;
        private Float alphaCutoff;

        private void apply(Node node) {
            if (baseColor != null) {
                node.set(BaseColor.class, baseColor);
            }
            if (colorMap != null) {
                node.set(ColorMap.class, colorMap);
            }
            if (alphaCutoff != null) {
                node.set(AlphaDiscardThreshold.class, alphaCutoff);
            }
            if (twoSided) {
                node.set(CullModeType.class, CullMode.None);
            }
            if (blend) {
                node.set(Blend.class, new ColorBlendAttachment(ColorBlendAttachment.Mode.Alpha));
                node.set(BucketHint.class, ViewPort.TRANSPARENT_BUCKET);
            }
            if (unlit) {
                node.setTag(UnshadedTechnique.TAG);
                return;
            }
            node.setTag(PBRTechnique.TAG);
            node.set(Metallic.class, metallic);
            node.set(Roughness.class, roughness);
            if (metallicRoughnessMap != null) {
                node.set(MetallicRoughnessMap.class, metallicRoughnessMap);
            }
            if (normalMap != null) {
                node.set(NormalMap.class, normalMap);
                // Assimp's formats use OpenGL style normal maps, with green pointing up
                node.set(NormalType.class, 1f);
            }
            if (emissive != null) {
                node.set(Emissive.class, emissive);
                node.set(EmissivePower.class, 1f);
                node.set(EmissiveIntensity.class, 1f);
                if (emissiveMap != null) {
                    node.set(EmissiveMap.class, emissiveMap);
                }
            }
        }

    }

    private static class SamplerKey {

        private final AddressMode u, v;

        private SamplerKey(AddressMode u, AddressMode v) {
            this.u = u;
            this.v = v;
        }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof SamplerKey)) return false;
            SamplerKey k = (SamplerKey)o;
            return u == k.u && v == k.v;
        }

        @Override
        public int hashCode() {
            return Objects.hash(u, v);
        }

    }

    private static class TextureKey {

        private final EngineImage image;
        private final SamplerKey sampler;

        private TextureKey(EngineImage image, SamplerKey sampler) {
            this.image = image;
            this.sampler = sampler;
        }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof TextureKey)) return false;
            TextureKey k = (TextureKey)o;
            return image == k.image && sampler.equals(k.sampler);
        }

        @Override
        public int hashCode() {
            return 31 * System.identityHashCode(image) + sampler.hashCode();
        }

    }

}
