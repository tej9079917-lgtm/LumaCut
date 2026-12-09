fn main() {
    println!("cargo:rerun-if-changed=assets/lumacut.ico");
    println!("cargo:rerun-if-changed=assets/lumacut_icon_64.rgba");

    #[cfg(target_os = "windows")]
    {
        let mut res = winresource::WindowsResource::new();
        res.set_icon("assets/lumacut.ico");
        res.set("ProductName", "LumaCut Studio");
        res.set(
            "FileDescription",
            "LumaCut Studio — Native Rust Windows Pro NLE",
        );
        if let Err(err) = res.compile() {
            println!("cargo:warning=Could not embed Windows EXE icon resource: {err}");
        }
    }
}
