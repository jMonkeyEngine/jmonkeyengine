/*
 * Copyright (c) 2025-2026, jMonkeyEngine
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 *    list of conditions and the following disclaimer.
 *
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * 3. Neither the name of the copyright holder nor the names of its
 *    contributors may be used to endorse or promote products derived from
 *    this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDER OR CONTRIBUTORS BE LIABLE
 * FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL
 * DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR
 * SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER
 * CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY,
 * OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE
 * OF THIS SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.jme3.web.rendering;

import com.jme3.renderer.Caps;
import com.jme3.renderer.RendererException;
import com.jme3.renderer.opengl.GL;
import com.jme3.renderer.opengl.GL2;
import com.jme3.renderer.opengl.GLES_30;
import com.jme3.renderer.opengl.GLExt;
import com.jme3.renderer.opengl.GLFbo;
import com.jme3.renderer.opengl.GLImageFormat;
import com.jme3.renderer.opengl.GLImageFormats;
import com.jme3.system.AppSettings;
import com.jme3.texture.Image.Format;
import com.jme3.util.BufferUtils;
import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;
import org.teavm.interop.PlatformMarker;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;
import org.teavm.jso.core.JSArrayReader;
import org.teavm.jso.core.JSString;
import org.teavm.jso.dom.html.HTMLCanvasElement;
import org.teavm.jso.typedarrays.ArrayBufferView;
import org.teavm.jso.typedarrays.Float32Array;
import org.teavm.jso.typedarrays.Int16Array;
import org.teavm.jso.typedarrays.Int32Array;
import org.teavm.jso.typedarrays.Int8Array;
import org.teavm.jso.typedarrays.Uint16Array;
import org.teavm.jso.typedarrays.Uint8Array;
import org.teavm.jso.webgl.WebGLBuffer;
import org.teavm.jso.webgl.WebGLFramebuffer;
import org.teavm.jso.webgl.WebGLProgram;
import org.teavm.jso.webgl.WebGLRenderbuffer;
import org.teavm.jso.webgl.WebGLRenderingContext;
import org.teavm.jso.webgl.WebGLShader;
import org.teavm.jso.webgl.WebGLTexture;
import org.teavm.jso.webgl.WebGLUniformLocation;

/**
 * Adapts the engine OpenGL interfaces to a WebGL2 rendering context.
 */
public final class WebGL implements GL, GL2, GLES_30, GLExt, GLFbo {
    private final GlContext gl;
    private final IntBuffer tmpBuff = BufferUtils.createIntBuffer(1);
    private final IntBuffer tmpBuff16 = BufferUtils.createIntBuffer(16);
    private FloatBuffer floatUniformScratch;
    private Float32Array floatUniformView;
    private FloatBuffer gcFloatUploadScratch;
    private Float32Array floatUploadView;

    private final AtomicInteger nextObjectId = new AtomicInteger(0);
    private final Map<Integer, JSObject> objects = new HashMap<>();
    private GLImageFormat[][] formats;
    private final Map<String, String> extensionNames = new HashMap<>();
    private final Logger logger = Logger.getLogger(WebGL.class.getName());

    private void enableExtension(String webGlName, String glName) {
        if (webGlName == null) {
            extensionNames.put(webGlName, glName);
        } else {
            JSObject ext = this.gl.getExtension(webGlName);
            if (ext == null) {
                System.out.println("Warn: " + webGlName + " extension is not supported in this context.");
            } else if (glName != null) {
                extensionNames.put(webGlName, glName);
            }
        }
    }

    private List<String> getExtensionNames() {
        List<String> extensions = new ArrayList<>();
        JSArrayReader<JSString> supportedExtensions = gl.getSupportedExtensions();
        for (int i = 0; i < supportedExtensions.getLength(); i++) {
            String extension = supportedExtensions.get(i).stringValue();
            extensions.add(extension);
            String mappedExtension = extensionNames.get(extension);
            if (mappedExtension != null) {
                extensions.add(mappedExtension);
            }
        }
        return extensions;
    }

    /**
     * Creates the WebGL2 context with the canvas attributes requested by the application.
     */
    public static WebGL create(HTMLCanvasElement canvas, AppSettings settings) {
        GlOptions attrs = GlOptions.newOptions();
        String colorSpace = "srgb";
        attrs.setColorSpace(colorSpace);
        attrs.setDrawingColorSpace(colorSpace);
        // The browser may override this GPU preference, particularly on battery power.
        attrs.setPowerPreference("high-performance");
        attrs.setDepth(settings.getDepthBits() > 0);
        // The canvas is redrawn every frame. Keep it on the compositor's paced path
        // and avoid preserving or blending a buffer whose previous contents are unused.
        attrs.setAlpha(false);
        attrs.setDesynchronized(false);
        attrs.setPremultipliedAlpha(false);
        attrs.setPreserveDrawingBuffer(false);
        attrs.setFailIfMajorPerformanceCaveat(false);
        attrs.setStencil(settings.getStencilBits() > 0);
        attrs.setAntialias(settings.getSamples() > 1);

        GlContext ctx = (GlContext) canvas.getContext("webgl2", attrs);
        if (ctx == null) {
            throw new RuntimeException("WebGL2 not supported");
        }
        ctx.pixelStorei(GlContext.UNPACK_COLORSPACE_CONVERSION_WEBGL, GlContext.NONE);
        return new WebGL(ctx);
    }

