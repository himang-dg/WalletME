/* WalletMe PWA — cadangan, ekspor, kunci PIN, start aplikasi */
'use strict';

// ---------------- Berbagi / unduh file ----------------
async function shareOrDownload(blob, name, title) {
  const file = new File([blob], name, { type: blob.type });
  try {
    if (navigator.canShare && navigator.canShare({ files: [file] })) {
      await navigator.share({ files: [file], title });
      return true;
    }
  } catch (e) { if (e && e.name === 'AbortError') return false; }
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a'); a.href = url; a.download = name; document.body.appendChild(a); a.click();
  setTimeout(() => { URL.revokeObjectURL(url); a.remove(); }, 2000);
  return true;
}

// ---------------- Cadangan ----------------
ROUTES.backup = () => `<div class="page">${topbar('Cadangkan & Pulihkan', true)}
  <div class="card mx"><b>🛡️ File cadangan terakhir</b><div class="xl">${SET.lastExportAt ? Dt.full(SET.lastExportAt) + ', ' + Dt.time(SET.lastExportAt) : 'Belum pernah'}</div>
    <div class="t2">Data tersimpan di iPhone ini. Simpan file cadangan secara rutin (mis. seminggu sekali) ke <b>Files / iCloud Drive</b> agar aman kalau HP hilang, ganti HP, atau data browser terhapus.</div></div>
  ${section('Cadangkan')}
  ${menuRow('💾', 'Simpan / bagikan file cadangan', 'Ke Files, iCloud Drive, WhatsApp, Email — format .json', 'backupExport()')}
  ${section('Pulihkan')}
  ${menuRow('📥', 'Pulihkan dari file…', 'File .json dari WalletMe iPhone ATAU WalletMe Android', "$('#bk_file').click()")}
  <input type="file" id="bk_file" accept=".json,application/json,text/plain" hidden onchange="backupImport(this.files[0]); this.value=''">
  <div class="card mx"><b>📱 Pindah dari Android ke iPhone</b>
    <div class="t2">1. Di WalletMe Android: Lainnya → Cadangkan & Pulihkan → Bagikan cadangan → kirim ke diri sendiri (WhatsApp/Email/Drive).</div>
    <div class="t2">2. Di iPhone: simpan file .json ke Files → buka menu ini → Pulihkan dari file.</div>
    <div class="t2">3. Data DompetKu lama? Impor dulu di WalletMe Android, lalu ikuti langkah di atas.</div></div>
  ${section('Cadangan otomatis di perangkat ini')}
  <div id="bk_list" class="t2 pad">Memuat…</div>
</div>`;
ROUTES.backup.mount = async () => {
  const list = (await Store.get('backups')) || [];
  const el = $('#bk_list'); if (!el) return;
  window.__bk = list;
  el.outerHTML = list.length ? list.map((b, i) => menuRow('🕘', Dt.full(b.createdAt) + ', ' + Dt.time(b.createdAt), `${b.tag} • ${(b.data.transactions || []).filter(t => t.deletedAt == null).length} transaksi`, `backupConfirm(__bk[${i}].data)`)).join('') : '<div class="t2 pad">Belum ada. Dibuat otomatis tiap hari saat aplikasi dibuka.</div>';
};
async function backupExport() {
  const json = JSON.stringify(snapshot());
  const ok = await shareOrDownload(new Blob([json], { type: 'application/json' }), `WalletMe_backup_${Dt.stamp()}.json`, 'Cadangan WalletMe');
  if (ok) { setSetting('lastExportAt', Date.now()); setSetting('lastBackupAt', Date.now()); rerender(); toast('File cadangan dibuat ✓'); }
}
async function backupImport(file) {
  if (!file) return;
  const text = await file.text();
  if (text.startsWith('SQLite format 3')) { toast('Ini database DompetKu. Impor dulu di WalletMe Android, lalu bagikan file .json-nya.'); return; }
  const f = parseBackup(text);
  if (!f) { toast('File bukan cadangan WalletMe yang valid'); return; }
  backupConfirm(f);
}
function backupConfirm(f) {
  const txs = (f.transactions || []).filter(t => t.deletedAt == null);
  const last = txs.reduce((mx, t) => Math.max(mx, t.date || 0), 0);
  window.__restore = async () => { await restoreBackup(f); applyTheme(); toast('Data berhasil dipulihkan ✓'); goTab('home'); render(); };
  sheet('Pulihkan cadangan ini?', `<div class="card"><b>Dibuat: ${f.createdAt ? Dt.dt(f.createdAt) : '-'}</b>${f.device ? `<div class="t2">Perangkat: ${esc(f.device)}</div>` : ''}
    <div class="t2">${(f.accounts || []).length} rekening • ${txs.length} transaksi • ${(f.debts || []).length} hutang/piutang</div>${last ? `<div class="t2">Transaksi terakhir: ${Dt.short(last)}</div>` : ''}</div>
    <p class="exp t2">Data saat ini akan DIGANTI. Cadangan pengaman otomatis dibuat lebih dulu.</p>
    <div class="btns"><button class="btn ghost" onclick="closeSheet()">Batal</button><button class="btn" onclick="closeSheet(); __restore()">Pulihkan</button></div>`);
}

