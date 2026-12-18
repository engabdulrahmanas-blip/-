package com.example.ops

import android.content.Context
import com.example.domain.engine.FinanceEngine
import com.example.domain.model.FinanceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class DailyBackupInfo(
    val fileName: String,
    val dateLabel: String,
    val sizeBytes: Long,
    val modifiedAtMs: Long
)

data class BackupVerificationSummary(
    val transactionsCount: Int,
    val debtsCount: Int,
    val goalsCount: Int,
    val budgetsCount: Int,
    val plannedCount: Int
)

/**
 * Automated local daily backup manager (1 snapshot per day, keeping last 7 rolling days)
 * with atomic writes and dry-run integrity verification for restore testing.
 */
object DailyBackupManager {
    private const val DIR_NAME = "daily_backups"
    private const val PREFIX = "meezani_daily_"
    private const val SUFFIX = ".json"

    private fun backupDir(context: Context): File =
        File(context.filesDir, DIR_NAME).apply { mkdirs() }

    suspend fun ensureTodayBackup(
        context: Context,
        state: FinanceState,
        force: Boolean = false
    ): DailyBackupInfo? = withContext(Dispatchers.IO) {
        if (state.transactions.isEmpty() && state.debts.isEmpty() && state.goals.isEmpty() && !force) {
            return@withContext null
        }
        val today = FinanceEngine.todayStr()
        val dir = backupDir(context)
        val targetFile = File(dir, "$PREFIX$today$SUFFIX")
        if (!force && targetFile.exists() && targetFile.length() > 20L) {
            return@withContext targetFile.toInfo()
        }

        val json = FinanceEngine.exportBackupJson(state)
        val tmpFile = File(dir, "$PREFIX$today.tmp")
        FileOutputStream(tmpFile).use { out ->
            out.write(json.toByteArray(Charsets.UTF_8))
            out.fd.sync()
        }
        if (targetFile.exists()) targetFile.delete()
        if (!tmpFile.renameTo(targetFile)) {
            tmpFile.copyTo(targetFile, overwrite = true)
            tmpFile.delete()
        }
        pruneOldBackups(context, maxKeep = 7)
        targetFile.toInfo()
    }

    fun listBackups(context: Context): List<DailyBackupInfo> {
        val dir = File(context.filesDir, DIR_NAME)
        if (!dir.exists()) return emptyList()
        return dir.listFiles()
            ?.filter { it.isFile && it.name.startsWith(PREFIX) && it.name.endsWith(SUFFIX) }
            ?.sortedByDescending { it.name }
            ?.map { it.toInfo() }
            .orEmpty()
    }

    suspend fun readLatestBackupJson(context: Context): String? = withContext(Dispatchers.IO) {
        val latest = listBackups(context).firstOrNull() ?: return@withContext null
        readBackupJson(context, latest.fileName)
    }

    suspend fun readBackupJson(context: Context, fileName: String): String? = withContext(Dispatchers.IO) {
        val safeName = File(fileName).name
        val f = File(backupDir(context), safeName)
        if (!f.exists() || !f.isFile) return@withContext null
        runCatching { f.readText(Charsets.UTF_8) }.getOrNull()
    }

    fun verifyBackupIntegrity(json: String): Result<BackupVerificationSummary> = runCatching {
        val parsed = FinanceEngine.parseBackupJson(json)
        BackupVerificationSummary(
            transactionsCount = parsed.transactions.size,
            debtsCount = parsed.debts.size,
            goalsCount = parsed.goals.size,
            budgetsCount = parsed.budgets.size,
            plannedCount = parsed.plannedPurchases.size
        )
    }

    fun pruneOldBackups(context: Context, maxKeep: Int = 7): Int {
        val dir = File(context.filesDir, DIR_NAME)
        if (!dir.exists()) return 0
        val files = dir.listFiles()
            ?.filter { it.isFile && it.name.startsWith(PREFIX) && it.name.endsWith(SUFFIX) }
            ?.sortedByDescending { it.name }
            .orEmpty()
        var deleted = 0
        files.drop(maxKeep).forEach { f ->
            if (f.delete()) deleted++
        }
        return deleted
    }

    private fun File.toInfo(): DailyBackupInfo {
        val dateLabel = name.removePrefix(PREFIX).removeSuffix(SUFFIX)
        return DailyBackupInfo(
            fileName = name,
            dateLabel = dateLabel,
            sizeBytes = length(),
            modifiedAtMs = lastModified()
        )
    }
}