    private WebGL(GlContext ctx) {
        this.gl = ctx;

        enableExtension("WEBGL_compressed_texture_s3tc", "GL_EXT_texture_compression_s3tc");
        enableExtension("WEBGL_compressed_texture_s3tc_srgb", null);
        enableExtension("WEBGL_compressed_texture_etc", "GL_ARB_ES3_compatibility");
        enableExtension("EXT_texture_compression_bptc", "GL_ARB_texture_compression_bptc");
        enableExtension("WEBGL_compressed_texture_astc", "GL_KHR_texture_compression_astc_ldr");
        enableExtension("WEBGL_compressed_texture_rgtc", "GL_EXT_texture_compression_rgtc");
        enableExtension("EXT_color_buffer_half_float", "GL_EXT_color_buffer_half_float");
        enableExtension("EXT_color_buffer_float", "GL_EXT_color_buffer_float");
        enableExtension("KHR_parallel_shader_compile", "GL_KHR_parallel_shader_compile");
        enableExtension("OES_texture_float_linear", "GL_OES_texture_float_linear");
        enableExtension("OES_texture_half_float_linear", "GL_OES_texture_half_float_linear");
        enableExtension("EXT_texture_filter_anisotropic", "GL_EXT_texture_filter_anisotropic");
        enableExtension("WEBGL_depth_texture", null);
        enableExtension("WEBGL_texture_non_power_of_two", null);

        JSObject debugExt = gl.getExtension("GMAN_debug_helper");
        if (debugExt != null) {
            GlLintConfig debugCfg = GlLintConfig.create();
            debugCfg.setFailUnsetUniforms(false);
            debugCfg.setMaxDrawCalls(0);
            debugCfg.setWarnUndefinedUniforms(false);
            debugCfg.setThrowOnError(false);
            GlLintExt lint = debugExt.cast();
            lint.setConfiguration(debugCfg);
        }

        gl.enable(WebGLRenderingContext.DITHER);
    }

    private void copyToBuffer(Float32Array in, ByteBuffer out) {
        int p = out.position();

        for (int i = 0; i < in.getLength(); i++) {
            int v = Float.floatToIntBits(in.get(i));

            byte b1 = (byte) (v & 0xff);
            byte b2 = (byte) ((v >> 8) & 0xff);
            byte b3 = (byte) ((v >> 16) & 0xff);
            byte b4 = (byte) ((v >> 24) & 0xff);

            out.put(p++, b1);
            out.put(p++, b2);
            out.put(p++, b3);
            out.put(p++, b4);
        }
    }

    private void copyToBuffer(Uint16Array in, ByteBuffer out) {
        int p = out.position();

        for (int i = 0; i < in.getLength(); i++) {
            short v = (short) in.get(i);
            byte b1 = (byte) (v & 0xff);
            byte b2 = (byte) ((v >> 8) & 0xff);
            out.put(p++, b1);
            out.put(p++, b2);
        }
    }

    private void copyToBuffer(Uint8Array a, ByteBuffer data) {
        int p = data.position();
        for (int i = 0; i < a.getLength(); ++i) {
            data.put(p++, (byte) a.get(i));
        }
    }

    private void copyToBuffer(Int32Array in, IntBuffer out) {
        int p = out.position();
        for (int i = 0; i < in.getLength(); ++i) {
            out.put(p++, in.get(i));
        }
    }

    private Float32Array toArray(FloatBuffer buffer) {
        if (buffer == null) {
            return null;
        }
        int length = buffer.remaining();
        if (isWasmGc() && length <= 32_768) {
            if (gcFloatUploadScratch == null || gcFloatUploadScratch.capacity() < length) {
                int capacity = Math.max(256, Math.max(length,
                        gcFloatUploadScratch == null ? 0 : gcFloatUploadScratch.capacity() * 2));
                gcFloatUploadScratch = BufferUtils.createFloatBuffer(capacity);
                floatUploadView = null;
            }
            // Bulk copy into aligned linear memory without per-element Java-to-JS calls.
            gcFloatUploadScratch.clear();
            gcFloatUploadScratch.put(buffer.slice());
            if (floatUploadView == null || floatUploadView.getLength() != gcFloatUploadScratch.capacity()) {
                gcFloatUploadScratch.clear();
                floatUploadView = Float32Array.fromJavaBuffer(gcFloatUploadScratch);
            }
            return uploadSlice(floatUploadView, length);
        }
        Float32Array result = Float32Array.create(length);
        for (int i = buffer.position(); i < buffer.limit(); ++i) {
            result.set(i - buffer.position(), buffer.get(i));
        }

        return result;
    }

    private Int16Array toArray(ShortBuffer buffer) {
        if (buffer == null) {
            return null;
        }
        Int16Array result = Int16Array.create(buffer.remaining());
        for (int i = buffer.position(); i < buffer.limit(); ++i) {
            result.set(i - buffer.position(), buffer.get(i));
        }

        return result;
    }

    private Int32Array toArray(IntBuffer buffer) {
        if (buffer == null) {
            return null;
        }
        Int32Array result = Int32Array.create(buffer.remaining());
        for (int i = buffer.position(); i < buffer.limit(); ++i) {
            result.set(i - buffer.position(), buffer.get(i));
        }

        return result;
    }

    private Int8Array toArray(ByteBuffer buffer) {
        if (buffer == null) {
            return null;
        }
        if (buffer.isDirect()) {
            return Int8Array.fromJavaBuffer(
                    buffer.position() == 0 && buffer.limit() == buffer.capacity() ? buffer : buffer.slice());
        }
        Int8Array result = Int8Array.create(buffer.remaining());
        for (int i = buffer.position(); i < buffer.limit(); ++i) {
            result.set(i - buffer.position(), buffer.get(i));
        }

        return result;
    }

    private int bitsPerChannel(int glFormat, int glType) {
        if (glFormat == -1 && glType == -1) {
            return 8;
        }
        Format format = findClosestFormat(glFormat, glType);
        return format.getBitsPerPixel() / getNumChannels(format);
    }

