package com.himangdg.walletme.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import com.himangdg.walletme.R
import com.himangdg.walletme.ui.components.walletApp
import kotlinx.coroutines.delay

@Composable
fun LockScreen(activity: FragmentActivity, onUnlocked: () -> Unit) {
    val app = walletApp()
    val sec = app.security
    val name = app.settings.state.collectAsState().value.userName
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var lockLeft by remember { mutableIntStateOf(sec.lockoutSecondsLeft()) }
    val len = sec.pinLength
    val bioAvailable = remember { sec.biometricEnabled && sec.canUseBiometric(activity) }

    LaunchedEffect(Unit) { if (bioAvailable) sec.promptBiometric(activity) { onUnlocked() } }
    LaunchedEffect(lockLeft) {
        if (lockLeft > 0) { delay(1000); lockLeft = sec.lockoutSecondsLeft() }
    }

    fun press(d: String) {
        if (lockLeft > 0 || pin.length >= len) return
        pin += d
        error = null
        if (pin.length == len) {
            if (sec.verify(pin)) onUnlocked()
            else {
                pin = ""
                lockLeft = sec.lockoutSecondsLeft()
                error = if (lockLeft > 0) "Terlalu banyak percobaan" else "PIN salah, coba lagi"
            }
        }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().systemBarsPadding().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painterResource(R.drawable.logo_mascot), null,
                Modifier.size(96.dp).clip(CircleShape)
            )
            Spacer(Modifier.height(12.dp))
            Text("WalletMe", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
            Text(if (name.isBlank()) "Masukkan PIN untuk membuka" else "Hai $name, masukkan PIN", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(28.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                repeat(len) { i ->
                    Box(
                        Modifier.size(16.dp).clip(CircleShape).background(
                            if (i < pin.length) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                        )
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                when {
                    lockLeft > 0 -> "Coba lagi dalam $lockLeft detik"
                    error != null -> error!!
                    else -> " "
                },
                color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelLarge
            )
            Spacer(Modifier.height(20.dp))
            NumPad(
                onDigit = { press(it) },
                onDelete = { if (pin.isNotEmpty()) pin = pin.dropLast(1) },
                extra = if (bioAvailable) ({ sec.promptBiometric(activity) { onUnlocked() } }) else null
            )
            Spacer(Modifier.height(24.dp))
            Text("by Himang_dg", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun NumPad(onDigit: (String) -> Unit, onDelete: () -> Unit, extra: (() -> Unit)?) {
    val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("X", "0", "<"))
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        rows.forEach { r ->
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                r.forEach { k ->
                    Box(
                        Modifier.size(72.dp).clip(CircleShape)
                            .background(if (k == "X" || k == "<") Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHigh)
                            .clickable(enabled = k != "X" || extra != null) {
                                when (k) {
                                    "<" -> onDelete()
                                    "X" -> extra?.invoke()
                                    else -> onDigit(k)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        when (k) {
                            "<" -> Icon(Icons.AutoMirrored.Filled.Backspace, "Hapus")
                            "X" -> if (extra != null) Icon(Icons.Filled.Fingerprint, "Sidik jari", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp)) else Spacer(Modifier.size(1.dp))
                            else -> Text(k, fontSize = 26.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }
    }
}

/** Dialog membuat / mengganti PIN (4–6 digit, dua kali konfirmasi). */
@Composable
fun PinSetupDialog(onDismiss: () -> Unit, onSet: (String) -> Unit) {
    var first by remember { mutableStateOf<String?>(null) }
    var pin by remember { mutableStateOf("") }
    var len by remember { mutableIntStateOf(4) }
    var err by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            if (first == null) TextButton(onClick = { len = if (len == 4) 6 else 4; pin = "" }) { Text(if (len == 4) "Pakai 6 digit" else "Pakai 4 digit") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
        title = { Text(if (first == null) "Buat PIN baru ($len digit)" else "Ulangi PIN") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    repeat(len) { i ->
                        Box(Modifier.size(14.dp).clip(CircleShape).background(if (i < pin.length) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant))
                    }
                }
                Text(err ?: " ", color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 8.dp))
                NumPad(
                    onDigit = { d ->
                        if (pin.length < len) pin += d
                        if (pin.length == len) {
                            val f = first
                            if (f == null) { first = pin; pin = ""; err = null }
                            else if (f == pin) { onSet(pin); onDismiss() }
                            else { err = "PIN tidak sama, ulangi"; first = null; pin = "" }
                        }
                    },
                    onDelete = { if (pin.isNotEmpty()) pin = pin.dropLast(1) },
                    extra = null
                )
            }
        }
    )
}
