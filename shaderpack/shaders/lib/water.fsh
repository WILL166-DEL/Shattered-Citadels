#include "/lib/settings.glsl"
uniform sampler2D gtexture;
uniform mat4 gbufferModelView, gbufferModelViewInverse;
uniform vec3 sunPosition, shadowLightPosition, fogColor, cameraPosition;
uniform float rainStrength, frameTimeCounter, alphaTestRef;
uniform vec4 entityColor;
#include "/lib/waves.glsl"
#include "/lib/sky.glsl"

in vec2 uv;
in vec2 light;
in vec4 tint;
in vec3 normal;
in vec3 world;
flat in int id;

/* RENDERTARGETS: 0,1,2 */
layout(location = 0) out vec4 outColor;
layout(location = 1) out vec4 outData;
layout(location = 2) out vec4 outNormal;

void main() {
    vec4 c = texture(gtexture, uv) * tint;
    vec3 n = gl_FrontFacing ? normalize(normal) : -normalize(normal);
    float mat = MAT_SHINY;

    if (id == 10010) {
        mat = MAT_WATER;
        vec3 w = mat3(gbufferModelViewInverse) * n;
        if (abs(w.y) > 0.5) {
            vec3 wave = waterNormal(world.xz, frameTimeCounter, 0.34);
            n = normalize(mat3(gbufferModelView) * vec3(wave.x, wave.y * sign(w.y), wave.z));
        }
        // Clear water: the colour comes from its depth, later on. Here only a hint of the biome's tint.
        c = vec4(tint.rgb * 0.55, 0.16);
    } else {
        if (c.a < max(alphaTestRef, 0.003)) discard;
        c.rgb = mix(c.rgb, entityColor.rgb, entityColor.a);
    }

    vec3 lit = toLinear(c.rgb);
    float sun = max(dot(n, normalize(sunPosition)) * (sunHeight() > 0.0 ? 1.0 : -1.0), 0.0);
    lit *= ambientColor(n) * light.y * light.y + skyLightColor() * sun * smoothstep(0.6, 1.0, light.y) * 0.6 + torchColor(light.x) + 0.02;
    outColor = vec4(lit, c.a);
    outData = vec4(light, mat, 1.0);
    outNormal = vec4(n * 0.5 + 0.5, 1.0);
}
