package com.himangdg.walletme.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.himangdg.walletme.WalletMeApp
import com.himangdg.walletme.data.TxRow
import com.himangdg.walletme.data.TxType
import com.himangdg.walletme.ui.AppIcons
import com.himangdg.walletme.ui.theme.LocalFin
import com.himangdg.walletme.util.AmountInput
import com.himangdg.walletme.util.Dates
import com.himangdg.walletme.util.Money

@Composable
fun walletApp(): WalletMeApp = LocalContext.current.applicationContext as WalletMeApp

@Composable
fun AppTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    TopAppBar(
        title = {
            Column {
                Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        navigationIcon = {
            if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali") }
        },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
    )
}

@Composable
fun IconBadge(icon: String?, color: Long?, size: Dp = 42.dp, vector: ImageVector? = null) {
    val c = Color(color ?: 0xFF94A3B8)
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.32f)).background(c.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(vector ?: AppIcons.get(icon), null, tint = c, modifier = Modifier.size(size * 0.55f))
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (action != null) TextButton(onClick = onAction) { Text(action) }
    }
}

@Composable
fun AppCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
    if (onClick != null) Card(onClick = onClick, modifier = modifier, colors = colors, shape = MaterialTheme.shapes.large) { Column(content = content) }
    else Card(modifier = modifier, colors = colors, shape = MaterialTheme.shapes.large) { Column(content = content) }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, subtitle: String? = null, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(72.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
fun txColor(type: Int): Color {
    val f = LocalFin.current
    return when (type) {
        TxType.INCOME -> f.income
        TxType.EXPENSE -> f.expense
        TxType.TRANSFER -> f.transfer
        else -> f.debt
    }
}

fun txTitle(r: TxRow): String = when (r.tx.type) {
    TxType.TRANSFER -> "Transfer"
    TxType.DEBT_IN, TxType.DEBT_OUT -> "Hutang / Piutang"
    else -> r.categoryName ?: "Tanpa kategori"
}

@Composable
fun TxItem(row: TxRow, onClick: () -> Unit, showDate: Boolean = false, perspectiveAccount: Long? = null) {
    val t = row.tx
    val color = txColor(t.type)
    val (icon, vector) = when (t.type) {
        TxType.TRANSFER -> null to Icons.Filled.SwapHoriz
        TxType.DEBT_IN, TxType.DEBT_OUT -> null to Icons.Filled.PeopleAlt
        else -> row.categoryIcon to null
    }
    val badgeColor = when (t.type) {
        TxType.TRANSFER -> 0xFF60A5FA
        TxType.DEBT_IN, TxType.DEBT_OUT -> 0xFFFBBF24
        else -> row.categoryColor ?: 0xFF94A3B8
    }
    val subtitle = buildString {
        if (t.type == TxType.TRANSFER) append("${row.accountName ?: "?"} → ${row.toAccountName ?: "?"}")
        else append(row.accountName ?: "Rekening terhapus")
        if (t.note.isNotBlank()) append(" • ").append(t.note.replace('\n', ' '))
    }
    val incoming = when (t.type) {
        TxType.INCOME, TxType.DEBT_IN -> true
        TxType.TRANSFER -> perspectiveAccount != null && t.toAccountId == perspectiveAccount
        else -> false
    }
    val amountText = when {
        t.type == TxType.TRANSFER && perspectiveAccount == null -> Money.format(t.amount)
        t.type == TxType.TRANSFER && !incoming -> Money.signed(t.amount + t.fee, false)
        else -> Money.signed(t.amount, incoming)
    }
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(icon, badgeColor, vector = vector)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(txTitle(row), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(amountText, color = color, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyLarge)
            val sub = if (showDate) Dates.short(t.date) else Dates.time(t.date)
            Text(
                if (t.fee > 0) "$sub • admin ${Money.compact(t.fee)}" else sub,
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun DayHeader(date: Long, net: Double) {
    val f = LocalFin.current
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(Dates.dayHeader(date), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        if (net != 0.0) Text(
            Money.signed(net, net >= 0), style = MaterialTheme.typography.labelLarge,
            color = if (net >= 0) f.income else f.expense
        )
    }
}

/** Input nominal dengan pemisah ribuan otomatis & dukungan desimal. */
@Composable
fun AmountField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Nominal",
    color: Color = MaterialTheme.colorScheme.primary,
    big: Boolean = true,
    autoFocus: Boolean = false
) {
    var tfv by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    LaunchedEffect(value) { if (value != tfv.text) tfv = TextFieldValue(value, TextRange(value.length)) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (autoFocus) runCatching { focus.requestFocus() } }
    OutlinedTextField(
        value = tfv,
        onValueChange = { nv ->
            val f = AmountInput.reformat(tfv.text, nv.text)
            tfv = TextFieldValue(f, TextRange(f.length))
            onValueChange(f)
        },
        modifier = modifier.fillMaxWidth().focusRequester(focus),
        label = { Text(label) },
        prefix = { Text("Rp ", style = if (big) TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold, color = color) else LocalTextStyle.current) },
        textStyle = if (big) TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold, color = color) else LocalTextStyle.current,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = MaterialTheme.shapes.medium,
        placeholder = { Text("0", style = if (big) TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold) else LocalTextStyle.current) }
    )
}

