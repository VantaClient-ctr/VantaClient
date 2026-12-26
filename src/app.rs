//! Stan aplikacji i zadania w tle. Rysowaniem zajmuje się moduł `ui`.
use crate::core::auth::{self, Session};
use crate::core::install::{self, VersionEntry};
use crate::core::model::*;
use crate::core::{client, launch, mods, music, net, ping};
use crate::gfx::Gfx;
use crate::ui;
use anyhow::Result;
use eframe::egui::{self, ColorImage, Pos2, TextureHandle, Vec2};
use std::collections::{HashMap, HashSet, VecDeque};
use std::io::{BufRead, BufReader, Read};
use std::sync::atomic::{AtomicBool, Ordering::Relaxed};
use std::sync::mpsc::{channel, Receiver, Sender};
use std::sync::{Arc, Mutex};
use std::time::{Duration, Instant};

#[derive(Clone, Copy, PartialEq, Eq, Debug)]
pub enum Page {
    Home,
    Instances,
    Mods,
    Servers,
    Console,
    Settings,
}

pub enum Msg {
    Versions(Result<Vec<VersionEntry>>),
    Progress(String, f32),
    Started,
    Log(String),
    Ended { id: String, secs: u64, error: Option<String> },
    Hits(u64, Result<Vec<mods::Hit>>),
    ModDone { key: String, text: Result<String> },
    Image(String, Option<ColorImage>),
    Pinged(String, Result<ping::Status, String>),
    LoginPage(Result<String>),
    LoggedIn(Result<Option<Session>>, bool),
}

#[derive(Clone)]
pub struct Outbox {
    tx: Sender<Msg>,
    ctx: egui::Context,
}

impl Outbox {
    pub fn send(&self, m: Msg) {
        let _ = self.tx.send(m);
        self.ctx.request_repaint();
    }
}

#[derive(Clone, PartialEq, Debug)]
pub enum Run {
    Idle,
    Installing { stage: String, progress: f32 },
    Playing { since: Instant },
}

pub enum Ping {
    Waiting,
    Up(ping::Status),
    Down(String),
}

pub enum Modal {
    /// `None` oznacza nową instancję, `Some` edycję istniejącej.
    Edit { index: Option<usize>, draft: Instance, snapshots: bool },
    Delete { index: usize },
    /// Adres strony logowania, gdy jest już otwarta w przeglądarce.
    Login { url: Option<String> },
}

pub struct Toast {
    pub text: String,
    pub error: bool,
    pub born: Instant,
}

/// Sprężyna: naturalny ruch bez sztywnych czasów trwania.
#[derive(Clone, Copy, Default)]
pub struct Spring {
    pub x: f32,
    pub v: f32,
}

impl Spring {
    pub fn at(x: f32) -> Self {
        Self { x, v: 0.0 }
    }
    pub fn step(&mut self, target: f32, stiffness: f32, damping: f32, dt: f32) {
        let n = (dt / 0.004).ceil().max(1.0);
        for _ in 0..n as usize {
            self.v += ((target - self.x) * stiffness - self.v * damping) * (dt / n);
            self.x += self.v * (dt / n);
        }
    }
}

pub struct Motion {
    pub time: f32,
    pub intro: f32,
    pub page_t: f32,
    pub page_dir: f32,
    pub pan: Spring,
    pub nav: Spring,
    pub level: Spring,
    pub energy: Spring,
    pub home: Spring,
    pub slosh: [Spring; 2],
    pub look: [Spring; 2],
    pub ripples: VecDeque<(Pos2, f32, f32)>,
    pub flavor: [Spring; 6],
    pub last_mouse: Pos2,
}

