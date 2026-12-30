float waterHeight(vec2 p, float t) {
    float h = sin(p.x * 0.9 + t * 1.1 + sin(p.y * 0.6 + t * 0.7)) * 0.30;
    h += sin(dot(p, vec2(0.55, 1.05)) * 1.35 - t * 1.5) * 0.22;
    h += sin(dot(p, vec2(-1.3, 0.8)) * 2.1 + t * 2.1) * 0.11;
    h += (softNoise(p * 2.3 + t * 0.5) + softNoise(p * 4.7 - t * 0.7) * 0.5 - 0.75) * 0.24;
    return h;
}

vec3 waterNormal(vec2 p, float t, float strength) {
    const float e = 0.12;
    float h = waterHeight(p, t);
    vec2 slope = vec2(waterHeight(p + vec2(e, 0.0), t) - h, waterHeight(p + vec2(0.0, e), t) - h) / e;
    return normalize(vec3(-slope.x * strength, 1.0, -slope.y * strength));
}

vec3 plantWave(vec3 world, float t, float amount) {
    float gust = 0.55 + 0.45 * sin(t * 0.5 + world.x * 0.07 + world.z * 0.05);
    vec3 w;
    w.x = sin(t * 1.9 + world.x * 0.9 + world.z * 0.6) + 0.5 * sin(t * 3.3 + world.z * 1.7);
    w.z = cos(t * 1.6 + world.z * 0.8 - world.x * 0.5) + 0.5 * cos(t * 3.7 + world.x * 1.5);
    w.y = -0.25 * abs(w.x);
    return w * amount * gust;
}
