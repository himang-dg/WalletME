package com.himangdg.walletme.backup

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import androidx.room.withTransaction
import com.himangdg.walletme.data.AccType
import com.himangdg.walletme.data.AccountEntity
import com.himangdg.walletme.data.CatType
import com.himangdg.walletme.data.CategoryEntity
import com.himangdg.walletme.data.DebtEntity
import com.himangdg.walletme.data.DebtPaymentEntity
import com.himangdg.walletme.data.DebtType
import com.himangdg.walletme.data.PayKind
import com.himangdg.walletme.data.TransactionEntity
import com.himangdg.walletme.data.TxType
import com.himangdg.walletme.data.WalletRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Impor database aplikasi DompetKu lama (MyWallet.db, SQLite) ke WalletMe.
 * Saldo awal, transfer, biaya admin, hutang-piutang & cicilan ikut dipetakan.
 */
object DompetKuImporter {

    data class Result(val accounts: Int, val categories: Int, val transactions: Int, val debts: Int)

    fun looksLikeSqlite(context: Context, uri: Uri): Boolean = runCatching {
        context.contentResolver.openInputStream(uri)!!.use { s ->
            val head = ByteArray(16); s.read(head); String(head, Charsets.US_ASCII).startsWith("SQLite format 3")
        }
    }.getOrDefault(false)

    private val fmtDT = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
    private val fmtD = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    private fun parseDate(s: String?): Long {
        if (s.isNullOrBlank()) return System.currentTimeMillis()
        return runCatching { fmtDT.parse(s)!!.time }.recoverCatching { fmtD.parse(s)!!.time }.getOrDefault(System.currentTimeMillis())
    }

    private fun parseColor(s: String?, fallback: Long): Long = runCatching {
        val hex = s!!.trim().removePrefix("#")
        val v = hex.toLong(16)
        if (hex.length <= 6) 0xFF000000 or v else v
    }.getOrDefault(fallback)

    private fun Cursor.str(col: String): String? { val i = getColumnIndex(col); return if (i < 0 || isNull(i)) null else getString(i) }
    private fun Cursor.lng(col: String): Long { val i = getColumnIndex(col); return if (i < 0 || isNull(i)) 0L else getLong(i) }
    private fun Cursor.dbl(col: String): Double { val i = getColumnIndex(col); return if (i < 0 || isNull(i)) 0.0 else getDouble(i) }

    private fun accIcon(name: String, icon: String?): Pair<String, String> {
        val n = (name + " " + (icon ?: "")).lowercase()
        return when {
            listOf("tabung", "saving").any { it in n } -> AccType.SAVINGS to "savings"
            listOf("kredit", "credit").any { it in n } -> AccType.CREDIT to "card"
            listOf("paylater", "kredivo", "akulaku").any { it in n } -> AccType.PAYLATER to "paylater"
            listOf("gopay", "ovo", "dana", "shopee", "linkaja", "wallet").any { it in n } -> AccType.EWALLET to "phone"
            listOf("bank", "bca", "bri", "bni", "mandiri", "bsi", "jago", "seabank").any { it in n } -> AccType.BANK to "bank"
            else -> AccType.CASH to "wallet"
        }
    }

