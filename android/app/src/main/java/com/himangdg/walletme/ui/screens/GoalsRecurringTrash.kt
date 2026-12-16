package com.himangdg.walletme.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.himangdg.walletme.data.CatType
import com.himangdg.walletme.data.Freq
import com.himangdg.walletme.data.GoalEntity
import com.himangdg.walletme.data.RecurringEntity
import com.himangdg.walletme.data.TxType
import com.himangdg.walletme.ui.Routes
import com.himangdg.walletme.ui.components.*
import com.himangdg.walletme.ui.theme.LocalFin
import com.himangdg.walletme.util.AmountInput
import com.himangdg.walletme.util.Dates
import com.himangdg.walletme.util.Money
import kotlinx.coroutines.launch

// ======================= TARGET TABUNGAN =======================
@Composable
fun GoalsScreen(nav: NavController) {
    val repo = walletApp().repository
    val goals by repo.goals.collectAsState(initial = emptyList())
    val accounts by repo.accounts.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<GoalEntity?>(null) }
    var deposit by remember { mutableStateOf<GoalEntity?>(null) }
    val fin = LocalFin.current
    fun progressOf(g: GoalEntity): Double = g.accountId?.let { id -> accounts.firstOrNull { it.account.id == id }?.balance } ?: g.saved

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { AppTopBar("Target Tabungan", onBack = { nav.popBackStack() }) },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { editing = GoalEntity(name = "", target = 0.0) }, icon = { Icon(Icons.Filled.Add, null) }, text = { Text("Target") },
                containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary)
        }
    ) { pad ->
        LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(bottom = 96.dp)) {
            if (goals.isEmpty()) item { EmptyState(Icons.Filled.Savings, "Belum ada target", "Contoh: Dana darurat, HP baru, liburan, umroh. Hubungkan ke rekening Tabungan agar progres otomatis.") }
            items(goals, key = { it.id }) { g ->
                val saved = progressOf(g)
                val ratio = if (g.target > 0) (saved / g.target).coerceIn(0.0, 1.0) else 0.0
                AppCard(Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth(), onClick = { editing = g }) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconBadge(g.icon, g.color, 46.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(g.name, style = MaterialTheme.typography.titleMedium)
                                val sub = buildString {
                                    append("${Money.format(saved)} dari ${Money.format(g.target)}")
                                    g.deadline?.let { d ->
                                        val days = Dates.daysUntil(d)
                                        val left = (g.target - saved).coerceAtLeast(0.0)
                                        if (days > 0 && left > 0) append(" • nabung ${Money.compact(left / (days / 30.0).coerceAtLeast(1.0))}/bln")
                                    }
                                }
                                Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text("${(ratio * 100).toInt()}%", style = MaterialTheme.typography.titleMedium, color = Color(g.color))
                        }
                        Spacer(Modifier.height(10.dp))
                        AnimatedBar(ratio.toFloat(), Color(g.color), height = 10.dp)
                        Row(Modifier.padding(top = 8.dp)) {
                            g.deadline?.let { Text("Target: ${Dates.short(it)}", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f)) } ?: Spacer(Modifier.weight(1f))
                            if (ratio >= 1.0) Text("Tercapai 🎉", color = fin.income, fontWeight = FontWeight.Bold)
                            else FilledTonalButton(onClick = { deposit = g }) { Text("Setor") }
                        }
                        g.accountId?.let { aid -> Text("Terhubung: ${accounts.firstOrNull { it.account.id == aid }?.account?.name ?: "-"}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }
        }
    }

    editing?.let { g ->
        var name by remember(g) { mutableStateOf(g.name) }
        var target by remember(g) { mutableStateOf(AmountInput.fromValue(g.target)) }
        var icon by remember(g) { mutableStateOf(g.icon) }
        var color by remember(g) { mutableLongStateOf(g.color) }
        var deadline by remember(g) { mutableStateOf(g.deadline) }
        var accId by remember(g) { mutableStateOf(g.accountId) }
        var pickIcon by remember { mutableStateOf(false) }
        var pickDate by remember { mutableStateOf(false) }
        var pickAcc by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(if (g.id == 0L) "Target baru" else "Ubah target") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.clip(MaterialTheme.shapes.medium).clickable { pickIcon = true }) { IconBadge(icon, color, 50.dp) }
                        Spacer(Modifier.width(10.dp))
                        OutlinedTextField(name, { name = it.take(40) }, label = { Text("Nama target") }, singleLine = true)
                    }
                    ColorPickerRow(color) { color = it }
                    AmountField(target, { target = it }, label = "Target dana", big = false)
                    PickerRow("Tenggat", deadline?.let { Dates.full(it) } ?: "Tidak ada") { pickDate = true }
                    PickerRow("Hubungkan ke rekening", accId?.let { id -> accounts.firstOrNull { it.account.id == id }?.account?.name } ?: "Tidak (catat setoran manual)") { pickAcc = true }
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank() && AmountInput.parse(target) > 0, onClick = {
                    scope.launch { repo.saveGoal(g.copy(name = name.trim(), target = AmountInput.parse(target), icon = icon, color = color, deadline = deadline, accountId = accId)) }
                    editing = null
                }) { Text("Simpan") }
            },
            dismissButton = {
                Row {
                    if (g.id != 0L) TextButton(onClick = { scope.launch { repo.deleteGoal(g.id) }; editing = null }) { Text("Hapus", color = MaterialTheme.colorScheme.error) }
                    TextButton(onClick = { editing = null }) { Text("Batal") }
                }
            }
        )
        if (pickIcon) IconPickerDialog(icon, color, { icon = it }, { pickIcon = false })
        if (pickDate) DateOnlyPicker(deadline, { pickDate = false }, { deadline = it })
        if (pickAcc) OptionSheet(
            "Rekening tabungan",
            listOf(SheetOption<Long?>(null, "Tidak dihubungkan", vector = Icons.Filled.Block)) +
                accounts.map { SheetOption<Long?>(it.account.id, it.account.name, Money.format(it.balance), it.account.icon, it.account.color) },
            accId, { accId = it }, { pickAcc = false }
        )
    }

    deposit?.let { g ->
        var amount by remember(g) { mutableStateOf("") }
        var from by remember(g) { mutableStateOf(accounts.firstOrNull { it.account.id != g.accountId }?.account?.id) }
        var pickFrom by remember { mutableStateOf(false) }
        var withdraw by remember(g) { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { deposit = null },
            title = { Text("Setor ke \"${g.name}\"") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AmountField(amount, { amount = it }, big = false)
                    if (g.accountId != null) {
                        PickerRow("Ambil dari rekening", accounts.firstOrNull { it.account.id == from }?.account?.name ?: "Pilih") { pickFrom = true }
                        Text("Akan dicatat sebagai transfer ke rekening tabungan yang terhubung.", style = MaterialTheme.typography.labelSmall)
                    } else {
                        LabeledSwitch("Tarik dana (kurangi)", checked = withdraw, onChange = { withdraw = it })
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = AmountInput.parse(amount) > 0, onClick = {
                    val v = AmountInput.parse(amount)
                    scope.launch { repo.depositGoal(g, if (withdraw) -v else v, from) }
                    deposit = null
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { deposit = null }) { Text("Batal") } }
        )
        if (pickFrom) OptionSheet(
            "Ambil dari", accounts.filter { it.account.id != g.accountId }.map { SheetOption(it.account.id, it.account.name, Money.format(it.balance), it.account.icon, it.account.color) },
            from, { from = it }, { pickFrom = false }
        )
    }
}

