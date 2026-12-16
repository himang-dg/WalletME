/* WalletMe PWA — layar-layar */
'use strict';
const V = { histOff: 0, histType: 0, histAcc: null, histQ: '', repOff: 0, repMode: TX.EXPENSE, budOff: 0, debtTab: DEBT.HUTANG, catTab: CAT.EXPENSE, showArch: false, showPaid: false };

function m(v) { return SET.hideBalance ? HIDDEN : money(v); }
function greeting() { const h = new Date().getHours(); return h >= 4 && h <= 10 ? 'Selamat pagi ☀️' : h <= 14 ? 'Selamat siang 🌤️' : h <= 17 ? 'Selamat sore 🌇' : 'Selamat malam 🌙'; }

// ======================= BERANDA =======================
ROUTES.home = () => {
  const bal = balances(), accs = activeAccounts();
  const avail = accs.filter(a => a.includeInTotal).reduce((s, a) => s + bal[a.id], 0);
  const sav = accs.filter(a => !a.includeInTotal && !ACC.liability(a.type)).reduce((s, a) => s + bal[a.id], 0);
  const liab = accs.filter(a => ACC.liability(a.type)).reduce((s, a) => s + bal[a.id], 0);
  const p = curPeriod(), list = txBetween(p.start, p.end);
  const inc = sumIncome(list), exp = sumExpense(list);
  const el = p.elapsed(), daily = el ? Math.round(exp / el) : 0;
  const recent = activeTx().sort((a, b) => b.date - a.date || b.id - a.id).slice(0, 8);
  const needExport = Date.now() - (SET.lastExportAt || 0) > 7 * DAY && activeTx().length > 0;

  let budgets = '';
  if (D.budgets.length) {
    const items = D.budgets.map(b => {
      const spent = b.categoryId == null ? exp : list.filter(t => t.type === TX.EXPENSE && t.categoryId === b.categoryId).reduce((s, t) => s + t.amount, 0);
      return { b, spent, r: b.amount > 0 ? spent / b.amount : 0 };
    }).sort((x, y) => y.r - x.r).slice(0, 3);
    budgets = section('Anggaran periode ini', 'Kelola', "go('budgets')") + items.map(({ b, spent, r }) => {
      const c = byId('categories', b.categoryId); const col = r >= 1 ? 'var(--exp)' : r >= .8 ? 'var(--dbt)' : 'var(--inc)';
      return `<div class="row">${badge(c ? c.icon : 'wallet', c ? c.color : 0xFF34D399, 36)}<div class="grow"><div class="flex"><span class="t1 grow">${esc(c ? c.name : 'Total pengeluaran')}</span><span class="t3" style="color:${col}">${compact(spent)} / ${compact(b.amount)}</span></div>${bar(r, col)}</div></div>`;
    }).join('');
  }
  const due = D.debts.map(d => ({ d, s: debtStats(d) })).filter(x => !x.s.isPaid && x.d.dueDate != null && Dt.daysUntil(x.d.dueDate) <= 7);
  const dueHtml = due.length ? section('Jatuh tempo dekat', 'Lihat', "go('debts')") + due.map(({ d, s }) => {
    const n = Dt.daysUntil(d.dueDate);
    return menuRow('📅', (d.type === DEBT.HUTANG ? 'Bayar ke ' : 'Tagih ke ') + d.person, money(s.remaining) + ' • ' + (n < 0 ? `terlambat ${-n} hari` : n === 0 ? 'hari ini' : `${n} hari lagi`), `go('debt/${d.id}')`, n < 0 ? 'var(--exp)' : 'var(--dbt)');
  }).join('') : '';

  return `<div class="page">
    <div class="hello"><img src="icons/mascot.jpg" alt=""><div class="grow"><div class="t3">${greeting()}</div><h1>${esc(SET.userName || 'Selamat datang')}</h1></div>
      <button class="icon-btn" onclick="goTab('history'); setTimeout(()=>histSearch(),50)">🔍</button><button class="icon-btn" onclick="go('settings')">⚙️</button></div>
    <div class="hero" onclick="goTab('accounts')">
      <div class="flex"><span class="grow">Saldo tersedia</span><button class="icon-btn light" onclick="event.stopPropagation(); setSetting('hideBalance', !SET.hideBalance); rerender()">${SET.hideBalance ? '🙈' : '👁️'}</button></div>
      <div class="big">${m(avail)}</div><div class="t3 w">${esc(p.label)}</div>
      <div class="flex gap mt"><div class="grow"><div class="t3 w">Tabungan & investasi</div><b>${m(sav)}</b></div><div class="grow"><div class="t3 w">Kartu kredit / PayLater</div><b>${m(liab)}</b></div></div>
      <div class="mt"><div class="t3 w">Kekayaan bersih</div><b>${m(avail + sav + liab)}</b></div>
    </div>
    ${needExport ? `<div class="card warn" onclick="go('backup')">💾 <b>Simpan file cadangan</b> — ${SET.lastExportAt ? 'terakhir ' + Dt.short(SET.lastExportAt) : 'belum pernah'}. Ketuk untuk menyimpan ke Files / iCloud supaya data aman.</div>` : ''}
    <div class="flex gap pad">
      <div class="card grow" onclick="goTab('reports')"><div class="t3">Pemasukan</div><div class="amt inc lg">${SET.hideBalance ? '••••' : money(inc)}</div></div>
      <div class="card grow" onclick="goTab('reports')"><div class="t3">Pengeluaran</div><div class="amt exp lg">${SET.hideBalance ? '••••' : money(exp)}</div></div>
    </div>
    <div class="card mx"><b>${inc > 0 ? `Pengeluaran = ${Math.round(exp / inc * 100)}% dari pemasukan` : 'Belum ada pemasukan di periode ini'}</b>${ratioBar(inc, exp)}
      <div class="t2 mt">Rata-rata ${money(daily)}/hari • sisa ${Math.max(0, p.days - el)} hari • perkiraan akhir periode ${money(Math.round(daily * p.days))}</div></div>
    <div class="quick">
      <button onclick="go('tx/new?type=1')"><span class="qi inc">＋</span>Masuk</button>
      <button onclick="go('tx/new?type=2')"><span class="qi exp">－</span>Keluar</button>
      <button onclick="go('tx/new?type=3')"><span class="qi trf">⇄</span>Transfer</button>
      <button onclick="go('debts')"><span class="qi dbt">🤝</span>Hutang</button>
      <button onclick="go('budgets')"><span class="qi">🎯</span>Anggaran</button>
    </div>
    ${budgets}${dueHtml}
    ${section('Transaksi terakhir', 'Lihat semua', "goTab('history')")}
    ${recent.length ? recent.map(t => txRow(t, { showDate: true })).join('') : empty('🧾', 'Belum ada transaksi', 'Ketuk tombol Catat untuk mulai.')}
  </div>
  <button class="fab" onclick="go('tx/new?type=2')">＋ Catat</button>`;
};
ROUTES.home.mount = () => { if (!SET.onboarded) welcome(); };

function ratioBar(inc, exp) {
  const tot = inc + exp; const f = tot > 0 ? inc / tot : 0;
  return `<div class="ratio"><i style="width:${(f * 100).toFixed(1)}%"></i></div>`;
}
function welcome() {
  sheet('Selamat datang di WalletMe 👋', `<img src="icons/mascot.jpg" class="mascot-lg"><p class="t2 center">Catat keuangan 100% offline. Data hanya tersimpan di iPhone-mu.</p>
    <label class="field"><span>Nama panggilan</span><input id="w_name" maxlength="30"></label>
    <label class="field"><span>Tanggal mulai periode (1–28)</span><input id="w_day" type="number" min="1" max="28" value="1"><small class="t3">Misal gajian tanggal 25 → isi 25</small></label>
    <button class="btn full" onclick="setSetting('userName', $('#w_name').value.trim()); setSetting('cycleStartDay', Math.min(28, Math.max(1, Number($('#w_day').value)||1))); setSetting('onboarded', true); closeSheet(); rerender()">Mulai</button>
    <p class="t3 center">Pindahan dari Android? Buka Lainnya → Cadangkan & Pulihkan → Pulihkan dari file.</p>`);
}

// ======================= RIWAYAT =======================
function histNav(d) { V.histOff = d === 0 ? 0 : V.histOff + d; rerender(); }
function histSearch() { V.histSearching = true; rerender(); setTimeout(() => { const i = $('#hq'); if (i) i.focus(); }, 30); }
function histType(t) { V.histType = t; rerender(); }
ROUTES.history = () => {
  const p = curPeriod(V.histOff);
  const q = (V.histQ || '').trim().toLowerCase();
  let list = V.histSearching && q ? activeTx().filter(t => {
    const c = byId('categories', t.categoryId), a = byId('accounts', t.accountId), b = byId('accounts', t.toAccountId);
    return [t.note, c && c.name, a && a.name, b && b.name, String(t.amount)].some(s => s && String(s).toLowerCase().includes(q));
  }) : txBetween(p.start, p.end);
  list = list.filter(t => (V.histType === 0 || t.type === V.histType || (V.histType === TX.DEBT_IN && t.type === TX.DEBT_OUT)) && (V.histAcc == null || t.accountId === V.histAcc || t.toAccountId === V.histAcc));
  const inc = sumIncome(list), exp = sumExpense(list);
  const accName = V.histAcc != null ? (byId('accounts', V.histAcc) || {}).name : 'Semua rekening';
  const chips = [[0, 'Semua'], [TX.INCOME, 'Pemasukan'], [TX.EXPENSE, 'Pengeluaran'], [TX.TRANSFER, 'Transfer'], [TX.DEBT_IN, 'Hutang']];
  return `<div class="page">
    ${V.histSearching ? `<header class="topbar"><button class="icon-btn" onclick="V.histSearching=false; V.histQ=''; rerender()">✕</button><input id="hq" class="search" placeholder="Cari catatan, kategori, rekening, nominal…" value="${esc(V.histQ)}" oninput="V.histQ=this.value; clearTimeout(window.__hs); window.__hs=setTimeout(()=>{rerender(); const i=$('#hq'); i.focus(); i.setSelectionRange(i.value.length,i.value.length)},250)"></header>`
      : topbar('Riwayat Transaksi', false, `<button class="icon-btn" onclick="histSearch()">🔍</button><button class="icon-btn" onclick="go('export')">📤</button>`)}
    ${!(V.histSearching && q) ? periodSwitcher(p, V.histOff, 'histNav') : ''}
    <div class="chips">${chips.map(([v, l]) => `<button class="chip ${V.histType === v ? 'on' : ''}" onclick="histType(${v})">${l}</button>`).join('')}<button class="chip ${V.histAcc != null ? 'on' : ''}" onclick="histPickAcc()">👛 ${esc(accName)}</button></div>
    <div class="pills">${pill('Masuk', compact(inc), 'inc')}${pill('Keluar', compact(exp), 'exp')}${pill('Selisih', compact(inc - exp), inc - exp >= 0 ? 'inc' : 'exp')}</div>
    <div class="hint">← Geser transaksi ke kiri untuk menghapus</div>
    ${groupedTx(list)}
  </div><button class="fab round" onclick="go('tx/new')">＋</button>`;
};
function histPickAcc() {
  const bal = balances();
  pickFrom('Filter rekening', [{ v: null, title: 'Semua rekening', icon: 'wallet', color: 0xFF94A3B8, sel: V.histAcc == null }, ...activeAccounts().map(a => ({ v: a.id, title: a.name, sub: money(bal[a.id]), icon: a.icon, color: a.color, sel: V.histAcc === a.id }))], v => { V.histAcc = v; rerender(); });
}

