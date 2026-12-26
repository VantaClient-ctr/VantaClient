// Szklana płytka: zagina i rozmywa tło, a krawędź łapie światło od strony kursora.
uniform sampler2D u_bg, u_blur;
uniform vec2 u_screen, u_mouse;
uniform vec4 u_rect; // środek, połowa rozmiaru
uniform float u_radius, u_alpha, u_hover, u_lens, u_ppp;
uniform vec4 u_fill;
uniform vec3 u_tint;
in vec2 v_px;
out vec4 o;
float box(vec2 p, vec2 b, float r) { vec2 q = abs(p) - b + r; return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r; }
vec3 at(sampler2D t, vec2 px) { vec2 uv = px / u_screen; uv.y = 1.0 - uv.y; return texture(t, uv).rgb; }
void main() {
    vec2 p = v_px - u_rect.xy;
    float d = box(p, u_rect.zw, u_radius);
    float shadow = exp(-max(box(p - vec2(0.0, 6.0) * u_ppp, u_rect.zw, u_radius), 0.0) / (9.0 * u_ppp)) * 0.38;
    float a = clamp(0.5 - d, 0.0, 1.0);
    vec2 e = vec2(1.0, 0.0);
    vec2 n = normalize(vec2(box(p + e.xy, u_rect.zw, u_radius) - box(p - e.xy, u_rect.zw, u_radius),
                            box(p + e.yx, u_rect.zw, u_radius) - box(p - e.yx, u_rect.zw, u_radius)) + 1e-5);
    // Przy brzegu szkło jest grube i mocno zagina obraz, w środku płaskie.
    float w = min(20.0 * u_ppp, min(u_rect.z, u_rect.w));
    float edge = clamp(1.0 + d / w, 0.0, 1.0);
    float bend = edge * edge * edge;
    vec2 off = -n * bend * 46.0 * u_ppp * (1.0 + u_lens);
    vec3 sharp = vec3(at(u_bg, v_px + off * 0.92).r, at(u_bg, v_px + off).g, at(u_bg, v_px + off * 1.08).b);
    vec3 soft = at(u_blur, v_px + off);
    vec3 c = mix(soft, sharp, max(bend * 0.75, u_lens * 0.7));
    c = mix(c, u_fill.rgb, u_fill.a);
    c += vec3(0.020, 0.022, 0.026) + 0.028 * u_hover;
    vec2 m = u_mouse - v_px;
    float md = length(m) / u_ppp;
    c += u_tint * exp(-md * md / 16000.0) * (0.030 + 0.05 * u_hover);
    // Dwa odblaski na krawędzi: stały z góry i ruchomy od kursora.
    float line = smoothstep(1.6 * u_ppp, 0.0, abs(d + 0.9 * u_ppp));
    float top = pow(max(dot(n, normalize(vec2(-0.45, -1.0))), 0.0), 2.0);
    float bot = pow(max(dot(n, normalize(vec2(0.45, 1.0))), 0.0), 3.0) * 0.45;
    float follow = exp(-md * md / 26000.0);
    c += line * (0.055 + 0.30 * top + 0.22 * bot + 0.45 * follow + 0.12 * u_hover) * mix(vec3(1.0), u_tint, 0.35 * follow);
    c += bend * 0.030 * (top + bot);
    o = vec4(c * a, a + (1.0 - a) * shadow) * u_alpha;
}
