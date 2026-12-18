#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:globals.glsl>

// "Old TV Camera" screen (Kerem): a slightly bulging CRT picture with black, unused corners, low resolution,
// scanlines, a little colour fringing, grain, a slow rolling band; the lower the sanity, the more it crackles.

uniform sampler2D InSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform OldTvConfig {
    float Crackle;
};

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453);
}

void main() {
    float t = GameTime * 1200.0;   // seconds
    vec2 c = texCoord * 2.0 - 1.0;
    float r2 = dot(c, c);
    // the bulge (Kerem): a slightly curved glass; the middles of the edges just touch the screen's edges, the
    // corners fall outside the picture and stay black
    const float K = 0.14;
    c *= (1.0 + K * r2) / (1.0 + K);
    vec2 uv = c * 0.5 + 0.5;
    vec2 edge = abs(c);
    // soft rounded border of the tube
    float outside = max(edge.x, edge.y);
    if (outside > 1.0) {
        fragColor = vec4(0.0, 0.0, 0.0, 1.0);
        return;
    }

    // low resolution: about a third of the screen's pixels
    vec2 res = max(floor(InSize / 3.0), vec2(160.0, 90.0));
    float line = floor(uv.y * res.y);
    // lines jitter sideways when it crackles
    float frame = floor(t * 24.0);
    float jitter = (hash(vec2(line, frame)) - 0.5) * (0.0015 + 0.006 * Crackle);
    // now and then (more with low sanity) a torn band
    float tear = step(1.0 - 0.06 * Crackle, hash(vec2(floor(t * 6.0), 7.0)));
    float tearY = hash(vec2(floor(t * 6.0), 11.0));
    if (tear > 0.0 && abs(uv.y - tearY) < 0.04) jitter += 0.02 * (hash(vec2(line, frame + 3.0)) - 0.5);
    uv.x += jitter;
    vec2 q = (floor(uv * res) + 0.5) / res;

    float fringe = 1.0 / res.x;
    vec3 col;
    col.r = texture(InSampler, q + vec2(fringe, 0.0)).r;
    col.g = texture(InSampler, q).g;
    col.b = texture(InSampler, q - vec2(fringe, 0.0)).b;

    // faded, a little warm, like an old camera
    float grey = dot(col, vec3(0.299, 0.587, 0.114));
    col = mix(col, vec3(grey), 0.35);
    col *= vec3(1.04, 1.0, 0.9);
    col = (col - 0.5) * 1.08 + 0.5;

    // scanlines
    col *= 0.82 + 0.18 * sin(uv.y * res.y * 3.14159265 * 2.0);
    // the rolling band
    float band = 1.0 - smoothstep(0.0, 0.06, abs(fract(uv.y - t * 0.08) - 0.5));
    col += band * 0.04;
    // grain and static
    float n = hash(floor(uv * res) + vec2(frame * 1.7, frame * 3.1));
    col = mix(col, vec3(n), 0.05 + 0.18 * Crackle);
    if (tear > 0.0 && abs(uv.y - tearY) < 0.04) col = mix(col, vec3(n), 0.6);
    // darker towards the curved edges, a thin soft rim before the black
    col *= 1.0 - 0.45 * pow(clamp(r2 / 2.0, 0.0, 1.0), 1.6);
    col *= smoothstep(1.0, 0.985, outside);

    fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}
