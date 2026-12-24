package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.BuildConfig
import com.example.data.model.AppUpdateInfo
import com.example.data.model.AppVersionUtils
import com.example.data.model.User
import com.example.data.repository.GdzRepository
import com.example.ui.components.AppUpdateHelper
import com.example.ui.components.LiquidGlassCard
import com.example.ui.theme.CardBorderSubtle
import com.example.ui.theme.CardSurfaceDark
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.GeometryEmerald
import com.example.ui.theme.GoldCoin
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun AppUpdatePromptDialog(
    updateInfo: AppUpdateInfo,
    repository: GdzRepository,
    onDismissDeferred: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isDownloading by remember(updateInfo.id) { mutableStateOf(false) }
    var progressChunk by remember(updateInfo.id) { mutableIntStateOf(0) }
    var totalChunks by remember(updateInfo.id) { mutableIntStateOf(0) }
    var pendingInstallFile by remember(updateInfo.id) { mutableStateOf<File?>(null) }
    var needsInstallPermission by remember(updateInfo.id) { mutableStateOf(false) }
    var errorMessage by remember(updateInfo.id) { mutableStateOf<String?>(null) }

    val unknownSourcesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        val file = pendingInstallFile
        if (file != null && AppUpdateHelper.canInstallPackages(context)) {
            needsInstallPermission = false
            AppUpdateHelper.launchApkInstaller(context, file).onFailure { err ->
                errorMessage = err.localizedMessage ?: "Не удалось открыть установщик"
            }
        }
    }

    fun startDownloadAndInstall() {
        if (isDownloading) return
        isDownloading = true
        errorMessage = null
        scope.launch {
            val res = repository.downloadAppUpdateApk(updateInfo) { cur, tot ->
                progressChunk = cur
                totalChunks = tot
            }
            isDownloading = false
            res.onSuccess { apkFile ->
                pendingInstallFile = apkFile
                if (AppUpdateHelper.canInstallPackages(context)) {
                    AppUpdateHelper.launchApkInstaller(context, apkFile).onFailure { err ->
                        errorMessage = err.localizedMessage ?: "Ошибка запуска установки"
                    }
                } else {
                    needsInstallPermission = true
                }
            }.onFailure { err ->
                errorMessage = err.localizedMessage ?: "Ошибка скачивания обновления"
            }
        }
    }

    Dialog(
        onDismissRequest = {
            if (updateInfo.allowLater && !isDownloading) {
                onDismissDeferred()
            }
        },
        properties = DialogProperties(
            dismissOnBackPress = updateInfo.allowLater && !isDownloading,
            dismissOnClickOutside = updateInfo.allowLater && !isDownloading,
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.background)
        ) {
            LiquidGlassCard(
                shape = RoundedCornerShape(24.dp),
                glowAccentColor = CyanGlow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(CyanGlow.copy(alpha = 0.2f))
                            .border(1.5.dp, CyanGlow.copy(alpha = 0.6f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.SystemUpdate,
                            contentDescription = "Доступно обновление",
                            tint = CyanGlow,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Доступно обновление",
                        color = TextPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Версия ${updateInfo.versionName} (текущая ${BuildConfig.VERSION_NAME})",
                        color = CyanGlow,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = { startDownloadAndInstall() },
                        enabled = !isDownloading,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CyanGlow,
                            contentColor = VoidBlack
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("update_download_now_button")
                    ) {
                        if (isDownloading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = VoidBlack,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Скачивание...", fontWeight = FontWeight.Bold)
                        } else {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Скачать", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                    }

                    if (isDownloading && totalChunks > 0) {
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { (progressChunk.toFloat() / totalChunks.toFloat()).coerceIn(0f, 1f) },
                            color = CyanGlow,
                            trackColor = CardSurfaceDark,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "Загружено частей: $progressChunk из $totalChunks",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }

                    if (needsInstallPermission) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(GoldCoin.copy(alpha = 0.14f))
                                .padding(10.dp)
                        ) {
                            Text(
                                text = "Разрешите установку APK из этого источника в настройках устройства.",
                                color = GoldCoin,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = {
                                    unknownSourcesLauncher.launch(
                                        AppUpdateHelper.buildManageUnknownSourcesIntent(context)
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Открыть настройки установки", color = GoldCoin)
                            }
                        }
                    }

                    if (!errorMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = errorMessage ?: "",
                            color = Color(0xFFEF4444),
                            fontSize = 12.sp
                        )
                    }

                    // Release notes below the download button
                    if (updateInfo.releaseNotes.isNotBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(CardSurfaceDark.copy(alpha = 0.85f))
                                .padding(12.dp)
                        ) {
                            Text(
                                text = "ЧТО НОВОГО В v${updateInfo.versionName}:",
                                color = GoldCoin,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = updateInfo.releaseNotes,
                                color = TextPrimary,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .testTag("update_release_notes_text")
                            )
                        }
                    }

                    if (updateInfo.allowLater && !isDownloading) {
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(
                            onClick = onDismissDeferred,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("update_later_button")
                        ) {
                            Text("Скачать потом", color = TextSecondary, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminUploadUpdateDialog(
    currentUser: User,
    repository: GdzRepository,
    onDismiss: () -> Unit,
    onSuccess: (AppUpdateInfo) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var versionName by remember { mutableStateOf(AppVersionUtils.formatNextVersionName(BuildConfig.VERSION_NAME)) }
    var versionCodeStr by remember { mutableStateOf((BuildConfig.VERSION_CODE + 1).toString()) }
    var releaseNotes by remember { mutableStateOf("") }
    var allowLater by remember { mutableStateOf(true) }

    var selectedApkName by remember { mutableStateOf<String?>(null) }
    var selectedApkBytes by remember { mutableStateOf<ByteArray?>(null) }
    var isReadingApk by remember { mutableStateOf(false) }
    var isUploading by remember { mutableStateOf(false) }
    var uploadChunk by remember { mutableIntStateOf(0) }
    var uploadTotalChunks by remember { mutableIntStateOf(0) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val apkPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isReadingApk = true
            errorMsg = null
            try {
                val (name, bytes) = withContext(Dispatchers.IO) {
                    var fileName = "gdzai-update.apk"
                    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (cursor.moveToFirst() && nameIdx >= 0) {
                            fileName = cursor.getString(nameIdx) ?: fileName
                        }
                    }
                    val raw = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalStateException("Не удалось прочитать файл")
                    fileName to raw
                }
                if (bytes.size < 100 || (!name.lowercase().endsWith(".apk") && !(bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()))) {
                    errorMsg = "Выберите корректный файл .apk"
                } else {
                    selectedApkName = name
                    selectedApkBytes = bytes
                }
            } catch (e: Exception) {
                errorMsg = e.localizedMessage ?: "Ошибка чтения файла APK"
            } finally {
                isReadingApk = false
            }
        }
    }

    Dialog(
        onDismissRequest = { if (!isUploading) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.background)
        ) {
            LiquidGlassCard(
                shape = RoundedCornerShape(24.dp),
                glowAccentColor = GeometryEmerald,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Загрузка обновления",
                                color = TextPrimary,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Текущая версия: ${BuildConfig.VERSION_NAME} (код ${BuildConfig.VERSION_CODE})",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        IconButton(onClick = { if (!isUploading) onDismiss() }) {
                            Icon(Icons.Default.Close, contentDescription = "Закрыть", tint = TextSecondary)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedButton(
                        onClick = {
                            apkPicker.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream", "*/*"))
                        },
                        enabled = !isUploading && !isReadingApk,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_pick_apk_button")
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null, tint = GeometryEmerald)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = selectedApkName?.let {
                                val mb = (selectedApkBytes?.size ?: 0) / (1024f * 1024f)
                                "$it (${String.format("%.1f", mb)} МБ)"
                            } ?: "Выбрать .apk файл обновления",
                            color = GeometryEmerald,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = versionName,
                            onValueChange = { versionName = it },
                            label = { Text("Версия (напр. 1.02)") },
                            singleLine = true,
                            enabled = !isUploading,
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GeometryEmerald,
                                unfocusedBorderColor = CardBorderSubtle,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            )
                        )
                        OutlinedTextField(
                            value = versionCodeStr,
                            onValueChange = { v -> versionCodeStr = v.filter { it.isDigit() } },
                            label = { Text("Код сборки") },
                            singleLine = true,
                            enabled = !isUploading,
                            modifier = Modifier.weight(0.75f),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GeometryEmerald,
                                unfocusedBorderColor = CardBorderSubtle,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = releaseNotes,
                        onValueChange = { releaseNotes = it },
                        label = { Text("Описание обновления (увидят все пользователи)") },
                        minLines = 3,
                        maxLines = 6,
                        enabled = !isUploading,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GeometryEmerald,
                            unfocusedBorderColor = CardBorderSubtle,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        )
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(CardSurfaceDark.copy(alpha = 0.78f))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Разрешить «Скачать потом»",
                                color = TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Если выключено — пользователи обязаны скачать обновление сразу",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        Switch(
                            checked = allowLater,
                            onCheckedChange = { allowLater = it },
                            enabled = !isUploading,
                            modifier = Modifier.testTag("admin_update_allow_later_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = VoidBlack,
                                checkedTrackColor = GeometryEmerald
                            )
                        )
                    }

                    if (isUploading && uploadTotalChunks > 0) {
                        Spacer(modifier = Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { (uploadChunk.toFloat() / uploadTotalChunks.toFloat()).coerceIn(0f, 1f) },
                            color = GeometryEmerald,
                            trackColor = CardSurfaceDark,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "Отправка на сервер: $uploadChunk из $uploadTotalChunks блоков",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }

                    if (!errorMsg.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = errorMsg ?: "",
                            color = Color(0xFFEF4444),
                            fontSize = 12.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = {
                            val bytes = selectedApkBytes
                            val vCode = versionCodeStr.toIntOrNull() ?: 0
                            if (bytes == null || bytes.isEmpty()) {
                                errorMsg = "Сначала выберите .apk файл"
                                return@Button
                            }
                            if (versionName.isBlank() || vCode <= 0) {
                                errorMsg = "Укажите корректную версию и код сборки"
                                return@Button
                            }
                            isUploading = true
                            errorMsg = null
                            scope.launch {
                                val res = repository.uploadAppUpdate(
                                    actor = currentUser,
                                    versionCode = vCode,
                                    versionName = versionName.trim(),
                                    releaseNotes = releaseNotes.trim(),
                                    allowLater = allowLater,
                                    apkFileName = selectedApkName ?: "gdzai-v${versionName.trim()}.apk",
                                    apkBytes = bytes
                                ) { cur, tot ->
                                    uploadChunk = cur
                                    uploadTotalChunks = tot
                                }
                                isUploading = false
                                res.onSuccess { onSuccess(it) }
                                    .onFailure { errorMsg = it.localizedMessage ?: "Ошибка загрузки APK" }
                            }
                        },
                        enabled = !isUploading && !isReadingApk && selectedApkBytes != null,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GeometryEmerald,
                            contentColor = VoidBlack
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_publish_update_button")
                    ) {
                        if (isUploading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = VoidBlack, strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Загрузка...", fontWeight = FontWeight.Bold)
                        } else {
                            Icon(Icons.Default.Android, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Выложить обновление", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
