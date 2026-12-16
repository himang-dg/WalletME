package com.himangdg.walletme.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.navigation.NavController
import com.himangdg.walletme.MainActivity
import com.himangdg.walletme.backup.BackupFile
import com.himangdg.walletme.backup.BackupInfo
import com.himangdg.walletme.backup.BackupManager
import com.himangdg.walletme.backup.DompetKuImporter
import com.himangdg.walletme.export.CsvExporter
import com.himangdg.walletme.export.ExportData
import com.himangdg.walletme.export.ExportFiles
import com.himangdg.walletme.export.PdfExporter
import com.himangdg.walletme.export.XlsxExporter
import com.himangdg.walletme.ui.components.*
import com.himangdg.walletme.util.Dates
import com.himangdg.walletme.util.Period
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private fun shareFile(context: Context, file: File, mime: String, title: String) {
    val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
    val i = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, title)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(i, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

@Composable
fun BackupScreen(nav: NavController, activity: MainActivity) {
    val app = walletApp()
    val repo = app.repository
    val ctx = LocalContext.current
    val s by app.settings.state.collectAsState()
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<BackupFile?>(null) }
    var pendingDompetKu by remember { mutableStateOf<Uri?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    val internal = remember(refresh, s.lastBackupAt) { BackupManager.listInternal(ctx) }
    var confirmFile by remember { mutableStateOf<BackupInfo?>(null) }

    val createDoc = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            busy = true
            val ok = BackupManager.writeTo(ctx, repo, uri)
            busy = false
            Toast.makeText(ctx, if (ok) "Cadangan tersimpan ✓" else "Gagal menyimpan cadangan", Toast.LENGTH_LONG).show()
        }
    }
    val openDoc = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            busy = true
            if (DompetKuImporter.looksLikeSqlite(ctx, uri)) {
                pendingDompetKu = uri
            } else {
                val json = BackupManager.readFrom(ctx, uri)
                val f = json?.let { BackupManager.parse(it) }
                if (f == null) Toast.makeText(ctx, "File bukan cadangan WalletMe yang valid", Toast.LENGTH_LONG).show()
                pending = f
            }
            busy = false
        }
    }
    val pickTree = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            }
            app.settings.update { it.copy(backupTreeUri = uri.toString()) }
            scope.launch { BackupManager.autoBackup(ctx, repo); refresh++ }
            Toast.makeText(ctx, "Folder cadangan diatur", Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background, topBar = { AppTopBar("Cadangkan & Pulihkan", onBack = { nav.popBackStack() }) }) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            AppCard(Modifier.padding(16.dp).fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.VerifiedUser, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Text("Cadangan terakhir", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        if (s.lastBackupAt > 0) Dates.full(s.lastBackupAt) + ", " + Dates.time(s.lastBackupAt) else "Belum pernah dicadangkan",
                        style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold
                    )
                    Text("Tanggal di atas adalah waktu pembuatan cadangan — bukan tanggal transaksi.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            LabeledSwitch("Cadangan otomatis harian", "Disimpan di HP (${s.backupKeep} salinan terakhir) & folder pilihanmu", s.autoBackup, { v -> app.settings.update { it.copy(autoBackup = v) } }, Icons.Filled.Autorenew)
            MenuRow(
                "Folder cadangan otomatis",
                s.backupTreeUri?.let { Uri.parse(it).lastPathSegment?.substringAfterLast(':')?.ifBlank { "Folder terpilih" } ?: "Folder terpilih" }
                    ?: "Belum diatur — pilih folder (mis. Documents/WalletMe) agar aman saat aplikasi dihapus",
                Icons.Filled.Folder
            ) { activity.suppressNextLock(); pickTree.launch(null) }

            SectionTitle("Cadangkan sekarang")
            MenuRow("Simpan file cadangan…", "Pilih lokasi (Penyimpanan, Google Drive, dll.)", Icons.Filled.Save) {
                activity.suppressNextLock(); createDoc.launch("WalletMe_backup_${Dates.fileStamp()}.json")
            }
            MenuRow("Bagikan cadangan", "Kirim ke Google Drive, WhatsApp, Email, Telegram", Icons.Filled.Share) {
                scope.launch {
                    busy = true
                    val f = BackupManager.autoBackup(ctx, repo, "manual")
                    busy = false; refresh++
                    if (f != null) { activity.suppressNextLock(); shareFile(ctx, f, "application/json", "Cadangan WalletMe") }
                }
            }

            SectionTitle("Pulihkan")
            MenuRow("Pulihkan dari file…", "File .json WalletMe, atau database DompetKu (MyWallet.db)", Icons.Filled.Restore) {
                activity.suppressNextLock(); openDoc.launch(arrayOf("*/*"))
            }
            AppCard(Modifier.padding(16.dp).fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("📱 Cara pindah HP", style = MaterialTheme.typography.titleSmall)
                    Text("1. Di HP lama: Bagikan cadangan → simpan ke Google Drive / kirim ke diri sendiri.", style = MaterialTheme.typography.bodySmall)
                    Text("2. Di HP baru: pasang WalletMe → Lainnya → Cadangkan & Pulihkan → Pulihkan dari file.", style = MaterialTheme.typography.bodySmall)
                    Text("3. Periksa tanggal pembuatan cadangan sebelum memulihkan. Data sekarang dicadangkan otomatis dulu.", style = MaterialTheme.typography.bodySmall)
                }
            }

            if (internal.isNotEmpty()) {
                SectionTitle("Cadangan otomatis di HP ini")
                internal.forEach { b ->
                    MenuRow(
                        Dates.full(b.createdAt) + ", " + Dates.time(b.createdAt),
                        "${b.name.substringAfter("backup_").substringBefore('_')} • ${b.size / 1024} KB",
                        Icons.Filled.History
                    ) { confirmFile = b }
                }
            }
        }
    }

    confirmFile?.let { b ->
        LaunchedEffect(b) {
            val f = withContext(Dispatchers.IO) { b.file?.readText()?.let { BackupManager.parse(it) } }
            if (f == null) Toast.makeText(ctx, "File rusak", Toast.LENGTH_SHORT).show()
            pending = f
            confirmFile = null
        }
    }

    pending?.let { f ->
        AlertDialog(
            onDismissRequest = { pending = null },
            icon = { Icon(Icons.Filled.Restore, null) },
            title = { Text("Pulihkan cadangan ini?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Dibuat: ${f.createdAt?.takeIf { it > 0 }?.let { Dates.dateTime(it) } ?: "-"}", fontWeight = FontWeight.Bold)
                    f.device?.let { Text("Perangkat: $it") }
                    Text("${f.accounts?.size ?: 0} rekening • ${f.txCount} transaksi • ${f.debts?.size ?: 0} hutang/piutang")
                    f.transactions?.filter { it.deletedAt == null }?.maxOfOrNull { it.date }?.let { Text("Transaksi terakhir: ${Dates.short(it)}") }
                    Spacer(Modifier.height(8.dp))
                    Text("Data saat ini akan DIGANTI. Cadangan pengaman otomatis dibuat lebih dulu.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    pending = null
                    scope.launch {
                        busy = true
                        val ok = runCatching { BackupManager.restore(ctx, repo, f) }.isSuccess
                        busy = false; refresh++
                        Toast.makeText(ctx, if (ok) "Data berhasil dipulihkan ✓" else "Gagal memulihkan", Toast.LENGTH_LONG).show()
                    }
                }) { Text("Pulihkan") }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("Batal") } }
        )
    }

    pendingDompetKu?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingDompetKu = null },
            icon = { Icon(Icons.Filled.FileDownload, null) },
            title = { Text("Impor dari DompetKu?") },
            text = { Text("File ini terdeteksi sebagai database DompetKu. Rekening, kategori, transaksi, transfer, hutang & cicilan akan dipindahkan ke WalletMe dan MENGGANTI data saat ini (cadangan pengaman dibuat dulu).") },
            confirmButton = {
                TextButton(onClick = {
                    pendingDompetKu = null
                    scope.launch {
                        busy = true
                        val r = runCatching { DompetKuImporter.importDb(ctx, repo, uri) }
                        busy = false; refresh++
                        Toast.makeText(
                            ctx,
                            r.fold({ "Impor selesai: ${it.accounts} rekening, ${it.transactions} transaksi, ${it.debts} hutang" }, { "Gagal impor: ${it.message}" }),
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }) { Text("Impor") }
            },
            dismissButton = { TextButton(onClick = { pendingDompetKu = null }) { Text("Batal") } }
        )
    }
}

