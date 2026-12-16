/* WalletMe PWA — inti data. by Himang_dg • s.id/himang
 * Format data SAMA dengan WalletMe Android v2 (file backup .json bisa dipakai bolak-balik). */
'use strict';

const TX = { INCOME: 1, EXPENSE: 2, TRANSFER: 3, DEBT_IN: 4, DEBT_OUT: 5 };
const CAT = { INCOME: 1, EXPENSE: 2 };
const DEBT = { HUTANG: 1, PIUTANG: 2 };
const PAY = { PAY: 1, ADD: 2 };
const FREQ = { DAILY: 1, WEEKLY: 2, MONTHLY: 3, YEARLY: 4 };
const FREQ_LABEL = { 1: 'Harian', 2: 'Mingguan', 3: 'Bulanan', 4: 'Tahunan' };
const DAY = 86400000;
const DEV_URL = 'https://s.id/himang';

const ACC = {
  all: ['cash', 'bank', 'ewallet', 'savings', 'credit', 'paylater', 'invest'],
  label: { cash: 'Tunai', bank: 'Bank', ewallet: 'E-Wallet', savings: 'Tabungan', credit: 'Kartu Kredit', paylater: 'PayLater', invest: 'Investasi' },
  icon: { cash: 'wallet', bank: 'bank', ewallet: 'phone', savings: 'savings', credit: 'card', paylater: 'paylater', invest: 'invest' },
  liability: t => t === 'credit' || t === 'paylater',
  included: t => t === 'cash' || t === 'bank' || t === 'ewallet'
};

// ---------------- Penyimpanan (IndexedDB, cadangan localStorage) ----------------
const Store = {
  db: null,
  async open() {
    if (!('indexedDB' in window)) return;
    await new Promise((res) => {
      const r = indexedDB.open('walletme', 1);
      r.onupgradeneeded = () => r.result.createObjectStore('kv');
      r.onsuccess = () => { this.db = r.result; res(); };
      r.onerror = () => res();
    });
  },
  async get(k) {
    if (!this.db) { const v = localStorage.getItem('wm_' + k); return v ? JSON.parse(v) : undefined; }
    return new Promise((res) => {
      const q = this.db.transaction('kv').objectStore('kv').get(k);
      q.onsuccess = () => res(q.result); q.onerror = () => res(undefined);
    });
  },
  async set(k, v) {
    if (!this.db) { localStorage.setItem('wm_' + k, JSON.stringify(v)); return; }
    return new Promise((res, rej) => {
      const t = this.db.transaction('kv', 'readwrite');
      t.objectStore('kv').put(v, k);
      t.oncomplete = () => res(); t.onerror = () => rej(t.error);
    });
  }
};

function defaultSettings() {
  return {
    userName: '', theme: 'dark', accent: 0, cycleStartDay: 1, hideBalance: false,
    lastBackupAt: 0, lastExportAt: 0, onboarded: false, lockDelaySec: 30, pin: null
  };
}

function seed() {
  const now = Date.now();
  const accounts = [
    { id: 1, name: 'Dompet', type: 'cash', icon: 'wallet', color: 0xFF34D399, initialBalance: 0, creditLimit: 0, includeInTotal: true, archived: false, sortOrder: 1, note: '', createdAt: now },
    { id: 2, name: 'Rekening Bank', type: 'bank', icon: 'bank', color: 0xFF60A5FA, initialBalance: 0, creditLimit: 0, includeInTotal: true, archived: false, sortOrder: 2, note: '', createdAt: now },
    { id: 3, name: 'E-Wallet', type: 'ewallet', icon: 'phone', color: 0xFFA78BFA, initialBalance: 0, creditLimit: 0, includeInTotal: true, archived: false, sortOrder: 3, note: '', createdAt: now },
    { id: 4, name: 'Tabungan', type: 'savings', icon: 'savings', color: 0xFFFBBF24, initialBalance: 0, creditLimit: 0, includeInTotal: false, archived: false, sortOrder: 4, note: '', createdAt: now }
  ];
  const inc = [['Gaji', 'work', 0xFF4ADE80], ['Bonus', 'star', 0xFFFBBF24], ['Usaha / Jualan', 'store', 0xFF22D3EE], ['Investasi', 'invest', 0xFF60A5FA], ['Hadiah', 'gift', 0xFFF472B6], ['Pemasukan Lain', 'more', 0xFF94A3B8]];
  const exp = [['Makan & Minum', 'food', 0xFFF87171], ['Belanja Harian', 'grocery', 0xFFFB923C], ['Transportasi', 'car', 0xFF60A5FA], ['Bensin', 'fuel', 0xFFF59E0B], ['Tagihan & Listrik', 'bolt', 0xFFFACC15], ['Pulsa & Internet', 'wifi', 0xFF22D3EE], ['Belanja Online', 'marketplace', 0xFFFB7185], ['Kesehatan', 'health', 0xFF34D399], ['Pendidikan', 'school', 0xFF818CF8], ['Hiburan', 'movie', 0xFFC084FC], ['Rumah', 'home', 0xFFA3E635], ['Cicilan / Pinjol', 'loan', 0xFFEF4444], ['Sedekah & Zakat', 'charity', 0xFF2DD4BF], ['Biaya Admin', 'receipt', 0xFF94A3B8], ['Pengeluaran Lain', 'more', 0xFF64748B]];
  let id = 1;
  const categories = [
    ...inc.map((c, i) => ({ id: id++, name: c[0], type: CAT.INCOME, icon: c[1], color: c[2], archived: false, sortOrder: i, createdAt: now })),
    ...exp.map((c, i) => ({ id: id++, name: c[0], type: CAT.EXPENSE, icon: c[1], color: c[2], archived: false, sortOrder: i, createdAt: now }))
  ];
  return { accounts, categories, transactions: [], debts: [], debtPayments: [], budgets: [], goals: [], recurring: [] };
}

