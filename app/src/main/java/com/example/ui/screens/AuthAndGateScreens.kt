package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalNovaStrings
import com.example.core.model.NovaThemeStyle
import com.example.core.model.OrbVisualState
import com.example.data.local.NovaSettingsState
import com.example.data.sync.UserAccountDoc
import com.example.ui.components.Nova3DOrb
import com.example.ui.components.NovaGlassCard
import com.example.ui.theme.LocalNovaPalette

@Composable
fun ThemeSelectorStrip(
  selectedTheme: NovaThemeStyle,
  language: AppLanguage,
  onSelectTheme: (NovaThemeStyle) -> Unit,
  modifier: Modifier = Modifier,
) {
  val isArabic = language == AppLanguage.AR
  val palette = LocalNovaPalette.current
  Row(
    modifier = modifier.horizontalScroll(rememberScrollState()),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector = Icons.Rounded.Palette,
      contentDescription = null,
      tint = palette.accentSecondary,
      modifier = Modifier.size(18.dp),
    )
    NovaThemeStyle.entries.forEach { style ->
      FilterChip(
        selected = selectedTheme == style,
        onClick = { onSelectTheme(style) },
        label = { Text(if (isArabic) style.labelAr else style.labelEn) },
        modifier = Modifier.testTag("theme_chip_${style.id}"),
      )
    }
  }
}

@Composable
fun SignInGateScreen(
  settings: NovaSettingsState,
  isBusy: Boolean,
  onToggleLanguage: () -> Unit,
  onSelectTheme: (NovaThemeStyle) -> Unit,
  onSignInGoogle: (Activity) -> Unit,
) {
  val strings = LocalNovaStrings.current
  val palette = LocalNovaPalette.current
  val context = LocalContext.current
  val isArabic = settings.language == AppLanguage.AR

  Box(
    modifier = Modifier.fillMaxSize().padding(18.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier =
        Modifier
          .widthIn(max = 560.dp)
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
      ) {
        AssistChip(
          onClick = onToggleLanguage,
          label = { Text(if (isArabic) "EN" else "عربي") },
          leadingIcon = {
            Icon(Icons.Rounded.Translate, contentDescription = strings.languageToggle, modifier = Modifier.size(16.dp))
          },
          modifier = Modifier.testTag("signin_lang_toggle"),
        )
      }

      Nova3DOrb(
        orbState = if (isBusy) OrbVisualState.THINKING else OrbVisualState.IDLE,
        sizeDp = 168.dp,
        onClick = {},
        modifier = Modifier.testTag("signin_3d_orb"),
      )

      Text(
        text = strings.appBrand,
        style = MaterialTheme.typography.headlineLarge,
        color = palette.textPrimary,
      )
      Text(
        text = strings.tagline,
        style = MaterialTheme.typography.labelLarge,
        color = palette.accentSecondary,
      )

      ThemeSelectorStrip(
        selectedTheme = settings.themeStyle,
        language = settings.language,
        onSelectTheme = onSelectTheme,
      )

      NovaGlassCard(highlighted = true, modifier = Modifier.fillMaxWidth()) {
        Text(
          text = strings.signInGoogleRequired,
          style = MaterialTheme.typography.titleLarge,
          color = palette.accentSecondary,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = strings.signInGoogleSubtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = palette.textMuted,
        )
        Spacer(modifier = Modifier.height(12.dp))

        Surface(
          shape = RoundedCornerShape(14.dp),
          color = palette.accentPrimaryContainer,
          border = BorderStroke(1.dp, palette.accentPrimary.copy(alpha = 0.4f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(Icons.Rounded.CardGiftcard, contentDescription = null, tint = palette.warning)
            Text(
              text =
                if (isArabic) "هدية الترحيب: +50 نقطة فور التسجيل + 50 نقطة عن دعوة شخصين فأكثر"
                else "Welcome Gift: +50 Points on sign-in + 50 Points for 2+ friend invites",
              style = MaterialTheme.typography.labelLarge,
              color = palette.textPrimary,
            )
          }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Button(
          onClick = {
            val act = context as? Activity
            if (act != null && !isBusy) onSignInGoogle(act)
          },
          enabled = !isBusy,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = palette.accentPrimary,
              contentColor = palette.onAccentPrimary,
            ),
          modifier = Modifier.fillMaxWidth().height(52.dp).testTag("google_signin_gate_btn"),
        ) {
          if (isBusy) {
            CircularProgressIndicator(
              modifier = Modifier.size(22.dp),
              color = palette.onAccentPrimary,
              strokeWidth = 2.5.dp,
            )
          } else {
            Icon(Icons.Rounded.AccountCircle, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(strings.signInGoogleButton, style = MaterialTheme.typography.titleMedium)
          }
        }
      }

      NovaGlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(Icons.Rounded.Lock, contentDescription = null, tint = palette.success)
          Text(
            text = strings.localDbPrivacyNotice,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textMuted,
          )
        }
      }
    }
  }
}

