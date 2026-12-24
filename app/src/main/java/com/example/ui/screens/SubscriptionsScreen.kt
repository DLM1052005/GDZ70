package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CryptoOrder
import com.example.data.model.PremiumPricingCalculator
import com.example.data.model.SandboxDepositReceipt
import com.example.data.model.StarsConstants
import com.example.data.model.SubscriptionConfig
import com.example.data.model.SubscriptionTier
import com.example.data.model.SubscriptionTierQuotaConfig
import com.example.data.model.SystemSettings
import com.example.data.model.TonAddressUtils
import com.example.data.model.TonConstants
import com.example.data.model.User
import com.example.data.network.TonGramService
import com.example.data.repository.GdzRepository
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGlassDialogSurface
import com.example.ui.theme.CardBorderSubtle
import com.example.ui.theme.CardSurfaceDark
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.GoldCoin
import com.example.ui.theme.IndigoAura
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletNebula
import com.example.ui.theme.VoidBlack
import com.example.util.TimeUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubscriptionsScreen(
    currentUser: User,
    repository: GdzRepository,
    highlightKey: String? = null,
    onConsumeHighlight: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val systemSettings by repository.systemSettings.collectAsState()

    val subConfig = remember(systemSettings.subscriptionConfigJson) {
        systemSettings.parsedSubscriptionConfig()
    }
    val allModels = remember(systemSettings.aiModelsJson) {
        systemSettings.parsedAiModels().filterNot { it.hidden }
    }
    val activeTier = currentUser.effectiveSubscriptionTier()
    val currentMonth = TimeUtils.currentMskMonth()
    val todayDate = TimeUtils.todayMskDate()

    val remainingTokens = currentUser.remainingAiTokens(systemSettings, currentMonth)
    val totalTokenBudget = currentUser.totalTokenBudget(systemSettings)
    val remainingPhotos = currentUser.remainingDailyPhotos(systemSettings, todayDate)
    val activeTierQuota = subConfig.forTier(activeTier)

    var selectedTier by remember {
        mutableStateOf(
            when (activeTier) {
                SubscriptionTier.ULTRA -> SubscriptionTier.ULTRA
                else -> SubscriptionTier.PLUS
            }
        )
    }
    var selectedMonths by remember { mutableIntStateOf(1) }

    // Highlight state from deep link ("model_<id>", "tokens", "photos")
    var activeHighlight by remember { mutableStateOf(highlightKey) }
    LaunchedEffect(highlightKey) {
        if (!highlightKey.isNullOrBlank()) {
            activeHighlight = highlightKey
            if (highlightKey.startsWith("model_")) {
                val targetModelId = highlightKey.removePrefix("model_")
                val targetModel = allModels.firstOrNull { it.id == targetModelId }
                if (targetModel != null) {
                    selectedTier = if (targetModel.minTier.name == "ULTRA") {
                        SubscriptionTier.ULTRA
                    } else {
                        SubscriptionTier.PLUS
                    }
                }
            }
            delay(8_000L)
            activeHighlight = null
            onConsumeHighlight()
        }
    }

    val selectedTierCfg = subConfig.forTier(selectedTier)
    val selectedRubPrice = selectedTierCfg.priceRubForMonths(selectedMonths)
    val selectedGramPrice = selectedTierCfg.gramForMonths(selectedMonths, systemSettings.gramRubRate)
    val selectedStarsPrice = selectedTierCfg.starsForMonths(selectedMonths)
    val selectedCoinsPrice = if (selectedRubPrice > 0.0) {
        PremiumPricingCalculator.coinsFromRub(selectedRubPrice, systemSettings.coinsPerRub)
    } else {
        0
    }

    var isSandboxMode by remember { mutableStateOf(false) }
    val canUseSandbox = currentUser.isAdmin && systemSettings.paymentSandboxEnabled

    var isBuyingCoinsSub by remember { mutableStateOf(false) }
    var isCreatingStarsOrder by remember { mutableStateOf(false) }
    var isCreatingTonOrder by remember { mutableStateOf(false) }
    var activeTonOrder by remember { mutableStateOf<CryptoOrder?>(null) }

    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var feedbackIsError by remember { mutableStateOf(false) }

    // Bottom Coin Store + Token Exchange state
    var coinsRubInput by remember { mutableStateOf("50") }
    var coinsStarsInput by remember { mutableStateOf("25") }
    var exchangeCoinsInput by remember { mutableStateOf("5") }
    var isExchangingTokens by remember { mutableStateOf(false) }
    var isCreatingCoinsStars by remember { mutableStateOf(false) }
    var isCreatingCoinsTon by remember { mutableStateOf(false) }

    val infiniteTransition = rememberInfiniteTransition(label = "subs_effects")
    val discountGlowShift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "discount_line_glow"
    )
    val blinkAlpha by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(550, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "perk_blink_alpha"
    )

    LaunchedEffect(currentUser.id) {
        repository.refreshSystemSettings()
        if (systemSettings.gramRubRate < 20.0) {
            repository.syncLiveMarketGramRate(force = false)
        }
    }

    val inputColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = CyanGlow,
        unfocusedBorderColor = CardBorderSubtle,
        focusedLabelColor = CyanGlow,
        unfocusedLabelColor = TextSecondary,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Current Subscription & Token Quota Summary Card
            LiquidGlassCard(
                shape = RoundedCornerShape(20.dp),
                glowAccentColor = when (activeTier) {
                    SubscriptionTier.ULTRA -> GoldCoin
                    SubscriptionTier.PLUS -> CyanGlow
                    SubscriptionTier.NONE -> IndigoAura
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("subs_status_card")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when (activeTier) {
                                            SubscriptionTier.ULTRA -> GoldCoin.copy(alpha = 0.22f)
                                            SubscriptionTier.PLUS -> CyanGlow.copy(alpha = 0.22f)
                                            SubscriptionTier.NONE -> IndigoAura.copy(alpha = 0.20f)
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.WorkspacePremium,
                                    contentDescription = "Статус подписки",
                                    tint = when (activeTier) {
                                        SubscriptionTier.ULTRA -> GoldCoin
                                        SubscriptionTier.PLUS -> CyanGlow
                                        SubscriptionTier.NONE -> TextSecondary
                                    },
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Тариф: ${activeTier.displayName}",
                                    color = TextPrimary,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                val untilMs = currentUser.premiumUntilEpochMs
                                val expiryLabel = when {
                                    activeTier == SubscriptionTier.NONE -> "Базовый доступ к ИИ"
                                    untilMs != null -> "Активна до ${TimeUtils.formatEpochMsk(untilMs)}"
                                    else -> "Активна бессрочно"
                                }
                                Text(
                                    text = expiryLabel,
                                    color = when (activeTier) {
                                        SubscriptionTier.ULTRA -> GoldCoin
                                        SubscriptionTier.PLUS -> CyanGlow
                                        SubscriptionTier.NONE -> TextSecondary
                                    },
                                    fontSize = 11.sp
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(GoldCoin.copy(alpha = 0.16f))
                                .border(1.dp, GoldCoin.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MonetizationOn,
                                    contentDescription = "Баланс монет",
                                    tint = GoldCoin,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "${currentUser.premiumCoins}",
                                    color = GoldCoin,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val tokenBadgeText = when {
                            activeTierQuota.aiDisabledForTier && !currentUser.isAdmin -> "Откл."
                            remainingTokens == null || totalTokenBudget == null -> "Безлимит"
                            else -> "${formatCompactCount(remainingTokens)} / ${formatCompactCount(totalTokenBudget)}"
                        }
                        QuotaMiniChip(
                            title = "Токены ИИ",
                            value = tokenBadgeText,
                            accent = if ((remainingTokens ?: 1L) == 0L) Color(0xFFF87171) else CyanGlow,
                            icon = Icons.Default.AutoAwesome,
                            modifier = Modifier.weight(1f)
                        )
                        val photoBadgeText = when {
                            remainingPhotos == null -> "Безлимит"
                            else -> "$remainingPhotos / ${activeTierQuota.dailyPhotoLimit}"
                        }
                        QuotaMiniChip(
                            title = "Фото сегодня",
                            value = photoBadgeText,
                            accent = if ((remainingPhotos ?: 1) == 0) Color(0xFFF87171) else GoldCoin,
                            icon = Icons.Default.PhotoLibrary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (feedbackMessage != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (feedbackIsError) Color(0x2EFF5252) else Color(0x2610B981)
                        )
                        .border(
                            1.dp,
                            if (feedbackIsError) Color(0xFFFF6B6B) else Color(0xFF10B981),
                            RoundedCornerShape(14.dp)
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("subs_feedback_banner")
                ) {
                    Text(
                        text = feedbackMessage.orEmpty(),
                        color = if (feedbackIsError) Color(0xFFFFB4AB) else Color(0xFF6EE7B7),
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                }
            }

            // Tier Cards: Plus & Ultra
            Text(
                text = "Выберите подписку",
                color = TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SubscriptionTierCard(
                    tier = SubscriptionTier.PLUS,
                    cfg = subConfig.plus,
                    isSelected = selectedTier == SubscriptionTier.PLUS,
                    isCurrentActive = activeTier == SubscriptionTier.PLUS,
                    accent = CyanGlow,
                    onClick = { selectedTier = SubscriptionTier.PLUS },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("subs_tier_plus_card")
                )
                SubscriptionTierCard(
                    tier = SubscriptionTier.ULTRA,
                    cfg = subConfig.ultra,
                    isSelected = selectedTier == SubscriptionTier.ULTRA,
                    isCurrentActive = activeTier == SubscriptionTier.ULTRA,
                    accent = GoldCoin,
                    onClick = { selectedTier = SubscriptionTier.ULTRA },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("subs_tier_ultra_card")
                )
            }

            // Animated 3 Duration Cards (1m, 3m, 6m) with parallel glowing discount lines
            AnimatedVisibility(
                visible = true,
                enter = fadeIn(tween(220)) + expandVertically(tween(220)),
                exit = fadeOut(tween(180)) + shrinkVertically(tween(180))
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Срок действия • GDZai ${selectedTier.displayName}",
                        color = TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(1, 3, 6).forEach { months ->
                            val isSelected = selectedMonths == months
                            val discountPct = selectedTierCfg.discountPercentForMonths(months)
                            val rubTotal = selectedTierCfg.priceRubForMonths(months)
                            val starsTotal = selectedTierCfg.starsForMonths(months)
                            val accent = if (selectedTier == SubscriptionTier.ULTRA) GoldCoin else CyanGlow
                            val cardScale by animateFloatAsState(
                                targetValue = if (isSelected) 1.02f else 1f,
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                label = "dur_scale_$months"
                            )

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .graphicsLayer {
                                        scaleX = cardScale
                                        scaleY = cardScale
                                    }
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (isSelected) accent.copy(alpha = 0.16f) else CardSurfaceDark
                                    )
                                    .border(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) accent else CardBorderSubtle,
                                        shape = RoundedCornerShape(16.dp)
                                    )
                                    .drawBehind {
                                        if (discountPct > 0 && (months == 3 || months == 6)) {
                                            val lineY = 5.dp.toPx()
                                            val shimmerX = size.width * discountGlowShift
                                            drawLine(
                                                brush = Brush.horizontalGradient(
                                                    colors = listOf(
                                                        Color.Transparent,
                                                        accent.copy(alpha = 0.9f),
                                                        GoldCoin,
                                                        Color.Transparent
                                                    ),
                                                    startX = shimmerX - size.width * 0.45f,
                                                    endX = shimmerX + size.width * 0.45f
                                                ),
                                                start = Offset(0f, lineY),
                                                end = Offset(size.width, lineY),
                                                strokeWidth = 3.dp.toPx()
                                            )
                                        }
                                    }
                                    .clickable { selectedMonths = months }
                                    .padding(horizontal = 8.dp, vertical = 12.dp)
                                    .testTag("subs_duration_${months}m_card"),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = when (months) {
                                            1 -> "1 месяц"
                                            3 -> "3 месяца"
                                            else -> "6 месяцев"
                                        },
                                        color = TextPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (discountPct > 0) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(GoldCoin.copy(alpha = 0.22f))
                                                .padding(horizontal = 6.dp, vertical = 1.dp)
                                        ) {
                                            Text(
                                                text = "-$discountPct%",
                                                color = GoldCoin,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        }
                                    } else {
                                        Spacer(modifier = Modifier.height(15.dp))
                                    }
                                    Text(
                                        text = "${PremiumPricingCalculator.formatRub(rubTotal)} ₽",
                                        color = if (isSelected) accent else TextPrimary,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = "★ $starsTotal",
                                        color = GoldCoin,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Dynamic Perk Diff vs Regular Tier
            SubscriptionPerkDiffCard(
                targetTier = selectedTier,
                targetCfg = selectedTierCfg,
                baseCfg = subConfig.none,
                models = allModels,
                highlightKey = activeHighlight,
                blinkAlpha = blinkAlpha
            )

            // Payment Methods Block (GRAM, Stars, Coins)
            LiquidGlassCard(
                shape = RoundedCornerShape(20.dp),
                glowAccentColor = if (selectedTier == SubscriptionTier.ULTRA) GoldCoin else CyanGlow,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("subs_checkout_card")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Оформление ${selectedTier.displayName} • $selectedMonths мес.",
                                color = TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${PremiumPricingCalculator.formatRub(selectedRubPrice)} ₽ • ${PremiumPricingCalculator.formatGram(selectedGramPrice)} GRAM • ★ $selectedStarsPrice",
                                color = CyanGlow,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (canUseSandbox) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSandboxMode) GoldCoin.copy(alpha = 0.2f) else DeepObsidian)
                                    .border(
                                        1.dp,
                                        if (isSandboxMode) GoldCoin else CardBorderSubtle,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable { isSandboxMode = !isSandboxMode }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                                    .testTag("subs_sandbox_toggle"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isSandboxMode,
                                    onCheckedChange = null,
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = GoldCoin,
                                        checkmarkColor = VoidBlack
                                    )
                                )
                                Text(
                                    text = "Тест",
                                    color = if (isSandboxMode) GoldCoin else TextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // 1. GRAM (TON)
                    Button(
                        onClick = {
                            isCreatingTonOrder = true
                            feedbackMessage = null
                            scope.launch {
                                val res = repository.createOrGetPendingSubscriptionTonOrder(
                                    tier = selectedTier,
                                    months = selectedMonths,
                                    isSandbox = isSandboxMode && canUseSandbox
                                )
                                isCreatingTonOrder = false
                                res.onSuccess { activeTonOrder = it }
                                    .onFailure { err ->
                                        feedbackIsError = true
                                        feedbackMessage = err.localizedMessage ?: "Не удалось создать заказ GRAM"
                                    }
                            }
                        },
                        enabled = !systemSettings.payGramDisabledApk && !isCreatingTonOrder && selectedRubPrice > 0.0,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CyanGlow,
                            contentColor = VoidBlack
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("subs_pay_gram_button")
                    ) {
                        if (isCreatingTonOrder) {
                            CircularProgressIndicator(color = VoidBlack, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        } else if (systemSettings.payGramDisabledApk) {
                            Text("⛔ Оплата GRAM временно недоступна", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        } else {
                            Icon(Icons.Default.CurrencyExchange, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Оплатить ${PremiumPricingCalculator.formatGram(selectedGramPrice)} GRAM",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }

                    // 2. Telegram Stars
                    Button(
                        onClick = {
                            isCreatingStarsOrder = true
                            feedbackMessage = null
                            scope.launch {
                                val res = repository.createOrReuseStarsOrderForSubscription(
                                    tier = selectedTier,
                                    months = selectedMonths
                                )
                                isCreatingStarsOrder = false
                                res.onFailure { err ->
                                    feedbackIsError = true
                                    feedbackMessage = err.localizedMessage ?: "Не удалось создать заказ Telegram Stars"
                                }
                            }
                        },
                        enabled = !systemSettings.payStarsDisabledApk && !isCreatingStarsOrder && selectedStarsPrice > 0,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = IndigoAura,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("subs_pay_stars_button")
                    ) {
                        if (isCreatingStarsOrder) {
                            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        } else if (systemSettings.payStarsDisabledApk) {
                            Text("⛔ Оплата Stars временно недоступна", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        } else {
                            Icon(Icons.Default.Star, contentDescription = null, tint = GoldCoin, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Оплатить ★ $selectedStarsPrice (Telegram Stars)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }

                    // 3. Coins
                    Button(
                        onClick = {
                            isBuyingCoinsSub = true
                            feedbackMessage = null
                            scope.launch {
                                val res = repository.purchaseSubscriptionWithCoins(
                                    tier = selectedTier,
                                    months = selectedMonths
                                )
                                isBuyingCoinsSub = false
                                res.onSuccess {
                                    feedbackIsError = false
                                    feedbackMessage = "Подписка GDZai ${selectedTier.displayName} на ${selectedMonths * 30} дн. активирована!"
                                }.onFailure { err ->
                                    feedbackIsError = true
                                    feedbackMessage = err.localizedMessage ?: "Ошибка оплаты монетами"
                                }
                            }
                        },
                        enabled = !systemSettings.payCoinsDisabledApk && !isBuyingCoinsSub && selectedCoinsPrice > 0 && currentUser.premiumCoins >= selectedCoinsPrice,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GoldCoin,
                            contentColor = VoidBlack
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("subs_pay_coins_button")
                    ) {
                        if (isBuyingCoinsSub) {
                            CircularProgressIndicator(color = VoidBlack, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        } else if (systemSettings.payCoinsDisabledApk) {
                            Text("⛔ Оплата монетами временно недоступна", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        } else {
                            Icon(Icons.Default.MonetizationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            val label = if (currentUser.premiumCoins >= selectedCoinsPrice) {
                                "Купить за $selectedCoinsPrice монет"
                            } else {
                                "Нужно $selectedCoinsPrice монет (у вас ${currentUser.premiumCoins})"
                            }
                            Text(text = label, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                    }
                }
            }

            // Exchange Coins -> Extra AI Tokens Card
            val tokensPerCoin = activeTierQuota.tokensPerCoin.coerceAtLeast(0)
            val parsedExchangeCoins = (exchangeCoinsInput.toIntOrNull() ?: 0).coerceAtLeast(0)
            val previewExtraTokens = parsedExchangeCoins.toLong() * tokensPerCoin.toLong()
            LiquidGlassCard(
                shape = RoundedCornerShape(20.dp),
                glowAccentColor = CyanGlow,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("subs_exchange_tokens_card")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.SwapHoriz,
                                contentDescription = "Обмен монет на токены ИИ",
                                tint = CyanGlow,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = "Обмен монет на доп. токены ИИ",
                                    color = TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (tokensPerCoin > 0) {
                                        "Курс вашего тарифа: 1 монета = ${formatExactCount(tokensPerCoin.toLong())} токенов"
                                    } else {
                                        "Обмен для текущего тарифа отключён"
                                    },
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }

                    Text(
                        text = "Дополнительные токены в запасе: +${formatExactCount(currentUser.aiTokensBonus)}",
                        color = CyanGlow,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("1", "5", "10", "25").forEach { preset ->
                            val selectedChip = exchangeCoinsInput.trim() == preset
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selectedChip) CyanGlow.copy(alpha = 0.22f) else DeepObsidian)
                                    .border(
                                        1.dp,
                                        if (selectedChip) CyanGlow else CardBorderSubtle,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable { exchangeCoinsInput = preset },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "$preset мон.",
                                    color = if (selectedChip) CyanGlow else TextSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = exchangeCoinsInput,
                        onValueChange = { exchangeCoinsInput = it.filter { ch -> ch.isDigit() }.take(5) },
                        label = { Text("Сколько монет обменять") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("subs_exchange_coins_input"),
                        colors = inputColors
                    )

                    Button(
                        onClick = {
                            if (parsedExchangeCoins <= 0) return@Button
                            isExchangingTokens = true
                            feedbackMessage = null
                            scope.launch {
                                val res = repository.exchangeCoinsForAiTokens(parsedExchangeCoins)
                                isExchangingTokens = false
                                res.onSuccess {
                                    feedbackIsError = false
                                    feedbackMessage = "Обмен выполнен: +${formatExactCount(previewExtraTokens)} токенов ИИ!"
                                }.onFailure { err ->
                                    feedbackIsError = true
                                    feedbackMessage = err.localizedMessage ?: "Не удалось выполнить обмен"
                                }
                            }
                        },
                        enabled = !isExchangingTokens && tokensPerCoin > 0 && parsedExchangeCoins > 0 && currentUser.premiumCoins >= parsedExchangeCoins,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CyanGlow,
                            contentColor = VoidBlack
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("subs_exchange_tokens_button")
                    ) {
                        if (isExchangingTokens) {
                            CircularProgressIndicator(color = VoidBlack, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        } else {
                            Text(
                                text = if (parsedExchangeCoins > 0 && tokensPerCoin > 0) {
                                    "Обменять $parsedExchangeCoins мон. → +${formatExactCount(previewExtraTokens)} токенов"
                                } else {
                                    "Обменять на токены"
                                },
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }

            // Bottom Coin Store (GRAM + Stars)
            val parsedRubCoins = (coinsRubInput.replace(',', '.').toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
            val previewCoinsFromRub = PremiumPricingCalculator.coinsFromRub(parsedRubCoins, systemSettings.coinsPerRub)
            val previewGramForCoins = PremiumPricingCalculator.gramFromRub(parsedRubCoins, systemSettings.gramRubRate)

            val parsedStarsCoinsInput = (coinsStarsInput.toIntOrNull() ?: 0).coerceAtLeast(0)
            val previewCoinsFromStars = StarsConstants.coinsFromStars(parsedStarsCoinsInput, systemSettings.coinsPerStar)

            LiquidGlassCard(
                shape = RoundedCornerShape(20.dp),
                glowAccentColor = GoldCoin,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("subs_coin_store_card")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.MonetizationOn,
                            contentDescription = "Магазин монет",
                            tint = GoldCoin,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Магазин монет",
                                color = TextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Пополняйте баланс монет через GRAM или Telegram Stars",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    OutlinedTextField(
                        value = coinsRubInput,
                        onValueChange = { coinsRubInput = it },
                        label = { Text("Пополнение через GRAM (сумма в ₽)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("subs_coins_rub_input"),
                        colors = inputColors
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("10", "50", "100", "250").forEach { preset ->
                            val selectedChip = coinsRubInput.trim() == preset
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selectedChip) GoldCoin.copy(alpha = 0.22f) else DeepObsidian)
                                    .border(
                                        1.dp,
                                        if (selectedChip) GoldCoin else CardBorderSubtle,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable { coinsRubInput = preset },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "$preset ₽",
                                    color = if (selectedChip) GoldCoin else TextSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            if (parsedRubCoins <= 0.0) return@Button
                            isCreatingCoinsTon = true
                            feedbackMessage = null
                            scope.launch {
                                val res = repository.createOrGetPendingCoinsOrder(
                                    rubAmount = parsedRubCoins,
                                    isSandbox = isSandboxMode && canUseSandbox
                                )
                                isCreatingCoinsTon = false
                                res.onSuccess { activeTonOrder = it }
                                    .onFailure { err ->
                                        feedbackIsError = true
                                        feedbackMessage = err.localizedMessage ?: "Не удалось создать заказ GRAM"
                                    }
                            }
                        },
                        enabled = !systemSettings.payGramDisabledApk && !isCreatingCoinsTon && previewCoinsFromRub > 0,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = VoidBlack),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("subs_buy_coins_gram_button")
                    ) {
                        if (isCreatingCoinsTon) {
                            CircularProgressIndicator(color = VoidBlack, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        } else if (systemSettings.payGramDisabledApk) {
                            Text("⛔ Покупка за GRAM недоступна", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        } else {
                            Text(
                                text = "Купить +$previewCoinsFromRub мон. за ${PremiumPricingCalculator.formatGram(previewGramForCoins)} GRAM",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    OutlinedTextField(
                        value = coinsStarsInput,
                        onValueChange = { coinsStarsInput = it.filter { ch -> ch.isDigit() }.take(5) },
                        label = { Text("Пополнение через Telegram Stars (★)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("subs_coins_stars_input"),
                        colors = inputColors
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("10", "25", "50", "100").forEach { preset ->
                            val selectedChip = coinsStarsInput.trim() == preset
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selectedChip) IndigoAura.copy(alpha = 0.28f) else DeepObsidian)
                                    .border(
                                        1.dp,
                                        if (selectedChip) IndigoAura else CardBorderSubtle,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable { coinsStarsInput = preset },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "★ $preset",
                                    color = if (selectedChip) Color.White else TextSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            if (parsedStarsCoinsInput <= 0) return@Button
                            isCreatingCoinsStars = true
                            feedbackMessage = null
                            scope.launch {
                                val res = repository.createOrReuseStarsOrderForCoins(parsedStarsCoinsInput)
                                isCreatingCoinsStars = false
                                res.onFailure { err ->
                                    feedbackIsError = true
                                    feedbackMessage = err.localizedMessage ?: "Не удалось создать заказ Stars"
                                }
                            }
                        },
                        enabled = !systemSettings.payStarsDisabledApk && !isCreatingCoinsStars && parsedStarsCoinsInput > 0,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = IndigoAura, contentColor = Color.White),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("subs_buy_coins_stars_button")
                    ) {
                        if (isCreatingCoinsStars) {
                            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        } else if (systemSettings.payStarsDisabledApk) {
                            Text("⛔ Покупка за Stars недоступна", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        } else {
                            Text(
                                text = "Купить +$previewCoinsFromStars мон. за ★ $parsedStarsCoinsInput",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    activeTonOrder?.let { initialOrder ->
        TonOrderCheckoutDialog(
            initialOrder = initialOrder,
            canUseSandbox = canUseSandbox,
            repository = repository,
            onDismiss = { activeTonOrder = null },
            onConfirmed = { confirmed ->
                activeTonOrder = null
                feedbackIsError = false
                feedbackMessage = if (confirmed.isCoinsOrder()) {
                    "Оплата подтверждена! Зачислено +${confirmed.coinsAmount} монет."
                } else {
                    "Подписка ${confirmed.resolvedSubscriptionTier().displayName} на ${confirmed.planDays} дн. активирована!"
                }
            }
        )
    }
}

@Composable
private fun SubscriptionTierCard(
    tier: SubscriptionTier,
    cfg: SubscriptionTierQuotaConfig,
    isSelected: Boolean,
    isCurrentActive: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bestMonthly = cfg.effectiveMonthlyRubForMonths(6)
    val minMonthlyRub = if (bestMonthly > 0.0) bestMonthly else cfg.monthlyRubPrice
    val starsPerMonth = StarsConstants.starsFromRubCeil(minMonthlyRub)
    val scale by animateFloatAsState(
        targetValue = if (isSelected) 1.02f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "tier_card_scale_${tier.name}"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) accent else CardBorderSubtle,
        animationSpec = tween(220),
        label = "tier_card_border_${tier.name}"
    )

    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (isSelected) accent.copy(alpha = 0.16f) else CardSurfaceDark
            )
            .border(if (isSelected) 1.6.dp else 1.dp, borderColor, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = tier.displayName,
                color = if (isSelected) accent else TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold
            )
            if (isCurrentActive) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0x2E10B981))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "Активна",
                        color = Color(0xFF6EE7B7),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        Text(
            text = "от ${PremiumPricingCalculator.formatRub(minMonthlyRub)} ₽/мес",
            color = TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "от ★ $starsPerMonth/мес",
            color = GoldCoin,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SubscriptionPerkDiffCard(
    targetTier: SubscriptionTier,
    targetCfg: SubscriptionTierQuotaConfig,
    baseCfg: SubscriptionTierQuotaConfig,
    models: List<com.example.data.model.AiModelConfig>,
    highlightKey: String?,
    blinkAlpha: Float
) {
    val accent = if (targetTier == SubscriptionTier.ULTRA) GoldCoin else CyanGlow
    val tokensHighlighted = highlightKey == "tokens"
    val photosHighlighted = highlightKey == "photos"

    LiquidGlassCard(
        shape = RoundedCornerShape(18.dp),
        glowAccentColor = accent,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("subs_perk_diff_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Отличия ${targetTier.displayName} от Обычного",
                color = accent,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )

            val baseTokensStr = if (baseCfg.unlimitedTokens) "Безлимит" else formatExactCount(baseCfg.tokenLimit)
            val targetTokensStr = when {
                targetCfg.aiDisabledForTier -> "ИИ отключён"
                targetCfg.unlimitedTokens -> "Безлимит"
                else -> formatExactCount(targetCfg.tokenLimit)
            }
            PerkDiffRow(
                label = "Лимит токенов/мес",
                diffText = "$baseTokensStr → $targetTokensStr",
                accent = accent,
                highlighted = tokensHighlighted,
                blinkAlpha = blinkAlpha
            )

            val basePhotosStr = if (baseCfg.unlimitedPhotos) "Безлимит" else "${baseCfg.dailyPhotoLimit}"
            val targetPhotosStr = if (targetCfg.unlimitedPhotos) "Безлимит" else "${targetCfg.dailyPhotoLimit}"
            PerkDiffRow(
                label = "Фото в день",
                diffText = "$basePhotosStr → $targetPhotosStr",
                accent = accent,
                highlighted = photosHighlighted,
                blinkAlpha = blinkAlpha
            )

            PerkDiffRow(
                label = "Курс обмена монет",
                diffText = "${formatExactCount(baseCfg.tokensPerCoin.toLong())} → ${formatExactCount(targetCfg.tokensPerCoin.toLong())} ток./мон.",
                accent = accent,
                highlighted = false,
                blinkAlpha = blinkAlpha
            )

            val modeNotes = buildList {
                if (targetCfg.allowDetailedMode && !baseCfg.allowDetailedMode) add("Развёрнуто открыто")
                if (targetCfg.allowBriefMode && !baseCfg.allowBriefMode) add("Кратко открыто")
                if (!targetCfg.allowDetailedMode) add("Развёрнуто закрыто")
                if (!targetCfg.allowBriefMode) add("Кратко закрыто")
            }
            if (modeNotes.isNotEmpty()) {
                PerkDiffRow(
                    label = "Режимы ответа",
                    diffText = modeNotes.joinToString(" • "),
                    accent = accent,
                    highlighted = false,
                    blinkAlpha = blinkAlpha
                )
            }

            val unlockedModels = models.filter { it.enabled && it.isAccessibleFor(targetTier) }
            if (unlockedModels.isNotEmpty()) {
                Text(
                    text = "Доступные модели ИИ",
                    color = TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    unlockedModels.forEach { model ->
                        val isNewVsBase = !model.isAccessibleFor(SubscriptionTier.NONE)
                        val isModelHighlighted = highlightKey == model.highlightKey()
                        val borderColor = when {
                            isModelHighlighted -> GoldCoin.copy(alpha = blinkAlpha)
                            isNewVsBase -> accent.copy(alpha = 0.7f)
                            else -> CardBorderSubtle
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isModelHighlighted) GoldCoin.copy(alpha = 0.16f * blinkAlpha)
                                    else if (isNewVsBase) accent.copy(alpha = 0.14f)
                                    else DeepObsidian
                                )
                                .border(if (isModelHighlighted) 1.6.dp else 1.dp, borderColor, RoundedCornerShape(10.dp))
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                                .testTag("subs_model_chip_${model.id}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (isNewVsBase) Icons.Default.LockOpen else Icons.Default.Check,
                                    contentDescription = null,
                                    tint = if (isModelHighlighted) GoldCoin else if (isNewVsBase) accent else Color(0xFF6EE7B7),
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = buildString {
                                        append(model.customName)
                                        if (model.supportsMedia) append(" • Фото")
                                        if (model.supportsVoice) append(" • Голос")
                                    },
                                    color = if (isModelHighlighted) GoldCoin else TextPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PerkDiffRow(
    label: String,
    diffText: String,
    accent: Color,
    highlighted: Boolean,
    blinkAlpha: Float
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (highlighted) GoldCoin.copy(alpha = 0.18f * blinkAlpha) else DeepObsidian.copy(alpha = 0.65f)
            )
            .border(
                width = if (highlighted) 1.4.dp else 0.dp,
                color = if (highlighted) GoldCoin.copy(alpha = blinkAlpha) else Color.Transparent,
                shape = RoundedCornerShape(10.dp)
            )
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = TextSecondary,
            fontSize = 12.sp
        )
        Text(
            text = diffText,
            color = if (highlighted) GoldCoin else accent,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun QuotaMiniChip(
    title: String,
    value: String,
    accent: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(DeepObsidian)
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = accent,
            modifier = Modifier.size(18.dp)
        )
        Column {
            Text(text = title, color = TextSecondary, fontSize = 10.sp)
            Text(text = value, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun TonOrderCheckoutDialog(
    initialOrder: CryptoOrder,
    canUseSandbox: Boolean,
    repository: GdzRepository,
    onDismiss: () -> Unit,
    onConfirmed: (CryptoOrder) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var order by remember(initialOrder.id) { mutableStateOf(initialOrder) }
    var isVerifying by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var feedbackErr by remember { mutableStateOf(false) }

    var sandboxAmountStr by remember(order.id) { mutableStateOf(order.exactAmountText) }
    var sandboxMemoStr by remember(order.id) { mutableStateOf(order.memoTag) }
    var sandboxSenderStr by remember { mutableStateOf(TonConstants.SANDBOX_DEFAULT_SENDER) }
    var sandboxStatusOk by remember { mutableStateOf(true) }
    var isSimulating by remember { mutableStateOf(false) }
    var sandboxReceipt by remember { mutableStateOf<SandboxDepositReceipt?>(null) }

    val detectedWallets = remember { TonGramService.detectTonWallets(context) }
    val installedWallets = detectedWallets.filter { it.isInstalled }

    LaunchedEffect(order.id) {
        while (isActive && !order.isPaid()) {
            delay(5_000L)
            val res = repository.verifyTonGramOrder(order)
            res.onSuccess { updated ->
                order = updated
                if (updated.isPaid()) {
                    onConfirmed(updated)
                }
            }
        }
    }

    LiquidGlassDialogSurface(
        onDismissRequest = onDismiss,
        accentGlow = if (order.isSandbox) GoldCoin else CyanGlow,
        contentPadding = PaddingValues(18.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.CurrencyExchange,
                    contentDescription = null,
                    tint = CyanGlow,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (order.isSandbox) "Тестовая оплата GRAM" else "Оплата GRAM (TON)",
                    color = TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("subs_ton_dialog_close")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Закрыть", tint = TextSecondary)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(DeepObsidian)
                    .border(1.dp, CyanGlow.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                    .padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "${order.exactAmountText} GRAM",
                    color = CyanGlow,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "${PremiumPricingCalculator.formatRub(order.expectedRub)} ₽",
                    color = TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Memo: ${order.memoTag}",
                    color = GoldCoin,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace
                )
            }

            if (installedWallets.isNotEmpty()) {
                val primary = installedWallets.first()
                Button(
                    onClick = {
                        val launched = TonGramService.launchTonWalletTransfer(
                            context = context,
                            wallet = primary,
                            walletAddress = order.walletAddress,
                            amountNano = order.amountGramNano,
                            memoTag = order.memoTag
                        )
                        if (!launched) {
                            Toast.makeText(
                                context,
                                "Не удалось открыть кошелёк",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = VoidBlack),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("subs_open_ton_wallet_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Оплатить через ${primary.displayName}", fontWeight = FontWeight.Bold)
                }
            } else {
                Text(
                    text = "Установите Gram Wallet или Tonkeeper, чтобы оплатить в 1 нажатие.",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
            }

            if (canUseSandbox && order.isSandbox) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(GoldCoin.copy(alpha = 0.08f))
                        .border(1.dp, GoldCoin.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Science, contentDescription = null, tint = GoldCoin, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Песочница TON (${TonAddressUtils.formatCompact(order.walletAddress)})", color = GoldCoin, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            val amt = sandboxAmountStr.replace(',', '.').toDoubleOrNull() ?: order.amountGram
                            isSimulating = true
                            scope.launch {
                                val res = repository.simulateSandboxDeposit(
                                    recipientWallet = order.walletAddress,
                                    senderWallet = sandboxSenderStr,
                                    amountGram = amt,
                                    comment = sandboxMemoStr,
                                    isConfirmedOk = sandboxStatusOk
                                )
                                isSimulating = false
                                res.onSuccess { rec ->
                                    sandboxReceipt = rec
                                    feedbackErr = false
                                    feedback = "Зачислено в песочницу (${rec.eventId}). Нажмите «Проверить оплату»."
                                }.onFailure { err ->
                                    feedbackErr = true
                                    feedback = err.localizedMessage ?: "Ошибка песочницы"
                                }
                            }
                        },
                        enabled = !isSimulating,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = GoldCoin, contentColor = VoidBlack),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("subs_sandbox_deposit_button")
                    ) {
                        Text(if (isSimulating) "Имитация..." else "Зачислить в песочницу", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    sandboxReceipt?.let { rec ->
                        Text(
                            text = "Событие ${rec.eventId} • Баланс: ${PremiumPricingCalculator.formatGram(rec.newWalletBalanceGram)} GRAM",
                            color = CyanGlow,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }

            if (feedback != null) {
                Text(
                    text = feedback.orEmpty(),
                    color = if (feedbackErr) Color(0xFFFFB4AB) else Color(0xFF6EE7B7),
                    fontSize = 12.sp
                )
            }

            Button(
                onClick = {
                    isVerifying = true
                    feedback = null
                    scope.launch {
                        val res = repository.verifyTonGramOrder(order)
                        isVerifying = false
                        res.onSuccess { updated ->
                            order = updated
                            if (updated.isPaid()) {
                                onConfirmed(updated)
                            } else {
                                feedbackErr = true
                                feedback = "Транзакция пока не найдена. Подождите 5-10 секунд и нажмите снова."
                            }
                        }.onFailure { err ->
                            feedbackErr = true
                            feedback = err.localizedMessage ?: "Ошибка проверки"
                        }
                    }
                },
                enabled = !isVerifying,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981), contentColor = VoidBlack),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("subs_verify_ton_button")
            ) {
                if (isVerifying) {
                    CircularProgressIndicator(color = VoidBlack, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                } else {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Проверить оплату", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private fun formatCompactCount(value: Long): String {
    return when {
        value >= 1_000_000L -> String.format(Locale.US, "%.1fM", value / 1_000_000.0)
        value >= 1_000L -> String.format(Locale.US, "%.0fK", value / 1_000.0)
        else -> value.toString()
    }
}

private fun formatExactCount(value: Long): String {
    return NumberFormat.getIntegerInstance(Locale.forLanguageTag("ru-RU")).format(value)
}
