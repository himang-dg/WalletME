package com.himangdg.walletme.data

import android.content.Context
import androidx.room.withTransaction
import com.himangdg.walletme.widget.BalanceWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import java.util.Calendar

/** Satu-satunya pintu ke data. Semua penulisan lewat sini supaya widget ikut diperbarui. */
class WalletRepository(
    private val context: Context,
    val db: AppDatabase,
    val settings: SettingsStore
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var widgetJob: Job? = null

    private val accountDao = db.accounts()
    private val categoryDao = db.categories()
    private val txDao = db.transactions()
    private val debtDao = db.debts()
    private val budgetDao = db.budgets()
    private val goalDao = db.goals()
    private val recurringDao = db.recurring()

    fun onChanged() {
        widgetJob?.cancel()
        widgetJob = scope.launch {
            delay(400)
            BalanceWidget.updateAll(context)
        }
    }

    suspend fun ensureSeed() {
        if (accountDao.count() == 0 && categoryDao.all().isEmpty()) {
            db.withTransaction {
                accountDao.insertAll(Seed.accounts())
                categoryDao.insertAll(Seed.categories())
            }
        }
    }

    // ---------------- Rekening ----------------
    val accounts: Flow<List<AccountWithBalance>> = accountDao.observeActive()
    val archivedAccounts: Flow<List<AccountWithBalance>> = accountDao.observeArchived()
    fun account(id: Long) = accountDao.observeOne(id)
    suspend fun accountsNow() = accountDao.activeNow()
    suspend fun getAccount(id: Long) = accountDao.get(id)

    suspend fun saveAccount(a: AccountEntity): Long {
        val id = if (a.id == 0L) accountDao.insert(a.copy(sortOrder = accountDao.maxSort() + 1))
        else { accountDao.update(a); a.id }
        onChanged(); return id
    }

    suspend fun setAccountArchived(id: Long, archived: Boolean) {
        accountDao.setArchived(id, archived); onChanged()
    }

    /** Ubah saldo awal supaya saldo sekarang = [actual], tanpa mengotori laporan. */
    suspend fun correctBalance(id: Long, current: Double, actual: Double) {
        val a = accountDao.get(id) ?: return
        accountDao.update(a.copy(initialBalance = a.initialBalance + (actual - current)))
        onChanged()
    }

    suspend fun moveAccount(id: Long, up: Boolean) {
        val list = accountDao.activeNow().map { it.account }.toMutableList()
        val i = list.indexOfFirst { it.id == id }
        val j = if (up) i - 1 else i + 1
        if (i < 0 || j !in list.indices) return
        java.util.Collections.swap(list, i, j)
        db.withTransaction { list.forEachIndexed { idx, acc -> accountDao.update(acc.copy(sortOrder = idx + 1)) } }
    }

    suspend fun deleteAccountForever(id: Long) {
        db.withTransaction {
            txDao.deleteByAccount(id)
            accountDao.delete(id)
            recurringDao.all().filter { it.accountId == id || it.toAccountId == id }.forEach { recurringDao.delete(it.id) }
            goalDao.all().filter { it.accountId == id }.forEach { goalDao.upsert(it.copy(accountId = null)) }
        }
        onChanged()
    }

    // ---------------- Kategori ----------------
    val categories: Flow<List<CategoryEntity>> = categoryDao.observeActive()
    val allCategories: Flow<List<CategoryEntity>> = categoryDao.observeAll()

    suspend fun saveCategory(c: CategoryEntity): Long {
        val id = if (c.id == 0L) categoryDao.insert(c.copy(sortOrder = categoryDao.maxSort(c.type) + 1))
        else { categoryDao.update(c); c.id }
        onChanged(); return id
    }

    suspend fun setCategoryArchived(id: Long, archived: Boolean) = categoryDao.setArchived(id, archived)
    suspend fun categoryUsage(id: Long) = categoryDao.usage(id)

    /** Pindahkan semua transaksi ke kategori lain lalu hapus kategori. */
    suspend fun mergeCategory(from: Long, to: Long) {
        db.withTransaction {
            txDao.moveCategory(from, to)
            budgetDao.all().filter { it.categoryId == from }.forEach { budgetDao.delete(it) }
            categoryDao.delete(from)
        }
        onChanged()
    }

    suspend fun deleteCategoryIfUnused(id: Long): Boolean {
        if (categoryDao.usage(id) > 0) return false
        budgetDao.all().filter { it.categoryId == id }.forEach { budgetDao.delete(it) }
        categoryDao.delete(id); return true
    }

    // ---------------- Transaksi ----------------
    fun rows(start: Long, end: Long) = txDao.observeRows(start, end)
    fun recent(limit: Int = 8) = txDao.observeRecent(limit)
    fun search(q: String) = txDao.search(q)
    fun rowsByAccount(id: Long) = txDao.observeByAccount(id)
    fun rowsByCategory(id: Long, start: Long, end: Long) = txDao.observeByCategory(id, start, end)
    fun lite(start: Long, end: Long) = txDao.observeLite(start, end)
    val trash = txDao.observeTrash()
    suspend fun getTx(id: Long) = txDao.get(id)

    suspend fun saveTx(t: TransactionEntity): Long {
        val id = if (t.id == 0L) txDao.insert(t) else { txDao.update(t.copy(updatedAt = System.currentTimeMillis())); t.id }
        onChanged(); return id
    }

    suspend fun deleteTx(id: Long) { txDao.softDelete(id); onChanged() }
    suspend fun restoreTx(id: Long) { txDao.restore(id); onChanged() }
    suspend fun purgeTx(id: Long) { txDao.purge(id); onChanged() }
    suspend fun emptyTrash() { txDao.emptyTrash(); onChanged() }
    suspend fun purgeOldTrash(days: Int = 30) = txDao.purgeOlderThan(System.currentTimeMillis() - days * 86_400_000L)

    // ---------------- Anggaran ----------------
    val budgets = budgetDao.observeAll()
    suspend fun saveBudget(b: BudgetEntity) {
        val existing = budgetDao.all().firstOrNull { it.categoryId == b.categoryId && it.id != b.id }
        if (existing != null) budgetDao.delete(existing)
        budgetDao.upsert(b)
    }
    suspend fun deleteBudget(b: BudgetEntity) = budgetDao.delete(b)

    // ---------------- Hutang & Piutang ----------------
    val debts = debtDao.observeAll()
    fun debt(id: Long) = debtDao.observeOne(id)
    fun payments(debtId: Long) = debtDao.observePayments(debtId)
    suspend fun getDebt(id: Long) = debtDao.get(id)

    private fun debtTxType(debtType: Int, kind: Int): Int = when {
        debtType == DebtType.HUTANG && kind == PayKind.PAY -> TxType.DEBT_OUT
        debtType == DebtType.HUTANG -> TxType.DEBT_IN
        kind == PayKind.PAY -> TxType.DEBT_IN
        else -> TxType.DEBT_OUT
    }

    suspend fun saveDebt(d: DebtEntity): Long {
        val id = db.withTransaction {
            val old = if (d.id != 0L) debtDao.get(d.id) else null
            val debtId = if (d.id == 0L) debtDao.insert(d) else d.id
            var txId = old?.transactionId
            val note = if (d.type == DebtType.HUTANG) "Pinjaman dari ${d.person}" else "Pinjaman ke ${d.person}"
            if (d.accountId != null) {
                val type = if (d.type == DebtType.HUTANG) TxType.DEBT_IN else TxType.DEBT_OUT
                val existing = txId?.let { txDao.get(it) }
                if (existing != null) {
                    txDao.update(existing.copy(type = type, amount = d.principal, accountId = d.accountId, date = d.startDate, note = note, deletedAt = null))
                } else {
                    txId = txDao.insert(TransactionEntity(type = type, amount = d.principal, accountId = d.accountId, note = note, date = d.startDate, debtId = debtId))
                }
            } else if (txId != null) {
                txDao.softDelete(txId); txId = null
            }
            debtDao.update(d.copy(id = debtId, transactionId = txId))
            debtId
        }
        onChanged(); return id
    }

    suspend fun addPayment(p: DebtPaymentEntity) {
        val d = debtDao.get(p.debtId) ?: return
        db.withTransaction {
            val txId = p.accountId?.let { acc ->
                val label = when {
                    d.type == DebtType.HUTANG && p.kind == PayKind.PAY -> "Bayar hutang ke ${d.person}"
                    d.type == DebtType.HUTANG -> "Tambah hutang dari ${d.person}"
                    p.kind == PayKind.PAY -> "Terima pelunasan dari ${d.person}"
                    else -> "Tambah pinjaman ke ${d.person}"
                }
                txDao.insert(
                    TransactionEntity(
                        type = debtTxType(d.type, p.kind), amount = p.amount, accountId = acc,
                        note = if (p.note.isBlank()) label else "$label • ${p.note}", date = p.date, debtId = d.id
                    )
                )
            }
            debtDao.insertPayment(p.copy(transactionId = txId))
        }
        onChanged()
    }

    suspend fun deletePayment(id: Long) {
        val p = debtDao.getPayment(id) ?: return
        db.withTransaction {
            p.transactionId?.let { txDao.softDelete(it) }
            debtDao.deletePayment(id)
        }
        onChanged()
    }

    suspend fun deleteDebt(id: Long) {
        db.withTransaction {
            txDao.softDeleteByDebt(id)
            debtDao.deletePaymentsOf(id)
            debtDao.delete(id)
        }
        onChanged()
    }

    // ---------------- Target tabungan ----------------
    val goals = goalDao.observeActive()
    suspend fun saveGoal(g: GoalEntity) = goalDao.upsert(g)
    suspend fun deleteGoal(id: Long) = goalDao.delete(id)

    suspend fun depositGoal(g: GoalEntity, amount: Double, fromAccount: Long?) {
        if (g.accountId != null && fromAccount != null && fromAccount != g.accountId) {
            saveTx(
                TransactionEntity(
                    type = TxType.TRANSFER, amount = amount, accountId = fromAccount,
                    toAccountId = g.accountId, note = "Setor target: ${g.name}"
                )
            )
        } else {
            goalDao.upsert(g.copy(saved = (g.saved + amount).coerceAtLeast(0.0)))
        }
    }

    // ---------------- Transaksi berulang ----------------
    val recurring = recurringDao.observeAll()
    suspend fun getRecurring(id: Long) = recurringDao.get(id)
    suspend fun saveRecurring(r: RecurringEntity) { recurringDao.upsert(r); processRecurring() }
    suspend fun deleteRecurring(id: Long) = recurringDao.delete(id)

    /** Buat transaksi untuk jadwal yang sudah jatuh tempo. Aman dipanggil berkali-kali. */
    suspend fun processRecurring(now: Long = System.currentTimeMillis()): Int {
        var created = 0
        db.withTransaction {
            for (r in recurringDao.due(now)) {
                var next = r.nextDate
                var guard = 0
                while (next <= now && guard < 400 && (r.endDate == null || next <= r.endDate)) {
                    txDao.insert(
                        TransactionEntity(
                            type = r.type, amount = r.amount, fee = r.fee, accountId = r.accountId,
                            toAccountId = r.toAccountId, categoryId = r.categoryId,
                            note = r.note, date = next, recurringId = r.id
                        )
                    )
                    created++; guard++
                    next = advance(next, r.freq)
                }
                val stillActive = r.endDate == null || next <= r.endDate
                recurringDao.upsert(r.copy(nextDate = next, active = stillActive))
            }
        }
        if (created > 0) onChanged()
        return created
    }

    fun advance(t: Long, freq: Int): Long = Calendar.getInstance().apply {
        timeInMillis = t
        when (freq) {
            Freq.DAILY -> add(Calendar.DAY_OF_MONTH, 1)
            Freq.WEEKLY -> add(Calendar.WEEK_OF_YEAR, 1)
            Freq.YEARLY -> add(Calendar.YEAR, 1)
            else -> add(Calendar.MONTH, 1)
        }
    }.timeInMillis
}
