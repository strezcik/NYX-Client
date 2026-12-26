#version 330
#extension GL_ARB_separate_shader_objects : require
#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>

layout(location = 0) in vec4 vertexColor;
layout(location = 1) in vec2 uv;
layout(location = 2) flat in vec2 data;
layout(location = 3) flat in float extra;
layout(location = 4) in vec3 view;
layout(location = 0) out vec4 fragColor;
#ifdef LETTER
uniform sampler2D Sampler0;
#endif

float hash(vec2 p) {
    p = fract(p * vec2(0.1031, 0.1030));
    p += dot(p, p.yx + 33.33);
    return fract((p.x + p.y) * p.x);
}

float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1, 0)), f.x), mix(hash(i + vec2(0, 1)), hash(i + vec2(1, 1)), f.x), f.y);
}

#ifdef PUDDLE
// Rings of single drops: every cell has one at a time, somewhere else each round.
vec2 drops(vec2 p, float time) {
    vec2 cell = floor(p), slope = vec2(0.0);
    for (int x = -1; x <= 1; x++) {
        for (int y = -1; y <= 1; y++) {
            vec2 c = cell + vec2(x, y);
            float t = time * 1.3 + hash(c + 7.0) * 8.0, turn = floor(t);
            t -= turn;
            vec2 d = p - c - 0.2 - 0.6 * vec2(hash(c + turn * 1.7), hash(c + turn * 2.3 + 31.0));
            float l = length(d), wave = l - t * 0.9;
            slope += d / max(l, 0.001) * sin(wave * 34.0) * exp(-wave * wave * 90.0) * (1.0 - t) * (1.0 - t);
        }
    }
    return slope;
}
#endif

void main() {
    vec4 color = vertexColor;
#ifdef PUDDLE
    // uv: place in the world, data: time and how much is covered, extra: strength of the rings.
    float n = noise(uv * 0.42) * 0.62 + noise(uv * 1.1 + 40.0) * 0.28 + noise(uv * 3.1) * 0.1;
    float at = 1.0 - data.y, water = smoothstep(at, at + 0.05, n), wet = smoothstep(at - 0.12, at + 0.02, n);
    if (wet <= 0.004) discard;
    float far = length(view);
    vec2 slope = far < 22.0 ? drops(uv * 1.5, data.x) * extra * (1.0 - smoothstep(10.0, 22.0, far)) : vec2(0.0);
    vec3 normal = normalize(vec3(slope.x * 0.5, 1.0, slope.y * 0.5)), eye = view / far, back = reflect(eye, normal);
    float fresnel = 0.2 + 0.75 * pow(1.0 - clamp(-dot(eye, normal), 0.0, 1.0), 3.0);
    // A little darker towards the top of the sky, and bright rims where a ring turns to the light.
    vec3 sky = color.rgb * (1.08 - 0.35 * clamp(back.y, 0.0, 1.0)) + color.rgb * max(0.0, slope.x + slope.y) * 0.55;
    float shine = water * clamp(fresnel + length(slope) * 0.22, 0.0, 1.0), dark = wet * 0.34 + water * 0.1;
    float alpha = shine + dark * (1.0 - shine);
    color = vec4(sky * shine / max(alpha, 0.001), alpha * color.a);
#endif
#ifdef RING
    // uv: blocks from the middle, data: radius and thickness, extra: 0 ring, 1 two rings, 2 ripple.
    float l = length(uv), d = (l - data.x) / data.y;
    float a = exp(-d * d * 4.0) + 0.35 * exp(-d * d * 0.35);
    if (extra > 0.5) {
        float d2 = (l - data.x * 0.62) / (data.y * 0.7);
        a += 0.55 * exp(-d2 * d2 * 4.0) + 0.2 * exp(-d2 * d2 * 0.4);
    }
    if (extra > 1.5) a += 0.28 * smoothstep(data.x, 0.0, l) * (0.5 + 0.5 * sin(l * 26.0 - data.x * 30.0));
    if (a < 0.01) discard;
    color.a *= min(1.0, a);
#endif
#ifdef WALL
    // uv: turns around and height, data: time and streaks.
    float up = 1.0 - uv.y, streak = 0.55 + 0.45 * noise(vec2(uv.x * data.y, uv.y * 1.4 - data.x * 1.6));
    color.a *= min(1.0, up * up * streak + exp(-uv.y * 26.0) * 0.8);
#endif
#ifdef MOTE
    float l = length(uv);
    float a = exp(-l * l * 26.0) + 0.28 * extra * max(0.0, 1.0 - l) * max(0.0, 1.0 - l);
    if (a < 0.01) discard;
    color.a *= min(1.0, a);
#endif
#ifdef TRAIL
    // uv.y: -1 to 1 across the line.
    float y = abs(uv.y);
    color.a *= exp(-y * y * 14.0) * 0.8 + 0.32 * (1.0 - y) * (1.0 - y);
    if (color.a < 0.004) discard;
#endif
#ifdef PLATE
    // uv: blocks from the middle, data: half its side and the radius of the corners, extra: how filled it is.
    vec2 q = abs(uv) - data.x + data.y;
    float d = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - data.y, pixel = max(length(fwidth(uv)) * 0.7, 0.0001);
    float wide = max(0.1, pixel), rim = 1.0 - smoothstep(wide, wide + pixel, abs(d + wide));
    color.a *= (1.0 - smoothstep(-pixel, 0.0, d)) * max(rim * 0.95, extra * (0.55 + 0.9 * exp(d * 0.8)));
    if (color.a < 0.004) discard;
#endif
#ifdef BLOCKS
    // uv: blocks from a corner, data: size of the side.
    vec2 pixel = max(fwidth(uv), vec2(0.0001)), edge = min(uv, data - uv) / pixel;
    color.a *= mix(0.4, 1.6, 1.0 - smoothstep(0.7, 1.7, min(edge.x, edge.y)));
#endif
#ifdef HAZE
    float far = 1.0 - min(1.0, length(uv));
    color.a *= far * far * (3.0 - 2.0 * far);
#endif
#ifdef LETTER
    // data: how blurred, how much light around it. The distance to the edge is in texels.
    vec2 dx = dFdx(uv) * ATLAS, dy = dFdy(uv) * ATLAS;
    float edge = (texture(Sampler0, uv).r - 128.0 / 255.0) * 255.0 / (128.0 / SPREAD), pixel = max(sqrt(0.5 * (dot(dx, dx) + dot(dy, dy))), 0.0001);
    float halo = clamp((edge + SPREAD) / SPREAD, 0.0, 1.0);
    color.a *= max(clamp(edge / (2.0 * max(data.x * SPREAD * 0.9, 0.5 * pixel)) + 0.5, 0.0, 1.0), data.y * 0.45 * halo * halo);
    if (color.a < 0.004) discard;
#endif
#if !defined(HAZE) && !defined(LETTER)
    color.a *= 1.0 - total_fog_value(fog_spherical_distance(view), fog_cylindrical_distance(view), FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd);
#endif
    fragColor = color * ColorModulator;
}
