package com.himangdg.walletme.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.himangdg.walletme.R
import com.himangdg.walletme.data.AccType
import com.himangdg.walletme.data.TxType
import com.himangdg.walletme.ui.Routes
import com.himangdg.walletme.ui.components.*
import com.himangdg.walletme.ui.theme.LocalFin
import com.himangdg.walletme.ui.theme.MoneyStyle
import com.himangdg.walletme.util.Dates
import com.himangdg.walletme.util.Money
import com.himangdg.walletme.util.Period
import java.util.Calendar

@Composable
fun HomeScreen(nav: NavController) {
    val app = walletApp()
    val repo = app.repository
    val s by app.settings.state.collectAsState()
    val fin = LocalFin.current
    val period = remember(s.cycleStartDay) { Period.current(s.cycleStartDay) }
    val accounts by repo.accounts.collectAsState(initial = emptyList())
    val lite by remember(period) { repo.lite(period.start, period.end) }.collectAsState(initial = emptyList())
    val recent by remember { repo.recent(8) }.collectAsState(initial = emptyList())
    val budgets by repo.budgets.collectAsState(initial = emptyList())
    val categories by repo.categories.collectAsState(initial = emptyList())
    val debts by repo.debts.collectAsState(initial = emptyList())

    val available = accounts.filter { it.account.includeInTotal }.sumOf { it.balance }
    val savings = accounts.filter { !it.account.includeInTotal && !AccType.isLiability(it.account.type) }.sumOf { it.balance }
    val liabilities = accounts.filter { AccType.isLiability(it.account.type) }.sumOf { it.balance }
    val income = lite.filter { it.type == TxType.INCOME }.sumOf { it.amount }
    val expense = lite.filter { it.type == TxType.EXPENSE }.sumOf { it.amount } + lite.sumOf { it.fee }
    val hide = s.hideBalance
    fun m(v: Double) = if (hide) Money.hidden() else Money.format(v)

    var showWelcome by remember { mutableStateOf(!s.onboarded) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { nav.navigate(Routes.tx(type = TxType.EXPENSE)) },
                icon = { Icon(Icons.Filled.Add, null) },
                text = { Text("Catat") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        }
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(top = pad.calculateTopPadding()),
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            item {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Image(painterResource(R.drawable.logo_mascot), null, Modifier.size(44.dp).clip(CircleShape))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(greeting(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(s.userName.ifBlank { "Selamat datang" }, style = MaterialTheme.typography.titleLarge)
                    }
                    IconButton(onClick = { nav.navigate(Routes.HISTORY) }) { Icon(Icons.Filled.Search, "Cari") }
                    IconButton(onClick = { nav.navigate(Routes.SETTINGS) }) { Icon(Icons.Filled.Settings, "Pengaturan") }
                }
            }
            item {
                // Kartu saldo utama
                Box(
                    Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(MaterialTheme.shapes.extraLarge)
                        .background(Brush.linearGradient(fin.cardGradient))
                        .clickable { nav.goTabCompat(Routes.ACCOUNTS) }
                        .padding(20.dp)
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Saldo tersedia", color = Color.White.copy(alpha = 0.85f), modifier = Modifier.weight(1f))
                            IconButton(onClick = { app.settings.update { it.copy(hideBalance = !it.hideBalance) } }, modifier = Modifier.size(32.dp)) {
                                Icon(if (hide) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, "Sembunyikan", tint = Color.White)
                            }
                        }
                        Text(m(available), style = MoneyStyle, color = Color.White)
                        Text(period.label, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.75f))
                        Spacer(Modifier.height(14.dp))
                        Row {
                            MiniStat("Tabungan & investasi", m(savings), Modifier.weight(1f))
                            MiniStat("Kartu kredit / PayLater", if (hide) Money.hidden() else Money.format(liabilities), Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(8.dp))
                        MiniStat("Kekayaan bersih", m(available + savings + liabilities), Modifier.fillMaxWidth())
                    }
                }
            }
            item {
                Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    FlowCard("Pemasukan", if (hide) "••••" else Money.format(income), fin.income, Icons.Filled.ArrowDownward, Modifier.weight(1f)) {
                        nav.goTabCompat(Routes.REPORTS)
                    }
                    FlowCard("Pengeluaran", if (hide) "••••" else Money.format(expense), fin.expense, Icons.Filled.ArrowUpward, Modifier.weight(1f)) {
                        nav.goTabCompat(Routes.REPORTS)
                    }
                }
            }
            item {
                AppCard(Modifier.padding(horizontal = 16.dp).fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        val used = if (income > 0) expense / income * 100 else 0.0
                        Text(
                            if (income > 0) "Pengeluaran = ${"%.0f".format(used)}% dari pemasukan"
                            else "Belum ada pemasukan di periode ini",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Spacer(Modifier.height(8.dp))
                        RatioBar(income, expense)
                        Spacer(Modifier.height(10.dp))
                        val elapsed = period.elapsedDays()
                        val daily = if (elapsed > 0) expense / elapsed else 0.0
                        val left = (period.days - elapsed).coerceAtLeast(0)
                        Text(
                            "Rata-rata ${Money.format(daily)}/hari • sisa $left hari • perkiraan akhir periode ${Money.format(daily * period.days)}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    QuickAction("Masuk", Icons.Filled.Add, fin.income) { nav.navigate(Routes.tx(type = TxType.INCOME)) }
                    QuickAction("Keluar", Icons.Filled.Remove, fin.expense) { nav.navigate(Routes.tx(type = TxType.EXPENSE)) }
                    QuickAction("Transfer", Icons.Filled.SwapHoriz, fin.transfer) { nav.navigate(Routes.tx(type = TxType.TRANSFER)) }
                    QuickAction("Hutang", Icons.Filled.PeopleAlt, fin.debt) { nav.navigate(Routes.DEBTS) }
                    QuickAction("Anggaran", Icons.Filled.DonutLarge, MaterialTheme.colorScheme.secondary) { nav.navigate(Routes.BUDGETS) }
                }
            }

            // Anggaran
            if (budgets.isNotEmpty()) {
                item { SectionTitle("Anggaran periode ini", action = "Kelola", onAction = { nav.navigate(Routes.BUDGETS) }) }
                val catMap = categories.associateBy { it.id }
                val bItems = budgets.map { b ->
                    val spent = if (b.categoryId == null) expense
                    else lite.filter { it.type == TxType.EXPENSE && it.categoryId == b.categoryId }.sumOf { it.amount }
                    Triple(b, spent, if (b.amount > 0) spent / b.amount else 0.0)
                }.sortedByDescending { it.third }.take(3)
                items(bItems) { (b, spent, ratio) ->
                    val c = b.categoryId?.let { catMap[it] }
                    val barColor = when { ratio >= 1 -> fin.expense; ratio >= 0.8 -> fin.debt; else -> fin.income }
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(c?.icon ?: "wallet", c?.color ?: 0xFF34D399, 36.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Row {
                                Text(c?.name ?: "Total pengeluaran", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                Text("${Money.compact(spent)} / ${Money.compact(b.amount)}", style = MaterialTheme.typography.labelMedium, color = barColor)
                            }
                            Spacer(Modifier.height(4.dp))
                            AnimatedBar(ratio.toFloat(), barColor)
                        }
                    }
                }
            }

            // Hutang jatuh tempo
            val due = debts.filter { !it.isPaid && it.debt.dueDate != null && Dates.daysUntil(it.debt.dueDate!!) <= 7 }
            if (due.isNotEmpty()) {
                item { SectionTitle("Jatuh tempo dekat", action = "Lihat", onAction = { nav.navigate(Routes.DEBTS) }) }
                items(due, key = { "d" + it.debt.id }) { d ->
                    val days = Dates.daysUntil(d.debt.dueDate!!)
                    MenuRow(
                        title = (if (d.debt.type == 1) "Bayar ke " else "Tagih ke ") + d.debt.person,
                        subtitle = "${Money.format(d.remaining)} • " + when {
                            days < 0 -> "terlambat ${-days} hari"; days == 0 -> "hari ini"; else -> "$days hari lagi"
                        },
                        icon = Icons.Filled.EventNote,
                        tint = if (days < 0) fin.expense else fin.debt
                    ) { nav.navigate(Routes.debt(d.debt.id)) }
                }
            }

            item { SectionTitle("Transaksi terakhir", action = "Lihat semua", onAction = { nav.goTabCompat(Routes.HISTORY) }) }
            if (recent.isEmpty()) {
                item { EmptyState(Icons.Filled.ReceiptLong, "Belum ada transaksi", "Ketuk tombol Catat untuk mulai mencatat keuanganmu.") }
            }
            items(recent, key = { it.tx.id }) { r ->
                TxItem(r, onClick = { nav.navigate(Routes.tx(id = r.tx.id)) }, showDate = true)
            }
        }
    }

    if (showWelcome) WelcomeDialog(
        onDone = { name, day ->
            app.settings.update { it.copy(userName = name, cycleStartDay = day, onboarded = true) }
            showWelcome = false
        }
    )
}

