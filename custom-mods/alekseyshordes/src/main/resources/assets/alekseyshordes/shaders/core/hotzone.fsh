#version 150

// Everything you see in a hot zone (HotZoneFx.java). It only repaints the finished picture, so nothing in the world changes.
// SkyPass 1 paints the zone's sky before the land is drawn, and SkyPass 2 the sick night outside the zones;
// SkyPass 0 repaints the whole picture afterwards.

uniform sampler2D Sampler0; // the picture
uniform sampler2D Sampler1; // its depth
uniform sampler2D Sampler2; // the normal sky, kept while you cross the border
uniform mat4 ToWorld;       // screen to world, seen from the camera
uniform vec3 Cam;
uniform float Time;
uniform int SkyPass;
uniform float Strength;     // 0..1, everything
uniform float Bend;         // 0 = nothing on screen moves out of place
uniform float Sky, Fog, Light, Colors; // 0..1 each
uniform float Edge;         // 0..1, how close the border is from outside
uniform float Cross;        // 0 = normal world, 1 = hot zone, between = on the border
uniform float Planet;       // half the planet's width inside a zone, as an angle in radians
uniform vec2 Hang;          // where it hangs next to the sun: right, up; 0 0 = right in front of it
uniform float Week;         // 0..1, how green the nights outside have become
uniform float Horde;        // 0..1, a horde night: deep red
uniform float Night;        // 0 = day, 1 = night
uniform vec3 SunDir;
uniform vec3 SunColor;
uniform vec3 RippleAt;      // where the ripples start, seen from the camera
uniform float RippleAge;    // seconds, below 0 = none
uniform int RippleLook;     // 0 virus, 1 red inversion, 2 changing colors
uniform vec3 PulseAt;       // middle of the pulse, seen from the camera
uniform float PulseAge;     // seconds, below 0 = none

in vec2 uv;
out vec4 fragColor;

const vec3 HAZE = vec3(0.26, 0.42, 0.14);       // the fog, and the sky at the horizon
const vec3 VIRUS = vec3(0.45, 1.0, 0.12);
const vec3 LUM = vec3(0.299, 0.587, 0.114);

float hash(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yxz + 33.33);
    return fract((p.x + p.y) * p.z);
}

float noise(vec3 p) {
    vec3 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(mix(hash(i), hash(i + vec3(1, 0, 0)), f.x), mix(hash(i + vec3(0, 1, 0)), hash(i + vec3(1, 1, 0)), f.x), f.y),
               mix(mix(hash(i + vec3(0, 0, 1)), hash(i + vec3(1, 0, 1)), f.x), mix(hash(i + vec3(0, 1, 1)), hash(i + vec3(1, 1, 1)), f.x), f.y), f.z);
}

float fbm(vec3 p) {
    float v = 0.0, a = 0.5;
    for (int i = 0; i < 4; i++) { v += a * noise(p); p = p * 2.03 + 17.1; a *= 0.5; }
    return v / 0.9375;
}

vec3 hue(vec3 c, float a) {
    vec3 k = vec3(0.57735);
    return c * cos(a) + cross(k, c) * sin(a) + k * dot(k, c) * (1.0 - cos(a));
}

vec3 rainbow(float t) { return 0.5 + 0.5 * cos(6.28318 * (t + vec3(0.0, 0.33, 0.67))); }

/** Fog color in this direction: brighter toward the hidden sun. */
vec3 haze(vec3 d) {
    float glow = pow(max(dot(normalize(d.xz + 1e-5), normalize(SunDir.xz)), 0.0), 5.0);
    return HAZE * 0.8 + (SunColor * 0.16 + HAZE * 0.25) * glow;
}

/** Flat axes on the face of the planet, seen from the camera. */
struct Disc { vec3 mid, px, py; vec2 q; vec3 dir; float r; };

