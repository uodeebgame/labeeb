package com.egyphs.labeeb.ui.theme

import android.app.Activity
import android.provider.Settings
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

/** System fonts only (no runtime or custom font asset loading) for crisp RTL Arabic rendering. */
val NotoKufiFontFamily: FontFamily = FontFamily.SansSerif
val NotoSansArabicFontFamily: FontFamily = FontFamily.SansSerif
val RobotoNumericFontFamily: FontFamily = FontFamily.SansSerif

/** Prevents clipping of Arabic harakat (فتحة/ضمة/كسرة/شدّة/تنوين) above and below glyphs. */
val ArabicLineHeightStyle: LineHeightStyle = LineHeightStyle(
  alignment = LineHeightStyle.Alignment.Center,
  trim = LineHeightStyle.Trim.None
)

val ArabicPlatformTextStyle: PlatformTextStyle = PlatformTextStyle(
  includeFontPadding = true
)

val LabeebTypography = Typography(
  displayLarge = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.ExtraBold,
    fontSize = 30.sp,
    lineHeight = 48.sp,
    lineHeightStyle = ArabicLineHeightStyle,
    platformStyle = ArabicPlatformTextStyle
  ),
  headlineLarge = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.Bold,
    fontSize = 24.sp,
    lineHeight = 38.sp,
    lineHeightStyle = ArabicLineHeightStyle,
    platformStyle = ArabicPlatformTextStyle
  ),
  headlineMedium = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.Bold,
    fontSize = 21.sp,
    lineHeight = 34.sp,
    lineHeightStyle = ArabicLineHeightStyle,
    platformStyle = ArabicPlatformTextStyle
  ),
  titleLarge = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.Bold,
    fontSize = 19.sp,
    lineHeight = 30.sp,
    lineHeightStyle = ArabicLineHeightStyle,
    platformStyle = ArabicPlatformTextStyle
  ),
  titleMedium = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.SemiBold,
    fontSize = 17.sp,
    lineHeight = 26.sp,
    lineHeightStyle = ArabicLineHeightStyle,
    platformStyle = ArabicPlatformTextStyle
  ),
  bodyLarge = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.Medium,
    fontSize = 16.sp,
    lineHeight = 26.sp,
    lineHeightStyle = ArabicLineHeightStyle,
    platformStyle = ArabicPlatformTextStyle
  ),
  bodyMedium = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.Medium,
    fontSize = 15.sp,
    lineHeight = 24.sp,
    lineHeightStyle = ArabicLineHeightStyle,
    platformStyle = ArabicPlatformTextStyle
  ),
  labelLarge = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.Bold,
    fontSize = 14.sp,
    lineHeight = 22.sp,
    lineHeightStyle = ArabicLineHeightStyle,
    platformStyle = ArabicPlatformTextStyle
  ),
  labelMedium = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.SemiBold,
    fontSize = 12.sp,
    lineHeight = 19.sp,
    lineHeightStyle = ArabicLineHeightStyle,
    platformStyle = ArabicPlatformTextStyle
  ),
  labelSmall = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.Bold,
    fontSize = 12.sp,
    lineHeight = 19.sp,
    fontFeatureSettings = "tnum",
    lineHeightStyle = ArabicLineHeightStyle,
    platformStyle = ArabicPlatformTextStyle
  )
)

val LabeebShapes = Shapes(
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(16.dp),
  large = RoundedCornerShape(22.dp),
  extraLarge = RoundedCornerShape(28.dp)
)

@Immutable
data class DiwanPalette(
  val isDark: Boolean,
  val backgroundTop: Color,
  val backgroundBottom: Color,
  val lanternGlow: Color,
  val cardSurface: Color,
  val cardBevel: Color,
  val cardBorder: Color,
  val board: Color,
  val boardDim: Color,
  val onBoard: Color,
  val boardBorder: Color,
  val primaryTeal: Color,
  val primaryTealBevel: Color,
  val brassGold: Color,
  val brassGoldBevel: Color,
  val accentGoldText: Color,
  val onGold: Color,
  val crimson: Color,
  val crimsonBevel: Color,
  val success: Color,
  val successBevel: Color,
  val inkOutline: Color,
  val textPrimary: Color,
  val textSecondary: Color,
  val lockedSurface: Color,
  val slotInset: Color
)

/**
 * Dark Lantern Diwan (Default):
 * Deep emerald gradient #07120F -> #0E2A22, parchment #F7EEDC, gold #F2C56B,
 * correct green #3FA57A, wrong red #C4553F.
 */
val DarkDiwanPalette = DiwanPalette(
  isDark = true,
  backgroundTop = Color(0xFF07120F),
  backgroundBottom = Color(0xFF0E2A22),
  lanternGlow = Color(0x2BF2C56B),
  cardSurface = Color(0xFF112D25),
  cardBevel = Color(0xFF06130F),
  cardBorder = Color(0xFF265345),
  board = Color(0xFFF7EEDC),
  boardDim = Color(0xFFEBE0C8),
  onBoard = Color(0xFF23170A),
  boardBorder = Color(0xFF9C7235),
  primaryTeal = Color(0xFF167B65),
  primaryTealBevel = Color(0xFF0C4D3F),
  brassGold = Color(0xFFF2C56B),
  brassGoldBevel = Color(0xFFB3862F),
  accentGoldText = Color(0xFFF2C56B),
  onGold = Color(0xFF241600),
  crimson = Color(0xFFC4553F),
  crimsonBevel = Color(0xFF843121),
  success = Color(0xFF3FA57A),
  successBevel = Color(0xFF256D4E),
  inkOutline = Color(0xFF050E0B),
  textPrimary = Color(0xFFF4F7F5),
  textSecondary = Color(0xFFB7CFC6),
  lockedSurface = Color(0xFF0B201A),
  slotInset = Color(0xFF091915)
)

