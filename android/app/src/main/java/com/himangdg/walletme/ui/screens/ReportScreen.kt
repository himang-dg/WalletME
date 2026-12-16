package com.himangdg.walletme.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import com.himangdg.walletme.data.TxType
import com.himangdg.walletme.ui.Routes
import com.himangdg.walletme.ui.components.*
import com.himangdg.walletme.ui.theme.LocalFin
import com.himangdg.walletme.util.Money
import com.himangdg.walletme.util.Period

private data class CatSum(val id: Long?, val name: String, val icon: String, val color: Long, val total: Double, val count: Int)

@Composable
fun ReportScreen(nav: NavController) {
    val app = walletApp()
    val repo = app.repository
    val s by app.settings.state.collectAsState()
    val fin = LocalFin.current
    var offset by rememberSaveable { mutableIntStateOf(0) }
    var mode by rememberSaveable { mutableIntStateOf(TxType.EXPENSE) }
    val period = remember(s.cycleStartDay, offset) { Period.current(s.cycleStartDay).shift(offset) }
    val periods = remember(period) { (5 downTo 0).map { period.shift(-it) } }
    val lite by remember(period) { repo.lite(periods.first().start, period.end) }.collectAsState(initial = emptyList())
    val categories by repo.allCategories.collectAsState(initial = emptyList())

    val cur = lite.filter { period.contains(it.date) }
    val prevP = periods[4]
    val prev = lite.filter { prevP.contains(it.date) }
    val income = cur.filter { it.type == TxType.INCOME }.sumOf { it.amount }
    val fees = cur.sumOf { it.fee }
    val expense = cur.filter { it.type == TxType.EXPENSE }.sumOf { it.amount } + fees
    val prevExpense = prev.filter { it.type == TxType.EXPENSE }.sumOf { it.amount } + prev.sumOf { it.fee }
    val net = income - expense
    val savingRate = if (income > 0) net / income * 100 else 0.0

    val bars = periods.map { p ->
        val l = lite.filter { p.contains(it.date) }
        BarGroup(
            p.shortLabel,
            l.filter { it.type == TxType.INCOME }.sumOf { it.amount },
            l.filter { it.type == TxType.EXPENSE }.sumOf { it.amount } + l.sumOf { it.fee },
            highlight = p.start == period.start
        )
    }

    val catMap = categories.associateBy { it.id }
    val byCat = cur.filter { it.type == mode }.groupBy { it.categoryId }.map { (cid, l) ->
        val c = cid?.let { catMap[it] }
        CatSum(cid, c?.name ?: "Tanpa kategori", c?.icon ?: "category", c?.color ?: 0xFF94A3B8, l.sumOf { it.amount }, l.size)
    }.let { list ->
        if (mode == TxType.EXPENSE && fees > 0) list + CatSum(null, "Biaya admin transfer", "receipt", 0xFF94A3B8, fees, cur.count { it.fee > 0 }) else list
    }.sortedByDescending { it.total }
    val modeTotal = byCat.sumOf { it.total }

    Scaffold(containerColor = MaterialTheme.colorScheme.background, topBar = {
        AppTopBar("Laporan", actions = { IconButton(onClick = { nav.navigate(Routes.EXPORT) }) { Icon(Icons.Filled.PictureAsPdf, "Ekspor PDF") } })
    }) { pad ->
        LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(bottom = 32.dp)) {
            item { PeriodSwitcher(period, { offset-- }, { offset++ }, if (offset != 0) ({ offset = 0 }) else null) }
            item {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SummaryPill("Pemasukan", Money.format(income), fin.income, Modifier.weight(1f))
                    SummaryPill("Pengeluaran", Money.format(expense), fin.expense, Modifier.weight(1f))
                }
                Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SummaryPill("Selisih", Money.format(net), if (net >= 0) fin.income else fin.expense, Modifier.weight(1f))
                    SummaryPill("Rasio menabung", "${"%.0f".format(savingRate)}%", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                }
            }
            item {
                AppCard(Modifier.padding(16.dp).fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Pemasukan vs pengeluaran", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Legend(fin.income, "Pemasukan"); Spacer(Modifier.width(16.dp)); Legend(fin.expense, "Pengeluaran")
                        }
                        Spacer(Modifier.height(12.dp))
                        IncomeExpenseBars(bars)
                        Spacer(Modifier.height(16.dp))
                        val total = income + expense
                        Text(
                            if (total > 0) "Porsi: pemasukan ${"%.0f".format(income / total * 100)}% • pengeluaran ${"%.0f".format(expense / total * 100)}%" else "Belum ada data",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(Modifier.height(6.dp))
                        RatioBar(income, expense)
                    }
                }
            }
            item {
                // Wawasan
                AppCard(Modifier.padding(horizontal = 16.dp).fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("💡 Wawasan", style = MaterialTheme.typography.titleMedium)
                        val days = if (offset == 0) period.elapsedDays() else period.days
                        Text("• Rata-rata pengeluaran ${Money.format(if (days > 0) expense / days else 0.0)} per hari", style = MaterialTheme.typography.bodyMedium)
                        if (prevExpense > 0) {
                            val diff = (expense - prevExpense) / prevExpense * 100
                            Text(
                                "• Pengeluaran ${if (diff >= 0) "naik" else "turun"} ${"%.0f".format(kotlin.math.abs(diff))}% dibanding periode sebelumnya",
                                style = MaterialTheme.typography.bodyMedium, color = if (diff > 0) fin.expense else fin.income
                            )
                        }
                        val top = byCat.firstOrNull()
                        if (mode == TxType.EXPENSE && top != null && modeTotal > 0) {
                            Text("• Terbesar: ${top.name} (${"%.0f".format(top.total / modeTotal * 100)}% dari pengeluaran)", style = MaterialTheme.typography.bodyMedium)
                        }
                        if (income > 0) Text(
                            if (net >= 0) "• Kamu menyisihkan ${"%.0f".format(savingRate)}% pemasukan. Mantap! 🎉" else "• Pengeluaran melebihi pemasukan sebesar ${Money.format(-net)}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
            item {
                Box(Modifier.padding(16.dp)) {
                    TypeChips(listOf(TxType.EXPENSE to "Per kategori pengeluaran", TxType.INCOME to "Per kategori pemasukan"), mode) { mode = it }
                }
            }
            if (byCat.isEmpty()) item { EmptyState(Icons.Filled.PieChart, "Belum ada data di periode ini") }
            else {
                item {
                    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                        DonutChart(
                            byCat.map { Slice(it.total, Color(it.color)) },
                            if (mode == TxType.EXPENSE) "Pengeluaran" else "Pemasukan",
                            Money.compact(modeTotal)
                        )
                    }
                }
                items(byCat, key = { "c${it.id}${it.name}" }) { c ->
                    val pct = if (modeTotal > 0) c.total / modeTotal else 0.0
                    Row(
                        Modifier.fillMaxWidth().clickable(enabled = c.id != null) {
                            c.id?.let { nav.navigate(Routes.categoryTx(it, period.start, period.end)) }
                        }.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconBadge(c.icon, c.color, 38.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Row {
                                Text(c.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                Text(Money.format(c.total), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            }
                            Spacer(Modifier.height(4.dp))
                            AnimatedBar(pct.toFloat(), Color(c.color), height = 6.dp)
                            Text("${"%.1f".format(pct * 100)}% • ${c.count} transaksi", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Legend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}
