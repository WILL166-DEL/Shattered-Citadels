#version 330

uniform sampler2D InSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform BlurConfig {
    vec2 BlurDir;
};

in vec2 texCoord;
out vec4 fragColor;

void main() {
    vec2 px = BlurDir / InSize;
    vec3 sum = texture(InSampler, texCoord).rgb * 0.1964;
    sum += (texture(InSampler, texCoord + px * 1.41).rgb + texture(InSampler, texCoord - px * 1.41).rgb) * 0.2969;
    sum += (texture(InSampler, texCoord + px * 3.29).rgb + texture(InSampler, texCoord - px * 3.29).rgb) * 0.0945;
    sum += (texture(InSampler, texCoord + px * 5.18).rgb + texture(InSampler, texCoord - px * 5.18).rgb) * 0.0104;
    fragColor = vec4(sum, 1.0);
}