    private ArrayBufferView textureData(ByteBuffer buffer, int glFormat, int glType) {
        if (buffer == null) {
            return null;
        }
        ArrayBufferView out;

        int start = buffer.position();
        int end = buffer.limit();
        int length = buffer.remaining();

        int bpc = bitsPerChannel(glFormat, glType);

        if (bpc == 8) {
            // WebGL consumes the bytes during this call. Avoid copying direct
            // textures through the Wasm/JS boundary one byte at a time.
            if (buffer.isDirect()) {
                return Uint8Array
                        .fromJavaBuffer(start == 0 && end == buffer.capacity() ? buffer : buffer.slice());
            }
            Uint8Array bbf = Uint8Array.create(length);
            int j = 0;
            for (int i = start; i < end; i++) {
                byte b = buffer.get(i);
                short unsigned = (short) (b & 0xff);
                bbf.set(j++, unsigned);
            }
            out = bbf;
        } else if (bpc == 32) {
            float[] b = new float[length / 4];
            int j = 0;
            for (int i = start; i < end; i += 4) {
                byte b0 = buffer.get(i);
                byte b1 = buffer.get(i + 1);
                byte b2 = buffer.get(i + 2);
                byte b3 = buffer.get(i + 3);
                int i0 = (b0 & 0xff) | ((b1 & 0xff) << 8) | ((b2 & 0xff) << 16) | ((b3 & 0xff) << 24);
                float f = Float.intBitsToFloat(i0);
                b[j++] = f;
            }
            Float32Array bbf = Float32Array.create(length / 4);
            bbf.set(b);
            out = bbf;
        } else {
            short[] b = new short[length / 2];
            int j = 0;
            for (int i = start; i < end; i += 2) {
                byte b0 = buffer.get(i);
                byte b1 = buffer.get(i + 1);
                b[j++] = (short) ((b0 & 0xff) | ((b1 & 0xff) << 8));
            }
            Uint16Array bbf = Uint16Array.create(length / 2);
            bbf.set(b);
            out = bbf;
        }

        return out;
    }

    @SuppressWarnings("unchecked")
    private <T extends JSObject> T removeObject(int i) {
        return (T) objects.remove(i);
    }

    @SuppressWarnings("unchecked")
    private <T extends JSObject> T getObject(int i) {
        return (T) objects.get(i);
    }

    private int storeObject(JSObject o) {
        int index = 0;
        while (true) {
            index = nextObjectId.incrementAndGet();
            if (index != 0 && index != -1 && !objects.containsKey(index)) {
                break;
            }
        }
        objects.put(index, o);
        return index;
    }

    @Override
    public void resetStats() {
    }

    private static void checkLimit(Buffer buffer) {
        if (buffer == null) {
            return;
        }
        if (buffer.limit() == 0) {
            throw new RendererException("Attempting to upload empty buffer (limit = 0), that's an error");
        }
        if (buffer.remaining() == 0) {
            throw new RendererException("Attempting to upload empty buffer (remaining = 0), that's an error");
        }
    }

    @Override
    public void glActiveTexture(int texture) {
        gl.activeTexture(texture);
    }

    @Override
    public void glAttachShader(int program, int shader) {
        WebGLProgram p = getObject(program);
        WebGLShader s = getObject(shader);
        gl.attachShader(p, s);
    }

    @Override
    public void glBeginQuery(int target, int query) {
        GlQuery q = getObject(query);
        gl.beginQuery(target, q);
    }

    @Override
    public void glBindBuffer(int target, int buffer) {
        WebGLBuffer b = getObject(buffer);
        gl.bindBuffer(target, b);
    }

    @Override
    public void glBindBufferBase(int target, int index, int buffer) {
        WebGLBuffer b = getObject(buffer);
        gl.bindBufferBase(target, index, b);
    }

    @Override
    public void glBindTexture(int target, int texture) {
        WebGLTexture t = getObject(texture);
        gl.bindTexture(target, t);
    }

    @Override
    public void glBlendFunc(int sfactor, int dfactor) {
        gl.blendFunc(sfactor, dfactor);
    }

    @Override
    public void glBlendFuncSeparate(int srcRgb, int dstRgb, int sfactorAlpha, int dfactorAlpha) {
        gl.blendFuncSeparate(srcRgb, dstRgb, sfactorAlpha, dfactorAlpha);
    }

    @Override
    public void glBufferData(int target, FloatBuffer data, int usage) {
        gl.bufferData(target, toArray(data), usage);
    }

    @Override
    public void glBufferData(int target, ShortBuffer data, int usage) {
        gl.bufferData(target, toArray(data), usage);
    }

    @Override
    public void glBufferData(int target, ByteBuffer data, int usage) {
        gl.bufferData(target, toArray(data), usage);
    }

    @Override
    public void glBufferData(int target, long dataSize, int usage) {
        gl.bufferData(target, (int) dataSize, usage);
    }

    @Override
    public void glBufferSubData(int target, long offset, FloatBuffer data) {
        gl.bufferSubData(target, (int) offset, toArray(data));
    }

    @Override
    public void glBufferSubData(int target, long offset, ShortBuffer data) {
        gl.bufferSubData(target, (int) offset, toArray(data));
    }

    @Override
    public void glBufferSubData(int target, long offset, ByteBuffer data) {
        gl.bufferSubData(target, (int) offset, toArray(data));
    }

    @Override
    public void glGetBufferSubData(int target, long offset, ByteBuffer data) {
        Uint8Array a = Uint8Array.create(data.remaining());
        gl.getBufferSubData(target, (int) offset, a);
        copyToBuffer(a, data);
    }

    @Override
    public void glGetBufferSubData(int target, long offset, IntBuffer data) {
        Int32Array a = Int32Array.create(data.remaining());
        gl.getBufferSubData(target, (int) offset, a);
        copyToBuffer(a, data);
    }

