//! Motor do RazeClient: instala, verifica e abre o Minecraft usando os serviços oficiais.
pub mod download;
pub mod install;
pub mod launch;
pub mod meta;

pub type Result<T> = std::result::Result<T, String>;

use std::path::{Component, Path, PathBuf};

/// Junta um caminho vindo da internet sem deixar sair da pasta base.
pub fn safe_join(base: &Path, relative: &str) -> Result<PathBuf> {
    let path = Path::new(relative);
    let ok = !relative.is_empty()
        && !relative.contains('\\')
        && !relative.contains(':')
        && path.components().all(|c| matches!(c, Component::Normal(_)));
    if ok { Ok(base.join(path)) } else { Err(format!("Caminho inválido recebido: {relative}")) }
}

pub fn valid_id(id: &str) -> bool {
    !id.is_empty() && id.len() <= 80 && !id.starts_with('.')
        && id.chars().all(|c| c.is_ascii_alphanumeric() || "._-+".contains(c))
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn caminhos_perigosos_sao_recusados() {
        let base = Path::new("/base");
        assert!(safe_join(base, "a/b.jar").is_ok());
        for bad in ["../x", "a/../../x", "/etc/passwd", "C:/x", "a\\..\\x", ""] {
            assert!(safe_join(base, bad).is_err(), "{bad}");
        }
        assert!(valid_id("fabric-loader-0.16.10-1.21.1") && !valid_id("../1.21") && !valid_id("a/b"));
    }
}
