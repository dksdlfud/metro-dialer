package com.metrodialer.app.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrodialer.app.engine.rememberContactPhoto
import com.metrodialer.app.ui.icons.MetroIcon
import com.metrodialer.app.ui.icons.MetroIconType
import com.metrodialer.app.ui.motion.Metro3DTiltBox
import com.metrodialer.app.ui.motion.metroSwivelIn
import com.metrodialer.app.ui.motion.metroTurnstileFeather
import com.metrodialer.app.ui.theme.LocalMetroColors
import com.metrodialer.app.ui.theme.MetroAccent
import com.metrodialer.app.ui.theme.MetroSpec
import com.metrodialer.app.ui.theme.MetroThemeMode

/**
 * Sharp Metro Tile surface powered by the true 3D Directional Perspective Tilt engine.
 */
@Composable
fun MetroTileSurface(
    modifier: Modifier = Modifier,
    backgroundColor: Color = LocalMetroColors.current.surface,
    pressedColor: Color = LocalMetroColors.current.accent,
    borderColor: Color? = null,
    borderWidth: Dp = MetroSpec.BORDER_THICKNESS,
    enabled: Boolean = true,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable () -> Unit
) {
    Metro3DTiltBox(
        modifier = modifier,
        backgroundColor = backgroundColor,
        pressedColor = pressedColor,
        borderColor = borderColor,
        borderWidth = borderWidth,
        enabled = enabled,
        onClick = onClick,
        onLongClick = onLongClick,
        contentAlignment = contentAlignment,
        content = content
    )
}

/**
 * Official Windows Phone 8 PhoneButtonBase:
 * Transparent square with 2.25dp (3px) foreground border idle; fills with Accent on press + 3D Tilt.
 */
@Composable
fun MetroButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    enabled: Boolean = true
) {
    val colors = LocalMetroColors.current
    Metro3DTiltBox(
        modifier = modifier.height(44.dp),
        backgroundColor = if (filled) colors.accent else Color.Transparent,
        pressedColor = if (filled) colors.accentDark else colors.accent,
        borderColor = if (filled) null else if (enabled) colors.foreground else colors.textMuted,
        borderWidth = MetroSpec.BORDER_THICKNESS,
        enabled = enabled,
        onClick = onClick
    ) {
        Text(
            text = label,
            color = if (filled) colors.onAccent else if (enabled) colors.textPrimary else colors.textMuted,
            fontSize = MetroSpec.sp(MetroSpec.FONT_MEDIUM_PX),
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 14.dp)
        )
    }
}

/**
 * Official Windows Phone 8 TextBox:
 * Idle = solid #BFBFBF (dark) / #D9D9D9 (light) rectangle;
 * Focused = pure white fill + 2.25dp (3px) Accent border + black ink.
 */
@Composable
fun MetroTextBox(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIcon: MetroIconType? = MetroIconType.SEARCH,
    onClear: (() -> Unit)? = null
) {
    val colors = LocalMetroColors.current
    var focused by remember { mutableStateOf(false) }

    val bgColor = if (focused) colors.textBoxFocusBg else colors.textBoxIdleBg
    val borderMod = if (focused) {
        Modifier.border(MetroSpec.BORDER_THICKNESS, colors.accent, RectangleShape)
    } else {
        Modifier
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(bgColor, RectangleShape)
            .then(borderMod)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null) {
            MetroIcon(
                type = leadingIcon,
                tint = Color(0xFF4A4A4A),
                size = 18.dp
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    color = Color(0xFF5C5C5C),
                    fontSize = 15.sp
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = colors.textBoxInk,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Normal
                ),
                cursorBrush = SolidColor(colors.accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focused = it.isFocused }
            )
        }
        if (value.isNotEmpty() && onClear != null) {
            Box(
                modifier = Modifier
                    .clickable(onClick = onClear)
                    .padding(4.dp)
            ) {
                MetroIcon(
                    type = MetroIconType.CLOSE,
                    tint = Color(0xFF212121),
                    size = 16.dp
                )
            }
        }
    }
}

data class MetroAppBarAction(
    val icon: MetroIconType,
    val label: String,
    val onClick: () -> Unit,
    val active: Boolean = false
)

data class MetroAppBarMenuItem(
    val label: String,
    val subtitle: String? = null,
    val onClick: () -> Unit
)

/**
 * Official Windows Phone 8.1 Bottom Application Bar (exact Metro.AppBar specs):
 * - Height 54.dp (72px), 36.dp (48px) circular bordered WP8 geometric icon buttons
 * - Top-right custom-drawn 3dp 3 dots ("...")
 * - Supports vertical flick/swipe up to expand & down to collapse!
 * - Back button automatically collapses the drawer when open.
 */