    @Override
    public void glClear(int mask) {
        gl.clear(mask);
    }

    @Override
    public void glClearColor(float red, float green, float blue, float alpha) {
        gl.clearColor(red, green, blue, alpha);
    }

    @Override
    public void glColorMask(boolean red, boolean green, boolean blue, boolean alpha) {
        gl.colorMask(red, green, blue, alpha);
    }

    @Override
    public void glCompileShader(int shader) {
        WebGLShader s = getObject(shader);
        gl.compileShader(s);
    }

    @Override
    public void glCompressedTexImage2D(int target, int level, int internalformat, int width, int height,
            int border, ByteBuffer data) {
        gl.compressedTexImage2D(target, level, internalformat, width, height, 0, textureData(data, -1, -1));
    }

    @Override
    public void glCompressedTexSubImage2D(int target, int level, int xoffset, int yoffset, int width,
            int height, int format, ByteBuffer data) {
        gl.compressedTexSubImage2D(target, level, xoffset, yoffset, width, height, format,
                textureData(data, -1, -1));
    }

    @Override
    public int glCreateProgram() {
        WebGLProgram p = gl.createProgram();
        return storeObject(p);
    }

    @Override
    public int glCreateShader(int shaderType) {
        WebGLShader s = gl.createShader(shaderType);
        return storeObject(s);
    }

    @Override
    public void glCullFace(int mode) {
        gl.cullFace(mode);
    }

    @Override
    public void glDeleteBuffers(IntBuffer buffers) {
        checkLimit(buffers);
        for (int i = 0; i < buffers.limit(); i++) {
            int bufferId = buffers.get(i);
            WebGLBuffer b = getObject(bufferId);
            gl.deleteBuffer(b);
            removeObject(bufferId);
        }
    }

    @Override
    public void glDeleteProgram(int program) {
        WebGLProgram p = getObject(program);
        gl.deleteProgram(p);
        removeObject(program);
    }

    @Override
    public void glDeleteShader(int shader) {
        WebGLShader s = getObject(shader);
        gl.deleteShader(s);
        removeObject(shader);
    }

    @Override
    public void glDeleteTextures(IntBuffer textures) {
        checkLimit(textures);
        for (int i = 0; i < textures.limit(); i++) {
            int textureId = textures.get(i);
            WebGLTexture t = getObject(textureId);
            gl.deleteTexture(t);
            removeObject(textureId);
        }
    }

    @Override
    public void glDepthFunc(int func) {
        gl.depthFunc(func);
    }

    @Override
    public void glDepthMask(boolean flag) {
        gl.depthMask(flag);
    }

    @Override
    public void glDepthRange(double nearVal, double farVal) {
        gl.depthRange((float) nearVal, (float) farVal);
    }

    @Override
    public void glDetachShader(int program, int shader) {
        WebGLProgram p = getObject(program);
        WebGLShader s = getObject(shader);
        gl.detachShader(p, s);
    }

    @Override
    public void glDisable(int cap) {
        gl.disable(cap);
    }

    @Override
    public void glDisableVertexAttribArray(int index) {
        gl.disableVertexAttribArray(index);
    }

    @Override
    public void glDrawArrays(int mode, int first, int count) {
        gl.drawArrays(mode, first, count);
    }

    @Override
    public void glDrawRangeElements(int mode, int start, int end, int count, int type, long indices) {
        gl.drawElements(mode, count, type, (int) indices);
    }

    @Override
    public void glEnable(int cap) {
        gl.enable(cap);
    }

    @Override
    public void glEnableVertexAttribArray(int index) {
        gl.enableVertexAttribArray(index);
    }

    @Override
    public void glEndQuery(int target) {
        gl.endQuery(target);
    }

    @Override
    public void glGenBuffers(IntBuffer buffers) {
        checkLimit(buffers);
        for (int i = 0; i < buffers.limit(); i++) {
            WebGLBuffer b = gl.createBuffer();
            buffers.put(i, storeObject(b));
        }
    }

    @Override
    public void glGenTextures(IntBuffer textures) {
        checkLimit(textures);
        for (int i = 0; i < textures.limit(); i++) {
            WebGLTexture t = gl.createTexture();
            textures.put(i, storeObject(t));
        }
    }

    @Override
    public void glGenQueries(int num, IntBuffer buff) {
        checkLimit(buff);
        for (int i = 0; i < buff.limit(); i++) {
            GlQuery q = gl.createQuery();
            buff.put(i, storeObject(q));
        }
    }

    @Override
    public int glGetAttribLocation(int program, String name) {
        return gl.getAttribLocation(getObject(program), name);
    }

    @Override
    public int glGetUniformBlockIndex(int program, String uniformBlockName) {
        WebGLProgram p = getObject(program);
        return gl.getUniformBlockIndex(p, uniformBlockName);
    }

    @Override
    public void glGetBoolean(int pname, ByteBuffer params) {
        boolean v = gl.getParameterb(pname);
        params.put(0, v ? (byte) 1 : (byte) 0);
    }

    @Override
    public int glGetError() {
        return gl.getError();
    }

    @Override
    public void glGetFloat(int parameterId, FloatBuffer storeValues) {
        checkLimit(storeValues);
        float v = gl.getParameterf(parameterId);
        storeValues.put(0, v);
    }

    @Override
    public void glGetInteger(int pname, IntBuffer params) {
        checkLimit(params);
        if (pname == GL_NUM_EXTENSIONS) {
            params.put(0, getExtensionNames().size());
            return;
        }
        int v = gl.getParameteri(pname);
        params.put(0, v);
    }

