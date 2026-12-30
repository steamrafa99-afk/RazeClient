'use strict';
const { invoke } = window.__TAURI__.core;
const $ = id => document.getElementById(id);
let busy = false, playing = false, toastTimer;

function toast(message) {
  $('toast').textContent = message;
  $('toast').hidden = false;
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => { $('toast').hidden = true; }, 7000);
}
const call = (command, args) => invoke(command, args).catch(e => { toast(String(e)); throw e; });

function button(text, action, className, disabled) {
  const b = document.createElement('button');
  b.textContent = text;
  if (className) b.className = className;
  b.disabled = !!disabled;
  b.onclick = action;
  return b;
}

async function refresh() {
  const ids = await call('installed');
  $('list').replaceChildren(...ids.map(id => {
    const row = document.createElement('div');
    row.className = 'card item';
    const name = document.createElement('span');
    name.textContent = id;
    row.append(name,
      playing ? button('Parar', () => call('stop')) : button('Jogar demo', () => play(id), 'primary', busy),
      button('Verificar e reparar', () => work('repair', { id }), '', busy || playing));
    return row;
  }));
  if (!ids.length) $('list').textContent = 'Nenhuma versão instalada.';
}

async function work(command, args) {
  busy = true;
  $('install').disabled = true;
  $('progress').hidden = false;
  $('fill').style.width = '0';
  $('stage').textContent = 'Começando...';
  await refresh();
  try {
    const message = await call(command, args);
    $('stage').textContent = 'Pronto. ' + message;
    $('fill').style.width = '100%';
  } catch {
    $('stage').textContent = 'Não terminou. Tente de novo: o que já foi baixado é aproveitado.';
  } finally {
    busy = false;
    $('install').disabled = false;
    await refresh();
  }
}

async function play(id) {
  await call('play_demo', { id });
  playing = true;
  toast('Abrindo o jogo em modo demonstração...');
  await refresh();
}

async function readLog() {
  const log = await call('game_log');
  $('logtext').textContent = log.text || 'Nada ainda.';
  $('hint').textContent = log.hint || 'Saída da última vez que o jogo foi aberto.';
  $('logtext').scrollTop = $('logtext').scrollHeight;
  return log;
}

async function loadSettings() {
  const s = await call('settings');
  $('ram').value = s.ram_mb;
  $('ramValue').textContent = s.ram_mb + ' MB';
  for (const [id, key] of [['width', 'width'], ['height', 'height'], ['jvm', 'jvm_args'], ['downloads', 'downloads']]) $(id).value = s[key];
  $('fullscreen').checked = s.fullscreen;
}

for (const tab of document.querySelectorAll('nav button')) tab.onclick = () => {
  for (const b of document.querySelectorAll('nav button')) b.classList.toggle('active', b === tab);
  for (const page of document.querySelectorAll('.page')) page.classList.toggle('active', page.id === tab.dataset.page);
  if (tab.dataset.page === 'log') readLog();
};
$('ram').oninput = () => { $('ramValue').textContent = $('ram').value + ' MB'; };
$('form').onsubmit = async event => {
  event.preventDefault();
  await call('save_settings', { settings: {
    ram_mb: +$('ram').value, width: +$('width').value || 1280, height: +$('height').value || 720,
    fullscreen: $('fullscreen').checked, jvm_args: $('jvm').value.trim(), downloads: +$('downloads').value || 8 } });
  toast('Configurações salvas.');
  await loadSettings();
};
$('folder').onclick = () => call('open_folder');
$('install').onclick = () => work('install_version', { minecraft: $('version').value, fabric: $('fabric').checked });

window.__TAURI__.event.listen('progress', ({ payload }) => {
  $('fill').style.width = (payload.done * 100 / Math.max(1, payload.total)) + '%';
  $('stage').textContent = payload.total > 1 ? `${payload.stage}: ${payload.done} de ${payload.total}` : payload.stage + '...';
});

setInterval(async () => {
  if (!playing) return;
  if (await invoke('running')) return;
  playing = false;
  await refresh();
  const log = await readLog();
  toast(log.hint || 'O jogo foi fechado.');
}, 1500);

(async () => {
  await loadSettings();
  await refresh();
  try {
    const versions = await call('versions');
    $('version').replaceChildren(...versions.map(v => new Option(v, v)));
    if (versions.includes('1.21.11')) $('version').value = '1.21.11';
  } catch {
    $('version').replaceChildren(new Option('Sem internet', ''));
    $('install').disabled = true;
  }
})();
