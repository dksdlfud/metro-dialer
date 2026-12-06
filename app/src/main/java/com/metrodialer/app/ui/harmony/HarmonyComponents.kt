package com.metrodialer.app.ui.harmony

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrodialer.app.ui.icons.MetroIcon
import com.metrodialer.app.ui.icons.MetroIconType
import com.metrodialer.app.ui.theme.HarmonySpec
import com.metrodialer.app.ui.theme.LocalMetroColors

/**
 * HarmonyOS elastic spring tactile button / surface.
 * Uses smooth spring scale-down (0.95f) and soft tonal feedback instead of 3D tilt.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HarmonySpringSurface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    shape: Shape = RoundedCornerShape(HarmonySpec.BUTTON_RADIUS),
    backgroundColor: Color = LocalMetroColors.current.surface,
    pressedColor: Color = LocalMetroColors.current.surfaceElevated,
    borderColor: Color? = null,
    borderWidth: Dp = 1.dp,
    enabled: Boolean = true,
    pressedScale: Float = 0.95f,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = 520f
        ),
        label = "harmonySpringScale"
    )
    val animatedBg by animateColorAsState(
        targetValue = if (isPressed && enabled) pressedColor else backgroundColor,
        animationSpec = tween(durationMillis = 120),
        label = "harmonyPressBg"
    )

    val clickMod = if (onLongClick != null) {
        Modifier.combinedClickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = onClick,
            onLongClick = onLongClick
        )
    } else {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = onClick
        )
    }

    val borderMod = if (borderColor != null) {
        Modifier.border(borderWidth, borderColor, shape)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(animatedBg, shape)
            .then(borderMod)
            .then(clickMod),
        contentAlignment = contentAlignment
    ) {
        content()
    }
}

/**
 * HarmonyOS circular avatar with soft vivid identity color.
 */
