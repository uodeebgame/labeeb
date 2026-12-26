package com.egyphs.labeeb.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.egyphs.labeeb.R
import com.egyphs.labeeb.data.model.LabeebMood
import com.egyphs.labeeb.ui.theme.ArabicLineHeightStyle
import com.egyphs.labeeb.ui.theme.ArabicPlatformTextStyle
import com.egyphs.labeeb.ui.theme.LocalDiwanPalette
import com.egyphs.labeeb.ui.theme.LocalReducedMotion
import com.egyphs.labeeb.ui.theme.NotoKufiFontFamily
import com.egyphs.labeeb.ui.theme.NotoSansArabicFontFamily
import com.egyphs.labeeb.ui.theme.RobotoNumericFontFamily
import kotlin.math.PI
import kotlin.math.sin

/**
 * Full-bleed Arab Diwan background (#07120F -> #0E2A22) with static lantern glow and geometric lattice.
 */
@Composable
fun DiwanBackground(
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit
) {
  val palette = LocalDiwanPalette.current
  val reducedMotion = LocalReducedMotion.current
  val ambientPhase = if (reducedMotion) {
    0f
  } else {
    val transition = rememberInfiniteTransition(label = "diwan_ambient")
    val phase by transition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 8500, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse
      ),
      label = "diwan_lantern_phase"
    )
    phase
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          colors = listOf(palette.backgroundTop, palette.backgroundBottom)
        )
      )
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val lanternCenter = Offset(
        x = size.width * (0.44f + 0.12f * ambientPhase),
        y = size.height * (0.12f + 0.04f * ambientPhase)
      )
      val lanternRadius = size.width * (0.68f + 0.08f * ambientPhase)
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(palette.lanternGlow, Color.Transparent),
          center = lanternCenter,
          radius = lanternRadius
        ),
        center = lanternCenter,
        radius = lanternRadius
      )
      val step = 56.dp.toPx()
      val strokeColor = if (palette.isDark) Color(0x0CF2C56B) else Color(0x0E845A22)
      var y = 0f
      while (y < size.height + step) {
        var x = 0f
        while (x < size.width + step) {
          drawLine(strokeColor, Offset(x, y - step / 2), Offset(x + step / 2, y), 1.2f)
          drawLine(strokeColor, Offset(x + step / 2, y), Offset(x, y + step / 2), 1.2f)
          x += step
        }
        y += step
      }
    }
    Box(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 600.dp)
        .align(Alignment.TopCenter),
      content = content
    )
  }
}

/**
 * Tactile 2.5D button with 90ms press scale (0.94f) + spring back driven strictly on graphicsLayer (60fps).
 */