@Composable
fun ApprovalGateScreen(
  settings: NovaSettingsState,
  account: UserAccountDoc?,
  email: String?,
  onToggleLanguage: () -> Unit,
  onSelectTheme: (NovaThemeStyle) -> Unit,
  onSaveAccessNote: (String) -> Unit,
  onApplyReferralCode: (String) -> Unit,
  onSignOut: () -> Unit,
) {
  val strings = LocalNovaStrings.current
  val palette = LocalNovaPalette.current
  val clipboard = LocalClipboardManager.current
  val context = LocalContext.current
  val isArabic = settings.language == AppLanguage.AR
  val isBanned = account?.isBanned == true

  var noteInput by remember(account?.accessNote) { mutableStateOf(account?.accessNote.orEmpty()) }
  var friendCodeInput by remember { mutableStateOf("") }

  Box(
    modifier = Modifier.fillMaxSize().padding(18.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier =
        Modifier
          .widthIn(max = 580.dp)
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        AssistChip(
          onClick = onToggleLanguage,
          label = { Text(if (isArabic) "EN" else "عربي") },
          leadingIcon = { Icon(Icons.Rounded.Translate, contentDescription = null, modifier = Modifier.size(16.dp)) },
        )
        OutlinedButton(onClick = onSignOut, modifier = Modifier.testTag("gate_signout_btn")) {
          Icon(Icons.Rounded.Logout, contentDescription = null, tint = palette.warning, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(strings.signOutButton, color = palette.warning)
        }
      }

      ThemeSelectorStrip(
        selectedTheme = settings.themeStyle,
        language = settings.language,
        onSelectTheme = onSelectTheme,
      )

      NovaGlassCard(highlighted = true, modifier = Modifier.fillMaxWidth()) {
        Column(
          modifier = Modifier.fillMaxWidth(),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Icon(
            imageVector = if (isBanned) Icons.Rounded.Block else Icons.Rounded.HourglassTop,
            contentDescription = null,
            tint = if (isBanned) palette.error else palette.warning,
            modifier = Modifier.size(48.dp),
          )
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = if (isBanned) strings.bannedAccount else strings.approvalGateTitle,
            style = MaterialTheme.typography.headlineSmall,
            color = if (isBanned) palette.error else palette.accentSecondary,
            textAlign = TextAlign.Center,
          )
          if (!email.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = email, style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
          }
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = if (isBanned) strings.approvalBannedMessage else strings.approvalPendingMessage,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textMuted,
            textAlign = TextAlign.Center,
          )
        }
      }

      if (account != null && !isBanned) {
        NovaGlassCard(modifier = Modifier.fillMaxWidth()) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column {
              Text(strings.pointsLabel, style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
              Text(
                text = "${account.points} PTS",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = palette.warning,
              )
            }
            Column(horizontalAlignment = Alignment.End) {
              Text(strings.yourReferralCode, style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
              Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                  text = account.referralCode,
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                  color = palette.accentSecondary,
                )
                IconButton(onClick = { clipboard.setText(AnnotatedString(account.referralCode)) }) {
                  Icon(Icons.Rounded.ContentCopy, contentDescription = strings.copy, tint = palette.accentSecondary)
                }
                IconButton(
                  onClick = {
                    val shareIntent =
                      Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(
                          Intent.EXTRA_TEXT,
                          "NOVA AI Referral Code: ${account.referralCode}",
                        )
                      }
                    context.startActivity(Intent.createChooser(shareIntent, strings.share))
                  },
                ) {
                  Icon(Icons.Rounded.Share, contentDescription = strings.share, tint = palette.accentPrimary)
                }
              }
            }
          }
          Spacer(modifier = Modifier.height(4.dp))
          Text(strings.referralRuleText, style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
        }

        if (account.referredByCode.isNullOrBlank()) {
          NovaGlassCard(modifier = Modifier.fillMaxWidth()) {
            Text(strings.enterFriendCodeHint, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              OutlinedTextField(
                value = friendCodeInput,
                onValueChange = { friendCodeInput = it.uppercase() },
                singleLine = true,
                placeholder = { Text("NOVA...") },
                modifier = Modifier.weight(1f),
              )
              Button(
                onClick = {
                  if (friendCodeInput.isNotBlank()) {
                    onApplyReferralCode(friendCodeInput)
                    friendCodeInput = ""
                  }
                }
              ) {
                Text(strings.applyCodeButton)
              }
            }
          }
        }

        NovaGlassCard(modifier = Modifier.fillMaxWidth()) {
          OutlinedTextField(
            value = noteInput,
            onValueChange = { noteInput = it },
            label = { Text(strings.approvalNoteHint) },
            maxLines = 3,
            modifier = Modifier.fillMaxWidth(),
          )
          Spacer(modifier = Modifier.height(8.dp))
          Button(
            onClick = { onSaveAccessNote(noteInput) },
            modifier = Modifier.fillMaxWidth().testTag("gate_send_note_btn"),
          ) {
            Text(strings.saveNoteButton)
          }
        }
      }
    }
  }
}