    suspend fun importDb(context: Context, repo: WalletRepository, uri: Uri): Result = withContext(Dispatchers.IO) {
        val tmp = File(context.cacheDir, "dompetku_import.db")
        context.contentResolver.openInputStream(uri)!!.use { input -> tmp.outputStream().use { input.copyTo(it) } }
        val src = SQLiteDatabase.openDatabase(tmp.path, null, SQLiteDatabase.OPEN_READONLY)
        try {
            BackupManager.autoBackup(context, repo, "sebelum_impor")
            val db = repo.db

            // ---- Baca semua tabel sumber ----
            data class OAcc(val id: Long, val name: String, val icon: String?, val color: String?, val active: Boolean)
            data class OCat(val id: Long, val name: String, val sign: String, val color: String?, val active: Boolean)
            data class OHist(
                val id: Long, val cat: Long, val acc: Long, val transfer: Long, val amount: Double,
                val dateTime: String?, val note: String, val sign: String, val debt: Long, val debtTrans: Long
            )
            data class OTrf(val id: Long, val src: Long, val dest: Long, val amount: Double, val dt: String?)
            data class ODebt(val id: Long, val acc: Long, val name: String, val amount: Double, val note: String, val start: String?, val end: String?, val type: Int)
            data class ODT(val id: Long, val debt: Long, val acc: Long, val amount: Double, val note: String, val dt: String?, val type: Int)

            val accs = mutableListOf<OAcc>()
            src.rawQuery("SELECT * FROM Account", null).use { c ->
                while (c.moveToNext()) accs += OAcc(c.lng("account_id"), c.str("account_name") ?: "Rekening", c.str("account_icon"), c.str("account_color"), c.lng("account_active") == 1L)
            }
            val cats = mutableListOf<OCat>()
            src.rawQuery("SELECT * FROM Category", null).use { c ->
                while (c.moveToNext()) cats += OCat(c.lng("category_id"), c.str("category_name") ?: "Kategori", c.str("category_sign") ?: "-", c.str("category_color"), c.lng("category_active") == 1L)
            }
            val hist = mutableListOf<OHist>()
            src.rawQuery("SELECT * FROM History", null).use { c ->
                while (c.moveToNext()) hist += OHist(
                    c.lng("history_id"), c.lng("history_category_id"), c.lng("history_account_id"), c.lng("history_transfer_id"),
                    c.dbl("history_amount"), c.str("history_date_time") ?: c.str("history_date"), c.str("history_note") ?: "",
                    c.str("history_sign") ?: "-", c.lng("history_debt_id"), c.lng("history_debt_trans_id")
                )
            }
            val trfs = mutableListOf<OTrf>()
            runCatching {
                src.rawQuery("SELECT * FROM HistoryTransfer", null).use { c ->
                    while (c.moveToNext()) trfs += OTrf(c.lng("transfer_id"), c.lng("transfer_src_account_id"), c.lng("transfer_dest_account_id"), c.dbl("transfer_amount"), c.str("transfer_datetime") ?: c.str("transfer_date"))
                }
            }
            val debts = mutableListOf<ODebt>()
            runCatching {
                src.rawQuery("SELECT * FROM Debt", null).use { c ->
                    while (c.moveToNext()) debts += ODebt(c.lng("debt_id"), c.lng("debt_account_id"), c.str("debt_name") ?: "-", c.dbl("debt_amount"), c.str("debt_note") ?: "", c.str("debt_start_date_time"), c.str("debt_end_date_time"), c.lng("debt_type").toInt())
                }
            }
            val dts = mutableListOf<ODT>()
            runCatching {
                src.rawQuery("SELECT * FROM DebtTrans", null).use { c ->
                    while (c.moveToNext()) dts += ODT(c.lng("debt_trans_id"), c.lng("debt_trans_debt_id"), c.lng("debt_trans_account_id"), c.dbl("debt_trans_amount"), c.str("debt_trans_note") ?: "", c.str("debt_trans_date_time"), c.lng("debt_trans_type").toInt())
                }
            }

            var txCount = 0
            db.withTransaction {
                db.transactions().clear(); db.accounts().clear(); db.categories().clear()
                db.debts().clearPayments(); db.debts().clear(); db.budgets().clear(); db.goals().clear(); db.recurring().clear()

                // Saldo awal (kategori 8) masuk ke saldo awal rekening
                val initial = hist.filter { it.cat == 8L }.groupBy { it.acc }
                    .mapValues { (_, l) -> l.sumOf { if (it.sign == "+") it.amount else -it.amount } }

                val accMap = HashMap<Long, Long>()
                accs.forEachIndexed { i, a ->
                    val (type, icon) = accIcon(a.name, a.icon)
                    accMap[a.id] = db.accounts().insert(
                        AccountEntity(
                            name = a.name, type = type, icon = icon, color = parseColor(a.color, 0xFF34D399),
                            initialBalance = initial[a.id] ?: 0.0, includeInTotal = AccType.defaultIncluded(type),
                            archived = !a.active, sortOrder = i + 1
                        )
                    )
                }

                val catMap = HashMap<Long, Long>()
                cats.filter { it.id > 10 }.forEachIndexed { i, c ->
                    catMap[c.id] = db.categories().insert(
                        CategoryEntity(
                            name = c.name, type = if (c.sign == "+") CatType.INCOME else CatType.EXPENSE,
                            icon = if (c.sign == "+") "income" else "category", color = parseColor(c.color, 0xFF94A3B8),
                            archived = !c.active, sortOrder = i
                        )
                    )
                }
                val adminCat = db.categories().insert(CategoryEntity(name = "Biaya Admin", type = CatType.EXPENSE, icon = "receipt", color = 0xFF94A3B8, sortOrder = 90))
                val miscInc = db.categories().insert(CategoryEntity(name = "Pemasukan Lain", type = CatType.INCOME, icon = "more", color = 0xFF94A3B8, sortOrder = 99))
                val miscExp = db.categories().insert(CategoryEntity(name = "Pengeluaran Lain", type = CatType.EXPENSE, icon = "more", color = 0xFF64748B, sortOrder = 99))

                // Transfer + biaya admin yang menempel
                val feeByTransfer = hist.filter { it.cat == 3L && it.transfer != 0L }.groupBy { it.transfer }.mapValues { (_, l) -> l.sumOf { it.amount } }
                for (t in trfs) {
                    val from = accMap[t.src] ?: continue
                    val to = accMap[t.dest] ?: continue
                    db.transactions().insert(
                        TransactionEntity(type = TxType.TRANSFER, amount = t.amount, fee = feeByTransfer[t.id] ?: 0.0, accountId = from, toAccountId = to, date = parseDate(t.dt))
                    )
                    txCount++
                }

                // Hutang
                val debtMap = HashMap<Long, Long>()
                for (d in debts) {
                    val acc = accMap[d.acc]
                    val type = if (d.type == 2) DebtType.PIUTANG else DebtType.HUTANG
                    val end = d.end?.let { parseDate(it) }
                    debtMap[d.id] = db.debts().insert(
                        DebtEntity(
                            type = type, person = d.name, principal = d.amount, note = d.note, startDate = parseDate(d.start),
                            dueDate = end?.takeIf { it > parseDate(d.start) }, accountId = acc
                        )
                    )
                }

                val txByOld = HashMap<Long, Long>()
                for (h in hist) {
                    if (h.cat == 1L || h.cat == 2L || h.cat == 8L) continue
                    if (h.cat == 3L && h.transfer != 0L) continue
                    val acc = accMap[h.acc] ?: continue
                    val debtNew = if (h.debt != 0L) debtMap[h.debt] else null
                    val (type, cat) = when (h.cat) {
                        4L, 5L, 9L -> TxType.DEBT_IN to null
                        6L, 7L, 10L -> TxType.DEBT_OUT to null
                        3L -> TxType.EXPENSE to adminCat
                        else -> if (h.sign == "+") TxType.INCOME to (catMap[h.cat] ?: miscInc) else TxType.EXPENSE to (catMap[h.cat] ?: miscExp)
                    }
                    txByOld[h.id] = db.transactions().insert(
                        TransactionEntity(type = type, amount = h.amount, accountId = acc, categoryId = cat, note = h.note, date = parseDate(h.dateTime), debtId = debtNew)
                    )
                    txCount++
                }

                // Hubungkan transaksi awal hutang
                for (d in debts) {
                    val newId = debtMap[d.id] ?: continue
                    val first = hist.firstOrNull { it.debt == d.id && it.debtTrans == 0L }?.let { txByOld[it.id] }
                    val e = db.debts().get(newId) ?: continue
                    db.debts().update(e.copy(transactionId = first))
                }
                // Cicilan
                for (p in dts) {
                    val debtNew = debtMap[p.debt] ?: continue
                    val txId = hist.firstOrNull { it.debtTrans == p.id }?.let { txByOld[it.id] }
                    db.debts().insertPayment(
                        DebtPaymentEntity(
                            debtId = debtNew, kind = if (p.type == 1 || p.type == 2) PayKind.PAY else PayKind.ADD,
                            amount = p.amount, date = parseDate(p.dt), note = p.note, accountId = accMap[p.acc], transactionId = txId
                        )
                    )
                }
            }
            repo.onChanged()
            Result(accs.size, cats.count { it.id > 10 }, txCount, debts.size)
        } finally {
            src.close()
            tmp.delete()
        }
    }
}
