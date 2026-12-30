// Exposure, film curve and colour.
#include "/lib/settings.glsl"
uniform sampler2D colortex0, colortex3;
uniform ivec2 eyeBrightnessSmooth;
uniform float viewWidth, viewHeight;
in vec2 uv;
layout(location = 0) out vec4 outColor;

vec3 film(vec3 x) {
    return clamp((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0);
}

void main() {
    vec2 px = 1.0 / vec2(viewWidth, viewHeight);
    vec3 c = texture(colortex0, uv).rgb;
    vec3 around = (texture(colortex0, uv + vec2(px.x, 0.0)).rgb + texture(colortex0, uv - vec2(px.x, 0.0)).rgb
            + texture(colortex0, uv + vec2(0.0, px.y)).rgb + texture(colortex0, uv - vec2(0.0, px.y)).rgb) * 0.25;
    c = max(c + clamp(c - around, -0.1, 0.1) * 0.35, 0.0);
    c += texture(colortex3, uv).rgb * 0.20 * BLOOM;

    // Eyes adapt: caves get a little brighter, open fields a little darker.
#if DIM == 0
    float sky = float(eyeBrightnessSmooth.y) / 240.0;
    c *= mix(1.35, 0.76, sky) * EXPOSURE;
#else
    c *= (DIM == 1 ? 1.35 : 1.05) * EXPOSURE;
#endif
    c = film(c);
    c = pow(c, vec3(1.0 / 2.2));
    c = mix(c, c * c * (3.0 - 2.0 * c), 0.18 * CONTRAST);
    float grey = luma(c);
    float strength = max(c.r, max(c.g, c.b)) - min(c.r, min(c.g, c.b));
    c = mix(vec3(grey), c, (1.10 + 0.28 * (1.0 - strength)) * SATURATION);
    c *= mix(vec3(0.97, 0.99, 1.04), vec3(1.03, 1.01, 0.97), smoothstep(0.1, 0.7, grey));
    vec2 d = uv - 0.5;
    c *= 1.0 - dot(d, d) * 0.28;
    c += (noise(gl_FragCoord.xy) - 0.5) / 255.0;
    outColor = vec4(clamp(c, 0.0, 1.0), 1.0);
}
