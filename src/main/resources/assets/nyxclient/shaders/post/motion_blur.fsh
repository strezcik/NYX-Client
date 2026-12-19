#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;
uniform sampler2D PreviousSampler;

layout(std140) uniform BlurConfig {
    float Keep;
};

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

void main() {
    vec3 now = texture(InSampler, texCoord).rgb;
    vec4 before = texture(PreviousSampler, texCoord);
    // Alpha 0: no frame was kept yet.
    if (before.a < 0.5) {
        fragColor = vec4(now, 1.0);
        return;
    }
    // At least one 8-bit step towards the new frame, or faint trails would never fade out.
    vec3 change = (now - before.rgb) * (1.0 - Keep);
    vec3 least = sign(now - before.rgb) * min(abs(now - before.rgb), vec3(1.0 / 255.0));
    fragColor = vec4(before.rgb + mix(change, least, lessThan(abs(change), abs(least))), 1.0);
}
