#version 330
#extension GL_ARB_separate_shader_objects : require

layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    mat4 TextureMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
};

layout(location = 0) in vec4 params;
layout(location = 1) in vec2 uv;
layout(location = 2) flat in vec2 timeAspect;
layout(location = 3) flat in float seed;

layout(location = 0) out vec4 fragColor;

// Nyx's night: drifting fog, three depths of stars that follow the mouse, a rare
// shooting star, vignette and film grain. Monochrome on purpose.

float hash(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1, 0)), u.x), mix(hash(i + vec2(0, 1)), hash(i + vec2(1, 1)), u.x), u.y);
}

float fbm(vec2 p) {
    float v = 0.0, a = 0.5;
    mat2 r = mat2(0.8, -0.6, 0.6, 0.8);
    for (int i = 0; i < 5; i++) {
        v += a * noise(p);
        p = r * p * 2.03 + 11.7;
        a *= 0.5;
    }
    return v;
}

float stars(vec2 p, float density, float size, float t) {
    vec2 cell = floor(p), f = fract(p) - 0.5;
    float h = hash(cell);
    if (h > density) return 0.0;
    vec2 off = vec2(hash(cell + 7.1), hash(cell + 3.3)) - 0.5;
    float d = length(f - off * 0.7);
    float twinkle = 0.55 + 0.45 * sin(t * (0.6 + h * 2.4) + h * 40.0);
    return smoothstep(size, 0.0, d) * twinkle * (0.4 + 0.6 * hash(cell + 1.9));
}

void main() {
    float t = timeAspect.x;
    float aspect = timeAspect.y;
    vec2 mouse = params.rg - 0.5;
    vec2 p = vec2(uv.x * aspect, uv.y);

    // Base: near black, a touch lighter towards the top right.
    float base = mix(0.018, 0.034, smoothstep(1.4, 0.0, length(p - vec2(aspect * 0.78, 0.05))));

    // Fog: warped fbm drifting slowly sideways, brightest in a soft band.
    vec2 q = p * 1.6 + vec2(t * 0.012, t * 0.004) - mouse * 0.03;
    vec2 warp = vec2(fbm(q + vec2(0.0, t * 0.01)), fbm(q + vec2(5.2, 1.3) - t * 0.008));
    float fog = fbm(q + warp * 1.7);
    float band = smoothstep(0.95, 0.15, abs(uv.y - 0.38 - 0.08 * sin(p.x * 1.3 + t * 0.03)));
    float fogLight = pow(fog, 2.2) * (0.05 + 0.07 * band);

    // Stars in three layers; nearer layers move more with the mouse.
    float s = 0.0;
    s += stars((p - mouse * 0.006) * 90.0, 0.10, 0.12, t) * 0.55;
    s += stars((p - mouse * 0.014) * 48.0 + 31.0, 0.08, 0.10, t) * 0.8;
    s += stars((p - mouse * 0.028) * 22.0 + 77.0, 0.05, 0.07, t) * 1.0;
    s *= 0.65 + 0.35 * smoothstep(0.1, 0.6, fog);

    // A shooting star roughly every 14 s, on a random line.
    float period = 14.0;
    float k = floor((t + seed) / period);
    float lt = fract((t + seed) / period) * period;
    vec2 start = vec2(hash(vec2(k, 1.0)) * aspect, hash(vec2(k, 2.0)) * 0.45);
    vec2 dir = normalize(vec2(0.9, 0.42 + hash(vec2(k, 3.0)) * 0.3));
    float shoot = 0.0;
    if (lt < 0.9) {
        vec2 head = start + dir * lt * 0.9;
        vec2 rel = p - head;
        float along = dot(rel, -dir);
        float across = abs(dot(rel, vec2(-dir.y, dir.x)));
        float tail = smoothstep(0.22, 0.0, along) * step(0.0, along);
        shoot = tail * smoothstep(0.0025, 0.0, across) * sin(lt / 0.9 * 3.14159);
    }

    float v = base + fogLight + s + shoot * 0.9;

    // Vignette and grain.
    vec2 c = uv - 0.5;
    v *= 1.0 - dot(c, c) * 0.9;
    v += (hash(gl_FragCoord.xy + fract(t * 7.0) * 100.0) - 0.5) * 0.012;

    fragColor = vec4(vec3(v), params.a) * ColorModulator;
}
