// Needs: sunPosition, gbufferModelView, rainStrength, fogColor, frameTimeCounter. DIM: 0 overworld, 1 nether, 2 end.
vec3 ambientColor(vec3 normal);
vec3 upView() { return normalize(gbufferModelView[1].xyz); }
float sunHeight() { return dot(normalize(sunPosition), upView()); }

// Colour of the sun or moon light.
vec3 skyLightColor() {
#if DIM == 0
    float h = sunHeight();
    vec3 noon = vec3(1.0, 0.94, 0.85) * 3.7;
    vec3 low = vec3(1.0, 0.50, 0.20) * 3.0;
    vec3 day = mix(low, noon, smoothstep(0.04, 0.42, h)) * smoothstep(-0.03, 0.07, h);
    vec3 night = vec3(0.34, 0.48, 0.85) * 0.34 * smoothstep(0.03, -0.09, h);
    return (day + night) * (1.0 - rainStrength * 0.85);
#elif DIM == 2
    return vec3(0.72, 0.52, 1.0) * 0.7;
#else
    return vec3(0.0);
#endif
}

vec3 netherFog() { return toLinear(fogColor) * 1.6 + vec3(0.030, 0.010, 0.006); }

vec3 skyColor(vec3 dir) {
#if DIM == 0
    vec3 up = upView(), sun = normalize(sunPosition);
    float h = sunHeight(), y = dot(dir, up), toSun = max(dot(dir, sun), 0.0);
    float day = smoothstep(-0.12, 0.25, h), dusk = smoothstep(-0.20, 0.02, h) * (1.0 - smoothstep(0.05, 0.42, h));
    float high = pow(clamp(y, 0.0, 1.0), 0.55);
    vec3 dayColor = mix(vec3(0.44, 0.69, 1.0) * 0.95, vec3(0.055, 0.21, 0.70), high);
    vec3 nightColor = mix(vec3(0.026, 0.040, 0.085), vec3(0.006, 0.011, 0.032), high);
    vec3 c = mix(nightColor, dayColor, day);
    vec3 glow = mix(vec3(1.0, 0.34, 0.10), vec3(0.95, 0.52, 0.40), high) * 1.25;
    c = mix(c, glow, dusk * exp(-max(y, 0.0) * 4.0) * (0.25 + 0.75 * pow(toSun * 0.5 + 0.5, 3.0)));
    c += vec3(1.0, 0.62, 0.32) * pow(toSun, 24.0) * 0.35 * max(day, dusk);
    vec3 grey = vec3(luma(c)) * vec3(0.62, 0.68, 0.76) * 0.75;
    return mix(c, grey, rainStrength * 0.9);
#elif DIM == 1
    return netherFog();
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

// Soft clouds, high above, and the round sun. They also show in the water.
vec3 cloudsAndSun(vec3 c, vec3 dir, float time) {
#if DIM == 0
    vec3 w = mat3(gbufferModelViewInverse) * dir;
    float disc = smoothstep(0.99935, 0.99965, dot(dir, normalize(sunPosition))) * smoothstep(-0.02, 0.02, w.y) * (1.0 - rainStrength);
    c += vec3(1.0, 0.80, 0.52) * 16.0 * disc;
    if (w.y < 0.03) return c;
    vec2 p = w.xz / (w.y + 0.06) * 1.15 + cameraPosition.xz * 0.0016 + time * 0.006;
    float shape = softNoise(p) * 0.5 + softNoise(p * 2.1 + 5.0) * 0.26 + softNoise(p * 4.3 - 3.0) * 0.14 + softNoise(p * 8.9 + 11.0) * 0.07 + softNoise(p * 18.0) * 0.03;
    float cover = smoothstep(mix(0.50, 0.28, rainStrength), 0.78, shape);
    float thick = smoothstep(0.55, 0.95, shape);
    vec3 lit = ambientColor(upView()) * mix(0.32, 0.75, smoothstep(-0.12, 0.1, sunHeight())) + skyLightColor() * mix(0.30, 0.13, thick);
    lit += skyLightColor() * pow(max(dot(dir, normalize(shadowLightPosition)), 0.0), 12.0) * 0.35 * (1.0 - thick);
    return mix(c, lit, cover * 0.88 * smoothstep(0.03, 0.22, w.y));
#else
    return c;
#endif
}

vec3 ambientColor(vec3 normal) {
#if DIM == 0
    float h = sunHeight();
    float day = smoothstep(-0.14, 0.22, h);
    vec3 fromAbove = mix(vec3(0.085, 0.125, 0.25), vec3(0.50, 0.70, 1.0) * 0.98, day);
    vec3 fromBelow = mix(vec3(0.050, 0.066, 0.115), vec3(0.42, 0.42, 0.36), day);
    return mix(fromBelow, fromAbove, dot(normal, upView()) * 0.5 + 0.5) * (1.0 - rainStrength * 0.45);
#elif DIM == 1
    return toLinear(fogColor) * 1.5 + mix(vec3(0.95, 0.42, 0.22), vec3(0.55, 0.32, 0.27), dot(normal, upView()) * 0.5 + 0.5);
#else
    return mix(vec3(0.30, 0.21, 0.42), vec3(0.42, 0.33, 0.60), dot(normal, upView()) * 0.5 + 0.5);
#endif
}

vec3 torchColor(float level) {
    float reach = level * level * level;
    return vec3(1.0, 0.55, 0.24) * (reach * 1.5 + pow(level, 12.0) * 2.6) * TORCH_LIGHT;
}
