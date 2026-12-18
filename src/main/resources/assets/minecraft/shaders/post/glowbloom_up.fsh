#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D LowSampler;
uniform sampler2D HighSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 LowSize;
    vec2 HighSize;
};

// x = how much of the wider glow is carried upwards (set from the settings)
layout(std140) uniform UpConfig {
    vec4 Up;
};

// x = gain of this level divided by the gain of the coarser level (keeps the 8-bit buffers in range)
layout(std140) uniform UpGain {
    vec4 Ratio;
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

// 3x3 tent filter on the coarser level, added to this level: repeated four times it gives a smooth round halo
void main() {
    vec2 t = 1.0 / LowSize;
    vec3 s = texture(LowSampler, texCoord + t * vec2(-1.0, -1.0)).rgb
           + texture(LowSampler, texCoord + t * vec2( 0.0, -1.0)).rgb * 2.0
           + texture(LowSampler, texCoord + t * vec2( 1.0, -1.0)).rgb
           + texture(LowSampler, texCoord + t * vec2(-1.0,  0.0)).rgb * 2.0
           + texture(LowSampler, texCoord).rgb * 4.0
           + texture(LowSampler, texCoord + t * vec2( 1.0,  0.0)).rgb * 2.0
           + texture(LowSampler, texCoord + t * vec2(-1.0,  1.0)).rgb
           + texture(LowSampler, texCoord + t * vec2( 0.0,  1.0)).rgb * 2.0
           + texture(LowSampler, texCoord + t * vec2( 1.0,  1.0)).rgb;
    vec3 high = texture(HighSampler, texCoord).rgb;
    fragColor = vec4(clamp(s * (1.0 / 16.0) * Ratio.x * Up.x + high, 0.0, 1.0), 1.0);
}
