#include "/lib/settings.glsl"
#include "/lib/waves.glsl"
#include "/lib/shadow.glsl"
in vec4 mc_Entity;
in vec2 mc_midTexCoord;
uniform mat4 shadowModelView, shadowModelViewInverse;
uniform vec3 cameraPosition;
uniform float frameTimeCounter;
out vec2 uv;
out vec4 tint;

void main() {
    uv = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
    tint = gl_Color;
    vec4 view = gl_ModelViewMatrix * gl_Vertex;
    int id = int(mc_Entity.x + 0.5);
#ifdef PLANT_WAVES
    if (id >= 10001 && id <= 10004) {
        vec3 world = (shadowModelViewInverse * view).xyz + cameraPosition;
        bool top = uv.y < mc_midTexCoord.y;
        float amount = id == 10004 ? 0.028 : id == 10003 ? (top ? 0.13 : 0.065) : top ? (id == 10002 ? 0.065 : 0.075) : 0.0;
        view.xyz += mat3(shadowModelView) * plantWave(world, frameTimeCounter, amount);
    }
#endif
    gl_Position = gl_ProjectionMatrix * view;
    gl_Position.xyz = bendShadow(gl_Position.xyz);
    // Water lets the light through.
    if (id == 10010) gl_Position = vec4(-10.0, -10.0, -10.0, 1.0);
}
