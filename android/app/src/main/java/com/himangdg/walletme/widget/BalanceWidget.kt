package com.himangdg.walletme.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.himangdg.walletme.MainActivity
import com.himangdg.walletme.R
import com.himangdg.walletme.WalletMeApp
import com.himangdg.walletme.data.TxType
import com.himangdg.walletme.util.Money
import com.himangdg.walletme.util.Period
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Widget layar utama: saldo tersedia, pemasukan & pengeluaran periode, tombol catat cepat. */
class BalanceWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        scope.launch {
            try { render(context, manager, ids) } finally { pending.finish() }
        }
    }

    companion object {
        const val EXTRA_QUICK = "quick_add"
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun updateAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, BalanceWidget::class.java))
            if (ids.isEmpty()) return
            scope.launch { render(context, mgr, ids) }
        }

        private suspend fun render(context: Context, mgr: AppWidgetManager, ids: IntArray) {
            val app = context.applicationContext as WalletMeApp
            val s = app.settings.value
            val accounts = runCatching { app.database.accounts().activeNow() }.getOrDefault(emptyList())
            val balance = accounts.filter { it.account.includeInTotal }.sumOf { it.balance }
            val p = Period.current(s.cycleStartDay)
            val lite = runCatching { app.database.transactions().liteBetween(p.start, p.end) }.getOrDefault(emptyList())
            val inc = lite.filter { it.type == TxType.INCOME }.sumOf { it.amount }
            val exp = lite.filter { it.type == TxType.EXPENSE }.sumOf { it.amount } + lite.sumOf { it.fee }
            val hide = s.widgetHideAmount || s.hideBalance

            for (id in ids) {
                val v = RemoteViews(context.packageName, R.layout.widget_balance)
                v.setTextViewText(R.id.w_balance, if (hide) Money.hidden() else Money.format(balance))
                v.setTextViewText(R.id.w_income, "▲ " + if (hide) "••••" else Money.compact(inc))
                v.setTextViewText(R.id.w_expense, "▼ " + if (hide) "••••" else Money.compact(exp))
                v.setTextViewText(R.id.w_period, p.label)
                v.setOnClickPendingIntent(R.id.widget_root, intent(context, 0, null))
                v.setOnClickPendingIntent(R.id.w_add_expense, intent(context, 1, "expense"))
                v.setOnClickPendingIntent(R.id.w_add_income, intent(context, 2, "income"))
                mgr.updateAppWidget(id, v)
            }
        }

        private fun intent(context: Context, code: Int, quick: String?): PendingIntent {
            val i = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                if (quick != null) putExtra(EXTRA_QUICK, quick)
                action = "walletme.widget.$code"
            }
            return PendingIntent.getActivity(context, code, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }
    }
}