// ======================= CATAT / UBAH TRANSAKSI =======================
ROUTES.tx = (id, q) => {
  const isNew = id === 'new' || !id;
  if (!V.tx || V.txKey !== location.hash) {
    V.txKey = location.hash;
    if (isNew) {
      const type = Number(q.type) || TX.EXPENSE;
      const acc = Number(q.acc) || (activeAccounts()[0] || {}).id;
      V.tx = newTx({ type: [1, 2, 3].includes(type) ? type : 2, accountId: acc, date: Date.now() });
      V.txAmt = ''; V.txFee = ''; V.txRepeat = false; V.txFreq = FREQ.MONTHLY;
    } else {
      const t = byId('transactions', Number(id)); if (!t) return topbar('Tidak ditemukan', true);
      V.tx = Object.assign({}, t); V.txAmt = amountFrom(t.amount); V.txFee = amountFrom(t.fee);
    }
  }
  const t = V.tx, bal = balances();
  const locked = t.debtId != null;
  const c = byId('categories', t.categoryId), a = byId('accounts', t.accountId), b = byId('accounts', t.toAccountId);
  const col = txColorClass(t.type);
  return `<div class="page form">
    ${topbar(isNew ? 'Catat Transaksi' : 'Ubah Transaksi', true, !isNew ? `${locked ? '' : `<button class="icon-btn" onclick="txDuplicate()">⧉</button>`}<button class="icon-btn" onclick="txDelete()">🗑️</button>` : '')}
    ${locked ? `<div class="card warn">ℹ️ Transaksi ini terhubung ke catatan Hutang/Piutang. Ubah lewat menu Hutang. <button class="link" onclick="go('debt/${t.debtId}')">Buka catatan</button></div>` : segmented('type', [[TX.EXPENSE, 'Pengeluaran'], [TX.INCOME, 'Pemasukan'], [TX.TRANSFER, 'Transfer']], t.type, 'txSetType')}
    <div class="col-${col}">${amountInput('f_amt', V.txAmt, 'Nominal')}</div>
    ${isNew ? `<div class="chips">${[10000, 20000, 50000, 100000, 250000, 500000, 1000000].map(v => `<button class="chip" onclick="txAddQuick(${v})">+${compact(v)}</button>`).join('')}</div>` : ''}
    ${t.type !== TX.TRANSFER ? pickerRow('Kategori', c ? c.name : 'Pilih kategori', badge(c ? c.icon : 'category', c ? c.color : null, 36), locked ? '' : 'txPickCat()') : ''}
    ${pickerRow(t.type === TX.TRANSFER ? 'Dari rekening' : 'Rekening', a ? `${a.name} • ${money(bal[a.id])}` : 'Pilih rekening', badge(a ? a.icon : 'wallet', a ? a.color : null, 36), locked ? '' : "txPickAcc('from')")}
    ${t.type === TX.TRANSFER ? pickerRow('Ke rekening', b ? `${b.name} • ${money(bal[b.id])}` : 'Pilih rekening tujuan', badge(b ? b.icon : 'wallet', b ? b.color : null, 36), "txPickAcc('to')") + amountInput('f_fee', V.txFee, 'Biaya admin (opsional)', false) : ''}
    <div class="flex gap"><label class="field grow"><span>Tanggal</span><input id="f_date" type="date" value="${Dt.toInputDate(t.date)}" ${locked ? 'disabled' : ''}></label><label class="field" style="width:120px"><span>Jam</span><input id="f_time" type="time" value="${Dt.toInputTime(t.date)}" ${locked ? 'disabled' : ''}></label></div>
    <label class="field"><span>Catatan (bebas, boleh panjang)</span><textarea id="f_note" rows="3" ${locked ? 'disabled' : ''}>${esc(t.note)}</textarea></label>
    ${isNew ? `<div class="card"><label class="switch"><span class="grow"><b>🔁 Ulangi otomatis</b><div class="t2">Tagihan, gaji, langganan — dicatat tiap jadwal saat aplikasi dibuka</div></span><input type="checkbox" id="f_rep" ${V.txRepeat ? 'checked' : ''} onchange="txSync(); V.txRepeat=this.checked; rerender()"></label>
      ${V.txRepeat ? `<div class="chips">${[1, 2, 3, 4].map(f => `<button class="chip ${V.txFreq === f ? 'on' : ''}" onclick="txSync(); V.txFreq=${f}; rerender()">${FREQ_LABEL[f]}</button>`).join('')}</div>` : ''}</div>` : ''}
    <div id="f_err" class="err"></div>
    ${locked ? '' : `<div class="btns sticky">${isNew ? `<button class="btn ghost" onclick="txSave(true)">Simpan & lagi</button>` : ''}<button class="btn ${col}" onclick="txSave(false)">${isNew ? 'Simpan' : 'Simpan perubahan'}</button></div>`}
  </div>`;
};
ROUTES.tx.mount = (id) => { if (id === 'new') setTimeout(() => { const i = $('#f_amt'); if (i && !i.value) i.focus(); }, 250); };
function txSync() {
  const t = V.tx; if (!t) return;
  const a = $('#f_amt'); if (a) V.txAmt = a.value;
  const f = $('#f_fee'); if (f) V.txFee = f.value;
  const n = $('#f_note'); if (n) t.note = n.value;
  const d = $('#f_date'), tm = $('#f_time'); if (d) t.date = Dt.fromInputs(d.value, tm ? tm.value : null);
}
function txSetType(v) { txSync(); V.tx.type = v; const c = byId('categories', V.tx.categoryId); if (c && c.type !== (v === TX.INCOME ? CAT.INCOME : CAT.EXPENSE)) V.tx.categoryId = null; rerender(); }
function txAddQuick(v) { txSync(); V.txAmt = amountFrom(amountParse(V.txAmt) + v); rerender(); }
function txPickCat() {
  txSync();
  const type = V.tx.type === TX.INCOME ? CAT.INCOME : CAT.EXPENSE;
  const cats = D.categories.filter(c => c.type === type && !c.archived).sort((a, b) => a.sortOrder - b.sortOrder);
  window.__cat = id => { V.tx.categoryId = id; closeSheet(); rerender(); };
  sheet(type === CAT.INCOME ? 'Kategori pemasukan' : 'Kategori pengeluaran', `<div class="grid">${cats.map(c => `<button class="gcell ${c.id === V.tx.categoryId ? 'on' : ''}" onclick="__cat(${c.id})">${badge(c.icon, c.color, 44)}<small>${esc(c.name)}</small></button>`).join('')}</div><button class="btn ghost full" onclick="closeSheet(); go('categories')">Kelola kategori</button>`);
}
function txPickAcc(which) {
  txSync(); const bal = balances();
  pickFrom(which === 'to' ? 'Rekening tujuan' : 'Pilih rekening', activeAccounts().map(a => ({ v: a.id, title: a.name, sub: money(bal[a.id]), icon: a.icon, color: a.color, sel: (which === 'to' ? V.tx.toAccountId : V.tx.accountId) === a.id })),
    v => { if (which === 'to') V.tx.toAccountId = v; else V.tx.accountId = v; rerender(); },
    `<button class="btn ghost full" onclick="closeSheet(); go('accountEdit/new')">＋ Tambah rekening baru</button>`);
}
function txSave(again) {
  txSync();
  const t = V.tx, amt = amountParse(V.txAmt), fee = amountParse(V.txFee);
  const err = amt <= 0 ? 'Nominal harus lebih dari 0' : !t.accountId ? 'Pilih rekening' :
    t.type === TX.TRANSFER && !t.toAccountId ? 'Pilih rekening tujuan' : t.type === TX.TRANSFER && t.toAccountId === t.accountId ? 'Rekening asal & tujuan tidak boleh sama' :
      t.type !== TX.TRANSFER && !t.categoryId ? 'Pilih kategori' : '';
  if (err) { $('#f_err').textContent = err; return; }
  t.amount = amt; t.fee = t.type === TX.TRANSFER ? fee : 0;
  if (t.type === TX.TRANSFER) t.categoryId = null; else t.toAccountId = null;
  t.note = (t.note || '').trim();
  const isNew = !t.id;
  saveTx(t);
  if (isNew && V.txRepeat) {
    D.recurring.push({ id: nextId('recurring'), type: t.type, amount: t.amount, fee: t.fee, accountId: t.accountId, toAccountId: t.toAccountId, categoryId: t.categoryId, note: t.note, freq: V.txFreq, nextDate: advance(t.date, V.txFreq), endDate: null, active: true, createdAt: Date.now() });
    save();
  }
  if (again) { V.tx = newTx({ type: t.type, accountId: t.accountId, toAccountId: t.toAccountId, categoryId: t.categoryId, date: Date.now() }); V.txAmt = ''; V.txFee = ''; V.txRepeat = false; render(); toast('Tersimpan ✓'); }
  else { V.tx = null; history.back(); }
}
function txDelete() {
  const id = V.tx.id;
  confirmBox('Hapus transaksi?', 'Transaksi dipindah ke Tong Sampah dan bisa dipulihkan selama 30 hari.', 'Hapus', true, () => {
    softDelete(id); V.tx = null; history.back(); setTimeout(() => toast('Dipindah ke Tong Sampah', 'URUNGKAN', () => { restoreTx(id); rerender(); }), 200);
  });
}
function txDuplicate() { const t = Object.assign({}, byId('transactions', V.tx.id), { id: 0, date: Date.now() }); saveTx(t); V.tx = null; history.back(); setTimeout(() => toast('Diduplikat untuk hari ini'), 200); }

