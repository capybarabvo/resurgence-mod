#version 330

// The ready-made skies of the Visuals tab. PRESET chooses one, DETAIL (0..2) how fine it is.

#define TAU 6.2831853

in vec3 dir;
flat in vec4 look;
flat in vec2 clock;

out vec4 fragColor;

const int OCTAVES = 3 + DETAIL;

float hash(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

float hash(vec3 p) {
    p = fract(p * 0.1031);
    p += dot(p, p.zyx + 31.32);
    return fract((p.x + p.y) * p.z);
}

vec3 hash3(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yxz + 33.33);
    return fract((p.xxy + p.yxx) * p.zyx);
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x),
               mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);
}

float noise(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(mix(hash(i), hash(i + vec3(1, 0, 0)), f.x), mix(hash(i + vec3(0, 1, 0)), hash(i + vec3(1, 1, 0)), f.x), f.y),
               mix(mix(hash(i + vec3(0, 0, 1)), hash(i + vec3(1, 0, 1)), f.x), mix(hash(i + vec3(0, 1, 1)), hash(i + vec3(1, 1, 1)), f.x), f.y), f.z);
}

float fbm(vec2 p) {
    float v = 0.0;
    float a = 0.5;
    for (int i = 0; i < OCTAVES; i++) {
        v += a * noise(p);
        p = mat2(1.6, 1.2, -1.2, 1.6) * p + 7.3;
        a *= 0.5;
    }
    return v / (1.0 - a * 2.0);
}

float fbm(vec3 p) {
    float v = 0.0;
    float a = 0.5;
    for (int i = 0; i < OCTAVES; i++) {
        v += a * noise(p);
        p = p.zxy * 2.03 + 5.1;
        a *= 0.5;
    }
    return v / (1.0 - a * 2.0);
}

vec3 starLayer(vec3 d, float scale, float share, float size, float t) {
    vec3 cell = floor(d * scale);
    vec3 r = hash3(cell);
    if (r.x > share) {
        return vec3(0.0);
    }
    vec3 at = normalize((cell + 0.25 + 0.5 * hash3(cell + 17.0)) / scale);
    float away = length(d - at) * scale;
    float twinkle = 0.75 + 0.25 * sin(t * (1.0 + r.y * 3.0) + r.z * TAU);
    vec3 color = mix(vec3(1.0, 0.82, 0.66), vec3(0.68, 0.82, 1.0), r.z);
    return color * smoothstep(size, 0.0, away) * twinkle * (0.35 + 0.65 * r.y);
}

vec3 stars(vec3 d, float t) {
    return starLayer(d, 90.0, 0.16, 0.13, t) + starLayer(d, 38.0, 0.12, 0.10, t) * 1.7;
}

/** Around a point of the sky: x to the right, y up. Behind the back everything is far away. */
vec2 around(vec3 d, vec3 at) {
    vec3 right = normalize(cross(at, vec3(0.0, 1.0, 0.0)));
    vec3 up = cross(right, at);
    float z = dot(d, at);
    return z > 0.05 ? vec2(dot(d, right), dot(d, up)) / z : vec2(1000.0);
}

const vec3 FRONT = vec3(0.0, 0.0, -1.0);

