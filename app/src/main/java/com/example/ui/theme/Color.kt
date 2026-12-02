package com.example.ui.theme

import androidx.compose.ui.graphics.Color

val NovaDeepBlack = Color(0xFF090B12)
val NovaObsidianSurface = Color(0xFF0E121D)
val NovaDarkGlass = Color(0xFF151927)
val NovaDarkGlassElevated = Color(0xFF1D2337)
val NovaGlassBorder = Color(0x33E9ECF5)
val NovaGlassHighlight = Color(0x1AFFFFFF)

val NovaPurple = Color(0xFF8057FF)
val NovaPurpleSoft = Color(0xFFA284FF)
val NovaPurpleContainer = Color(0xFF281D52)

val NovaCyan = Color(0xFF35D9FF)
val NovaCyanSoft = Color(0xFF7BE8FF)
val NovaCyanContainer = Color(0xFF0E3342)

val NovaSilverWhite = Color(0xFFE9ECF5)
val NovaSilverMuted = Color(0xFF9AA4BF)
val NovaSilverDim = Color(0xFF66708D)

val NovaEmerald = Color(0xFF2CE69B)
val NovaAmber = Color(0xFFFFB84D)
val NovaCrimson = Color(0xFFFF5A79)

data class NovaThemePalette(
  val isLight: Boolean,
  val backdropTop: Color,
  val backdropMid: Color,
  val backdropBottom: Color,
  val glass: Color,
  val glassElevated: Color,
  val glassBorder: Color,
  val codeSurface: Color,
  val accentPrimary: Color,
  val accentPrimaryContainer: Color,
  val accentSecondary: Color,
  val accentSecondaryContainer: Color,
  val orbCoreCenter: Color,
  val orbCoreDeep: Color,
  val textPrimary: Color,
  val textMuted: Color,
  val textDim: Color,
  val success: Color,
  val warning: Color,
  val error: Color,
  val onAccentPrimary: Color,
  val onAccentSecondary: Color,
)

val NightNovaPalette =
  NovaThemePalette(
    isLight = false,
    backdropTop = Color(0xFF090B12),
    backdropMid = Color(0xFF0E1222),
    backdropBottom = Color(0xFF090B12),
    glass = Color(0xFF151927),
    glassElevated = Color(0xFF1D2337),
    glassBorder = Color(0x33E9ECF5),
    codeSurface = Color(0xFF0A0D16),
    accentPrimary = Color(0xFF8057FF),
    accentPrimaryContainer = Color(0xFF281D52),
    accentSecondary = Color(0xFF35D9FF),
    accentSecondaryContainer = Color(0xFF0E3342),
    orbCoreCenter = Color(0xFFE9ECF5),
    orbCoreDeep = Color(0xFF160E35),
    textPrimary = Color(0xFFE9ECF5),
    textMuted = Color(0xFF9AA4BF),
    textDim = Color(0xFF66708D),
    success = Color(0xFF2CE69B),
    warning = Color(0xFFFFB84D),
    error = Color(0xFFFF5A79),
    onAccentPrimary = Color(0xFFFFFFFF),
    onAccentSecondary = Color(0xFF090B12),
  )

val DayNovaPalette =
  NovaThemePalette(
    isLight = true,
    backdropTop = Color(0xFFF3F7FE),
    backdropMid = Color(0xFFE5EEFF),
    backdropBottom = Color(0xFFF6F9FF),
    glass = Color(0xFFFFFFFF),
    glassElevated = Color(0xFFEEF4FF),
    glassBorder = Color(0x333B5BFF),
    codeSurface = Color(0xFFE8EEF9),
    accentPrimary = Color(0xFF3B5BFF),
    accentPrimaryContainer = Color(0xFFDEE6FF),
    accentSecondary = Color(0xFF0084C7),
    accentSecondaryContainer = Color(0xFFD6F1FF),
    orbCoreCenter = Color(0xFFFFFFFF),
    orbCoreDeep = Color(0xFF1C388C),
    textPrimary = Color(0xFF0F172A),
    textMuted = Color(0xFF475569),
    textDim = Color(0xFF64748B),
    success = Color(0xFF0D9F6E),
    warning = Color(0xFFD97706),
    error = Color(0xFFDC2626),
    onAccentPrimary = Color(0xFFFFFFFF),
    onAccentSecondary = Color(0xFFFFFFFF),
  )

val EmeraldNovaPalette =
  NovaThemePalette(
    isLight = false,
    backdropTop = Color(0xFF040E0C),
    backdropMid = Color(0xFF081F1A),
    backdropBottom = Color(0xFF040E0C),
    glass = Color(0xFF0B1F1B),
    glassElevated = Color(0xFF112C26),
    glassBorder = Color(0x3800E59B),
    codeSurface = Color(0xFF051310),
    accentPrimary = Color(0xFF00C98D),
    accentPrimaryContainer = Color(0xFF093A2C),
    accentSecondary = Color(0xFF5CEBFF),
    accentSecondaryContainer = Color(0xFF0B353F),
    orbCoreCenter = Color(0xFFE6FFF8),
    orbCoreDeep = Color(0xFF04261C),
    textPrimary = Color(0xFFE6FFF6),
    textMuted = Color(0xFF90C6B5),
    textDim = Color(0xFF568B7B),
    success = Color(0xFF2CE69B),
    warning = Color(0xFFFFC14D),
    error = Color(0xFFFF5E78),
    onAccentPrimary = Color(0xFF03140F),
    onAccentSecondary = Color(0xFF03140F),
  )

val GoldNovaPalette =
  NovaThemePalette(
    isLight = false,
    backdropTop = Color(0xFF120D08),
    backdropMid = Color(0xFF21170C),
    backdropBottom = Color(0xFF120D08),
    glass = Color(0xFF1D150D),
    glassElevated = Color(0xFF2A1F13),
    glassBorder = Color(0x40FFB300),
    codeSurface = Color(0xFF130E08),
    accentPrimary = Color(0xFFFFB300),
    accentPrimaryContainer = Color(0xFF473005),
    accentSecondary = Color(0xFFFF7A2F),
    accentSecondaryContainer = Color(0xFF46220B),
    orbCoreCenter = Color(0xFFFFF8E6),
    orbCoreDeep = Color(0xFF331B02),
    textPrimary = Color(0xFFFFF6E5),
    textMuted = Color(0xFFD6BE9A),
    textDim = Color(0xFF947D5B),
    success = Color(0xFF3CE39F),
    warning = Color(0xFFFFC44D),
    error = Color(0xFFFF647C),
    onAccentPrimary = Color(0xFF1A1104),
    onAccentSecondary = Color(0xFF1A1104),
  )