// ======================= REKENING =======================
ROUTES.accounts = () => {
  const bal = balances(), accs = activeAccounts();
  const avail = accs.filter(a => a.includeInTotal).reduce((s, a) => s + bal[a.id], 0);
  const net = accs.reduce((s, a) => s + bal[a.id], 0);
  const arch = D.accounts.filter(a => a.archived);
  let h = '';
  ACC.all.forEach(type => {
    const l = accs.filter(a => a.type === type); if (!l.length) return;
    h += `<div class="dayhead"><span>${ACC.label[type]}</span><span>${m(l.reduce((s, a) => s + bal[a.id], 0))}</span></div>` + l.map(a => accRow(a, bal[a.id])).join('');
  });
  return `<div class="page">${topbar('Rekening & Dompet', false, `<button class="icon-btn" onclick="go('tx/new?type=3')">⇄</button>`)}
    <div class="pills">${pill('Saldo tersedia', m(avail), 'inc')}${pill('Kekayaan bersih', m(net), 'pri')}</div>
    ${h || empty('👛', 'Belum ada rekening', 'Tambah dompet, bank, e-wallet, kartu kredit atau tabungan.')}
    ${arch.length ? `<button class="link pad" onclick="V.showArch=!V.showArch; rerender()">${V.showArch ? '▾' : '▸'} Diarsipkan (${arch.length})</button>${V.showArch ? arch.map(a => accRow(a, bal[a.id])).join('') : ''}` : ''}
  </div><button class="fab" onclick="go('accountEdit/new')">＋ Rekening</button>`;
};
function accRow(a, b) {
  let extra = '';
  if (ACC.liability(a.type) && a.creditLimit > 0) { const used = Math.max(0, -b); extra = bar(used / a.creditLimit, used / a.creditLimit > .8 ? 'var(--exp)' : 'var(--dbt)', 5) + `<div class="t3">Sisa limit ${money(a.creditLimit - used)}</div>`; }
  return `<div class="row" onclick="go('account/${a.id}')">${badge(a.icon, a.color, 44)}<div class="grow"><div class="t1">${esc(a.name)}</div><div class="t2">${ACC.label[a.type] || ''}${a.includeInTotal ? '' : ' • tidak dihitung di saldo'}${a.archived ? ' • arsip' : ''}</div>${extra}</div><div class="amt ${b < 0 ? 'exp' : ''}">${m(b)}</div></div>`;
}
ROUTES.account = (id) => {
  const a = byId('accounts', Number(id)); if (!a) return topbar('Tidak ditemukan', true);
  const b = balances()[a.id] || 0, p = curPeriod();
  const rows = activeTx().filter(t => t.accountId === a.id || t.toAccountId === a.id);
  const inP = rows.filter(t => p.contains(t.date));
  const inflow = inP.reduce((s, t) => s + (t.type === TX.INCOME || t.type === TX.DEBT_IN ? t.amount : t.type === TX.TRANSFER && t.toAccountId === a.id ? t.amount : 0), 0);
  const outflow = inP.reduce((s, t) => s + (t.type === TX.EXPENSE || t.type === TX.DEBT_OUT ? t.amount : t.type === TX.TRANSFER && t.accountId === a.id ? t.amount + (t.fee || 0) : 0), 0);
  let cc = '';
  if (ACC.liability(a.type) && a.creditLimit > 0) { const used = Math.max(0, -b); cc = bar(used / a.creditLimit, 'var(--exp)') + `<div class="t2">Terpakai ${money(used)} dari limit ${money(a.creditLimit)} • sisa ${money(a.creditLimit - used)}</div><button class="btn sm mt" onclick="event.stopPropagation(); go('tx/new?type=3')">Bayar tagihan (transfer ke kartu ini)</button>`; }
  return `<div class="page">${topbar(a.name, true, `<button class="icon-btn" onclick="go('accountEdit/${a.id}')">✏️</button><button class="icon-btn" onclick="accArchive(${a.id})">${a.archived ? '📤' : '🗄️'}</button>${a.archived ? `<button class="icon-btn" onclick="accDelete(${a.id})">🗑️</button>` : ''}`, ACC.label[a.type])}
    <div class="hero acc" style="background:linear-gradient(135deg, ${hex(a.color)}AA, ${hex(a.color)}33)">
      <div class="flex"><span class="grow">Saldo saat ini</span><button class="link w" onclick="accCorrect(${a.id})">Koreksi</button></div>
      <div class="big">${money(b)}</div>${cc}
      <div class="pills nopad mt">${pill('Masuk • periode ini', money(inflow), 'inc')}${pill('Keluar • periode ini', money(outflow), 'exp')}</div>
      <div class="t3 mt">${rows.length} transaksi tercatat • semua riwayat di bawah</div>
    </div>
    ${groupedTx(rows, { account: a.id })}
  </div>${a.archived ? '' : `<button class="fab round" onclick="go('tx/new?acc=${a.id}')">＋</button>`}`;
};
function accArchive(id) {
  const a = byId('accounts', id);
  confirmBox(a.archived ? 'Aktifkan lagi?' : 'Arsipkan rekening?', a.archived ? 'Rekening akan muncul lagi di daftar.' : 'Rekening disembunyikan tetapi SEMUA riwayatnya tetap aman. Bisa diaktifkan lagi kapan saja.', a.archived ? 'Aktifkan' : 'Arsipkan', false, () => { a.archived = !a.archived; save(); rerender(); });
}
function accDelete(id) {
  const n = D.transactions.filter(t => t.accountId === id || t.toAccountId === id).length;
  confirmBox('Hapus permanen?', `Rekening dan ${n} transaksinya dihapus selamanya. Cadangan internal dibuat dulu.`, 'Hapus permanen', true, async () => {
    await internalBackup('sebelum_hapus_rekening');
    D.transactions = D.transactions.filter(t => t.accountId !== id && t.toAccountId !== id);
    D.accounts = D.accounts.filter(a => a.id !== id);
    D.recurring = D.recurring.filter(r => r.accountId !== id && r.toAccountId !== id);
    D.goals.forEach(g => { if (g.accountId === id) g.accountId = null; });
    save(); history.back();
  });
}
function accCorrect(id) {
  const a = byId('accounts', id), cur = balances()[id] || 0;
  window.__corr = (neg) => { const v = amountParse($('#c_amt').value) * (neg ? -1 : 1); a.initialBalance += v - cur; save(); closeSheet(); rerender(); };
  sheet('Koreksi saldo', `<p class="t2">Masukkan saldo sebenarnya. Selisihnya disesuaikan ke saldo awal tanpa mengubah laporan.</p>${amountInput('c_amt', amountFrom(cur), 'Saldo sebenarnya', false)}
    <div class="btns">${ACC.liability(a.type) || cur < 0 ? `<button class="btn ghost" onclick="__corr(true)">Simpan sebagai minus (−)</button>` : ''}<button class="btn" onclick="__corr(false)">Simpan</button></div>`);
}
ROUTES.accountEdit = (id) => {
  const isNew = id === 'new';
  if (V.accKey !== location.hash) {
    V.accKey = location.hash;
    const a = isNew ? null : byId('accounts', Number(id));
    V.acc = a ? Object.assign({}, a) : { id: 0, name: '', type: 'cash', icon: 'wallet', color: 0xFF34D399, initialBalance: 0, creditLimit: 0, includeInTotal: true, archived: false, sortOrder: 0, note: '', createdAt: Date.now() };
  }
  const a = V.acc;
  return `<div class="page form">${topbar(isNew ? 'Rekening Baru' : 'Ubah Rekening', true)}
    <div class="flex gap"><button class="plain" onclick="accSync(); iconPicker(V.acc.icon, V.acc.color, k=>{V.acc.icon=k; rerender()})">${badge(a.icon, a.color, 56)}</button>
      <label class="field grow"><span>Nama (mis. BCA, GoPay, Dompet)</span><input id="a_name" maxlength="40" value="${esc(a.name)}"></label></div>
    <div class="t3">Jenis</div><div class="chips">${ACC.all.map(t => `<button class="chip ${a.type === t ? 'on' : ''}" onclick="accSetType('${t}')">${ACC.label[t]}</button>`).join('')}</div>
    <div class="t3">Warna</div>${colorRow('a_color', a.color)}
    ${amountInput('a_init', amountFrom(a.initialBalance), ACC.liability(a.type) ? 'Tagihan awal' : 'Saldo awal', false)}
    <label class="switch"><span class="grow">Saldo awal berupa tagihan / minus</span><input type="checkbox" id="a_neg" ${a.initialBalance < 0 || (isNew && ACC.liability(a.type)) ? 'checked' : ''}></label>
    ${ACC.liability(a.type) ? amountInput('a_limit', amountFrom(a.creditLimit), 'Limit kartu / PayLater', false) : ''}
    <div class="card"><label class="switch"><span class="grow"><b>Hitung di "Saldo tersedia"</b><div class="t2">Matikan untuk tabungan, dana darurat, investasi atau kartu kredit supaya saldo harian tidak terlihat besar</div></span><input type="checkbox" id="a_inc" ${a.includeInTotal ? 'checked' : ''}></label></div>
    <label class="field"><span>Catatan (no. rekening, dll.)</span><textarea id="a_note" rows="2">${esc(a.note)}</textarea></label>
    <div id="f_err" class="err"></div>
    <div class="btns sticky"><button class="btn" onclick="accSave()">Simpan</button></div></div>`;
};
function accSync() {
  const a = V.acc;
  a.name = $('#a_name').value; a.color = colorVal('a_color', a.color);
  a.initialBalance = amountParse($('#a_init').value) * ($('#a_neg').checked ? -1 : 1);
  const l = $('#a_limit'); if (l) a.creditLimit = amountParse(l.value);
  a.includeInTotal = $('#a_inc').checked; a.note = $('#a_note').value;
}
function accSetType(t) {
  accSync(); const a = V.acc; a.type = t;
  if (!a.id) { a.icon = ACC.icon[t]; a.includeInTotal = ACC.included(t); a.initialBalance = Math.abs(a.initialBalance) * (ACC.liability(t) ? -1 : 1); }
  rerender();
}
function accSave() {
  accSync(); const a = V.acc;
  if (!a.name.trim()) { $('#f_err').textContent = 'Nama rekening wajib diisi'; return; }
  a.name = a.name.trim();
  if (!a.id) { a.id = nextId('accounts'); a.sortOrder = D.accounts.reduce((mx, x) => Math.max(mx, x.sortOrder), 0) + 1; D.accounts.push(a); }
  else { const i = D.accounts.findIndex(x => x.id === a.id); D.accounts[i] = a; }
  save(); V.accKey = null; history.back();
}

