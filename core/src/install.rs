//! Monta a lista de arquivos de uma versão, baixa o que falta e grava o perfil de inicialização.
use crate::download::{self, Job};
use crate::meta::*;
use crate::{safe_join, valid_id, Result};
use serde::{Deserialize, Serialize};
use std::collections::HashMap;
use std::fs;
use std::path::{Path, PathBuf};

/// Tudo que é preciso para abrir uma versão já instalada, mesmo sem internet.
#[derive(Serialize, Deserialize, Clone)]
pub struct Profile {
    pub id: String,
    pub minecraft: String,
    pub loader: Option<String>,
    pub version_type: String,
    pub main_class: String,
    pub jvm_args: Vec<String>,
    pub game_args: Vec<String>,
    pub classpath: Vec<PathBuf>,
    pub native_jars: Vec<PathBuf>,
    pub asset_index: String,
    pub java: PathBuf,
    pub files: Vec<Job>,
}

pub struct Report { pub profile: Profile, pub downloaded: usize, pub checked: usize }

pub type Progress<'a> = &'a (dyn Fn(&str, usize, usize) + Sync);

fn json<T: serde::de::DeserializeOwned>(text: &str, what: &str) -> Result<T> {
    serde_json::from_str(text).map_err(|e| format!("{what} veio em formato inesperado: {e}"))
}

pub fn versions() -> Result<Vec<ManifestVersion>> {
    Ok(json::<Manifest>(&download::text(MANIFEST)?, "A lista de versões")?.versions)
}

/// Baixa um arquivo com SHA-1 conhecido e devolve o conteúdo.
fn fetch_json(url: &str, sha1: &str, size: Option<u64>, path: PathBuf) -> Result<String> {
    let job = Job { url: url.into(), path: path.clone(), sha1: Some(sha1.into()), size, executable: false };
    download::run(&[job], 1, &|_, _| {})?;
    fs::read_to_string(path).map_err(|e| e.to_string())
}

fn platform() -> &'static str {
    if cfg!(windows) { "windows-x64" } else if cfg!(target_os = "macos") { "mac-os" } else { "linux" }
}