pub struct App {
    pub gfx: Gfx,
    pub paths: Paths,
    pub settings: Settings,
    pub instances: Vec<Instance>,
    pub servers: Vec<Server>,
    pub page: Page,
    pub modal: Option<Modal>,
    pub toasts: Vec<Toast>,
    pub motion: Motion,
    pub versions: Vec<VersionEntry>,
    pub versions_error: Option<String>,
    pub run: Run,
    pub running_id: Option<String>,
    pub log: VecDeque<String>,
    pub session: Option<Session>,
    pub restoring: bool,
    pub query: String,
    pub query_at: Option<Instant>,
    pub query_id: u64,
    pub hits: Option<Result<Vec<mods::Hit>, String>>,
    pub mods_tab: usize,
    pub busy_mods: HashSet<String>,
    pub local_mods: Vec<mods::LocalMod>,
    pub mod_registry: std::collections::BTreeMap<String, String>,
    pub images: HashMap<String, Option<TextureHandle>>,
    pub pings: HashMap<String, Ping>,
    pub new_server: Server,
    pub total_ram: u32,
    pub out: Outbox,
    rx: Receiver<Msg>,
    image_tx: Sender<String>,
    cancel: Arc<AtomicBool>,
    login_cancel: Arc<AtomicBool>,
}

impl App {
    pub fn new(cc: &eframe::CreationContext<'_>) -> Result<Self, Box<dyn std::error::Error + Send + Sync>> {
        let gl = cc.gl.as_ref().ok_or("Karta graficzna nie obsługuje OpenGL 3.3")?;
        let gfx = Gfx::new(gl)?;
        ui::theme::install(&cc.egui_ctx);

        let paths = Paths::new(Paths::default_root());
        std::fs::create_dir_all(&paths.root)?;
        let settings: Settings = paths.load("ustawienia.json").unwrap_or_default();
        let instances: Vec<Instance> = paths.load("instancje.json").unwrap_or_else(|| {
            let mut i = Instance::new("Vanta FPS", "1.21.4", Loader::Fabric, 4096);
            i.fps_pack = true;
            vec![i]
        });
        let servers = paths.load("serwery.json").unwrap_or_default();

        let (tx, rx) = channel();
        let out = Outbox { tx, ctx: cc.egui_ctx.clone() };
        let image_tx = image_workers(out.clone());
        let mut sys = sysinfo::System::new();
        sys.refresh_memory();
        let total_ram = (sys.total_memory() / (1 << 20)).max(4096) as u32;

        let intro = if settings.animations { 0.0 } else { 9.0 };
        let mut app = Self {
            gfx,
            paths,
            instances,
            servers,
            page: Page::Home,
            modal: None,
            toasts: vec![],
            motion: Motion {
                time: 40.0,
                intro,
                page_t: 1.0,
                page_dir: 1.0,
                pan: Spring::default(),
                nav: Spring::default(),
                level: Spring::at(0.0),
                energy: Spring::default(),
                home: Spring::at(1.0),
                slosh: Default::default(),
                look: Default::default(),
                ripples: VecDeque::new(),
                flavor: ui::theme::flavor_springs(settings.flavor),
                last_mouse: Pos2::ZERO,
            },
            versions: vec![],
            versions_error: None,
            run: Run::Idle,
            running_id: None,
            log: VecDeque::new(),
            session: None,
            restoring: false,
            query: String::new(),
            query_at: None,
            query_id: 0,
            hits: None,
            mods_tab: 0,
            busy_mods: HashSet::new(),
            local_mods: vec![],
            mod_registry: Default::default(),
            images: HashMap::new(),
            pings: HashMap::new(),
            new_server: Server { name: String::new(), address: String::new() },
            total_ram,
            out,
            rx,
            image_tx,
            cancel: Arc::default(),
            login_cancel: Arc::default(),
            settings,
        };
        app.fix_selection();
        app.refresh_versions();
        app.restore_session();
        Ok(app)
    }

    fn task(&self, f: impl FnOnce(&Outbox) + Send + 'static) {
        let out = self.out.clone();
        std::thread::spawn(move || f(&out));
    }

    pub fn toast(&mut self, text: impl Into<String>, error: bool) {
        self.toasts.push(Toast { text: text.into(), error, born: Instant::now() });
        if self.toasts.len() > 3 {
            self.toasts.remove(0);
        }
    }

    pub fn save(&mut self) {
        self.fix_selection();
        let r = self
            .paths
            .save("ustawienia.json", &self.settings)
            .and_then(|_| self.paths.save("instancje.json", &self.instances))
            .and_then(|_| self.paths.save("serwery.json", &self.servers));
        if let Err(e) = r {
            self.toast(format!("Nie udało się zapisać ustawień: {e}"), true);
        }
    }

