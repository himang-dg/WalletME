package com.himangdg.walletme.ui.screens

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.himangdg.walletme.BuildConfig
import com.himangdg.walletme.MainActivity
import com.himangdg.walletme.R
import com.himangdg.walletme.backup.Workers
import com.himangdg.walletme.ui.Routes
import com.himangdg.walletme.ui.components.*
import com.himangdg.walletme.ui.theme.Accent
import com.himangdg.walletme.ui.theme.LocalFin
import com.himangdg.walletme.util.Dates
import com.himangdg.walletme.util.DevLinks

@Composable
fun MoreScreen(nav: NavController) {
    val fin = LocalFin.current
    val ctx = LocalContext.current
    Scaffold(containerColor = MaterialTheme.colorScheme.background, topBar = { AppTopBar("Lainnya") }) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState())) {
            SupportCard { DevLinks.open(ctx) }
            SectionTitle("Kelola keuangan")
            MenuRow("Anggaran", "Batas belanja per kategori tiap periode", Icons.Filled.DonutLarge, MaterialTheme.colorScheme.secondary) { nav.navigate(Routes.BUDGETS) }
            MenuRow("Hutang & Piutang", "Pinjaman, cicilan, pinjol, bunga & biaya admin", Icons.Filled.PeopleAlt, fin.debt) { nav.navigate(Routes.DEBTS) }
            MenuRow("Target Tabungan", "Dana darurat, liburan, barang impian", Icons.Filled.Savings, fin.income) { nav.navigate(Routes.GOALS) }
            MenuRow("Transaksi Berulang", "Gaji, tagihan & langganan otomatis", Icons.Filled.Repeat, fin.transfer) { nav.navigate(Routes.RECURRING) }
            MenuRow("Kategori", "Tambah, ubah ikon, arsip & pulihkan", Icons.Filled.Category) { nav.navigate(Routes.CATEGORIES) }
            SectionTitle("Data")
            MenuRow("Ekspor Laporan", "PDF, Excel (.xlsx) & CSV", Icons.Filled.PictureAsPdf, fin.expense) { nav.navigate(Routes.EXPORT) }
            MenuRow("Cadangkan & Pulihkan", "Backup otomatis, pindah HP, impor DompetKu", Icons.Filled.Backup, MaterialTheme.colorScheme.primary) { nav.navigate(Routes.BACKUP) }
            MenuRow("Tong Sampah", "Pulihkan transaksi yang terhapus", Icons.Filled.Restore, MaterialTheme.colorScheme.onSurfaceVariant) { nav.navigate(Routes.TRASH) }
            SectionTitle("Aplikasi")
            MenuRow("Pengaturan", "Tema gelap, PIN, periode, pengingat", Icons.Filled.Settings) { nav.navigate(Routes.SETTINGS) }
            MenuRow("Dukung Pengembangan", "Kenali developer & beri dukungan • ${DevLinks.PROFILE_LABEL}", Icons.Filled.Favorite, Color(0xFFF472B6)) { DevLinks.open(ctx) }
            MenuRow("Tentang WalletMe", "Versi ${BuildConfig.VERSION_NAME} • by Himang_dg", Icons.Filled.Info) { nav.navigate(Routes.ABOUT) }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun SettingsScreen(nav: NavController, activity: MainActivity) {
    val app = walletApp()
    val ctx = LocalContext.current
    val s by app.settings.state.collectAsState()
    val sec = app.security
    var pinOn by remember { mutableStateOf(sec.isPinEnabled) }
    var bio by remember { mutableStateOf(sec.biometricEnabled) }
    var pinDialog by remember { mutableStateOf(false) }
    var nameDialog by remember { mutableStateOf(false) }
    var dayDialog by remember { mutableStateOf(false) }
    var hourDialog by remember { mutableStateOf(false) }
    var lockDialog by remember { mutableStateOf(false) }

    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        app.settings.update { it.copy(reminderEnabled = granted) }
        Workers.scheduleReminder(app, app.settings.value)
        if (!granted) Toast.makeText(ctx, "Izin notifikasi ditolak", Toast.LENGTH_SHORT).show()
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background, topBar = { AppTopBar("Pengaturan", onBack = { nav.popBackStack() }) }) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState())) {
            SectionTitle("Profil")
            MenuRow("Nama panggilan", s.userName.ifBlank { "Belum diisi" }, Icons.Filled.Person) { nameDialog = true }

            SectionTitle("Tampilan")
            Text("Tema", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 16.dp))
            Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("dark" to "Gelap", "amoled" to "AMOLED", "light" to "Terang", "system" to "Sistem").forEach { (k, l) ->
                    FilterChip(selected = s.themeMode == k, onClick = { app.settings.update { it.copy(themeMode = k) } }, label = { Text(l) })
                }
            }
            Text("Warna aksen", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 16.dp))
            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Accent.entries.forEachIndexed { i, a ->
                    Box(
                        Modifier.size(38.dp).clip(CircleShape).background(Color(a.primary))
                            .then(if (s.accent == i) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                            .clickable { app.settings.update { it.copy(accent = i) } },
                        contentAlignment = Alignment.Center
                    ) { if (s.accent == i) Icon(Icons.Filled.Check, null, tint = Color.Black) }
                }
            }
            LabeledSwitch("Sembunyikan nominal saldo", "Ketuk ikon mata di beranda untuk menampilkan", s.hideBalance, { v -> app.settings.update { it.copy(hideBalance = v) } }, Icons.Filled.VisibilityOff)

            SectionTitle("Pembukuan")
            MenuRow(
                "Tanggal mulai periode", if (s.cycleStartDay == 1) "Tanggal 1 (bulan kalender)" else "Setiap tanggal ${s.cycleStartDay} s/d ${s.cycleStartDay - 1} bulan berikutnya",
                Icons.Filled.DateRange
            ) { dayDialog = true }

            SectionTitle("Keamanan")
            LabeledSwitch("Kunci dengan PIN", if (pinOn) "PIN ${sec.pinLength} digit aktif" else "Lindungi data keuanganmu", pinOn, { on ->
                if (on) pinDialog = true else { sec.disablePin(); pinOn = false; bio = false }
            }, Icons.Filled.Lock)
            if (pinOn) {
                MenuRow("Ganti PIN", icon = Icons.Filled.VpnKey) { pinDialog = true }
                if (sec.canUseBiometric(ctx)) LabeledSwitch("Buka dengan sidik jari / wajah", null, bio, { v -> sec.biometricEnabled = v; bio = v }, Icons.Filled.Fingerprint)
                MenuRow("Kunci otomatis", when (s.lockDelaySec) { 0 -> "Langsung saat keluar"; 30 -> "Setelah 30 detik"; 60 -> "Setelah 1 menit"; else -> "Setelah ${s.lockDelaySec / 60} menit" }, Icons.Filled.Timer) { lockDialog = true }
            }

            SectionTitle("Pengingat & widget")
            LabeledSwitch("Pengingat harian", if (s.reminderEnabled) "Setiap jam ${s.reminderHour}:00" else "Ingatkan saya mencatat transaksi", s.reminderEnabled, { on ->
                if (on && Build.VERSION.SDK_INT >= 33 && !Workers.canNotify(ctx)) {
                    activity.suppressNextLock(); notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    app.settings.update { it.copy(reminderEnabled = on) }
                    Workers.scheduleReminder(app, app.settings.value)
                }
            }, Icons.Filled.NotificationsActive)
            if (s.reminderEnabled) MenuRow("Jam pengingat", "${s.reminderHour}:00", Icons.Filled.Schedule) { hourDialog = true }
            LabeledSwitch("Sembunyikan nominal di widget", "Tambahkan widget WalletMe dari layar utama HP", s.widgetHideAmount, { v ->
                app.settings.update { it.copy(widgetHideAmount = v) }; app.repository.onChanged()
            }, Icons.Filled.Widgets)

            SectionTitle("Data")
            MenuRow("Cadangkan & Pulihkan", if (s.lastBackupAt > 0) "Terakhir: ${Dates.dateTime(s.lastBackupAt)}" else "Belum pernah", Icons.Filled.Backup) { nav.navigate(Routes.BACKUP) }
            Spacer(Modifier.height(32.dp))
        }
    }

    if (pinDialog) PinSetupDialog(onDismiss = { pinDialog = false }) { p -> sec.setPin(p); pinOn = true; Toast.makeText(ctx, "PIN disimpan", Toast.LENGTH_SHORT).show() }
    if (nameDialog) {
        var v by remember { mutableStateOf(s.userName) }
        AlertDialog(onDismissRequest = { nameDialog = false }, title = { Text("Nama panggilan") },
            text = { OutlinedTextField(v, { v = it.take(30) }, singleLine = true) },
            confirmButton = { TextButton(onClick = { app.settings.update { it.copy(userName = v.trim()) }; nameDialog = false }) { Text("Simpan") } },
            dismissButton = { TextButton(onClick = { nameDialog = false }) { Text("Batal") } })
    }
    if (dayDialog) {
        var v by remember { mutableFloatStateOf(s.cycleStartDay.toFloat()) }
        AlertDialog(onDismissRequest = { dayDialog = false }, title = { Text("Tanggal mulai periode") },
            text = {
                Column {
                    Text("Tanggal ${v.toInt()}", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                    Slider(value = v, onValueChange = { v = it }, valueRange = 1f..28f, steps = 26)
                    Text("Cocok untuk yang gajian tanggal tertentu. Laporan, anggaran & beranda akan dihitung dari tanggal ini.", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = { app.settings.update { it.copy(cycleStartDay = v.toInt()) }; app.repository.onChanged(); dayDialog = false }) { Text("Simpan") } },
            dismissButton = { TextButton(onClick = { dayDialog = false }) { Text("Batal") } })
    }
    if (hourDialog) OptionSheet("Jam pengingat", (6..23).map { SheetOption(it, "$it:00") }, s.reminderHour, { h ->
        app.settings.update { it.copy(reminderHour = h) }; Workers.scheduleReminder(app, app.settings.value)
    }, { hourDialog = false })
    if (lockDialog) OptionSheet("Kunci otomatis", listOf(0 to "Langsung", 30 to "30 detik", 60 to "1 menit", 300 to "5 menit").map { SheetOption(it.first, it.second) }, s.lockDelaySec, { d ->
        app.settings.update { it.copy(lockDelaySec = d) }
    }, { lockDialog = false })
}

@Composable
fun AboutScreen(nav: NavController) {
    val ctx = LocalContext.current
    Scaffold(containerColor = MaterialTheme.colorScheme.background, topBar = { AppTopBar("Tentang", onBack = { nav.popBackStack() }) }) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(painterResource(R.drawable.logo_full), "Logo WalletMe", Modifier.size(220.dp).clip(MaterialTheme.shapes.extraLarge))
            Spacer(Modifier.height(16.dp))
            Text("WalletMe", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
            Text("Versi ${BuildConfig.VERSION_NAME}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Dibuat oleh Himang_dg", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp))
            Spacer(Modifier.height(16.dp))
            Button(onClick = { DevLinks.open(ctx) }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Icon(Icons.Filled.Favorite, null); Spacer(Modifier.width(8.dp)); Text("Dukung & kenali developer")
            }
            TextButton(onClick = { DevLinks.open(ctx) }) { Text(DevLinks.PROFILE_LABEL) }
            Text(
                "WalletMe gratis & tanpa iklan. Dukunganmu membantu pengembangan fitur berikutnya 🙏",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "🔒 100% offline — tanpa izin internet, tanpa iklan, tanpa pelacak",
                        "🌙 Tema gelap, AMOLED & 6 warna aksen",
                        "🧾 Desimal, catatan panjang, undo & tong sampah",
                        "💳 Kartu kredit, PayLater, tabungan terpisah",
                        "📅 Periode gajian custom (mis. tanggal 20)",
                        "🎯 Anggaran per kategori & target tabungan",
                        "🤝 Hutang-piutang dengan bunga & biaya admin",
                        "🔁 Transaksi berulang otomatis",
                        "📄 Ekspor PDF, Excel (.xlsx), CSV",
                        "💾 Backup otomatis harian + pindah HP + impor DompetKu",
                        "📱 Widget saldo di layar utama"
                    ).forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text("© ${java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)} Himang_dg • himang-dg • ${DevLinks.PROFILE_LABEL}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun SupportCard(onClick: () -> Unit) {
    AppCard(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth(), onClick = onClick) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.logo_mascot), null, Modifier.size(52.dp).clip(CircleShape))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Suka WalletMe? ❤️", style = MaterialTheme.typography.titleMedium)
                Text("Dukung pengembangan & kenali developer-nya, Himang_dg", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(DevLinks.PROFILE_LABEL, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            Icon(Icons.Filled.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
