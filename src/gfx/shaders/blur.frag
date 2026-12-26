uniform sampler2D u_tex;
uniform vec2 u_screen, u_dir;
in vec2 v_px;
out vec4 o;
void main() {
    vec2 uv = v_px / u_screen; uv.y = 1.0 - uv.y;
    vec2 d = u_dir / u_screen;
    vec3 c = texture(u_tex, uv).rgb * 0.1964;
    c += (texture(u_tex, uv + d * 1.4118).rgb + texture(u_tex, uv - d * 1.4118).rgb) * 0.2969;
    c += (texture(u_tex, uv + d * 3.2941).rgb + texture(u_tex, uv - d * 3.2941).rgb) * 0.0945;
    c += (texture(u_tex, uv + d * 5.1765).rgb + texture(u_tex, uv - d * 5.1765).rgb) * 0.0104;
    o = vec4(c, 1.0);
}
