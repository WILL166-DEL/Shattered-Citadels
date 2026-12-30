#include "/lib/settings.glsl"
#include "/lib/waves.glsl"

in vec4 mc_Entity;
uniform mat4 gbufferModelView, gbufferModelViewInverse;
uniform vec3 cameraPosition;
uniform float frameTimeCounter;

out vec2 uv;
out vec2 light;
out vec4 tint;
out vec3 normal;
out vec3 world;
flat out int id;

void main() {
    uv = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
    light = clamp((gl_TextureMatrix[1] * gl_MultiTexCoord1).xy * 1.0667 - 0.0333, 0.0, 1.0);
    tint = gl_Color;
    normal = normalize(gl_NormalMatrix * gl_Normal);
    id = int(mc_Entity.x + 0.5);
    vec4 view = gl_ModelViewMatrix * gl_Vertex;
    world = (gbufferModelViewInverse * view).xyz + cameraPosition;
#ifdef WATER_WAVES
    if (id == 10010 && fract(world.y + 0.001) > 0.02) view.xyz += mat3(gbufferModelView) * vec3(0.0, waterHeight(world.xz, frameTimeCounter) * 0.07 - 0.03, 0.0);
#endif
    gl_Position = gl_ProjectionMatrix * view;
}
