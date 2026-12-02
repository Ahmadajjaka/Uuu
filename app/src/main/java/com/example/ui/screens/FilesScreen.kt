package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.QuestionAnswer
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalNovaStrings
import com.example.data.local.IndexedFileEntity
import com.example.data.local.NovaSettingsState
import com.example.ui.components.NovaGlassCard
import com.example.ui.components.NovaMarkdownText
import com.example.ui.theme.LocalNovaPalette
import org.json.JSONArray

@Composable
fun FilesScreen(
  settings: NovaSettingsState,
  files: List<IndexedFileEntity>,
  fileActionOutput: String,
  isFileBusy: Boolean,
  onImportUri: (android.net.Uri, String?) -> Unit,
  onDeleteFile: (String) -> Unit,
  onGenerateQa: (IndexedFileEntity) -> Unit,
  onSaveAsNote: (IndexedFileEntity) -> Unit,
  onAskAboutFile: (IndexedFileEntity, String, Boolean) -> Unit,
  onSpeakText: (String) -> Unit,
) {
  val strings = LocalNovaStrings.current
  val palette = LocalNovaPalette.current
  val isArabic = settings.language == AppLanguage.AR

  var selectedFile by remember { mutableStateOf<IndexedFileEntity?>(null) }
  var askQuestionInput by remember { mutableStateOf("") }
  var cloudConsentChecked by remember { mutableStateOf(false) }
  var showTablesDialog by remember { mutableStateOf(false) }

  val docPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) onImportUri(uri, null)
    }
  val imagePicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) onImportUri(uri, "image/*")
    }

  Column(
    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Row(
      modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(strings.filesTitle, style = MaterialTheme.typography.headlineMedium, color = palette.textPrimary)
    }

    Spacer(modifier = Modifier.height(10.dp))

    Row(
      modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Button(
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
        colors = ButtonDefaults.buttonColors(containerColor = palette.accentPrimary, contentColor = palette.onAccentPrimary),
        modifier = Modifier.weight(1f).testTag("files_import_doc_btn"),
      ) {
        Icon(Icons.Rounded.Description, contentDescription = null)
        Spacer(modifier = Modifier.width(6.dp))
        Text(strings.importDocument, maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
      OutlinedButton(
        onClick = {
          imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        modifier = Modifier.weight(1f).testTag("files_pick_image_btn"),
      ) {
        Icon(Icons.Rounded.Image, contentDescription = null, tint = palette.accentSecondary)
        Spacer(modifier = Modifier.width(6.dp))
        Text(strings.importImage, color = palette.accentSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
    }

    if (isFileBusy) {
      Spacer(modifier = Modifier.height(8.dp))
      LinearProgressIndicator(color = palette.accentSecondary, modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth())
    }

    Spacer(modifier = Modifier.height(10.dp))

    LazyColumn(
      modifier = Modifier.weight(1f).widthIn(max = 720.dp).fillMaxWidth(),
      contentPadding = PaddingValues(bottom = 84.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      if (fileActionOutput.isNotBlank()) {
        item {
          NovaGlassCard(highlighted = true, modifier = Modifier.fillMaxWidth()) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = if (isArabic) "نتيجة التحليل" else "Analysis Result",
                style = MaterialTheme.typography.titleMedium,
                color = palette.accentSecondary,
              )
              IconButton(onClick = { onSpeakText(fileActionOutput) }) {
                Icon(Icons.Rounded.VolumeUp, contentDescription = strings.listenSummary, tint = palette.accentSecondary)
              }
            }
            NovaMarkdownText(markdown = fileActionOutput)
          }
        }
      }

      items(files, key = { it.id }) { file ->
        NovaGlassCard(
          highlighted = selectedFile?.id == file.id,
          onClick = { selectedFile = file },
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = file.displayName,
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "${file.fileType} • ${file.categoryLabel} • ${file.sizeBytes / 1024} KB",
                style = MaterialTheme.typography.labelSmall,
                color = palette.accentSecondary,
              )
            }
            IconButton(
              onClick = {
                if (selectedFile?.id == file.id) selectedFile = null
                onDeleteFile(file.id)
              }
            ) {
              Icon(Icons.Rounded.Delete, contentDescription = "Delete file", tint = palette.error)
            }
          }
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = file.summary,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textMuted,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
          )
          Spacer(modifier = Modifier.height(8.dp))
          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            AssistChip(
              onClick = {
                selectedFile = file
                onAskAboutFile(
                  file,
                  if (isArabic) "لخّص هذا المستند في نقاط واضحة." else "Summarize this document in clear bullet points.",
                  cloudConsentChecked,
                )
              },
              label = { Text(strings.summarizeFile) },
              leadingIcon = { Icon(Icons.Rounded.Summarize, contentDescription = null) },
            )
            AssistChip(
              onClick = { onGenerateQa(file) },
              label = { Text(strings.generateQa) },
              leadingIcon = { Icon(Icons.Rounded.QuestionAnswer, contentDescription = null) },
            )
            if (file.tablesJson.length > 4) {
              AssistChip(
                onClick = {
                  selectedFile = file
                  showTablesDialog = true
                },
                label = { Text(strings.extractTables) },
                leadingIcon = { Icon(Icons.Rounded.TableChart, contentDescription = null) },
              )
            }
            AssistChip(
              onClick = { onSaveAsNote(file) },
              label = { Text(strings.createNoteFromFile) },
              leadingIcon = { Icon(Icons.Rounded.NoteAdd, contentDescription = null) },
            )
            AssistChip(
              onClick = { onSpeakText(file.summary) },
              label = { Text(strings.listenSummary) },
              leadingIcon = { Icon(Icons.Rounded.VolumeUp, contentDescription = null) },
            )
          }
        }
      }

      if (selectedFile != null) {
        val active = selectedFile!!
        item {
          NovaGlassCard(highlighted = true, modifier = Modifier.fillMaxWidth()) {
            Text(
              text = "${strings.askAboutFile}: ${active.displayName}",
              style = MaterialTheme.typography.titleMedium,
              color = palette.accentSecondary,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
              Checkbox(
                checked = cloudConsentChecked,
                onCheckedChange = { cloudConsentChecked = it },
              )
              Text(
                text =
                  if (isArabic) "أوافق على إرسال النص المستخرج لخادم Numes السحابي عند عدم توفر نموذج محلي"
                  else "Allow sending extracted text to Numes cloud proxy (leave unchecked for Local GGUF only)",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted,
              )
            }
            OutlinedTextField(
              value = askQuestionInput,
              onValueChange = { askQuestionInput = it },
              placeholder = { Text(if (isArabic) "اكتب سؤالك حول هذا الملف..." else "Ask a question about this file...") },
              modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(
              onClick = {
                if (askQuestionInput.isNotBlank()) {
                  onAskAboutFile(active, askQuestionInput, cloudConsentChecked)
                  askQuestionInput = ""
                }
              },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(strings.askAboutFile)
            }
          }
        }
      }
    }
  }

  if (showTablesDialog && selectedFile != null) {
    val rows = remember(selectedFile!!.tablesJson) {
      val list = mutableListOf<List<String>>()
      try {
        val arr = JSONArray(selectedFile!!.tablesJson)
        for (i in 0 until minOf(arr.length(), 40)) {
          val rowArr = arr.getJSONArray(i)
          val row = mutableListOf<String>()
          for (j in 0 until rowArr.length()) row.add(rowArr.optString(j))
          list.add(row)
        }
      } catch (_: Exception) {}
      list
    }
    AlertDialog(
      onDismissRequest = { showTablesDialog = false },
      containerColor = palette.glass,
      title = { Text(strings.extractTables, color = palette.accentSecondary) },
      text = {
        Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
          rows.forEach { row ->
            Text(row.joinToString("  |  "), style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showTablesDialog = false }) { Text(strings.cancel) }
      },
    )
  }
}
