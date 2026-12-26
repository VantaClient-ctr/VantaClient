// Prostokąt w pikselach, (0,0) w lewym górnym rogu.
uniform vec4 u_quad;
uniform vec2 u_screen;
out vec2 v_px;
void main() {
    vec2 c = vec2(float(gl_VertexID & 1), float(gl_VertexID >> 1));
    v_px = u_quad.xy + c * u_quad.zw;
    vec2 n = v_px / u_screen * 2.0 - 1.0;
    gl_Position = vec4(n.x, -n.y, 0.0, 1.0);
}
