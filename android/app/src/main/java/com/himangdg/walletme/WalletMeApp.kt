package com.himangdg.walletme

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import com.himangdg.walletme.backup.Workers
import com.himangdg.walletme.data.AppDatabase
import com.himangdg.walletme.data.SettingsStore
import com.himangdg.walletme.data.WalletRepository
import com.himangdg.walletme.util.Security
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class WalletMeApp : Application() {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val settings by lazy { SettingsStore(this) }
    val security by lazy { Security(this) }
    val database by lazy { AppDatabase.get(this) }
    val repository by lazy { WalletRepository(this, database, settings) }

    override fun onCreate() {
        super.onCreate()
        createChannels()
        appScope.launch {
            runCatching {
                repository.ensureSeed()
                repository.processRecurring()
                repository.purgeOldTrash()
            }
        }
        Workers.schedule(this, settings.value)
    }

    private fun createChannels() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_REMINDER, "Pengingat mencatat", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Pengingat harian untuk mencatat transaksi"
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_INFO, "Info & anggaran", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Peringatan anggaran dan jatuh tempo hutang"
            }
        )
    }

    companion object {
        const val CHANNEL_REMINDER = "reminder"
        const val CHANNEL_INFO = "info"
    }
}
