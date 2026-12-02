package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalNovaStrings
import com.example.core.model.RouterMode
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ConversationEntity
import com.example.data.local.NovaSettingsState
import com.example.domain.agents.AgentCatalog
import com.example.ui.components.NovaGlassCard
import com.example.ui.components.NovaMarkdownText
import com.example.ui.theme.LocalNovaPalette
import com.example.ui.viewmodel.PendingAttachment
import com.example.ui.viewmodel.PendingCloudConsentPrompt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
  settings: NovaSettingsState,
  conversations: List<ConversationEntity>,
  activeThreadId: String?,
  messages: List<ChatMessageEntity>,
  isGenerating: Boolean,
  selectedAgentId: String,
  pendingAttachment: PendingAttachment?,
  pendingCloudConsent: PendingCloudConsentPrompt?,
  searchQuery: String,
  onSearchQueryChange: (String) -> Unit,
  onSelectThread: (String) -> Unit,
  onCreateNewThread: () -> Unit,
  onRenameThread: (String, String) -> Unit,
  onDeleteThread: (String) -> Unit,
  onSelectAgent: (String) -> Unit,
  onSelectRouterMode: (RouterMode) -> Unit,
  onAttachUri: (android.net.Uri, String?) -> Unit,
  onClearAttachment: () -> Unit,
  onSendMessage: (String, Boolean) -> Unit,
  onStopGenerating: () -> Unit,
  onRetryMessage: (ChatMessageEntity, RouterMode?) -> Unit,
  onSaveToMemory: (ChatMessageEntity) -> Unit,
  onSpeakText: (String) -> Unit,
  onApproveCloudConsent: () -> Unit,
  onDismissCloudConsent: () -> Unit,
  onOpenModels: () -> Unit,
  onNotify: (String) -> Unit,
) {
  val strings = LocalNovaStrings.current
  val palette = LocalNovaPalette.current
  val isArabic = settings.language == AppLanguage.AR
  val context = LocalContext.current
  val clipboard = LocalClipboardManager.current
  val listState = rememberLazyListState()

  var inputText by remember { mutableStateOf("") }
  var webSearchOn by remember { mutableStateOf(false) }
  var threadsSheetOpen by remember { mutableStateOf(false) }
  var renameTarget by remember { mutableStateOf<ConversationEntity?>(null) }
  var renameInput by remember { mutableStateOf("") }

  val imagePicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) onAttachUri(uri, "image/*")
    }
  val docPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) onAttachUri(uri, null)
    }

  LaunchedEffect(messages.size) {
    if (messages.isNotEmpty()) {
      listState.animateScrollToItem(messages.lastIndex)
    }
  }

  Column(
    modifier = Modifier.fillMaxSize(),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    // Top Control Bar
    Surface(
      color = palette.glass.copy(alpha = 0.94f),
      border = BorderStroke(1.dp, palette.glassBorder),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
              onClick = { threadsSheetOpen = true },
              modifier = Modifier.testTag("chat_threads_btn"),
            ) {
              Icon(Icons.Rounded.Forum, contentDescription = strings.recentChats, tint = palette.accentSecondary)
            }
            Text(
              text =
                conversations.firstOrNull { it.id == activeThreadId }?.title ?: strings.newChat,
              style = MaterialTheme.typography.titleMedium,
              color = palette.textPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.widthIn(max = 180.dp),
            )
          }
          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
              onClick = { webSearchOn = !webSearchOn },
              modifier = Modifier.testTag("chat_web_search_btn"),
            ) {
              Icon(
                Icons.Rounded.Public,
                contentDescription = "Web Search",
                tint = if (webSearchOn) palette.accentSecondary else palette.textMuted,
              )
            }
            IconButton(
              onClick = onCreateNewThread,
              modifier = Modifier.testTag("chat_new_btn"),
            ) {
              Icon(Icons.Rounded.Add, contentDescription = strings.newChat, tint = palette.accentPrimary)
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          RouterMode.entries.forEach { mode ->
            FilterChip(
              selected = settings.routerMode == mode,
              onClick = { onSelectRouterMode(mode) },
              label = { Text(mode.id) },
              colors =
                FilterChipDefaults.filterChipColors(
                  selectedContainerColor = palette.accentPrimaryContainer,
                  selectedLabelColor = palette.accentSecondary,
                ),
            )
          }
          AgentCatalog.agents.forEach { agent ->
            FilterChip(
              selected = selectedAgentId == agent.id,
              onClick = { onSelectAgent(agent.id) },
              label = { Text(if (isArabic) agent.nameAr else agent.nameEn) },
            )
          }
        }
      }
    }

    if (isGenerating) {
      LinearProgressIndicator(
        color = palette.accentSecondary,
        trackColor = palette.glass,
        modifier = Modifier.fillMaxWidth(),
      )
    }

    // Messages List
    LazyColumn(
      state = listState,
      modifier = Modifier.weight(1f).widthIn(max = 760.dp).fillMaxWidth().testTag("chat_message_list"),
      contentPadding = PaddingValues(14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      if (messages.isEmpty()) {
        item {
          NovaGlassCard(modifier = Modifier.fillMaxWidth()) {
            Text(
              text = strings.appBrand,
              style = MaterialTheme.typography.titleLarge,
              color = palette.accentSecondary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text =
                if (isArabic)
                  "اسأل أي سؤال، أو جرّب: «ذكرني غداً الساعة التاسعة»، «سجل أنني أنفقت 20 يورو»، أو أرفق ملف PDF/DOCX/XLSX."
                else
                  "Ask anything, attach a PDF/DOCX/XLSX/Image, or issue a quick Life command like \"Remind me tomorrow at 9 AM\".",
              style = MaterialTheme.typography.bodyMedium,
              color = palette.textMuted,
            )
          }
        }
      }

      items(messages, key = { it.id }) { msg ->
        if (msg.role == "user") {
          Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            Surface(
              shape = RoundedCornerShape(18.dp),
              color = palette.accentPrimaryContainer.copy(alpha = 0.9f),
              border = BorderStroke(1.dp, palette.accentPrimary.copy(alpha = 0.55f)),
              modifier = Modifier.widthIn(max = 520.dp),
            ) {
              Column(modifier = Modifier.padding(12.dp)) {
                if (!msg.attachmentName.isNullOrBlank()) {
                  AssistChip(
                    onClick = {},
                    label = { Text("${msg.attachmentType ?: "FILE"}: ${msg.attachmentName}") },
                  )
                }
                Text(
                  text = msg.content,
                  style = MaterialTheme.typography.bodyLarge,
                  color = palette.textPrimary,
                )
              }
            }
          }
        } else {
          val isError = msg.status == "ERROR"
          NovaGlassCard(
            highlighted = isError,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text =
                  buildString {
                    append(msg.engineName.ifBlank { "NOVA AI" })
                    if (msg.modelId.isNotBlank()) append(" • ${msg.modelId}")
                    if (msg.latencyMs > 0) append(" • ${msg.latencyMs}ms")
                  },
                style = MaterialTheme.typography.labelSmall,
                color = if (isError) palette.error else palette.accentSecondary,
              )
            }
            Spacer(modifier = Modifier.height(6.dp))

            if (isError) {
              Text(
                text = strings.freeModelUnavailableTitle,
                style = MaterialTheme.typography.titleMedium,
                color = palette.error,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = msg.content.ifBlank { strings.freeModelUnavailableBody },
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textPrimary,
              )
              Spacer(modifier = Modifier.height(10.dp))
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                  onClick = { onRetryMessage(msg, null) },
                  colors =
                    ButtonDefaults.buttonColors(
                      containerColor = palette.accentPrimary,
                      contentColor = palette.onAccentPrimary,
                    ),
                  modifier = Modifier.testTag("chat_retry_btn"),
                ) {
                  Icon(Icons.Rounded.Refresh, contentDescription = null)
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(strings.retry)
                }
                OutlinedButton(onClick = onOpenModels) {
                  Text(strings.navModels, color = palette.warning)
                }
              }
            } else {
              NovaMarkdownText(markdown = msg.content.ifBlank { "..." })

              if (msg.status == "DONE") {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                  modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  IconButton(
                    onClick = {
                      clipboard.setText(AnnotatedString(msg.content))
                      onNotify(if (isArabic) "تم النسخ" else "Copied")
                    },
                  ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = strings.copy, tint = palette.textMuted)
                  }
                  IconButton(
                    onClick = {
                      val intent =
                        Intent(Intent.ACTION_SEND).apply {
                          type = "text/plain"
                          putExtra(Intent.EXTRA_TEXT, msg.content)
                        }
                      context.startActivity(Intent.createChooser(intent, strings.share))
                    },
                  ) {
                    Icon(Icons.Rounded.Share, contentDescription = strings.share, tint = palette.textMuted)
                  }
                  IconButton(onClick = { onSpeakText(msg.content) }) {
                    Icon(Icons.Rounded.VolumeUp, contentDescription = strings.voiceChatAction, tint = palette.accentSecondary)
                  }
                  IconButton(onClick = { onRetryMessage(msg, null) }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = strings.regenerate, tint = palette.textMuted)
                  }
                  TextButton(
                    onClick = {
                      onSaveToMemory(msg)
                      onNotify(if (isArabic) "تم الحفظ في الذاكرة الذكية" else "Saved to Smart Memory")
                    },
                  ) {
                    Icon(
                      Icons.Rounded.Psychology,
                      contentDescription = null,
                      modifier = Modifier.size(16.dp),
                      tint = palette.accentSecondary,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(strings.saveToMemory, color = palette.accentSecondary)
                  }
                }
              }
            }
          }
        }
      }
    }

    // Pending Attachment Chip
    if (pendingAttachment != null) {
      Surface(
        color = palette.glassElevated,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "${pendingAttachment.fileType}: ${pendingAttachment.displayName}",
            style = MaterialTheme.typography.labelLarge,
            color = palette.accentSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          IconButton(onClick = onClearAttachment) {
            Icon(Icons.Rounded.Close, contentDescription = strings.cancel, tint = palette.textMuted)
          }
        }
      }
    }

    // Composer Bar
    Surface(
      color = palette.glass,
      border = BorderStroke(1.dp, palette.glassBorder),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = {
            imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
          },
          modifier = Modifier.testTag("chat_attach_image_btn"),
        ) {
          Icon(Icons.Rounded.Image, contentDescription = strings.importImage, tint = palette.accentSecondary)
        }
        IconButton(
          onClick = {
            docPicker.launch(
              arrayOf(
                "application/pdf",
                "text/plain",
                "text/csv",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "audio/*",
              )
            )
          },
          modifier = Modifier.testTag("chat_attach_doc_btn"),
        ) {
          Icon(Icons.Rounded.AttachFile, contentDescription = strings.attachFileOrImage, tint = palette.accentPrimary)
        }
        OutlinedTextField(
          value = inputText,
          onValueChange = { inputText = it },
          placeholder = { Text(strings.messagePlaceholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
          maxLines = 4,
          modifier = Modifier.weight(1f).testTag("chat_input_field"),
        )
        Spacer(modifier = Modifier.width(6.dp))
        IconButton(
          onClick = {
            if (isGenerating) {
              onStopGenerating()
            } else {
              val toSend = inputText
              inputText = ""
              onSendMessage(toSend, webSearchOn)
            }
          },
          modifier = Modifier.size(48.dp).testTag("chat_send_btn"),
        ) {
          Icon(
            imageVector = if (isGenerating) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.Send,
            contentDescription = if (isGenerating) strings.stopGenerating else strings.send,
            tint = if (isGenerating) palette.error else palette.accentSecondary,
          )
        }
      }
    }
  }

  // Cloud Consent Dialog
  if (pendingCloudConsent != null) {
    AlertDialog(
      onDismissRequest = onDismissCloudConsent,
      containerColor = palette.glass,
      title = { Text(strings.cloudConsentTitle, color = palette.accentSecondary) },
      text = {
        Text(
          text = "${strings.cloudConsentMessage}\n(${pendingCloudConsent.attachment?.displayName.orEmpty()})",
          color = palette.textPrimary,
        )
      },
      confirmButton = {
        Button(onClick = onApproveCloudConsent) { Text(strings.allowOnce) }
      },
      dismissButton = {
        TextButton(onClick = onDismissCloudConsent) { Text(strings.cancel) }
      },
    )
  }

  // Threads Sheet
  if (threadsSheetOpen) {
    ModalBottomSheet(
      onDismissRequest = { threadsSheetOpen = false },
      containerColor = palette.glass,
      contentColor = palette.textPrimary,
    ) {
      Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(strings.recentChats, style = MaterialTheme.typography.titleLarge, color = palette.accentSecondary)
          Button(
            onClick = {
              onCreateNewThread()
              threadsSheetOpen = false
            }
          ) {
            Text(strings.newChat)
          }
        }
        OutlinedTextField(
          value = searchQuery,
          onValueChange = onSearchQueryChange,
          placeholder = { Text(strings.searchChatsPlaceholder) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        LazyColumn(modifier = Modifier.height(320.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          items(conversations, key = { it.id }) { conv ->
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = if (conv.id == activeThreadId) palette.accentPrimaryContainer else palette.glassElevated,
              onClick = {
                onSelectThread(conv.id)
                threadsSheetOpen = false
              },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    conv.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(conv.lastPreview, style = MaterialTheme.typography.bodyMedium, color = palette.textMuted, maxLines = 1)
                }
                Row {
                  IconButton(
                    onClick = {
                      renameTarget = conv
                      renameInput = conv.title
                    }
                  ) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Rename", tint = palette.accentSecondary)
                  }
                  IconButton(onClick = { onDeleteThread(conv.id) }) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = palette.error)
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  renameTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { renameTarget = null },
      containerColor = palette.glass,
      title = { Text(if (isArabic) "إعادة تسمية المحادثة" else "Rename Thread", color = palette.textPrimary) },
      text = {
        OutlinedTextField(
          value = renameInput,
          onValueChange = { renameInput = it },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onRenameThread(target.id, renameInput)
            renameTarget = null
          }
        ) {
          Text(strings.send)
        }
      },
      dismissButton = {
        TextButton(onClick = { renameTarget = null }) { Text(strings.cancel) }
      },
    )
  }
}
