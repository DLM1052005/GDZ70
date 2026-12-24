package com.example

import android.content.Context
import android.graphics.Bitmap
import android.util.Base64
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.AiPromptRouter
import com.example.data.model.AiChatSession
import com.example.data.model.AiMessage
import com.example.data.model.ChatMember
import com.example.data.model.ChatMessage
import com.example.data.model.ChatMessageKind
import com.example.data.model.ChatRoom
import com.example.data.model.ChatRoomKind
import com.example.data.model.GroupRole
import com.example.data.model.User
import com.example.data.model.UserRole
import com.example.data.repository.GdzRepository
import com.example.ui.components.BitmapMemoryCache
import com.example.ui.components.DropletOriginTracker
import com.example.ui.components.LiquidGlassDialogSurface
import com.example.ui.components.LiquidGlassMenuPopup
import com.example.ui.components.LiquidGlassSegment
import com.example.ui.components.LiquidGlassSegmentedSlider
import com.example.ui.components.StreakAvatarView
import com.example.ui.components.StreakMilestoneOverlay
import com.example.ui.components.trackDropletOriginWindow
import com.example.ui.screens.UserAuditDetailDialog
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.GoldCoin
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LiquidGlassAndStealthFixesTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun testLiquidBottomBarSupportsFreeInfiniteDragAndSwitchesOnlyOnRelease() {
        var activeScreen by mutableStateOf(AppScreen.AI)

        composeTestRule.setContent {
            MyApplicationTheme {
                CustomLiquidBottomBar(
                    currentScreen = activeScreen,
                    isModeratorOrAdmin = true,
                    onSelectScreen = { activeScreen = it }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Tap still works cleanly
        composeTestRule.onNodeWithTag("nav_subs").performClick()
        composeTestRule.waitForIdle()
        assertEquals(AppScreen.SUBSCRIPTIONS, activeScreen)

        // Reset to AI then hold & drag back and forth across multiple tabs without releasing
        activeScreen = AppScreen.AI
        composeTestRule.waitForIdle()

        val subsCenterX = composeTestRule.onNodeWithTag("nav_subs").fetchSemanticsNode().boundsInRoot.center.x
        val settingsCenterX = composeTestRule.onNodeWithTag("nav_settings").fetchSemanticsNode().boundsInRoot.center.x
        val aiNode = composeTestRule.onNodeWithTag("nav_ai")

        aiNode.performTouchInput {
            down(center)
            moveTo(Offset(settingsCenterX, center.y))
        }
        composeTestRule.waitForIdle()
        // While finger is still held on top of settings, active tab MUST remain AI
        assertEquals(AppScreen.AI, activeScreen)

        // Freely glide back to SUBSCRIPTIONS and release -> now it commits switch to SUBSCRIPTIONS!
        aiNode.performTouchInput {
            moveTo(Offset(subsCenterX, center.y))
            up()
        }
        composeTestRule.waitForIdle()
        assertEquals(AppScreen.SUBSCRIPTIONS, activeScreen)
    }

    @Test
    fun testLiquidGlassSegmentedSliderFreeDragSwitchesOnlyOnRelease() {
        var selectedIdx by mutableIntStateOf(0)

        composeTestRule.setContent {
            MyApplicationTheme {
                Box(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    LiquidGlassSegmentedSlider(
                        segments = listOf(
                            LiquidGlassSegment(label = "Развёрнуто", testTag = "seg_first", accentColor = CyanGlow),
                            LiquidGlassSegment(label = "Кратко", testTag = "seg_second", accentColor = GoldCoin)
                        ),
                        selectedIndex = selectedIdx,
                        onSelectIndex = { selectedIdx = it }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        assertEquals(0, selectedIdx)

        val secondCenterX = composeTestRule.onNodeWithTag("seg_second").fetchSemanticsNode().boundsInRoot.center.x
        val firstNode = composeTestRule.onNodeWithTag("seg_first")
        val firstCenter = firstNode.fetchSemanticsNode().boundsInRoot.center

        // Drag into second segment while keeping finger pressed -> selection MUST NOT switch mid-drag
        firstNode.performTouchInput {
            down(center)
            moveTo(Offset(secondCenterX - firstCenter.x + center.x, center.y))
        }
        composeTestRule.waitForIdle()
        assertEquals(0, selectedIdx)

        // Release finger -> switches cleanly to second segment
        firstNode.performTouchInput {
            up()
        }
        composeTestRule.waitForIdle()
        assertEquals(1, selectedIdx)
    }

    @Test
    fun testBitmapMemoryCacheAndRepositoryMemorySnapshots() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = GdzRepository(context)
        BitmapMemoryCache.clearForTest()

        val bmp = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
        val stream = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, stream)
        val b64 = Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)

        assertNull(BitmapMemoryCache.getCached(b64, maxDimPx = 240))
        val decoded = BitmapMemoryCache.decodeAndCacheSync(b64, maxDimPx = 240)
        assertNotNull(decoded)
        assertNotNull(BitmapMemoryCache.getCached(b64, maxDimPx = 240))

        val student = User(id = 12, login = "petr_10a", firstName = "Пётр", lastName = "Иванов", schoolClass = "10-А")
        repo.seedCachedUsersForTest(listOf(student))
        assertEquals(1, repo.getCachedUsersSnapshot("").size)
        assertEquals(1, repo.getCachedUsersSnapshot("Пётр").size)
        assertEquals(0, repo.getCachedUsersSnapshot("несуществующий").size)

        val room = ChatRoom(id = 301, kind = ChatRoomKind.GROUP, title = "Алгебра 10А")
        val msg = ChatMessage(id = 901, roomId = 301, senderId = 12, senderName = "Пётр", textContent = "Тест")
        repo.seedMessengerCachesForTest(
            rooms = listOf(room),
            ghostRoomIds = setOf(301),
            membersByRoom = mapOf(301 to listOf(ChatMember(userId = 12, isGhostMember = true))),
            messagesByRoom = mapOf(301 to listOf(msg))
        )
        assertEquals(1, repo.getCachedChatRoomsSnapshot().size)
        assertEquals(1, repo.getCachedRoomMembersSnapshot(301).size)
        assertEquals(1, repo.getCachedChatMessagesSnapshot(301).size)
        assertTrue(repo.isRoomGhostJoinedCached(301))

        repo.logout()
        assertEquals(0, repo.getCachedUsersSnapshot("").size)
        assertEquals(0, repo.getCachedChatRoomsSnapshot().size)
    }

    @Test
    fun testLoopingStreakAnimationsRenderCleanly() {
        composeTestRule.setContent {
            MyApplicationTheme {
                Box {
                    StreakAvatarView(
                        avatarBase64 = "",
                        avatarAccent = "gold",
                        streakDays = 30
                    )
                    StreakMilestoneOverlay(
                        milestoneDay = 10,
                        onDismiss = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("streak_milestone_overlay").assertIsDisplayed()
        composeTestRule.onNodeWithTag("milestone_continue_button").performClick()
    }

    @Test
    fun testDropletOriginEmergenceForDialogAndMenu() {
        DropletOriginTracker.clearForTest()
        var showDialog by mutableStateOf(false)
        var showMenu by mutableStateOf(false)

        composeTestRule.setContent {
            MyApplicationTheme {
                Box(modifier = Modifier.fillMaxWidth().trackDropletOriginWindow()) {
                    Button(
                        onClick = { showDialog = true },
                        modifier = Modifier.padding(24.dp).then(Modifier).also {}
                    ) {
                        Text("Открыть каплю")
                    }
                    LiquidGlassMenuPopup(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Пункт капли") },
                            onClick = { showMenu = false }
                        )
                    }
                }
                if (showDialog) {
                    LiquidGlassDialogSurface(onDismissRequest = { showDialog = false }) {
                        Text("Диалог из кнопки")
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        assertNull(DropletOriginTracker.peekFreshOriginOrNull())

        composeTestRule.onNodeWithText("Открыть каплю").performClick()
        composeTestRule.waitForIdle()
        // LiquidGlassDialogSurface consumes the recorded origin and displays the dialog
        composeTestRule.onNodeWithText("Диалог из кнопки").assertIsDisplayed()
        assertNull(DropletOriginTracker.peekFreshOriginOrNull())

        showDialog = false
        showMenu = true
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Пункт капли").assertIsDisplayed()
    }

    @Test
    fun testMultiPhotoAiMessageSerializationAndRouting() {
        val msg = AiMessage(
            role = "user",
            content = "Реши задачи с двух страниц",
            imageBase64 = "img_one_b64",
            extraImagesBase64 = listOf("img_two_b64", "img_three_b64")
        )
        assertEquals(listOf("img_one_b64", "img_two_b64", "img_three_b64"), msg.allImagesBase64())

        val session = AiChatSession(
            ownerUserId = 10,
            title = "Несколько фото",
            messages = listOf(msg)
        )
        val json = session.messagesToJson()
        val parsed = AiChatSession.messagesFromJson(json)
        assertEquals(1, parsed.size)
        assertEquals(listOf("img_one_b64", "img_two_b64", "img_three_b64"), parsed[0].allImagesBase64())

        // Also test prompt routing with only extraImagesBase64 populated
        val extraOnly = AiMessage(
            role = "user",
            content = "Помоги",
            imageBase64 = null,
            extraImagesBase64 = listOf("extra_only_b64")
        )
        val routing = AiPromptRouter.detectRouting(listOf(extraOnly))
        assertTrue(routing.isBlindPhoto)
    }

    @Test
    fun testUserAuditDialogDoesNotShowLiveGeoButtonWhenGpsRemoved() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = GdzRepository(context)
        val admin = User(
            id = 1,
            login = "root_admin",
            firstName = "Главный",
            lastName = "Админ",
            role = UserRole.ADMIN
        )
        val neverLoggedInStudent = User(
            id = 99,
            login = "fresh_student",
            firstName = "Новый",
            lastName = "Ученик",
            role = UserRole.STUDENT,
            lastSeenAt = "",
            deviceModel = ""
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                UserAuditDetailDialog(
                    targetUser = neverLoggedInStudent,
                    currentUser = admin,
                    repository = repo,
                    initialOnlineSessions = emptyList(),
                    onDismiss = {},
                    onUserDataChanged = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("admin_user_request_live_geo_button")
            .assertDoesNotExist()
        composeTestRule.onNodeWithTag("admin_live_geo_status_text")
            .assertDoesNotExist()
        composeTestRule.onNodeWithTag("admin_user_wifi_last_text")
            .performScrollTo()
            .assertExists()
    }
}
