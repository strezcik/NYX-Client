#version 330
#extension GL_ARB_separate_shader_objects : require
#include <minecraft:dynamictransforms.glsl>

// The hand's shape, read from the depth it left behind; four looks per small pixel keep the edge soft.
uniform sampler2D Sampler0;

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

void main() {
    vec2 px = 1.0 / vec2(textureSize(Sampler0, 0));
    float a = 0.0;
    for (int i = 0; i < 4; i++) a += step(1e-7, texture(Sampler0, texCoord + px * vec2(float(i & 1) * 2.0 - 1.0, float(i >> 1) * 2.0 - 1.0)).r);
    fragColor = vec4(a * 0.25);
}
