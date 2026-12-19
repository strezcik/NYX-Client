#version 330
#extension GL_ARB_separate_shader_objects : require
#include <minecraft:dynamictransforms.glsl>

// ColorModulator: brightness, stars, moon, what lives in it (1 aurora, 2 eclipse, 3 black hole, 4 planet, 5 liquid, 6 contours). ModelOffset.x: seconds. TextureMat[0].x: shooting stars.
uniform sampler2D Sampler0;

layout(location = 0) in vec3 direction;
layout(location = 0) out vec4 fragColor;

const float PI = 3.14159265;

float hash(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}

float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p), u = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(vec3(i, 1.0)), hash(vec3(i + vec2(1, 0), 1.0)), u.x), mix(hash(vec3(i + vec2(0, 1), 1.0)), hash(vec3(i + 1.0, 1.0)), u.x), u.y);
}

// One star at most per cell of a grid on a cube around the player.
float stars(vec3 d, float cells, float density, float time) {
    vec3 a = abs(d);
    float face = a.x > a.y && a.x > a.z ? (d.x > 0.0 ? 0.0 : 1.0) : a.y > a.z ? (d.y > 0.0 ? 2.0 : 3.0) : (d.z > 0.0 ? 4.0 : 5.0);
    vec2 p = (face < 2.0 ? d.yz / a.x : face < 4.0 ? d.xz / a.y : d.xy / a.z) * cells;
    vec3 cell = vec3(floor(p), face + cells);
    float h = hash(cell);
    if (h > density) return 0.0;
    vec2 at = vec2(hash(cell + 7.1), hash(cell + 13.7)) * 0.7 + 0.15;
    float size = mix(0.0009, 0.0019, pow(hash(cell + 3.3), 4.0)) * cells;
    float r = length(fract(p) - at) / size;
    float twinkle = 0.7 + 0.3 * sin(time * (0.8 + 3.0 * hash(cell + 5.9)) + h * 400.0);
    return (exp(-r * r) + 0.08 * exp(-r)) * twinkle * (0.35 + 0.65 * hash(cell + 1.9));
}

vec3 aurora(vec3 d, float time) {
    if (d.y < 0.02) return vec3(0.0);
    float a = atan(d.z, d.x);
    vec3 sum = vec3(0.0);
    for (int i = 0; i < 3; i++) {
        float k = float(i);
        float base = 0.16 + 0.12 * k + 0.07 * sin(a * 2.0 + time * 0.05 + k * 2.1) + 0.035 * sin(a * 5.0 - time * 0.08 + k * 4.0) + 0.012 * sin(a * 13.0 + time * 0.2 + k);
        float h = d.y - base;
        float rays = 0.6 + 0.25 * sin(a * 47.0 + sin(a * 9.0 + time * 0.3) * 4.0 + k * 9.0) + 0.15 * sin(a * 111.0 - time * 0.7);
        float curtain = smoothstep(-0.012, 0.02, h) * exp(-max(h, 0.0) * (7.0 + 3.0 * k)) * rays;
        curtain *= 0.35 + 0.65 * smoothstep(-0.6, 0.8, sin(a * 1.0 + k * 2.4 + time * 0.03));
        sum += curtain * vec3(0.62, 0.63, 0.66) * (0.75 - 0.18 * k);
    }
    return sum;
}

float fbm(vec2 p) {
    float v = 0.0, a = 0.5;
    for (int i = 0; i < 5; i++) {
        v += a * noise(p);
        p = mat2(1.6, 1.2, -1.2, 1.6) * p + 7.3;
        a *= 0.5;
    }
    return v;
}

// A bright streak every few seconds, each time somewhere else.
float meteor(vec3 d, float time) {
    float k = floor(time / 4.5), f = fract(time / 4.5) * 4.5;
    if (f > 1.1) return 0.0;
    vec3 from = normalize(vec3(hash(vec3(k, 1.0, 2.0)) - 0.5, 0.25 + 0.5 * hash(vec3(k, 3.0, 4.0)), hash(vec3(k, 5.0, 6.0)) - 0.5));
    vec3 way = normalize(cross(from, vec3(hash(vec3(k, 7.0, 8.0)) - 0.5, 0.15, hash(vec3(k, 9.0, 1.0)) - 0.5)));
    way *= way.y > 0.0 ? -1.0 : 1.0;
    vec3 gap = d - normalize(from + way * f * 0.8);
    float along = -dot(gap, way), across = length(gap + way * along);
    return exp(-pow(across / 0.0011, 2.0)) * step(0.0, along) * exp(-along * 14.0) * smoothstep(0.0, 0.12, f) * smoothstep(1.1, 0.6, f);
}