    fn fix_selection(&mut self) {
        self.settings.selected = self.settings.selected.min(self.instances.len().saturating_sub(1));
        self.settings.flavor = self.settings.flavor.min(ui::theme::FLAVORS.len() - 1);
    }

    pub fn current(&self) -> Option<&Instance> {
        self.instances.get(self.settings.selected)
    }

    pub fn select(&mut self, i: usize) {
        if i != self.settings.selected {
            let dir = if i > self.settings.selected { 1.0 } else { -1.0 };
            self.settings.selected = i;
            self.motion.slosh[0].v += dir * 1.5;
            self.hits = None;
            self.save();
            self.reload_mods();
        }
    }

    pub fn go(&mut self, page: Page) {
        if page == self.page {
            return;
        }
        let dir = if page as i32 > self.page as i32 { 1.0 } else { -1.0 };
        self.page = page;
        self.motion.page_t = 0.0;
        self.motion.page_dir = dir;
        self.motion.slosh[0].v -= dir * 2.2;
        match page {
            Page::Mods => {
                self.reload_mods();
                if self.hits.is_none() {
                    self.search_mods();
                }
            }
            Page::Servers => self.ping_all(),
            _ => {}
        }
    }

    pub fn refresh_versions(&mut self) {
        self.versions_error = None;
        let paths = self.paths.clone();
        self.task(move |o| o.send(Msg::Versions(install::versions(&paths))));
    }

    // Konto

    fn restore_session(&mut self) {
        if auth::client_id().is_empty() {
            return;
        }
        self.restoring = true;
        let paths = self.paths.clone();
        self.task(move |o| o.send(Msg::LoggedIn(auth::restore(&paths, auth::client_id()), true)));
    }

    pub fn login(&mut self) {
        if auth::client_id().is_empty() {
            self.toast("Logowanie nie jest jeszcze włączone w tej wersji launchera", true);
            return;
        }
        self.modal = Some(Modal::Login { url: None });
        self.login_cancel = Arc::default();
        let (paths, id, stop) = (self.paths.clone(), auth::client_id(), self.login_cancel.clone());
        self.task(move |o| match auth::begin(id) {
            Err(e) => o.send(Msg::LoginPage(Err(e))),
            Ok(flow) => {
                o.send(Msg::LoginPage(Ok(flow.url.clone())));
                let r = auth::finish(&paths, id, &flow, &stop);
                if !stop.load(Relaxed) {
                    o.send(Msg::LoggedIn(r.map(Some), false));
                }
            }
        });
    }

    pub fn cancel_login(&mut self) {
        self.login_cancel.store(true, Relaxed);
        self.modal = None;
    }

    pub fn logout(&mut self) {
        auth::logout(&self.paths);
        self.session = None;
        self.toast("Wylogowano", false);
    }

    // Gra

    pub fn play(&mut self, index: usize, server: Option<String>) {
        if self.run != Run::Idle {
            self.toast("Gra już się uruchamia", true);
            return;
        }
        let Some(inst) = self.instances.get(index).cloned() else { return };
        if server.is_some() && self.session.is_none() {
            self.toast("Do gry na serwerach potrzebne jest konto Microsoft", true);
            return;
        }
        self.settings.selected = index;
        self.go(Page::Home);
        self.log.clear();
        self.run = Run::Installing { stage: "Przygotowuję".into(), progress: 0.0 };
        self.running_id = Some(inst.id.clone());
        self.cancel = Arc::default();
        let (paths, cancel, session) = (self.paths.clone(), self.cancel.clone(), self.session.clone());
        let (jvm, nick) = (self.settings.jvm_args.clone(), self.settings.demo_name.clone());
        self.task(move |o| {
            let mut secs = 0;
            // Token żyje dobę, więc przed każdym startem odświeżamy konto.
            let session = match session {
                None => None,
                Some(_) => {
                    o.send(Msg::Progress("Sprawdzam konto".into(), 0.0));
                    match auth::restore(&paths, auth::client_id()) {
                        Ok(s) => {
                            o.send(Msg::LoggedIn(Ok(s.clone()), true));
                            s
                        }
                        Err(e) => return o.send(Msg::Ended { id: inst.id, secs, error: Some(format!("{e:#}")) }),
                    }
                }
            };
            let error = game_thread(o, &paths, &inst, session.as_ref(), server.as_deref(), &jvm, &nick, &cancel, &mut secs).err();
            // Przerwanie przez użytkownika to nie błąd.
            let error = error.filter(|_| !cancel.load(Relaxed)).map(|e| format!("{e:#}"));
            o.send(Msg::Ended { id: inst.id, secs, error });
        });
    }

