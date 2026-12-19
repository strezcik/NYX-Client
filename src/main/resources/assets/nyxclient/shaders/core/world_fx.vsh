#version 330
#extension GL_ARB_separate_shader_objects : require
#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position; // from the camera
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 3) in vec2 UV3;
layout(location = 4) in float LineWidth;

layout(location = 0) out vec4 vertexColor;
layout(location = 1) out vec2 uv;
layout(location = 2) flat out vec2 data;
layout(location = 3) flat out float extra;
layout(location = 4) out vec3 view;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    vertexColor = Color;
    uv = UV0;
    data = UV3;
    extra = LineWidth;
    view = Position;
}