// ======================= LAPORAN =======================
function repNav(d) { V.repOff = d === 0 ? 0 : V.repOff + d; rerender(); }
function repMode(v) { V.repMode = v; rerender(); }
ROUTES.reports = () => {
  const p = curPeriod(V.repOff), ps = [5, 4, 3, 2, 1, 0].map(i => p.shift(-i));
  const cur = txBetween(p.start, p.end), prev = txBetween(ps[4].start, ps[4].end);
  const inc = sumIncome(cur), exp = sumExpense(cur), pexp = sumExpense(prev), net = inc - exp;
  const rate = inc > 0 ? net / inc * 100 : 0;
  const bars = ps.map(x => { const l = txBetween(x.start, x.end); return { label: x.shortLabel, inc: sumIncome(l), exp: sumExpense(l), hi: x.start === p.start }; });
  const fees = cur.reduce((s, t) => s + (t.fee || 0), 0);
  const groups = {};
  cur.filter(t => t.type === V.repMode).forEach(t => { const k = t.categoryId == null ? 'x' : t.categoryId; (groups[k] = groups[k] || []).push(t); });
  let cats = Object.entries(groups).map(([k, l]) => { const c = k === 'x' ? null : byId('categories', Number(k)); return { id: c ? c.id : null, name: c ? c.name : 'Tanpa kategori', icon: c ? c.icon : 'category', color: c ? c.color : 0xFF94A3B8, total: l.reduce((s, t) => s + t.amount, 0), n: l.length }; });
  if (V.repMode === TX.EXPENSE && fees > 0) cats.push({ id: null, name: 'Biaya admin transfer', icon: 'receipt', color: 0xFF94A3B8, total: fees, n: cur.filter(t => t.fee > 0).length });
  cats.sort((x, y) => y.total - x.total);
  const tot = cats.reduce((s, c) => s + c.total, 0);
  const days = V.repOff === 0 ? p.elapsed() : p.days;
  const diff = pexp > 0 ? (exp - pexp) / pexp * 100 : null;
  return `<div class="page">${topbar('Laporan', false, `<button class="icon-btn" onclick="go('export')">📄</button>`)}
    ${periodSwitcher(p, V.repOff, 'repNav')}
    <div class="pills">${pill('Pemasukan', money(inc), 'inc')}${pill('Pengeluaran', money(exp), 'exp')}</div>
    <div class="pills">${pill('Selisih', money(net), net >= 0 ? 'inc' : 'exp')}${pill('Rasio menabung', Math.round(rate) + '%', 'pri')}</div>
    <div class="card mx"><b>Pemasukan vs pengeluaran</b><div class="legend"><span><i class="dotc inc-bg"></i>Pemasukan</span><span><i class="dotc exp-bg"></i>Pengeluaran</span></div>${barsSvg(bars)}
      <div class="t2 mt">${inc + exp > 0 ? `Porsi: pemasukan ${Math.round(inc / (inc + exp) * 100)}% • pengeluaran ${Math.round(exp / (inc + exp) * 100)}%` : 'Belum ada data'}</div>${ratioBar(inc, exp)}</div>
    <div class="card mx"><b>💡 Wawasan</b>
      <div class="t2">• Rata-rata pengeluaran ${money(days ? Math.round(exp / days) : 0)} per hari</div>
      ${diff != null ? `<div class="t2 ${diff > 0 ? 'exp' : 'inc'}">• Pengeluaran ${diff >= 0 ? 'naik' : 'turun'} ${Math.abs(Math.round(diff))}% dibanding periode sebelumnya</div>` : ''}
      ${V.repMode === TX.EXPENSE && cats[0] && tot > 0 ? `<div class="t2">• Terbesar: ${esc(cats[0].name)} (${Math.round(cats[0].total / tot * 100)}% dari pengeluaran)</div>` : ''}
      ${inc > 0 ? `<div class="t2">• ${net >= 0 ? `Kamu menyisihkan ${Math.round(rate)}% pemasukan. Mantap! 🎉` : `Pengeluaran melebihi pemasukan sebesar ${money(-net)}`}</div>` : ''}</div>
    <div class="pad">${segmented('mode', [[TX.EXPENSE, 'Per kategori pengeluaran'], [TX.INCOME, 'Per kategori pemasukan']], V.repMode, 'repMode')}</div>
    ${cats.length ? `<div class="center">${donutSvg(cats.map(c => [c.total, hex(c.color)]), V.repMode === TX.EXPENSE ? 'Pengeluaran' : 'Pemasukan', compact(tot))}</div>` +
      cats.map(c => `<div class="row" ${c.id != null ? `onclick="go('categoryTx/${c.id}?s=${p.start}&e=${p.end}')"` : ''}>${badge(c.icon, c.color, 38)}<div class="grow"><div class="flex"><span class="t1 grow">${esc(c.name)}</span><b>${money(c.total)}</b></div>${bar(tot ? c.total / tot : 0, hex(c.color), 6)}<div class="t3">${(tot ? c.total / tot * 100 : 0).toFixed(1).replace('.', ',')}% • ${c.n} transaksi</div></div></div>`).join('')
      : empty('📊', 'Belum ada data di periode ini')}
  </div>`;
};
function barsSvg(data) {
  const W = 320, H = 150, n = data.length, slot = W / n, bw = Math.min(18, slot * .26);
  const mx = Math.max(1, ...data.map(d => Math.max(d.inc, d.exp)));
  let g = ''; for (let i = 0; i <= 3; i++) g += `<line x1="0" x2="${W}" y1="${H * i / 3}" y2="${H * i / 3}" class="gl"/>`;
  const b = data.map((d, i) => {
    const cx = slot * i + slot / 2, hi = d.inc / mx * H, he = d.exp / mx * H, op = d.hi ? 1 : .55;
    return `<rect x="${cx - bw - 2}" y="${H - hi}" width="${bw}" height="${hi}" rx="5" fill="var(--inc)" opacity="${op}"/><rect x="${cx + 2}" y="${H - he}" width="${bw}" height="${he}" rx="5" fill="var(--exp)" opacity="${op}"/><text x="${cx}" y="${H + 16}" text-anchor="middle" class="${d.hi ? 'hi' : ''}">${esc(d.label)}</text>`;
  }).join('');
  return `<svg viewBox="0 0 ${W} ${H + 22}" class="chart">${g}${b}</svg>`;
}
function donutSvg(slices, top, bottom) {
  const R = 70, C = 2 * Math.PI * R, tot = slices.reduce((s, x) => s + x[0], 0) || 1;
  let off = 0;
  const arcs = slices.map(([v, col]) => { const len = v / tot * C; const s = `<circle r="${R}" cx="90" cy="90" fill="none" stroke="${col}" stroke-width="22" stroke-dasharray="${Math.max(0, len - 1.5)} ${C}" stroke-dashoffset="${-off}" transform="rotate(-90 90 90)"/>`; off += len; return s; }).join('');
  return `<svg viewBox="0 0 180 180" class="donut"><circle r="${R}" cx="90" cy="90" fill="none" stroke="var(--sv)" stroke-width="22"/>${arcs}<text x="90" y="84" text-anchor="middle" class="dt1">${esc(top)}</text><text x="90" y="106" text-anchor="middle" class="dt2">${esc(bottom)}</text></svg>`;
}
ROUTES.categoryTx = (id, q) => {
  const c = byId('categories', Number(id));
  const rows = activeTx().filter(t => t.categoryId === Number(id) && t.date >= Number(q.s || 0) && t.date <= Number(q.e || 9e15));
  return `<div class="page">${topbar(c ? c.name : 'Kategori', true, '', `${rows.length} transaksi • ${money(rows.reduce((s, t) => s + t.amount, 0))}`)}${groupedTx(rows)}</div>`;
};

// ======================= LAINNYA =======================
ROUTES.more = () => `<div class="page">${topbar('Lainnya')}
  <div class="card mx support" onclick="openDev()"><img src="icons/mascot.jpg"><div class="grow"><b>Suka WalletMe? ❤️</b><div class="t2">Dukung pengembangan & kenali developer-nya, Himang_dg</div><div class="pri-t">s.id/himang</div></div><span class="chev">›</span></div>
  ${section('Kelola keuangan')}
  ${menuRow('🎯', 'Anggaran', 'Batas belanja per kategori tiap periode', "go('budgets')", 'var(--secondary)')}
  ${menuRow('🤝', 'Hutang & Piutang', 'Pinjaman, cicilan, pinjol, bunga & biaya admin', "go('debts')", 'var(--dbt)')}
  ${menuRow('🐷', 'Target Tabungan', 'Dana darurat, liburan, barang impian', "go('goals')", 'var(--inc)')}
  ${menuRow('🔁', 'Transaksi Berulang', 'Gaji, tagihan & langganan otomatis', "go('recurring')", 'var(--trf)')}
  ${menuRow('🏷️', 'Kategori', 'Tambah, ubah ikon, arsip & pulihkan', "go('categories')")}
  ${section('Data')}
  ${menuRow('📄', 'Ekspor Laporan', 'PDF, Excel (.xlsx) & CSV', "go('export')", 'var(--exp)')}
  ${menuRow('💾', 'Cadangkan & Pulihkan', 'File cadangan, pindah HP, dari Android', "go('backup')")}
  ${menuRow('♻️', 'Tong Sampah', 'Pulihkan transaksi yang terhapus', "go('trash')", '#94A3B8')}
  ${section('Aplikasi')}
  ${menuRow('⚙️', 'Pengaturan', 'Tema gelap, PIN, periode', "go('settings')")}
  ${menuRow('❤️', 'Dukung Pengembangan', 'Kenali developer & beri dukungan • s.id/himang', 'openDev()', '#F472B6')}
  ${menuRow('ℹ️', 'Tentang WalletMe', 'Versi PWA 2.0.1 • by Himang_dg', "go('about')")}
</div>`;
function openDev() { window.open(DEV_URL, '_blank', 'noopener'); }