@Composable
fun QuickAmounts(onPick: (Double) -> Unit) {
    val list = listOf(10_000.0, 20_000.0, 50_000.0, 100_000.0, 250_000.0, 500_000.0, 1_000_000.0)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        list.forEach { v -> AssistChip(onClick = { onPick(v) }, label = { Text(Money.compact(v)) }) }
    }
}

/** Baris pilihan yang membuka sheet (pengganti dropdown). */
@Composable
fun PickerRow(label: String, value: String, leading: @Composable (() -> Unit)? = null, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (leading != null) { leading(); Spacer(Modifier.width(12.dp)) }
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.Filled.ExpandMore, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

data class SheetOption<T>(val value: T, val title: String, val subtitle: String? = null, val icon: String? = null, val color: Long? = null, val vector: ImageVector? = null)

@Composable
fun <T> OptionSheet(
    title: String,
    options: List<SheetOption<T>>,
    selected: T?,
    onPick: (T) -> Unit,
    onDismiss: () -> Unit,
    footer: (@Composable () -> Unit)? = null
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 520.dp)) {
            items(options) { o ->
                Row(
                    Modifier.fillMaxWidth().clickable { onPick(o.value); onDismiss() }.padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (o.icon != null || o.vector != null) { IconBadge(o.icon, o.color, 38.dp, o.vector); Spacer(Modifier.width(12.dp)) }
                    Column(Modifier.weight(1f)) {
                        Text(o.title, style = MaterialTheme.typography.bodyLarge)
                        if (o.subtitle != null) Text(o.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (o.value == selected) Icon(Icons.Filled.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
                }
            }
            if (footer != null) item { footer() }
        }
        Spacer(Modifier.height(24.dp))
    }
}

/** Kisi kategori — pilih cepat dengan sekali ketuk. */
@Composable
fun CategoryGridSheet(
    title: String,
    options: List<SheetOption<Long>>,
    selected: Long?,
    onPick: (Long) -> Unit,
    onDismiss: () -> Unit,
    onManage: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            TextButton(onClick = { onDismiss(); onManage() }) { Text("Kelola") }
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(84.dp),
            modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp).padding(horizontal = 12.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            items(options) { o ->
                val sel = o.value == selected
                Column(
                    Modifier.padding(4.dp).clip(MaterialTheme.shapes.medium)
                        .then(if (sel) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.medium) else Modifier)
                        .clickable { onPick(o.value); onDismiss() }.padding(vertical = 10.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    IconBadge(o.icon, o.color, 44.dp)
                    Spacer(Modifier.height(6.dp))
                    Text(o.title, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
fun DateTimeRow(time: Long, onChange: (Long) -> Unit, withTime: Boolean = true, label: String = "Tanggal") {
    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1f)) {
            PickerRow(label, Dates.full(time), leading = { Icon(Icons.Filled.DateRange, null, tint = MaterialTheme.colorScheme.primary) }) { showDate = true }
        }
        if (withTime) Box(Modifier.width(120.dp)) {
            PickerRow("Jam", Dates.time(time), leading = { Icon(Icons.Filled.Schedule, null, tint = MaterialTheme.colorScheme.primary) }) { showTime = true }
        }
    }
    if (showDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = Dates.toPickerUtc(time))
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onChange(Dates.fromPickerUtc(it, time)) }
                    showDate = false
                }) { Text("Pilih") }
            },
            dismissButton = { TextButton(onClick = { showDate = false }) { Text("Batal") } }
        ) { DatePicker(state = state) }
    }
    if (showTime) {
        val state = rememberTimePickerState(initialHour = Dates.hour(time), initialMinute = Dates.minute(time), is24Hour = true)
        AlertDialog(
            onDismissRequest = { showTime = false },
            confirmButton = { TextButton(onClick = { onChange(Dates.withTime(time, state.hour, state.minute)); showTime = false }) { Text("Pilih") } },
            dismissButton = { TextButton(onClick = { showTime = false }) { Text("Batal") } },
            text = { TimePicker(state = state) }
        )
    }
}

