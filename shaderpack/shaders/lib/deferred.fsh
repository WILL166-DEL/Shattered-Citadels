// Lights everything solid: sun or moon with soft shadows, sky, torches, dark corners.
#include "/lib/settings.glsl"
uniform sampler2D colortex0, colortex1, colortex2, depthtex0;
uniform sampler2D shadowtex1;
uniform mat4 gbufferModelView, gbufferModelViewInverse, gbufferProjectionInverse, gbufferProjection, shadowModelView, shadowProjection;
uniform vec3 sunPosition, shadowLightPosition, fogColor, cameraPosition;
uniform float rainStrength, frameTimeCounter, viewWidth, viewHeight, near, far, nightVision, screenBrightness;
uniform int heldBlockLightValue, heldBlockLightValue2;
#include "/lib/sky.glsl"
#include "/lib/shadow.glsl"
in vec2 uv;

/* RENDERTARGETS: 0 */
layout(location = 0) out vec4 outColor;

vec3 viewPos(vec2 p, float depth) {
    vec4 v = gbufferProjectionInverse * vec4(vec3(p, depth) * 2.0 - 1.0, 1.0);
    return v.xyz / v.w;
}

float shadowAt(vec3 view, vec3 n, float facing, float dither) {
    vec3 player = (gbufferModelViewInverse * vec4(view, 1.0)).xyz;
    vec3 worldN = mat3(gbufferModelViewInverse) * n;
    float away = length(player.xz);
    if (away > shadowDistance) return 1.0;
    player += worldN * (0.06 + away * 0.0022) * (1.6 - facing);
    vec3 p = (shadowProjection * (shadowModelView * vec4(player, 1.0))).xyz;
    float bias = 0.00012 + 0.0004 * length(p.xy);
#if SHADOW_QUALITY == 0
    const int count = 1;
    float spread = 0.0;
#elif SHADOW_QUALITY == 1
    const int count = 8;
    float spread = 0.0011;
#else
    const int count = 16;
    float spread = 0.0020;
#endif
    float lit = 0.0;
    for (int i = 0; i < count; i++) {
        float r = sqrt((float(i) + 0.5) / float(count)) * spread, a = (float(i) + dither) * 2.3999632;
        vec3 s = bendShadow(vec3(p.xy + vec2(cos(a), sin(a)) * r, p.z)) * 0.5 + 0.5;
        lit += step(s.z - bias, texture(shadowtex1, s.xy).r);
    }
    return mix(lit / float(count), 1.0, smoothstep(shadowDistance * 0.8, shadowDistance, away));
}

float corners(vec3 view, vec3 n, float dither) {
    float dark = 0.0;
    for (int i = 0; i < 10; i++) {
        float a = (float(i) + dither) * 2.3999632, h = (float(i) + 0.5) / 10.0;
        vec3 d = vec3(cos(a) * sqrt(1.0 - h * h), sin(a) * sqrt(1.0 - h * h), h);
        d *= sign(dot(d, n)) * (0.12 + 0.75 * h);
        vec4 q = gbufferProjection * vec4(view + n * 0.03 + d, 1.0);
        vec2 s = q.xy / q.w * 0.5 + 0.5;
        if (s != clamp(s, 0.0, 1.0)) continue;
        float there = viewPos(s, texture(depthtex0, s).r).z, gap = there - (view.z + d.z);
        dark += step(0.03, gap) * (1.0 - smoothstep(0.5, 1.6, gap));
    }
    return 1.0 - dark / 10.0 * 0.85;
}

void main() {
    vec3 albedo = texture(colortex0, uv).rgb;
    float depth = texture(depthtex0, uv).r;
    vec3 view = viewPos(uv, depth);

    if (depth >= 1.0) {
        outColor = vec4(cloudsAndSun(skyColor(normalize(view)) + albedo * (1.0 - rainStrength * 0.9), normalize(view), frameTimeCounter), 1.0);
        return;
    }

    vec3 data = texture(colortex1, uv).rgb;
    vec3 n = normalize(texture(colortex2, uv).rgb * 2.0 - 1.0);
    float torch = data.r, sky = data.g, mat = data.b;
    float held = float(max(heldBlockLightValue, heldBlockLightValue2)) / 15.0;
    torch = max(torch, held * clamp(1.0 - length(view) / 13.0, 0.0, 1.0));

    if (isMat(mat, MAT_LIGHT)) {
        // Brighter where the drawing is bright, so a lamp keeps its shape.
        outColor = vec4(albedo * (0.9 + 2.6 * luma(albedo)) + albedo * 0.35, 1.0);
        return;
    }

    float dither = noise(gl_FragCoord.xy) * 6.2831853;
    vec3 toLight = normalize(shadowLightPosition);
    float facing = max(dot(n, toLight), 0.0);
    bool plant = isMat(mat, MAT_PLANT);
    if (plant) facing = 0.55 + 0.2 * facing;
    vec3 sunlight = skyLightColor();
    float shadow = 0.0;
#if DIM != 1
    if (facing > 0.0 && luma(sunlight) > 0.0) shadow = shadowAt(view, n, facing, dither) * (DIM == 0 ? smoothstep(0.0, 0.3, sky) : 1.0);
#endif
    // Light that shines through leaves and grass.
    vec3 through = plant ? albedo * pow(max(dot(normalize(view), toLight), 0.0), 5.0) * 1.6 : vec3(0.0);
    float occlusion = 1.0;
#ifdef AMBIENT_OCCLUSION
    if (!isMat(mat, MAT_HAND)) occlusion = corners(view, n, dither);
#endif
#if DIM == 0
    float skyPart = sky * sky;
#else
    float skyPart = 1.0;
#endif
    vec3 lighting = sunlight * facing * shadow;
    lighting += ambientColor(n) * skyPart * occlusion;
    lighting += torchColor(torch) * mix(occlusion, 1.0, 0.4);
    lighting += vec3(0.014, 0.015, 0.019) * (0.6 + screenBrightness) * occlusion + nightVision * 0.45;
    vec3 c = albedo * lighting + through * sunlight * shadow;

    if (isMat(mat, MAT_SHINY)) {
        vec3 eye = normalize(view), h = normalize(toLight - eye);
        float edge = pow(1.0 - max(dot(n, -eye), 0.0), 5.0);
        c += sunlight * shadow * pow(max(dot(n, h), 0.0), 90.0) * 1.4;
        c += skyColor(reflect(eye, n)) * (0.04 + 0.5 * edge) * skyPart * occlusion;
    } else if (!plant) {
        // A little sheen on everything, more when it rains.
        vec3 h = normalize(toLight - normalize(view));
        c += sunlight * shadow * pow(max(dot(n, h), 0.0), 26.0) * (0.045 + 0.22 * rainStrength * sky) * luma(albedo + 0.15);
    }
    outColor = vec4(c, 1.0);
}
