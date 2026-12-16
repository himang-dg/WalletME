package com.himangdg.walletme.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AppSettings(
    val userName: String = "",
    /** "dark", "amoled", "light", "system" */
    val themeMode: String = "dark",
    val accent: Int = 0,
    /** Tanggal awal periode (1..28). Misal 20 = periode 20 s/d 19 bulan berikutnya. */
    val cycleStartDay: Int = 1,
    val hideBalance: Boolean = false,
    val autoBackup: Boolean = true,
    val backupKeep: Int = 10,
    val backupTreeUri: String? = null,
    val lastBackupAt: Long = 0L,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 20,
    val lockDelaySec: Int = 30,
    val widgetHideAmount: Boolean = false,
    val onboarded: Boolean = false
)

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("walletme_settings", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(load())
    val state: StateFlow<AppSettings> = _state.asStateFlow()
    val value: AppSettings get() = _state.value

    private fun load() = AppSettings(
        userName = prefs.getString("userName", "") ?: "",
        themeMode = prefs.getString("themeMode", "dark") ?: "dark",
        accent = prefs.getInt("accent", 0),
        cycleStartDay = prefs.getInt("cycleStartDay", 1).coerceIn(1, 28),
        hideBalance = prefs.getBoolean("hideBalance", false),
        autoBackup = prefs.getBoolean("autoBackup", true),
        backupKeep = prefs.getInt("backupKeep", 10),
        backupTreeUri = prefs.getString("backupTreeUri", null),
        lastBackupAt = prefs.getLong("lastBackupAt", 0L),
        reminderEnabled = prefs.getBoolean("reminderEnabled", false),
        reminderHour = prefs.getInt("reminderHour", 20),
        lockDelaySec = prefs.getInt("lockDelaySec", 30),
        widgetHideAmount = prefs.getBoolean("widgetHideAmount", false),
        onboarded = prefs.getBoolean("onboarded", false)
    )

    fun update(block: (AppSettings) -> AppSettings) {
        val s = block(_state.value)
        prefs.edit()
            .putString("userName", s.userName)
            .putString("themeMode", s.themeMode)
            .putInt("accent", s.accent)
            .putInt("cycleStartDay", s.cycleStartDay.coerceIn(1, 28))
            .putBoolean("hideBalance", s.hideBalance)
            .putBoolean("autoBackup", s.autoBackup)
            .putInt("backupKeep", s.backupKeep)
            .putString("backupTreeUri", s.backupTreeUri)
            .putLong("lastBackupAt", s.lastBackupAt)
            .putBoolean("reminderEnabled", s.reminderEnabled)
            .putInt("reminderHour", s.reminderHour)
            .putInt("lockDelaySec", s.lockDelaySec)
            .putBoolean("widgetHideAmount", s.widgetHideAmount)
            .putBoolean("onboarded", s.onboarded)
            .apply()
        _state.value = s
    }
}