#if PRESET == 0 // Aurora
vec3 sky(vec3 d, float t) {
    float h = max(d.y, 0.0);
    vec3 c = mix(vec3(0.020, 0.070, 0.110), vec3(0.006, 0.012, 0.045), sqrt(h)) + stars(d, t) * smoothstep(0.02, 0.3, d.y);
    if (d.y < 0.02) {
        return c;
    }
    int steps = 9 + 6 * DETAIL;
    vec2 flat_ = d.xz / (h + 0.16);
    vec2 bend = vec2(noise(flat_ * 0.55 + t * 0.05), noise(flat_ * 0.55 + 9.0 - t * 0.04)) * 1.5;
    float rays = 0.55 + 0.45 * noise((flat_ + bend) * 7.0 + t * 0.25);
    vec3 light = vec3(0.0);
    float jitter = hash(gl_FragCoord.xy) * 0.9;
    for (int i = 0; i < steps; i++) { // up through the curtains
        float k = (float(i) + jitter) / float(steps);
        vec2 p = flat_ * (0.65 + k * 0.42) + bend;
        float curtain = 1.0 - abs(noise(p * vec2(1.0, 2.1) + vec2(t * 0.03, 0.0)) * 2.0 - 1.0);
        vec3 color = mix(vec3(0.10, 1.0, 0.45), mix(vec3(0.10, 0.60, 0.95), vec3(0.75, 0.20, 0.90), k), smoothstep(0.1, 0.8, k));
        light += color * pow(curtain, 6.0) * rays * exp(-k * 2.6) * smoothstep(0.0, 0.08, k);
    }
    return c + light * 5.2 / float(steps) * smoothstep(0.02, 0.22, d.y);
}
#elif PRESET == 1 // Nebula
vec3 sky(vec3 d, float t) {
    vec3 p = d * 1.7 + vec3(0.0, t * 0.012, t * 0.008);
    float q = fbm(p + 3.0);
    float n = fbm(p * 1.5 + q * 2.2);
    float m = fbm(p * 2.4 - q * 1.4 + 11.0);
    vec3 c = vec3(0.012, 0.010, 0.040);
    c += vec3(0.42, 0.10, 0.62) * pow(smoothstep(0.32, 0.85, n), 1.6) * 1.25;
    c += vec3(0.05, 0.42, 0.66) * pow(smoothstep(0.38, 0.88, m), 1.8);
    c += vec3(1.00, 0.36, 0.48) * pow(smoothstep(0.52, 0.92, n * 0.6 + m * 0.5), 2.2) * 1.3;
    c *= 0.55 + 0.75 * q;
    return c + stars(d, t) * (1.0 - smoothstep(0.4, 1.0, n) * 0.6);
}
#elif PRESET == 2 // Milky Way
vec3 sky(vec3 d, float t) {
    const vec3 N = vec3(0.58, 0.42, 0.70);
    float off = dot(d, N);
    float band = exp(-off * off * 14.0);
    float dust = fbm(d * 5.5 + vec3(t * 0.004));
    float fine = fbm(d * 13.0 + 4.0);
    float core = pow(max(dot(d, normalize(vec3(-0.55, 0.62, -0.62))), 0.0), 5.0);
    vec3 c = mix(vec3(0.016, 0.022, 0.050), vec3(0.006, 0.008, 0.026), max(d.y, 0.0));
    vec3 glow = mix(vec3(0.30, 0.36, 0.62), vec3(1.00, 0.72, 0.48), clamp(core * 1.4, 0.0, 1.0));
    c += glow * band * (0.24 + 0.55 * core) * (0.45 + 1.1 * fine);
    float lane = exp(-off * off * 90.0) * smoothstep(0.42, 0.68, dust);
    c *= 1.0 - 0.80 * lane - 0.35 * band * smoothstep(0.5, 0.8, dust);
    c += starLayer(d, 170.0, 0.40 * band + 0.05, 0.20, t) * 0.8;
    return c + stars(d, t);
}
#elif PRESET == 3 // Deep Space
vec3 sky(vec3 d, float t) {
    float n = fbm(d * 1.6 + 8.0);
    vec3 c = vec3(0.004, 0.006, 0.016) + vec3(0.03, 0.05, 0.12) * smoothstep(0.45, 0.9, n);
    c += stars(d, t) * 1.15 + starLayer(d, 150.0, 0.14, 0.18, t) * 0.8;
    vec3 big = starLayer(d, 11.0, 0.10, 0.075, t);
    return c + big * 2.2 + big * big;
}
#elif PRESET == 4 // Black Hole
vec3 sky(vec3 d, float t) {
    vec3 at = normalize(vec3(0.0, 0.50, -1.0));
    vec2 p = around(d, at);
    p = mat2(0.94, 0.34, -0.34, 0.94) * p;
    float r = length(p);
    vec3 c = vec3(0.004, 0.004, 0.010);
    if (r < 900.0) { // the stars behind are pushed outwards
        vec3 bent = normalize(d + (at - d) * 0.030 / max(r * r, 0.03));
        c += stars(bent, t) * smoothstep(0.17, 0.24, r);
    } else {
        c += stars(d, t);
    }
    vec2 q = vec2(p.x, p.y * 4.6);
    float rr = length(q);
    float a = atan(q.y, q.x);
    float swirl = fbm(vec2(rr * 13.0 - t * 0.20, sin(a + t * 0.6 / (0.3 + rr)) * 1.6 + 5.0));
    float disk = smoothstep(0.26, 0.34, rr) * exp(-max(rr - 0.34, 0.0) * 4.2) * (0.35 + 1.1 * swirl);
    float bright = 1.0 + 0.75 * -p.x / max(rr, 0.1); // the side that comes closer
    vec3 hot = mix(vec3(1.00, 0.42, 0.10), vec3(1.00, 0.90, 0.72), smoothstep(0.75, 0.25, rr));
    float halo = exp(-abs(r - 0.225) * 46.0) * 1.1 + exp(-abs(r - 0.255) * 17.0) * 0.38;
    c += hot * halo * bright;
    if (r < 0.205 && p.y > 0.0) {
        c = vec3(0.0); // the disk passes behind the hole on this side
        disk = 0.0;
    } else if (r < 0.205) {
        c = vec3(0.0);
    }
    vec3 glow = hot * disk * bright * 1.5;
    return c + glow / (1.0 + 0.55 * max(glow.g, 0.0));
}
#elif PRESET == 5 // Golden Hour
vec3 sky(vec3 d, float t) {
    float h = clamp(d.y, 0.0, 1.0);
    vec3 at = normalize(vec3(0.0, 0.10, -1.0));
    float s = max(dot(d, at), 0.0);
    vec3 c = mix(vec3(1.00, 0.55, 0.26), vec3(0.86, 0.36, 0.40), smoothstep(0.0, 0.20, h));
    c = mix(c, vec3(0.32, 0.26, 0.52), smoothstep(0.12, 0.50, h));
    c = mix(c, vec3(0.08, 0.11, 0.30), smoothstep(0.40, 1.0, h));
    c = mix(c, c * vec3(0.72, 0.70, 0.95), 0.6 * smoothstep(0.6, -0.8, dot(d, at)));
    vec2 p = d.xz / (h + 0.16);
    float cloud = smoothstep(0.50, 0.80, fbm(p * vec2(0.55, 1.35) + vec2(t * 0.020, 0.0)));
    float under = smoothstep(0.50, 0.90, fbm(p * vec2(0.55, 1.35) + vec2(t * 0.020, 0.18)));
    vec3 lit = mix(vec3(0.50, 0.24, 0.38), vec3(1.00, 0.70, 0.42), clamp(pow(s, 3.0) + 0.35 - under * 0.4, 0.0, 1.0));
    c = mix(c, lit, cloud * 0.85 * smoothstep(0.02, 0.18, d.y));
    c += vec3(1.00, 0.62, 0.28) * (pow(s, 24.0) * 0.45 + pow(s, 260.0) * 0.6) * (1.0 - cloud * 0.5);
    c = mix(c, vec3(1.00, 0.95, 0.80), smoothstep(0.99900, 0.99935, s));
    return c + stars(d, t) * smoothstep(0.55, 1.0, h) * 0.5;
}
#elif PRESET == 6 // Synthwave
vec3 sky(vec3 d, float t) {
    float h = max(d.y, 0.0);
    vec3 c = mix(vec3(0.72, 0.10, 0.55), vec3(0.16, 0.03, 0.34), smoothstep(0.0, 0.32, h));
    c = mix(c, vec3(0.03, 0.01, 0.12), smoothstep(0.25, 0.85, h));
    c += stars(d, t) * smoothstep(0.10, 0.4, h);
    vec2 p = around(d, normalize(vec3(0.0, 0.24, -1.0)));
    float r = length(p);
    c += vec3(1.00, 0.20, 0.55) * exp(-max(r - 0.30, 0.0) * 5.5) * 0.45;
    float k = (p.y + 0.30) / 0.60;
    float gap = fract(k * 11.0 - t * 0.12);
    float cut = k < 0.62 ? smoothstep(0.50 - k * 0.72, 0.54 - k * 0.72, gap) : 1.0;
    vec3 sun = mix(vec3(1.00, 0.12, 0.52), vec3(1.00, 0.86, 0.30), smoothstep(0.1, 0.95, k));
    c = mix(c, sun, smoothstep(0.302, 0.298, r) * cut);
    float around_ = atan(d.x, -d.z);
    float ridge = 0.035 + 0.085 * abs(noise(vec2(around_ * 5.0, 3.0)) - 0.35) + 0.03 * noise(vec2(around_ * 17.0, 8.0));
    float up = d.y - ridge;
    c = mix(c, vec3(0.05, 0.01, 0.14), smoothstep(0.003, -0.003, up));
    c += vec3(0.20, 0.90, 1.00) * exp(-abs(up) * 260.0) * 0.8;
    if (d.y < 0.0) {
        vec2 g = d.xz / -d.y * 1.6 + vec2(0.0, -t * 0.9);
        vec2 w = fwidth(g) + 0.02;
        vec2 l = smoothstep(w * 1.6, vec2(0.0), abs(fract(g - 0.5) - 0.5));
        c = vec3(0.05, 0.01, 0.14) + vec3(1.00, 0.15, 0.75) * max(l.x, l.y) * smoothstep(0.0, 0.10, -d.y);
    }
    return c;
}
#elif PRESET == 7 // Deep Sea
vec3 sky(vec3 d, float t) {
    float h = d.y;
    vec3 c = mix(vec3(0.010, 0.110, 0.200), vec3(0.050, 0.420, 0.560), smoothstep(-0.2, 1.0, h));
    vec2 p = d.xz / (max(h, 0.0) + 0.22) * 1.7;
    float net = 0.0;
    vec2 q = p;
    for (int i = 0; i < 3; i++) { // light that the waves bundle
        q += vec2(sin(q.y * 1.7 + t * 0.7 + float(i) * 2.1), cos(q.x * 1.5 - t * 0.6)) * 0.55;
        float n = noise(q * 1.3 + float(i) * 5.0 + t * 0.12);
        net += pow(1.0 - abs(n * 2.0 - 1.0), 7.0);
    }
    c += vec3(0.45, 0.95, 0.95) * net * 0.22 * smoothstep(0.02, 0.75, h);
    float a = atan(d.x, -d.z);
    float rays = noise(vec2(a * 9.0 + sin(t * 0.13) * 1.5, t * 0.20)) * noise(vec2(a * 21.0 - t * 0.11, 4.0));
    c += vec3(0.30, 0.75, 0.85) * rays * 0.42 * smoothstep(0.0, 0.45, h) * smoothstep(1.0, 0.45, h);
    vec3 cell = floor(vec3(a * 22.0, h * 26.0 - t * 0.5, 1.0));
    vec2 f = fract(vec2(a * 22.0, h * 26.0 - t * 0.5)) - 0.3 - 0.4 * hash3(cell).yz;
    c += vec3(0.6, 0.95, 1.0) * smoothstep(0.10, 0.0, length(f)) * step(hash(cell), 0.07) * 0.35;
    return c;
}
#elif PRESET == 8 // Cotton Candy
vec3 sky(vec3 d, float t) {
    float h = clamp(d.y, 0.0, 1.0);
    vec3 c = mix(vec3(1.00, 0.74, 0.80), vec3(0.72, 0.66, 0.96), smoothstep(0.0, 0.35, h));
    c = mix(c, vec3(0.42, 0.62, 0.96), smoothstep(0.30, 1.0, h));
    vec2 p = d.xz / (h + 0.20) * 0.85 + vec2(t * 0.022, t * 0.008);
    float n = fbm(p + fbm(p * 1.7) * 0.55);
    float shade = fbm(p + vec2(0.10, 0.16) + fbm(p * 1.7) * 0.55);
    float cloud = smoothstep(0.42, 0.66, n);
    vec3 puff = mix(vec3(0.94, 0.62, 0.80), vec3(1.00, 0.95, 0.97), clamp(0.62 + (n - shade) * 4.5, 0.0, 1.0));
    c = mix(c, puff, cloud * 0.92 * smoothstep(0.0, 0.16, d.y));
    return c + stars(d, t) * 0.55 * smoothstep(0.5, 1.0, h) * (1.0 - cloud);
}
#elif PRESET == 9 // Thunderstorm
vec3 sky(vec3 d, float t) {
    float h = max(d.y, 0.0);
    vec2 p = d.xz / (h + 0.18) * 0.9 + vec2(t * 0.05, t * 0.02);
    float q = fbm(p * 0.8);
    float n = fbm(p * 1.3 + q * 1.8 + t * 0.02);
    vec3 c = mix(vec3(0.045, 0.052, 0.070), vec3(0.230, 0.250, 0.300), pow(n, 1.6) * 1.2);
    c = mix(vec3(0.150, 0.165, 0.200), c, smoothstep(0.0, 0.25, h));
    for (int i = 0; i < 2; i++) {
        float beat = t / (3.1 + 2.3 * float(i)) + float(i) * 0.37;
        float id = floor(beat);
        vec3 r = hash3(vec3(id, float(i) * 7.0, 3.0));
        float age = fract(beat) * (3.1 + 2.3 * float(i));
        float flash = r.x < 0.7 ? exp(-age * 7.0) + 0.7 * exp(-abs(age - 0.22) * 16.0) : 0.0;
        if (flash > 0.01) {
            float a = r.y * TAU;
            vec3 at = normalize(vec3(sin(a), 0.32 + 0.3 * r.z, cos(a)));
            float near = max(dot(d, at), 0.0);
            c += vec3(0.62, 0.68, 1.00) * flash * pow(near, 5.0) * (0.25 + 1.2 * n) * 0.9;
            vec2 b = around(d, normalize(vec3(sin(a), 0.0, cos(a))));
            float bend = (noise(vec2(b.y * 9.0, id)) - 0.5) * 0.22 + (noise(vec2(b.y * 34.0, id + 5.0)) - 0.5) * 0.05;
            float bolt = exp(-abs(b.x - bend) * 190.0) + 0.25 * exp(-abs(b.x - bend) * 26.0);
            c += vec3(0.80, 0.84, 1.00) * bolt * flash * 2.2 * smoothstep(0.55, 0.35, b.y) * step(0.0, b.y);
        }
    }
    return c;
}
#elif PRESET == 10 // Digital Rain
vec3 sky(vec3 d, float t) {
    vec3 c = vec3(0.000, 0.022, 0.012);
    float a = atan(d.x, -d.z) / TAU + 0.5;
    float y = d.y / (length(d.xz) + 0.25);
    for (int i = 0; i < 2; i++) {
        float n = i == 0 ? 150.0 : 90.0;
        vec2 p = vec2(a * n, y * n * 0.16);
        float column = floor(p.x);
        float speed = 3.0 + 7.0 * hash(vec2(column, float(i) * 9.0 + 1.0));
        float row = floor(p.y);
        float drop = fract((row + t * speed) / (18.0 + 22.0 * hash(vec2(column, 4.0))) + hash(vec2(column, 7.0)));
        float trail = pow(1.0 - drop, 3.5);
        vec2 f = fract(p);
        vec2 dot_ = floor(f * vec2(5.0, 6.0));
        float tick = floor(t * (0.6 + 3.0 * hash(vec2(column, row))) );
        float on = step(0.50, hash(vec3(column * 7.0 + dot_.x, row * 9.0 + dot_.y, tick)));
        on *= step(0.5, dot_.x) * step(0.5, dot_.y);
        vec3 color = mix(vec3(0.10, 0.95, 0.42), vec3(0.80, 1.00, 0.90), smoothstep(0.06, 0.0, drop));
        c += color * on * trail * (i == 0 ? 0.55 : 0.95);
    }
    return c * smoothstep(1.0, 0.65, abs(d.y)) + vec3(0.0, 0.05, 0.03) * exp(-abs(d.y) * 5.0);
}
#else // Ringed Planet
vec3 sky(vec3 d, float t) {
    float n = fbm(d * 2.0 + 2.0);
    vec3 c = vec3(0.010, 0.012, 0.040) + vec3(0.10, 0.07, 0.24) * smoothstep(0.35, 0.9, n);
    c += vec3(0.05, 0.12, 0.22) * exp(-max(d.y, 0.0) * 5.0);
    c += stars(d, t);
    const vec3 SUN = vec3(-0.68, 0.50, 0.54);
    vec2 p = around(d, normalize(vec3(0.0, 0.52, -1.0)));
    if (length(p) < 3.0) {
        p = mat2(0.92, -0.39, 0.39, 0.92) * p;
        float r = length(p) / 0.30;
        vec2 q = vec2(p.x, p.y * 3.6) / 0.30;
        float rr = length(q);
        float bands = 0.55 + 0.45 * noise(vec2(rr * 26.0, 1.0));
        float ring = smoothstep(1.30, 1.36, rr) * smoothstep(2.25, 2.10, rr) * bands * (1.0 - 0.8 * smoothstep(0.03, 0.0, abs(rr - 1.86)));
        vec3 ringColor = mix(vec3(0.85, 0.70, 0.55), vec3(0.60, 0.62, 0.80), smoothstep(1.4, 2.1, rr));
        bool front = p.y < 0.0;
        if (!front) {
            c = mix(c, ringColor, ring * 0.85);
        }
        if (r < 1.0) {
            vec3 s = vec3(p / 0.30, sqrt(1.0 - r * r));
            float lat = s.y + 0.05 * fbm(vec2(s.x * 2.5 + t * 0.05, s.y * 9.0));
            vec3 land = mix(vec3(0.92, 0.62, 0.42), vec3(0.62, 0.32, 0.40), noise(vec2(lat * 9.0, 2.0)));
            land = mix(land, vec3(0.98, 0.86, 0.70), smoothstep(0.55, 0.85, noise(vec2(lat * 21.0, 6.0))) * 0.6);
            float light = clamp(dot(s, SUN), 0.0, 1.0);
            float dark = smoothstep(0.10, 0.0, abs(s.y - 0.16 + 0.10 * s.x)) * 0.45; // the rings throw a shadow
            c = mix(c, land * (light * (1.0 - dark) * 1.15 + 0.03), smoothstep(1.0, 0.985, r));
        }
        c += vec3(0.95, 0.70, 0.55) * exp(-max(r - 1.0, 0.0) * 14.0) * step(1.0, r) * 0.28 * clamp(0.5 + dot(normalize(p), SUN.xy), 0.0, 1.0);
        if (front) {
            c = mix(c, ringColor * (r < 1.0 ? 0.95 : 0.85), ring * 0.88);
        }
    }
    vec2 m = around(d, normalize(vec3(cos(t * 0.01) * 0.9, 0.75, -0.9))) / 0.055;
    float mr = length(m);
    if (mr < 1.0) {
        vec3 s = vec3(m, sqrt(1.0 - mr * mr));
        c = vec3(0.72, 0.74, 0.80) * (0.6 + 0.4 * noise(s * 5.0)) * (clamp(dot(s, SUN), 0.0, 1.0) * 1.1 + 0.02);
    }
    return c;
}
#endif

