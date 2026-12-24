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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.User
import com.example.data.model.UserRole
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
import com.example.ui.theme.resolveAvatarAccentColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

fun isSecurityCodeSlotValidChar(slotIndex: Int, ch: Char): Boolean {
    val upper = ch.uppercaseChar()
    return when (slotIndex) {
        0, 1, 4 -> upper in 'A'..'Z'
        2, 3 -> upper in '0'..'9'
        else -> false
    }
}

fun buildSecurityCodePattern(slots: List<String>): String {
    return (0 until 5).joinToString("") { idx ->
        val raw = slots.getOrNull(idx)?.trim()?.uppercase().orEmpty()
        if (raw.length == 1 && isSecurityCodeSlotValidChar(idx, raw[0])) raw else "_"
    }
}

@Composable
fun AdminSecurityCodeScreen(
    currentUser: User,
    repository: GdzRepository,
    onBackToMenu: () -> Unit
) {
    if (!currentUser.canViewSecurityCode()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Нет прав для просмотра и поиска по коду", color = TextSecondary, fontSize = 14.sp)
        }
        return
    }

    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val slots = remember { mutableStateListOf("", "", "", "", "") }
    val focusRequesters = remember { List(5) { FocusRequester() } }
    var focusedSlot by remember { mutableStateOf(-1) }
    var validationHint by remember { mutableStateOf<String?>(null) }

    var isSearching by remember { mutableStateOf(false) }
    var hasSearched by remember { mutableStateOf(false) }
    var matchedUsers by remember { mutableStateOf<List<User>>(emptyList()) }
    var selectedUserForAudit by remember { mutableStateOf<User?>(null) }

    val pattern = buildSecurityCodePattern(slots)
    val hasAnySymbol = pattern.any { it != '_' }

    fun executeSearch(targetPattern: String) {
        if (targetPattern.none { it != '_' }) {
            hasSearched = false
            matchedUsers = emptyList()
            return
        }
        scope.launch {
            isSearching = true
            matchedUsers = repository.searchUsersBySecurityCode(currentUser, targetPattern)
            hasSearched = true
            isSearching = false
        }
    }

    LaunchedEffect(pattern) {
        if (!hasAnySymbol) {
            hasSearched = false
            matchedUsers = emptyList()
            return@LaunchedEffect
        }
        delay(220)
        executeSearch(pattern)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBackToMenu,
                modifier = Modifier.testTag("admin_code_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Назад в админку",
                    tint = CyanGlow
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Поиск по коду",
                    color = TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Введите 5 символов или только видимые фрагменты с фото",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        LiquidGlassCard(
            shape = RoundedCornerShape(20.dp),
            glowAccentColor = GoldCoin,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.QrCode2,
                        contentDescription = null,
                        tint = GoldCoin,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Формат: Буква • Буква • Цифра • Цифра • Буква",
                        color = TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 5 Telegram-style mini code boxes with independent partial editing
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    (0 until 5).forEach { index ->
                        val isDigitSlot = index == 2 || index == 3
                        val slotAccent = if (isDigitSlot) GoldCoin else CyanGlow
                        val value = slots[index]
                        val isFocused = focusedSlot == index
                        val borderColor = when {
                            isFocused -> slotAccent
                            value.isNotEmpty() -> slotAccent.copy(alpha = 0.7f)
                            else -> CardBorderSubtle
                        }

                        if (index == 2 || index == 4) {
                            Text(
                                text = "–",
                                color = TextSecondary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        } else if (index == 1 || index == 3) {
                            Spacer(modifier = Modifier.width(6.dp))
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 48.dp, height = 60.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (value.isNotEmpty()) DeepObsidian else CardSurfaceDark
                                    )
                                    .border(
                                        width = if (isFocused) 2.dp else 1.2.dp,
                                        color = borderColor,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable {
                                        focusRequesters[index].requestFocus()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (value.isEmpty()) {
                                    Text(
                                        text = if (isDigitSlot) "0" else "A",
                                        color = TextSecondary.copy(alpha = 0.28f),
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }

                                BasicTextField(
                                    value = value,
                                    onValueChange = { incoming ->
                                        if (incoming.isEmpty()) {
                                            slots[index] = ""
                                            validationHint = null
                                            return@BasicTextField
                                        }

                                        val filtered = incoming.uppercase()
                                        // Support full code paste starting from slot `index`
                                        if (filtered.length > 1 && filtered.length <= 5 && incoming != value) {
                                            val cleanChars = filtered.filter { it in 'A'..'Z' || it in '0'..'9' }
                                            if (cleanChars.length >= 2 && cleanChars.length <= 5 && index == 0) {
                                                var allValid = true
                                                for (pos in cleanChars.indices) {
                                                    if (!isSecurityCodeSlotValidChar(pos, cleanChars[pos])) {
                                                        allValid = false
                                                        break
                                                    }
                                                }
                                                if (allValid) {
                                                    for (pos in cleanChars.indices) {
                                                        slots[pos] = cleanChars[pos].toString()
                                                    }
                                                    validationHint = null
                                                    if (cleanChars.length < 5) {
                                                        focusRequesters[cleanChars.length].requestFocus()
                                                    } else {
                                                        focusManager.clearFocus()
                                                    }
                                                    return@BasicTextField
                                                }
                                            }
                                        }

                                        // Extract newly entered char (when typing over an already filled box)
                                        val candidateChar = if (value.isNotEmpty() && filtered.length >= 2) {
                                            filtered.replaceFirst(value, "").lastOrNull() ?: filtered.last()
                                        } else {
                                            filtered.last()
                                        }

                                        if (isSecurityCodeSlotValidChar(index, candidateChar)) {
                                            slots[index] = candidateChar.toString()
                                            validationHint = null
                                            if (index < 4) {
                                                focusRequesters[index + 1].requestFocus()
                                            } else {
                                                focusManager.clearFocus()
                                            }
                                        } else {
                                            validationHint = if (isDigitSlot) {
                                                "Ячейка ${index + 1}: введите цифру от 0 до 9"
                                            } else {
                                                "Ячейка ${index + 1}: введите английскую букву A–Z"
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    cursorBrush = SolidColor(slotAccent),
                                    textStyle = TextStyle(
                                        color = slotAccent,
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                        textAlign = TextAlign.Center
                                    ),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = if (isDigitSlot) KeyboardType.Number else KeyboardType.Ascii,
                                        capitalization = KeyboardCapitalization.Characters,
                                        autoCorrectEnabled = false,
                                        imeAction = if (index == 4) ImeAction.Search else ImeAction.Next
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onNext = {
                                            if (index < 4) focusRequesters[index + 1].requestFocus()
                                        },
                                        onSearch = {
                                            focusManager.clearFocus()
                                            executeSearch(pattern)
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(focusRequesters[index])
                                        .onFocusChanged { state ->
                                            if (state.isFocused) {
                                                focusedSlot = index
                                            } else if (focusedSlot == index) {
                                                focusedSlot = -1
                                            }
                                        }
                                        .onPreviewKeyEvent { keyEvent ->
                                            if (keyEvent.type == KeyEventType.KeyDown && keyEvent.key == Key.Backspace) {
                                                if (slots[index].isEmpty() && index > 0) {
                                                    slots[index - 1] = ""
                                                    focusRequesters[index - 1].requestFocus()
                                                    true
                                                } else {
                                                    false
                                                }
                                            } else {
                                                false
                                            }
                                        }
                                        .testTag("security_code_slot_$index")
                                )
                            }

                            Text(
                                text = if (isDigitSlot) "Цифра" else "Буква",
                                color = if (isFocused) slotAccent else TextSecondary,
                                fontSize = 10.sp
                            )
                        }
                    }
                }

                if (validationHint != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = validationHint ?: "",
                        color = GoldCoin,
                        fontSize = 11.sp
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(CardSurfaceDark)
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "Шаблон: ${pattern.toCharArray().joinToString(" ")}",
                            color = if (hasAnySymbol) CyanGlow else TextSecondary,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    if (hasAnySymbol) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(CardSurfaceDark)
                                .clickable {
                                    for (i in 0 until 5) slots[i] = ""
                                    validationHint = null
                                    hasSearched = false
                                    matchedUsers = emptyList()
                                    focusRequesters[0].requestFocus()
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("security_code_clear_button")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Backspace,
                                    contentDescription = "Очистить код",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Сброс", color = TextSecondary, fontSize = 12.sp)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Button(
                    onClick = {
                        focusManager.clearFocus()
                        executeSearch(pattern)
                    },
                    enabled = hasAnySymbol && !isSearching,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyanGlow,
                        contentColor = VoidBlack
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("security_code_search_button")
                ) {
                    Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Найти пользователя", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (!hasAnySymbol) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CardSurfaceDark.copy(alpha = 0.6f))
                    .padding(18.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Нажмите на любую из 5 ячеек, чтобы ввести известный символ. Пустые ячейки считаются неизвестными и подходят под любой символ на этой позиции.",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    textAlign = TextAlign.Center
                )
            }
        } else if (isSearching) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = CyanGlow)
            }
        } else if (hasSearched && matchedUsers.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Close, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(40.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Совпадений по шаблону «$pattern» не найдено",
                        color = TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Проверьте правильность позиций букв и цифр",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }
            }
        } else if (matchedUsers.isNotEmpty()) {
            Text(
                text = "Найдено пользователей: ${matchedUsers.size}",
                color = CyanGlow,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(matchedUsers, key = { it.id }) { matched ->
                    SecurityCodeMatchedUserCard(
                        user = matched,
                        pattern = pattern,
                        onClick = { selectedUserForAudit = matched }
                    )
                }
                item {
                    Spacer(modifier = Modifier.height(80.dp))
                }
            }
        }
    }

    if (selectedUserForAudit != null) {
        UserAuditDetailDialog(
            targetUser = selectedUserForAudit!!,
            currentUser = currentUser,
            repository = repository,
            onDismiss = { selectedUserForAudit = null },
            onUserDataChanged = { updated ->
                selectedUserForAudit = updated
                matchedUsers = matchedUsers.map { if (it.id == updated.id) updated else it }
            }
        )
    }
}

@Composable
private fun SecurityCodeMatchedUserCard(
    user: User,
    pattern: String,
    onClick: () -> Unit
) {
    val accent = resolveAvatarAccentColor(user.avatarAccent)
    val highlightedCode = buildAnnotatedString {
        user.securityCode.forEachIndexed { idx, ch ->
            val matchedPos = pattern.getOrNull(idx) == ch
            withStyle(
                SpanStyle(
                    color = if (matchedPos) GoldCoin else TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            ) {
                append(ch)
            }
        }
    }

    LiquidGlassCard(
        shape = RoundedCornerShape(16.dp),
        onClick = onClick,
        glowAccentColor = accent,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when {
                        user.isAdmin -> Icons.Default.Shield
                        user.isModerator -> Icons.Default.Star
                        else -> Icons.Default.Person
                    },
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = user.fullName.ifBlank { user.login },
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "@${user.login} • ${user.schoolClass} • ${
                        when (user.role) {
                            UserRole.ADMIN -> "Админ"
                            UserRole.MODERATOR -> "Модератор"
                            UserRole.STUDENT -> "Ученик"
                        }
                    }",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(CardSurfaceDark)
                    .border(1.dp, IndigoAura.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = highlightedCode,
                    fontSize = 15.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.5.sp
                )
            }
        }
    }
}
