// Znak: ścianki szklanki tworzą V. Ta sama geometria co assets/logo.svg.
uniform vec4 u_rect;
uniform float u_time, u_level, u_tilt, u_alpha, u_reveal;
uniform vec3 u_tint, u_deep;
in vec2 v_px;
out vec4 o;
float seg(vec2 p, vec2 a, vec2 b) { vec2 e = b - a, w = p - a; return length(w - e * clamp(dot(w, e) / dot(e, e), 0.0, 1.0)); }
// Trapez symetryczny o półszerokościach t (góra) i b (dół).
float trap(vec2 p, float t, float b, float h) {
    p.x = abs(p.x);
    vec2 A = vec2(t, -h), B = vec2(b, h);
    float d = min(seg(p, vec2(0.0, -h), A), min(seg(p, A, B), seg(p, B, vec2(0.0, h))));
    float side = (B.x - A.x) * (p.y - A.y) - (B.y - A.y) * (p.x - A.x);
    bool inside = side > 0.0 && abs(p.y) < h;
    return inside ? -d : d;
}
float box(vec2 p, vec2 b, float r) { vec2 q = abs(p) - b + r; return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r; }
void main() {
    float s = 1.0 / u_rect.w; // połowa wysokości = 1
    vec2 p = (v_px - u_rect.xy) * s;
    float px = 1.0 * s;
    float ca = cos(u_tilt), sa = sin(u_tilt);
    p = mat2(ca, sa, -sa, ca) * p;
    float outer = trap(p, 0.92, 0.36, 0.90) - 0.08;
    // Wnęka w kształcie V, otwarta u góry.
    vec2 c = p - vec2(0.0, -0.22);
    float cav = trap(c, 0.74, 0.02, 0.82) - 0.06;
    if (p.y < -0.9) cav = min(cav, abs(p.x) - 0.74);
    float glass = max(outer, -cav);
    float ga = clamp(0.5 - glass / px, 0.0, 1.0);
    float cva = clamp(0.5 - max(cav, outer) / px, 0.0, 1.0);
    vec3 g = mix(vec3(1.0), vec3(0.40, 0.46, 0.51), clamp((p.x + p.y) * 0.32 + 0.42, 0.0, 1.0));
    g += 0.5 * exp(-pow((p.x + p.y * 0.35 - fract(u_time * 0.12) * 7.0 + 3.0) * 6.0, 2.0));
    float surf = mix(0.70, -0.62, u_level);
    surf += 0.035 * sin(p.x * 5.0 + u_time * 2.2) + tan(-u_tilt) * p.x;
    float la = clamp(0.5 - (surf - p.y) / px, 0.0, 1.0);
    vec3 l = mix(mix(u_tint, vec3(1.0), 0.28), u_deep * 1.8, clamp((p.y - surf) * 0.85, 0.0, 1.0));
    vec2 ip = p - vec2(0.17, min(surf - 0.05, 0.05) + 0.02 * sin(u_time * 1.7));
    float r = -0.30 + 0.06 * sin(u_time * 1.1);
    ip = mat2(cos(r), -sin(r), sin(r), cos(r)) * ip;
    float ia = clamp(0.5 - box(ip, vec2(0.235), 0.07) / px, 0.0, 1.0) * smoothstep(0.15, 0.4, u_level);
    vec4 col = vec4(0.0);
    col = mix(col, vec4(vec3(0.95), 0.95), ia * cva);
    col = mix(col, vec4(mix(l, vec3(1.0), 0.20 * ia), 1.0), la * cva);
    col = mix(col, vec4(g, 1.0), ga);
    float rev = smoothstep(0.0, 0.25, u_reveal * 2.6 - (1.0 - p.y));
    col.a *= rev;
    o = vec4(col.rgb * col.a, col.a) * u_alpha;
}