@Composable
fun BevelButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  containerColor: Color = LocalDiwanPalette.current.brassGold,
  bevelColor: Color = LocalDiwanPalette.current.brassGoldBevel,
  contentColor: Color = LocalDiwanPalette.current.onGold,
  icon: ImageVector? = null,
  enabled: Boolean = true,
  preserveColorsWhenDisabled: Boolean = false,
  testTag: String? = null,
  cornerRadius: Dp = 16.dp,
  bevelHeight: Dp = 4.dp,
  minHeight: Dp = 52.dp,
  fontSize: TextUnit? = null
) {
  val palette = LocalDiwanPalette.current
  val reducedMotion = LocalReducedMotion.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val density = LocalDensity.current
  val bevelPx = with(density) { bevelHeight.toPx() }

  val scale by animateFloatAsState(
    targetValue = if (isPressed && enabled && !reducedMotion) 0.94f else 1f,
    animationSpec = if (isPressed) tween(90) else spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMediumLow),
    label = "btn_scale"
  )
  val translateY by animateFloatAsState(
    targetValue = if (isPressed && enabled && !reducedMotion) bevelPx * 0.7f else 0f,
    animationSpec = if (isPressed) tween(90) else spring(stiffness = 700f),
    label = "btn_y"
  )

  val keepColor = enabled || preserveColorsWhenDisabled
  val actualContainer by animateColorAsState(
    targetValue = if (!keepColor) palette.lockedSurface else if (isPressed && reducedMotion) bevelColor else containerColor,
    animationSpec = tween(90),
    label = "btn_color"
  )
  val actualBevel = if (keepColor) bevelColor else palette.inkOutline
  val actualContent = if (keepColor) contentColor else palette.textSecondary

  Box(
    modifier = modifier
      .heightIn(min = minHeight + bevelHeight)
      .graphicsLayer {
        scaleX = scale
        scaleY = scale
      }
      .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
      .clickable(
        interactionSource = interactionSource,
        indication = null,
        enabled = enabled,
        onClick = onClick
      )
  ) {
    Box(
      modifier = Modifier
        .matchParentSize()
        .padding(top = bevelHeight)
        .clip(RoundedCornerShape(cornerRadius))
        .background(actualBevel)
    )
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = minHeight)
        .graphicsLayer { translationY = translateY }
        .clip(RoundedCornerShape(cornerRadius))
        .background(actualContainer)
        .border(1.5.dp, palette.inkOutline.copy(alpha = 0.55f), RoundedCornerShape(cornerRadius))
        .padding(horizontal = 16.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically
    ) {
      if (icon != null) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = actualContent,
          modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(8.dp))
      }
      val resolvedFontSize = fontSize ?: MaterialTheme.typography.titleMedium.fontSize
      Text(
        text = text,
        color = actualContent,
        style = MaterialTheme.typography.titleMedium.copy(
          fontFamily = NotoKufiFontFamily,
          fontWeight = FontWeight.Bold,
          fontSize = resolvedFontSize,
          lineHeight = resolvedFontSize * 1.5f,
          lineHeightStyle = ArabicLineHeightStyle,
          platformStyle = ArabicPlatformTextStyle
        ),
        maxLines = 2,
        textAlign = TextAlign.Center,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

/**
 * Elevated 2.5D card with static shadow bevel and 90ms scale press purely on graphicsLayer.
 */
@Composable
fun BevelCard(
  modifier: Modifier = Modifier,
  containerColor: Color = LocalDiwanPalette.current.cardSurface,
  bevelColor: Color = LocalDiwanPalette.current.cardBevel,
  borderColor: Color = LocalDiwanPalette.current.cardBorder,
  cornerRadius: Dp = 18.dp,
  bevelHeight: Dp = 4.dp,
  onClick: (() -> Unit)? = null,
  testTag: String? = null,
  content: @Composable ColumnScope.() -> Unit
) {
  val reducedMotion = LocalReducedMotion.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val density = LocalDensity.current
  val bevelPx = with(density) { bevelHeight.toPx() }

  val scale by animateFloatAsState(
    targetValue = if (isPressed && onClick != null && !reducedMotion) 0.96f else 1f,
    animationSpec = if (isPressed) tween(90) else spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
    label = "card_scale"
  )
  val translateY by animateFloatAsState(
    targetValue = if (isPressed && onClick != null && !reducedMotion) bevelPx * 0.6f else 0f,
    animationSpec = if (isPressed) tween(90) else spring(stiffness = 700f),
    label = "card_y"
  )
  val animatedBg by animateColorAsState(
    targetValue = if (isPressed && onClick != null && reducedMotion) bevelColor else containerColor,
    animationSpec = tween(90),
    label = "card_bg"
  )

  Box(
    modifier = modifier
      .graphicsLayer {
        scaleX = scale
        scaleY = scale
      }
      .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
      .then(
        if (onClick != null) {
          Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick
          )
        } else Modifier
      )
  ) {
    Box(
      modifier = Modifier
        .matchParentSize()
        .padding(top = bevelHeight)
        .clip(RoundedCornerShape(cornerRadius))
        .background(bevelColor)
    )
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(bottom = bevelHeight)
        .graphicsLayer { translationY = translateY }
        .clip(RoundedCornerShape(cornerRadius))
        .background(animatedBg)
        .border(1.5.dp, borderColor, RoundedCornerShape(cornerRadius))
        .padding(14.dp),
      content = content
    )
  }
}

@Composable
fun CoinPill(coins: Int, modifier: Modifier = Modifier) {
  val palette = LocalDiwanPalette.current
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(50),
    color = if (palette.isDark) Color(0xFF1F2312) else Color(0xFFFFF2CF),
    border = BorderStroke(1.5.dp, palette.brassGold)
  ) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
      Row(
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        Icon(
          imageVector = Icons.Rounded.MonetizationOn,
          contentDescription = "العملات: $coins",
          tint = if (palette.isDark) palette.brassGold else palette.accentGoldText,
          modifier = Modifier.size(18.dp)
        )
        Text(
          text = coins.toString(),
          style = MaterialTheme.typography.labelLarge.copy(
            fontFamily = RobotoNumericFontFamily,
            fontFeatureSettings = "tnum",
            fontWeight = FontWeight.Bold
          ),
          color = if (palette.isDark) Color(0xFFF2C56B) else palette.onGold
        )
      }
    }
  }
}