    pub fn stop(&mut self) {
        self.cancel.store(true, Relaxed);
    }

    // Mody

    pub fn mods_dir(&self) -> Option<std::path::PathBuf> {
        self.current().map(|i| self.paths.game_dir(i).join("mods"))
    }

    pub fn reload_mods(&mut self) {
        if let Some(d) = self.mods_dir() {
            self.local_mods = mods::local(&d);
            self.mod_registry = mods::registry(&d);
        }
    }

    pub fn search_mods(&mut self) {
        let Some(i) = self.current().filter(|i| i.loader == Loader::Fabric) else { return };
        let (q, v) = (self.query.clone(), i.version.clone());
        self.query_id += 1;
        self.hits = None;
        let id = self.query_id;
        self.task(move |o| o.send(Msg::Hits(id, mods::search(&q, &v))));
    }

    pub fn install_mods(&mut self, key: &str, title: &str, projects: Vec<String>) {
        let (Some(dir), Some(i)) = (self.mods_dir(), self.current().cloned()) else { return };
        if !self.busy_mods.insert(key.to_owned()) {
            return;
        }
        let (key, title, version) = (key.to_owned(), title.to_owned(), i.version);
        self.task(move |o| {
            let list: Vec<&str> = projects.iter().map(String::as_str).collect();
            let r = mods::install(&dir, &list, &version, &AtomicBool::new(false));
            let text = r.map(|(n, missing)| match (n, missing.len()) {
                (0, 0) => format!("{title}: wszystko jest już zainstalowane"),
                (0, _) => format!("{title}: brak wydania dla {version}"),
                (_, 0) => format!("Zainstalowano: {title}"),
                (n, m) => format!("Zainstalowano mody: {n}. Bez wydania dla {version}: {m}"),
            });
            o.send(Msg::ModDone { key, text });
        });
    }

    // Serwery

    pub fn ping_all(&mut self) {
        for s in self.servers.clone() {
            self.ping(&s.address);
        }
    }

    pub fn ping(&mut self, address: &str) {
        self.pings.insert(address.to_owned(), Ping::Waiting);
        let a = address.to_owned();
        self.task(move |o| {
            let r = ping::ping(&a).map_err(|e| e.to_string());
            o.send(Msg::Pinged(a, r));
        });
    }

    /// Obrazek z sieci. Pierwsze zapytanie zleca pobranie w tle.
    pub fn image(&mut self, url: &str) -> Option<TextureHandle> {
        if let Some(t) = self.images.get(url) {
            return t.clone();
        }
        self.images.insert(url.to_owned(), None);
        let _ = self.image_tx.send(url.to_owned());
        None
    }