fn java_files(root: &Path, component: &str) -> Result<(PathBuf, Vec<Job>)> {
    #[derive(Deserialize)]
    struct Ref { url: String }
    #[derive(Deserialize)]
    struct Runtime { manifest: Ref }
    #[derive(Deserialize)]
    struct Files { files: HashMap<String, Entry> }
    #[derive(Deserialize)]
    struct Entry { #[serde(rename = "type")] kind: String, #[serde(default)] executable: bool, downloads: Option<HashMap<String, Artifact>> }

    if !valid_id(component) { return Err("Componente Java inválido".into()); }
    let all: HashMap<String, HashMap<String, Vec<Runtime>>> = json(&download::text(JAVA)?, "A lista de Java")?;
    let runtime = all.get(platform()).and_then(|p| p.get(component)).and_then(|r| r.first())
        .ok_or_else(|| format!("A Mojang não oferece o Java {component} para este sistema"))?;
    let files: Files = json(&download::text(&runtime.manifest.url)?, "O manifesto do Java")?;
    let home = root.join("runtime").join(component);
    let mut jobs = Vec::new();
    for (name, entry) in files.files {
        if entry.kind != "file" { continue; }
        let Some(raw) = entry.downloads.as_ref().and_then(|d| d.get("raw")) else { continue };
        jobs.push(Job { url: raw.url.clone(), path: safe_join(&home, &name)?, sha1: Some(raw.sha1.clone()), size: Some(raw.size), executable: entry.executable });
    }
    let java = home.join(if cfg!(windows) { "bin/javaw.exe" } else if cfg!(target_os = "macos") { "jre.bundle/Contents/Home/bin/java" } else { "bin/java" });
    Ok((java, jobs))
}

/// Junta o perfil do Fabric por cima da versão do jogo.
pub fn merge(mut base: Version, child: Version) -> Version {
    let replaced: Vec<String> = child.libraries.iter().map(|l| library_key(&l.name)).collect();
    base.libraries.retain(|l| !replaced.contains(&library_key(&l.name)));
    let mut libraries = child.libraries;
    libraries.append(&mut base.libraries);
    base.libraries = libraries;
    base.main_class = child.main_class;
    base.id = child.id;
    if let Some(extra) = child.arguments {
        let args = base.arguments.get_or_insert_with(Default::default);
        args.jvm.extend(extra.jvm);
        args.game.extend(extra.game);
    }
    base
}

fn flatten(args: &[Argument], features: &[&str]) -> Vec<String> {
    let mut out = Vec::new();
    for argument in args {
        match argument {
            Argument::Plain(s) => out.push(s.clone()),
            Argument::Ruled { rules, value } if allowed(rules, features) => match value {
                Value::One(s) => out.push(s.clone()),
                Value::Many(list) => out.extend(list.iter().cloned()),
            },
            _ => {}
        }
    }
    out
}

struct Libraries { classpath: Vec<PathBuf>, natives: Vec<PathBuf>, jobs: Vec<Job> }

fn libraries(root: &Path, list: &[Library]) -> Result<Libraries> {
    let dir = root.join("libraries");
    let mut out = Libraries { classpath: Vec::new(), natives: Vec::new(), jobs: Vec::new() };
    for library in list.iter().filter(|l| allowed(&l.rules, &[])) {
        let native = library.natives.as_ref().and_then(|n| n.get(os_name())).map(|c| c.replace("${arch}", "64"));
        if let Some(downloads) = &library.downloads {
            if let Some(a) = &downloads.artifact {
                let relative = a.path.clone().or_else(|| maven_path(&library.name)).ok_or("Biblioteca sem caminho")?;
                let path = safe_join(&dir, &relative)?;
                out.jobs.push(Job { url: a.url.clone(), path: path.clone(), sha1: Some(a.sha1.clone()), size: Some(a.size), executable: false });
                out.classpath.push(path);
            }
            // versões antigas entregam as bibliotecas nativas separadas
            if let Some(a) = native.as_ref().and_then(|c| downloads.classifiers.as_ref()?.get(c)) {
                let path = safe_join(&dir, a.path.as_deref().ok_or("Nativa sem caminho")?)?;
                out.jobs.push(Job { url: a.url.clone(), path: path.clone(), sha1: Some(a.sha1.clone()), size: Some(a.size), executable: false });
                out.natives.push(path);
            }
        } else {
            let relative = maven_path(&library.name).ok_or_else(|| format!("Biblioteca inválida: {}", library.name))?;
            let base = library.url.as_deref().unwrap_or("https://libraries.minecraft.net/");
            let url = format!("{}/{relative}", base.trim_end_matches('/'));
            let sha1 = match &library.sha1 {
                Some(s) => s.clone(),
                None => download::text(&format!("{url}.sha1"))?.split_whitespace().next().unwrap_or("").to_string(),
            };
            let path = safe_join(&dir, &relative)?;
            out.jobs.push(Job { url, path: path.clone(), sha1: Some(sha1), size: library.size, executable: false });
            out.classpath.push(path);
        }
    }
    Ok(out)
}

pub fn latest_fabric(minecraft: &str) -> Result<String> {
    #[derive(Deserialize)]
    struct Loader { version: String, stable: bool }
    #[derive(Deserialize)]
    struct Entry { loader: Loader }
    let list: Vec<Entry> = json(&download::text(&format!("{FABRIC}/versions/loader/{minecraft}"))?, "A lista do Fabric")?;
    list.iter().find(|e| e.loader.stable).or(list.first()).map(|e| e.loader.version.clone())
        .ok_or_else(|| format!("O Fabric não tem suporte para {minecraft}"))
}

/// Instala ou repara. Rodar de novo confere o SHA-1 de tudo e baixa só o que estiver errado.
pub fn install(root: &Path, minecraft: &str, fabric: bool, threads: usize, progress: Progress) -> Result<Report> {
    if !valid_id(minecraft) { return Err("Versão inválida".into()); }
    progress("Consultando versões", 0, 1);
    let entry = versions()?.into_iter().find(|v| v.id == minecraft).ok_or("Versão não encontrada")?;
    let vanilla_dir = root.join("versions").join(minecraft);
    let text = fetch_json(&entry.url, &entry.sha1, None, vanilla_dir.join(format!("{minecraft}.json")))?;
    let mut version: Version = json(&text, "O arquivo da versão")?;
    if version.arguments.is_none() { return Err("Versões anteriores à 1.13 ainda não são suportadas".into()); }

    let client = version.downloads.as_ref().and_then(|d| d.get("client")).ok_or("Versão sem cliente")?.clone();
    let jar = vanilla_dir.join(format!("{minecraft}.jar"));
    let mut jobs = vec![Job { url: client.url, path: jar.clone(), sha1: Some(client.sha1), size: Some(client.size), executable: false }];

    let mut loader = None;
    if fabric {
        progress("Consultando o Fabric", 0, 1);
        let chosen = latest_fabric(minecraft)?;
        if !valid_id(&chosen) { return Err("Versão do Fabric inválida".into()); }
        let profile = download::text(&format!("{FABRIC}/versions/loader/{minecraft}/{chosen}/profile/json"))?;
        version = merge(version, json(&profile, "O perfil do Fabric")?);
        loader = Some(chosen);
    }
    let id = match &loader { Some(l) => format!("fabric-loader-{l}-{minecraft}"), None => minecraft.to_string() };

    progress("Preparando bibliotecas", 0, 1);
    let libs = libraries(root, &version.libraries)?;
    jobs.extend(libs.jobs);
    let mut classpath = libs.classpath;
    classpath.push(jar);

    progress("Preparando recursos", 0, 1);
    let index_ref = version.asset_index.as_ref().ok_or("Versão sem recursos")?;
    if !valid_id(&index_ref.id) { return Err("Índice de recursos inválido".into()); }
    let index_path = root.join("assets/indexes").join(format!("{}.json", index_ref.id));
    jobs.push(Job { url: index_ref.url.clone(), path: index_path.clone(), sha1: Some(index_ref.sha1.clone()), size: Some(index_ref.size), executable: false });
    let index: AssetIndex = json(&fetch_json(&index_ref.url, &index_ref.sha1, Some(index_ref.size), index_path)?, "O índice de recursos")?;
    let mut seen = std::collections::HashSet::new();
    for object in index.objects.values() {
        let hash = &object.hash;
        if hash.len() != 40 || !hash.chars().all(|c| c.is_ascii_hexdigit()) { return Err("Recurso com identificação inválida".into()); }
        if !seen.insert(hash.clone()) { continue; }
        jobs.push(Job { url: format!("{RESOURCES}/{}/{hash}", &hash[..2]), path: root.join("assets/objects").join(&hash[..2]).join(hash),
            sha1: Some(hash.clone()), size: Some(object.size), executable: false });
    }

    progress("Preparando o Java", 0, 1);
    let component = version.java_version.as_ref().map(|j| j.component.as_str()).unwrap_or("jre-legacy");
    let (java, java_jobs) = java_files(root, component)?;
    jobs.extend(java_jobs);

    let downloaded = download::run(&jobs, threads, &|done, total| progress("Baixando e conferindo", done, total))?;

    let args = version.arguments.take().unwrap_or_default();
    let profile = Profile {
        id: id.clone(), minecraft: minecraft.into(), loader, version_type: entry.kind, main_class: version.main_class,
        jvm_args: flatten(&args.jvm, &[]),
        game_args: flatten(&args.game, &["is_demo_user", "has_custom_resolution"]),
        classpath, native_jars: libs.natives, asset_index: index_ref.id.clone(), java, files: jobs,
    };
    let checked = profile.files.len();
    let dir = root.join("profiles");
    fs::create_dir_all(&dir).map_err(|e| e.to_string())?;
    let body = serde_json::to_vec_pretty(&profile).map_err(|e| e.to_string())?;
    let temp = dir.join(format!("{id}.json.tmp"));
    fs::write(&temp, body).and_then(|_| fs::rename(&temp, dir.join(format!("{id}.json")))).map_err(|e| e.to_string())?;
    Ok(Report { profile, downloaded, checked })
}

pub fn load(root: &Path, id: &str) -> Result<Profile> {
    if !valid_id(id) { return Err("Perfil inválido".into()); }
    let text = fs::read_to_string(root.join("profiles").join(format!("{id}.json"))).map_err(|_| "Essa versão ainda não foi instalada".to_string())?;
    json(&text, "O perfil salvo")
}

pub fn installed(root: &Path) -> Vec<String> {
    let mut list: Vec<String> = fs::read_dir(root.join("profiles")).into_iter().flatten().flatten()
        .filter_map(|e| e.file_name().to_str()?.strip_suffix(".json").map(String::from))
        .collect();
    list.sort();
    list
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn fabric_substitui_bibliotecas_e_soma_argumentos() {
        let base: Version = serde_json::from_str(r#"{"id":"1.21.1","mainClass":"a.Main","libraries":[{"name":"org.ow2.asm:asm:9.0"},{"name":"x:y:1"}],
            "arguments":{"game":["--demo-base"],"jvm":[]}}"#).unwrap();
        let child: Version = serde_json::from_str(r#"{"id":"fabric","mainClass":"f.Knot","libraries":[{"name":"org.ow2.asm:asm:9.7"}],
            "arguments":{"jvm":["-DFabricMcEmu= net.minecraft.client.main.Main "]}}"#).unwrap();
        let merged = merge(base, child);
        let names: Vec<&str> = merged.libraries.iter().map(|l| l.name.as_str()).collect();
        assert_eq!(names, ["org.ow2.asm:asm:9.7", "x:y:1"]);
        assert_eq!(merged.main_class, "f.Knot");
        assert_eq!(flatten(&merged.arguments.unwrap().jvm, &[]).len(), 1);
    }
}
