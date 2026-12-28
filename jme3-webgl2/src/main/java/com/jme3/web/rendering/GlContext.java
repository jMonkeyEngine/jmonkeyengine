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

import org.teavm.jso.JSMethod;
import org.teavm.jso.JSObject;
import org.teavm.jso.core.JSArrayReader;
import org.teavm.jso.core.JSString;
import org.teavm.jso.typedarrays.ArrayBufferView;
import org.teavm.jso.typedarrays.Float32Array;
import org.teavm.jso.typedarrays.Int32Array;
import org.teavm.jso.webgl.WebGLBuffer;
import org.teavm.jso.webgl.WebGLFramebuffer;
import org.teavm.jso.webgl.WebGLProgram;
import org.teavm.jso.webgl.WebGLRenderbuffer;
import org.teavm.jso.webgl.WebGLShader;
import org.teavm.jso.webgl.WebGLTexture;
import org.teavm.jso.webgl.WebGLUniformLocation;

/**
 * JavaScript bindings for the underlying WebGL2 rendering context.
 */
interface GlContext extends JSObject {
    int SAMPLES = 0x80A9;
    int RENDERBUFFER = 0x8D41;
    int NONE = 0;
    int UNPACK_COLORSPACE_CONVERSION_WEBGL = 0x9243;

    JSArrayReader<JSString> getSupportedExtensions();

    JSObject getExtension(String name);

    void activeTexture(int texture);

    void attachShader(WebGLProgram program, WebGLShader shader);

    void bindBuffer(int target, WebGLBuffer buffer);

    void bindBufferBase(int target, int index, WebGLBuffer buffer);

    void bindFramebuffer(int target, WebGLFramebuffer framebuffer);

    void bindRenderbuffer(int target, WebGLRenderbuffer renderbuffer);

    void bindTexture(int target, WebGLTexture texture);

    void blendEquationSeparate(int modeRgb, int modeAlpha);

    void blendFunc(int sfactor, int dfactor);

    void blendFuncSeparate(int srcRgb, int dstRgb, int srcAlpha, int dstAlpha);

    void bufferData(int target, int size, int usage);

    void bufferData(int target, ArrayBufferView data, int usage);

    void bufferSubData(int target, int offset, ArrayBufferView data);

    void getBufferSubData(int target, int srcByteOffset, ArrayBufferView dstData);

    int checkFramebufferStatus(int target);

    void clear(int mask);

    void clearColor(float red, float green, float blue, float alpha);

    void colorMask(boolean red, boolean green, boolean blue, boolean alpha);

    void compileShader(WebGLShader shader);

    void compressedTexImage2D(int target, int level, int internalformat, int width, int height, int border,
            ArrayBufferView data);

    void compressedTexImage3D(int target, int level, int internalformat, int width, int height, int depth,
            int border, ArrayBufferView data);

    void compressedTexSubImage2D(int target, int level, int xoffset, int yoffset, int width, int height,
            int format, ArrayBufferView data);

    void compressedTexSubImage3D(int target, int level, int xoffset, int yoffset, int zoffset, int width,
            int height, int depth, int format, ArrayBufferView data);

    WebGLBuffer createBuffer();

    WebGLFramebuffer createFramebuffer();

    WebGLProgram createProgram();

    WebGLRenderbuffer createRenderbuffer();

    WebGLShader createShader(int type);

    WebGLTexture createTexture();

    void cullFace(int mode);

    void deleteBuffer(WebGLBuffer buffer);

    void deleteFramebuffer(WebGLFramebuffer framebuffer);

    void deleteProgram(WebGLProgram program);

    void deleteRenderbuffer(WebGLRenderbuffer renderbuffer);

    void deleteShader(WebGLShader shader);

    void deleteTexture(WebGLTexture texture);

    void depthFunc(int func);

    void depthMask(boolean flag);

    void depthRange(float near, float far);

    void detachShader(WebGLProgram program, WebGLShader shader);

    void disable(int cap);

    void disableVertexAttribArray(int index);

    void drawArrays(int mode, int first, int count);

    void drawElements(int mode, int count, int type, int offset);

    void enable(int cap);

    void enableVertexAttribArray(int index);

    void flush();

    void framebufferRenderbuffer(int target, int attachment, int renderbuffertarget,
            WebGLRenderbuffer renderbuffer);

    void framebufferTexture2D(int target, int attachment, int textarget, WebGLTexture texture, int level);

    void generateMipmap(int target);

    int getAttribLocation(WebGLProgram program, String name);

    @JSMethod("getParameter")
    int getParameteri(int pname);

    @JSMethod("getParameter")
    String getParameterString(int pname);

    @JSMethod("getParameter")
    float getParameterf(int pname);

    @JSMethod("getParameter")
    boolean getParameterb(int pname);

    int getError();

    @JSMethod("getProgramParameter")
    boolean getProgramParameterb(WebGLProgram program, int pname);

    @JSMethod("getProgramParameter")
    int getProgramParameteri(WebGLProgram program, int pname);

    String getProgramInfoLog(WebGLProgram program);

