#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D SceneSampler;
uniform sampler2D BloomSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 SceneSize;
    vec2 BloomSize;
};

// Mix: x = intensity, yzw = tint (rgb)
layout(std140) uniform CompositeConfig {
    vec4 Mix;
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

const float RANGE = 8.0;

void main() {
    vec3 scene = texture(SceneSampler, texCoord).rgb;
    vec3 s = texture(BloomSampler, texCoord).rgb;
    vec3 glow = s * s * RANGE * Mix.x * Mix.yzw;
    glow = vec3(1.0) - exp(-glow); // soft clip: small values stay linear, big ones never exceed 1
    fragColor = vec4(scene + glow, 1.0);
}
