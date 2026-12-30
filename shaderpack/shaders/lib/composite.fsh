// Water, reflections, mist and rays of light.
#include "/lib/settings.glsl"
uniform sampler2D colortex0, colortex1, colortex2, depthtex0, depthtex1;
uniform sampler2D shadowtex1;
uniform mat4 gbufferModelView, gbufferModelViewInverse, gbufferProjectionInverse, gbufferProjection, shadowModelView, shadowProjection;
uniform vec3 sunPosition, shadowLightPosition, fogColor, cameraPosition;
uniform float rainStrength, frameTimeCounter, far, blindness, darknessFactor;
uniform int isEyeInWater;
uniform ivec2 eyeBrightnessSmooth;
#include "/lib/sky.glsl"
#include "/lib/shadow.glsl"
in vec2 uv;

/* RENDERTARGETS: 0 */
layout(location = 0) out vec4 outColor;

vec3 viewPos(vec2 p, float depth) {
    vec4 v = gbufferProjectionInverse * vec4(vec3(p, depth) * 2.0 - 1.0, 1.0);
    return v.xyz / v.w;
}

vec3 project(vec3 view) {
    vec4 q = gbufferProjection * vec4(view, 1.0);
    return q.xyz / q.w * 0.5 + 0.5;
}

// Follows the mirrored ray through the picture. Alpha says how much was found there.
vec4 mirror(vec3 from, vec3 dir, float dither) {
    float stride = 0.35 + length(from) * 0.03;
    vec3 at = from + dir * stride * dither;
    for (int i = 0; i < 26; i++) {
        at += dir * stride;
        stride *= 1.17;
        if (at.z > -0.05) break;
        vec3 s = project(at);
        if (s.xy != clamp(s.xy, 0.0, 1.0)) break;
        float depth = texture(depthtex1, s.xy).r;
        float gap = viewPos(s.xy, depth).z - at.z;
        if (gap > 0.0 && gap < stride * 1.6 + 0.2 && depth < 1.0) {
            for (int k = 0; k < 4; k++) {   // closer to the exact spot
                dir *= 0.5;
                s = project(at);
                at += dir * stride * (viewPos(s.xy, texture(depthtex1, s.xy).r).z > at.z ? -1.0 : 1.0);
            }
            s = project(at);
            vec2 border = smoothstep(0.0, 0.12, s.xy) * smoothstep(0.0, 0.12, 1.0 - s.xy);
            return vec4(texture(colortex0, s.xy).rgb, border.x * border.y);
        }
    }
    return vec4(0.0);
}

