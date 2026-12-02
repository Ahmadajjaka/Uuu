package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.model.OrbVisualState
import com.example.ui.theme.LocalNovaPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun NovaBackdrop(
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  val palette = LocalNovaPalette.current
  val primaryGlowAlpha = if (palette.isLight) 0.14f else 0.22f
  val secondaryGlowAlpha = if (palette.isLight) 0.12f else 0.16f

  Box(
    modifier =
      modifier.background(
        Brush.verticalGradient(
          colors = listOf(palette.backdropTop, palette.backdropMid, palette.backdropBottom)
        )
      )
  ) {
    Canvas(modifier = Modifier.matchParentSize()) {
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(palette.accentPrimary.copy(alpha = primaryGlowAlpha), Color.Transparent),
            center = Offset(size.width * 0.18f, size.height * 0.14f),
            radius = size.width * 0.72f,
          ),
        radius = size.width * 0.72f,
        center = Offset(size.width * 0.18f, size.height * 0.14f),
      )
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(palette.accentSecondary.copy(alpha = secondaryGlowAlpha), Color.Transparent),
            center = Offset(size.width * 0.86f, size.height * 0.42f),
            radius = size.width * 0.65f,
          ),
        radius = size.width * 0.65f,
        center = Offset(size.width * 0.86f, size.height * 0.42f),
      )
    }
    content()
  }
}

@Composable
fun NovaGlassCard(
  modifier: Modifier = Modifier,
  cornerRadius: Dp = 22.dp,
  highlighted: Boolean = false,
  onClick: (() -> Unit)? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  val palette = LocalNovaPalette.current
  val shape = RoundedCornerShape(cornerRadius)
  val borderBrush =
    if (highlighted) {
      Brush.linearGradient(
        listOf(
          palette.accentPrimary.copy(alpha = 0.85f),
          palette.accentSecondary.copy(alpha = 0.85f),
        )
      )
    } else {
      Brush.linearGradient(
        listOf(
          palette.glassBorder,
          palette.accentPrimary.copy(alpha = 0.24f),
          palette.accentSecondary.copy(alpha = 0.18f),
        )
      )
    }

  val bgColor =
    if (highlighted) palette.glassElevated.copy(alpha = if (palette.isLight) 0.96f else 0.90f)
    else palette.glass.copy(alpha = if (palette.isLight) 0.92f else 0.82f)

  Surface(
    modifier =
      modifier
        .clip(shape)
        .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier),
    shape = shape,
    color = bgColor,
    contentColor = palette.textPrimary,
    border = BorderStroke(1.dp, borderBrush),
    tonalElevation = if (palette.isLight) 3.dp else 6.dp,
    shadowElevation = if (palette.isLight) 4.dp else 0.dp,
  ) {
    Column(modifier = Modifier.padding(16.dp), content = content)
  }
}

