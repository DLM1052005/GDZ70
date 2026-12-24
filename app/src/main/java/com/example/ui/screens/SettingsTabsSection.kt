package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.db.TgAuthRequest
import com.example.data.model.AccountValidation
import com.example.data.model.BackgroundCropSpec
import com.example.data.model.BackgroundKind
import com.example.data.model.BackgroundPlacementSlot
import com.example.data.model.BlockedUserSummary
import com.example.data.model.MessagePrivacyPolicy
import com.example.data.model.OnlinePrivacyPolicy
import com.example.data.model.PremiumPricingCalculator
import com.example.data.model.ProfileBackgroundItem
import com.example.data.model.SystemSettings
import com.example.data.model.User
import com.example.data.model.UserRole
import com.example.data.repository.GdzRepository
import com.example.ui.components.CroppedProfileBackgroundLayer
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGlassDialogSurface
import com.example.ui.components.SchoolClassDropdown
import com.example.ui.components.SevenDigitCodeBoxesRow
import com.example.ui.components.UserAvatarView
import com.example.ui.theme.CardBorderSubtle
import com.example.ui.theme.CardSurfaceDark
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.GeometryEmerald
import com.example.ui.theme.GoldCoin
import com.example.ui.theme.IndigoAura
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack
import com.example.util.TimeUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun BackgroundsSettingsTab(
    currentUser: User,
    shopBackgrounds: List<ProfileBackgroundItem>,
    repository: GdzRepository,
    onOpenCropEditor: (ProfileBackgroundItem) -> Unit,
    onSwitchToShopTab: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var isRefreshing by remember { mutableStateOf(false) }
    var busyBgId by remember { mutableStateOf<Int?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        isRefreshing = true
        repository.refreshShopBackgrounds(includeInactive = currentUser.isAdmin)
        isRefreshing = false
    }

    val ownedBackgrounds = remember(shopBackgrounds) {
        shopBackgrounds.filter { it.isOwned }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Header & Active Background Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Мои фоны", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = "Купленные и выданные фоны и кадрирование профиля.",
                    color = TextSecondary,
                    fontSize = 11.sp
                )
            }
            IconButton(
                onClick = {
                    scope.launch {
                        isRefreshing = true
                        repository.refreshShopBackgrounds(includeInactive = currentUser.isAdmin)
                        isRefreshing = false
                    }
                },
                enabled = !isRefreshing,
                modifier = Modifier.testTag("backgrounds_refresh_button")
            ) {
                if (isRefreshing) {
                    CircularProgressIndicator(color = CyanGlow, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                } else {
                    Icon(Icons.Default.Refresh, contentDescription = "Обновить коллекцию", tint = CyanGlow)
                }
            }
        }

        val activeBg = shopBackgrounds.firstOrNull { it.id == currentUser.activeBackgroundId }
            ?: repository.resolveBackgroundById(currentUser.activeBackgroundId)
        if (currentUser.activeBackgroundId > 0) {
            LiquidGlassCard(
                shape = RoundedCornerShape(14.dp),
                glowAccentColor = CyanGlow,
                contentPadding = PaddingValues(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = GeometryEmerald, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Надет: ${activeBg?.title ?: "#${currentUser.activeBackgroundId}"}",
                        color = TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (activeBg != null) {
                        OutlinedButton(
                            onClick = { onOpenCropEditor(activeBg) },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .height(36.dp)
                                .testTag("backgrounds_edit_crops_button")
                        ) {
                            Icon(Icons.Default.Crop, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Кусочки", color = CyanGlow, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                busyBgId = -1
                                repository.unequipProfileBackground().onSuccess {
                                    statusIsError = false
                                    statusMessage = "Фон профиля снят"
                                }.onFailure { err ->
                                    statusIsError = true
                                    statusMessage = err.localizedMessage
                                }
                                busyBgId = null
                            }
                        },
                        enabled = busyBgId == null,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .height(36.dp)
                            .testTag("backgrounds_unequip_button")
                    ) {
                        Text("Снять", color = Color(0xFFFCA5A5), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        if (!statusMessage.isNullOrBlank()) {
            Text(
                text = statusMessage ?: "",
                color = if (statusIsError) Color(0xFFFFB4AB) else GeometryEmerald,
                fontSize = 12.sp
            )
        }

        if (ownedBackgrounds.isEmpty()) {
            LiquidGlassCard(
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("backgrounds_empty_card")
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Wallpaper, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(28.dp))
                    Text(
                        text = if (isRefreshing) "Загрузка ваших фонов..." else "У вас пока нет сохранённых фонов",
                        color = TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Приобретайте фоны во вкладке «Магазин» за монеты, ₽ (TON) или Telegram Stars ⭐.",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                    Button(
                        onClick = onSwitchToShopTab,
                        colors = ButtonDefaults.buttonColors(containerColor = GoldCoin, contentColor = VoidBlack),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .testTag("backgrounds_go_to_shop_button")
                    ) {
                        Text("Открыть Магазин", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        } else {
            ownedBackgrounds.forEach { bg ->
                val isLimited = bg.isLimited()
                val isEquipped = currentUser.activeBackgroundId == bg.id
                val borderTint = when {
                    isEquipped -> GeometryEmerald
                    isLimited -> GoldCoin
                    else -> null
                }
                val isBusy = busyBgId == bg.id

                LiquidGlassCard(
                    shape = RoundedCornerShape(18.dp),
                    glowAccentColor = borderTint,
                    contentPadding = PaddingValues(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (isLimited) {
                                Modifier.border(1.5.dp, GoldCoin.copy(alpha = 0.85f), RoundedCornerShape(18.dp))
                            } else {
                                Modifier
                            }
                        )
                        .testTag("owned_bg_card_${bg.id}")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(112.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF0E1324))
                        ) {
                            CroppedProfileBackgroundLayer(
                                background = bg,
                                cropSpec = if (isEquipped) {
                                    currentUser.parsedBgCrops().specFor(BackgroundPlacementSlot.SETTINGS_CARD)
                                } else {
                                    BackgroundCropSpec()
                                },
                                modifier = Modifier.fillMaxSize(),
                                scrimAlpha = 0.20f
                            )

                            Row(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(8.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                bg.attributeLabels().forEach { attrLabel ->
                                    val kindColor = when (attrLabel) {
                                        "ЛИМИТНЫЙ" -> GoldCoin
                                        "АНИМИРОВАННЫЙ" -> IndigoAura
                                        else -> CyanGlow
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(VoidBlack.copy(alpha = 0.72f))
                                            .border(1.dp, kindColor.copy(alpha = 0.8f), RoundedCornerShape(8.dp))
                                            .padding(horizontal = 7.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = attrLabel,
                                            color = kindColor,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (isEquipped) GeometryEmerald.copy(alpha = 0.9f)
                                        else VoidBlack.copy(alpha = 0.75f)
                                    )
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = if (isEquipped) "НАДЕТ" else "КУПЛЕН",
                                    color = if (isEquipped) VoidBlack else Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Text(
                            text = bg.title.ifBlank { "Фон #${bg.id}" },
                            color = if (isLimited) GoldCoin else TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        busyBgId = bg.id
                                        if (isEquipped) {
                                            repository.unequipProfileBackground().onSuccess {
                                                statusIsError = false
                                                statusMessage = "Фон «${bg.title}» снят"
                                            }.onFailure { err ->
                                                statusIsError = true
                                                statusMessage = err.localizedMessage
                                            }
                                        } else {
                                            repository.equipProfileBackground(bg.id, currentUser.parsedBgCrops()).onSuccess {
                                                statusIsError = false
                                                statusMessage = "Фон «${bg.title}» надет!"
                                            }.onFailure { err ->
                                                statusIsError = true
                                                statusMessage = err.localizedMessage
                                            }
                                        }
                                        busyBgId = null
                                    }
                                },
                                enabled = !isBusy,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isEquipped) CardSurfaceDark else CyanGlow,
                                    contentColor = if (isEquipped) TextPrimary else VoidBlack
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .testTag("shop_bg_equip_btn_${bg.id}")
                            ) {
                                Text(if (isEquipped) "Снять" else "Надеть", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = { onOpenCropEditor(bg) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .testTag("shop_bg_crop_btn_${bg.id}")
                            ) {
                                Icon(Icons.Default.Crop, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Кусочки", color = CyanGlow, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PremiumCoinsSettingsTab(
    currentUser: User,
    shopBackgrounds: List<ProfileBackgroundItem>,
    repository: GdzRepository,
    onOpenPremiumStore: () -> Unit,
    onOpenTonCheckout: (ProfileBackgroundItem) -> Unit,
    onSwitchToBackgroundsTab: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val systemSettings by repository.systemSettings.collectAsState()
    val hasActivePrem = currentUser.hasActivePremium()
    var showPromoBanner by remember { mutableStateOf(true) }
    var showPremiumHelpDialog by remember { mutableStateOf(false) }
    var isRefreshing by remember { mutableStateOf(false) }
    var busyBgId by remember { mutableStateOf<Int?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        isRefreshing = true
        repository.refreshSystemSettings()
        repository.refreshShopBackgrounds(includeInactive = currentUser.isAdmin)
        isRefreshing = false
    }

    val storefrontItems = remember(shopBackgrounds, currentUser.isAdmin) {
        shopBackgrounds.filter { bg ->
            bg.isVisibleInStorefront() || bg.isOwned || currentUser.isAdmin
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Dismissible Premium promo card inside Магазин
        AnimatedVisibility(
            visible = showPromoBanner,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            LiquidGlassCard(
                shape = RoundedCornerShape(16.dp),
                glowAccentColor = GoldCoin,
                contentPadding = PaddingValues(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("backgrounds_promo_banner")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(GoldCoin.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = GoldCoin, modifier = Modifier.size(20.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (hasActivePrem) "Подписка GDZai активна" else "Выделяйся с Plus и Ultra!",
                            color = GoldCoin,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Градиент ника, приоритет ИИ, +3 монеты каждый день и эксклюзивное оформление.",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            lineHeight = 14.sp
                        )
                    }
                    if (!hasActivePrem) {
                        Button(
                            onClick = onOpenPremiumStore,
                            colors = ButtonDefaults.buttonColors(containerColor = GoldCoin, contentColor = VoidBlack),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .height(34.dp)
                                .testTag("backgrounds_promo_buy_button")
                        ) {
                            Text("Premium", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    IconButton(
                        onClick = { showPremiumHelpDialog = true },
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF475569).copy(alpha = 0.45f))
                            .border(1.dp, Color(0xFF94A3B8).copy(alpha = 0.45f), CircleShape)
                            .testTag("shop_promo_premium_help_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                            contentDescription = "Что даёт Premium",
                            tint = Color(0xFFE2E8F0),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(
                        onClick = { showPromoBanner = false },
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("backgrounds_promo_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Скрыть баннер Premium",
                            tint = TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Premium Status & Coins Store Entry
        LiquidGlassCard(
            shape = RoundedCornerShape(18.dp),
            glowAccentColor = GoldCoin,
            contentPadding = PaddingValues(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = GoldCoin, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        val tierTitle = currentUser.effectiveSubscriptionTier().displayName
                        Text(
                            text = if (hasActivePrem) {
                                currentUser.premiumUntilEpochMs?.let {
                                    "GDZai $tierTitle до ${TimeUtils.formatEpochMsk(it)}"
                                } ?: "GDZai $tierTitle (Навсегда)"
                            } else {
                                "GDZai Подписки и монеты"
                            },
                            color = GoldCoin,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Баланс: ${currentUser.premiumCoins} монет",
                            color = TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    IconButton(
                        onClick = { showPremiumHelpDialog = true },
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF475569).copy(alpha = 0.45f))
                            .border(1.dp, Color(0xFF94A3B8).copy(alpha = 0.45f), CircleShape)
                            .testTag("shop_card_premium_help_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                            contentDescription = "Преимущества Premium",
                            tint = Color(0xFFE2E8F0),
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }

                Button(
                    onClick = onOpenPremiumStore,
                    colors = ButtonDefaults.buttonColors(containerColor = GoldCoin, contentColor = VoidBlack),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_premium_store_button")
                ) {
                    Icon(Icons.Default.WorkspacePremium, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (hasActivePrem) "Подписки и монеты" else "Оформить подписку или монеты",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }
        }

        // Storefront Backgrounds Catalog inside Магазин
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("shop_backgrounds_storefront_section"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Витрина фонов", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = "Покупка за монеты, ₽ (TON) или Telegram Stars ⭐.",
                    color = TextSecondary,
                    fontSize = 11.sp
                )
            }
            IconButton(
                onClick = {
                    scope.launch {
                        isRefreshing = true
                        repository.refreshShopBackgrounds(includeInactive = currentUser.isAdmin)
                        isRefreshing = false
                    }
                },
                enabled = !isRefreshing
            ) {
                if (isRefreshing) {
                    CircularProgressIndicator(color = CyanGlow, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                } else {
                    Icon(Icons.Default.Refresh, contentDescription = "Обновить витрину", tint = CyanGlow)
                }
            }
        }

        if (!statusMessage.isNullOrBlank()) {
            Text(
                text = statusMessage ?: "",
                color = if (statusIsError) Color(0xFFFFB4AB) else GeometryEmerald,
                fontSize = 12.sp
            )
        }

        if (storefrontItems.isEmpty()) {
            LiquidGlassCard(
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Wallpaper, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(28.dp))
                    Text(
                        text = if (isRefreshing) "Загрузка магазина фонов..." else "В магазине пока нет фонов",
                        color = TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Новые статичные, анимированные и лимитные фоны появятся здесь сразу после выхода.",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }
        } else {
            storefrontItems.forEach { bg ->
                val isLimited = bg.isLimited()
                val isEquipped = currentUser.activeBackgroundId == bg.id
                val borderTint = when {
                    isLimited -> GoldCoin
                    isEquipped -> GeometryEmerald
                    else -> null
                }
                val isExpired = isLimited && bg.isExpired()
                val isSoldOut = isLimited && bg.isSoldOut()
                val remQty = bg.remainingQuantity()
                val isBusy = busyBgId == bg.id
                val disc = bg.effectiveDiscountPercent()
                val effCoins = bg.effectiveCoinsPrice()
                val effRub = bg.effectiveRubPrice()
                val effStars = bg.effectiveStarsPrice()

                LiquidGlassCard(
                    shape = RoundedCornerShape(18.dp),
                    glowAccentColor = borderTint,
                    contentPadding = PaddingValues(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (isLimited) {
                                Modifier.border(1.5.dp, GoldCoin.copy(alpha = 0.85f), RoundedCornerShape(18.dp))
                            } else {
                                Modifier
                            }
                        )
                        .testTag("shop_bg_card_${bg.id}")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(112.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF0E1324))
                        ) {
                            CroppedProfileBackgroundLayer(
                                background = bg,
                                cropSpec = BackgroundCropSpec(),
                                modifier = Modifier.fillMaxSize(),
                                scrimAlpha = 0.22f
                            )

                            Row(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(8.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                bg.attributeLabels().forEach { attrLabel ->
                                    val kindColor = when (attrLabel) {
                                        "ЛИМИТНЫЙ" -> GoldCoin
                                        "АНИМИРОВАННЫЙ" -> IndigoAura
                                        else -> CyanGlow
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(VoidBlack.copy(alpha = 0.72f))
                                            .border(1.dp, kindColor.copy(alpha = 0.8f), RoundedCornerShape(8.dp))
                                            .padding(horizontal = 7.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = attrLabel,
                                            color = kindColor,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                                if (disc > 0) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(0xFFEF4444))
                                            .padding(horizontal = 7.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = "-$disc%",
                                            color = Color.White,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                            }

                            if (isEquipped || bg.isOwned) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(8.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            if (isEquipped) GeometryEmerald.copy(alpha = 0.9f)
                                            else VoidBlack.copy(alpha = 0.75f)
                                        )
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = if (isEquipped) "НАДЕТ" else "КУПЛЕН",
                                        color = if (isEquipped) VoidBlack else Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = bg.title.ifBlank { "Фон #${bg.id}" },
                                color = if (isLimited) GoldCoin else TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            if (isLimited) {
                                val limitMeta = buildList {
                                    if (remQty != null) add("Осталось $remQty/${bg.maxQuantity}")
                                    bg.expiresAtEpochMs?.let { exp ->
                                        if (isExpired) add("Время вышло") else add("До ${TimeUtils.formatEpochMsk(exp, "dd.MM HH:mm")} МСК")
                                    }
                                }.joinToString(" • ")
                                if (limitMeta.isNotBlank()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Default.Schedule, contentDescription = null, tint = GoldCoin, modifier = Modifier.size(12.dp))
                                        Text(limitMeta, color = GoldCoin, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                    }
                                }
                            }
                            if (currentUser.isAdmin && bg.isScheduledPending()) {
                                Text(
                                    text = "Отложено до ${TimeUtils.formatEpochMsk(bg.publishAtEpochMs!!, "dd.MM.yyyy HH:mm")} МСК",
                                    color = CyanGlow,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        if (bg.isOwned) {
                            if (currentUser.canOpenBackgroundsTab(systemSettings)) {
                                OutlinedButton(
                                    onClick = onSwitchToBackgroundsTab,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("shop_bg_open_owned_${bg.id}")
                                ) {
                                    Text(
                                        text = if (isEquipped) "Надет • Настроить кусочки во вкладке «Фоны»" else "Уже у вас • Перейти во вкладку «Фоны»",
                                        color = CyanGlow,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    )
                                }
                            } else {
                                Text(
                                    text = "Уже в вашей коллекции • Вкладка «Фоны» временно отключена",
                                    color = CyanGlow,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.sp
                                )
                            }
                        } else if (isExpired || isSoldOut || !bg.isVisibleInStorefront()) {
                            Text(
                                text = when {
                                    isSoldOut -> "Тираж полностью раскуплен"
                                    isExpired -> "Срок ограниченной продажи истёк"
                                    bg.isScheduledPending() -> "Скоро в продаже"
                                    else -> "Снят с продажи"
                                },
                                color = Color(0xFFFCA5A5),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        } else {
                            val showCoinsBtn = bg.supportsCoinPurchase()
                            val showGramBtn = bg.supportsRubPurchase()
                            val showStarsBtn = bg.supportsStarsPurchase()
                            val coinsDisabled = systemSettings.payCoinsDisabledApk
                            val gramDisabled = systemSettings.payGramDisabledApk
                            val starsDisabled = systemSettings.payStarsDisabledApk
                            if (!showCoinsBtn && !showGramBtn && !showStarsBtn) {
                                Text(
                                    text = "Способы оплаты временно недоступны",
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (showCoinsBtn) {
                                        val canAfford = currentUser.premiumCoins >= effCoins
                                        Button(
                                            onClick = {
                                                scope.launch {
                                                    busyBgId = bg.id
                                                    repository.buyShopBackgroundWithCoins(bg.id).onSuccess {
                                                        statusIsError = false
                                                        statusMessage = "Фон «${bg.title}» куплен!"
                                                    }.onFailure { err ->
                                                        statusIsError = true
                                                        statusMessage = err.localizedMessage
                                                    }
                                                    busyBgId = null
                                                }
                                            },
                                            enabled = !coinsDisabled && !isBusy && canAfford,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = GoldCoin,
                                                contentColor = VoidBlack
                                            ),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(42.dp)
                                                .testTag("shop_bg_buy_coins_${bg.id}")
                                        ) {
                                            Icon(Icons.Default.MonetizationOn, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text(
                                                text = if (coinsDisabled) {
                                                    "⛔ Временно недоступно"
                                                } else if (canAfford) {
                                                    "$effCoins мон."
                                                } else {
                                                    "Нужно $effCoins"
                                                },
                                                fontWeight = FontWeight.Bold,
                                                fontSize = if (coinsDisabled) 9.5.sp else 11.sp,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    if (showGramBtn) {
                                        Button(
                                            onClick = { onOpenTonCheckout(bg) },
                                            enabled = !gramDisabled && !isBusy,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = CyanGlow,
                                                contentColor = VoidBlack
                                            ),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(42.dp)
                                                .testTag("shop_bg_buy_rub_${bg.id}")
                                        ) {
                                            Text(
                                                text = if (gramDisabled) "💎 ⛔ Временно недоступно" else "${PremiumPricingCalculator.formatRub(effRub)} ₽",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = if (gramDisabled) 9.5.sp else 11.sp,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    if (showStarsBtn) {
                                        Button(
                                            onClick = {
                                                scope.launch {
                                                    busyBgId = bg.id
                                                    repository.createOrReuseStarsOrderForBackground(bg).onFailure { err ->
                                                        statusIsError = true
                                                        statusMessage = err.localizedMessage
                                                        Toast.makeText(context, err.localizedMessage ?: "Ошибка заказа ⭐", Toast.LENGTH_LONG).show()
                                                    }
                                                    busyBgId = null
                                                }
                                            },
                                            enabled = !starsDisabled && !isBusy,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = IndigoAura,
                                                contentColor = Color.White
                                            ),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(42.dp)
                                                .testTag("shop_bg_buy_stars_${bg.id}")
                                        ) {
                                            Text(
                                                text = if (starsDisabled) "⭐ ⛔ Временно недоступно" else "⭐ $effStars",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = if (starsDisabled) 9.5.sp else 11.sp,
                                                maxLines = 1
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
    }

    if (showPremiumHelpDialog) {
        PremiumInfoHelpDialog(onDismiss = { showPremiumHelpDialog = false })
    }
}

@Composable
internal fun SettingsReferralCard(
    currentUser: User,
    onOpenReferralHelp: () -> Unit,
    onOpenMyReferrals: () -> Unit
) {
    val context = LocalContext.current

    LiquidGlassCard(
        shape = RoundedCornerShape(20.dp),
        glowAccentColor = GoldCoin,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_referral_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.CardGiftcard, contentDescription = null, tint = GoldCoin, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Ваш реферальный код",
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onOpenReferralHelp,
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("settings_referral_help_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                        contentDescription = "Как работает реферальная система",
                        tint = CyanGlow,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            val myCode = currentUser.referralCode.ifBlank { "0000000" }
            SevenDigitCodeBoxesRow(code = myCode, accentColor = GoldCoin)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        clipboard?.setPrimaryClip(ClipData.newPlainText("Реферальный код", myCode))
                        Toast.makeText(context, "Реферальный код $myCode скопирован", Toast.LENGTH_SHORT).show()
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .testTag("settings_referral_copy_button")
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Копировать", color = CyanGlow, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }

                Button(
                    onClick = onOpenMyReferrals,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = GoldCoin, contentColor = VoidBlack),
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .testTag("settings_my_referrals_button")
                ) {
                    Icon(Icons.Default.Group, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Мои рефералы", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
internal fun AccountSettingsTab(
    currentUser: User,
    repository: GdzRepository
) {
    val scope = rememberCoroutineScope()
    val outlineColor = MaterialTheme.colorScheme.outline
    var login by remember(currentUser.id, currentUser.login) { mutableStateOf(currentUser.login) }
    var firstName by remember(currentUser.id, currentUser.firstName) { mutableStateOf(currentUser.firstName) }
    var lastName by remember(currentUser.id, currentUser.lastName) { mutableStateOf(currentUser.lastName) }
    var schoolClass by remember(currentUser.id, currentUser.schoolClass) { mutableStateOf(currentUser.schoolClass) }
    var bio by remember(currentUser.id, currentUser.bio) { mutableStateOf(currentUser.bio) }
    var isSaving by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    var isTgActionBusy by remember { mutableStateOf(false) }
    var tgPinStatusText by remember { mutableStateOf<String?>(null) }
    var tgPinIsError by remember { mutableStateOf(false) }
    var activeBindAuth by remember { mutableStateOf<Pair<TgAuthRequest, String>?>(null) }
    var bindDialogMsg by remember { mutableStateOf<String?>(null) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = CyanGlow,
        unfocusedBorderColor = outlineColor,
        focusedLabelColor = CyanGlow,
        unfocusedLabelColor = TextSecondary,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        cursorColor = CyanGlow
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LiquidGlassCard(
            shape = RoundedCornerShape(18.dp),
            contentPadding = PaddingValues(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Person, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(20.dp))
                    Text("Данные аккаунта", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }

                OutlinedTextField(
                    value = login,
                    onValueChange = { login = it },
                    label = { Text("Логин") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_login_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = firstName,
                        onValueChange = { firstName = it },
                        label = { Text("Имя") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("profile_first_name_input")
                    )
                    OutlinedTextField(
                        value = lastName,
                        onValueChange = { lastName = it },
                        label = { Text("Фамилия") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("profile_last_name_input")
                    )
                }

                SchoolClassDropdown(
                    selectedClass = schoolClass,
                    onClassSelected = { schoolClass = it },
                    label = "Класс",
                    fieldTestTag = "profile_class_dropdown"
                )

                OutlinedTextField(
                    value = bio,
                    onValueChange = { if (it.length <= 140) bio = it },
                    label = { Text("О себе / статус") },
                    placeholder = { Text("Например: готовлюсь к ЕГЭ по математике") },
                    maxLines = 2,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_bio_input")
                )

                if (!statusText.isNullOrBlank()) {
                    Text(
                        text = statusText ?: "",
                        color = if (statusIsError) Color(0xFFFCA5A5) else GeometryEmerald,
                        fontSize = 12.sp
                    )
                }

                Button(
                    onClick = {
                        if (login.isBlank() || firstName.isBlank() || lastName.isBlank() || schoolClass.isBlank()) {
                            statusIsError = true
                            statusText = "Логин, имя, фамилия и класс не могут быть пустыми"
                            return@Button
                        }
                        val loginErr = AccountValidation.validateSelfLogin(login)
                        if (loginErr != null) {
                            statusIsError = true
                            statusText = loginErr
                            return@Button
                        }
                        isSaving = true
                        statusText = null
                        scope.launch {
                            val res = repository.updateOwnProfile(
                                login = login,
                                firstName = firstName,
                                lastName = lastName,
                                schoolClass = schoolClass,
                                bio = bio,
                                avatarAccent = currentUser.avatarAccent,
                                newPassword = null
                            )
                            isSaving = false
                            res.onSuccess {
                                statusIsError = false
                                statusText = "Данные аккаунта обновлены!"
                            }.onFailure { err ->
                                statusIsError = true
                                statusText = err.localizedMessage ?: "Не удалось сохранить"
                            }
                        }
                    },
                    enabled = !isSaving,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = VoidBlack),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_account_button")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(color = VoidBlack, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    } else {
                        Text("Сохранить данные", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
            }
        }

        LiquidGlassCard(
            shape = RoundedCornerShape(18.dp),
            glowAccentColor = Color(0xFF38BDF8),
            contentPadding = PaddingValues(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("account_telegram_pin_card")
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Link, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(20.dp))
                    Text("Закрепление за Telegram", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }

                val isPinned = currentUser.tgUserId > 0L
                Text(
                    text = if (isPinned) {
                        "✅ Закреплён за Telegram (ID ${currentUser.tgUserId}). Вы можете входить в аккаунт @${currentUser.login} без пароля по одной кнопке и получать уведомления о входах."
                    } else {
                        "Закрепите свой аккаунт @${currentUser.login} за Telegram — если забудете пароль или захотите войти без него, достаточно одной кнопки с подтверждением в боте."
                    },
                    color = if (isPinned) GeometryEmerald else TextSecondary,
                    fontSize = 12.5.sp
                )

                if (!tgPinStatusText.isNullOrBlank()) {
                    Text(
                        text = tgPinStatusText ?: "",
                        color = if (tgPinIsError) Color(0xFFFCA5A5) else GeometryEmerald,
                        fontSize = 12.sp
                    )
                }

                Button(
                    onClick = {
                        isTgActionBusy = true
                        tgPinStatusText = null
                        bindDialogMsg = null
                        scope.launch {
                            val res = repository.startBindTelegramAuth()
                            isTgActionBusy = false
                            res.onSuccess { pair ->
                                activeBindAuth = pair
                            }.onFailure { err ->
                                tgPinIsError = true
                                tgPinStatusText = err.localizedMessage ?: "Не удалось начать закрепление"
                            }
                        }
                    },
                    enabled = !isTgActionBusy,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF38BDF8), contentColor = VoidBlack),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pin_telegram_button")
                ) {
                    if (isTgActionBusy) {
                        CircularProgressIndicator(color = VoidBlack, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    } else {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isPinned) "Перезакрепить за другим Telegram" else "Закрепить аккаунт за Telegram",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp
                        )
                    }
                }

                if (isPinned) {
                    OutlinedButton(
                        onClick = {
                            isTgActionBusy = true
                            tgPinStatusText = null
                            scope.launch {
                                val res = repository.unbindTelegramAccount()
                                isTgActionBusy = false
                                res.onSuccess {
                                    tgPinIsError = false
                                    tgPinStatusText = "Telegram откреплён от аккаунта."
                                }.onFailure { err ->
                                    tgPinIsError = true
                                    tgPinStatusText = err.localizedMessage ?: "Ошибка открепления"
                                }
                            }
                        },
                        enabled = !isTgActionBusy,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, outlineColor),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("unpin_telegram_button")
                    ) {
                        Icon(Icons.Default.LinkOff, contentDescription = null, tint = Color(0xFFFCA5A5), modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Открепить Telegram", color = Color(0xFFFCA5A5), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }
            }
        }
    }

    val bindState = activeBindAuth
    if (bindState != null) {
        val (bindReq, botUsername) = bindState
        LaunchedEffect(bindReq.token) {
            while (true) {
                delay(2000L)
                val pollRes = repository.pollTelegramAuth(bindReq.token)
                val pair = pollRes.getOrNull() ?: continue
                val (latest, user) = pair
                if (latest.isConfirmed && user != null) {
                    activeBindAuth = null
                    tgPinIsError = false
                    tgPinStatusText = "Аккаунт @${user.login} закреплён за Telegram ✅"
                    break
                } else if (latest.isDeclined) {
                    bindDialogMsg = "Закрепление отклонено в Telegram."
                    break
                } else if (latest.isExpired) {
                    bindDialogMsg = "Время ожидания истекло. Создайте новый запрос."
                    break
                }
            }
        }
        Dialog(
            onDismissRequest = {
                val tok = bindReq.token
                activeBindAuth = null
                scope.launch { repository.cancelTelegramAuth(tok) }
            },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            LiquidGlassDialogSurface(
                onDismissRequest = {
                    val tok = bindReq.token
                    activeBindAuth = null
                    scope.launch { repository.cancelTelegramAuth(tok) }
                },
                accentGlow = Color(0xFF38BDF8),
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .testTag("tg_bind_dialog")
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Закрепление за Telegram",
                        color = TextPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Откройте бота и подтвердите закрепление аккаунта @${currentUser.login} (сверьте оба кода):",
                        color = TextSecondary,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        listOf("Код 1" to bindReq.code1, "Код 2" to bindReq.code2).forEach { (label, code) ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0xFF0EA5E9).copy(alpha = 0.16f))
                                    .padding(vertical = 12.dp, horizontal = 8.dp),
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

                    if (bindDialogMsg != null) {
                        Text(
                            text = bindDialogMsg ?: "",
                            color = Color(0xFFFCA5A5),
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = CyanGlow, strokeWidth = 2.dp)
                            Text("Ожидаем подтверждения в боте...", color = TextSecondary, fontSize = 12.sp)
                        }
                    }

                    val deepLink = if (botUsername.isNotBlank()) "https://t.me/$botUsername?start=tgauth_${bindReq.token}" else ""
                    Button(
                        onClick = {
                            if (deepLink.isNotBlank()) {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(deepLink)))
                                }
                            } else {
                                clipboardManager.setText(AnnotatedString("/start tgauth_${bindReq.token}"))
                                bindDialogMsg = "Команда /start tgauth_${bindReq.token} скопирована для бота."
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF38BDF8), contentColor = VoidBlack),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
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
                            val tok = bindReq.token
                            activeBindAuth = null
                            scope.launch { repository.cancelTelegramAuth(tok) }
                        }
                    ) {
                        Text("Отмена", color = TextSecondary)
                    }
                }
            }
        }
    }
}

@Composable
internal fun PrivacySettingsTab(
    currentUser: User,
    repository: GdzRepository
) {
    val scope = rememberCoroutineScope()
    val outlineColor = MaterialTheme.colorScheme.outline
    var msgPolicy by remember(currentUser.id, currentUser.privacyMessages) {
        mutableStateOf(MessagePrivacyPolicy.fromString(currentUser.privacyMessages))
    }
    var onlinePolicy by remember(currentUser.id, currentUser.privacyOnline) {
        mutableStateOf(OnlinePrivacyPolicy.fromString(currentUser.privacyOnline))
    }
    var newPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var isSavingPrivacy by remember { mutableStateOf(false) }
    var privacyStatus by remember { mutableStateOf<String?>(null) }
    var privacyIsError by remember { mutableStateOf(false) }

    var blockedUsers by remember { mutableStateOf<List<BlockedUserSummary>>(emptyList()) }
    var isLoadingBlocked by remember { mutableStateOf(true) }
    var unblockingId by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(currentUser.id) {
        isLoadingBlocked = true
        blockedUsers = repository.getBlockedUsers()
        isLoadingBlocked = false
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = CyanGlow,
        unfocusedBorderColor = outlineColor,
        focusedLabelColor = CyanGlow,
        unfocusedLabelColor = TextSecondary,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        cursorColor = CyanGlow
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Privacy Policies + Password Card
        LiquidGlassCard(
            shape = RoundedCornerShape(18.dp),
            glowAccentColor = CyanGlow,
            contentPadding = PaddingValues(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(20.dp))
                    Text("Приватность и пароль", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }

                Text("Кто может мне писать:", color = CyanGlow, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                MessagePrivacyPolicy.entries.forEach { policy ->
                    val selected = msgPolicy == policy
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) CyanGlow.copy(alpha = 0.14f) else CardSurfaceDark.copy(alpha = 0.65f))
                            .border(
                                1.dp,
                                if (selected) CyanGlow else CardBorderSubtle,
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { msgPolicy = policy }
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                            .testTag("privacy_msg_${policy.name.lowercase()}")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = policy.label,
                                color = if (selected) CyanGlow else TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            if (selected) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(16.dp))
                            }
                        }
                        Text(policy.subtitle, color = TextSecondary, fontSize = 11.sp)
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))
                Text("Кто может смотреть мой онлайн и последний визит:", color = CyanGlow, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                OnlinePrivacyPolicy.entries.forEach { policy ->
                    val selected = onlinePolicy == policy
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) IndigoAura.copy(alpha = 0.18f) else CardSurfaceDark.copy(alpha = 0.65f))
                            .border(
                                1.dp,
                                if (selected) IndigoAura else CardBorderSubtle,
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { onlinePolicy = policy }
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                            .testTag("privacy_online_${policy.name.lowercase()}")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = policy.label,
                                color = if (selected) CyanGlow else TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            if (selected) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(16.dp))
                            }
                        }
                        Text(policy.subtitle, color = TextSecondary, fontSize = 11.sp)
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it },
                    label = { Text("Новый пароль (необязательно)") },
                    placeholder = { Text("Оставьте пустым, чтобы не менять") },
                    singleLine = true,
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = "Показать пароль",
                                tint = TextSecondary
                            )
                        }
                    },
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_password_input")
                )

                if (!privacyStatus.isNullOrBlank()) {
                    Text(
                        text = privacyStatus ?: "",
                        color = if (privacyIsError) Color(0xFFFCA5A5) else GeometryEmerald,
                        fontSize = 12.sp
                    )
                }

                Button(
                    onClick = {
                        isSavingPrivacy = true
                        privacyStatus = null
                        scope.launch {
                            val res = repository.updateOwnPrivacySettings(
                                privacyMessages = msgPolicy,
                                privacyOnline = onlinePolicy,
                                newPassword = newPassword.ifBlank { null }
                            )
                            isSavingPrivacy = false
                            res.onSuccess {
                                newPassword = ""
                                privacyIsError = false
                                privacyStatus = "Настройки конфиденциальности сохранены"
                            }.onFailure { err ->
                                privacyIsError = true
                                privacyStatus = err.localizedMessage ?: "Ошибка сохранения"
                            }
                        }
                    },
                    enabled = !isSavingPrivacy,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = VoidBlack),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_privacy_button")
                ) {
                    if (isSavingPrivacy) {
                        CircularProgressIndicator(color = VoidBlack, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    } else {
                        Text("Сохранить конфиденциальность", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
            }
        }

        // Notifications Preferences Card
        LiquidGlassCard(
            shape = RoundedCornerShape(18.dp),
            glowAccentColor = IndigoAura,
            contentPadding = PaddingValues(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("privacy_notifications_card")
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(18.dp))
                    Text("Уведомления", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }

                val canStaffSupp = currentUser.canAnswerSupportTickets()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (canStaffSupp) "Жалобы и статусы (приложение)" else "Статус ваших жалоб (приложение)",
                            color = TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            if (canStaffSupp) "Новые жалобы и рассмотрение ваших обращений" else "Когда жалобу возьмут в работу или вынесут вердикт",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                    Switch(
                        checked = currentUser.notifySupportApp,
                        onCheckedChange = { v -> scope.launch { repository.updateOwnNotificationPrefs(notifySupportApp = v) } },
                        colors = SwitchDefaults.colors(checkedThumbColor = VoidBlack, checkedTrackColor = CyanGlow),
                        modifier = Modifier.testTag("settings_notify_support_app_switch")
                    )
                }

                if (currentUser.tgUserId > 0L) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (canStaffSupp) "Жалобы и статусы (Telegram-бот)" else "Статус ваших жалоб (Telegram-бот)",
                                color = TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                if (canStaffSupp) "Отправлять уведомления о жалобах в Telegram" else "Когда жалобу возьмут в работу или вынесут вердикт",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        Switch(
                            checked = currentUser.notifySupportTg,
                            onCheckedChange = { v -> scope.launch { repository.updateOwnNotificationPrefs(notifySupportTg = v) } },
                            colors = SwitchDefaults.colors(checkedThumbColor = VoidBlack, checkedTrackColor = CyanGlow),
                            modifier = Modifier.testTag("settings_notify_support_tg_switch")
                        )
                    }
                }
            }
        }

        // Blacklist Card
        LiquidGlassCard(
            shape = RoundedCornerShape(18.dp),
            glowAccentColor = Color(0xFFEF4444),
            contentPadding = PaddingValues(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("privacy_blacklist_card")
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Block, contentDescription = null, tint = Color(0xFFFCA5A5), modifier = Modifier.size(18.dp))
                        Text("Чёрный список", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                    IconButton(
                        onClick = {
                            scope.launch {
                                isLoadingBlocked = true
                                blockedUsers = repository.getBlockedUsers()
                                isLoadingBlocked = false
                            }
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Обновить чёрный список", tint = CyanGlow, modifier = Modifier.size(18.dp))
                    }
                }

                if (isLoadingBlocked) {
                    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = CyanGlow, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                    }
                } else if (blockedUsers.isEmpty()) {
                    Text(
                        text = "В чёрном списке пока никого нет.",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                } else {
                    blockedUsers.forEach { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(CardSurfaceDark.copy(alpha = 0.72f))
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("blacklist_item_${entry.userId}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            UserAvatarView(
                                avatarBase64 = entry.avatarBase64,
                                avatarAccent = entry.avatarAccent,
                                role = UserRole.STUDENT,
                                size = 36.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.fullName.ifBlank { entry.login },
                                    color = TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text("@${entry.login}", color = TextSecondary, fontSize = 11.sp)
                            }
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        unblockingId = entry.userId
                                        repository.unblockMessengerUser(entry.userId).onSuccess {
                                            blockedUsers = blockedUsers.filterNot { it.userId == entry.userId }
                                        }
                                        unblockingId = null
                                    }
                                },
                                enabled = unblockingId != entry.userId,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .height(34.dp)
                                    .testTag("unblock_user_${entry.userId}")
                            ) {
                                Text(
                                    text = if (unblockingId == entry.userId) "..." else "Разблокировать",
                                    color = GeometryEmerald,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
