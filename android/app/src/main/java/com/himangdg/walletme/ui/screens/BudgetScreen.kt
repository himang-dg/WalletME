package com.himangdg.walletme.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.himangdg.walletme.data.BudgetEntity
import com.himangdg.walletme.data.CatType
import com.himangdg.walletme.data.TxType
import com.himangdg.walletme.ui.components.*
import com.himangdg.walletme.ui.theme.LocalFin
import com.himangdg.walletme.util.AmountInput
import com.himangdg.walletme.util.Money
import com.himangdg.walletme.util.Period
import kotlinx.coroutines.launch

@Composable
fun BudgetScreen(nav: NavController) {
    val app = walletApp()
    val repo = app.repository
    val s by app.settings.state.collectAsState()
    var offset by rememberSaveable { mutableIntStateOf(0) }
    val period = remember(s.cycleStartDay, offset) { Period.current(s.cycleStartDay).shift(offset) }
    val budgets by repo.budgets.collectAsState(initial = emptyList())
    val categories by repo.allCategories.collectAsState(initial = emptyList())
    val lite by remember(period) { repo.lite(period.start, period.end) }.collectAsState(initial = emptyList())
    val fin = LocalFin.current
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<BudgetEntity?>(null) }

    val totalExpense = lite.filter { it.type == TxType.EXPENSE }.sumOf { it.amount } + lite.sumOf { it.fee }
    fun spentOf(b: BudgetEntity) = if (b.categoryId == null) totalExpense
    else lite.filter { it.type == TxType.EXPENSE && it.categoryId == b.categoryId }.sumOf { it.amount }

    val totalBudget = budgets.filter { it.categoryId != null }.sumOf { it.amount }
    val elapsed = period.elapsedDays()
    val daysLeft = (period.days - elapsed).coerceAtLeast(0)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { AppTopBar("Anggaran", onBack = { nav.popBackStack() }) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { editing = BudgetEntity(categoryId = -1, amount = 0.0) },
                icon = { Icon(Icons.Filled.Add, null) }, text = { Text("Anggaran") },
                containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary
            )
        }
    ) { pad ->
        LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(bottom = 96.dp)) {
            item { PeriodSwitcher(period, { offset-- }, { offset++ }, if (offset != 0) ({ offset = 0 }) else null) }
            item {
                AppCard(Modifier.padding(16.dp).fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Total pengeluaran periode ini", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(Money.format(totalExpense), style = MaterialTheme.typography.headlineSmall, color = fin.expense)
                        if (totalBudget > 0) {
                            Spacer(Modifier.height(8.dp))
                            AnimatedBar((totalExpense / totalBudget).toFloat(), if (totalExpense > totalBudget) fin.expense else fin.income)
                            Text("Total anggaran kategori ${Money.format(totalBudget)}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (offset == 0) Text("Sisa $daysLeft hari di periode ini", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (budgets.isEmpty()) item {
                EmptyState(Icons.Filled.DonutLarge, "Belum ada anggaran", "Contoh: Bensin Rp100.000 per periode. Kamu akan diberi peringatan saat hampir habis.")
            }
            items(budgets.sortedByDescending { if (it.amount > 0) spentOf(it) / it.amount else 0.0 }, key = { it.id }) { b ->
                val c = b.categoryId?.let { id -> categories.firstOrNull { it.id == id } }
                val spent = spentOf(b)
                val ratio = if (b.amount > 0) spent / b.amount else 0.0
                val color = when { ratio >= 1 -> fin.expense; ratio >= 0.8 -> fin.debt; else -> fin.income }
                val left = b.amount - spent
                Column(
                    Modifier.fillMaxWidth().clickable { editing = b }.padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(c?.icon ?: "wallet", c?.color ?: 0xFF34D399)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(c?.name ?: "Total semua pengeluaran", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                if (left >= 0) "Sisa ${Money.format(left)}" + (if (offset == 0 && daysLeft > 0) " • ±${Money.format(left / daysLeft)}/hari" else "")
                                else "Lebih ${Money.format(-left)} ⚠️",
                                style = MaterialTheme.typography.bodySmall, color = if (left >= 0) MaterialTheme.colorScheme.onSurfaceVariant else fin.expense
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("${(ratio * 100).toInt()}%", color = color, style = MaterialTheme.typography.titleSmall)
                            Text("${Money.compact(spent)} / ${Money.compact(b.amount)}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    AnimatedBar(ratio.toFloat(), color)
                }
            }
        }
    }

    editing?.let { b ->
        var amount by remember(b) { mutableStateOf(AmountInput.fromValue(b.amount)) }
        var catId by remember(b) { mutableStateOf<Long?>(if (b.categoryId == -1L) null else b.categoryId) }
        var picked by remember(b) { mutableStateOf(b.categoryId != -1L) }
        var pick by remember { mutableStateOf(false) }
        val isNew = b.id == 0L
        val c = catId?.let { id -> categories.firstOrNull { it.id == id } }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(if (isNew) "Anggaran baru" else "Ubah anggaran") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    PickerRow("Kategori", if (!picked) "Pilih kategori" else c?.name ?: "Total semua pengeluaran",
                        leading = { IconBadge(c?.icon ?: "wallet", c?.color ?: 0xFF34D399, 34.dp) }) { pick = true }
                    AmountField(amount, { amount = it }, label = "Batas per periode", big = false)
                    Text("Anggaran berlaku otomatis di setiap periode.", style = MaterialTheme.typography.labelSmall)
                }
            },
            confirmButton = {
                TextButton(enabled = picked && AmountInput.parse(amount) > 0, onClick = {
                    val nb = b.copy(categoryId = catId, amount = AmountInput.parse(amount))
                    scope.launch { repo.saveBudget(nb) }
                    editing = null
                }) { Text("Simpan") }
            },
            dismissButton = {
                Row {
                    if (!isNew) TextButton(onClick = { scope.launch { repo.deleteBudget(b) }; editing = null }) { Text("Hapus", color = MaterialTheme.colorScheme.error) }
                    TextButton(onClick = { editing = null }) { Text("Batal") }
                }
            }
        )
        if (pick) OptionSheet(
            title = "Kategori anggaran",
            options = listOf(SheetOption<Long?>(null, "Total semua pengeluaran", icon = "wallet", color = 0xFF34D399)) +
                categories.filter { it.type == CatType.EXPENSE && !it.archived }.map { SheetOption<Long?>(it.id, it.name, icon = it.icon, color = it.color) },
            selected = if (picked) catId else -99L,
            onPick = { catId = it; picked = true },
            onDismiss = { pick = false }
        )
    }
}
