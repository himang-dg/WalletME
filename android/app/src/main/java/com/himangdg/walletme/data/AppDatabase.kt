package com.himangdg.walletme.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        AccountEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        DebtEntity::class,
        DebtPaymentEntity::class,
        BudgetEntity::class,
        GoalEntity::class,
        RecurringEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun accounts(): AccountDao
    abstract fun categories(): CategoryDao
    abstract fun transactions(): TransactionDao
    abstract fun debts(): DebtDao
    abstract fun budgets(): BudgetDao
    abstract fun goals(): GoalDao
    abstract fun recurring(): RecurringDao

    companion object {
        const val NAME = "walletme_v2.db"

        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, NAME)
                .build()
                .also { instance = it }
        }
    }
}

/** Data awal. Dipanggil sekali saat database masih kosong (bukan lewat callback, supaya tidak race). */
object Seed {
    fun accounts() = listOf(
        AccountEntity(name = "Dompet", type = AccType.CASH, icon = "wallet", color = 0xFF34D399, sortOrder = 1),
        AccountEntity(name = "Rekening Bank", type = AccType.BANK, icon = "bank", color = 0xFF60A5FA, sortOrder = 2),
        AccountEntity(name = "E-Wallet", type = AccType.EWALLET, icon = "phone", color = 0xFFA78BFA, sortOrder = 3),
        AccountEntity(
            name = "Tabungan", type = AccType.SAVINGS, icon = "savings", color = 0xFFFBBF24,
            includeInTotal = false, sortOrder = 4
        )
    )

    fun categories(): List<CategoryEntity> {
        val inc = listOf(
            "Gaji" to ("work" to 0xFF4ADE80),
            "Bonus" to ("star" to 0xFFFBBF24),
            "Usaha / Jualan" to ("store" to 0xFF22D3EE),
            "Investasi" to ("invest" to 0xFF60A5FA),
            "Hadiah" to ("gift" to 0xFFF472B6),
            "Pemasukan Lain" to ("more" to 0xFF94A3B8)
        ).mapIndexed { i, (n, p) -> CategoryEntity(name = n, type = CatType.INCOME, icon = p.first, color = p.second, sortOrder = i) }

        val exp = listOf(
            "Makan & Minum" to ("food" to 0xFFF87171),
            "Belanja Harian" to ("grocery" to 0xFFFB923C),
            "Transportasi" to ("car" to 0xFF60A5FA),
            "Bensin" to ("fuel" to 0xFFF59E0B),
            "Tagihan & Listrik" to ("bolt" to 0xFFFACC15),
            "Pulsa & Internet" to ("wifi" to 0xFF22D3EE),
            "Belanja Online" to ("marketplace" to 0xFFFB7185),
            "Kesehatan" to ("health" to 0xFF34D399),
            "Pendidikan" to ("school" to 0xFF818CF8),
            "Hiburan" to ("movie" to 0xFFC084FC),
            "Rumah" to ("home" to 0xFFA3E635),
            "Cicilan / Pinjol" to ("loan" to 0xFFEF4444),
            "Sedekah & Zakat" to ("charity" to 0xFF2DD4BF),
            "Biaya Admin" to ("receipt" to 0xFF94A3B8),
            "Pengeluaran Lain" to ("more" to 0xFF64748B)
        ).mapIndexed { i, (n, p) -> CategoryEntity(name = n, type = CatType.EXPENSE, icon = p.first, color = p.second, sortOrder = i) }
        return inc + exp
    }
}
