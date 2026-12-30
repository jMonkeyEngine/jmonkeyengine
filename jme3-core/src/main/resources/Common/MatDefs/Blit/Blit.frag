#if defined(GL_ES) && __VERSION__ < 300
    precision mediump float;
#else
#import "Common/ShaderLib/GLSLCompat.glsllib"
#endif

#ifdef RESOLVE_MS
    #define BLIT_TEXTURE sampler2DMS
#else
    #define BLIT_TEXTURE sampler2D
#endif

uniform BLIT_TEXTURE m_Texture;
#ifdef COPY_DEPTH
    uniform BLIT_TEXTURE m_DepthTexture;
#endif
varying vec2 texCoord;

#ifdef BLIT_SRGB
vec3 linearToSrgb(vec3 color) {
    vec3 linear = max(color, vec3(0.0));
    vec3 encodedLow = linear * 12.92;
    vec3 encodedHigh = 1.055 * pow(linear, vec3(1.0 / 2.4)) - 0.055;
    return mix(encodedLow, encodedHigh, step(vec3(0.0031308), linear));
}
#endif

void main() {
    #ifdef RESOLVE_MS
        ivec2 pixel = ivec2(texCoord * vec2(textureSize(m_Texture)));
        vec4 color = vec4(0.0);
        for (int i = 0; i < RESOLVE_MS; i++) {
            color += texelFetch(m_Texture, pixel, i);
        }
        color /= float(RESOLVE_MS);
    #else
        vec4 color = texture2D(m_Texture, texCoord);
    #endif

    #ifdef BLIT_SRGB
        color.rgb = linearToSrgb(color.rgb);
    #endif
    gl_FragColor = color;

    #ifdef COPY_DEPTH
        #ifdef RESOLVE_MS
            gl_FragDepth = texelFetch(m_DepthTexture, pixel, 0).r;
        #else
            gl_FragDepth = texture2D(m_DepthTexture, texCoord).r;
        #endif
    #endif
}