ROUTES.about = () => `<div class="page center">${topbar('Tentang', true)}
  <img src="icons/logo.jpg" class="logo-full"><h1 class="pri-t">WalletMe</h1><div class="t2">Versi PWA 2.0.1 (iPhone)</div><h3>Dibuat oleh Himang_dg</h3>
  <button class="btn full" onclick="openDev()">❤️ Dukung & kenali developer</button><button class="link" onclick="openDev()">s.id/himang</button>
  <p class="t3">WalletMe gratis & tanpa iklan. Dukunganmu membantu pengembangan fitur berikutnya 🙏</p>
  <div class="card left">${['🔒 Offline — data hanya di perangkat ini, tanpa server, tanpa pelacak', '🌙 Tema gelap, AMOLED, terang & 6 warna aksen', '🧾 Desimal, catatan panjang, undo & tong sampah', '💳 Kartu kredit, PayLater, tabungan terpisah', '📅 Periode gajian custom (mis. tanggal 20)', '🎯 Anggaran per kategori & target tabungan', '🤝 Hutang-piutang dengan bunga & biaya admin', '🔁 Transaksi berulang', '📄 Ekspor PDF, Excel (.xlsx), CSV', '💾 Backup .json — sama dengan WalletMe Android'].map(x => `<div class="t2">${x}</div>`).join('')}</div>
  <p class="t3">© ${new Date().getFullYear()} Himang_dg • himang-dg • s.id/himang</p></div>`;

// ======================= KATEGORI =======================
function catTab(v) { V.catTab = v; rerender(); }
ROUTES.categories = () => {
  const act = D.categories.filter(c => c.type === V.catTab && !c.archived).sort((a, b) => a.sortOrder - b.sortOrder);
  const arch = D.categories.filter(c => c.type === V.catTab && c.archived);
  const row = c => `<div class="row" onclick="catMenu(${c.id})">${badge(c.icon, c.color)}<div class="grow t1">${esc(c.name)}</div><span class="chev">⋯</span></div>`;
  return `<div class="page">${topbar('Kategori', true)}<div class="pad">${segmented('ct', [[CAT.EXPENSE, 'Pengeluaran'], [CAT.INCOME, 'Pemasukan']], V.catTab, 'catTab')}</div>
    <div class="hint">Kategori yang diarsipkan tidak dihapus — transaksi lama tetap utuh & laporan tetap benar.</div>
    ${act.map(row).join('')}${arch.length ? section('Diarsipkan') + arch.map(row).join('') : ''}</div>
    <button class="fab round" onclick="catEdit(0)">＋</button>`;
};
function catMenu(id) {
  const c = byId('categories', id);
  window.__cm = (a) => {
    closeSheet();
    if (a === 'edit') catEdit(id);
    else if (a === 'arch') { c.archived = !c.archived; save(); rerender(); }
    else if (a === 'merge') pickFrom(`Pindahkan transaksi "${c.name}" ke…`, D.categories.filter(x => x.type === c.type && x.id !== id && !x.archived).map(x => ({ v: x.id, title: x.name, icon: x.icon, color: x.color })), to => {
      D.transactions.forEach(t => { if (t.categoryId === id) t.categoryId = to; }); D.budgets = D.budgets.filter(b => b.categoryId !== id); D.categories = D.categories.filter(x => x.id !== id); save(); rerender(); toast('Kategori digabung');
    });
    else if (a === 'del') { if (D.transactions.some(t => t.categoryId === id)) toast('Masih dipakai transaksi. Gunakan Arsipkan atau Gabungkan.'); else { D.categories = D.categories.filter(x => x.id !== id); D.budgets = D.budgets.filter(b => b.categoryId !== id); save(); rerender(); toast('Kategori dihapus'); } }
    else if (a === 'tx') { const p = curPeriod(); go(`categoryTx/${id}?s=${p.start}&e=${p.end}`); }
  };
  sheet(c.name, `${menuRow('✏️', 'Ubah nama, ikon & warna', '', "__cm('edit')")}${menuRow('🧾', 'Lihat transaksi periode ini', '', "__cm('tx')")}${menuRow(c.archived ? '📤' : '🗄️', c.archived ? 'Pulihkan kategori' : 'Arsipkan (sembunyikan)', '', "__cm('arch')")}${menuRow('🔀', 'Gabungkan ke kategori lain', '', "__cm('merge')")}${menuRow('🗑️', 'Hapus (hanya jika belum dipakai)', '', "__cm('del')", 'var(--exp)')}`);
}
function catEdit(id) {
  const c = id ? Object.assign({}, byId('categories', id)) : { id: 0, name: '', type: V.catTab, icon: 'category', color: 0xFF94A3B8, archived: false, sortOrder: 0, createdAt: Date.now() };
  V.catEdit = c;
  window.__catSave = () => {
    c.name = $('#c_name').value.trim(); c.color = colorVal('c_col', c.color); if (!c.name) return;
    if (!c.id) { c.id = nextId('categories'); c.sortOrder = D.categories.filter(x => x.type === c.type).reduce((m2, x) => Math.max(m2, x.sortOrder), 0) + 1; D.categories.push(c); }
    else { const i = D.categories.findIndex(x => x.id === c.id); D.categories[i] = c; }
    save(); closeSheet(); rerender();
  };
  window.__catIcon = () => { const n = $('#c_name').value; c.color = colorVal('c_col', c.color); iconPicker(c.icon, c.color, k => { c.icon = k; c.name = n; reopen(); }); };
  const reopen = () => sheet(c.id ? 'Ubah kategori' : 'Kategori baru', `<div class="flex gap"><button class="plain" onclick="__catIcon()">${badge(c.icon, c.color, 52)}</button><label class="field grow"><span>Nama</span><input id="c_name" maxlength="40" value="${esc(c.name)}"></label></div><div class="t3">Ketuk ikon untuk mengganti</div>${colorRow('c_col', c.color)}<button class="btn full" onclick="__catSave()">Simpan</button>`);
  reopen();
}

// ======================= ANGGARAN =======================
function budNav(d) { V.budOff = d === 0 ? 0 : V.budOff + d; rerender(); }
ROUTES.budgets = () => {
  const p = curPeriod(V.budOff), list = txBetween(p.start, p.end), totalExp = sumExpense(list);
  const spentOf = b => b.categoryId == null ? totalExp : list.filter(t => t.type === TX.EXPENSE && t.categoryId === b.categoryId).reduce((s, t) => s + t.amount, 0);
  const totB = D.budgets.filter(b => b.categoryId != null).reduce((s, b) => s + b.amount, 0);
  const left = Math.max(0, p.days - p.elapsed());
  const items = D.budgets.slice().sort((a, b) => (spentOf(b) / (b.amount || 1)) - (spentOf(a) / (a.amount || 1)));
  return `<div class="page">${topbar('Anggaran', true)}${periodSwitcher(p, V.budOff, 'budNav')}
    <div class="card mx"><div class="t3">Total pengeluaran periode ini</div><div class="amt exp xl">${money(totalExp)}</div>
      ${totB ? bar(totalExp / totB, totalExp > totB ? 'var(--exp)' : 'var(--inc)') + `<div class="t2">Total anggaran kategori ${money(totB)}</div>` : ''}${V.budOff === 0 ? `<div class="t3">Sisa ${left} hari di periode ini</div>` : ''}</div>
    ${items.length ? items.map(b => {
      const c = byId('categories', b.categoryId), s = spentOf(b), r = b.amount ? s / b.amount : 0, l = b.amount - s;
      const col = r >= 1 ? 'var(--exp)' : r >= .8 ? 'var(--dbt)' : 'var(--inc)';
      return `<div class="row col" onclick="budEdit(${b.id})"><div class="flex gap">${badge(c ? c.icon : 'wallet', c ? c.color : 0xFF34D399)}<div class="grow"><div class="t1">${esc(c ? c.name : 'Total semua pengeluaran')}</div><div class="t2 ${l < 0 ? 'exp' : ''}">${l >= 0 ? `Sisa ${money(l)}${V.budOff === 0 && left ? ` • ±${money(l / left)}/hari` : ''}` : `Lebih ${money(-l)} ⚠️`}</div></div><div class="right"><b style="color:${col}">${Math.round(r * 100)}%</b><div class="t3">${compact(s)} / ${compact(b.amount)}</div></div></div>${bar(r, col)}</div>`;
    }).join('') : empty('🎯', 'Belum ada anggaran', 'Contoh: Bensin Rp100.000 per periode. Kamu diberi tanda saat hampir habis.')}
  </div><button class="fab" onclick="budEdit(0)">＋ Anggaran</button>`;
};
function budEdit(id) {
  const b = id ? Object.assign({}, byId('budgets', id)) : { id: 0, categoryId: undefined, amount: 0 };
  const draw = () => {
    const c = b.categoryId != null ? byId('categories', b.categoryId) : null;
    const label = b.categoryId === undefined ? 'Pilih kategori' : c ? c.name : 'Total semua pengeluaran';
    sheet(id ? 'Ubah anggaran' : 'Anggaran baru', `${pickerRow('Kategori', label, badge(c ? c.icon : 'wallet', c ? c.color : 0xFF34D399, 34), '__budCat()')}${amountInput('b_amt', amountFrom(b.amount), 'Batas per periode', false)}<div class="t3">Berlaku otomatis di setiap periode.</div><div class="btns">${id ? `<button class="btn ghost danger-t" onclick="__budDel()">Hapus</button>` : ''}<button class="btn" onclick="__budSave()">Simpan</button></div>`);
  };
  window.__budCat = () => { b.amount = amountParse($('#b_amt').value); pickFrom('Kategori anggaran', [{ v: null, title: 'Total semua pengeluaran', icon: 'wallet', color: 0xFF34D399 }, ...D.categories.filter(c => c.type === CAT.EXPENSE && !c.archived).map(c => ({ v: c.id, title: c.name, icon: c.icon, color: c.color }))], v => { b.categoryId = v; draw(); }); };
  window.__budSave = () => {
    b.amount = amountParse($('#b_amt').value); if (b.categoryId === undefined || b.amount <= 0) { toast('Pilih kategori & isi nominal'); return; }
    D.budgets = D.budgets.filter(x => x.id === b.id || x.categoryId !== b.categoryId);
    if (!b.id) { b.id = nextId('budgets'); D.budgets.push(b); } else { const i = D.budgets.findIndex(x => x.id === b.id); D.budgets[i] = b; }
    save(); closeSheet(); rerender();
  };
  window.__budDel = () => { D.budgets = D.budgets.filter(x => x.id !== id); save(); closeSheet(); rerender(); };
  draw();
}

