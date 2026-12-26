// Przycisk „Graj”: szklana kapsułka wypełniona napojem. Poziom to postęp instalacji.
uniform vec2 u_screen, u_mouse;
uniform vec4 u_rect;
uniform float u_time, u_level, u_hover, u_press, u_alpha, u_ppp, u_radius;
uniform vec3 u_tint, u_deep;
in vec2 v_px;
out vec4 o;
float box(vec2 p, vec2 b, float r) { vec2 q = abs(p) - b + r; return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r; }
void main() {
    vec2 p = v_px - u_rect.xy, b = u_rect.zw;
    float d = box(p, b, u_radius);
    float a = clamp(0.5 - d, 0.0, 1.0);
    float glow = exp(-max(d, 0.0) / (13.0 * u_ppp)) * (0.20 + 0.22 * u_hover) * u_level;
    vec2 u = p / u_ppp;
    float x01 = (p.x + b.x) / (2.0 * b.x), y01 = (p.y + b.y) / (2.0 * b.y);
    // Front napoju z falą.
    float edge = mix(-0.06, 1.06, u_level) * 2.0 * b.x - b.x;
    edge += (sin(u.y * 0.16 + u_time * 3.1) * 3.0 + sin(u.y * 0.09 - u_time * 2.0) * 4.0) * u_ppp;
    float in_l = clamp((edge - p.x) / u_ppp + 0.5, 0.0, 1.0);
    // Prądy barwy w środku.
    vec2 q = u * 0.021;
    for (int i = 1; i < 4; i++) {
        float f = float(i);
        q += vec2(sin(q.y * 1.7 * f + u_time * (0.45 + 0.5 * u_hover)), cos(q.x * 1.3 * f - u_time * 0.38)) * 0.42 / f;
    }
    float s = 0.5 + 0.5 * sin(q.x * 2.2 + q.y * 1.7);
    vec3 body = mix(u_tint * 0.80, mix(u_tint, vec3(1.0), 0.42), s);
    body *= mix(1.10, 0.74, y01);
    body += pow(s, 7.0) * 0.16;
    float front = exp(-abs(edge - p.x) / (5.0 * u_ppp)) * step(0.02, u_level) * step(u_level, 0.98);
    vec3 empty = u_deep * 0.28 + 0.018;
    vec3 c = mix(empty, body, in_l) + front * u_tint * 0.6;
    // Bąbelki.
    for (int i = 0; i < 7; i++) {
        float f = float(i), t = fract(u_time * (0.16 + 0.05 * fract(f * 0.37)) + f * 0.371);
        vec2 bp = vec2((fract(f * 0.618 + 0.1) * 1.8 - 0.9) * b.x + sin(u_time + f) * 3.0 * u_ppp, mix(b.y, -b.y, t));
        float r = (1.4 + 2.2 * fract(f * 0.73)) * u_ppp, bd = abs(length(p - bp) - r);
        c += smoothstep(1.1 * u_ppp, 0.0, bd) * 0.28 * in_l * sin(t * 3.1416) * (0.4 + 0.6 * u_hover);
    }
    // Połysk szkła.
    float gl = smoothstep(0.0, -7.0 * u_ppp, box(p + vec2(0.0, b.y * 0.42), vec2(b.x - 15.0 * u_ppp, b.y * 0.30), b.y * 0.30));
    c += gl * mix(0.17, 0.0, y01 * 2.0) ;
    float rim = smoothstep(2.0 * u_ppp, 0.0, abs(d + 1.0 * u_ppp));
    c += rim * mix(0.50, 0.12, y01);
    vec2 m = (u_mouse - v_px) / u_ppp;
    c += exp(-dot(m, m) / 1500.0) * 0.20 * u_hover * in_l;
    c *= 1.0 - 0.16 * u_press;
    o = vec4(c * a + u_tint * glow * (1.0 - a), a + (1.0 - a) * glow * 0.5) * u_alpha;
}
