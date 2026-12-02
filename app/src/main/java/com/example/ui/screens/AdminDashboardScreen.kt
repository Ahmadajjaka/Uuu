package com.example.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalNovaStrings
import com.example.core.security.AppSigningInfo
import com.example.data.sync.RechargeCardDoc
import com.example.data.sync.ReferralRecordDoc
import com.example.data.sync.UserAccountDoc
import com.example.ui.components.NovaGlassCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNovaPalette

@Composable
fun AdminDashboardScreen(
  language: AppLanguage,
  users: List<UserAccountDoc>,
  cards: List<RechargeCardDoc>,
  referrals: List<ReferralRecordDoc>,
  signingInfo: AppSigningInfo,
  onApproveUser: (String) -> Unit,
  onBanUser: (String) -> Unit,
  onTogglePro: (String, Boolean) -> Unit,
  onSetPoints: (String, Long) -> Unit,
  onSetQuota: (String, Long) -> Unit,
  onResetUsage: (String) -> Unit,
  onCreateCard: (String?, Long, Boolean) -> Unit,
  onToggleCardDisabled: (String, Boolean) -> Unit,
  onNotify: (String) -> Unit,
) {
  val strings = LocalNovaStrings.current
  val palette = LocalNovaPalette.current
  val clipboard = LocalClipboardManager.current
  val isArabic = language == AppLanguage.AR

  var selectedTab by remember { mutableIntStateOf(0) }
  var userSearch by remember { mutableStateOf("") }
  var userFilter by remember { mutableStateOf("ALL") }
  var cardFilter by remember { mutableStateOf("ALL") }

  var customCardCode by remember { mutableStateOf("") }
  var cardPointsInput by remember { mutableStateOf("100") }
  var cardGrantsPro by remember { mutableStateOf(false) }

  var quotaEditTarget by remember { mutableStateOf<UserAccountDoc?>(null) }
  var quotaInput by remember { mutableStateOf("25") }
  var pointsEditTarget by remember { mutableStateOf<UserAccountDoc?>(null) }
  var pointsInput by remember { mutableStateOf("100") }

  Column(
    modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Row(
      modifier = Modifier.widthIn(max = 820.dp).fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = palette.accentSecondary)
      Text(
        text = strings.adminPanelTitle,
        style = MaterialTheme.typography.headlineSmall,
        color = palette.textPrimary,
      )
    }

    Spacer(modifier = Modifier.height(8.dp))

    TabRow(
      selectedTabIndex = selectedTab,
      containerColor = palette.glass,
      contentColor = palette.accentSecondary,
      modifier = Modifier.widthIn(max = 820.dp).fillMaxWidth(),
    ) {
      Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text(strings.adminUsersTab, maxLines = 1, overflow = TextOverflow.Ellipsis) })
      Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text(strings.adminCardsTab, maxLines = 1, overflow = TextOverflow.Ellipsis) })
      Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text(strings.adminReferralsTab, maxLines = 1, overflow = TextOverflow.Ellipsis) })
      Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text(strings.adminFingerprintsTab, maxLines = 1, overflow = TextOverflow.Ellipsis) })
    }

    Spacer(modifier = Modifier.height(10.dp))

    when (selectedTab) {
      0 -> {
        val pendingCount = users.count { it.status == "PENDING" }
        val approvedCount = users.count { it.status == "APPROVED" }
        val proCount = users.count { it.proActive }
        val totalRequests = users.sumOf { it.aiRequestsUsed }

        val filteredUsers =
          remember(users, userSearch, userFilter) {
            users.filter { u ->
              val matchFilter =
                when (userFilter) {
                  "PENDING" -> u.status == "PENDING"
                  "APPROVED" -> u.status == "APPROVED"
                  "BANNED" -> u.status == "BANNED"
                  "PRO" -> u.proActive
                  else -> true
                }
              val q = userSearch.trim().lowercase()
              val matchSearch =
                q.isBlank() ||
                  u.displayName.lowercase().contains(q) ||
                  u.email.orEmpty().lowercase().contains(q) ||
                  u.referralCode.lowercase().contains(q)
              matchFilter && matchSearch
            }
          }

        LazyColumn(
          modifier = Modifier.weight(1f).widthIn(max = 820.dp).fillMaxWidth().testTag("admin_users_list"),
          contentPadding = PaddingValues(bottom = 84.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          item {
            NovaGlassCard(highlighted = true, modifier = Modifier.fillMaxWidth()) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                AdminStatCell(if (isArabic) "الإجمالي" else "Total", users.size.toString(), palette.accentSecondary)
                AdminStatCell(if (isArabic) "بانتظار" else "Pending", pendingCount.toString(), palette.warning)
                AdminStatCell(if (isArabic) "مفعّل" else "Approved", approvedCount.toString(), palette.success)
                AdminStatCell("PRO", proCount.toString(), palette.accentPrimary)
                AdminStatCell(if (isArabic) "الطلبات" else "AI Calls", totalRequests.toString(), palette.accentSecondary)
              }
            }
          }

          item {
            OutlinedTextField(
              value = userSearch,
              onValueChange = { userSearch = it },
              leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.accentSecondary) },
              placeholder = { Text(if (isArabic) "بحث بالاسم، البريد، أو كود الدعوة..." else "Search name, email, or code...") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              listOf("ALL", "PENDING", "APPROVED", "BANNED", "PRO").forEach { tag ->
                FilterChip(
                  selected = userFilter == tag,
                  onClick = { userFilter = tag },
                  label = { Text(tag) },
                )
              }
            }
          }

          items(filteredUsers, key = { it.userId }) { u ->
            NovaGlassCard(highlighted = u.status == "PENDING", modifier = Modifier.fillMaxWidth()) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "${u.displayName} ${if (u.isAdmin) "★ ADMIN" else ""}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary,
                  )
                  Text(u.email ?: u.userId, style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
                }
                AssistChip(
                  onClick = {},
                  label = {
                    Text(
                      text = "${u.status}${if (u.proActive) " • PRO" else ""}",
                      color =
                        when (u.status) {
                          "APPROVED" -> palette.success
                          "BANNED" -> palette.error
                          else -> palette.warning
                        },
                    )
                  },
                )
              }

              Spacer(modifier = Modifier.height(6.dp))
              Text(
                text =
                  if (isArabic)
                    "النقاط: ${u.points} • استهلاك AI: ${u.aiRequestsUsed}/${u.aiQuotaLimit} • الدعوات: ${u.referralCount} • البطاقات: ${u.redeemedCardsCount} • كوده: ${u.referralCode}"
                  else
                    "Points: ${u.points} • AI Quota: ${u.aiRequestsUsed}/${u.aiQuotaLimit} • Invites: ${u.referralCount} • Cards: ${u.redeemedCardsCount} • Code: ${u.referralCode}",
                style = MaterialTheme.typography.labelMedium,
                color = palette.accentSecondary,
              )

              if (!u.accessNote.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = if (isArabic) "ملاحظة المستخدم: ${u.accessNote}" else "Note: ${u.accessNote}",
                  style = MaterialTheme.typography.bodySmall,
                  color = palette.warning,
                )
              }

              if (!u.isAdmin) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                  modifier = Modifier.horizontalScroll(rememberScrollState()),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  if (u.status != "APPROVED") {
                    Button(
                      onClick = { onApproveUser(u.userId) },
                      colors = ButtonDefaults.buttonColors(containerColor = palette.success, contentColor = palette.onAccentSecondary),
                      modifier = Modifier.testTag("admin_approve_${u.userId}"),
                    ) {
                      Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                      Spacer(modifier = Modifier.width(4.dp))
                      Text(if (isArabic) "قبول" else "Approve")
                    }
                  }
                  if (u.status != "BANNED") {
                    OutlinedButton(onClick = { onBanUser(u.userId) }) {
                      Icon(Icons.Rounded.Block, contentDescription = null, tint = palette.error, modifier = Modifier.size(16.dp))
                      Spacer(modifier = Modifier.width(4.dp))
                      Text(if (isArabic) "حظر" else "Ban", color = palette.error)
                    }
                  }
                  OutlinedButton(onClick = { onTogglePro(u.userId, !u.proActive) }) {
                    Icon(Icons.Rounded.Star, contentDescription = null, tint = palette.warning, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                      text = if (u.proActive) (if (isArabic) "إلغاء PRO" else "Revoke PRO") else (if (isArabic) "تفعيل PRO" else "Grant PRO"),
                      color = palette.warning,
                    )
                  }
                  OutlinedButton(
                    onClick = {
                      pointsEditTarget = u
                      pointsInput = u.points.toString()
                    }
                  ) {
                    Text(if (isArabic) "تعديل النقاط" else "Points")
                  }
                  OutlinedButton(
                    onClick = {
                      quotaEditTarget = u
                      quotaInput = u.aiQuotaLimit.toString()
                    }
                  ) {
                    Text(if (isArabic) "حد الذكاء" else "AI Quota")
                  }
                  OutlinedButton(onClick = { onResetUsage(u.userId) }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (isArabic) "تصفير العداد" else "Reset Usage")
                  }
                }
              }
            }
          }
        }
      }

      1 -> {
        val filteredCards =
          remember(cards, cardFilter) {
            if (cardFilter == "ALL") cards else cards.filter { it.status == cardFilter }
          }
        LazyColumn(
          modifier = Modifier.weight(1f).widthIn(max = 820.dp).fillMaxWidth().testTag("admin_cards_list"),
          contentPadding = PaddingValues(bottom = 84.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          item {
            NovaGlassCard(highlighted = true, modifier = Modifier.fillMaxWidth()) {
              Text(
                text = if (isArabic) "إصدار بطاقة شحن جديدة" else "Create Recharge Card",
                style = MaterialTheme.typography.titleMedium,
                color = palette.accentSecondary,
              )
              Spacer(modifier = Modifier.height(8.dp))
              OutlinedTextField(
                value = customCardCode,
                onValueChange = { customCardCode = it.uppercase() },
                label = { Text(if (isArabic) "كود مخصص (اتركه فارغاً للتوليد التلقائي)" else "Custom Code (leave blank to auto-generate)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
              )
              Spacer(modifier = Modifier.height(8.dp))
              OutlinedTextField(
                value = cardPointsInput,
                onValueChange = { cardPointsInput = it.filter { ch -> ch.isDigit() } },
                label = { Text(if (isArabic) "قيمة النقاط" else "Points Value") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = if (isArabic) "تفعيل ميزات PRO مع البطاقة" else "Also activate PRO features",
                  color = palette.textPrimary,
                )
                Switch(checked = cardGrantsPro, onCheckedChange = { cardGrantsPro = it })
              }
              Spacer(modifier = Modifier.height(6.dp))
              Button(
                onClick = {
                  val pts = cardPointsInput.toLongOrNull() ?: 100L
                  onCreateCard(customCardCode.takeIf { it.isNotBlank() }, pts, cardGrantsPro)
                  customCardCode = ""
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.accentPrimary, contentColor = palette.onAccentPrimary),
                modifier = Modifier.fillMaxWidth().testTag("admin_create_card_btn"),
              ) {
                Icon(Icons.Rounded.AddCard, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isArabic) "إنشاء البطاقة الآن" else "Generate Recharge Card")
              }
            }
          }

          item {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              listOf("ALL", "AVAILABLE", "REDEEMED", "DISABLED").forEach { tag ->
                FilterChip(selected = cardFilter == tag, onClick = { cardFilter = tag }, label = { Text(tag) })
              }
            }
          }

          items(filteredCards, key = { it.code }) { card ->
            NovaGlassCard(modifier = Modifier.fillMaxWidth()) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = card.code,
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                    color = palette.accentSecondary,
                  )
                  Text(
                    text = "${card.pointsValue} PTS • ${if (card.grantsPro) "PRO" else "Standard"} • ${card.status}",
                    style = MaterialTheme.typography.labelMedium,
                    color =
                      when (card.status) {
                        "AVAILABLE" -> palette.success
                        "REDEEMED" -> palette.textMuted
                        else -> palette.error
                      },
                  )
                  if (!card.redeemedByEmail.isNullOrBlank()) {
                    Text(
                      text = if (isArabic) "استخدمها: ${card.redeemedByEmail}" else "Redeemed by: ${card.redeemedByEmail}",
                      style = MaterialTheme.typography.bodySmall,
                      color = palette.warning,
                    )
                  }
                }
                Row {
                  IconButton(
                    onClick = {
                      clipboard.setText(AnnotatedString(card.code))
                      onNotify(if (isArabic) "تم نسخ الكود: ${card.code}" else "Copied: ${card.code}")
                    }
                  ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = strings.copy, tint = palette.accentSecondary)
                  }
                  if (card.status != "REDEEMED") {
                    TextButton(
                      onClick = { onToggleCardDisabled(card.code, card.status == "AVAILABLE") }
                    ) {
                      Text(if (card.status == "AVAILABLE") (if (isArabic) "تعطيل" else "Disable") else (if (isArabic) "تفعيل" else "Enable"))
                    }
                  }
                }
              }
            }
          }
        }
      }

      2 -> {
        val totalBonus = referrals.sumOf { it.bonusAwardedToInviter }
        LazyColumn(
          modifier = Modifier.weight(1f).widthIn(max = 820.dp).fillMaxWidth(),
          contentPadding = PaddingValues(bottom = 84.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          item {
            NovaGlassCard(highlighted = true, modifier = Modifier.fillMaxWidth()) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                AdminStatCell(if (isArabic) "إجمالي الدعوات" else "Total Invites", referrals.size.toString(), palette.accentSecondary)
                AdminStatCell(if (isArabic) "نقاط الجوائز" else "Bonus Awarded", "$totalBonus PTS", palette.warning)
              }
            }
          }
          items(referrals, key = { it.referredUid }) { ref ->
            NovaGlassCard(modifier = Modifier.fillMaxWidth()) {
              Text(
                text = "${ref.referredName} (${ref.referredEmail ?: ref.referredUid})",
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary,
              )
              Text(
                text =
                  if (isArabic) "كود الداعي: ${ref.codeUsed} • الدعوة رقم #${ref.inviterReferralNumber} • الجائزة: +${ref.bonusAwardedToInviter} نقطة"
                  else "Inviter Code: ${ref.codeUsed} • Invite #${ref.inviterReferralNumber} • Bonus: +${ref.bonusAwardedToInviter} PTS",
                style = MaterialTheme.typography.labelMedium,
                color = if (ref.bonusAwardedToInviter > 0) palette.success else palette.textMuted,
              )
            }
          }
        }
      }

      else -> {
        LazyColumn(
          modifier = Modifier.weight(1f).widthIn(max = 820.dp).fillMaxWidth().testTag("admin_fingerprints_list"),
          contentPadding = PaddingValues(bottom = 84.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          item {
            NovaGlassCard(highlighted = true, modifier = Modifier.fillMaxWidth()) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = palette.accentSecondary)
                Text(
                  text = if (isArabic) "بصمات التوقيع المطلوبة لـ Firebase Auth / Google Sign-In" else "App Signing Fingerprints for Firebase Console",
                  style = MaterialTheme.typography.titleMedium,
                  color = palette.accentSecondary,
                )
              }
              Spacer(modifier = Modifier.height(6.dp))
              Text(
                text =
                  if (isArabic) "أضف هذه البصمات في Firebase Console -> Project Settings -> Android App -> Add fingerprint حتى يعمل تسجيل دخول Google بسلاسة."
                  else "Paste these SHA-1 and SHA-256 digests into Firebase Console -> Project Settings -> Android App -> Add fingerprint.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted,
              )
            }
          }

          item {
            FingerprintCard(
              label = if (isArabic) "معرّف الحزمة (Package Name)" else "Package Name",
              value = signingInfo.packageName,
              onCopy = {
                clipboard.setText(AnnotatedString(signingInfo.packageName))
                onNotify(if (isArabic) "تم نسخ معرّف الحزمة" else "Package name copied")
              },
            )
          }

          items(signingInfo.sha1List) { sha1 ->
            FingerprintCard(
              label = "SHA-1",
              value = sha1,
              onCopy = {
                clipboard.setText(AnnotatedString(sha1))
                onNotify("SHA-1 copied")
              },
            )
          }

          items(signingInfo.sha256List) { sha256 ->
            FingerprintCard(
              label = "SHA-256",
              value = sha256,
              onCopy = {
                clipboard.setText(AnnotatedString(sha256))
                onNotify("SHA-256 copied")
              },
            )
          }
        }
      }
    }
  }

  quotaEditTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { quotaEditTarget = null },
      containerColor = palette.glass,
      title = { Text(if (isArabic) "تعديل حد استهلاك AI" else "Set AI Request Quota", color = palette.accentSecondary) },
      text = {
        OutlinedTextField(
          value = quotaInput,
          onValueChange = { quotaInput = it.filter { ch -> ch.isDigit() } },
          label = { Text(target.email ?: target.displayName) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onSetQuota(target.userId, quotaInput.toLongOrNull() ?: target.aiQuotaLimit)
            quotaEditTarget = null
          }
        ) {
          Text(strings.send)
        }
      },
      dismissButton = {
        TextButton(onClick = { quotaEditTarget = null }) { Text(strings.cancel) }
      },
    )
  }

  pointsEditTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { pointsEditTarget = null },
      containerColor = palette.glass,
      title = { Text(if (isArabic) "تعديل رصيد النقاط" else "Update Points Balance", color = palette.warning) },
      text = {
        OutlinedTextField(
          value = pointsInput,
          onValueChange = { pointsInput = it.filter { ch -> ch.isDigit() } },
          label = { Text(target.email ?: target.displayName) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onSetPoints(target.userId, pointsInput.toLongOrNull() ?: target.points)
            pointsEditTarget = null
          }
        ) {
          Text(strings.send)
        }
      },
      dismissButton = {
        TextButton(onClick = { pointsEditTarget = null }) { Text(strings.cancel) }
      },
    )
  }
}

@Composable
private fun AdminStatCell(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
  val palette = LocalNovaPalette.current
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(value, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = color)
    Text(label, style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
  }
}

@Composable
private fun FingerprintCard(
  label: String,
  value: String,
  onCopy: () -> Unit,
) {
  val palette = LocalNovaPalette.current
  NovaGlassCard(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = palette.accentSecondary)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = value,
          style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
          color = palette.textPrimary,
        )
      }
      IconButton(onClick = onCopy) {
        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", tint = palette.accentPrimary)
      }
    }
  }
}