private fun NavController.goTabCompat(route: String) = navigate(route) {
    popUpTo(graph.startDestinationId) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

private fun greeting(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 4..10 -> "Selamat pagi ☀️"
    in 11..14 -> "Selamat siang 🌤️"
    in 15..17 -> "Selamat sore 🌇"
    else -> "Selamat malam 🌙"
}

@Composable
private fun MiniStat(label: String, value: String, modifier: Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f))
        Text(value, style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun FlowCard(label: String, value: String, color: Color, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    AppCard(modifier, onClick = onClick) {
        Column(Modifier.padding(14.dp)) {
            Box(Modifier.size(32.dp).clip(CircleShape).background(color.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = color, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium, color = color, maxLines = 1)
        }
    }
}

@Composable
private fun QuickAction(label: String, icon: ImageVector, color: Color, onClick: () -> Unit) {
    Column(
        Modifier.clip(MaterialTheme.shapes.medium).clickable(onClick = onClick).padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.size(52.dp).clip(MaterialTheme.shapes.large).background(color.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            Icon(icon, label, tint = color)
        }
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun WelcomeDialog(onDone: (String, Int) -> Unit) {
    var name by remember { mutableStateOf("") }
    var day by remember { mutableStateOf("1") }
    AlertDialog(
        onDismissRequest = {},
        confirmButton = {
            Button(onClick = { onDone(name.trim(), day.toIntOrNull()?.coerceIn(1, 28) ?: 1) }) { Text("Mulai") }
        },
        icon = { Image(painterResource(R.drawable.logo_mascot), null, Modifier.size(72.dp).clip(CircleShape)) },
        title = { Text("Selamat datang di WalletMe") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Catat keuangan 100% offline. Data hanya tersimpan di HP-mu.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(name, { name = it.take(30) }, label = { Text("Nama panggilan") }, singleLine = true)
                OutlinedTextField(
                    day, { v -> day = v.filter { it.isDigit() }.take(2) },
                    label = { Text("Tanggal mulai periode (1–28)") },
                    supportingText = { Text("Misal gajian tanggal 25 → isi 25") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            }
        }
    )
}
