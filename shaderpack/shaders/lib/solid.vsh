#include "/lib/settings.glsl"
#include "/lib/waves.glsl"

in vec4 mc_Entity;
in vec2 mc_midTexCoord;

uniform mat4 gbufferModelView, gbufferModelViewInverse;
uniform vec3 cameraPosition;
uniform float frameTimeCounter;

out vec2 uv;
out vec2 light;
out vec4 tint;
out vec3 normal;
flat out int id;

void main() {
    uv = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
    light = clamp((gl_TextureMatrix[1] * gl_MultiTexCoord1).xy * 1.0667 - 0.0333, 0.0, 1.0);
    tint = gl_Color;
    normal = normalize(gl_NormalMatrix * gl_Normal);
    vec4 view = gl_ModelViewMatrix * gl_Vertex;
#ifdef TERRAIN
    id = int(mc_Entity.x + 0.5);
#ifdef PLANT_WAVES
    if (id >= 10001 && id <= 10004) {
        vec3 world = (gbufferModelViewInverse * view).xyz + cameraPosition;
        bool top = uv.y < mc_midTexCoord.y;
        float amount = id == 10004 ? 0.028 : id == 10003 ? (top ? 0.13 : 0.065) : top ? (id == 10002 ? 0.065 : 0.075) : 0.0;
        view.xyz += mat3(gbufferModelView) * plantWave(world, frameTimeCounter, amount * (0.15 + 0.85 * light.y));
    }
#endif
#else
    id = 0;
#endif
    gl_Position = gl_ProjectionMatrix * view;
}
