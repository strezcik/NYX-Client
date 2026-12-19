#version 330
#extension GL_ARB_separate_shader_objects : require
#include <minecraft:dynamictransforms.glsl>

// Close glow and wide glow; ModelOffset.xy: how much of each.
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

void main() {
    fragColor = vec4(texture(Sampler0, texCoord).rgb * ModelOffset.x + texture(Sampler1, texCoord).rgb * ModelOffset.y, 0.0);
}
