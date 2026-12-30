//! Formatos dos arquivos de versão da Mojang e do Fabric.
use serde::Deserialize;
use std::collections::HashMap;

pub const MANIFEST: &str = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";
pub const JAVA: &str = "https://piston-meta.mojang.com/v1/products/java-runtime/2ec0cc96c44e5a76b9c8b7c39df7210883d12871/all.json";
pub const RESOURCES: &str = "https://resources.download.minecraft.net";
pub const FABRIC: &str = "https://meta.fabricmc.net/v2";

#[derive(Deserialize)]
pub struct Manifest { pub versions: Vec<ManifestVersion> }
#[derive(Deserialize, Clone)]
pub struct ManifestVersion {
    pub id: String,
    #[serde(rename = "type")]
    pub kind: String,
    pub url: String,
    pub sha1: String,
}

#[derive(Deserialize, Default)]
#[serde(rename_all = "camelCase")]
pub struct Version {
    pub id: String,
    #[serde(rename = "type", default)]
    pub kind: String,
    pub main_class: String,
    pub arguments: Option<Arguments>,
    #[serde(default)]
    pub libraries: Vec<Library>,
    pub downloads: Option<HashMap<String, Artifact>>,
    pub asset_index: Option<AssetIndexRef>,
    pub java_version: Option<JavaVersion>,
}
#[derive(Deserialize, Default)]
pub struct Arguments {
    #[serde(default)]
    pub game: Vec<Argument>,
    #[serde(default)]
    pub jvm: Vec<Argument>,
}
#[derive(Deserialize, Clone)]
#[serde(untagged)]
pub enum Argument {
    Plain(String),
    Ruled { rules: Vec<Rule>, value: Value },
}
#[derive(Deserialize, Clone)]
#[serde(untagged)]
pub enum Value { One(String), Many(Vec<String>) }

#[derive(Deserialize, Clone)]
pub struct Rule {
    pub action: String,
    pub os: Option<OsRule>,
    pub features: Option<HashMap<String, bool>>,
}
#[derive(Deserialize, Clone)]
pub struct OsRule { pub name: Option<String>, pub arch: Option<String> }

#[derive(Deserialize, Clone)]
pub struct Library {
    pub name: String,
    pub url: Option<String>,
    pub sha1: Option<String>,
    pub size: Option<u64>,
    pub downloads: Option<LibraryDownloads>,
    #[serde(default)]
    pub rules: Vec<Rule>,
    pub natives: Option<HashMap<String, String>>,
}
#[derive(Deserialize, Clone)]
pub struct LibraryDownloads {
    pub artifact: Option<Artifact>,
    pub classifiers: Option<HashMap<String, Artifact>>,
}
#[derive(Deserialize, Clone)]
pub struct Artifact {
    pub path: Option<String>,
    pub url: String,
    pub sha1: String,
    pub size: u64,
}
#[derive(Deserialize)]
pub struct AssetIndexRef { pub id: String, pub url: String, pub sha1: String, pub size: u64 }
#[derive(Deserialize)]
pub struct AssetIndex { pub objects: HashMap<String, AssetObject> }
#[derive(Deserialize)]
pub struct AssetObject { pub hash: String, pub size: u64 }
#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct JavaVersion { pub component: String }

/// Nome do sistema como a Mojang escreve nas regras.
pub fn os_name() -> &'static str {
    if cfg!(windows) { "windows" } else if cfg!(target_os = "macos") { "osx" } else { "linux" }
}

/// Aplica as regras "allow/disallow" para este computador e estes recursos.
pub fn allowed(rules: &[Rule], features: &[&str]) -> bool {
    if rules.is_empty() { return true; }
    let mut result = false;
    for rule in rules {
        let os = rule.os.as_ref().is_none_or(|os| {
            os.name.as_deref().is_none_or(|n| n == os_name())
                && os.arch.as_deref().is_none_or(|a| a == "x86" && cfg!(target_arch = "x86"))
        });
        let wanted = rule.features.as_ref().is_none_or(|f| f.iter().all(|(k, v)| features.contains(&k.as_str()) == *v));
        if os && wanted { result = rule.action == "allow"; }
    }
    result
}

/// "grupo:artefato:versão[:classificador]" para o caminho no repositório Maven.
pub fn maven_path(name: &str) -> Option<String> {
    let parts: Vec<&str> = name.split(':').collect();
    if parts.len() < 3 { return None; }
    let classifier = parts.get(3).map(|c| format!("-{c}")).unwrap_or_default();
    Some(format!("{}/{}/{}/{}-{}{}.jar", parts[0].replace('.', "/"), parts[1], parts[2], parts[1], parts[2], classifier))
}

/// Identifica a biblioteca sem a versão, para o Fabric substituir a do jogo.
pub fn library_key(name: &str) -> String {
    let parts: Vec<&str> = name.split(':').collect();
    let classifier = parts.get(3).copied().unwrap_or("");
    format!("{}:{}:{}", parts.first().unwrap_or(&""), parts.get(1).unwrap_or(&""), classifier)
}

#[cfg(test)]
mod tests {
    use super::*;
    fn rules(json: &str) -> Vec<Rule> { serde_json::from_str(json).unwrap() }
    #[test]
    fn regras_e_maven() {
        assert!(allowed(&[], &[]));
        let other = if cfg!(windows) { "linux" } else { "windows" };
        assert!(!allowed(&rules(&format!(r#"[{{"action":"allow","os":{{"name":"{other}"}}}}]"#)), &[]));
        let demo = rules(r#"[{"action":"allow","features":{"is_demo_user":true}}]"#);
        assert!(allowed(&demo, &["is_demo_user"]) && !allowed(&demo, &[]));
        assert_eq!(maven_path("net.fabricmc:fabric-loader:0.16.10").unwrap(),
            "net/fabricmc/fabric-loader/0.16.10/fabric-loader-0.16.10.jar");
        assert_eq!(library_key("org.ow2.asm:asm:9.7"), library_key("org.ow2.asm:asm:9.8"));
        assert_ne!(library_key("a:b:1"), library_key("a:b:1:natives-windows"));
    }
}
