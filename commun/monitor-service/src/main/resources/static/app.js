// Tableau de bord : reçoit la vue complète par Server-Sent Events et la dessine. Aucune dépendance, aucun build.
const COLORS = { THINKING: '#8fb3ff', HUNGRY: '#ffb347', EATING: '#4cc38a' };
const $ = (id) => document.getElementById(id);
const svgNS = 'http://www.w3.org/2000/svg';

function el(name, attrs = {}, text) {
  const e = document.createElementNS(svgNS, name);
  for (const [k, v] of Object.entries(attrs)) e.setAttribute(k, v);
  if (text !== undefined) e.textContent = text;
  return e;
}
const num = (id) => parseInt(String(id).replace(/\D/g, ''), 10);

function render(v) {
  $('etape').textContent = v.etape + (v.variante ? ' — ' + v.variante : '');
  renderAlerts(v.alerts);
  renderTable(v);
  renderPhilosophers(v.philosophers);
  renderForks(v);
  renderStats(v.stats);
  renderTimeline(v);
  renderJournal(v.journal);
}

function renderAlerts(alerts) {
  $('alerts').replaceChildren(...alerts.map((a) => {
    const d = document.createElement('div');
    d.className = 'alert';
    d.textContent = (a.type === 'DEADLOCK' ? '⛔ ' : '⚠️ ') + a.message;
    return d;
  }));
}

function renderTable(v) {
  const svg = $('table');
  svg.replaceChildren();
  const ps = [...v.philosophers].sort((a, b) => num(a.id) - num(b.id));
  const n = Math.max(ps.length, 1);
  const R = 110;
  svg.append(el('circle', { cx: 0, cy: 0, r: R - 25, fill: 'none', stroke: '#8883', 'stroke-width': 2 }));
  const pos = (i, r) => { const a = (2 * Math.PI * i) / n - Math.PI / 2; return [r * Math.cos(a), r * Math.sin(a)]; };
  const holders = new Map(v.forks.map((f) => [f.id, f.holder]));
  const tokens = new Map(v.tokens.map((t) => [t.fork, t]));
  // fourchette i : entre le philosophe i et le philosophe i+1
  for (let i = 0; i < n; i++) {
    const [x, y] = pos(i + 0.5, R - 25);
    const [x2, y2] = pos(i + 0.5, R - 55);
    const held = holders.get(i);
    svg.append(el('line', { x1: x, y1: y, x2: x2, y2: y2, stroke: held ? '#ffb347' : '#99a', 'stroke-width': held ? 5 : 3 }));
    const t = tokens.get(i);
    const label = t ? (t.state === 'TRANSIT' ? '→' + t.holder : '◆' + t.holder) : (held ? held : '');
    const [lx, ly] = pos(i + 0.5, R - 70);
    svg.append(el('text', { x: lx, y: ly, 'text-anchor': 'middle', 'dominant-baseline': 'middle' }, `F${i}${label ? ' ' + label : ''}`));
  }
  ps.forEach((p, i) => {
    const [x, y] = pos(i, R);
    svg.append(el('circle', { cx: x, cy: y, r: 20, fill: COLORS[p.state] || '#ccc', stroke: '#0003' }));
    svg.append(el('text', { x, y: y - 2, 'text-anchor': 'middle', 'font-weight': 700 }, p.id));
    svg.append(el('text', { x, y: y + 10, 'text-anchor': 'middle' }, p.state === 'EATING' ? '🍝' : p.state === 'HUNGRY' ? '…' : '💭'));
  });
}

function renderPhilosophers(list) {
  const body = document.querySelector('#philosophers tbody');
  body.replaceChildren(...[...list].sort((a, b) => num(a.id) - num(b.id)).map((p) => {
    const tr = document.createElement('tr');
    const cells = [p.id, p.state, p.lamport, p.meals, p.waitingMillis ? (p.waitingMillis / 1000).toFixed(1) + ' s' : '—'];
    cells.forEach((c, i) => {
      const td = document.createElement('td');
      td.textContent = c;
      if (i === 1) { td.className = 'state'; td.innerHTML = `<span class="dot ${p.state}"></span>${c}`; }
      tr.append(td);
    });
    return tr;
  }));
}