// ======================= TRANSAKSI BERULANG =======================
@Composable
fun RecurringScreen(nav: NavController) {
    val repo = walletApp().repository
    val list by repo.recurring.collectAsState(initial = emptyList())
    val accounts by repo.accounts.collectAsState(initial = emptyList())
    val cats by repo.allCategories.collectAsState(initial = emptyList())
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { AppTopBar("Transaksi Berulang", onBack = { nav.popBackStack() }) },
        floatingActionButton = {
            FloatingActionButton(onClick = { nav.navigate(Routes.recurringEdit()) }, containerColor = MaterialTheme.colorScheme.primary) { Icon(Icons.Filled.Add, "Tambah") }
        }
    ) { pad ->
        LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(bottom = 96.dp)) {
            item {
                Text(
                    "Gaji, tagihan listrik, langganan, cicilan — dicatat otomatis sesuai jadwal, walau aplikasi tidak dibuka.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp)
                )
            }
            if (list.isEmpty()) item { EmptyState(Icons.Filled.Repeat, "Belum ada jadwal") }
            items(list, key = { it.id }) { r ->
                val c = cats.firstOrNull { it.id == r.categoryId }
                val a = accounts.firstOrNull { it.account.id == r.accountId }
                Row(Modifier.fillMaxWidth().clickable { nav.navigate(Routes.recurringEdit(r.id)) }.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(c?.icon ?: "repeat", c?.color ?: 0xFF60A5FA, vector = if (r.type == TxType.TRANSFER) Icons.Filled.SwapHoriz else null)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(r.note.ifBlank { c?.name ?: "Transfer" }, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "${Freq.label(r.freq)} • ${a?.account?.name ?: "-"} • " + if (r.active) "berikutnya ${Dates.short(r.nextDate)}" else "nonaktif",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(Money.format(r.amount), color = txColor(r.type), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
fun RecurringEditScreen(nav: NavController, id: Long) {
    val repo = walletApp().repository
    val accounts by repo.accounts.collectAsState(initial = emptyList())
    val cats by repo.categories.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var base by remember { mutableStateOf<RecurringEntity?>(null) }
    var loaded by rememberSaveable { mutableStateOf(id == 0L) }
    var type by rememberSaveable { mutableIntStateOf(TxType.EXPENSE) }
    var amount by rememberSaveable { mutableStateOf("") }
    var accId by rememberSaveable { mutableStateOf<Long?>(null) }
    var toId by rememberSaveable { mutableStateOf<Long?>(null) }
    var catId by rememberSaveable { mutableStateOf<Long?>(null) }
    var note by rememberSaveable { mutableStateOf("") }
    var freq by rememberSaveable { mutableIntStateOf(Freq.MONTHLY) }
    var next by rememberSaveable { mutableLongStateOf(System.currentTimeMillis() + Dates.DAY) }
    var active by rememberSaveable { mutableStateOf(true) }
    var sheet by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(id) {
        if (id != 0L) {
            val r = repo.getRecurring(id); base = r
            if (r != null && !loaded) {
                type = r.type; amount = AmountInput.fromValue(r.amount); accId = r.accountId; toId = r.toAccountId
                catId = r.categoryId; note = r.note; freq = r.freq; next = r.nextDate; active = r.active; loaded = true
            }
        }
    }
    LaunchedEffect(accounts) { if (accId == null && accounts.isNotEmpty()) accId = accounts.first().account.id }
    val catType = if (type == TxType.INCOME) CatType.INCOME else CatType.EXPENSE
    val c = cats.firstOrNull { it.id == catId }
    val valid = AmountInput.parse(amount) > 0 && accId != null &&
        (if (type == TxType.TRANSFER) toId != null && toId != accId else catId != null)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AppTopBar(if (id == 0L) "Jadwal Baru" else "Ubah Jadwal", onBack = { nav.popBackStack() }, actions = {
                if (id != 0L) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, "Hapus", tint = MaterialTheme.colorScheme.error) }
            })
        },
        bottomBar = {
            Button(enabled = valid, onClick = {
                val r = (base ?: RecurringEntity(type = type, amount = 0.0, accountId = accId!!, nextDate = next)).copy(
                    type = type, amount = AmountInput.parse(amount), accountId = accId!!,
                    toAccountId = if (type == TxType.TRANSFER) toId else null,
                    categoryId = if (type == TxType.TRANSFER) null else catId,
                    note = note.trim(), freq = freq, nextDate = next, active = active
                )
                scope.launch { repo.saveRecurring(r); nav.popBackStack() }
            }, modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(16.dp).height(52.dp)) { Text("Simpan jadwal") }
        }
    ) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TypeChips(listOf(TxType.EXPENSE to "Pengeluaran", TxType.INCOME to "Pemasukan", TxType.TRANSFER to "Transfer"), type) { type = it; catId = null }
            AmountField(amount, { amount = it }, color = txColor(type))
            if (type != TxType.TRANSFER) PickerRow("Kategori", c?.name ?: "Pilih kategori", leading = { IconBadge(c?.icon ?: "category", c?.color ?: 0xFF94A3B8, 34.dp) }) { sheet = "cat" }
            PickerRow(if (type == TxType.TRANSFER) "Dari rekening" else "Rekening", accounts.firstOrNull { it.account.id == accId }?.account?.name ?: "Pilih") { sheet = "acc" }
            if (type == TxType.TRANSFER) PickerRow("Ke rekening", accounts.firstOrNull { it.account.id == toId }?.account?.name ?: "Pilih") { sheet = "to" }
            Text("Frekuensi", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(Freq.DAILY, Freq.WEEKLY, Freq.MONTHLY, Freq.YEARLY).forEach { f -> FilterChip(selected = freq == f, onClick = { freq = f }, label = { Text(Freq.label(f)) }) }
            }
            DateTimeRow(next, { next = it }, label = "Jadwal berikutnya")
            OutlinedTextField(note, { note = it }, label = { Text("Nama / catatan (mis. Listrik PLN)") }, modifier = Modifier.fillMaxWidth())
            LabeledSwitch("Aktif", checked = active, onChange = { active = it })
            Spacer(Modifier.height(24.dp))
        }
    }
    when (sheet) {
        "cat" -> CategoryGridSheet("Kategori", cats.filter { it.type == catType }.map { SheetOption(it.id, it.name, icon = it.icon, color = it.color) }, catId, { catId = it }, { sheet = "" }, { nav.navigate(Routes.CATEGORIES) })
        "acc", "to" -> OptionSheet(
            "Rekening", accounts.map { SheetOption(it.account.id, it.account.name, Money.format(it.balance), it.account.icon, it.account.color) },
            if (sheet == "to") toId else accId, { v -> if (sheet == "to") toId = v else accId = v; Unit }, { sheet = "" }
        )
    }
    if (confirmDelete) ConfirmDialog("Hapus jadwal?", "Transaksi yang sudah tercatat tidak ikut terhapus.", "Hapus", true,
        onConfirm = { scope.launch { repo.deleteRecurring(id); nav.popBackStack() } }, onDismiss = { confirmDelete = false })
}

