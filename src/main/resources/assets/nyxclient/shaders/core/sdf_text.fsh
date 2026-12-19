#version 330
#extension GL_ARB_separate_shader_objects : require

layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    mat4 TextureMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
};

uniform sampler2D Sampler0;

layout(location = 0) in vec4 vertexColor;
layout(location = 1) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

void main() {
    // Stored distance: 0.5 on the outline, +-0.5 at SPREAD baked pixels in/out.
    float d = texture(Sampler0, texCoord).r;
    vec2 t = texCoord * ATLAS;
    vec2 dx = dFdx(t), dy = dFdy(t);
    float texelsPerPixel = max(sqrt(0.5 * (dot(dx, dx) + dot(dy, dy))), 1e-4);
    // Signed distance to the outline in screen pixels, then a one-pixel coverage ramp.
    float px = (d - 128.0 / 255.0) * 255.0 / (128.0 / SPREAD) / texelsPerPixel;
    float coverage = clamp(px + 0.5, 0.0, 1.0);
    vec4 color = vec4(vertexColor.rgb, vertexColor.a * coverage);
    if (color.a <= 0.0) {
        discard;
    }
    fragColor = color * ColorModulator;
}