@Composable
fun Nova3DOrb(
  orbState: OrbVisualState,
  rmsLevel: Float = 0f,
  sizeDp: Dp = 188.dp,
  contentDescriptionText: String = "NOVA AI 3D Neural Orb",
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalNovaPalette.current
  val transition = rememberInfiniteTransition(label = "nova_orb_anim")
  val rotation by
    transition.animateFloat(
      initialValue = 0f,
      targetValue = 360f,
      animationSpec =
        infiniteRepeatable(
          animation =
            tween(
              durationMillis =
                when (orbState) {
                  OrbVisualState.THINKING -> 2600
                  OrbVisualState.LISTENING -> 4200
                  OrbVisualState.SPEAKING -> 3400
                  OrbVisualState.ERROR -> 6000
                  OrbVisualState.IDLE -> 9000
                },
              easing = LinearEasing,
            ),
          repeatMode = RepeatMode.Restart,
        ),
      label = "orb_rotation",
    )

  val pulse by
    transition.animateFloat(
      initialValue = 0.88f,
      targetValue = 1.12f,
      animationSpec =
        infiniteRepeatable(
          animation =
            tween(
              durationMillis =
                when (orbState) {
                  OrbVisualState.THINKING -> 650
                  OrbVisualState.SPEAKING -> 520
                  OrbVisualState.LISTENING -> 850
                  OrbVisualState.ERROR -> 700
                  OrbVisualState.IDLE -> 2200
                },
              easing = FastOutSlowInEasing,
            ),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "orb_pulse",
    )

  val primaryGlow =
    when (orbState) {
      OrbVisualState.ERROR -> palette.error
      OrbVisualState.THINKING -> palette.accentPrimary
      OrbVisualState.LISTENING -> palette.accentSecondary
      OrbVisualState.SPEAKING -> palette.accentSecondary
      OrbVisualState.IDLE -> palette.accentPrimary
    }

  val secondaryGlow =
    when (orbState) {
      OrbVisualState.ERROR -> palette.warning
      else -> palette.accentSecondary
    }

  Box(
    modifier =
      modifier
        .size(sizeDp)
        .semantics { contentDescription = contentDescriptionText }
        .clickable(onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.size(sizeDp)) {
      val cx = size.width / 2f
      val cy = size.height / 2f
      val baseR = size.minDimension * 0.30f
      val audioBoost = if (orbState == OrbVisualState.LISTENING) rmsLevel * 0.24f else 0f
      val activeR = baseR * pulse * (1f + audioBoost)

      // Outer volumetric nebula halo
      drawCircle(
        brush =
          Brush.radialGradient(
            colors =
              listOf(
                primaryGlow.copy(alpha = 0.42f),
                secondaryGlow.copy(alpha = 0.16f),
                Color.Transparent,
              ),
            center = Offset(cx, cy),
            radius = size.minDimension * 0.50f,
          ),
        radius = size.minDimension * 0.50f,
        center = Offset(cx, cy),
      )

      // Reactive outer wave rings
      if (orbState != OrbVisualState.IDLE) {
        for (ring in 1..2) {
          val waveR = activeR * (1.28f + ring * 0.24f)
          drawCircle(
            color = secondaryGlow.copy(alpha = (0.36f / ring).coerceAtLeast(0.1f)),
            radius = waveR,
            center = Offset(cx, cy),
            style =
              Stroke(
                width = if (orbState == OrbVisualState.LISTENING) 3.5f else 2f,
                pathEffect =
                  if (orbState == OrbVisualState.THINKING) {
                    PathEffect.dashPathEffect(floatArrayOf(18f, 12f), rotation)
                  } else null,
              ),
          )
        }
      }

      // Three 3D orbital gyroscope rings
      val ringAngles = listOf(rotation, -rotation * 1.25f + 55f, rotation * 0.75f + 115f)
      val ringColors =
        listOf(
          palette.accentSecondary,
          palette.accentPrimary,
          palette.textPrimary.copy(alpha = 0.75f),
        )
      ringAngles.forEachIndexed { idx, angle ->
        rotate(degrees = angle, pivot = Offset(cx, cy)) {
          val rx = activeR * (1.34f - idx * 0.08f)
          val ry = activeR * (0.52f + idx * 0.14f)
          drawOval(
            brush =
              Brush.sweepGradient(
                colors =
                  listOf(
                    ringColors[idx].copy(alpha = 0.15f),
                    ringColors[idx].copy(alpha = 0.95f),
                    primaryGlow.copy(alpha = 0.75f),
                    ringColors[idx].copy(alpha = 0.15f),
                  ),
                center = Offset(cx, cy),
              ),
            topLeft = Offset(cx - rx, cy - ry),
            size = androidx.compose.ui.geometry.Size(rx * 2f, ry * 2f),
            style = Stroke(width = 3.2f),
          )
        }
      }

      // Luminous 3D crystalline sphere core
      drawCircle(
        brush =
          Brush.radialGradient(
            colors =
              listOf(
                palette.orbCoreCenter,
                secondaryGlow.copy(alpha = 0.92f),
                primaryGlow.copy(alpha = 0.95f),
                palette.orbCoreDeep,
              ),
            center = Offset(cx - activeR * 0.24f, cy - activeR * 0.24f),
            radius = activeR * 1.25f,
          ),
        radius = activeR,
        center = Offset(cx, cy),
      )

      // Specular glass highlight
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.72f), Color.Transparent),
            center = Offset(cx - activeR * 0.32f, cy - activeR * 0.34f),
            radius = activeR * 0.45f,
          ),
        radius = activeR * 0.45f,
        center = Offset(cx - activeR * 0.32f, cy - activeR * 0.34f),
      )

      // Orbiting energy particles
      val particleCount = 12
      for (i in 0 until particleCount) {
        val theta = ((rotation * 1.4f + i * (360f / particleCount)) * PI / 180.0)
        val orbitR = activeR * (1.16f + (i % 3) * 0.14f)
        val px = cx + (cos(theta) * orbitR).toFloat()
        val py = cy + (sin(theta) * orbitR * 0.68f).toFloat()
        drawCircle(
          color = if (i % 2 == 0) secondaryGlow else primaryGlow,
          radius = if (i % 3 == 0) 4.2f else 2.6f,
          center = Offset(px, py),
        )
      }
    }
  }
}
