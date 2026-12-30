#version 330

uniform sampler2D InSampler;

in vec2 texCoord;
out vec4 fragColor;

// Keeps only what is bright enough to glow, averaged over a few pixels so that it does not flicker.
void main() {
    vec2 px = 1.0 / vec2(textureSize(InSampler, 0));
    vec3 sum = vec3(0.0);
    for (int x = -1; x <= 1; x++) {
        for (int y = -1; y <= 1; y++) {
            vec3 c = texture(InSampler, texCoord + vec2(x, y) * px * 1.5).rgb;
            float peak = max(c.r, max(c.g, c.b));
            sum += c * smoothstep(0.62, 1.0, peak);
        }
    }
    fragColor = vec4(sum / 9.0, 1.0);
}
