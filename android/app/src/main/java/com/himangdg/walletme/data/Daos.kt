package com.himangdg.walletme.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

private const val BALANCE_SQL = """
    a.initialBalance
    + COALESCE((SELECT SUM(CASE
            WHEN t.type IN (1,4) THEN t.amount
            WHEN t.type IN (2,5) THEN -t.amount
            WHEN t.type = 3 THEN -(t.amount + t.fee)
            ELSE 0 END)
        FROM transactions t WHERE t.accountId = a.id AND t.deletedAt IS NULL), 0)
    + COALESCE((SELECT SUM(t2.amount) FROM transactions t2
        WHERE t2.toAccountId = a.id AND t2.type = 3 AND t2.deletedAt IS NULL), 0)
"""

private const val ROW_SQL = """
    SELECT t.*, a.name AS accountName, a.icon AS accountIcon, a.color AS accountColor,
           b.name AS toAccountName, c.name AS categoryName, c.icon AS categoryIcon, c.color AS categoryColor
    FROM transactions t
    LEFT JOIN accounts a ON a.id = t.accountId
    LEFT JOIN accounts b ON b.id = t.toAccountId
    LEFT JOIN categories c ON c.id = t.categoryId
"""

@Dao
interface AccountDao {
    @Query("SELECT a.*, ($BALANCE_SQL) AS balance FROM accounts a WHERE a.archived = 0 ORDER BY a.sortOrder, a.id")
    fun observeActive(): Flow<List<AccountWithBalance>>

    @Query("SELECT a.*, ($BALANCE_SQL) AS balance FROM accounts a WHERE a.archived = 1 ORDER BY a.name")
    fun observeArchived(): Flow<List<AccountWithBalance>>

    @Query("SELECT a.*, ($BALANCE_SQL) AS balance FROM accounts a WHERE a.id = :id")
    fun observeOne(id: Long): Flow<AccountWithBalance?>

    @Query("SELECT a.*, ($BALANCE_SQL) AS balance FROM accounts a WHERE a.archived = 0 ORDER BY a.sortOrder, a.id")
    suspend fun activeNow(): List<AccountWithBalance>

    @Query("SELECT * FROM accounts")
    suspend fun all(): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE id = :id")
    suspend fun get(id: Long): AccountEntity?

    @Query("SELECT COUNT(*) FROM accounts")
    suspend fun count(): Int