    @Override
    public void glGetProgram(int program, int pname, IntBuffer params) {
        checkLimit(params);
        WebGLProgram p = getObject(program);
        if (pname == GL_INFO_LOG_LENGTH) {
            String infoLog = gl.getProgramInfoLog(p);
            params.put(0, infoLog == null ? 0 : infoLog.length());
            return;
        }
        int v = (pname == GL_LINK_STATUS) ? (gl.getProgramParameterb(p, pname) ? 1 : 0)
                : gl.getProgramParameteri(p, pname);
        params.put(0, v);
    }

    @Override
    public String glGetProgramInfoLog(int program, int maxLength) {
        WebGLProgram p = getObject(program);
        return gl.getProgramInfoLog(p);
    }

    @Override
    public long glGetQueryObjectui64(int query, int pname) {
        GlQuery q = getObject(query);
        long v = gl.getQueryParameteri64(q, pname);
        return v;
    }

    @Override
    public int glGetQueryObjectiv(int query, int pname) {
        GlQuery q = getObject(query);

        int v = gl.getQueryParameteri(q, pname);
        return v;
    }

    @Override
    public void glGetShader(int shader, int pname, IntBuffer params) {
        checkLimit(params);
        WebGLShader s = getObject(shader);
        if (pname == GL_INFO_LOG_LENGTH) {
            String infoLog = gl.getShaderInfoLog(s);
            params.put(0, infoLog.length());
            return;
        }
        int v = gl.getShaderParameteri(s, pname);
        params.put(0, v);
    }

    @Override
    public String glGetShaderInfoLog(int shader, int maxLength) {
        WebGLShader s = getObject(shader);
        return gl.getShaderInfoLog(s);
    }

    @Override
    public String glGetString(int name) {
        if (name == GL_EXTENSIONS) {
            return String.join(" ", getExtensionNames());
        }
        return gl.getParameterString(name);
    }

    @Override
    public String glGetString(int name, int index) {
        if (name == GL_EXTENSIONS) {
            List<String> extensions = getExtensionNames();
            return index >= 0 && index < extensions.size() ? extensions.get(index) : "";
        }
        return glGetString(name);
    }

    @Override
    public int glGetUniformLocation(int program, String name) {
        WebGLProgram p = getObject(program);
        WebGLUniformLocation loc = gl.getUniformLocation(p, name);
        return storeObject(loc);
    }

    @Override
    public boolean glIsEnabled(int cap) {
        return gl.isEnabled(cap);
    }

    @Override
    public void glLineWidth(float width) {
        gl.lineWidth(width);
    }

    @Override
    public void glLinkProgram(int program) {
        WebGLProgram p = getObject(program);
        gl.linkProgram(p);
    }

    @Override
    public void glPixelStorei(int pname, int param) {
        gl.pixelStorei(pname, param);
    }

    @Override
    public void glPolygonOffset(float factor, float units) {
        gl.polygonOffset(factor, units);
    }

    @Override
    public void glReadPixels(int x, int y, int width, int height, int format, int type, ByteBuffer data) {
        int bpc = bitsPerChannel(format, type);
        ArrayBufferView a;
        if (bpc == 8) {
            a = Uint8Array.create(data.remaining());
        } else if (bpc == 16) {
            a = Uint16Array.create(data.remaining() / 2);
        } else if (bpc == 32) {
            a = Float32Array.create(data.remaining() / 4);
        } else {
            throw new UnsupportedOperationException("Unsupported format " + bpc);
        }
        gl.readPixels(x, y, width, height, format, type, a);
        if (bpc == 8) {
            copyToBuffer((Uint8Array) a, data);
        } else if (bpc == 16) {
            copyToBuffer((Uint16Array) a, data);
        } else if (bpc == 32) {
            copyToBuffer((Float32Array) a, data);
        }
    }

    @Override
    public void glScissor(int x, int y, int width, int height) {
        gl.scissor(x, y, width, height);
    }

    @Override
    public void glShaderSource(int shader, String[] string, IntBuffer length) {
        StringBuilder source = new StringBuilder();
        for (int i = 0; i < string.length; i++) {
            int size = length == null ? -1 : length.get(length.position() + i);
            source.append(string[i], 0, size < 0 ? string[i].length() : size);
        }
        gl.shaderSource(getObject(shader), source.toString());
    }

    @Override
    public void glStencilFuncSeparate(int face, int func, int ref, int mask) {
        gl.stencilFuncSeparate(face, func, ref, mask);
    }

    @Override
    public void glStencilOpSeparate(int face, int sfail, int dpfail, int dppass) {
        gl.stencilOpSeparate(face, sfail, dpfail, dppass);
    }

    @Override
    public void glTexImage2D(int target, int level, int internalFormat, int width, int height, int border,
            int format, int type, ByteBuffer data) {
        gl.texImage2D(target, level, internalFormat, width, height, 0, format, type,
                textureData(data, format, type));
    }

    @Override
    public void glTexParameterf(int target, int pname, float param) {
        gl.texParameterf(target, pname, param);
    }

    @Override
    public void glTexParameteri(int target, int pname, int param) {
        gl.texParameteri(target, pname, param);
    }

    @Override
    public void glTexSubImage2D(int target, int level, int xoffset, int yoffset, int width, int height,
            int format, int type, ByteBuffer data) {
        gl.texSubImage2D(target, level, xoffset, yoffset, width, height, format, type,
                textureData(data, format, type));
    }

    @Override
    public void glUniform1(int location, FloatBuffer value) {
        WebGLUniformLocation loc = getObject(location);
        if (value == null || !value.hasRemaining()) {
            gl.uniform1fv(loc, toArray(value));
        } else {
            gl.uniform1fv(loc, floatUniformData(value), 0, value.remaining());
        }
    }

