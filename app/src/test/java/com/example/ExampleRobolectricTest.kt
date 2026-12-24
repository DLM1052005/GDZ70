package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

import androidx.compose.runtime.collectAsState
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import org.junit.Rule
import com.example.data.model.User
import com.example.data.model.UserRole
import com.example.data.repository.GdzRepository
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertNotNull
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("GDZai", appName)
  }


  @Test
  fun testRenderAuthScreen() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GdzRepository(context)
    composeTestRule.setContent {
      MyApplicationTheme {
        AuthScreen(repository = repo, onAuthSuccess = {})
      }
    }
  }

  @Test
  fun testRenderMainContent() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GdzRepository(context)
    val testUser = User(
      id = 1,
      login = "admin",
      firstName = "Иван",
      lastName = "Иванов",
      schoolClass = "10-А",
      role = UserRole.ADMIN,
      isPremium = true,
      premiumCoins = 100
    )
    composeTestRule.setContent {
      MyApplicationTheme {
        MainAppContent(currentUser = testUser, repository = repo)
      }
    }
  }

  @Test
  fun testRenderAiTutorScreen() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GdzRepository(context)
    val testUser = User(
      id = 7,
      login = "student",
      firstName = "Анна",
      lastName = "Петрова",
      schoolClass = "10-А",
      role = UserRole.STUDENT,
      isPremium = false,
      premiumCoins = 5
    )
    composeTestRule.setContent {
      MyApplicationTheme {
        com.example.ui.screens.AiTutorScreen(currentUser = testUser, repository = repo)
      }
    }
  }

  @Test
  fun testOpenRouterBasePromptSwitchingAndChatSerialization() {
    val userMsg = com.example.data.model.AiMessage(
      role = "user",
      content = "Реши 2x + 4 = 10",
      modeUsed = com.example.data.model.AiResponseMode.BRIEF
    )
    val detailedPayload = com.example.data.ai.OpenRouterService.buildRequestPayload(
      history = listOf(userMsg),
      mode = com.example.data.model.AiResponseMode.DETAILED
    )
    val briefPayload = com.example.data.ai.OpenRouterService.buildRequestPayload(
      history = listOf(userMsg),
      mode = com.example.data.model.AiResponseMode.BRIEF
    )

    assertEquals("nvidia/nemotron-3.5-super-vl:free", detailedPayload.getString("model"))
    assertEquals(true, detailedPayload.getBoolean("stream"))

    val detailedSys = detailedPayload.getJSONArray("messages").getJSONObject(0).getString("content")
    val briefSys = briefPayload.getJSONArray("messages").getJSONObject(0).getString("content")
    org.junit.Assert.assertTrue(detailedSys.contains("РАЗВЁРНУТЫЙ"))
    org.junit.Assert.assertTrue(briefSys.contains("КРАТКИЙ"))

    // Reasoning & token limits are left to the model defaults as requested
    org.junit.Assert.assertFalse(detailedPayload.has("reasoning"))
    org.junit.Assert.assertFalse(briefPayload.has("reasoning"))
    org.junit.Assert.assertFalse(detailedPayload.has("max_tokens"))
    org.junit.Assert.assertFalse(briefPayload.has("max_tokens"))

    val session = com.example.data.model.AiChatSession(
      id = "chat-1",
      ownerUserId = 7,
      title = "Уравнение",
      mode = com.example.data.model.AiResponseMode.BRIEF,
      messages = listOf(userMsg)
    )
    val restored = com.example.data.model.AiChatSession.messagesFromJson(session.messagesToJson())
    assertEquals(1, restored.size)
    assertEquals("Реши 2x + 4 = 10", restored[0].content)
    assertEquals(com.example.data.model.AiResponseMode.BRIEF, restored[0].modeUsed)
  }

  @Test
  fun testRichMathMarkdownParserAndRendering() {
    val sample = """
      **Выражение:**
      ${"$$"}2 + 2 \times 2${"$$"}
      
      Дробь в тексте: ${"$"}x = \frac{a + b}{2} + \frac{1}{2} + \sqrt{9}${"$"} и деление ${"$"}12 \div 4 = 3${"$"}
      
      1. Производная: \[ f`(x) = 10x \]
      
      ${"$$"}\begin{cases} x + y = 5 \\ x - y = 1 \end{cases}${"$$"}
      
      ${"$$"}x = \frac{-b \pm \sqrt{b^2 - 4ac}}{2a}${"$$"}
    """.trimIndent()

    val blocks = com.example.ui.components.parseRichBlocks(sample)
    org.junit.Assert.assertTrue(blocks.any { it is com.example.ui.components.RichBlock.MathBlock })
    org.junit.Assert.assertTrue(blocks.any { it is com.example.ui.components.RichBlock.ListItem })
    org.junit.Assert.assertTrue(
      blocks.filterIsInstance<com.example.ui.components.RichBlock.MathBlock>()
        .any { it.latex.contains("10x") }
    )

    // Inline fractions must emit inline MathNode.Fraction placeholders (horizontal bar, not slash)
    val annotated = com.example.ui.components.buildRichAnnotatedResult(
      "Ответ: ${"$"}x = \\frac{1}{2} + \\frac{a+b}{3}${"$"} и ${"$"}12 \\div 4 = 3${"$"}",
      com.example.ui.theme.TextPrimary
    )
    assertEquals(2, annotated.inlineFractions.size)
    org.junit.Assert.assertTrue(annotated.text.text.contains("12 : 4 = 3"))

    val inlineConverted = com.example.ui.components.convertLatexToReadableInline(
      "12 \\div 4 + \\alpha \\leqslant \\beta \\geqslant \\gamma + \\Delta U \\cdot \\Omega + \\angle ABC \\perp \\parallel + \\SI{10}{м/с}"
    )
    org.junit.Assert.assertTrue(inlineConverted.contains("12 : 4"))
    org.junit.Assert.assertTrue(inlineConverted.contains("α ≤ β ≥ γ"))
    org.junit.Assert.assertTrue(inlineConverted.contains("ΔU · Ω"))
    org.junit.Assert.assertTrue(inlineConverted.contains("∠ABC ⊥ ∥"))
    org.junit.Assert.assertTrue(inlineConverted.contains("10 м/с"))

    val derivativeConverted = com.example.ui.components.convertLatexToReadableInline(
      "f`(x) = 10x + \\sqrt[3]{8} + \\boxed{x \\in \\mathbb{R}}"
    )
    org.junit.Assert.assertTrue(derivativeConverted.contains("f′(x)"))
    org.junit.Assert.assertTrue(derivativeConverted.contains("∛(8)"))
    org.junit.Assert.assertTrue(derivativeConverted.contains("ℝ"))
    org.junit.Assert.assertFalse(derivativeConverted.contains("`"))
    org.junit.Assert.assertFalse(derivativeConverted.contains("boxed"))
    org.junit.Assert.assertFalse(derivativeConverted.contains("mathbb"))

    val ast = com.example.ui.components.parseLatexNodes("\\frac{-b \\pm \\sqrt{b^2 - 4ac}}{2a}")
    org.junit.Assert.assertTrue(ast.firstOrNull() is com.example.ui.components.MathNode.Fraction)

    val casesAst = com.example.ui.components.parseLatexNodes("\\begin{cases} x + y = 5 \\\\ x - y = 1 \\end{cases}")
    org.junit.Assert.assertTrue(casesAst.firstOrNull() is com.example.ui.components.MathNode.Cases)
    assertEquals(2, (casesAst.first() as com.example.ui.components.MathNode.Cases).rows.size)

    // Ensure partial streaming LaTeX never crashes
    val partialAst = com.example.ui.components.parseLatexNodes("x = \\frac{1")
    org.junit.Assert.assertTrue(partialAst.isNotEmpty())

    val boxedVariants = listOf(
      "\\boxed{x = 5}",
      "\\\\boxed{x = 5}",
      "\\boxed x = 5",
      "boxed{x = 5}",
      "\\fbox{x = 5}"
    )
    boxedVariants.forEach { variant ->
      val cleaned = com.example.ui.components.convertLatexToReadableInline(variant)
      org.junit.Assert.assertFalse("Variant '$variant' leaked 'boxed': '$cleaned'", cleaned.contains("boxed"))
      org.junit.Assert.assertFalse("Variant '$variant' leaked 'fbox': '$cleaned'", cleaned.contains("fbox"))
      org.junit.Assert.assertTrue("Variant '$variant' did not keep 'x = 5': '$cleaned'", cleaned.contains("x = 5"))
      val nodes = com.example.ui.components.parseLatexNodes(variant)
      org.junit.Assert.assertTrue(nodes.isNotEmpty())
      val rich = com.example.ui.components.buildRichAnnotatedResult(variant, com.example.ui.theme.TextPrimary)
      org.junit.Assert.assertFalse("Annotated text leaked 'boxed': '${rich.text.text}'", rich.text.text.contains("boxed"))
    }

    composeTestRule.setContent {
      MyApplicationTheme {
        androidx.compose.foundation.layout.Column {
          com.example.ui.components.RichMathMarkdownText(rawText = sample)
          com.example.ui.components.RichMathMarkdownText(
            rawText = "1) 3(x + 4) - 7 = 20\n\n2) x = 5\n\nОтвет: x = 5",
            enhancedBriefBoxes = true
          )
        }
      }
    }
  }

  @Test
  fun testEnhancedAiDefaultRoleGuardsAndNewFeatures() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GdzRepository(context)

    // Enhanced AI must default to false and persist across logout
    repo.setEnhancedAi(false)
    assertEquals(false, repo.isEnhancedAi.value)
    repo.setEnhancedAi(true)
    assertEquals(true, repo.isEnhancedAi.value)
    repo.logout()
    assertEquals(true, repo.isEnhancedAi.value)
    repo.setEnhancedAi(false)

    // Verify OpenRouter brief system prompt switches when enhancedAi is enabled
    val userMsg = com.example.data.model.AiMessage(
      role = "user",
      content = "Реши 3(x + 4) - 7 = 20",
      modeUsed = com.example.data.model.AiResponseMode.BRIEF
    )
    val standardBrief = com.example.data.ai.OpenRouterService.buildRequestPayload(
      history = listOf(userMsg),
      mode = com.example.data.model.AiResponseMode.BRIEF,
      enhancedAi = false
    ).getJSONArray("messages").getJSONObject(0).getString("content")
    val enhancedBrief = com.example.data.ai.OpenRouterService.buildRequestPayload(
      history = listOf(userMsg),
      mode = com.example.data.model.AiResponseMode.BRIEF,
      enhancedAi = true
    ).getJSONArray("messages").getJSONObject(0).getString("content")
    org.junit.Assert.assertTrue(standardBrief.contains("КРАТКИЙ"))
    org.junit.Assert.assertTrue(enhancedBrief.contains("### Шаг") && enhancedBrief.contains("$$"))

    // Verify SCHOOL_CLASS_OPTIONS covers 5-А..11-В (21 options)
    assertEquals(21, com.example.ui.components.SCHOOL_CLASS_OPTIONS.size)
    assertEquals("5-А", com.example.ui.components.SCHOOL_CLASS_OPTIONS.first())
    assertEquals("11-В", com.example.ui.components.SCHOOL_CLASS_OPTIONS.last())

    // Verify unified material availability badges and Статистика accent color
    val materialOnly = com.example.data.model.MaterialItem(
      subject = "Статистика",
      description = "Конспект",
      answerDescription = ""
    )
    val answerOnly = com.example.data.model.MaterialItem(
      subject = "Алгебра",
      description = "",
      answerDescription = "Ответы 1-5"
    )
    val bothItem = com.example.data.model.MaterialItem(
      subject = "Статистика",
      description = "Теория",
      answerDescription = "Ответы"
    )
    assertEquals("Материал", materialOnly.availabilityLabel)
    assertEquals("Ответы", answerOnly.availabilityLabel)
    assertEquals("Материал и ответы", bothItem.availabilityLabel)
    assertEquals(
      com.example.ui.theme.StatisticsOrange,
      com.example.ui.theme.subjectAccentColor("Статистика")
    )

    val adminUser = User(
      id = 1,
      login = "admin",
      firstName = "Иван",
      lastName = "Админ",
      schoolClass = "11-А",
      role = UserRole.ADMIN,
      isPremium = true,
      premiumCoins = 100
    )
    val modUser = User(
      id = 2,
      login = "moder",
      firstName = "Олег",
      lastName = "Модер",
      schoolClass = "10-А",
      role = UserRole.MODERATOR
    )

    // Moderator must never access full AI chats, Admin summaries, or Admin-only profile change logs
    kotlinx.coroutines.runBlocking {
      val modAdminChats = repo.getUserAiChatsForAdmin(modUser, adminUser.id)
      org.junit.Assert.assertTrue(modAdminChats.isEmpty())

      val modAdminSummaries = repo.getUserAiChatSummariesForModerator(modUser, adminUser)
      org.junit.Assert.assertTrue(modAdminSummaries.isEmpty())

      val modProfileAudit = repo.getUserProfileChanges(modUser, adminUser.id)
      org.junit.Assert.assertTrue(modProfileAudit.isEmpty())

      val modSecurityCodeLookup = repo.searchUsersBySecurityCode(modUser, "FH35L")
      org.junit.Assert.assertTrue(modSecurityCodeLookup.isEmpty())
    }

    composeTestRule.setContent {
      MyApplicationTheme {
        com.example.ui.screens.SettingsScreen(
          currentUser = adminUser,
          repository = repo,
          onLogout = {}
        )
      }
    }
  }

  @Test
  fun testSecurityCodeGenerationPatternSlotsAndAdminHubUi() {
    val codeRegex = Regex("^[A-Z]{2}[0-9]{2}[A-Z]$")
    repeat(50) {
      val generated = com.example.data.db.PostgresDbManager.generateRandomSecurityCode()
      org.junit.Assert.assertTrue(
        "Generated security code '$generated' does not match LLDDL format",
        codeRegex.matches(generated)
      )
    }

    // Slot validation: 0,1,4 = English letters; 2,3 = digits
    org.junit.Assert.assertTrue(com.example.ui.screens.isSecurityCodeSlotValidChar(0, 'f'))
    org.junit.Assert.assertFalse(com.example.ui.screens.isSecurityCodeSlotValidChar(0, '5'))
    org.junit.Assert.assertFalse(com.example.ui.screens.isSecurityCodeSlotValidChar(0, 'А')) // Cyrillic A rejected
    org.junit.Assert.assertTrue(com.example.ui.screens.isSecurityCodeSlotValidChar(2, '3'))
    org.junit.Assert.assertFalse(com.example.ui.screens.isSecurityCodeSlotValidChar(2, 'A'))
    org.junit.Assert.assertTrue(com.example.ui.screens.isSecurityCodeSlotValidChar(4, 'L'))

    assertEquals(
      "FH35L",
      com.example.ui.screens.buildSecurityCodePattern(listOf("f", "h", "3", "5", "l"))
    )
    assertEquals(
      "F_3__",
      com.example.ui.screens.buildSecurityCodePattern(listOf("F", "", "3", "", ""))
    )

    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GdzRepository(context)
    val adminUser = User(
      id = 1,
      login = "admin",
      firstName = "Иван",
      lastName = "Админ",
      schoolClass = "11-А",
      role = UserRole.ADMIN,
      isPremium = true,
      premiumCoins = 100,
      securityCode = "FH35L"
    )
    val modUser = User(
      id = 2,
      login = "moder",
      firstName = "Олег",
      lastName = "Модер",
      schoolClass = "10-А",
      role = UserRole.MODERATOR,
      securityCode = "MK12Z"
    )
    assertNotNull(repo)
    assertEquals("FH35L", adminUser.securityCode)
    assertEquals("MK12Z", modUser.securityCode)
  }

  @Test
  fun testAdminHubRoleMenuAdmin() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GdzRepository(context)
    val adminUser = User(
      id = 1,
      login = "admin",
      firstName = "Иван",
      lastName = "Админ",
      schoolClass = "11-А",
      role = UserRole.ADMIN,
      isPremium = true,
      premiumCoins = 100,
      securityCode = "FH35L"
    )
    composeTestRule.setContent {
      MyApplicationTheme {
        com.example.ui.screens.AdminHubScreen(currentUser = adminUser, repository = repo)
      }
    }
    composeTestRule.onNodeWithTag("admin_menu_users").assertExists()
    composeTestRule.onNodeWithTag("admin_menu_code").assertExists()
    composeTestRule.onNodeWithTag("admin_menu_shop").assertExists()
    composeTestRule.onNodeWithTag("admin_menu_support").assertExists()
    composeTestRule.onNodeWithTag("admin_menu_special_actions").assertExists()
  }

  @Test
  fun testAdminHubRoleMenuModerator() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GdzRepository(context)
    val modUser = User(
      id = 2,
      login = "moder",
      firstName = "Олег",
      lastName = "Модер",
      schoolClass = "10-А",
      role = UserRole.MODERATOR,
      securityCode = "MK12Z"
    )
    composeTestRule.setContent {
      MyApplicationTheme {
        com.example.ui.screens.AdminHubScreen(currentUser = modUser, repository = repo)
      }
    }
    composeTestRule.onNodeWithTag("admin_menu_users").assertExists()
    composeTestRule.onNodeWithTag("admin_menu_code").assertExists()
    composeTestRule.onNodeWithTag("admin_menu_support").assertExists()
    composeTestRule.onNodeWithTag("admin_menu_special_actions").assertDoesNotExist()
  }

  @Test
  fun testAdminSecurityCodeSlots() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GdzRepository(context)
    val adminUser = User(
      id = 1,
      login = "admin",
      firstName = "Иван",
      lastName = "Админ",
      schoolClass = "11-А",
      role = UserRole.ADMIN,
      isPremium = true,
      premiumCoins = 100,
      securityCode = "FH35L"
    )
    composeTestRule.setContent {
      MyApplicationTheme {
        com.example.ui.screens.AdminSecurityCodeScreen(
          currentUser = adminUser,
          repository = repo,
          onBackToMenu = {}
        )
      }
    }
    for (i in 0 until 5) {
      composeTestRule.onNodeWithTag("security_code_slot_$i").assertExists()
    }
  }

  @Test
  fun testBanDurationLogicAndRepositoryModerationGuards() {
    val now = 1_700_000_000_000L
    val unbanned = User(id = 10, login = "u1", isBanned = false)
    val permBanned = User(id = 11, login = "u2", isBanned = true, banReason = "Спам", banUntilEpochMs = null)
    val activeTempBanned = User(id = 12, login = "u3", isBanned = true, banReason = "Нарушение", banUntilEpochMs = now + 3_600_000L)
    val expiredTempBanned = User(id = 13, login = "u4", isBanned = true, banReason = "Нарушение", banUntilEpochMs = now - 1_000L)

    assertFalse(unbanned.isCurrentlyBanned(now))
    assertTrue(permBanned.isCurrentlyBanned(now))
    assertTrue(activeTempBanned.isCurrentlyBanned(now))
    assertFalse(expiredTempBanned.isCurrentlyBanned(now))

    assertEquals("14.11.2026 13:30", com.example.ui.screens.formatWarningDate("2026-11-14 10:30:45.123+00"))

    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GdzRepository(context)
    val adminUser = User(id = 1, login = "admin", role = UserRole.ADMIN)
    val modUser = User(id = 2, login = "moder", role = UserRole.MODERATOR)
    val studentUser = User(id = 3, login = "stud", role = UserRole.STUDENT)

    kotlinx.coroutines.runBlocking {
      val dummyMat = com.example.data.model.MaterialItem(id = 5, title = "Тест")
      assertTrue(repo.updateMaterial(modUser, dummyMat).isFailure)
      assertFalse(repo.deleteMaterial(modUser, 5))
      // A user/moderator without issueWarnings or a plain student must be rejected locally without DB call
      assertTrue(repo.issueWarning(studentUser, modUser, "Спам").isFailure)
      assertFalse(repo.deleteUserWarning(modUser, 1, studentUser.id))
      assertFalse(repo.banUser(modUser, studentUser, "Спам", null))
      assertFalse(repo.unbanUser(modUser, studentUser.id))

      // Admin cannot ban/warn self or another Admin
      assertTrue(repo.issueWarning(adminUser, adminUser, "Тест").isFailure)
      assertFalse(repo.banUser(adminUser, adminUser, "Тест", null))
    }
  }

  @Test
  fun testBannedScreenPermanentWithReason() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GdzRepository(context)
    val bannedUser = User(
      id = 42,
      login = "violator",
      firstName = "Артём",
      lastName = "Смирнов",
      schoolClass = "9-Б",
      isBanned = true,
      banReason = "Распространение материалов за пределы класса",
      banUntilEpochMs = null
    )

    composeTestRule.setContent {
      MyApplicationTheme {
        com.example.ui.screens.BannedScreen(
          currentUser = bannedUser,
          repository = repo
        )
      }
    }

    composeTestRule.onNodeWithTag("banned_screen_title").assertIsDisplayed()
    composeTestRule.onNodeWithText("Вы забанены").assertIsDisplayed()
    composeTestRule.onNodeWithText("Распространение материалов за пределы класса").assertIsDisplayed()
    composeTestRule.onNodeWithText("Навсегда").assertIsDisplayed()
    composeTestRule.onNodeWithTag("banned_refresh_button").assertExists()
    composeTestRule.onNodeWithTag("banned_logout_button").assertExists()
  }

  @Test
  fun testBannedScreenThreeWarningsExpandable() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GdzRepository(context)
    val bannedUser = User(
      id = 43,
      login = "warned3",
      firstName = "Илья",
      lastName = "Соколов",
      schoolClass = "10-А",
      isBanned = true,
      banReason = "3/3 предупреждений",
      banUntilEpochMs = null,
      warningCount = 3
    )
    val warnings = listOf(
      com.example.data.model.UserWarning(
        id = 101,
        userId = 43,
        reason = "Флуд в чате ИИ",
        issuedByName = "Админ",
        issuedAt = "2026-11-10 09:15:00"
      ),
      com.example.data.model.UserWarning(
        id = 102,
        userId = 43,
        reason = "Оскорбления",
        issuedByName = "Админ",
        issuedAt = "2026-11-14 10:30:00"
      ),
      com.example.data.model.UserWarning(
        id = 103,
        userId = 43,
        reason = "Повторный слив фото",
        issuedByName = "Админ",
        issuedAt = "2026-11-14 12:00:00"
      )
    )

    composeTestRule.setContent {
      MyApplicationTheme {
        com.example.ui.screens.BannedScreen(
          currentUser = bannedUser,
          repository = repo,
          initialWarnings = warnings
        )
      }
    }

    composeTestRule.onNodeWithText("Вы забанены").assertIsDisplayed()
    composeTestRule.onNodeWithText("3/3 предупреждений").assertIsDisplayed()
    composeTestRule.onNodeWithTag("banned_warning_item_0").assertExists()
    composeTestRule.onNodeWithTag("banned_warning_item_1").assertExists()
    composeTestRule.onNodeWithTag("banned_warning_item_2").assertExists()

    // Collapsed initially
    composeTestRule.onNodeWithText("Причина: Оскорбления").assertDoesNotExist()

    // Expand warning #2
    composeTestRule.onNodeWithTag("banned_warning_item_1")
      .performScrollTo()
      .performClick()
    composeTestRule.onNodeWithText("Причина: Оскорбления")
      .performScrollTo()
      .assertIsDisplayed()
    composeTestRule.onNodeWithText("Дата выдачи: 14.11.2026 13:30")
      .performScrollTo()
      .assertIsDisplayed()
  }

  @Test
  fun testUserNoticePopupWarningAndAck() {
    var ackedId = -1
    val notice = com.example.data.model.UserNotification(
      id = 55,
      userId = 7,
      type = com.example.data.model.UserNoticeType.WARNING_ISSUED,
      title = "Выдано предупреждение (2/3)",
      message = "Вам вынесено официальное предупреждение.",
      reason = "Нарушение правил чата",
      issuedByName = "Главный Админ",
      issuedAt = "2026-11-14 14:20:00"
    )
    composeTestRule.setContent {
      MyApplicationTheme {
        com.example.ui.components.UserNoticePopupDialog(
          notice = notice,
          totalCount = 1,
          onAcknowledge = { ackedId = it.id }
        )
      }
    }
    composeTestRule.onNodeWithTag("user_notice_title").assertIsDisplayed()
    composeTestRule.onNodeWithText("Выдано предупреждение (2/3)").assertIsDisplayed()
    composeTestRule.onNodeWithText("Дата: 14.11.2026 17:20").assertIsDisplayed()
    composeTestRule.onNodeWithText("Нарушение правил чата").assertIsDisplayed()
    composeTestRule.onNodeWithTag("user_notice_ack_button").performClick()
    assertEquals(55, ackedId)
  }

  @Test
  fun testUserNoticePopupModeratorOfficialRules() {
    val notice = com.example.data.model.UserNotification(
      id = 56,
      userId = 7,
      type = com.example.data.model.UserNoticeType.MODERATOR_GRANTED,
      title = "Вам назначен пост Модератора",
      message = "Вам предоставлены полномочия модератора платформы GDZai. Пожалуйста, используйте выданные права строго в соответствии с правилами, действуйте объективно и не злоупотребляйте ими.",
      reason = "",
      issuedByName = "Админ",
      issuedAt = "2026-11-14 15:00:00"
    )
    composeTestRule.setContent {
      MyApplicationTheme {
        com.example.ui.components.UserNoticePopupDialog(
          notice = notice,
          totalCount = 2,
          onAcknowledge = {}
        )
      }
    }
    composeTestRule.onNodeWithText("Вам назначен пост Модератора").assertIsDisplayed()
    composeTestRule.onNodeWithText("Новых уведомлений: 2").assertIsDisplayed()
    composeTestRule.onNodeWithTag("user_notice_message").assertIsDisplayed()
    composeTestRule.onNodeWithText("Понятно (далее)").assertIsDisplayed()
  }

  @Test
  fun testStudentProfileShowsWarningsCounter() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GdzRepository(context)
    val studentWithWarns = User(
      id = 15,
      login = "student15",
      firstName = "Дмитрий",
      lastName = "Волков",
      schoolClass = "8-А",
      role = UserRole.STUDENT,
      warningCount = 2
    )
    composeTestRule.setContent {
      MyApplicationTheme {
        com.example.ui.screens.SettingsScreen(
          currentUser = studentWithWarns,
          repository = repo,
          onLogout = {}
        )
      }
    }
    composeTestRule.onNodeWithTag("profile_warnings_counter").assertExists()
    composeTestRule.onNodeWithText("Предупреждений 2/3", substring = true, useUnmergedTree = true).assertExists()
  }

  @Test
  fun testNoticeTypeParsingAndAdminGuards() {
    assertEquals(
      com.example.data.model.UserNoticeType.MODERATOR_GRANTED,
      com.example.data.model.UserNoticeType.fromString("MODERATOR_GRANTED")
    )
    assertEquals(
      com.example.data.model.UserNoticeType.WARNING_REMOVED,
      com.example.data.model.UserNoticeType.fromString("warning_removed")
    )
    assertEquals(
      com.example.data.model.UserNoticeType.PREMIUM_REVOKED,
      com.example.data.model.UserNoticeType.fromString("PREMIUM_REVOKED")
    )

    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GdzRepository(context)
    val modUser = User(id = 2, login = "moder", role = UserRole.MODERATOR)
    kotlinx.coroutines.runBlocking {
      assertFalse(repo.updateUserRole(userId = 15, role = UserRole.MODERATOR, actor = modUser))
      assertFalse(repo.updateUserPremium(userId = 15, isPremium = true, actor = modUser))
    }
  }

  @Test
  fun testCustomPermissionsStudentWithoutModeratorRoleAndMaintenanceMatrix() {
    val customPerms = com.example.data.model.UserPermissions(
      publishAnswers = true,
      editOwnContent = true,
      deleteAnswers = true,
      viewSecurityCode = true,
      grantPremium = true,
      issueWarnings = true,
      warningCooldownHours = 12,
      viewUserAiChats = true,
      toggleMaintenance = true,
      fastConnect = true,
      toggleAiBriefMode = true
    )
    val parsed = com.example.data.model.UserPermissions.fromJsonOrNull(customPerms.toJson())
    assertEquals(customPerms, parsed)

    // Plain STUDENT with custom permissions (NO Moderator role)
    val powerStudent = User(
      id = 77,
      login = "helper77",
      firstName = "Алиса",
      lastName = "Соколова",
      schoolClass = "10-Б",
      role = UserRole.STUDENT,
      permissionsJson = customPerms.toJson()
    )
    assertFalse(powerStudent.isModerator)
    assertFalse(powerStudent.canPublishAnswers())
    assertFalse(powerStudent.canPublishMaterial())
    assertFalse(powerStudent.canDeleteAnswers())
    assertTrue(powerStudent.canViewSecurityCode())
    assertTrue(powerStudent.canGrantPremium())
    assertFalse(powerStudent.canGrantModerator())
    assertTrue(powerStudent.canIssueWarnings())
    assertEquals(12, powerStudent.warningCooldownHours())
    assertTrue(powerStudent.canOpenUsersScreen())
    assertFalse(powerStudent.canOpenMaterialsManageScreen())
    assertTrue(powerStudent.canOpenSpecialActionsScreen())
    assertTrue(powerStudent.hasAnyAdminHubAccess())

    // Material editing is disabled after catalog removal
    val ownMat = com.example.data.model.MaterialItem(id = 1, authorId = 77)
    val otherMat = com.example.data.model.MaterialItem(id = 2, authorId = 88)
    assertFalse(powerStudent.canEditMaterialItem(ownMat))
    assertFalse(powerStudent.canEditMaterialItem(otherMat))

    // Maintenance & FastConnect bypass matrix
    val adminUser = User(id = 1, login = "admin", role = UserRole.ADMIN)
    val modNoFast = User(id = 2, login = "m1", role = UserRole.MODERATOR)
    val modWithFast = User(
      id = 3,
      login = "m2",
      role = UserRole.MODERATOR,
      permissionsJson = com.example.data.model.UserPermissions.moderatorDefault(fastConnect = true).toJson()
    )
    val regularStudent = User(id = 4, login = "s1", role = UserRole.STUDENT)

    val maintBoth = com.example.data.model.SystemSettings(
      maintenanceEnabled = true,
      maintenanceAllowModerators = true,
      maintenanceAllowFastConnect = true
    )
    assertTrue(adminUser.canBypassMaintenance(maintBoth))
    assertTrue(modNoFast.canBypassMaintenance(maintBoth))
    assertTrue(modWithFast.canBypassMaintenance(maintBoth))
    assertTrue(powerStudent.canBypassMaintenance(maintBoth))
    assertFalse(regularStudent.canBypassMaintenance(maintBoth))

    val maintFastOnly = com.example.data.model.SystemSettings(
      maintenanceEnabled = true,
      maintenanceAllowModerators = false,
      maintenanceAllowFastConnect = true
    )
    assertTrue(adminUser.canBypassMaintenance(maintFastOnly))
    assertFalse(modNoFast.canBypassMaintenance(maintFastOnly))
    assertTrue(modWithFast.canBypassMaintenance(maintFastOnly))
    assertTrue(powerStudent.canBypassMaintenance(maintFastOnly))
    assertFalse(regularStudent.canBypassMaintenance(maintFastOnly))

    val maintStrict = com.example.data.model.SystemSettings(
      maintenanceEnabled = true,
      maintenanceAllowModerators = false,
      maintenanceAllowFastConnect = false
    )
    assertTrue(adminUser.canBypassMaintenance(maintStrict))
    assertFalse(modNoFast.canBypassMaintenance(maintStrict))
    assertFalse(modWithFast.canBypassMaintenance(maintStrict))
    assertFalse(powerStudent.canBypassMaintenance(maintStrict))
    assertFalse(regularStudent.canBypassMaintenance(maintStrict))
  }

  @Test
  fun testCustomPermissionsDialogAllTabsAndCooldownPresets() {
    val targetStudent = User(
      id = 90,
      login = "target90",
      firstName = "Егор",
      lastName = "Воронов",
      schoolClass = "9-А",
      role = UserRole.STUDENT
    )
    var savedPermissions: com.example.data.model.UserPermissions? = null

    composeTestRule.setContent {
      MyApplicationTheme {
        com.example.ui.screens.CustomPermissionsDialog(
          targetUser = targetStudent,
          onDismiss = {},
          onSave = { savedPermissions = it }
        )
      }
    }

    // Tab 1: Админка + Subtabs
    composeTestRule.onNodeWithTag("perms_tab_admin").performClick()
    composeTestRule.onNodeWithTag("perm_security_code").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("perm_issue_warnings").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("perm_warn_cd_12").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("perms_subtab_views").performClick()
    composeTestRule.onNodeWithTag("perm_view_user_profile_history").performScrollTo().performClick()

    // Tab 2: Общие
    composeTestRule.onNodeWithTag("perms_tab_general").performClick()
    composeTestRule.onNodeWithTag("perm_fastconnect").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("perm_toggle_ai_disabled").performScrollTo().performClick()

    // Save
    composeTestRule.onNodeWithTag("perms_save_button").performClick()
    assertEquals(true, savedPermissions?.viewSecurityCode)
    assertEquals(true, savedPermissions?.issueWarnings)
    assertEquals(12, savedPermissions?.warningCooldownHours)
    assertEquals(true, savedPermissions?.viewUserProfileHistory)
    assertEquals(true, savedPermissions?.fastConnect)
    assertEquals(true, savedPermissions?.toggleAiDisabled)
  }

  @Test
  fun testMaintenanceScreenUi() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GdzRepository(context)
    val regularStudent = User(
      id = 51,
      login = "st51",
      firstName = "Миша",
      lastName = "Лебедев",
      schoolClass = "8-Б",
      role = UserRole.STUDENT
    )

    composeTestRule.setContent {
      MyApplicationTheme {
        com.example.ui.screens.MaintenanceScreen(currentUser = regularStudent, repository = repo)
      }
    }
    composeTestRule.onNodeWithTag("maintenance_screen_title").assertIsDisplayed()
    composeTestRule.onNodeWithText("Технические работы").assertIsDisplayed()
    composeTestRule.onNodeWithTag("maintenance_refresh_button").assertExists()
    composeTestRule.onNodeWithTag("maintenance_logout_button").assertExists()
  }

  @Test
  fun testAdminSpecialActionsScreenSwitches() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GdzRepository(context)
    val adminUser = User(
      id = 1,
      login = "admin",
      firstName = "Админ",
      schoolClass = "11-А",
      role = UserRole.ADMIN
    )

    composeTestRule.setContent {
      MyApplicationTheme {
        com.example.ui.screens.AdminSpecialActionsScreen(
          currentUser = adminUser,
          repository = repo,
          onBackToMenu = {}
        )
      }
    }
    composeTestRule.onNodeWithTag("special_maintenance_switch").assertExists()
    composeTestRule.onNodeWithTag("special_maint_allow_mod_checkbox").assertExists()
    composeTestRule.onNodeWithTag("special_maint_allow_fastconnect_checkbox").assertExists()
    composeTestRule.onNodeWithTag("special_ai_disable_switch").assertExists()
    composeTestRule.onNodeWithTag("special_ai_detailed_off_switch").assertExists()
    composeTestRule.onNodeWithTag("special_ai_brief_off_switch").assertExists()
  }

  @Test
  fun testFastConnectMaintenanceBannerInMainAppContent() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GdzRepository(context)
    val fastConnectStudent = User(
      id = 52,
      login = "fast52",
      firstName = "Оля",
      schoolClass = "10-А",
      role = UserRole.STUDENT,
      permissionsJson = com.example.data.model.UserPermissions(fastConnect = true).toJson()
    )

    composeTestRule.setContent {
      MyApplicationTheme {
        MainAppContent(
          currentUser = fastConnectStudent,
          repository = repo,
          systemSettings = com.example.data.model.SystemSettings(
            maintenanceEnabled = true,
            maintenanceAllowFastConnect = true
          )
        )
      }
    }
    composeTestRule.onNodeWithTag("fastconnect_maintenance_banner").assertIsDisplayed()
    composeTestRule.onNodeWithText("Ведутся технические работы, у вас fastconnect", substring = true).assertIsDisplayed()
  }

  @Test
  fun testSnowModeGlobalToggleSettingsVisibilityAndMaterialSuppression() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GdzRepository(context)
    val student = User(
      id = 60,
      login = "snowuser",
      firstName = "Аня",
      schoolClass = "9-А",
      role = UserRole.STUDENT
    )

    // 1. Global snow disabled initially -> card hidden in SettingsScreen
    repo.applySystemSettingsSnapshot(com.example.data.model.SystemSettings(snowEnabled = false))
    composeTestRule.setContent {
      MyApplicationTheme {
        com.example.ui.screens.SettingsScreen(
          currentUser = student,
          repository = repo,
          onLogout = {}
        )
      }
    }
    composeTestRule.onNodeWithTag("settings_snow_card").assertDoesNotExist()

    // 2. Admin enables global snow -> setting appears and defaults ON
    repo.applySystemSettingsSnapshot(com.example.data.model.SystemSettings(snowEnabled = true))
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_snow_card").performScrollTo().assertExists()
    composeTestRule.onNodeWithTag("settings_snow_switch").assertIsOn()

    // 3. User turns off snow locally -> switch goes OFF
    composeTestRule.onNodeWithTag("settings_snow_switch").performClick()
    composeTestRule.onNodeWithTag("settings_snow_switch").assertIsOff()
    assertFalse(repo.isUserSnowEnabled.value)

    // 4. Admin turns snow OFF globally -> card disappears; turning ON again resets user pref to ON by default
    repo.applySystemSettingsSnapshot(com.example.data.model.SystemSettings(snowEnabled = false))
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_snow_card").assertDoesNotExist()

    repo.applySystemSettingsSnapshot(com.example.data.model.SystemSettings(snowEnabled = true))
    composeTestRule.waitForIdle()
    assertTrue(repo.isUserSnowEnabled.value)
    composeTestRule.onNodeWithTag("settings_snow_switch").performScrollTo().assertIsOn()

    // 5. Material viewing ref-counting suppresses snow cleanly
    assertFalse(repo.isViewingMaterialContent.value)
    repo.setMaterialViewingActive(true)
    assertTrue(repo.isViewingMaterialContent.value)
    repo.setMaterialViewingActive(false)
    assertFalse(repo.isViewingMaterialContent.value)
  }

  @Test
  fun testPythonInterpreterPlotsGeometryStatisticsAndCache() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    com.example.data.python.PythonPlotCache.clearMemoryCache()

    // 1. Geometry construction (Polygon, Circle, Arc, Annotate, Equal Aspect)
    val geometryCode = """
      import matplotlib.pyplot as plt
      import matplotlib.patches as patches
      import math

      fig, ax = plt.subplots(figsize=(6, 6))
      tri = patches.Polygon([(0, 0), (4, 0), (1, 3)], closed=True, facecolor='skyblue', edgecolor='cyan', alpha=0.4)
      ax.add_patch(tri)
      circ = patches.Circle((2, 1), 1.2, fill=False, edgecolor='gold', lw=2)
      ax.add_patch(circ)
      arc = patches.Arc((0, 0), 1.4, 1.4, angle=0, theta1=0, theta2=71.5, edgecolor='lime')
      ax.add_patch(arc)
      ax.annotate("A", (0, 0), xytext=(-0.3, -0.3), fontsize=12, fontweight='bold')
      ax.text(2.1, 3.1, f"h = {3.0:.1f}", color='white', ha='center')
      ax.set_aspect('equal')
      ax.set_title('Треугольник ABC')
      ax.grid(True)
      plt.show()
    """.trimIndent()

    val geomScene = com.example.data.python.PythonInterpreter.execute(geometryCode)
    assertTrue(geomScene.hasVisuals())
    assertTrue(geomScene.equalAspect)
    assertTrue(geomScene.commands.any { it is com.example.data.python.PlotCommand.FillPolygon })
    assertTrue(geomScene.commands.any { it is com.example.data.python.PlotCommand.CirclePatch })
    assertTrue(geomScene.commands.any { it is com.example.data.python.PlotCommand.ArcPatch })
    val geomBitmap = com.example.data.python.PythonPlotRenderer.render(geomScene)
    assertTrue(geomBitmap.width >= 1000 && geomBitmap.height >= 500)

    // 2. Algebra + functions + list comprehension + numpy + bar/pie
    val algebraCode = """
      import numpy as np
      import matplotlib.pyplot as plt

      def f(t):
          return [val * val - 2 * val for val in t]

      x = np.linspace(-2, 4, 40)
      y = x ** 2 - 2 * x
      plt.plot(x, y, 'r--', label='y = x^2 - 2x')
      plt.axhline(0, color='gray', linestyle='--')
      plt.axvline(1, color='cyan', linestyle=':')
      plt.title('Парабола')
      plt.xlabel('x')
      plt.ylabel('y')
      plt.legend()
      plt.show()
    """.trimIndent()

    val cacheDir = File(context.cacheDir, "py_plot_cache")
    cacheDir.deleteRecursively()

    kotlinx.coroutines.runBlocking {
      val firstRun = com.example.data.python.PythonPlotCache.executeAndCache(context, algebraCode)
      assertFalse(firstRun.fromCache)
      assertNotNull(firstRun.bitmap)

      val key = com.example.data.python.PythonPlotCache.computeKey(algebraCode)
      val cacheFile = com.example.data.python.PythonPlotCache.getCacheFile(context, key)
      assertTrue(cacheFile.exists() && cacheFile.length() > 0L)

      val secondRun = com.example.data.python.PythonPlotCache.executeAndCache(context, algebraCode)
      assertTrue(secondRun.fromCache)

      // 3. Simulated mid-execution cancellation must NOT leave partial file or final cache entry
      val interruptedCode = """
        import matplotlib.pyplot as plt
        x = [i for i in range(50)]
        y = [i * i for i in x]
        plt.bar(['A', 'B', 'C'], [10, 25, 18], color='orange')
        plt.show()
      """.trimIndent()
      val intKey = com.example.data.python.PythonPlotCache.computeKey(interruptedCode)
      var stepCounter = 0
      var cancelledCaught = false
      try {
        com.example.data.python.PythonPlotCache.executeAndCache(context, interruptedCode) {
          stepCounter++
          if (stepCounter > 8) {
            throw CancellationException("App minimized mid-run")
          }
        }
      } catch (_: CancellationException) {
        cancelledCaught = true
      }
      assertTrue(cancelledCaught)
      assertFalse(com.example.data.python.PythonPlotCache.getCacheFile(context, intKey).exists())
      val lingeringTemps = cacheDir.listFiles()?.filter { it.name.contains(".tmp.") }.orEmpty()
      assertTrue(lingeringTemps.isEmpty())
    }
  }

  @Test
  fun testAiPromptsAndRichBlocksSeparatePythonFromMarkdown() {
    val detailedPrompt = com.example.data.model.AiResponseMode.DETAILED.systemPrompt(false)
    val briefPrompt = com.example.data.model.AiResponseMode.BRIEF.systemPrompt(false)
    val enhancedBriefPrompt = com.example.data.model.AiResponseMode.BRIEF.systemPrompt(true)

    listOf(detailedPrompt, briefPrompt, enhancedBriefPrompt).forEach { prompt ->
      assertTrue(prompt.contains("matplotlib.pyplot"))
      assertTrue(prompt.contains("plt.show()"))
      assertTrue(prompt.contains("\\draw"))
    }

    val mixedResponse = """
      ### Шаг 1. Находим вершины
      Рассмотрим функцию с производной f`(x) и формулой:
      ${"$$"}y = \frac{x^2}{2}${"$$"}

      ```python
      import matplotlib.pyplot as plt
      import numpy as np
      x = np.linspace(-3, 3, 25)
      plt.plot(x, x**2, 'c-')
      plt.title(r'$\frac{x^2}{2}$')
      plt.show()
      ```

      Ответ: точка минимума ${'$'}x = 0${'$'}.
    """.trimIndent()

    val blocks = com.example.ui.components.parseRichBlocks(mixedResponse)
    val codeBlocks = blocks.filterIsInstance<com.example.ui.components.RichBlock.CodeBlock>()
    assertEquals(1, codeBlocks.size)
    assertEquals("python", codeBlocks[0].language)
    assertTrue(codeBlocks[0].isClosed)
    assertTrue(codeBlocks[0].code.contains("plt.show()"))
    assertTrue(codeBlocks[0].code.contains("plt.title(r'$\\frac{x^2}{2}$')"))
    assertTrue(blocks.any { it is com.example.ui.components.RichBlock.Heading })
    assertTrue(blocks.any { it is com.example.ui.components.RichBlock.MathBlock })

    val streamingPartial = """
      Сейчас построим график:
      ```python
      import matplotlib.pyplot as plt
      plt.plot([1, 2, 3]
    """.trimIndent()
    val streamingBlocks = com.example.ui.components.parseRichBlocks(streamingPartial)
    val unclosed = streamingBlocks.filterIsInstance<com.example.ui.components.RichBlock.CodeBlock>().first()
    assertFalse(unclosed.isClosed)
  }

  @Test
  fun testTimeUtilsMoscowTimeAndDurationFormatting() {
    // Bare SQL UTC timestamps and +00 / Z timestamps convert cleanly to MSK (UTC+3)
    assertEquals("14.11.2026 14:20", com.example.util.TimeUtils.formatServerTimestampMsk("2026-11-14 11:20:45.123456"))
    assertEquals("14.11.2026 14:20:45", com.example.util.TimeUtils.formatServerTimestampMsk("2026-11-14 11:20:45+00", includeSeconds = true))
    assertEquals("14.11.2026 14:20", com.example.util.TimeUtils.formatServerTimestampMsk("2026-11-14T11:20:00Z"))
    // Explicit +03:00 must stay in MSK without double shifting
    assertEquals("14.11.2026 14:20", com.example.util.TimeUtils.formatServerTimestampMsk("2026-11-14T14:20:00+03:00"))
    // Rollover across midnight UTC -> next day in MSK
    assertEquals("15.11.2026 01:30", com.example.util.TimeUtils.formatServerTimestampMsk("2026-11-14 22:30:00"))

    // Duration formatting
    assertEquals("45 сек.", com.example.util.TimeUtils.formatDurationRu(45L))
    assertEquals("12 мин. 5 сек.", com.example.util.TimeUtils.formatDurationRu(725L))
    assertEquals("2 ч. 15 мин.", com.example.util.TimeUtils.formatDurationRu(8100L))
  }

  @Test
  fun testPythonOnlyPromptsAndStreamingWaitNotice() {
    val detailedPrompt = com.example.data.model.AiResponseMode.DETAILED.systemPrompt(false)
    val briefPrompt = com.example.data.model.AiResponseMode.BRIEF.systemPrompt(false)
    val enhancedBriefPrompt = com.example.data.model.AiResponseMode.BRIEF.systemPrompt(true)

    listOf(detailedPrompt, briefPrompt, enhancedBriefPrompt).forEach { prompt ->
      assertTrue(prompt.contains("ТОЛЬКО Python", ignoreCase = true) || prompt.contains("ТОЛЬКО PYTHON", ignoreCase = true))
      assertTrue(prompt.contains("SVG"))
      assertTrue(prompt.contains("HTML"))
    }

    composeTestRule.setContent {
      MyApplicationTheme {
        com.example.ui.components.PythonPlotCard(
          code = "import matplotlib.pyplot as plt\nplt.plot([1, 2], [3, 4])",
          isClosed = false
        )
      }
    }
    composeTestRule.onNodeWithTag("python_plot_streaming").assertIsDisplayed()
    composeTestRule.onNodeWithText("Строится график...").assertIsDisplayed()
    composeTestRule.onNodeWithText("Это может занять больше времени, пожалуйста подождите").assertIsDisplayed()
  }

  @Test
  fun testOnlinePermissionGatingCardBadgeAndAuditTab() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GdzRepository(context)

    // 1. Permission JSON serialization & gating
    val permsWithOnline = com.example.data.model.UserPermissions(
      viewUsersList = true,
      viewUserOnlineHistory = true
    )
    val reparsed = com.example.data.model.UserPermissions.fromJsonOrNull(permsWithOnline.toJson())
    assertEquals(true, reparsed?.viewUserOnlineHistory)

    val helperWithOnline = User(
      id = 70,
      login = "helper_online",
      role = UserRole.STUDENT,
      permissionsJson = permsWithOnline.toJson()
    )
    val plainMod = User(id = 71, login = "plain_mod", role = UserRole.MODERATOR)
    assertTrue(helperWithOnline.canViewUserOnlineHistory())
    assertFalse(plainMod.canViewUserOnlineHistory())

    val adminViewer = User(id = 1, login = "admin", role = UserRole.ADMIN)
    val onlineStudent = User(
      id = 88,
      login = "vasya88",
      firstName = "Василий",
      lastName = "Орлов",
      schoolClass = "10-В",
      role = UserRole.STUDENT,
      lastSeenAt = "2026-11-14 11:20:00",
      isOnlineNow = true
    )
    val offlineStudent = User(
      id = 89,
      login = "katya89",
      firstName = "Екатерина",
      lastName = "Сомова",
      schoolClass = "9-А",
      role = UserRole.STUDENT,
      lastSeenAt = "2026-11-14 11:20:00",
      isOnlineNow = false
    )

    kotlinx.coroutines.runBlocking {
      // Plain moderator without viewUserOnlineHistory & Moderator targeting Admin must both return empty
      assertTrue(repo.getUserOnlineSessions(plainMod, onlineStudent).isEmpty())
      assertTrue(repo.getUserOnlineSessions(helperWithOnline, adminViewer).isEmpty())
    }

    val sessions = listOf(
      com.example.data.model.UserOnlineSession(
        id = 10,
        userId = 88,
        startedAt = "2026-11-14 11:15:00",
        endedAt = "",
        durationSeconds = 300,
        isActive = true
      ),
      com.example.data.model.UserOnlineSession(
        id = 9,
        userId = 88,
        startedAt = "2026-11-14 08:00:00",
        endedAt = "2026-11-14 08:12:05",
        durationSeconds = 725,
        isActive = false
      )
    )

    // 2. User cards render live "online" pill and last-seen MSK time cleanly, and clicking opens audit dialog
    composeTestRule.setContent {
      val selectedTargetState = androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf<User?>(null)
      }
      MyApplicationTheme {
        androidx.compose.foundation.layout.Column {
          com.example.ui.screens.UserCardItem(
            user = onlineStudent,
            viewerIsAdmin = true,
            canViewUserInfo = true,
            canViewOnlineHistory = true,
            onClick = { selectedTargetState.value = onlineStudent }
          )
          com.example.ui.screens.UserCardItem(
            user = offlineStudent,
            viewerIsAdmin = true,
            canViewUserInfo = true,
            canViewOnlineHistory = true,
            onClick = { selectedTargetState.value = offlineStudent }
          )
        }
        val selectedTarget = selectedTargetState.value
        if (selectedTarget != null) {
          com.example.ui.screens.UserAuditDetailDialog(
            targetUser = selectedTarget,
            currentUser = adminViewer,
            repository = repo,
            initialOnlineSessions = sessions,
            onDismiss = { selectedTargetState.value = null },
            onUserDataChanged = {}
          )
        }
      }
    }

    composeTestRule.onNodeWithTag("user_online_badge_88", useUnmergedTree = true).assertExists()
    composeTestRule.onNodeWithTag("user_last_seen_89", useUnmergedTree = true).assertExists()
    composeTestRule.onNodeWithText("Был(а): 14.11.2026 14:20 МСК", useUnmergedTree = true).assertExists()

    composeTestRule.onNodeWithText("Василий Орлов", useUnmergedTree = true).performClick()
    composeTestRule.onNodeWithTag("admin_user_audit_tabs_row").performScrollTo()
    composeTestRule.onNodeWithTag("admin_user_online_tab").performScrollTo().performClick()
    composeTestRule.onNodeWithText("Онлайн (2)").assertExists()
    composeTestRule.onNodeWithText("Статус: сейчас в сети (online)").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("online_session_item_10").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Зашёл: 14.11.2026 14:15:00 МСК", useUnmergedTree = true).assertExists()
    composeTestRule.onNodeWithText("Вышел: ещё в сети", useUnmergedTree = true).assertExists()
    composeTestRule.onNodeWithTag("online_session_item_9").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Зашёл: 14.11.2026 11:00:00 МСК", useUnmergedTree = true).assertExists()
    composeTestRule.onNodeWithText("Вышел: 14.11.2026 11:12:05 МСК", useUnmergedTree = true).assertExists()
    composeTestRule.onNodeWithText("В сети: 12 мин. 5 сек.", useUnmergedTree = true).assertExists()
  }

  @Test
  fun testCustomPermissionsDialogIncludesOnlineHistoryToggle() {
    val targetStudent = User(
      id = 91,
      login = "target91",
      firstName = "Павел",
      lastName = "Крылов",
      schoolClass = "10-А",
      role = UserRole.STUDENT
    )
    var savedPermissions: com.example.data.model.UserPermissions? = null

    composeTestRule.setContent {
      MyApplicationTheme {
        com.example.ui.screens.CustomPermissionsDialog(
          targetUser = targetStudent,
          onDismiss = {},
          onSave = { savedPermissions = it }
        )
      }
    }

    composeTestRule.onNodeWithTag("perms_tab_admin").performClick()
    composeTestRule.onNodeWithTag("perms_subtab_views").performClick()
    composeTestRule.onNodeWithTag("perm_view_user_online").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("perms_save_button").performClick()

    assertEquals(true, savedPermissions?.viewUserOnlineHistory)
  }

  @Test
  fun testPython2dNumpySlicingAndUserGeometryScriptRendersCleanly() {
    com.example.data.python.PythonPlotCache.clearMemoryCache()

    val userScreenshotScript = """
      import matplotlib.pyplot as plt
      import numpy as np

      fig, ax = plt.subplots(figsize=(6, 6))
      ax.set_title("Решение Задания 6")
      ax.set_xlabel("X")
      ax.set_ylabel("Y")
      ax.grid(True, linestyle='--', alpha=0.7)
      ax.set_aspect('equal')

      ax.axhline(0, color='black', linewidth=0.5)
      ax.axvline(0, color='black', linewidth=0.5)

      seg1 = np.array([[1, 3], [2, 3]])
      seg2 = np.array([[4, 5], [4, 7]])
      seg3 = np.array([[4, 2], [5, 2]])

      segments = [seg1, seg2, seg3]
      colors = ['red', 'blue', 'green']

      def draw_polygon_on_diagonal(p1, p2, color):
          cx = (p1[0] + p2[0]) / 2
          cy = (p1[1] + p2[1]) / 2
          dx = p2[0] - p1[0]
          dy = p2[1] - p1[1]
          px = -dy
          py = dx
          p3 = np.array([cx + px/2, cy + py/2])
          p4 = np.array([cx - px/2, cy - py/2])
          poly = np.array([p1, p3, p2, p4, p1])
          ax.plot(poly[:, 0], poly[:, 1], color=color)
          ax.plot([p1[0], p2[0]], [p1[1], p2[1]], color=color)

      for seg, col in zip(segments, colors):
          draw_polygon_on_diagonal(seg[0], seg[1], col)

      for i, seg in enumerate(segments):
          for p in seg:
              ax.text(p[0]+0.1, p[1]+0.1, f"({int(p[0])}, {int(p[1])})")

      ax.set_xlim(0, 7)
      ax.set_ylim(0, 8)
      plt.show()
    """.trimIndent()

    val scene = com.example.data.python.PythonInterpreter.execute(userScreenshotScript)
    assertTrue(scene.hasVisuals())
    assertEquals("Решение Задания 6", scene.title)
    assertTrue(scene.commands.any { it is com.example.data.python.PlotCommand.LineSeries })
    assertTrue(scene.commands.any { it is com.example.data.python.PlotCommand.TextLabel && it.text == "(1, 3)" })
    assertTrue(scene.commands.any { it is com.example.data.python.PlotCommand.TextLabel && it.text == "(4, 7)" })

    val bmp = com.example.data.python.PythonPlotRenderer.render(scene)
    assertTrue(bmp.width >= 900 && bmp.height >= 900)
  }

  @Test
  fun testPythonCodeAndErrorHiddenForNonAdminAndVisibleForAdmin() {
    val brokenPython = "```python\nimport matplotlib.pyplot as plt\nplt.plot(broken[:, )\n```"
    val nonGraphicsPython = "```python\nsecret_val = 42\nprint(secret_val)\n```"

    // 1. Copy helper strips fenced Python code for students/moderators
    val stripped = com.example.ui.components.stripPythonCodeBlocksForCopy(
      "Решение задачи:\n$brokenPython\nОтвет: 5"
    )
    assertFalse(stripped.contains("plt.plot"))
    assertFalse(stripped.contains("import matplotlib"))
    assertTrue(stripped.contains("[График / чертёж]"))
    assertTrue(stripped.contains("Ответ: 5"))

    // 2. Non-admin (student) viewing failing & non-graphics Python blocks sees ONLY generic error, never toggle/code
    val studentMsg = com.example.data.model.AiMessage(
      id = "m_stud",
      role = "assistant",
      content = "Пояснение:\n$brokenPython\n$nonGraphicsPython",
      modeUsed = com.example.data.model.AiResponseMode.DETAILED
    )
    composeTestRule.setContent {
      MyApplicationTheme {
        com.example.ui.screens.AiMessageBubble(
          message = studentMsg,
          isCurrentlyStreaming = false,
          canViewPythonCode = false,
          onCopy = {}
        )
      }
    }
    composeTestRule.waitUntil(timeoutMillis = 3_000) {
      composeTestRule.onAllNodesWithTag("python_plot_error", useUnmergedTree = true)
        .fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNodeWithText("Ошибка создания графика. Попробуйте переформулировать запрос.", useUnmergedTree = true).assertExists()
    composeTestRule.onNodeWithText("Не удалось построить чертёж", substring = true, useUnmergedTree = true).assertDoesNotExist()
    composeTestRule.onNodeWithTag("python_plot_toggle_code", useUnmergedTree = true).assertDoesNotExist()
    composeTestRule.onNodeWithTag("python_plot_code_text", useUnmergedTree = true).assertDoesNotExist()
    composeTestRule.onNodeWithText("secret_val", substring = true, useUnmergedTree = true).assertDoesNotExist()
  }

  @Test
  fun testAdminSeesPythonCodeToggleAndErrorInOwnChatAndUserChatViewer() {
    val brokenMsg = com.example.data.model.AiMessage(
      id = "m_adm",
      role = "assistant",
      content = "```python\nimport matplotlib.pyplot as plt\nplt.plot([1, )\n```",
      modeUsed = com.example.data.model.AiResponseMode.DETAILED
    )
    val ownerStudent = User(
      id = 77,
      login = "vasya",
      firstName = "Вася",
      lastName = "Петров",
      role = UserRole.STUDENT
    )
    val chatSession = com.example.data.model.AiChatSession(
      id = "chat_adm_view",
      ownerUserId = 77,
      title = "График",
      updatedAt = "2026-11-14 11:20:00",
      messages = listOf(brokenMsg)
    )

    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GdzRepository(context)
    val adminViewer = User(
      id = 1,
      login = "admin",
      firstName = "Иван",
      lastName = "Админ",
      role = UserRole.ADMIN
    )

    composeTestRule.setContent {
      MyApplicationTheme {
        com.example.ui.screens.AdminAiChatViewerDialog(
          currentUser = adminViewer,
          ownerUser = ownerStudent,
          chat = chatSession,
          repository = repo,
          viewerIsAdmin = true,
          onDismiss = {}
        )
      }
    }
    composeTestRule.waitUntil(timeoutMillis = 3_000) {
      composeTestRule.onAllNodesWithTag("python_plot_error", useUnmergedTree = true)
        .fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNodeWithTag("python_plot_toggle_code", useUnmergedTree = true).assertExists()
    composeTestRule.onNodeWithTag("python_plot_error", useUnmergedTree = true).assertExists()
    composeTestRule.onNodeWithText("Не удалось построить чертёж:", substring = true, useUnmergedTree = true).assertExists()
    composeTestRule.onNodeWithTag("python_plot_code_text", useUnmergedTree = true).assertExists()
  }

  @Test
  fun testResilientDnsWireQueryAndCompressionResponseParsing() {
    val query = com.example.data.network.ResilientDnsResolver.buildDnsARecordQuery("openrouter.ai")
    // Header(12) + "openrouter"(11) + "ai"(3) + root(1) + QTYPE(2) + QCLASS(2) = 31 bytes
    assertEquals(31, query.size)
    assertEquals(0, query[4].toInt())
    assertEquals(1, query[5].toInt()) // QDCOUNT = 1

    // Build a minimal valid DNS response packet answering 104.18.2.115 via 0xC00C pointer
    val baos = java.io.ByteArrayOutputStream()
    baos.write(query, 0, 2) // txId
    baos.write(byteArrayOf(0x81.toByte(), 0x80.toByte())) // Standard response, no error
    baos.write(byteArrayOf(0x00, 0x01)) // QDCOUNT = 1
    baos.write(byteArrayOf(0x00, 0x01)) // ANCOUNT = 1
    baos.write(byteArrayOf(0x00, 0x00, 0x00, 0x00)) // NSCOUNT + ARCOUNT = 0
    baos.write(query, 12, query.size - 12) // Question section
    // Answer RR with compressed name pointer 0xC0 0x0C
    baos.write(byteArrayOf(0xC0.toByte(), 0x0C))
    baos.write(byteArrayOf(0x00, 0x01)) // TYPE A (1)
    baos.write(byteArrayOf(0x00, 0x01)) // CLASS IN (1)
    baos.write(byteArrayOf(0x00, 0x00, 0x00, 0x3C)) // TTL 60s
    baos.write(byteArrayOf(0x00, 0x04)) // RDLENGTH = 4
    baos.write(byteArrayOf(104, 18, 2, 115)) // IPv4 104.18.2.115
    val resp = baos.toByteArray()

    val parsed = com.example.data.network.ResilientDnsResolver.parseDnsARecords(resp, resp.size)
    assertEquals(1, parsed.size)
    assertEquals("104.18.2.115", parsed[0].hostAddress)
  }

  @Test
  fun testMultimodalVisionPayloadAndExactGridHexagonRendering() {
    // 1. Verify high-detail image_url & multimodal geometry prompt rules
    val imgMsg = com.example.data.model.AiMessage(
      role = "user",
      content = "Реши задачу 6",
      imageBase64 = "AAAA",
      modeUsed = com.example.data.model.AiResponseMode.DETAILED
    )
    val payload = com.example.data.ai.OpenRouterService.buildRequestPayload(
      history = listOf(imgMsg),
      mode = com.example.data.model.AiResponseMode.DETAILED
    )
    val sysContent = payload.getJSONArray("messages").getJSONObject(0).getString("content")
    assertTrue(sysContent.contains("пересчитай координаты КАЖДОЙ отмеченной точки", ignoreCase = true))
    assertTrue(sysContent.contains("отмеченных точках", ignoreCase = true))
    assertTrue(sysContent.contains("СТРОГО ТОЛЬКО РУССКИЙ", ignoreCase = true))

    val userContentParts = payload.getJSONArray("messages").getJSONObject(1).getJSONArray("content")
    val attachedText = userContentParts.getJSONObject(0).getString("text")
    assertTrue(attachedText.contains("Реши задачу 6"))
    assertTrue(attachedText.contains("самопересечений", ignoreCase = true))
    val imageUrlObj = userContentParts.getJSONObject(1).getJSONObject("image_url")
    assertEquals("high", imageUrlObj.getString("detail"))
    assertEquals(0.08, payload.getDouble("temperature"), 0.001)

    // 2. Verify exact single-hexagon solution for Задача 6 renders cleanly on a unit grid
    val hexagonGridCode = """
      import matplotlib.pyplot as plt
      import matplotlib.patches as patches
      import numpy as np

      fig, ax = plt.subplots(figsize=(6, 6))
      ax.set_aspect('equal')
      ax.set_xticks(range(0, 8))
      ax.set_yticks(range(0, 8))
      ax.grid(True, alpha=0.5)

      verts = np.array([[1, 3], [5, 6], [5, 4], [6, 1], [4, 1], [3, 3]])
      hex_poly = patches.Polygon(verts, closed=True, facecolor='#00E5FF', edgecolor='white', lw=2, alpha=0.35)
      ax.add_patch(hex_poly)

      # Данные диагонали
      ax.plot([1, 3], [3, 3], color='#2DD4BF', lw=2, linestyle='--')
      ax.plot([4, 6], [1, 1], color='#2DD4BF', lw=2, linestyle='--')
      ax.plot([5, 5], [4, 6], color='#2DD4BF', lw=2, linestyle='--')

      ax.scatter(verts[:, 0], verts[:, 1], color='white', s=45)
      ax.set_xlim(0, 7)
      ax.set_ylim(0, 7)
      ax.set_title('Искомый шестиугольник')
      plt.show()
    """.trimIndent()

    val scene = com.example.data.python.PythonInterpreter.execute(hexagonGridCode)
    assertTrue(scene.hasVisuals())
    assertTrue(scene.equalAspect)
    val polyCmd = scene.commands.filterIsInstance<com.example.data.python.PlotCommand.FillPolygon>().first()
    assertEquals(6, polyCmd.xs.size)
    val bmp = com.example.data.python.PythonPlotRenderer.render(scene)
    assertTrue(bmp.width >= 900 && bmp.height >= 900)
  }

  @Test
  fun testRussianOnlySanitizationAndExplicitCjkPermission() {
    val regularHistory = listOf(
      com.example.data.model.AiMessage(role = "user", content = "Реши геометрическую задачу")
    )
    assertFalse(com.example.data.ai.OpenRouterService.shouldAllowCjkInResponse(regularHistory))
    assertEquals(
      "Ответ: x = 5",
      com.example.data.ai.OpenRouterService.sanitizeAssistantDelta("Ответ的: x = 5因为", allowCjk = false)
    )

    val englishTaskHistory = listOf(
      com.example.data.model.AiMessage(role = "user", content = "Переведи текст на английский язык: Hello world")
    )
    assertFalse(com.example.data.ai.OpenRouterService.shouldAllowCjkInResponse(englishTaskHistory))
    assertEquals(
      "Translation: Hello world",
      com.example.data.ai.OpenRouterService.sanitizeAssistantDelta("Translation: Hello world", allowCjk = false)
    )

    val chineseTaskHistory = listOf(
      com.example.data.model.AiMessage(role = "user", content = "Напиши слово привет на китайском языке")
    )
    assertTrue(com.example.data.ai.OpenRouterService.shouldAllowCjkInResponse(chineseTaskHistory))
    assertEquals(
      "你好",
      com.example.data.ai.OpenRouterService.sanitizeAssistantDelta("你好", allowCjk = true)
    )
  }

  @Test
  fun testAiPromptsEnforceFullConditionReadingAndNoSelfIntersections() {
    val detailedPrompt = com.example.data.model.AiResponseMode.DETAILED.systemPrompt(enhancedAi = false)
    val briefPrompt = com.example.data.model.AiResponseMode.BRIEF.systemPrompt(enhancedAi = false)
    val briefEnhancedPrompt = com.example.data.model.AiResponseMode.BRIEF.systemPrompt(enhancedAi = true)

    listOf(detailedPrompt, briefPrompt, briefEnhancedPrompt).forEach { prompt ->
      assertTrue(prompt.contains("дословно прочитай", ignoreCase = true))
      assertTrue(prompt.contains("диагонал", ignoreCase = true))
      assertTrue(prompt.contains("самопересе", ignoreCase = true))
      assertTrue(prompt.contains("вогнут", ignoreCase = true))
    }

    val payload = com.example.data.ai.OpenRouterService.buildRequestPayload(
      history = listOf(
        com.example.data.model.AiMessage(
          role = "user",
          content = "",
          imageBase64 = "ZmFrZQ=="
        )
      ),
      mode = com.example.data.model.AiResponseMode.BRIEF,
      enhancedAi = true
    )
    val textPart = payload.getJSONArray("messages")
      .getJSONObject(1)
      .getJSONArray("content")
      .getJSONObject(0)
      .getString("text")
    assertTrue(textPart.contains("ДОСЛОВНО прочитай ВЕСЬ текст", ignoreCase = true))
    assertTrue(textPart.contains("самопересечений", ignoreCase = true))
  }

  @Test
  fun testAdminMessageNoticePopupAndPermissionSerialization() {
    val perms = com.example.data.model.UserPermissions(sendUserMessages = true)
    assertTrue(perms.hasAnyUsersSectionAccess())
    assertEquals(1, perms.activePermissionsCount())

    val restored = com.example.data.model.UserPermissions.fromJsonOrNull(perms.toJson())
    assertNotNull(restored)
    assertTrue(restored!!.sendUserMessages)

    val studentWithPerm = User(
      id = 12,
      login = "helper",
      role = UserRole.STUDENT,
      permissionsJson = perms.toJson()
    )
    assertTrue(studentWithPerm.canSendUserMessages())
    assertTrue(studentWithPerm.canOpenUsersScreen())

    val notice = com.example.data.model.UserNotification(
      id = 91,
      userId = 15,
      type = com.example.data.model.UserNoticeType.ADMIN_MESSAGE,
      title = "Важное объявление",
      message = "Пожалуйста, обновите класс в настройках профиля.",
      issuedByName = "Главный Админ",
      issuedAt = "2026-11-16 11:20:00",
      isSeen = false
    )

    composeTestRule.setContent {
      MyApplicationTheme {
        com.example.ui.components.UserNoticePopupDialog(
          notice = notice,
          totalCount = 1,
          onAcknowledge = {}
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("СООБЩЕНИЕ ОТ АДМИНИСТРАТОРА", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("user_notice_title", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("user_notice_message", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("Отправитель: Главный Админ", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("Дата: 16.11.2026 14:20", useUnmergedTree = true).assertIsDisplayed()
  }

  @Test
  fun testSettingsNotificationsHistoryButtonAndPersistentDetailReopen() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GdzRepository(context)
    val student = User(
      id = 33,
      login = "olga",
      firstName = "Ольга",
      lastName = "Смирнова",
      schoolClass = "9-А",
      role = UserRole.STUDENT
    )
    val history = listOf(
      com.example.data.model.UserNotification(
        id = 101,
        userId = 33,
        type = com.example.data.model.UserNoticeType.ADMIN_MESSAGE,
        title = "Личное сообщение",
        message = "Добро пожаловать на обновлённую платформу!",
        issuedByName = "Админ",
        issuedAt = "2026-11-16 11:20:00",
        isSeen = true
      ),
      com.example.data.model.UserNotification(
        id = 102,
        userId = 33,
        type = com.example.data.model.UserNoticeType.WARNING_ISSUED,
        title = "Предупреждение 1/3",
        reason = "Спам в материалах",
        issuedByName = "Модератор",
        issuedAt = "2026-11-16 12:00:00",
        isSeen = true
      )
    )

    composeTestRule.setContent {
      MyApplicationTheme {
        com.example.ui.screens.SettingsScreen(
          currentUser = student,
          repository = repo,
          onLogout = {},
          initialNotifications = history
        )
      }
    }
    composeTestRule.waitForIdle()

    // Top-right corner notifications button above Profile card
    composeTestRule.onNodeWithTag("settings_notifications_button").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    // Dismissed / seen notices stay visible in history list
    composeTestRule.onNodeWithText("Уведомления и сообщения", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("notification_history_item_101", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("notification_history_item_102", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("16.11.2026 14:20", useUnmergedTree = true).assertIsDisplayed()

    // Click item to re-open full popup, then close popup and ensure item remains in history
    composeTestRule.onNodeWithTag("notification_history_item_101").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("СООБЩЕНИЕ ОТ АДМИНИСТРАТОРА", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("user_notice_ack_button").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("notification_history_item_101", useUnmergedTree = true).assertIsDisplayed()
  }

  @Test
  fun testSendMessagePermissionGatingInAdminUsersAndCustomPermissions() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GdzRepository(context)
    val actorWithMessageRight = User(
      id = 5,
      login = "custom_helper",
      firstName = "Мария",
      lastName = "Иванова",
      role = UserRole.STUDENT,
      permissionsJson = com.example.data.model.UserPermissions(
        viewUsersList = true,
        sendUserMessages = true
      ).toJson()
    )
    val targetStudent = User(
      id = 9,
      login = "pavel",
      firstName = "Павел",
      lastName = "Соколов",
      schoolClass = "8-Б",
      role = UserRole.STUDENT
    )

    composeTestRule.setContent {
      MyApplicationTheme {
        com.example.ui.screens.UserAuditDetailDialog(
          targetUser = targetStudent,
          currentUser = actorWithMessageRight,
          repository = repo,
          onDismiss = {},
          onUserDataChanged = {}
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("admin_send_message_button").performScrollTo().assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Сообщение пользователю", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("send_user_message_title_input", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("send_user_message_input", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("send_user_message_confirm", useUnmergedTree = true).assertIsDisplayed()
  }

  @Test
  fun testOfflineMaterialsAndAttachmentsAndAiChatsCache() {
    kotlinx.coroutines.runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo1 = GdzRepository(context)

    val mat1 = com.example.data.model.MaterialItem(
      id = 701,
      authorId = 1,
      schoolClass = "10-А",
      subject = "Физика",
      workType = "Домашнее задание",
      category = "Материал и ответы",
      dateFor = "16.11.2026",
      title = "Кинематика",
      description = "Задача 1",
      fileName = "task.png",
      fileType = "image",
      answerDescription = "Ответ: 10 м/с",
      answerFileName = "ans.pdf",
      answerFileType = "pdf",
      createdAt = "2026-11-16"
    )
    val mat2 = com.example.data.model.MaterialItem(
      id = 702,
      authorId = 1,
      schoolClass = "9-Б",
      subject = "Алгебра",
      workType = "Классная работа",
      category = "Ответы на задания",
      dateFor = "16.11.2026",
      title = "Квадратные уравнения",
      answerDescription = "x = 2",
      createdAt = "2026-11-16"
    )

    repo1.saveMaterialsIndexToDisk(listOf(mat1, mat2), replaceAll = true)
    repo1.saveMaterialBlobsToDisk(mat1, "MAT_B64_PAYLOAD", "ANS_B64_PAYLOAD")
    repo1.applySystemSettingsSnapshot(com.example.data.model.SystemSettings(snowEnabled = true))

    val chat = com.example.data.model.AiChatSession(
      id = "offline-chat-1",
      ownerUserId = 42,
      title = "Помощь по физике",
      mode = com.example.data.model.AiResponseMode.DETAILED,
      messages = listOf(
        com.example.data.model.AiMessage(role = "user", content = "Что такое скорость?"),
        com.example.data.model.AiMessage(role = "assistant", content = "Скорость v = s / t.")
      ),
      updatedAt = "2026-11-16T12:00:00Z"
    )
    repo1.saveAiChatLocalOnly(chat)
    // Simulate logout; past AI chats and cached materials must remain available offline
    repo1.logout()

    // Fresh repository instance (cold app start in offline mode)
    val repo2 = GdzRepository(context)
    repo2.setOfflineForTest(true)

    assertEquals(true, repo2.systemSettings.value.snowEnabled)

    val loaded10A = repo2.getMaterials(subject = null, schoolClass = "10-А", category = null, dateFor = null)
    assertEquals(1, loaded10A.size)
    assertEquals(701, loaded10A[0].id)
    assertEquals("Ответ: 10 м/с", loaded10A[0].answerDescription)

    val payloads = repo2.getMaterialAttachments(loaded10A[0])
    assertEquals("MAT_B64_PAYLOAD", payloads.materialBase64)
    assertEquals("ANS_B64_PAYLOAD", payloads.answerBase64)

    val offlineChats = repo2.getAiChats(42)
    assertEquals(1, offlineChats.size)
    assertEquals("offline-chat-1", offlineChats[0].id)
    assertEquals(2, offlineChats[0].messages.size)
    }
  }

  @Test
  fun testOfflineBannerDisplayedInMainAppContent() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GdzRepository(context)
    repo.setOfflineForTest(true)
    val student = User(
      id = 55,
      login = "offline_user",
      firstName = "Олег",
      lastName = "Смирнов",
      schoolClass = "10-А",
      role = UserRole.STUDENT
    )

    composeTestRule.setContent {
      MyApplicationTheme {
        MainAppContent(currentUser = student, repository = repo)
      }
    }
    composeTestRule.mainClock.advanceTimeBy(3500L)
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("offline_status_banner").assertIsDisplayed()
  }

  @Test
  fun testModeratorRestrictionsOnOtherModeratorsAndSelfRewards() {
    kotlinx.coroutines.runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GdzRepository(context)
    val modPerms = com.example.data.model.UserPermissions(
      viewUsersList = true,
      issueWarnings = true,
      banUsers = true,
      grantPremium = true,
      manageCoins = true
    ).toJson()

    val actorMod = User(
      id = 10,
      login = "mod1",
      firstName = "Игорь",
      lastName = "Модератор",
      schoolClass = "10-А",
      role = UserRole.MODERATOR,
      permissionsJson = modPerms
    )
    val otherMod = User(
      id = 11,
      login = "mod2",
      firstName = "Антон",
      lastName = "Модератор2",
      schoolClass = "10-А",
      role = UserRole.MODERATOR
    )
    val student = User(
      id = 12,
      login = "stud",
      firstName = "Кирилл",
      lastName = "Ученик",
      schoolClass = "10-А",
      role = UserRole.STUDENT
    )

    // Repository guards
    val warnModRes = repo.issueWarning(actorMod, otherMod, "Тест")
    assertTrue(warnModRes.isFailure)
    assertFalse(repo.banUser(actorMod, otherMod, "Тест", null))
    assertFalse(repo.updateUserPremium(actorMod.id, true, notifyUser = false, actor = actorMod))
    assertFalse(repo.addCoins(actorMod.id, 10, actor = actorMod))

    // UI guards: Moderator inspecting another Moderator cannot see warn/ban
    val inspectedTarget = androidx.compose.runtime.mutableStateOf(otherMod)
    composeTestRule.setContent {
      MyApplicationTheme {
        com.example.ui.screens.UserAuditDetailDialog(
          targetUser = inspectedTarget.value,
          currentUser = actorMod,
          repository = repo,
          onDismiss = {},
          onUserDataChanged = {}
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("admin_warn_user_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("admin_ban_user_button").assertDoesNotExist()
    composeTestRule.onNodeWithText("Предупреждения и бан модераторов может выдавать только администратор.", useUnmergedTree = true)
      .performScrollTo()
      .assertIsDisplayed()

    // Moderator inspecting self cannot see Premium or Coins grant buttons
    inspectedTarget.value = actorMod
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_add_coins_5").assertDoesNotExist()
    composeTestRule.onNodeWithText("Выдать Premium", useUnmergedTree = true).assertDoesNotExist()
    composeTestRule.onNodeWithText("Выдача Premium и монет самому себе запрещена — доступно только для других пользователей.", useUnmergedTree = true)
      .performScrollTo()
      .assertIsDisplayed()

    // Moderator inspecting Student sees warn/ban and can grant Premium/Coins to others
    inspectedTarget.value = student
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_warn_user_button").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_ban_user_button").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_add_coins_5").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Выдать Premium", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    }
  }

  @Test
  fun testSeasonalModesPermissionsRepositoryAndDiskCache() {
    kotlinx.coroutines.runBlocking {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val repo = GdzRepository(context)
      repo.applySystemSettingsSnapshot(com.example.data.model.SystemSettings())

      // 1. Autumn gradients count check (exactly 10 yellow-to-orange gradients)
      assertEquals(10, com.example.ui.components.AUTUMN_LEAF_GRADIENTS.size)

      // 2. Permissions JSON roundtrip + adminFull + special actions access
      val perms = com.example.data.model.UserPermissions(
        toggleHalloweenMode = true,
        toggleSummerMode = true,
        toggleSpringMode = true,
        toggleAutumnMode = true
      )
      assertTrue(perms.hasAnySpecialActionsAccess())
      val restored = com.example.data.model.UserPermissions.fromJsonOrNull(perms.toJson())!!
      assertTrue(restored.toggleHalloweenMode)
      assertTrue(restored.toggleSummerMode)
      assertTrue(restored.toggleSpringMode)
      assertTrue(restored.toggleAutumnMode)

      val fullAdmin = com.example.data.model.UserPermissions.adminFull()
      assertTrue(fullAdmin.toggleHalloweenMode && fullAdmin.toggleSummerMode && fullAdmin.toggleSpringMode && fullAdmin.toggleAutumnMode)

      // 3. Unauthorized actor cannot toggle any of the 4 seasonal modes
      val unprivileged = User(
        id = 77,
        login = "mod_no_seasons",
        firstName = "Олег",
        role = UserRole.MODERATOR,
        permissionsJson = com.example.data.model.UserPermissions(toggleSnowMode = true).toJson()
      )
      assertFalse(unprivileged.canToggleHalloweenMode())
      assertFalse(unprivileged.canToggleSummerMode())
      assertFalse(unprivileged.canToggleSpringMode())
      assertFalse(unprivileged.canToggleAutumnMode())

      assertTrue(repo.updateSystemSettings(unprivileged, com.example.data.model.SystemSettings(halloweenEnabled = true)).isFailure)
      assertTrue(repo.updateSystemSettings(unprivileged, com.example.data.model.SystemSettings(summerEnabled = true)).isFailure)
      assertTrue(repo.updateSystemSettings(unprivileged, com.example.data.model.SystemSettings(springEnabled = true)).isFailure)
      assertTrue(repo.updateSystemSettings(unprivileged, com.example.data.model.SystemSettings(autumnEnabled = true)).isFailure)

      // 4. Offline disk cache restores all 4 seasonal flags
      repo.applySystemSettingsSnapshot(
        com.example.data.model.SystemSettings(
          halloweenEnabled = true,
          summerEnabled = true,
          springEnabled = true,
          autumnEnabled = true
        )
      )
      val repoReloaded = GdzRepository(context)
      assertTrue(repoReloaded.systemSettings.value.halloweenEnabled)
      assertTrue(repoReloaded.systemSettings.value.summerEnabled)
      assertTrue(repoReloaded.systemSettings.value.springEnabled)
      assertTrue(repoReloaded.systemSettings.value.autumnEnabled)
    }
  }

  @Test
  fun testCustomPermissionsDialogSavesFourSeasonalPermissions() {
    val targetUser = User(
      id = 88,
      login = "mod_seasons",
      firstName = "Ирина",
      lastName = "Соколова",
      role = UserRole.MODERATOR,
      permissionsJson = com.example.data.model.UserPermissions().toJson()
    )
    var savedPerms: com.example.data.model.UserPermissions? = null

    composeTestRule.setContent {
      MyApplicationTheme {
        com.example.ui.screens.CustomPermissionsDialog(
          targetUser = targetUser,
          isSaving = false,
          onDismiss = {},
          onSave = { savedPerms = it }
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Общие", useUnmergedTree = true).performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("perm_toggle_halloween").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("perm_toggle_summer").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("perm_toggle_spring").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("perm_toggle_autumn").performScrollTo().performClick()

    composeTestRule.onNodeWithTag("perms_save_button").performClick()
    composeTestRule.waitForIdle()

    assertNotNull(savedPerms)
    assertTrue(savedPerms!!.toggleHalloweenMode)
    assertTrue(savedPerms!!.toggleSummerMode)
    assertTrue(savedPerms!!.toggleSpringMode)
    assertTrue(savedPerms!!.toggleAutumnMode)
  }

  @Test
  fun testSpecialActionsAndSettingsAndSeasonalOverlaysRendering() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GdzRepository(context)

    val partialMod = User(
      id = 91,
      login = "seasonal_mod",
      firstName = "Артём",
      role = UserRole.MODERATOR,
      permissionsJson = com.example.data.model.UserPermissions(
        toggleHalloweenMode = true,
        toggleAutumnMode = true
      ).toJson()
    )

    // 1. SpecialActions shows only permitted seasonal switches (Halloween & Autumn, NOT Summer/Spring/Snow)
    composeTestRule.setContent {
      MyApplicationTheme {
        com.example.ui.screens.AdminSpecialActionsScreen(
          currentUser = partialMod,
          repository = repo,
          onBackToMenu = {}
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("special_halloween_switch").performScrollTo().assertExists()
    composeTestRule.onNodeWithTag("special_autumn_switch").performScrollTo().assertExists()
    composeTestRule.onNodeWithTag("special_snow_switch").assertDoesNotExist()
    composeTestRule.onNodeWithTag("special_summer_switch").assertDoesNotExist()
    composeTestRule.onNodeWithTag("special_spring_switch").assertDoesNotExist()
  }

  @Test
  fun testSettingsSeasonalModesVisibilityDefaultOnAndReset() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GdzRepository(context)
    val student = User(
      id = 92,
      login = "seasons_student",
      firstName = "Даша",
      schoolClass = "8-Б",
      role = UserRole.STUDENT
    )

    repo.applySystemSettingsSnapshot(com.example.data.model.SystemSettings())
    composeTestRule.setContent {
      MyApplicationTheme {
        com.example.ui.screens.SettingsScreen(
          currentUser = student,
          repository = repo,
          onLogout = {}
        )
      }
    }
    composeTestRule.waitForIdle()

    // All 4 hidden when globally off
    composeTestRule.onNodeWithTag("settings_halloween_card").assertDoesNotExist()
    composeTestRule.onNodeWithTag("settings_summer_card").assertDoesNotExist()
    composeTestRule.onNodeWithTag("settings_spring_card").assertDoesNotExist()
    composeTestRule.onNodeWithTag("settings_autumn_card").assertDoesNotExist()

    // Global enable turns on all 4 cards and defaults per-user switches to ON
    repo.applySystemSettingsSnapshot(
      com.example.data.model.SystemSettings(
        halloweenEnabled = true,
        summerEnabled = true,
        springEnabled = true,
        autumnEnabled = true
      )
    )
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("settings_halloween_switch").performScrollTo().assertIsOn().performClick()
    composeTestRule.onNodeWithTag("settings_summer_switch").performScrollTo().assertIsOn().performClick()
    composeTestRule.onNodeWithTag("settings_spring_switch").performScrollTo().assertIsOn().performClick()
    composeTestRule.onNodeWithTag("settings_autumn_switch").performScrollTo().assertIsOn().performClick()
    composeTestRule.waitForIdle()

    assertFalse(repo.isUserHalloweenEnabled.value)
    assertFalse(repo.isUserSummerEnabled.value)
    assertFalse(repo.isUserSpringEnabled.value)
    assertFalse(repo.isUserAutumnEnabled.value)

    // Turning OFF then ON globally resets per-user prefs back to ON
    repo.applySystemSettingsSnapshot(com.example.data.model.SystemSettings())
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_halloween_card").assertDoesNotExist()

    repo.applySystemSettingsSnapshot(
      com.example.data.model.SystemSettings(
        halloweenEnabled = true,
        summerEnabled = true,
        springEnabled = true,
        autumnEnabled = true
      )
    )
    composeTestRule.waitForIdle()
    assertTrue(repo.isUserHalloweenEnabled.value)
    assertTrue(repo.isUserSummerEnabled.value)
    assertTrue(repo.isUserSpringEnabled.value)
    assertTrue(repo.isUserAutumnEnabled.value)
    composeTestRule.onNodeWithTag("settings_autumn_switch").performScrollTo().assertIsOn()
  }

  @Test
  fun testActiveSeasonalOverlaysMountAndSuppress() {
    val showAll = androidx.compose.runtime.mutableStateOf(true)
    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      MyApplicationTheme {
        androidx.compose.foundation.layout.Box(
          modifier = androidx.compose.ui.Modifier
        ) {
          com.example.ui.components.ActiveSeasonalOverlays(
            showSnow = showAll.value,
            showHalloween = showAll.value,
            showSummer = showAll.value,
            showSpring = showAll.value,
            showAutumn = showAll.value
          )
        }
      }
    }
    composeTestRule.mainClock.advanceTimeByFrame()
    composeTestRule.mainClock.advanceTimeByFrame()

    composeTestRule.onNodeWithTag("snowfall_overlay").assertExists()
    composeTestRule.onNodeWithTag("halloween_overlay").assertExists()
    composeTestRule.onNodeWithTag("summer_overlay").assertExists()
    composeTestRule.onNodeWithTag("spring_overlay").assertExists()
    composeTestRule.onNodeWithTag("autumn_overlay").assertExists()

    showAll.value = false
    composeTestRule.mainClock.advanceTimeByFrame()
    composeTestRule.onNodeWithTag("snowfall_overlay").assertDoesNotExist()
    composeTestRule.onNodeWithTag("halloween_overlay").assertDoesNotExist()
    composeTestRule.onNodeWithTag("summer_overlay").assertDoesNotExist()
    composeTestRule.onNodeWithTag("spring_overlay").assertDoesNotExist()
    composeTestRule.onNodeWithTag("autumn_overlay").assertDoesNotExist()
  }

  @Test
  fun testSupportSystemOrderingSignaturePermissionsAndAdminUi() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GdzRepository(context)

    // 1. Dropdown option ordering: Warnings FIRST -> Standard MIDDLE -> AI Chats LAST
    val warn1 = com.example.data.model.UserWarning(
      id = 10,
      userId = 7,
      reason = "Ошибочный варн",
      issuedByName = "Модератор",
      issuedAt = "2026-11-18 10:00:00"
    )
    val ai1 = com.example.data.model.AiChatSession(
      id = "chat-sup-1",
      ownerUserId = 7,
      title = "Спорная задача по алгебре"
    )
    val options = com.example.ui.screens.buildOrderedSupportReasonOptions(listOf(warn1), listOf(ai1))
    assertTrue(options.first() is com.example.ui.screens.SupportReasonOption.WarningOption)
    assertTrue(options.last() is com.example.ui.screens.SupportReasonOption.AiChatOption)
    val middle = options.subList(1, options.size - 1)
    assertTrue(middle.isNotEmpty())
    assertTrue(middle.all { it is com.example.ui.screens.SupportReasonOption.StandardOption })

    // 2. Signature enforcement
    assertEquals(
      "Пересмотрено | с уважением администрация GDZai",
      com.example.data.model.SupportReplyUtils.appendSignature("Пересмотрено")
    )
    assertEquals(
      "Пересмотрено | с уважением администрация GDZai",
      com.example.data.model.SupportReplyUtils.appendSignature("Пересмотрено | с уважением администрация GDZai")
    )

    // 3. Permissions: answerSupportTickets defaults to true in moderatorDefault, viewTechSupport defaults to false
    val modPerms = com.example.data.model.UserPermissions.moderatorDefault()
    assertTrue(modPerms.answerSupportTickets)
    assertFalse(modPerms.viewTechSupport)

    val supportStudent = User(
      id = 14,
      login = "support_student",
      role = UserRole.STUDENT,
      permissionsJson = com.example.data.model.UserPermissions(answerSupportTickets = true).toJson()
    )
    assertTrue(supportStudent.canAnswerSupportTickets())
    assertFalse(supportStudent.canViewTechSupport())
    assertTrue(supportStudent.hasAnyAdminHubAccess())

    // 4. SettingsScreen shows support mic button & AdminSupportScreen shows Жалобы (without Тех. раздел for student/mod without viewTechSupport)
    val tickets = listOf(
      com.example.data.model.SupportTicket(
        id = 1,
        authorId = 3,
        authorName = "Пётр Учеников",
        reasonCategory = "Предупреждение: Ошибочный варн",
        userMessage = "Не согласен с предупреждением",
        status = com.example.data.model.SupportTicketStatus.PENDING
      ),
      com.example.data.model.SupportTicket(
        id = 2,
        authorId = 4,
        authorName = "Анна Тех",
        reasonCategory = "Ошибка в работе приложения",
        userMessage = "Падает на экране профиля",
        status = com.example.data.model.SupportTicketStatus.TECH_SECTION
      )
    )

    composeTestRule.setContent {
      MyApplicationTheme {
        androidx.compose.foundation.layout.Column {
          com.example.ui.screens.AdminSupportScreen(
            currentUser = supportStudent,
            repository = repo,
            onBackToMenu = {},
            initialTickets = tickets
          )
        }
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Жалобы и поддержка", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("support_subtab_tech").assertDoesNotExist()
  }

  @Test
  fun testSettingsSupportMicButtonAndDeferredUpdateButton() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GdzRepository(context)
    val student = User(id = 70, login = "upd_stud", firstName = "Кира", schoolClass = "10-А")

    // Defer an update so Settings bottom reveals "Скачать обновление"
    val update = com.example.data.model.AppUpdateInfo(
      id = 9,
      versionCode = 3,
      versionName = "1.02",
      releaseNotes = "Добавлена система поддержки и чаты",
      allowLater = true
    )
    repo.deferUpdate(update)

    composeTestRule.setContent {
      MyApplicationTheme {
        com.example.ui.screens.SettingsScreen(
          currentUser = student,
          repository = repo,
          onLogout = {}
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("settings_support_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_download_update_button").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun testAppVersioningIncrementAndUpdatePromptDialog() {
    assertEquals("1.02", com.example.data.model.AppVersionUtils.formatNextVersionName("1.01"))
    assertEquals("1.03", com.example.data.model.AppVersionUtils.formatNextVersionName("1.02"))
    assertTrue(
      com.example.data.model.AppVersionUtils.isRemoteUpdateNewer(
        remoteVersionCode = 2,
        remoteVersionName = "1.02",
        localVersionCode = 1,
        localVersionName = "1.01"
      )
    )
    assertFalse(
      com.example.data.model.AppVersionUtils.isRemoteUpdateNewer(
        remoteVersionCode = 2,
        remoteVersionName = "1.01",
        localVersionCode = 2,
        localVersionName = "1.01"
      )
    )

    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GdzRepository(context)
    val update = com.example.data.model.AppUpdateInfo(
      id = 12,
      versionCode = 3,
      versionName = "1.02",
      releaseNotes = "Исправлены оффлайн PDF и добавлены чаты",
      allowLater = true
    )
    var deferredClicked = false

    composeTestRule.setContent {
      MyApplicationTheme {
        com.example.ui.screens.AppUpdatePromptDialog(
          updateInfo = update,
          repository = repo,
          onDismissDeferred = { deferredClicked = true }
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("update_download_now_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("update_release_notes_text").assertIsDisplayed()
    composeTestRule.onNodeWithTag("update_later_button").assertIsDisplayed().performClick()
    assertTrue(deferredClicked)
  }

  @Test
  fun testRussianLanguageVisualParsersAndCanvasCards() {
    val syntaxRaw = """
      Предложение: Солнце ярко освещает проснувшийся лес.
      Схема: [ — = ].
      Характеристика: Простое, повествовательное, невосклицательное, двусоставное, распространённое.
      Солнце | сущ. | подлежащее | что? | — | —
      ярко | нареч. | обстоятельство | как? | — | —
      освещает | глаг. | сказуемое | что делает? | — | —
      проснувшийся | прич. | определение | какой? | ПО | НАЧАЛО
      лес | сущ. | дополнение | что? | — | —
    """.trimIndent()

    val parsedSyntax = com.example.ui.components.parseRusSyntaxBlock(syntaxRaw)
    assertEquals(5, parsedSyntax.tokens.size)
    assertEquals(com.example.ui.components.SyntaxRole.SUBJECT, parsedSyntax.tokens[0].role)
    assertEquals(com.example.ui.components.SyntaxRole.ADVERBIAL, parsedSyntax.tokens[1].role)
    assertEquals(com.example.ui.components.SyntaxRole.PREDICATE, parsedSyntax.tokens[2].role)
    assertEquals(com.example.ui.components.SyntaxRole.ATTRIBUTE, parsedSyntax.tokens[3].role)
    assertEquals(com.example.ui.components.PhraseGroup.PARTICIPIAL, parsedSyntax.tokens[3].group)
    assertEquals(com.example.ui.components.SyntaxRole.OBJECT, parsedSyntax.tokens[4].role)

    val morphemeRaw = """
      Слово: пришкольный
      Часть речи: прилагательное
      при | приставка | да
      школь | корень | да
      н | суффикс | да
      ый | окончание | нет
    """.trimIndent()

    val parsedMorpheme = com.example.ui.components.parseRusMorphemeBlock(morphemeRaw)
    assertEquals("пришкольный", parsedMorpheme.word)
    assertEquals(4, parsedMorpheme.parts.size)
    assertEquals(com.example.ui.components.MorphemeKind.PREFIX, parsedMorpheme.parts[0].kind)
    assertEquals(com.example.ui.components.MorphemeKind.ROOT, parsedMorpheme.parts[1].kind)
    assertEquals(com.example.ui.components.MorphemeKind.SUFFIX, parsedMorpheme.parts[2].kind)
    assertEquals(com.example.ui.components.MorphemeKind.ENDING, parsedMorpheme.parts[3].kind)
    assertFalse(parsedMorpheme.parts[3].inStem)

    val parseRaw = """
      Тип: Морфологический разбор
      Слово: бежит
      Часть речи: глагол
      Начальная форма: бежать
      Лицо: 3-е лицо
      Вывод: Глагол I спр., наст. вр., ед. ч.
    """.trimIndent()
    val parsedCard = com.example.ui.components.parseRusParseBlock(parseRaw)
    assertEquals("бежит", parsedCard.subjectWord)
    assertTrue(parsedCard.items.isNotEmpty())

    // Verify RichMathMarkdownText embeds all 3 visual blocks cleanly without crash
    val combinedMarkdown = """
      ```rus_syntax
      $syntaxRaw
      ```

      ```rus_morpheme
      $morphemeRaw
      ```

      ```rus_parse
      $parseRaw
      ```
    """.trimIndent()

    composeTestRule.setContent {
      MyApplicationTheme {
        androidx.compose.foundation.layout.Column {
          com.example.ui.components.RichMathMarkdownText(rawText = combinedMarkdown)
        }
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("rus_syntax_card").assertExists()
    composeTestRule.onNodeWithTag("rus_morpheme_card").assertExists()
    composeTestRule.onNodeWithTag("rus_parse_card").assertExists()
    composeTestRule.onNodeWithText("Основа: пришкольн", useUnmergedTree = true).assertExists()
  }

  @Test
  fun testAiTutorRetryAndShareButtonsRendered() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GdzRepository(context)
    val student = User(id = 45, login = "retry_stud", firstName = "Саша", schoolClass = "10-А")

    val userMsg = com.example.data.model.AiMessage(
      id = "u-1",
      role = "user",
      content = "Разбери слово пришкольный",
      imageBase64 = "ZmFrZQ=="
    )
    val aiMsg = com.example.data.model.AiMessage(
      id = "a-1",
      role = "assistant",
      content = "Ответ модели"
    )
    val session = com.example.data.model.AiChatSession(
      id = "retry-chat-1",
      ownerUserId = 45,
      title = "Разбор слова",
      messages = listOf(userMsg, aiMsg)
    )
    com.example.data.ai.AiChatManager.openExistingChat(45, session)

    composeTestRule.setContent {
      MyApplicationTheme {
        com.example.ui.screens.AiTutorScreen(currentUser = student, repository = repo)
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("ai_retry_menu_a-1").assertExists().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("ai_retry_message_a-1").assertExists()
  }

  @Test
  fun testRoleBadgeVisibilityAndStealthHideLogic() {
    // Student never has badge
    assertEquals(
      null,
      com.example.data.model.RoleBadgeHelper.resolveBadge(UserRole.STUDENT, false, true)
    )
    // Visible Moderator -> MODERATOR visible to everyone
    val modVis = com.example.data.model.RoleBadgeHelper.resolveBadge(UserRole.MODERATOR, false, false)
    assertNotNull(modVis)
    assertEquals("MODERATOR", modVis!!.label)
    assertFalse(modVis.isAdminRole)
    assertFalse(modVis.isStealthHidden)

    // Hidden Moderator/Admin -> invisible to student & another moderator, visible ONLY to Admin
    assertEquals(
      null,
      com.example.data.model.RoleBadgeHelper.resolveBadge(UserRole.MODERATOR, true, viewerIsAdmin = false)
    )
    assertEquals(
      null,
      com.example.data.model.RoleBadgeHelper.resolveBadge(UserRole.ADMIN, true, viewerIsAdmin = false)
    )
    val adminSeesHiddenMod = com.example.data.model.RoleBadgeHelper.resolveBadge(
      UserRole.MODERATOR,
      targetHidePrefix = true,
      viewerIsAdmin = true
    )
    assertNotNull(adminSeesHiddenMod)
    assertEquals("MODERATOR", adminSeesHiddenMod!!.label)
    assertTrue(adminSeesHiddenMod.isStealthHidden)

    composeTestRule.setContent {
      MyApplicationTheme {
        androidx.compose.foundation.layout.Row {
          com.example.ui.components.RolePrefixBadge(
            targetRole = UserRole.ADMIN,
            targetHidePrefix = false,
            viewerIsAdmin = false
          )
          com.example.ui.components.RolePrefixBadge(
            targetRole = UserRole.MODERATOR,
            targetHidePrefix = true,
            viewerIsAdmin = true
          )
        }
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("role_badge_admin").assertIsDisplayed()
    composeTestRule.onNodeWithTag("role_badge_moderator").assertIsDisplayed()
    composeTestRule.onNodeWithTag("role_badge_hidden_cue").assertIsDisplayed()
  }

  @Test
  fun testSelfMinimumThreeCharsValidationAndAdminBypassGuards() {
    assertNotNull(com.example.data.model.AccountValidation.validateSelfLogin("ab"))
    assertEquals(null, com.example.data.model.AccountValidation.validateSelfLogin("abc"))
    assertNotNull(com.example.data.model.AccountValidation.validateSelfChatUsername("@xy"))
    assertEquals(null, com.example.data.model.AccountValidation.validateSelfChatUsername("@xyz"))

    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GdzRepository(context)
    val modActor = User(id = 2, login = "moder", role = UserRole.MODERATOR)
    kotlinx.coroutines.runBlocking {
      val shortReg = repo.register("ab", "Иван", "Петров", "10-А", "pass123")
      assertTrue(shortReg.isFailure)

      val modForce = repo.adminForceUpdateUser(
        actor = modActor,
        targetUserId = 10,
        login = "a",
        chatUsername = "b",
        firstName = "Олег",
        lastName = "Тест",
        schoolClass = "9-А",
        bio = "",
        clearAvatar = false,
        notificationMode = com.example.data.model.ForceEditNotificationMode.SILENT
      )
      assertTrue(modForce.isFailure)
    }
  }

  @Test
  fun testSettingsRolePrefixSwitchShownForModeratorAndHiddenForStudent() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GdzRepository(context)
    val mod = User(id = 21, login = "mod_vis", firstName = "Игорь", role = UserRole.MODERATOR, hideRolePrefix = true)
    val student = User(id = 22, login = "stud_vis", firstName = "Аня", role = UserRole.STUDENT)
    val shownUser = androidx.compose.runtime.mutableStateOf(mod)

    composeTestRule.setContent {
      MyApplicationTheme {
        com.example.ui.screens.SettingsScreen(
          currentUser = shownUser.value,
          repository = repo,
          onLogout = {}
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_hide_role_prefix_switch").performScrollTo().assertIsOn()
    composeTestRule.onNodeWithTag("role_badge_moderator").assertDoesNotExist() // viewerIsAdmin=false hides own hidden badge

    shownUser.value = student
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_hide_role_prefix_switch").assertDoesNotExist()
  }




  @Test
  fun testAdminUsersStrictModeratorIsolationForForceEdit() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GdzRepository(context)
    val adminActor = User(id = 1, login = "admin", firstName = "Админ", role = UserRole.ADMIN)
    val modActor = User(
      id = 2,
      login = "moder",
      firstName = "Модер",
      role = UserRole.MODERATOR,
      permissionsJson = com.example.data.model.UserPermissions.adminFull().toJson() // Even with all toggles, Mod must NEVER get Admin-only features!
    )
    val target = User(id = 15, login = "st15", firstName = "Иван", lastName = "Сидоров", schoolClass = "10-А")
    val viewer = androidx.compose.runtime.mutableStateOf(modActor)

    composeTestRule.setContent {
      MyApplicationTheme {
        com.example.ui.screens.UserAuditDetailDialog(
          targetUser = target,
          currentUser = viewer.value,
          repository = repo,
          initialOnlineSessions = emptyList(),
          onDismiss = {},
          onUserDataChanged = {}
        )
      }
    }
    composeTestRule.waitForIdle()

    // Moderator NEVER sees force-edit button
    composeTestRule.onNodeWithTag("admin_force_edit_user_button").assertDoesNotExist()

    // Admin sees force-edit button and can open dialog with 3 notification modes
    viewer.value = adminActor
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("admin_force_edit_user_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_force_edit_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("force_edit_mode_silent").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("force_edit_mode_rule_violation").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("force_edit_mode_standard").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun testAiPromptRouterSubjectIsolationAndProactiveRules() {
    val rusHistory = listOf(
      com.example.data.model.AiMessage(role = "user", content = "Сделай разбор предложения и словосочетаний: Тихий ветер колышет траву.")
    )
    val rusSys = com.example.data.ai.AiPromptRouter.buildSystemPrompt(rusHistory, com.example.data.model.AiResponseMode.DETAILED, false)
    assertTrue(rusSys.contains("Связи:"))
    assertTrue(rusSys.contains("местоимений", ignoreCase = true) || rusSys.contains("Местоимения"))
    assertFalse(rusSys.contains("ПРОВЕРЕННАЯ БАЗА КООРДИНАТ"))
    assertFalse(rusSys.contains("самопересеч"))

    val geoHistory = listOf(
      com.example.data.model.AiMessage(role = "user", content = "Покажи на карте Берингов пролив, Каспийское море и Антарктиду.")
    )
    val geoSys = com.example.data.ai.AiPromptRouter.buildSystemPrompt(geoHistory, com.example.data.model.AiResponseMode.BRIEF, false)
    assertTrue(geoSys.contains("geo_map"))
    assertTrue(geoSys.contains("ANTARCTICA"))
    assertTrue(geoSys.contains("ПРОВЕРЕННАЯ БАЗА КООРДИНАТ"))
    assertFalse(geoSys.contains("МОДУЛЬ РУССКИЙ ЯЗЫК"))

    val geomHistory = listOf(
      com.example.data.model.AiMessage(role = "user", content = "В треугольнике ABC угол C равен 90 градусов, катет AC = 6, найти гипотенузу.")
    )
    val geomSys = com.example.data.ai.AiPromptRouter.buildSystemPrompt(geomHistory, com.example.data.model.AiResponseMode.DETAILED, false)
    assertTrue(geomSys.contains("ПРОАКТИВНОЕ ПОСТРОЕНИЕ ЧЕРТЕЖА"))
    assertTrue(geomSys.contains("plt.show()"))
    assertFalse(geomSys.contains("ПРОВЕРЕННАЯ БАЗА КООРДИНАТ"))
    assertFalse(geomSys.contains("МОДУЛЬ РУССКИЙ ЯЗЫК"))

    val mathHistory = listOf(
      com.example.data.model.AiMessage(role = "user", content = "Реши уравнение 2x + 4 = 10")
    )
    val mathSys = com.example.data.ai.AiPromptRouter.buildSystemPrompt(mathHistory, com.example.data.model.AiResponseMode.BRIEF, false)
    assertTrue(mathSys.contains("КРАТКИЙ"))
    assertFalse(mathSys.contains("ПРОВЕРЕННАЯ БАЗА КООРДИНАТ"))
    assertFalse(mathSys.contains("МОДУЛЬ РУССКИЙ ЯЗЫК"))
  }

  @Test
  fun testRussianWordToWordArrowsAndCollocationRendering() {
    val rawWithArrows = """
      Заголовок: Синтаксический разбор со связями
      Предложение: Тихий ветер колышет высокую траву.
      Разбор:
      Тихий | прил. | определение | (какой?) | нет | нет
      ветер | сущ. | подлежащее | (что?) | нет | нет
      колышет | гл. | сказуемое | (что делает?) | нет | нет
      высокую | прил. | определение | (какую?) | нет | нет
      траву. | сущ. | дополнение | (что?) | нет | нет
      Связи:
      ветер -> Тихий | какой? | Согласование
      #3 -> #5 | что? | Управление
      траву -> высокую | какую? | Согласование
      Схема: [ ~~~ — = ~~~ - - ]
    """.trimIndent()

    val parsed = com.example.ui.components.parseRusSyntaxBlock(rawWithArrows)
    assertEquals(5, parsed.tokens.size)
    assertEquals(3, parsed.arrows.size)
    assertEquals(1, parsed.arrows[0].fromIndex)
    assertEquals(0, parsed.arrows[0].toIndex)
    assertEquals("какой?", parsed.arrows[0].question)
    assertEquals("Согласование", parsed.arrows[0].relationType)
    assertEquals(2, parsed.arrows[1].fromIndex)
    assertEquals(4, parsed.arrows[1].toIndex)

    val collocationRaw = """
      Словосочетание: тихим озером
      Связи:
      озером -> тихим | каким? | Согласование
    """.trimIndent()
    val parsedColl = com.example.ui.components.parseRusSyntaxBlock(collocationRaw)
    assertEquals("СЛОВОСОЧЕТАНИЕ", parsedColl.title)
    assertEquals(1, parsedColl.arrows.size)

    val markdown = """
      ```rus_syntax
      $rawWithArrows
      ```

      ```rus_collocation
      $collocationRaw
      ```
    """.trimIndent()

    composeTestRule.setContent {
      MyApplicationTheme {
        androidx.compose.foundation.layout.Column {
          com.example.ui.components.RichMathMarkdownText(rawText = markdown)
        }
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onAllNodesWithTag("rus_syntax_card").assertCountEquals(2)
    composeTestRule.onAllNodesWithTag("rus_syntax_arrows_canvas").assertCountEquals(2)
    composeTestRule.onAllNodesWithTag("rus_syntax_arrow_chip_0").assertCountEquals(2)
  }

  @Test
  @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
  fun testGeoMapAllSevenMapsAndCardRendering() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val vectors = com.example.data.geo.GeoVectorRepository.getWorldVectors(context)
    assertTrue("Expected real countries in vector asset", vectors.countries.size >= 200)
    assertTrue("Expected glaciated zones", vectors.glaciers.isNotEmpty())
    assertTrue("Expected lakes", vectors.lakes.isNotEmpty())

    // Gazetteer precision verification
    val bering = com.example.data.geo.GeoGazetteer.resolveCoordinates("Берингов пролив", null, null)!!
    assertEquals(-169.0f, bering.lon, 0.5f)
    assertEquals(65.8f, bering.lat, 0.5f)

    // Render all 7 maps and verify output dimensions + Antarctica white polar zone & Africa/Eurasia green land
    com.example.data.geo.GeoMapId.entries.forEach { mapId ->
      val sample = com.example.data.geo.ParsedGeoMap(
        mapId = mapId,
        title = "Тест: ${mapId.titleRu}",
        markers = listOf(
          com.example.data.geo.GeoMapMarker(1, "Москва", com.example.data.geo.GeoObjectKind.CITY, 37.62f, 55.75f),
          com.example.data.geo.GeoMapMarker(2, "станция Восток", com.example.data.geo.GeoObjectKind.STATION, 106.83f, -78.46f)
        ),
        highlightedCountries = listOf("Россия")
      )
      val rendered = com.example.data.geo.GeoMapRenderer.render(context, sample, targetWidth = 720)
      assertEquals(mapId, rendered.mapId)
      assertTrue(rendered.bitmap.width == 720 && rendered.bitmap.height >= 350)

      if (mapId == com.example.data.geo.GeoMapId.ANTARCTICA) {
        // Center of Antarctica polar map is South Pole -> icy white
        val centerPx = rendered.bitmap.getPixel(rendered.bitmap.width / 2, rendered.bitmap.height / 2)
        val r = android.graphics.Color.red(centerPx)
        val g = android.graphics.Color.green(centerPx)
        val b = android.graphics.Color.blue(centerPx)
        assertTrue("South pole should be polar white/ice, got ($r,$g,$b)", r > 200 && g > 200 && b > 200)
      }
    }

    val geoMarkdown = """
      ```geo_map
      Карта: EURASIA
      Заголовок: Главные проливы и города
      Границы: Россия
      Метки:
      1 | Берингов пролив | пролив | -169.0 | 65.8
      2 | Москва | город | 37.62 | 55.75
      ```
    """.trimIndent()

    assertEquals("[Географическая карта]", com.example.ui.components.stripPythonCodeBlocksForCopy(geoMarkdown))

    composeTestRule.setContent {
      MyApplicationTheme {
        androidx.compose.foundation.layout.Column {
          com.example.ui.components.RichMathMarkdownText(rawText = geoMarkdown)
        }
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("geo_map_card").assertExists()
    composeTestRule.onNodeWithTag("geo_map_legend_1").assertExists()
    composeTestRule.onNodeWithTag("geo_map_legend_2").assertExists()
  }

  @Test
  fun testGDZaiBrandingCleanUserLabelsAndModeratorSelfTicketBlocked() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GdzRepository(context)

    // 1. Verify GDZai branding across resources, prompts, and support signature
    assertEquals("GDZai", context.getString(R.string.app_name))
    assertEquals("| с уважением администрация GDZai", com.example.data.model.SupportReplyUtils.SIGNATURE)
    val routedPrompt = com.example.data.ai.AiPromptRouter.assemblePrompt(
      domains = setOf(com.example.data.ai.AiSubjectDomain.GENERAL),
      mode = com.example.data.model.AiResponseMode.DETAILED,
      enhancedAi = false,
      isBlindPhoto = false
    )
    assertTrue(routedPrompt.contains("GDZai"))
    assertFalse(routedPrompt.contains("GDZ70"))

    // 2. Repository blocks non-admin (moderator / support helper) from opening or resolving own complaint
    val moderator = User(
      id = 42,
      login = "mod_42",
      firstName = "Артём",
      lastName = "Модеров",
      role = UserRole.MODERATOR,
      permissionsJson = com.example.data.model.UserPermissions.moderatorDefault().toJson()
    )
    val admin = User(
      id = 1,
      login = "admin",
      firstName = "Главный",
      lastName = "Админ",
      role = UserRole.ADMIN
    )
    val ownTicket = com.example.data.model.SupportTicket(
      id = 101,
      authorId = moderator.id,
      authorName = "Артём Модеров",
      authorLogin = "mod_42",
      authorClass = "10-А",
      reasonCategory = "Ошибка в материале или ответах",
      userMessage = "Моя жалоба от модератора",
      status = com.example.data.model.SupportTicketStatus.PENDING
    )
    val otherTicket = com.example.data.model.SupportTicket(
      id = 102,
      authorId = 99,
      authorName = "Олег Ученик",
      authorLogin = "oleg",
      authorClass = "9-Б",
      reasonCategory = "Вопрос по материалу",
      userMessage = "Чужая жалоба",
      status = com.example.data.model.SupportTicketStatus.IN_REVIEW
    )

    kotlinx.coroutines.runBlocking {
      val openOwnRes = repo.openSupportTicketForReview(moderator, ownTicket)
      assertTrue(openOwnRes.isFailure)
      assertTrue(
        openOwnRes.exceptionOrNull()?.message?.contains("собственную жалобу", ignoreCase = true) == true
      )

      val resolveOwnRes = repo.resolveSupportTicket(
        actor = moderator,
        ticketId = ownTicket.id,
        newStatus = com.example.data.model.SupportTicketStatus.APPROVED,
        replyText = "Одобрено",
        ticketAuthorId = ownTicket.authorId
      )
      assertTrue(resolveOwnRes.isFailure)

      // Moderator CAN still open another user's IN_REVIEW ticket
      val openOtherRes = repo.openSupportTicketForReview(moderator, otherTicket)
      assertTrue(openOtherRes.isSuccess)

      // Admin is NOT blocked on their own ticket
      val adminOwnTicket = ownTicket.copy(authorId = admin.id, status = com.example.data.model.SupportTicketStatus.IN_REVIEW)
      assertTrue(repo.openSupportTicketForReview(admin, adminOwnTicket).isSuccess)
    }

    // 3. UI verification: AdminSupportScreen marks moderator's own ticket locked and blocks opening dialog
    composeTestRule.setContent {
      MyApplicationTheme {
        androidx.compose.foundation.layout.Column {
          com.example.ui.screens.AdminSupportScreen(
            currentUser = moderator,
            repository = repo,
            onBackToMenu = {},
            initialTickets = listOf(ownTicket, otherTicket)
          )
        }
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("support_own_ticket_locked_${ownTicket.id}", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("support_own_ticket_locked_${otherTicket.id}", useUnmergedTree = true).assertDoesNotExist()
    composeTestRule.onNodeWithTag("staff_support_ticket_${ownTicket.id}").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("support_staff_action_notice", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("staff_support_approve_button").assertDoesNotExist()
  }

  @Test
  fun testSettingsAndPlotCardHideDeveloperTerms() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = GdzRepository(context)
    val student = User(id = 71, login = "clean_ui", firstName = "Никита", schoolClass = "9-А")

    composeTestRule.setContent {
      MyApplicationTheme {
        com.example.ui.screens.SettingsScreen(
          currentUser = student,
          repository = repo,
          onLogout = {}
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Полупрозрачное оформление", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Эффект жидкого стекла", substring = true, useUnmergedTree = true).assertDoesNotExist()
  }
}