const TABLES = ['accounts', 'categories', 'transactions', 'debts', 'debtPayments', 'budgets', 'goals', 'recurring'];
let D = seed();
let SET = defaultSettings();
let saveTimer = null;

async function loadAll() {
  await Store.open();
  const d = await Store.get('data');
  const s = await Store.get('settings');
  if (d && d.accounts) { D = Object.assign(seed(), d); TABLES.forEach(t => { if (!Array.isArray(D[t])) D[t] = []; }); }
  if (s) SET = Object.assign(defaultSettings(), s);
  try { if (navigator.storage && navigator.storage.persist) await navigator.storage.persist(); } catch (e) { }
}

function save() {
  clearTimeout(saveTimer);
  saveTimer = setTimeout(() => { Store.set('data', D); }, 150);
}
function saveNow() { clearTimeout(saveTimer); return Store.set('data', D); }
function saveSettings() { return Store.set('settings', SET); }
function setSetting(k, v) { SET[k] = v; saveSettings(); }

function nextId(table) { return D[table].reduce((m, x) => Math.max(m, x.id || 0), 0) + 1; }
function byId(table, id) { return id == null ? null : D[table].find(x => x.id === id) || null; }

// ---------------- Format ----------------
const nf = new Intl.NumberFormat('id-ID', { maximumFractionDigits: 2 });
const nfInt = new Intl.NumberFormat('id-ID', { maximumFractionDigits: 0 });
function r2(v) { return Math.round(v * 100) / 100; }
function money(v) { const x = r2(v || 0); return (x < 0 ? '-' : '') + 'Rp ' + nf.format(Math.abs(x)); }
function signed(v, plus) { return (plus ? '+' : '-') + money(Math.abs(v)); }
function compact(v) {
  const a = Math.abs(v), s = v < 0 ? '-' : '';
  const f = (x, u) => (Math.round(x * 10) / 10).toLocaleString('id-ID', { maximumFractionDigits: 1 }) + ' ' + u;
  if (a >= 1e12) return s + f(a / 1e12, 'T');
  if (a >= 1e9) return s + f(a / 1e9, 'M');
  if (a >= 1e6) return s + f(a / 1e6, 'jt');
  if (a >= 1e3) return s + Math.round(a / 1e3) + ' rb';
  return s + nfInt.format(a);
}
const HIDDEN = 'Rp ••••••';

