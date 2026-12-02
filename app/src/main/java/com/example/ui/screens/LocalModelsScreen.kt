package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalNovaStrings
import com.example.core.model.LocalModelCategory
import com.example.data.local.LocalModelEntity
import com.example.data.localai.DeviceMemorySnapshot
import com.example.ui.components.NovaGlassCard
import com.example.ui.theme.LocalNovaPalette

@Composable
fun LocalModelsScreen(
  language: AppLanguage,
  models: List<LocalModelEntity>,
  loadedModelId: String?,
  deviceMemory: DeviceMemorySnapshot,
  modelFeedback: String?,
  onDownloadModel: (String) -> Unit,
  onLoadModel: (String) -> Unit,
  onUnloadModel: () -> Unit,
  onDeleteModel: (String) -> Unit,
  onBenchmarkModel: (String) -> Unit,
  onImportGguf: (Uri, String, String) -> Unit,
  onClearFeedback: () -> Unit,
) {
  val strings = LocalNovaStrings.current
  val palette = LocalNovaPalette.current
  val isArabic = language == AppLanguage.AR

  var categoryFilter by remember { mutableStateOf<String?>(null) }
  var pendingDownloadModel by remember { mutableStateOf<LocalModelEntity?>(null) }
  var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
  var importCategory by remember { mutableStateOf("A") }

  val ggufPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) pendingImportUri = uri
    }

  val filteredModels =
    remember(models, categoryFilter) {
      if (categoryFilter == null) models else models.filter { it.categoryCode == categoryFilter }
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
      Text(strings.localModelsTitle, style = MaterialTheme.typography.headlineMedium, color = palette.textPrimary)
      OutlinedButton(
        onClick = { ggufPicker.launch(arrayOf("*/*")) },
        modifier = Modifier.testTag("models_import_gguf_btn"),
      ) {
        Icon(Icons.Rounded.FileOpen, contentDescription = null, tint = palette.accentSecondary)
        Spacer(modifier = Modifier.width(6.dp))
        Text(strings.importGguf, color = palette.accentSecondary)
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    NovaGlassCard(highlighted = true, modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text =
              if (isArabic)
                "الذاكرة المتاحة: ${deviceMemory.availableRamMb} / ${deviceMemory.totalRamMb} MB • المساحة الحرة: ${deviceMemory.freeStorageMb} MB"
              else
                "Free RAM: ${deviceMemory.availableRamMb} / ${deviceMemory.totalRamMb} MB • Free Storage: ${deviceMemory.freeStorageMb} MB",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textPrimary,
          )
          Text(
            text =
              if (loadedModelId != null) "${strings.activeModelLabel}: $loadedModelId"
              else strings.noLocalModelLoaded,
            style = MaterialTheme.typography.labelSmall,
            color = if (loadedModelId != null) palette.success else palette.warning,
          )
        }
        if (loadedModelId != null) {
          Button(
            onClick = onUnloadModel,
            colors =
              ButtonDefaults.buttonColors(
                containerColor = palette.error,
                contentColor = palette.onAccentPrimary,
              ),
          ) {
            Icon(Icons.Rounded.StopCircle, contentDescription = null)
            Spacer(modifier = Modifier.width(4.dp))
            Text(strings.unloadModel)
          }
        }
      }
      if (!modelFeedback.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(6.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(modelFeedback, style = MaterialTheme.typography.bodyMedium, color = palette.accentSecondary, modifier = Modifier.weight(1f))
          TextButton(onClick = onClearFeedback) { Text(strings.cancel) }
        }
      }
    }

    Spacer(modifier = Modifier.height(8.dp))

    Row(
      modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      FilterChip(
        selected = categoryFilter == null,
        onClick = { categoryFilter = null },
        label = { Text(if (isArabic) "الكل" else "All") },
      )
      LocalModelCategory.entries.forEach { cat ->
        FilterChip(
          selected = categoryFilter == cat.code,
          onClick = { categoryFilter = cat.code },
          label = { Text("${cat.code}: ${if (isArabic) cat.labelAr else cat.labelEn}") },
        )
      }
    }

    Spacer(modifier = Modifier.height(8.dp))

    LazyColumn(
      modifier = Modifier.weight(1f).widthIn(max = 720.dp).fillMaxWidth(),
      contentPadding = PaddingValues(bottom = 84.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      items(filteredModels, key = { it.id }) { model ->
        val sizeMb = model.downloadSizeBytes / (1024L * 1024L)
        val ramWarning = deviceMemory.availableRamMb < model.estimatedRamMb
        val isLoaded = loadedModelId == model.id || model.status == "LOADED"
        val isInstalled = !model.localPath.isNullOrBlank() && model.status in setOf("INSTALLED", "LOADED", "LOADING")

        NovaGlassCard(highlighted = isLoaded, modifier = Modifier.fillMaxWidth()) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(model.name, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
              Text(
                text = "${model.categoryCode} • ${model.family} • ${model.quantization} • ${model.license}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.accentSecondary,
              )
            }
            AssistChip(
              onClick = {},
              label = { Text(model.status) },
            )
          }

          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text =
              if (isArabic)
                "الحجم: ${sizeMb}MB • الذاكرة المطلوبة: ~${model.estimatedRamMb}MB • اللغات: ${model.supportedLanguages}"
              else
                "Size: ${sizeMb}MB • Est RAM: ~${model.estimatedRamMb}MB • Languages: ${model.supportedLanguages}",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textMuted,
          )

          if (ramWarning) {
            Text(
              text =
                if (isArabic) "تحذير: الذاكرة المتاحة حالياً أقل من الموصى به لهذا النموذج."
                else "Warning: Free RAM is lower than recommended for this model.",
              style = MaterialTheme.typography.labelSmall,
              color = palette.warning,
            )
          }
          if (model.lastBenchmarkTps != null) {
            Text(
              text = "Speed: ${"%.2f".format(model.lastBenchmarkTps)} tok/s",
              style = MaterialTheme.typography.labelSmall,
              color = palette.success,
            )
          }

          if (model.status == "DOWNLOADING" || model.status == "LOADING") {
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
              progress = { model.downloadProgress.coerceIn(0.05f, 1f) },
              color = palette.accentSecondary,
              trackColor = palette.glassElevated,
              modifier = Modifier.fillMaxWidth(),
            )
          }

          Spacer(modifier = Modifier.height(8.dp))
          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            if (!isInstalled && model.downloadUrl.isNotBlank()) {
              Button(
                onClick = { pendingDownloadModel = model },
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = palette.accentPrimary,
                    contentColor = palette.onAccentPrimary,
                  ),
                modifier = Modifier.testTag("download_model_${model.id}"),
              ) {
                Icon(Icons.Rounded.Download, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text(strings.download)
              }
            }
            if (isInstalled && !isLoaded) {
              Button(
                onClick = { onLoadModel(model.id) },
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = palette.success,
                    contentColor = palette.onAccentSecondary,
                  ),
              ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text(strings.loadModel)
              }
            }
            if (isLoaded) {
              OutlinedButton(onClick = onUnloadModel) {
                Icon(Icons.Rounded.Memory, contentDescription = null, tint = palette.warning)
                Spacer(modifier = Modifier.width(4.dp))
                Text(strings.unloadModel, color = palette.warning)
              }
              if (model.categoryCode != "F") {
                OutlinedButton(onClick = { onBenchmarkModel(model.id) }) {
                  Icon(Icons.Rounded.Speed, contentDescription = null, tint = palette.accentSecondary)
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(strings.benchmarkModel, color = palette.accentSecondary)
                }
              }
            }
            if (isInstalled) {
              IconButton(onClick = { onDeleteModel(model.id) }) {
                Icon(Icons.Rounded.Delete, contentDescription = strings.deleteModel, tint = palette.error)
              }
            }
          }
        }
      }
    }
  }

  pendingDownloadModel?.let { target ->
    val sizeMb = target.downloadSizeBytes / (1024L * 1024L)
    AlertDialog(
      onDismissRequest = { pendingDownloadModel = null },
      containerColor = palette.glass,
      title = { Text(strings.downloadConfirmTitle, color = palette.accentSecondary) },
      text = {
        Text(
          text =
            if (isArabic)
              "هل تؤكد تنزيل ${target.name}؟\nالحجم: ~${sizeMb} MB\nالرام المطلوب: ~${target.estimatedRamMb} MB\nالرخصة: ${target.license}"
            else
              "Confirm downloading ${target.name}?\nSize: ~${sizeMb} MB\nEstimated RAM: ~${target.estimatedRamMb} MB\nLicense: ${target.license}",
          color = palette.textPrimary,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onDownloadModel(target.id)
            pendingDownloadModel = null
          }
        ) {
          Text(strings.download)
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDownloadModel = null }) { Text(strings.cancel) }
      },
    )
  }

  pendingImportUri?.let { uri ->
    AlertDialog(
      onDismissRequest = { pendingImportUri = null },
      containerColor = palette.glass,
      title = { Text(strings.importGguf, color = palette.accentSecondary) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = if (isArabic) "اختر تصنيف النموذج المستورد:" else "Select model category:",
            color = palette.textPrimary,
          )
          Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            LocalModelCategory.entries.forEach { cat ->
              FilterChip(
                selected = importCategory == cat.code,
                onClick = { importCategory = cat.code },
                label = { Text(cat.code) },
              )
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val fileName = uri.lastPathSegment?.substringAfterLast('/') ?: "custom_model.gguf"
            onImportGguf(uri, fileName, importCategory)
            pendingImportUri = null
          }
        ) {
          Text(strings.importGguf)
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingImportUri = null }) { Text(strings.cancel) }
      },
    )
  }
}
