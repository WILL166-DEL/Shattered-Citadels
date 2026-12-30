// Every option here can be changed in the game: Options, Video Settings, Shader Packs, Shader Pack Settings.
#define SHADOW_QUALITY 1 // [0 1 2]
const int shadowMapResolution = 2048; // [1024 1536 2048 3072 4096]
const float shadowDistance = 128.0; // [64.0 96.0 128.0 160.0 192.0 256.0]
#define AMBIENT_OCCLUSION
#define WATER_WAVES
#define REFLECTIONS
#define PLANT_WAVES
#define GODRAYS
#define BLOOM 1.0 // [0.0 0.5 1.0 1.5 2.0]
#define BUMP
#define TORCH_LIGHT 1.0 // [0.6 0.8 1.0 1.2 1.5 2.0]
#define EXPOSURE 1.0 // [0.6 0.7 0.8 0.9 1.0 1.1 1.2 1.4 1.6]
#define SATURATION 1.0 // [0.0 0.6 0.8 0.9 1.0 1.1 1.2 1.4]
#define CONTRAST 1.0 // [0.7 0.85 1.0 1.15 1.3]

// Iris only lists switches that it sees used like this.
#ifdef GODRAYS
#endif
#ifdef BUMP
#endif

const float sunPathRotation = -32.0;
const float shadowIntervalSize = 2.0;
const float ambientOcclusionLevel = 0.6;
const float shadowDistanceRenderMul = 1.0;

// What a pixel is made of. Stored in colortex1.b.
#define MAT_NORMAL 0.0
#define MAT_PLANT 0.2
#define MAT_WATER 0.4
#define MAT_LIGHT 0.6
#define MAT_SHINY 0.8
#define MAT_HAND 1.0
bool isMat(float value, float mat) { return abs(value - mat) < 0.05; }

/*
const int colortex0Format = RGBA16F;
const int colortex1Format = RGBA8;
const int colortex2Format = RGBA16;
const int colortex3Format = RGBA16F;
const vec4 colortex0ClearColor = vec4(0.0, 0.0, 0.0, 1.0);
const vec4 colortex1ClearColor = vec4(0.0, 0.0, 0.0, 1.0);
*/

float luma(vec3 c) { return dot(c, vec3(0.2126, 0.7152, 0.0722)); }
vec3 toLinear(vec3 c) { return pow(max(c, 0.0), vec3(2.2)); }
float noise(vec2 pixel) { return fract(52.9829189 * fract(dot(pixel, vec2(0.06711056, 0.00583715)))); }
float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
float softNoise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1, 0)), f.x), mix(hash(i + vec2(0, 1)), hash(i + vec2(1, 1)), f.x), f.y);
}
