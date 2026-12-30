//! Monta a linha de comando e abre o jogo, gravando a saída em um arquivo de log.
use crate::install::Profile;
use crate::Result;
use serde::{Deserialize, Serialize};
use std::fs;
use std::path::{Path, PathBuf};
use std::process::{Child, Command, Stdio};

#[derive(Serialize, Deserialize, Clone)]
#[serde(default)]
pub struct Settings {
    pub ram_mb: u32,
    pub width: u32,
    pub height: u32,
    pub fullscreen: bool,
    pub jvm_args: String,
    pub downloads: usize,
}
impl Default for Settings {
    fn default() -> Self {
        Settings { ram_mb: 3072, width: 1280, height: 720, fullscreen: false,
            jvm_args: "-XX:+UseG1GC -XX:MaxGCPauseMillis=50".into(), downloads: 8 }
    }
}
impl Settings {
    pub fn sanitized(mut self) -> Self {
        self.ram_mb = self.ram_mb.clamp(1024, 32768);
        self.width = self.width.clamp(640, 7680);
        self.height = self.height.clamp(480, 4320);
        self.downloads = self.downloads.clamp(1, 16);
        self
    }
    pub fn load(root: &Path) -> Self {
        fs::read_to_string(root.join("settings.json")).ok()
            .and_then(|t| serde_json::from_str::<Settings>(&t).ok()).unwrap_or_default().sanitized()
    }
    pub fn save(&self, root: &Path) -> Result<()> {
        user_jvm_args(&self.jvm_args)?;
        fs::create_dir_all(root).map_err(|e| e.to_string())?;
        fs::write(root.join("settings.json"), serde_json::to_vec_pretty(self).map_err(|e| e.to_string())?).map_err(|e| e.to_string())
    }
}

/// Só ajustes de memória e coletor de lixo. Opções que executam programas ou carregam código são recusadas.
pub fn user_jvm_args(text: &str) -> Result<Vec<String>> {
    const EXACT: [&str; 5] = ["-XX:+ParallelRefProcEnabled", "-XX:+DisableExplicitGC", "-XX:+AlwaysPreTouch",
        "-XX:+UnlockExperimentalVMOptions", "-XX:+PerfDisableSharedMem"];
    const PREFIX: [&str; 8] = ["-XX:+Use", "-XX:-Use", "-XX:G1", "-XX:MaxGCPauseMillis=", "-XX:ParallelGCThreads=",
        "-XX:ConcGCThreads=", "-XX:SurvivorRatio=", "-Xss"];
    let mut out = Vec::new();
    for arg in text.split_whitespace() {
        let clean = arg.chars().all(|c| c.is_ascii_alphanumeric() || "-+:=.".contains(c));
        if !clean || !(EXACT.contains(&arg) || PREFIX.iter().any(|p| arg.starts_with(p))) {
            return Err(format!("Argumento Java não permitido: {arg}"));
        }
        out.push(arg.to_string());
    }
    Ok(out)
}

fn fill(template: &str, values: &[(&str, String)]) -> String {
    let mut out = template.to_string();
    for (key, value) in values { out = out.replace(&format!("${{{key}}}"), value); }
    out
}

/// Argumentos do modo demonstração do próprio jogo. Não usa conta nem servidores online.
pub fn demo_command(root: &Path, profile: &Profile, settings: &Settings) -> Result<(Vec<String>, PathBuf)> {
    let game_dir = root.join("instances").join(&profile.id);
    let natives = root.join("natives").join(&profile.id);
    let separator = if cfg!(windows) { ";" } else { ":" };
    let path = |p: &Path| p.to_string_lossy().into_owned();
    let classpath = profile.classpath.iter().map(|p| path(p)).collect::<Vec<_>>().join(separator);
    let values: Vec<(&str, String)> = vec![
        ("auth_player_name", "Demo".into()), ("version_name", profile.id.clone()), ("game_directory", path(&game_dir)),
        ("assets_root", path(&root.join("assets"))), ("assets_index_name", profile.asset_index.clone()),
        ("auth_uuid", "00000000000000000000000000000000".into()), ("auth_access_token", "0".into()),
        ("clientid", String::new()), ("auth_xuid", String::new()), ("user_type", "legacy".into()),
        ("version_type", profile.version_type.clone()), ("resolution_width", settings.width.to_string()),
        ("resolution_height", settings.height.to_string()), ("natives_directory", path(&natives)),
        ("launcher_name", "RazeClient".into()), ("launcher_version", env!("CARGO_PKG_VERSION").into()),
        ("classpath", classpath), ("classpath_separator", separator.into()), ("library_directory", path(&root.join("libraries"))),
    ];
    let mut args = vec![format!("-Xms{}M", settings.ram_mb.min(1024)), format!("-Xmx{}M", settings.ram_mb)];
    args.extend(user_jvm_args(&settings.jvm_args)?);
    args.extend(profile.jvm_args.iter().map(|a| fill(a, &values)));
    args.push(profile.main_class.clone());
    args.extend(profile.game_args.iter().map(|a| fill(a, &values)));
    if !args.iter().any(|a| a == "--demo") { args.push("--demo".into()); }
    if settings.fullscreen { args.push("--fullscreen".into()); }
    Ok((args, game_dir))
}

