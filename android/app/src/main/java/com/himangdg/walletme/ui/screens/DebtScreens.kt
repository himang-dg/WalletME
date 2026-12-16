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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.himangdg.walletme.data.DebtEntity
import com.himangdg.walletme.data.DebtPaymentEntity
import com.himangdg.walletme.data.DebtType
import com.himangdg.walletme.data.DebtWithStats
import com.himangdg.walletme.data.PayKind
import com.himangdg.walletme.ui.Routes
import com.himangdg.walletme.ui.components.*
import com.himangdg.walletme.ui.theme.LocalFin
import com.himangdg.walletme.util.AmountInput
import com.himangdg.walletme.util.Dates
import com.himangdg.walletme.util.Money
import kotlinx.coroutines.launch

@Composable
fun DebtsScreen(nav: NavController) {
    val repo = walletApp().repository
    val debts by repo.debts.collectAsState(initial = emptyList())
    var tab by rememberSaveable { mutableIntStateOf(DebtType.HUTANG) }
    var showPaid by rememberSaveable { mutableStateOf(false) }
    val fin = LocalFin.current
    val list = debts.filter { it.debt.type == tab }
    val active = list.filter { !it.isPaid }
    val paid = list.filter { it.isPaid }
    val totalHutang = debts.filter { it.debt.type == DebtType.HUTANG }.sumOf { it.remaining }
    val totalPiutang = debts.filter { it.debt.type == DebtType.PIUTANG }.sumOf { it.remaining }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { AppTopBar("Hutang & Piutang", onBack = { nav.popBackStack() }) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { nav.navigate(Routes.debtEdit(type = tab)) },
                icon = { Icon(Icons.Filled.Add, null) },
                text = { Text(if (tab == DebtType.HUTANG) "Hutang" else "Piutang") },
                containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary
            )
        }
    ) { pad ->
        LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(bottom = 96.dp)) {
            item {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SummaryPill("Saya berhutang", Money.format(totalHutang), fin.expense, Modifier.weight(1f))
                    SummaryPill("Orang berhutang ke saya", Money.format(totalPiutang), fin.income, Modifier.weight(1f))
                }
            }
            item {
                Box(Modifier.padding(16.dp)) {
                    TypeChips(listOf(DebtType.HUTANG to "Hutang saya", DebtType.PIUTANG to "Piutang"), tab) { tab = it }
                }
            }
            if (active.isEmpty()) item {
                EmptyState(Icons.Filled.PeopleAlt, if (tab == DebtType.HUTANG) "Tidak ada hutang aktif" else "Tidak ada piutang aktif", "Catat pinjaman, cicilan, pinjol, beserta bunga & biaya admin.")
            }
            items(active, key = { it.debt.id }) { d -> DebtRow(d) { nav.navigate(Routes.debt(d.debt.id)) } }
            if (paid.isNotEmpty()) {
                item {
                    TextButton(onClick = { showPaid = !showPaid }, modifier = Modifier.padding(8.dp)) {
                        Icon(if (showPaid) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null); Spacer(Modifier.width(8.dp)); Text("Sudah lunas (${paid.size})")
                    }
                }
                if (showPaid) items(paid, key = { "p" + it.debt.id }) { d -> DebtRow(d) { nav.navigate(Routes.debt(d.debt.id)) } }
            }
        }
    }
}

@Composable
private fun DebtRow(d: DebtWithStats, onClick: () -> Unit) {
    val fin = LocalFin.current
    val color = if (d.isPaid) fin.income else if (d.isOverdue()) fin.expense else fin.debt
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge("love", if (d.debt.type == DebtType.HUTANG) 0xFFF87171 else 0xFF4ADE80, vector = Icons.Filled.Person)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(d.debt.person, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                val due = d.debt.dueDate
                Text(
                    when {
                        d.isPaid -> "Lunas ✓"
                        due == null -> "Tanpa jatuh tempo"
                        d.isOverdue() -> "Terlambat • ${Dates.short(due)}"
                        else -> "Jatuh tempo ${Dates.short(due)} (${Dates.daysUntil(due)} hari)"
                    },
                    style = MaterialTheme.typography.bodySmall, color = if (d.isOverdue()) fin.expense else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(Money.format(d.remaining), color = color, fontWeight = FontWeight.SemiBold)
                Text("dari ${Money.compact(d.total)}", style = MaterialTheme.typography.labelSmall)
            }
        }
        Spacer(Modifier.height(6.dp))
        AnimatedBar(d.progress, color, height = 6.dp)
    }
}

