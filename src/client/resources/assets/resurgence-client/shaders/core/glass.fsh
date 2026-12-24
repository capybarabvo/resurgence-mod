#version 330

// Liquid glass for one rounded rectangle. The bending of the light at the edge (Snell's law on a round
// bevel), the color fringes, the fresnel glow and the glare come from ReGlass by RedxAx (MIT), the limits
// for the brightness behind the glass, which keep text readable, from WalksyLib by Walksy (MIT).

uniform sampler2D Sampler0; // what is behind, slightly blurred
uniform sampler2D Sampler1; // what is behind, frosted

in vec2 local;
in vec4 clip;
flat in vec4 tint;
flat in vec2 halfSize;
flat in float radius;
flat in vec3 tone;
flat in vec3 look;
flat in float unit;
flat in float fade;

out vec4 fragColor;

const vec2 LIGHT = vec2(-0.6, -0.8); // from the top left; y goes down like in the GUI

float box(vec2 p) {
    vec2 q = abs(p) - halfSize + radius;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - radius;
}

vec2 normalAt(vec2 p) {
    vec2 q = abs(p) - halfSize + radius;
    vec2 n = (q.x > 0.0 && q.y > 0.0) ? normalize(q) : (q.x > q.y ? vec2(1.0, 0.0) : vec2(0.0, 1.0));
    return n * vec2(p.x < 0.0 ? -1.0 : 1.0, p.y < 0.0 ? -1.0 : 1.0);
}

vec3 behind(vec2 uv) {
    return mix(texture(Sampler0, uv).rgb, texture(Sampler1, uv).rgb, look.x);
}

void main() {
    float d = box(local);
    float cover = clamp(0.5 - d, 0.0, 1.0);

    float shadow = 0.0;
    if (tone.z > 0.0 && cover < 1.0) {
        float away = max(box(local - vec2(0.0, 2.5 * unit)), 0.0) / unit;
        shadow = tone.z * exp(-away / 4.5) * (1.0 - smoothstep(9.0, 14.0, away));
    }
    if (cover <= 0.0) {
        fragColor = vec4(0.0, 0.0, 0.0, shadow * fade);
        return;
    }

    float depth = max(-d, 0.0);
    vec2 n = normalAt(local);
    float bevel = min(11.0 * unit, min(halfSize.x, halfSize.y));
    float x = clamp(1.0 - depth / bevel, 0.0, 1.0);

    // Entering the round edge: the light is bent towards the middle, a bit more for blue than for red.
    float in_ = asin(x * x * 0.98);
    float bend = tan(in_ - asin(sin(in_) / 1.45)) * look.y;
    vec2 size = vec2(textureSize(Sampler0, 0)) * 2.0;
    vec2 uv = clip.xy / clip.w * 0.5 + 0.5;
    vec2 shift = vec2(-n.x, n.y) * bend * 34.0 * unit / size;
    vec3 c = behind(uv + shift);
#ifndef PLAIN
    if (bend > 0.004) {
        c.r = behind(uv + shift * 0.88).r;
        c.b = behind(uv + shift * 1.12).b;
    }
#endif

    // Keeps the brightness between two limits, so that the text on top is always readable.
    float l = dot(c, vec3(0.299, 0.587, 0.114));
    c = clamp(mix(tone.x, tone.y, l) + (c - l) * 1.25, 0.0, 1.0);
    c = mix(c, tint.rgb, tint.a);

    // Light: a soft glow along the edge, the thin lit rim, and a sheen that fades from the top.
    float facing = dot(n, LIGHT);
    float glare = 0.24 + 0.76 * pow(max(facing, 0.0), 1.6) + 0.42 * pow(max(-facing, 0.0), 2.0);
    float line = 1.0 - smoothstep(0.35 * unit, 1.15 * unit, depth);
    float glow = pow(x, 5.0) * 0.20;
    float sheen = 0.045 * smoothstep(0.2, -1.0, local.y / halfSize.y);
    c = mix(c, vec3(1.0), clamp((line * 0.85 + glow) * glare * look.z + sheen * look.z, 0.0, 1.0));

    float a = cover + shadow * (1.0 - cover);
    fragColor = vec4(c * cover / a, a * fade);
}
