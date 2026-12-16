/* WalletMe PWA — komponen tampilan */
'use strict';

const ICONS = {
  wallet: '👛', bank: '🏦', phone: '📱', card: '💳', paylater: '⏳', savings: '🐷', invest: '📈', cash: '💵', money: '💰',
  work: '💼', star: '⭐', store: '🏪', marketplace: '🛒', bag: '🛍️', mall: '🏬', grocery: '🧺', food: '🍽️', cafe: '☕',
  fastfood: '🍔', cake: '🎂', car: '🚗', motor: '🛵', fuel: '⛽', bus: '🚌', train: '🚆', taxi: '🚕', flight: '✈️',
  shipping: '🚚', bolt: '⚡', water: '💧', wifi: '📶', tv: '📺', home: '🏠', build: '🔧', receipt: '🧾', loan: '💸',
  health: '🏥', medicine: '💊', fitness: '🏋️', spa: '💆', school: '🎓', book: '📚', child: '🧸', pets: '🐾', movie: '🎬',
  game: '🎮', music: '🎵', travel: '🏖️', hotel: '🏨', gift: '🎁', charity: '🤲', love: '❤️', clothes: '👕', beauty: '💄',
  haircut: '✂️', laptop: '💻', phone_bill: '📞', celebration: '🎉', trophy: '🏆', diamond: '💎', security: '🛡️',
  income: '⬇️', category: '🏷️', more: '•••', transfer: '🔁', debt: '🤝', repeat: '🔁'
};
const COLORS = [0xFF34D399, 0xFF4ADE80, 0xFFA3E635, 0xFFFACC15, 0xFFFBBF24, 0xFFF59E0B, 0xFFFB923C, 0xFFF87171, 0xFFEF4444, 0xFFFB7185, 0xFFF472B6, 0xFFC084FC, 0xFFA78BFA, 0xFF818CF8, 0xFF60A5FA, 0xFF38BDF8, 0xFF22D3EE, 0xFF2DD4BF, 0xFF94A3B8, 0xFF64748B];
const ACCENTS = [['Emerald', '#34D399', '#22D3EE'], ['Samudra', '#60A5FA', '#818CF8'], ['Violet', '#A78BFA', '#F472B6'], ['Emas', '#FBBF24', '#FB923C'], ['Mawar', '#FB7185', '#F472B6'], ['Toska', '#2DD4BF', '#38BDF8']];

const $ = (s, el = document) => el.querySelector(s);
const $$ = (s, el = document) => Array.from(el.querySelectorAll(s));
function esc(s) { return String(s == null ? '' : s).replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c])); }
function hex(c) { if (c == null) return '#94A3B8'; return '#' + (Number(c) % 0x1000000).toString(16).padStart(6, '0'); }
function ic(k) { return ICONS[k] || ICONS.category; }

function applyTheme() {
  const root = document.documentElement;
  const a = ACCENTS[SET.accent] || ACCENTS[0];
  let mode = SET.theme;
  if (mode === 'system') mode = matchMedia('(prefers-color-scheme: light)').matches ? 'light' : 'dark';
  root.dataset.theme = mode;
  root.style.setProperty('--primary', a[1]);
  root.style.setProperty('--secondary', a[2]);
  const meta = $('meta[name=theme-color]');
  if (meta) meta.setAttribute('content', mode === 'light' ? '#F6F8FB' : mode === 'amoled' ? '#000000' : '#0B1016');
}