@Composable
fun DebtDetailScreen(nav: NavController, id: Long) {
    val repo = walletApp().repository
    val d by remember(id) { repo.debt(id) }.collectAsState(initial = null)
    val payments by remember(id) { repo.payments(id) }.collectAsState(initial = emptyList())
    val accounts by repo.accounts.collectAsState(initial = emptyList())
    val fin = LocalFin.current
    val scope = rememberCoroutineScope()
    var payKind by remember { mutableStateOf<Int?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var deletePayment by remember { mutableStateOf<DebtPaymentEntity?>(null) }
    val data = d ?: run {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Memuat…") }
        return
    }
    val debt = data.debt
    val hutang = debt.type == DebtType.HUTANG

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AppTopBar(debt.person, onBack = { nav.popBackStack() }, subtitle = if (hutang) "Hutang saya" else "Piutang", actions = {
                IconButton(onClick = { nav.navigate(Routes.debtEdit(id, debt.type)) }) { Icon(Icons.Filled.Edit, "Ubah") }
                IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, "Hapus", tint = MaterialTheme.colorScheme.error) }
            })
        }
    ) { pad ->
        LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(bottom = 32.dp)) {
            item {
                AppCard(Modifier.padding(16.dp).fillMaxWidth()) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(if (data.isPaid) "LUNAS ✓" else "Sisa ${if (hutang) "yang harus dibayar" else "yang belum diterima"}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(Money.format(data.remaining), style = MaterialTheme.typography.headlineMedium, color = if (data.isPaid) fin.income else fin.debt)
                        AnimatedBar(data.progress, if (data.isPaid) fin.income else fin.debt)
                        Text("${(data.progress * 100).toInt()}% terbayar • ${Money.format(data.paid)} dari ${Money.format(data.total)}", style = MaterialTheme.typography.bodySmall)
                        HorizontalDivider(Modifier.padding(vertical = 8.dp))
                        InfoLine("Pokok pinjaman", Money.format(debt.principal))
                        if (debt.interestPercent > 0) InfoLine("Bunga ${"%.2f".format(debt.interestPercent)}%", Money.format(data.interestAmount))
                        if (debt.adminFee > 0) InfoLine("Biaya admin / provisi", Money.format(debt.adminFee))
                        if (data.added > 0) InfoLine("Tambahan pinjaman", Money.format(data.added))
                        InfoLine("Tanggal mulai", Dates.short(debt.startDate))
                        debt.dueDate?.let { InfoLine("Jatuh tempo", Dates.short(it)) }
                        debt.accountId?.let { aid -> InfoLine("Rekening", accounts.firstOrNull { it.account.id == aid }?.account?.name ?: "-") }
                        if (debt.note.isNotBlank()) Text(debt.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item {
                Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = { payKind = PayKind.PAY }, modifier = Modifier.weight(1f), enabled = !data.isPaid) {
                        Text(if (hutang) "Bayar / cicil" else "Terima pembayaran")
                    }
                    OutlinedButton(onClick = { payKind = PayKind.ADD }, modifier = Modifier.weight(1f)) {
                        Text(if (hutang) "Tambah hutang" else "Tambah pinjaman")
                    }
                }
            }
            item { SectionTitle("Riwayat pembayaran (${payments.size})") }
            if (payments.isEmpty()) item { Text("Belum ada pembayaran.", modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(payments, key = { it.id }) { p ->
                Row(Modifier.fillMaxWidth().clickable { deletePayment = p }.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(null, if (p.kind == PayKind.PAY) 0xFF4ADE80 else 0xFFFBBF24, 38.dp, vector = if (p.kind == PayKind.PAY) Icons.Filled.Check else Icons.Filled.Add)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(if (p.kind == PayKind.PAY) (if (hutang) "Pembayaran" else "Diterima") else "Tambahan pinjaman")
                        Text(
                            Dates.dateTime(p.date) + (p.accountId?.let { aid -> " • " + (accounts.firstOrNull { it.account.id == aid }?.account?.name ?: "") } ?: "") +
                                (if (p.note.isNotBlank()) " • ${p.note}" else ""),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(Money.format(p.amount), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    payKind?.let { kind ->
        var amount by remember(kind) { mutableStateOf(if (kind == PayKind.PAY) AmountInput.fromValue(data.remaining) else "") }
        var accId by remember(kind) { mutableStateOf(debt.accountId ?: accounts.firstOrNull()?.account?.id) }
        var note by remember(kind) { mutableStateOf("") }
        var date by remember(kind) { mutableLongStateOf(System.currentTimeMillis()) }
        var pickAcc by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { payKind = null },
            title = { Text(if (kind == PayKind.PAY) (if (hutang) "Bayar hutang" else "Terima pembayaran") else "Tambah pinjaman") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AmountField(amount, { amount = it }, big = false)
                    PickerRow("Rekening", accounts.firstOrNull { it.account.id == accId }?.account?.name ?: "Tidak dicatat ke rekening") { pickAcc = true }
                    DateTimeRow(date, { date = it }, withTime = false)
                    OutlinedTextField(note, { note = it }, label = { Text("Catatan") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(enabled = AmountInput.parse(amount) > 0, onClick = {
                    scope.launch {
                        repo.addPayment(DebtPaymentEntity(debtId = id, kind = kind, amount = AmountInput.parse(amount), date = date, note = note.trim(), accountId = accId))
                    }
                    payKind = null
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { payKind = null }) { Text("Batal") } }
        )
        if (pickAcc) OptionSheet(
            title = "Rekening",
            options = listOf(SheetOption<Long?>(null, "Tidak dicatat ke rekening", vector = Icons.Filled.Block)) +
                accounts.map { SheetOption<Long?>(it.account.id, it.account.name, Money.format(it.balance), it.account.icon, it.account.color) },
            selected = accId,
            onPick = { accId = it },
            onDismiss = { pickAcc = false }
        )
    }

    deletePayment?.let { p ->
        ConfirmDialog("Hapus pembayaran?", "Pembayaran ${Money.format(p.amount)} akan dihapus dan saldo rekening dikembalikan.", "Hapus", true,
            onConfirm = { scope.launch { repo.deletePayment(p.id) } }, onDismiss = { deletePayment = null })
    }
    if (confirmDelete) ConfirmDialog(
        "Hapus catatan ini?", "Catatan hutang & cicilannya dihapus. Transaksi saldo terkait dipindah ke Tong Sampah (bisa dipulihkan).", "Hapus", true,
        onConfirm = { scope.launch { repo.deleteDebt(id); nav.popBackStack() } }, onDismiss = { confirmDelete = false }
    )
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun DebtEditScreen(nav: NavController, id: Long, initialType: Int) {
    val repo = walletApp().repository
    val accounts by repo.accounts.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var base by remember { mutableStateOf<DebtEntity?>(null) }
    var loaded by rememberSaveable { mutableStateOf(id == 0L) }
    var type by rememberSaveable { mutableIntStateOf(initialType) }
    var person by rememberSaveable { mutableStateOf("") }
    var principal by rememberSaveable { mutableStateOf("") }
    var interest by rememberSaveable { mutableStateOf("") }
    var admin by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var start by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }
    var due by rememberSaveable { mutableStateOf<Long?>(null) }
    var accId by rememberSaveable { mutableStateOf<Long?>(null) }
    var accTouched by rememberSaveable { mutableStateOf(id != 0L) }
    var pickAcc by remember { mutableStateOf(false) }
    var pickDue by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(id) {
        if (id != 0L) {
            val d = repo.getDebt(id)
            base = d
            if (d != null && !loaded) {
                type = d.type; person = d.person; principal = AmountInput.fromValue(d.principal)
                interest = if (d.interestPercent > 0) d.interestPercent.toString().replace('.', ',') else ""
                admin = AmountInput.fromValue(d.adminFee); note = d.note; start = d.startDate; due = d.dueDate; accId = d.accountId
                loaded = true
            }
        }
    }
    LaunchedEffect(accounts) { if (!accTouched && accId == null && accounts.isNotEmpty()) accId = accounts.first().account.id }

    val p = AmountInput.parse(principal)
    val ir = interest.replace(',', '.').toDoubleOrNull() ?: 0.0
    val total = p + p * ir / 100 + AmountInput.parse(admin)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { AppTopBar(if (id == 0L) "Catatan Baru" else "Ubah Catatan", onBack = { nav.popBackStack() }) },
        bottomBar = {
            Button(onClick = {
                err = when { person.isBlank() -> "Nama wajib diisi"; p <= 0 -> "Nominal pokok harus lebih dari 0"; else -> null }
                if (err != null) return@Button
                val e = (base ?: DebtEntity(type = type, person = person, principal = p)).copy(
                    type = type, person = person.trim(), principal = p, interestPercent = ir, adminFee = AmountInput.parse(admin),
                    note = note.trim(), startDate = start, dueDate = due, accountId = accId
                )
                scope.launch { repo.saveDebt(e); nav.popBackStack() }
            }, modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(16.dp).height(52.dp)) { Text("Simpan") }
        }
    ) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TypeChips(listOf(DebtType.HUTANG to "Saya meminjam", DebtType.PIUTANG to "Saya meminjamkan"), type) { type = it }
            OutlinedTextField(person, { person = it.take(50) }, label = { Text(if (type == DebtType.HUTANG) "Pemberi pinjaman (orang / bank / pinjol)" else "Nama peminjam") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            AmountField(principal, { principal = it }, label = "Pokok pinjaman")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    interest, { v -> interest = v.filter { it.isDigit() || it == ',' || it == '.' }.take(6) },
                    label = { Text("Bunga total %") }, singleLine = true, modifier = Modifier.weight(1f),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal)
                )
                Box(Modifier.weight(1.4f)) { AmountField(admin, { admin = it }, label = "Biaya admin", big = false) }
            }
            if (ir > 0 || AmountInput.parse(admin) > 0) Text("Total yang harus ${if (type == DebtType.HUTANG) "dibayar" else "diterima"}: ${Money.format(total)}", color = MaterialTheme.colorScheme.primary)
            PickerRow(
                if (type == DebtType.HUTANG) "Uang pinjaman masuk ke" else "Uang dipinjamkan dari",
                accounts.firstOrNull { it.account.id == accId }?.account?.name ?: "Tidak dicatat ke rekening"
            ) { pickAcc = true }
            DateTimeRow(start, { start = it }, withTime = false, label = "Tanggal pinjam")
            PickerRow("Jatuh tempo", due?.let { Dates.full(it) } ?: "Tidak ada", leading = { Icon(Icons.Filled.Event, null, tint = MaterialTheme.colorScheme.primary) }) { pickDue = true }
            OutlinedTextField(note, { note = it }, label = { Text("Catatan") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
            err?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Spacer(Modifier.height(24.dp))
        }
    }
    if (pickAcc) OptionSheet(
        title = "Rekening",
        options = listOf(SheetOption<Long?>(null, "Tidak dicatat ke rekening", "Saldo rekening tidak berubah", vector = Icons.Filled.Block)) +
            accounts.map { SheetOption<Long?>(it.account.id, it.account.name, Money.format(it.balance), it.account.icon, it.account.color) },
        selected = accId, onPick = { accId = it; accTouched = true }, onDismiss = { pickAcc = false }
    )
    if (pickDue) DateOnlyPicker(due, onDismiss = { pickDue = false }, onPick = { due = it })
}
