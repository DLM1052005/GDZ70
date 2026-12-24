package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.BackgroundCropSpec
import com.example.data.model.BackgroundKind
import com.example.data.model.BackgroundPlacementCrops
import com.example.data.model.BackgroundPlacementSlot
import com.example.data.model.MessagePrivacyPolicy
import com.example.data.model.OnlinePrivacyPolicy
import com.example.data.model.ProfileBackgroundItem
import com.example.data.model.SupportReplyUtils
import com.example.data.model.SystemSettings
import com.example.data.model.User
import com.example.data.model.UserRole
import com.example.data.repository.GdzRepository
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SupportReasonOption
import com.example.ui.screens.buildOrderedSupportReasonOptions
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ShopPrivacyAndAdminUpdatesTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun testSupportReasonsIncludeImprovementSuggestion() {
        assertTrue(SupportReplyUtils.standardReasons.contains("Предложение по улучшению"))

        val options = buildOrderedSupportReasonOptions(
            warnings = emptyList(),
            aiChats = emptyList()
        )
        assertTrue(
            options.any {
                it is SupportReasonOption.StandardOption &&
                    it.title == "Предложение по улучшению"
            }
        )
    }

    @Test
    fun testBackgroundCropCoverLayoutPreservesAspectRatioAndRoundtripsCropsJson() {
        // Wide banner slot (e.g. 600x180) with square source image (1000x1000)
        val wideLayout = BackgroundCropSpec.computeCoverLayout(
            boxWidth = 600f,
            boxHeight = 180f,
            imageWidth = 1000f,
            imageHeight = 1000f,
            spec = BackgroundCropSpec(centerX = 1.0f, centerY = 0.0f, zoom = 1.5f)
        )
        assertTrue(wideLayout.drawWidth >= 600f)
        assertTrue(wideLayout.drawHeight >= 180f)
        assertEquals(1.0f, wideLayout.drawWidth / wideLayout.drawHeight, 0.001f)
        // Must clamp offsetX within [-(drawW - boxW)/2, +(drawW - boxW)/2]
        val maxShiftX = (wideLayout.drawWidth - 600f) / 2f
        val maxShiftY = (wideLayout.drawHeight - 180f) / 2f
        assertTrue(kotlin.math.abs(wideLayout.offsetX) <= maxShiftX + 0.01f)
        assertTrue(kotlin.math.abs(wideLayout.offsetY) <= maxShiftY + 0.01f)

        // Zero distortion even with extreme out-of-range crop values
        val extremeClamped = BackgroundCropSpec(centerX = -3f, centerY = 5f, zoom = 99f).clamped()
        assertEquals(0f, extremeClamped.centerX, 0.0001f)
        assertEquals(1f, extremeClamped.centerY, 0.0001f)
        assertEquals(4f, extremeClamped.zoom, 0.0001f)

        val crops = BackgroundPlacementCrops()
            .withUpdated(BackgroundPlacementSlot.SETTINGS_CARD, BackgroundCropSpec(0.25f, 0.75f, 1.8f))
            .withUpdated(BackgroundPlacementSlot.GREETING_BANNER, BackgroundCropSpec(0.5f, 0.2f, 2.2f))
            .withUpdated(BackgroundPlacementSlot.CHAT_HEADER, BackgroundCropSpec(0.8f, 0.4f, 1.4f))
            .withUpdated(BackgroundPlacementSlot.CHAT_PROFILE, BackgroundCropSpec(0.15f, 0.6f, 3.0f))

        val restored = BackgroundPlacementCrops.fromJson(crops.toJson())
        assertEquals(0.25f, restored.specFor(BackgroundPlacementSlot.SETTINGS_CARD).centerX, 0.001f)
        assertEquals(0.75f, restored.specFor(BackgroundPlacementSlot.SETTINGS_CARD).centerY, 0.001f)
        assertEquals(1.8f, restored.specFor(BackgroundPlacementSlot.SETTINGS_CARD).zoom, 0.001f)
        assertEquals(2.2f, restored.specFor(BackgroundPlacementSlot.GREETING_BANNER).zoom, 0.001f)
        assertEquals(0.8f, restored.specFor(BackgroundPlacementSlot.CHAT_HEADER).centerX, 0.001f)
        assertEquals(3.0f, restored.specFor(BackgroundPlacementSlot.CHAT_PROFILE).zoom, 0.001f)
    }

    @Test
    fun testProfileBackgroundItemAvailabilityAndLimits() {
        val now = 1_800_000_000_000L
        val availableLimited = ProfileBackgroundItem(
            id = 10,
            title = "Киберпанк",
            kind = BackgroundKind.LIMITED,
            priceRub = 149.0,
            priceCoins = 250,
            maxQuantity = 10,
            soldCount = 3,
            expiresAtEpochMs = now + 3_600_000L,
            isActive = true
        )
        assertTrue(availableLimited.isLimited())
        assertFalse(availableLimited.isExpired(now))
        assertFalse(availableLimited.isSoldOut())
        assertEquals(7, availableLimited.remainingQuantity())
        assertTrue(availableLimited.supportsRubPurchase())
        assertTrue(availableLimited.supportsCoinPurchase())
        assertTrue(availableLimited.isAvailableToBuy(now))

        val soldOut = availableLimited.copy(soldCount = 10)
        assertTrue(soldOut.isSoldOut())
        assertEquals(0, soldOut.remainingQuantity())
        assertFalse(soldOut.isAvailableToBuy(now))

        val expired = availableLimited.copy(expiresAtEpochMs = now - 1_000L)
        assertTrue(expired.isExpired(now))
        assertFalse(expired.isAvailableToBuy(now))

        val animated = ProfileBackgroundItem(
            id = 11,
            title = "Аврора",
            kind = BackgroundKind.STATIC,
            mimeType = "image/webp"
        )
        assertTrue(animated.isAnimatedMedia())
    }

    @Test
    fun testSettingsScreenProfileHeaderAccentsAndFiveTabs() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = GdzRepository(context)
        repo.applySystemSettingsSnapshot(SystemSettings(snowEnabled = true))
        repo.seedShopBackgroundsForTest(
            listOf(
                ProfileBackgroundItem(
                    id = 101,
                    title = "Неоновый город",
                    kind = BackgroundKind.LIMITED,
                    isAnimated = true,
                    isLimited = true,
                    priceRub = 99.0,
                    priceCoins = 120,
                    priceStars = 65,
                    isActive = true,
                    isOwned = false
                ),
                ProfileBackgroundItem(
                    id = 102,
                    title = "Свой фон",
                    kind = BackgroundKind.STATIC,
                    priceCoins = 50,
                    isActive = true,
                    isOwned = true
                )
            )
        )

        val student = User(
            id = 81,
            login = "nikita_81",
            firstName = "Никита",
            lastName = "Волков",
            schoolClass = "10-Б",
            role = UserRole.STUDENT,
            isPremium = true,
            premiumCoins = 320,
            avatarAccent = "cyan",
            privacyMessages = MessagePrivacyPolicy.EVERYONE.name,
            privacyOnline = OnlinePrivacyPolicy.EVERYONE.name
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                SettingsScreen(
                    currentUser = student,
                    repository = repo,
                    onLogout = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Top header ("основа"): edit pencil + 3x2 accent grid + bottom edit dropdown button inside profile card;
        // status strip above tabs shows Student role prefix, coins, warnings, and 3-minute streak timer
        composeTestRule.onNodeWithTag("settings_support_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_edit_name_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_accent_grid").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_profile_edit_menu_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_status_strip").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_profile_role_badge").assertIsDisplayed()
        composeTestRule.onNodeWithText("Ученик").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_streak_timer_pill").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_profile_premium_pill").assertDoesNotExist()
        listOf("cyan", "indigo", "emerald", "gold", "violet", "pink").forEach { key ->
            composeTestRule.onNodeWithTag("profile_accent_$key").assertExists()
        }

        // Bottom profile edit button opens dropdown with options and switches tabs when selected
        composeTestRule.onNodeWithTag("settings_profile_edit_menu_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_profile_edit_dropdown").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_edit_menu_item_name").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_edit_menu_item_avatar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_edit_menu_item_backgrounds").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("owned_bg_card_102").performScrollTo().assertIsDisplayed()

        // Return to Оформление via bottom dropdown (tab chips for Оформление/Аккаунт/Конфиденциальность must NOT exist)
        composeTestRule.onNodeWithTag("settings_profile_edit_menu_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_edit_menu_item_appearance").performClick()
        composeTestRule.waitForIdle()

        // Оформление no longer holds nick color card (only in EditNameDialog); seasonal switches & referral card remain
        composeTestRule.onNodeWithTag("appearance_nick_color_card").assertDoesNotExist()
        composeTestRule.onNodeWithTag("settings_snow_switch").performScrollTo().assertExists()
        composeTestRule.onNodeWithTag("settings_referral_card").performScrollTo().assertIsDisplayed()

        // Tab bar shows Фоны, Оформление, and Магазин (no Аккаунт / Конфиденциальность buttons)
        composeTestRule.onNodeWithTag("profile_accent_grid").performScrollTo()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_tab_appearance").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_tab_account").assertDoesNotExist()
        composeTestRule.onNodeWithTag("settings_tab_privacy").assertDoesNotExist()

        composeTestRule.onNodeWithTag("settings_tab_backgrounds").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("owned_bg_card_102").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("shop_bg_card_101").assertDoesNotExist()

        // Click Tab -> Магазин (Premium + Storefront backgrounds)
        composeTestRule.onNodeWithTag("profile_accent_grid").performScrollTo()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_tab_premium").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("backgrounds_promo_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("backgrounds_promo_close_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("backgrounds_promo_banner").assertDoesNotExist()
        composeTestRule.onNodeWithTag("settings_premium_store_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("shop_bg_card_101").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("shop_bg_buy_stars_101").assertExists()
        composeTestRule.onNodeWithTag("settings_referral_card").performScrollTo().assertIsDisplayed()

        // Open Аккаунт via Изменить menu
        composeTestRule.onNodeWithTag("profile_accent_grid").performScrollTo()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_profile_edit_menu_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_edit_menu_item_account").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("save_account_button").performScrollTo().assertIsDisplayed()

        // Open Конфиденциальность via Изменить menu
        composeTestRule.onNodeWithTag("profile_accent_grid").performScrollTo()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_profile_edit_menu_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_edit_menu_item_privacy").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("privacy_msg_everyone").performScrollTo().assertExists()
        composeTestRule.onNodeWithTag("privacy_msg_classmates_and_groups").performScrollTo().assertExists()
        composeTestRule.onNodeWithTag("privacy_msg_nobody").performScrollTo().assertExists()
        composeTestRule.onNodeWithTag("privacy_online_everyone").performScrollTo().assertExists()
        composeTestRule.onNodeWithTag("privacy_online_nobody").performScrollTo().assertExists()
        composeTestRule.onNodeWithTag("privacy_blacklist_card").performScrollTo().assertExists()

        // Open quick-edit name dialog via pencil icon and confirm nick gradient settings live inside it
        composeTestRule.onNodeWithTag("settings_edit_name_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("edit_name_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("edit_name_nick_gradient_section").assertExists()
    }

    @Test
    fun testSuperAdminCredentialsResetCardInSpecialActionsAndPbkdf2Format() = kotlinx.coroutines.test.runTest {
        val hash = com.example.data.db.PostgresDbManager.hashWebPortalPasswordPbkdf2("Secret1234!")
        val parts = hash.split("$")
        assertEquals(3, parts.size)
        assertEquals("pbkdf2_sha256", parts[0])
        assertEquals(32, parts[1].length)
        assertEquals(64, parts[2].length)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = GdzRepository(context)
        val nonAdmin = User(
            id = 77,
            login = "mod77",
            firstName = "Модер",
            role = UserRole.MODERATOR,
            permissionsJson = """{"canToggleMaintenance":true}"""
        )
        val deniedResult = repo.updateBotWebSuperAdminCredentials(nonAdmin, "newadmin", "pass1234")
        assertTrue(deniedResult.isFailure)

        val adminUser = User(
            id = 1,
            login = "admin1",
            firstName = "Главный",
            role = UserRole.ADMIN
        )
        val activeUser = androidx.compose.runtime.mutableStateOf(adminUser)
        composeTestRule.setContent {
            MyApplicationTheme {
                com.example.ui.screens.AdminSpecialActionsScreen(
                    currentUser = activeUser.value,
                    repository = repo,
                    onBackToMenu = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("special_super_admin_credentials_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("special_super_admin_login_input").performScrollTo().assertExists()
        composeTestRule.onNodeWithTag("special_super_admin_password_input").performScrollTo().assertExists()
        composeTestRule.onNodeWithTag("special_save_super_admin_button").performScrollTo().assertIsDisplayed()

        activeUser.value = nonAdmin
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("special_super_admin_credentials_card").assertDoesNotExist()
    }
}
