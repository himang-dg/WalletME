package com.himangdg.walletme.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class Accent(val label: String, val primary: Long, val secondary: Long, val tertiary: Long) {
    EMERALD("Emerald", 0xFF34D399, 0xFF22D3EE, 0xFFFBBF24),
    OCEAN("Samudra", 0xFF60A5FA, 0xFF818CF8, 0xFF34D399),
    VIOLET("Violet", 0xFFA78BFA, 0xFFF472B6, 0xFF22D3EE),
    AMBER("Emas", 0xFFFBBF24, 0xFFFB923C, 0xFF34D399),
    ROSE("Mawar", 0xFFFB7185, 0xFFF472B6, 0xFFA78BFA),
    TEAL("Toska", 0xFF2DD4BF, 0xFF38BDF8, 0xFFFBBF24)
}

/** Warna semantik keuangan (sama di semua tema). */
data class FinColors(
    val income: Color,
    val expense: Color,
    val transfer: Color,
    val debt: Color,
    val cardGradient: List<Color>,
    val isDark: Boolean
)

val LocalFin = staticCompositionLocalOf {
    FinColors(Color(0xFF4ADE80), Color(0xFFF87171), Color(0xFF60A5FA), Color(0xFFFBBF24), listOf(Color(0xFF065F46), Color(0xFF0F766E)), true)
}

private fun darkScheme(a: Accent, amoled: Boolean): ColorScheme {
    val bg = if (amoled) Color(0xFF000000) else Color(0xFF0B1016)
    val surface = if (amoled) Color(0xFF000000) else Color(0xFF0B1016)
    return darkColorScheme(
        primary = Color(a.primary),
        onPrimary = Color(0xFF06121A),
        primaryContainer = Color(a.primary).copy(alpha = 0.22f),
        onPrimaryContainer = Color(a.primary),
        secondary = Color(a.secondary),
        onSecondary = Color(0xFF06121A),
        secondaryContainer = Color(a.secondary).copy(alpha = 0.20f),
        onSecondaryContainer = Color(0xFFE2E8F0),
        tertiary = Color(a.tertiary),
        background = bg,
        onBackground = Color(0xFFE6EDF5),
        surface = surface,
        onSurface = Color(0xFFE6EDF5),
        surfaceVariant = if (amoled) Color(0xFF141414) else Color(0xFF1A2330),
        onSurfaceVariant = Color(0xFF94A3B8),
        surfaceContainerLowest = if (amoled) Color(0xFF000000) else Color(0xFF080C11),
        surfaceContainerLow = if (amoled) Color(0xFF0A0A0A) else Color(0xFF111821),
        surfaceContainer = if (amoled) Color(0xFF0E0E0E) else Color(0xFF131B25),
        surfaceContainerHigh = if (amoled) Color(0xFF151515) else Color(0xFF18212C),
        surfaceContainerHighest = if (amoled) Color(0xFF1C1C1C) else Color(0xFF1E2834),
        surfaceBright = Color(0xFF263241),
        outline = Color(0xFF334155),
        outlineVariant = Color(0xFF243041),
        error = Color(0xFFF87171),
        onError = Color(0xFF1F0707),
        inverseSurface = Color(0xFFE2E8F0),
        inverseOnSurface = Color(0xFF0F172A),
        scrim = Color(0xCC000000)
    )
}

private fun lightScheme(a: Accent): ColorScheme {
    val p = Color(a.primary)
    return lightColorScheme(
        primary = darken(p),
        onPrimary = Color.White,
        primaryContainer = p.copy(alpha = 0.18f),
        onPrimaryContainer = darken(p),
        secondary = darken(Color(a.secondary)),
        secondaryContainer = Color(a.secondary).copy(alpha = 0.18f),
        tertiary = darken(Color(a.tertiary)),
        background = Color(0xFFF6F8FB),
        surface = Color(0xFFF6F8FB),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFF1F4F8),
        surfaceContainer = Color(0xFFECF0F5),
        surfaceContainerHigh = Color(0xFFE6EBF1),
        surfaceContainerHighest = Color.White,
        surfaceVariant = Color(0xFFE6EBF1),
        onSurfaceVariant = Color(0xFF64748B),
        outlineVariant = Color(0xFFDCE3EC)
    )
}

private fun darken(c: Color) = Color(red = c.red * 0.62f, green = c.green * 0.62f, blue = c.blue * 0.62f, alpha = 1f)

private val AppTypography = Typography().let { t ->
    t.copy(
        headlineLarge = t.headlineLarge.copy(fontWeight = FontWeight.Bold),
        headlineMedium = t.headlineMedium.copy(fontWeight = FontWeight.Bold),
        headlineSmall = t.headlineSmall.copy(fontWeight = FontWeight.Bold),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = t.labelLarge.copy(fontWeight = FontWeight.SemiBold)
    )
}

val MoneyStyle = TextStyle(fontWeight = FontWeight.Bold, fontSize = 30.sp, letterSpacing = (-0.5).sp)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun isAppDark(mode: String): Boolean = when (mode) {
    "light" -> false
    "system" -> isSystemInDarkTheme()
    else -> true
}

@Composable
fun WalletMeTheme(mode: String, accent: Int, content: @Composable () -> Unit) {
    val dark = isAppDark(mode)
    val a = Accent.entries.getOrElse(accent) { Accent.EMERALD }
    val scheme = if (dark) darkScheme(a, mode == "amoled") else lightScheme(a)
    val fin = if (dark) FinColors(
        income = Color(0xFF4ADE80), expense = Color(0xFFF87171), transfer = Color(0xFF60A5FA), debt = Color(0xFFFBBF24),
        cardGradient = listOf(Color(a.primary).copy(alpha = 0.95f), Color(a.secondary).copy(alpha = 0.75f)), isDark = true
    ) else FinColors(
        income = Color(0xFF16A34A), expense = Color(0xFFDC2626), transfer = Color(0xFF2563EB), debt = Color(0xFFD97706),
        cardGradient = listOf(darken(Color(a.primary)), darken(Color(a.secondary))), isDark = false
    )
    androidx.compose.runtime.CompositionLocalProvider(LocalFin provides fin) {
        MaterialTheme(colorScheme = scheme, typography = AppTypography, shapes = AppShapes, content = content)
    }
}