// ======================= TONG SAMPAH =======================
@Composable
fun TrashScreen(nav: NavController) {
    val repo = walletApp().repository
    val rows by repo.trash.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var confirmEmpty by remember { mutableStateOf(false) }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AppTopBar("Tong Sampah", onBack = { nav.popBackStack() }, subtitle = "Dihapus otomatis setelah 30 hari", actions = {
                if (rows.isNotEmpty()) TextButton(onClick = { confirmEmpty = true }) { Text("Kosongkan", color = MaterialTheme.colorScheme.error) }
            })
        }
    ) { pad ->
        LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(bottom = 32.dp)) {
            if (rows.isEmpty()) item { EmptyState(Icons.Filled.DeleteOutline, "Tong sampah kosong", "Transaksi yang dihapus bisa dipulihkan dari sini (fitur Undo).") }
            items(rows, key = { it.tx.id }) { r ->
                Column {
                    TxItem(r, onClick = {}, showDate = true)
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.End) {
                        Text("Dihapus ${r.tx.deletedAt?.let { Dates.dateTime(it) } ?: ""}", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f).align(Alignment.CenterVertically), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        TextButton(onClick = { scope.launch { repo.purgeTx(r.tx.id) } }) { Text("Hapus permanen", color = MaterialTheme.colorScheme.error) }
                        FilledTonalButton(onClick = { scope.launch { repo.restoreTx(r.tx.id) } }) { Icon(Icons.Filled.Restore, null); Spacer(Modifier.width(6.dp)); Text("Pulihkan") }
                    }
                    HorizontalDivider(Modifier.padding(top = 6.dp))
                }
            }
        }
    }
    if (confirmEmpty) ConfirmDialog("Kosongkan tong sampah?", "${rows.size} transaksi akan dihapus permanen.", "Kosongkan", true,
        onConfirm = { scope.launch { repo.emptyTrash() } }, onDismiss = { confirmEmpty = false })
}
