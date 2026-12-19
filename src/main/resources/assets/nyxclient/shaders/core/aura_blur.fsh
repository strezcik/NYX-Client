#version 330
#extension GL_ARB_separate_shader_objects : require
#include <minecraft:dynamictransforms.glsl>

// ModelOffset.xy: one step, in texture coordinates.
uniform sampler2D Sampler0;

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

void main() {
    float sum = 0.0, weight = 0.0;
    for (int i = -8; i <= 8; i++) {
        float w = exp(-float(i * i) / 24.0);
        sum += texture(Sampler0, texCoord + ModelOffset.xy * float(i)).r * w;
        weight += w;
    }
    fragColor = vec4(sum / weight);
}
