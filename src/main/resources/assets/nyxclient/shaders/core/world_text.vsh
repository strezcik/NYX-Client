#version 330
#extension GL_ARB_separate_shader_objects : require

#ifndef IS_SEE_THROUGH
#include <minecraft:fog.glsl>
#include <minecraft:sample_lightmap.glsl>
#endif
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
#ifndef IS_SEE_THROUGH
layout(location = 3) in ivec2 UV2;
uniform sampler2D Sampler2;
layout(location = 0) out vec2 fogDistance;
#endif
layout(location = 2) out vec4 vertexColor;
layout(location = 3) out vec2 texCoord;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    vertexColor = Color;
#ifndef IS_SEE_THROUGH
    fogDistance = vec2(fog_spherical_distance(Position), fog_cylindrical_distance(Position));
    vertexColor *= sample_lightmap(Sampler2, UV2);
#endif
    texCoord = UV0;
}