    @Override
    public void glUniform1(int location, IntBuffer value) {
        WebGLUniformLocation loc = getObject(location);
        gl.uniform1iv(loc, toArray(value));
    }

    @Override
    public void glUniform1f(int location, float v0) {
        WebGLUniformLocation loc = getObject(location);
        gl.uniform1f(loc, v0);
    }

    @Override
    public void glUniform1i(int location, int v0) {
        WebGLUniformLocation loc = getObject(location);
        gl.uniform1i(loc, v0);
    }

    @Override
    public void glUniform2(int location, IntBuffer value) {
        gl.uniform2iv(getObject(location), toArray(value));
    }

    @Override
    public void glUniform2(int location, FloatBuffer value) {
        if (value == null || !value.hasRemaining()) {
            gl.uniform2fv(getObject(location), toArray(value));
        } else {
            gl.uniform2fv(getObject(location), floatUniformData(value), 0, value.remaining());
        }
    }

    @Override
    public void glUniform2f(int location, float v0, float v1) {
        gl.uniform2f(getObject(location), v0, v1);
    }

    @Override
    public void glUniform3(int location, IntBuffer value) {
        gl.uniform3iv(getObject(location), toArray(value));
    }

    @Override
    public void glUniform3(int location, FloatBuffer value) {
        if (value == null || !value.hasRemaining()) {
            gl.uniform3fv(getObject(location), toArray(value));
        } else {
            gl.uniform3fv(getObject(location), floatUniformData(value), 0, value.remaining());
        }
    }

    @Override
    public void glUniform3f(int location, float v0, float v1, float v2) {
        gl.uniform3f(getObject(location), v0, v1, v2);
    }

    @Override
    public void glUniform4(int location, FloatBuffer value) {
        if (value == null || !value.hasRemaining()) {
            gl.uniform4fv(getObject(location), toArray(value));
        } else {
            gl.uniform4fv(getObject(location), floatUniformData(value), 0, value.remaining());
        }
    }

    @Override
    public void glUniform4(int location, IntBuffer value) {
        gl.uniform4iv(getObject(location), toArray(value));
    }

    @Override
    public void glUniform4f(int location, float v0, float v1, float v2, float v3) {
        gl.uniform4f(getObject(location), v0, v1, v2, v3);
    }

    // WebGL consumes uniforms before returning. Reuse an aligned native range
    // instead of creating a JS array and crossing the boundary for every float.
    private Float32Array floatUniformData(FloatBuffer value) {
        int length = value.remaining();
        if (floatUniformScratch == null || floatUniformScratch.capacity() < length) {
            floatUniformScratch = BufferUtils.createFloatBuffer(Math.max(16, length));
            floatUniformView = null;
        }
        int pos = value.position();
        floatUniformScratch.clear();
        try {
            // Some TeaVM JS typed-buffer implementations copy from the destination
            // index. Give the bulk copy a zero-based source even for a subrange.
            floatUniformScratch.put(pos == 0 ? value : value.slice());
        } finally {
            value.position(pos);
        }
        // Growing Wasm linear memory can detach the old JS view.
        if (floatUniformView == null || floatUniformView.getLength() != floatUniformScratch.capacity()) {
            floatUniformScratch.clear();
            floatUniformView = Float32Array.fromJavaBuffer(floatUniformScratch);
        }
        return floatUniformView;
    }

    @PlatformMarker("webassembly-gc")
    private static boolean isWasmGc() {
        return false;
    }

    @JSBody(params = {"view", "length"}, script = "return view.subarray(0, length);")
    private static native Float32Array uploadSlice(Float32Array view, int length);

    @Override
    public void glUniformMatrix3(int location, boolean transpose, FloatBuffer value) {
        if (value == null || !value.hasRemaining()) {
            gl.uniformMatrix3fv(getObject(location), transpose, toArray(value));
        } else {
            gl.uniformMatrix3fv(getObject(location), transpose, floatUniformData(value), 0,
                    value.remaining());
        }
    }

    @Override
    public void glUniformMatrix4(int location, boolean transpose, FloatBuffer value) {
        if (value == null || !value.hasRemaining()) {
            gl.uniformMatrix4fv(getObject(location), transpose, toArray(value));
        } else {
            gl.uniformMatrix4fv(getObject(location), transpose, floatUniformData(value), 0,
                    value.remaining());
        }
    }

    @Override
    public void glUniformBlockBinding(int program, int uniformBlockIndex, int uniformBlockBinding) {
        WebGLProgram p = getObject(program);
        gl.uniformBlockBinding(p, uniformBlockIndex, uniformBlockBinding);
    }

    @Override
    public void glUseProgram(int program) {
        WebGLProgram p = getObject(program);
        gl.useProgram(p);
    }

    @Override
    public void glVertexAttribPointer(int index, int size, int type, boolean normalized, int stride,
            long pointer) {
        gl.vertexAttribPointer(index, size, type, normalized, stride, (int) pointer);
    }

    @Override
    public void glViewport(int x, int y, int width, int height) {
        gl.viewport(x, y, width, height);
    }

    @Override
    public void glBlitFramebufferEXT(int srcX0, int srcY0, int srcX1, int srcY1, int dstX0, int dstY0,
            int dstX1, int dstY1, int mask, int filter) {
        gl.blitFramebuffer(srcX0, srcY0, srcX1, srcY1, dstX0, dstY0, dstX1, dstY1, mask, filter);
    }

    @Override
    public void glBufferData(int target, IntBuffer data, int usage) {
        gl.bufferData(target, toArray(data), usage);
    }

    @Override
    public void glBufferSubData(int target, long offset, IntBuffer data) {
        gl.bufferSubData(target, (int) offset, toArray(data));
    }

