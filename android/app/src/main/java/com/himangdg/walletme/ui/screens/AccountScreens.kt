package com.himangdg.walletme.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.himangdg.walletme.data.AccType
import com.himangdg.walletme.data.AccountEntity
import com.himangdg.walletme.data.AccountWithBalance
import com.himangdg.walletme.data.TxType
import com.himangdg.walletme.ui.Routes
import com.himangdg.walletme.ui.components.*
import com.himangdg.walletme.ui.theme.LocalFin
import com.himangdg.walletme.ui.theme.MoneyStyle
import com.himangdg.walletme.util.AmountInput
import com.himangdg.walletme.util.Money
import com.himangdg.walletme.util.Period
import kotlinx.coroutines.launch

@Composable
fun AccountsScreen(nav: NavController) {
    val repo = walletApp().repository
    val accounts by repo.accounts.collectAsState(initial = emptyList())
    val archived by repo.archivedAccounts.collectAsState(initial = emptyList())
    val hide = walletApp().settings.state.collectAsState().value.hideBalance
    var showArchived by rememberSaveable { mutableStateOf(false) }
    val fin = LocalFin.current
    val scope = rememberCoroutineScope()
    fun m(v: Double) = if (hide) Money.hidden() else Money.format(v)

    val available = accounts.filter { it.account.includeInTotal }.sumOf { it.balance }
    val net = accounts.sumOf { it.balance }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AppTopBar("Rekening & Dompet", actions = {
                IconButton(onClick = { nav.navigate(Routes.tx(type = TxType.TRANSFER)) }) { Icon(Icons.Filled.SwapHoriz, "Transfer") }
            })
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { nav.navigate(Routes.accountEdit()) },
                icon = { Icon(Icons.Filled.Add, null) }, text = { Text("Rekening") },
                containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary
            )
        }
    ) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
            item {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SummaryPill("Saldo tersedia", m(available), fin.income, Modifier.weight(1f))
                    SummaryPill("Kekayaan bersih", m(net), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                }
            }
            val groups = accounts.groupBy { it.account.type }
            AccType.all.forEach { type ->
                val list = groups[type] ?: return@forEach
                item(key = "g$type") {
                    Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp)) {
                        Text(AccType.label(type), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                        Text(m(list.sumOf { it.balance }), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                items(list, key = { it.account.id }) { a ->
                    AccountRow(a, hide, onUp = { scope.launch { repo.moveAccount(a.account.id, true) } }) { nav.navigate(Routes.account(a.account.id)) }
                }
            }
            if (accounts.isEmpty()) item { EmptyState(Icons.Filled.AccountBalanceWallet, "Belum ada rekening", "Tambah dompet, bank, e-wallet, kartu kredit atau tabungan.") }
            if (archived.isNotEmpty()) {
                item {
                    TextButton(onClick = { showArchived = !showArchived }, modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                        Icon(if (showArchived) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Diarsipkan (${archived.size})")
                    }
                }
                if (showArchived) items(archived, key = { "a" + it.account.id }) { a ->
                    AccountRow(a, hide, onUp = null) { nav.navigate(Routes.account(a.account.id)) }
                }
            }
        }
    }
}