@Composable
fun MetroApplicationBar(
    actions: List<MetroAppBarAction>,
    menuItems: List<MetroAppBarMenuItem>,
    expanded: Boolean,
    onSetExpanded: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMetroColors.current
    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val maxDrawerHeight = (screenHeightDp * 0.58f).dp.coerceAtLeast(160.dp)
    val menuScrollState = rememberScrollState()
    var dragAccum by remember { mutableFloatStateOf(0f) }

    BackHandler(enabled = expanded) {
        onSetExpanded(false)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.chrome)
            .navigationBarsPadding()
            .pointerInput(expanded) {
                detectVerticalDragGestures(
                    onDragStart = { dragAccum = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        dragAccum += dragAmount
                        if (dragAccum < -36f && !expanded) {
                            dragAccum = 0f
                            onSetExpanded(true)
                        } else if (dragAccum > 36f && expanded) {
                            dragAccum = 0f
                            onSetExpanded(false)
                        }
                    }
                )
            }
    ) {
        // Primary 54dp icon row (reserves horizontal space for top-right "..." dots so buttons never collide)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MetroSpec.APP_BAR_HEIGHT)
                .padding(top = 8.dp, bottom = 8.dp)
        ) {
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 44.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.Top
            ) {
                actions.forEach { action ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {
                                    onSetExpanded(false)
                                    action.onClick()
                                }
                            )
                            .padding(horizontal = 2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(MetroSpec.APP_BAR_CIRCLE)
                                .clip(CircleShape)
                                .background(if (action.active) colors.accent else Color.Transparent)
                                .border(
                                    width = 1.8.dp,
                                    color = if (action.active) colors.accent else colors.foreground,
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            MetroIcon(
                                type = action.icon,
                                tint = if (action.active) colors.onAccent else colors.foreground,
                                size = 18.dp,
                                strokeWidth = 2.0f
                            )
                        }
                        AnimatedVisibility(
                            visible = expanded,
                            enter = fadeIn(tween(130)) + expandVertically(tween(160)),
                            exit = fadeOut(tween(90)) + shrinkVertically(tween(120))
                        ) {
                            Text(
                                text = action.label,
                                color = colors.textPrimary,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                modifier = Modifier.padding(top = 5.dp)
                            )
                        }
                    }
                }
            }

            // Official WP8 3dp 3 dots ("...") at top-right
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(width = 56.dp, height = 38.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onSetExpanded(!expanded) }
                    ),
                contentAlignment = Alignment.CenterEnd
            ) {
                Canvas(
                    modifier = Modifier
                        .padding(end = 16.dp, bottom = 10.dp)
                        .size(width = 22.dp, height = 6.dp)
                ) {
                    val r = 1.6.dp.toPx()
                    val gap = 6.dp.toPx()
                    val cy = size.height / 2f
                    val right = size.width - r
                    for (i in 0 until 3) {
                        drawCircle(
                            color = colors.foreground,
                            radius = r,
                            center = Offset(right - i * gap, cy)
                        )
                    }
                }
            }
        }

        // Expandable WP8 Menu Drawer (Scrollable + max-height capped so items never clip on any screen!)
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(150)) + expandVertically(tween(190)),
            exit = fadeOut(tween(100)) + shrinkVertically(tween(140))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.chrome)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(colors.divider)
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = maxDrawerHeight)
                        .verticalScroll(menuScrollState)
                        .padding(top = 4.dp, bottom = 14.dp)
                ) {
                    menuItems.forEach { item ->
                        Metro3DTiltBox(
                            modifier = Modifier.fillMaxWidth(),
                            backgroundColor = Color.Transparent,
                            pressedColor = colors.accent.copy(alpha = 0.25f),
                            contentAlignment = Alignment.CenterStart,
                            onClick = {
                                onSetExpanded(false)
                                item.onClick()
                            }
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 9.dp)
                            ) {
                                Text(
                                    text = item.label,
                                    color = colors.textPrimary,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Light,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (item.subtitle != null) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = item.subtitle,
                                        color = colors.textSecondary,
                                        fontSize = 12.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Full-Screen Windows Phone 8 Theme Settings Overlay:
 * - Swivel 3D entrance
 * - Dark / Light Theme switcher
 * - All 20 official Windows Phone 8 Accent Color tiles with staggered Turnstile Feather entrance!
 */
@Composable
fun MetroAccentPickerOverlay(
    currentAccent: MetroAccent,
    currentThemeMode: MetroThemeMode,
    onSelectAccent: (MetroAccent) -> Unit,
    onSelectThemeMode: (MetroThemeMode) -> Unit,
    onOpenUpdateCheck: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val colors = LocalMetroColors.current

    BackHandler(onBack = onDismiss)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .metroSwivelIn(triggerKey = "accent_picker")
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = MetroSpec.PAGE_PAD, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "설정",
                color = colors.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.6.sp
            )
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                MetroIcon(
                    type = MetroIconType.CLOSE,
                    tint = colors.foreground,
                    size = 20.dp
                )
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "테마",
                color = colors.textPrimary,
                fontSize = 42.sp,
                fontWeight = FontWeight.ExtraLight
            )
            MetroButton(
                label = "업데이트 확인",
                onClick = {
                    onDismiss()
                    onOpenUpdateCheck()
                }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Dark / Light Background Mode Selector
        Text(
            text = "배경",
            color = colors.textSecondary,
            fontSize = 13.sp
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetroThemeMode.entries.forEach { mode ->
                val selected = mode == currentThemeMode
                Metro3DTiltBox(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                    backgroundColor = if (selected) colors.accent else colors.surface,
                    pressedColor = colors.accentDark,
                    borderColor = if (selected) colors.foreground else colors.divider,
                    onClick = { onSelectThemeMode(mode) }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MetroIcon(
                            type = MetroIconType.THEME_MODE,
                            tint = if (selected) colors.onAccent else colors.textPrimary,
                            size = 16.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = mode.displayName,
                            color = if (selected) colors.onAccent else colors.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "액센트 색상",
            color = colors.textSecondary,
            fontSize = 13.sp
        )

        Spacer(modifier = Modifier.height(8.dp))

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 150.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            itemsIndexed(MetroAccent.entries) { idx, accent ->
                val isSelected = accent == currentAccent
                Metro3DTiltBox(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .metroTurnstileFeather(index = idx / 2, triggerKey = "accent_grid"),
                    backgroundColor = accent.color,
                    pressedColor = accent.darkShade,
                    borderColor = if (isSelected) colors.foreground else null,
                    borderWidth = MetroSpec.BORDER_THICKNESS,
                    onClick = {
                        onSelectAccent(accent)
                        onDismiss()
                    },
                    contentAlignment = Alignment.BottomStart
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(10.dp)
                    ) {
                        if (isSelected) {
                            MetroIcon(
                                type = MetroIconType.CHECK,
                                tint = Color.White,
                                size = 18.dp,
                                modifier = Modifier.align(Alignment.TopEnd)
                            )
                        }
                        Column(modifier = Modifier.align(Alignment.BottomStart)) {
                            Text(
                                text = accent.displayName,
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Normal
                            )
                            Text(
                                text = accent.englishName,
                                color = Color.White.copy(alpha = 0.84f),
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Compact Metro status / permission banner with sharp left accent stripe.
 */
@Composable
fun MetroInfoBanner(
    title: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMetroColors.current
    Metro3DTiltBox(
        modifier = modifier.fillMaxWidth(),
        backgroundColor = colors.surface,
        pressedColor = colors.surfaceElevated,
        contentAlignment = Alignment.CenterStart,
        onClick = onAction
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(46.dp)
                    .background(colors.accent)
            )
            Text(
                text = title,
                color = colors.textSecondary,
                fontSize = 12.5.sp,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = actionLabel,
                color = colors.accent,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(end = 14.dp)
            )
        }
    }
}

/**
 * Classic Windows Phone square contact tile avatar.
 * Renders the real contact profile photo edge-to-edge (0dp square) when available,
 * falling back to the iconic WP8 single-letter accent tile.
 */
@Composable
fun MetroAvatarTile(
    label: String,
    backgroundColor: Color = LocalMetroColors.current.accent,
    textColor: Color = Color.White,
    sizeDp: Int = 46,
    photoUri: String? = null,
    modifier: Modifier = Modifier
) {
    val photoBitmap = rememberContactPhoto(photoUri)
    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .background(backgroundColor, RectangleShape),
        contentAlignment = Alignment.Center
    ) {
        if (photoBitmap != null) {
            Image(
                bitmap = photoBitmap,
                contentDescription = label,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = label.take(1).uppercase(),
                color = textColor,
                fontSize = (sizeDp * 0.44f).sp,
                fontWeight = FontWeight.Light
            )
        }
    }
}
