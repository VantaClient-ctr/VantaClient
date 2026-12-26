//! Rysowanie własnymi shaderami: tło, szklane panele, płynny przycisk, logo i szklanka 3D.
use eframe::egui::{self, Pos2, Rect, Vec2};
use eframe::egui_glow;
use eframe::glow::{self, HasContext};
use std::collections::HashMap;
use std::sync::{Arc, Mutex};

pub type Rgb = [f32; 3];

/// Parametry wspólne dla całej klatki.
#[derive(Clone, Copy, Debug)]
pub struct Frame {
    pub screen: Vec2,
    pub ppp: f32,
    pub time: f32,
    pub energy: f32,
    pub pan: f32,
    pub mouse: Pos2,
    pub tint: Rgb,
    pub deep: Rgb,
    pub ripples: [[f32; 4]; 6],
    pub quality: u8,
    pub radius: f32,
}

#[derive(Clone, Copy, Debug)]
pub struct Panel {
    pub rect: Rect,
    pub radius: f32,
    pub fill: [f32; 4],
    pub hover: f32,
    pub lens: f32,
    pub alpha: f32,
}

#[derive(Clone, Copy, Debug)]
pub struct Tumbler {
    pub rect: Rect,
    pub level: f32,
    pub look: Vec2,
    pub slosh: Vec2,
    pub alpha: f32,
}

struct Target {
    fbo: glow::Framebuffer,
    tex: glow::Texture,
    size: (i32, i32),
}

struct Program {
    id: glow::Program,
    loc: HashMap<&'static str, Option<glow::UniformLocation>>,
}

struct Renderer {
    vao: glow::VertexArray,
    programs: HashMap<&'static str, Program>,
    bg: Target,
    blur: [Target; 2],
    glass: Target,
    frame: Frame,
    /// Klatka, w której tło zostało już przygotowane.
    ready: bool,
}

#[derive(Clone)]
pub struct Gfx {
    inner: Arc<Mutex<Option<Renderer>>>,
    pub frame: Frame,
}

const SHADERS: &[(&str, &str)] = &[
    ("bg", include_str!("shaders/bg.frag")),
    ("blur", include_str!("shaders/blur.frag")),
    ("copy", include_str!("shaders/copy.frag")),
    ("panel", include_str!("shaders/panel.frag")),
    ("liquid", include_str!("shaders/liquid.frag")),
    ("logo", include_str!("shaders/logo.frag")),
    ("glass", include_str!("shaders/glass.frag")),
];

impl Gfx {
    pub fn new(gl: &glow::Context) -> Result<Self, String> {
        // SAFETY: kontekst GL jest aktywny, eframe wywołuje nas w wątku okna.
        let r = unsafe { Renderer::new(gl)? };
        let frame = r.frame;
        Ok(Self { inner: Arc::new(Mutex::new(Some(r))), frame })
    }

    pub fn destroy(&self, gl: &glow::Context) {
        if let Some(r) = self.inner.lock().unwrap().take() {
            unsafe { r.destroy(gl) }
        }
    }

    fn add(
        &self,
        p: &egui::Painter,
        rect: Rect,
        f: impl Fn(&mut Renderer, &glow::Context, Option<glow::Framebuffer>) + Send + Sync + 'static,
    ) {
        let inner = self.inner.clone();
        p.add(egui::PaintCallback {
            rect,
            callback: Arc::new(egui_glow::CallbackFn::new(move |_info, painter| {
                if let Some(r) = inner.lock().unwrap().as_mut() {
                    f(r, painter.gl(), painter.intermediate_fbo());
                }
            })),
        });
    }

    /// Tło całego okna. Musi być narysowane jako pierwsze w klatce.
    pub fn background(&self, p: &egui::Painter) {
        let frame = self.frame;
        self.add(p, Rect::from_min_size(Pos2::ZERO, frame.screen), move |r, gl, fbo| unsafe {
            r.frame = frame;
            r.prepare(gl, fbo);
            let s = r.screen_px();
            r.blend(gl);
            r.draw(gl, "copy", [0.0, 0.0, s.0, s.1], s, |u| {
                u.tex("u_tex", 0, r.bg.tex);
                u.f("u_radius", frame.radius * frame.ppp);
                u.f("u_level", 0.0);
                u.f("u_alpha", 1.0);
            });
        });
    }