@Composable
private fun AccountRow(a: AccountWithBalance, hide: Boolean, onUp: (() -> Unit)?, onClick: () -> Unit) {
    val fin = LocalFin.current
    val acc = a.account
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(acc.icon, acc.color, 44.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(acc.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            val sub = buildString {
                append(AccType.label(acc.type))
                if (!acc.includeInTotal) append(" • tidak dihitung di saldo")
                if (acc.archived) append(" • arsip")
            }
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (AccType.isLiability(acc.type) && acc.creditLimit > 0) {
                val used = (-a.balance).coerceAtLeast(0.0)
                Spacer(Modifier.height(4.dp))
                AnimatedBar((used / acc.creditLimit).toFloat(), if (used / acc.creditLimit > 0.8) fin.expense else fin.debt, height = 5.dp)
                Text("Sisa limit ${Money.format(acc.creditLimit - used)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(
            if (hide) "••••" else Money.format(a.balance),
            style = MaterialTheme.typography.titleSmall,
            color = if (a.balance < 0) fin.expense else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun AccountDetailScreen(nav: NavController, id: Long) {
    val app = walletApp()
    val repo = app.repository
    val s by app.settings.state.collectAsState()
    val data by remember(id) { repo.account(id) }.collectAsState(initial = null)
    val rows by remember(id) { repo.rowsByAccount(id) }.collectAsState(initial = emptyList())
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val fin = LocalFin.current
    var correct by remember { mutableStateOf(false) }
    var confirmArchive by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val a = data ?: run {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val acc = a.account
    val period = Period.current(s.cycleStartDay)
    val inPeriod = rows.filter { period.contains(it.tx.date) }
    val inflow = inPeriod.sumOf { r ->
        when {
            r.tx.type == TxType.INCOME || r.tx.type == TxType.DEBT_IN -> r.tx.amount
            r.tx.type == TxType.TRANSFER && r.tx.toAccountId == id -> r.tx.amount
            else -> 0.0
        }
    }
    val outflow = inPeriod.sumOf { r ->
        when {
            r.tx.type == TxType.EXPENSE || r.tx.type == TxType.DEBT_OUT -> r.tx.amount
            r.tx.type == TxType.TRANSFER && r.tx.accountId == id -> r.tx.amount + r.tx.fee
            else -> 0.0
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snack) },
        topBar = {
            AppTopBar(acc.name, onBack = { nav.popBackStack() }, subtitle = AccType.label(acc.type), actions = {
                IconButton(onClick = { nav.navigate(Routes.accountEdit(id)) }) { Icon(Icons.Filled.Edit, "Ubah") }
                IconButton(onClick = { confirmArchive = true }) { Icon(if (acc.archived) Icons.Filled.Unarchive else Icons.Filled.Archive, "Arsip") }
                if (acc.archived) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.DeleteForever, "Hapus", tint = MaterialTheme.colorScheme.error) }
            })
        },
        floatingActionButton = {
            if (!acc.archived) FloatingActionButton(onClick = { nav.navigate(Routes.tx(account = id)) }, containerColor = MaterialTheme.colorScheme.primary) {
                Icon(Icons.Filled.Add, "Catat")
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad)) {
            TxGroupedList(rows, repo, snack, scope, onOpen = { nav.navigate(Routes.tx(id = it)) }, perspectiveAccount = id, header = {
                item {
                    val c = Color(acc.color)
                    Column(
                        Modifier.padding(16.dp).fillMaxWidth().clip(MaterialTheme.shapes.extraLarge)
                            .background(Brush.linearGradient(listOf(c.copy(alpha = 0.55f), c.copy(alpha = 0.18f))))
                            .padding(20.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconBadge(acc.icon, 0xFFFFFFFF, 40.dp)
                            Spacer(Modifier.width(12.dp))
                            Text("Saldo saat ini", color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                            TextButton(onClick = { correct = true }) { Text("Koreksi") }
                        }
                        Text(Money.format(a.balance), style = MoneyStyle)
                        if (AccType.isLiability(acc.type) && acc.creditLimit > 0) {
                            val used = (-a.balance).coerceAtLeast(0.0)
                            Spacer(Modifier.height(8.dp))
                            AnimatedBar((used / acc.creditLimit).toFloat(), fin.expense)
                            Text("Terpakai ${Money.format(used)} dari limit ${Money.format(acc.creditLimit)} • sisa ${Money.format(acc.creditLimit - used)}", style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(8.dp))
                            Button(onClick = { nav.navigate(Routes.tx(type = TxType.TRANSFER)) }) { Text("Bayar tagihan (transfer ke kartu ini)") }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row {
                            SummaryPill("Masuk • periode ini", Money.format(inflow), fin.income, Modifier.weight(1f))
                            Spacer(Modifier.width(8.dp))
                            SummaryPill("Keluar • periode ini", Money.format(outflow), fin.expense, Modifier.weight(1f))
                        }
                        Text("${rows.size} transaksi tercatat • semua riwayat di bawah", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
                    }
                }
                if (rows.isEmpty()) item { EmptyState(Icons.Filled.ReceiptLong, "Belum ada transaksi", "Transaksi di rekening ini akan tampil di sini.") }
            })
        }
    }

    if (correct) {
        var v by remember { mutableStateOf(AmountInput.fromValue(a.balance)) }
        AlertDialog(
            onDismissRequest = { correct = false },
            title = { Text("Koreksi saldo") },
            text = {
                Column {
                    Text("Masukkan saldo sebenarnya. Selisihnya disesuaikan ke saldo awal tanpa mengubah laporan.", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    AmountField(v, { v = it }, label = "Saldo sebenarnya", big = false)
                    if (a.balance < 0 || AccType.isLiability(acc.type)) Text("Untuk tagihan, isi angka negatif dengan tombol minus di bawah.", style = MaterialTheme.typography.labelSmall)
                }
            },
            confirmButton = {
                Row {
                    if (AccType.isLiability(acc.type)) TextButton(onClick = {
                        scope.launch { repo.correctBalance(id, a.balance, -AmountInput.parse(v)) }; correct = false
                    }) { Text("Simpan sebagai tagihan (−)") }
                    TextButton(onClick = { scope.launch { repo.correctBalance(id, a.balance, AmountInput.parse(v)) }; correct = false }) { Text("Simpan") }
                }
            },
            dismissButton = { TextButton(onClick = { correct = false }) { Text("Batal") } }
        )
    }
    if (confirmArchive) ConfirmDialog(
        title = if (acc.archived) "Aktifkan lagi?" else "Arsipkan rekening?",
        text = if (acc.archived) "Rekening akan muncul lagi di daftar." else "Rekening disembunyikan tetapi SEMUA riwayat transaksinya tetap aman. Bisa diaktifkan lagi kapan saja.",
        confirm = if (acc.archived) "Aktifkan" else "Arsipkan",
        onConfirm = { scope.launch { repo.setAccountArchived(id, !acc.archived) } },
        onDismiss = { confirmArchive = false }
    )
    if (confirmDelete) ConfirmDialog(
        title = "Hapus permanen?",
        text = "Rekening dan ${rows.size} transaksinya akan dihapus selamanya. Cadangan otomatis dibuat lebih dulu. Lanjutkan?",
        confirm = "Hapus permanen", danger = true,
        onConfirm = {
            scope.launch {
                com.himangdg.walletme.backup.BackupManager.autoBackup(app, repo, "sebelum_hapus_rekening")
                repo.deleteAccountForever(id)
                nav.popBackStack()
            }
        },
        onDismiss = { confirmDelete = false }
    )
}

@Composable
fun AccountEditScreen(nav: NavController, id: Long) {
    val repo = walletApp().repository
    val scope = rememberCoroutineScope()
    var loaded by rememberSaveable { mutableStateOf(id == 0L) }
    var base by remember { mutableStateOf<AccountEntity?>(null) }
    var name by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf(AccType.CASH) }
    var icon by rememberSaveable { mutableStateOf("wallet") }
    var color by rememberSaveable { mutableLongStateOf(0xFF34D399) }
    var initial by rememberSaveable { mutableStateOf("") }
    var initialNegative by rememberSaveable { mutableStateOf(false) }
    var limit by rememberSaveable { mutableStateOf("") }
    var include by rememberSaveable { mutableStateOf(true) }
    var note by rememberSaveable { mutableStateOf("") }
    var iconDialog by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(id) {
        val a = if (id != 0L) repo.getAccount(id) else null
        base = a
        if (a != null && !loaded) {
            name = a.name; type = a.type; icon = a.icon; color = a.color
            initial = AmountInput.fromValue(a.initialBalance); initialNegative = a.initialBalance < 0
            limit = AmountInput.fromValue(a.creditLimit); include = a.includeInTotal; note = a.note
            loaded = true
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { AppTopBar(if (id == 0L) "Rekening Baru" else "Ubah Rekening", onBack = { nav.popBackStack() }) },
        bottomBar = {
            Button(
                onClick = {
                    if (name.isBlank()) { err = "Nama rekening wajib diisi"; return@Button }
                    val init = AmountInput.parse(initial).let { if (initialNegative) -it else it }
                    val e = (base ?: AccountEntity(name = name)).copy(
                        name = name.trim(), type = type, icon = icon, color = color, initialBalance = init,
                        creditLimit = AmountInput.parse(limit), includeInTotal = include, note = note
                    )
                    scope.launch { repo.saveAccount(e); nav.popBackStack() }
                },
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(16.dp).height(52.dp)
            ) { Text("Simpan") }
        }
    ) { pad ->
        Column(
            Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.clip(MaterialTheme.shapes.medium).clickable { iconDialog = true }) { IconBadge(icon, color, 56.dp) }
                Spacer(Modifier.width(12.dp))
                OutlinedTextField(name, { name = it.take(40) }, label = { Text("Nama (mis. BCA, GoPay, Dompet)") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            Text("Jenis", style = MaterialTheme.typography.labelLarge)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AccType.all.forEach { t ->
                    FilterChip(selected = type == t, onClick = {
                        type = t
                        if (id == 0L) { icon = AccType.defaultIcon(t); include = AccType.defaultIncluded(t); initialNegative = AccType.isLiability(t) }
                    }, label = { Text(AccType.label(t)) })
                }
            }
            Text("Warna", style = MaterialTheme.typography.labelLarge)
            ColorPickerRow(color) { color = it }
            AmountField(initial, { initial = it }, label = if (AccType.isLiability(type)) "Tagihan awal" else "Saldo awal", big = false)
            if (AccType.isLiability(type) || initialNegative) {
                LabeledSwitch("Saldo awal berupa tagihan / minus", "Aktifkan bila kartu sudah punya tagihan berjalan", initialNegative, { initialNegative = it })
            }
            if (AccType.isLiability(type)) AmountField(limit, { limit = it }, label = "Limit kartu / PayLater", big = false)
            AppCard(Modifier.fillMaxWidth()) {
                LabeledSwitch(
                    "Hitung di \"Saldo tersedia\"",
                    "Matikan untuk tabungan, dana darurat, investasi atau kartu kredit supaya saldo harian tidak terlihat besar",
                    include, { include = it }, Icons.Filled.Calculate
                )
            }
            OutlinedTextField(note, { note = it }, label = { Text("Catatan (no. rekening, dll.)") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
            err?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Spacer(Modifier.height(24.dp))
        }
    }
    if (iconDialog) IconPickerDialog(icon, color, { icon = it }, { iconDialog = false })
}
