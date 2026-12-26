uniform sampler2D u_tex;
uniform vec2 u_screen;
uniform vec4 u_quad;
uniform float u_radius, u_alpha, u_level;
in vec2 v_px;
out vec4 o;
float box(vec2 p, vec2 b, float r) { vec2 q = abs(p) - b + r; return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r; }
// Wygładza schodki na krawędziach (FXAA na kolorze razem z przezroczystością).
vec4 smooth_edges(vec2 uv) {
    vec2 t = 1.0 / vec2(textureSize(u_tex, 0));
    vec4 m = texture(u_tex, uv);
    vec4 w = vec4(0.30, 0.50, 0.12, 0.35);
    float a = dot(texture(u_tex, uv + vec2(-1.0, -1.0) * t), w), b = dot(texture(u_tex, uv + vec2(1.0, -1.0) * t), w);
    float c = dot(texture(u_tex, uv + vec2(-1.0, 1.0) * t), w), d = dot(texture(u_tex, uv + vec2(1.0, 1.0) * t), w);
    float l = dot(m, w), lo = min(l, min(min(a, b), min(c, d))), hi = max(l, max(max(a, b), max(c, d)));
    vec2 dir = vec2((c + d) - (a + b), (a + c) - (b + d));
    float k = 1.0 / (min(abs(dir.x), abs(dir.y)) + max((a + b + c + d) * 0.03, 0.008));
    dir = clamp(dir * k, -8.0, 8.0) * t;
    vec4 r1 = 0.5 * (texture(u_tex, uv - dir / 6.0) + texture(u_tex, uv + dir / 6.0));
    vec4 r2 = 0.5 * r1 + 0.25 * (texture(u_tex, uv - dir * 0.5) + texture(u_tex, uv + dir * 0.5));
    float l2 = dot(r2, w);
    return l2 < lo || l2 > hi ? r1 : r2;
}
void main() {
    vec2 uv = (v_px - u_quad.xy) / u_quad.zw; uv.y = 1.0 - uv.y;
    float a = clamp(0.5 - box(v_px - u_quad.xy - 0.5 * u_quad.zw, 0.5 * u_quad.zw, u_radius), 0.0, 1.0);
    o = (u_level > 0.5 ? smooth_edges(uv) : texture(u_tex, uv)) * a * u_alpha;
}