@Composable
fun StreakPill(streak: Int, modifier: Modifier = Modifier) {
  val palette = LocalDiwanPalette.current
  val active = streak >= 3
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(50),
    color = if (active) palette.brassGold else palette.cardSurface,
    border = BorderStroke(1.5.dp, if (active) palette.brassGoldBevel else palette.cardBorder)
  ) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
      Row(
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
      ) {
        Icon(
          imageVector = Icons.Rounded.LocalFireDepartment,
          contentDescription = "السلسلة: $streak",
          tint = if (active) palette.onGold else palette.accentGoldText,
          modifier = Modifier.size(16.dp)
        )
        Text(
          text = streak.toString(),
          style = MaterialTheme.typography.labelLarge.copy(
            fontFamily = RobotoNumericFontFamily,
            fontFeatureSettings = "tnum",
            fontWeight = FontWeight.Bold
          ),
          color = if (active) palette.onGold else palette.textPrimary
        )
      }
    }
  }
}

@Composable
fun ModePill(
  text: String,
  backgroundColor: Color,
  contentColor: Color = Color.White,
  modifier: Modifier = Modifier
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(50),
    color = backgroundColor,
    border = BorderStroke(1.dp, LocalDiwanPalette.current.inkOutline.copy(alpha = 0.5f))
  ) {
    Text(
      text = text,
      color = contentColor,
      style = MaterialTheme.typography.labelMedium.copy(
        fontFamily = NotoSansArabicFontFamily,
        fontWeight = FontWeight.Bold
      ),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
    )
  }
}

@Composable
fun DiwanTopBar(
  title: String,
  coins: Int,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
  sfxEnabled: Boolean? = null,
  onToggleSfx: (() -> Unit)? = null,
  streak: Int? = null
) {
  val palette = LocalDiwanPalette.current
  Row(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 12.dp, vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    IconButton(
      onClick = onBack,
      modifier = Modifier
        .testTag("top_bar_back")
        .background(palette.cardSurface, CircleShape)
        .border(1.5.dp, palette.cardBorder, CircleShape)
    ) {
      Icon(
        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
        contentDescription = "رجوع",
        tint = palette.textPrimary,
        modifier = Modifier.size(22.dp)
      )
    }
    Text(
      text = title,
      style = MaterialTheme.typography.titleMedium.copy(fontFamily = NotoKufiFontFamily),
      color = palette.textPrimary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f)
    )
    if (streak != null && streak > 0) {
      StreakPill(streak = streak)
    }
    if (sfxEnabled != null && onToggleSfx != null) {
      IconButton(
        onClick = onToggleSfx,
        modifier = Modifier
          .testTag("quick_mute_button")
          .background(palette.cardSurface, CircleShape)
          .border(1.dp, palette.cardBorder, CircleShape)
      ) {
        Icon(
          imageVector = if (sfxEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
          contentDescription = if (sfxEnabled) "كتم الصوت" else "تشغيل الصوت",
          tint = if (sfxEnabled) palette.brassGold else palette.textSecondary,
          modifier = Modifier.size(20.dp)
        )
      }
    }
    CoinPill(coins = coins)
  }
}

/**
 * Animated Labeeb mascot reaction banner:
 * idle (gentle breath), hint (gold glint), win (bounce), retry (3-cycle horizontal shake + #C4553F tint), streak.
 */