/**
 * Light Parchment Theme:
 * Warm parchment #F7EEDC with high-contrast emerald ink, gold accents, #3FA57A green, #C4553F red.
 */
val LightParchmentPalette = DiwanPalette(
  isDark = false,
  backgroundTop = Color(0xFFF7EEDC),
  backgroundBottom = Color(0xFFEDE0C4),
  lanternGlow = Color(0x26F2C56B),
  cardSurface = Color(0xFFFFFBF2),
  cardBevel = Color(0xFFD5C49E),
  cardBorder = Color(0xFF9B743B),
  board = Color(0xFFF7EEDC),
  boardDim = Color(0xFFEADBC0),
  onBoard = Color(0xFF23170A),
  boardBorder = Color(0xFF845A22),
  primaryTeal = Color(0xFF0F6B57),
  primaryTealBevel = Color(0xFF084437),
  brassGold = Color(0xFFF2C56B),
  brassGoldBevel = Color(0xFFB0832C),
  accentGoldText = Color(0xFF7D530E),
  onGold = Color(0xFF231600),
  crimson = Color(0xFFC4553F),
  crimsonBevel = Color(0xFF843121),
  success = Color(0xFF3FA57A),
  successBevel = Color(0xFF256D4E),
  inkOutline = Color(0xFF261A0B),
  textPrimary = Color(0xFF15201B),
  textSecondary = Color(0xFF4B3D2C),
  lockedSurface = Color(0xFFE2D4B6),
  slotInset = Color(0xFFE4D5B5)
)

private val DarkColorScheme = darkColorScheme(
  primary = Color(0xFF3FA57A),
  onPrimary = Color(0xFF041C13),
  primaryContainer = Color(0xFF112D25),
  onPrimaryContainer = Color(0xFFE5F7EE),
  secondary = Color(0xFFF2C56B),
  onSecondary = Color(0xFF241600),
  secondaryContainer = Color(0xFF6B4F19),
  onSecondaryContainer = Color(0xFFFFEDC7),
  tertiary = Color(0xFFC4553F),
  onTertiary = Color(0xFFFFFFFF),
  background = Color(0xFF07120F),
  onBackground = Color(0xFFF4F7F5),
  surface = Color(0xFF0E2A22),
  onSurface = Color(0xFFF4F7F5),
  surfaceVariant = Color(0xFF112D25),
  onSurfaceVariant = Color(0xFFB7CFC6),
  outline = Color(0xFF265345)
)

private val LightColorScheme = lightColorScheme(
  primary = Color(0xFF0F6B57),
  onPrimary = Color(0xFFFFFFFF),
  primaryContainer = Color(0xFFD2F0E5),
  onPrimaryContainer = Color(0xFF06251D),
  secondary = Color(0xFF7D530E),
  onSecondary = Color(0xFFFFFFFF),
  secondaryContainer = Color(0xFFF2C56B),
  onSecondaryContainer = Color(0xFF231600),
  tertiary = Color(0xFFC4553F),
  onTertiary = Color(0xFFFFFFFF),
  background = Color(0xFFF7EEDC),
  onBackground = Color(0xFF15201B),
  surface = Color(0xFFFFFBF2),
  onSurface = Color(0xFF15201B),
  surfaceVariant = Color(0xFFEDE0C4),
  onSurfaceVariant = Color(0xFF4B3D2C),
  outline = Color(0xFF9B743B)
)

val LocalDiwanPalette = staticCompositionLocalOf { DarkDiwanPalette }
val LocalReducedMotion = staticCompositionLocalOf { false }

/** Respects both the in-app reduced-motion setting and the Android system animator scale. */
@Composable
fun isEffectiveReducedMotion(appReducedMotion: Boolean): Boolean {
  val context = LocalContext.current
  val systemReduced = remember(context) {
    runCatching {
      Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }.getOrDefault(false)
  }
  return appReducedMotion || systemReduced
}

@Composable
fun LabeebTheme(
  darkTheme: Boolean = true,
  reducedMotion: Boolean = false,
  content: @Composable () -> Unit
) {
  val palette = if (darkTheme) DarkDiwanPalette else LightParchmentPalette
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
  val effectiveReducedMotion = isEffectiveReducedMotion(reducedMotion)
  val view = LocalView.current
  if (!view.isInEditMode) {
    SideEffect {
      val window = (view.context as? Activity)?.window ?: return@SideEffect
      val controller = WindowCompat.getInsetsController(window, view)
      controller.isAppearanceLightStatusBars = !darkTheme
      controller.isAppearanceLightNavigationBars = !darkTheme
    }
  }

  CompositionLocalProvider(
    LocalDiwanPalette provides palette,
    LocalReducedMotion provides effectiveReducedMotion,
    LocalLayoutDirection provides LayoutDirection.Rtl
  ) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = LabeebTypography,
      shapes = LabeebShapes,
      content = content
    )
  }
}
