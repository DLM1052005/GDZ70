package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.python.PythonPlotCache
import com.example.ui.theme.CardBorderSubtle
import com.example.ui.theme.CardSurfaceDark
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

@Composable
fun PythonPlotCard(
    code: String,
    isClosed: Boolean,
    modifier: Modifier = Modifier,
    canViewCode: Boolean = false
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cacheKey = remember(code, isClosed) {
        if (isClosed) PythonPlotCache.computeKey(code) else "streaming_${code.length}"
    }

    var bitmap by remember(cacheKey, isClosed) {
        mutableStateOf<Bitmap?>(
            if (isClosed) PythonPlotCache.getCachedIfCompleted(context, code) else null
        )
    }
    var errorMsg by remember(cacheKey, isClosed) { mutableStateOf<String?>(null) }
    var showCode by remember { mutableStateOf(false) }
    var restartNonce by remember(cacheKey) { mutableIntStateOf(0) }
    var activeJob by remember(cacheKey) { mutableStateOf<Job?>(null) }
    var stoppedWhileRunning by remember(cacheKey) { mutableStateOf(false) }

    // Cancel incomplete execution immediately if app is minimized (ON_STOP),
    // and restart cleanly from scratch on next ON_START.
    DisposableEffect(lifecycleOwner, cacheKey, isClosed) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    val running = activeJob
                    if (isClosed && bitmap == null && running != null && running.isActive) {
                        stoppedWhileRunning = true
                        running.cancel()
                    }
                }
                Lifecycle.Event.ON_START -> {
                    if (isClosed && bitmap == null && errorMsg == null && stoppedWhileRunning) {
                        stoppedWhileRunning = false
                        restartNonce++
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            activeJob?.cancel()
            activeJob = null
        }
    }

    LaunchedEffect(cacheKey, isClosed, restartNonce) {
        if (!isClosed || bitmap != null) return@LaunchedEffect
        errorMsg = null
        coroutineScope {
            val job = launch {
                try {
                    val result = PythonPlotCache.executeAndCache(context, code)
                    bitmap = result.bitmap
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    errorMsg = t.localizedMessage ?: t.message ?: "Ошибка выполнения"
                } finally {
                    activeJob = null
                }
            }
            activeJob = job
            job.join()
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF0B1220))
            .border(1.dp, CyanGlow.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .padding(10.dp)
            .testTag("python_plot_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        when {
            !isClosed -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp, horizontal = 4.dp)
                        .testTag("python_plot_streaming")
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = CyanGlow,
                        strokeWidth = 2.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Строится график...",
                            color = CyanGlow,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Это может занять больше времени, пожалуйста подождите",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            bitmap != null -> {
                Image(
                    bitmap = bitmap!!.asImageBitmap(),
                    contentDescription = "График или чертёж",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .testTag("python_plot_image")
                )
            }

            errorMsg != null -> {
                Text(
                    text = if (canViewCode) {
                        "Не удалось построить чертёж: $errorMsg"
                    } else {
                        "Ошибка создания графика. Попробуйте переформулировать запрос."
                    },
                    color = Color(0xFFFCA5A5),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.testTag("python_plot_error")
                )
            }

            else -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp, horizontal = 4.dp)
                        .testTag("python_plot_loading")
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = CyanGlow,
                        strokeWidth = 2.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Строится график...",
                            color = CyanGlow,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Построение может занять больше времени",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        if (isClosed) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ShowChart,
                        contentDescription = null,
                        tint = CyanGlow,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Графика и чертежи",
                        color = TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                if (canViewCode) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(CardSurfaceDark)
                            .border(1.dp, CardBorderSubtle, RoundedCornerShape(8.dp))
                            .clickable { showCode = !showCode }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("python_plot_toggle_code")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Code,
                            contentDescription = null,
                            tint = CyanGlow,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (showCode) "Скрыть код" else "Показать код",
                            color = CyanGlow,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            imageVector = if (showCode) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = CyanGlow,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(visible = canViewCode && (showCode || errorMsg != null)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(CardSurfaceDark)
                        .border(1.dp, CardBorderSubtle, RoundedCornerShape(10.dp))
                        .padding(10.dp)
                ) {
                    Text(
                        text = code,
                        color = Color(0xFFE2E8F0),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .testTag("python_plot_code_text")
                    )
                }
            }
        }
    }
}
