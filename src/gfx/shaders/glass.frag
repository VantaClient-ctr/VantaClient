// Trójwymiarowa szklanka graniasta z napojem i kostkami lodu (ray marching z załamaniem światła).
uniform sampler2D u_bg;
uniform vec2 u_screen, u_origin, u_full, u_look, u_slosh;
uniform float u_time, u_level, u_energy;
uniform vec3 u_tint, u_deep;
in vec2 v_px;
out vec4 o;

const float N = 10.0;
const float PI = 3.14159265;

mat2 rot(float a) { float c = cos(a), s = sin(a); return mat2(c, -s, s, c); }

float radius(float y) { return mix(0.50, 0.80, (y + 1.0) * 0.5); }

float outer(vec3 p) {
    float a = atan(p.z, p.x), l = length(p.xz);
    float k = PI / N;
    float f = l * cos(mod(a, 2.0 * k) - k);
    float facet = smoothstep(0.72, 0.52, p.y);          // przy krawędzi szklanka jest okrągła
    float r = mix(l, f * 1.025, facet);
    float d = (r - radius(p.y)) * 0.985;
    float h = abs(p.y) - 1.0;
    vec2 q = vec2(d, h) + 0.045;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - 0.045;
}
float cavity(vec3 p) {
    float d = (length(p.xz) - (radius(p.y) - 0.075)) * 0.985;
    vec2 q = vec2(d, -0.66 - p.y) + 0.10;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - 0.10;
}
float surfaceY(vec2 xz) {
    float top = mix(-0.64, 0.80, u_level);
    float amp = 0.010 + 0.022 * u_energy;
    return top + dot(xz, u_slosh) + amp * (sin(xz.x * 7.0 + u_time * 2.3) + sin(xz.y * 9.0 - u_time * 2.9) * 0.7);
}
float cube(vec3 p, vec3 c, vec3 r, float s) {
    p -= c;
    p.xz = rot(r.y) * p.xz; p.xy = rot(r.x) * p.xy; p.yz = rot(r.z) * p.yz;
    vec3 q = abs(p) - s + 0.035;
    return length(max(q, 0.0)) + min(max(q.x, max(q.y, q.z)), 0.0) - 0.035;
}
float ice(vec3 p) {
    float t = u_time;
    float top = mix(-0.64, 0.80, u_level);
    float y0 = max(top - 0.03, -0.44), y1 = max(top - 0.13, -0.42), y2 = max(top - 0.40, -0.40);
    float k = clamp((top + 0.64) * 2.5, 0.0, 1.0);
    float d = cube(p, vec3(0.20, y0 + 0.018 * sin(t * 1.3), 0.12), vec3(0.32 * k, 0.5 + t * 0.07, 0.25 * k), 0.185);
    d = min(d, cube(p, vec3(-0.21, y1 + 0.02 * sin(t * 1.1 + 2.0), -0.08), vec3(-0.22 * k, 1.3 - t * 0.05, 0.38 * k), 0.17));
    d = min(d, cube(p, vec3(0.03, y2 + 0.015 * sin(t * 0.9 + 4.0), -0.17 + 0.3 * k * 0.4), vec3(0.6 * k, 2.2 + t * 0.04, 0.2), 0.155));
    return d;
}

// Studio: wąskie lampy, ciemność i odrobina koloru napoju od dołu.
vec3 studio(vec3 d) {
    float az = atan(d.x, d.z);
    float up = smoothstep(-0.55, 0.25, d.y) * smoothstep(1.0, 0.55, d.y);
    float a = smoothstep(0.24, 0.06, abs(az - 2.35)) * 2.6;
    float b = smoothstep(0.42, 0.16, abs(az + 2.15)) * 1.1;
    float c = smoothstep(0.09, 0.02, abs(az + 1.35)) * 2.0;
    float e = smoothstep(0.30, 0.05, abs(az - 0.3)) * 0.8;
    float roof = smoothstep(0.72, 0.95, d.y) * 1.3;
    vec3 col = (a + b + c + e) * up * vec3(0.94, 0.98, 1.0) + roof * vec3(1.0);
    col += u_tint * 0.30 * smoothstep(0.1, -0.9, d.y);
    return col + 0.012;
}
vec3 behind(vec3 d, vec2 px) {
    vec2 uv = (px + vec2(d.x, -d.y) * u_full.y * 0.55) / u_full;
    uv = clamp(uv, 0.002, 0.998); uv.y = 1.0 - uv.y;
    return texture(u_bg, uv).rgb * 1.5;
}
vec3 grad(int k, vec3 p) {
    const vec2 e = vec2(0.0025, -0.0025);
    #define G(F) normalize(e.xyy * F(p + e.xyy) + e.yyx * F(p + e.yyx) + e.yxy * F(p + e.yxy) + e.xxx * F(p + e.xxx))
    if (k == 0) return G(outer);
    if (k == 1) return G(cavity);
    return G(ice);
}
float fres(float c, float f0) { return f0 + (1.0 - f0) * pow(clamp(1.0 - c, 0.0, 1.0), 5.0); }