/** The planet's disc in square pixels, like the ones on Minecraft's own sun. size = half its width, in radians. */
Disc disc(vec3 d, vec3 mid, float size) {
    Disc o;
    o.mid = mid;
    o.px = normalize(cross(mid, vec3(0.0, 1.0, 0.001)));
    o.py = cross(o.px, mid);
    float ahead = dot(d, mid), n = max(floor(size * 93.0), 14.0);
    o.q = vec2(9.0);
    o.dir = d;
    if (ahead > 0.05) {
        o.q = (floor(vec2(dot(d, o.px), dot(d, o.py)) / ahead / tan(size) * n) + 0.5) / n;
        o.dir = normalize(mid + (o.px * o.q.x + o.py * o.q.y) * tan(size));
    }
    o.r = length(o.q);
    return o;
}

/** Their world: night side toward us, blight glowing in its cracks. */
vec3 ground(Disc o, float veins) {
    vec3 s = vec3(o.q, sqrt(max(1.0 - o.r * o.r, 0.0))) * 2.1 + vec3(Time * 0.004, 3.0, 0.0);
    float land = fbm(s * 1.3 + 0.6 * fbm(s * 2.0));
    float vein = 1.0 - abs(2.0 * fbm(s * 1.7 + 9.0) - 1.0);
    vein = pow(clamp(vein, 0.0, 1.0), 14.0) * smoothstep(0.42, 0.60, land);
    return mix(vec3(0.028, 0.040, 0.042), vec3(0.105, 0.130, 0.095), smoothstep(0.35, 0.7, land))
            + VIRUS * vein * veins * (0.8 + 0.2 * sin(Time * 0.6 + land * 20.0));
}

vec3 zoneSky(vec3 d) {
    float up = d.y;
    // the planet hangs so that the sun stays behind the same spot of it, however big it is
    vec3 right = normalize(cross(SunDir, vec3(0, 1, 0))), top = cross(right, SunDir);
    Disc o = disc(d, normalize(SunDir + (right * Hang.x + top * Hang.y) * tan(Planet)), Planet);

    // the sick sky and its slow clouds
    vec3 col = mix(haze(d), vec3(0.055, 0.105, 0.075), smoothstep(0.0, 0.55, up));
    col = mix(col, vec3(0.018, 0.035, 0.040), smoothstep(0.4, 1.0, up));
    vec2 cp = d.xz / (max(up, 0.0) + 0.18);
    float cl = fbm(vec3(floor(cp * 14.0) / 14.0 * 1.6 + vec2(Time * 0.012, 0.0), Time * 0.02));
    cl = smoothstep(0.45, 0.80, cl) * smoothstep(0.0, 0.12, up);

    // the corona: the sun's light spilling round the planet
    float sd = acos(clamp(dot(o.dir, SunDir), -1.0, 1.0));
    vec3 sv = o.dir - SunDir;
    float ang = atan(dot(sv, top), dot(sv, right));
    float rays = 0.65 + 0.35 * noise(vec3(cos(ang) * 4.0, sin(ang) * 4.0, Time * 0.10));
    vec2 toSun = normalize(vec2(dot(SunDir, o.px), dot(SunDir, o.py)) + 1e-5);
    float side = mix(0.80 + 0.15 * rays, max(dot(normalize(o.q + 1e-5), toSun), 0.0), smoothstep(0.0, 0.3, length(Hang)));
    float corona = exp(-sd * 3.6) * rays * 1.1 + exp(-sd * 16.0) * 1.6 + exp(-max(o.r - 1.0, 0.0) * 9.0) * pow(side, 3.0) * rays * 0.7;
    col += SunColor * corona;
    col = mix(col, vec3(0.10, 0.15, 0.06) + SunColor * exp(-sd * 3.0) * 0.55, cl * 0.55);

    if (o.r < 1.0) {
        vec3 body = ground(o, 0.55) * (0.75 + 1.1 * side * o.r);
        body += HAZE * 0.25 * pow(1.0 - sqrt(1.0 - o.r * o.r), 2.0); // its thin air
        body += SunColor * (pow(side, 4.0) * smoothstep(0.90, 1.0, o.r) * 1.6 + pow(side, 24.0) * smoothstep(0.80, 1.0, o.r)); // lit rim
        col = mix(haze(d), body, smoothstep(-0.02, 0.22, up) * 0.92); // sinks into the fog
    }
    return mix(haze(d), col, smoothstep(-0.02, 0.10, up));
}

