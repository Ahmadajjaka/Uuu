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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import com.example.data.local.AgentRunEntity
import com.example.data.local.IndexedFileEntity
import com.example.data.local.NovaSettingsState
import com.example.domain.agents.AgentCatalog
import com.example.domain.agents.AgentStepStatus
import com.example.ui.components.NovaGlassCard
import com.example.ui.components.NovaMarkdownText
import com.example.ui.theme.LocalNovaPalette
import com.example.ui.viewmodel.ActiveAgentWorkflow

@Composable
fun AgentsScreen(
  settings: NovaSettingsState,
  indexedFiles: List<IndexedFileEntity>,
  activeWorkflow: ActiveAgentWorkflow?,
  agentRuns: List<AgentRunEntity>,
  onStartWorkflow: (String, String, IndexedFileEntity?, Boolean) -> Unit,
  onApproveStep: (IndexedFileEntity?, Boolean) -> Unit,
  onRejectStep: () -> Unit,
) {
  val strings = LocalNovaStrings.current
  val palette = LocalNovaPalette.current
  val isArabic = settings.language == AppLanguage.AR

  var selectedAgentId by remember { mutableStateOf(AgentCatalog.agents.first().id) }
  var selectedFile by remember { mutableStateOf<IndexedFileEntity?>(null) }
  var goalInput by remember { mutableStateOf("") }
  var allowCloud by remember { mutableStateOf(false) }

  LazyColumn(
    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
    contentPadding = PaddingValues(bottom = 84.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    item {
      Text(
        text = strings.agentsTitle,
        style = MaterialTheme.typography.headlineMedium,
        color = palette.textPrimary,
        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
      )
    }

    item {
      Row(
        modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        AgentCatalog.agents.forEach { agent ->
          FilterChip(
            selected = selectedAgentId == agent.id,
            onClick = { selectedAgentId = agent.id },
            leadingIcon = { Icon(Icons.Rounded.SmartToy, contentDescription = null) },
            label = { Text(if (isArabic) agent.nameAr else agent.nameEn) },
          )
        }
      }
    }

    item {
      val agent = AgentCatalog.agents.first { it.id == selectedAgentId }
      NovaGlassCard(highlighted = true, modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
        Text(
          text = if (isArabic) agent.nameAr else agent.nameEn,
          style = MaterialTheme.typography.titleLarge,
          color = palette.accentSecondary,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = if (isArabic) agent.descriptionAr else agent.descriptionEn,
          style = MaterialTheme.typography.bodyMedium,
          color = palette.textMuted,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          AssistChip(onClick = {}, label = { Text("Engine: ${agent.defaultEngine.id}") })
          agent.allowedTools.forEach { tool ->
            AssistChip(onClick = {}, label = { Text(tool) })
          }
        }

        if (indexedFiles.isNotEmpty()) {
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = if (isArabic) "ملف سياق اختياري:" else "Optional Context File:",
            style = MaterialTheme.typography.labelLarge,
            color = palette.textPrimary,
          )
          Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(
              selected = selectedFile == null,
              onClick = { selectedFile = null },
              label = { Text(if (isArabic) "بدون ملف" else "None") },
            )
            indexedFiles.take(6).forEach { file ->
              FilterChip(
                selected = selectedFile?.id == file.id,
                onClick = { selectedFile = file },
                label = { Text(file.displayName) },
              )
            }
          }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          Checkbox(checked = allowCloud, onCheckedChange = { allowCloud = it })
          Text(
            text =
              if (isArabic) "السماح للوكيل باستخدام DeepSeek السحابي عند توفر الإنترنت"
              else "Allow agent to use Numes DeepSeek cloud when online",
            style = MaterialTheme.typography.labelSmall,
            color = palette.textMuted,
          )
        }

        OutlinedTextField(
          value = goalInput,
          onValueChange = { goalInput = it },
          label = { Text(if (isArabic) "هدف الوكيل أو المهمة" else "Agent Goal or Workflow Prompt") },
          minLines = 2,
          modifier = Modifier.fillMaxWidth().testTag("agent_goal_input"),
        )
        Spacer(modifier = Modifier.height(10.dp))
        Button(
          onClick = {
            if (goalInput.isNotBlank()) {
              onStartWorkflow(selectedAgentId, goalInput, selectedFile, allowCloud)
            }
          },
          colors =
            ButtonDefaults.buttonColors(
              containerColor = palette.accentPrimary,
              contentColor = palette.onAccentPrimary,
            ),
          modifier = Modifier.fillMaxWidth().testTag("agent_run_btn"),
        ) {
          Icon(Icons.Rounded.PlayArrow, contentDescription = null)
          Spacer(modifier = Modifier.width(6.dp))
          Text(strings.runAgentPlan)
        }
      }
    }

    if (activeWorkflow != null) {
      item {
        NovaGlassCard(highlighted = true, modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
          Text(
            text = if (isArabic) "سير العمل النشط" else "Active Workflow",
            style = MaterialTheme.typography.titleMedium,
            color = palette.accentSecondary,
          )
          Spacer(modifier = Modifier.height(8.dp))
          activeWorkflow.steps.forEach { step ->
            Row(
              modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                  imageVector =
                    if (step.status == AgentStepStatus.COMPLETED) Icons.Rounded.CheckCircle
                    else Icons.Rounded.Shield,
                  contentDescription = null,
                  tint =
                    when (step.status) {
                      AgentStepStatus.COMPLETED -> palette.success
                      AgentStepStatus.AWAITING_APPROVAL -> palette.warning
                      AgentStepStatus.RUNNING -> palette.accentSecondary
                      else -> palette.textMuted
                    },
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                  Text(
                    text = "${step.index}. ${if (isArabic) step.titleAr else step.titleEn}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textPrimary,
                  )
                  Text(
                    text = "${step.toolName} • ${step.status.name}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                  )
                }
              }
            }
            if (step.status == AgentStepStatus.AWAITING_APPROVAL) {
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                  onClick = { onApproveStep(selectedFile, allowCloud) },
                  colors =
                    ButtonDefaults.buttonColors(
                      containerColor = palette.success,
                      contentColor = palette.onAccentSecondary,
                    ),
                  modifier = Modifier.testTag("agent_approve_btn"),
                ) {
                  Text(strings.approveStep)
                }
                OutlinedButton(
                  onClick = onRejectStep,
                  modifier = Modifier.testTag("agent_reject_btn"),
                ) {
                  Text(strings.rejectStep)
                }
              }
            }
          }

          if (activeWorkflow.generatedOutput.isNotBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            NovaMarkdownText(markdown = activeWorkflow.generatedOutput)
          }
        }
      }
    }

    if (agentRuns.isNotEmpty()) {
      item {
        Text(
          text = if (isArabic) "سجل تشغيل الوكلاء" else "Past Agent Runs",
          style = MaterialTheme.typography.titleMedium,
          color = palette.textPrimary,
          modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
        )
      }
      items(agentRuns.take(8), key = { it.id }) { run ->
        NovaGlassCard(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
          Text(run.goalPrompt, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
          Text("${run.agentId} • ${run.status}", style = MaterialTheme.typography.labelSmall, color = palette.accentSecondary)
          if (run.outputSummary.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(run.outputSummary, style = MaterialTheme.typography.bodyMedium, color = palette.textMuted, maxLines = 3)
          }
        }
      }
    }
  }
}
