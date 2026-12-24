package com.example

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.AiChatManager
import com.example.data.model.ChatMessage
import com.example.data.model.ChatMessageKind
import com.example.data.model.ChatPaymentRequest
import com.example.data.model.ChatRoom
import com.example.data.model.ChatRoomKind
import com.example.data.model.CryptoOrder
import com.example.data.model.DeviceFingerprint
import com.example.data.model.PremiumPricingCalculator
import com.example.data.model.StreakAndReferralEconomics
import com.example.data.model.SystemSettings
import com.example.data.model.TonAddressUtils
import com.example.data.model.TonConstants
import com.example.data.model.TonTransactionItem
import com.example.data.model.User
import com.example.data.model.UserRole
import com.example.data.network.TonGramService
import com.example.data.repository.GdzRepository
import com.example.ui.components.ColoredNicknameText
import com.example.ui.components.PaymentCelebrationData
import com.example.ui.components.PaymentCelebrationRole
import com.example.ui.components.PaymentSuccessOverlay
import com.example.ui.components.SevenDigitCodeBoxesRow
import com.example.ui.components.StreakAvatarView
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onRoot
import com.example.data.model.UserOnlineSession
import com.example.data.model.UserPermissions
import com.example.ui.screens.AdminHubScreen
import com.example.ui.screens.AdminLipAccountsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.AvatarStreakDialog
import com.example.ui.screens.PostRegistrationReferralDialog
import com.example.ui.screens.PremiumStoreDialog
import com.example.ui.screens.ReferralInfoHelpDialog
import com.example.ui.screens.UserAuditDetailDialog
import com.example.ui.theme.MyApplicationTheme
import com.example.util.DeviceFingerprintHelper
import com.example.util.GeoAndWifiHelper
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
class TonReferralAndStreakTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `ton address canonical normalization matches bounceable non-bounceable and raw formats`() {
        val raw = TonAddressUtils.normalizeToRaw(TonConstants.ADMIN_WALLET_ADDRESS)
        assertTrue("Expected raw address starting with 0:", raw.startsWith("0:"))
        assertEquals(66, raw.length) // "0:" + 64 hex chars

