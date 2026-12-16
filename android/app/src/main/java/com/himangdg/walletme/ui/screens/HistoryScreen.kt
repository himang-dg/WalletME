package com.himangdg.walletme.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.himangdg.walletme.data.TxRow
import com.himangdg.walletme.data.TxType
import com.himangdg.walletme.data.WalletRepository
import com.himangdg.walletme.ui.Routes
import com.himangdg.walletme.ui.components.*
import com.himangdg.walletme.ui.theme.LocalFin
import com.himangdg.walletme.util.Dates
import com.himangdg.walletme.util.Money
import com.himangdg.walletme.util.Period
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Nilai bersih transaksi terhadap saldo (transfer = 0 kecuali biaya admin). */
fun netOf(r: TxRow): Double = when (r.tx.type) {
    TxType.INCOME, TxType.DEBT_IN -> r.tx.amount
    TxType.EXPENSE, TxType.DEBT_OUT -> -r.tx.amount
    else -> -r.tx.fee
}

@Composable
fun HistoryScreen(nav: NavController) {
    val app = walletApp()
    val repo = app.repository
    val s by app.settings.state.collectAsState()
    var offset by rememberSaveable { mutableIntStateOf(0) }
    val period = remember(s.cycleStartDay, offset) { Period.current(s.cycleStartDay).shift(offset) }
    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    var typeFilter by rememberSaveable { mutableIntStateOf(0) }
    var accountFilter by rememberSaveable { mutableStateOf<Long?>(null) }
    var showAccSheet by remember { mutableStateOf(false) }
    val accounts by repo.accounts.collectAsState(initial = emptyList())

    val source = remember(period, query, searching) {
        if (searching && query.isNotBlank()) repo.search(query.trim()) else repo.rows(period.start, period.end)
    }
    val rows by source.collectAsState(initial = emptyList())
    val filtered = rows.filter { r ->
        (typeFilter == 0 || r.tx.type == typeFilter || (typeFilter == TxType.DEBT_IN && r.tx.type == TxType.DEBT_OUT)) &&
            (accountFilter == null || r.tx.accountId == accountFilter || r.tx.toAccountId == accountFilter)
    }
    val fin = LocalFin.current
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snack) },
        topBar = {
            if (searching) {
                TopAppBar(
                    title = {
                        TextField(
                            value = query, onValueChange = { query = it }, singleLine = true,
                            placeholder = { Text("Cari catatan, kategori, rekening, nominal…") },
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    navigationIcon = { IconButton(onClick = { searching = false; query = "" }) { Icon(Icons.Filled.Close, "Tutup") } },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
                )
            } else {
                AppTopBar("Riwayat Transaksi", actions = {
                    IconButton(onClick = { searching = true }) { Icon(Icons.Filled.Search, "Cari") }
                    IconButton(onClick = { nav.navigate(Routes.EXPORT) }) { Icon(Icons.Filled.FileDownload, "Ekspor") }
                })
            }
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { nav.navigate(Routes.tx()) }, containerColor = MaterialTheme.colorScheme.primary) {
                Icon(Icons.Filled.Add, "Tambah")
            }
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            if (!searching || query.isBlank()) {
                PeriodSwitcher(period, onPrev = { offset-- }, onNext = { offset++ }, onReset = if (offset != 0) ({ offset = 0 }) else null)
            }
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "Semua", TxType.INCOME to "Pemasukan", TxType.EXPENSE to "Pengeluaran", TxType.TRANSFER to "Transfer", TxType.DEBT_IN to "Hutang").forEach { (v, l) ->
                    FilterChip(selected = typeFilter == v, onClick = { typeFilter = v }, label = { Text(l) })
                }
                FilterChip(
                    selected = accountFilter != null, onClick = { showAccSheet = true },
                    label = { Text(accounts.firstOrNull { it.account.id == accountFilter }?.account?.name ?: "Semua rekening") },
                    leadingIcon = { Icon(Icons.Filled.AccountBalanceWallet, null, Modifier.size(18.dp)) }
                )
            }
            val inc = filtered.filter { it.tx.type == TxType.INCOME }.sumOf { it.tx.amount }
            val exp = filtered.filter { it.tx.type == TxType.EXPENSE }.sumOf { it.tx.amount } + filtered.sumOf { it.tx.fee }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                SummaryPill("Masuk", Money.format(inc), fin.income, Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                SummaryPill("Keluar", Money.format(exp), fin.expense, Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                SummaryPill("Selisih", Money.format(inc - exp), if (inc - exp >= 0) fin.income else fin.expense, Modifier.weight(1f))
            }
            if (filtered.isEmpty()) {
                EmptyState(Icons.Filled.ReceiptLong, if (searching && query.isNotBlank()) "Tidak ditemukan" else "Belum ada transaksi", "Transaksi pada periode ini akan muncul di sini.")
            } else {
                TxGroupedList(filtered, repo, snack, scope, onOpen = { nav.navigate(Routes.tx(id = it)) })
            }
        }
    }

    if (showAccSheet) OptionSheet(
        title = "Filter rekening",
        options = listOf(SheetOption<Long?>(null, "Semua rekening", vector = Icons.Filled.AllInclusive)) +
            accounts.map { SheetOption<Long?>(it.account.id, it.account.name, Money.format(it.balance), it.account.icon, it.account.color) },
        selected = accountFilter,
        onPick = { accountFilter = it },
        onDismiss = { showAccSheet = false }
    )
}

