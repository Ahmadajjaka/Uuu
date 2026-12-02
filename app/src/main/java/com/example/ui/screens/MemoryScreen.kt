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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalNovaStrings
import com.example.core.model.MemoryCategory
import com.example.ui.components.NovaGlassCard
import com.example.ui.theme.LocalNovaPalette
import com.example.ui.viewmodel.DecryptedMemoryUi

@Composable
fun MemoryScreen(
  language: AppLanguage,
  memories: List<DecryptedMemoryUi>,
  searchQuery: String,
  categoryFilter: String?,
  onSearchChange: (String) -> Unit,
  onCategoryChange: (String?) -> Unit,
  onUpsertMemory: (String?, String, String, MemoryCategory, String) -> Unit,
  onDeleteMemory: (String) -> Unit,
) {
  val strings = LocalNovaStrings.current
  val palette = LocalNovaPalette.current
  val isArabic = language == AppLanguage.AR

  var editorOpen by remember { mutableStateOf(false) }
  var editingId by remember { mutableStateOf<String?>(null) }
  var titleInput by remember { mutableStateOf("") }
  var contentInput by remember { mutableStateOf("") }
  var tagsInput by remember { mutableStateOf("") }
  var selectedCategory by remember { mutableStateOf(MemoryCategory.PERSONAL) }

  Column(
    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Row(
      modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(strings.memoryTitle, style = MaterialTheme.typography.headlineMedium, color = palette.textPrimary)
      Button(
        onClick = {
          editingId = null
          titleInput = ""
          contentInput = ""
          tagsInput = ""
          selectedCategory = MemoryCategory.PERSONAL
          editorOpen = true
        },
        colors = ButtonDefaults.buttonColors(containerColor = palette.accentPrimary, contentColor = palette.onAccentPrimary),
        modifier = Modifier.testTag("memory_add_btn"),
      ) {
        Icon(Icons.Rounded.Add, contentDescription = null)
        Text(strings.addMemory)
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    NovaGlassCard(highlighted = true, modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(Icons.Rounded.Lock, contentDescription = null, tint = palette.success)
        Text(
          text = strings.memoryConsentBanner,
          style = MaterialTheme.typography.bodyMedium,
          color = palette.textPrimary,
        )
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    OutlinedTextField(
      value = searchQuery,
      onValueChange = onSearchChange,
      leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.accentSecondary) },
      placeholder = { Text(strings.searchMemoryPlaceholder) },
      singleLine = true,
      modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().testTag("memory_search_input"),
    )

    Spacer(modifier = Modifier.height(8.dp))

    Row(
      modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      FilterChip(
        selected = categoryFilter == null,
        onClick = { onCategoryChange(null) },
        label = { Text(if (isArabic) "الكل" else "All") },
      )
      MemoryCategory.entries.forEach { cat ->
        FilterChip(
          selected = categoryFilter == cat.id,
          onClick = { onCategoryChange(cat.id) },
          label = { Text(if (isArabic) cat.labelAr else cat.labelEn) },
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = palette.accentPrimaryContainer,
              selectedLabelColor = palette.accentSecondary,
            ),
        )
      }
    }

    Spacer(modifier = Modifier.height(8.dp))

    LazyColumn(
      modifier = Modifier.weight(1f).widthIn(max = 720.dp).fillMaxWidth(),
      contentPadding = PaddingValues(bottom = 84.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      items(memories, key = { it.entity.id }) { item ->
        val cat = MemoryCategory.fromId(item.entity.category)
        NovaGlassCard(modifier = Modifier.fillMaxWidth()) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            AssistChip(
              onClick = {},
              label = { Text("${if (isArabic) cat.labelAr else cat.labelEn} • ${item.entity.sourceType}") },
            )
            Row {
              IconButton(
                onClick = {
                  editingId = item.entity.id
                  titleInput = item.entity.title
                  contentInput = item.plainContent
                  tagsInput = item.entity.tagsCsv
                  selectedCategory = cat
                  editorOpen = true
                }
              ) {
                Icon(Icons.Rounded.Edit, contentDescription = "Edit memory", tint = palette.accentSecondary)
              }
              IconButton(onClick = { onDeleteMemory(item.entity.id) }) {
                Icon(Icons.Rounded.Delete, contentDescription = "Delete memory", tint = palette.error)
              }
            }
          }
          Text(
            text = item.entity.title,
            style = MaterialTheme.typography.titleMedium,
            color = palette.textPrimary,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = item.plainContent,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textMuted,
          )
        }
      }
    }
  }

  if (editorOpen) {
    AlertDialog(
      onDismissRequest = { editorOpen = false },
      containerColor = palette.glass,
      title = { Text(strings.addMemory, color = palette.accentSecondary) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MemoryCategory.entries.forEach { cat ->
              FilterChip(
                selected = selectedCategory == cat,
                onClick = { selectedCategory = cat },
                label = { Text(if (isArabic) cat.labelAr else cat.labelEn) },
              )
            }
          }
          OutlinedTextField(
            value = titleInput,
            onValueChange = { titleInput = it },
            label = { Text(if (isArabic) "العنوان" else "Title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = contentInput,
            onValueChange = { contentInput = it },
            label = { Text(if (isArabic) "المعلومة المشفرة" else "Encrypted Content") },
            minLines = 3,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = tagsInput,
            onValueChange = { tagsInput = it },
            label = { Text(if (isArabic) "وسوم (اختياري)" else "Tags (optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onUpsertMemory(editingId, titleInput, contentInput, selectedCategory, tagsInput)
            editorOpen = false
          }
        ) {
          Text(strings.send)
        }
      },
      dismissButton = {
        TextButton(onClick = { editorOpen = false }) { Text(strings.cancel) }
      },
    )
  }
}
