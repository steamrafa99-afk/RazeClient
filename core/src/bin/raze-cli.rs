//! Ferramenta de linha de comando, usada nos testes automáticos.
use razecore::{install, launch};
use std::path::PathBuf;
use std::sync::atomic::{AtomicUsize, Ordering};
use std::time::{Duration, Instant};

fn main() {
    if let Err(e) = run() {
        eprintln!("ERRO: {e}");
        std::process::exit(1);
    }
}

fn run() -> razecore::Result<()> {
    let args: Vec<String> = std::env::args().skip(1).collect();
    let usage = "uso: raze-cli <install|demo> <pasta> <versão> [--fabric]";
    let [command, root, version, rest @ ..] = args.as_slice() else { return Err(usage.into()) };
    let root = std::env::current_dir().map_err(|e| e.to_string())?.join(PathBuf::from(root));
    let fabric = rest.iter().any(|a| a == "--fabric");
    let last = AtomicUsize::new(usize::MAX);
    let report = install::install(&root, version, fabric, 8, &|stage, done, total| {
        let percent = done * 10 / total.max(1);
        if last.swap(percent, Ordering::Relaxed) != percent { println!("{stage}: {done}/{total}"); }
    })?;
    println!("INSTALADO id={} conferidos={} baixados={}", report.profile.id, report.checked, report.downloaded);
    if command == "demo" {
        let mut running = launch::launch_demo(&root, &report.profile, &launch::Settings::load(&root))?;
        let start = Instant::now();
        let seconds: u64 = std::env::var("RAZE_SEGUNDOS").ok().and_then(|v| v.parse().ok()).unwrap_or(120);
        while start.elapsed() < Duration::from_secs(seconds) {
            if let Some(status) = running.child.try_wait().map_err(|e| e.to_string())? {
                println!("{}", std::fs::read_to_string(&running.log).unwrap_or_default());
                return Err(format!("o jogo fechou sozinho: {status}"));
            }
            std::thread::sleep(Duration::from_secs(1));
        }
        let _ = running.child.kill();
        println!("{}", std::fs::read_to_string(&running.log).unwrap_or_default());
        println!("DEMO_VIVA {seconds}s");
    }
    Ok(())
}
