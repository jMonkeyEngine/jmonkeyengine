package com.jme3.asset.ktx;

import com.jme3.asset.AssetInfo;
import com.jme3.asset.AssetKey;
import com.jme3.asset.AssetLoader;
import com.jme3.export.binary.ByteUtils;
import com.jme3.formats.Format;
import com.jme3.util.BufferUtils;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.ktx.ktxTexture;
import org.lwjgl.util.ktx.ktxTexture1;
import org.lwjgl.util.ktx.ktxTexture2;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

import static org.lwjgl.util.ktx.KTX.*;

/**
 * Loads KTX and KTX2 textures, the image containers of the Khronos Group, with libktx. Reading is
 * shared; subclasses turn the texels into an image of their graphics API.
 * <p>
 * Every mip level, array layer, cube face and depth slice of the file is read into one
 * {@link KTXData}, tightly packed with rows from the top. KTX2 files supercompressed with Basis
 * Universal are transcoded to {@link Format#RGBA8_UNorm} or {@link Format#RGBA8_SRGB}, or to
 * {@link Format#RGBA16_SFloat} if they are HDR. Formats are those of the file, which must have a
 * {@link Format} equivalent: the {@code VkFormat} of KTX2 files, or the {@code glInternalformat}
 * (and {@code glFormat}, for BGR orders) of KTX files.
 * <p>
 * Images are flipped vertically if the file stores rows from the bottom, unless the key
 * {@link #isFlipY asks} to flip them, which reverses that. Block compressed images cannot be
 * flipped, and are kept as stored.
 *
 * @param <T> type of image loaded
 * @see <a href="https://registry.khronos.org/KTX/specs/2.0/ktxspec.v2.html">KTX 2.0 specification</a>
 */
public abstract class KTXLoader<T> implements AssetLoader {

    private static final Logger logger = Logger.getLogger(KTXLoader.class.getName());

    // values from the Vulkan and OpenGL registries, so the loader works with any graphics API
    private static final Map<Integer, Format> VK_FORMATS = new HashMap<>();
    private static final Map<Integer, Format> GL_FORMATS = new HashMap<>();
    private static final int GL_BGR = 0x80E0, GL_BGRA = 0x80E1;
    private static final int GL_RGB8 = 0x8051, GL_SRGB8 = 0x8C41, GL_RGBA8 = 0x8058, GL_SRGB8_ALPHA8 = 0x8C43;