// ======================= EKSPOR =======================
@Composable
fun ExportScreen(nav: NavController, activity: MainActivity) {
    val app = walletApp()
    val repo = app.repository
    val ctx = LocalContext.current
    val s by app.settings.state.collectAsState()
    val scope = rememberCoroutineScope()
    var range by rememberSaveable { mutableIntStateOf(0) }
    var format by rememberSaveable { mutableIntStateOf(0) }
    var customStart by rememberSaveable { mutableLongStateOf(Dates.startOfDay(System.currentTimeMillis() - 30 * Dates.DAY)) }
    var customEnd by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }
    var busy by remember { mutableStateOf(false) }

    val cur = Period.current(s.cycleStartDay)
    val (start, end, label) = when (range) {
        0 -> Triple(cur.start, cur.end, cur.label)
        1 -> cur.shift(-1).let { Triple(it.start, it.end, it.label) }
        2 -> {
            val c = java.util.Calendar.getInstance().apply { set(java.util.Calendar.DAY_OF_YEAR, 1) }
            Triple(Dates.startOfDay(c.timeInMillis), System.currentTimeMillis(), "Tahun ${c.get(java.util.Calendar.YEAR)}")
        }
        3 -> Triple(0L, Long.MAX_VALUE / 2, "Semua data")
        else -> Triple(Dates.startOfDay(customStart), Dates.endOfDay(customEnd), "${Dates.short(customStart)} – ${Dates.short(customEnd)}")
    }
    val ext = listOf("pdf", "xlsx", "csv")[format]
    val mime = listOf("application/pdf", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "text/csv")[format]
    val fileName = "WalletMe_${label.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_')}.$ext"

    suspend fun build(out: java.io.OutputStream) = withContext(Dispatchers.IO) {
        val rows = repo.db.transactions().rowsBetween(start, end)
        val d = ExportData(label, label, rows, s.userName)
        when (format) {
            0 -> PdfExporter.write(ctx, d, out)
            1 -> XlsxExporter.write(d, out)
            else -> CsvExporter.write(d, out)
        }
    }

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(mime)) { uri ->
        if (uri != null) scope.launch {
            busy = true
            val ok = runCatching { ctx.contentResolver.openOutputStream(uri)!!.use { build(it) } }.isSuccess
            busy = false
            Toast.makeText(ctx, if (ok) "Laporan tersimpan ✓" else "Gagal menyimpan", Toast.LENGTH_LONG).show()
        }
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background, topBar = { AppTopBar("Ekspor Laporan", onBack = { nav.popBackStack() }) }) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            Text("Rentang waktu", style = MaterialTheme.typography.titleMedium)
            listOf("Periode ini (${cur.label})", "Periode lalu", "Tahun ini", "Semua data", "Pilih tanggal sendiri").forEachIndexed { i, l ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = range == i, onClick = { range = i }); Text(l)
                }
            }
            if (range == 4) {
                DateTimeRow(customStart, { customStart = it }, withTime = false, label = "Dari")
                DateTimeRow(customEnd, { customEnd = it }, withTime = false, label = "Sampai")
            }
            Text("Format", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("PDF" to Icons.Filled.PictureAsPdf, "Excel (.xlsx)" to Icons.Filled.TableChart, "CSV" to Icons.Filled.Description).forEachIndexed { i, (l, ic) ->
                    FilterChip(selected = format == i, onClick = { format = i }, label = { Text(l) }, leadingIcon = { Icon(ic, null, Modifier.size(18.dp)) })
                }
            }
            Text(
                when (format) {
                    0 -> "Laporan rapi siap cetak: ringkasan, grafik per kategori & tabel transaksi."
                    1 -> "Dibuka langsung di Microsoft Excel / Google Sheets / WPS. Ada sheet Transaksi & Ringkasan."
                    else -> "Format teks universal (pemisah titik koma)."
                },
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Button(onClick = { activity.suppressNextLock(); save.launch(fileName) }, modifier = Modifier.fillMaxWidth().height(52.dp), enabled = !busy) {
                Icon(Icons.Filled.Save, null); Spacer(Modifier.width(8.dp)); Text("Simpan ke perangkat / Drive")
            }
            OutlinedButton(onClick = {
                scope.launch {
                    busy = true
                    val f = ExportFiles.cacheFile(ctx, fileName)
                    val ok = runCatching { f.outputStream().use { build(it) } }.isSuccess
                    busy = false
                    if (ok) { activity.suppressNextLock(); shareFile(ctx, f, mime, "Laporan WalletMe") }
                    else Toast.makeText(ctx, "Gagal membuat laporan", Toast.LENGTH_SHORT).show()
                }
            }, modifier = Modifier.fillMaxWidth().height(52.dp), enabled = !busy) {
                Icon(Icons.Filled.Share, null); Spacer(Modifier.width(8.dp)); Text("Bagikan (WhatsApp, Email, Drive)")
            }
        }
    }
}