    pub fn panel(&self, p: &egui::Painter, s: Panel) {
        if s.alpha < 0.004 || !s.rect.is_positive() {
            return;
        }
        self.add(p, s.rect.expand(40.0), move |r, gl, _| unsafe {
            if !r.ready {
                return;
            }
            let (f, k) = (r.frame, r.frame.ppp);
            let (c, h, e) = (s.rect.center(), s.rect.size() * 0.5, s.rect.expand(40.0));
            r.draw(gl, "panel", [e.left() * k, e.top() * k, e.width() * k, e.height() * k], r.screen_px(), |u| {
                u.tex("u_bg", 0, r.bg.tex);
                u.tex("u_blur", 1, r.blur[0].tex);
                u.v4("u_rect", [c.x * k, c.y * k, h.x * k, h.y * k]);
                u.v4("u_fill", s.fill);
                u.v2("u_mouse", [f.mouse.x * k, f.mouse.y * k]);
                u.v3("u_tint", f.tint);
                u.f("u_radius", s.radius.min(h.x).min(h.y) * k);
                u.f("u_alpha", s.alpha);
                u.f("u_hover", s.hover);
                u.f("u_lens", s.lens);
                u.f("u_ppp", k);
            });
        });
    }

    pub fn liquid(&self, p: &egui::Painter, rect: Rect, level: f32, hover: f32, press: f32, alpha: f32) {
        self.add(p, rect.expand(60.0), move |r, gl, _| unsafe {
            let (f, k) = (r.frame, r.frame.ppp);
            let (c, h, e) = (rect.center(), rect.size() * 0.5, rect.expand(60.0));
            r.draw(gl, "liquid", [e.left() * k, e.top() * k, e.width() * k, e.height() * k], r.screen_px(), |u| {
                u.v4("u_rect", [c.x * k, c.y * k, h.x * k, h.y * k]);
                u.v2("u_mouse", [f.mouse.x * k, f.mouse.y * k]);
                u.v3("u_tint", f.tint);
                u.v3("u_deep", f.deep);
                u.f("u_time", f.time);
                u.f("u_level", level);
                u.f("u_hover", hover);
                u.f("u_press", press);
                u.f("u_alpha", alpha);
                u.f("u_radius", h.y.min(22.0) * k);
                u.f("u_ppp", k);
            });
        });
    }

    /// `reveal` od 0 do 1 odsłania znak od góry.
    pub fn logo(&self, p: &egui::Painter, center: Pos2, height: f32, level: f32, tilt: f32, reveal: f32, alpha: f32) {
        let rect = Rect::from_center_size(center, Vec2::splat(height * 1.5));
        self.add(p, rect, move |r, gl, _| unsafe {
            let (f, k) = (r.frame, r.frame.ppp);
            r.draw(gl, "logo", [rect.left() * k, rect.top() * k, rect.width() * k, rect.height() * k], r.screen_px(), |u| {
                u.v4("u_rect", [center.x * k, center.y * k, height * 0.5 * k, height * 0.5 * k]);
                u.v3("u_tint", f.tint);
                u.v3("u_deep", f.deep);
                u.f("u_time", f.time);
                u.f("u_level", level);
                u.f("u_tilt", tilt);
                u.f("u_reveal", reveal);
                u.f("u_alpha", alpha);
            });
        });
    }

    pub fn tumbler(&self, p: &egui::Painter, s: Tumbler) {
        if s.alpha < 0.004 {
            return;
        }
        self.add(p, s.rect, move |r, gl, fbo| unsafe {
            if !r.ready {
                return;
            }
            let (f, k) = (r.frame, r.frame.ppp);
            let q = [0.6, 1.0, 1.5][f.quality.min(2) as usize];
            let size = ((s.rect.width() * k * q) as i32, (s.rect.height() * k * q) as i32);
            if size.0 < 8 || size.1 < 8 {
                return;
            }
            r.glass.resize(gl, size);
            r.begin(gl, &r.glass);
            gl.disable(glow::BLEND);
            let full = r.screen_px();
            r.draw(gl, "glass", [0.0, 0.0, size.0 as f32, size.1 as f32], (size.0 as f32, size.1 as f32), |u| {
                u.tex("u_bg", 0, r.bg.tex);
                u.v2("u_origin", [s.rect.left() * k * q, s.rect.top() * k * q]);
                u.v2("u_full", [full.0 * q, full.1 * q]);
                u.v2("u_look", s.look.into());
                u.v2("u_slosh", s.slosh.into());
                u.v3("u_tint", f.tint);
                u.v3("u_deep", f.deep);
                u.f("u_time", f.time);
                u.f("u_level", s.level);
                u.f("u_energy", f.energy);
            });
            r.end(gl, fbo);
            r.blend(gl);
            r.draw(gl, "copy", [s.rect.left() * k, s.rect.top() * k, s.rect.width() * k, s.rect.height() * k], full, |u| {
                u.tex("u_tex", 0, r.glass.tex);
                u.f("u_radius", 0.0);
                u.f("u_level", 1.0);
                u.f("u_alpha", s.alpha);
            });
        });
    }
}

struct Uniforms<'a> {
    gl: &'a glow::Context,
    p: &'a Program,
}