/** Input nominal: titik ribuan otomatis, koma desimal (maks 2). Titik baru di akhir = koma desimal. */
function amountReformat(old, nv) {
  let raw = nv;
  if (nv.length === old.length + 1 && nv.endsWith('.') && !old.includes(',')) raw = nv.slice(0, -1) + ',';
  const ci = raw.indexOf(',');
  const intRaw = ci >= 0 ? raw.slice(0, ci) : raw;
  const decRaw = ci >= 0 ? raw.slice(ci + 1) : null;
  const intDigits = intRaw.replace(/\D/g, '').replace(/^0+/, '').slice(0, 15);
  const dec = decRaw == null ? null : decRaw.replace(/\D/g, '').slice(0, 2);
  let intF = intDigits ? intDigits.replace(/\B(?=(\d{3})+(?!\d))/g, '.') : (dec != null ? '0' : '');
  return dec != null ? intF + ',' + dec : intF;
}
function amountParse(t) { if (!t) return 0; const v = parseFloat(String(t).replace(/\./g, '').replace(',', '.')); return isNaN(v) ? 0 : v; }
function amountFrom(v) { if (!v) return ''; const x = r2(Math.abs(v)); const w = Math.trunc(x); const d = Math.round((x - w) * 100); const b = String(w).replace(/\B(?=(\d{3})+(?!\d))/g, '.'); return d ? b + ',' + String(d).padStart(2, '0').replace(/0$/, '') : b; }