    @Override
    public void glDrawArraysInstancedARB(int mode, int first, int count, int primcount) {
        gl.drawArraysInstanced(mode, first, count, primcount);
    }

    @Override
    public void glDrawBuffers(IntBuffer bufs) {
        int[] bf = new int[bufs.remaining()];
        bufs.get(bf);
        gl.drawBuffers(bf);
    }

    @Override
    public void glDrawElementsInstancedARB(int mode, int indicesCount, int type, long indicesBufferOffset,
            int primcount) {
        gl.drawElementsInstanced(mode, indicesCount, type, (int) indicesBufferOffset, primcount);
    }

    @Override
    public void glGetMultisample(int pname, int index, FloatBuffer values) {
        throw new UnsupportedOperationException("glGetMultisample not available on WebGL");
    }

    @Override
    public void glRenderbufferStorageMultisampleEXT(int target, int samples, int internalformat, int width,
            int height) {
        gl.renderbufferStorageMultisample(target, samples, internalformat, width, height);
    }

    @Override
    public void glTexImage2DMultisample(int target, int samples, int internalformat, int width, int height,
            boolean fixedSampleLocations) {
        throw new UnsupportedOperationException("Multisample textures not available on WebGL");
    }

    @Override
    public void glVertexAttribDivisorARB(int index, int divisor) {
        gl.vertexAttribDivisor(index, divisor);
    }

    @Override
    public void glBindFramebufferEXT(int param1, int param2) {
        WebGLFramebuffer fb = getObject(param2);
        gl.bindFramebuffer(param1, fb);
    }

    @Override
    public void glBindRenderbufferEXT(int param1, int param2) {
        WebGLRenderbuffer rb = getObject(param2);
        gl.bindRenderbuffer(param1, rb);
    }

    @Override
    public int glCheckFramebufferStatusEXT(int param1) {
        return gl.checkFramebufferStatus(param1);
    }

    @Override
    public void glDeleteFramebuffersEXT(IntBuffer param1) {
        checkLimit(param1);
        for (int i = param1.position(); i < param1.limit(); i++) {
            int framebufferId = param1.get(i);
            WebGLFramebuffer fb = getObject(framebufferId);
            gl.deleteFramebuffer(fb);
            removeObject(framebufferId);
        }
    }

    @Override
    public void glDeleteRenderbuffersEXT(IntBuffer param1) {
        checkLimit(param1);
        for (int i = param1.position(); i < param1.limit(); i++) {
            int renderbufferId = param1.get(i);
            WebGLRenderbuffer rb = getObject(renderbufferId);
            gl.deleteRenderbuffer(rb);
            removeObject(renderbufferId);
        }
    }

    @Override
    public void glFramebufferRenderbufferEXT(int param1, int param2, int param3, int param4) {
        WebGLRenderbuffer rb = getObject(param4);
        gl.framebufferRenderbuffer(param1, param2, param3, rb);
    }

    @Override
    public void glFramebufferTexture2DEXT(int target, int attachment, int type, int textureId, int level) {
        WebGLTexture tx = getObject(textureId);
        gl.framebufferTexture2D(target, attachment, type, tx, level);
    }

    @Override
    public void glGenFramebuffersEXT(IntBuffer param1) {
        checkLimit(param1);
        for (int i = 0; i < param1.limit(); i++) {
            param1.put(i, storeObject(gl.createFramebuffer()));
        }
    }

    @Override
    public void glGenRenderbuffersEXT(IntBuffer param1) {
        checkLimit(param1);
        for (int i = 0; i < param1.limit(); i++) {
            param1.put(i, storeObject(gl.createRenderbuffer()));
        }
    }

    @Override
    public void glGenerateMipmapEXT(int param1) {
        gl.generateMipmap(param1);
    }

    @Override
    public void glRenderbufferStorageEXT(int param1, int param2, int param3, int param4) {
        gl.renderbufferStorage(param1, param2, param3, param4);
    }

    @Override
    public void glReadPixels(int x, int y, int width, int height, int format, int type, long offset) {
        gl.readPixels(x, y, width, height, format, type, Math.toIntExact(offset));
    }

    @Override
    public int glClientWaitSync(Object sync, int flags, long timeout) {
        // Firefox can leave an offscreen preload fence unsubmitted despite the zero-time wait's
        // flush bit. Flush once on the requested first poll; flush() does not wait for the GPU.
        if ((flags & GLExt.GL_SYNC_FLUSH_COMMANDS_BIT) != 0) {
            gl.flush();
        }
        return gl.clientWaitSync((JSObject) sync, flags, (int) timeout);
    }

    @Override
    public void glDeleteSync(Object sync) {
        gl.deleteSync((JSObject) sync);
    }

    @Override
    public Object glFenceSync(int condition, int flags) {
        return gl.fenceSync(condition, flags);
    }

    @Override
    public void glBlendEquationSeparate(int colorMode, int alphaMode) {
        gl.blendEquationSeparate(colorMode, alphaMode);
    }

    @Override
    public void glFramebufferTextureLayerEXT(int target, int attachment, int texture, int level, int layer) {
        WebGLTexture tx = getObject(texture);
        gl.framebufferTextureLayer(target, attachment, tx, level, layer);
    }

    @Override
    public void glAlphaFunc(int func, float ref) {
    }

    @Override
    public void glPointSize(float size) {
    }

    @Override
    public void glPolygonMode(int face, int mode) {
    }

