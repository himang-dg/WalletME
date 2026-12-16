package com.himangdg.walletme.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Jenis transaksi pada buku besar (ledger) tunggal. */
object TxType {
    const val INCOME = 1      // pemasukan
    const val EXPENSE = 2     // pengeluaran
    const val TRANSFER = 3    // pindah saldo antar rekening (+ biaya admin opsional)
    const val DEBT_IN = 4     // uang masuk karena hutang/piutang (tidak dihitung pemasukan)
    const val DEBT_OUT = 5    // uang keluar karena hutang/piutang (tidak dihitung pengeluaran)
}

object CatType {
    const val INCOME = 1
    const val EXPENSE = 2
}

object AccType {
    const val CASH = "cash"
    const val BANK = "bank"
    const val EWALLET = "ewallet"
    const val SAVINGS = "savings"
    const val CREDIT = "credit"
    const val PAYLATER = "paylater"
    const val INVEST = "invest"

    val all = listOf(CASH, BANK, EWALLET, SAVINGS, CREDIT, PAYLATER, INVEST)

    fun label(t: String) = when (t) {
        CASH -> "Tunai"
        BANK -> "Bank"
        EWALLET -> "E-Wallet"
        SAVINGS -> "Tabungan"
        CREDIT -> "Kartu Kredit"
        PAYLATER -> "PayLater"
        INVEST -> "Investasi"
        else -> "Lainnya"
    }

    fun isLiability(t: String) = t == CREDIT || t == PAYLATER

    fun defaultIcon(t: String) = when (t) {
        CASH -> "wallet"
        BANK -> "bank"
        EWALLET -> "phone"
        SAVINGS -> "savings"
        CREDIT -> "card"
        PAYLATER -> "paylater"
        INVEST -> "invest"
        else -> "wallet"
    }

    /** Tabungan, investasi, kartu kredit & paylater default-nya tidak ikut "saldo tersedia". */
    fun defaultIncluded(t: String) = t == CASH || t == BANK || t == EWALLET
}

object DebtType {
    const val HUTANG = 1   // saya meminjam dari orang lain
    const val PIUTANG = 2  // saya meminjamkan ke orang lain
}

object PayKind {
    const val PAY = 1  // pembayaran / pelunasan
    const val ADD = 2  // tambah pinjaman pokok
}

object Freq {
    const val DAILY = 1
    const val WEEKLY = 2
    const val MONTHLY = 3
    const val YEARLY = 4
    fun label(f: Int) = when (f) {
        DAILY -> "Harian"; WEEKLY -> "Mingguan"; MONTHLY -> "Bulanan"; YEARLY -> "Tahunan"; else -> "-"
    }
}

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String = AccType.CASH,
    val icon: String = "wallet",
    val color: Long = 0xFF34D399,
    val initialBalance: Double = 0.0,
    val creditLimit: Double = 0.0,
    val includeInTotal: Boolean = true,
    val archived: Boolean = false,
    val sortOrder: Int = 0,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: Int,
    val icon: String = "category",
    val color: Long = 0xFF94A3B8,
    val archived: Boolean = false,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "transactions",
    indices = [Index("date"), Index("accountId"), Index("toAccountId"), Index("categoryId"), Index("deletedAt"), Index("debtId")]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: Int,
    val amount: Double,
    val fee: Double = 0.0,
    val accountId: Long,
    val toAccountId: Long? = null,
    val categoryId: Long? = null,
    val note: String = "",
    val date: Long = System.currentTimeMillis(),
    val debtId: Long? = null,
    val recurringId: Long? = null,
    val deletedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "debts")
data class DebtEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: Int,
    val person: String,
    val principal: Double,
    val interestPercent: Double = 0.0,
    val adminFee: Double = 0.0,
    val note: String = "",
    val startDate: Long = System.currentTimeMillis(),
    val dueDate: Long? = null,
    val accountId: Long? = null,
    /** Transaksi saldo awal pinjaman (bila dicatat ke rekening). */
    val transactionId: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "debt_payments", indices = [Index("debtId")])
data class DebtPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val debtId: Long,
    val kind: Int = PayKind.PAY,
    val amount: Double,
    val date: Long = System.currentTimeMillis(),
    val note: String = "",
    val accountId: Long? = null,
    val transactionId: Long? = null
)

/** categoryId = null berarti anggaran total semua pengeluaran. Berlaku tiap periode. */
@Entity(tableName = "budgets")
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long? = null,
    val amount: Double
)

@Entity(tableName = "goals")
data class GoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val target: Double,
    val icon: String = "savings",
    val color: Long = 0xFF34D399,
    val deadline: Long? = null,
    /** Jika diisi, progres = saldo rekening ini. Jika null, progres = saved (manual). */
    val accountId: Long? = null,
    val saved: Double = 0.0,
    val archived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "recurring")
data class RecurringEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: Int,
    val amount: Double,
    val fee: Double = 0.0,
    val accountId: Long,
    val toAccountId: Long? = null,
    val categoryId: Long? = null,
    val note: String = "",
    val freq: Int = Freq.MONTHLY,
    val nextDate: Long,
    val endDate: Long? = null,
    val active: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

// ---------- Hasil query (POJO) ----------

data class AccountWithBalance(
    @Embedded val account: AccountEntity,
    val balance: Double
)

data class TxRow(
    @Embedded val tx: TransactionEntity,
    val accountName: String?,
    val accountIcon: String?,
    val accountColor: Long?,
    val toAccountName: String?,
    val categoryName: String?,
    val categoryIcon: String?,
    val categoryColor: Long?
)

data class TxLite(
    val type: Int,
    val amount: Double,
    val fee: Double,
    val date: Long,
    val categoryId: Long?,
    val accountId: Long,
    val toAccountId: Long?
)

data class DebtWithStats(
    @Embedded val debt: DebtEntity,
    val paid: Double,
    val added: Double
) {
    val interestAmount: Double get() = debt.principal * debt.interestPercent / 100.0
    val total: Double get() = debt.principal + interestAmount + debt.adminFee + added
    val remaining: Double get() = (total - paid).coerceAtLeast(0.0)
    val isPaid: Boolean get() = total > 0 && remaining < 0.005
    val progress: Float get() = if (total <= 0) 0f else (paid / total).toFloat().coerceIn(0f, 1f)
    fun isOverdue(now: Long = System.currentTimeMillis()) = !isPaid && debt.dueDate != null && debt.dueDate < now
}
