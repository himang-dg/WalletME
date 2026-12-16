package com.himangdg.walletme

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.fragment.app.FragmentActivity
import com.himangdg.walletme.ui.AppRoot
import com.himangdg.walletme.ui.screens.LockScreen
import com.himangdg.walletme.ui.theme.WalletMeTheme
import com.himangdg.walletme.ui.theme.isAppDark
import com.himangdg.walletme.widget.BalanceWidget

/** FragmentActivity diperlukan agar BiometricPrompt (sidik jari) berfungsi. */
class MainActivity : FragmentActivity() {

    private val locked = mutableStateOf(false)
    private val quickAdd = mutableStateOf<String?>(null)
    private var stoppedAt = 0L
    private var skipLock = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as WalletMeApp
        locked.value = app.security.isPinEnabled
        quickAdd.value = intent?.getStringExtra(BalanceWidget.EXTRA_QUICK)

        setContent {
            val settings by app.settings.state.collectAsState()
            val dark = isAppDark(settings.themeMode)
            LaunchedEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            WalletMeTheme(mode = settings.themeMode, accent = settings.accent) {
                if (locked.value) {
                    LockScreen(activity = this, onUnlocked = { locked.value = false })
                } else {
                    AppRoot(
                        quickAdd = quickAdd.value,
                        onQuickConsumed = { quickAdd.value = null },
                        activity = this
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(BalanceWidget.EXTRA_QUICK)?.let { quickAdd.value = it }
    }

    override fun onStop() {
        super.onStop()
        stoppedAt = SystemClock.elapsedRealtime()
        BalanceWidget.updateAll(this)
    }

    override fun onStart() {
        super.onStart()
        val app = application as WalletMeApp
        if (skipLock) { skipLock = false; return }
        if (stoppedAt > 0 && app.security.isPinEnabled && !isChangingConfigurations) {
            val elapsed = (SystemClock.elapsedRealtime() - stoppedAt) / 1000
            if (elapsed >= app.settings.value.lockDelaySec) locked.value = true
        }
    }

    /** Dipanggil sebelum membuka pemilih file/izin agar tidak langsung terkunci saat kembali. */
    fun suppressNextLock() { skipLock = true }
}
