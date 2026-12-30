#include "/lib/settings.glsl"
uniform sampler2D gtexture;
uniform int renderStage;
in vec2 uv;
in vec4 tint;
/* RENDERTARGETS: 0 */
layout(location = 0) out vec4 outColor;
void main() {
#if DIM == 2
    discard;
#endif
    vec4 c = texture(gtexture, uv) * tint;
    float power = renderStage == MC_RENDER_STAGE_SUN ? 14.0 : 1.6;
    outColor = vec4(toLinear(c.rgb) * power, c.a);
}