    @JSMethod("getShaderParameter")
    int getShaderParameteri(WebGLShader shader, int pname);

    String getShaderInfoLog(WebGLShader shader);

    WebGLUniformLocation getUniformLocation(WebGLProgram program, String name);

    int getUniformBlockIndex(WebGLProgram program, String uniformBlockName);

    boolean isEnabled(int cap);

    void lineWidth(float width);

    void linkProgram(WebGLProgram program);

    void pixelStorei(int pname, int param);

    void polygonOffset(float factor, float units);

    void readPixels(int x, int y, int width, int height, int format, int type, int offset);

    void readPixels(int x, int y, int width, int height, int format, int type, ArrayBufferView pixels);

    void renderbufferStorage(int target, int internalformat, int width, int height);

    void scissor(int x, int y, int width, int height);

    void shaderSource(WebGLShader shader, String source);

    void stencilFuncSeparate(int face, int func, int ref, int mask);

    void stencilOpSeparate(int face, int fail, int zfail, int zpass);

    void texImage2D(int target, int level, int internalformat, int width, int height, int border, int format,
            int type, ArrayBufferView pixels);

    void texParameterf(int target, int pname, float param);

    void texParameteri(int target, int pname, int param);

    void texSubImage2D(int target, int level, int xoffset, int yoffset, int width, int height, int format,
            int type, ArrayBufferView pixels);

    void uniform1f(WebGLUniformLocation location, float x);

    void uniform1fv(WebGLUniformLocation location, Float32Array v);

    void uniform1fv(WebGLUniformLocation location, Float32Array v, int offset, int length);

    void uniform1i(WebGLUniformLocation location, int x);

    void uniform1iv(WebGLUniformLocation location, Int32Array v);

    void uniform2f(WebGLUniformLocation location, float x, float y);

    void uniform2fv(WebGLUniformLocation location, Float32Array v);

    void uniform2fv(WebGLUniformLocation location, Float32Array v, int offset, int length);

    void uniform2iv(WebGLUniformLocation location, Int32Array v);

    void uniform3f(WebGLUniformLocation location, float x, float y, float z);

    void uniform3fv(WebGLUniformLocation location, Float32Array v);

    void uniform3fv(WebGLUniformLocation location, Float32Array v, int offset, int length);

    void uniform3iv(WebGLUniformLocation location, Int32Array v);

    void uniform4f(WebGLUniformLocation location, float x, float y, float z, float w);

    void uniform4fv(WebGLUniformLocation location, Float32Array v);

    void uniform4fv(WebGLUniformLocation location, Float32Array v, int offset, int length);

    void uniform4iv(WebGLUniformLocation location, Int32Array v);

    void uniformMatrix3fv(WebGLUniformLocation location, boolean transpose, Float32Array value);

    void uniformMatrix3fv(WebGLUniformLocation location, boolean transpose, Float32Array value, int offset,
            int length);

    void uniformMatrix4fv(WebGLUniformLocation location, boolean transpose, Float32Array value);

    void uniformMatrix4fv(WebGLUniformLocation location, boolean transpose, Float32Array value, int offset,
            int length);

    void uniformBlockBinding(WebGLProgram program, int uniformBlockIndex, int uniformBlockBinding);

    void useProgram(WebGLProgram program);

    void vertexAttribPointer(int indx, int size, int type, boolean normalized, int stride, int offset);

    void viewport(int x, int y, int width, int height);

    void beginQuery(int target, GlQuery query);

    void endQuery(int target);

    GlQuery createQuery();

    void blitFramebuffer(int srcX0, int srcY0, int srcX1, int srcY1, int dstX0, int dstY0, int dstX1,
            int dstY1, int mask, int filter);

    void drawArraysInstanced(int mode, int first, int count, int instanceCount);

    void drawBuffers(int[] buffers);

    void readBuffer(int source);

    void drawElementsInstanced(int mode, int count, int type, int offset, int instanceCount);

    void vertexAttribDivisor(int index, int divisor);

    void framebufferTextureLayer(int target, int attachment, WebGLTexture texture, int level, int layer);

    void texImage3D(int target, int level, int internalFormat, int width, int height, int depth, int border,
            int format, int type, ArrayBufferView data);

    void texSubImage3D(int target, int level, int xoffset, int yoffset, int zoffset, int width, int height,
            int depth, int format, int type, ArrayBufferView data);

    @JSMethod("getQueryParameter")
    int getQueryParameteri(GlQuery query, int pname);

    @JSMethod("getQueryParameter")
    int getQueryParameteri64(GlQuery query, int pname);

    void bindVertexArray(GlVertexArrayObject vao);

    void deleteVertexArray(GlVertexArrayObject vao);

    GlVertexArrayObject createVertexArray();

    int clientWaitSync(JSObject sync, int flags, int timeout);

    void deleteSync(JSObject sync);

    JSObject fenceSync(int condition, int flags);

    Int32Array getInternalformatParameter(int target, int internalformat, int pname);

    void renderbufferStorageMultisample(int target, int samples2, int internalformat, int width, int height);
}
