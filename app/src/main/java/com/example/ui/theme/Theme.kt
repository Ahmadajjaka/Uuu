package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalNovaStrings
import com.example.core.i18n.stringsFor
import com.example.core.model.NovaThemeStyle

val LocalNovaPalette = staticCompositionLocalOf { NightNovaPalette }

fun paletteFor(style: NovaThemeStyle): NovaThemePalette =
  when (style) {
    NovaThemeStyle.NIGHT -> NightNovaPalette
    NovaThemeStyle.DAY -> DayNovaPalette
    NovaThemeStyle.EMERALD -> EmeraldNovaPalette
    NovaThemeStyle.GOLD -> GoldNovaPalette
  }

private fun colorSchemeFor(palette: NovaThemePalette): ColorScheme =
  if (palette.isLight) {
    lightColorScheme(
      primary = palette.accentPrimary,
      onPrimary = palette.onAccentPrimary,
      primaryContainer = palette.accentPrimaryContainer,
      onPrimaryContainer = palette.textPrimary,
      secondary = palette.accentSecondary,
      onSecondary = palette.onAccentSecondary,
      secondaryContainer = palette.accentSecondaryContainer,
      onSecondaryContainer = palette.textPrimary,
      tertiary = palette.success,
      onTertiary = palette.onAccentPrimary,
      background = palette.backdropTop,
      onBackground = palette.textPrimary,
      surface = palette.glass,
      onSurface = palette.textPrimary,
      surfaceVariant = palette.glassElevated,
      onSurfaceVariant = palette.textMuted,
      outline = palette.glassBorder,
      outlineVariant = palette.textDim,
      error = palette.error,
      onError = palette.onAccentPrimary,
    )
  } else {
    darkColorScheme(
      primary = palette.accentPrimary,
      onPrimary = palette.onAccentPrimary,
      primaryContainer = palette.accentPrimaryContainer,
      onPrimaryContainer = palette.textPrimary,
      secondary = palette.accentSecondary,
      onSecondary = palette.onAccentSecondary,
      secondaryContainer = palette.accentSecondaryContainer,
      onSecondaryContainer = palette.textPrimary,
      tertiary = palette.success,
      onTertiary = palette.onAccentSecondary,
      background = palette.backdropTop,
      onBackground = palette.textPrimary,
      surface = palette.glass,
      onSurface = palette.textPrimary,
      surfaceVariant = palette.glassElevated,
      onSurfaceVariant = palette.textMuted,
      outline = palette.glassBorder,
      outlineVariant = palette.textDim,
      error = palette.error,
      onError = palette.onAccentPrimary,
    )
  }

val NovaShapes =
  Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
  )

@Composable
fun NovaTheme(
  language: AppLanguage = AppLanguage.AR,
  themeStyle: NovaThemeStyle = NovaThemeStyle.NIGHT,
  content: @Composable () -> Unit,
) {
  val layoutDirection =
    if (language == AppLanguage.AR) LayoutDirection.Rtl else LayoutDirection.Ltr
  val strings = stringsFor(language)
  val palette = paletteFor(themeStyle)
  val scheme = colorSchemeFor(palette)

  CompositionLocalProvider(
    LocalLayoutDirection provides layoutDirection,
    LocalNovaStrings provides strings,
    LocalNovaPalette provides palette,
  ) {
    MaterialTheme(
      colorScheme = scheme,
      typography = NovaTypography,
      shapes = NovaShapes,
      content = content,
    )
  }
}
