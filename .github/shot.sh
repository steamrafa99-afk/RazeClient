#!/bin/bash
matchbox-window-manager -use_titlebar no &
echo "DISPLAY=$DISPLAY"
# o Loom 1.14 cria uma tela virtual própria quando vê CI=true; o teste precisa da nossa
env -u CI ./gradlew --no-daemon runClient --args="--width 1370 --height 720" > run.log 2>&1 &
for i in $(seq 1 360); do grep -q RAZE_STATE run.log && break; sleep 1; done
sleep 4
xwininfo -root -tree | head -30 | cut -c1-200
xdotool getwindowfocus getwindowname
click() { # id [botão]
  line=$(grep -F "RAZE_AT|$1|" run.log | tail -1)
  [ -z "$line" ] && { echo "FALHOU: não achei $1"; return; }
  IFS='|' read -r _ _ x y _ <<< "$line"
  xdotool mousemove "$x" "$y"; sleep 0.4
  xdotool mousedown ${2:-1}; sleep 0.15; xdotool mouseup ${2:-1}; sleep 1.5
}
expect() { if grep RAZE_STATE run.log | tail -1 | grep -qF -- "$1"; then echo "PASSOU: $2"; else echo "FALHOU: $2 ($1)"; fi; }
shot() { xdotool mousemove 5 5; sleep 1; xdotool key F2; sleep 2; }
{
  expect "tab=0" "menu abre na aba Todos"; shot
  click tab:1; expect "tab=1" "aba HUD"
  click card:fps; expect "fps=true" "clique liga o FPS"
  click fav:fps; expect "fav=true" "coração favorita"; shot
  click tab:4; click card:viewmodel 3; expect "sheet=true" "botão direito abre opções"
  click "row:viewmodel.Mao principal"; expect "mao=false" "interruptor nas opções"
  before=$(grep RAZE_STATE run.log | tail -1 | grep -o 'escala=[^ ]*')
  click row:viewmodel.Escala; after=$(grep RAZE_STATE run.log | tail -1 | grep -o 'escala=[^ ]*')
  [ "$before" != "$after" ] && echo "PASSOU: slider ($before -> $after)" || echo "FALHOU: slider"
  shot
  xdotool key Escape; sleep 1.5; expect "sheet=false" "Esc fecha as opções"
  xdotool type --delay 150 ping; sleep 1.5; expect "busca=ping." "busca digitada"
  xdotool key Escape; sleep 1.5; expect "busca=." "Esc limpa a busca"
  click tool:palette; click row:theme; click opt:theme:1; expect "tema=1" "lista de temas"
  xdotool key Escape; sleep 1; xdotool key Escape; sleep 2
  grep -E "RAZE_STATE|RAZE_CLOSED" run.log | tail -1 | grep -q RAZE_CLOSED && echo "PASSOU: Esc fecha o menu" || echo "FALHOU: fechar"
} 2>&1 | tee ui.log
ls run/screenshots
pkill -f KnotClient || true
