//! Downloads com conferência de SHA-1, repetição e gravação atômica.
use crate::Result;
use serde::{Deserialize, Serialize};
use sha1::{Digest, Sha1};
use std::fs;
use std::io::{Read, Write};
use std::path::{Path, PathBuf};
use std::sync::atomic::{AtomicBool, AtomicUsize, Ordering};
use std::sync::Mutex;
use std::time::Duration;

#[derive(Clone, Debug, Serialize, Deserialize)]
pub struct Job {
    pub url: String,
    pub path: PathBuf,
    pub sha1: Option<String>,
    pub size: Option<u64>,
    #[serde(default)]
    pub executable: bool,
}

fn agent() -> ureq::Agent {
    ureq::AgentBuilder::new()
        .timeout_connect(Duration::from_secs(20))
        .timeout_read(Duration::from_secs(60))
        .user_agent("RazeClient/0.1 (launcher)")
        .build()
}

/// Só HTTPS: nada é baixado por conexão aberta.
fn get(agent: &ureq::Agent, url: &str) -> Result<ureq::Response> {
    if !url.starts_with("https://") {
        return Err(format!("Endereço sem HTTPS recusado: {url}"));
    }
    agent.get(url).call().map_err(|e| format!("Falha ao acessar {url}: {e}"))
}

pub fn text(url: &str) -> Result<String> {
    let mut last = String::new();
    for attempt in 0..3 {
        match get(&agent(), url).and_then(|r| r.into_string().map_err(|e| e.to_string())) {
            Ok(body) => return Ok(body),
            Err(e) => last = e,
        }
        std::thread::sleep(Duration::from_millis(500 * (attempt + 1)));
    }
    Err(last)
}

pub fn sha1_hex(bytes: &[u8]) -> String {
    Sha1::digest(bytes).iter().map(|b| format!("{b:02x}")).collect()
}

fn file_sha1(path: &Path) -> Option<String> {
    let mut file = fs::File::open(path).ok()?;
    let mut hash = Sha1::new();
    let mut buffer = [0u8; 65536];
    loop {
        let n = file.read(&mut buffer).ok()?;
        if n == 0 { break; }
        hash.update(&buffer[..n]);
    }
    Some(hash.finalize().iter().map(|b| format!("{b:02x}")).collect())
}

/// Arquivo presente e íntegro. Sem SHA-1 conhecido, confere o tamanho (ou só a existência).
pub fn is_valid(job: &Job) -> bool {
    let Ok(meta) = fs::metadata(&job.path) else { return false };
    if job.size.is_some_and(|s| s != meta.len()) { return false; }
    match &job.sha1 {
        Some(expected) => file_sha1(&job.path).is_some_and(|h| h.eq_ignore_ascii_case(expected)),
        None => meta.len() > 0,
    }
}

fn fetch(agent: &ureq::Agent, job: &Job) -> Result<()> {
    let dir = job.path.parent().ok_or("Caminho sem pasta")?;
    fs::create_dir_all(dir).map_err(|e| format!("Não foi possível criar {}: {e}", dir.display()))?;
    let mut name = job.path.file_name().ok_or("Caminho sem nome")?.to_os_string();
    name.push(".part");
    let part = job.path.with_file_name(name);
    let mut reader = get(agent, &job.url)?.into_reader();
    let mut file = fs::File::create(&part).map_err(|e| e.to_string())?;
    std::io::copy(&mut reader, &mut file).map_err(|e| format!("Download interrompido: {e}"))?;
    file.flush().map_err(|e| e.to_string())?;
    drop(file);
    let check = Job { path: part.clone(), ..job.clone() };
    if !is_valid(&check) {
        let _ = fs::remove_file(&part);
        return Err(format!("Arquivo corrompido no download: {}", job.url));
    }
    fs::rename(&part, &job.path).map_err(|e| format!("Não foi possível gravar {}: {e}", job.path.display()))?;
    #[cfg(unix)]
    if job.executable {
        use std::os::unix::fs::PermissionsExt;
        let _ = fs::set_permissions(&job.path, fs::Permissions::from_mode(0o755));
    }
    Ok(())
}

/// Baixa o que falta ou está errado. Devolve quantos arquivos precisaram ser baixados.
pub fn run(jobs: &[Job], threads: usize, progress: &(dyn Fn(usize, usize) + Sync)) -> Result<usize> {
    let next = AtomicUsize::new(0);
    let done = AtomicUsize::new(0);
    let fetched = AtomicUsize::new(0);
    let failed = AtomicBool::new(false);
    let error = Mutex::new(None);
    std::thread::scope(|scope| {
        for _ in 0..threads.clamp(1, 16) {
            scope.spawn(|| {
                let agent = agent();
                while !failed.load(Ordering::Relaxed) {
                    let Some(job) = jobs.get(next.fetch_add(1, Ordering::Relaxed)) else { break };
                    if !is_valid(job) {
                        let mut result = fetch(&agent, job);
                        for attempt in 1..3 {
                            if result.is_ok() { break; }
                            std::thread::sleep(Duration::from_millis(700 * attempt));
                            result = fetch(&agent, job);
                        }
                        match result {
                            Ok(()) => { fetched.fetch_add(1, Ordering::Relaxed); }
                            Err(e) => {
                                failed.store(true, Ordering::Relaxed);
                                *error.lock().unwrap() = Some(e);
                            }
                        }
                    }
                    progress(done.fetch_add(1, Ordering::Relaxed) + 1, jobs.len());
                }
            });
        }
    });
    match error.into_inner().unwrap() {
        Some(e) => Err(e),
        None => Ok(fetched.load(Ordering::Relaxed)),
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn detecta_arquivo_corrompido() {
        let dir = std::env::temp_dir().join(format!("raze-dl-{}", std::process::id()));
        fs::create_dir_all(&dir).unwrap();
        let path = dir.join("a.txt");
        fs::write(&path, "raze").unwrap();
        let job = Job { url: "https://x".into(), path: path.clone(), sha1: Some(sha1_hex(b"raze")), size: Some(4), executable: false };
        assert!(is_valid(&job));
        fs::write(&path, "rabe").unwrap();
        assert!(!is_valid(&job));
        assert!(get(&agent(), "http://exemplo.com").is_err());
        fs::remove_dir_all(dir).unwrap();
    }
}