    @Query("SELECT COALESCE(MAX(sortOrder),0) FROM accounts")
    suspend fun maxSort(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(a: AccountEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(list: List<AccountEntity>)

    @Update
    suspend fun update(a: AccountEntity)

    @Query("UPDATE accounts SET archived = :archived WHERE id = :id")
    suspend fun setArchived(id: Long, archived: Boolean)

    @Query("DELETE FROM accounts WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM accounts")
    suspend fun clear()
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories WHERE archived = 0 ORDER BY type, sortOrder, name")
    fun observeActive(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY type, archived, sortOrder, name")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories")
    suspend fun all(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun get(id: Long): CategoryEntity?

    @Query("SELECT * FROM categories WHERE type = :type AND name = :name LIMIT 1")
    suspend fun findByName(type: Int, name: String): CategoryEntity?

    @Query("SELECT COUNT(*) FROM transactions WHERE categoryId = :id")
    suspend fun usage(id: Long): Int

    @Query("SELECT COALESCE(MAX(sortOrder),0) FROM categories WHERE type = :type")
    suspend fun maxSort(type: Int): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(c: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(list: List<CategoryEntity>)

    @Update
    suspend fun update(c: CategoryEntity)

    @Query("UPDATE categories SET archived = :archived WHERE id = :id")
    suspend fun setArchived(id: Long, archived: Boolean)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM categories")
    suspend fun clear()
}

@Dao
interface TransactionDao {
    @Query("$ROW_SQL WHERE t.deletedAt IS NULL AND t.date BETWEEN :start AND :end ORDER BY t.date DESC, t.id DESC")
    fun observeRows(start: Long, end: Long): Flow<List<TxRow>>

    @Query("$ROW_SQL WHERE t.deletedAt IS NULL ORDER BY t.date DESC, t.id DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<TxRow>>

    @Query(
        "$ROW_SQL WHERE t.deletedAt IS NULL AND (t.note LIKE '%' || :q || '%' OR c.name LIKE '%' || :q || '%' " +
            "OR a.name LIKE '%' || :q || '%' OR b.name LIKE '%' || :q || '%' OR CAST(t.amount AS TEXT) LIKE '%' || :q || '%') " +
            "ORDER BY t.date DESC, t.id DESC LIMIT 500"
    )
    fun search(q: String): Flow<List<TxRow>>

    @Query("$ROW_SQL WHERE t.deletedAt IS NULL AND (t.accountId = :accountId OR t.toAccountId = :accountId) ORDER BY t.date DESC, t.id DESC")
    fun observeByAccount(accountId: Long): Flow<List<TxRow>>

    @Query("$ROW_SQL WHERE t.deletedAt IS NULL AND t.categoryId = :categoryId AND t.date BETWEEN :start AND :end ORDER BY t.date DESC")
    fun observeByCategory(categoryId: Long, start: Long, end: Long): Flow<List<TxRow>>

    @Query("$ROW_SQL WHERE t.deletedAt IS NOT NULL ORDER BY t.deletedAt DESC")
    fun observeTrash(): Flow<List<TxRow>>

    @Query("$ROW_SQL WHERE t.deletedAt IS NULL AND t.date BETWEEN :start AND :end ORDER BY t.date ASC, t.id ASC")
    suspend fun rowsBetween(start: Long, end: Long): List<TxRow>

    @Query("SELECT type, amount, fee, date, categoryId, accountId, toAccountId FROM transactions WHERE deletedAt IS NULL AND date BETWEEN :start AND :end")
    fun observeLite(start: Long, end: Long): Flow<List<TxLite>>

    @Query("SELECT type, amount, fee, date, categoryId, accountId, toAccountId FROM transactions WHERE deletedAt IS NULL AND date BETWEEN :start AND :end")
    suspend fun liteBetween(start: Long, end: Long): List<TxLite>

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun get(id: Long): TransactionEntity?

    @Query("SELECT * FROM transactions")
    suspend fun all(): List<TransactionEntity>

    @Query("SELECT COUNT(*) FROM transactions WHERE deletedAt IS NULL")
    suspend fun countActive(): Int

    @Query("SELECT MIN(date) FROM transactions WHERE deletedAt IS NULL")
    suspend fun firstDate(): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(t: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(list: List<TransactionEntity>)

    @Update
    suspend fun update(t: TransactionEntity)

    @Query("UPDATE transactions SET deletedAt = :now WHERE id = :id")
    suspend fun softDelete(id: Long, now: Long = System.currentTimeMillis())

    @Query("UPDATE transactions SET deletedAt = :now WHERE debtId = :debtId AND deletedAt IS NULL")
    suspend fun softDeleteByDebt(debtId: Long, now: Long = System.currentTimeMillis())

    @Query("UPDATE transactions SET deletedAt = NULL WHERE id = :id")
    suspend fun restore(id: Long)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun purge(id: Long)

    @Query("DELETE FROM transactions WHERE deletedAt IS NOT NULL")
    suspend fun emptyTrash()

    @Query("DELETE FROM transactions WHERE deletedAt IS NOT NULL AND deletedAt < :before")
    suspend fun purgeOlderThan(before: Long)

    @Query("DELETE FROM transactions WHERE accountId = :accountId OR toAccountId = :accountId")
    suspend fun deleteByAccount(accountId: Long)

    @Query("UPDATE transactions SET categoryId = :to WHERE categoryId = :from")
    suspend fun moveCategory(from: Long, to: Long)

    @Query("DELETE FROM transactions")
    suspend fun clear()
}

@Dao
interface DebtDao {
    @Query(
        "SELECT d.*, " +
            "COALESCE((SELECT SUM(p.amount) FROM debt_payments p WHERE p.debtId = d.id AND p.kind = 1),0) AS paid, " +
            "COALESCE((SELECT SUM(p.amount) FROM debt_payments p WHERE p.debtId = d.id AND p.kind = 2),0) AS added " +
            "FROM debts d ORDER BY CASE WHEN d.dueDate IS NULL THEN 1 ELSE 0 END, d.dueDate, d.createdAt DESC"
    )
    fun observeAll(): Flow<List<DebtWithStats>>

    @Query(
        "SELECT d.*, " +
            "COALESCE((SELECT SUM(p.amount) FROM debt_payments p WHERE p.debtId = d.id AND p.kind = 1),0) AS paid, " +
            "COALESCE((SELECT SUM(p.amount) FROM debt_payments p WHERE p.debtId = d.id AND p.kind = 2),0) AS added " +
            "FROM debts d WHERE d.id = :id"
    )
    fun observeOne(id: Long): Flow<DebtWithStats?>

    @Query("SELECT * FROM debt_payments WHERE debtId = :debtId ORDER BY date DESC, id DESC")
    fun observePayments(debtId: Long): Flow<List<DebtPaymentEntity>>

    @Query("SELECT * FROM debts WHERE id = :id")
    suspend fun get(id: Long): DebtEntity?

    @Query("SELECT * FROM debt_payments WHERE id = :id")
    suspend fun getPayment(id: Long): DebtPaymentEntity?

    @Query("SELECT * FROM debts")
    suspend fun all(): List<DebtEntity>

    @Query("SELECT * FROM debt_payments")
    suspend fun allPayments(): List<DebtPaymentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(d: DebtEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(list: List<DebtEntity>)

    @Update
    suspend fun update(d: DebtEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayment(p: DebtPaymentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayments(list: List<DebtPaymentEntity>)

    @Query("DELETE FROM debt_payments WHERE id = :id")
    suspend fun deletePayment(id: Long)

    @Query("DELETE FROM debt_payments WHERE debtId = :debtId")
    suspend fun deletePaymentsOf(debtId: Long)

    @Query("DELETE FROM debts WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM debts")
    suspend fun clear()

    @Query("DELETE FROM debt_payments")
    suspend fun clearPayments()
}

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budgets")
    fun observeAll(): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets")
    suspend fun all(): List<BudgetEntity>

    @Upsert
    suspend fun upsert(b: BudgetEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(list: List<BudgetEntity>)

    @Delete
    suspend fun delete(b: BudgetEntity)

    @Query("DELETE FROM budgets")
    suspend fun clear()
}

@Dao
interface GoalDao {
    @Query("SELECT * FROM goals WHERE archived = 0 ORDER BY createdAt DESC")
    fun observeActive(): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goals")
    suspend fun all(): List<GoalEntity>

    @Upsert
    suspend fun upsert(g: GoalEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(list: List<GoalEntity>)

    @Query("DELETE FROM goals WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM goals")
    suspend fun clear()
}

@Dao
interface RecurringDao {
    @Query("SELECT * FROM recurring ORDER BY active DESC, nextDate")
    fun observeAll(): Flow<List<RecurringEntity>>

    @Query("SELECT * FROM recurring WHERE active = 1 AND nextDate <= :now")
    suspend fun due(now: Long): List<RecurringEntity>

    @Query("SELECT * FROM recurring")
    suspend fun all(): List<RecurringEntity>

    @Query("SELECT * FROM recurring WHERE id = :id")
    suspend fun get(id: Long): RecurringEntity?

    @Upsert
    suspend fun upsert(r: RecurringEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(list: List<RecurringEntity>)

    @Query("DELETE FROM recurring WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM recurring")
    suspend fun clear()
}
