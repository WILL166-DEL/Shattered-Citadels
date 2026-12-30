#version 330

uniform sampler2D InSampler;
uniform sampler2D GlowSampler;

in vec2 texCoord;
out vec4 fragColor;

float luma(vec3 c) {
    return dot(c, vec3(0.2126, 0.7152, 0.0722));
}

void main() {
    vec2 px = 1.0 / vec2(textureSize(InSampler, 0));
    vec3 c = texture(InSampler, texCoord).rgb;

    // Crisper detail.
    vec3 around = (texture(InSampler, texCoord + vec2(px.x, 0.0)).rgb + texture(InSampler, texCoord - vec2(px.x, 0.0)).rgb
            + texture(InSampler, texCoord + vec2(0.0, px.y)).rgb + texture(InSampler, texCoord - vec2(0.0, px.y)).rgb) * 0.25;
    c = max(c + clamp(c - around, -0.08, 0.08) * 0.45, 0.0);

    // Light that spills over.
    vec3 glow = texture(GlowSampler, texCoord).rgb;
    c = 1.0 - (1.0 - min(c, 1.0)) * (1.0 - min(glow * 0.42, 1.0));

    // Contrast like film: soft highlights and fuller middle tones, without swallowing what stands in the dark.
    vec3 curve = c * c * (3.0 - 2.0 * c);
    c = mix(c, curve, 0.36 * smoothstep(0.02, 0.45, luma(c)));

    // Dull colours gain more than colours that are already strong.
    float grey = luma(c);
    float strength = max(c.r, max(c.g, c.b)) - min(c.r, min(c.g, c.b));
    c = mix(vec3(grey), c, 1.0 + 0.42 * (1.0 - strength));

    // Warm sunlight, cool shade.
    c *= mix(vec3(0.95, 0.99, 1.07), vec3(1.05, 1.01, 0.95), smoothstep(0.08, 0.75, grey));

    vec2 d = texCoord - 0.5;
    c *= 1.0 - dot(d, d) * 0.22;
    fragColor = vec4(clamp(c, 0.0, 1.0), 1.0);
}