// ---------------- Ekspor laporan ----------------
const TYPE_LABEL = { 1: 'Pemasukan', 2: 'Pengeluaran', 3: 'Transfer', 4: 'Hutang/Piutang (masuk)', 5: 'Hutang/Piutang (keluar)' };
function signedAmt(t) { return t.type === TX.INCOME || t.type === TX.DEBT_IN || t.type === TX.TRANSFER ? t.amount : -t.amount; }
V.expRange = 0; V.expFmt = 0;
function expRange() {
  const p = curPeriod();
  if (V.expRange === 0) return [p.start, p.end, p.label];
  if (V.expRange === 1) { const q = p.shift(-1); return [q.start, q.end, q.label]; }
  if (V.expRange === 2) { const y = new Date().getFullYear(); return [new Date(y, 0, 1).getTime(), Date.now(), 'Tahun ' + y]; }
  if (V.expRange === 3) return [0, 9e15, 'Semua data'];
  const s = Dt.sod(V.expS || Date.now() - 30 * DAY), e = Dt.eod(V.expE || Date.now());
  return [s, e, Dt.short(s) + ' – ' + Dt.short(e)];
}
ROUTES.export = () => {
  const [, , label] = expRange();
  const ranges = ['Periode ini (' + curPeriod().label + ')', 'Periode lalu', 'Tahun ini', 'Semua data', 'Pilih tanggal sendiri'];
  return `<div class="page form">${topbar('Ekspor Laporan', true)}
    <b>Rentang waktu</b>${ranges.map((r, i) => `<label class="radio"><input type="radio" name="rg" ${V.expRange === i ? 'checked' : ''} onchange="V.expRange=${i}; rerender()"> ${esc(r)}</label>`).join('')}
    ${V.expRange === 4 ? `<div class="flex gap"><label class="field grow"><span>Dari</span><input type="date" value="${Dt.toInputDate(V.expS || Date.now() - 30 * DAY)}" onchange="V.expS=Dt.fromInputs(this.value,'00:00')"></label><label class="field grow"><span>Sampai</span><input type="date" value="${Dt.toInputDate(V.expE || Date.now())}" onchange="V.expE=Dt.fromInputs(this.value,'23:59')"></label></div>` : ''}
    <b>Format</b>${segmented('fmt', [[0, '📄 PDF'], [1, '📊 Excel'], [2, '🧾 CSV']], V.expFmt, 'expSetFmt')}
    <div class="t2">${['Laporan rapi siap cetak. Di layar cetak, pilih Bagikan → Simpan ke Files untuk menyimpan sebagai PDF.', 'File .xlsx asli: dibuka di Excel / Numbers / Google Sheets. Ada sheet Transaksi & Ringkasan.', 'Format teks universal (pemisah titik koma).'][V.expFmt]}</div>
    <div class="t3">Rentang: ${esc(label)}</div>
    <div class="btns sticky"><button class="btn" onclick="doExport()">${V.expFmt === 0 ? 'Buat PDF' : 'Simpan / bagikan'}</button></div></div>`;
};
function expSetFmt(v) { V.expFmt = v; rerender(); }
function expData() {
  const [s, e, label] = expRange();
  const rows = txBetween(s, e).sort((a, b) => a.date - b.date || a.id - b.id);
  const inc = sumIncome(rows), exp = sumExpense(rows);
  const byCat = {};
  rows.filter(t => t.type === TX.EXPENSE).forEach(t => { const c = byId('categories', t.categoryId); const k = c ? c.name : 'Tanpa kategori'; byCat[k] = (byCat[k] || 0) + t.amount; });
  return { label, rows, inc, exp, cats: Object.entries(byCat).sort((a, b) => b[1] - a[1]) };
}
function rowCols(t) {
  const c = byId('categories', t.categoryId), a = byId('accounts', t.accountId), b = byId('accounts', t.toAccountId);
  return [Dt.short(t.date), Dt.time(t.date), TYPE_LABEL[t.type] || '-', c ? c.name : '', a ? a.name : '', b ? b.name : '', signedAmt(t), t.fee || 0, t.note || ''];
}
async function doExport() {
  const d = expData(), base = 'WalletMe_' + d.label.replace(/[^A-Za-z0-9]+/g, '_').replace(/^_|_$/g, '');
  if (V.expFmt === 0) return printReport(d);
  if (V.expFmt === 2) {
    const lines = ['Tanggal;Jam;Jenis;Kategori;Rekening;Ke Rekening;Nominal;Biaya Admin;Catatan'];
    d.rows.forEach(t => lines.push(rowCols(t).map((v, i) => '"' + (i === 6 || i === 7 ? nf.format(v) : String(v)).replace(/"/g, '""').replace(/\n/g, ' ') + '"').join(';')));
    return shareOrDownload(new Blob(['﻿' + lines.join('\r\n')], { type: 'text/csv' }), base + '.csv', 'Laporan WalletMe');
  }
  return shareOrDownload(xlsxBlob(d), base + '.xlsx', 'Laporan WalletMe');
}

// ----- XLSX minimal (ZIP tanpa kompresi) -----
const CRC_T = (() => { const t = new Uint32Array(256); for (let n = 0; n < 256; n++) { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xEDB88320 ^ (c >>> 1) : c >>> 1; t[n] = c >>> 0; } return t; })();
function crc32(b) { let c = 0xFFFFFFFF; for (let i = 0; i < b.length; i++) c = CRC_T[(c ^ b[i]) & 0xFF] ^ (c >>> 8); return (c ^ 0xFFFFFFFF) >>> 0; }
function zipStore(files) {
  const enc = new TextEncoder(), parts = [], central = []; let off = 0;
  files.forEach(([name, text]) => {
    const nb = enc.encode(name), db = enc.encode(text), crc = crc32(db);
    const h = new DataView(new ArrayBuffer(30));
    h.setUint32(0, 0x04034b50, true); h.setUint16(4, 20, true); h.setUint16(6, 0x0800, true); h.setUint16(8, 0, true);
    h.setUint32(14, crc, true); h.setUint32(18, db.length, true); h.setUint32(22, db.length, true); h.setUint16(26, nb.length, true);
    parts.push(new Uint8Array(h.buffer), nb, db);
    const c = new DataView(new ArrayBuffer(46));
    c.setUint32(0, 0x02014b50, true); c.setUint16(4, 20, true); c.setUint16(6, 20, true); c.setUint16(8, 0x0800, true);
    c.setUint32(16, crc, true); c.setUint32(20, db.length, true); c.setUint32(24, db.length, true); c.setUint16(28, nb.length, true); c.setUint32(42, off, true);
    central.push(new Uint8Array(c.buffer), nb);
    off += 30 + nb.length + db.length;
  });
  const csize = central.reduce((s, x) => s + x.length, 0);
  const e = new DataView(new ArrayBuffer(22));
  e.setUint32(0, 0x06054b50, true); e.setUint16(8, files.length, true); e.setUint16(10, files.length, true); e.setUint32(12, csize, true); e.setUint32(16, off, true);
  return new Blob([...parts, ...central, new Uint8Array(e.buffer)], { type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' });
}
function xesc(s) { return String(s).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;').replace(/[\x00-\x08\x0B\x0C\x0E-\x1F]/g, ''); }
function colName(i) { let n = i + 1, s = ''; while (n > 0) { const m2 = (n - 1) % 26; s = String.fromCharCode(65 + m2) + s; n = Math.floor((n - 1) / 26); } return s; }
function sheetXml(rows, widths) {
  let x = '<?xml version="1.0" encoding="UTF-8" standalone="yes"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetViews><sheetView workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews><cols>';
  widths.forEach((w, i) => { x += `<col min="${i + 1}" max="${i + 1}" width="${w}" customWidth="1"/>`; });
  x += '</cols><sheetData>';
  rows.forEach((r, ri) => {
    x += `<row r="${ri + 1}">`;
    r.forEach((c, ci) => {
      const ref = colName(ci) + (ri + 1);
      if (typeof c === 'number') x += `<c r="${ref}" s="2"><v>${c}</v></c>`;
      else { const hd = typeof c === 'object' && c && c.h; x += `<c r="${ref}" t="inlineStr" s="${hd ? 1 : 0}"><is><t xml:space="preserve">${xesc(hd ? c.h : c)}</t></is></c>`; }
    });
    x += '</row>';
  });
  return x + '</sheetData></worksheet>';
}
function xlsxBlob(d) {
  const H = s => ({ h: s });
  const tx = [['Tanggal', 'Jam', 'Jenis', 'Kategori', 'Rekening', 'Ke Rekening', 'Nominal', 'Biaya Admin', 'Catatan'].map(H), ...d.rows.map(rowCols)];
  const sum = [[H('Laporan WalletMe'), H('')], ['Periode', d.label], ['Total Pemasukan', d.inc], ['Total Pengeluaran', d.exp], ['Selisih', d.inc - d.exp], ['', ''], [H('Pengeluaran per Kategori'), H('Total')], ...d.cats];
  const styles = '<?xml version="1.0" encoding="UTF-8" standalone="yes"?><styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><numFmts count="1"><numFmt numFmtId="164" formatCode="#,##0.##"/></numFmts><fonts count="2"><font><sz val="11"/><name val="Calibri"/></font><font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font></fonts><fills count="3"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill><fill><patternFill patternType="solid"><fgColor rgb="FF0F766E"/><bgColor indexed="64"/></patternFill></fill></fills><borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders><cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs><cellXfs count="3"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/><xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/><xf numFmtId="164" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/></cellXfs></styleSheet>';
  return zipStore([
    ['[Content_Types].xml', '<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/><Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/><Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/></Types>'],
    ['_rels/.rels', '<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>'],
    ['xl/workbook.xml', '<?xml version="1.0" encoding="UTF-8" standalone="yes"?><workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets><sheet name="Transaksi" sheetId="1" r:id="rId1"/><sheet name="Ringkasan" sheetId="2" r:id="rId2"/></sheets></workbook>'],
    ['xl/_rels/workbook.xml.rels', '<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/><Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/><Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/></Relationships>'],
    ['xl/styles.xml', styles],
    ['xl/worksheets/sheet1.xml', sheetXml(tx, [14, 7, 14, 22, 18, 18, 16, 12, 40])],
    ['xl/worksheets/sheet2.xml', sheetXml(sum, [30, 22])]
  ]);
}

// ----- PDF lewat cetak -----
function printReport(d) {
  const el = $('#print') || Object.assign(document.createElement('div'), { id: 'print' });
  document.body.appendChild(el);
  const tot = Math.max(1, d.exp);
  el.innerHTML = `<div class="pr-head"><h1>WalletMe — Laporan Keuangan</h1><div>${esc(d.label)} • ${esc(SET.userName || 'Pengguna')} • dibuat ${Dt.dt(Date.now())}</div></div>
    <div class="pr-boxes"><div><small>Pemasukan</small><b class="pi">${money(d.inc)}</b></div><div><small>Pengeluaran</small><b class="pe">${money(d.exp)}</b></div><div><small>Selisih</small><b>${money(d.inc - d.exp)}</b></div></div>
    <h3>Pengeluaran per kategori</h3><table class="pr-cat">${d.cats.map(([k, v]) => `<tr><td>${esc(k)}</td><td class="barc"><i style="width:${(v / tot * 100).toFixed(1)}%"></i></td><td>${(v / tot * 100).toFixed(1).replace('.', ',')}%</td><td class="r">${money(v)}</td></tr>`).join('')}</table>
    <h3>Transaksi</h3><table class="pr-tx"><thead><tr><th>Tanggal</th><th>Kategori</th><th>Rekening</th><th>Catatan</th><th class="r">Nominal</th></tr></thead><tbody>
    ${d.rows.slice().reverse().map(t => { const c = rowCols(t); const v = c[6]; return `<tr><td>${c[0]}</td><td>${esc(t.type === TX.TRANSFER ? 'Transfer' : t.type >= 4 ? 'Hutang/Piutang' : c[3])}</td><td>${esc(t.type === TX.TRANSFER ? c[4] + ' → ' + c[5] : c[4])}</td><td>${esc(c[8])}</td><td class="r ${t.type === TX.INCOME || t.type === TX.DEBT_IN ? 'pi' : t.type === TX.TRANSFER ? '' : 'pe'}">${t.type === TX.TRANSFER ? money(t.amount) : signed(v, v >= 0)}</td></tr>`; }).join('') || '<tr><td colspan="5">Tidak ada transaksi pada periode ini.</td></tr>'}
    </tbody></table><div class="pr-foot">WalletMe by Himang_dg • s.id/himang</div>`;
  setTimeout(() => window.print(), 100);
}

// ---------------- Kunci PIN ----------------
const Lock = {
  locked: false, pin: '', hiddenAt: 0,
  render() {
    const len = SET.pin ? SET.pin.len : 4, left = Pin.lockLeft();
    hideToast(); $('#app').classList.remove('with-nav');
    $('#app').innerHTML = `<div class="lock"><img src="icons/mascot.jpg" class="mascot-lg"><h1 class="pri-t">WalletMe</h1><div class="t2">${SET.userName ? 'Hai ' + esc(SET.userName) + ', masukkan PIN' : 'Masukkan PIN untuk membuka'}</div>
      <div class="dots">${Array.from({ length: len }, (_, i) => `<i class="${i < this.pin.length ? 'on' : ''}"></i>`).join('')}</div><div class="err" id="lk_err">${left ? `Coba lagi dalam ${left} detik` : (this.err || '&nbsp;')}</div>
      ${numpad('Lock.press')}<div class="t3">by Himang_dg</div></div>`;
    if (left) setTimeout(() => this.locked && this.render(), 1000);
  },
  async press(k) {
    if (Pin.lockLeft()) return;
    if (k === 'del') { this.pin = this.pin.slice(0, -1); this.err = ''; return this.render(); }
    if (this.pin.length >= SET.pin.len) return;
    this.pin += k; this.render();
    if (this.pin.length === SET.pin.len) {
      const ok = await Pin.verify(this.pin); this.pin = '';
      if (ok) { this.locked = false; this.err = ''; render(); }
      else { this.err = Pin.lockLeft() ? 'Terlalu banyak percobaan' : 'PIN salah, coba lagi'; this.render(); }
    }
  }
};
function numpad(fn) {
  return `<div class="numpad">${['1', '2', '3', '4', '5', '6', '7', '8', '9', '', '0', 'del'].map(k => k === '' ? '<span></span>' : `<button onclick="${fn}('${k}')">${k === 'del' ? '⌫' : k}</button>`).join('')}</div>`;
}
function pinSetup() {
  let len = 4, first = null, cur = '';
  const draw = (err) => sheet(first == null ? `Buat PIN baru (${len} digit)` : 'Ulangi PIN', `<div class="dots">${Array.from({ length: len }, (_, i) => `<i class="${i < cur.length ? 'on' : ''}"></i>`).join('')}</div><div class="err center">${err || '&nbsp;'}</div>${numpad('__pinKey')}${first == null ? `<button class="link full" onclick="__pinLen()">${len === 4 ? 'Pakai 6 digit' : 'Pakai 4 digit'}</button>` : ''}`);
  window.__pinLen = () => { len = len === 4 ? 6 : 4; cur = ''; draw(); };
  window.__pinKey = async (k) => {
    if (k === 'del') { cur = cur.slice(0, -1); return draw(); }
    if (cur.length < len) cur += k;
    if (cur.length === len) {
      if (first == null) { first = cur; cur = ''; return draw(); }
      if (first === cur) { await Pin.set(cur); closeSheet(); rerender(); toast('PIN disimpan ✓'); return; }
      first = null; cur = ''; return draw('PIN tidak sama, ulangi');
    }
    draw();
  };
  draw();
}
document.addEventListener('visibilitychange', () => {
  if (document.hidden) Lock.hiddenAt = Date.now();
  else if (Pin.enabled() && Lock.hiddenAt && Date.now() - Lock.hiddenAt >= (SET.lockDelaySec || 0) * 1000 && !Lock.locked) { Lock.locked = true; Lock.pin = ''; closeSheet(); Lock.render(); }
});

// ---------------- Start ----------------
async function boot() {
  await loadAll();
  applyTheme();
  matchMedia('(prefers-color-scheme: light)').addEventListener('change', applyTheme);
  processRecurring();
  purgeOldTrash();
  if (Date.now() - (SET.lastBackupAt || 0) > 20 * 3600000 && activeTx().length) internalBackup('auto');
  Lock.locked = Pin.enabled();
  render();
  if ('serviceWorker' in navigator && location.protocol !== 'file:') navigator.serviceWorker.register('sw.js').catch(() => { });
}
boot();
