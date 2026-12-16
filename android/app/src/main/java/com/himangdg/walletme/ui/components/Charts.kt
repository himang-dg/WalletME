package com.himangdg.walletme.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.himangdg.walletme.ui.theme.LocalFin

data class BarGroup(val label: String, val income: Double, val expense: Double, val highlight: Boolean = false)

/** Grafik batang ganda: pemasukan vs pengeluaran per periode. */
@Composable
fun IncomeExpenseBars(data: List<BarGroup>, modifier: Modifier = Modifier, height: Dp = 170.dp) {
    val f = LocalFin.current
    val grid = MaterialTheme.colorScheme.outlineVariant
    val anim = remember(data) { Animatable(0f) }
    LaunchedEffect(data) { anim.animateTo(1f, tween(800)) }
    val max = (data.maxOfOrNull { maxOf(it.income, it.expense) } ?: 0.0).coerceAtLeast(1.0)
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(height)) {
            val n = data.size.coerceAtLeast(1)
            val slot = size.width / n
            val barW = (slot * 0.26f).coerceAtMost(22.dp.toPx())
            for (i in 0..3) {
                val y = size.height * i / 3f
                drawLine(grid, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            }
            data.forEachIndexed { i, g ->
                val cx = slot * i + slot / 2
                val hi = (g.income / max * size.height * anim.value).toFloat()
                val he = (g.expense / max * size.height * anim.value).toFloat()
                val alpha = if (g.highlight) 1f else 0.55f
                drawRoundRect(
                    f.income.copy(alpha = alpha), Offset(cx - barW - 2, size.height - hi), Size(barW, hi),
                    CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
                drawRoundRect(
                    f.expense.copy(alpha = alpha), Offset(cx + 2, size.height - he), Size(barW, he),
                    CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
            }
        }
        Row(Modifier.fillMaxWidth()) {
            data.forEach { g ->
                Text(
                    g.label, modifier = Modifier.weight(1f), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (g.highlight) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (g.highlight) FontWeight.Bold else FontWeight.Normal
                )
            }
        }
    }
}

data class Slice(val value: Double, val color: Color)

@Composable
fun DonutChart(slices: List<Slice>, centerTop: String, centerBottom: String, modifier: Modifier = Modifier, size: Dp = 180.dp) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    val anim = remember(slices) { Animatable(0f) }
    LaunchedEffect(slices) { anim.animateTo(1f, tween(900)) }
    val total = slices.sumOf { it.value }.coerceAtLeast(0.0001)
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val stroke = 22.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
            var start = -90f
            slices.forEach { s ->
                val sweep = (s.value / total * 360f * anim.value).toFloat()
                if (sweep > 0.5f) {
                    drawArc(s.color, start, (sweep - 1.2f).coerceAtLeast(0.5f), false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
                }
                start += sweep
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(centerTop, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(centerBottom, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}

/** Bar rasio horizontal pemasukan vs pengeluaran (berapa % pemasukan terpakai). */
@Composable
fun RatioBar(income: Double, expense: Double, modifier: Modifier = Modifier) {
    val f = LocalFin.current
    val total = (income + expense).coerceAtLeast(0.0001)
    val incFrac = (income / total).toFloat()
    Canvas(modifier.fillMaxWidth().height(14.dp)) {
        val r = CornerRadius(size.height / 2, size.height / 2)
        drawRoundRect(f.expense, Offset.Zero, size, r)
        if (incFrac > 0f) drawRoundRect(f.income, Offset.Zero, Size(size.width * incFrac, size.height), r)
    }
}
