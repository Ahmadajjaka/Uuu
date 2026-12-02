package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.i18n.LocalNovaStrings
import com.example.core.model.OrbVisualState
import com.example.data.local.NovaSettingsState
import com.example.data.voice.VoiceUiState
import com.example.ui.theme.LocalNovaPalette
import com.example.ui.viewmodel.VoiceSessionResult

@Composable
fun GlobalFloatingVoiceFab(
  orbState: OrbVisualState,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val strings = LocalNovaStrings.current
  val palette = LocalNovaPalette.current
  FloatingActionButton(
    onClick = onClick,
    shape = CircleShape,
    containerColor = if (orbState == OrbVisualState.LISTENING) palette.accentSecondary else palette.accentPrimary,
    contentColor = if (orbState == OrbVisualState.LISTENING) palette.onAccentSecondary else palette.onAccentPrimary,
    modifier = modifier.size(60.dp).testTag("global_voice_fab"),
  ) {
    Icon(
      imageVector = if (orbState == OrbVisualState.LISTENING) Icons.Rounded.GraphicEq else Icons.Rounded.Mic,
      contentDescription = strings.voiceChatAction,
      modifier = Modifier.size(28.dp),
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceAssistantSheet(
  visible: Boolean,
  orbState: OrbVisualState,
  voiceUiState: VoiceUiState,
  voiceSession: VoiceSessionResult,
  settings: NovaSettingsState,
  onDismiss: () -> Unit,
  onStartListening: () -> Unit,
  onStopListening: () -> Unit,
  onStopSpeaking: () -> Unit,
  onReplay: () -> Unit,
  onToggleVoiceLanguage: () -> Unit,
) {
  if (!visible) return
  val strings = LocalNovaStrings.current
  val palette = LocalNovaPalette.current
  val context = LocalContext.current
  var permissionDeniedNotice by remember { mutableStateOf(false) }

  val micPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        permissionDeniedNotice = false
        onStartListening()
      } else {
        permissionDeniedNotice = true
      }
    }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = palette.glass,
    contentColor = palette.textPrimary,
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp, vertical = 12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        AssistChip(
          onClick = onToggleVoiceLanguage,
          label = { Text(settings.voiceLanguageTag) },
        )
        Text(
          text =
            when (orbState) {
              OrbVisualState.LISTENING -> strings.voiceListening
              OrbVisualState.THINKING -> strings.voiceThinking
              OrbVisualState.SPEAKING -> strings.voiceSpeaking
              OrbVisualState.ERROR -> strings.voiceError
              OrbVisualState.IDLE -> strings.voiceIdle
            },
          style = MaterialTheme.typography.titleMedium,
          color = palette.accentSecondary,
        )
        IconButton(onClick = onDismiss) {
          Icon(Icons.Rounded.Close, contentDescription = strings.cancel)
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      Nova3DOrb(
        orbState = orbState,
        rmsLevel = voiceUiState.rmsLevel,
        sizeDp = 160.dp,
        contentDescriptionText = strings.voiceTapToSpeak,
        onClick = {
          if (voiceUiState.isListening) {
            onStopListening()
          } else {
            val hasMic =
              ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
            if (hasMic) onStartListening()
            else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
          }
        },
      )

      Spacer(modifier = Modifier.height(12.dp))

      if (permissionDeniedNotice) {
        Text(
          text = strings.voicePermissionNeeded,
          color = MaterialTheme.colorScheme.error,
          style = MaterialTheme.typography.bodyMedium,
        )
      }

      val liveTranscript = voiceUiState.partialTranscript.ifBlank { voiceSession.transcript }
      if (liveTranscript.isNotBlank()) {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = palette.glassElevated,
          border = BorderStroke(1.dp, palette.accentPrimary.copy(alpha = 0.4f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = liveTranscript,
            style = MaterialTheme.typography.bodyLarge,
            color = palette.textPrimary,
            modifier = Modifier.padding(12.dp),
          )
        }
        Spacer(modifier = Modifier.height(8.dp))
      }

      if (voiceSession.reply.isNotBlank() || voiceSession.error != null) {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = palette.codeSurface,
          border = BorderStroke(1.dp, palette.accentSecondary.copy(alpha = 0.35f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(12.dp)) {
            if (voiceSession.engineLabel.isNotBlank()) {
              Text(
                text = voiceSession.engineLabel,
                style = MaterialTheme.typography.labelSmall,
                color = palette.accentSecondary,
              )
              Spacer(modifier = Modifier.height(4.dp))
            }
            Text(
              text = voiceSession.error ?: voiceSession.reply,
              style = MaterialTheme.typography.bodyMedium,
              color = if (voiceSession.error != null) palette.error else palette.textPrimary,
            )
          }
        }
        Spacer(modifier = Modifier.height(12.dp))
      } else {
        Text(
          text = strings.voiceTapToSpeak,
          style = MaterialTheme.typography.bodyMedium,
          color = palette.textMuted,
        )
        Spacer(modifier = Modifier.height(12.dp))
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
      ) {
        Button(
          onClick = {
            if (voiceUiState.isListening) onStopListening()
            else {
              val hasMic =
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                  PackageManager.PERMISSION_GRANTED
              if (hasMic) onStartListening()
              else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
          },
          colors =
            ButtonDefaults.buttonColors(
              containerColor = if (voiceUiState.isListening) palette.error else palette.accentPrimary,
              contentColor = palette.onAccentPrimary,
            ),
          modifier = Modifier.testTag("voice_capture_button"),
        ) {
          Icon(
            imageVector = if (voiceUiState.isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
            contentDescription = null,
          )
          Spacer(modifier = Modifier.size(6.dp))
          Text(if (voiceUiState.isListening) strings.stopGenerating else strings.voiceChatAction)
        }

        if (voiceUiState.isSpeaking) {
          OutlinedButton(onClick = onStopSpeaking) {
            Icon(Icons.Rounded.VolumeOff, contentDescription = null)
            Spacer(modifier = Modifier.size(4.dp))
            Text(strings.voiceStopAudio)
          }
        } else if (voiceUiState.lastSpokenReply.isNotBlank()) {
          OutlinedButton(onClick = onReplay) {
            Icon(Icons.Rounded.Replay, contentDescription = null)
            Spacer(modifier = Modifier.size(4.dp))
            Text(strings.voiceReplay)
          }
        }
      }
      Spacer(modifier = Modifier.height(12.dp))
    }
  }
}
