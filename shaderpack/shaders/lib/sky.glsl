// Needs: sunPosition, gbufferModelView, rainStrength, fogColor, frameTimeCounter. DIM: 0 overworld, 1 nether, 2 end.
vec3 upView() { return normalize(gbufferModelView[1].xyz); }
float sunHeight() { return dot(normalize(sunPosition), upView()); }

// Colour of the sun or moon light.
vec3 skyLightColor() {
#if DIM == 0
    float h = sunHeight();
    vec3 noon = vec3(1.0, 0.93, 0.82) * 4.4;
    vec3 low = vec3(1.0, 0.50, 0.20) * 3.0;
    vec3 day = mix(low, noon, smoothstep(0.04, 0.42, h)) * smoothstep(-0.03, 0.07, h);
    vec3 night = vec3(0.32, 0.46, 0.85) * 0.17 * smoothstep(0.03, -0.09, h);
    return (day + night) * (1.0 - rainStrength * 0.85);
#elif DIM == 2
    return vec3(0.62, 0.42, 1.0) * 0.55;
#else
    return vec3(0.0);
#endif
}

vec3 skyColor(vec3 dir) {
#if DIM == 0
    vec3 up = upView(), sun = normalize(sunPosition);
    float h = sunHeight(), y = dot(dir, up), toSun = max(dot(dir, sun), 0.0);
    float day = smoothstep(-0.12, 0.25, h), dusk = smoothstep(-0.20, 0.02, h) * (1.0 - smoothstep(0.05, 0.42, h));
    float high = pow(clamp(y, 0.0, 1.0), 0.55);
    vec3 dayColor = mix(vec3(0.58, 0.78, 1.0) * 0.92, vec3(0.10, 0.27, 0.72) * 0.95, high);
    vec3 nightColor = mix(vec3(0.026, 0.040, 0.085), vec3(0.006, 0.011, 0.032), high);
    vec3 c = mix(nightColor, dayColor, day);
    vec3 glow = mix(vec3(1.0, 0.34, 0.10), vec3(0.95, 0.52, 0.40), high) * 1.25;
    c = mix(c, glow, dusk * exp(-max(y, 0.0) * 4.0) * (0.25 + 0.75 * pow(toSun * 0.5 + 0.5, 3.0)));
    c += vec3(1.0, 0.62, 0.32) * pow(toSun, 24.0) * 0.35 * max(day, dusk);
    vec3 grey = vec3(luma(c)) * vec3(0.62, 0.68, 0.76) * 0.75;
    return mix(c, grey, rainStrength * 0.9);
#elif DIM == 1
    return toLinear(fogColor) * 0.9;
#else
    vec3 w = mat3(gbufferModelViewInverse) * dir;
    vec2 p = w.xz / (abs(w.y) + 0.35);
    float cloud = softNoise(p * 1.7 + 3.0) * 0.55 + softNoise(p * 3.9 - 7.0) * 0.3 + softNoise(p * 9.0) * 0.15;
    vec3 c = mix(vec3(0.012, 0.007, 0.028), vec3(0.26, 0.07, 0.42), smoothstep(0.48, 0.92, cloud));
    c = mix(c, vec3(0.10, 0.22, 0.42), smoothstep(0.62, 0.95, softNoise(p * 2.3 + 20.0)) * 0.5);
    float star = hash(floor(w.xz / (abs(w.y) + 0.25) * 90.0));
    return c + vec3(0.8, 0.75, 1.0) * step(0.9965, star) * 0.7;
#endif
}

vec3 ambientColor(vec3 normal) {
#if DIM == 0
    float h = sunHeight();
    float day = smoothstep(-0.14, 0.22, h);
    vec3 fromAbove = mix(vec3(0.040, 0.062, 0.135), vec3(0.50, 0.70, 1.0) * 0.98, day);
    vec3 fromBelow = mix(vec3(0.022, 0.030, 0.055), vec3(0.42, 0.42, 0.36), day);
    return mix(fromBelow, fromAbove, dot(normal, upView()) * 0.5 + 0.5) * (1.0 - rainStrength * 0.45);
#elif DIM == 1
    return toLinear(fogColor) * 0.8 + vec3(0.34, 0.19, 0.13);
#else
    return mix(vec3(0.15, 0.10, 0.21), vec3(0.30, 0.22, 0.44), dot(normal, upView()) * 0.5 + 0.5);
#endif
}

vec3 torchColor(float level) {
    float reach = level * level * level;
    return vec3(1.0, 0.55, 0.24) * (reach * 1.5 + pow(level, 12.0) * 2.6) * TORCH_LIGHT;
}
