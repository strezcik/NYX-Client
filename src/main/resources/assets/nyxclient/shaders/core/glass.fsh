#version 330
#extension GL_ARB_separate_shader_objects : require

layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    mat4 TextureMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
};

#if defined(BACKDROP) || defined(IMAGE) || defined(MAP)
uniform sampler2D Sampler0;
#endif

layout(location = 0) in vec4 vertexColor;
layout(location = 1) in vec2 localPos;
layout(location = 2) flat in vec2 halfSize;
layout(location = 3) flat in float radius;
layout(location = 4) in vec2 screenUv;

layout(location = 0) out vec4 fragColor;

float roundedBox(vec2 p, vec2 b, float r) {
    vec2 q = abs(p) - b + r;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

void main() {
#if defined(GLOW)
    // Glow packs its softness above the corner radius: radius + soft * 1024.
    float soft = floor(radius / 1024.0);
    float r = radius - soft * 1024.0;
    float t = clamp(roundedBox(localPos, halfSize, r) / max(soft, 1.0), 0.0, 1.0);
    // Dither by under one 8-bit step so wide, faint gradients don't show rings.
    float n = fract(sin(dot(gl_FragCoord.xy, vec2(12.9898, 78.233))) * 43758.5453) - 0.5;
    vec4 color = vec4(vertexColor.rgb, vertexColor.a * (1.0 - t) * (1.0 - t) + n / 255.0);
#elif defined(EDGE)
    // The radius is how far the color reaches in.
    float t = clamp(1.0 + roundedBox(localPos, halfSize, radius) / radius, 0.0, 1.0);
    float n = fract(sin(dot(gl_FragCoord.xy, vec2(12.9898, 78.233))) * 43758.5453) - 0.5;
    vec4 color = vec4(vertexColor.rgb, min(vertexColor.a * t * t * (0.55 + 0.45 * t), vertexColor.a) + n / 255.0);
#elif defined(RING)
    // The radius is the line's width here.
    float d = abs(length(localPos) - halfSize.x + radius * 0.5) - radius * 0.5;
    float px = max(fwidth(length(localPos)), 1e-4);
    vec4 color = vec4(vertexColor.rgb, vertexColor.a * (1.0 - smoothstep(-0.5 * px, 0.5 * px, d)));
#else
    float d = roundedBox(localPos, halfSize, radius);
    // One screen pixel in GUI units, so edges stay crisp at every GUI scale.
    float px = max(fwidth(d), 1e-4);
    float inside = 1.0 - smoothstep(-0.5 * px, 0.5 * px, d);

#if defined(BACKDROP)
    // Sharp world outside the shape, fading from sharp to blurred inside it (vertex alpha).
    float a = mix(1.0, vertexColor.a, inside);
    vec4 color = vec4(texture(Sampler0, screenUv).rgb, a);
#elif defined(IMAGE)
    // The whole texture fills the shape; vertex colour tints it and fades it.
    vec2 texUv = localPos / (2.0 * halfSize) + 0.5;
    vec4 tex = texture(Sampler0, texUv);
    vec4 color = vec4(tex.rgb * vertexColor.rgb, tex.a * vertexColor.a * inside);
#elif defined(MAP)
    // A window into a 128-block map: red and green move it by -4 to 4 blocks, blue is how much of it shows.
    vec2 center = 0.5 + (vertexColor.rg * 8.0 - 4.0) / 128.0;
    vec4 tex = texture(Sampler0, center + localPos / halfSize * 0.5 * vertexColor.b);
    vec4 color = vec4(tex.rgb, tex.a * vertexColor.a * inside);
#elif defined(STROKE)
    float innerEdge = 1.0 - smoothstep(-0.5 * px, 0.5 * px, d + px);
    // Brighter along the top edge: reads as light catching glass.
    float light = mix(1.0, 0.35, clamp(localPos.y / halfSize.y * 0.5 + 0.5, 0.0, 1.0));
    vec4 color = vec4(vertexColor.rgb, vertexColor.a * (inside - innerEdge) * light);
#else
    vec4 color = vec4(vertexColor.rgb, vertexColor.a * inside);
#endif
#endif

    if (color.a <= 0.0) {
        discard;
    }
    fragColor = color * ColorModulator;
}
