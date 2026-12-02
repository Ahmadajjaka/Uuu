package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalNovaStrings
import com.example.core.model.LifeItemType
import com.example.core.model.NovaThemeStyle
import com.example.core.model.OrbVisualState
import com.example.core.model.RouterMode
import com.example.data.local.ConversationEntity
import com.example.data.local.LifeItemEntity
import com.example.data.local.NovaSettingsState
import com.example.data.sync.UserAccountDoc
import com.example.ui.components.Nova3DOrb
import com.example.ui.components.NovaGlassCard
import com.example.ui.theme.LocalNovaPalette

object NovaRoutes {
  const val HOME = "home"
  const val CHAT = "chat"
  const val MEMORY = "memory"
  const val FILES = "files"
  const val LIFE = "life"
  const val AGENTS = "agents"
  const val MODELS = "models"
  const val SETTINGS = "settings"
  const val ADMIN = "admin"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
  settings: NovaSettingsState,
  userAccount: UserAccountDoc?,
  isOnline: Boolean,
  orbState: OrbVisualState,
  rmsLevel: Float,
  loadedLocalModelId: String?,
  recentConversations: List<ConversationEntity>,
  lifeItems: List<LifeItemEntity>,
  onToggleLanguage: () -> Unit,
  onSelectTheme: (NovaThemeStyle) -> Unit,
  onSelectRouterMode: (RouterMode) -> Unit,
  onOpenVoiceOverlay: () -> Unit,
  onOpenChat: (String?) -> Unit,
  onNavigate: (String) -> Unit,
) {
  val strings = LocalNovaStrings.current
  val palette = LocalNovaPalette.current
  val isArabic = settings.language == AppLanguage.AR
  val activeTasksCount = lifeItems.count { it.itemType == LifeItemType.TASK.id && it.status == "ACTIVE" }
  val activeHabitsCount = lifeItems.count { it.itemType == LifeItemType.HABIT.id }
  val totalExpenses = lifeItems.filter { it.itemType == LifeItemType.EXPENSE.id }.sumOf { it.amount ?: 0.0 }

  Box(modifier = Modifier.fillMaxSize()) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().testTag("home_lazy_list"),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      item {
        Box(
          modifier =
            Modifier
              .widthIn(max = 720.dp)
              .fillMaxWidth()
              .clip(RoundedCornerShape(28.dp))
        ) {
          Image(
            painter = painterResource(id = R.drawable.img_nova_nebula_banner),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize().alpha(if (palette.isLight) 0.14f else 0.32f),
          )
          Box(
            modifier =
              Modifier
                .matchParentSize()
                .background(
                  Brush.verticalGradient(
                    listOf(
                      palette.glass.copy(alpha = if (palette.isLight) 0.78f else 0.32f),
                      palette.backdropTop.copy(alpha = if (palette.isLight) 0.88f else 0.88f),
                    )
                  )
                )
          )

          Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = strings.appBrand,
                  style = MaterialTheme.typography.headlineMedium,
                  color = palette.textPrimary,
                )
                Text(
                  text = strings.tagline,
                  style = MaterialTheme.typography.labelSmall,
                  color = palette.accentSecondary,
                )
              }
              AssistChip(
                onClick = onToggleLanguage,
                label = { Text(if (isArabic) "EN" else "عربي") },
                leadingIcon = {
                  Icon(Icons.Rounded.Translate, contentDescription = strings.languageToggle, modifier = Modifier.size(16.dp))
                },
                colors = AssistChipDefaults.assistChipColors(labelColor = palette.textPrimary),
                modifier = Modifier.testTag("home_language_toggle"),
              )
            }

            Spacer(modifier = Modifier.height(10.dp))

            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              StatusPill(
                icon = if (isOnline) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                text = if (isOnline) strings.online else strings.offline,
                tint = if (isOnline) palette.success else palette.warning,
              )
              StatusPill(
                icon = Icons.Rounded.Lock,
                text = strings.localVaultReady,
                tint = palette.accentSecondary,
              )
              if (userAccount != null) {
                StatusPill(
                  icon = if (userAccount.proActive) Icons.Rounded.Star else Icons.Rounded.AutoAwesome,
                  text =
                    if (userAccount.proActive) "${strings.proBadge} • ${userAccount.points} PTS"
                    else "${userAccount.points} PTS • ${userAccount.aiRequestsUsed}/${userAccount.aiQuotaLimit}",
                  tint = if (userAccount.proActive) palette.warning else palette.accentPrimary,
                )
              }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Nova3DOrb(
              orbState = orbState,
              rmsLevel = rmsLevel,
              sizeDp = 176.dp,
              contentDescriptionText = strings.voiceTapToSpeak,
              onClick = onOpenVoiceOverlay,
              modifier = Modifier.testTag("home_3d_orb"),
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
              text = "${strings.greetingPrefix} ${strings.appBrand}",
              style = MaterialTheme.typography.titleMedium,
              color = palette.textPrimary,
            )
            Text(
              text =
                "${strings.activeModelLabel}: " +
                  when (settings.routerMode) {
                    RouterMode.LOCAL -> loadedLocalModelId ?: if (isArabic) "غير محمّل" else "Not loaded"
                    RouterMode.CLOUD -> settings.cloudModelId
                    RouterMode.AUTO ->
                      if (isOnline) settings.cloudModelId
                      else (loadedLocalModelId ?: if (isArabic) "جاهز محلياً" else "Local tools ready")
                  },
              style = MaterialTheme.typography.bodyMedium,
              color = palette.textMuted,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Button(
                onClick = onOpenVoiceOverlay,
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = palette.accentPrimary,
                    contentColor = palette.onAccentPrimary,
                  ),
                modifier = Modifier.weight(1f).height(48.dp).testTag("home_voice_chat_btn"),
              ) {
                Icon(Icons.Rounded.Mic, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(strings.voiceChatAction, maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
              OutlinedButton(
                onClick = { onOpenChat(null) },
                modifier = Modifier.weight(1f).height(48.dp).testTag("home_text_chat_btn"),
              ) {
                Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, tint = palette.accentSecondary)
                Spacer(modifier = Modifier.width(6.dp))
                Text(strings.textChatAction, color = palette.accentSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
            }
          }
        }
      }

      item {
        NovaGlassCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
          Text(
            text = strings.themeSelectorLabel,
            style = MaterialTheme.typography.titleSmall,
            color = palette.accentSecondary,
          )
          Spacer(modifier = Modifier.height(6.dp))
          ThemeSelectorStrip(
            selectedTheme = settings.themeStyle,
            language = settings.language,
            onSelectTheme = onSelectTheme,
          )
          Spacer(modifier = Modifier.height(10.dp))
          Text(
            text = strings.routerModeLabel,
            style = MaterialTheme.typography.titleSmall,
            color = palette.textPrimary,
          )
          Spacer(modifier = Modifier.height(6.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            listOf(
              RouterMode.AUTO to strings.modeAuto,
              RouterMode.CLOUD to strings.modeCloud,
              RouterMode.LOCAL to strings.modeLocal,
            ).forEach { (mode, label) ->
              val selected = settings.routerMode == mode
              FilterChip(
                selected = selected,
                onClick = { onSelectRouterMode(mode) },
                label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                colors =
                  FilterChipDefaults.filterChipColors(
                    selectedContainerColor = palette.accentPrimaryContainer,
                    selectedLabelColor = palette.accentSecondary,
                  ),
                modifier = Modifier.weight(1f).testTag("router_chip_${mode.id}"),
              )
            }
          }
        }
      }

      item {
        Column(
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          val hubTiles =
            buildList {
              if (userAccount?.isAdmin == true) {
                add(Triple(strings.navAdmin, Icons.Rounded.AdminPanelSettings, NovaRoutes.ADMIN))
              }
              add(Triple(strings.navMemory, Icons.Rounded.Psychology, NovaRoutes.MEMORY))
              add(Triple(strings.navFiles, Icons.Rounded.FolderOpen, NovaRoutes.FILES))
              add(Triple(strings.navLife, Icons.Rounded.CalendarToday, NovaRoutes.LIFE))
              add(Triple(strings.navAgents, Icons.Rounded.SmartToy, NovaRoutes.AGENTS))
              add(Triple(strings.navModels, Icons.Rounded.Memory, NovaRoutes.MODELS))
              add(Triple(strings.navSettings, Icons.Rounded.Settings, NovaRoutes.SETTINGS))
            }
          hubTiles.chunked(2).forEach { pair ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              pair.forEach { (title, icon, route) ->
                NovaGlassCard(
                  highlighted = route == NovaRoutes.ADMIN,
                  modifier = Modifier.weight(1f).testTag("hub_tile_$route"),
                  onClick = { onNavigate(route) },
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    Icon(
                      imageVector = icon,
                      contentDescription = title,
                      tint = if (route == NovaRoutes.ADMIN) palette.warning else palette.accentSecondary,
                      modifier = Modifier.size(24.dp),
                    )
                    Text(
                      text = title,
                      style = MaterialTheme.typography.titleMedium,
                      color = palette.textPrimary,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
              }
              if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
          }
        }
      }

      item {
        NovaGlassCard(
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
          onClick = { onNavigate(NovaRoutes.LIFE) },
        ) {
          Text(
            text = strings.dailyTasksSummary,
            style = MaterialTheme.typography.titleMedium,
            color = palette.accentSecondary,
          )
          Spacer(modifier = Modifier.height(8.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            MetricMini(
              label = if (isArabic) "مهام نشطة" else "Active Tasks",
              value = activeTasksCount.toString(),
            )
            MetricMini(
              label = if (isArabic) "العادات" else "Habits",
              value = activeHabitsCount.toString(),
            )
            MetricMini(
              label = if (isArabic) "المصروفات" else "Expenses",
              value = "${"%.0f".format(totalExpenses)} EUR",
            )
          }
        }
      }

      item {
        Row(
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = strings.recentChats,
            style = MaterialTheme.typography.titleMedium,
            color = palette.textPrimary,
          )
          OutlinedButton(onClick = { onOpenChat(null) }) {
            Text(strings.newChat, color = palette.accentSecondary)
          }
        }
      }

      if (recentConversations.isEmpty()) {
        item {
          NovaGlassCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
            Text(
              text = strings.noChatsYet,
              style = MaterialTheme.typography.bodyMedium,
              color = palette.textMuted,
            )
          }
        }
      } else {
        items(recentConversations.take(5), key = { it.id }) { conv ->
          NovaGlassCard(
            modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
            onClick = { onOpenChat(conv.id) },
          ) {
            Text(
              text = conv.title,
              style = MaterialTheme.typography.titleMedium,
              color = palette.textPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            if (conv.lastPreview.isNotBlank()) {
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = conv.lastPreview,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }

      item { Spacer(modifier = Modifier.height(84.dp)) }
    }
  }
}

@Composable
private fun StatusPill(icon: ImageVector, text: String, tint: Color) {
  Surface(
    shape = RoundedCornerShape(50),
    color = tint.copy(alpha = 0.14f),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
      Text(text = text, style = MaterialTheme.typography.labelSmall, color = tint)
    }
  }
}

@Composable
private fun MetricMini(label: String, value: String) {
  val palette = LocalNovaPalette.current
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(
      text = value,
      style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
      color = palette.textPrimary,
    )
    Text(text = label, style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
  }
}
