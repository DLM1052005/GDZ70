package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ReferralSummary
import com.example.data.model.StreakAndReferralEconomics
import com.example.data.model.User
import com.example.data.repository.GdzRepository
import com.example.ui.components.SevenDigitCodeInputRow
import com.example.ui.components.StreakAvatarView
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
import kotlinx.coroutines.launch

@Composable
fun PostRegistrationReferralDialog(
    repository: GdzRepository,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var enteredCode by remember { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp),
            shape = RoundedCornerShape(24.dp),
            color = DeepObsidian
        ) {
            Column(
                modifier = Modifier
                    .border(1.dp, CyanGlow.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(CyanGlow.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CardGiftcard,
                        contentDescription = "Реферальный код",
                        tint = CyanGlow,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Есть реферальный код?",
                    color = TextPrimary,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Если вас пригласил друг, введите его 7-значный код. Код можно ввести только с другого устройства.",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(16.dp))

                SevenDigitCodeInputRow(
                    onCodeChanged = {
                        enteredCode = it
                        errorText = null
                    },
                    accentColor = CyanGlow
                )

                if (errorText != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = errorText ?: "",
                        color = Color(0xFFFF6B6B),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Button(
                    onClick = {
                        if (enteredCode.length != 7) {
                            errorText = "Введите все 7 цифр реферального кода"
                            return@Button
                        }
                        isSubmitting = true
                        errorText = null
                        scope.launch {
                            val res = repository.applyReferralCode(enteredCode)
                            isSubmitting = false
                            res.onSuccess {
                                onDismiss()
                            }.onFailure { err ->
                                errorText = err.localizedMessage ?: "Не удалось применить код"
                            }
                        }
                    },
                    enabled = !isSubmitting,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyanGlow,
                        contentColor = VoidBlack
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("referral_post_reg_apply_button")
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            color = VoidBlack,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Text("Активировать код", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                TextButton(
                    onClick = onDismiss,
                    enabled = !isSubmitting,
                    modifier = Modifier.testTag("referral_post_reg_skip_button")
                ) {
                    Text("Пропустить", color = TextSecondary, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
fun ReferralInfoHelpDialog(
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = DeepObsidian,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .border(1.dp, GoldCoin.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.GroupAdd,
                        contentDescription = null,
                        tint = GoldCoin,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Как работает реферальная система",
                        color = TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Закрыть", tint = TextSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HelpRuleRow(
                        title = "20% с покупок реферала",
                        body = "Вы получаете 20% монетами от любых трат приглашённого друга (платные посты в чатах, материалы), кроме покупки Premium."
                    )
                    HelpRuleRow(
                        title = "+30 монет за Premium",
                        body = "Как только приглашённый пользователь покупает Premium (за монеты или за GRAM), вам сразу начисляются +30 монет."
                    )
                    HelpRuleRow(
                        title = "Бонус через 5 дней (+4 дня Premium)",
                        body = "Когда пройдёт 5 дней с момента активации кода: вы единоразово получаете +4 дня Premium за каждого такого реферала."
                    )
                    HelpRuleRow(
                        title = "Ежедневные монеты за серию реферала",
                        body = "Через 5 дней после регистрации реферала его серия приносит вам монеты каждый день:\n• От 3 дней серии → +1 монета/день\n• От 10 дней серии → +2 монеты/день\n• От 30 дней серии → +3 монеты/день"
                    )
                    HelpRuleRow(
                        title = "Защита от накрутки",
                        body = "Если модель, версия Android и ядро устройства совпадают с пригласившим (2 из 3 и более), реферальный код не засчитывается."
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = GoldCoin, contentColor = VoidBlack),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("referral_help_close_button")
                ) {
                    Text("Понятно", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun HelpRuleRow(title: String, body: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CardSurfaceDark)
            .border(1.dp, CardBorderSubtle, RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {
        Text(text = title, color = GoldCoin, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = body, color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
    }
}

@Composable
fun PremiumInfoHelpDialog(
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = DeepObsidian,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .border(1.dp, GoldCoin.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.WorkspacePremium,
                        contentDescription = null,
                        tint = GoldCoin,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Что даёт подписка GDZai",
                        color = TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Закрыть", tint = TextSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HelpRuleRow(
                        title = "Доступ к ответам с пометкой Premium",
                        body = "Все закрытые материалы, решения и ответы с меткой ⭐ Premium открываются сразу без траты монет."
                    )
                    HelpRuleRow(
                        title = "Цветной ник (градиент)",
                        body = "Вы сможете настроить красивый двухцветный градиент ника, который будет виден в профиле, рейтингах и чатах."
                    )
                    HelpRuleRow(
                        title = "+3 монеты каждый день (3+ мин. в приложении)",
                        body = "Находитеcь в приложении от 3 минут в сутки и забирайте ежедневный бонус +3 монеты во вкладке «Магазин»."
                    )
                    HelpRuleRow(
                        title = "Приоритетный ответ в жалобах",
                        body = "Ваши обращения и жалобы в поддержку всегда закрепляются в самом верху списка администраторов с красной пометкой «!»."
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = GoldCoin, contentColor = VoidBlack),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("premium_help_close_button")
                ) {
                    Text("Понятно", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun MyReferralsDialog(
    repository: GdzRepository,
    initialSummary: ReferralSummary?,
    onDismiss: () -> Unit
) {
    var summary by remember { mutableStateOf(initialSummary) }
    var isLoading by remember { mutableStateOf(true) }
    var errorText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        isLoading = true
        val res = repository.refreshReferralSummary()
        res.onSuccess {
            summary = it
            errorText = null
        }.onFailure {
            errorText = it.localizedMessage ?: "Не удалось загрузить список рефералов"
        }
        isLoading = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(24.dp),
            color = DeepObsidian
        ) {
            Column(
                modifier = Modifier
                    .border(1.dp, IndigoAura.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Мои рефералы",
                        color = TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("my_referrals_close_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Закрыть", tint = TextSecondary)
                    }
                }

                val currentSummary = summary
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
                            Text("В день с рефералов", color = TextSecondary, fontSize = 11.sp)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "+${currentSummary?.totalDailyCoinsFromReferrals ?: 0} монет",
                                color = GoldCoin,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold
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
                            Text("Заработано всего", color = TextSecondary, fontSize = 11.sp)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${currentSummary?.totalAllTimeEarnedCoins ?: 0} монет",
                                color = CyanGlow,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (isLoading && currentSummary == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = CyanGlow)
                    }
                } else if (errorText != null && (currentSummary?.referrals?.isEmpty() != false)) {
                    Text(
                        text = errorText ?: "",
                        color = Color(0xFFFF6B6B),
                        fontSize = 13.sp,
                        modifier = Modifier.padding(vertical = 20.dp)
                    )
                } else if (currentSummary == null || currentSummary.referrals.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(CardSurfaceDark)
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Пока нет приглашённых друзей. Поделитесь своим 7-значным кодом из настроек!",
                            color = TextSecondary,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        currentSummary.referrals.forEach { entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(CardSurfaceDark)
                                    .border(1.dp, CardBorderSubtle, RoundedCornerShape(14.dp))
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StreakAvatarView(
                                    avatarBase64 = entry.avatarBase64,
                                    avatarAccent = entry.avatarAccent,
                                    streakDays = entry.streakDays,
                                    darkenForStreak = true,
                                    size = 44.dp,
                                    testTag = "referral_avatar_${entry.userId}"
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.fullName.ifBlank { entry.login },
                                        color = TextPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "@${entry.login} • Серия: ${entry.streakDays} дн.",
                                        color = TextSecondary,
                                        fontSize = 11.sp
                                    )
                                    val waitLabel = if (entry.isFiveDaysPassed) {
                                        if (entry.dailyStreakRateCoins > 0) {
                                            "Приносит +${entry.dailyStreakRateCoins} монет/день"
                                        } else {
                                            "5 дн. прошли • нужна серия от 3 дн."
                                        }
                                    } else {
                                        "Доступ к ежедневным бонусам откроется через 5 дн."
                                    }
                                    Text(
                                        text = waitLabel,
                                        color = if (entry.dailyStreakRateCoins > 0) Color(0xFF34D399) else TextSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "+${entry.earnedFromUserCoins}",
                                        color = GoldCoin,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "монет",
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
fun AvatarStreakDialog(
    user: User,
    todayActiveSeconds: Int,
    onReplayMilestone: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val requiredSec = StreakAndReferralEconomics.REQUIRED_DAILY_ACTIVE_SECONDS
    val remainingSec = (requiredSec - todayActiveSeconds).coerceAtLeast(0)
    val streakDailyBonus = StreakAndReferralEconomics.dailyStreakCoinsForUser(user.streakDays)
    val todayCompleted = user.lastStreakDate == TimeUtils.todayMskDate() || remainingSec == 0

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp),
            shape = RoundedCornerShape(24.dp),
            color = DeepObsidian
        ) {
            Column(
                modifier = Modifier
                    .border(1.dp, GoldCoin.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StreakAvatarView(
                        avatarBase64 = user.avatarBase64,
                        avatarAccent = user.avatarAccent,
                        role = user.role,
                        streakDays = user.streakDays,
                        darkenForStreak = true,
                        size = 52.dp,
                        testTag = "avatar_streak_dialog_avatar"
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Серия активности",
                            color = TextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Текущая серия: ${user.streakDays} дн.",
                            color = Color(0xFFFFF59D),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("avatar_streak_close_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Закрыть", tint = TextSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(CardSurfaceDark)
                        .border(
                            1.dp,
                            if (todayCompleted) Color(0xFF34D399).copy(alpha = 0.6f) else CyanGlow.copy(alpha = 0.45f),
                            RoundedCornerShape(14.dp)
                        )
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (todayCompleted) Icons.Default.VerifiedUser else Icons.Default.Timer,
                        contentDescription = null,
                        tint = if (todayCompleted) Color(0xFF34D399) else CyanGlow,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (todayCompleted) {
                                "Сегодняшние 3 минуты выполнены!"
                            } else {
                                "До зачёта дня: ${TimeUtils.formatCountdownMmSs(remainingSec)}"
                            },
                            color = if (todayCompleted) Color(0xFF34D399) else CyanGlow,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Чтобы не сбить серию и открыть ежедневные монеты, находитесь в приложении не менее 3 минут каждый день.",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            lineHeight = 16.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(CardSurfaceDark)
                        .border(1.dp, CardBorderSubtle, RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Бонусы серии",
                        color = GoldCoin,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "• После 15 дней серии → +1 монета каждый день",
                        color = if (user.streakDays > 15) Color(0xFF34D399) else TextSecondary,
                        fontSize = 12.sp
                    )
                    Text(
                        text = "• После 40 дней серии → +2 монеты каждый день",
                        color = if (user.streakDays > 40) Color(0xFF34D399) else TextSecondary,
                        fontSize = 12.sp
                    )
                    if (streakDailyBonus > 0) {
                        Text(
                            text = "Сейчас ваш бонус за серию: +$streakDailyBonus монет/день",
                            color = Color(0xFFFFF59D),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Открытые анимации юбилеев",
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))

                val boundedMilestones = remember(user.unlockedMilestones) {
                    StreakAndReferralEconomics.boundMilestones(user.unlockedMilestones).sorted()
                }
                if (boundedMilestones.isEmpty()) {
                    Text(
                        text = "Юбилейные анимации открываются на 3, 67 день и каждые 10 дней (10, 20, 30...).",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(boundedMilestones, key = { it }) { day ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(CardSurfaceDark)
                                    .border(1.dp, GoldCoin.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                    .clickable {
                                        onDismiss()
                                        onReplayMilestone(day)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag("replay_milestone_$day"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Bolt,
                                    contentDescription = null,
                                    tint = Color(0xFFFFF59D),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = when (day) {
                                        67 -> "67 дней — Анимация «6–7»"
                                        3 -> "3 дня — Первая искра серии"
                                        else -> "$day дней — Удар молнии"
                                    },
                                    color = TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Посмотреть анимацию",
                                    tint = GoldCoin,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