// ======================= HUTANG & PIUTANG =======================
function debtTab(v) { V.debtTab = v; rerender(); }
ROUTES.debts = () => {
  const all = D.debts.map(d => ({ d, s: debtStats(d) }));
  const th = all.filter(x => x.d.type === DEBT.HUTANG).reduce((a, x) => a + x.s.remaining, 0);
  const tp = all.filter(x => x.d.type === DEBT.PIUTANG).reduce((a, x) => a + x.s.remaining, 0);
  const list = all.filter(x => x.d.type === V.debtTab).sort((a, b) => (a.d.dueDate || 9e15) - (b.d.dueDate || 9e15));
  const act = list.filter(x => !x.s.isPaid), paid = list.filter(x => x.s.isPaid);
  return `<div class="page">${topbar('Hutang & Piutang', true)}
    <div class="pills">${pill('Saya berhutang', money(th), 'exp')}${pill('Orang berhutang ke saya', money(tp), 'inc')}</div>
    <div class="pad">${segmented('dt', [[DEBT.HUTANG, 'Hutang saya'], [DEBT.PIUTANG, 'Piutang']], V.debtTab, 'debtTab')}</div>
    ${act.length ? act.map(debtRow).join('') : empty('🤝', V.debtTab === DEBT.HUTANG ? 'Tidak ada hutang aktif' : 'Tidak ada piutang aktif', 'Catat pinjaman, cicilan, pinjol, beserta bunga & biaya admin.')}
    ${paid.length ? `<button class="link pad" onclick="V.showPaid=!V.showPaid; rerender()">${V.showPaid ? '▾' : '▸'} Sudah lunas (${paid.length})</button>${V.showPaid ? paid.map(debtRow).join('') : ''}` : ''}
  </div><button class="fab" onclick="go('debtEdit/new?type=${V.debtTab}')">＋ ${V.debtTab === DEBT.HUTANG ? 'Hutang' : 'Piutang'}</button>`;
};
function debtRow({ d, s }) {
  const col = s.isPaid ? 'var(--inc)' : s.overdue ? 'var(--exp)' : 'var(--dbt)';
  const sub = s.isPaid ? 'Lunas ✓' : d.dueDate == null ? 'Tanpa jatuh tempo' : s.overdue ? 'Terlambat • ' + Dt.short(d.dueDate) : `Jatuh tempo ${Dt.short(d.dueDate)} (${Dt.daysUntil(d.dueDate)} hari)`;
  return `<div class="row col" onclick="go('debt/${d.id}')"><div class="flex gap">${badge('debt', d.type === DEBT.HUTANG ? 0xFFF87171 : 0xFF4ADE80)}<div class="grow"><div class="t1">${esc(d.person)}</div><div class="t2 ${s.overdue ? 'exp' : ''}">${sub}</div></div><div class="right"><b style="color:${col}">${money(s.remaining)}</b><div class="t3">dari ${compact(s.total)}</div></div></div>${bar(s.progress, col, 6)}</div>`;
}
ROUTES.debt = (id) => {
  const d = byId('debts', Number(id)); if (!d) return topbar('Tidak ditemukan', true);
  const s = debtStats(d), h = d.type === DEBT.HUTANG, acc = byId('accounts', d.accountId);
  const line = (l, v) => `<div class="flex"><span class="grow t2">${l}</span><b>${v}</b></div>`;
  return `<div class="page">${topbar(d.person, true, `<button class="icon-btn" onclick="go('debtEdit/${d.id}')">✏️</button><button class="icon-btn" onclick="debtDelete(${d.id})">🗑️</button>`, h ? 'Hutang saya' : 'Piutang')}
    <div class="card mx"><div class="t2">${s.isPaid ? 'LUNAS ✓' : 'Sisa ' + (h ? 'yang harus dibayar' : 'yang belum diterima')}</div><div class="amt xl" style="color:${s.isPaid ? 'var(--inc)' : 'var(--dbt)'}">${money(s.remaining)}</div>
      ${bar(s.progress, s.isPaid ? 'var(--inc)' : 'var(--dbt)')}<div class="t3">${Math.round(s.progress * 100)}% terbayar • ${money(s.paid)} dari ${money(s.total)}</div><hr>
      ${line('Pokok pinjaman', money(d.principal))}${d.interestPercent ? line(`Bunga ${String(d.interestPercent).replace('.', ',')}%`, money(s.interest)) : ''}${d.adminFee ? line('Biaya admin / provisi', money(d.adminFee)) : ''}${s.added ? line('Tambahan pinjaman', money(s.added)) : ''}
      ${line('Tanggal mulai', Dt.short(d.startDate))}${d.dueDate ? line('Jatuh tempo', Dt.short(d.dueDate)) : ''}${acc ? line('Rekening', esc(acc.name)) : ''}${d.note ? `<div class="t2 mt">${esc(d.note)}</div>` : ''}</div>
    <div class="btns pad"><button class="btn" ${s.isPaid ? 'disabled' : ''} onclick="debtPay(${d.id}, 1)">${h ? 'Bayar / cicil' : 'Terima pembayaran'}</button><button class="btn ghost" onclick="debtPay(${d.id}, 2)">${h ? 'Tambah hutang' : 'Tambah pinjaman'}</button></div>
    ${section(`Riwayat pembayaran (${s.payments.length})`)}
    ${s.payments.length ? s.payments.map(p => { const pa = byId('accounts', p.accountId); return `<div class="row" onclick="debtPayDel(${p.id})">${badge(p.kind === PAY.PAY ? 'income' : 'loan', p.kind === PAY.PAY ? 0xFF4ADE80 : 0xFFFBBF24, 38)}<div class="grow"><div class="t1">${p.kind === PAY.PAY ? (h ? 'Pembayaran' : 'Diterima') : 'Tambahan pinjaman'}</div><div class="t2">${Dt.dt(p.date)}${pa ? ' • ' + esc(pa.name) : ''}${p.note ? ' • ' + esc(p.note) : ''}</div></div><b>${money(p.amount)}</b></div>`; }).join('') : '<div class="t2 pad">Belum ada pembayaran.</div>'}
  </div>`;
};
function debtPay(id, kind) {
  const d = byId('debts', id), s = debtStats(d);
  let accId = d.accountId != null ? d.accountId : (activeAccounts()[0] || {}).id;
  const draw = (amt) => {
    const a = byId('accounts', accId);
    sheet(kind === PAY.PAY ? (d.type === DEBT.HUTANG ? 'Bayar hutang' : 'Terima pembayaran') : 'Tambah pinjaman', `${amountInput('p_amt', amt, 'Nominal', false)}${pickerRow('Rekening', a ? a.name : 'Tidak dicatat ke rekening', '', '__payAcc()')}<label class="field"><span>Tanggal</span><input id="p_date" type="date" value="${Dt.toInputDate(Date.now())}"></label><label class="field"><span>Catatan</span><input id="p_note"></label><button class="btn full" onclick="__paySave()">Simpan</button>`);
  };
  window.__payAcc = () => { const amt = $('#p_amt').value; pickFrom('Rekening', [{ v: null, title: 'Tidak dicatat ke rekening', icon: 'security', color: 0xFF94A3B8 }, ...activeAccounts().map(a => ({ v: a.id, title: a.name, icon: a.icon, color: a.color }))], v => { accId = v; draw(amt); }); };
  window.__paySave = () => {
    const amount = amountParse($('#p_amt').value); if (amount <= 0) return;
    const date = Dt.fromInputs($('#p_date').value, Dt.toInputTime(Date.now())), note = $('#p_note').value.trim();
    let txId = null;
    if (accId != null) {
      const label = d.type === DEBT.HUTANG ? (kind === PAY.PAY ? 'Bayar hutang ke ' : 'Tambah hutang dari ') : (kind === PAY.PAY ? 'Terima pelunasan dari ' : 'Tambah pinjaman ke ');
      txId = saveTx(newTx({ type: debtTxType(d.type, kind), amount, accountId: accId, note: label + d.person + (note ? ' • ' + note : ''), date, debtId: d.id }));
    }
    D.debtPayments.push({ id: nextId('debtPayments'), debtId: d.id, kind, amount, date, note, accountId: accId, transactionId: txId });
    save(); closeSheet(); rerender();
  };
  draw(kind === PAY.PAY ? amountFrom(s.remaining) : '');
}
function debtPayDel(pid) {
  const p = byId('debtPayments', pid);
  confirmBox('Hapus pembayaran?', `Pembayaran ${money(p.amount)} dihapus dan saldo rekening dikembalikan.`, 'Hapus', true, () => {
    if (p.transactionId != null) softDelete(p.transactionId); D.debtPayments = D.debtPayments.filter(x => x.id !== pid); save(); rerender();
  });
}
function debtDelete(id) {
  confirmBox('Hapus catatan ini?', 'Catatan hutang & cicilannya dihapus. Transaksi saldo terkait dipindah ke Tong Sampah.', 'Hapus', true, () => {
    D.transactions.forEach(t => { if (t.debtId === id && t.deletedAt == null) t.deletedAt = Date.now(); });
    D.debtPayments = D.debtPayments.filter(p => p.debtId !== id); D.debts = D.debts.filter(d => d.id !== id); save(); history.back();
  });
}
ROUTES.debtEdit = (id, q) => {
  const isNew = id === 'new';
  if (V.debtKey !== location.hash) {
    V.debtKey = location.hash;
    const d = isNew ? null : byId('debts', Number(id));
    V.debt = d ? Object.assign({}, d) : { id: 0, type: Number(q.type) || DEBT.HUTANG, person: '', principal: 0, interestPercent: 0, adminFee: 0, note: '', startDate: Date.now(), dueDate: null, accountId: (activeAccounts()[0] || {}).id ?? null, transactionId: null, createdAt: Date.now() };
  }
  const d = V.debt, a = byId('accounts', d.accountId), h = d.type === DEBT.HUTANG;
  return `<div class="page form">${topbar(isNew ? 'Catatan Baru' : 'Ubah Catatan', true)}
    ${segmented('dty', [[DEBT.HUTANG, 'Saya meminjam'], [DEBT.PIUTANG, 'Saya meminjamkan']], d.type, 'debtSetType')}
    <label class="field"><span>${h ? 'Pemberi pinjaman (orang / bank / pinjol)' : 'Nama peminjam'}</span><input id="d_person" maxlength="50" value="${esc(d.person)}"></label>
    ${amountInput('d_amt', amountFrom(d.principal), 'Pokok pinjaman')}
    <div class="flex gap"><label class="field" style="width:40%"><span>Bunga total %</span><input id="d_int" inputmode="decimal" value="${d.interestPercent ? String(d.interestPercent).replace('.', ',') : ''}"></label><div class="grow">${amountInput('d_admin', amountFrom(d.adminFee), 'Biaya admin', false)}</div></div>
    ${pickerRow(h ? 'Uang pinjaman masuk ke' : 'Uang dipinjamkan dari', a ? a.name : 'Tidak dicatat ke rekening', '', 'debtPickAcc()')}
    <div class="flex gap"><label class="field grow"><span>Tanggal pinjam</span><input id="d_start" type="date" value="${Dt.toInputDate(d.startDate)}"></label><label class="field grow"><span>Jatuh tempo (opsional)</span><input id="d_due" type="date" value="${d.dueDate ? Dt.toInputDate(d.dueDate) : ''}"></label></div>
    <label class="field"><span>Catatan</span><textarea id="d_note" rows="2">${esc(d.note)}</textarea></label>
    <div id="f_err" class="err"></div><div class="btns sticky"><button class="btn" onclick="debtSave()">Simpan</button></div></div>`;
};
function debtSync() {
  const d = V.debt; d.person = $('#d_person').value; d.principal = amountParse($('#d_amt').value);
  d.interestPercent = parseFloat(($('#d_int').value || '0').replace(',', '.')) || 0; d.adminFee = amountParse($('#d_admin').value);
  d.startDate = Dt.fromInputs($('#d_start').value, '12:00'); d.dueDate = $('#d_due').value ? Dt.fromInputs($('#d_due').value, '12:00') : null; d.note = $('#d_note').value;
}
function debtSetType(v) { debtSync(); V.debt.type = v; rerender(); }
function debtPickAcc() { debtSync(); pickFrom('Rekening', [{ v: null, title: 'Tidak dicatat ke rekening', sub: 'Saldo rekening tidak berubah', icon: 'security', color: 0xFF94A3B8 }, ...activeAccounts().map(a => ({ v: a.id, title: a.name, icon: a.icon, color: a.color }))], v => { V.debt.accountId = v; rerender(); }); }
function debtSave() {
  debtSync(); const d = V.debt;
  if (!d.person.trim()) { $('#f_err').textContent = 'Nama wajib diisi'; return; }
  if (d.principal <= 0) { $('#f_err').textContent = 'Nominal pokok harus lebih dari 0'; return; }
  d.person = d.person.trim(); d.note = d.note.trim();
  if (!d.id) { d.id = nextId('debts'); D.debts.push(d); } else { const i = D.debts.findIndex(x => x.id === d.id); D.debts[i] = d; }
  const note = (d.type === DEBT.HUTANG ? 'Pinjaman dari ' : 'Pinjaman ke ') + d.person;
  const type = d.type === DEBT.HUTANG ? TX.DEBT_IN : TX.DEBT_OUT;
  const ex = d.transactionId != null ? byId('transactions', d.transactionId) : null;
  if (d.accountId != null) {
    if (ex) Object.assign(ex, { type, amount: d.principal, accountId: d.accountId, date: d.startDate, note, deletedAt: null });
    else d.transactionId = saveTx(newTx({ type, amount: d.principal, accountId: d.accountId, note, date: d.startDate, debtId: d.id }));
  } else if (ex) { ex.deletedAt = Date.now(); d.transactionId = null; }
  save(); V.debtKey = null; history.back();
}

