package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Star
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.BackgroundCropSpec
import com.example.data.model.CryptoOrder
import com.example.data.model.PremiumPricingCalculator
import com.example.data.model.ProfileBackgroundItem
import com.example.data.model.SandboxDepositReceipt
import com.example.data.model.StarsConstants
import com.example.data.model.StarsOrder
import com.example.data.model.SystemSettings
import com.example.data.model.TonAddressUtils
import com.example.data.model.TonConstants
import com.example.data.model.TonWalletOverview
import com.example.data.model.User
import com.example.data.network.SupportedTonWalletOption
import com.example.data.network.TonGramService
import com.example.data.repository.GdzRepository
import com.example.ui.components.CroppedProfileBackgroundLayer
import com.example.ui.components.LiquidGlassDialogSurface
import com.example.ui.theme.CardBorderSubtle
import com.example.ui.theme.CardSurfaceDark
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.GoldCoin
import com.example.ui.theme.IndigoAura
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack
import com.example.util.TimeUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun PremiumStoreDialog(
    currentUser: User,
    systemSettings: SystemSettings,
    repository: GdzRepository,
    initialOrder: CryptoOrder? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val canUseSandbox = currentUser.isAdmin && systemSettings.paymentSandboxEnabled

    var storeTab by remember { mutableIntStateOf(0) } // 0 = Premium, 1 = Монеты
    var selectedPlanDays by remember { mutableIntStateOf(30) }
    var coinsRubInput by remember { mutableStateOf("50") }
    var coinsStarsInput by remember { mutableStateOf("25") }
    var isCreatingStarsOrder by remember { mutableStateOf(false) }
    var isSandboxMode by remember(canUseSandbox) { mutableStateOf(false) }
    var isProcessingCoins by remember { mutableStateOf(false) }
    var isCreatingOrder by remember { mutableStateOf(false) }
    var isVerifyingTon by remember { mutableStateOf(false) }
    var activeOrder by remember(initialOrder) { mutableStateOf<CryptoOrder?>(initialOrder) }
    var orderLoadError by remember { mutableStateOf<String?>(null) }
    var orderRefreshNonce by remember { mutableIntStateOf(0) }
    var detectedWallets by remember { mutableStateOf(TonGramService.detectTonWallets(context)) }
    var feedbackText by remember { mutableStateOf<String?>(null) }
    var feedbackIsError by remember { mutableStateOf(false) }
    var showPremiumHelpDialog by remember { mutableStateOf(false) }

    // Admin Sandbox simulator fields
    var sandboxAmountStr by remember { mutableStateOf("") }
    var sandboxMemoStr by remember { mutableStateOf("") }
    var sandboxSenderStr by remember { mutableStateOf(TonConstants.SANDBOX_DEFAULT_SENDER) }
    var sandboxStatusOk by remember { mutableStateOf(true) }
    var isSimulatingDeposit by remember { mutableStateOf(false) }
    var sandboxReceipt by remember { mutableStateOf<SandboxDepositReceipt?>(null) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                detectedWallets = TonGramService.detectTonWallets(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        repository.refreshSystemSettings()
        repository.syncLiveMarketGramRate(force = false)
    }

    LaunchedEffect(storeTab, selectedPlanDays, coinsRubInput, currentUser.id, isSandboxMode, orderRefreshNonce, initialOrder, systemSettings.payGramDisabledApk) {
        if (systemSettings.payGramDisabledApk) {
            isCreatingOrder = false
            activeOrder = null
            orderLoadError = null
            return@LaunchedEffect
        }
        if (initialOrder != null && orderRefreshNonce == 0) {
            activeOrder = initialOrder
            isCreatingOrder = false
            orderLoadError = null
            sandboxAmountStr = initialOrder.exactAmountText
            sandboxMemoStr = initialOrder.memoTag
            return@LaunchedEffect
        }
        isCreatingOrder = true
        orderLoadError = null
        val useSandbox = isSandboxMode && canUseSandbox
        val res = if (storeTab == 1) {
            val rub = coinsRubInput.replace(',', '.').toDoubleOrNull() ?: 0.0
            if (rub <= 0.0) {
                isCreatingOrder = false
                activeOrder = null
                orderLoadError = "Введите сумму в рублях больше 0"
                return@LaunchedEffect
            }
            repository.createOrGetPendingCoinsOrder(rub, isSandbox = useSandbox)
        } else {
            repository.createOrGetPendingTonOrder(selectedPlanDays, isSandbox = useSandbox)
        }
        isCreatingOrder = false
        res.onSuccess { loaded ->
            activeOrder = loaded
            orderLoadError = null
            sandboxAmountStr = loaded.exactAmountText
            sandboxMemoStr = loaded.memoTag
            sandboxReceipt = null
        }.onFailure { err ->
            activeOrder = null
            orderLoadError = err.localizedMessage ?: "Не удалось подготовить оплату"
        }
    }

    LaunchedEffect(activeOrder?.id, activeOrder?.status, activeOrder?.userTxHash, activeOrder?.expectedSenderAddress) {
        val cur = activeOrder ?: return@LaunchedEffect
        if (cur.isPaid()) return@LaunchedEffect
        while (true) {
            delay(7_000L)
            val latest = activeOrder ?: break
            if (latest.isPaid()) break
            if (!isVerifyingTon && repository.hasActiveNetwork()) {
                val pollRes = repository.verifyTonGramOrder(latest)
                pollRes.onSuccess { confirmed ->
                    activeOrder = confirmed
                    feedbackIsError = false
                    feedbackText = if (confirmed.isCoinsOrder()) {
                        "Поступление ${confirmed.exactAmountText} GRAM найдено! Начислено +${confirmed.coinsAmount} монет."
                    } else {
                        "Поступление ${confirmed.exactAmountText} GRAM найдено! Premium на ${confirmed.planDays} дн. активирован."
                    }
                }
            }
        }
    }

    val coinsPerRub = if (systemSettings.coinsPerRub > 0.0) systemSettings.coinsPerRub else TonConstants.DEFAULT_COINS_PER_RUB
    val parsedCoinsRub = (coinsRubInput.replace(',', '.').toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
    val previewCoins = PremiumPricingCalculator.coinsFromRub(parsedCoinsRub, coinsPerRub)
    val previewCoinsGram = PremiumPricingCalculator.gramFromRub(parsedCoinsRub, systemSettings.gramRubRate)

    val coinCost = if (selectedPlanDays == 10) TonConstants.COINS_PRICE_10D else TonConstants.COINS_PRICE_30D
    val gramPrice = if (storeTab == 1) previewCoinsGram else if (selectedPlanDays == 10) systemSettings.effective10dGram() else systemSettings.effective30dGram()
    val rubPrice = if (storeTab == 1) parsedCoinsRub else if (selectedPlanDays == 10) systemSettings.effective10dRub() else systemSettings.effective30dRub()
    val discount = systemSettings.premiumDiscountPercent.coerceIn(0, 99)

    val activePremiumUntil = currentUser.premiumUntilEpochMs
    val statusLine = when {
        currentUser.hasActivePremium() && activePremiumUntil != null ->
            "Активен до ${TimeUtils.formatEpochMsk(activePremiumUntil)}"
        currentUser.hasActivePremium() ->
            "Активен бессрочно"
        else ->
            "Статус: обычный аккаунт"
    }

    val inputColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = CyanGlow,
        unfocusedBorderColor = CardBorderSubtle,
        focusedLabelColor = CyanGlow,
        unfocusedLabelColor = TextSecondary,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary
    )

    LiquidGlassDialogSurface(
        onDismissRequest = onDismiss,
        accentGlow = GoldCoin,
        contentPadding = PaddingValues(18.dp)
    ) {
        Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.WorkspacePremium,
                        contentDescription = null,
                        tint = GoldCoin,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Магазин GDZai",
                            color = TextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = statusLine,
                            color = if (currentUser.hasActivePremium()) GoldCoin else TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                    IconButton(
                        onClick = { showPremiumHelpDialog = true },
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF475569).copy(alpha = 0.45f))
                            .border(1.dp, Color(0xFF94A3B8).copy(alpha = 0.45f), CircleShape)
                            .testTag("premium_store_help_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                            contentDescription = "Преимущества Premium",
                            tint = Color(0xFFE2E8F0),
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("premium_store_close_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Закрыть", tint = TextSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(CardSurfaceDark)
                        .border(1.dp, CardBorderSubtle, RoundedCornerShape(12.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        0 to "Premium",
                        1 to "Монеты"
                    ).forEach { (tabIdx, tabTitle) ->
                        val isTabActive = storeTab == tabIdx
                        val tabColor = if (tabIdx == 1) GoldCoin else CyanGlow
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (isTabActive) tabColor.copy(alpha = 0.22f) else Color.Transparent)
                                .clickable {
                                    if (storeTab != tabIdx) {
                                        storeTab = tabIdx
                                        activeOrder = null
                                        orderLoadError = null
                                        feedbackText = null
                                    }
                                }
                                .padding(vertical = 8.dp)
                                .testTag(if (tabIdx == 0) "store_tab_premium" else "store_tab_coins"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tabTitle,
                                color = if (isTabActive) tabColor else TextSecondary,
                                fontSize = 13.sp,
                                fontWeight = if (isTabActive) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 520.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (storeTab == 0) {
                        // Plan selector: 10 days vs 30 days (RUB-first)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            PlanSelectorCard(
                                title = "10 дней",
                                rubText = "${PremiumPricingCalculator.formatRub(systemSettings.effective10dRub())} ₽",
                                gramText = "${PremiumPricingCalculator.formatGram(systemSettings.effective10dGram())} GRAM",
                                coinsText = "или ${TonConstants.COINS_PRICE_10D} монет",
                                discountPercent = discount,
                                selected = selectedPlanDays == 10,
                                onClick = {
                                    if (selectedPlanDays != 10) {
                                        selectedPlanDays = 10
                                        activeOrder = null
                                        orderLoadError = null
                                        feedbackText = null
                                    }
                                },
                                tag = "premium_plan_10d_card",
                                modifier = Modifier.weight(1f)
                            )
                            PlanSelectorCard(
                                title = "30 дней",
                                rubText = "${PremiumPricingCalculator.formatRub(systemSettings.effective30dRub())} ₽",
                                gramText = "${PremiumPricingCalculator.formatGram(systemSettings.effective30dGram())} GRAM",
                                coinsText = "или ${TonConstants.COINS_PRICE_30D} монет",
                                discountPercent = discount,
                                selected = selectedPlanDays == 30,
                                onClick = {
                                    if (selectedPlanDays != 30) {
                                        selectedPlanDays = 30
                                        activeOrder = null
                                        orderLoadError = null
                                        feedbackText = null
                                    }
                                },
                                tag = "premium_plan_30d_card",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Purchase with coins block
                        if (systemSettings.payCoinsDisabledApk) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(CardSurfaceDark)
                                    .border(1.dp, CardBorderSubtle, RoundedCornerShape(16.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.MonetizationOn, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Оплата монетами", color = TextSecondary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                }
                                Button(
                                    onClick = {},
                                    enabled = false,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .testTag("buy_premium_with_coins_button")
                                ) {
                                    Text("⛔ Временно недоступно", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(CardSurfaceDark)
                                    .border(1.dp, GoldCoin.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                                    .padding(14.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.MonetizationOn,
                                        contentDescription = null,
                                        tint = GoldCoin,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Оплата монетами",
                                        color = TextPrimary,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.weight(1f))
                                    Text(
                                        text = "У вас: ${currentUser.premiumCoins}",
                                        color = GoldCoin,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Срок действия суммируется с текущей подпиской. Также пригласивший друг получит +30 монет.",
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Button(
                                    onClick = {
                                        isProcessingCoins = true
                                        feedbackText = null
                                        scope.launch {
                                            val res = repository.purchasePremiumWithCoins(selectedPlanDays)
                                            isProcessingCoins = false
                                            res.onSuccess {
                                                feedbackIsError = false
                                                feedbackText = "Premium на $selectedPlanDays дн. успешно активирован!"
                                            }.onFailure { err ->
                                                feedbackIsError = true
                                                feedbackText = err.localizedMessage ?: "Ошибка покупки"
                                            }
                                        }
                                    },
                                    enabled = !isProcessingCoins && currentUser.premiumCoins >= coinCost,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = GoldCoin,
                                        contentColor = VoidBlack
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .testTag("buy_premium_with_coins_button")
                                ) {
                                    if (isProcessingCoins) {
                                        CircularProgressIndicator(
                                            color = VoidBlack,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    } else {
                                        Text(
                                            text = if (currentUser.premiumCoins >= coinCost) {
                                                "Купить $selectedPlanDays дн. за $coinCost монет"
                                            } else {
                                                "Недостаточно монет ($coinCost нужно)"
                                            },
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                            }
                        }

                        // Purchase Premium with Telegram Stars
                        if (systemSettings.payStarsDisabledApk) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(CardSurfaceDark)
                                    .border(1.dp, CardBorderSubtle, RoundedCornerShape(16.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Star, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Оплата Telegram Stars ⭐", color = TextSecondary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                }
                                Button(
                                    onClick = {},
                                    enabled = false,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .testTag("buy_premium_with_stars_button")
                                ) {
                                    Text("⛔ Временно недоступно", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }
                        } else {
                            val starsPlanPrice = if (selectedPlanDays == 10) {
                                systemSettings.effective10dStars()
                            } else {
                                systemSettings.effective30dStars()
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(CardSurfaceDark)
                                    .border(1.dp, IndigoAura.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Star, contentDescription = null, tint = GoldCoin, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Оплата Telegram Stars ⭐",
                                        color = TextPrimary,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "⭐ $starsPlanPrice",
                                        color = GoldCoin,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                                Text(
                                    text = "Быстрая оплата звёздами через Telegram-бота с помощью персонального кода.",
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                                Button(
                                    onClick = {
                                        isCreatingStarsOrder = true
                                        feedbackText = null
                                        scope.launch {
                                            val res = repository.createOrReuseStarsOrderForPremium(selectedPlanDays)
                                            isCreatingStarsOrder = false
                                            res.onSuccess {
                                                onDismiss()
                                            }.onFailure { err ->
                                                feedbackIsError = true
                                                feedbackText = err.localizedMessage ?: "Не удалось создать заказ Stars"
                                            }
                                        }
                                    },
                                    enabled = !isCreatingStarsOrder,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = IndigoAura, contentColor = Color.White),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .testTag("buy_premium_with_stars_button")
                                ) {
                                    if (isCreatingStarsOrder) {
                                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                    } else {
                                        Text(
                                            text = "Оплатить ⭐ $starsPlanPrice через Telegram-бота",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        // Tab 1: Purchase Coins by RUB amount
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(CardSurfaceDark)
                                .border(1.dp, GoldCoin.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.MonetizationOn,
                                    contentDescription = null,
                                    tint = GoldCoin,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Покупка монет",
                                    color = TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "Баланс: ${currentUser.premiumCoins}",
                                    color = GoldCoin,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            OutlinedTextField(
                                value = coinsRubInput,
                                onValueChange = { coinsRubInput = it },
                                label = { Text("Сумма в рублях (₽)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("coins_rub_input"),
                                colors = inputColors
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("1", "10", "50", "100", "200").forEach { preset ->
                                    val selectedChip = coinsRubInput.trim() == preset
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (selectedChip) GoldCoin.copy(alpha = 0.24f) else DeepObsidian)
                                            .border(
                                                1.dp,
                                                if (selectedChip) GoldCoin else CardBorderSubtle,
                                                RoundedCornerShape(8.dp)
                                            )
                                            .clickable { coinsRubInput = preset }
                                            .padding(vertical = 6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "$preset ₽",
                                            color = if (selectedChip) GoldCoin else TextSecondary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(GoldCoin.copy(alpha = 0.14f))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = if (previewCoins > 0) "Вы получите: +$previewCoins монет" else "Укажите сумму в ₽",
                                        color = GoldCoin,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "1 ₽ = ${PremiumPricingCalculator.formatRub(coinsPerRub)} монет (от .5 округляется вверх)",
                                        color = TextSecondary,
                                        fontSize = 10.sp
                                    )
                                }
                                if (previewCoinsGram > 0.0) {
                                    Text(
                                        text = "${PremiumPricingCalculator.formatGram(previewCoinsGram)} GRAM",
                                        color = CyanGlow,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        // Purchase Coins via Telegram Stars
                        if (systemSettings.payStarsDisabledApk) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(CardSurfaceDark)
                                    .border(1.dp, CardBorderSubtle, RoundedCornerShape(16.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Star, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Купить монеты за Telegram Stars ⭐", color = TextSecondary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                }
                                Button(
                                    onClick = {},
                                    enabled = false,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .testTag("buy_coins_with_stars_button")
                                ) {
                                    Text("⛔ Временно недоступно", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }
                        } else {
                            val parsedStarsAmount = (coinsStarsInput.toIntOrNull() ?: 0).coerceAtLeast(0)
                            val previewStarsCoins = StarsConstants.coinsFromStars(parsedStarsAmount, systemSettings.coinsPerStar)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(CardSurfaceDark)
                                    .border(1.dp, IndigoAura.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Star, contentDescription = null, tint = GoldCoin, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Купить монеты за Telegram Stars ⭐",
                                        color = TextPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                OutlinedTextField(
                                    value = coinsStarsInput,
                                    onValueChange = { coinsStarsInput = it.filter { ch -> ch.isDigit() }.take(5) },
                                    label = { Text("Количество звёзд (⭐)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("coins_stars_input"),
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
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (selectedChip) IndigoAura.copy(alpha = 0.28f) else DeepObsidian)
                                                .border(
                                                    1.dp,
                                                    if (selectedChip) IndigoAura else CardBorderSubtle,
                                                    RoundedCornerShape(8.dp)
                                                )
                                                .clickable { coinsStarsInput = preset }
                                                .padding(vertical = 6.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "⭐ $preset",
                                                color = if (selectedChip) Color.White else TextSecondary,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = if (previewStarsCoins > 0) {
                                        "Начислим: +$previewStarsCoins монет (1 ⭐ = ${PremiumPricingCalculator.formatRub(systemSettings.coinsPerStar)} мон.)"
                                    } else {
                                        "Введите количество звёзд > 0"
                                    },
                                    color = GoldCoin,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Button(
                                    onClick = {
                                        if (parsedStarsAmount <= 0) {
                                            feedbackIsError = true
                                            feedbackText = "Укажите количество звёзд > 0"
                                            return@Button
                                        }
                                        isCreatingStarsOrder = true
                                        feedbackText = null
                                        scope.launch {
                                            val res = repository.createOrReuseStarsOrderForCoins(parsedStarsAmount)
                                            isCreatingStarsOrder = false
                                            res.onSuccess {
                                                onDismiss()
                                            }.onFailure { err ->
                                                feedbackIsError = true
                                                feedbackText = err.localizedMessage ?: "Не удалось создать заказ Stars"
                                            }
                                        }
                                    },
                                    enabled = !isCreatingStarsOrder && parsedStarsAmount > 0,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = IndigoAura, contentColor = Color.White),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .testTag("buy_coins_with_stars_button")
                                ) {
                                    Text(
                                        text = if (parsedStarsAmount > 0) {
                                            "Купить +$previewStarsCoins монет за ⭐ $parsedStarsAmount"
                                        } else {
                                            "Оплатить звёздами"
                                        },
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }

                    // Purchase with GRAM (TON) block
                    if (systemSettings.payGramDisabledApk) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(CardSurfaceDark)
                                .border(1.dp, CardBorderSubtle, RoundedCornerShape(16.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.CurrencyExchange, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Оплата через криптовалюту (GRAM)", color = TextSecondary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = {},
                                enabled = false,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                            ) {
                                Text("⛔ Временно недоступно", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(CardSurfaceDark)
                                .border(
                                    1.dp,
                                    if (isSandboxMode && canUseSandbox) GoldCoin.copy(alpha = 0.7f) else CyanGlow.copy(alpha = 0.45f),
                                    RoundedCornerShape(16.dp)
                                )
                                .padding(14.dp)
                        ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.CurrencyExchange,
                                contentDescription = null,
                                tint = CyanGlow,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Оплата через криптовалюту (GRAM)",
                                    color = TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                val shownGramText = activeOrder?.exactAmountText ?: PremiumPricingCalculator.formatGram(gramPrice)
                                val displayRub = activeOrder?.expectedRub?.takeIf { it > 0.0 } ?: rubPrice
                                Text(
                                    text = "${PremiumPricingCalculator.formatRub(displayRub)} ₽",
                                    color = GoldCoin,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "$shownGramText GRAM",
                                    color = CyanGlow,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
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
                                        .clickable {
                                            isSandboxMode = !isSandboxMode
                                            activeOrder = null
                                            feedbackText = null
                                        }
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                        .testTag("sandbox_test_mode_checkbox"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isSandboxMode,
                                        onCheckedChange = null,
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = GoldCoin,
                                            checkmarkColor = VoidBlack,
                                            uncheckedColor = TextSecondary
                                        )
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Тест",
                                        color = if (isSandboxMode) GoldCoin else TextSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        val order = activeOrder
                        if (order == null) {
                            if (isCreatingOrder) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    CircularProgressIndicator(
                                        color = CyanGlow,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Открытие оплаты...",
                                        color = TextSecondary,
                                        fontSize = 12.sp
                                    )
                                }
                            } else {
                                Text(
                                    text = orderLoadError ?: "Не удалось открыть оплату. Проверьте подключение и повторите попытку.",
                                    color = Color(0xFFFFB4AB),
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Button(
                                    onClick = { orderRefreshNonce++ },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = CyanGlow,
                                        contentColor = VoidBlack
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .testTag("retry_ton_order_button")
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Повторить", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }
                        } else {
                            // Full-width hero price summary
                            val displayRub = activeOrder?.expectedRub?.takeIf { it > 0.0 } ?: rubPrice
                            val shownGramText = activeOrder?.exactAmountText ?: PremiumPricingCalculator.formatGram(gramPrice)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(DeepObsidian)
                                    .border(1.dp, CyanGlow.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "${PremiumPricingCalculator.formatRub(displayRub)} ₽",
                                    color = TextPrimary,
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "$shownGramText GRAM",
                                    color = CyanGlow,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            val installedWallets = detectedWallets.filter { it.isInstalled }
                            val recommendedInstallWallets = detectedWallets.filter { !it.isInstalled }.take(2)

                            if (installedWallets.isNotEmpty()) {
                                val primaryWallet = installedWallets.first()
                                Button(
                                    onClick = {
                                        val launched = TonGramService.launchTonWalletTransfer(
                                            context = context,
                                            wallet = primaryWallet,
                                            walletAddress = order.walletAddress,
                                            amountNano = order.amountGramNano,
                                            memoTag = order.memoTag
                                        )
                                        if (!launched) {
                                            Toast.makeText(
                                                context,
                                                "Не удалось открыть кошелёк. Установите Gram Wallet или Tonkeeper.",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = CyanGlow,
                                        contentColor = VoidBlack
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("open_ton_wallet_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Оплатить через ${primaryWallet.displayName}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                }

                                if (installedWallets.size > 1) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        installedWallets.drop(1).take(3).forEach { extraWallet ->
                                            OutlinedButton(
                                                onClick = {
                                                    TonGramService.launchTonWalletTransfer(
                                                        context = context,
                                                        wallet = extraWallet,
                                                        walletAddress = order.walletAddress,
                                                        amountNano = order.amountGramNano,
                                                        memoTag = order.memoTag
                                                    )
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(40.dp)
                                            ) {
                                                Text(
                                                    text = extraWallet.displayName,
                                                    color = CyanGlow,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(DeepObsidian)
                                        .border(1.dp, GoldCoin.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Установите кошелёк для оплаты",
                                        color = GoldCoin,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "После установки Gram Wallet или Tonkeeper кнопка «Оплатить» сразу откроет кошелёк с готовой суммой и параметрами.",
                                        color = TextSecondary,
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp
                                    )
                                    recommendedInstallWallets.forEach { wallet ->
                                        WalletInstallSuggestionRow(
                                            wallet = wallet,
                                            onInstallClick = {
                                                TonGramService.openWalletStoreInstall(context, wallet)
                                            }
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            detectedWallets = TonGramService.detectTonWallets(context)
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(42.dp)
                                            .testTag("rescan_ton_wallets_button")
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Проверить снова", color = CyanGlow, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }

                            // Admin Sandbox Payment Simulator Panel (only visible to Admin when enabled in Special Actions)
                            if (canUseSandbox && isSandboxMode) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(GoldCoin.copy(alpha = 0.08f))
                                        .border(1.dp, GoldCoin.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                                        .padding(12.dp)
                                        .testTag("sandbox_simulator_card"),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.Science,
                                            contentDescription = null,
                                            tint = GoldCoin,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Песочница TON (симуляция пополнения)",
                                            color = GoldCoin,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = "Имитация входящей транзакции на тестовый кошелёк (${TonAddressUtils.formatCompact(order.walletAddress)}). Проверка ниже запускает точный парсер событий сети TON и анти-дубль транзакций.",
                                        color = TextSecondary,
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp
                                    )
                                    OutlinedTextField(
                                        value = sandboxAmountStr,
                                        onValueChange = { sandboxAmountStr = it },
                                        label = { Text("Зачислить в песочницу (GRAM)") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("sandbox_amount_input"),
                                        colors = inputColors
                                    )
                                    OutlinedTextField(
                                        value = sandboxMemoStr,
                                        onValueChange = { sandboxMemoStr = it },
                                        label = { Text("Комментарий Memo (пусто = без Memo)") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("sandbox_memo_input"),
                                        colors = inputColors
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                sandboxAmountStr = order.exactAmountText
                                                sandboxMemoStr = order.memoTag
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.weight(1f).height(34.dp)
                                        ) {
                                            Text("Сумма + Memo", color = CyanGlow, fontSize = 10.sp)
                                        }
                                        OutlinedButton(
                                            onClick = { sandboxMemoStr = "" },
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.weight(1f).height(34.dp)
                                        ) {
                                            Text("Очистить Memo", color = GoldCoin, fontSize = 10.sp)
                                        }
                                    }
                                    OutlinedTextField(
                                        value = sandboxSenderStr,
                                        onValueChange = { sandboxSenderStr = it },
                                        label = { Text("Отправитель в песочнице") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("sandbox_sender_input"),
                                        colors = inputColors
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        listOf(
                                            true to "Статус: ok (успех)",
                                            false to "Статус: failed (отказ)"
                                        ).forEach { (isOk, label) ->
                                            val selected = sandboxStatusOk == isOk
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(
                                                        when {
                                                            selected && isOk -> Color(0x2E10B981)
                                                            selected && !isOk -> Color(0x2EFF6B6B)
                                                            else -> DeepObsidian
                                                        }
                                                    )
                                                    .border(
                                                        1.dp,
                                                        when {
                                                            selected && isOk -> Color(0xFF10B981)
                                                            selected && !isOk -> Color(0xFFFF6B6B)
                                                            else -> CardBorderSubtle
                                                        },
                                                        RoundedCornerShape(8.dp)
                                                    )
                                                    .clickable { sandboxStatusOk = isOk }
                                                    .padding(vertical = 7.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = label,
                                                    color = if (selected) TextPrimary else TextSecondary,
                                                    fontSize = 11.sp,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                                )
                                            }
                                        }
                                    }
                                    Button(
                                        onClick = {
                                            val amt = sandboxAmountStr.replace(',', '.').toDoubleOrNull()
                                            if (amt == null || amt <= 0.0) {
                                                feedbackIsError = true
                                                feedbackText = "Введите сумму GRAM > 0 для пополнения песочницы"
                                                return@Button
                                            }
                                            isSimulatingDeposit = true
                                            feedbackText = null
                                            scope.launch {
                                                val res = repository.simulateSandboxDeposit(
                                                    recipientWallet = order.walletAddress,
                                                    senderWallet = sandboxSenderStr,
                                                    amountGram = amt,
                                                    comment = sandboxMemoStr,
                                                    isConfirmedOk = sandboxStatusOk
                                                )
                                                isSimulatingDeposit = false
                                                res.onSuccess { rec ->
                                                    sandboxReceipt = rec
                                                    feedbackIsError = false
                                                    feedbackText = "Отклик песочницы 200 OK: зачислено ${PremiumPricingCalculator.formatExactNanoAsGram(rec.amountNano)} GRAM (event_id=${rec.eventId}). Нажмите «Завершить покупку» или дождитесь автопроверки!"
                                                }.onFailure { err ->
                                                    feedbackIsError = true
                                                    feedbackText = err.localizedMessage ?: "Ошибка песочницы"
                                                }
                                            }
                                        },
                                        enabled = !isSimulatingDeposit && !order.isPaid(),
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = GoldCoin,
                                            contentColor = VoidBlack
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(42.dp)
                                            .testTag("sandbox_deposit_button")
                                    ) {
                                        if (isSimulatingDeposit) {
                                            CircularProgressIndicator(
                                                color = VoidBlack,
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        } else {
                                            Text(
                                                text = "Зачислить в песочницу (имитация перевода)",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                    sandboxReceipt?.let { rec ->
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(DeepObsidian)
                                                .padding(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = "Ответ сети песочницы: 200 OK • ${if (rec.isConfirmedOk) "confirmed" else "aborted"}",
                                                color = if (rec.isConfirmedOk) Color(0xFF6EE7B7) else Color(0xFFFFB4AB),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "ID: ${rec.eventId} • Баланс: ${PremiumPricingCalculator.formatGram(rec.newWalletBalanceGram)} GRAM",
                                                color = CyanGlow,
                                                fontSize = 10.sp,
                                                fontFamily = FontFamily.Monospace
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Button(
                                onClick = {
                                    isVerifyingTon = true
                                    feedbackText = null
                                    scope.launch {
                                        val res = repository.verifyTonGramOrder(order)
                                        isVerifyingTon = false
                                        res.onSuccess { confirmed ->
                                            activeOrder = confirmed
                                            feedbackIsError = false
                                            feedbackText = if (confirmed.isCoinsOrder()) {
                                                "Поступление ${confirmed.exactAmountText} GRAM подтверждено! Начислено +${confirmed.coinsAmount} монет."
                                            } else {
                                                "Поступление ${confirmed.exactAmountText} GRAM подтверждено! Premium на ${confirmed.planDays} дн. выдан."
                                            }
                                        }.onFailure { err ->
                                            feedbackIsError = true
                                            feedbackText = err.localizedMessage ?: "Платёж ещё не найден"
                                        }
                                    }
                                },
                                enabled = !isVerifyingTon && !order.isPaid(),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF10B981),
                                    contentColor = VoidBlack
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .testTag("verify_ton_payment_button")
                            ) {
                                if (isVerifyingTon) {
                                    CircularProgressIndicator(
                                        color = VoidBlack,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (order.isPaid()) "Оплачено и активировано" else "Завершить покупку",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                        }
                    }

                    if (feedbackText != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (feedbackIsError) Color(0x2EFF6B6B) else Color(0x2E10B981)
                                )
                                .border(
                                    1.dp,
                                    if (feedbackIsError) Color(0xFFFF6B6B) else Color(0xFF10B981),
                                    RoundedCornerShape(12.dp)
                                )
                                .padding(12.dp)
                        ) {
                            Text(
                                text = feedbackText ?: "",
                                color = if (feedbackIsError) Color(0xFFFFB4AB) else Color(0xFF6EE7B7),
                                fontSize = 12.sp
                            )
                        }
                    }
                }
        }
    }

    if (showPremiumHelpDialog) {
        PremiumInfoHelpDialog(onDismiss = { showPremiumHelpDialog = false })
    }
}

@Composable
private fun PlanSelectorCard(
    title: String,
    rubText: String,
    gramText: String,
    coinsText: String,
    discountPercent: Int,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) GoldCoin.copy(alpha = 0.14f) else CardSurfaceDark)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) GoldCoin else CardBorderSubtle,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable { onClick() }
            .padding(12.dp)
            .testTag(tag)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                color = TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            if (discountPercent > 0) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFFEF4444))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "-$discountPercent%",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(text = rubText, color = GoldCoin, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Text(text = "$gramText • $coinsText", color = CyanGlow, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun WalletInstallSuggestionRow(
    wallet: SupportedTonWalletOption,
    onInstallClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(CardSurfaceDark)
            .border(1.dp, CardBorderSubtle, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.AccountBalanceWallet,
            contentDescription = null,
            tint = CyanGlow,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = wallet.displayName,
                color = TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = wallet.description,
                color = TextSecondary,
                fontSize = 10.sp,
                lineHeight = 13.sp
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Button(
            onClick = onInstallClick,
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = CyanGlow.copy(alpha = 0.22f),
                contentColor = CyanGlow
            ),
            modifier = Modifier
                .height(36.dp)
                .testTag("install_wallet_${wallet.id}")
        ) {
            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Установить", fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun AdminTonWalletDialog(
    repository: GdzRepository,
    sandboxAvailable: Boolean = false,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var viewSandboxTab by remember(sandboxAvailable) { mutableStateOf(false) }
    var overview by remember { mutableStateOf<TonWalletOverview?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var errorText by remember { mutableStateOf<String?>(null) }

    fun load(sandbox: Boolean = viewSandboxTab) {
        scope.launch {
            isLoading = true
            errorText = null
            val res = repository.refreshLiveGramRateAndOverview(isSandbox = sandbox && sandboxAvailable)
            res.onSuccess {
                overview = it
                errorText = it.statusError
            }.onFailure { err ->
                overview = null
                errorText = err.localizedMessage ?: "Не удалось получить данные кошелька TON"
            }
            isLoading = false
        }
    }

    LaunchedEffect(viewSandboxTab) {
        load(viewSandboxTab)
    }

    LiquidGlassDialogSurface(
        onDismissRequest = onDismiss,
        accentGlow = CyanGlow,
        contentPadding = PaddingValues(18.dp)
    ) {
        Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.AccountBalanceWallet,
                        contentDescription = null,
                        tint = CyanGlow,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Счёт GRAM (TON) и транзакции",
                        color = TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    if (viewSandboxTab && sandboxAvailable) {
                        IconButton(
                            onClick = {
                                scope.launch {
                                    repository.clearSandboxTransactions()
                                    load(true)
                                }
                            },
                            enabled = !isLoading,
                            modifier = Modifier.testTag("admin_wallet_clear_sandbox_button")
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Очистить песочницу", tint = GoldCoin)
                        }
                    }
                    IconButton(
                        onClick = { load() },
                        enabled = !isLoading,
                        modifier = Modifier.testTag("admin_wallet_refresh_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Обновить", tint = CyanGlow)
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("admin_wallet_close_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Закрыть", tint = TextSecondary)
                    }
                }

                if (sandboxAvailable) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(CardSurfaceDark)
                            .border(1.dp, CardBorderSubtle, RoundedCornerShape(12.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            false to "Основной кошелёк",
                            true to "Песочница"
                        ).forEach { (isSbx, title) ->
                            val selected = viewSandboxTab == isSbx
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (selected) GoldCoin.copy(alpha = 0.22f) else Color.Transparent)
                                    .clickable { viewSandboxTab = isSbx }
                                    .padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = title,
                                    color = if (selected) GoldCoin else TextSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                val data = overview
                if (isLoading && data == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = CyanGlow)
                    }
                } else {
                    if (data != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(CardSurfaceDark)
                                    .border(1.dp, GoldCoin.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                                    .padding(12.dp)
                            ) {
                                Column {
                                    Text(
                                        text = if (viewSandboxTab) "Баланс (Песочница)" else "Баланс GRAM (TON)",
                                        color = TextSecondary,
                                        fontSize = 11.sp
                                    )
                                    Text(
                                        text = "${PremiumPricingCalculator.formatGram(data.gramBalance)} GRAM",
                                        color = GoldCoin,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(CardSurfaceDark)
                                    .border(1.dp, CyanGlow.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                                    .padding(12.dp)
                            ) {
                                Column {
                                    Text("Эквивалент в ₽", color = TextSecondary, fontSize = 11.sp)
                                    Text(
                                        text = "${PremiumPricingCalculator.formatRub(data.gramBalance * data.gramRubRate)} ₽",
                                        color = CyanGlow,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Кошелёк: ${TonAddressUtils.formatCompact(data.walletAddress)} • Курс: 1 GRAM ≈ ${PremiumPricingCalculator.formatRub(data.gramRubRate)} ₽",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    }

                    if (errorText != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = errorText ?: "",
                            color = Color(0xFFFFB4AB),
                            fontSize = 11.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (viewSandboxTab) "Транзакции в песочнице" else "Входящие транзакции GRAM (TON)",
                        color = TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    val txs = data?.recentTransactions.orEmpty()
                    if (txs.isEmpty()) {
                        Text(
                            text = "Входящих транзакций пока не найдено.",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(vertical = 14.dp)
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 320.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            txs.forEach { tx ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(CardSurfaceDark)
                                        .border(1.dp, CardBorderSubtle, RoundedCornerShape(12.dp))
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = if (tx.isConfirmedOk) Color(0xFF34D399) else Color(0xFFFF6B6B),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "+${PremiumPricingCalculator.formatExactNanoAsGram(tx.amountNano)} GRAM",
                                            color = GoldCoin,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "От: ${TonAddressUtils.formatCompact(tx.senderAddress)}",
                                            color = TextSecondary,
                                            fontSize = 11.sp
                                        )
                                        if (tx.comment.isNotBlank()) {
                                            Text(
                                                text = "Коммент: ${tx.comment}",
                                                color = CyanGlow,
                                                fontSize = 11.sp,
                                                fontFamily = FontFamily.Monospace
                                            )
                                        }
                                    }
                                    if (tx.timestampSec > 0L) {
                                        Text(
                                            text = TimeUtils.formatEpochMsk(tx.timestampSec * 1000L, "dd.MM HH:mm"),
                                            color = TextSecondary,
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
        }
    }
}

@Composable
fun BackgroundTonCheckoutDialog(
    background: ProfileBackgroundItem,
    currentUser: User,
    systemSettings: SystemSettings,
    repository: GdzRepository,
    onPurchased: (ProfileBackgroundItem) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val canUseSandbox = currentUser.isAdmin && systemSettings.paymentSandboxEnabled

    var isSandboxMode by remember(canUseSandbox) { mutableStateOf(false) }
    var activeOrder by remember(background.id) { mutableStateOf<CryptoOrder?>(null) }
    var isCreatingOrder by remember { mutableStateOf(true) }
    var isVerifying by remember { mutableStateOf(false) }
    var orderError by remember { mutableStateOf<String?>(null) }
    var refreshNonce by remember { mutableIntStateOf(0) }
    var feedbackText by remember { mutableStateOf<String?>(null) }
    var feedbackIsError by remember { mutableStateOf(false) }
    var detectedWallets by remember { mutableStateOf(TonGramService.detectTonWallets(context)) }

    var sandboxAmountStr by remember { mutableStateOf("") }
    var sandboxMemoStr by remember { mutableStateOf("") }
    var sandboxSenderStr by remember { mutableStateOf(TonConstants.SANDBOX_DEFAULT_SENDER) }
    var isSimulating by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                detectedWallets = TonGramService.detectTonWallets(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(background.id, isSandboxMode, refreshNonce, systemSettings.payGramDisabledApk) {
        repository.refreshSystemSettings()
        if (systemSettings.payGramDisabledApk) {
            isCreatingOrder = false
            activeOrder = null
            orderError = null
            return@LaunchedEffect
        }
        isCreatingOrder = true
        orderError = null
        val useSandbox = isSandboxMode && canUseSandbox
        repository.syncLiveMarketGramRate(force = false)
        val res = repository.createBackgroundTonOrder(background, isSandbox = useSandbox)
        isCreatingOrder = false
        res.onSuccess { order ->
            activeOrder = order
            sandboxAmountStr = order.exactAmountText
            sandboxMemoStr = order.memoTag
        }.onFailure { err ->
            activeOrder = null
            orderError = err.localizedMessage ?: "Не удалось создать счёт на оплату"
        }
    }

    LaunchedEffect(activeOrder?.id, activeOrder?.status) {
        val cur = activeOrder ?: return@LaunchedEffect
        if (cur.isPaid()) return@LaunchedEffect
        while (true) {
            delay(7_000L)
            val latest = activeOrder ?: break
            if (latest.isPaid()) break
            if (!isVerifying && repository.hasActiveNetwork()) {
                repository.verifyTonGramOrder(latest).onSuccess { confirmed ->
                    activeOrder = confirmed
                    val updatedBg = repository.resolveBackgroundById(background.id) ?: background.copy(isOwned = true)
                    onPurchased(updatedBg)
                }
            }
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

    LiquidGlassDialogSurface(
        onDismissRequest = onDismiss,
        accentGlow = if (background.isLimited()) GoldCoin else CyanGlow,
        contentPadding = PaddingValues(18.dp),
        modifier = Modifier.testTag("background_ton_checkout_dialog")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Покупка фона",
                        color = TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = background.title,
                        color = if (background.isLimited()) GoldCoin else CyanGlow,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Закрыть", tint = TextSecondary)
                }
            }

            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(
                        1.dp,
                        if (background.isLimited()) GoldCoin.copy(alpha = 0.7f) else CyanGlow.copy(alpha = 0.45f),
                        RoundedCornerShape(14.dp)
                    )
            ) {
                CroppedProfileBackgroundLayer(
                    background = background,
                    cropSpec = BackgroundCropSpec(),
                    modifier = Modifier.fillMaxWidth().height(110.dp),
                    scrimAlpha = 0.2f
                )
            }

            val effectiveRubBg = background.effectiveRubPrice()
            val gramEst = PremiumPricingCalculator.gramFromRub(effectiveRubBg, systemSettings.gramRubRate)
            val order = activeOrder
            val displayRub = order?.expectedRub?.takeIf { it > 0.0 } ?: effectiveRubBg
            val shownGramText = order?.exactAmountText ?: PremiumPricingCalculator.formatGram(gramEst)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(DeepObsidian)
                    .border(1.dp, CyanGlow.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "${PremiumPricingCalculator.formatRub(displayRub)} ₽",
                    color = GoldCoin,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "$shownGramText GRAM",
                    color = CyanGlow,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (background.supportsStarsPurchase() && !systemSettings.payStarsDisabledApk) {
                Button(
                    onClick = {
                        scope.launch {
                            repository.createOrReuseStarsOrderForBackground(background).onSuccess {
                                onDismiss()
                            }.onFailure { err ->
                                feedbackIsError = true
                                feedbackText = err.localizedMessage ?: "Не удалось создать заказ Stars"
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = IndigoAura, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("bg_buy_stars_in_checkout_button")
                ) {
                    Icon(Icons.Default.Star, contentDescription = null, tint = GoldCoin, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Оплатить Telegram Stars (⭐ ${background.effectiveStarsPrice()})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            } else if (background.supportsStarsPurchase() && systemSettings.payStarsDisabledApk) {
                Button(
                    onClick = {},
                    enabled = false,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("bg_buy_stars_in_checkout_button")
                ) {
                    Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Telegram Stars — ⛔ Временно недоступно", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }

            if (systemSettings.payGramDisabledApk) {
                Button(
                    onClick = {},
                    enabled = false,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                ) {
                    Text("💎 Оплата GRAM (TON) — ⛔ Временно недоступно", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            } else {
            if (canUseSandbox) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isSandboxMode) GoldCoin.copy(alpha = 0.2f) else DeepObsidian)
                        .border(1.dp, if (isSandboxMode) GoldCoin else CardBorderSubtle, RoundedCornerShape(10.dp))
                        .clickable {
                            isSandboxMode = !isSandboxMode
                            activeOrder = null
                            feedbackText = null
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = isSandboxMode, onCheckedChange = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Тестовый режим (песочница TON)", color = GoldCoin, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            if (isCreatingOrder) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(color = CyanGlow, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Подготовка счёта...", color = TextSecondary, fontSize = 12.sp)
                }
            } else if (order == null) {
                Text(
                    text = orderError ?: "Не удалось подготовить оплату",
                    color = Color(0xFFFFB4AB),
                    fontSize = 12.sp
                )
                Button(
                    onClick = { refreshNonce++ },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Повторить")
                }
            } else {
                val installed = detectedWallets.filter { it.isInstalled }
                if (installed.isNotEmpty()) {
                    val primary = installed.first()
                    Button(
                        onClick = {
                            TonGramService.launchTonWalletTransfer(
                                context = context,
                                wallet = primary,
                                walletAddress = order.walletAddress,
                                amountNano = order.amountGramNano,
                                memoTag = order.memoTag
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = VoidBlack),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Оплатить через ${primary.displayName}", fontWeight = FontWeight.Bold)
                    }
                } else {
                    detectedWallets.filter { !it.isInstalled }.take(2).forEach { w ->
                        WalletInstallSuggestionRow(
                            wallet = w,
                            onInstallClick = { TonGramService.openWalletStoreInstall(context, w) }
                        )
                    }
                }

                if (canUseSandbox && isSandboxMode && !order.isPaid()) {
                    OutlinedTextField(
                        value = sandboxAmountStr,
                        onValueChange = { sandboxAmountStr = it },
                        label = { Text("GRAM (песочница)") },
                        singleLine = true,
                        colors = inputColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = sandboxMemoStr,
                        onValueChange = { sandboxMemoStr = it },
                        label = { Text("Memo") },
                        singleLine = true,
                        colors = inputColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            val amt = sandboxAmountStr.replace(',', '.').toDoubleOrNull() ?: return@Button
                            isSimulating = true
                            scope.launch {
                                repository.simulateSandboxDeposit(
                                    recipientWallet = order.walletAddress,
                                    senderWallet = sandboxSenderStr,
                                    amountGram = amt,
                                    comment = sandboxMemoStr,
                                    isConfirmedOk = true
                                ).onSuccess {
                                    feedbackIsError = false
                                    feedbackText = "Тестовый перевод зачислен! Нажмите «Проверить оплату»."
                                }.onFailure {
                                    feedbackIsError = true
                                    feedbackText = it.localizedMessage
                                }
                                isSimulating = false
                            }
                        },
                        enabled = !isSimulating,
                        colors = ButtonDefaults.buttonColors(containerColor = GoldCoin, contentColor = VoidBlack),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (isSimulating) "Отправка..." else "Зачислить в песочницу")
                    }
                }

                Button(
                    onClick = {
                        isVerifying = true
                        feedbackText = null
                        scope.launch {
                            val res = repository.verifyTonGramOrder(order)
                            isVerifying = false
                            res.onSuccess { confirmed ->
                                activeOrder = confirmed
                                val updatedBg = repository.resolveBackgroundById(background.id) ?: background.copy(isOwned = true)
                                onPurchased(updatedBg)
                            }.onFailure { err ->
                                feedbackIsError = true
                                feedbackText = err.localizedMessage ?: "Платёж ещё не найден"
                            }
                        }
                    },
                    enabled = !isVerifying && !order.isPaid(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981), contentColor = VoidBlack),
                    modifier = Modifier.fillMaxWidth().height(46.dp).testTag("bg_verify_ton_payment_button")
                ) {
                    if (isVerifying) {
                        CircularProgressIndicator(color = VoidBlack, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    } else {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (order.isPaid()) "Оплачено и добавлено!" else "Проверить оплату", fontWeight = FontWeight.Bold)
                    }
                }
            }
            }

            if (!feedbackText.isNullOrBlank()) {
                Text(
                    text = feedbackText ?: "",
                    color = if (feedbackIsError) Color(0xFFFFB4AB) else Color(0xFF6EE7B7),
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
fun StarsPaymentCodeDialog(
    order: StarsOrder,
    botUsername: String,
    onDismiss: () -> Unit,
    onCancelOrder: () -> Unit
) {
    val context = LocalContext.current

    LiquidGlassDialogSurface(
        onDismissRequest = onDismiss,
        accentGlow = IndigoAura,
        contentPadding = PaddingValues(18.dp),
        modifier = Modifier.testTag("stars_payment_code_dialog")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Star, contentDescription = null, tint = GoldCoin, modifier = Modifier.size(24.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Оплата Telegram Stars",
                        color = TextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = order.displayItemSummary(),
                        color = CyanGlow,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Свернуть", tint = TextSecondary)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(DeepObsidian)
                    .border(1.5.dp, GoldCoin.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "К ОПЛАТЕ: ⭐ ${order.starsAmount}",
                    color = GoldCoin,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = order.payCode,
                    color = Color.White,
                    fontSize = 30.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 4.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("stars_code_text")
                )
                Text(
                    text = "Код оплаты для Telegram-бота",
                    color = TextSecondary,
                    fontSize = 11.sp
                )
            }

            OutlinedButton(
                onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    clipboard?.setPrimaryClip(ClipData.newPlainText("Код оплаты Stars", order.payCode))
                    Toast.makeText(context, "Код ${order.payCode} скопирован", Toast.LENGTH_SHORT).show()
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .testTag("stars_copy_code_button")
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Скопировать код", color = CyanGlow, fontWeight = FontWeight.Bold)
            }

            Button(
                onClick = {
                    val link = StarsConstants.buildBotDeepLink(botUsername, order.payCode)
                    if (link.isBlank()) {
                        Toast.makeText(
                            context,
                            "Юзернейм Telegram-бота не настроен. Откройте бота вручную и введите код ${order.payCode}.",
                            Toast.LENGTH_LONG
                        ).show()
                    } else {
                        try {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(link)).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        } catch (_: Throwable) {
                            Toast.makeText(context, "Не удалось открыть Telegram. Скопируйте код ${order.payCode}.", Toast.LENGTH_LONG).show()
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = IndigoAura, contentColor = Color.White),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("stars_open_bot_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (botUsername.isNotBlank()) {
                        "Открыть @${botUsername.removePrefix("@")}"
                    } else {
                        "Открыть Telegram-бота"
                    },
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }

            Text(
                text = "Оплатите счёт в боте — покупка автоматически активируется в приложении в течение нескольких секунд. Пока оплата не завершена, код можно свернуть на верхнюю панель.",
                color = TextSecondary,
                fontSize = 11.sp,
                lineHeight = 15.sp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .testTag("stars_minimize_dialog_button")
                ) {
                    Text("Свернуть", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                Button(
                    onClick = onCancelOrder,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFEF4444).copy(alpha = 0.22f),
                        contentColor = Color(0xFFFCA5A5)
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .testTag("stars_cancel_order_button")
                ) {
                    Text("Отменить заказ", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}