    // Wrapper to DrawBuffers as there's no DrawBuffer method in GLES
    @Override
    public void glDrawBuffer(int mode) {
        int nBuffers = (mode - GLFbo.GL_COLOR_ATTACHMENT0_EXT) + 1;
        if (nBuffers <= 0 || nBuffers > 16) {
            throw new IllegalArgumentException("Draw buffer outside range: " + Integer.toHexString(mode));
        }
        tmpBuff16.clear();
        for (int i = 0; i < nBuffers - 1; i++) {
            tmpBuff16.put(GL.GL_NONE);
        }
        tmpBuff16.put(mode);
        tmpBuff16.flip();
        glDrawBuffers(tmpBuff16);
    }

    @Override
    public void glReadBuffer(int mode) {
        gl.readBuffer(mode);
    }

    @Override
    public void glCompressedTexImage3D(int target, int level, int internalFormat, int width, int height,
            int depth, int border, ByteBuffer data) {
        gl.compressedTexImage3D(target, level, internalFormat, width, height, depth, border,
                textureData(data, -1, -1));
    }

    @Override
    public void glCompressedTexSubImage3D(int target, int level, int xoffset, int yoffset, int zoffset,
            int width, int height, int depth, int format, ByteBuffer data) {
        gl.compressedTexSubImage3D(target, level, xoffset, yoffset, zoffset, width, height, depth, format,
                textureData(data, -1, -1));
    }

    @Override
    public void glTexImage3D(int target, int level, int internalFormat, int width, int height, int depth,
            int border, int format, int type, ByteBuffer data) {
        gl.texImage3D(target, level, internalFormat, width, height, depth, border, format, type,
                textureData(data, format, type));
    }

    @Override
    public void glTexSubImage3D(int target, int level, int xoffset, int yoffset, int zoffset, int width,
            int height, int depth, int format, int type, ByteBuffer data) {
        gl.texSubImage3D(target, level, xoffset, yoffset, zoffset, width, height, depth, format, type,
                textureData(data, format, type));
    }

    /**
     * Selects texture and renderbuffer formats after capability detection.
     */
    public void setCaps(EnumSet<Caps> caps) {
        formats = GLImageFormats.getFormatsForCaps(caps);
    }

    /**
     * Returns the supported sample counts for a linear renderbuffer format.
     */
    public int[] getRenderBufferSamples(Format format) {
        GLImageFormat mapping = formats[0][format.ordinal()];
        if (mapping == null || !(mapping.colorRenderable || mapping.depthRenderable)) {
            return new int[0];
        }
        Int32Array counts = gl.getInternalformatParameter(GlContext.RENDERBUFFER, mapping.internalFormat,
                GlContext.SAMPLES);
        if (counts == null) {
            return new int[0];
        }
        int[] result = new int[counts.getLength()];
        for (int i = 0; i < result.length; ++i) {
            result[i] = counts.get(i);
        }
        return result;
    }

    private Format findClosestFormat(int format, int type) {
        if (this.formats == null) {
            throw new IllegalStateException("Caps or Formats not set");
        }

        for (int i = 0; i < formats.length; i++) {
            for (int j = 0; j < formats[i].length; j++) {
                if (formats[i][j] == null) {
                    continue;
                }
                Format cf = Format.values()[j];
                if (formats[i][j].dataType == type && formats[i][j].format == format) {
                    return cf;
                }
            }
        }
        logger.warning(
                "No format found for " + Integer.toHexString(format) + " " + Integer.toHexString(type));
        return null;
    }

    private int getNumChannels(Format format) {
        switch (format) {
            case Alpha8:
            case Luminance8:
            case Luminance16F:
            case Luminance32F:
            case R8I:
            case R8UI:
            case R16I:
            case R16UI:
            case R32I:
            case R32UI:
            case Depth:
            case Depth16:
            case Depth24:
            case Depth32:
            case Depth32F:
            case Depth24Stencil8:
            case R16F:
            case R32F:
                // pretend compressed are 1 channel / avoid messing with
                // endianess
            case SIGNED_RGTC1:
            case ETC1:
            case DXT1:
            case DXT1A:
            case DXT3:
            case DXT5:
            case RGTC2:
            case SIGNED_RGTC2:
            case RGTC1:
            case BC7_UNORM:
            case BC7_UNORM_SRGB:
            case BC6H_SF16:
            case BC6H_UF16:
                return 1;
            case BGR8:
            case RGB8:
            case RGB565:
            case RGB16F_to_RGB111110F:
            case RGB9E5:
            case RGB16F:
            case RGB32F:
            case RGB8I:
            case RGB8UI:
            case RGB16I:
            case RGB16UI:
            case RGB32I:
            case RGB32UI:
                return 3;
            case RGB5A1:

            case RG16F:
            case RG32F:
            case Luminance8Alpha8:
            case Luminance16FAlpha16F:
            case RG8I:
            case RG8UI:
            case RG16I:
            case RG16UI:
            case RG32I:
            case RG32UI:
                return 2;
            case RGBA8:
            case ABGR8:
            case ARGB8:
            case BGRA8:
            case RGBA16F:
            case RGBA32F:
            case RGB10A2:
            case RGBA8I:
            case RGBA8UI:
            case RGBA16I:
            case RGBA16UI:
            case RGBA32I:
            case RGBA32UI:

                return 4;
            default:
                return 1; // Unknown format
        }
    }

    public void glBindVertexArray(int array) {
        GlVertexArrayObject vao = getObject(array);
        gl.bindVertexArray(vao);
    }

    public void glDeleteVertexArrays(IntBuffer arrays) {
        for (int i = 0; i < arrays.limit(); i++) {
            int j = arrays.get(i);
            GlVertexArrayObject vao = getObject(j);
            gl.deleteVertexArray(vao);
            removeObject(j);
        }
    }

    public void glGenVertexArrays(IntBuffer arrays) {
        for (int i = 0; i < arrays.limit(); i++) {
            GlVertexArrayObject vao = gl.createVertexArray();
            arrays.put(i, storeObject(vao));
        }
    }
}