// ======================= TARGET TABUNGAN =======================
ROUTES.goals = () => {
  const bal = balances();
  const prog = g => g.accountId != null && byId('accounts', g.accountId) ? bal[g.accountId] : g.saved;
  const gs = D.goals.filter(g => !g.archived).sort((a, b) => b.createdAt - a.createdAt);
  return `<div class="page">${topbar('Target Tabungan', true)}
    ${gs.length ? gs.map(g => {
      const s = prog(g), r = g.target ? Math.max(0, Math.min(1, s / g.target)) : 0;
      let sub = `${money(s)} dari ${money(g.target)}`;
      if (g.deadline) { const n = Dt.daysUntil(g.deadline), left = Math.max(0, g.target - s); if (n > 0 && left > 0) sub += ` • nabung ${compact(left / Math.max(1, n / 30))}/bln`; }
      return `<div class="card mx" onclick="goalEdit(${g.id})"><div class="flex gap">${badge(g.icon, g.color, 46)}<div class="grow"><b>${esc(g.name)}</b><div class="t2">${sub}</div></div><b style="color:${hex(g.color)}">${Math.round(r * 100)}%</b></div>${bar(r, hex(g.color), 10)}
        <div class="flex mt"><span class="grow t3">${g.deadline ? 'Target: ' + Dt.short(g.deadline) : ''}${g.accountId ? ' • Terhubung: ' + esc((byId('accounts', g.accountId) || {}).name || '-') : ''}</span>${r >= 1 ? '<b class="inc">Tercapai 🎉</b>' : `<button class="btn sm" onclick="event.stopPropagation(); goalDeposit(${g.id})">Setor</button>`}</div></div>`;
    }).join('') : empty('🐷', 'Belum ada target', 'Contoh: Dana darurat, HP baru, liburan. Hubungkan ke rekening Tabungan agar progres otomatis.')}
  </div><button class="fab" onclick="goalEdit(0)">＋ Target</button>`;
};
function goalEdit(id) {
  const g = id ? Object.assign({}, byId('goals', id)) : { id: 0, name: '', target: 0, icon: 'savings', color: 0xFF34D399, deadline: null, accountId: null, saved: 0, archived: false, createdAt: Date.now() };
  const sync = () => { g.name = $('#g_name').value; g.target = amountParse($('#g_t').value); g.color = colorVal('g_col', g.color); g.deadline = $('#g_dl').value ? Dt.fromInputs($('#g_dl').value, '12:00') : null; };
  const draw = () => {
    const a = byId('accounts', g.accountId);
    sheet(id ? 'Ubah target' : 'Target baru', `<div class="flex gap"><button class="plain" onclick="__gIcon()">${badge(g.icon, g.color, 50)}</button><label class="field grow"><span>Nama target</span><input id="g_name" maxlength="40" value="${esc(g.name)}"></label></div>${colorRow('g_col', g.color)}${amountInput('g_t', amountFrom(g.target), 'Target dana', false)}<label class="field"><span>Tenggat (opsional)</span><input id="g_dl" type="date" value="${g.deadline ? Dt.toInputDate(g.deadline) : ''}"></label>${pickerRow('Hubungkan ke rekening', a ? a.name : 'Tidak (catat setoran manual)', '', '__gAcc()')}<div class="btns">${id ? `<button class="btn ghost danger-t" onclick="__gDel()">Hapus</button>` : ''}<button class="btn" onclick="__gSave()">Simpan</button></div>`);
  };
  window.__gIcon = () => { sync(); iconPicker(g.icon, g.color, k => { g.icon = k; draw(); }); };
  window.__gAcc = () => { sync(); pickFrom('Rekening tabungan', [{ v: null, title: 'Tidak dihubungkan', icon: 'security', color: 0xFF94A3B8 }, ...activeAccounts().map(a => ({ v: a.id, title: a.name, icon: a.icon, color: a.color }))], v => { g.accountId = v; draw(); }); };
  window.__gSave = () => { sync(); if (!g.name.trim() || g.target <= 0) { toast('Isi nama & target'); return; } g.name = g.name.trim(); if (!g.id) { g.id = nextId('goals'); D.goals.push(g); } else { D.goals[D.goals.findIndex(x => x.id === g.id)] = g; } save(); closeSheet(); rerender(); };
  window.__gDel = () => { D.goals = D.goals.filter(x => x.id !== id); save(); closeSheet(); rerender(); };
  draw();
}
function goalDeposit(id) {
  const g = byId('goals', id); let from = (activeAccounts().find(a => a.id !== g.accountId) || {}).id;
  const draw = (amt) => {
    const f = byId('accounts', from);
    sheet(`Setor ke "${g.name}"`, `${amountInput('dp_amt', amt || '', 'Nominal', false)}${g.accountId != null ? pickerRow('Ambil dari rekening', f ? f.name : 'Pilih', '', '__dpFrom()') + '<div class="t3">Dicatat sebagai transfer ke rekening tabungan yang terhubung.</div>' : '<label class="switch"><span class="grow">Tarik dana (kurangi)</span><input type="checkbox" id="dp_w"></label>'}<button class="btn full" onclick="__dpSave()">Simpan</button>`);
  };
  window.__dpFrom = () => { const a = $('#dp_amt').value; pickFrom('Ambil dari', activeAccounts().filter(x => x.id !== g.accountId).map(x => ({ v: x.id, title: x.name, icon: x.icon, color: x.color })), v => { from = v; draw(a); }); };
  window.__dpSave = () => {
    const v = amountParse($('#dp_amt').value); if (v <= 0) return;
    if (g.accountId != null && from != null) saveTx(newTx({ type: TX.TRANSFER, amount: v, accountId: from, toAccountId: g.accountId, note: 'Setor target: ' + g.name }));
    else { const w = $('#dp_w'); g.saved = Math.max(0, (g.saved || 0) + (w && w.checked ? -v : v)); save(); }
    closeSheet(); rerender();
  };
  draw();
}

