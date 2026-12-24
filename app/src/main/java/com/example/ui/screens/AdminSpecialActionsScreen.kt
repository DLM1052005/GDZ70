package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.Grass
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AiModelAccessTier
import com.example.data.model.AiModelConfig
import com.example.data.model.PremiumPricingCalculator
import com.example.data.model.StarsConstants
import com.example.data.model.SubscriptionConfig
import com.example.data.model.SubscriptionTier
import com.example.data.model.SystemSettings
import com.example.data.model.TonAddressUtils
import com.example.data.model.TonConstants
import com.example.data.model.User
import com.example.data.repository.GdzRepository
import com.example.ui.components.LiquidGlassCard
import com.example.ui.theme.CardBorderSubtle
import com.example.ui.theme.CardSurfaceDark
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.GoldCoin
import com.example.ui.theme.IndigoAura
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.launch

@Composable
fun AdminSpecialActionsScreen(
    currentUser: User,
    repository: GdzRepository,
    onBackToMenu: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val systemSettings by repository.systemSettings.collectAsState()
    var isSaving by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var showUploadUpdateDialog by remember { mutableStateOf(false) }
    var showWalletDialog by remember { mutableStateOf(false) }

    var gramRate by remember(systemSettings.gramRubRate) {
        mutableStateOf(
            if (systemSettings.gramRubRate > 0.0) systemSettings.gramRubRate else TonConstants.DEFAULT_GRAM_RUB_RATE
        )
    }
    var rub30Str by remember(systemSettings.premium30dRub) {
        mutableStateOf(PremiumPricingCalculator.formatRub(systemSettings.premium30dRub))
    }
    var gram30Str by remember(systemSettings.premium30dGram, systemSettings.premium30dRub, systemSettings.gramRubRate) {
        val g = if (systemSettings.premium30dGram > 0.0) systemSettings.premium30dGram
        else PremiumPricingCalculator.gramFromRub(systemSettings.premium30dRub, gramRate)
        mutableStateOf(PremiumPricingCalculator.formatGram(g))
    }
    var rub10Str by remember(systemSettings.premium10dRub) {
        mutableStateOf(PremiumPricingCalculator.formatRub(systemSettings.premium10dRub))
    }
    var gram10Str by remember(systemSettings.premium10dGram, systemSettings.premium10dRub, systemSettings.gramRubRate) {
        val g = if (systemSettings.premium10dGram > 0.0) systemSettings.premium10dGram
        else PremiumPricingCalculator.gramFromRub(systemSettings.premium10dRub, gramRate)
        mutableStateOf(PremiumPricingCalculator.formatGram(g))
    }
    var discountStr by remember(systemSettings.premiumDiscountPercent) {
        mutableStateOf(systemSettings.premiumDiscountPercent.toString())
    }
    var coinsPerRubStr by remember(systemSettings.coinsPerRub) {
        mutableStateOf(PremiumPricingCalculator.formatRub(systemSettings.coinsPerRub))
    }
    var starsBotUsernameStr by remember(systemSettings.starsBotUsername) {
        mutableStateOf(systemSettings.normalizedStarsBotUsername())
    }
    var stars10dStr by remember(systemSettings.stars10dPrice) {
        mutableStateOf(systemSettings.effective10dStars().toString())
    }
    var stars30dStr by remember(systemSettings.stars30dPrice) {
        mutableStateOf(systemSettings.effective30dStars().toString())
    }
    var coinsPerStarStr by remember(systemSettings.coinsPerStar) {
        mutableStateOf(PremiumPricingCalculator.formatRub(systemSettings.coinsPerStar))
    }
    var isRefreshingRate by remember { mutableStateOf(false) }
    var currentSuperAdminLogin by remember { mutableStateOf<String?>(null) }
    var superAdminLoginStr by remember { mutableStateOf("") }
    var superAdminPasswordStr by remember { mutableStateOf("") }
    var superAdminPasswordVisible by remember { mutableStateOf(false) }

    val canMaint = currentUser.canToggleMaintenance()
    val canAiOff = currentUser.canToggleAiEnabled()
    val canAiDetailed = currentUser.canToggleAiDetailed()
    val canAiBrief = currentUser.canToggleAiBrief()
    val canBgTab = currentUser.canToggleBgTabDisabled()
    val canAiModels = currentUser.canManageAiModels()
    val canSubs = currentUser.canManageSubscriptions()
    val canSnow = currentUser.canToggleSnowMode()
    val canHalloween = currentUser.canToggleHalloweenMode()
    val canSummer = currentUser.canToggleSummerMode()
    val canSpring = currentUser.canToggleSpringMode()
    val canAutumn = currentUser.canToggleAutumnMode()
    val canFloatingMiniApp = currentUser.canToggleFloatingMiniApp() || canMaint
    val canAnySeasonal = canSnow || canHalloween || canSummer || canSpring || canAutumn
    val hasAnyAccess = canMaint || canAiOff || canAiDetailed || canAiBrief ||
        canBgTab || canAiModels || canSubs || canAnySeasonal || canFloatingMiniApp || currentUser.isAdmin

    var editableModels by remember(systemSettings.aiModelsJson) {
        mutableStateOf(systemSettings.parsedAiModels())
    }
    var editableSubConfig by remember(systemSettings.subscriptionConfigJson) {
        mutableStateOf(systemSettings.parsedSubscriptionConfig())
    }
    var editingSubTier by remember { mutableStateOf(SubscriptionTier.PLUS) }

    LaunchedEffect(currentUser.id) {
        if (hasAnyAccess) {
            repository.refreshSystemSettings()
            if (currentUser.isAdmin) {
                repository.syncLiveMarketGramRate(force = false)
                val existingSuper = repository.getBotWebSuperAdminUsername(currentUser)
                currentSuperAdminLogin = existingSuper
                if (!existingSuper.isNullOrBlank() && superAdminLoginStr.isBlank()) {
                    superAdminLoginStr = existingSuper
                }
            }
        }
    }

    fun applySettings(next: SystemSettings, successLabel: String) {
        if (isSaving) return
        isSaving = true
        statusMessage = null
        scope.launch {
            val res = repository.updateSystemSettings(currentUser, next)
            isSaving = false
            res.onSuccess {
                statusMessage = successLabel
            }.onFailure { err ->
                statusMessage = err.localizedMessage ?: "Не удалось обновить настройки"
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBackToMenu,
                modifier = Modifier.testTag("admin_special_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Назад в админку",
                    tint = CyanGlow
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Спец.действия",
                    color = TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Технический режим, сезонные эффекты и управление нейросетью",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
            }
            if (isSaving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = CyanGlow,
                    strokeWidth = 2.dp
                )
            }
        }

        if (!hasAnyAccess) {
            Spacer(modifier = Modifier.height(24.dp))
            LiquidGlassCard(
                shape = RoundedCornerShape(18.dp),
                glowAccentColor = GoldCoin,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = GoldCoin, modifier = Modifier.size(36.dp))
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Нет доступа к спец.действиям",
                        color = GoldCoin,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Обратитесь к главному администратору для выдачи соответствующих прав.",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                }
            }
            return@Column
        }

        if (statusMessage != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(CyanGlow.copy(alpha = 0.14f))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = statusMessage ?: "",
                    color = CyanGlow,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        if (canMaint) {
            Spacer(modifier = Modifier.height(14.dp))
            LiquidGlassCard(
                shape = RoundedCornerShape(20.dp),
                glowAccentColor = GoldCoin,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(GoldCoin.copy(alpha = 0.22f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Engineering, contentDescription = null, tint = GoldCoin, modifier = Modifier.size(22.dp))
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Технический режим",
                                    color = TextPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (systemSettings.maintenanceEnabled) {
                                        "Активен — обычным ученикам показаны тех. работы"
                                    } else {
                                        "Выключен — доступ открыт всем"
                                    },
                                    color = if (systemSettings.maintenanceEnabled) GoldCoin else TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                        Switch(
                            checked = systemSettings.maintenanceEnabled,
                            onCheckedChange = { enabled ->
                                applySettings(
                                    next = systemSettings.copy(maintenanceEnabled = enabled),
                                    successLabel = if (enabled) "Технический режим включён" else "Технический режим отключён"
                                )
                            },
                            enabled = !isSaving,
                            modifier = Modifier.testTag("special_maintenance_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = VoidBlack,
                                checkedTrackColor = GoldCoin
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Доступ во время технических работ:",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    SpecialActionCheckboxRow(
                        title = "Дать доступ работать модераторам",
                        subtitle = "Модераторы смогут продолжить работу",
                        checked = systemSettings.maintenanceAllowModerators,
                        accentColor = CyanGlow,
                        enabled = !isSaving,
                        testTag = "special_maint_allow_mod_checkbox",
                        onCheckedChange = { checked ->
                            applySettings(
                                next = systemSettings.copy(maintenanceAllowModerators = checked),
                                successLabel = if (checked) "Доступ модераторам при тех. работах разрешён" else "Доступ модераторам (без FastConnect) закрыт"
                            )
                        }
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    SpecialActionCheckboxRow(
                        title = "Разрешить FastConnect",
                        subtitle = "Пропускать пользователей и модераторов с правом FastConnect",
                        checked = systemSettings.maintenanceAllowFastConnect,
                        accentColor = GoldCoin,
                        enabled = !isSaving,
                        testTag = "special_maint_allow_fastconnect_checkbox",
                        onCheckedChange = { checked ->
                            applySettings(
                                next = systemSettings.copy(maintenanceAllowFastConnect = checked),
                                successLabel = if (checked) "Вход по FastConnect разрешён" else "Вход по FastConnect отключён"
                            )
                        }
                    )
                }
            }
        }

        if (canAiOff || canAiDetailed || canAiBrief) {
            Spacer(modifier = Modifier.height(14.dp))
            LiquidGlassCard(
                shape = RoundedCornerShape(20.dp),
                glowAccentColor = IndigoAura,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(IndigoAura.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = IndigoAura, modifier = Modifier.size(20.dp))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Управление нейросетью",
                                color = TextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Отключение доступа к ИИ или отдельных режимов",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    if (canAiOff) {
                        SpecialActionSwitchRow(
                            title = "Выключить нейросеть",
                            subtitle = "Закрывает ИИ для всех (кроме админа): показывает сообщение о тех. работах",
                            icon = Icons.Default.PowerSettingsNew,
                            accentColor = Color(0xFFFCA5A5),
                            checked = systemSettings.aiGlobalDisabled,
                            enabled = !isSaving,
                            testTag = "special_ai_disable_switch",
                            onCheckedChange = { disabled ->
                                applySettings(
                                    next = systemSettings.copy(aiGlobalDisabled = disabled),
                                    successLabel = if (disabled) "Нейросеть отключена для пользователей" else "Нейросеть снова включена"
                                )
                            }
                        )
                    }

                    if (canAiDetailed) {
                        SpecialActionSwitchRow(
                            title = "Выключить «Развёрнутый» режим",
                            subtitle = "Запрещает выбор развёрнутого режима ответа всем пользователям",
                            icon = Icons.AutoMirrored.Filled.MenuBook,
                            accentColor = CyanGlow,
                            checked = systemSettings.aiDetailedDisabled,
                            enabled = !isSaving,
                            testTag = "special_ai_detailed_off_switch",
                            onCheckedChange = { disabled ->
                                applySettings(
                                    next = systemSettings.copy(aiDetailedDisabled = disabled),
                                    successLabel = if (disabled) "Развёрнутый режим ИИ отключён" else "Развёрнутый режим ИИ включён"
                                )
                            }
                        )
                    }

                    if (canAiBrief) {
                        SpecialActionSwitchRow(
                            title = "Выключить «Краткий» режим",
                            subtitle = "Запрещает выбор краткого режима ответа всем пользователям",
                            icon = Icons.Default.Bolt,
                            accentColor = GoldCoin,
                            checked = systemSettings.aiBriefDisabled,
                            enabled = !isSaving,
                            testTag = "special_ai_brief_off_switch",
                            onCheckedChange = { disabled ->
                                applySettings(
                                    next = systemSettings.copy(aiBriefDisabled = disabled),
                                    successLabel = if (disabled) "Краткий режим ИИ отключён" else "Краткий режим ИИ включён"
                                )
                            }
                        )
                    }
                }
            }
        }

        if (canBgTab) {
            Spacer(modifier = Modifier.height(14.dp))
            LiquidGlassCard(
                shape = RoundedCornerShape(20.dp),
                glowAccentColor = IndigoAura,
                modifier = Modifier.fillMaxWidth()
            ) {
                SpecialActionSwitchRow(
                    title = "Скрыть вкладку «Фоны» (кроме админов)",
                    subtitle = "Убирает вкладку фонов в настройках и отключает показ фона профиля у обычных аккаунтов и модераторов",
                    icon = Icons.Default.Wallpaper,
                    accentColor = IndigoAura,
                    checked = systemSettings.bgTabDisabled,
                    enabled = !isSaving,
                    testTag = "special_bg_tab_disable_switch",
                    onCheckedChange = { disabled ->
                        applySettings(
                            next = systemSettings.copy(bgTabDisabled = disabled),
                            successLabel = if (disabled) "Вкладка «Фоны» скрыта для не-админов" else "Вкладка «Фоны» снова доступна"
                        )
                    }
                )
            }
        }

        if (canAiModels) {
            Spacer(modifier = Modifier.height(14.dp))
            AiModelsAdminConfigCard(
                models = editableModels,
                isSaving = isSaving,
                onModelsChange = { editableModels = it },
                onSave = {
                    applySettings(
                        next = systemSettings.copy(aiModelsJson = AiModelConfig.toJson(editableModels)),
                        successLabel = "Конфигурация 4 моделей ИИ сохранена"
                    )
                }
            )
        }

        if (canSubs) {
            Spacer(modifier = Modifier.height(14.dp))
            SubscriptionQuotasAdminCard(
                config = editableSubConfig,
                selectedTier = editingSubTier,
                isSaving = isSaving,
                onSelectTier = { editingSubTier = it },
                onConfigChange = { editableSubConfig = it },
                onSave = {
                    applySettings(
                        next = systemSettings.copy(subscriptionConfigJson = editableSubConfig.toJson()),
                        successLabel = "Тарифы подписок и лимиты ИИ обновлены"
                    )
                }
            )
        }

        if (canAnySeasonal) {
            Spacer(modifier = Modifier.height(14.dp))
            LiquidGlassCard(
                shape = RoundedCornerShape(20.dp),
                glowAccentColor = CyanGlow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(CyanGlow.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.AcUnit, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(20.dp))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Сезонные режимы оформления",
                                color = TextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Глобальное включение эффектов (у пользователей есть тумблер в Настройках)",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    if (canSnow) {
                        SpecialActionSwitchRow(
                            title = "Новогодний снег",
                            subtitle = if (systemSettings.snowEnabled) {
                                "Включён — падают полупрозрачные снежинки"
                            } else {
                                "Выключен — эффект и настройка скрыты у всех"
                            },
                            icon = Icons.Default.AcUnit,
                            accentColor = CyanGlow,
                            checked = systemSettings.snowEnabled,
                            enabled = !isSaving,
                            testTag = "special_snow_switch",
                            onCheckedChange = { enabled ->
                                applySettings(
                                    next = systemSettings.copy(snowEnabled = enabled),
                                    successLabel = if (enabled) "Новогодний снег включён для всех пользователей" else "Новогодний снег отключён"
                                )
                            }
                        )
                    }

                    if (canHalloween) {
                        SpecialActionSwitchRow(
                            title = "Хеллоуин режим",
                            subtitle = if (systemSettings.halloweenEnabled) {
                                "Включён — сверху падают полупрозрачные тыковки"
                            } else {
                                "Выключен — тыковки и настройка скрыты у всех"
                            },
                            icon = Icons.Default.LocalFireDepartment,
                            accentColor = Color(0xFFFB923C),
                            checked = systemSettings.halloweenEnabled,
                            enabled = !isSaving,
                            testTag = "special_halloween_switch",
                            onCheckedChange = { enabled ->
                                applySettings(
                                    next = systemSettings.copy(halloweenEnabled = enabled),
                                    successLabel = if (enabled) "Хеллоуин режим включён для всех пользователей" else "Хеллоуин режим отключён"
                                )
                            }
                        )
                    }

                    if (canSummer) {
                        SpecialActionSwitchRow(
                            title = "Режим лета",
                            subtitle = if (systemSettings.summerEnabled) {
                                "Включён — внизу экрана приливают полупрозрачные волны"
                            } else {
                                "Выключен — волны и настройка скрыты у всех"
                            },
                            icon = Icons.Default.Waves,
                            accentColor = Color(0xFF38BDF8),
                            checked = systemSettings.summerEnabled,
                            enabled = !isSaving,
                            testTag = "special_summer_switch",
                            onCheckedChange = { enabled ->
                                applySettings(
                                    next = systemSettings.copy(summerEnabled = enabled),
                                    successLabel = if (enabled) "Режим лета включён для всех пользователей" else "Режим лета отключён"
                                )
                            }
                        )
                    }

                    if (canSpring) {
                        SpecialActionSwitchRow(
                            title = "Режим весны",
                            subtitle = if (systemSettings.springEnabled) {
                                "Включён — внизу трава и полупрозрачные листочки"
                            } else {
                                "Выключен — трава с листочками и настройка скрыты"
                            },
                            icon = Icons.Default.Grass,
                            accentColor = Color(0xFF4ADE80),
                            checked = systemSettings.springEnabled,
                            enabled = !isSaving,
                            testTag = "special_spring_switch",
                            onCheckedChange = { enabled ->
                                applySettings(
                                    next = systemSettings.copy(springEnabled = enabled),
                                    successLabel = if (enabled) "Режим весны включён для всех пользователей" else "Режим весны отключён"
                                )
                            }
                        )
                    }

                    if (canAutumn) {
                        SpecialActionSwitchRow(
                            title = "Режим осени",
                            subtitle = if (systemSettings.autumnEnabled) {
                                "Включён — падают листики (10 градиентов от жёлтого к оранжевому)"
                            } else {
                                "Выключен — осенний листопад и настройка скрыты"
                            },
                            icon = Icons.Default.Eco,
                            accentColor = GoldCoin,
                            checked = systemSettings.autumnEnabled,
                            enabled = !isSaving,
                            testTag = "special_autumn_switch",
                            onCheckedChange = { enabled ->
                                applySettings(
                                    next = systemSettings.copy(autumnEnabled = enabled),
                                    successLabel = if (enabled) "Режим осени включён для всех пользователей" else "Режим осени отключён"
                                )
                            }
                        )
                    }
                }
            }
        }

        if (currentUser.isAdmin) {
            Spacer(modifier = Modifier.height(14.dp))
            LiquidGlassCard(
                shape = RoundedCornerShape(20.dp),
                glowAccentColor = CyanGlow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(CyanGlow.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.CurrencyExchange, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(22.dp))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Premium, GRAM (TON) и скидки",
                                color = TextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Курс: 1 GRAM ≈ ${PremiumPricingCalculator.formatRub(gramRate)} ₽ • Кошелёк: ${TonAddressUtils.formatCompact(systemSettings.tonWalletAddress)}",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        IconButton(
                            onClick = {
                                if (!isRefreshingRate) {
                                    isRefreshingRate = true
                                    scope.launch {
                                        val res = repository.refreshLiveGramRateAndOverview()
                                        isRefreshingRate = false
                                        res.onSuccess { ov ->
                                            if (ov.gramRubRate > 0.0) {
                                                gramRate = ov.gramRubRate
                                                val r30 = rub30Str.replace(',', '.').toDoubleOrNull()
                                                if (r30 != null) {
                                                    gram30Str = PremiumPricingCalculator.formatGram(
                                                        PremiumPricingCalculator.gramFromRub(r30, ov.gramRubRate)
                                                    )
                                                }
                                                val r10 = rub10Str.replace(',', '.').toDoubleOrNull()
                                                if (r10 != null) {
                                                    gram10Str = PremiumPricingCalculator.formatGram(
                                                        PremiumPricingCalculator.gramFromRub(r10, ov.gramRubRate)
                                                    )
                                                }
                                                statusMessage = "Курс обновлён: 1 GRAM = ${PremiumPricingCalculator.formatRub(ov.gramRubRate)} ₽"
                                            }
                                        }.onFailure {
                                            statusMessage = it.localizedMessage ?: "Не удалось обновить курс GRAM"
                                        }
                                    }
                                }
                            },
                            enabled = !isRefreshingRate,
                            modifier = Modifier.testTag("special_refresh_gram_rate_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Обновить курс GRAM", tint = CyanGlow)
                        }
                    }

                    val priceFieldColors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyanGlow,
                        unfocusedBorderColor = CardBorderSubtle,
                        focusedLabelColor = CyanGlow,
                        unfocusedLabelColor = TextSecondary,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )

                    Text("План 30 дней:", color = GoldCoin, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = rub30Str,
                            onValueChange = { raw ->
                                rub30Str = raw
                                val parsed = raw.replace(',', '.').toDoubleOrNull()
                                if (parsed != null && parsed >= 0.0) {
                                    gram30Str = PremiumPricingCalculator.formatGram(
                                        PremiumPricingCalculator.gramFromRub(parsed, gramRate)
                                    )
                                }
                            },
                            label = { Text("Цена (₽)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("special_price_30d_rub_input"),
                            colors = priceFieldColors
                        )
                        OutlinedTextField(
                            value = gram30Str,
                            onValueChange = { raw ->
                                gram30Str = raw
                                val parsed = raw.replace(',', '.').toDoubleOrNull()
                                if (parsed != null && parsed >= 0.0) {
                                    rub30Str = PremiumPricingCalculator.formatRub(
                                        PremiumPricingCalculator.rubFromGram(parsed, gramRate)
                                    )
                                }
                            },
                            label = { Text("Цена (GRAM)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("special_price_30d_gram_input"),
                            colors = priceFieldColors
                        )
                    }

                    Text("План 10 дней:", color = CyanGlow, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = rub10Str,
                            onValueChange = { raw ->
                                rub10Str = raw
                                val parsed = raw.replace(',', '.').toDoubleOrNull()
                                if (parsed != null && parsed >= 0.0) {
                                    gram10Str = PremiumPricingCalculator.formatGram(
                                        PremiumPricingCalculator.gramFromRub(parsed, gramRate)
                                    )
                                }
                            },
                            label = { Text("Цена (₽)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("special_price_10d_rub_input"),
                            colors = priceFieldColors
                        )
                        OutlinedTextField(
                            value = gram10Str,
                            onValueChange = { raw ->
                                gram10Str = raw
                                val parsed = raw.replace(',', '.').toDoubleOrNull()
                                if (parsed != null && parsed >= 0.0) {
                                    rub10Str = PremiumPricingCalculator.formatRub(
                                        PremiumPricingCalculator.rubFromGram(parsed, gramRate)
                                    )
                                }
                            },
                            label = { Text("Цена (GRAM)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("special_price_10d_gram_input"),
                            colors = priceFieldColors
                        )
                    }

                    OutlinedTextField(
                        value = discountStr,
                        onValueChange = { raw ->
                            discountStr = raw.filter { it.isDigit() }.take(2)
                        },
                        label = { Text("Скидка на Premium (%)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("special_premium_discount_input"),
                        colors = priceFieldColors
                    )

                    OutlinedTextField(
                        value = coinsPerRubStr,
                        onValueChange = { raw -> coinsPerRubStr = raw },
                        label = { Text("Монет за 1 ₽ (курс монет)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("special_coins_per_rub_input"),
                        colors = priceFieldColors
                    )
                    val previewCpr = coinsPerRubStr.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 }
                        ?: systemSettings.coinsPerRub
                    Text(
                        text = "1 ₽ → ${PremiumPricingCalculator.coinsFromRub(1.0, previewCpr)} монет (при .5 округляется вверх)",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )

                    Text("Оплата Telegram Stars ⭐:", color = GoldCoin, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(
                        value = starsBotUsernameStr,
                        onValueChange = { raw -> starsBotUsernameStr = raw.trim().removePrefix("@") },
                        label = { Text("@username Telegram-бота (без @)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("special_stars_bot_username_input"),
                        colors = priceFieldColors
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = stars10dStr,
                            onValueChange = { raw -> stars10dStr = raw.filter { it.isDigit() }.take(6) },
                            label = { Text("10 дн. (⭐)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("special_stars_10d_input"),
                            colors = priceFieldColors
                        )
                        OutlinedTextField(
                            value = stars30dStr,
                            onValueChange = { raw -> stars30dStr = raw.filter { it.isDigit() }.take(6) },
                            label = { Text("30 дн. (⭐)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("special_stars_30d_input"),
                            colors = priceFieldColors
                        )
                        OutlinedTextField(
                            value = coinsPerStarStr,
                            onValueChange = { raw -> coinsPerStarStr = raw },
                            label = { Text("Монет за 1 ⭐") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("special_coins_per_star_input"),
                            colors = priceFieldColors
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val r30 = rub30Str.replace(',', '.').toDoubleOrNull() ?: systemSettings.premium30dRub
                                val g30 = gram30Str.replace(',', '.').toDoubleOrNull() ?: PremiumPricingCalculator.gramFromRub(r30, gramRate)
                                val r10 = rub10Str.replace(',', '.').toDoubleOrNull() ?: systemSettings.premium10dRub
                                val g10 = gram10Str.replace(',', '.').toDoubleOrNull() ?: PremiumPricingCalculator.gramFromRub(r10, gramRate)
                                val disc = (discountStr.toIntOrNull() ?: 0).coerceIn(0, 99)
                                val cpr = (coinsPerRubStr.replace(',', '.').toDoubleOrNull() ?: systemSettings.coinsPerRub)
                                    .coerceAtLeast(0.01)
                                val s10 = (stars10dStr.toIntOrNull() ?: systemSettings.effective10dStars()).coerceAtLeast(1)
                                val s30 = (stars30dStr.toIntOrNull() ?: systemSettings.effective30dStars()).coerceAtLeast(1)
                                val cps = (coinsPerStarStr.replace(',', '.').toDoubleOrNull() ?: systemSettings.coinsPerStar)
                                    .coerceAtLeast(0.1)
                                applySettings(
                                    next = systemSettings.copy(
                                        premium30dRub = r30.coerceAtLeast(TonConstants.MIN_TEST_RUB),
                                        premium30dGram = g30.coerceAtLeast(TonConstants.MIN_TEST_GRAM),
                                        premium10dRub = r10.coerceAtLeast(TonConstants.MIN_TEST_RUB),
                                        premium10dGram = g10.coerceAtLeast(TonConstants.MIN_TEST_GRAM),
                                        premiumDiscountPercent = disc,
                                        gramRubRate = gramRate,
                                        coinsPerRub = cpr,
                                        starsBotUsername = starsBotUsernameStr.trim().removePrefix("@"),
                                        stars10dPrice = s10,
                                        stars30dPrice = s30,
                                        coinsPerStar = cps
                                    ),
                                    successLabel = "Цены TON, Telegram Stars и скидка (-$disc%) сохранены"
                                )
                            },
                            enabled = !isSaving,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = VoidBlack),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("special_save_ton_pricing_button")
                        ) {
                            Text("Сохранить цены", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }

                        OutlinedButton(
                            onClick = { showWalletDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("special_open_ton_wallet_button")
                        ) {
                            Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = GoldCoin, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Счёт кошелька", color = GoldCoin, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        }
                    }

                    SpecialActionSwitchRow(
                        title = "Тестовый режим оплаты (Песочница)",
                        subtitle = if (systemSettings.paymentSandboxEnabled) {
                            "Включён — рядом с покупкой Premium у админа появилась галочка «Тест» для симуляции сети TON"
                        } else {
                            "Выключен — песочница скрыта, работает только реальная сеть TON"
                        },
                        icon = Icons.Default.CurrencyExchange,
                        accentColor = GoldCoin,
                        checked = systemSettings.paymentSandboxEnabled,
                        enabled = !isSaving,
                        testTag = "special_sandbox_payment_switch",
                        onCheckedChange = { enabled ->
                            applySettings(
                                next = systemSettings.copy(paymentSandboxEnabled = enabled),
                                successLabel = if (enabled) "Песочница оплаты TON включена для админа" else "Песочница оплаты отключена"
                            )
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            LiquidGlassCard(
                shape = RoundedCornerShape(20.dp),
                glowAccentColor = IndigoAura,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("special_super_admin_credentials_card")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(IndigoAura.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AdminPanelSettings,
                                contentDescription = "Супер-админ веб-панели",
                                tint = IndigoAura,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Доступ Супер-админа (/admin)",
                                color = TextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (!currentSuperAdminLogin.isNullOrBlank()) {
                                    "Текущий логин на сайте бота: $currentSuperAdminLogin"
                                } else {
                                    "Задать или восстановить логин и пароль супер-админа веб-панели бота"
                                },
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    val credFieldColors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = IndigoAura,
                        unfocusedBorderColor = CardBorderSubtle,
                        focusedLabelColor = IndigoAura,
                        unfocusedLabelColor = TextSecondary,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )

                    OutlinedTextField(
                        value = superAdminLoginStr,
                        onValueChange = { raw ->
                            superAdminLoginStr = raw.filter { !it.isWhitespace() }.take(50)
                        },
                        label = { Text("Новый логин супер-админа") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("special_super_admin_login_input"),
                        colors = credFieldColors
                    )

                    OutlinedTextField(
                        value = superAdminPasswordStr,
                        onValueChange = { raw -> superAdminPasswordStr = raw.take(100) },
                        label = { Text("Новый пароль супер-админа") },
                        singleLine = true,
                        visualTransformation = if (superAdminPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            IconButton(
                                onClick = { superAdminPasswordVisible = !superAdminPasswordVisible }
                            ) {
                                Icon(
                                    imageVector = if (superAdminPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (superAdminPasswordVisible) "Скрыть пароль" else "Показать пароль",
                                    tint = TextSecondary
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("special_super_admin_password_input"),
                        colors = credFieldColors
                    )

                    Button(
                        onClick = {
                            if (isSaving) return@Button
                            val cleanLogin = superAdminLoginStr.trim()
                            if (cleanLogin.length < 3) {
                                statusMessage = "Логин супер-админа должен содержать минимум 3 символа"
                                return@Button
                            }
                            if (superAdminPasswordStr.length < 4) {
                                statusMessage = "Пароль супер-админа должен содержать минимум 4 символа"
                                return@Button
                            }
                            isSaving = true
                            statusMessage = null
                            scope.launch {
                                val res = repository.updateBotWebSuperAdminCredentials(
                                    actor = currentUser,
                                    newUsername = cleanLogin,
                                    newPassword = superAdminPasswordStr
                                )
                                isSaving = false
                                res.onSuccess { savedLogin ->
                                    currentSuperAdminLogin = savedLogin
                                    superAdminLoginStr = savedLogin
                                    superAdminPasswordStr = ""
                                    statusMessage = "Новый логин ($savedLogin) и пароль супер-админа сохранены"
                                }.onFailure { err ->
                                    statusMessage = err.localizedMessage ?: "Не удалось обновить данные супер-админа"
                                }
                            }
                        },
                        enabled = !isSaving,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = IndigoAura, contentColor = TextPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("special_save_super_admin_button")
                    ) {
                        Text("Сохранить логин и пароль супер-админа", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            LiquidGlassCard(
                shape = RoundedCornerShape(20.dp),
                glowAccentColor = CyanGlow,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("special_liquid_glass_control_card")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(CyanGlow.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Waves,
                                contentDescription = "Управление жидким стеклом",
                                tint = CyanGlow,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Жидкое стекло (Интерфейс)",
                                color = TextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Принудительное отключение эффекта стекла (плавные перекаты и пузырьки сохраняются)",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    SpecialActionSwitchRow(
                        title = "Выключить для обычного приложения",
                        subtitle = if (systemSettings.forceDisableLiquidGlassApp) {
                            "Принудительно выключено на Android у всех пользователей"
                        } else {
                            "Разрешено — пользователи сами управляют стеклом в профиле"
                        },
                        icon = Icons.Default.Waves,
                        accentColor = CyanGlow,
                        checked = systemSettings.forceDisableLiquidGlassApp,
                        enabled = !isSaving,
                        testTag = "special_disable_glass_app_switch",
                        onCheckedChange = { disabled ->
                            applySettings(
                                next = systemSettings.copy(forceDisableLiquidGlassApp = disabled),
                                successLabel = if (disabled) "Жидкое стекло принудительно отключено в приложении" else "Жидкое стекло снова разрешено в приложении"
                            )
                        }
                    )

                    SpecialActionSwitchRow(
                        title = "Выключить для Render (Telegram Mini App)",
                        subtitle = if (systemSettings.forceDisableLiquidGlassMiniApp) {
                            "Принудительно выключено в iOS Telegram Mini App (без blur-слоёв)"
                        } else {
                            "Включено — используется облегчённое стекло в iOS Telegram Mini App"
                        },
                        icon = Icons.Default.Waves,
                        accentColor = IndigoAura,
                        checked = systemSettings.forceDisableLiquidGlassMiniApp,
                        enabled = !isSaving,
                        testTag = "special_disable_glass_miniapp_switch",
                        onCheckedChange = { disabled ->
                            applySettings(
                                next = systemSettings.copy(forceDisableLiquidGlassMiniApp = disabled),
                                successLabel = if (disabled) "Жидкое стекло принудительно отключено для Mini App (Render)" else "Жидкое стекло разрешено для Mini App (Render)"
                            )
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            LiquidGlassCard(
                shape = RoundedCornerShape(20.dp),
                glowAccentColor = Color(0xFF38BDF8),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("special_tg_auth_control_card")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF38BDF8).copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Вход через Telegram",
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Вход через Telegram",
                                color = TextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Отключение входа и регистрации через Telegram (привязка для уведомлений в настройках остаётся рабочей)",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    val allTgAuthOff = systemSettings.tgAuthDisabledApk && systemSettings.tgAuthDisabledMiniApp
                    SpecialActionSwitchRow(
                        title = "Отключить вход через Telegram везде",
                        subtitle = if (allTgAuthOff) {
                            "Отключено для Android-приложения (APK) и Telegram Mini App"
                        } else {
                            "Общий переключатель для APK и Telegram сразу"
                        },
                        icon = Icons.AutoMirrored.Filled.Send,
                        accentColor = Color(0xFFEF4444),
                        checked = allTgAuthOff,
                        enabled = !isSaving,
                        testTag = "special_tg_auth_all_off_switch",
                        onCheckedChange = { disabled ->
                            applySettings(
                                next = systemSettings.copy(
                                    tgAuthDisabledApk = disabled,
                                    tgAuthDisabledMiniApp = disabled
                                ),
                                successLabel = if (disabled) "Вход через Telegram отключён везде (APK + ТГ)" else "Вход через Telegram снова включён везде"
                            )
                        }
                    )

                    SpecialActionSwitchRow(
                        title = "Отключить вход в APK",
                        subtitle = if (systemSettings.tgAuthDisabledApk) {
                            "Кнопка входа/регистрации через Telegram скрыта в Android APK"
                        } else {
                            "Вход через Telegram разрешён в Android APK"
                        },
                        icon = Icons.Default.Lock,
                        accentColor = CyanGlow,
                        checked = systemSettings.tgAuthDisabledApk,
                        enabled = !isSaving,
                        testTag = "special_tg_auth_apk_off_switch",
                        onCheckedChange = { disabled ->
                            applySettings(
                                next = systemSettings.copy(tgAuthDisabledApk = disabled),
                                successLabel = if (disabled) "Вход через Telegram отключён в APK" else "Вход через Telegram включён в APK"
                            )
                        }
                    )

                    SpecialActionSwitchRow(
                        title = "Отключить вход в Telegram (Mini App)",
                        subtitle = if (systemSettings.tgAuthDisabledMiniApp) {
                            "Вход через Telegram отключён для веб-версии и Mini App"
                        } else {
                            "Вход через Telegram разрешён в Mini App"
                        },
                        icon = Icons.Default.Lock,
                        accentColor = IndigoAura,
                        checked = systemSettings.tgAuthDisabledMiniApp,
                        enabled = !isSaving,
                        testTag = "special_tg_auth_tg_off_switch",
                        onCheckedChange = { disabled ->
                            applySettings(
                                next = systemSettings.copy(tgAuthDisabledMiniApp = disabled),
                                successLabel = if (disabled) "Вход через Telegram отключён в Mini App" else "Вход через Telegram включён в Mini App"
                            )
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            LiquidGlassCard(
                shape = RoundedCornerShape(20.dp),
                glowAccentColor = GoldCoin,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("special_payment_methods_control_card")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(GoldCoin.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CurrencyExchange,
                                contentDescription = "Способы оплаты",
                                tint = GoldCoin,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Способы оплаты (APK / ТГ)",
                                color = TextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Отключение отдельных видов оплаты везде или раздельно для APK и Telegram",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    // Group 1: Coins
                    Text(
                        text = "Монеты",
                        color = GoldCoin,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    val allCoinsOff = systemSettings.payCoinsDisabledApk && systemSettings.payCoinsDisabledTg
                    SpecialActionSwitchRow(
                        title = "Отключить монеты везде",
                        subtitle = if (allCoinsOff) "Оплата монетами отключена в APK и Telegram" else "Сразу отключить оплату монетами для всех платформ",
                        icon = Icons.Default.MonetizationOn,
                        accentColor = Color(0xFFEF4444),
                        checked = allCoinsOff,
                        enabled = !isSaving,
                        testTag = "special_pay_coins_all_off_switch",
                        onCheckedChange = { disabled ->
                            applySettings(
                                next = systemSettings.copy(
                                    payCoinsDisabledApk = disabled,
                                    payCoinsDisabledTg = disabled
                                ),
                                successLabel = if (disabled) "Оплата монетами отключена везде" else "Оплата монетами включена везде"
                            )
                        }
                    )
                    SpecialActionSwitchRow(
                        title = "Отключить монеты только в APK",
                        subtitle = if (systemSettings.payCoinsDisabledApk) "Запрещена в Android APK" else "Разрешена в Android APK",
                        icon = Icons.Default.MonetizationOn,
                        accentColor = GoldCoin,
                        checked = systemSettings.payCoinsDisabledApk,
                        enabled = !isSaving,
                        testTag = "special_pay_coins_apk_off_switch",
                        onCheckedChange = { disabled ->
                            applySettings(
                                next = systemSettings.copy(payCoinsDisabledApk = disabled),
                                successLabel = if (disabled) "Оплата монетами отключена в APK" else "Оплата монетами включена в APK"
                            )
                        }
                    )
                    SpecialActionSwitchRow(
                        title = "Отключить монеты только в ТГ",
                        subtitle = if (systemSettings.payCoinsDisabledTg) "Запрещена в Telegram (Mini App)" else "Разрешена в Telegram (Mini App)",
                        icon = Icons.Default.MonetizationOn,
                        accentColor = IndigoAura,
                        checked = systemSettings.payCoinsDisabledTg,
                        enabled = !isSaving,
                        testTag = "special_pay_coins_tg_off_switch",
                        onCheckedChange = { disabled ->
                            applySettings(
                                next = systemSettings.copy(payCoinsDisabledTg = disabled),
                                successLabel = if (disabled) "Оплата монетами отключена в Telegram" else "Оплата монетами включена в Telegram"
                            )
                        }
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    // Group 2: GRAM (TON)
                    Text(
                        text = "GRAM (TON / Крипта)",
                        color = CyanGlow,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    val allGramOff = systemSettings.payGramDisabledApk && systemSettings.payGramDisabledTg
                    SpecialActionSwitchRow(
                        title = "Отключить GRAM везде",
                        subtitle = if (allGramOff) "Оплата GRAM отключена в APK и Telegram" else "Сразу отключить оплату GRAM для всех платформ",
                        icon = Icons.Default.AccountBalanceWallet,
                        accentColor = Color(0xFFEF4444),
                        checked = allGramOff,
                        enabled = !isSaving,
                        testTag = "special_pay_gram_all_off_switch",
                        onCheckedChange = { disabled ->
                            applySettings(
                                next = systemSettings.copy(
                                    payGramDisabledApk = disabled,
                                    payGramDisabledTg = disabled
                                ),
                                successLabel = if (disabled) "Оплата GRAM отключена везде" else "Оплата GRAM включена везде"
                            )
                        }
                    )
                    SpecialActionSwitchRow(
                        title = "Отключить GRAM только в APK",
                        subtitle = if (systemSettings.payGramDisabledApk) "Запрещена в Android APK" else "Разрешена в Android APK",
                        icon = Icons.Default.AccountBalanceWallet,
                        accentColor = CyanGlow,
                        checked = systemSettings.payGramDisabledApk,
                        enabled = !isSaving,
                        testTag = "special_pay_gram_apk_off_switch",
                        onCheckedChange = { disabled ->
                            applySettings(
                                next = systemSettings.copy(payGramDisabledApk = disabled),
                                successLabel = if (disabled) "Оплата GRAM отключена в APK" else "Оплата GRAM включена в APK"
                            )
                        }
                    )
                    SpecialActionSwitchRow(
                        title = "Отключить GRAM только в ТГ",
                        subtitle = if (systemSettings.payGramDisabledTg) "Запрещена в ботах и Mini App" else "Разрешена в ботах и Mini App",
                        icon = Icons.Default.AccountBalanceWallet,
                        accentColor = IndigoAura,
                        checked = systemSettings.payGramDisabledTg,
                        enabled = !isSaving,
                        testTag = "special_pay_gram_tg_off_switch",
                        onCheckedChange = { disabled ->
                            applySettings(
                                next = systemSettings.copy(payGramDisabledTg = disabled),
                                successLabel = if (disabled) "Оплата GRAM отключена в Telegram" else "Оплата GRAM включена в Telegram"
                            )
                        }
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    // Group 3: Telegram Stars
                    Text(
                        text = "Telegram Stars ⭐",
                        color = IndigoAura,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    val allStarsOff = systemSettings.payStarsDisabledApk && systemSettings.payStarsDisabledTg
                    SpecialActionSwitchRow(
                        title = "Отключить Stars везде",
                        subtitle = if (allStarsOff) "Оплата Stars ⭐ отключена в APK и Telegram" else "Сразу отключить оплату Stars ⭐ для всех платформ",
                        icon = Icons.Default.Star,
                        accentColor = Color(0xFFEF4444),
                        checked = allStarsOff,
                        enabled = !isSaving,
                        testTag = "special_pay_stars_all_off_switch",
                        onCheckedChange = { disabled ->
                            applySettings(
                                next = systemSettings.copy(
                                    payStarsDisabledApk = disabled,
                                    payStarsDisabledTg = disabled
                                ),
                                successLabel = if (disabled) "Оплата Telegram Stars отключена везде" else "Оплата Telegram Stars включена везде"
                            )
                        }
                    )
                    SpecialActionSwitchRow(
                        title = "Отключить Stars только в APK",
                        subtitle = if (systemSettings.payStarsDisabledApk) "Запрещена в Android APK" else "Разрешена в Android APK",
                        icon = Icons.Default.Star,
                        accentColor = GoldCoin,
                        checked = systemSettings.payStarsDisabledApk,
                        enabled = !isSaving,
                        testTag = "special_pay_stars_apk_off_switch",
                        onCheckedChange = { disabled ->
                            applySettings(
                                next = systemSettings.copy(payStarsDisabledApk = disabled),
                                successLabel = if (disabled) "Оплата Telegram Stars отключена в APK" else "Оплата Telegram Stars включена в APK"
                            )
                        }
                    )
                    SpecialActionSwitchRow(
                        title = "Отключить Stars только в ТГ",
                        subtitle = if (systemSettings.payStarsDisabledTg) "Запрещена в ботах и Mini App" else "Разрешена в ботах и Mini App",
                        icon = Icons.Default.Star,
                        accentColor = IndigoAura,
                        checked = systemSettings.payStarsDisabledTg,
                        enabled = !isSaving,
                        testTag = "special_pay_stars_tg_off_switch",
                        onCheckedChange = { disabled ->
                            applySettings(
                                next = systemSettings.copy(payStarsDisabledTg = disabled),
                                successLabel = if (disabled) "Оплата Telegram Stars отключена в Telegram" else "Оплата Telegram Stars включена в Telegram"
                            )
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            LiquidGlassCard(
                shape = RoundedCornerShape(20.dp),
                glowAccentColor = Color(0xFF10B981),
                onClick = { showUploadUpdateDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("special_upload_update_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF10B981).copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = Color(0xFF10B981), modifier = Modifier.size(22.dp))
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Загрузка обновления",
                            color = TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Загрузить APK новой версии, описание изменений и режим установки",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        if (canFloatingMiniApp) {
            Spacer(modifier = Modifier.height(14.dp))
            LiquidGlassCard(
                shape = RoundedCornerShape(20.dp),
                glowAccentColor = CyanGlow,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("special_floating_miniapp_control_card")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Плавающие тумблеры (Telegram Mini App)",
                        color = TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    SpecialActionSwitchRow(
                        title = "Принудительно откл. плавающие тумблеры и слайдеры (Mini App)",
                        subtitle = if (systemSettings.forceDisableFloatingMiniApp) {
                            "Принудительно выключено у всех пользователей Telegram Mini App"
                        } else {
                            "Разрешено — пользователи могут включать режим в настройках бота"
                        },
                        icon = Icons.Default.Waves,
                        accentColor = CyanGlow,
                        checked = systemSettings.forceDisableFloatingMiniApp,
                        enabled = !isSaving,
                        testTag = "special_disable_floating_miniapp_switch",
                        onCheckedChange = { disabled ->
                            applySettings(
                                next = systemSettings.copy(forceDisableFloatingMiniApp = disabled),
                                successLabel = if (disabled) "Плавающие тумблеры Mini App принудительно отключены" else "Плавающие тумблеры Mini App снова разрешены"
                            )
                        }
                    )
                }
            }
        }

        if (systemSettings.updatedByName.isNotBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Последнее изменение: ${systemSettings.updatedByName} (${com.example.util.TimeUtils.formatServerTimestampMsk(systemSettings.updatedAt)} МСК)",
                color = TextSecondary,
                fontSize = 11.sp
            )
        }

        Spacer(modifier = Modifier.height(90.dp))
    }

    if (showUploadUpdateDialog) {
        AdminUploadUpdateDialog(
            currentUser = currentUser,
            repository = repository,
            onDismiss = { showUploadUpdateDialog = false },
            onSuccess = { uploaded ->
                showUploadUpdateDialog = false
                statusMessage = "Обновление v${uploaded.versionName} успешно опубликовано"
            }
        )
    }

    if (showWalletDialog) {
        AdminTonWalletDialog(
            repository = repository,
            sandboxAvailable = currentUser.isAdmin && systemSettings.paymentSandboxEnabled,
            onDismiss = { showWalletDialog = false }
        )
    }
}

@Composable
private fun SpecialActionCheckboxRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accentColor: Color,
    enabled: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CardSurfaceDark.copy(alpha = 0.72f))
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = { if (enabled) onCheckedChange(it) },
            colors = CheckboxDefaults.colors(
                checkedColor = accentColor,
                checkmarkColor = VoidBlack,
                uncheckedColor = TextSecondary
            )
        )
        Spacer(modifier = Modifier.width(4.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = TextSecondary, fontSize = 11.sp)
        }
    }
}

@Composable
private fun SpecialActionSwitchRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    checked: Boolean,
    enabled: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CardSurfaceDark.copy(alpha = 0.75f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(title, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = TextSecondary, fontSize = 11.sp, lineHeight = 15.sp)
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = VoidBlack,
                checkedTrackColor = accentColor
            )
        )
    }
}

@Composable
private fun AiModelsAdminConfigCard(
    models: List<AiModelConfig>,
    isSaving: Boolean,
    onModelsChange: (List<AiModelConfig>) -> Unit,
    onSave: () -> Unit
) {
    LiquidGlassCard(
        shape = RoundedCornerShape(20.dp),
        glowAccentColor = CyanGlow,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("special_ai_models_config_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(CyanGlow.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Memory, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(20.dp))
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Модели ИИ (OpenRouter)",
                        color = TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Названия в слайдере, блокировка, скрытие, тариф и возможности моделей",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }

            models.forEachIndexed { idx, model ->
                fun updateModel(transform: (AiModelConfig) -> AiModelConfig) {
                    val next = models.toMutableList()
                    next[idx] = transform(model)
                    onModelsChange(next)
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(DeepObsidian)
                        .border(1.dp, CardBorderSubtle, RoundedCornerShape(14.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = model.id,
                        color = CyanGlow,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedTextField(
                        value = model.customName,
                        onValueChange = { nextName -> updateModel { it.copy(customName = nextName) } },
                        label = { Text("Название (слайдер)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_model_name_$idx"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyanGlow,
                            unfocusedBorderColor = CardBorderSubtle,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AiModelAccessTier.entries.forEach { tierOpt ->
                            val selected = model.minTier == tierOpt
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) GoldCoin.copy(alpha = 0.22f) else CardSurfaceDark)
                                    .border(1.dp, if (selected) GoldCoin else CardBorderSubtle, RoundedCornerShape(10.dp))
                                    .clickable(enabled = !isSaving) {
                                        updateModel { it.copy(minTier = tierOpt) }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = tierOpt.displayName,
                                    color = if (selected) GoldCoin else TextSecondary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AdminModelFlagChip(
                            label = if (model.enabled) "Вкл." else "Заблок.",
                            active = model.enabled,
                            activeColor = Color(0xFF10B981),
                            onClick = { updateModel { it.copy(enabled = !it.enabled) } },
                            modifier = Modifier.weight(1f)
                        )
                        AdminModelFlagChip(
                            label = if (model.hidden) "Скрыта" else "Видна",
                            active = !model.hidden,
                            activeColor = CyanGlow,
                            onClick = { updateModel { it.copy(hidden = !it.hidden) } },
                            modifier = Modifier.weight(1f)
                        )
                        AdminModelFlagChip(
                            label = "Фото",
                            active = model.supportsMedia,
                            activeColor = GoldCoin,
                            onClick = { updateModel { it.copy(supportsMedia = !it.supportsMedia) } },
                            modifier = Modifier.weight(1f)
                        )
                        AdminModelFlagChip(
                            label = "Голос",
                            active = model.supportsVoice,
                            activeColor = IndigoAura,
                            onClick = { updateModel { it.copy(supportsVoice = !it.supportsVoice) } },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Button(
                onClick = onSave,
                enabled = !isSaving,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = VoidBlack),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("special_save_ai_models_button")
            ) {
                Text("Сохранить модели ИИ", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun AdminModelFlagChip(
    label: String,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) activeColor.copy(alpha = 0.2f) else CardSurfaceDark)
            .border(1.dp, if (active) activeColor else CardBorderSubtle, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (active) activeColor else TextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun SubscriptionQuotasAdminCard(
    config: SubscriptionConfig,
    selectedTier: SubscriptionTier,
    isSaving: Boolean,
    onSelectTier: (SubscriptionTier) -> Unit,
    onConfigChange: (SubscriptionConfig) -> Unit,
    onSave: () -> Unit
) {
    val tierCfg = config.forTier(selectedTier)
    fun updateTierCfg(transform: (com.example.data.model.SubscriptionTierQuotaConfig) -> com.example.data.model.SubscriptionTierQuotaConfig) {
        val next = when (selectedTier) {
            SubscriptionTier.NONE -> config.copy(none = transform(config.none))
            SubscriptionTier.PLUS -> config.copy(plus = transform(config.plus))
            SubscriptionTier.ULTRA -> config.copy(ultra = transform(config.ultra))
        }
        onConfigChange(next)
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = GoldCoin,
        unfocusedBorderColor = CardBorderSubtle,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary
    )

    LiquidGlassCard(
        shape = RoundedCornerShape(20.dp),
        glowAccentColor = GoldCoin,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("special_subscriptions_config_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(GoldCoin.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = GoldCoin, modifier = Modifier.size(20.dp))
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Подписки (Plus / Ultra) и лимиты ИИ",
                        color = TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Цены в ₽ (★ считаются по ceil(₽/1.3)), скидки 3/6 мес., лимиты токенов и фото",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SubscriptionTier.entries.forEach { t ->
                    val selected = selectedTier == t
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) GoldCoin.copy(alpha = 0.22f) else DeepObsidian)
                            .border(1.dp, if (selected) GoldCoin else CardBorderSubtle, RoundedCornerShape(10.dp))
                            .clickable(enabled = !isSaving) { onSelectTier(t) }
                            .testTag("admin_sub_tier_tab_${t.name}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = t.displayName,
                            color = if (selected) GoldCoin else TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (selectedTier != SubscriptionTier.NONE) {
                val monthlyStars = StarsConstants.starsFromRubCeil(tierCfg.monthlyRubPrice)
                OutlinedTextField(
                    value = if (tierCfg.monthlyRubPrice <= 0.0) "" else PremiumPricingCalculator.formatRub(tierCfg.monthlyRubPrice),
                    onValueChange = { raw ->
                        val parsed = raw.replace(',', '.').toDoubleOrNull() ?: 0.0
                        updateTierCfg { it.copy(monthlyRubPrice = parsed.coerceAtLeast(0.0)) }
                    },
                    label = { Text("Цена за 1 мес (₽) • ★ $monthlyStars") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                    colors = fieldColors
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = tierCfg.discount3mPercent.toString(),
                        onValueChange = { raw ->
                            val parsed = raw.filter { it.isDigit() }.toIntOrNull() ?: 0
                            updateTierCfg { it.copy(discount3mPercent = parsed.coerceIn(0, 99)) }
                        },
                        label = { Text("Скидка 3 мес (%)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        colors = fieldColors
                    )
                    OutlinedTextField(
                        value = tierCfg.discount6mPercent.toString(),
                        onValueChange = { raw ->
                            val parsed = raw.filter { it.isDigit() }.toIntOrNull() ?: 0
                            updateTierCfg { it.copy(discount6mPercent = parsed.coerceIn(0, 99)) }
                        },
                        label = { Text("Скидка 6 мес (%)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        colors = fieldColors
                    )
                }
            }

            OutlinedTextField(
                value = tierCfg.tokenLimit.toString(),
                onValueChange = { raw ->
                    val parsed = raw.filter { it.isDigit() }.toLongOrNull() ?: 0L
                    updateTierCfg { it.copy(tokenLimit = parsed.coerceAtLeast(0L)) }
                },
                label = { Text("Лимит токенов ИИ в месяц") },
                enabled = !tierCfg.unlimitedTokens && !tierCfg.aiDisabledForTier,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                colors = fieldColors
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = tierCfg.dailyPhotoLimit.toString(),
                    onValueChange = { raw ->
                        val parsed = raw.filter { it.isDigit() }.toIntOrNull() ?: 0
                        updateTierCfg { it.copy(dailyPhotoLimit = parsed.coerceAtLeast(0)) }
                    },
                    label = { Text("Фото в день") },
                    enabled = !tierCfg.unlimitedPhotos && !tierCfg.aiDisabledForTier,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                    colors = fieldColors
                )
                OutlinedTextField(
                    value = tierCfg.tokensPerCoin.toString(),
                    onValueChange = { raw ->
                        val parsed = raw.filter { it.isDigit() }.toIntOrNull() ?: 0
                        updateTierCfg { it.copy(tokensPerCoin = parsed.coerceAtLeast(0)) }
                    },
                    label = { Text("Токенов за 1 монету") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                    colors = fieldColors
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AdminModelFlagChip(
                    label = "Безлимит ток.",
                    active = tierCfg.unlimitedTokens,
                    activeColor = CyanGlow,
                    onClick = { updateTierCfg { it.copy(unlimitedTokens = !it.unlimitedTokens) } },
                    modifier = Modifier.weight(1f)
                )
                AdminModelFlagChip(
                    label = "Безлимит фото",
                    active = tierCfg.unlimitedPhotos,
                    activeColor = GoldCoin,
                    onClick = { updateTierCfg { it.copy(unlimitedPhotos = !it.unlimitedPhotos) } },
                    modifier = Modifier.weight(1f)
                )
                AdminModelFlagChip(
                    label = if (tierCfg.aiDisabledForTier) "ИИ закрыт" else "ИИ открыт",
                    active = !tierCfg.aiDisabledForTier,
                    activeColor = Color(0xFF10B981),
                    onClick = { updateTierCfg { it.copy(aiDisabledForTier = !it.aiDisabledForTier) } },
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AdminModelFlagChip(
                    label = "Режим: Развёрн.",
                    active = tierCfg.allowDetailedMode,
                    activeColor = CyanGlow,
                    onClick = { updateTierCfg { it.copy(allowDetailedMode = !it.allowDetailedMode) } },
                    modifier = Modifier.weight(1f)
                )
                AdminModelFlagChip(
                    label = "Режим: Кратко",
                    active = tierCfg.allowBriefMode,
                    activeColor = GoldCoin,
                    onClick = { updateTierCfg { it.copy(allowBriefMode = !it.allowBriefMode) } },
                    modifier = Modifier.weight(1f)
                )
            }

            Button(
                onClick = onSave,
                enabled = !isSaving,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = GoldCoin, contentColor = VoidBlack),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("special_save_subscriptions_button")
            ) {
                Text("Сохранить подписки и лимиты", fontWeight = FontWeight.Bold)
            }
        }
    }
}

