#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;

layout(std140) uniform SaturationConfig {
    float Amount;
};

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

void main() {
    vec3 c = texture(InSampler, texCoord).rgb;
    float high = max(c.r, max(c.g, c.b)), low = min(c.r, min(c.g, c.b));
    // Pale colors get the most, already strong ones little, so nothing burns out.
    float k = Amount > 1.0 ? 1.0 + (Amount - 1.0) * (1.0 - 0.7 * (high - low) / max(high, 0.001)) : Amount;
    fragColor = vec4(clamp(mix(vec3(dot(c, vec3(0.2126, 0.7152, 0.0722))), c, k), 0.0, 1.0), 1.0);
}
