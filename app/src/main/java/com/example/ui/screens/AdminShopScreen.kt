package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BackgroundCropSpec
import com.example.data.model.BackgroundKind
import com.example.data.model.PremiumPricingCalculator
import com.example.data.model.ProfileBackgroundItem
import com.example.data.model.User
import com.example.data.repository.GdzRepository
import com.example.ui.components.CroppedProfileBackgroundLayer
import com.example.ui.components.EncodedBackgroundMedia
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGlassDialogSurface
import com.example.ui.components.ProfileBackgroundMediaHelper
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.GeometryEmerald
import com.example.ui.theme.GoldCoin
import com.example.ui.theme.IndigoAura
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack
import com.example.util.TimeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AdminShopScreen(
    currentUser: User,
    repository: GdzRepository,
    onBackToMenu: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val catalog by repository.shopBackgrounds.collectAsState()

    var isRefreshing by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    var title by remember { mutableStateOf("") }
    var isAnimated by remember { mutableStateOf(false) }
    var isLimited by remember { mutableStateOf(false) }
    var priceRubText by remember { mutableStateOf("") }
    var priceCoinsText by remember { mutableStateOf("") }
    var priceStarsText by remember { mutableStateOf("") }
    var discountPercentText by remember { mutableStateOf("0") }
    var maxQtyText by remember { mutableStateOf("25") }
    var expiryDaysText by remember { mutableStateOf("7") }
    var isScheduledPublish by remember { mutableStateOf(false) }
    var scheduleDateTimeText by remember {
        mutableStateOf(TimeUtils.formatEpochMsk(System.currentTimeMillis() + 3_600_000L, "dd.MM.yyyy HH:mm"))
    }
    var encodedMedia by remember { mutableStateOf<EncodedBackgroundMedia?>(null) }

    var pendingToggleVisibilityBg by remember { mutableStateOf<ProfileBackgroundItem?>(null) }
    var editingBackground by remember { mutableStateOf<ProfileBackgroundItem?>(null) }

    LaunchedEffect(Unit) {
        isRefreshing = true
        repository.refreshShopBackgrounds(includeInactive = true)
        isRefreshing = false
    }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.Default) {
                    ProfileBackgroundMediaHelper.encodeBackgroundMediaFromUri(context, uri)
                }
                res.onSuccess { media ->
                    encodedMedia = media
                    if (media.isAnimated) {
                        isAnimated = true
                    }
                    Toast.makeText(
                        context,
                        if (media.isAnimated) "Анимированный файл загружен (${media.mimeType})" else "Изображение загружено",
                        Toast.LENGTH_SHORT
                    ).show()
                }.onFailure { err ->
                    Toast.makeText(context, err.localizedMessage ?: "Ошибка чтения файла", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBackToMenu,
                    modifier = Modifier.testTag("admin_shop_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Назад",
                        tint = TextPrimary
                    )
                }
                Icon(Icons.Default.Storefront, contentDescription = null, tint = GoldCoin)
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Магазин фонов",
                        color = TextPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Статичные, GIF, лимитные, отложенные посты и аналитика",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
                IconButton(
                    onClick = {
                        scope.launch {
                            isRefreshing = true
                            repository.refreshShopBackgrounds(includeInactive = true)
                            isRefreshing = false
                        }
                    },
                    modifier = Modifier.testTag("admin_shop_refresh_button")
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = CyanGlow)
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = "Обновить", tint = CyanGlow)
                    }
                }
            }
        }

        // Create background card
        item {
            LiquidGlassCard(
                shape = RoundedCornerShape(20.dp),
                glowAccentColor = GoldCoin,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Добавить новый фон",
                        color = TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )

                    OutlinedButton(
                        onClick = {
                            mediaPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_shop_pick_media_button")
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, tint = CyanGlow)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (encodedMedia == null) {
                                "Выбрать фото или GIF (PNG / JPG / GIF / WebP)"
                            } else {
                                "Заменить файл (${encodedMedia!!.mimeType})"
                            },
                            color = CyanGlow
                        )
                    }

                    encodedMedia?.let { media ->
                        val resolvedPreviewKind = when {
                            isLimited -> BackgroundKind.LIMITED
                            isAnimated -> BackgroundKind.ANIMATED
                            else -> BackgroundKind.STATIC
                        }
                        val previewBg = remember(media, isAnimated, isLimited, title) {
                            ProfileBackgroundItem(
                                id = -1,
                                title = title.ifBlank { "Предпросмотр" },
                                kind = resolvedPreviewKind,
                                isAnimated = isAnimated,
                                isLimited = isLimited,
                                mimeType = media.mimeType,
                                mediaBase64 = media.base64
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(
                                    1.2.dp,
                                    if (isLimited) GoldCoin else CyanGlow.copy(alpha = 0.55f),
                                    RoundedCornerShape(14.dp)
                                )
                        ) {
                            CroppedProfileBackgroundLayer(
                                background = previewBg,
                                cropSpec = BackgroundCropSpec(),
                                modifier = Modifier.fillMaxSize(),
                                scrimAlpha = 0.35f
                            )
                            Text(
                                text = if (media.isAnimated) "GIF / Анимация" else "${media.widthPx}×${media.heightPx}",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(8.dp)
                                    .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Название фона") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_shop_title_input")
                    )

                    // Multi-attribute toggles (combinable: Animated + Limited)
                    Text(
                        text = "Свойства фона (можно сочетать):",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val staticSelected = !isAnimated
                        AttributeToggleChip(
                            label = "Статичный",
                            selected = staticSelected,
                            accent = CyanGlow,
                            testTag = "admin_shop_attr_static",
                            onClick = { isAnimated = false }
                        )
                        AttributeToggleChip(
                            label = "Анимированный",
                            selected = isAnimated,
                            accent = IndigoAura,
                            testTag = "admin_shop_attr_animated",
                            onClick = { isAnimated = !isAnimated }
                        )
                        AttributeToggleChip(
                            label = "Лимитный",
                            selected = isLimited,
                            accent = GoldCoin,
                            testTag = "admin_shop_attr_limited",
                            onClick = { isLimited = !isLimited }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = priceRubText,
                            onValueChange = { priceRubText = it },
                            label = { Text("Цена ₽ (TON)") },
                            placeholder = { Text("0") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_shop_rub_input")
                        )
                        OutlinedTextField(
                            value = priceCoinsText,
                            onValueChange = { priceCoinsText = it.filter { c -> c.isDigit() } },
                            label = { Text("Монеты") },
                            placeholder = { Text("0") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_shop_coins_input")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = priceStarsText,
                            onValueChange = { priceStarsText = it.filter { c -> c.isDigit() } },
                            label = { Text("Звёзды ⭐") },
                            placeholder = { Text("0") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_shop_stars_input")
                        )
                        OutlinedTextField(
                            value = discountPercentText,
                            onValueChange = { discountPercentText = it.filter { c -> c.isDigit() }.take(2) },
                            label = { Text("Скидка %") },
                            placeholder = { Text("0") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_shop_discount_input")
                        )
                    }

                    if (isLimited) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = maxQtyText,
                                onValueChange = { maxQtyText = it.filter { c -> c.isDigit() } },
                                label = { Text("Тираж (шт.)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_shop_qty_input")
                            )
                            OutlinedTextField(
                                value = expiryDaysText,
                                onValueChange = { expiryDaysText = it.filter { c -> c.isDigit() } },
                                label = { Text("Срок (дней)") },
                                placeholder = { Text("Без срока") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_shop_days_input")
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("1" to "1 дн", "3" to "3 дн", "7" to "7 дн", "14" to "14 дн", "30" to "30 дн", "" to "Без срока").forEach { (daysVal, label) ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (expiryDaysText == daysVal) GoldCoin.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.06f),
                                    modifier = Modifier
                                        .border(1.dp, if (expiryDaysText == daysVal) GoldCoin else Color.White.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                                        .clickable { expiryDaysText = daysVal }
                                ) {
                                    Text(
                                        text = label,
                                        color = if (expiryDaysText == daysVal) GoldCoin else TextSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Scheduled release ("Выложить позже")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.04f))
                            .border(
                                1.dp,
                                if (isScheduledPublish) CyanGlow.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.12f),
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { isScheduledPublish = !isScheduledPublish }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Schedule, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(18.dp))
                            Column {
                                Text(
                                    text = "Выложить позже",
                                    color = TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Скрыт от учеников до наступления времени (МСК)",
                                    color = TextSecondary,
                                    fontSize = 10.sp
                                )
                            }
                        }
                        Switch(
                            checked = isScheduledPublish,
                            onCheckedChange = { isScheduledPublish = it },
                            modifier = Modifier.testTag("admin_shop_schedule_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = VoidBlack,
                                checkedTrackColor = CyanGlow
                            )
                        )
                    }

                    if (isScheduledPublish) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                1L to "+1 ч",
                                3L to "+3 ч",
                                12L to "+12 ч",
                                24L to "+1 дн",
                                72L to "+3 дн"
                            ).forEach { (hours, label) ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = CyanGlow.copy(alpha = 0.14f),
                                    modifier = Modifier
                                        .border(1.dp, CyanGlow.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                        .clickable {
                                            val targetMs = System.currentTimeMillis() + hours * 3_600_000L
                                            scheduleDateTimeText = TimeUtils.formatEpochMsk(targetMs, "dd.MM.yyyy HH:mm")
                                        }
                                ) {
                                    Text(
                                        text = label,
                                        color = CyanGlow,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                        OutlinedTextField(
                            value = scheduleDateTimeText,
                            onValueChange = { scheduleDateTimeText = it },
                            label = { Text("Дата и время выхода (МСК)") },
                            placeholder = { Text("ДД.ММ.ГГГГ ЧЧ:ММ") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_shop_schedule_input")
                        )
                    }

                    Button(
                        onClick = {
                            val media = encodedMedia
                            if (media == null) {
                                Toast.makeText(context, "Сначала выберите фото или GIF", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            val cleanTitle = title.trim()
                            if (cleanTitle.length < 2) {
                                Toast.makeText(context, "Введите название фона", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            val rub = priceRubText.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                            val coins = priceCoinsText.toIntOrNull()?.coerceAtLeast(0) ?: 0
                            val stars = priceStarsText.toIntOrNull()?.coerceAtLeast(0) ?: 0
                            val discount = (discountPercentText.toIntOrNull() ?: 0).coerceIn(0, 99)
                            if (rub <= 0.0 && coins <= 0 && stars <= 0) {
                                Toast.makeText(context, "Укажите цену в ₽, монетах и/или звёздах ⭐", Toast.LENGTH_SHORT).show()
                                return@Button
                            }

                            val publishAtMs = if (isScheduledPublish) {
                                val parsed = TimeUtils.parseMskDateTimeToEpochMs(scheduleDateTimeText)
                                if (parsed == null) {
                                    Toast.makeText(context, "Формат даты: ДД.ММ.ГГГГ ЧЧ:ММ (МСК)", Toast.LENGTH_LONG).show()
                                    return@Button
                                }
                                if (parsed <= System.currentTimeMillis()) {
                                    Toast.makeText(context, "Время отложенной публикации должно быть в будущем", Toast.LENGTH_LONG).show()
                                    return@Button
                                }
                                parsed
                            } else null

                            val maxQty = if (isLimited) maxQtyText.toIntOrNull()?.takeIf { it > 0 } else null
                            val expDays = if (isLimited) expiryDaysText.toIntOrNull()?.takeIf { it > 0 } else null
                            val baseTimeForExp = publishAtMs ?: System.currentTimeMillis()
                            val expiresAtMs = expDays?.let { baseTimeForExp + it.toLong() * 86_400_000L }

                            val resolvedKind = when {
                                isLimited -> BackgroundKind.LIMITED
                                isAnimated -> BackgroundKind.ANIMATED
                                else -> BackgroundKind.STATIC
                            }

                            scope.launch {
                                isSaving = true
                                val res = repository.adminCreateShopBackground(
                                    title = cleanTitle,
                                    kind = resolvedKind,
                                    mimeType = media.mimeType,
                                    mediaBase64 = media.base64,
                                    priceRub = rub,
                                    priceCoins = coins,
                                    maxQuantity = maxQty,
                                    expiresAtEpochMs = expiresAtMs,
                                    isAnimated = isAnimated,
                                    isLimited = isLimited,
                                    priceStars = stars,
                                    discountPercent = discount,
                                    publishAtEpochMs = publishAtMs
                                )
                                isSaving = false
                                res.onSuccess {
                                    title = ""
                                    priceRubText = ""
                                    priceCoinsText = ""
                                    priceStarsText = ""
                                    discountPercentText = "0"
                                    isScheduledPublish = false
                                    encodedMedia = null
                                    val msg = if (it.isScheduledPending()) {
                                        "Фон «${it.title}» запланирован на ${TimeUtils.formatEpochMsk(it.publishAtEpochMs!!, "dd.MM.yyyy HH:mm")} МСК"
                                    } else {
                                        "Фон «${it.title}» добавлен в магазин!"
                                    }
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                }.onFailure { err ->
                                    Toast.makeText(context, err.localizedMessage ?: "Ошибка публикации", Toast.LENGTH_LONG).show()
                                }
                            }
                        },
                        enabled = !isSaving,
                        colors = ButtonDefaults.buttonColors(containerColor = IndigoAura),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_shop_publish_button")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                        } else {
                            Text(
                                text = if (isScheduledPublish) "Запланировать публикацию" else "Опубликовать в магазин",
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Товары в магазине (${catalog.size})",
                color = TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (catalog.isEmpty() && !isRefreshing) {
            item {
                LiquidGlassCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Магазин фонов пока пуст. Загрузите первый фон выше.",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                }
            }
        }

        items(catalog, key = { it.id }) { item ->
            val borderCol = when {
                !item.isActive -> Color(0xFFEF4444).copy(alpha = 0.6f)
                item.isLimited() -> GoldCoin
                else -> CyanGlow.copy(alpha = 0.45f)
            }
            LiquidGlassCard(
                shape = RoundedCornerShape(18.dp),
                glowAccentColor = borderCol,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(if (item.isLimited() || !item.isActive) 1.5.dp else 0.8.dp, borderCol, RoundedCornerShape(18.dp))
                    .testTag("admin_shop_item_${item.id}")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(104.dp)
                            .clip(RoundedCornerShape(12.dp))
                    ) {
                        CroppedProfileBackgroundLayer(
                            background = item,
                            cropSpec = BackgroundCropSpec(),
                            modifier = Modifier.fillMaxSize(),
                            scrimAlpha = if (item.isActive) 0.36f else 0.62f
                        )
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            item.attributeLabels().forEach { attrLabel ->
                                val isLimBadge = attrLabel == "ЛИМИТНЫЙ"
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (isLimBadge) GoldCoin else IndigoAura.copy(alpha = 0.88f)
                                ) {
                                    Text(
                                        text = attrLabel,
                                        color = if (isLimBadge) Color.Black else Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            if (item.effectiveDiscountPercent() > 0) {
                                Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFFEF4444)) {
                                    Text(
                                        text = "-${item.effectiveDiscountPercent()}%",
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            if (!item.isActive) {
                                Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFFEF4444)) {
                                    Text(
                                        text = "СКРЫТ",
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            if (item.isLimited() && item.isExpired()) {
                                Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFFEF4444)) {
                                    Text(
                                        text = "ИСТЁК",
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        if (item.isScheduledPending()) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = VoidBlack.copy(alpha = 0.85f),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(8.dp)
                                    .border(1.dp, CyanGlow, RoundedCornerShape(6.dp))
                            ) {
                                Text(
                                    text = "Отложено до ${TimeUtils.formatEpochMsk(item.publishAtEpochMs!!, "dd.MM.yyyy HH:mm")} МСК",
                                    color = CyanGlow,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = item.title,
                                color = TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            val priceParts = buildList {
                                if (item.supportsRubPurchase()) add("${PremiumPricingCalculator.formatRub(item.effectiveRubPrice())} ₽")
                                if (item.supportsCoinPurchase()) add("${item.effectiveCoinsPrice()} монет")
                                if (item.supportsStarsPurchase()) add("⭐ ${item.effectiveStarsPrice()}")
                            }.joinToString("  •  ")
                            Text(
                                text = priceParts.ifBlank { "Бесплатно" },
                                color = GoldCoin,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )

                            val qtyInfo = item.maxQuantity?.let { maxQ ->
                                "Продано: ${item.soldCount} / $maxQ"
                            } ?: "Продано: ${item.soldCount}"
                            val expInfo = item.expiresAtEpochMs?.let { ms ->
                                " • До ${TimeUtils.formatEpochMsk(ms, "dd.MM.yyyy HH:mm")} МСК"
                            }.orEmpty()
                            Text(
                                text = "$qtyInfo$expInfo",
                                color = TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )

                            // Full revenue & coin/stars spend telemetry
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.White.copy(alpha = 0.04f))
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Заработано ₽: ${PremiumPricingCalculator.formatRub(item.earnedRub)} ₽",
                                    color = GeometryEmerald,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Потрачено монет: ${item.spentCoins}",
                                    color = GoldCoin,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Звёзд: ⭐${item.earnedStars}",
                                    color = CyanGlow,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            IconButton(
                                onClick = { editingBackground = item },
                                modifier = Modifier.testTag("admin_shop_edit_${item.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Редактировать фон",
                                    tint = CyanGlow
                                )
                            }
                            IconButton(
                                onClick = { pendingToggleVisibilityBg = item },
                                modifier = Modifier.testTag("admin_shop_visibility_${item.id}")
                            ) {
                                Icon(
                                    imageVector = if (item.isActive) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (item.isActive) "Скрыть с витрины" else "Показать на витрине",
                                    tint = if (item.isActive) Color(0xFFFCA5A5) else GeometryEmerald
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(84.dp)) }
    }

    pendingToggleVisibilityBg?.let { target ->
        val hiding = target.isActive
        AlertDialog(
            onDismissRequest = { pendingToggleVisibilityBg = null },
            title = {
                Text(if (hiding) "Скрыть фон «${target.title}» с витрины?" else "Показать фон «${target.title}» на витрине?")
            },
            text = {
                Text(
                    if (hiding) {
                        "Фон перестанет продаваться новым пользователям, но останется в коллекции и в профилях тех, кто его уже получил или кому вы его выдадите."
                    } else {
                        "Фон снова появится в магазине для всех пользователей (с учётом даты отложенного выхода)."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingToggleVisibilityBg = null
                        scope.launch {
                            val res = repository.adminSetShopBackgroundVisibility(target.id, !hiding)
                            res.onSuccess {
                                Toast.makeText(
                                    context,
                                    if (hiding) "Фон скрыт с витрины (у владельцев сохранён)" else "Фон снова отображается в магазине",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }.onFailure { err ->
                                Toast.makeText(context, err.localizedMessage ?: "Ошибка изменения видимости", Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (hiding) Color(0xFFEF4444) else GeometryEmerald
                    ),
                    modifier = Modifier.testTag("admin_shop_confirm_visibility_button")
                ) {
                    Text(if (hiding) "Скрыть" else "Показать", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingToggleVisibilityBg = null }) {
                    Text("Отмена")
                }
            }
        )
    }

    editingBackground?.let { bgToEdit ->
        AdminEditBackgroundDialog(
            background = bgToEdit,
            onDismiss = { editingBackground = null },
            onSave = { updatedTitle, replacementMedia, newAnimated, newLimited, rub, coins, stars, discount, maxQty, expiresAtMs, publishAtMs ->
                scope.launch {
                    val res = repository.adminUpdateShopBackground(
                        bgId = bgToEdit.id,
                        title = updatedTitle,
                        mimeType = replacementMedia?.mimeType,
                        mediaBase64 = replacementMedia?.base64,
                        isAnimated = newAnimated,
                        isLimited = newLimited,
                        priceRub = rub,
                        priceCoins = coins,
                        priceStars = stars,
                        discountPercent = discount,
                        maxQuantity = maxQty,
                        expiresAtEpochMs = expiresAtMs,
                        publishAtEpochMs = publishAtMs
                    )
                    res.onSuccess { saved ->
                        editingBackground = null
                        Toast.makeText(context, "Фон «${saved.title}» обновлён", Toast.LENGTH_SHORT).show()
                    }.onFailure { err ->
                        Toast.makeText(context, err.localizedMessage ?: "Ошибка сохранения", Toast.LENGTH_LONG).show()
                    }
                }
            }
        )
    }
}

@Composable
private fun AttributeToggleChip(
    label: String,
    selected: Boolean,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f),
        modifier = Modifier
            .border(1.dp, if (selected) accent else Color.White.copy(alpha = 0.16f), RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .testTag(testTag)
    ) {
        Text(
            text = label,
            color = if (selected) accent else TextPrimary,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun AdminEditBackgroundDialog(
    background: ProfileBackgroundItem,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        replacementMedia: EncodedBackgroundMedia?,
        isAnimated: Boolean,
        isLimited: Boolean,
        priceRub: Double,
        priceCoins: Int,
        priceStars: Int,
        discountPercent: Int,
        maxQuantity: Int?,
        expiresAtEpochMs: Long?,
        publishAtEpochMs: Long?
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var title by remember(background.id) { mutableStateOf(background.title) }
    var isAnimated by remember(background.id) { mutableStateOf(background.hasAnimatedAttribute()) }
    var isLimited by remember(background.id) { mutableStateOf(background.hasLimitedAttribute()) }
    var priceRubText by remember(background.id) {
        mutableStateOf(if (background.priceRub > 0.0) PremiumPricingCalculator.formatRub(background.priceRub) else "")
    }
    var priceCoinsText by remember(background.id) {
        mutableStateOf(if (background.priceCoins > 0) background.priceCoins.toString() else "")
    }
    var priceStarsText by remember(background.id) {
        mutableStateOf(if (background.priceStars > 0) background.priceStars.toString() else "")
    }
    var discountText by remember(background.id) {
        mutableStateOf(background.discountPercent.coerceIn(0, 99).toString())
    }
    var maxQtyText by remember(background.id) {
        mutableStateOf(background.maxQuantity?.toString() ?: "25")
    }
    var expiresAtText by remember(background.id) {
        mutableStateOf(
            background.expiresAtEpochMs?.let { TimeUtils.formatEpochMsk(it, "dd.MM.yyyy HH:mm") }.orEmpty()
        )
    }
    var isScheduled by remember(background.id) {
        mutableStateOf(background.publishAtEpochMs != null && background.publishAtEpochMs > 0L)
    }
    var publishAtText by remember(background.id) {
        mutableStateOf(
            background.publishAtEpochMs?.takeIf { it > 0L }?.let {
                TimeUtils.formatEpochMsk(it, "dd.MM.yyyy HH:mm")
            } ?: TimeUtils.formatEpochMsk(System.currentTimeMillis() + 3_600_000L, "dd.MM.yyyy HH:mm")
        )
    }
    var replacementMedia by remember(background.id) { mutableStateOf<EncodedBackgroundMedia?>(null) }

    val editPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.Default) {
                    ProfileBackgroundMediaHelper.encodeBackgroundMediaFromUri(context, uri)
                }
                res.onSuccess { media ->
                    replacementMedia = media
                    if (media.isAnimated) isAnimated = true
                    Toast.makeText(context, "Новый файл выбран", Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    Toast.makeText(context, err.localizedMessage ?: "Ошибка чтения файла", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    LiquidGlassDialogSurface(
        onDismissRequest = onDismiss,
        accentGlow = CyanGlow,
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.testTag("admin_shop_edit_dialog")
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
                Text(
                    text = "Редактировать фон",
                    color = TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Закрыть", tint = TextSecondary)
                }
            }

            OutlinedButton(
                onClick = {
                    editPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, tint = CyanGlow)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (replacementMedia == null) "Заменить фото / GIF (необязательно)" else "Файл заменён (${replacementMedia!!.mimeType})",
                    color = CyanGlow,
                    fontSize = 12.sp
                )
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Название") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_shop_edit_title_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AttributeToggleChip(
                    label = "Статичный",
                    selected = !isAnimated,
                    accent = CyanGlow,
                    testTag = "admin_shop_edit_static",
                    onClick = { isAnimated = false }
                )
                AttributeToggleChip(
                    label = "Анимированный",
                    selected = isAnimated,
                    accent = IndigoAura,
                    testTag = "admin_shop_edit_animated",
                    onClick = { isAnimated = !isAnimated }
                )
                AttributeToggleChip(
                    label = "Лимитный",
                    selected = isLimited,
                    accent = GoldCoin,
                    testTag = "admin_shop_edit_limited",
                    onClick = { isLimited = !isLimited }
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = priceRubText,
                    onValueChange = { priceRubText = it },
                    label = { Text("Цена ₽") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = priceCoinsText,
                    onValueChange = { priceCoinsText = it.filter { c -> c.isDigit() } },
                    label = { Text("Монеты") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = priceStarsText,
                    onValueChange = { priceStarsText = it.filter { c -> c.isDigit() } },
                    label = { Text("Звёзды ⭐") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("admin_shop_edit_stars_input")
                )
                OutlinedTextField(
                    value = discountText,
                    onValueChange = { discountText = it.filter { c -> c.isDigit() }.take(2) },
                    label = { Text("Скидка %") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("admin_shop_edit_discount_input")
                )
            }

            if (isLimited) {
                OutlinedTextField(
                    value = maxQtyText,
                    onValueChange = { maxQtyText = it.filter { c -> c.isDigit() } },
                    label = { Text("Тираж (пусто = без лимита шт.)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = expiresAtText,
                    onValueChange = { expiresAtText = it },
                    label = { Text("Действует до МСК (ДД.ММ.ГГГГ ЧЧ:ММ)") },
                    placeholder = { Text("Пусто = бессрочно") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Отложенная публикация", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Switch(
                    checked = isScheduled,
                    onCheckedChange = { isScheduled = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = VoidBlack, checkedTrackColor = CyanGlow)
                )
            }

            if (isScheduled) {
                OutlinedTextField(
                    value = publishAtText,
                    onValueChange = { publishAtText = it },
                    label = { Text("Выложить в (МСК: ДД.ММ.ГГГГ ЧЧ:ММ)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) {
                    Text("Отмена", color = TextSecondary)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        val cleanTitle = title.trim()
                        if (cleanTitle.length < 2) {
                            Toast.makeText(context, "Введите название", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        val rub = priceRubText.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                        val coins = priceCoinsText.toIntOrNull()?.coerceAtLeast(0) ?: 0
                        val stars = priceStarsText.toIntOrNull()?.coerceAtLeast(0) ?: 0
                        val discount = (discountText.toIntOrNull() ?: 0).coerceIn(0, 99)
                        if (rub <= 0.0 && coins <= 0 && stars <= 0) {
                            Toast.makeText(context, "Укажите цену в ₽, монетах и/или звёздах", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        val maxQty = if (isLimited) maxQtyText.toIntOrNull()?.takeIf { it > 0 } else null
                        val parsedExp = if (isLimited && expiresAtText.isNotBlank()) {
                            TimeUtils.parseMskDateTimeToEpochMs(expiresAtText).also {
                                if (it == null) {
                                    Toast.makeText(context, "Неверный формат даты окончания (ДД.ММ.ГГГГ ЧЧ:ММ)", Toast.LENGTH_LONG).show()
                                    return@Button
                                }
                            }
                        } else null
                        val parsedPub = if (isScheduled) {
                            TimeUtils.parseMskDateTimeToEpochMs(publishAtText).also {
                                if (it == null) {
                                    Toast.makeText(context, "Неверный формат даты публикации (ДД.ММ.ГГГГ ЧЧ:ММ)", Toast.LENGTH_LONG).show()
                                    return@Button
                                }
                            }
                        } else null

                        onSave(
                            cleanTitle,
                            replacementMedia,
                            isAnimated,
                            isLimited,
                            rub,
                            coins,
                            stars,
                            discount,
                            maxQty,
                            parsedExp,
                            parsedPub
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = VoidBlack),
                    modifier = Modifier.testTag("admin_shop_edit_save_button")
                ) {
                    Text("Сохранить", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