    fn receive(&mut self, ctx: &egui::Context) {
        while let Ok(m) = self.rx.try_recv() {
            match m {
                Msg::Versions(Ok(v)) => self.versions = v,
                Msg::Versions(Err(e)) => self.versions_error = Some(e.to_string()),
                Msg::Progress(stage, progress) => {
                    if matches!(self.run, Run::Installing { .. }) {
                        self.run = Run::Installing { stage, progress };
                    }
                }
                Msg::Started => {
                    self.run = Run::Playing { since: Instant::now() };
                    if self.settings.minimize_on_launch {
                        ctx.send_viewport_cmd(egui::ViewportCommand::Minimized(true));
                    }
                }
                Msg::Log(l) => {
                    if self.log.len() >= 5000 {
                        self.log.pop_front();
                    }
                    self.log.push_back(l);
                }
                Msg::Ended { id, secs, error } => {
                    let played = matches!(self.run, Run::Playing { .. });
                    self.run = Run::Idle;
                    self.running_id = None;
                    if let Some(i) = self.instances.iter_mut().find(|i| i.id == id) {
                        i.play_secs += secs;
                    }
                    self.save();
                    self.reload_mods();
                    if played && self.settings.minimize_on_launch {
                        ctx.send_viewport_cmd(egui::ViewportCommand::Minimized(false));
                    }
                    if let Some(e) = error {
                        self.toast(e, true);
                    }
                }
                Msg::Hits(id, r) if id == self.query_id => self.hits = Some(r.map_err(|e| e.to_string())),
                Msg::Hits(..) => {}
                Msg::ModDone { key, text } => {
                    self.busy_mods.remove(&key);
                    self.reload_mods();
                    match text {
                        Ok(t) => self.toast(t, false),
                        Err(e) => self.toast(e.to_string(), true),
                    }
                }
                Msg::Image(url, img) => {
                    let tex = img.map(|i| {
                        let small = i.size[0] <= 16;
                        ctx.load_texture(&url, i, if small { egui::TextureOptions::NEAREST } else { egui::TextureOptions::LINEAR })
                    });
                    self.images.insert(url, tex);
                }
                Msg::Pinged(a, r) => {
                    self.pings.insert(a, r.map_or_else(Ping::Down, Ping::Up));
                }
                Msg::LoginPage(Ok(page)) => {
                    if let Some(Modal::Login { url }) = &mut self.modal {
                        let _ = open::that_detached(&page);
                        *url = Some(page);
                    }
                }
                Msg::LoginPage(Err(e)) => {
                    self.modal = None;
                    self.toast(e.to_string(), true);
                }
                Msg::LoggedIn(r, silent) => {
                    self.restoring = false;
                    if matches!(self.modal, Some(Modal::Login { .. })) {
                        self.modal = None;
                    }
                    match r {
                        Ok(Some(s)) => {
                            if !silent {
                                ctx.send_viewport_cmd(egui::ViewportCommand::Focus);
                                self.toast(format!("Cześć, {}", s.name), false);
                            }
                            self.session = Some(s);
                        }
                        Ok(None) => {}
                        Err(e) => self.toast(e.to_string(), true),
                    }
                }
            }
        }
    }

    fn animate(&mut self, ctx: &egui::Context) {
        let on = self.settings.animations;
        let (dt, mouse, press, screen) = ctx.input(|i| {
            (
                i.stable_dt.min(0.05),
                i.pointer.latest_pos().unwrap_or(Pos2::new(-900.0, -900.0)),
                i.pointer.primary_pressed().then(|| i.pointer.interact_pos()).flatten(),
                i.content_rect(),
            )
        });
        let (install, playing) = match &self.run {
            Run::Installing { progress, .. } => (Some(*progress), false),
            Run::Playing { .. } => (None, true),
            Run::Idle => (None, false),
        };
        let level = install.map_or(if playing { 0.86 } else { 0.60 }, |p| 0.06 + 0.86 * p);
        let m = &mut self.motion;
        let instant = !on;
        if instant {
            m.intro = 9.0;
            m.page_t = 1.0;
        }
        m.intro += dt;
        m.page_t = (m.page_t + dt / 0.42).min(1.0);
        if on {
            m.time += dt * (1.0 + m.energy.x.max(0.0) * 0.9);
        }
        let page = self.page as usize as f32;
        let go = |s: &mut Spring, t: f32, k: f32, d: f32| if instant { *s = Spring::at(t) } else { s.step(t, k, d, dt) };
        go(&mut m.pan, page, 26.0, 9.0);
        go(&mut m.nav, page.min(3.0), 260.0, 24.0);
        go(&mut m.home, if self.page == Page::Home { 1.0 } else { 0.0 }, 70.0, 15.0);
        if m.intro > 0.9 {
            go(&mut m.level, level, 9.0, 4.2);
        }
        go(&mut m.energy, if install.is_some() { 1.0 } else if playing { 0.35 } else { 0.0 }, 12.0, 6.0);
        let target = ui::theme::flavor_target(self.settings.flavor);
        for (s, t) in m.flavor.iter_mut().zip(target) {
            go(s, t, 22.0, 9.0);
        }
        let inside = screen.contains(mouse);
        let look = if inside && on { (mouse - screen.center()) / screen.size() * 2.0 } else { Vec2::ZERO };
        go(&mut m.look[0], look.x, 20.0, 8.0);
        go(&mut m.look[1], look.y, 20.0, 8.0);
        // Ruch myszą lekko kołysze napojem.
        if inside && on && screen.contains(m.last_mouse) {
            let d = (mouse - m.last_mouse) / screen.width();
            m.slosh[0].v += (d.x * 1.6).clamp(-0.2, 0.2);
            m.slosh[1].v += (d.y * 1.2).clamp(-0.2, 0.2);
        }
        m.last_mouse = mouse;
        for s in &mut m.slosh {
            if instant {
                *s = Spring::default();
            } else {
                s.step(0.0, 60.0, 2.6, dt);
                s.x = s.x.clamp(-0.28, 0.28);
            }
        }
        for r in &mut m.ripples {
            r.1 += dt;
        }
        m.ripples.retain(|r| r.1 < 3.0);
        if let (Some(p), true) = (press, on) {
            if m.ripples.len() >= 6 {
                m.ripples.pop_front();
            }
            m.ripples.push_back((p, 0.0, 1.0));
        }

        let mut ripples = [[0.0; 4]; 6];
        for (o, (p, age, s)) in ripples.iter_mut().zip(&m.ripples) {
            let c = (*p - screen.center()) / screen.height();
            *o = [c.x, c.y, *age, *s];
        }
        let (tint, deep) = ui::theme::colors(&m.flavor);
        let maximized = ctx.input(|i| i.viewport().maximized.unwrap_or(false));
        self.gfx.frame = crate::gfx::Frame {
            screen: screen.size(),
            ppp: ctx.pixels_per_point(),
            time: m.time,
            energy: m.energy.x.clamp(0.0, 1.2),
            pan: m.pan.x,
            mouse,
            tint,
            deep,
            ripples,
            quality: self.settings.quality,
            radius: if maximized { 0.0 } else { 14.0 },
        };

        // W tle i podczas gry launcher prawie nie używa karty graficznej.
        let (focused, minimized) = ctx.input(|i| (i.focused, i.viewport().minimized.unwrap_or(false)));
        if !on || minimized {
            ctx.request_repaint_after(Duration::from_secs(1));
        } else if focused || m.intro < 4.0 {
            ctx.request_repaint();
        } else {
            ctx.request_repaint_after(Duration::from_millis(if playing { 1000 } else { 50 }));
        }
    }
}

