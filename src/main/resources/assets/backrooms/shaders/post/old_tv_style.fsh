#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:globals.glsl>

// "Old TV Camera" screen, second pass (after the HUD): the warm faded tint, scanlines, grain and static over the
// whole frame, HUD included, so the HUD keeps the style but stays in front (Kerem). Crackle 0..1 by sanity.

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
    float t = GameTime * 1200.0;
    float frame = floor(t * 24.0);
    vec2 uv = texCoord;
    vec3 col = texture(InSampler, uv).rgb;
    // the black around the tube stays black (only HUD drawn there gets the style)
    if (max(col.r, max(col.g, col.b)) < 0.004) {
        fragColor = vec4(0.0, 0.0, 0.0, 1.0);
        return;
    }
    // faded, warm, a little brown
    float grey = dot(col, vec3(0.299, 0.587, 0.114));
    col = mix(col, vec3(grey) * vec3(1.08, 1.0, 0.86), 0.42);
    col = (col - 0.5) * 1.08 + 0.5;
    // a little brighter than before (Kerem)
    col *= 1.18;
    // faint scanlines
    col *= 0.94 + 0.06 * sin(uv.y * InSize.y * 1.5708);
    // grain and static
    float n = hash(floor(uv * InSize / 1.5) + vec2(frame * 1.7, frame * 3.1));
    col = mix(col, vec3(n), 0.06 + 0.16 * Crackle);
    fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}