vec3 shootingStars(vec3 d, float t) {
    vec3 c = vec3(0.0);
    for (int i = 0; i < 3; i++) {
        float every = 2.7 + 1.9 * float(i);
        float beat = t / every + float(i) * 0.31;
        vec3 r = hash3(vec3(floor(beat), float(i) * 13.0, 1.0));
        float age = fract(beat) * every;
        if (r.x > 0.75 || age > 1.2) {
            continue;
        }
        float a = r.y * TAU;
        vec2 p = around(d, normalize(vec3(sin(a), 0.75 + r.z * 0.6, cos(a))));
        float turn = -0.5 - r.x * 1.6;
        p = mat2(cos(turn), -sin(turn), sin(turn), cos(turn)) * p;
        float head = age * 1.5 - 0.7;
        float back = head - p.x;
        if (back < 0.0 || back > 2.0) {
            continue;
        }
        float line = smoothstep(0.0045, 0.0, abs(p.y) * (1.0 + 2.0 * back)) * exp(-back * 7.0);
        c += vec3(0.85, 0.92, 1.0) * line * sin(clamp(age / 1.2, 0.0, 1.0) * 3.14159) * 1.5;
    }
    return c;
}

void main() {
    vec3 d = normalize(dir);
    vec3 c = sky(d, clock.x);
    if (clock.y > 0.5) {
        c += shootingStars(d, clock.x);
    }
    // Hue turns around the grey axis, then saturation and brightness.
    float a = look.x * TAU;
    const vec3 K = vec3(0.57735);
    c = c * cos(a) + cross(K, c) * sin(a) + K * dot(K, c) * (1.0 - cos(a));
    c = mix(vec3(dot(c, vec3(0.299, 0.587, 0.114))), c, look.y) * look.z;
    // Half a step of noise against bands in the dark gradients.
    c += (hash(gl_FragCoord.xy) - 0.5) / 255.0;
    fragColor = vec4(clamp(c, 0.0, 1.0), look.w);
}
