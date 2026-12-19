#version 330
#extension GL_ARB_separate_shader_objects : require

// Nyx's distance-field letters (see sdf_text.fsh) with the world's light and fog.
#ifndef IS_SEE_THROUGH
#include <minecraft:fog.glsl>
#endif
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:oit.glsl>

uniform sampler2D Sampler0;

#ifndef IS_SEE_THROUGH
layout(location = 0) in vec2 fogDistance;
#endif
layout(location = 2) in vec4 vertexColor;
layout(location = 3) in vec2 texCoord;

#ifndef OIT_ALPHA_ONLY
layout(location = 0) out vec4 fragColor;
#endif

void main() {
    float d = texture(Sampler0, texCoord).r;
    vec2 t = texCoord * ATLAS;
    vec2 dx = dFdx(t), dy = dFdy(t);
    float texelsPerPixel = max(sqrt(0.5 * (dot(dx, dx) + dot(dy, dy))), 1e-4);
    float px = (d - 128.0 / 255.0) * 255.0 / (128.0 / SPREAD) / texelsPerPixel;
    vec4 color = vec4(vertexColor.rgb, vertexColor.a * clamp(px + 0.5, 0.0, 1.0)) * ColorModulator;
    if (color.a < 0.1) {
        discard;
    }
#ifdef OIT_ALPHA_ONLY
    executeAlphaOnlyPhase(gl_FragCoord.z, color.a);
#else
    vec4 fog = vec4(0.0);
#ifndef IS_SEE_THROUGH
    fog = FogColor;
#endif
#ifdef OIT_ACCUMULATE
    color = sampleColorForAccumulation(color);
    fog.rgb *= color.a;
#endif
#ifndef IS_SEE_THROUGH
    color = apply_fog(color, fogDistance.x, fogDistance.y, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, fog);
#endif
    fragColor = color;
#endif
}
