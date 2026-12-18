#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:globals.glsl>

// "Old TV Camera" screen (Kerem's reference picture): a slightly bulging picture in a rounded-rectangle tube with
// black around it, strong red/blue fringes, grain, a heavy vignette, a warm faded tint and a wavy band rolling down.
// Applied after the HUD, so hotbar, health and sanity are inside the picture too. The lower the sanity, the more it
// crackles (Crackle 0..1).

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
    float aspect = InSize.x / InSize.y;
    vec2 c = texCoord * 2.0 - 1.0;

    // the tube: rounded rectangle, a little inside the screen edges, its sides bulging slightly outwards
    vec2 q = c * vec2(1.045, 1.075);
    float r2 = dot(c, c);
    q *= 1.0 - 0.035 * (1.0 - c.yx * c.yx);          // bulge: the middles of the sides reach further out
    vec2 qa = vec2(q.x * aspect, q.y);
    float rad = 0.32;
    vec2 box = vec2(aspect, 1.0) - rad;
    float sd = length(max(abs(qa) - box, 0.0)) - rad;  // < 0 inside the tube
    if (sd > 0.0) {
        fragColor = vec4(0.0, 0.0, 0.0, 1.0);
        return;
    }
    // the picture itself is curved like glass
    vec2 p = q * (1.0 - 0.04 * dot(q, q));
    vec2 uv = p * 0.5 + 0.5;

    // a wavy band rolling slowly down the picture, and small line jitter (more when it crackles)
    float frame = floor(t * 24.0);
    float bandY = fract(t * 0.07);
    float inBand = exp(-pow((uv.y - (1.0 - bandY)) * 22.0, 2.0));
    uv.x += inBand * 0.006 * sin(uv.y * 90.0 + t * 6.0);
    float line = floor(uv.y * InSize.y / 2.0);
    uv.x += (hash(vec2(line, frame)) - 0.5) * (0.0008 + 0.004 * Crackle);
    float tear = step(1.0 - 0.06 * Crackle, hash(vec2(floor(t * 6.0), 7.0)));
    float tearY = hash(vec2(floor(t * 6.0), 11.0));
    bool torn = tear > 0.0 && abs(uv.y - tearY) < 0.035;
    if (torn) uv.x += 0.02 * (hash(vec2(line, frame + 3.0)) - 0.5);

    // red / blue fringes (a few pixels, stronger to the sides)
    vec2 shift = vec2((2.5 + 2.0 * abs(c.x)) / InSize.x, 0.0);
    vec3 col;
    col.r = texture(InSampler, uv + shift).r;
    col.g = texture(InSampler, uv).g;
    col.b = texture(InSampler, uv - shift).b;

    // faded, warm, a little brown
    float grey = dot(col, vec3(0.299, 0.587, 0.114));
    col = mix(col, vec3(grey) * vec3(1.08, 1.0, 0.86), 0.45);
    col = (col - 0.5) * 1.1 + 0.5;
    // faint scanlines
    col *= 0.93 + 0.07 * sin(uv.y * InSize.y * 1.5708);
    col += inBand * 0.05;
    // grain and static
    float n = hash(floor(uv * InSize / 1.5) + vec2(frame * 1.7, frame * 3.1));
    col = mix(col, vec3(n), 0.07 + 0.18 * Crackle);
    if (torn) col = mix(col, vec3(n), 0.6);
    // heavy vignette, and a soft dark rim along the tube
    col *= 1.0 - 0.55 * pow(clamp(r2 / 2.0, 0.0, 1.0), 1.3);
    col *= smoothstep(0.0, -0.06, sd);

    fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}
