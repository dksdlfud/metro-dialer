package com.metrodialer.app.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrodialer.app.data.ContactItem
import com.metrodialer.app.data.DialerRepository
import com.metrodialer.app.ui.components.MetroAvatarTile
import com.metrodialer.app.ui.components.MetroTextBox
import com.metrodialer.app.ui.icons.MetroIcon
import com.metrodialer.app.ui.icons.MetroIconType
import com.metrodialer.app.ui.theme.LocalMetroColors
import com.metrodialer.app.ui.theme.MetroSpec
import com.metrodialer.app.ui.theme.MetroTheme
import com.metrodialer.app.ui.theme.MetroThemeMode
import com.metrodialer.app.util.T9SearchEngine

/**
 * Pure Windows Phone 8.1 contact picker shown when placing a WP8 Speed Dial Live Tile widget
 * on the Android home screen.
 */
class SpeedDialWidgetConfigActivity : ComponentActivity() {

    private var appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setResult(RESULT_CANCELED)
        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        // If pinned from inside MetroDialer's SpeedDial screen, bind immediately without re-prompting!
        val pending = MetroWidgetStore.consumePendingPinContact(this)
        if (pending != null) {
            completeWidgetSetup(pending)
            return
        }

        val repo = DialerRepository(applicationContext)
        val accent = repo.loadAccent()
        val themeMode = repo.loadThemeMode()
        val isDark = themeMode == MetroThemeMode.DARK

        enableEdgeToEdge(
            statusBarStyle = if (isDark) {
                SystemBarStyle.dark(android.graphics.Color.BLACK)
            } else {
                SystemBarStyle.light(android.graphics.Color.WHITE, android.graphics.Color.WHITE)
            },
            navigationBarStyle = if (isDark) {
                SystemBarStyle.dark(android.graphics.Color.BLACK)
            } else {
                SystemBarStyle.light(android.graphics.Color.WHITE, android.graphics.Color.WHITE)
            }
        )

        setContent {
            var contacts by remember { mutableStateOf<List<ContactItem>>(emptyList()) }
            var query by remember { mutableStateOf("") }

            LaunchedEffect(Unit) {
                contacts = repo.loadContacts().contacts
            }

            val filtered = remember(contacts, query) {
                T9SearchEngine.filterContacts(contacts, query)
            }

            MetroTheme(accent = accent, themeMode = themeMode) {
                val colors = LocalMetroColors.current
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.background)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = MetroSpec.PAGE_PAD, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "라이브 타일",
                            color = colors.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.6.sp
                        )
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clickable { finish() },
                            contentAlignment = Alignment.Center
                        ) {
                            MetroIcon(
                                type = MetroIconType.CLOSE,
                                tint = colors.foreground,
                                size = 19.dp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = "단축번호 선택",
                        color = colors.textPrimary,
                        fontSize = 36.sp,
                        fontWeight = FontWeight.ExtraLight
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    MetroTextBox(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = "이름, 초성, 번호 검색...",
                        leadingIcon = MetroIconType.SEARCH,
                        onClear = { query = "" }
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    if (filtered.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                text = "표시할 연락처가 없습니다.",
                                color = colors.textMuted,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Light
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(filtered, key = { it.id }) { contact ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            completeWidgetSetup(
                                                PinnedContactWidgetConfig(
                                                    name = contact.name,
                                                    phoneNumber = contact.phoneNumber,
                                                    photoUri = contact.photoUri
                                                )
                                            )
                                        }
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    MetroAvatarTile(
                                        label = contact.name,
                                        backgroundColor = colors.accent,
                                        textColor = colors.onAccent,
                                        sizeDp = 42,
                                        photoUri = contact.photoUri
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = contact.name,
                                            color = colors.textPrimary,
                                            fontSize = 19.sp,
                                            fontWeight = FontWeight.Light,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = contact.phoneNumber,
                                            color = colors.textSecondary,
                                            fontSize = 12.5.sp,
                                            maxLines = 1
                                        )
                                    }
                                }
                                HorizontalDivider(color = colors.divider, thickness = 0.6.dp)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun completeWidgetSetup(config: PinnedContactWidgetConfig) {
        MetroWidgetStore.saveSpeedDialWidget(this, appWidgetId, config)
        MetroWidgetUpdater.updateSingleSpeedDialWidgetAsync(this, appWidgetId)
        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        setResult(RESULT_OK, result)
        finish()
    }
}