impl Uniforms<'_> {
    fn at(&self, n: &str) -> Option<&glow::UniformLocation> {
        self.p.loc.get(n).and_then(Option::as_ref)
    }
    unsafe fn f(&self, n: &str, v: f32) {
        self.gl.uniform_1_f32(self.at(n), v)
    }
    unsafe fn v2(&self, n: &str, v: [f32; 2]) {
        self.gl.uniform_2_f32(self.at(n), v[0], v[1])
    }
    unsafe fn v3(&self, n: &str, v: [f32; 3]) {
        self.gl.uniform_3_f32(self.at(n), v[0], v[1], v[2])
    }
    unsafe fn v4(&self, n: &str, v: [f32; 4]) {
        self.gl.uniform_4_f32(self.at(n), v[0], v[1], v[2], v[3])
    }
    unsafe fn tex(&self, n: &str, unit: u32, t: glow::Texture) {
        self.gl.active_texture(glow::TEXTURE0 + unit);
        self.gl.bind_texture(glow::TEXTURE_2D, Some(t));
        self.gl.uniform_1_i32(self.at(n), unit as i32);
        self.gl.active_texture(glow::TEXTURE0);
    }
}

const UNIFORMS: &[&str] = &[
    "u_quad", "u_screen", "u_tex", "u_bg", "u_blur", "u_dir", "u_rect", "u_fill", "u_mouse", "u_tint", "u_deep", "u_time",
    "u_energy", "u_pan", "u_rip", "u_radius", "u_alpha", "u_hover", "u_press", "u_lens", "u_ppp", "u_level", "u_tilt",
    "u_reveal", "u_origin", "u_full", "u_look", "u_slosh",
];

impl Target {
    unsafe fn new(gl: &glow::Context) -> Result<Self, String> {
        let (fbo, tex) = (gl.create_framebuffer()?, gl.create_texture()?);
        gl.bind_texture(glow::TEXTURE_2D, Some(tex));
        for (k, v) in [
            (glow::TEXTURE_MIN_FILTER, glow::LINEAR),
            (glow::TEXTURE_MAG_FILTER, glow::LINEAR),
            (glow::TEXTURE_WRAP_S, glow::CLAMP_TO_EDGE),
            (glow::TEXTURE_WRAP_T, glow::CLAMP_TO_EDGE),
        ] {
            gl.tex_parameter_i32(glow::TEXTURE_2D, k, v as i32);
        }
        let mut t = Self { fbo, tex, size: (0, 0) };
        t.resize(gl, (16, 16));
        Ok(t)
    }

    unsafe fn resize(&mut self, gl: &glow::Context, size: (i32, i32)) {
        if self.size == size {
            return;
        }
        self.size = size;
        gl.active_texture(glow::TEXTURE0);
        gl.bind_texture(glow::TEXTURE_2D, Some(self.tex));
        let (w, h) = size;
        let none = glow::PixelUnpackData::Slice(None);
        gl.tex_image_2d(glow::TEXTURE_2D, 0, glow::RGBA8 as i32, w, h, 0, glow::RGBA, glow::UNSIGNED_BYTE, none);
    }
}

impl Renderer {
    unsafe fn new(gl: &glow::Context) -> Result<Self, String> {
        let es = gl.version().is_embedded;
        let head = if es { "#version 300 es\nprecision highp float;\nprecision highp int;\n" } else { "#version 330 core\n" };
        let mut programs = HashMap::new();
        for (name, frag) in SHADERS {
            let id = gl.create_program()?;
            let mut parts = Vec::new();
            for (kind, src) in [(glow::VERTEX_SHADER, include_str!("shaders/quad.vert")), (glow::FRAGMENT_SHADER, *frag)] {
                let s = gl.create_shader(kind)?;
                gl.shader_source(s, &format!("{head}{src}"));
                gl.compile_shader(s);
                if !gl.get_shader_compile_status(s) {
                    return Err(format!("Shader {name}: {}", gl.get_shader_info_log(s)));
                }
                gl.attach_shader(id, s);
                parts.push(s);
            }
            gl.link_program(id);
            if !gl.get_program_link_status(id) {
                return Err(format!("Shader {name}: {}", gl.get_program_info_log(id)));
            }
            for s in parts {
                gl.detach_shader(id, s);
                gl.delete_shader(s);
            }
            let loc = UNIFORMS.iter().map(|u| (*u, gl.get_uniform_location(id, u))).collect();
            programs.insert(*name, Program { id, loc });
        }
        let r = Self {
            vao: gl.create_vertex_array()?,
            programs,
            bg: Target::new(gl)?,
            blur: [Target::new(gl)?, Target::new(gl)?],
            glass: Target::new(gl)?,
            frame: Frame {
                screen: Vec2::new(100.0, 100.0),
                ppp: 1.0,
                time: 0.0,
                energy: 0.0,
                pan: 0.0,
                mouse: Pos2::new(-999.0, -999.0),
                tint: [1.0; 3],
                deep: [0.0; 3],
                ripples: [[0.0; 4]; 6],
                quality: 1,
                radius: 0.0,
            },
            ready: false,
        };
        gl.bind_texture(glow::TEXTURE_2D, None);
        Ok(r)
    }

