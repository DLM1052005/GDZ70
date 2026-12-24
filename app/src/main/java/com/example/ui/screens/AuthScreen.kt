package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.AccountValidation
import com.example.data.db.PostgresDbManager
import com.example.data.db.TgAuthRequest
import com.example.data.repository.GdzRepository
import com.example.ui.components.AmbientGlowBackground
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGlassDialogSurface
import com.example.ui.components.LiquidGlassSegment
import com.example.ui.components.LiquidGlassSegmentedSlider
import com.example.ui.components.SchoolClassDropdown
import com.example.ui.theme.CardBorderSubtle
import com.example.ui.theme.CardSurfaceDark
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.GeometryEmerald
import com.example.ui.theme.GoldCoin
import com.example.ui.theme.IndigoAura
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletNebula
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun AuthScreen(
    repository: GdzRepository,
    onAuthSuccess: () -> Unit
) {
    var isRegisterMode by remember { mutableStateOf(false) }
    var login by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    var schoolClass by remember { mutableStateOf("10-А") }
    var passwordVisible by remember { mutableStateOf(false) }

    var isLoading by remember { mutableStateOf(false) }
    var isTgLoading by remember { mutableStateOf(false) }
    var activeTgAuth by remember { mutableStateOf<Pair<TgAuthRequest, String>?>(null) }
    var tgAuthStatusMsg by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isFirstUser by remember { mutableStateOf(false) }
    var dbConnectionError by remember { mutableStateOf<String?>(null) }
    var isCheckingDb by remember { mutableStateOf(true) }

    val scope = rememberCoroutineScope()
    val systemSettings by repository.systemSettings.collectAsState()
    val focusManager = LocalFocusManager.current
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    fun executeAuthSubmit() {
        isLoading = true
        scope.launch {
            repository.capturePreAuthGeoAndWifi(forceFresh = false)
            if (isRegisterMode) {
                val res = repository.register(login, password, firstName, lastName, schoolClass)
                isLoading = false
                res.onSuccess {
                    onAuthSuccess()
                }.onFailure { err ->
                    errorMessage = err.localizedMessage ?: "Ошибка регистрации"
                }
            } else {
                val res = repository.login(login, password)
                isLoading = false
                res.onSuccess {
                    onAuthSuccess()
                }.onFailure { err ->
                    errorMessage = err.localizedMessage ?: "Ошибка авторизации"
                }
            }
        }
    }

    fun checkDatabaseStatus() {
        scope.launch {
            isCheckingDb = true
            dbConnectionError = null
            val res = PostgresDbManager.getUserCountResult()
            res.onSuccess { count ->
                isFirstUser = count == 0
                dbConnectionError = null
            }.onFailure { err ->
                isFirstUser = false
                dbConnectionError = err.localizedMessage ?: "Не удалось подключиться к серверу"
            }
            isCheckingDb = false
        }
    }

    LaunchedEffect(Unit) {
        checkDatabaseStatus()
        scope.launch {
            repository.refreshSystemSettings()
        }
        scope.launch {
            repository.capturePreAuthGeoAndWifi(forceFresh = true)
        }
    }

    AmbientGlowBackground(
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Spacer(modifier = Modifier.height(48.dp))

            // App Brand Logo & Title
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(CyanGlow, IndigoAura, VioletNebula)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.School,
                    contentDescription = "GDZai",
                    tint = VoidBlack,
                    modifier = Modifier.size(38.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "GDZai",
                color = TextPrimary,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            Text(
                text = "Уроки, материалы и ГДЗ нового поколения",
                color = TextSecondary,
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(28.dp))

            // DB Connection Error Banner (never pretend user #1 if DB is unreachable)
            AnimatedVisibility(visible = dbConnectionError != null && !isCheckingDb) {
                LiquidGlassCard(
                    glowAccentColor = Color(0xFFEF4444),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = dbConnectionError ?: "",
                            color = Color(0xFFFCA5A5),
                            fontSize = 12.sp
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(CyanGlow.copy(alpha = 0.20f))
                                .clickable { checkDatabaseStatus() }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "Повторить подключение",
                                color = CyanGlow,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // First user administrator badge indicator
            AnimatedVisibility(visible = isFirstUser) {
                LiquidGlassCard(
                    glowAccentColor = GoldCoin,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = "Админ",
                            tint = GoldCoin,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = "Вы первый пользователь! При регистрации вы автоматически станете Главным Администратором и получите статус Premium с монетами.",
                            color = GoldCoin,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // Mode Selector Pill (Вход / Регистрация)
            LiquidGlassCard(
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    LiquidGlassSegmentedSlider(
                        segments = listOf(
                            LiquidGlassSegment(
                                label = "Вход",
                                testTag = "auth_mode_login",
                                accentColor = CyanGlow
                            ),
                            LiquidGlassSegment(
                                label = "Регистрация",
                                testTag = "auth_mode_register",
                                accentColor = CyanGlow
                            )
                        ),
                        selectedIndex = if (isRegisterMode) 1 else 0,
                        onSelectIndex = { idx -> isRegisterMode = (idx == 1) },
                        height = 48.dp,
                        containerCornerRadius = 22.dp
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    if (isRegisterMode) {
                        // First Name
                        OutlinedTextField(
                            value = firstName,
                            onValueChange = { firstName = it },
                            label = { Text("Имя") },
                            leadingIcon = {
                                Icon(Icons.Default.Person, contentDescription = null, tint = CyanGlow)
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("register_first_name_input"),
                            colors = getTextFieldColors()
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        // Last Name
                        OutlinedTextField(
                            value = lastName,
                            onValueChange = { lastName = it },
                            label = { Text("Фамилия") },
                            leadingIcon = {
                                Icon(Icons.Default.Person, contentDescription = null, tint = CyanGlow)
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("register_last_name_input"),
                            colors = getTextFieldColors()
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        // Class dropdown (5-А..11-В)
                        SchoolClassDropdown(
                            selectedClass = schoolClass,
                            onClassSelected = { schoolClass = it },
                            label = "Класс",
                            fieldTestTag = "register_class_dropdown"
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    // Login
                    OutlinedTextField(
                        value = login,
                        onValueChange = { login = it },
                        label = { Text("Логин") },
                        leadingIcon = {
                            Icon(Icons.Default.Person, contentDescription = null, tint = IndigoAura)
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_login_input"),
                        colors = getTextFieldColors()
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Password
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Пароль") },
                        leadingIcon = {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = IndigoAura)
                        },
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                    contentDescription = "Показать пароль",
                                    tint = TextSecondary
                                )
                            }
                        },
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_password_input"),
                        colors = getTextFieldColors()
                    )

                    // Error text
                    if (errorMessage != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = errorMessage ?: "",
                            color = Color(0xFFEF4444),
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Submit Action Button
                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            errorMessage = null
                            if (login.isBlank() || password.isBlank()) {
                                errorMessage = "Пожалуйста, заполните все поля"
                                return@Button
                            }
                            if (isRegisterMode && (firstName.isBlank() || lastName.isBlank() || schoolClass.isBlank())) {
                                errorMessage = "Пожалуйста, укажите имя, фамилию и класс"
                                return@Button
                            }
                            if (isRegisterMode) {
                                val loginErr = AccountValidation.validateSelfLogin(login)
                                if (loginErr != null) {
                                    errorMessage = loginErr
                                    return@Button
                                }
                            }
                            executeAuthSubmit()
                        },
                        enabled = !isLoading,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CyanGlow,
                            contentColor = VoidBlack
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("auth_submit_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                color = VoidBlack,
                                strokeWidth = 2.5.dp
                            )
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (isRegisterMode) "Зарегистрироваться" else "Войти в аккаунт",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    val tgDisabled = systemSettings.tgAuthDisabledApk
                    OutlinedButton(
                        onClick = {
                            if (tgDisabled) return@OutlinedButton
                            focusManager.clearFocus()
                            errorMessage = null
                            tgAuthStatusMsg = null
                            isTgLoading = true
                            scope.launch {
                                repository.capturePreAuthGeoAndWifi(forceFresh = false)
                                val res = if (!isRegisterMode && login.isNotBlank()) {
                                    repository.startPinnedLoginTelegramAuth(login)
                                } else {
                                    repository.startTelegramAuth()
                                }
                                isTgLoading = false
                                res.onSuccess { pair ->
                                    activeTgAuth = pair
                                }.onFailure { err ->
                                    errorMessage = err.localizedMessage ?: "Не удалось начать вход через Telegram"
                                }
                            }
                        },
                        enabled = !tgDisabled && !isLoading && !isTgLoading,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.dp,
                            if (tgDisabled) CardBorderSubtle else Color(0xFF38BDF8).copy(alpha = 0.55f)
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (tgDisabled) CardSurfaceDark else Color(0xFF0EA5E9).copy(alpha = 0.14f),
                            contentColor = if (tgDisabled) TextSecondary else Color(0xFF7DD3FC),
                            disabledContainerColor = CardSurfaceDark,
                            disabledContentColor = TextSecondary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("auth_telegram_button")
                    ) {
                        if (isTgLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color(0xFF7DD3FC),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp)
                                )
                                Text(
                                    text = if (tgDisabled) {
                                        "⛔ Вход через Telegram (Временно недоступно)"
                                    } else if (isRegisterMode) {
                                        "Зарегистрироваться через Telegram"
                                    } else if (login.isNotBlank()) {
                                        "Войти в @${login.trim().removePrefix("@")} без пароля"
                                    } else {
                                        "Войти без пароля через Telegram"
                                    },
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    if (tgDisabled) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Вход и регистрация через Telegram временно недоступны (отключено администратором).",
                            color = TextSecondary,
                            fontSize = 11.5.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_telegram_disabled_banner")
                        )
                    } else if (!isRegisterMode) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Забыли пароль? Укажите логин выше и нажмите кнопку — вход подтвердится в закреплённом Telegram.",
                            color = TextSecondary,
                            fontSize = 11.5.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(48.dp))
        }
    }

    val tgState = activeTgAuth
    if (tgState != null) {
        val (tgReq, botUsername) = tgState
        LaunchedEffect(tgReq.token) {
            while (true) {
                delay(2000L)
                val pollRes = repository.pollTelegramAuth(tgReq.token)
                val pair = pollRes.getOrNull() ?: continue
                val (latest, user) = pair
                if (latest.isConfirmed && user != null) {
                    activeTgAuth = null
                    onAuthSuccess()
                    break
                } else if (latest.isDeclined) {
                    tgAuthStatusMsg = "Вход отклонён в Telegram."
                    break
                } else if (latest.isExpired) {
                    tgAuthStatusMsg = "Время ожидания истекло. Создайте новый запрос."
                    break
                }
            }
        }
        Dialog(
            onDismissRequest = {
                val tok = tgReq.token
                activeTgAuth = null
                scope.launch { repository.cancelTelegramAuth(tok) }
            },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            LiquidGlassDialogSurface(
                onDismissRequest = {
                    val tok = tgReq.token
                    activeTgAuth = null
                    scope.launch { repository.cancelTelegramAuth(tok) }
                },
                accentGlow = Color(0xFF38BDF8),
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .testTag("tg_auth_dialog")
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = if (tgReq.mode.equals("LOGIN_PINNED", ignoreCase = true) && tgReq.gdzLogin.isNotBlank()) {
                            "Вход без пароля (@${tgReq.gdzLogin})"
                        } else {
                            "Вход через Telegram"
                        },
                        color = TextPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = if (tgReq.mode.equals("LOGIN_PINNED", ignoreCase = true)) {
                            "Мы уже отправили запрос подтверждения в закреплённый Telegram. Также можете открыть бота кнопкой ниже и сверить коды:"
                        } else {
                            "Сверьте два кода на экране и подтвердите вход в боте Telegram:"
                        },
                        color = TextSecondary,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        listOf(
                            "Код 1" to tgReq.code1 to "tg_auth_code_1",
                            "Код 2" to tgReq.code2 to "tg_auth_code_2"
                        ).forEach { (pairLabelCode, tag) ->
                            val (label, code) = pairLabelCode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0xFF0EA5E9).copy(alpha = 0.16f))
                                    .padding(vertical = 12.dp, horizontal = 8.dp)
                                    .testTag(tag),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(label, color = TextSecondary, fontSize = 11.sp)
                                    Text(
                                        text = code,
                                        color = Color(0xFF7DD3FC),
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 2.sp
                                    )
                                }
                            }
                        }
                    }

                    if (tgAuthStatusMsg != null) {
                        Text(
                            text = tgAuthStatusMsg ?: "",
                            color = Color(0xFFFCA5A5),
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = CyanGlow,
                                strokeWidth = 2.dp
                            )
                            Text(
                                text = "Ожидаем подтверждения в боте...",
                                color = TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }

                    val deepLink = if (botUsername.isNotBlank()) {
                        "https://t.me/$botUsername?start=tgauth_${tgReq.token}"
                    } else {
                        ""
                    }
                    Button(
                        onClick = {
                            if (deepLink.isNotBlank()) {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(deepLink)))
                                }
                            } else {
                                clipboardManager.setText(AnnotatedString("/start tgauth_${tgReq.token}"))
                                tgAuthStatusMsg = "Юзернейм бота не задан в админке. Команда /start tgauth_${tgReq.token} скопирована."
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF38BDF8),
                            contentColor = VoidBlack
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("tg_auth_open_bot_button")
                    ) {
                        Icon(
                            imageVector = if (deepLink.isNotBlank()) Icons.AutoMirrored.Filled.Send else Icons.Default.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (deepLink.isNotBlank()) "Открыть бота в Telegram" else "Скопировать команду для бота",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    TextButton(
                        onClick = {
                            val tok = tgReq.token
                            activeTgAuth = null
                            scope.launch { repository.cancelTelegramAuth(tok) }
                        },
                        modifier = Modifier.testTag("tg_auth_cancel_button")
                    ) {
                        Text("Отмена", color = TextSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun getTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = CyanGlow,
    unfocusedBorderColor = CardBorderSubtle,
    focusedLabelColor = CyanGlow,
    unfocusedLabelColor = TextSecondary,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    cursorColor = CyanGlow
)