void main() {
    vec3 c = texture(colortex0, uv).rgb;
    float front = texture(depthtex0, uv).r, back = texture(depthtex1, uv).r;
    vec3 view = viewPos(uv, front), eye = normalize(view);
    vec3 data = texture(colortex1, uv).rgb;
    float dither = noise(gl_FragCoord.xy);
    float eyeSky = float(eyeBrightnessSmooth.y) / 240.0;
    bool water = isMat(data.b, MAT_WATER) && front < 1.0;

    if (water) {
        vec3 n = normalize(texture(colortex2, uv).rgb * 2.0 - 1.0);
        vec3 flatN = upView() * sign(dot(n, upView()) + 0.0001);
        vec2 bent = clamp(uv + (n - flatN).xy * 0.22 / (1.0 + length(view) * 0.12), 0.001, 0.999);
        if (texture(depthtex1, bent).r < front) bent = uv;
        vec3 below = viewPos(bent, texture(depthtex1, bent).r);
        c = texture(colortex0, bent).rgb;

        if (isEyeInWater == 0) {
            float deep = min(distance(below, view), 40.0);
            vec3 light = ambientColor(upView()) * data.g * data.g + skyLightColor() * 0.22 * data.g;
            vec3 body = vec3(0.012, 0.105, 0.135) * (light + 0.02);
            c = c * exp(-vec3(0.42, 0.115, 0.085) * deep) + body * (1.0 - exp(-deep * 0.24));
        }

        float facing = clamp(dot(n, -eye), 0.0, 1.0);
        float fresnel = 0.025 + 0.975 * pow(1.0 - facing, 5.0);
        vec3 dir = reflect(eye, n);
        if (dot(dir, flatN) < 0.0) dir = reflect(dir, flatN);
        vec3 sky = min(cloudsAndSun(skyColor(dir), dir, frameTimeCounter), 6.0) * smoothstep(0.2, 0.9, data.g);
#ifdef REFLECTIONS
        vec4 seen = mirror(view, dir, dither);
        sky = mix(sky, seen.rgb, seen.a);
#endif
        c = mix(c, sky, fresnel * (isEyeInWater == 1 ? 0.6 : 1.0));
        float glint = pow(max(dot(dir, normalize(shadowLightPosition)), 0.0), 420.0);
        c += skyLightColor() * glint * 5.0 * smoothstep(0.8, 1.0, data.g);
    }

    float distance_ = front >= 1.0 ? far : length(view);

    if (isEyeInWater == 1) {
        vec3 tint = vec3(0.02, 0.16, 0.22) * (ambientColor(upView()) * eyeSky + 0.03) * 1.6;
        c = c * exp(-vec3(0.16, 0.045, 0.032) * distance_) + tint * (1.0 - exp(-distance_ * 0.055));
    } else if (isEyeInWater == 2) {
        c = mix(vec3(1.6, 0.35, 0.03), c, exp(-distance_ * 1.6));
    } else if (isEyeInWater == 3) {
        c = mix(vec3(0.75, 0.85, 1.0), c, exp(-distance_ * 1.2));
    } else {
#if DIM == 0
        if (front < 1.0) {
            float height = (gbufferModelViewInverse * vec4(view, 1.0)).y + cameraPosition.y;
            float morning = smoothstep(-0.15, 0.05, sunHeight()) * (1.0 - smoothstep(0.1, 0.5, sunHeight()));
            float haze = 1.0 - exp(-distance_ * (0.0011 + 0.0022 * morning + 0.007 * rainStrength) * exp(-max(height - 70.0, 0.0) * 0.012));
            float border = smoothstep(far * 0.72, far * 0.99, distance_);
            c = mix(c, skyColor(normalize(eye + upView() * 0.06)), max(haze * eyeSky, border));
        }
#elif DIM == 1
        c = mix(c, netherFog(), 1.0 - exp(-distance_ * 0.010));
#else
        if (front < 1.0) c = mix(c, vec3(0.055, 0.025, 0.10), 1.0 - exp(-distance_ * 0.0042));
#endif
    }

#if defined GODRAYS && DIM == 0
    // The air itself catches the light where no shadow falls through it.
    if (isEyeInWater != 2 && eyeSky > 0.02) {
        const int steps = 12;
        vec3 player = mat3(gbufferModelViewInverse) * eye;
        float reach = min(distance_, shadowDistance * 0.75), lit = 0.0;
        for (int i = 0; i < steps; i++) {
            vec3 at = player * reach * (float(i) + dither) / float(steps) + gbufferModelViewInverse[3].xyz;
            vec3 s = bendShadow((shadowProjection * (shadowModelView * vec4(at, 1.0))).xyz) * 0.5 + 0.5;
            lit += step(s.z - 0.0003, texture(shadowtex1, s.xy).r);
        }
        float toSun = max(dot(eye, normalize(shadowLightPosition)), 0.0);
        float low = 1.0 - smoothstep(0.1, 0.7, abs(sunHeight()));
        float strength = (0.012 + 0.10 * pow(toSun, 6.0)) * (0.35 + 0.9 * low) * (isEyeInWater == 1 ? 2.2 : 1.0);
        c += skyLightColor() * lit / float(steps) * reach / (shadowDistance * 0.75) * strength;
    }
#endif

    c *= 1.0 - max(blindness, darknessFactor * 0.8) * smoothstep(2.0, 7.0, distance_);
    outColor = vec4(max(c, 0.0), 1.0);
}