// c: the sky so far; a: how much of it the thing covers. p is measured in its own radius.
vec3 eclipse(vec3 c, vec2 p, float time, out float a) {
    float r = length(p);
    vec2 way = p / max(r, 0.001);
    float edge = fwidth(r) + 0.004;
    a = 1.0 - smoothstep(1.0 - edge, 1.0 + edge, r);
    float out_ = max(r - 1.0, 0.0);
    float wisps = fbm(way * 2.2 + vec2(time * 0.012, 4.0)) * 0.65 + 0.35 * fbm(way * 7.0 + vec2(3.0, out_ * 0.6 - time * 0.03));
    float corona = exp(-out_ * 1.15) * pow(smoothstep(0.2, 0.75, wisps), 1.4) + 0.55 * exp(-out_ * 4.5) + 1.2 * exp(-out_ * 28.0);
    float spark = exp(-length(p - vec2(0.72, 0.69)) * 9.0) * 1.3;
    c += (1.0 - a) * (corona * 0.95 + spark);
    return c * (1.0 - a) + a * vec3(0.004) + a * spark * 0.4;
}

vec3 blackHole(vec3 c, vec2 p, float time, out float a) {
    float r = length(p);
    vec2 q = mat2(0.92, 0.39, -0.39, 0.92) * p;
    vec2 flat_ = vec2(q.x, q.y / 0.2);
    float d = length(flat_), turn = atan(flat_.y, flat_.x) + time * 0.9 / sqrt(max(d, 1.0));
    vec2 w = vec2(cos(turn), sin(turn));
    float swirl = fbm(w * 1.7 + d * 1.3) * 0.6 + 0.6 * fbm(vec2(d * 5.0, 2.0) + w * 0.7);
    float disk = smoothstep(1.55, 2.1, d) * smoothstep(5.2, 2.4, d) * (0.2 + 1.5 * swirl * swirl) * (1.0 - 0.42 * q.x / 4.0) * 1.25;
    // The far side of the disk, its light bent up and around.
    float halo = exp(-pow((r - 1.5) / 0.2, 2.0)) * (0.35 + 0.9 * swirl) * 0.85 + exp(-pow((r - 1.16) / 0.035, 2.0));
    float edge = fwidth(r) + 0.004, hole = 1.0 - smoothstep(1.1 - edge, 1.1 + edge, r);
    float front = q.y < 0.0 ? 1.0 : 1.0 - hole;
    a = max(hole, clamp(max(disk, halo), 0.0, 1.0));
    float light = max(disk * front, halo * (1.0 - hole)) + 0.1 * exp(-max(r - 1.1, 0.0) * 0.9) * (1.0 - hole);
    return c * (1.0 - a) + light;
}

vec3 planet(vec3 c, vec2 p, float time, out float a) {
    vec3 sun = normalize(vec3(-0.8, 0.35, 0.25));
    float r = length(p), edge = fwidth(r) + 0.003, body = 1.0 - smoothstep(1.0 - edge, 1.0 + edge, r);
    vec2 q = mat2(0.94, 0.34, -0.34, 0.94) * p;
    vec3 n = vec3(q, sqrt(max(0.0, 1.0 - dot(q, q))));
    float tall = n.y * 0.95 - n.z * 0.3, bands = fbm(vec2(tall * 7.0 + 0.5 * fbm(vec2(n.x * 2.0 + time * 0.01, tall * 5.0)), 3.0));
    float light = smoothstep(-0.12, 0.75, dot(vec3(p, n.z), sun));
    vec3 ball = vec3(0.1 + 0.85 * smoothstep(0.2, 0.75, bands)) * light + 0.25 * pow(1.0 - n.z, 4.0) * light;
    float d = length(vec2(q.x, q.y / 0.26));
    float gaps = 0.35 + 0.75 * noise(vec2(d * 16.0, 1.0)) * (0.6 + 0.4 * noise(vec2(d * 60.0, 5.0)));
    float ring = smoothstep(1.32, 1.4, d) * smoothstep(2.45, 2.3, d) * (1.0 - 0.85 * smoothstep(0.05, 0.02, abs(d - 1.98))) * gaps;
    // The planet's shadow falls across the part behind it.
    float shade = q.y > 0.0 ? 1.0 - 0.9 * (1.0 - smoothstep(0.85, 1.05, length(p - vec2(0.55, -0.1)))) : 1.0;
    float front = q.y < 0.0 ? 1.0 : 1.0 - body;
    a = max(body, ring * front);
    c = mix(c, ball, body);
    return mix(c, vec3(0.82) * shade, ring * front);
}

float noise3(vec3 p) {
    vec3 i = floor(p), f = fract(p), u = f * f * (3.0 - 2.0 * f);
    vec4 low = vec4(hash(i), hash(i + vec3(1, 0, 0)), hash(i + vec3(0, 1, 0)), hash(i + vec3(1, 1, 0)));
    vec4 high = vec4(hash(i + vec3(0, 0, 1)), hash(i + vec3(1, 0, 1)), hash(i + vec3(0, 1, 1)), hash(i + 1.0));
    vec4 z = mix(low, high, u.z);
    vec2 y = mix(z.xy, z.zw, u.y);
    return mix(y.x, y.y, u.x);
}