@Composable
fun TxGroupedList(
    rows: List<TxRow>,
    repo: WalletRepository,
    snack: SnackbarHostState,
    scope: CoroutineScope,
    onOpen: (Long) -> Unit,
    perspectiveAccount: Long? = null,
    header: (androidx.compose.foundation.lazy.LazyListScope.() -> Unit)? = null
) {
    val groups = remember(rows) { rows.groupBy { Dates.startOfDay(it.tx.date) }.toSortedMap(compareByDescending { it }) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
        header?.invoke(this)
        groups.forEach { (day, list) ->
            stickyHeader(key = "h$day") { DayHeader(day, list.sumOf { netOf(it) }) }
            items(list, key = { it.tx.id }) { r ->
                SwipeToDelete(onDelete = {
                    scope.launch {
                        repo.deleteTx(r.tx.id)
                        val res = snack.showSnackbar("Transaksi dipindah ke tong sampah", actionLabel = "URUNGKAN", duration = SnackbarDuration.Long)
                        if (res == SnackbarResult.ActionPerformed) repo.restoreTx(r.tx.id)
                    }
                }) {
                    TxItem(r, onClick = { onOpen(r.tx.id) }, perspectiveAccount = perspectiveAccount)
                }
            }
        }
    }
}

@Composable
fun SwipeToDelete(onDelete: () -> Unit, content: @Composable () -> Unit) {
    val state = rememberSwipeToDismissBoxState(confirmValueChange = { v ->
        if (v == SwipeToDismissBoxValue.EndToStart) { onDelete(); true } else false
    })
    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                Modifier.fillMaxSize().background(MaterialTheme.colorScheme.error.copy(alpha = 0.85f)).padding(horizontal = 24.dp),
                contentAlignment = Alignment.CenterEnd
            ) { Icon(Icons.Filled.Delete, "Hapus", tint = Color.White) }
        }
    ) {
        Box(Modifier.background(MaterialTheme.colorScheme.background)) { content() }
    }
}

@Composable
fun PeriodSwitcher(period: Period, onPrev: () -> Unit, onNext: () -> Unit, onReset: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrev) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Sebelumnya") }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(period.label, style = MaterialTheme.typography.titleMedium)
            if (onReset != null) TextButton(onClick = onReset, contentPadding = PaddingValues(0.dp), modifier = Modifier.height(24.dp)) {
                Text("Kembali ke periode ini", style = MaterialTheme.typography.labelSmall)
            }
        }
        IconButton(onClick = onNext) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Berikutnya") }
    }
}

@Composable
fun SummaryPill(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier.background(color.copy(alpha = 0.10f), MaterialTheme.shapes.medium).padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelLarge, color = color, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}
