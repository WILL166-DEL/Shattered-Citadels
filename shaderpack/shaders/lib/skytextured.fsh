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
    if (renderStage == MC_RENDER_STAGE_SUN) discard;   // the round sun is painted in the deferred pass
    vec4 c = texture(gtexture, uv) * tint;
        outColor = vec4(toLinear(c.rgb) * 1.8, c.a);
}
