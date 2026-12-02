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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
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
import com.example.core.model.LifeItemType
import com.example.data.local.LifeItemEntity
import com.example.ui.components.NovaGlassCard
import com.example.ui.theme.LocalNovaPalette

@Composable
fun LifeScreen(
  language: AppLanguage,
  items: List<LifeItemEntity>,
  commandFeedback: String,
  onRunCommand: (String) -> Unit,
  onAddLifeItem: (LifeItemType, String, String, Double?) -> Unit,
  onToggleComplete: (LifeItemEntity) -> Unit,
  onDeleteLifeItem: (String) -> Unit,
) {
  val strings = LocalNovaStrings.current
  val palette = LocalNovaPalette.current
  val isArabic = language == AppLanguage.AR

  var commandInput by remember { mutableStateOf("") }
  var typeFilter by remember { mutableStateOf<String?>(null) }
  var reportWindowDays by remember { mutableStateOf(1) } // 1=Daily, 7=Weekly, 30=Monthly
  var addDialogOpen by remember { mutableStateOf(false) }

  var newType by remember { mutableStateOf(LifeItemType.TASK) }
  var newTitle by remember { mutableStateOf("") }
  var newDetails by remember { mutableStateOf("") }
  var newAmount by remember { mutableStateOf("") }

  val now = System.currentTimeMillis()
  val cutoff = now - reportWindowDays * 24L * 3600L * 1000L
  val windowItems = remember(items, reportWindowDays) { items.filter { it.createdAt >= cutoff } }
  val completedTasks = windowItems.count { it.itemType == LifeItemType.TASK.id && it.status == "COMPLETED" }
  val totalTasks = windowItems.count { it.itemType == LifeItemType.TASK.id }
  val periodExpenses = windowItems.filter { it.itemType == LifeItemType.EXPENSE.id }.sumOf { it.amount ?: 0.0 }
  val totalStreak = items.filter { it.itemType == LifeItemType.HABIT.id }.sumOf { it.streakCount }

  val filteredItems =
    remember(items, typeFilter) {
      if (typeFilter == null) items else items.filter { it.itemType == typeFilter }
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
      Text(strings.lifeTitle, style = MaterialTheme.typography.headlineMedium, color = palette.textPrimary)
      Button(
        onClick = { addDialogOpen = true },
        colors = ButtonDefaults.buttonColors(containerColor = palette.accentPrimary, contentColor = palette.onAccentPrimary),
        modifier = Modifier.testTag("life_add_btn"),
      ) {
        Icon(Icons.Rounded.Add, contentDescription = null)
        Text(if (isArabic) "إضافة" else "Add")
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    // Natural Language Command Bar
    NovaGlassCard(highlighted = true, modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = commandInput,
          onValueChange = { commandInput = it },
          placeholder = { Text(strings.quickCommandHint) },
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("life_command_input"),
        )
        Button(
          onClick = {
            if (commandInput.isNotBlank()) {
              onRunCommand(commandInput)
              commandInput = ""
            }
          },
          modifier = Modifier.testTag("life_command_run_btn"),
        ) {
          Icon(Icons.Rounded.PlayArrow, contentDescription = strings.runCommand)
        }
      }
      Spacer(modifier = Modifier.height(6.dp))
      Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        val examples =
          if (isArabic) {
            listOf(
              "ذكرني غداً الساعة التاسعة",
              "سجل أنني أنفقت 20 يورو",
              "كم صرفت هذا الشهر؟",
              "ما هي مهامي؟",
            )
          } else {
            listOf(
              "Remind me tomorrow at 9 AM",
              "Spent 20 EUR",
              "How much did I spend this month?",
              "What are my tasks?",
            )
          }
        examples.forEach { sample ->
          AssistChip(onClick = { onRunCommand(sample) }, label = { Text(sample) })
        }
      }
      if (commandFeedback.isNotBlank()) {
        Spacer(modifier = Modifier.height(6.dp))
        Text(text = commandFeedback, style = MaterialTheme.typography.bodyMedium, color = palette.accentSecondary)
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    // Reports Summary Card
    NovaGlassCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
          1 to (if (isArabic) "يومي" else "Daily"),
          7 to (if (isArabic) "أسبوعي" else "Weekly"),
          30 to (if (isArabic) "شهري" else "Monthly"),
        ).forEach { (days, label) ->
          FilterChip(
            selected = reportWindowDays == days,
            onClick = { reportWindowDays = days },
            label = { Text(label) },
          )
        }
      }
      Spacer(modifier = Modifier.height(6.dp))
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
          text =
            if (isArabic) "المهام: $completedTasks / $totalTasks"
            else "Tasks: $completedTasks / $totalTasks",
          color = palette.success,
          style = MaterialTheme.typography.labelLarge,
        )
        Text(
          text =
            if (isArabic) "المصروفات: ${"%.2f".format(periodExpenses)} EUR"
            else "Spent: ${"%.2f".format(periodExpenses)} EUR",
          color = palette.warning,
          style = MaterialTheme.typography.labelLarge,
        )
        Text(
          text = if (isArabic) "السلاسل: $totalStreak" else "Streaks: $totalStreak",
          color = palette.accentSecondary,
          style = MaterialTheme.typography.labelLarge,
        )
      }
    }

    Spacer(modifier = Modifier.height(8.dp))

    Row(
      modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      FilterChip(
        selected = typeFilter == null,
        onClick = { typeFilter = null },
        label = { Text(if (isArabic) "الكل" else "All") },
      )
      LifeItemType.entries.forEach { type ->
        FilterChip(
          selected = typeFilter == type.id,
          onClick = { typeFilter = type.id },
          label = { Text(if (isArabic) type.labelAr else type.labelEn) },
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
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      items(filteredItems, key = { it.id }) { item ->
        val type = LifeItemType.fromId(item.itemType)
        val done = item.status == "COMPLETED"
        NovaGlassCard(modifier = Modifier.fillMaxWidth()) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              modifier = Modifier.weight(1f),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              IconButton(onClick = { onToggleComplete(item) }) {
                Icon(
                  imageVector =
                    when {
                      type == LifeItemType.HABIT -> Icons.Rounded.LocalFireDepartment
                      done -> Icons.Rounded.CheckCircle
                      else -> Icons.Rounded.RadioButtonUnchecked
                    },
                  contentDescription = "Toggle status",
                  tint =
                    when {
                      type == LifeItemType.HABIT -> palette.warning
                      done -> palette.success
                      else -> palette.accentSecondary
                    },
                )
              }
              Column {
                Text(
                  text = item.title,
                  style = MaterialTheme.typography.titleMedium,
                  color = if (done) palette.textMuted else palette.textPrimary,
                )
                Text(
                  text =
                    buildString {
                      append(if (isArabic) type.labelAr else type.labelEn)
                      if (item.amount != null) append(" • ${"%.2f".format(item.amount)} ${item.currency}")
                      if (type == LifeItemType.HABIT) append(" • ${item.streakCount}🔥")
                    },
                  style = MaterialTheme.typography.labelSmall,
                  color = palette.accentSecondary,
                )
              }
            }
            IconButton(onClick = { onDeleteLifeItem(item.id) }) {
              Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = palette.error)
            }
          }
          if (item.details.isNotBlank()) {
            Text(
              text = item.details,
              style = MaterialTheme.typography.bodyMedium,
              color = palette.textMuted,
            )
          }
        }
      }
    }
  }

  if (addDialogOpen) {
    AlertDialog(
      onDismissRequest = { addDialogOpen = false },
      containerColor = palette.glass,
      title = { Text(if (isArabic) "عنصر حياة جديد" else "New Life Item", color = palette.accentSecondary) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            LifeItemType.entries.forEach { t ->
              FilterChip(
                selected = newType == t,
                onClick = { newType = t },
                label = { Text(if (isArabic) t.labelAr else t.labelEn) },
              )
            }
          }
          OutlinedTextField(
            value = newTitle,
            onValueChange = { newTitle = it },
            label = { Text(if (isArabic) "العنوان" else "Title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = newDetails,
            onValueChange = { newDetails = it },
            label = { Text(if (isArabic) "التفاصيل" else "Details") },
            modifier = Modifier.fillMaxWidth(),
          )
          if (newType == LifeItemType.EXPENSE) {
            OutlinedTextField(
              value = newAmount,
              onValueChange = { newAmount = it },
              label = { Text(if (isArabic) "المبلغ (EUR)" else "Amount (EUR)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onAddLifeItem(newType, newTitle, newDetails, newAmount.toDoubleOrNull())
            newTitle = ""
            newDetails = ""
            newAmount = ""
            addDialogOpen = false
          }
        ) {
          Text(strings.send)
        }
      },
      dismissButton = {
        TextButton(onClick = { addDialogOpen = false }) { Text(strings.cancel) }
      },
    )
  }
}
