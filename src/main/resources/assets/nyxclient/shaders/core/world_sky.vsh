#version 330
#extension GL_ARB_separate_shader_objects : require
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;
layout(location = 0) out vec3 direction;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    float c = cos(ModelOffset.y), s = sin(ModelOffset.y);
    direction = vec3(c * Position.x - s * Position.z, Position.y, s * Position.x + c * Position.z);
}
