// Rain, clouds, beams: lit simply, because they are see-through.
#include "/lib/settings.glsl"
uniform sampler2D gtexture;
uniform mat4 gbufferModelView, gbufferModelViewInverse;
uniform vec3 sunPosition, shadowLightPosition, fogColor, cameraPosition;
uniform float rainStrength, frameTimeCounter, alphaTestRef;
#include "/lib/sky.glsl"
in vec2 uv;
in vec2 light;
in vec4 tint;
in vec3 normal;
flat in int id;
/* RENDERTARGETS: 0 */
layout(location = 0) out vec4 outColor;
void main() {
#ifdef NO_TEXTURE
    vec4 c = tint;
#else
    vec4 c = texture(gtexture, uv) * tint;
#endif
    if (c.a < max(alphaTestRef, 0.003)) discard;
#ifdef CLOUDS
    c.rgb = toLinear(c.rgb) * (ambientColor(upView()) * 0.75 + skyLightColor() * 0.26);
    c.a *= 0.72;
#elif defined BEAM
    c.rgb = toLinear(c.rgb) * 3.0;
#else
    // Sparks and portals carry full light of both kinds: they shine by themselves, in their own colour.
    if (light.x > 0.96 && light.y > 0.96) c.rgb = toLinear(c.rgb) * 2.4;
    else c.rgb = toLinear(c.rgb) * (ambientColor(upView()) * light.y + skyLightColor() * 0.25 * light.y * light.y + torchColor(light.x) + 0.05);
#ifdef WEATHER
    c.a *= 0.7;
#endif
#endif
    outColor = c;
}