@Composable
fun WelcomeBonusDialog(
  account: UserAccountDoc,
  language: AppLanguage,
  onApplyReferralCode: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val strings = LocalNovaStrings.current
  val palette = LocalNovaPalette.current
  val clipboard = LocalClipboardManager.current
  val isArabic = language == AppLanguage.AR
  var friendCode by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = palette.glass,
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(Icons.Rounded.CardGiftcard, contentDescription = null, tint = palette.warning)
        Text(strings.welcomeTitle, color = palette.accentSecondary)
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = palette.accentPrimaryContainer,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = strings.welcomeBonusHeadline,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = palette.warning,
            modifier = Modifier.padding(12.dp),
          )
        }
        Text(
          text = strings.welcomeBonusSubtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = palette.textMuted,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text(strings.yourReferralCode, style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
            Text(
              text = account.referralCode,
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
              color = palette.accentSecondary,
            )
          }
          IconButton(onClick = { clipboard.setText(AnnotatedString(account.referralCode)) }) {
            Icon(Icons.Rounded.ContentCopy, contentDescription = strings.copy, tint = palette.accentSecondary)
          }
        }
        if (account.referredByCode.isNullOrBlank()) {
          OutlinedTextField(
            value = friendCode,
            onValueChange = { friendCode = it.uppercase() },
            label = { Text(strings.enterFriendCodeHint) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          if (friendCode.isNotBlank()) {
            OutlinedButton(
              onClick = {
                onApplyReferralCode(friendCode)
                friendCode = ""
              },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(if (isArabic) "تفعيل كود الصديق" else "Apply Friend's Code")
            }
          }
        }
      }
    },
    confirmButton = {
      Button(onClick = onDismiss, modifier = Modifier.testTag("welcome_continue_btn")) {
        Text(strings.continueButton)
      }
    },
  )
}
