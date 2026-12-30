# RazeClient Launcher (etapa 1: motor do jogo)

Launcher próprio em Tauri (Rust + WebView2).

## Já faz
- Instala Minecraft 1.13+ (vanilla ou Fabric), com o Java oficial da Mojang.
- Confere o SHA-1 de cada arquivo; "Verificar e reparar" baixa só o que estiver errado.
- RAM, resolução, tela cheia, argumentos Java (lista segura) e registro do jogo.
- Abre o jogo no **modo demonstração** oficial.

## Ainda não faz
Login Microsoft, jogo completo, perfis separados, mods, skins, atualizador, Forge/NeoForge/Quilt.

O jogo completo exigirá login Microsoft com um Client ID próprio, aprovado pela Mojang. Não há modo pirata.

## Testes e compilação
`cargo test -p razecore`. O executável e o instalador são gerados pelo GitHub Actions (ramo `launcher`).
No Windows: `cd app && npx @tauri-apps/cli@2 build`.

Fonte Poppins: licença OFL (app/ui/ofl.txt).
