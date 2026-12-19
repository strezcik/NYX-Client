#version 330
#extension GL_ARB_separate_shader_objects : require
#include <minecraft:dynamictransforms.glsl>

// ModelOffset.xy: one pixel of the frame, z: how bright something has to be.
uniform sampler2D Sampler0;

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

void main() {
    vec3 sum = vec3(0.0);
    float weight = 0.0;
    for (int i = 0; i < 4; i++) {
        vec3 c = texture(Sampler0, texCoord + ModelOffset.xy * (vec2(i & 1, i >> 1) * 2.0 - 1.0)).rgb;
        float light = max(c.r, max(c.g, c.b));
        // Single bright pixels would flicker otherwise.
        float w = 1.0 / (1.0 + light * 2.0);
        sum += c * smoothstep(ModelOffset.z - 0.1, min(1.0, ModelOffset.z + 0.12), light) * w;
        weight += w;
    }
    fragColor = vec4(sum / weight, 1.0);
}
