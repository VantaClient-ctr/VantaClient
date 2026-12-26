fn main() {
    println!("cargo:rerun-if-changed=assets/vanta.ico");
    if std::env::var("CARGO_CFG_TARGET_OS").as_deref() == Ok("windows") {
        let mut res = winresource::WindowsResource::new();
        res.set_icon("assets/vanta.ico");
        res.set("ProductName", "Vanta Client");
        res.set("FileDescription", "Vanta Client");
        if let Err(e) = res.compile() {
            println!("cargo:warning=Nie udało się dodać ikony do .exe: {e}");
        }
    }
}
