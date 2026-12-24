package com.example.data.db

import android.util.Base64
import com.example.data.model.AppUpdateInfo
import com.example.data.model.User
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

object PostgresUpdatesDao {

    private const val CHUNK_RAW_BYTES = 384 * 1024 // ~512KB base64 per DB row chunk

    suspend fun getLatestUpdateOrNull(): AppUpdateInfo? = withContext(Dispatchers.IO) {
        try {
            return@withContext PostgresDbManager.withDbConnection { client ->
                val res = client.execute(
                    """
                    SELECT upd_uid, ver_code, ver_name, release_notes, allow_later,
                           apk_filename, apk_size_bytes, uploaded_by, created_stamp
                    FROM ${PostgresDbManager.TBL_APP_UPDATES}
                    ORDER BY upd_uid DESC
                    LIMIT 1;
                    """.trimIndent()
                )
                val row = res.rows.firstOrNull() ?: return@withDbConnection null
                AppUpdateInfo(
                    id = row.getInt("upd_uid", 0),
                    versionCode = row.getInt("ver_code", 1),
                    versionName = row.getString("ver_name") ?: "1.0",
                    releaseNotes = row.getString("release_notes") ?: "",
                    allowLater = row.getBoolean("allow_later", true),
                    apkFileName = row.getString("apk_filename") ?: "gdzai-update.apk",
                    apkSizeBytes = row.getLongOrNull("apk_size_bytes") ?: 0L,
                    uploadedBy = row.getString("uploaded_by") ?: "",
                    createdAt = row.getString("created_stamp") ?: ""
                )
            }
        } catch (t: Throwable) {
            PostgresDbManager.onDbError(t)
            null
        }
    }

    suspend fun uploadAppUpdate(
        actor: User,
        versionCode: Int,
        versionName: String,
        releaseNotes: String,
        allowLater: Boolean,
        apkFileName: String,
        apkBytes: ByteArray,
        onProgress: (uploadedChunks: Int, totalChunks: Int) -> Unit = { _, _ -> }
    ): Result<AppUpdateInfo> = withContext(Dispatchers.IO) {
        if (apkBytes.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("Выбран пустой APK-файл"))
        }
        val cleanVer = versionName.trim()
        if (cleanVer.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Укажите версию обновления"))
        }
        val cleanNotes = releaseNotes.trim().ifBlank { "Обновление приложения GDZai до версии $cleanVer" }
        val cleanName = apkFileName.trim().ifBlank { "gdzai-v$cleanVer.apk" }
        val totalChunks = ((apkBytes.size + CHUNK_RAW_BYTES - 1) / CHUNK_RAW_BYTES).coerceAtLeast(1)

        try {
            val saved = PostgresDbManager.withDbConnection { client ->
                val ins = client.execute(
                    """
                    INSERT INTO ${PostgresDbManager.TBL_APP_UPDATES}
                    (ver_code, ver_name, release_notes, allow_later, apk_filename, apk_size_bytes, uploaded_by)
                    VALUES ($1, $2, $3, $4, $5, $6, $7)
                    RETURNING upd_uid, created_stamp;
                    """.trimIndent(),
                    listOf(
                        versionCode,
                        cleanVer,
                        cleanNotes,
                        allowLater,
                        cleanName,
                        apkBytes.size.toLong(),
                        actor.fullName.ifBlank { actor.login }
                    )
                )
                val row = ins.rows.firstOrNull()
                    ?: throw IllegalStateException("Сервер не зарегистрировал обновление")
                val updId = row.getInt("upd_uid", 0)
                val createdAt = row.getString("created_stamp") ?: ""

                for (chunkIdx in 0 until totalChunks) {
                    val start = chunkIdx * CHUNK_RAW_BYTES
                    val end = minOf(apkBytes.size, start + CHUNK_RAW_BYTES)
                    val slice = apkBytes.copyOfRange(start, end)
                    val chunkB64 = Base64.encodeToString(slice, Base64.NO_WRAP)
                    client.execute(
                        """
                        INSERT INTO ${PostgresDbManager.TBL_APP_UPDATE_CHUNKS} (upd_uid, chunk_idx, chunk_b64)
                        VALUES ($1, $2, $3);
                        """.trimIndent(),
                        listOf(updId, chunkIdx, chunkB64)
                    )
                    onProgress(chunkIdx + 1, totalChunks)
                }

                AppUpdateInfo(
                    id = updId,
                    versionCode = versionCode,
                    versionName = cleanVer,
                    releaseNotes = cleanNotes,
                    allowLater = allowLater,
                    apkFileName = cleanName,
                    apkSizeBytes = apkBytes.size.toLong(),
                    uploadedBy = actor.fullName.ifBlank { actor.login },
                    createdAt = createdAt
                )
            }
            Result.success(saved)
        } catch (t: Throwable) {
            val err = PostgresDbManager.onDbError(t)
            Result.failure(Exception("Не удалось загрузить обновление: $err", t))
        }
    }

    suspend fun downloadUpdateApk(
        updateId: Int,
        destFile: File,
        onProgress: (downloadedChunks: Int, totalChunks: Int) -> Unit = { _, _ -> }
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            destFile.parentFile?.mkdirs()
            PostgresDbManager.withDbConnection { client ->
                val countRes = client.execute(
                    "SELECT COUNT(*) AS cnt FROM ${PostgresDbManager.TBL_APP_UPDATE_CHUNKS} WHERE upd_uid = $1;",
                    listOf(updateId)
                )
                val totalChunks = countRes.rows.firstOrNull()?.getInt("cnt", 0) ?: 0
                if (totalChunks <= 0) {
                    throw IllegalStateException("Файл обновления не найден на сервере")
                }

                FileOutputStream(destFile, false).use { fos ->
                    for (idx in 0 until totalChunks) {
                        val cRes = client.execute(
                            "SELECT chunk_b64 FROM ${PostgresDbManager.TBL_APP_UPDATE_CHUNKS} WHERE upd_uid = $1 AND chunk_idx = $2;",
                            listOf(updateId, idx)
                        )
                        val b64 = cRes.rows.firstOrNull()?.getString("chunk_b64")
                            ?: throw IllegalStateException("Повреждён фрагмент обновления #$idx")
                        val decoded = Base64.decode(b64, Base64.DEFAULT)
                        fos.write(decoded)
                        onProgress(idx + 1, totalChunks)
                    }
                    fos.flush()
                }
            }
            if (!destFile.exists() || destFile.length() == 0L) {
                return@withContext Result.failure(IllegalStateException("Загруженный файл обновления пуст"))
            }
            Result.success(destFile)
        } catch (t: Throwable) {
            val err = PostgresDbManager.onDbError(t)
            try {
                destFile.delete()
            } catch (_: Throwable) {
            }
            Result.failure(Exception("Ошибка загрузки обновления: $err", t))
        }
    }
}
