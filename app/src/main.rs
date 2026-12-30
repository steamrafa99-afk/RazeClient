#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]
//! Janela do RazeClient: chama o motor (razecore) e mostra o andamento.

use razecore::{install, launch};
use serde::Serialize;
use std::path::PathBuf;
use std::process::Child;
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::Mutex;
use std::time::{Duration, Instant};
use tauri::{AppHandle, Emitter, Manager, State};

#[derive(Default)]
struct Game { child: Mutex<Option<Child>>, installing: AtomicBool }

#[derive(Serialize, Clone)]
struct Progress { stage: String, done: usize, total: usize }

#[derive(Serialize)]
struct Log { text: String, hint: Option<&'static str> }

fn root(app: &AppHandle) -> Result<PathBuf, String> {
    app.path().app_data_dir().map_err(|e| e.to_string())
}

#[tauri::command]
async fn versions() -> Result<Vec<String>, String> {
    tauri::async_runtime::spawn_blocking(|| {
        Ok(install::versions()?.into_iter()
            .filter(|v| v.kind == "release")
            // o motor cuida da 1.13 em diante
            .filter(|v| !matches!(v.id.split('.').nth(1).and_then(|n| n.parse::<u32>().ok()), Some(n) if v.id.starts_with("1.") && n < 13))
            .map(|v| v.id).collect())
    }).await.map_err(|e| e.to_string())?
}

#[tauri::command]
fn installed(app: AppHandle) -> Result<Vec<String>, String> { Ok(install::installed(&root(&app)?)) }

#[tauri::command]
fn settings(app: AppHandle) -> Result<launch::Settings, String> { Ok(launch::Settings::load(&root(&app)?)) }

#[tauri::command]
fn save_settings(app: AppHandle, settings: launch::Settings) -> Result<(), String> { settings.sanitized().save(&root(&app)?) }

async fn run_install(app: AppHandle, minecraft: String, fabric: bool) -> Result<String, String> {
    let dir = root(&app)?;
    let game = app.state::<Game>();
    if game.installing.swap(true, Ordering::SeqCst) { return Err("Já existe uma instalação em andamento".into()); }
    let handle = app.clone();
    let result = tauri::async_runtime::spawn_blocking(move || {
        let threads = launch::Settings::load(&dir).downloads;
        let last = Mutex::new(Instant::now() - Duration::from_secs(1));
        let report = install::install(&dir, &minecraft, fabric, threads, &|stage, done, total| {
            let mut last = last.lock().unwrap();
            if done == total || last.elapsed() > Duration::from_millis(80) {
                *last = Instant::now();
                let _ = handle.emit("progress", Progress { stage: stage.into(), done, total });
            }
        })?;
        Ok::<_, String>(format!("{}: {} arquivos conferidos, {} baixados", report.profile.id, report.checked, report.downloaded))
    }).await.map_err(|e| e.to_string());
    game.installing.store(false, Ordering::SeqCst);
    result?
}

#[tauri::command]
async fn install_version(app: AppHandle, minecraft: String, fabric: bool) -> Result<String, String> {
    run_install(app, minecraft, fabric).await
}

#[tauri::command]
async fn repair(app: AppHandle, id: String) -> Result<String, String> {
    let profile = install::load(&root(&app)?, &id)?;
    run_install(app, profile.minecraft, profile.loader.is_some()).await
}

fn alive(game: &Game) -> bool {
    let mut slot = game.child.lock().unwrap();
    match slot.as_mut().map(|c| c.try_wait()) {
        Some(Ok(None)) => true,
        _ => { *slot = None; false }
    }
}

#[tauri::command]
async fn play_demo(app: AppHandle, id: String) -> Result<(), String> {
    let dir = root(&app)?;
    let game: State<Game> = app.state();
    if alive(&game) { return Err("O jogo já está aberto".into()); }
    let profile = install::load(&dir, &id)?;
    let running = launch::launch_demo(&dir, &profile, &launch::Settings::load(&dir))?;
    *game.child.lock().unwrap() = Some(running.child);
    Ok(())
}

#[tauri::command]
fn stop(game: State<Game>) {
    if let Some(child) = game.child.lock().unwrap().as_mut() { let _ = child.kill(); }
}

#[tauri::command]
fn running(game: State<Game>) -> bool { alive(&game) }

#[tauri::command]
fn game_log(app: AppHandle) -> Result<Log, String> {
    let bytes = std::fs::read(root(&app)?.join("logs/ultimo-jogo.log")).unwrap_or_default();
    let all = String::from_utf8_lossy(&bytes);
    let lines: Vec<&str> = all.lines().collect();
    Ok(Log { hint: launch::diagnose(&all), text: lines[lines.len().saturating_sub(500)..].join("\n") })
}

#[tauri::command]
fn open_folder(app: AppHandle) -> Result<(), String> {
    let dir = root(&app)?;
    std::fs::create_dir_all(&dir).map_err(|e| e.to_string())?;
    let program = if cfg!(windows) { "explorer" } else if cfg!(target_os = "macos") { "open" } else { "xdg-open" };
    std::process::Command::new(program).arg(dir).spawn().map(|_| ()).map_err(|e| e.to_string())
}

fn main() {
    tauri::Builder::default()
        .manage(Game::default())
        .invoke_handler(tauri::generate_handler![versions, installed, settings, save_settings, install_version, repair,
            play_demo, stop, running, game_log, open_folder])
        .run(tauri::generate_context!())
        .expect("erro ao iniciar o RazeClient");
}
