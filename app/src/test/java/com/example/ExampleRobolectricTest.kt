package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.core.app.ApplicationProvider
import com.example.core.i18n.AppLanguage
import com.example.core.model.NovaAdminConstants
import com.example.core.model.NovaThemeStyle
import com.example.core.model.OrbVisualState
import com.example.core.model.RouterMode
import com.example.core.security.AppFingerprintHelper
import com.example.core.security.AppSigningInfo
import com.example.data.local.NovaSettingsState
import com.example.data.sync.RechargeCardDoc
import com.example.data.sync.ReferralRecordDoc
import com.example.data.sync.UserAccountDoc
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.ApprovalGateScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SignInGateScreen
import com.example.ui.theme.NovaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun appName_and_rtlDefaultsAreConfigured() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Nova AI", appName)
    assertEquals("ar", AppLanguage.AR.code)
  }

  @Test
  fun homeScreen_rendersBrandOrbAndTogglesRouterMode() {
    var selectedMode = RouterMode.AUTO
    var langToggled = false
    var pickedTheme = NovaThemeStyle.NIGHT
    composeTestRule.setContent {
      NovaTheme(language = AppLanguage.AR, themeStyle = pickedTheme) {
        HomeScreen(
          settings = NovaSettingsState(language = AppLanguage.AR, routerMode = RouterMode.AUTO, themeStyle = pickedTheme),
          userAccount =
            UserAccountDoc(
              userId = "u1",
              displayName = "Admin",
              email = NovaAdminConstants.ADMIN_EMAIL,
              role = "ADMIN",
              status = "APPROVED",
              proActive = true,
              points = 50L,
              referralCode = "NOVA1234ABCD",
            ),
          isOnline = false,
          orbState = OrbVisualState.IDLE,
          rmsLevel = 0f,
          loadedLocalModelId = null,
          recentConversations = emptyList(),
          lifeItems = emptyList(),
          onToggleLanguage = { langToggled = true },
          onSelectTheme = { pickedTheme = it },
          onSelectRouterMode = { selectedMode = it },
          onOpenVoiceOverlay = {},
          onOpenChat = {},
          onNavigate = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_3d_orb").assertIsDisplayed()
    composeTestRule.onNodeWithTag("home_voice_chat_btn").assertIsDisplayed()
    composeTestRule.onNodeWithTag("home_text_chat_btn").assertIsDisplayed()
    composeTestRule.onNodeWithTag("home_language_toggle").performClick()
    composeTestRule.onNodeWithTag("home_lazy_list").performScrollToIndex(1)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("router_chip_LOCAL").performClick()

    assertEquals(RouterMode.LOCAL, selectedMode)
    assertTrue(langToggled)
  }

  @Test
  fun signInGateScreen_rendersGoogleSignInAndSwitchesThemes() {
    var currentTheme = NovaThemeStyle.NIGHT
    composeTestRule.setContent {
      NovaTheme(language = AppLanguage.AR, themeStyle = currentTheme) {
        SignInGateScreen(
          settings = NovaSettingsState(language = AppLanguage.AR, themeStyle = currentTheme),
          isBusy = false,
          onToggleLanguage = {},
          onSelectTheme = { currentTheme = it },
          onSignInGoogle = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("theme_chip_NIGHT").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("theme_chip_DAY").performScrollTo().assertIsDisplayed().performClick()
    composeTestRule.onNodeWithTag("theme_chip_EMERALD").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("theme_chip_GOLD").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("google_signin_gate_btn").performScrollTo().assertIsDisplayed()
    assertEquals(NovaThemeStyle.DAY, currentTheme)
  }

  @Test
  fun approvalGateScreen_showsPendingPointsAndReferralCode() {
    var signedOut = false
    composeTestRule.setContent {
      NovaTheme(language = AppLanguage.AR, themeStyle = NovaThemeStyle.EMERALD) {
        ApprovalGateScreen(
          settings = NovaSettingsState(language = AppLanguage.AR, themeStyle = NovaThemeStyle.EMERALD),
          account =
            UserAccountDoc(
              userId = "u2",
              displayName = "Pending User",
              email = "user@example.com",
              role = "USER",
              status = "PENDING",
              points = 50L,
              welcomeBonusClaimed = true,
              referralCode = "NOVA9988XYZW",
            ),
          email = "user@example.com",
          onToggleLanguage = {},
          onSelectTheme = {},
          onSaveAccessNote = {},
          onApplyReferralCode = {},
          onSignOut = { signedOut = true },
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("50 PTS").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("NOVA9988XYZW").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("gate_signout_btn").performScrollTo().performClick()
    assertTrue(signedOut)
  }

  @Test
  fun adminDashboardScreen_rendersTabsAndFingerprints() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val signing = AppFingerprintHelper.readSigningInfo(context)
    assertTrue(signing.packageName.isNotBlank())

    composeTestRule.setContent {
      NovaTheme(language = AppLanguage.EN, themeStyle = NovaThemeStyle.GOLD) {
        AdminDashboardScreen(
          language = AppLanguage.EN,
          users =
            listOf(
              UserAccountDoc(
                userId = "pending_1",
                displayName = "Sara",
                email = "sara@example.com",
                role = "USER",
                status = "PENDING",
                points = 50L,
                referralCode = "NOVASARA1234",
              )
            ),
          cards =
            listOf(
              RechargeCardDoc(
                code = "NOVA-ABCD-1234",
                pointsValue = 100L,
                grantsPro = true,
                status = "AVAILABLE",
              )
            ),
          referrals =
            listOf(
              ReferralRecordDoc(
                referredUid = "r1",
                referredName = "Ali",
                codeUsed = "NOVASARA1234",
                inviterReferralNumber = 2L,
                bonusAwardedToInviter = 50L,
              )
            ),
          signingInfo =
            AppSigningInfo(
              packageName = "com.aistudio.novaai.k7m4xp",
              sha1List = listOf("AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD"),
              sha256List = listOf("11:22:33:44:55:66:77:88:99:00:AA:BB:CC:DD:EE:FF:11:22:33:44:55:66:77:88:99:00:AA:BB:CC:DD:EE:FF"),
            ),
          onApproveUser = {},
          onBanUser = {},
          onTogglePro = { _, _ -> },
          onSetPoints = { _, _ -> },
          onSetQuota = { _, _ -> },
          onResetUsage = {},
          onCreateCard = { _, _, _ -> },
          onToggleCardDisabled = { _, _ -> },
          onNotify = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_users_list").assertIsDisplayed()
    composeTestRule.onNodeWithText("Top-Up Cards").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_cards_list").assertIsDisplayed()
    composeTestRule.onNodeWithText("Firebase SHA").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_fingerprints_list").assertIsDisplayed()
    composeTestRule.onNodeWithText("com.aistudio.novaai.k7m4xp").performScrollTo().assertIsDisplayed()
  }
}
