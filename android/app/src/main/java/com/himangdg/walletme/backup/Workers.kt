package com.himangdg.walletme.backup

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.himangdg.walletme.MainActivity
import com.himangdg.walletme.R
import com.himangdg.walletme.WalletMeApp
import com.himangdg.walletme.data.AppSettings
import com.himangdg.walletme.data.TxType
import com.himangdg.walletme.util.Dates
import com.himangdg.walletme.util.Money
import com.himangdg.walletme.util.Period
import java.util.Calendar
import java.util.concurrent.TimeUnit

object Workers {
    private const val DAILY = "walletme_daily"
    private const val REMINDER = "walletme_reminder"

    fun schedule(context: Context, s: AppSettings) {
        val wm = WorkManager.getInstance(context)
        wm.enqueueUniquePeriodicWork(
            DAILY, ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<DailyWorker>(12, TimeUnit.HOURS).build()
        )
        scheduleReminder(context, s)
    }

    fun scheduleReminder(context: Context, s: AppSettings) {
        val wm = WorkManager.getInstance(context)
        if (!s.reminderEnabled) {
            wm.cancelUniqueWork(REMINDER); return
        }
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, s.reminderHour); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
            if (before(now)) add(Calendar.DAY_OF_MONTH, 1)
        }
        val delay = target.timeInMillis - now.timeInMillis
        wm.enqueueUniquePeriodicWork(
            REMINDER, ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<ReminderWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .build()
        )
    }

    fun canNotify(context: Context) = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun notify(context: Context, id: Int, channel: String, title: String, text: String) {
        if (!canNotify(context)) return
        val pi = PendingIntent.getActivity(
            context, id, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_wallet)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(id, n) }
    }
}

/** Tugas harian: transaksi berulang, cadangan otomatis, bersihkan tong sampah, cek anggaran. */
class DailyWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as WalletMeApp
        val repo = app.repository
        runCatching { repo.ensureSeed() }
        runCatching { repo.processRecurring() }
        runCatching { repo.purgeOldTrash() }
        val s = app.settings.value
        if (s.autoBackup && System.currentTimeMillis() - s.lastBackupAt > 20 * 3_600_000L) {
            BackupManager.autoBackup(app, repo)
        }
        runCatching { checkBudgets(app) }
        return Result.success()
    }

    private suspend fun checkBudgets(app: WalletMeApp) {
        val db = app.database
        val period = Period.current(app.settings.value.cycleStartDay)
        val lite = db.transactions().liteBetween(period.start, period.end)
        val budgets = db.budgets().all()
        if (budgets.isEmpty()) return
        val cats = db.categories().all().associateBy { it.id }
        val over = budgets.mapNotNull { b ->
            val spent = if (b.categoryId == null) lite.filter { it.type == TxType.EXPENSE }.sumOf { it.amount } + lite.sumOf { it.fee }
            else lite.filter { it.type == TxType.EXPENSE && it.categoryId == b.categoryId }.sumOf { it.amount }
            if (b.amount > 0 && spent >= b.amount) (b.categoryId?.let { cats[it]?.name } ?: "Total") to spent else null
        }
        if (over.isNotEmpty()) {
            Workers.notify(
                app, 2001, WalletMeApp.CHANNEL_INFO, "Anggaran terlampaui",
                over.joinToString("\n") { "${it.first}: ${Money.format(it.second)}" }
            )
        }
    }
}

class ReminderWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as WalletMeApp
        val now = System.currentTimeMillis()
        val today = app.database.transactions().liteBetween(Dates.startOfDay(now), Dates.endOfDay(now))
        val name = app.settings.value.userName.ifBlank { "Kak" }
        val text = if (today.isEmpty()) "Hai $name, belum ada catatan hari ini. Yuk catat pengeluaranmu biar keuangan tetap rapi."
        else "Hari ini sudah ${today.size} transaksi tercatat. Ada yang terlewat?"
        Workers.notify(app, 2002, WalletMeApp.CHANNEL_REMINDER, "Waktunya mencatat 📒", text)
        return Result.success()
    }
}