impl eframe::App for App {
    fn clear_color(&self, _: &egui::Visuals) -> [f32; 4] {
        [0.0; 4]
    }

    fn update(&mut self, ctx: &egui::Context, _: &mut eframe::Frame) {
        self.receive(ctx);
        if self.query_at.is_some_and(|t| t.elapsed() > Duration::from_millis(350)) {
            self.query_at = None;
            self.search_mods();
        }
        self.toasts.retain(|t| t.born.elapsed().as_secs_f32() < if t.error { 8.0 } else { 4.0 });
        self.animate(ctx);
        ui::show(self, ctx);
    }

    fn on_exit(&mut self, gl: Option<&eframe::glow::Context>) {
        self.login_cancel.store(true, Relaxed);
        if matches!(self.run, Run::Installing { .. }) {
            self.cancel.store(true, Relaxed);
        }
        self.save();
        if let Some(gl) = gl {
            self.gfx.destroy(gl);
        }
    }
}

#[allow(clippy::too_many_arguments)]
fn game_thread(
    out: &Outbox,
    paths: &Paths,
    inst: &Instance,
    session: Option<&Session>,
    server: Option<&str>,
    jvm: &str,
    nick: &str,
    cancel: &AtomicBool,
    secs: &mut u64,
) -> Result<()> {
    let last = Mutex::new((String::new(), -1.0f32));
    let game = install::install(paths, inst, cancel, &|stage, p| {
        let mut l = last.lock().unwrap();
        if l.0 != stage || (p - l.1).abs() > 0.002 {
            *l = (stage.to_owned(), p);
            out.send(Msg::Progress(stage.to_owned(), p));
        }
    })?;
    let mods_dir = paths.game_dir(inst).join("mods");
    let mark = mods_dir.join(".fps");
    if inst.fps_pack && inst.loader == Loader::Fabric && !mark.exists() {
        out.send(Msg::Progress("Dodaję mody FPS".into(), 0.98));
        match mods::install(&mods_dir, mods::FPS_PACK, &inst.version, cancel) {
            Ok((n, _)) => {
                out.send(Msg::Log(format!("[Vanta] Dodano mody FPS: {n}")));
                std::fs::write(mark, b"")?;
            }
            Err(e) => out.send(Msg::Log(format!("[Vanta] Nie udało się dodać modów FPS: {e}"))),
        }
    }
    if inst.loader == Loader::Fabric {
        out.send(Msg::Progress("Dodaję klienta Vanty".into(), 0.99));
        if let Err(e) = client::sync(&mods_dir, inst, cancel) {
            // Bez klienta gra też działa, więc nie blokujemy startu.
            out.send(Msg::Log(format!("[Vanta] Nie udało się dodać klienta: {e}")));
        }
    }
    if cancel.load(Relaxed) {
        anyhow::bail!("Przerwano");
    }
    out.send(Msg::Progress("Uruchamiam".into(), 1.0));
    let args = launch::command_line(paths, inst, &game, session, server, jvm, nick);
    let mut child = launch::spawn(paths, inst, &game, &args)?;
    let start = Instant::now();
    out.send(Msg::Started);
    // Klient w grze czyta z tego pliku, jaka piosenka teraz gra.
    let playing = Arc::new(AtomicBool::new(true));
    let music = inst.vanta.then(|| music::watch(paths.game_dir(inst).join("config"), playing.clone()));
    // Token konta nigdy nie trafia do konsoli.
    let token = session.map(|s| s.token.clone()).unwrap_or_default();
    let pipes: [Option<Box<dyn Read + Send>>; 2] =
        [child.stdout.take().map(|p| Box::new(p) as _), child.stderr.take().map(|p| Box::new(p) as _)];
    let readers: Vec<_> = pipes
        .into_iter()
        .flatten()
        .map(|p| {
            let (out, token) = (out.clone(), token.clone());
            std::thread::spawn(move || {
                let mut r = BufReader::new(p);
                let mut line = Vec::new();
                while r.read_until(b'\n', &mut line).is_ok_and(|n| n > 0) {
                    let mut s = String::from_utf8_lossy(&line).trim_end().to_owned();
                    if !token.is_empty() {
                        s = s.replace(&token, "***");
                    }
                    out.send(Msg::Log(s));
                    line.clear();
                }
            })
        })
        .collect();
    let status = loop {
        if let Some(s) = child.try_wait()? {
            break s;
        }
        if cancel.load(Relaxed) {
            let _ = child.kill();
        }
        std::thread::sleep(Duration::from_millis(150));
    };
    *secs = start.elapsed().as_secs();
    playing.store(false, Relaxed);
    if let Some(m) = music {
        let _ = m.join();
    }
    for r in readers {
        let _ = r.join();
    }
    if !status.success() {
        anyhow::bail!("Gra zamknęła się z błędem. Szczegóły są w konsoli");
    }
    Ok(())
}