// Wnętrze: powietrze, lód i napój pochłaniający światło.
vec3 inside(vec3 p, vec3 d, vec2 px) {
    vec3 through = vec3(1.0), add = vec3(0.0);
    bool wet = p.y < surfaceY(p.xz);
    float t = 0.0;
    bool hitIce = false;
    for (int i = 0; i < 44; i++) {
        vec3 q = p + d * t;
        if (q.y > 1.02) break;
        float dc = -cavity(q), di = hitIce ? 1.0 : ice(q);
        float ds = q.y - surfaceY(q.xz);
        if (!wet && ds < 0.004 && d.y < 0.0) {
            // Wejście w taflę napoju.
            vec2 e = vec2(0.02, 0.0);
            vec3 n = normalize(vec3(surfaceY(q.xz - e.xy) - surfaceY(q.xz + e.xy), 0.04, surfaceY(q.xz - e.yx) - surfaceY(q.xz + e.yx)));
            float f = fres(dot(-d, n), 0.03);
            add += through * (studio(reflect(d, n)) * f * 0.9 + u_tint * 0.10);
            through *= 1.0 - f;
            d = refract(d, n, 0.75); p = q; t = 0.01; wet = true;
            continue;
        }
        if (wet && ds > 0.004) { add += through * u_tint * 0.12; wet = false; }
        if (di < 0.004) {
            vec3 n = grad(2, q);
            float f = fres(dot(-d, n), wet ? 0.03 : 0.06);
            float shade = 0.5 + 0.5 * n.y;
            vec3 cold = wet ? mix(u_tint, vec3(1.0), 0.55) * 0.34 : vec3(0.80, 0.88, 0.94) * 0.30;
            add += through * (studio(reflect(d, n)) * f * (wet ? 0.8 : 1.4) + cold * shade * shade + cold * 0.25);
            through *= wet ? 0.66 : 0.52;
            d = normalize(refract(d, n, 0.86) + 1e-4); p = q; t = 0.03; hitIce = true;
            continue;
        }
        if (dc < 0.003 && t > 0.02) { p = q; t = 0.0; break; }
        float st = max(min(dc, di) * 0.95, 0.008);
        if (!wet && d.y < 0.0) st = min(st, max(ds * 0.8, 0.008));
        if (wet) {
            float glow = 0.55 + 0.45 * smoothstep(-0.7, mix(-0.64, 0.80, u_level), q.y);
            float core = exp(-dot(q.xz - vec2(0.18, -0.1), q.xz - vec2(0.18, -0.1)) * 2.2);
            vec3 ext = exp(-st * (1.15 - u_tint) * 2.3);
            add += through * st * (u_tint * (0.34 + 0.75 * core) * glow + u_deep * 0.35);
            through *= ext;
        }
        t += st;
    }
    vec3 q = p + d * t;
    // Tylna ścianka.
    vec3 no = grad(0, q * vec3(1.06, 1.0, 1.06));
    vec3 r = refract(d, -no, 1.12);
    if (dot(r, r) < 0.01) r = reflect(d, -no);
    r = normalize(mix(d, r, 0.8));
    return add + through * (behind(r, px) + studio(r) * 0.42);
}