    fn screen_px(&self) -> (f32, f32) {
        ((self.frame.screen.x * self.frame.ppp).round().max(1.0), (self.frame.screen.y * self.frame.ppp).round().max(1.0))
    }

    unsafe fn begin(&self, gl: &glow::Context, t: &Target) {
        gl.bind_framebuffer(glow::FRAMEBUFFER, Some(t.fbo));
        gl.framebuffer_texture_2d(glow::FRAMEBUFFER, glow::COLOR_ATTACHMENT0, glow::TEXTURE_2D, Some(t.tex), 0);
        gl.disable(glow::SCISSOR_TEST);
    }

    unsafe fn end(&self, gl: &glow::Context, fbo: Option<glow::Framebuffer>) {
        gl.bind_framebuffer(glow::FRAMEBUFFER, fbo);
        gl.enable(glow::SCISSOR_TEST);
    }

    unsafe fn blend(&self, gl: &glow::Context) {
        gl.enable(glow::BLEND);
        gl.blend_equation(glow::FUNC_ADD);
        gl.blend_func(glow::ONE, glow::ONE_MINUS_SRC_ALPHA);
    }

    unsafe fn draw(&self, gl: &glow::Context, name: &str, quad: [f32; 4], screen: (f32, f32), set: impl FnOnce(&Uniforms)) {
        let p = &self.programs[name];
        gl.viewport(0, 0, screen.0 as i32, screen.1 as i32);
        gl.use_program(Some(p.id));
        gl.disable(glow::CULL_FACE);
        let u = Uniforms { gl, p };
        u.v4("u_quad", quad);
        u.v2("u_screen", [screen.0, screen.1]);
        set(&u);
        gl.bind_vertex_array(Some(self.vao));
        gl.draw_arrays(glow::TRIANGLE_STRIP, 0, 4);
    }

    /// Tło i jego rozmyta kopia, z której korzystają panele.
    unsafe fn prepare(&mut self, gl: &glow::Context, fbo: Option<glow::Framebuffer>) {
        let f = self.frame;
        let (w, h) = self.screen_px();
        let k = [0.5, 1.0, 1.0][f.quality.min(2) as usize];
        self.bg.resize(gl, ((w * k) as i32, (h * k) as i32));
        let small = (((w / 6.0) as i32).max(1), ((h / 6.0) as i32).max(1));
        self.blur[0].resize(gl, small);
        self.blur[1].resize(gl, small);

        gl.disable(glow::BLEND);
        self.begin(gl, &self.bg);
        let s = (self.bg.size.0 as f32, self.bg.size.1 as f32);
        self.draw(gl, "bg", [0.0, 0.0, s.0, s.1], s, |u| {
            u.v2("u_mouse", [(f.mouse.x - f.screen.x * 0.5) / f.screen.y, (f.mouse.y - f.screen.y * 0.5) / f.screen.y]);
            u.v3("u_tint", f.tint);
            u.v3("u_deep", f.deep);
            u.f("u_time", f.time);
            u.f("u_energy", f.energy);
            u.f("u_pan", f.pan);
            gl.uniform_4_f32_slice(u.at("u_rip"), f.ripples.as_flattened());
        });
        let s = (small.0 as f32, small.1 as f32);
        for i in 0..4 {
            let src = if i == 0 { self.bg.tex } else { self.blur[(i + 1) % 2].tex };
            self.begin(gl, &self.blur[i % 2]);
            self.draw(gl, "blur", [0.0, 0.0, s.0, s.1], s, |u| {
                u.tex("u_tex", 0, src);
                u.v2("u_dir", if i % 2 == 0 { [1.0, 0.0] } else { [0.0, 1.0] });
            });
        }
        // Ostatni przebieg trafił do blur[1], panele czytają blur[0].
        self.blur.swap(0, 1);
        self.end(gl, fbo);
        self.ready = true;
    }

    unsafe fn destroy(self, gl: &glow::Context) {
        for p in self.programs.values() {
            gl.delete_program(p.id);
        }
        let [a, b] = self.blur;
        for t in [self.bg, a, b, self.glass] {
            gl.delete_framebuffer(t.fbo);
            gl.delete_texture(t.tex);
        }
        gl.delete_vertex_array(self.vao);
    }
}
