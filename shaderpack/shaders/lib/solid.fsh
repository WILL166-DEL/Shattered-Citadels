#include "/lib/settings.glsl"

uniform sampler2D gtexture;
uniform float alphaTestRef;
uniform vec4 entityColor;
uniform ivec2 atlasSize;

in vec2 uv;
in vec2 light;
in vec4 tint;
in vec3 normal;
flat in int id;

/* RENDERTARGETS: 0,1,2 */
layout(location = 0) out vec4 outColor;
layout(location = 1) out vec4 outData;
layout(location = 2) out vec4 outNormal;

void main() {
#ifdef NO_TEXTURE
    vec4 c = tint;
#else
    vec4 c = texture(gtexture, uv) * tint;
#endif
    if (c.a < max(alphaTestRef, 0.003)) discard;
    c.rgb = mix(c.rgb, entityColor.rgb, entityColor.a);

    vec3 n = gl_FrontFacing ? normalize(normal) : -normalize(normal);
    float mat = MAT_NORMAL;
    if (id >= 10001 && id <= 10004) mat = MAT_PLANT;
    else if (id == 10020) mat = MAT_LIGHT;
    else if (id == 10021 && max(c.r, max(c.g, c.b)) > 0.42) mat = MAT_LIGHT;
    else if (id == 10030) mat = MAT_SHINY;
#ifdef GLOWING
    mat = MAT_LIGHT;
#endif
#ifdef HAND
    if (mat != MAT_LIGHT) mat = MAT_HAND;
#endif

#if defined BUMP && !defined NO_TEXTURE && !defined GLOWING
    // Reads the drawing as a relief: bright pixels stand out, dark ones lie deeper. The light then catches every stone and plate.
    if (mat != MAT_PLANT && mat != MAT_LIGHT) {
        vec2 px = 1.0 / vec2(textureSize(gtexture, 0));
        float here = luma(c.rgb);
        vec2 slope = vec2(luma(textureLod(gtexture, uv + vec2(px.x, 0.0), 0.0).rgb * tint.rgb) - here,
                luma(textureLod(gtexture, uv + vec2(0.0, px.y), 0.0).rgb * tint.rgb) - here);
        vec2 ux = dFdx(uv), uy = dFdy(uv);
        float det = ux.x * uy.y - ux.y * uy.x;
        if (abs(det) > 1e-14) {
            vec3 px3 = vec3(1.0, 0.0, 0.0) - n * n.x, py3 = vec3(0.0, 1.0, 0.0) - n * n.y;
            vec3 T = (px3 * uy.y - py3 * ux.y) * sign(det), B = (py3 * ux.x - px3 * uy.x) * sign(det);
            float size = max(length(T), length(B));
            float near = 1.0 - smoothstep(0.35, 1.2, length(ux * vec2(textureSize(gtexture, 0))));
            if (size > 0.0) n = normalize(n - (T * slope.x + B * slope.y) / size * 1.15 * near);
        }
    }
#endif

    outColor = vec4(toLinear(c.rgb), c.a);
#ifdef GLOWING
    outColor.rgb *= 2.0;
#endif
    outData = vec4(light, mat, 1.0);
    outNormal = vec4(n * 0.5 + 0.5, 1.0);
}
