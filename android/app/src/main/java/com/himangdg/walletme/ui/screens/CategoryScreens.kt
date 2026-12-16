package com.himangdg.walletme.ui.screens

import android.widget.Toast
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.himangdg.walletme.data.CatType
import com.himangdg.walletme.data.CategoryEntity
import com.himangdg.walletme.ui.Routes
import com.himangdg.walletme.ui.components.*
import com.himangdg.walletme.util.Money
import kotlinx.coroutines.launch

@Composable
fun CategoriesScreen(nav: NavController) {
    val repo = walletApp().repository
    val ctx = LocalContext.current
    val all by repo.allCategories.collectAsState(initial = emptyList())
    var tab by rememberSaveable { mutableIntStateOf(CatType.EXPENSE) }
    var editing by remember { mutableStateOf<CategoryEntity?>(null) }
    var menuFor by remember { mutableStateOf<CategoryEntity?>(null) }
    var mergeFrom by remember { mutableStateOf<CategoryEntity?>(null) }
    val scope = rememberCoroutineScope()
    val active = all.filter { it.type == tab && !it.archived }
    val archived = all.filter { it.type == tab && it.archived }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { AppTopBar("Kategori", onBack = { nav.popBackStack() }) },
        floatingActionButton = {
            FloatingActionButton(onClick = { editing = CategoryEntity(name = "", type = tab) }, containerColor = MaterialTheme.colorScheme.primary) {
                Icon(Icons.Filled.Add, "Tambah")
            }
        }
    ) { pad ->
        Column(Modifier.padding(pad)) {
            Box(Modifier.padding(horizontal = 16.dp)) {
                TypeChips(listOf(CatType.EXPENSE to "Pengeluaran", CatType.INCOME to "Pemasukan"), tab) { tab = it }
            }
            Text(
                "Kategori yang diarsipkan tidak dihapus — semua transaksi lama tetap utuh & laporan tetap benar.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp)
            )
            LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
                items(active, key = { it.id }) { c -> CategoryRow(c) { menuFor = c } }
                if (archived.isNotEmpty()) {
                    item { SectionTitle("Diarsipkan") }
                    items(archived, key = { "a" + it.id }) { c -> CategoryRow(c) { menuFor = c } }
                }
            }
        }
    }

    menuFor?.let { c ->
        ModalBottomSheet(onDismissRequest = { menuFor = null }, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
            Row(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconBadge(c.icon, c.color); Spacer(Modifier.width(12.dp))
                Text(c.name, style = MaterialTheme.typography.titleLarge)
            }
            MenuRow("Ubah nama, ikon & warna", icon = Icons.Filled.Edit) { editing = c; menuFor = null }
            MenuRow("Lihat transaksi periode ini", icon = Icons.Filled.ReceiptLong) {
                val p = com.himangdg.walletme.util.Period.current(walletAppSettingsDay(ctx))
                nav.navigate(Routes.categoryTx(c.id, p.start, p.end)); menuFor = null
            }
            if (c.archived) MenuRow("Pulihkan kategori", icon = Icons.Filled.Unarchive) {
                scope.launch { repo.setCategoryArchived(c.id, false) }; menuFor = null
            } else MenuRow("Arsipkan (sembunyikan)", icon = Icons.Filled.Archive) {
                scope.launch { repo.setCategoryArchived(c.id, true) }; menuFor = null
            }
            MenuRow("Gabungkan ke kategori lain", icon = Icons.Filled.MergeType) { mergeFrom = c; menuFor = null }
            MenuRow("Hapus (hanya jika belum dipakai)", icon = Icons.Filled.Delete, tint = MaterialTheme.colorScheme.error) {
                scope.launch {
                    val ok = repo.deleteCategoryIfUnused(c.id)
                    Toast.makeText(ctx, if (ok) "Kategori dihapus" else "Masih dipakai transaksi. Gunakan Arsipkan atau Gabungkan.", Toast.LENGTH_LONG).show()
                }
                menuFor = null
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    mergeFrom?.let { from ->
        OptionSheet(
            title = "Pindahkan transaksi \"${from.name}\" ke…",
            options = all.filter { it.type == from.type && it.id != from.id && !it.archived }.map { SheetOption(it.id, it.name, icon = it.icon, color = it.color) },
            selected = null,
            onPick = { to -> scope.launch { repo.mergeCategory(from.id, to); Toast.makeText(ctx, "Kategori digabung", Toast.LENGTH_SHORT).show() } },
            onDismiss = { mergeFrom = null }
        )
    }

    editing?.let { e ->
        CategoryEditDialog(e, onDismiss = { editing = null }) { saved -> scope.launch { repo.saveCategory(saved) }; editing = null }
    }
}

private fun walletAppSettingsDay(ctx: android.content.Context): Int =
    (ctx.applicationContext as com.himangdg.walletme.WalletMeApp).settings.value.cycleStartDay

@Composable
private fun CategoryRow(c: CategoryEntity, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        IconBadge(c.icon, c.color)
        Spacer(Modifier.width(12.dp))
        Text(c.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Icon(Icons.Filled.MoreVert, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun CategoryEditDialog(initial: CategoryEntity, onDismiss: () -> Unit, onSave: (CategoryEntity) -> Unit) {
    var name by remember { mutableStateOf(initial.name) }
    var icon by remember { mutableStateOf(if (initial.id == 0L) "category" else initial.icon) }
    var color by remember { mutableLongStateOf(initial.color) }
    var iconDialog by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id == 0L) "Kategori baru" else "Ubah kategori") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.clip(MaterialTheme.shapes.medium).clickable { iconDialog = true }) { IconBadge(icon, color, 52.dp) }
                    Spacer(Modifier.width(12.dp))
                    OutlinedTextField(name, { name = it.take(40) }, label = { Text("Nama") }, singleLine = true)
                }
                Text("Ketuk ikon untuk mengganti", style = MaterialTheme.typography.labelSmall)
                ColorPickerRow(color) { color = it }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { onSave(initial.copy(name = name.trim(), icon = icon, color = color)) }) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
    if (iconDialog) IconPickerDialog(icon, color, { icon = it }, { iconDialog = false })
}

@Composable
fun CategoryTxScreen(nav: NavController, id: Long, start: Long, end: Long) {
    val repo = walletApp().repository
    val rows by remember(id, start, end) { repo.rowsByCategory(id, start, end) }.collectAsState(initial = emptyList())
    val cats by repo.allCategories.collectAsState(initial = emptyList())
    val c = cats.firstOrNull { it.id == id }
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snack) },
        topBar = {
            AppTopBar(c?.name ?: "Kategori", onBack = { nav.popBackStack() }, subtitle = "${rows.size} transaksi • ${Money.format(rows.sumOf { it.tx.amount })}")
        }
    ) { pad ->
        Box(Modifier.padding(pad)) {
            if (rows.isEmpty()) EmptyState(Icons.Filled.ReceiptLong, "Tidak ada transaksi")
            else TxGroupedList(rows, repo, snack, scope, onOpen = { nav.navigate(Routes.tx(id = it)) })
        }
    }
}
