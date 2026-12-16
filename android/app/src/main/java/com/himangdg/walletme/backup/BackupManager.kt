package com.himangdg.walletme.backup

import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import androidx.room.withTransaction
import com.google.gson.GsonBuilder
import com.himangdg.walletme.data.AccountEntity
import com.himangdg.walletme.data.BudgetEntity
import com.himangdg.walletme.data.CategoryEntity
import com.himangdg.walletme.data.DebtEntity
import com.himangdg.walletme.data.DebtPaymentEntity
import com.himangdg.walletme.data.GoalEntity
import com.himangdg.walletme.data.RecurringEntity
import com.himangdg.walletme.data.TransactionEntity
import com.himangdg.walletme.data.WalletRepository
import com.himangdg.walletme.util.Dates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Format file cadangan WalletMe (.json, bisa dibuka di editor teks mana pun). */
data class BackupFile(
    val app: String? = "WalletMe",
    val format: Int? = 2,
    val createdAt: Long? = 0,
    val device: String? = null,
    val userName: String? = null,
    val cycleStartDay: Int? = null,
    val accounts: List<AccountEntity>? = null,
    val categories: List<CategoryEntity>? = null,
    val transactions: List<TransactionEntity>? = null,
    val debts: List<DebtEntity>? = null,
    val debtPayments: List<DebtPaymentEntity>? = null,
    val budgets: List<BudgetEntity>? = null,
    val goals: List<GoalEntity>? = null,
    val recurring: List<RecurringEntity>? = null
) {
    val txCount get() = transactions?.count { it.deletedAt == null } ?: 0
}

data class BackupInfo(val name: String, val file: File?, val uri: Uri?, val createdAt: Long, val size: Long)

object BackupManager {
    private val gson = GsonBuilder().create()
    private const val PREFIX = "WalletMe_backup_"

    fun internalDir(context: Context) = File(context.filesDir, "backups").apply { mkdirs() }

    suspend fun snapshot(repo: WalletRepository): BackupFile = withContext(Dispatchers.IO) {
        val db = repo.db
        BackupFile(
            createdAt = System.currentTimeMillis(),
            device = "${Build.MANUFACTURER} ${Build.MODEL}",
            userName = repo.settings.value.userName,
            cycleStartDay = repo.settings.value.cycleStartDay,
            accounts = db.accounts().all(),
            categories = db.categories().all(),
            transactions = db.transactions().all(),
            debts = db.debts().all(),
            debtPayments = db.debts().allPayments(),
            budgets = db.budgets().all(),
            goals = db.goals().all(),
            recurring = db.recurring().all()
        )
    }

    suspend fun toJson(repo: WalletRepository): String = gson.toJson(snapshot(repo))

    fun parse(json: String): BackupFile? = runCatching {
        val f = gson.fromJson(json, BackupFile::class.java)
        if (f != null && f.app == "WalletMe" && f.accounts != null) f else null
    }.getOrNull()

    suspend fun writeTo(context: Context, repo: WalletRepository, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val json = toJson(repo)
            context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(json.toByteArray()) }
            repo.settings.update { it.copy(lastBackupAt = System.currentTimeMillis()) }
            true
        }.getOrDefault(false)
    }

    suspend fun readFrom(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching { context.contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) } }.getOrNull()
    }

    /** Cadangan otomatis: ke penyimpanan internal + folder pilihan pengguna (bila diatur). */
    suspend fun autoBackup(context: Context, repo: WalletRepository, tag: String = "auto"): File? = withContext(Dispatchers.IO) {
        runCatching {
            val json = toJson(repo)
            val name = "$PREFIX${tag}_${Dates.fileStamp()}.json"
            val file = File(internalDir(context), name)
            file.writeText(json)
            pruneInternal(context, repo.settings.value.backupKeep)
            repo.settings.value.backupTreeUri?.let { tree ->
                runCatching { writeToTree(context, Uri.parse(tree), name, json, repo.settings.value.backupKeep) }
            }
            repo.settings.update { it.copy(lastBackupAt = System.currentTimeMillis()) }
            file
        }.getOrNull()
    }

    private fun pruneInternal(context: Context, keep: Int) {
        val files = internalDir(context).listFiles { f -> f.name.startsWith(PREFIX) }?.sortedByDescending { it.lastModified() } ?: return
        files.drop(keep.coerceAtLeast(3)).forEach { it.delete() }
    }

    fun listInternal(context: Context): List<BackupInfo> =
        (internalDir(context).listFiles { f -> f.name.startsWith(PREFIX) } ?: emptyArray())
            .sortedByDescending { it.lastModified() }
            .map { BackupInfo(it.name, it, null, it.lastModified(), it.length()) }

    private fun writeToTree(context: Context, tree: Uri, name: String, json: String, keep: Int) {
        val resolver = context.contentResolver
        val parent = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val doc = DocumentsContract.createDocument(resolver, parent, "application/json", name) ?: return
        resolver.openOutputStream(doc, "wt")?.use { it.write(json.toByteArray()) }
        // Bersihkan cadangan lama di folder pilihan
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val found = mutableListOf<Pair<String, Long>>()
        resolver.query(
            children,
            arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_LAST_MODIFIED),
            null, null, null
        )?.use { c ->
            while (c.moveToNext()) {
                val n = c.getString(1) ?: continue
                if (n.startsWith(PREFIX)) found += c.getString(0) to c.getLong(2)
            }
        }
        found.sortedByDescending { it.second }.drop(keep.coerceAtLeast(3)).forEach { (id, _) ->
            runCatching { DocumentsContract.deleteDocument(resolver, DocumentsContract.buildDocumentUriUsingTree(tree, id)) }
        }
    }

    /** Ganti seluruh data dengan isi cadangan. Cadangan pengaman dibuat dulu. */
    suspend fun restore(context: Context, repo: WalletRepository, f: BackupFile) = withContext(Dispatchers.IO) {
        autoBackup(context, repo, "sebelum_pulihkan")
        val db = repo.db
        db.withTransaction {
            db.transactions().clear(); db.accounts().clear(); db.categories().clear()
            db.debts().clearPayments(); db.debts().clear(); db.budgets().clear()
            db.goals().clear(); db.recurring().clear()
            db.accounts().insertAll(f.accounts.orEmpty())
            db.categories().insertAll(f.categories.orEmpty())
            db.transactions().insertAll(f.transactions.orEmpty())
            db.debts().insertAll(f.debts.orEmpty())
            db.debts().insertPayments(f.debtPayments.orEmpty())
            db.budgets().insertAll(f.budgets.orEmpty())
            db.goals().insertAll(f.goals.orEmpty())
            db.recurring().insertAll(f.recurring.orEmpty())
        }
        repo.settings.update { s ->
            s.copy(
                userName = f.userName?.takeIf { it.isNotBlank() } ?: s.userName,
                cycleStartDay = f.cycleStartDay ?: s.cycleStartDay
            )
        }
        repo.onChanged()
    }
}
