package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalNovaStrings
import com.example.core.model.MemoryConsentPolicy
import com.example.core.model.NovaThemeStyle
import com.example.core.model.RouterMode
import com.example.data.cloud.CloudCapabilities
import com.example.data.local.NovaSettingsState
import com.example.data.local.UsageLogEntity
import com.example.data.sync.ReferralRecordDoc
import com.example.data.sync.UserAccountDoc
import com.example.ui.components.NovaGlassCard
import com.example.ui.theme.LocalNovaPalette
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
  settings: NovaSettingsState,
  authUser: FirebaseUser?,
  userAccount: UserAccountDoc?,
  myReferrals: List<ReferralRecordDoc>,
  backendCapabilities: CloudCapabilities?,
  usageLogs: List<UsageLogEntity>,
  onSaveCloudConfig: (String, String) -> Unit,
  onProbeBackend: () -> Unit,
  onSelectRouterMode: (RouterMode) -> Unit,
  onSelectTheme: (NovaThemeStyle) -> Unit,
  onSetWebSearchEnabled: (Boolean) -> Unit,
  onToggleLanguage: () -> Unit,
  onUpdateVoiceSettings: (String, Float) -> Unit,
  onSetSoundEffects: (Boolean) -> Unit,
  onSetMemoryPolicy: (MemoryConsentPolicy) -> Unit,
  onRedeemCard: (String) -> Unit,
  onApplyReferralCode: (String) -> Unit,
  onSignOut: () -> Unit,
  onExportJson: suspend () -> String,
  onClearLogs: () -> Unit,
  onNotify: (String) -> Unit,
) {
  val strings = LocalNovaStrings.current
  val palette = LocalNovaPalette.current
  val isArabic = settings.language == AppLanguage.AR
  val context = LocalContext.current
  val clipboard = LocalClipboardManager.current
  val scope = rememberCoroutineScope()

  var proxyUrlInput by remember(settings.backendProxyUrl) { mutableStateOf(settings.backendProxyUrl) }
  var cloudModelInput by remember(settings.cloudModelId) { mutableStateOf(settings.cloudModelId) }
  var rateSlider by remember(settings.voiceSpeechRate) { mutableFloatStateOf(settings.voiceSpeechRate) }
  var cardCodeInput by remember { mutableStateOf("") }
  var referralInput by remember { mutableStateOf("") }

  LazyColumn(
    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
    contentPadding = PaddingValues(bottom = 84.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    item {
      Text(
        text = strings.settingsTitle,
        style = MaterialTheme.typography.headlineMedium,
        color = palette.textPrimary,
        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
      )
    }

    // Account Wallet, Points, Card Redemption & Referrals
    if (userAccount != null) {
      item {
        NovaGlassCard(highlighted = true, modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(strings.walletTitle, style = MaterialTheme.typography.titleMedium, color = palette.accentSecondary)
              Text(
                text = "${userAccount.displayName} (${authUser?.email ?: userAccount.email.orEmpty()})",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted,
              )
            }
            if (userAccount.proActive) {
              Text(
                text = "★ PRO",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.warning,
              )
            }
          }

          Spacer(modifier = Modifier.height(10.dp))

          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
              Text(strings.pointsLabel, style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
              Text(
                text = "${userAccount.points} PTS",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = palette.warning,
              )
            }
            Column(horizontalAlignment = Alignment.End) {
              Text(strings.aiUsageLabel, style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
              Text(
                text =
                  if (userAccount.proActive || userAccount.isAdmin) "${userAccount.aiRequestsUsed} / ∞"
                  else "${userAccount.aiRequestsUsed} / ${userAccount.aiQuotaLimit}",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = palette.accentSecondary,
              )
            }
          }

          Spacer(modifier = Modifier.height(10.dp))
          Text(strings.redeemCardTitle, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
          Spacer(modifier = Modifier.height(6.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            OutlinedTextField(
              value = cardCodeInput,
              onValueChange = { cardCodeInput = it.uppercase() },
              placeholder = { Text(strings.redeemCardHint) },
              singleLine = true,
              modifier = Modifier.weight(1f).testTag("settings_redeem_card_input"),
            )
            Button(
              onClick = {
                if (cardCodeInput.isNotBlank()) {
                  onRedeemCard(cardCodeInput)
                  cardCodeInput = ""
                }
              },
              modifier = Modifier.testTag("settings_redeem_card_btn"),
            ) {
              Text(strings.redeemCardButton)
            }
          }

          Spacer(modifier = Modifier.height(12.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(strings.yourReferralCode, style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
              Text(
                text = "${userAccount.referralCode} (${if (isArabic) "الدعوات" else "Invites"}: ${userAccount.referralCount})",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.accentSecondary,
              )
            }
            IconButton(
              onClick = {
                clipboard.setText(AnnotatedString(userAccount.referralCode))
                onNotify(if (isArabic) "تم نسخ كود الدعوة" else "Referral code copied")
              }
            ) {
              Icon(Icons.Rounded.ContentCopy, contentDescription = strings.copy, tint = palette.accentSecondary)
            }
            IconButton(
              onClick = {
                val intent =
                  Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, "Join NOVA AI with code: ${userAccount.referralCode}")
                  }
                context.startActivity(Intent.createChooser(intent, strings.share))
              }
            ) {
              Icon(Icons.Rounded.Share, contentDescription = strings.share, tint = palette.accentPrimary)
            }
          }
          Text(strings.referralRuleText, style = MaterialTheme.typography.bodySmall, color = palette.textMuted)

          if (myReferrals.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            myReferrals.take(3).forEach { r ->
              Text(
                text = "• ${r.referredName} (#${r.inviterReferralNumber}) -> +${r.bonusAwardedToInviter} PTS",
                style = MaterialTheme.typography.labelSmall,
                color = if (r.bonusAwardedToInviter > 0) palette.success else palette.textMuted,
              )
            }
          }

          if (userAccount.referredByCode.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              OutlinedTextField(
                value = referralInput,
                onValueChange = { referralInput = it.uppercase() },
                placeholder = { Text(strings.enterFriendCodeHint) },
                singleLine = true,
                modifier = Modifier.weight(1f),
              )
              OutlinedButton(
                onClick = {
                  if (referralInput.isNotBlank()) {
                    onApplyReferralCode(referralInput)
                    referralInput = ""
                  }
                }
              ) {
                Icon(Icons.Rounded.CardGiftcard, contentDescription = null, tint = palette.warning)
                Spacer(modifier = Modifier.width(4.dp))
                Text(strings.applyCodeButton, color = palette.warning)
              }
            }
          }

          Spacer(modifier = Modifier.height(10.dp))
          OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth().testTag("settings_signout_btn")) {
            Icon(Icons.Rounded.Logout, contentDescription = null, tint = palette.warning)
            Spacer(modifier = Modifier.width(6.dp))
            Text(strings.signOutButton, color = palette.warning)
          }
        }
      }
    }

    // 3D Theme & Language & Router
    item {
      NovaGlassCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
        Text(strings.themeSelectorLabel, style = MaterialTheme.typography.titleMedium, color = palette.accentSecondary)
        Spacer(modifier = Modifier.height(6.dp))
        ThemeSelectorStrip(
          selectedTheme = settings.themeStyle,
          language = settings.language,
          onSelectTheme = onSelectTheme,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(strings.routerModeLabel, style = MaterialTheme.typography.titleMedium, color = palette.accentSecondary)
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          RouterMode.entries.forEach { mode ->
            FilterChip(
              selected = settings.routerMode == mode,
              onClick = { onSelectRouterMode(mode) },
              label = { Text(mode.id) },
            )
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = if (isArabic) "تفعيل بحث الويب الآمن" else "Enable Secure Web Search",
            color = palette.textPrimary,
          )
          Switch(checked = settings.webSearchEnabled, onCheckedChange = onSetWebSearchEnabled)
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
          onClick = onToggleLanguage,
          modifier = Modifier.fillMaxWidth().testTag("settings_lang_btn"),
        ) {
          Icon(Icons.Rounded.Translate, contentDescription = null, tint = palette.accentSecondary)
          Spacer(modifier = Modifier.width(8.dp))
          Text("${strings.languageToggle}: ${settings.language.displayLabel}", color = palette.accentSecondary)
        }
      }
    }

    // Cloud Gateway Config
    item {
      NovaGlassCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
        Text(
          text = if (isArabic) "إعدادات النموذج السحابي (Numes AI)" else "Cloud AI Proxy (Numes AI)",
          style = MaterialTheme.typography.titleMedium,
          color = palette.accentSecondary,
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
          value = proxyUrlInput,
          onValueChange = { proxyUrlInput = it },
          label = { Text("Backend Proxy URL") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("settings_backend_url"),
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
          value = cloudModelInput,
          onValueChange = { cloudModelInput = it },
          label = { Text("Cloud Model ID (Default: deepseek/deepseek-v4.1-flash:free)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("settings_model_id"),
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Button(
            onClick = { onSaveCloudConfig(proxyUrlInput, cloudModelInput) },
            colors = ButtonDefaults.buttonColors(containerColor = palette.accentPrimary, contentColor = palette.onAccentPrimary),
          ) {
            Text(if (isArabic) "حفظ الإعدادات" else "Save")
          }
          OutlinedButton(
            onClick = {
              onSaveCloudConfig(proxyUrlInput, cloudModelInput)
              onProbeBackend()
            },
            modifier = Modifier.testTag("settings_probe_btn"),
          ) {
            Icon(Icons.Rounded.NetworkCheck, contentDescription = null, tint = palette.accentSecondary)
            Spacer(modifier = Modifier.width(6.dp))
            Text(strings.testBackend, color = palette.accentSecondary)
          }
        }
        if (backendCapabilities != null) {
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text =
              "Provider: ${backendCapabilities.provider} • Streaming: ${backendCapabilities.streaming} • VisionDirect: ${backendCapabilities.visionDirect} • PaidFallback: ${backendCapabilities.paidFallbackAllowed}",
            style = MaterialTheme.typography.labelSmall,
            color = palette.success,
          )
        }
      }
    }

    // Voice & Sound Controls
    item {
      NovaGlassCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
        Text(
          text = if (isArabic) "الصوت والنطق" else "Voice & Speech",
          style = MaterialTheme.typography.titleMedium,
          color = palette.accentSecondary,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf("ar-SA", "en-US").forEach { tag ->
            FilterChip(
              selected = settings.voiceLanguageTag == tag,
              onClick = { onUpdateVoiceSettings(tag, rateSlider) },
              label = { Text(tag) },
            )
          }
        }
        Text(
          text =
            if (isArabic) "سرعة النطق: ${"%.1f".format(rateSlider)}x"
            else "Speech Rate: ${"%.1f".format(rateSlider)}x",
          style = MaterialTheme.typography.bodyMedium,
          color = palette.textMuted,
        )
        Slider(
          value = rateSlider,
          onValueChange = { rateSlider = it },
          onValueChangeFinished = { onUpdateVoiceSettings(settings.voiceLanguageTag, rateSlider) },
          valueRange = 0.6f..1.8f,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = if (isArabic) "المؤثرات الصوتية الخفيفة" else "Subtle Audio Feedback",
            color = palette.textPrimary,
          )
          Switch(checked = settings.soundEffectsEnabled, onCheckedChange = onSetSoundEffects)
        }
      }
    }

    // Strictly Local DB Privacy & Memory Consent
    item {
      NovaGlassCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Rounded.Lock, contentDescription = null, tint = palette.success)
          Text(
            text = if (isArabic) "خصوصية قواعد البيانات المحلية" else "Strictly Local Database Privacy",
            style = MaterialTheme.typography.titleMedium,
            color = palette.accentSecondary,
          )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(strings.localDbPrivacyNotice, style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
        Spacer(modifier = Modifier.height(8.dp))
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          MemoryConsentPolicy.entries.forEach { policy ->
            FilterChip(
              selected = settings.memoryConsentPolicy == policy,
              onClick = { onSetMemoryPolicy(policy) },
              label = { Text(policy.id) },
            )
          }
        }
      }
    }

    // Export & Telemetry
    item {
      NovaGlassCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Button(
            onClick = {
              scope.launch {
                val json = onExportJson()
                val intent =
                  Intent(Intent.ACTION_SEND).apply {
                    type = "application/json"
                    putExtra(Intent.EXTRA_TEXT, json)
                  }
                context.startActivity(Intent.createChooser(intent, strings.exportData))
              }
            },
            modifier = Modifier.weight(1f),
          ) {
            Icon(Icons.Rounded.Download, contentDescription = null)
            Spacer(modifier = Modifier.width(4.dp))
            Text(strings.exportData)
          }
          OutlinedButton(onClick = onClearLogs, modifier = Modifier.weight(1f)) {
            Icon(Icons.Rounded.DeleteSweep, contentDescription = null, tint = palette.error)
            Spacer(modifier = Modifier.width(4.dp))
            Text(strings.clearCache, color = palette.error)
          }
        }
      }
    }

    if (usageLogs.isNotEmpty()) {
      item {
        Text(
          text = if (isArabic) "سجل الطلبات والأخطاء (محلي فقط)" else "Local Request Telemetry",
          style = MaterialTheme.typography.titleMedium,
          color = palette.textPrimary,
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
        )
      }
      items(usageLogs.take(15), key = { it.id }) { log ->
        NovaGlassCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "${log.engineName} • ${log.modelId}",
              style = MaterialTheme.typography.labelLarge,
              color = if (log.success) palette.success else palette.error,
            )
            Text(
              text = "${log.httpStatus ?: "-"} • ${log.latencyMs}ms",
              style = MaterialTheme.typography.labelSmall,
              color = palette.textMuted,
            )
          }
          if (!log.errorType.isNullOrBlank()) {
            Text(log.errorType, style = MaterialTheme.typography.labelSmall, color = palette.warning)
          }
        }
      }
    }
  }
}