const DF = (o) => new Intl.DateTimeFormat('id-ID', o);
const fFull = DF({ weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' });
const fShort = DF({ day: 'numeric', month: 'short', year: 'numeric' });
const fShortNY = DF({ day: 'numeric', month: 'short' });
const fMonthYear = DF({ month: 'long', year: 'numeric' });
const fMonth = DF({ month: 'short' });
const fTime = DF({ hour: '2-digit', minute: '2-digit', hour12: false });
const Dt = {
  full: t => fFull.format(t), short: t => fShort.format(t), time: t => fTime.format(t).replace('.', ':'),
  dt: t => fShort.format(t) + ', ' + fTime.format(t).replace('.', ':'), monthShort: t => fMonth.format(t),
  sod(t) { const d = new Date(t); d.setHours(0, 0, 0, 0); return d.getTime(); },
  eod(t) { return Dt.sod(t) + DAY - 1; },
  dayHeader(t) {
    const today = Dt.sod(Date.now()), d = Dt.sod(t);
    if (d === today) return 'Hari ini, ' + DF({ day: 'numeric', month: 'long', year: 'numeric' }).format(t);
    if (d === today - DAY) return 'Kemarin, ' + DF({ day: 'numeric', month: 'long', year: 'numeric' }).format(t);
    return fFull.format(t);
  },
  daysUntil(t) { return Math.round((Dt.sod(t) - Dt.sod(Date.now())) / DAY); },
  toInputDate(t) { const d = new Date(t); return d.getFullYear() + '-' + String(d.getMonth() + 1).padStart(2, '0') + '-' + String(d.getDate()).padStart(2, '0'); },
  toInputTime(t) { const d = new Date(t); return String(d.getHours()).padStart(2, '0') + ':' + String(d.getMinutes()).padStart(2, '0'); },
  fromInputs(dateStr, timeStr) {
    const [y, m, d] = (dateStr || Dt.toInputDate(Date.now())).split('-').map(Number);
    const [hh, mm] = (timeStr || '12:00').split(':').map(Number);
    return new Date(y, m - 1, d, hh || 0, mm || 0).getTime();
  },
  stamp() { const d = new Date(); return d.getFullYear() + String(d.getMonth() + 1).padStart(2, '0') + String(d.getDate()).padStart(2, '0') + '_' + String(d.getHours()).padStart(2, '0') + String(d.getMinutes()).padStart(2, '0'); }
};

/** Periode dengan tanggal awal kustom (1..28). */
function periodOf(time, sd) {
  sd = Math.min(28, Math.max(1, sd || 1));
  const d = new Date(time);
  if (d.getDate() < sd) d.setMonth(d.getMonth() - 1, 1);
  const start = new Date(d.getFullYear(), d.getMonth(), sd).getTime();
  const end = new Date(d.getFullYear(), d.getMonth() + 1, sd).getTime() - 1;
  return mkPeriod(start, end, sd);
}
function mkPeriod(start, end, sd) {
  return {
    start, end, sd,
    get label() { return sd === 1 ? fMonthYear.format(start) : fShortNY.format(start) + ' – ' + fShort.format(end); },
    get shortLabel() { return sd === 1 ? fMonth.format(start) : fMonth.format(end); },
    contains(t) { return t >= start && t <= end; },
    shift(n) { const d = new Date(start); d.setMonth(d.getMonth() + n); return periodOf(d.getTime(), sd); },
    get days() { return Math.max(1, Math.round((end + 1 - start) / DAY)); },
    elapsed(now = Date.now()) { if (now < start) return 0; if (now > end) return this.days; return Math.floor((Dt.sod(now) - start) / DAY) + 1; }
  };
}
function curPeriod(offset = 0) { return periodOf(Date.now(), SET.cycleStartDay).shift(offset); }

// ---------------- Kalkulasi ----------------
function activeTx() { return D.transactions.filter(t => t.deletedAt == null); }
function balances() {
  const m = {};
  D.accounts.forEach(a => { m[a.id] = a.initialBalance || 0; });
  for (const t of D.transactions) {
    if (t.deletedAt != null) continue;
    if (m[t.accountId] === undefined) m[t.accountId] = 0;
    if (t.type === TX.INCOME || t.type === TX.DEBT_IN) m[t.accountId] += t.amount;
    else if (t.type === TX.EXPENSE || t.type === TX.DEBT_OUT) m[t.accountId] -= t.amount;
    else if (t.type === TX.TRANSFER) {
      m[t.accountId] -= t.amount + (t.fee || 0);
      if (t.toAccountId != null) m[t.toAccountId] = (m[t.toAccountId] || 0) + t.amount;
    }
  }
  return m;
}
function activeAccounts() { return D.accounts.filter(a => !a.archived).sort((a, b) => a.sortOrder - b.sortOrder || a.id - b.id); }
function txBetween(s, e) { return activeTx().filter(t => t.date >= s && t.date <= e); }
function sumIncome(list) { return list.filter(t => t.type === TX.INCOME).reduce((a, t) => a + t.amount, 0); }
function sumExpense(list) { return list.filter(t => t.type === TX.EXPENSE).reduce((a, t) => a + t.amount, 0) + list.reduce((a, t) => a + (t.fee || 0), 0); }
function netOf(t) { return t.type === TX.INCOME || t.type === TX.DEBT_IN ? t.amount : t.type === TX.EXPENSE || t.type === TX.DEBT_OUT ? -t.amount : -(t.fee || 0); }

function debtStats(d) {
  const ps = D.debtPayments.filter(p => p.debtId === d.id);
  const paid = ps.filter(p => p.kind === PAY.PAY).reduce((a, p) => a + p.amount, 0);
  const added = ps.filter(p => p.kind === PAY.ADD).reduce((a, p) => a + p.amount, 0);
  const interest = d.principal * (d.interestPercent || 0) / 100;
  const total = d.principal + interest + (d.adminFee || 0) + added;
  const remaining = Math.max(0, total - paid);
  const isPaid = total > 0 && remaining < 0.005;
  return { paid, added, interest, total, remaining, isPaid, progress: total > 0 ? Math.min(1, paid / total) : 0, overdue: !isPaid && d.dueDate != null && d.dueDate < Date.now(), payments: ps.sort((a, b) => b.date - a.date) };
}
function debtTxType(debtType, kind) {
  if (debtType === DEBT.HUTANG) return kind === PAY.PAY ? TX.DEBT_OUT : TX.DEBT_IN;
  return kind === PAY.PAY ? TX.DEBT_IN : TX.DEBT_OUT;
}

// ---------------- Mutasi data ----------------
function saveTx(t) {
  const now = Date.now();
  if (!t.id) { t.id = nextId('transactions'); t.createdAt = now; D.transactions.push(t); }
  else { const i = D.transactions.findIndex(x => x.id === t.id); if (i >= 0) D.transactions[i] = t; }
  t.updatedAt = now;
  save(); return t.id;
}
function newTx(o) {
  return Object.assign({ id: 0, type: TX.EXPENSE, amount: 0, fee: 0, accountId: 0, toAccountId: null, categoryId: null, note: '', date: Date.now(), debtId: null, recurringId: null, deletedAt: null, createdAt: Date.now(), updatedAt: Date.now() }, o);
}
function softDelete(id) { const t = byId('transactions', id); if (t) { t.deletedAt = Date.now(); save(); } }
function restoreTx(id) { const t = byId('transactions', id); if (t) { t.deletedAt = null; save(); } }
function purgeTx(id) { D.transactions = D.transactions.filter(t => t.id !== id); save(); }
function purgeOldTrash() { const lim = Date.now() - 30 * DAY; const n = D.transactions.length; D.transactions = D.transactions.filter(t => t.deletedAt == null || t.deletedAt >= lim); if (n !== D.transactions.length) save(); }

function advance(t, f) {
  const d = new Date(t);
  if (f === FREQ.DAILY) d.setDate(d.getDate() + 1);
  else if (f === FREQ.WEEKLY) d.setDate(d.getDate() + 7);
  else if (f === FREQ.YEARLY) d.setFullYear(d.getFullYear() + 1);
  else d.setMonth(d.getMonth() + 1);
  return d.getTime();
}
function processRecurring() {
  const now = Date.now(); let n = 0;
  for (const r of D.recurring) {
    if (!r.active) continue;
    let guard = 0;
    while (r.nextDate <= now && guard < 400 && (r.endDate == null || r.nextDate <= r.endDate)) {
      saveTx(newTx({ type: r.type, amount: r.amount, fee: r.fee || 0, accountId: r.accountId, toAccountId: r.toAccountId, categoryId: r.categoryId, note: r.note, date: r.nextDate, recurringId: r.id }));
      r.nextDate = advance(r.nextDate, r.freq); guard++; n++;
    }
    if (r.endDate != null && r.nextDate > r.endDate) r.active = false;
  }
  if (n) save();
  return n;
}

// ---------------- Cadangan ----------------
function snapshot() {
  const f = { app: 'WalletMe', format: 2, createdAt: Date.now(), device: 'iPhone PWA • ' + (navigator.platform || ''), userName: SET.userName, cycleStartDay: SET.cycleStartDay };
  TABLES.forEach(t => { f[t] = D[t]; });
  return f;
}
function parseBackup(text) {
  try {
    const f = JSON.parse(text);
    if (!f || f.app !== 'WalletMe' || !Array.isArray(f.accounts)) return null;
    return f;
  } catch (e) { return null; }
}
const NULLABLE = {
  transactions: ['toAccountId', 'categoryId', 'debtId', 'recurringId', 'deletedAt'],
  debts: ['dueDate', 'accountId', 'transactionId'],
  debtPayments: ['accountId', 'transactionId'],
  budgets: ['categoryId'], goals: ['deadline', 'accountId'], recurring: ['toAccountId', 'categoryId', 'endDate']
};
function normalize(f) {
  const out = {};
  TABLES.forEach(t => {
    out[t] = (f[t] || []).map(x => {
      const o = Object.assign({}, x);
      (NULLABLE[t] || []).forEach(k => { if (o[k] === undefined) o[k] = null; });
      if (o.note == null && 'note' in o) o.note = '';
      return o;
    });
  });
  return out;
}
async function internalBackup(tag = 'auto') {
  const list = (await Store.get('backups')) || [];
  list.unshift({ tag, createdAt: Date.now(), data: snapshot() });
  await Store.set('backups', list.slice(0, 10));
  setSetting('lastBackupAt', Date.now());
}
async function restoreBackup(f) {
  await internalBackup('sebelum_pulihkan');
  D = normalize(f);
  if (f.userName) SET.userName = f.userName;
  if (f.cycleStartDay) SET.cycleStartDay = f.cycleStartDay;
  await saveNow(); await saveSettings();
}

// ---------------- PIN (PBKDF2) ----------------
const Pin = {
  enabled() { return !!(SET.pin && SET.pin.hash); },
  async hash(pin, saltHex) {
    const salt = new Uint8Array(saltHex.match(/../g).map(h => parseInt(h, 16)));
    const key = await crypto.subtle.importKey('raw', new TextEncoder().encode(pin), 'PBKDF2', false, ['deriveBits']);
    const bits = await crypto.subtle.deriveBits({ name: 'PBKDF2', salt, iterations: 60000, hash: 'SHA-256' }, key, 256);
    return Array.from(new Uint8Array(bits)).map(b => b.toString(16).padStart(2, '0')).join('');
  },
  async set(pin) {
    const salt = Array.from(crypto.getRandomValues(new Uint8Array(16))).map(b => b.toString(16).padStart(2, '0')).join('');
    SET.pin = { salt, hash: await this.hash(pin, salt), len: pin.length, fails: 0, lockUntil: 0 };
    await saveSettings();
  },
  async verify(pin) {
    const p = SET.pin; if (!p) return true;
    const ok = (await this.hash(pin, p.salt)) === p.hash;
    if (ok) p.fails = 0; else { p.fails = (p.fails || 0) + 1; if (p.fails >= 5) p.lockUntil = Date.now() + 30000 * (p.fails - 4); }
    await saveSettings(); return ok;
  },
  lockLeft() { return SET.pin ? Math.max(0, Math.ceil(((SET.pin.lockUntil || 0) - Date.now()) / 1000)) : 0; },
  disable() { SET.pin = null; saveSettings(); }
};
