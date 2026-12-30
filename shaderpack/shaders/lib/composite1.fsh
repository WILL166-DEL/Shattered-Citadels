// Collects the glow of bright things at several sizes.
#include "/lib/settings.glsl"
uniform sampler2D colortex0;
uniform float viewWidth, viewHeight;
const bool colortex0MipmapEnabled = true;
in vec2 uv;

/* RENDERTARGETS: 3 */
layout(location = 0) out vec4 outGlow;

vec3 soft(float lod) {
    vec2 px = exp2(lod) / vec2(viewWidth, viewHeight);
    vec3 sum = vec3(0.0);
    float total = 0.0;
    for (int x = -2; x <= 2; x++) {
        for (int y = -2; y <= 2; y++) {
            float w = exp(-float(x * x + y * y) * 0.45);
            vec3 c = min(textureLod(colortex0, uv + vec2(x, y) * px, lod).rgb, 12.0);
            sum += c * smoothstep(0.7, 2.2, max(c.r, max(c.g, c.b))) * w;
            total += w;
        }
    }
    return sum / total;
}

void main() {
    outGlow = vec4(soft(2.0) * 0.4 + soft(3.5) * 0.32 + soft(5.0) * 0.28, 1.0);
}