function badge(icon, color, size = 42) {
  const c = hex(color);
  return `<span class="badge" style="width:${size}px;height:${size}px;background:${c}2E;font-size:${Math.round(size * 0.5)}px">${ic(icon)}</span>`;
}
function txColorClass(type) { return type === TX.INCOME ? 'inc' : type === TX.EXPENSE ? 'exp' : type === TX.TRANSFER ? 'trf' : 'dbt'; }
function txTitle(t) {
  if (t.type === TX.TRANSFER) return 'Transfer';
  if (t.type === TX.DEBT_IN || t.type === TX.DEBT_OUT) return 'Hutang / Piutang';
  const c = byId('categories', t.categoryId); return c ? c.name : 'Tanpa kategori';
}
function txRow(t, opts = {}) {
  const c = byId('categories', t.categoryId), a = byId('accounts', t.accountId), b = byId('accounts', t.toAccountId);
  const icon = t.type === TX.TRANSFER ? badge('transfer', 0xFF60A5FA) : (t.type === TX.DEBT_IN || t.type === TX.DEBT_OUT) ? badge('debt', 0xFFFBBF24) : badge(c ? c.icon : 'category', c ? c.color : null);
  let sub = t.type === TX.TRANSFER ? `${a ? a.name : '?'} → ${b ? b.name : '?'}` : (a ? a.name : 'Rekening terhapus');
  if (t.note) sub += ' • ' + t.note.replace(/\n/g, ' ');
  const p = opts.account;
  let incoming = t.type === TX.INCOME || t.type === TX.DEBT_IN || (t.type === TX.TRANSFER && p != null && t.toAccountId === p);
  let amt = t.type === TX.TRANSFER && p == null ? money(t.amount) : t.type === TX.TRANSFER && !incoming ? signed(t.amount + (t.fee || 0), false) : signed(t.amount, incoming);
  const when = opts.showDate ? Dt.short(t.date) : Dt.time(t.date);
  return `<div class="row tx" data-swipe="${t.id}" onclick="${opts.noClick ? '' : `go('tx/${t.id}')`}">
    ${icon}
    <div class="grow"><div class="t1">${esc(txTitle(t))}</div><div class="t2">${esc(sub)}</div></div>
    <div class="right"><div class="amt ${txColorClass(t.type)}">${amt}</div><div class="t3">${when}${t.fee ? ' • admin ' + compact(t.fee) : ''}</div></div>
  </div>`;
}
function groupedTx(list, opts = {}) {
  if (!list.length) return empty('🧾', 'Belum ada transaksi', 'Transaksi pada periode ini akan muncul di sini.');
  const groups = new Map();
  list.slice().sort((a, b) => b.date - a.date || b.id - a.id).forEach(t => {
    const d = Dt.sod(t.date); if (!groups.has(d)) groups.set(d, []); groups.get(d).push(t);
  });
  let h = '';
  groups.forEach((l, d) => {
    const net = l.reduce((a, t) => a + netOf(t), 0);
    h += `<div class="dayhead"><span>${Dt.dayHeader(d)}</span>${net ? `<span class="${net >= 0 ? 'inc' : 'exp'}">${signed(net, net >= 0)}</span>` : ''}</div>`;
    h += l.map(t => txRow(t, opts)).join('');
  });
  return h;
}
function empty(e, title, sub) { return `<div class="empty"><div class="empty-ic">${e}</div><div class="t1">${esc(title)}</div>${sub ? `<div class="t2">${esc(sub)}</div>` : ''}</div>`; }
function bar(p, color, h = 8) { p = Math.max(0, Math.min(1, p || 0)); return `<div class="bar" style="height:${h}px"><i style="width:${(p * 100).toFixed(1)}%;background:${color}"></i></div>`; }
function pill(label, value, cls) { return `<div class="pill ${cls || ''}"><div class="t3">${esc(label)}</div><div class="pv">${value}</div></div>`; }
function topbar(title, back, actions = '', sub = '') {
  return `<header class="topbar">${back ? `<button class="icon-btn" onclick="history.back()">‹</button>` : ''}<div class="grow"><h1>${esc(title)}</h1>${sub ? `<div class="t3">${esc(sub)}</div>` : ''}</div>${actions}</header>`;
}
function section(title, action, onclick) { return `<div class="section"><span>${esc(title)}</span>${action ? `<button class="link" onclick="${onclick}">${esc(action)}</button>` : ''}</div>`; }
function menuRow(emoji, title, sub, onclick, color) {
  return `<div class="row" onclick="${onclick}"><span class="badge" style="width:40px;height:40px;background:${color || 'var(--primary)'}26;font-size:20px">${emoji}</span><div class="grow"><div class="t1">${esc(title)}</div>${sub ? `<div class="t2">${esc(sub)}</div>` : ''}</div><span class="chev">›</span></div>`;
}
function periodSwitcher(p, offset, fn) {
  return `<div class="period"><button class="icon-btn" onclick="${fn}(-1)">‹</button><div class="grow center"><b>${esc(p.label)}</b>${offset ? `<button class="link small" onclick="${fn}(0)">Kembali ke periode ini</button>` : ''}</div><button class="icon-btn" onclick="${fn}(1)">›</button></div>`;
}
function segmented(name, opts, value, onchange) {
  return `<div class="seg">${opts.map(([v, l]) => `<button class="${v === value ? 'on' : ''}" onclick="${onchange}(${JSON.stringify(v).replace(/"/g, '&quot;')})">${esc(l)}</button>`).join('')}</div>`;
}
function amountInput(id, value, label, big = true) {
  return `<label class="field"><span>${esc(label)}</span><div class="amount ${big ? 'big' : ''}"><em>Rp</em><input id="${id}" inputmode="decimal" autocomplete="off" placeholder="0" value="${esc(value)}" data-amt></div></label>`;
}
function bindAmounts(root = document) {
  $$('input[data-amt]', root).forEach(inp => {
    inp.dataset.prev = inp.value;
    inp.addEventListener('input', () => {
      const f = amountReformat(inp.dataset.prev || '', inp.value);
      inp.value = f; inp.dataset.prev = f;
    });
  });
}
function pickerRow(label, value, iconHtml, onclick) {
  return `<div class="picker" onclick="${onclick}">${iconHtml || ''}<div class="grow"><div class="t3">${esc(label)}</div><div class="t1">${esc(value)}</div></div><span class="chev">⌄</span></div>`;
}

