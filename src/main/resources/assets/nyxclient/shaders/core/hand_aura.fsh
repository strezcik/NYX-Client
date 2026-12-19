#version 330
#extension GL_ARB_separate_shader_objects : require
#include <minecraft:dynamictransforms.glsl>

// ColorModulator: color and glow. ModelOffset: outline, its width in pixels, place of the passing shine. TextureMat[0].x: strength of the shine.
uniform sampler2D Sampler0; // the hand
uniform sampler2D Sampler1; // its depth
uniform sampler2D Sampler2; // the blurred shape

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

float solid(vec2 at) {
    return step(1e-7, texture(Sampler1, at).r);
}

void main() {
    vec2 size = vec2(textureSize(Sampler0, 0));
    float item = solid(texCoord), halo = texture(Sampler2, texCoord).r;
    vec4 hand = texture(Sampler0, texCoord);
    hand.a = max(hand.a, item);
    if (hand.a <= 0.0 && halo <= 0.002) discard;

    vec3 tint = ColorModulator.rgb, c = hand.rgb;
    if (item > 0.0) {
        // A soft band of light wandering over the item.
        float at = fract(dot(gl_FragCoord.xy / size.y, vec2(0.55, -0.45)) - ModelOffset.z);
        c += tint * exp(-pow((at - 0.5) / 0.045, 2.0)) * TextureMat[0].x * (0.25 + 0.75 * max(c.r, max(c.g, c.b)));
        // How much around here is not the item: nothing inside, more and more towards the edge.
        float open = 0.0;
        for (int i = 0; i < 12; i++) {
            float a = float(i) * 0.5235988;
            open += 1.0 - solid(texCoord + vec2(cos(a), sin(a)) * ModelOffset.y / size);
        }
        c = mix(c, tint, smoothstep(0.0, 0.45, open / 12.0) * ModelOffset.x);
    }
    float glow = ColorModulator.a * (1.0 - exp(-2.6 * halo)) * (1.0 - hand.a);
    fragColor = vec4(c + tint * glow, hand.a + glow);
}
