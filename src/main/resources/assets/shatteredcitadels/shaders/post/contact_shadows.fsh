#version 330

uniform sampler2D InSampler;
uniform sampler2D DepthSampler;

in vec2 texCoord;
out vec4 fragColor;

const float NEAR = 0.05;

// Distance in blocks. The far plane is so far away that it does not matter.
float blocks(vec2 uv) {
    return NEAR / max(1.0 - texture(DepthSampler, uv).r, 0.00002);
}

void main() {
    vec4 color = texture(InSampler, texCoord);
    float here = blocks(texCoord);
    float fade = 1.0 - smoothstep(40.0, 90.0, here);

    if (fade <= 0.0) {
        fragColor = vec4(color.rgb, 1.0);
        return;
    }

    vec2 size = vec2(textureSize(InSampler, 0));
    vec2 aspect = vec2(size.y / size.x, 1.0);
    float turn = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715)))) * 6.2831853;
    float shade = 0.0;

    // Pairs of opposite points: on a flat or tilted surface the two sides cancel out, only corners get dark.
    for (int i = 0; i < 8; i++) {
        float angle = turn + float(i) * 2.3999632;
        float reach = (float(i) + 0.6) / 8.0;
        vec2 step = vec2(cos(angle), sin(angle)) * aspect * reach * min(0.75 / here, 0.12);
        float a = here - blocks(texCoord + step);
        float b = here - blocks(texCoord - step);
        float bend = (a + b) * 0.5;
        float range = here * 0.012 + 0.03;
        shade += smoothstep(range, range + 0.35, bend) * (1.0 - smoothstep(1.0, 2.6, max(a, b)));
    }

    shade = clamp(shade / 8.0 * 1.7, 0.0, 0.62) * fade;
    // Light sources stay clean.
    shade *= 1.0 - smoothstep(0.75, 1.0, max(color.r, max(color.g, color.b)));
    fragColor = vec4(color.rgb * mix(vec3(1.0), vec3(0.30, 0.32, 0.42), shade), 1.0);
}