// ---------------- Sheet, dialog, toast ----------------
function sheet(title, html) {
  closeSheet();
  const el = document.createElement('div');
  el.className = 'sheet-wrap';
  el.innerHTML = `<div class="sheet-bg" onclick="closeSheet()"></div><div class="sheet"><div class="grab"></div><h2>${esc(title)}</h2><div class="sheet-body">${html}</div></div>`;
  document.body.appendChild(el);
  requestAnimationFrame(() => el.classList.add('open'));
  bindAmounts(el);
  return el;
}
function closeSheet() { $$('.sheet-wrap').forEach(e => e.remove()); }
function optionList(items, onpick) {
  // items: [{v, title, sub, icon, color}]
  window.__pick = onpick;
  return items.map((o, i) => `<div class="row" onclick="closeSheet(); __pick(${i})">${o.icon ? badge(o.icon, o.color, 38) : ''}<div class="grow"><div class="t1">${esc(o.title)}</div>${o.sub ? `<div class="t2">${esc(o.sub)}</div>` : ''}</div>${o.sel ? '<span class="inc">✓</span>' : ''}</div>`).join('');
}
function pickFrom(title, items, cb, footer = '') {
  sheet(title, optionList(items, i => cb(items[i].v)) + footer);
}
function confirmBox(title, text, okLabel, danger, onok) {
  window.__ok = onok;
  sheet(title, `<p class="t2">${esc(text)}</p><div class="btns"><button class="btn ghost" onclick="closeSheet()">Batal</button><button class="btn ${danger ? 'danger' : ''}" onclick="closeSheet(); __ok()">${esc(okLabel)}</button></div>`);
}
let toastTimer;
function toast(msg, action, fn) {
  let el = $('#toast');
  if (!el) { el = document.createElement('div'); el.id = 'toast'; document.body.appendChild(el); }
  window.__toastFn = fn;
  el.innerHTML = `<span>${esc(msg)}</span>${action ? `<button onclick="__toastFn(); hideToast()">${esc(action)}</button>` : ''}`;
  el.className = 'show';
  clearTimeout(toastTimer); toastTimer = setTimeout(hideToast, action ? 6000 : 2500);
}
function hideToast() { const el = $('#toast'); if (el) el.className = ''; }