function renderForks(v) {
  const chips = [];
  v.forks.forEach((f) => chips.push(chip(`F${f.id}: ${f.holder ?? 'libre'}`, f.holder ? 'held' : '')));
  v.tokens.forEach((t) => chips.push(chip(`Jeton F${t.fork} v${t.version}: ${t.state === 'TRANSIT' ? 'en transit → ' : ''}${t.holder}`,
    t.state === 'TRANSIT' ? 'transit' : 'held')));
  $('forks').replaceChildren(...chips);
}
function chip(text, cls) { const s = document.createElement('span'); s.className = 'chip ' + cls; s.textContent = text; return s; }

function renderStats(s) {
  const rows = [
    ['Événements reçus', s.events], ['Repas terminés', s.meals],
    ['Attente moyenne', (s.avgWaitMillis / 1000).toFixed(2) + ' s'], ['Attente maximale', (s.maxWaitMillis / 1000).toFixed(2) + ' s'],
    ['Indice de Jain (équité)', s.jainIndex.toFixed(3)], ['Messages par repas', s.messagesPerMeal.toFixed(1)],
  ];
  $('stats').replaceChildren(...rows.flatMap(([k, val]) => {
    const dt = document.createElement('dt'); dt.textContent = k;
    const dd = document.createElement('dd'); dd.textContent = val;
    return [dt, dd];
  }));
  const max = Math.max(1, ...Object.values(s.mealsByPhilosopher));
  $('meals').replaceChildren(...Object.entries(s.mealsByPhilosopher).map(([id, m]) => {
    const d = document.createElement('div');
    const label = document.createElement('small');
    label.textContent = `${id} : ${m}`;           // textContent : l'identifiant vient du réseau, jamais d'HTML
    const bar = document.createElement('div');
    bar.className = 'bar';
    bar.style.width = `${(100 * m) / max}%`;
    d.append(label, bar);
    return d;
  }));
}

function renderTimeline(v) {
  const svg = $('timeline');
  svg.replaceChildren();
  const ids = Object.keys(v.timeline).sort((a, b) => num(a) - num(b));
  if (!ids.length) return;
  const W = 900, rowH = 200 / ids.length, t1 = v.serverTimeMillis, t0 = t1 - 60000;
  ids.forEach((id, i) => {
    svg.append(el('text', { x: 2, y: i * rowH + rowH / 2 + 4 }, id));
    v.timeline[id].forEach((s) => {
      const x = 30 + ((s.startMillis - t0) / 60000) * (W - 30);
      const w = Math.max(1, ((s.endMillis - s.startMillis) / 60000) * (W - 30));
      svg.append(el('rect', { x, y: i * rowH + 3, width: w, height: rowH - 6, fill: COLORS[s.state], opacity: 0.9 }));
    });
  });
}

function renderJournal(list) {
  const body = document.querySelector('#journal tbody');
  body.replaceChildren(...list.map((e) => {
    const tr = document.createElement('tr');
    [e.lamport, e.philosopherId, e.type, (e.forks || []).join(','), Object.entries(e.details || {}).map(([k, x]) => `${k}=${x}`).join(' ')]
      .forEach((c) => { const td = document.createElement('td'); td.textContent = c; tr.append(td); });
    return tr;
  }));
}

function connect() {
  const es = new EventSource('/api/stream');
  es.addEventListener('view', (m) => { $('conn').textContent = 'en direct'; $('conn').className = 'conn on'; render(JSON.parse(m.data)); });
  es.onerror = () => { $('conn').textContent = 'hors ligne'; $('conn').className = 'conn off'; };
}
connect();
