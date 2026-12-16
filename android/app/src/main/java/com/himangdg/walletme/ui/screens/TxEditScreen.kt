package com.himangdg.walletme.ui.screens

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
import androidx.compose.ui.unit.dp
import android.widget.Toast
import androidx.navigation.NavController
import com.himangdg.walletme.data.CatType
import com.himangdg.walletme.data.Freq
import com.himangdg.walletme.data.RecurringEntity
import com.himangdg.walletme.data.TransactionEntity
import com.himangdg.walletme.data.TxType
import com.himangdg.walletme.ui.Routes
import com.himangdg.walletme.ui.components.*
import com.himangdg.walletme.util.AmountInput
import com.himangdg.walletme.util.Money
import kotlinx.coroutines.launch

@Composable
fun TxEditScreen(nav: NavController, id: Long, initialType: Int, initialAccount: Long) {
    val app = walletApp()
    val repo = app.repository
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val accounts by repo.accounts.collectAsState(initial = emptyList())
    val categories by repo.categories.collectAsState(initial = emptyList())
    val allCategories by repo.allCategories.collectAsState(initial = emptyList())

    var loaded by rememberSaveable { mutableStateOf(id == 0L) }
    var original by remember { mutableStateOf<TransactionEntity?>(null) }
    var type by rememberSaveable { mutableIntStateOf(if (initialType in listOf(TxType.INCOME, TxType.EXPENSE, TxType.TRANSFER)) initialType else TxType.EXPENSE) }
    var amount by rememberSaveable { mutableStateOf("") }
    var fee by rememberSaveable { mutableStateOf("") }
    var accountId by rememberSaveable { mutableStateOf<Long?>(initialAccount.takeIf { it > 0 }) }
    var toAccountId by rememberSaveable { mutableStateOf<Long?>(null) }
    var categoryId by rememberSaveable { mutableStateOf<Long?>(null) }
    var note by rememberSaveable { mutableStateOf("") }
    var date by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }
    var repeat by rememberSaveable { mutableStateOf(false) }
    var freq by rememberSaveable { mutableIntStateOf(Freq.MONTHLY) }

    var sheet by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(id) {
        if (id != 0L && !loaded) {
            repo.getTx(id)?.let { t ->
                original = t
                type = t.type; amount = AmountInput.fromValue(t.amount); fee = AmountInput.fromValue(t.fee)
                accountId = t.accountId; toAccountId = t.toAccountId; categoryId = t.categoryId
                note = t.note; date = t.date
            }
            loaded = true
        } else if (id != 0L && original == null) {
            original = repo.getTx(id)
        }
    }
    LaunchedEffect(accounts) {
        if (accountId == null && accounts.isNotEmpty()) accountId = accounts.first().account.id
    }
    val catType = if (type == TxType.INCOME) CatType.INCOME else CatType.EXPENSE
    val catOptions = categories.filter { it.type == catType }
    LaunchedEffect(type, allCategories) {
        if (type != TxType.TRANSFER) {
            val c = allCategories.firstOrNull { it.id == categoryId }
            if (c != null && c.type != catType) categoryId = null
        }
    }

    val locked = original?.debtId != null
    val isEdit = id != 0L
    val color = txColor(type)
    val selectedCat = allCategories.firstOrNull { it.id == categoryId }
    val acc = accounts.firstOrNull { it.account.id == accountId }
    val toAcc = accounts.firstOrNull { it.account.id == toAccountId }

    fun save(again: Boolean) {
        val a = AmountInput.parse(amount)
        val f = AmountInput.parse(fee)
        error = when {
            a <= 0 -> "Nominal harus lebih dari 0"
            accountId == null -> "Pilih rekening"
            type == TxType.TRANSFER && toAccountId == null -> "Pilih rekening tujuan"
            type == TxType.TRANSFER && toAccountId == accountId -> "Rekening asal & tujuan tidak boleh sama"
            type != TxType.TRANSFER && categoryId == null -> "Pilih kategori"
            else -> null
        }
        if (error != null) return
        val base = original ?: TransactionEntity(type = type, amount = a, accountId = accountId!!)
        val t = base.copy(
            type = type, amount = a, fee = if (type == TxType.TRANSFER) f else 0.0,
            accountId = accountId!!, toAccountId = if (type == TxType.TRANSFER) toAccountId else null,
            categoryId = if (type == TxType.TRANSFER) null else categoryId,
            note = note.trim(), date = date
        )
        scope.launch {
            repo.saveTx(t)
            if (repeat && !isEdit) {
                repo.saveRecurring(
                    RecurringEntity(
                        type = t.type, amount = t.amount, fee = t.fee, accountId = t.accountId, toAccountId = t.toAccountId,
                        categoryId = t.categoryId, note = t.note, freq = freq, nextDate = repo.advance(t.date, freq)
                    )
                )
            }
            if (again) {
                amount = ""; note = ""; fee = ""
                Toast.makeText(ctx, "Tersimpan ✓", Toast.LENGTH_SHORT).show()
            } else nav.popBackStack()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AppTopBar(
                if (isEdit) "Ubah Transaksi" else "Catat Transaksi",
                onBack = { nav.popBackStack() },
                actions = {
                    if (isEdit && !locked) {
                        IconButton(onClick = {
                            scope.launch {
                                original?.let { repo.saveTx(it.copy(id = 0, date = System.currentTimeMillis(), createdAt = System.currentTimeMillis())) }
                                Toast.makeText(ctx, "Transaksi diduplikat untuk hari ini", Toast.LENGTH_SHORT).show()
                                nav.popBackStack()
                            }
                        }) { Icon(Icons.Filled.ContentCopy, "Duplikat") }
                    }
                    if (isEdit) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, "Hapus", tint = MaterialTheme.colorScheme.error) }
                }
            )
        },
        bottomBar = {
            if (!locked) Row(
                Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!isEdit) OutlinedButton(onClick = { save(true) }, modifier = Modifier.weight(1f).height(52.dp)) { Text("Simpan & lagi") }
                Button(
                    onClick = { save(false) }, modifier = Modifier.weight(1f).height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = color)
                ) { Text(if (isEdit) "Simpan perubahan" else "Simpan") }
            }
        }
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (locked) {
                AppCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Info, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Text("Transaksi ini terhubung ke catatan Hutang/Piutang. Ubah atau hapus lewat menu Hutang.", modifier = Modifier.weight(1f))
                    }
                    TextButton(onClick = { original?.debtId?.let { nav.navigate(Routes.debt(it)) } }, modifier = Modifier.padding(start = 8.dp)) { Text("Buka catatan hutang") }
                }
            }
            if (!locked) TypeChips(
                listOf(TxType.EXPENSE to "Pengeluaran", TxType.INCOME to "Pemasukan", TxType.TRANSFER to "Transfer"),
                type
            ) { type = it }

            AmountField(amount, { amount = it }, color = color, autoFocus = !isEdit)
            if (!isEdit) QuickAmounts { v -> amount = AmountInput.fromValue(AmountInput.parse(amount) + v) }

            if (type != TxType.TRANSFER) {
                PickerRow(
                    "Kategori", selectedCat?.name ?: "Pilih kategori",
                    leading = { IconBadge(selectedCat?.icon ?: "category", selectedCat?.color ?: 0xFF94A3B8, 36.dp) }
                ) { if (!locked) sheet = "cat" }
            }
            PickerRow(
                if (type == TxType.TRANSFER) "Dari rekening" else "Rekening",
                acc?.let { "${it.account.name} • ${Money.format(it.balance)}" } ?: "Pilih rekening",
                leading = { IconBadge(acc?.account?.icon ?: "wallet", acc?.account?.color ?: 0xFF94A3B8, 36.dp) }
            ) { if (!locked) sheet = "acc" }
            if (type == TxType.TRANSFER) {
                PickerRow(
                    "Ke rekening", toAcc?.let { "${it.account.name} • ${Money.format(it.balance)}" } ?: "Pilih rekening tujuan",
                    leading = { IconBadge(toAcc?.account?.icon ?: "wallet", toAcc?.account?.color ?: 0xFF94A3B8, 36.dp) }
                ) { sheet = "to" }
                AmountField(fee, { fee = it }, label = "Biaya admin (opsional)", big = false)
            }
            DateTimeRow(date, { if (!locked) date = it })
            OutlinedTextField(
                value = note, onValueChange = { note = it },
                label = { Text("Catatan (bebas, boleh panjang)") },
                modifier = Modifier.fillMaxWidth(), minLines = 3, maxLines = 10,
                shape = MaterialTheme.shapes.medium, enabled = !locked
            )
            if (!isEdit) {
                AppCard(Modifier.fillMaxWidth()) {
                    LabeledSwitch("Ulangi otomatis", "Buat transaksi ini lagi secara terjadwal (tagihan, gaji, langganan)", repeat, { repeat = it }, Icons.Filled.Repeat)
                    if (repeat) Row(Modifier.padding(horizontal = 12.dp).padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(Freq.DAILY, Freq.WEEKLY, Freq.MONTHLY, Freq.YEARLY).forEach { f ->
                            FilterChip(selected = freq == f, onClick = { freq = f }, label = { Text(Freq.label(f)) })
                        }
                    }
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Spacer(Modifier.height(24.dp))
        }
    }

    when (sheet) {
        "cat" -> CategoryGridSheet(
            title = if (catType == CatType.INCOME) "Kategori pemasukan" else "Kategori pengeluaran",
            options = catOptions.map { SheetOption(it.id, it.name, icon = it.icon, color = it.color) },
            selected = categoryId,
            onPick = { categoryId = it },
            onDismiss = { sheet = "" },
            onManage = { nav.navigate(Routes.CATEGORIES) }
        )
        "acc", "to" -> OptionSheet(
            title = if (sheet == "to") "Rekening tujuan" else "Pilih rekening",
            options = accounts.map { SheetOption(it.account.id, it.account.name, Money.format(it.balance), it.account.icon, it.account.color) },
            selected = if (sheet == "to") toAccountId else accountId,
            onPick = { v -> if (sheet == "to") toAccountId = v else accountId = v; Unit },
            onDismiss = { sheet = "" },
            footer = {
                TextButton(onClick = { sheet = ""; nav.navigate(Routes.accountEdit()) }, modifier = Modifier.padding(horizontal = 12.dp)) {
                    Icon(Icons.Filled.Add, null); Spacer(Modifier.width(8.dp)); Text("Tambah rekening baru")
                }
            }
        )
    }

    if (confirmDelete) ConfirmDialog(
        title = "Hapus transaksi?",
        text = if (locked) "Transaksi hutang ini akan dihapus beserta catatan cicilannya jika ada. Gunakan menu Hutang untuk pengelolaan lengkap."
        else "Transaksi dipindah ke Tong Sampah dan masih bisa dipulihkan selama 30 hari.",
        confirm = "Hapus", danger = true,
        onConfirm = { scope.launch { repo.deleteTx(id); nav.popBackStack() } },
        onDismiss = { confirmDelete = false }
    )
}