function iconPicker(current, color, cb) {
  window.__icon = cb;
  sheet('Pilih ikon', `<div class="grid">${Object.keys(ICONS).filter(k => !['transfer', 'debt', 'repeat'].includes(k)).map(k => `<button class="gcell ${k === current ? 'on' : ''}" onclick="closeSheet(); __icon('${k}')">${badge(k, color, 44)}</button>`).join('')}</div>`);
}
function colorRow(id, current) {
  return `<div class="colors" id="${id}">${COLORS.map(c => `<button class="dot ${c === current ? 'on' : ''}" data-c="${c}" style="background:${hex(c)}" onclick="$$('#${id} .dot').forEach(d=>d.classList.remove('on')); this.classList.add('on')"></button>`).join('')}</div>`;
}
function colorVal(id, fallback) { const d = $(`#${id} .dot.on`); return d ? Number(d.dataset.c) : fallback; }

// ---------------- Router ----------------
const ROUTES = {};
let currentRoute = '';
function go(path) { location.hash = '#/' + path; }
function goTab(path) { location.replace('#/' + path); }
function render() {
  if (Lock.locked) { Lock.render(); return; }
  const h = location.hash.replace(/^#\/?/, '') || 'home';
  const [pathPart, query] = h.split('?');
  const parts = pathPart.split('/');
  const name = parts[0];
  const params = Object.fromEntries(new URLSearchParams(query || ''));
  const view = ROUTES[name] || ROUTES.home;
  if (name !== currentRoute && typeof V !== 'undefined') { V.txKey = V.accKey = V.debtKey = V.recKey = null; }
  currentRoute = name;
  const tabs = ['home', 'history', 'accounts', 'reports', 'more'];
  const app = $('#app');
  const y = sessionStorage.getItem('scroll_' + h);
  app.innerHTML = view(parts[1], params) + (tabs.includes(name) ? navbar(name) : '');
  app.classList.toggle('with-nav', tabs.includes(name));
  bindAmounts(app);
  bindSwipe(app);
  if (view.mount) view.mount(parts[1], params);
  window.scrollTo(0, y ? Number(y) : 0);
}
function rerender() { const y = window.scrollY; render(); window.scrollTo(0, y); }
function navbar(cur) {
  const items = [['home', '🏠', 'Beranda'], ['history', '🧾', 'Riwayat'], ['accounts', '👛', 'Rekening'], ['reports', '📊', 'Laporan'], ['more', '☰', 'Lainnya']];
  return `<nav class="nav">${items.map(([r, e, l]) => `<button class="${r === cur ? 'on' : ''}" onclick="goTab('${r}')"><span>${e}</span><small>${l}</small></button>`).join('')}</nav>`;
}
window.addEventListener('hashchange', () => { closeSheet(); render(); });
window.addEventListener('scroll', () => { sessionStorage.setItem('scroll_' + (location.hash.replace(/^#\/?/, '') || 'home'), String(window.scrollY)); }, { passive: true });

// Geser ke kiri untuk hapus (dengan URUNGKAN)
function bindSwipe(root) {
  $$('[data-swipe]', root).forEach(el => {
    let x0 = null, y0 = null, dx = 0, moved = false;
    el.addEventListener('touchstart', e => { x0 = e.touches[0].clientX; y0 = e.touches[0].clientY; dx = 0; moved = false; }, { passive: true });
    el.addEventListener('touchmove', e => {
      if (x0 == null) return;
      dx = e.touches[0].clientX - x0; const dy = e.touches[0].clientY - y0;
      if (!moved && Math.abs(dy) > Math.abs(dx)) { x0 = null; return; }
      if (dx < 0) { moved = true; el.style.transform = `translateX(${dx}px)`; el.classList.add('swiping'); }
    }, { passive: true });
    el.addEventListener('touchend', () => {
      if (x0 == null) return; x0 = null;
      if (dx < -110) {
        const id = Number(el.dataset.swipe);
        el.style.transform = 'translateX(-100%)';
        setTimeout(() => { softDelete(id); rerender(); toast('Dipindah ke Tong Sampah', 'URUNGKAN', () => { restoreTx(id); rerender(); }); }, 150);
      } else { el.style.transform = ''; el.classList.remove('swiping'); }
      if (moved) el.addEventListener('click', ev => ev.stopPropagation(), { once: true, capture: true });
    });
  });
}
