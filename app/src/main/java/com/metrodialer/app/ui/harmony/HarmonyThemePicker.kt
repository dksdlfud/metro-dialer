package com.metrodialer.app.ui.harmony

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrodialer.app.ui.icons.MetroIcon
import com.metrodialer.app.ui.icons.MetroIconType
import com.metrodialer.app.ui.theme.DesignStyle
import com.metrodialer.app.ui.theme.HarmonySpec
import com.metrodialer.app.ui.theme.LocalMetroColors
import com.metrodialer.app.ui.theme.MetroAccent
import com.metrodialer.app.ui.theme.MetroThemeMode

/**
 * HarmonyOS Style Theme & Design Style Picker Overlay:
 * - Instant 2-Style Switcher (Windows Phone 8.1 vs HarmonyOS)
 * - Dark / Light Background Switcher
 * - Rounded HarmonyOS Accent Color Swatches
 */
@Composable
fun HarmonyThemePickerOverlay(
    currentStyle: DesignStyle,
    currentAccent: MetroAccent,
    currentThemeMode: MetroThemeMode,
    onSelectStyle: (DesignStyle) -> Unit,
    onSelectAccent: (MetroAccent) -> Unit,
    onSelectThemeMode: (MetroThemeMode) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalMetroColors.current

    BackHandler(onBack = onDismiss)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = HarmonySpec.PAGE_PAD, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "테마 설정",
                color = colors.textPrimary,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )
            HarmonySpringSurface(
                onClick = onDismiss,
                modifier = Modifier.size(36.dp),
                shape = CircleShape,
                backgroundColor = colors.surface,
                pressedColor = colors.surfaceElevated
            ) {
                MetroIcon(
                    type = MetroIconType.CLOSE,
                    tint = colors.textPrimary,
                    size = 17.dp
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Design Style Selector (Windows Phone 8.1 vs HarmonyOS)
        Text(
            text = "디자인 스타일",
            color = colors.textSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DesignStyle.entries.forEach { style ->
                val selected = style == currentStyle
                HarmonySpringSurface(
                    onClick = { onSelectStyle(style) },
                    modifier = Modifier
                        .weight(1f)
                        .height(82.dp),
                    shape = RoundedCornerShape(20.dp),
                    backgroundColor = if (selected) colors.accent.copy(alpha = 0.14f) else colors.surface,
                    pressedColor = colors.surfaceElevated,
                    borderColor = if (selected) colors.accent else colors.divider,
                    borderWidth = if (selected) 2.dp else 1.dp,
                    contentAlignment = Alignment.CenterStart
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Visual geometry preview mini-badge
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(
                                    if (style == DesignStyle.HARMONY) RoundedCornerShape(10.dp)
                                    else RoundedCornerShape(0.dp)
                                )
                                .background(if (selected) colors.accent else colors.surfaceElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            MetroIcon(
                                type = MetroIconType.DIALPAD,
                                tint = if (selected) colors.onAccent else colors.textSecondary,
                                size = 16.dp
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = style.displayName,
                                color = if (selected) colors.accent else colors.textPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (style == DesignStyle.HARMONY) "둥근 카드 UI" else "클래식 타일 UI",
                                color = colors.textSecondary,
                                fontSize = 11.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Background Mode Selector
        Text(
            text = "배경 모드",
            color = colors.textSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .background(colors.surface)
                .padding(4.dp)
        ) {
            MetroThemeMode.entries.forEach { mode ->
                val selected = mode == currentThemeMode
                HarmonySpringSurface(
                    onClick = { onSelectThemeMode(mode) },
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp),
                    shape = CircleShape,
                    backgroundColor = if (selected) colors.accent else Color.Transparent,
                    pressedColor = colors.accent.copy(alpha = 0.25f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MetroIcon(
                            type = MetroIconType.THEME_MODE,
                            tint = if (selected) colors.onAccent else colors.textPrimary,
                            size = 15.dp
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = mode.displayName,
                            color = if (selected) colors.onAccent else colors.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "강조 색상",
            color = colors.textSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
        )

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(MetroAccent.entries) { accent ->
                val selected = accent == currentAccent
                val displayColor = if (accent == MetroAccent.COBALT) {
                    if (colors.isDark) HarmonySpec.BRAND_BLUE_DARK else HarmonySpec.BRAND_BLUE_LIGHT
                } else {
                    accent.color
                }
                val displayLabel = if (accent == MetroAccent.COBALT) "하모니 블루" else accent.displayName

                HarmonySpringSurface(
                    onClick = {
                        onSelectAccent(accent)
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(18.dp),
                    backgroundColor = colors.surface,
                    pressedColor = colors.surfaceElevated,
                    borderColor = if (selected) displayColor else colors.divider,
                    borderWidth = if (selected) 2.dp else 1.dp,
                    contentAlignment = Alignment.CenterStart
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(displayColor)
                                .then(
                                    if (selected) Modifier.border(2.dp, Color.White, CircleShape)
                                    else Modifier
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                MetroIcon(
                                    type = MetroIconType.CHECK,
                                    tint = Color.White,
                                    size = 13.dp
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = displayLabel,
                            color = colors.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
