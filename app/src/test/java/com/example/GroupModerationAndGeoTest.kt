package com.example

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.ChatMember
import com.example.data.model.GroupModeratorPermissions
import com.example.data.model.GroupRole
import com.example.data.model.User
import com.example.data.model.UserRole
import com.example.data.repository.GdzRepository
import com.example.ui.components.GroupRoleBadge
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GroupModerationAndGeoTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun testAuthScreenHasNoGpsNoticeOrPermissionPrompt() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = GdzRepository(context)
        context.getSharedPreferences("gdz_prefs", Context.MODE_PRIVATE).edit().clear().apply()

        composeTestRule.setContent {
            MyApplicationTheme {
                AuthScreen(repository = repo, onAuthSuccess = {})
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onAllNodesWithTag("auth_gps_status_card").assertCountEquals(0)
        composeTestRule.onNodeWithText("Ваш GPS", substring = true, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun testGroupPermissionsHierarchyMuteBanAndBadges() {
        val actorModPerms = GroupModeratorPermissions(
            changeGroupInfo = false,
            deleteMessages = true,
            banUsers = true,
            pinMessages = false,
            appointModerators = true
        )
        val requestedPerms = GroupModeratorPermissions(
            changeGroupInfo = true,
            deleteMessages = true,
            banUsers = true,
            pinMessages = true,
            appointModerators = true
        )
        val capped = requestedPerms.capTo(actorModPerms)
        assertFalse(capped.changeGroupInfo)
        assertFalse(capped.pinMessages)
        assertTrue(capped.deleteMessages)
        assertTrue(capped.banUsers)
        assertTrue(capped.appointModerators)

        val futureMs = System.currentTimeMillis() + 600_000L
        val pastMs = System.currentTimeMillis() - 60_000L
        val mutedMember = ChatMember(
            userId = 10,
            groupRole = GroupRole.MEMBER,
            mutedUntilEpochMs = futureMs
        )
        val expiredMuteMember = ChatMember(
            userId = 11,
            groupRole = GroupRole.MEMBER,
            mutedUntilEpochMs = pastMs
        )
        assertTrue(mutedMember.isCurrentlyMuted())
        assertFalse(expiredMuteMember.isCurrentlyMuted())

        val bannedForeverMember = ChatMember(
            userId = 12,
            isBannedInGroup = true,
            bannedUntilEpochMs = null,
            banReason = "Спам"
        )
        assertTrue(bannedForeverMember.isCurrentlyBanned())

        composeTestRule.setContent {
            MyApplicationTheme {
                Column {
                    GroupRoleBadge(groupRole = GroupRole.CREATOR)
                    GroupRoleBadge(groupRole = GroupRole.ADMIN)
                    GroupRoleBadge(groupRole = GroupRole.MODERATOR)
                    GroupRoleBadge(groupRole = GroupRole.MEMBER)
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("group_role_badge_creator", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Создатель", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("group_role_badge_admin", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Админ группы", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("group_role_badge_moderator", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Модератор группы", useUnmergedTree = true).assertIsDisplayed()
    }
}
