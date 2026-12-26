// Światło, które szklanka rzuca na czarny blat: miękkie zasłony z ostrą krawędzią po jednej stronie.
uniform vec2 u_screen;
uniform float u_time, u_energy, u_pan;
uniform vec3 u_tint, u_deep;
uniform vec4 u_rip[6]; // x, y, wiek, siła
uniform vec2 u_mouse;
in vec2 v_px;
out vec4 o;

float hash(vec2 p) { return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453); }

// Kliknięcie puszcza po tafli krąg fali, która przesuwa światło.
vec2 ripples(vec2 p) {
    vec2 g = vec2(0.0);
    for (int i = 0; i < 6; i++) {
        vec4 r = u_rip[i];
        if (r.w <= 0.001) continue;
        vec2 v = p - r.xy;
        float l = length(v) + 1e-4, f = l - r.z * 0.70;
        g += v / l * r.w * exp(-r.z * 1.9) * exp(-f * f * 90.0) * sin(f * 38.0) * 0.050;
    }
    return g;
}

vec2 bend(vec2 p, float t) {
    p += 0.42 * vec2(sin(p.y * 1.55 + t * 0.9), cos(p.x * 1.25 - t * 0.7));
    p += 0.20 * vec2(sin(p.y * 2.9 - t * 1.1 + 1.3), cos(p.x * 2.6 + t * 0.8 + 0.4));
    p += 0.075 * vec2(sin(p.y * 6.1 + t * 1.3 + 2.1), cos(p.x * 5.3 - t * 1.2));
    return p;
}

// Zwraca jasność zasłon dla trzech barw; odcienie rozchodzą się jak w pryzmacie.
vec3 veils(vec2 p, float t, float density, float softness, float spread) {
    vec2 q = bend(p, t);
    float v = (q.x * 0.86 + q.y * 0.52) * density + t * 0.10;
    float w = fwidth(v) * 1.4 + 1e-4;
    vec3 c;
    for (int i = 0; i < 3; i++) {
        float x = v + float(i - 1) * min(spread, w * 0.55);
        float id = floor(x), s = x - id;
        // Każda zasłona świeci tylko na części długości, więc nie tworzy pasków.
        float along = -q.x * 0.52 + q.y * 0.86;
        float a = 0.5 + 0.5 * sin(along * (1.5 + 0.5 * hash(vec2(id, 3.0))) + hash(vec2(id, 1.0)) * 6.283 + t * 0.5);
        a = a * a * (0.35 + 0.65 * hash(vec2(id, 7.0)));
        float body = 0.62 * exp(-s * softness) + 0.55 * exp(-s * softness * 5.0) + 0.75 * exp(-s * softness * 26.0);
        c[i] = body * smoothstep(0.0, w, s) * smoothstep(1.0, 0.80, s) * a;
    }
    return c;
}

void main() {
    vec2 p = (v_px - 0.5 * u_screen) / u_screen.y;
    p += ripples(p);
    vec2 w = p + vec2(u_pan * 0.20, 0.0);
    float t = u_time * 0.13;

    vec3 big = veils(w * 1.05, t, 1.25, 5.2, 0.0022);
    vec3 fine = veils(w * 1.35 + 4.7, -t * 0.8 + 9.0, 2.7, 6.0, 0.004);

    vec2 uv = v_px / u_screen;
    float light = smoothstep(1.25, 0.0, distance(uv * vec2(1.0, 0.85), vec2(0.78, 0.40)));
    light *= 0.20 + 0.80 * smoothstep(0.12, 0.62, uv.x);
    float near = exp(-dot(p - u_mouse, p - u_mouse) * 8.0);
    light *= 1.0 + 0.8 * near + 0.6 * u_energy;

    vec3 pale = mix(vec3(0.95, 0.97, 1.0), u_tint, 0.38);
    vec3 col = u_deep * (0.05 + 0.26 * light * light);
    col += big * mix(u_tint, pale, clamp(big * 0.8, 0.0, 1.0)) * light * 1.45;
    col += fine * mix(u_deep * 2.2, u_tint, 0.45) * light * 0.70;
    col = 1.0 - exp(-col * 1.15);
    col *= mix(0.42, 1.0, smoothstep(0.0, 0.17, uv.y)); // Pod paskiem ciemniej, żeby ikony były czytelne.
    col += (hash(v_px + fract(u_time)) - 0.5) / 160.0;
    o = vec4(max(col, 0.0), 1.0);
}