float fbm3(vec3 p) {
    float v = 0.0, a = 0.571;
    for (int i = 0; i < 3; i++) {
        v += a * noise3(p);
        p = vec3(p.x * 1.6 + p.z * 1.2 + 17.3, p.y * 2.03 + 9.7, p.z * 1.6 - p.x * 1.2 + 5.1);
        a *= 0.5;
    }
    return v;
}

// Folds of molten metal: bright crests, black hollows.
vec3 liquid(vec3 d, float time) {
    vec3 p = d * 2.1 + 40.0;
    float w = fbm3(p + vec3(0.0, time * 0.012, time * 0.008));
    float n = fbm3(p * 0.9 + vec3(w * 2.6, 7.0 - w * 1.6, time * 0.01));
    float s = sin(n * 27.0 + time * 0.12) * 0.5 + 0.5;
    return vec3(pow(s, 6.0) * 0.66 + 0.09 * s + 0.16 * pow(1.0 - s, 16.0));
}

// The lines of a map whose hills slowly shift; every fourth is brighter.
vec3 contours(vec3 d, float time) {
    float h = fbm3(d * 1.9 + vec3(40.0, 40.0 + time * 0.006, 40.0)) * 26.0;
    float line = abs(fract(h + 0.5) - 0.5) / max(fwidth(h), 0.0001);
    float main_ = mod(floor(h + 0.5), 4.0) < 0.5 ? 1.0 : 0.0;
    return vec3(0.018 + 0.03 * fract(h * 0.25) + (1.0 - smoothstep(0.5 + 0.5 * main_, 1.5 + 0.7 * main_, line)) * mix(0.24, 0.78, main_));
}

void main() {
    vec3 d = normalize(direction);
    float time = ModelOffset.x;
    int live = int(ColorModulator.w + 0.5);
    vec3 m = normalize(vec3(-0.45, 0.55, 0.7)), right = normalize(cross(vec3(0.0, 1.0, 0.0), m)), top = cross(m, right);
    float near = dot(d, m);
    vec2 at = near > 0.2 ? vec2(dot(d, right), dot(d, top)) : vec2(9.0);
    if (live == 3 && near > 0.2) {
        // Its pull bends everything behind it outwards.
        vec2 p = at / 0.07;
        float bend = clamp(1.6 / max(dot(p, p), 0.3), 0.0, 1.6) * smoothstep(0.2, 0.6, near);
        d = normalize(d - (right * at.x + top * at.y) * bend);
    }
    vec3 c = texture(Sampler0, vec2(atan(d.z, d.x) / (2.0 * PI), acos(clamp(d.y, -1.0, 1.0)) / PI)).rgb;
    // Stars and moon fade in a bright sky and near the horizon.
    float dark = 1.0 - smoothstep(0.12, 0.5, dot(c, vec3(0.3, 0.59, 0.11)));
    float up = smoothstep(0.0, 0.18, d.y) * dark;
    if (live == 1) c += aurora(d, time);
    if (live >= 5) {
        vec3 whole = live == 5 ? liquid(d, time) : contours(d, time);
        c = mix(c, whole, smoothstep(-0.05, 0.16, d.y));
        up = 0.0;
    }

    float gap = acos(clamp(dot(d, m), -1.0, 1.0)), radius = 0.075;
    float covered = 0.0;
    if (live < 2 && ColorModulator.z > 0.5 && gap < 0.5) {
        c += vec3(0.16) * exp(-gap * 11.0) * up;
        float edge = fwidth(gap) + 0.0004;
        covered = (1.0 - smoothstep(radius - edge, radius + edge, gap)) * up;
        if (covered > 0.0) {
            vec2 p = vec2(dot(d, right), dot(d, top)) / radius;
            vec3 n = vec3(p, sqrt(max(0.0, 1.0 - dot(p, p))));
            float light = smoothstep(-0.05, 0.35, dot(n, normalize(vec3(-0.75, 0.35, 0.35))));
            float spots = 0.6 * noise(p * 1.7 + 3.0) + 0.28 * noise(p * 4.3 + 9.0) + 0.12 * noise(p * 11.0);
            c = mix(c, c * 0.55 + vec3(0.95) * light * (1.0 - 0.38 * smoothstep(0.42, 0.68, spots)), covered);
        }
    }
    float amount = ColorModulator.y;
    if (amount > 0.0 && up > 0.0) {
        float s = stars(d, 46.0, 0.28 * amount, time) + 0.6 * stars(d, 110.0, 0.3 * amount, time);
        c += s * up * (1.0 - covered);
    }
    if (live >= 2 && live < 5 && near > 0.2) {
        float a;
        if (live == 2) c = eclipse(c, at / 0.11, time, a);
        else if (live == 3) c = blackHole(c, at / 0.07, time, a);
        else c = planet(c, at / 0.17, time, a);
    }
    if (TextureMat[0].x > 0.5) c += meteor(d, time) * up;
    // A touch of noise hides the steps in long soft gradients.
    c += (fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715)))) - 0.5) / 255.0;
    fragColor = vec4(c * ColorModulator.x, 1.0);
}
