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
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;       // position relative to the shape's centre
layout(location = 3) in vec2 UV3;       // half size of the shape
layout(location = 4) in float LineWidth; // corner radius

layout(location = 0) out vec4 vertexColor;
layout(location = 1) out vec2 localPos;
layout(location = 2) flat out vec2 halfSize;
layout(location = 3) flat out float radius;
layout(location = 4) out vec2 screenUv;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    vertexColor = Color;
    localPos = UV0;
    halfSize = UV3;
    radius = LineWidth;
    // Same convention as vanilla's screenquad: uv (0,0) is the bottom-left of the main target.
    screenUv = gl_Position.xy / gl_Position.w * 0.5 + 0.5;
}