fn image_workers(out: Outbox) -> Sender<String> {
    let (tx, rx) = channel::<String>();
    let rx = Arc::new(Mutex::new(rx));
    for _ in 0..4 {
        let (rx, out) = (rx.clone(), out.clone());
        std::thread::spawn(move || loop {
            let Ok(url) = rx.lock().unwrap().recv() else { return };
            let img = load_image(&url).ok();
            out.send(Msg::Image(url, img));
        });
    }
    tx
}

fn load_image(url: &str) -> Result<ColorImage> {
    let img = image::load_from_memory(&net::get_bytes(url, 8 << 20)?)?;
    let img = if url.contains("textures.minecraft.net") {
        // Ze skórki wycinamy twarz razem z warstwą czapki.
        let skin = img.to_rgba8();
        anyhow::ensure!(skin.width() >= 64 && skin.height() >= 16, "Nieprawidłowa skórka");
        let mut face = image::imageops::crop_imm(&skin, 8, 8, 8, 8).to_image();
        let hat = image::imageops::crop_imm(&skin, 40, 8, 8, 8).to_image();
        image::imageops::overlay(&mut face, &hat, 0, 0);
        face
    } else {
        img.thumbnail(96, 96).to_rgba8()
    };
    Ok(ColorImage::from_rgba_unmultiplied([img.width() as _, img.height() as _], img.as_raw()))
}