@Composable
fun LabeebMascotBubble(
  mood: LabeebMood,
  customMessage: String? = null,
  reducedMotion: Boolean = false,
  shakeTrigger: Int = 0,
  modifier: Modifier = Modifier
) {
  val palette = LocalDiwanPalette.current
  val effectiveReduced = LocalReducedMotion.current || reducedMotion
  val shakeOffset = remember { Animatable(0f) }

  LaunchedEffect(mood, customMessage, shakeTrigger) {
    if (mood == LabeebMood.RETRY && !effectiveReduced) {
      shakeOffset.snapTo(0f)
      // 3 crisp left-right shake cycles purely on graphicsLayer
      listOf(-14f, 14f, -11f, 11f, -6f, 6f, 0f).forEach { target ->
        shakeOffset.animateTo(target, animationSpec = tween(36))
      }
    } else {
      shakeOffset.snapTo(0f)
    }
  }

  val infinite = rememberInfiniteTransition(label = "labeeb_motion")
  val breathScale by infinite.animateFloat(
    initialValue = 1f,
    targetValue = if (effectiveReduced) 1f else 1.045f,
    animationSpec = infiniteRepeatable(
      animation = tween(1100, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse
    ),
    label = "breath"
  )
  val borderColor = when (mood) {
    LabeebMood.STREAK, LabeebMood.HINT -> palette.brassGold
    LabeebMood.WIN -> palette.success
    LabeebMood.RETRY -> palette.crimson
    LabeebMood.IDLE -> palette.cardBorder
  }
  val bubbleBg = if (mood == LabeebMood.RETRY) {
    palette.crimson.copy(alpha = 0.22f)
  } else {
    palette.cardSurface
  }

  Row(
    modifier = modifier
      .fillMaxWidth()
      .graphicsLayer { translationX = shakeOffset.value },
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    Box(
      modifier = Modifier
        .size(54.dp)
        .graphicsLayer {
          scaleX = if (mood == LabeebMood.WIN && !effectiveReduced) 1.1f else breathScale
          scaleY = if (mood == LabeebMood.WIN && !effectiveReduced) 1.1f else breathScale
        }
        .clip(CircleShape)
        .border(
          width = if (mood == LabeebMood.STREAK || mood == LabeebMood.RETRY) 3.dp else 2.dp,
          color = borderColor,
          shape = CircleShape
        )
    ) {
      Image(
        painter = painterResource(id = R.drawable.labeeb_scholar_emblem),
        contentDescription = "لبيب",
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize()
      )
      if (mood == LabeebMood.HINT || mood == LabeebMood.STREAK) {
        Icon(
          imageVector = Icons.Rounded.AutoAwesome,
          contentDescription = null,
          tint = palette.brassGold,
          modifier = Modifier
            .align(Alignment.TopStart)
            .size(16.dp)
        )
      }
    }
    Surface(
      shape = RoundedCornerShape(16.dp),
      color = bubbleBg,
      border = BorderStroke(1.5.dp, borderColor),
      modifier = Modifier.weight(1f)
    ) {
      Text(
        text = customMessage ?: mood.bubbleAr,
        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
        color = palette.textPrimary,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
      )
    }
  }
}

/**
 * Tactile letter tile with 90ms scale 0.94f + spring back strictly on graphicsLayer (60fps).
 */
@Composable
fun DiwanLetterTile(
  letter: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  isEliminated: Boolean = false
) {
  val palette = LocalDiwanPalette.current
  val reducedMotion = LocalReducedMotion.current
  val interactionSource = remember(letter) { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val density = LocalDensity.current
  val bevelPx = with(density) { 4.dp.toPx() }

  val scale by animateFloatAsState(
    targetValue = if (isPressed && enabled && !isEliminated && !reducedMotion) 0.94f else 1f,
    animationSpec = if (isPressed) tween(90) else spring(dampingRatio = 0.56f, stiffness = Spring.StiffnessMediumLow),
    label = "tile_scale"
  )
  val pressY by animateFloatAsState(
    targetValue = if (isPressed && enabled && !isEliminated && !reducedMotion) bevelPx * 0.7f else 0f,
    animationSpec = if (isPressed) tween(90) else spring(stiffness = 750f),
    label = "tile_y"
  )
  val tileBg by animateColorAsState(
    targetValue = if (!enabled) palette.lockedSurface else if (isPressed && reducedMotion) palette.brassGold else palette.board,
    animationSpec = tween(90),
    label = "tile_bg"
  )

  val tileShape = RoundedCornerShape(12.dp)
  // Keep clickable BEFORE graphicsLayer so the hit target never shrinks/shifts during press scale animations.
  Box(
    modifier = modifier
      .heightIn(min = 58.dp)
      .clip(tileShape)
      .clickable(
        interactionSource = interactionSource,
        indication = androidx.compose.foundation.LocalIndication.current,
        enabled = enabled && !isEliminated,
        onClick = onClick
      )
      .graphicsLayer {
        alpha = if (isEliminated) 0.16f else if (enabled) 1f else 0.45f
        scaleX = scale
        scaleY = scale
      }
  ) {
    Box(
      modifier = Modifier
        .matchParentSize()
        .padding(top = 4.dp)
        .clip(tileShape)
        .background(palette.brassGoldBevel)
    )
    Box(
      modifier = Modifier
        .matchParentSize()
        .padding(bottom = 4.dp)
        .graphicsLayer { translationY = pressY }
        .clip(tileShape)
        .background(tileBg)
        .border(1.5.dp, palette.brassGold.copy(alpha = 0.85f), tileShape),
      contentAlignment = Alignment.Center
    ) {
      Text(
        text = letter,
        style = MaterialTheme.typography.titleLarge.copy(
          fontFamily = NotoKufiFontFamily,
          fontSize = 26.sp,
          lineHeight = 39.sp,
          fontWeight = FontWeight.Bold,
          lineHeightStyle = ArabicLineHeightStyle,
          platformStyle = ArabicPlatformTextStyle
        ),
        color = palette.onBoard
      )
    }
  }
}

/**
 * Carved parchment answer slot with:
 *  - 160ms arc + fade entry on letter placement
 *  - 320ms #3FA57A fill + pulse when [isCelebratingCorrect]
 *  - #C4553F red tint flash when [isWrongTint]
 * All animated purely via graphicsLayer + color transitions.
 */
@Composable
fun CarvedAnswerSlot(
  letter: String?,
  isLocked: Boolean,
  isEchoLinked: Boolean,
  isCelebratingCorrect: Boolean = false,
  isWrongTint: Boolean = false,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val palette = LocalDiwanPalette.current
  val reducedMotion = LocalReducedMotion.current
  val arcAnim = remember { Animatable(1f) }
  val pulseAnim = remember { Animatable(1f) }

  LaunchedEffect(letter) {
    if (letter != null && !reducedMotion) {
      arcAnim.snapTo(0f)
      arcAnim.animateTo(1f, animationSpec = tween(160, easing = FastOutSlowInEasing))
    } else {
      arcAnim.snapTo(1f)
    }
  }

  LaunchedEffect(isCelebratingCorrect) {
    if (isCelebratingCorrect && !reducedMotion) {
      pulseAnim.snapTo(1f)
      pulseAnim.animateTo(1.13f, animationSpec = tween(160))
      pulseAnim.animateTo(1f, animationSpec = tween(160))
    } else {
      pulseAnim.snapTo(1f)
    }
  }

  val targetBg = when {
    isCelebratingCorrect -> palette.success
    isWrongTint -> palette.crimson.copy(alpha = 0.85f)
    letter != null -> palette.board
    else -> palette.slotInset
  }
  val bg by animateColorAsState(targetValue = targetBg, animationSpec = tween(180), label = "slot_bg")

  val borderColor = when {
    isCelebratingCorrect -> palette.brassGold
    isWrongTint -> palette.crimson
    isLocked -> palette.brassGold
    letter != null -> palette.primaryTeal
    isEchoLinked -> palette.brassGold.copy(alpha = 0.65f)
    else -> palette.boardBorder
  }

  Box(
    modifier = modifier
      .size(width = 52.dp, height = 58.dp)
      .graphicsLayer {
        scaleX = pulseAnim.value
        scaleY = pulseAnim.value
      }
      .clip(RoundedCornerShape(12.dp))
      .background(bg)
      .border(2.dp, borderColor, RoundedCornerShape(12.dp))
      .clickable(enabled = !isLocked && letter != null && !isCelebratingCorrect, onClick = onClick),
    contentAlignment = Alignment.Center
  ) {
    val t = arcAnim.value
    Text(
      text = letter ?: "",
      style = MaterialTheme.typography.titleLarge.copy(
        fontFamily = NotoKufiFontFamily,
        fontSize = 25.sp,
        lineHeight = 38.sp,
        fontWeight = FontWeight.ExtraBold,
        lineHeightStyle = ArabicLineHeightStyle,
        platformStyle = ArabicPlatformTextStyle
      ),
      color = when {
        isCelebratingCorrect || isWrongTint -> Color.White
        isLocked -> palette.brassGoldBevel
        else -> palette.onBoard
      },
      modifier = Modifier.graphicsLayer {
        if (letter != null && t < 1f) {
          alpha = 0.25f + 0.75f * t
          translationY = (1f - t) * 24f - sin(t * PI.toFloat()) * 16f
        }
      }
    )
  }
}