    static {
        format(Format.RGBA32_SFloat, 109 /*VK_FORMAT_R32G32B32A32_SFLOAT*/, 0x8814 /*GL_RGBA32F*/);
        format(Format.RGBA16_SFloat, 97 /*VK_FORMAT_R16G16B16A16_SFLOAT*/, 0x881A /*GL_RGBA16F*/);
        format(Format.RGB32_SFloat, 106 /*VK_FORMAT_R32G32B32_SFLOAT*/, 0x8815 /*GL_RGB32F*/);
        format(Format.RGB16_SFloat, 90 /*VK_FORMAT_R16G16B16_SFLOAT*/, 0x881B /*GL_RGB16F*/);
        format(Format.RG32_SFloat, 103 /*VK_FORMAT_R32G32_SFLOAT*/, 0x8230 /*GL_RG32F*/);
        format(Format.R32_SFloat, 100 /*VK_FORMAT_R32_SFLOAT*/, 0x822E /*GL_R32F*/);
        format(Format.RGBA32_SInt, 108 /*VK_FORMAT_R32G32B32A32_SINT*/, 0x8D82 /*GL_RGBA32I*/);
        format(Format.RGB32_SInt, 105 /*VK_FORMAT_R32G32B32_SINT*/, 0x8D83 /*GL_RGB32I*/);
        format(Format.RG32_SInt, 102 /*VK_FORMAT_R32G32_SINT*/, 0x823B /*GL_RG32I*/);
        format(Format.R32_SInt, 99 /*VK_FORMAT_R32_SINT*/, 0x8235 /*GL_R32I*/);
        format(Format.R32_UInt, 98 /*VK_FORMAT_R32_UINT*/, 0x8236 /*GL_R32UI*/);
        format(Format.RG16_SFloat, 83 /*VK_FORMAT_R16G16_SFLOAT*/, 0x822F /*GL_RG16F*/);
        format(Format.R16_SFloat, 76 /*VK_FORMAT_R16_SFLOAT*/, 0x822D /*GL_R16F*/);
        format(Format.RGBA8_SRGB, 43 /*VK_FORMAT_R8G8B8A8_SRGB*/, GL_SRGB8_ALPHA8);
        format(Format.RGBA8_UNorm, 37 /*VK_FORMAT_R8G8B8A8_UNORM*/, GL_RGBA8);
        format(Format.RGB8_SRGB, 29 /*VK_FORMAT_R8G8B8_SRGB*/, GL_SRGB8);
        format(Format.RGB8_UNorm, 23 /*VK_FORMAT_R8G8B8_UNORM*/, GL_RGB8);
        format(Format.RG8_UNorm, 16 /*VK_FORMAT_R8G8_UNORM*/, 0x822B /*GL_RG8*/);
        format(Format.R8_SRGB, 15 /*VK_FORMAT_R8_SRGB*/, 0x8FBD /*GL_SR8_EXT*/);
        format(Format.R8_UNorm, 9 /*VK_FORMAT_R8_UNORM*/, 0x8229 /*GL_R8*/);
        format(Format.R8_SNorm, 10 /*VK_FORMAT_R8_SNORM*/, 0x8F94 /*GL_R8_SNORM*/);
        format(Format.R16_UNorm, 70 /*VK_FORMAT_R16_UNORM*/, 0x822A /*GL_R16*/);
        format(Format.R16_SNorm, 71 /*VK_FORMAT_R16_SNORM*/, 0x8F98 /*GL_R16_SNORM*/);
        // OpenGL has no sized BGR internal formats: KTX files declare BGR orders by glFormat
        format(Format.BGR8_SRGB, 36 /*VK_FORMAT_B8G8R8_SRGB*/, -1);
        format(Format.ABGR8_SRGB_Pack32, 57 /*VK_FORMAT_A8B8G8R8_SRGB_PACK32*/, -1);
        format(Format.BGRA8_SRGB, 50 /*VK_FORMAT_B8G8R8A8_SRGB*/, -1);
        format(Format.BGRA8_UNorm, 44 /*VK_FORMAT_B8G8R8A8_UNORM*/, -1);
        format(Format.RGB565_UNorm_Pack16, 4 /*VK_FORMAT_R5G6B5_UNORM_PACK16*/, 0x8D62 /*GL_RGB565*/);
        format(Format.RGB5A1_UNorm_Pack16, 6 /*VK_FORMAT_R5G5B5A1_UNORM_PACK16*/, 0x8057 /*GL_RGB5_A1*/);
        format(Format.BC1_RGB_UNorm, 131 /*VK_FORMAT_BC1_RGB_UNORM_BLOCK*/, 0x83F0 /*GL_COMPRESSED_RGB_S3TC_DXT1_EXT*/);
        format(Format.BC1_RGBA_UNorm, 133 /*VK_FORMAT_BC1_RGBA_UNORM_BLOCK*/, 0x83F1 /*GL_COMPRESSED_RGBA_S3TC_DXT1_EXT*/);
        format(Format.BC2_UNorm, 135 /*VK_FORMAT_BC2_UNORM_BLOCK*/, 0x83F2 /*GL_COMPRESSED_RGBA_S3TC_DXT3_EXT*/);
        format(Format.BC3_UNorm, 137 /*VK_FORMAT_BC3_UNORM_BLOCK*/, 0x83F3 /*GL_COMPRESSED_RGBA_S3TC_DXT5_EXT*/);
        format(Format.BC4_UNorm, 139 /*VK_FORMAT_BC4_UNORM_BLOCK*/, 0x8DBB /*GL_COMPRESSED_RED_RGTC1*/);
        format(Format.BC4_SNorm, 140 /*VK_FORMAT_BC4_SNORM_BLOCK*/, 0x8DBC /*GL_COMPRESSED_SIGNED_RED_RGTC1*/);
        format(Format.BC5_UNorm, 141 /*VK_FORMAT_BC5_UNORM_BLOCK*/, 0x8DBD /*GL_COMPRESSED_RG_RGTC2*/);
        format(Format.BC5_SNorm, 142 /*VK_FORMAT_BC5_SNORM_BLOCK*/, 0x8DBE /*GL_COMPRESSED_SIGNED_RG_RGTC2*/);
        format(Format.BC6H_UFloat, 143 /*VK_FORMAT_BC6H_UFLOAT_BLOCK*/, 0x8E8F /*GL_COMPRESSED_RGB_BPTC_UNSIGNED_FLOAT*/);
        format(Format.BC6H_SFloat, 144 /*VK_FORMAT_BC6H_SFLOAT_BLOCK*/, 0x8E8E /*GL_COMPRESSED_RGB_BPTC_SIGNED_FLOAT*/);
        format(Format.BC7_UNorm, 145 /*VK_FORMAT_BC7_UNORM_BLOCK*/, 0x8E8C /*GL_COMPRESSED_RGBA_BPTC_UNORM*/);
        format(Format.BC7_SRGB, 146 /*VK_FORMAT_BC7_SRGB_BLOCK*/, 0x8E8D /*GL_COMPRESSED_SRGB_ALPHA_BPTC_UNORM*/);
        format(Format.ETC2_RGB8_UNorm, 147 /*VK_FORMAT_ETC2_R8G8B8_UNORM_BLOCK*/, 0x9274 /*GL_COMPRESSED_RGB8_ETC2*/);
        format(Format.ETC2_RGB8A1_UNorm, 149 /*VK_FORMAT_ETC2_R8G8B8A1_UNORM_BLOCK*/, 0x9276 /*GL_COMPRESSED_RGB8_PUNCHTHROUGH_ALPHA1_ETC2*/);
        format(Format.ETC2_RGBA8_UNorm, 151 /*VK_FORMAT_ETC2_R8G8B8A8_UNORM_BLOCK*/, 0x9278 /*GL_COMPRESSED_RGBA8_ETC2_EAC*/);
        format(Format.Depth32_SFloat, 126 /*VK_FORMAT_D32_SFLOAT*/, 0x8CAC /*GL_DEPTH_COMPONENT32F*/);
        format(Format.Depth32_SFloat_Stencil8_UInt, 130 /*VK_FORMAT_D32_SFLOAT_S8_UINT*/, 0x8CAD /*GL_DEPTH32F_STENCIL8*/);
        format(Format.Depth24_UNorm_Stencil8_UInt, 129 /*VK_FORMAT_D24_UNORM_S8_UINT*/, 0x88F0 /*GL_DEPTH24_STENCIL8*/);
        format(Format.Depth16_UNorm, 124 /*VK_FORMAT_D16_UNORM*/, 0x81A5 /*GL_DEPTH_COMPONENT16*/);
        format(Format.Depth16_UNorm_Stencil8_UInt, 128 /*VK_FORMAT_D16_UNORM_S8_UINT*/, -1);
    }