fn extract_natives(profile: &Profile, target: &Path) -> Result<()> {
    fs::create_dir_all(target).map_err(|e| e.to_string())?;
    for jar in &profile.native_jars {
        let mut zip = zip::ZipArchive::new(fs::File::open(jar).map_err(|e| e.to_string())?).map_err(|e| e.to_string())?;
        for i in 0..zip.len() {
            let mut entry = zip.by_index(i).map_err(|e| e.to_string())?;
            let name = entry.name().to_string();
            if entry.is_dir() || name.starts_with("META-INF/") { continue; }
            let path = crate::safe_join(target, &name)?;
            if let Some(dir) = path.parent() { fs::create_dir_all(dir).map_err(|e| e.to_string())?; }
            let mut file = fs::File::create(path).map_err(|e| e.to_string())?;
            std::io::copy(&mut entry, &mut file).map_err(|e| e.to_string())?;
        }
    }
    Ok(())
}

pub struct Running { pub child: Child, pub log: PathBuf }

pub fn launch_demo(root: &Path, profile: &Profile, settings: &Settings) -> Result<Running> {
    if let Some(missing) = profile.files.iter().find(|f| !f.path.is_file()) {
        return Err(format!("Falta um arquivo ({}). Use Verificar para reparar.", missing.path.display()));
    }
    let (args, game_dir) = demo_command(root, profile, settings)?;
    extract_natives(profile, &root.join("natives").join(&profile.id))?;
    fs::create_dir_all(&game_dir).map_err(|e| e.to_string())?;
    let logs = root.join("logs");
    fs::create_dir_all(&logs).map_err(|e| e.to_string())?;
    let log = logs.join("ultimo-jogo.log");
    let out = fs::File::create(&log).map_err(|e| e.to_string())?;
    let err = out.try_clone().map_err(|e| e.to_string())?;
    let child = Command::new(&profile.java).args(args).current_dir(&game_dir)
        .stdin(Stdio::null()).stdout(out).stderr(err)
        .spawn().map_err(|e| format!("Não foi possível abrir o Java: {e}"))?;
    Ok(Running { child, log })
}

/// Explica em português os erros mais comuns do log.
pub fn diagnose(log: &str) -> Option<&'static str> {
    let has = |s: &str| log.contains(s);
    if has("OutOfMemoryError") { Some("O jogo ficou sem memória. Aumente a RAM nas configurações.") }
    else if has("Could not reserve enough space") || has("Could not create the Java Virtual Machine") {
        Some("O Java não conseguiu reservar a memória pedida. Diminua a RAM ou revise os argumentos.")
    } else if has("GLFW error 65542") || has("WGL: The driver does not appear to support OpenGL") || has("Pixel format not accelerated") {
        Some("O vídeo não oferece o OpenGL exigido. Atualize o driver da placa de vídeo.")
    } else if has("Incompatible mods found") || has("ModResolutionException") {
        Some("Há mods incompatíveis nesta instalação.")
    } else { None }
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn argumentos_perigosos_sao_recusados() {
        assert_eq!(user_jvm_args("-XX:+UseG1GC -XX:MaxGCPauseMillis=50").unwrap().len(), 2);
        for bad in ["-javaagent:x.jar", "-XX:OnError=calc", "-XX:OnOutOfMemoryError=calc", "-cp", "-Xbootclasspath/a:x",
            "-Xrunjdwp:x", "-agentlib:jdwp", "-XX:Flags=x", "-XX:VMOptionsFile=x", "-Dfoo=bar", "@args.txt"] {
            assert!(user_jvm_args(bad).is_err(), "{bad}");
        }
    }
    #[test]
    fn comando_demo_preenche_tudo() {
        let profile = Profile { id: "1.21.1".into(), minecraft: "1.21.1".into(), loader: None, version_type: "release".into(),
            main_class: "m.Main".into(), jvm_args: vec!["-cp".into(), "${classpath}".into()],
            game_args: vec!["--username".into(), "${auth_player_name}".into(), "--width".into(), "${resolution_width}".into()],
            classpath: vec!["a.jar".into(), "b.jar".into()], native_jars: vec![], asset_index: "17".into(), java: "java".into(), files: vec![] };
        let (args, _) = demo_command(Path::new("raiz"), &profile, &Settings::default()).unwrap();
        assert!(args.contains(&"--demo".to_string()) && args.iter().all(|a| !a.contains("${")));
        assert!(args.contains(&"-Xmx3072M".to_string()));
        assert_eq!(diagnose("java.lang.OutOfMemoryError: x").map(|s| s.len() > 0), Some(true));
    }
}
