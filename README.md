# RazeClient 0.1.0 (1.21.1, Fabric)

**Estado: ainda não compilado contra o Minecraft nem testado no jogo.** Só `core/` foi testado.

## Compilar
- GitHub: envie o conteúdo desta pasta a um repositório; em Actions, abra a execução "build" e baixe o artefato.
- Windows: instale o Java 21 e execute `BUILD.bat`. Sai em `build/libs` (use o jar sem "-sources").

Instale o jar e o Fabric API na pasta `mods`.

## Uso
Shift direito abre a ClickGUI. Botão esquerdo liga; direito abre opções; meio define tecla. Zoom: segure C.

## Incluído
AutoClicker (desligado por padrão; muitos servidores proíbem), Hit Particles, Hit Sound, Kill Effect (4),
Fullbright, Zoom, Low Fire, ViewModel, Rescale (só esticar), HUD (FPS, CPS, Ping, Coordenadas, Relógio,
Memória, Keystrokes, Armadura, Poções, Combo, Target HUD), HUD Editor, Toggle Sprint, 10 temas,
5 estilos, perfis JSON e .raze-theme.

## Não incluído
Versão 1.21.11; Freelook, Motion Blur, Custom Crosshair/Sky, Clear Water, Item Physics, Trails,
1.7 Animations, Custom Swing, Shield, Hit Color, Hit Marker, Damage Numbers, Totem Counter,
Session Stats, Nick Hider, Chat, Screenshots, Waypoints, Shulker Preview, Main Menu, Frame Time,
1% Low, Particle Optimization; Fit/Center/resolução; ViewModel por tipo de item; fontes,
backgrounds e edição livre de cores.

## Desempenho (0.2.0)
ClickGUI > CONFIG > Performance Center: métricas e presets. Particle Control, Entity Culling (só decoração),
Smart FPS, Memory Alert, HUD Frame Time e cache dos textos do HUD. Nada altera as opções do Minecraft
nem esconde jogadores, cristais ou itens. **Ganho de FPS não foi medido.**
