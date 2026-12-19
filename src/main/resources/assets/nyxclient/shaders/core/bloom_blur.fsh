#version 330
#extension GL_ARB_separate_shader_objects : require
#include <minecraft:dynamictransforms.glsl>

// ModelOffset.xy: one step, in texture coordinates.
uniform sampler2D Sampler0;

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

void main() {
    vec3 sum = vec3(0.0);
    float weight = 0.0;
    for (int i = -5; i <= 5; i++) {
        float w = exp(-float(i * i) / 9.0);
        sum += texture(Sampler0, texCoord + ModelOffset.xy * float(i)).rgb * w;
        weight += w;
    }
    fragColor = vec4(sum / weight, 1.0);
}