@Composable
fun DateOnlyPicker(initial: Long?, onDismiss: () -> Unit, onPick: (Long?) -> Unit, allowClear: Boolean = true) {
    val state = rememberDatePickerState(initialSelectedDateMillis = initial?.let { Dates.toPickerUtc(it) })
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                onPick(state.selectedDateMillis?.let { Dates.withTime(Dates.fromPickerUtc(it, System.currentTimeMillis()), 12, 0) })
                onDismiss()
            }) { Text("Pilih") }
        },
        dismissButton = {
            Row {
                if (allowClear) TextButton(onClick = { onPick(null); onDismiss() }) { Text("Kosongkan") }
                TextButton(onClick = onDismiss) { Text("Batal") }
            }
        }
    ) { DatePicker(state = state) }
}

@Composable
fun ColorPickerRow(selected: Long, onPick: (Long) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        AppIcons.colors.forEach { c ->
            Box(
                Modifier.size(34.dp).clip(CircleShape).background(Color(c))
                    .then(if (c == selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                    .clickable { onPick(c) }
            )
        }
    }
}

@Composable
fun IconPickerDialog(selected: String, color: Long, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup") } },
        title = { Text("Pilih ikon") },
        text = {
            LazyVerticalGrid(columns = GridCells.Adaptive(52.dp), modifier = Modifier.heightIn(max = 420.dp)) {
                items(AppIcons.all) { (key, _) ->
                    Box(
                        Modifier.padding(4.dp).clip(RoundedCornerShape(14.dp))
                            .then(if (key == selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp)) else Modifier)
                            .clickable { onPick(key); onDismiss() }.padding(4.dp),
                        contentAlignment = Alignment.Center
                    ) { IconBadge(key, color, 40.dp) }
                }
            }
        }
    )
}

@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirm: String = "Ya",
    danger: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(onClick = { onConfirm(); onDismiss() }) {
                Text(confirm, color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
fun AnimatedBar(progress: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 8.dp) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(700), label = "bar")
    Box(modifier.fillMaxWidth().height(height).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)) {
        Box(Modifier.fillMaxWidth(p).fillMaxHeight().clip(CircleShape).background(color))
    }
}

@Composable
fun LabeledSwitch(title: String, subtitle: String? = null, checked: Boolean, onChange: (Boolean) -> Unit, icon: ImageVector? = null) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary); Spacer(Modifier.width(16.dp)) }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun MenuRow(title: String, subtitle: String? = null, icon: ImageVector, tint: Color = MaterialTheme.colorScheme.primary, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(tint.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = tint)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.Filled.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun TypeChips(options: List<Pair<Int, String>>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(4.dp)
    ) {
        options.forEach { (v, l) ->
            val sel = v == selected
            val c = if (v in listOf(TxType.INCOME, TxType.EXPENSE, TxType.TRANSFER)) txColor(v) else MaterialTheme.colorScheme.primary
            Box(
                Modifier.weight(1f).clip(MaterialTheme.shapes.small)
                    .background(if (sel) c.copy(alpha = 0.22f) else Color.Transparent)
                    .clickable { onSelect(v) }.padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(l, color = if (sel) c else MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal)
            }
        }
    }
}