    private static void format(Format format, int vkFormat, int glInternalFormat) {
        VK_FORMATS.put(vkFormat, format);
        if (glInternalFormat >= 0) {
            GL_FORMATS.put(glInternalFormat, format);
        }
    }

    @Override
    public Object load(AssetInfo assetInfo) throws IOException {
        boolean flip = isFlipY(assetInfo.getKey());
        try (InputStream in = assetInfo.openStream()) {
            return load(in, flip);
        }
    }

    /**
     * Loads a KTX or KTX2 texture from an {@link InputStream}.
     *
     * @param in    stream holding the file
     * @param flipY true to flip the image vertically, relative to rows from the top
     * @return the loaded image
     * @throws IOException if the stream cannot be read, or the file is invalid or unsupported
     */
    public T load(InputStream in, boolean flipY) throws IOException {
        return load(ByteUtils.getByteContent(in), flipY);
    }

    /**
     * Loads a KTX or KTX2 texture from the contents of its file.
     *
     * @param file  contents of the file
     * @param flipY true to flip the image vertically, relative to rows from the top
     * @return the loaded image
     * @throws IOException if the file is invalid or unsupported
     */
    public T load(byte[] file, boolean flipY) throws IOException {
        // libktx copies the image data into memory of its own while creating the texture
        ByteBuffer memory = MemoryUtil.memAlloc(file.length);
        KTXData data;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            memory.put(file).flip();
            PointerBuffer ptr = stack.mallocPointer(1);
            check(ktxTexture_CreateFromMemory(memory, KTX_TEXTURE_CREATE_LOAD_IMAGE_DATA_BIT, ptr), "read the file");
            ktxTexture texture = ktxTexture.create(ptr.get(0));
            try {
                data = read(stack, texture, flipY);
            } finally {
                destroy(texture);
            }
        } finally {
            MemoryUtil.memFree(memory);
        }
        return createImage(data);
    }

    private static KTXData read(MemoryStack stack, ktxTexture texture, boolean flipY) throws IOException {
        Format format = getFormat(texture);
        int elementSize = ktxTexture_GetElementSize(texture);
        if (elementSize != format.getBytes()) {
            throw new IOException("The file stores " + elementSize + " bytes per " + (format.isCompressed() ? "block" : "texel")
                    + ", but " + format + " has " + format.getBytes() + ".");
        }
        int dimensions = texture.numDimensions();
        int width = texture.baseWidth(), height = texture.baseHeight(), depth = texture.baseDepth();
        int levels = texture.numLevels(), layers = texture.numLayers(), faces = texture.numFaces();

        boolean bottomUp = dimensions > 1 && texture.orientation().y() == KTX_ORIENT_Y_UP;
        boolean flip = bottomUp != flipY;
        if (flip && format.isCompressed()) {
            logger.log(Level.WARNING, "Block compressed {0} images cannot be flipped, so they are kept as stored.", format);
            flip = false;
        }

        // sizes of the repacked images, tightly packed in the level, layer, face, slice order
        int[] levelOffsets = new int[levels], imageSizes = new int[levels];
        long total = 0;
        for (int level = 0; level < levels; level++) {
            levelOffsets[level] = (int) total;
            long imageSize = (long) rowBytes(format, Math.max(1, width >> level)) * rows(format, Math.max(1, height >> level))
                    * Math.max(1, depth >> level);
            if (imageSize > Integer.MAX_VALUE) {
                throw new IOException("Mip level " + level + " of the texture is too large.");
            }
            imageSizes[level] = (int) imageSize;
            total += imageSize * layers * faces;
            if (total > Integer.MAX_VALUE) {
                throw new IOException("The texture is too large.");
            }
        }

        ByteBuffer source = ktxTexture_GetData(texture, ktxTexture_GetDataSize(texture));
        ByteBuffer out = BufferUtils.createByteBuffer((int) total);
        PointerBuffer offset = stack.mallocPointer(1);
        for (int level = 0; level < levels; level++) {
            int rowBytes = rowBytes(format, Math.max(1, width >> level));
            int rows = rows(format, Math.max(1, height >> level));
            int slices = Math.max(1, depth >> level);
            int pitch = ktxTexture_GetRowPitch(texture, level);
            for (int layer = 0; layer < layers; layer++) {
                for (int face = 0; face < faces; face++) {
                    for (int slice = 0; slice < slices; slice++) {
                        // faces and depth slices share the last coordinate, as a texture cannot have both
                        int src = (int) getImageOffset(texture, level, layer, faces > 1 ? face : slice, offset);
                        for (int row = 0; row < rows; row++) {
                            int from = src + (flip ? rows - 1 - row : row) * pitch;
                            out.put(source.position(from).limit(from + rowBytes));
                        }
                    }
                }
            }
        }
        out.flip();
        return new KTXData(format, dimensions, width, height, depth, levels, layers, faces, texture.isArray(),
                out, levelOffsets, imageSizes);
    }

    /**
     * Gets the format of the texture's texels, transcoding Basis Universal KTX2 textures.
     */
    private static Format getFormat(ktxTexture texture) throws IOException {
        if (texture.classId() == ktxTexture2_c) {
            ktxTexture2 t = ktxTexture2.create(texture.address());
            if (ktxTexture2_NeedsTranscoding(t)) {
                int target = ktxTexture2_IsHDR(t) ? KTX_TTF_RGBA_HALF : KTX_TTF_RGBA32;
                check(ktxTexture2_TranscodeBasis(t, target, 0), "transcode the Basis Universal texture");
            }
            Format format = VK_FORMATS.get(t.vkFormat());
            if (format == null) {
                throw new IOException("Unsupported KTX2 format: VkFormat " + t.vkFormat() + ".");
            }
            return format;
        }
        ktxTexture1 t = ktxTexture1.create(texture.address());
        Format format = GL_FORMATS.get(t.glInternalformat());
        if (format != null && (t.glFormat() == GL_BGR || t.glFormat() == GL_BGRA)) {
            format = bgr(format);
        }
        if (format == null) {
            throw new IOException("Unsupported KTX format: glInternalformat 0x" + Integer.toHexString(t.glInternalformat())
                    + ", glFormat 0x" + Integer.toHexString(t.glFormat()) + ".");
        }
        return format;
    }

    /**
     * @return the BGR ordered format of the texels of an RGB internal format, or null if it has none
     */
    private static Format bgr(Format format) {
        switch (format) {
            case RGB8_SRGB: return Format.BGR8_SRGB;
            case RGBA8_SRGB: return Format.BGRA8_SRGB;
            case RGBA8_UNorm: return Format.BGRA8_UNorm;
            default: return null;
        }
    }

    private static long getImageOffset(ktxTexture texture, int level, int layer, int faceSlice, PointerBuffer store)
            throws IOException {
        int result = texture.classId() == ktxTexture2_c
                ? ktxTexture2_GetImageOffset(ktxTexture2.create(texture.address()), level, layer, faceSlice, store)
                : ktxTexture1_GetImageOffset(ktxTexture1.create(texture.address()), level, layer, faceSlice, store);
        check(result, "locate image " + level + "/" + layer + "/" + faceSlice);
        return store.get(0);
    }

    private static void destroy(ktxTexture texture) {
        if (texture.classId() == ktxTexture2_c) {
            ktxTexture2_Destroy(ktxTexture2.create(texture.address()));
        } else {
            ktxTexture1_Destroy(ktxTexture1.create(texture.address()));
        }
    }

    /**
     * @return bytes in a row of texels, or of 4x4 blocks for block compressed formats
     */
    private static int rowBytes(Format format, int width) {
        return (format.isCompressed() ? (width + 3) / 4 : width) * format.getBytes();
    }

    /**
     * @return rows of texels, or of 4x4 blocks for block compressed formats
     */
    private static int rows(Format format, int height) {
        return format.isCompressed() ? (height + 3) / 4 : height;
    }

    private static void check(int result, String action) throws IOException {
        if (result != KTX_SUCCESS) {
            throw new IOException("Failed to " + action + ": " + ktxErrorString(result));
        }
    }

    /**
     * Tests whether a key asks for a vertical flip.
     *
     * @param key key the texture is loaded with
     * @return true if the image is to be flipped vertically, relative to rows from the top
     */
    protected abstract boolean isFlipY(AssetKey<?> key);

    /**
     * Creates the loaded image from the texels of the file.
     *
     * @param data texels of the file, which the image may keep
     * @return the loaded image
     * @throws IOException if the graphics API cannot hold the texture
     */
    protected abstract T createImage(KTXData data) throws IOException;

}