@Composable
fun HarmonyAvatarCircle(
    label: String,
    seed: String = label,
    sizeDp: Int = 44,
    backgroundColor: Color? = null,
    textColor: Color = Color.White,
    modifier: Modifier = Modifier
) {
    val bg = backgroundColor ?: HarmonySpec.avatarColorFor(seed)
    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label.take(1).uppercase(),
            color = textColor,
            fontSize = (sizeDp * 0.42f).sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

/**
 * HarmonyOS capsule pill button.
 */
@Composable
fun HarmonyPillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = true,
    icon: MetroIconType? = null
) {
    val colors = LocalMetroColors.current
    HarmonySpringSurface(
        onClick = onClick,
        modifier = modifier.height(42.dp),
        shape = CircleShape,
        backgroundColor = if (filled) colors.accent else colors.surfaceElevated,
        pressedColor = if (filled) colors.accentDark else colors.divider
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                MetroIcon(
                    type = icon,
                    tint = if (filled) colors.onAccent else colors.textPrimary,
                    size = 16.dp
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = label,
                color = if (filled) colors.onAccent else colors.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

/**
 * HarmonyOS capsule search bar.
 */
@Composable
fun HarmonySearchPill(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMetroColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(CircleShape)
            .background(colors.surface)
            .border(1.dp, colors.divider, CircleShape)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MetroIcon(
            type = MetroIconType.SEARCH,
            tint = colors.textSecondary,
            size = 18.dp
        )
        Spacer(modifier = Modifier.width(10.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    color = colors.textMuted,
                    fontSize = 14.5.sp
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = colors.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Normal
                ),
                cursorBrush = SolidColor(colors.accent),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (value.isNotEmpty()) {
            HarmonySpringSurface(
                onClick = onClear,
                modifier = Modifier.size(24.dp),
                shape = CircleShape,
                backgroundColor = colors.surfaceElevated,
                pressedColor = colors.divider
            ) {
                MetroIcon(
                    type = MetroIconType.CLOSE,
                    tint = colors.textSecondary,
                    size = 12.dp
                )
            }
        }
    }
}

data class HarmonyNavTab(
    val label: String,
    val icon: MetroIconType
)

/**
 * Signature HarmonyOS clean top app bar with bold title and circular action icons.
 */
@Composable
fun HarmonyTopBar(
    title: String,
    isDefaultDialer: Boolean,
    onAddContact: () -> Unit,
    onOpenTheme: () -> Unit,
    onOpenMore: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMetroColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 20.dp, end = 14.dp, top = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    color = colors.textPrimary,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp
                )
                if (isDefaultDialer) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.accent.copy(alpha = 0.14f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "기본 전화",
                            color = colors.accent,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        HarmonyTopIconButton(
            icon = MetroIconType.PERSON_ADD,
            onClick = onAddContact
        )
        Spacer(modifier = Modifier.width(6.dp))
        HarmonyTopIconButton(
            icon = MetroIconType.PALETTE,
            onClick = onOpenTheme
        )
        Spacer(modifier = Modifier.width(6.dp))
        HarmonyTopIconButton(
            icon = MetroIconType.MORE_VERT,
            onClick = onOpenMore
        )
    }
}

@Composable
private fun HarmonyTopIconButton(
    icon: MetroIconType,
    onClick: () -> Unit
) {
    val colors = LocalMetroColors.current
    HarmonySpringSurface(
        onClick = onClick,
        modifier = Modifier.size(38.dp),
        shape = CircleShape,
        backgroundColor = colors.surface,
        pressedColor = colors.surfaceElevated
    ) {
        MetroIcon(
            type = icon,
            tint = colors.textPrimary,
            size = 18.dp
        )
    }
}

/**
 * Signature HarmonyOS bottom navigation bar with spring capsule indicator.
 */
@Composable
fun HarmonyBottomNavBar(
    tabs: List<HarmonyNavTab>,
    selectedIndex: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMetroColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.chrome)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(color = colors.divider, thickness = 0.7.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { idx, tab ->
                val selected = idx == selectedIndex
                val tint by animateColorAsState(
                    targetValue = if (selected) colors.accent else colors.textSecondary,
                    animationSpec = tween(160),
                    label = "harmonyNavTint"
                )
                val pillBg by animateColorAsState(
                    targetValue = if (selected) colors.accent.copy(alpha = 0.14f) else Color.Transparent,
                    animationSpec = tween(180),
                    label = "harmonyNavPill"
                )
                val iconScale by animateFloatAsState(
                    targetValue = if (selected) 1.06f else 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = 460f
                    ),
                    label = "harmonyNavScale"
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelectTab(idx) }
                        )
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(52.dp)
                            .height(30.dp)
                            .clip(CircleShape)
                            .background(pillBg),
                        contentAlignment = Alignment.Center
                    ) {
                        MetroIcon(
                            type = tab.icon,
                            tint = tint,
                            size = 19.dp,
                            modifier = Modifier.graphicsLayer {
                                scaleX = iconScale
                                scaleY = iconScale
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        color = tint,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

data class HarmonySheetItem(
    val label: String,
    val trailingText: String? = null,
    val onClick: () -> Unit
)

/**
 * HarmonyOS rounded bottom sheet menu (28dp top corners + grouped card rows).
 */
@Composable
fun HarmonyMoreSheet(
    visible: Boolean,
    items: List<HarmonySheetItem>,
    onDismiss: () -> Unit
) {
    val colors = LocalMetroColors.current

    BackHandler(enabled = visible, onBack = onDismiss)

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(140))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.42f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.BottomCenter
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = slideInVertically(
                    initialOffsetY = { it / 2 },
                    animationSpec = spring(
                        dampingRatio = 0.85f,
                        stiffness = 420f
                    )
                ),
                exit = slideOutVertically(
                    targetOffsetY = { it / 2 },
                    animationSpec = tween(160)
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                        .background(colors.background)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(38.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(colors.textMuted.copy(alpha = 0.45f))
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "설정 및 메뉴",
                        color = colors.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(HarmonySpec.CARD_RADIUS))
                            .background(colors.surface)
                    ) {
                        items.forEachIndexed { idx, item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onDismiss()
                                        item.onClick()
                                    }
                                    .padding(horizontal = 18.dp, vertical = 15.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.label,
                                    color = colors.textPrimary,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f)
                                )
                                if (item.trailingText != null) {
                                    Text(
                                        text = item.trailingText,
                                        color = colors.accent,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            if (idx < items.lastIndex) {
                                HorizontalDivider(
                                    color = colors.divider,
                                    thickness = 0.7.dp,
                                    modifier = Modifier.padding(horizontal = 18.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                }
            }
        }
    }
}