void main() {
    vec2 uv = (v_px - 0.5 * u_screen) / u_screen.y;
    vec2 px = u_origin + v_px;
    uv.y = -uv.y;

    // Kamera lekko z góry, wychyla się za kursorem.
    float yaw = u_look.x * 0.35, pitch = 0.33 + u_look.y * 0.14;
    vec3 ro = vec3(0.0, 0.02, -5.2), rd = normalize(vec3(uv * 0.52, 1.0));
    ro.yz = rot(pitch) * ro.yz; rd.yz = rot(pitch) * rd.yz;
    ro.xz = rot(yaw) * ro.xz; rd.xz = rot(yaw) * rd.xz;

    float t = 3.6, near = 1e3; bool hit = false;
    for (int i = 0; i < 48; i++) {
        vec3 p = ro + rd * t;
        float d = outer(p);
        near = min(near, d / t);
        if (d < 0.0015) { hit = true; break; }
        t += d * 0.92;
        if (t > 7.2) break;
    }
    float pix = 0.52 / u_screen.y;
    float cover = hit ? 1.0 : clamp(1.0 - near / pix * 0.7, 0.0, 1.0);

    // Kolorowa plama światła pod szklanką.
    vec2 fl = (uv - vec2(0.05, -0.415)) * vec2(1.0, 3.4);
    float pool = exp(-dot(fl, fl) * 9.0) * (0.25 + 0.75 * u_level);
    float ring = exp(-pow((length(fl * vec2(0.85, 1.0)) - 0.34) * 16.0, 2.0)) * smoothstep(-0.2, 0.3, fl.x);
    float fade = smoothstep(0.5, 0.40, abs(uv.y)) * smoothstep(0.5 * u_screen.x / u_screen.y, 0.3 * u_screen.x / u_screen.y, abs(uv.x));
    vec3 floorc = u_tint * (pool * 0.34 + ring * 0.12 * u_level) * fade;
    float dark = exp(-dot((uv - vec2(0.0, -0.40)) * vec2(1.0, 4.2), (uv - vec2(0.0, -0.40)) * vec2(1.0, 4.2)) * 18.0) * 0.6 * fade;
    vec4 res = vec4(floorc, dark);

    if (cover > 0.0) {
        vec3 p = ro + rd * t, n = grad(0, p);
        // Drobna faza na krawędziach ścianek łapie światło.
        float f = fres(max(dot(-rd, n), 0.0), 0.045);
        vec3 refl = studio(reflect(rd, n));
        vec3 c = vec3(0.0);
        vec3 d = refract(rd, n, 1.0 / 1.45);
        vec3 q = p + d * 0.012;
        bool toCav = false; float s = 0.0;
        for (int i = 0; i < 30; i++) {
            vec3 x = q + d * s;
            float dc = cavity(x), dout = -outer(x);
            if (dc < 0.003 && x.y < 0.97) { toCav = true; break; }
            if (dout < 0.001 && s > 0.04) break;
            s += max(min(dc, max(dout, 0.012)), 0.006);
        }
        vec3 e = q + d * s;
        if (toCav) {
            vec3 nc = grad(1, e);
            bool wet = e.y < surfaceY(e.xz);
            float eta = wet ? 1.09 : 1.45;
            vec3 d2 = refract(d, nc, eta);
            if (dot(d2, d2) < 0.01) {
                d2 = reflect(d, nc);
                c = studio(d2) * 0.6 + behind(d2, px) * 0.6;
            } else {
                c = inside(e + d2 * 0.006, normalize(d2), px);
                if (!wet) c += studio(reflect(d, nc)) * 0.06;
            }
            // Menisk, czyli jasna linia przy tafli.
            float m = abs(e.y - surfaceY(e.xz));
            c += mix(u_tint, vec3(1.0), 0.5) * exp(-m * 70.0) * 0.5;
        } else {
            // Grube dno i ścianki: światło idzie bokiem i zbiera kolor.
            vec3 no = grad(0, e);
            vec3 d2 = refract(d, -no, 1.45);
            if (dot(d2, d2) < 0.01) d2 = reflect(d, -no);
            c = behind(d2, px) * 0.9 + studio(d2) * 0.55;
            float base = smoothstep(-0.45, -0.95, e.y);
            c += u_tint * base * (0.10 + 0.32 * pow(max(d2.y, 0.0), 2.0) + 0.12 * abs(no.x)) * (0.3 + u_level);
        }
        c = c * (1.0 - f) * vec3(0.95, 0.98, 1.0) + refl * f * 1.35;
        float rim = smoothstep(0.045, 0.0, abs(p.y - 0.985));
        c += rim * 0.16;
        c = 1.0 - exp(-c * 1.35);
        // Szklanka musi odcinać się od czerni.
        res = mix(res, vec4(c, 1.0), cover);
    }
    o = res;
}
