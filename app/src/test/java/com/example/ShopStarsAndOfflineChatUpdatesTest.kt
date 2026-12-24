package com.example

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.BackgroundKind
import com.example.data.model.ChatMessage
import com.example.data.model.ChatMessageKind
import com.example.data.model.ChatRoom
import com.example.data.model.ChatRoomKind
import com.example.data.model.ProfileBackgroundItem
import com.example.data.model.StarsConstants
import com.example.data.model.StarsOrder
import com.example.data.model.SystemSettings
import com.example.data.model.User
import com.example.data.model.UserRole
import com.example.data.repository.GdzRepository
import com.example.ui.components.PaymentCelebrationData
import com.example.ui.components.PaymentCelebrationRole
import com.example.ui.components.PaymentCurrency
import com.example.ui.components.PaymentSuccessOverlay
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StarsPaymentCodeDialog
import com.example.ui.theme.MyApplicationTheme
import com.example.util.TimeUtils
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ShopStarsAndOfflineChatUpdatesTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun testBackgroundMultiAttributesSchedulingDiscountAndMskParsing() {
        val now = 1_800_000_000_000L
        val combinedBg = ProfileBackgroundItem(
            id = 55,
            title = "Неоновый шторм",
            kind = BackgroundKind.LIMITED,
            isAnimated = true,
            isLimited = true,
            priceRub = 200.0,
            priceCoins = 300,
            priceStars = 100,
            discountPercent = 25,
            maxQuantity = 10,
            soldCount = 2,
            publishAtEpochMs = now + 600_000L,
            isActive = true
        )

        assertTrue(combinedBg.hasAnimatedAttribute())
        assertTrue(combinedBg.hasLimitedAttribute())
        assertFalse(combinedBg.hasStaticAttribute())
        assertEquals(listOf("АНИМИРОВАННЫЙ", "ЛИМИТНЫЙ"), combinedBg.attributeLabels())

        // Scheduled pending -> NOT visible to storefront before publishAtEpochMs
        assertTrue(combinedBg.isScheduledPending(now))
        assertFalse(combinedBg.isPublishedNow(now))
        assertFalse(combinedBg.isVisibleInStorefront(now))
        assertFalse(combinedBg.isAvailableToBuy(now))

        // After publishAtEpochMs -> visible and buyable
        val afterPublish = now + 600_001L
        assertFalse(combinedBg.isScheduledPending(afterPublish))
        assertTrue(combinedBg.isPublishedNow(afterPublish))
        assertTrue(combinedBg.isVisibleInStorefront(afterPublish))
        assertTrue(combinedBg.isAvailableToBuy(afterPublish))

        // Discounts across RUB, Coins, and Stars
        assertEquals(25, combinedBg.effectiveDiscountPercent())
        assertEquals(150.0, combinedBg.effectiveRubPrice(), 0.001)
        assertEquals(225, combinedBg.effectiveCoinsPrice())
        assertEquals(75, combinedBg.effectiveStarsPrice())

        // MSK schedule parsing & roundtrip
        val parsed = TimeUtils.parseMskDateTimeToEpochMs("27.11.2026 18:30")
        assertNotNull(parsed)
        assertEquals("27.11.2026 18:30", TimeUtils.formatEpochMsk(parsed!!, "dd.MM.yyyy HH:mm"))
        assertNull(TimeUtils.parseMskDateTimeToEpochMs("not-a-date"))
    }

    @Test
    fun testPaymentSuccessOverlayRendersCoinsAndStarsCurrencies() {
        val overlayData = mutableStateOf<PaymentCelebrationData?>(
            PaymentCelebrationData(
                rubAmount = 0.0,
                role = PaymentCelebrationRole.SELF_PURCHASE,
                currency = PaymentCurrency.COINS,
                coinsAmount = 150
            )
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                PaymentSuccessOverlay(
                    data = overlayData.value,
                    onDismiss = {}
                )
            }
        }
        composeTestRule.mainClock.advanceTimeBy(1200)
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("payment_success_vortex_overlay").assertIsDisplayed()
        composeTestRule.onNodeWithTag("payment_vortex_amount_text", useUnmergedTree = true)
            .assertExists()
            .assertTextEquals("150 монет")

        overlayData.value = PaymentCelebrationData(
            rubAmount = 0.0,
            role = PaymentCelebrationRole.SELF_PURCHASE,
            currency = PaymentCurrency.STARS,
            starsAmount = 50
        )
        composeTestRule.mainClock.advanceTimeBy(1200)
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("payment_vortex_amount_text", useUnmergedTree = true)
            .assertExists()
            .assertTextEquals("⭐ 50")
    }

    @Test
    fun testStarsHelpersAndCodeDialogDisplay() {
        assertEquals(
            "https://t.me/gdzgo_stars_bot?start=pay_STAR999",
            StarsConstants.buildBotDeepLink("@gdzgo_stars_bot", "star999")
        )
        assertEquals("https://t.me/gdzgo_stars_bot", StarsConstants.buildBotDeepLink("gdzgo_stars_bot"))
        assertEquals(250, StarsConstants.coinsFromStars(50, 5.0))
        assertEquals(10, StarsConstants.starsFromCoins(50, 5.0))

        val order = StarsOrder(
            id = 44,
            payCode = "GDZ42K9",
            buyerUserId = 7,
            buyerLogin = "ivan7",
            itemKind = StarsConstants.ITEM_PREMIUM_10,
            planDays = 10,
            starsAmount = 50,
            status = "PENDING"
        )
        assertEquals("GDZai Ultra на 10 дн.", order.displayItemSummary())

        var canceled = false
        composeTestRule.setContent {
            MyApplicationTheme {
                StarsPaymentCodeDialog(
                    order = order,
                    botUsername = "gdzgo_stars_bot",
                    onDismiss = {},
                    onCancelOrder = { canceled = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("stars_payment_code_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("stars_code_text", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextEquals("GDZ42K9")
        composeTestRule.onNodeWithTag("stars_copy_code_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("stars_open_bot_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("stars_cancel_order_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(canceled)
    }

    @Test
    fun testSettingsShowsAdminBadgeAndHidesScheduledBackgroundFromStorefront() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = GdzRepository(context)
        repo.applySystemSettingsSnapshot(SystemSettings(snowEnabled = true))

        val now = System.currentTimeMillis()
        repo.seedShopBackgroundsForTest(
            listOf(
                ProfileBackgroundItem(
                    id = 201,
                    title = "Доступный сейчас",
                    kind = BackgroundKind.STATIC,
                    priceCoins = 90,
                    priceStars = 20,
                    isActive = true,
                    isOwned = false
                ),
                ProfileBackgroundItem(
                    id = 202,
                    title = "Отложенный релиз",
                    kind = BackgroundKind.LIMITED,
                    isLimited = true,
                    priceCoins = 180,
                    publishAtEpochMs = now + 3_600_000L,
                    isActive = true,
                    isOwned = false
                )
            )
        )

        val admin = User(
            id = 1,
            login = "chief_admin",
            firstName = "Админ",
            lastName = "Главный",
            schoolClass = "11-А",
            role = UserRole.ADMIN,
            isPremium = true,
            premiumCoins = 500
        )
        val student = admin.copy(
            id = 2,
            login = "ordinary_student",
            firstName = "Обычный",
            lastName = "Ученик",
            role = UserRole.STUDENT,
            isPremium = false
        )
        val activeUser = mutableStateOf(admin)

        composeTestRule.setContent {
            MyApplicationTheme {
                SettingsScreen(
                    currentUser = activeUser.value,
                    repository = repo,
                    onLogout = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_profile_role_badge").assertIsDisplayed()
        composeTestRule.onNodeWithText("Главный Администратор").assertIsDisplayed()

        composeTestRule.onNodeWithTag("settings_tab_premium").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("shop_bg_card_201").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("shop_bg_card_202").performScrollTo().assertIsDisplayed()

        // Student user sees "Ученик" role badge in status strip, and still does NOT see scheduled pending background
        activeUser.value = student
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_profile_role_badge").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Ученик").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("shop_bg_card_201").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("shop_bg_card_202").assertDoesNotExist()
    }

    @Test
    fun testSettingsStreakTimerHiddenOnOpenWhenAlreadyCompletedToday() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = GdzRepository(context)
        val today = TimeUtils.todayMskDate()

        val completedStudent = User(
            id = 33,
            login = "done33",
            firstName = "Егор",
            lastName = "Орлов",
            schoolClass = "9-Б",
            role = UserRole.STUDENT,
            todayActiveSeconds = 185,
            todayActiveDate = today,
            lastStreakDate = today
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                SettingsScreen(
                    currentUser = completedStudent,
                    repository = repo,
                    onLogout = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_status_strip").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_profile_role_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_streak_timer_pill").assertDoesNotExist()
    }

    @Test
    fun testOfflineMessengerCachesAndHandleFallbackSearch() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = GdzRepository(context)
        val selfUser = User(
            id = 50,
            login = "me_50",
            firstName = "Саша",
            schoolClass = "10-А",
            role = UserRole.STUDENT,
            chatUsername = "sasha50"
        )
        val peerUser = User(
            id = 51,
            login = "katya_login",
            firstName = "Катя",
            lastName = "Иванова",
            schoolClass = "10-А",
            role = UserRole.STUDENT,
            chatUsername = "katya_handle"
        )
        val cachedRoom = ChatRoom(
            id = 900,
            kind = ChatRoomKind.DIRECT,
            peerUserId = 51,
            peerFullName = "Катя Иванова",
            peerLogin = "katya_login",
            peerChatUsername = "katya_handle",
            lastMessagePreview = "Привет, скинешь физику?"
        )
        val cachedMsg = ChatMessage(
            id = 7001,
            roomId = 900,
            senderId = 51,
            senderName = "Катя Иванова",
            kind = ChatMessageKind.TEXT,
            textContent = "Привет, скинешь физику?"
        )

        repo.setOfflineForTest(true)
        repo.setCurrentUserForTest(selfUser)
        repo.seedMessengerCachesForTest(
            rooms = listOf(cachedRoom),
            messagesByRoom = mapOf(900 to listOf(cachedMsg)),
            cachedUsers = listOf(peerUser)
        )

        assertEquals(1, repo.getCachedChatRoomsSnapshot().size)
        assertEquals("Привет, скинешь физику?", repo.getCachedChatMessagesSnapshot(900).first().textContent)

        val handleResults = runBlocking { repo.searchMessengerUsers("@katya_h") }
        assertTrue(handleResults.any { it.id == 51 && it.chatUsername == "katya_handle" })

        repo.logout()
        assertTrue(repo.getCachedChatRoomsSnapshot().isEmpty())
        assertTrue(repo.getCachedChatMessagesSnapshot(900).isEmpty())
    }
}