        val bounceable = "E" + TonConstants.ADMIN_WALLET_ADDRESS.drop(1)
        assertTrue(TonAddressUtils.isSameAddress(TonConstants.ADMIN_WALLET_ADDRESS, raw))
        assertFalse(TonAddressUtils.isSameAddress(TonConstants.ADMIN_WALLET_ADDRESS, TonConstants.SANDBOX_WALLET_ADDRESS))
        assertEquals(raw, TonAddressUtils.normalizeToRaw(raw.uppercase()))
        assertFalse(TonAddressUtils.isSameAddress("", bounceable))
    }

    @Test
    fun `native ton transfer deep links omit jetton param and live rate parsers work`() {
        val uri = TonGramService.buildTonTransferUri(
            walletAddress = TonConstants.ADMIN_WALLET_ADDRESS,
            amountNano = 500_000_000L,
            memoTag = "GDZ7-123456",
            scheme = "tonkeeper"
        )
        assertTrue(uri.startsWith("tonkeeper://transfer/"))
        assertFalse("Native GRAM (TON) transfer URI must NOT force PoW jetton!", uri.contains("jetton="))
        assertTrue(uri.contains("amount=500000000"))
        assertTrue(uri.contains("text=GDZ7-123456"))

        val fallback = TonGramService.buildTonkeeperFallbackUrl(
            walletAddress = TonConstants.ADMIN_WALLET_ADDRESS,
            amountNano = 500_000_000L,
            memoTag = "GDZ7-123456"
        )
        assertFalse(fallback.contains("jetton="))

        val tonApiRateJson = """{"rates":{"TON":{"prices":{"RUB":362.45,"USD":3.85}}}}"""
        assertEquals(362.45, TonGramService.parseTonApiRatesJson(tonApiRateJson)!!, 0.001)

        val coinGeckoJson = """{"the-open-network":{"rub":358.9,"usd":3.81}}"""
        assertEquals(358.9, TonGramService.parseCoinGeckoTonRubJson(coinGeckoJson)!!, 0.001)
    }

    @Test
    fun `linked rub gram pricing and discounts compute accurately`() {
        val rate = 2.0 // 1 GRAM = 2 RUB
        assertEquals(100.0, PremiumPricingCalculator.gramFromRub(200.0, rate), 0.001)
        assertEquals(200.0, PremiumPricingCalculator.rubFromGram(100.0, rate), 0.001)
        assertEquals(150.0, PremiumPricingCalculator.applyDiscount(200.0, 25), 0.001)

        val settings = SystemSettings(
            premium30dRub = 200.0,
            premium30dGram = 100.0,
            premium10dRub = 100.0,
            premium10dGram = 50.0,
            premiumDiscountPercent = 20,
            gramRubRate = 2.0
        )
        assertEquals(80.0, settings.effective30dGram(), 0.001)
        assertEquals(40.0, settings.effective10dGram(), 0.001)
        assertEquals(160.0, settings.effective30dRub(), 0.001)
        assertEquals(80.0, settings.effective10dRub(), 0.001)

        // Micro test sums (0.00001 RUB)
        assertEquals("0.00001", PremiumPricingCalculator.formatRub(0.00001))
        val microGram = PremiumPricingCalculator.gramFromRub(0.00001, 2.0) // 0.000005 GRAM
        assertEquals("0.000005", PremiumPricingCalculator.formatGram(microGram))
        assertEquals(5000L, PremiumPricingCalculator.gramToNano(microGram))
        assertEquals(listOf(3, 10, 20, 30, 40, 50, 60, 67), StreakAndReferralEconomics.milestonesUpTo(67))
    }

    @Test
    fun `native TonTransfer parsers, no-Memo matchers, and sandbox event pipeline work accurately`() {
        val targetRaw = TonAddressUtils.normalizeToRaw(TonConstants.ADMIN_WALLET_ADDRESS)
        val senderRaw = "0:aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"

        val tonApiJson = """
            {
              "events": [
                {
                  "event_id": "evt_ok_123",
                  "timestamp": 1750000500,
                  "in_progress": false,
                  "actions": [
                    {
                      "type": "TonTransfer",
                      "status": "ok",
                      "TonTransfer": {
                        "sender": { "address": "$senderRaw" },
                        "recipient": { "address": "$targetRaw" },
                        "amount": 500000000,
                        "comment": "GDZ12-345678"
                      }
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val parsedApi = TonGramService.parseTonApiEventsJson(tonApiJson, TonConstants.ADMIN_WALLET_ADDRESS)
        assertEquals(1, parsedApi.size)
        assertEquals("evt_ok_123", parsedApi[0].txHash)
        assertEquals("GDZ12-345678", parsedApi[0].comment)
        assertEquals(500_000_000L, parsedApi[0].amountNano)
        assertTrue(parsedApi[0].isConfirmedOk)

        val toncenterJson = """
            {
              "transactions": [
                {
                  "hash": "tc_hash_999",
                  "now": 1750000600,
                  "description": { "aborted": false },
                  "in_msg": {
                    "source": "0:bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb",
                    "destination": "$targetRaw",
                    "value": "250000000",
                    "message_content": { "decoded": { "comment": "GDZ12-777888" } }
                  }
                }
              ]
            }
        """.trimIndent()

        val parsedTc = TonGramService.parseToncenterNativeTransactionsJson(toncenterJson, TonConstants.ADMIN_WALLET_ADDRESS)
        assertEquals(1, parsedTc.size)
        assertEquals("tc_hash_999", parsedTc[0].txHash)
        assertEquals("GDZ12-777888", parsedTc[0].comment)

        val validOrder = CryptoOrder(
            id = 1,
            buyerUserId = 12,
            planDays = 30,
            walletAddress = TonConstants.ADMIN_WALLET_ADDRESS,
            amountGramNano = 500_000_000L,
            memoTag = "GDZ12-345678",
            createdAtEpochMs = 1750000400_000L
        )
        assertNotNull(TonGramService.findMatchingTransactionForOrder(validOrder, parsedApi))

        // Reject wrong memo with slightly different amount (not exact no-Memo match)
        assertNull(
            TonGramService.findMatchingTransactionForOrder(
                validOrder.copy(memoTag = "GDZ12-WRONG"),
                parsedApi
            )
        )
        // Reject aborted transfer
        val abortedList = listOf(parsedApi[0].copy(isConfirmedOk = false))
        assertNull(TonGramService.findMatchingTransactionForOrder(validOrder, abortedList))
        // Reject stale transaction created before order
        val staleList = listOf(parsedApi[0].copy(timestampSec = 1749000000L))
        assertNull(TonGramService.findMatchingTransactionForOrder(validOrder, staleList))

        // No-Memo Option A: exact unique micro-amount without comment (e.g. from bridge/exchange)
        val noMemoExactTx = TonTransactionItem(
            txHash = "bridge_tx_exact",
            senderAddress = "0:cccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccc",
            recipientAddress = targetRaw,
            amountNano = 500_000_017L,
            timestampSec = 1750000550L,
            comment = "",
            isConfirmedOk = true,
            isIncoming = true
        )
        val noMemoOrder = validOrder.copy(amountGramNano = 500_000_017L)
        assertNotNull(TonGramService.findMatchingTransactionForOrder(noMemoOrder, listOf(noMemoExactTx)))

        // No-Memo Option B: user-supplied sender wallet (even with 0.2% bridge fee deduction)
        val bridgeAfterFeeTx = noMemoExactTx.copy(amountNano = 499_500_000L)
        assertNotNull(
            TonGramService.findMatchingTransactionForOrder(
                noMemoOrder.copy(expectedSenderAddress = noMemoExactTx.senderAddress),
                listOf(bridgeAfterFeeTx)
            )
        )

        // No-Memo Option C: user-supplied transaction hash
        assertNotNull(
            TonGramService.findMatchingTransactionForOrder(
                noMemoOrder.copy(userTxHash = "bridge_tx_exact"),
                listOf(bridgeAfterFeeTx)
            )
        )

        // End-to-end Admin Sandbox JSON round-trip using exact same TonAPI v2 parser
        val sbxJson = TonGramService.buildSandboxTonApiEventJson(
            eventId = "sbx_evt_42",
            recipientWallet = TonConstants.SANDBOX_WALLET_ADDRESS,
            senderWallet = TonConstants.SANDBOX_DEFAULT_SENDER,
            amountNano = 10_000L,
            comment = "SBX1-999111",
            isConfirmedOk = true,
            timestampSec = 1750000600L
        )
        val sbxParsed = TonGramService.parseTonApiEventsJson(sbxJson, TonConstants.SANDBOX_WALLET_ADDRESS)
        assertEquals(1, sbxParsed.size)
        val sbxOrder = CryptoOrder(
            id = 99,
            buyerUserId = 1,
            planDays = 10,
            walletAddress = TonConstants.SANDBOX_WALLET_ADDRESS,
            amountGramNano = 10_000L,
            memoTag = "SBX1-999111",
            isSandbox = true,
            createdAtEpochMs = 1750000400_000L
        )
        assertNotNull(TonGramService.findMatchingTransactionForOrder(sbxOrder, sbxParsed))
    }

    @Test
    fun `device fingerprint 2 of 3 anti-fraud detection works accurately`() {
        val inviter = DeviceFingerprint(
            model = "Samsung SM-S918B",
            osVersion = "Android 14 (SDK 34)",
            kernelVersion = "5.15.104-android13"
        )
        val samePhoneReset = DeviceFingerprint(
            model = "samsung sm-s918b",
            osVersion = "Android 14 (SDK 34)",
            kernelVersion = "5.15.999-other"
        )
        val sameKernelAndOs = DeviceFingerprint(
            model = "Pixel 8",
            osVersion = "Android 14 (SDK 34)",
            kernelVersion = "5.15.104-android13"
        )
        val genuinelyDifferentFriend = DeviceFingerprint(
            model = "Xiaomi 14",
            osVersion = "Android 14 (SDK 34)",
            kernelVersion = "6.1.57-android14"
        )

        assertTrue(samePhoneReset.isSuspiciousDuplicateOf(inviter))
        assertTrue(sameKernelAndOs.isSuspiciousDuplicateOf(inviter))
        assertFalse(genuinelyDifferentFriend.isSuspiciousDuplicateOf(inviter))
    }

    @Test
    fun `streak economics referral percentages and milestone triggers match specification`() {
        assertEquals(0, StreakAndReferralEconomics.dailyStreakCoinsForUser(15))
        assertEquals(1, StreakAndReferralEconomics.dailyStreakCoinsForUser(16))
        assertEquals(1, StreakAndReferralEconomics.dailyStreakCoinsForUser(40))
        assertEquals(2, StreakAndReferralEconomics.dailyStreakCoinsForUser(41))

        assertEquals(0, StreakAndReferralEconomics.inviterDailyCoinsForReferral(15, fiveDaysElapsed = false))
        assertEquals(0, StreakAndReferralEconomics.inviterDailyCoinsForReferral(2, fiveDaysElapsed = true))
        assertEquals(1, StreakAndReferralEconomics.inviterDailyCoinsForReferral(3, fiveDaysElapsed = true))
        assertEquals(2, StreakAndReferralEconomics.inviterDailyCoinsForReferral(10, fiveDaysElapsed = true))
        assertEquals(3, StreakAndReferralEconomics.inviterDailyCoinsForReferral(30, fiveDaysElapsed = true))

        // Accumulating 20% from 1-coin purchases: first 4 purchases give 0 coins (+20 rem each), 5th pays +1 coin
        var rem = 0
        var total = 0
        repeat(5) {
            val (payout, nextRem) = StreakAndReferralEconomics.computeCommissionAndRemainder(1, rem)
            total += payout
            rem = nextRem
        }
        assertEquals(1, total)
        assertEquals(0, rem)

        // Milestones at multiples of 10 and day 67
        assertTrue(StreakAndReferralEconomics.isMilestoneDay(10))
        assertTrue(StreakAndReferralEconomics.isMilestoneDay(20))
        assertTrue(StreakAndReferralEconomics.isMilestoneDay(67))
        assertFalse(StreakAndReferralEconomics.isMilestoneDay(15))
        assertFalse(StreakAndReferralEconomics.isMilestoneDay(0))

        // Timed premium check
        val now = 1_700_000_000_000L
        assertTrue(User(isPremium = true, premiumUntilEpochMs = null).hasActivePremium(now))
        assertTrue(User(isPremium = true, premiumUntilEpochMs = now + 10_000L).hasActivePremium(now))
        assertFalse(User(isPremium = true, premiumUntilEpochMs = now - 10_000L).hasActivePremium(now))
    }

    @Test
    fun `compose ui components render referral boxes, streak avatar, and gradient nickname`() {
        val user = User(
            id = 42,
            login = "tester",
            firstName = "Алексей",
            lastName = "Тестов",
            isPremium = true,
            premiumCoins = 250,
            streakDays = 67,
            unlockedMilestones = listOf(10, 20, 67),
            referralCode = "4829103",
            nickColor1 = "#22D3EE",
            nickColor2 = "#FACC15"
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                androidx.compose.foundation.layout.Column {
                    SevenDigitCodeBoxesRow(code = user.referralCode)
                    StreakAvatarView(
                        avatarBase64 = "",
                        avatarAccent = "cyan",
                        streakDays = user.streakDays,
                        darkenForStreak = true
                    )
                    ColoredNicknameText(
                        text = user.firstName,
                        isPremium = true,
                        nickColor1 = user.nickColor1,
                        nickColor2 = user.nickColor2
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("referral_code_boxes_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("streak_avatar_view").assertIsDisplayed()
        composeTestRule.onNodeWithText("Алексей").assertIsDisplayed()
    }

    @Test
    fun `referral, streak, and premium store dialogs render required controls`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = GdzRepository(context)
        val user = User(
            id = 42,
            login = "tester",
            firstName = "Алексей",
            lastName = "Тестов",
            isPremium = true,
            premiumCoins = 250,
            streakDays = 67,
            unlockedMilestones = listOf(10, 20, 67),
            referralCode = "4829103",
            nickColor1 = "#22D3EE",
            nickColor2 = "#FACC15"
        )
        var activeDialog by androidx.compose.runtime.mutableStateOf("help")

        var activeUser by androidx.compose.runtime.mutableStateOf(user)
        var settingsState by androidx.compose.runtime.mutableStateOf(SystemSettings())
        var storeInitialOrder by androidx.compose.runtime.mutableStateOf<CryptoOrder?>(null)

        composeTestRule.setContent {
            MyApplicationTheme {
                when (activeDialog) {
                    "help" -> ReferralInfoHelpDialog(onDismiss = {})
                    "streak" -> AvatarStreakDialog(
                        user = activeUser,
                        todayActiveSeconds = 95,
                        onReplayMilestone = {},
                        onDismiss = {}
                    )
                    "post_reg" -> PostRegistrationReferralDialog(repository = repo, onDismiss = {})
                    "store" -> PremiumStoreDialog(
                        currentUser = activeUser,
                        systemSettings = settingsState,
                        repository = repo,
                        initialOrder = storeInitialOrder,
                        onDismiss = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("referral_help_close_button").assertIsDisplayed()

        composeTestRule.runOnUiThread { activeDialog = "streak" }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("avatar_streak_dialog_avatar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("replay_milestone_10").assertExists()

        composeTestRule.runOnUiThread { activeDialog = "post_reg" }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("referral_post_reg_apply_button").assertIsDisplayed()

        composeTestRule.runOnUiThread { activeDialog = "store" }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("buy_premium_with_coins_button").assertIsDisplayed()
        composeTestRule.onNodeWithText("Оплата через криптовалюту (GRAM)").performScrollTo().assertIsDisplayed()
        composeTestRule.runOnUiThread {
            settingsState = SystemSettings(paymentSandboxEnabled = true)
        }
        composeTestRule.waitForIdle()
        // Sandbox checkbox must NOT be visible to regular students even when enabled globally
        composeTestRule.onNodeWithTag("sandbox_test_mode_checkbox").assertDoesNotExist()

        composeTestRule.runOnUiThread {
            activeUser = user.copy(role = UserRole.ADMIN)
            settingsState = SystemSettings(paymentSandboxEnabled = false)
        }
        composeTestRule.waitForIdle()
        // Sandbox checkbox must NOT be visible to admin when disabled in Special Actions
        composeTestRule.onNodeWithTag("sandbox_test_mode_checkbox").assertDoesNotExist()

        composeTestRule.runOnUiThread {
            activeUser = user.copy(role = UserRole.ADMIN)
            settingsState = SystemSettings(paymentSandboxEnabled = true)
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("sandbox_test_mode_checkbox")
            .performScrollTo()
            .assertIsDisplayed()

        // New Store UI: RUB-first display, Завершить покупку button, and Coins tab
        composeTestRule.runOnUiThread {
            storeInitialOrder = CryptoOrder(
                id = 777,
                buyerUserId = activeUser.id,
                planDays = 30,
                expectedRub = 149.0,
                amountGramNano = 1_500_000_000L,
                memoTag = "GDZ-TEST-77",
                walletAddress = TonConstants.ADMIN_WALLET_ADDRESS,
                status = "PENDING",
                isSandbox = true
            )
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("store_tab_premium").assertIsDisplayed()
        composeTestRule.onNodeWithTag("store_tab_coins").assertIsDisplayed()
        composeTestRule.onNodeWithTag("verify_ton_payment_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Завершить покупку", substring = true, useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithTag("ask_purchase_in_chat_button").assertDoesNotExist()
        // Manual transfer toggle must be completely absent
        composeTestRule.onNodeWithText("Вручную", substring = true, useUnmergedTree = true).assertDoesNotExist()

        composeTestRule.onNodeWithTag("store_tab_coins").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("coins_rub_input").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `coins rounding, clean OS and shell parsers, and wallet filtering match specification`() {
        // 1. Coins rounding from RUB (0.5 rounds UP, default 1.5 coins per 1 RUB)
        assertEquals(2, PremiumPricingCalculator.coinsFromRub(1.0, 1.5))
        assertEquals(3, PremiumPricingCalculator.coinsFromRub(2.0, 1.5))
        assertEquals(5, PremiumPricingCalculator.coinsFromRub(3.0, 1.5))
        assertEquals(2, PremiumPricingCalculator.coinsFromRub(1.5, 1.5))

        // 2. Clean OS & shell formatting (no API/SDK clutter; stock Android shell = "")
        assertEquals("Android 15", DeviceFingerprintHelper.parseCleanOsVersion("15"))
        assertEquals("Android 14", DeviceFingerprintHelper.parseCleanOsVersion("14-beta1"))
        assertEquals("HyperOS 3.0.4.0", DeviceFingerprintHelper.parseCleanShellVersion(miOsVersionName = "OS3.0.4.0.VOARUXM"))
        assertEquals("One UI 6.1", DeviceFingerprintHelper.parseCleanShellVersion(oneUiProp = "60101"))
        assertEquals("EMUI 14.0.0", DeviceFingerprintHelper.parseCleanShellVersion(emuiProp = "EmotionUI_14.0.0"))
        assertEquals("", DeviceFingerprintHelper.parseCleanShellVersion())

        // 3. Only Gram Wallet and Tonkeeper are suggested
        val context = ApplicationProvider.getApplicationContext<Context>()
        val walletNames = TonGramService.detectTonWallets(context).map { it.displayName }
        assertTrue(walletNames.contains("Gram Wallet"))
        assertTrue(walletNames.contains("Tonkeeper"))
        assertFalse(walletNames.any { it.contains("MyTonWallet") || it.contains("Tonhub") || it.contains("Trust") })
    }

    @Test
    fun `student device info card is visible ONLY to admin and hidden from moderator`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = GdzRepository(context)
        val student = User(
            id = 77,
            login = "petya",
            firstName = "Петя",
            role = UserRole.STUDENT,
            deviceModel = "Xiaomi 14",
            deviceCustomName = "Телефон Пети",
            deviceOs = "Android 15",
            deviceShell = "HyperOS 3.0.4.0"
        )
        val moderator = User(
            id = 2,
            login = "moder_view",
            role = UserRole.MODERATOR,
            permissionsJson = "{\"viewUserListInfo\":true}"
        )
        val admin = User(id = 1, login = "admin_view", role = UserRole.ADMIN)

        var viewerState by mutableStateOf(moderator)
        composeTestRule.setContent {
            MyApplicationTheme {
                UserAuditDetailDialog(
                    targetUser = student,
                    currentUser = viewerState,
                    repository = repo,
                    onDismiss = {},
                    onUserDataChanged = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        // Hidden from moderator
        composeTestRule.onNodeWithTag("admin_user_device_info_card").assertDoesNotExist()

        // Visible to admin with clean OS, shell, model, and custom device name
        composeTestRule.runOnUiThread { viewerState = admin }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("admin_user_device_info_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Xiaomi 14", substring = true, useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Телефон Пети", substring = true, useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Android 15", substring = true, useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("HyperOS 3.0.4.0", substring = true, useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `ai chat manager stopStreaming resets streamingChatIds cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = GdzRepository(context)
        val chatId = AiChatManager.startNewChat(901)
        AiChatManager.stopStreaming(chatId, 901, repo)
        assertFalse(AiChatManager.streamingChatIds.value.contains(chatId))
    }

    @Test
    fun `payment request models, coin pricing, and beneficiary resolution compute accurately`() {
        assertEquals(100.0, PremiumPricingCalculator.rubFromCoins(150, 1.5), 0.001)

        val directOrder = CryptoOrder(buyerUserId = 10, beneficiaryUserId = 0)
        assertEquals(10, directOrder.resolvedBeneficiaryUserId)

        val giftOrder = CryptoOrder(buyerUserId = 10, beneficiaryUserId = 25, paymentRequestId = 77)
        assertEquals(25, giftOrder.resolvedBeneficiaryUserId)

        val coinsCheck = ChatPaymentRequest(
            id = 5,
            itemKind = TonConstants.REQUEST_ITEM_COINS,
            planDays = 0,
            coinsAmount = 320,
            coinCost = 0,
            expectedRub = 213.33,
            status = "PENDING"
        )
        assertTrue(coinsCheck.isCoinsRequest)
        assertFalse(coinsCheck.isPaid)
        assertEquals("320 монет", coinsCheck.itemTitle())
        assertEquals(320, coinsCheck.resolvedCoinCost())

        val prem10Check = ChatPaymentRequest(
            id = 6,
            itemKind = TonConstants.REQUEST_ITEM_PREMIUM_10,
            planDays = 10,
            coinCost = 0,
            status = "PAID",
            paidByLogin = "helper_friend"
        )
        assertTrue(prem10Check.isPaid)
        assertEquals("Premium на 10 дней", prem10Check.itemTitle())
        assertEquals(TonConstants.COINS_PRICE_10D, prem10Check.resolvedCoinCost())
    }

    @Test
    fun `vortex payment celebration overlay roles and GDZai branding work`() {
        var celebration by mutableStateOf<PaymentCelebrationData?>(null)
        var dismissedCount = 0

        composeTestRule.setContent {
            MyApplicationTheme {
                PaymentSuccessOverlay(
                    data = celebration,
                    onDismiss = {
                        dismissedCount++
                        celebration = null
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.runOnUiThread {
            celebration = PaymentCelebrationData(
                rubAmount = 199.0,
                role = PaymentCelebrationRole.SELF_PURCHASE
            )
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("payment_success_vortex_overlay").assertIsDisplayed()
        composeTestRule.onNodeWithTag("payment_vortex_amount_text", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextEquals("199 ₽")
        composeTestRule.onNodeWithText("Спасибо за покупку!", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("powered by GDZai", useUnmergedTree = true).assertIsDisplayed()

        composeTestRule.runOnUiThread {
            celebration = PaymentCelebrationData(
                rubAmount = 89.0,
                role = PaymentCelebrationRole.PAID_FOR_FRIEND,
                counterPartyLogin = "ivan_friend",
                bonusCoins = TonConstants.PAYER_GIFT_BONUS_COINS
            )
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Вы оплатили пользователю: @ivan_friend", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText(
            "В знак благодарности за оплату другому пользователю дарим вам 15 монет!",
            useUnmergedTree = true
        ).assertIsDisplayed()

        composeTestRule.runOnUiThread {
            celebration = PaymentCelebrationData(
                rubAmount = 1000.0,
                role = PaymentCelebrationRole.FRIEND_PAID_FOR_ME,
                counterPartyLogin = "maria_payer"
            )
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("payment_vortex_amount_text", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextEquals("1 000 ₽")
        composeTestRule.onNodeWithTag("payment_vortex_subtitle_text", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextEquals("Оплачено пользователем: @maria_payer")
        composeTestRule.onNodeWithTag("payment_vortex_dismiss_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, dismissedCount)
    }

    @Test
    fun wifiLipAccountPairsDetectionAndSsidSanitization() {
        // Shared Wi-Fi + same model
        val user1 = User(
            id = 10,
            login = "clone_one",
            firstName = "Алиса",
            lastName = "К",
            schoolClass = "9-А",
            deviceModel = "Redmi Note 12",
            lastWifiSsid = "Home_5G",
            wifiHistoryJson = User.mergeWifiHistoryJson("[]", "Home_5G")
        )
        val user2 = User(
            id = 11,
            login = "clone_two",
            firstName = "Борис",
            lastName = "К",
            schoolClass = "9-А",
            deviceModel = "Redmi Note 12",
            lastWifiSsid = "Home_5G",
            wifiHistoryJson = User.mergeWifiHistoryJson("[]", "Home_5G")
        )
        val otherUser = User(
            id = 12,
            login = "normal_student",
            firstName = "Виктор",
            lastName = "М",
            schoolClass = "9-Б",
            deviceModel = "Samsung S24",
            lastWifiSsid = "School_Free"
        )

        val pairs = GeoAndWifiHelper.findWifiLipAccountPairs(listOf(user1, user2, otherUser))
        assertEquals(1, pairs.size)
        assertEquals(10, pairs[0].userA.id)
        assertEquals(11, pairs[0].userB.id)
        assertTrue(pairs[0].sameDeviceModel)
        assertEquals(listOf("Home_5G"), pairs[0].sharedWifiSsids)

        // Check SSID sanitization & history merge
        assertEquals("", GeoAndWifiHelper.cleanWifiSsid("\"<unknown ssid>\""))
        assertEquals("CafeNet", GeoAndWifiHelper.cleanWifiSsid("\"CafeNet\""))
        val merged = User.mergeWifiHistoryJson("[\"Home_5G\"]", "Мобильная сеть")
        assertTrue(merged.contains("Home_5G"))
        assertFalse(merged.contains("Мобильная сеть"))
    }

    @Test
    fun paymentSuccessOverlayButtonStaysInsideBoundsAndSoundResourceExists() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val resId = R.raw.payment_success
        assertTrue(resId != 0)
        context.resources.openRawResource(resId).use { stream ->
            assertTrue("payment_success.mp3 should have bytes", stream.read() != -1)
        }

        composeTestRule.setContent {
            MyApplicationTheme {
                PaymentSuccessOverlay(
                    data = PaymentCelebrationData(
                        rubAmount = 500.0,
                        role = PaymentCelebrationRole.SELF_PURCHASE
                    ),
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        val overlayBounds = composeTestRule.onNodeWithTag("payment_success_vortex_overlay").getUnclippedBoundsInRoot()
        val btnBounds = composeTestRule.onNodeWithTag("payment_vortex_dismiss_button").getUnclippedBoundsInRoot()
        composeTestRule.onNodeWithTag("payment_vortex_dismiss_button").assertIsDisplayed()
        assertTrue(
            "Dismiss button bottom (${btnBounds.bottom}) must stay within overlay bottom (${overlayBounds.bottom})",
            btnBounds.bottom <= overlayBounds.bottom
        )
    }

    @Test
    fun adminLipAccountsScreenDisplaysSharedWifiPairsAndAdminOnlyHubTile() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = GdzRepository(context)
        val admin = User(id = 1, login = "boss", role = UserRole.ADMIN)
        val moderator = User(
            id = 2,
            login = "mod",
            role = UserRole.MODERATOR,
            permissionsJson = UserPermissions.moderatorDefault().toJson()
        )
        val u1 = User(
            id = 10,
            login = "twin_a",
            firstName = "Иван",
            lastName = "Первый",
            schoolClass = "8-А",
            deviceModel = "Poco X5",
            lastWifiSsid = "Home_5G"
        )
        val u2 = User(
            id = 11,
            login = "twin_b",
            firstName = "Иван",
            lastName = "Второй",
            schoolClass = "8-А",
            deviceModel = "Poco X5",
            lastWifiSsid = "Home_5G"
        )
        val uOther = User(
            id = 12,
            login = "other_user",
            firstName = "Петр",
            lastName = "Другой",
            schoolClass = "8-Б",
            lastWifiSsid = "Other_WiFi"
        )

        var activeViewer by mutableStateOf(admin)
        var showLipScreen by mutableStateOf(false)

        composeTestRule.setContent {
            MyApplicationTheme {
                if (showLipScreen) {
                    AdminLipAccountsScreen(
                        currentUser = admin,
                        repository = repo,
                        initialUsersForTest = listOf(u1, u2, uOther),
                        onBackToMenu = { showLipScreen = false }
                    )
                } else {
                    AdminHubScreen(
                        currentUser = activeViewer,
                        repository = repo
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // Admin sees lip-аккаунты tile; moderator does NOT
        composeTestRule.onNodeWithTag("admin_menu_lip_accounts").assertIsDisplayed()
        composeTestRule.runOnUiThread { activeViewer = moderator }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("admin_menu_lip_accounts").assertDoesNotExist()

        // lip-аккаунты screen renders pair 10 & 11 and excludes other user 12
        composeTestRule.runOnUiThread { showLipScreen = true }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("admin_lip_accounts_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("lip_pair_10_11").assertIsDisplayed()
        composeTestRule.onNodeWithTag("lip_pair_10_12").assertDoesNotExist()
        composeTestRule.onNodeWithText("Общий Wi-Fi: Home_5G", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun userAuditDialogShowsDeviceAndWifiOnlyForAdminWithoutGps() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = GdzRepository(context)
        val admin = User(id = 1, login = "admin_main", role = UserRole.ADMIN)
        val moderator = User(
            id = 2,
            login = "mod_user",
            role = UserRole.MODERATOR,
            permissionsJson = UserPermissions(
                viewUsersList = true,
                viewUserOnlineHistory = true
            ).toJson()
        )
        val target = User(
            id = 50,
            login = "student_wifi",
            firstName = "Игорь",
            lastName = "Тестов",
            schoolClass = "10-Б",
            role = UserRole.STUDENT,
            deviceModel = "Xiaomi 14",
            deviceCustomName = "IgorPhone",
            deviceOs = "Android 15",
            deviceShell = "HyperOS 2.0",
            lastWifiSsid = "KV_42_5G",
            wifiHistoryJson = "[\"KV_42_5G\",\"SchoolGuest\"]"
        )
        val sessions = listOf(
            UserOnlineSession(
                id = 501,
                userId = 50,
                startedAt = "2026-11-23 12:00:00",
                endedAt = "2026-11-23 12:15:00",
                durationSeconds = 900,
                isActive = false,
                wifiSsid = "KV_42_5G"
            )
        )

        var viewer by mutableStateOf(admin)
        composeTestRule.setContent {
            MyApplicationTheme {
                UserAuditDetailDialog(
                    currentUser = viewer,
                    targetUser = target,
                    repository = repo,
                    initialOnlineSessions = sessions,
                    onDismiss = {},
                    onUserDataChanged = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Admin sees Wi-Fi & device info, and NO GPS mini-map card
        composeTestRule.onNodeWithTag("admin_user_device_info_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_user_wifi_last_text").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_user_wifi_history_text").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("admin_user_gps_minimap_card").assertDoesNotExist()

        // Switch to Онлайн tab as admin (scroll tab row vertically first, then tab horizontally)
        composeTestRule.onNodeWithTag("admin_user_audit_tabs_row").performScrollTo()
        composeTestRule.onNodeWithTag("admin_user_online_tab").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("online_session_wifi_501").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("online_session_gps_501").assertDoesNotExist()

        // Moderator sees online session row but does NOT see device Wi-Fi info or session Wi-Fi
        composeTestRule.runOnUiThread { viewer = moderator }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("admin_user_device_info_card").assertDoesNotExist()
        composeTestRule.onNodeWithTag("admin_user_audit_tabs_row").performScrollTo()
        composeTestRule.onNodeWithTag("admin_user_online_tab").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("online_session_item_501").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("online_session_wifi_501").assertDoesNotExist()
    }

    @Test
    fun authScreenDoesNotDisplayGpsStatusCard() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = GdzRepository(context)
        composeTestRule.setContent {
            MyApplicationTheme {
                AuthScreen(
                    repository = repo,
                    onAuthSuccess = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("auth_gps_status_card").assertDoesNotExist()
    }
}
