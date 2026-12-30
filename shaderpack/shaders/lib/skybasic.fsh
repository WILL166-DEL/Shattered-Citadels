// The sky itself is painted in the deferred pass. Only the stars come from here.
uniform int renderStage;
in vec4 tint;
/* RENDERTARGETS: 0 */
layout(location = 0) out vec4 outColor;
void main() {
    if (renderStage != MC_RENDER_STAGE_STARS) discard;
    outColor = vec4(tint.rgb * tint.a * 0.9, 1.0);
}