// ======================= TRANSAKSI BERULANG =======================
ROUTES.recurring = () => `<div class="page">${topbar('Transaksi Berulang', true)}
  <div class="hint">Gaji, listrik, langganan, cicilan — dicatat otomatis setiap kali aplikasi dibuka setelah jadwalnya lewat.</div>
  ${D.recurring.length ? D.recurring.slice().sort((a, b) => (b.active - a.active) || a.nextDate - b.nextDate).map(r => {
    const c = byId('categories', r.categoryId), a = byId('accounts', r.accountId);
    return `<div class="row" onclick="go('recurringEdit/${r.id}')">${r.type === TX.TRANSFER ? badge('transfer', 0xFF60A5FA) : badge(c ? c.icon : 'repeat', c ? c.color : 0xFF60A5FA)}<div class="grow"><div class="t1">${esc(r.note || (c ? c.name : 'Transfer'))}</div><div class="t2">${FREQ_LABEL[r.freq]} • ${esc(a ? a.name : '-')} • ${r.active ? 'berikutnya ' + Dt.short(r.nextDate) : 'nonaktif'}</div></div><div class="amt ${txColorClass(r.type)}">${money(r.amount)}</div></div>`;
  }).join('') : empty('🔁', 'Belum ada jadwal')}
</div><button class="fab round" onclick="go('recurringEdit/new')">＋</button>`;
ROUTES.recurringEdit = (id) => {
  const isNew = id === 'new';
  if (V.recKey !== location.hash) {
    V.recKey = location.hash;
    const r = isNew ? null : byId('recurring', Number(id));
    V.rec = r ? Object.assign({}, r) : { id: 0, type: TX.EXPENSE, amount: 0, fee: 0, accountId: (activeAccounts()[0] || {}).id, toAccountId: null, categoryId: null, note: '', freq: FREQ.MONTHLY, nextDate: Date.now() + DAY, endDate: null, active: true, createdAt: Date.now() };
  }
  const r = V.rec, c = byId('categories', r.categoryId), a = byId('accounts', r.accountId), b = byId('accounts', r.toAccountId);
  return `<div class="page form">${topbar(isNew ? 'Jadwal Baru' : 'Ubah Jadwal', true, isNew ? '' : `<button class="icon-btn" onclick="recDelete()">🗑️</button>`)}
    ${segmented('rt', [[TX.EXPENSE, 'Pengeluaran'], [TX.INCOME, 'Pemasukan'], [TX.TRANSFER, 'Transfer']], r.type, 'recSetType')}
    <div class="col-${txColorClass(r.type)}">${amountInput('r_amt', amountFrom(r.amount), 'Nominal')}</div>
    ${r.type !== TX.TRANSFER ? pickerRow('Kategori', c ? c.name : 'Pilih kategori', badge(c ? c.icon : 'category', c ? c.color : null, 34), 'recPick("cat")') : ''}
    ${pickerRow(r.type === TX.TRANSFER ? 'Dari rekening' : 'Rekening', a ? a.name : 'Pilih', '', 'recPick("acc")')}
    ${r.type === TX.TRANSFER ? pickerRow('Ke rekening', b ? b.name : 'Pilih', '', 'recPick("to")') : ''}
    <div class="t3">Frekuensi</div><div class="chips">${[1, 2, 3, 4].map(f => `<button class="chip ${r.freq === f ? 'on' : ''}" onclick="recSync(); V.rec.freq=${f}; rerender()">${FREQ_LABEL[f]}</button>`).join('')}</div>
    <div class="flex gap"><label class="field grow"><span>Jadwal berikutnya</span><input id="r_date" type="date" value="${Dt.toInputDate(r.nextDate)}"></label><label class="field" style="width:120px"><span>Jam</span><input id="r_time" type="time" value="${Dt.toInputTime(r.nextDate)}"></label></div>
    <label class="field"><span>Nama / catatan (mis. Listrik PLN)</span><input id="r_note" value="${esc(r.note)}"></label>
    <label class="switch"><span class="grow">Aktif</span><input type="checkbox" id="r_act" ${r.active ? 'checked' : ''}></label>
    <div id="f_err" class="err"></div><div class="btns sticky"><button class="btn" onclick="recSave()">Simpan jadwal</button></div></div>`;
};
function recSync() { const r = V.rec; r.amount = amountParse($('#r_amt').value); r.nextDate = Dt.fromInputs($('#r_date').value, $('#r_time').value); r.note = $('#r_note').value; r.active = $('#r_act').checked; }
function recSetType(v) { recSync(); V.rec.type = v; V.rec.categoryId = null; rerender(); }
function recPick(w) {
  recSync(); const r = V.rec;
  if (w === 'cat') { const t = r.type === TX.INCOME ? CAT.INCOME : CAT.EXPENSE; pickFrom('Kategori', D.categories.filter(c => c.type === t && !c.archived).map(c => ({ v: c.id, title: c.name, icon: c.icon, color: c.color, sel: c.id === r.categoryId })), v => { r.categoryId = v; rerender(); }); }
  else pickFrom('Rekening', activeAccounts().map(a => ({ v: a.id, title: a.name, icon: a.icon, color: a.color })), v => { if (w === 'to') r.toAccountId = v; else r.accountId = v; rerender(); });
}
function recSave() {
  recSync(); const r = V.rec;
  const err = r.amount <= 0 ? 'Nominal harus lebih dari 0' : !r.accountId ? 'Pilih rekening' : r.type === TX.TRANSFER ? (!r.toAccountId || r.toAccountId === r.accountId ? 'Pilih rekening tujuan yang berbeda' : '') : (!r.categoryId ? 'Pilih kategori' : '');
  if (err) { $('#f_err').textContent = err; return; }
  if (r.type === TX.TRANSFER) r.categoryId = null; else r.toAccountId = null;
  r.note = r.note.trim();
  if (!r.id) { r.id = nextId('recurring'); D.recurring.push(r); } else { D.recurring[D.recurring.findIndex(x => x.id === r.id)] = r; }
  save(); const n = processRecurring(); V.recKey = null; history.back(); if (n) setTimeout(() => toast(`${n} transaksi jatuh tempo dicatat`), 200);
}
function recDelete() { confirmBox('Hapus jadwal?', 'Transaksi yang sudah tercatat tidak ikut terhapus.', 'Hapus', true, () => { D.recurring = D.recurring.filter(x => x.id !== V.rec.id); save(); V.recKey = null; history.back(); }); }

// ======================= TONG SAMPAH =======================
ROUTES.trash = () => {
  const rows = D.transactions.filter(t => t.deletedAt != null).sort((a, b) => b.deletedAt - a.deletedAt);
  return `<div class="page">${topbar('Tong Sampah', true, rows.length ? `<button class="link danger-t" onclick="confirmBox('Kosongkan tong sampah?', '${rows.length} transaksi dihapus permanen.', 'Kosongkan', true, ()=>{ D.transactions = D.transactions.filter(t=>t.deletedAt==null); save(); rerender(); })">Kosongkan</button>` : '', 'Dihapus otomatis setelah 30 hari')}
    ${rows.length ? rows.map(t => `${txRow(t, { showDate: true, noClick: true })}<div class="flex pad-x"><span class="grow t3">Dihapus ${Dt.dt(t.deletedAt)}</span><button class="link danger-t" onclick="purgeTx(${t.id}); rerender()">Hapus permanen</button><button class="btn sm" onclick="restoreTx(${t.id}); rerender(); toast('Dipulihkan ✓')">♻️ Pulihkan</button></div><hr>`).join('') : empty('♻️', 'Tong sampah kosong', 'Transaksi yang dihapus bisa dipulihkan dari sini.')}
  </div>`;
};

// ======================= PENGATURAN =======================
ROUTES.settings = () => `<div class="page">${topbar('Pengaturan', true)}
  ${section('Profil')}${menuRow('👤', 'Nama panggilan', SET.userName || 'Belum diisi', 'setName()')}
  ${section('Tampilan')}<div class="pad">${segmented('th', [['dark', 'Gelap'], ['amoled', 'AMOLED'], ['light', 'Terang'], ['system', 'Sistem']], SET.theme, 'setTheme')}</div>
  <div class="t3 pad-x">Warna aksen</div><div class="colors pad">${ACCENTS.map((a, i) => `<button class="dot lg ${SET.accent === i ? 'on' : ''}" style="background:${a[1]}" onclick="setSetting('accent', ${i}); applyTheme(); rerender()"></button>`).join('')}</div>
  <label class="switch pad-x"><span class="grow"><b>Sembunyikan nominal saldo</b><div class="t2">Ketuk ikon mata di beranda untuk menampilkan</div></span><input type="checkbox" ${SET.hideBalance ? 'checked' : ''} onchange="setSetting('hideBalance', this.checked)"></label>
  ${section('Pembukuan')}${menuRow('📅', 'Tanggal mulai periode', SET.cycleStartDay === 1 ? 'Tanggal 1 (bulan kalender)' : `Setiap tanggal ${SET.cycleStartDay} s/d ${SET.cycleStartDay - 1} bulan berikutnya`, 'setCycle()')}
  ${section('Keamanan')}
  <label class="switch pad-x"><span class="grow"><b>🔒 Kunci dengan PIN</b><div class="t2">${Pin.enabled() ? `PIN ${SET.pin.len} digit aktif` : 'Lindungi data keuanganmu'}</div></span><input type="checkbox" ${Pin.enabled() ? 'checked' : ''} onchange="this.checked ? pinSetup() : (Pin.disable(), rerender())"></label>
  ${Pin.enabled() ? menuRow('🔑', 'Ganti PIN', '', 'pinSetup()') + menuRow('⏱️', 'Kunci otomatis', { 0: 'Langsung saat keluar', 30: 'Setelah 30 detik', 60: 'Setelah 1 menit', 300: 'Setelah 5 menit' }[SET.lockDelaySec] || '', 'setLockDelay()') : ''}
  ${section('Data')}${menuRow('💾', 'Cadangkan & Pulihkan', SET.lastExportAt ? 'File terakhir: ' + Dt.dt(SET.lastExportAt) : 'Belum pernah menyimpan file', "go('backup')")}
  <div class="hint">Pengingat harian & widget tidak tersedia di versi web iPhone.</div>
</div>`;
function setTheme(v) { setSetting('theme', v); applyTheme(); rerender(); }
function setName() { sheet('Nama panggilan', `<label class="field"><input id="s_name" maxlength="30" value="${esc(SET.userName)}"></label><button class="btn full" onclick="setSetting('userName', $('#s_name').value.trim()); closeSheet(); rerender()">Simpan</button>`); }
function setCycle() {
  sheet('Tanggal mulai periode', `<div class="xl pri-t center" id="cyv">Tanggal ${SET.cycleStartDay}</div><input type="range" min="1" max="28" value="${SET.cycleStartDay}" id="cy" oninput="$('#cyv').textContent='Tanggal '+this.value" class="range"><p class="t2">Cocok untuk yang gajian tanggal tertentu. Beranda, laporan & anggaran dihitung dari tanggal ini.</p><button class="btn full" onclick="setSetting('cycleStartDay', Number($('#cy').value)); closeSheet(); rerender()">Simpan</button>`);
}
function setLockDelay() { pickFrom('Kunci otomatis', [[0, 'Langsung'], [30, '30 detik'], [60, '1 menit'], [300, '5 menit']].map(([v, t]) => ({ v, title: t, sel: SET.lockDelaySec === v })), v => { setSetting('lockDelaySec', v); rerender(); }); }
