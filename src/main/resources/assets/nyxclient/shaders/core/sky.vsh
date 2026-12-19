#version 330
#extension GL_ARB_separate_shader_objects : require

layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    mat4 TextureMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
};
layout(std140) uniform Projection {
    mat4 ProjMat;
};

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;      // rg: mouse 0..1, b: unused, a: fade
layout(location = 2) in vec2 UV0;        // 0..1 across the screen
layout(location = 3) in vec2 UV3;        // x: seconds, y: width / height
layout(location = 4) in float LineWidth; // shooting-star seed offset

layout(location = 0) out vec4 params;
layout(location = 1) out vec2 uv;
layout(location = 2) flat out vec2 timeAspect;
layout(location = 3) flat out float seed;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    params = Color;
    uv = UV0;
    timeAspect = UV3;
    seed = LineWidth;
}