/** Outside the zones: slow curtains of light over the night sky, greener each week and red when a horde comes. */
vec4 nightSky(vec3 d) {
    float up = max(d.y, 0.0), low = exp(-up * 3.2);
    vec2 at = d.xz / (up + 0.35);
    float fold = fbm(vec3(at * 1.3, Time * 0.03));
    float curtain = pow(noise(vec3(at.x * 2.0 + fold * 5.0, at.y * 1.2 - fold * 3.0, Time * 0.05)), 2.0) * smoothstep(0.02, 0.35, up);
    vec3 green = mix(vec3(0.05, 0.17, 0.05), vec3(0.16, 0.60, 0.14), curtain);
    vec3 red = mix(vec3(0.30, 0.025, 0.02), vec3(0.75, 0.07, 0.04), curtain);
    float much = max(Week, Horde);
    float cover = mix(0.25 + 0.55 * curtain, 0.85, low) * Night + 0.18 * low * (1.0 - Night);
    return vec4(mix(green, red, Horde), clamp(cover * much, 0.0, 1.0) * Strength);
}

vec3 toWorld(vec2 at, float depth) {
    vec4 p = ToWorld * vec4(at * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    return p.xyz / p.w;
}

/** Which way the block face at this pixel looks. */
vec3 faceNormal(vec2 at, vec3 p) {
    vec2 px = 1.0 / vec2(textureSize(Sampler1, 0));
    vec3 a = toWorld(at + vec2(px.x, 0), texture(Sampler1, at + vec2(px.x, 0)).r) - p;
    vec3 b = p - toWorld(at - vec2(px.x, 0), texture(Sampler1, at - vec2(px.x, 0)).r);
    vec3 c = toWorld(at + vec2(0, px.y), texture(Sampler1, at + vec2(0, px.y)).r) - p;
    vec3 e = p - toWorld(at - vec2(0, px.y), texture(Sampler1, at - vec2(0, px.y)).r);
    vec3 dx = dot(a, a) < dot(b, b) ? a : b, dy = dot(c, c) < dot(e, e) ? c : e;
    return normalize(cross(dx, dy) + 1e-9);
}

/** Slow patches of drifting color that stay put in the world. */
vec3 drift(vec3 c, vec3 w, float amount) {
    float n = noise(w / 13.0 + Time * 0.05) + noise(w / 5.0 - Time * 0.04) * 0.4 - 0.7;
    vec3 shifted = hue(c, n * 3.2);
    float g = dot(c, LUM);
    shifted = mix(shifted, g * (0.6 + 0.8 * rainbow(n * 0.7 + Time * 0.015)), 0.30);
    return mix(c, max(shifted, 0.0), amount);
}

/** The picture at this spot, as the hot zone shows it (zone 1) or as the normal world does (zone 0). */
vec3 world(vec2 at, float zone) {
    vec3 c = texture(Sampler0, at).rgb;
    float depth = texture(Sampler1, at).r;
    vec3 p = toWorld(at, depth);
    vec3 d = normalize(p);
    float dist = length(p);
    bool sky = depth >= 1.0;
    if (zone < 0.5) {
        if (sky && Cross > 0.0 && Sky > 0.0) c = texture(Sampler2, at).rgb;
        if (sky) return c;
        c = drift(c, p + Cam, Edge * Colors * 0.45 * Strength);
        vec3 tinted = mix(vec3(dot(c, LUM)), c, 0.45) * mix(vec3(0.75, 1.30, 0.70), vec3(1.75, 0.55, 0.50), Horde);
        return mix(c, tinted, max(Week * 0.8, Horde) * Night * Strength);
    }
    if (!sky) {
        c = drift(c, p + Cam, Colors * 0.75 * Strength);
        float g = dot(c, LUM);
        vec3 lit = mix(vec3(g), c, 0.55) * vec3(0.72, 0.92, 0.62);
        float face = max(dot(faceNormal(at, p), SunDir), 0.0);
        lit *= 0.80 + face * SunColor * 0.9;
        c = mix(c, lit, Light * Strength);
        float roll = 0.75 + 0.5 * noise((p + Cam) * vec3(0.06, 0.12, 0.06) + vec3(Time * 0.10, -Time * 0.03, 0.0));
        float low = mix(1.0, 1.5, exp(-max(p.y + 1.0, 0.0) / 7.0));
        float f = 1.0 - exp(-max(dist - 5.0, 0.0) * 0.0115 * roll * low);
        c = mix(c, haze(d), f * Fog * Strength);
    }
    return c;
}

const float PULSE = 75.0; // how far the pulse reaches, in blocks

/** Lightning crawling over the pulse. n = direction from its middle. */
float crackle(vec3 n) {
    float step = floor(Time * 9.0), v = 0.0;
    for (int i = 0; i < 2; i++) { // two sets of bolts that hand over to each other, so nothing blinks
        float k = step + float(i);
        float bolt = 1.0 - abs(2.0 * noise(n * 7.0 + 1.6 * vec3(noise(n * 19.0 + k), noise(n * 17.0 - k), 0.0) + k * 3.7) - 1.0);
        v += pow(bolt, 26.0) * (i == 0 ? 1.0 - fract(Time * 9.0) : fract(Time * 9.0));
    }
    return v * smoothstep(0.42, 0.62, noise(n * 3.0 + floor(Time * 2.0) * 0.4 + 5.0));
}

/** The skin of the pulse where the view ray crosses it: x = brightness of its edge, y = lightning. */
vec2 skin(vec3 ray, float radius, float dist) {
    float b = dot(ray, PulseAt), h = b * b - dot(PulseAt, PulseAt) + radius * radius;
    if (h <= 0.0) return vec2(0.0);
    vec2 v = vec2(0.0);
    h = sqrt(h);
    for (int i = 0; i < 2; i++) {
        float t = i == 0 ? b - h : b + h;
        if (t <= 0.0 || t > dist) continue; // behind you, or behind a building
        vec3 n = (ray * t - PulseAt) / radius;
        v += vec2(0.05 + pow(1.0 - abs(dot(n, ray)), 3.0), crackle(n)) * smoothstep(0.0, 6.0, t);
    }
    return v;
}

void main() {
    vec3 ray = normalize(toWorld(uv, 1.0));
    if (SkyPass == 1) {
        fragColor = vec4(zoneSky(ray), Sky * Strength);
        return;
    }
    if (SkyPass == 2) {
        fragColor = nightSky(ray);
        return;
    }
    vec2 size = vec2(textureSize(Sampler0, 0));
    vec2 mid = (uv - 0.5) * vec2(size.x / size.y, 1.0);
    // nothing ever moves around the crosshair, so what you aim at is where it looks
    float away = smoothstep(0.10, 0.42, length(mid)) * Bend * Strength;
    vec2 at = uv;

    // chaos ripples: rings that run out through the world from one spot
    float ring = 0.0, crest = 0.0;
    if (RippleAge >= 0.0) {
        float depth = texture(Sampler1, uv).r;
        vec3 p = depth >= 1.0 ? ray * 60.0 : toWorld(uv, depth);
        float far = distance(p, RippleAt);
        far += (fbm(p * 0.22 + Time * 0.3) - 0.5) * 5.0;
        for (int i = 0; i < 6; i++) {
            float late = float(i) * 0.30, x = (far - (RippleAge - late) * 17.0) / 1.15;
            float w = exp(-x * x) * (1.0 - float(i) * 0.13) * step(late, RippleAge);
            ring += w;
            crest += w * x;
        }
        float fade = smoothstep(4.2, 2.2, RippleAge) * Strength;
        ring = min(ring, 1.0) * fade;
        crest *= fade;
        vec4 from = inverse(ToWorld) * vec4(RippleAt, 1.0);
        vec2 dir = normalize(uv - (from.w > 0.0 ? from.xy / from.w * 0.5 + 0.5 : vec2(0.5)) + 1e-4);
        at += dir * crest * 0.045 * away;
        // the edges of your view keep swimming for a moment
        at += vec2(sin(uv.y * 14.0 + Time * 2.1), cos(uv.x * 11.0 + Time * 1.7)) * 0.004 * fade * away * smoothstep(0.35, 0.9, length(mid));
    }

    // the pulse: a clear dome that lets the normal world through, stops at its reach, crackles and lets go
    float normal = 0.0, line = 0.0;
    vec2 shell = vec2(0.0);
    if (PulseAge >= 0.0) {
        float depth = texture(Sampler1, uv).r, grow = 1.0 - pow(1.0 - min(PulseAge / 1.2, 1.0), 3.0), radius = max(PULSE * grow, 0.1);
        bool sky = depth >= 1.0;
        vec3 p = toWorld(uv, depth);
        float from = sky ? length(PulseAt) : distance(p, PulseAt); // the sky changes when the pulse reaches you
        normal = smoothstep(0.0, 2.5, radius - from) * smoothstep(3.4, 2.4, PulseAge) * Strength;
        float hold = smoothstep(3.0, 1.6, PulseAge) * Strength;
        shell = skin(ray, radius, sky ? 1e6 : length(p)) * hold;
        shell.y *= smoothstep(0.7, 1.2, PulseAge) * 1.6;
        if (!sky) line = exp(-abs(from - radius) / 0.7) * hold;
        at += normalize(mid + 1e-4) * shell.x * 0.02 * away;
    }

    vec3 c;
    if (Cross <= 0.0 || Cross >= 1.0) {
        c = world(at, Cross);
        if (normal > 0.0 && Cross >= 1.0) c = mix(c, world(at, 0.0), normal);
    } else {
        // both worlds at once, one sliding left and the other right, in torn bands that stay put as you look around
        float band = noise(vec3(ray.y * 17.0, ray.x * 1.3, ray.z * 1.3)) * 0.75 + noise(vec3(ray.y * 60.0, ray.x * 7.0, ray.z * 7.0)) * 0.25;
        float seam = Cross * 1.1 - 0.05 - smoothstep(0.20, 0.80, band);
        float side = smoothstep(-0.02, 0.02, seam);
        float k = away * 0.11;
        vec3 a = world(at - vec2(k * Cross, 0.0), 0.0);
        vec3 b = world(at + vec2(k * (1.0 - Cross), 0.0), 1.0);
        float ghost = 0.30 * exp(-abs(seam) * 9.0) * Strength;
        c = mix(mix(a, b, ghost), mix(b, a, ghost), side);
        c += mix(VIRUS, SunColor, side) * exp(-abs(seam) * 60.0) * 0.35 * Strength;
    }

    if (PulseAge >= 0.0) {
        vec3 clear = vec3(0.80, 1.0, 0.93);
        c = mix(c, clear, min(shell.x, 1.0) * 0.60);
        c += clear * line * 0.45 + mix(VIRUS, vec3(0.85, 1.0, 0.95), min(shell.y, 1.0)) * min(shell.y, 1.0) * 0.9;
    }

    if (ring > 0.001) {
        float g = dot(c, LUM);
        float calm = mix(0.45, 1.0, smoothstep(0.08, 0.30, length(mid))); // weaker where you aim
        vec3 look;
        if (RippleLook == 0) look = mix(vec3(0.02, 0.07, 0.02), VIRUS, smoothstep(0.05, 0.75, g + 0.25 * noise(vec3(uv * 26.0, Time)))) + VIRUS * 0.12;
        else if (RippleLook == 1) look = mix(vec3(0.07, 0.0, 0.01), vec3(1.0, 0.24, 0.15), smoothstep(0.45, 0.95, 1.0 - g));
        else look = mix(1.0 - c, rainbow(g * 0.6 + Time * 0.25 + crest * 0.3), 0.45);
        c = mix(c, look, ring * calm * 0.85);
    }
    fragColor = vec4(c, 1.0);
}
