/*
 * Copyright (c) 2009-2026 jMonkeyEngine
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
package com.jme3.environment.baker;

import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.texture.image.ImageRaster;

/**
 * Order 2 (9 coefficient) spherical harmonics of the irradiance of a cube map, computed on the
 * host, as described in <a href="http://graphics.stanford.edu/papers/envmap/envmap.pdf">An
 * Efficient Representation for Irradiance Environment Maps</a>.
 * <p>
 * Cube faces are addressed as Vulkan and OpenGL do: face 0 to 5 are +X, -X, +Y, -Y, +Z and -Z,
 * and texel row 0 is the first row in memory.
 */
public final class SphericalHarmonics {

    /**
     * Number of coefficients, each holding red, green and blue.
     */
    public static final int COEFFICIENT_COUNT = 9;

    private static final float SQRT_PI = FastMath.sqrt(FastMath.PI);
    private static final float SQRT_3_PI = FastMath.sqrt(3f / FastMath.PI);
    private static final float SQRT_5_PI = FastMath.sqrt(5f / FastMath.PI);
    private static final float SQRT_15_PI = FastMath.sqrt(15f / FastMath.PI);

    // see http://www.ppsloan.org/publications/StupidSH36.pdf
    private static final float[] BAND_FACTORS = {
            1f,
            2f / 3f, 2f / 3f, 2f / 3f,
            1f / 4f, 1f / 4f, 1f / 4f, 1f / 4f, 1f / 4f
    };

    private SphericalHarmonics() {
    }

    /**
     * Computes the coefficients of a cube map from the rasters of its faces, weighting each texel
     * by the solid angle it covers. Texel centers near the edges are warped outward, so the seams
     * between faces are not counted twice.
     *
     * @param faces rasters of the six faces, square and of equal size, in face order
     * @return the coefficients, normalized so the solid angles sum to that of the sphere
     */
    public static Vector3f[] compute(ImageRaster[] faces) {
        if (faces.length != 6) {
            throw new IllegalArgumentException("A cube map has 6 faces, not " + faces.length + ".");
        }
        int size = faces[0].getWidth();
        Vector3f[] coefficients = new Vector3f[COEFFICIENT_COUNT];
        for (int i = 0; i < COEFFICIENT_COUNT; i++) {
            coefficients[i] = new Vector3f();
        }
        float[] basis = new float[COEFFICIENT_COUNT];
        Vector3f direction = new Vector3f();
        ColorRGBA color = new ColorRGBA();
        float weightSum = 0f;
        for (int face = 0; face < 6; face++) {
            ImageRaster raster = faces[face];
            if (raster.getWidth() != size || raster.getHeight() != size) {
                throw new IllegalArgumentException("Cube faces must be square and of equal size.");
            }
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    float weight = solidAngleAndDirection(x, y, size, face, direction);
                    evalBasis(direction, basis);
                    raster.getPixel(x, y, color);
                    for (int i = 0; i < COEFFICIENT_COUNT; i++) {
                        float w = basis[i] * weight;
                        coefficients[i].addLocal(color.r * w, color.g * w, color.b * w);
                    }
                    weightSum += weight;
                }
            }
        }
        for (Vector3f c : coefficients) {
            c.multLocal(4f * FastMath.PI / weightSum);
        }
        return coefficients;
    }

    /**
     * Evaluates the basis functions in a direction.
     *
     * @param direction normalized direction (not null, unaffected)
     * @param store storage for the {@value #COEFFICIENT_COUNT} values
     */
    public static void evalBasis(Vector3f direction, float[] store) {
        float x = direction.x, y = direction.y, z = direction.z;
        store[0] = 1f / (2f * SQRT_PI);
        store[1] = -(SQRT_3_PI * y) / 2f;
        store[2] = (SQRT_3_PI * z) / 2f;
        store[3] = -(SQRT_3_PI * x) / 2f;
        store[4] = (SQRT_15_PI * x * y) / 2f;
        store[5] = -(SQRT_15_PI * y * z) / 2f;
        store[6] = (SQRT_5_PI * (-1f + 3f * z * z)) / 4f;
        store[7] = -(SQRT_15_PI * x * z) / 2f;
        store[8] = SQRT_15_PI * (x * x - y * y) / 4f;
    }

    /**
     * Scales coefficients by the constant parts of their basis functions and by the factor
     * convolving them into irradiance, so shaders only multiply them by the polynomial parts.
     *
     * @param coefficients the {@value #COEFFICIENT_COUNT} coefficients, modified
     */
    public static void prepare(Vector3f[] coefficients) {
        float c1 = -SQRT_3_PI / 2f;
        float c4 = SQRT_15_PI / 2f;
        float[] constants = {
                1f / (2f * SQRT_PI),
                c1, -c1, c1,
                c4, -c4, SQRT_5_PI / 4f, -c4, SQRT_15_PI / 4f
        };
        for (int i = 0; i < COEFFICIENT_COUNT; i++) {
            coefficients[i].multLocal(constants[i] * BAND_FACTORS[i]);
        }
    }

    /**
     * Computes the direction through texel ({@code x}, {@code y}) of {@code face}, with texel
     * centers warped outward near the edges, and the solid angle the texel covers.
     *
     * @return the solid angle
     */
    static float solidAngleAndDirection(int x, int y, int size, int face, Vector3f store) {
        float u = (2f * (x + 0.5f) / size) - 1f;
        float v = (2f * (y + 0.5f) / size) - 1f;
        // warp texel centers in the proximity of the edges
        float a = size * size / FastMath.pow(Math.max(size - 1f, 1f), 3f);
        faceDirection(face, a * u * u * u + u, a * v * v * v + v, store);
        float inv = 1f / size;
        return areaElement(u - inv, v - inv) - areaElement(u - inv, v + inv)
                - areaElement(u + inv, v - inv) + areaElement(u + inv, v + inv);
    }

    /**
     * Computes the normalized direction through face coordinates ({@code u}, {@code v}), from -1
     * to 1, of {@code face}. From <a href="https://github.com/castano/nvidia-texture-tools/blob/master/src/nvtt/CubeSurface.cpp#L101">NVTT</a>.
     */
    static Vector3f faceDirection(int face, float u, float v, Vector3f store) {
        switch (face) {
            case 0: store.set(1f, -v, -u); break;
            case 1: store.set(-1f, -v, u); break;
            case 2: store.set(u, 1f, v); break;
            case 3: store.set(u, -1f, -v); break;
            case 4: store.set(u, -v, 1f); break;
            case 5: store.set(-u, -v, -1f); break;
            default: throw new IllegalArgumentException("Cube face " + face + " is not in [0, 6).");
        }
        return store.normalizeLocal();
    }

    private static float areaElement(float x, float y) {
        return (float) Math.atan2(x * y, Math.sqrt(x * x + y * y + 1));
    }

}
