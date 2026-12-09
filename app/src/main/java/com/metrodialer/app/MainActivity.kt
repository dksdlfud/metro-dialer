package com.metrodialer.app

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.ContactsContract
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.metrodialer.app.data.CallAutoRecordMode
import com.metrodialer.app.data.ContactDetailInfo
import com.metrodialer.app.data.ContactItem
import com.metrodialer.app.engine.DisplayRefreshInfo
import com.metrodialer.app.engine.MetroPerformanceHintEngine
import com.metrodialer.app.engine.MetroRefreshEngine
import com.metrodialer.app.telecom.CallManager
import com.metrodialer.app.telecom.CallNotificationManager
import com.metrodialer.app.telecom.CallPlacementResult
import com.metrodialer.app.telecom.CallRecorderEngine
import com.metrodialer.app.telecom.InCallActivity
import com.metrodialer.app.telecom.MetroRecordingAccessibilityService
import com.metrodialer.app.ui.adaptive.rememberAdaptiveSpec
import com.metrodialer.app.ui.components.MetroAppBarAction
import com.metrodialer.app.ui.components.MetroAppBarMenuItem
import com.metrodialer.app.ui.components.MetroApplicationBar
import com.metrodialer.app.ui.components.MetroContactDetailOverlay
import com.metrodialer.app.ui.components.MetroContactEditorOverlay
import com.metrodialer.app.ui.components.MetroInfoBanner
import com.metrodialer.app.ui.components.MetroRecordingsOverlay
import com.metrodialer.app.ui.components.MetroRingPivot
import com.metrodialer.app.ui.components.MetroSettingsOverlay
import com.metrodialer.app.ui.components.MetroUpdateOverlay
import com.metrodialer.app.ui.components.rememberMetroPivotState
import com.metrodialer.app.ui.icons.MetroIcon
import com.metrodialer.app.ui.icons.MetroIconType
import com.metrodialer.app.ui.motion.MetroTurnstileOverlayHost
import com.metrodialer.app.ui.screens.ContactsScreen
import com.metrodialer.app.ui.screens.KeypadScreen
import com.metrodialer.app.ui.screens.RecentsScreen
import com.metrodialer.app.ui.screens.SpeedDialScreen
import com.metrodialer.app.ui.theme.LocalMetroColors
import com.metrodialer.app.ui.theme.MetroSpec
import com.metrodialer.app.ui.theme.MetroTheme
import com.metrodialer.app.ui.theme.MetroThemeMode
import com.metrodialer.app.util.AppUpdater
import com.metrodialer.app.util.DtmfTonePlayer
import com.metrodialer.app.widget.MetroWidgetUpdater
import com.metrodialer.app.widget.PinnedContactWidgetConfig

class MainActivity : ComponentActivity() {

    private val viewModel: DialerViewModel by viewModels()
    private lateinit var dtmfTonePlayer: DtmfTonePlayer
    private val performanceHintEngine = MetroPerformanceHintEngine()
    private val isDefaultDialerState = mutableStateOf(false)
    private val canFullScreenIntentState = mutableStateOf(true)
    private val accessibilityRecordingEnabledState = mutableStateOf(false)
    private val refreshInfoState = mutableStateOf(
        DisplayRefreshInfo(activeHz = 60f, maxSupportedHz = 60f, targetHz = 60f, highRefreshEnabled = true)
    )
    private val requestedTabState = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        dtmfTonePlayer = DtmfTonePlayer()
        refreshSystemDialerStatus()
        handleDialIntent(intent)

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val activeCall by CallManager.activeCall.collectAsStateWithLifecycle()
            val isDefaultDialer by isDefaultDialerState
            val canFullScreenIntent by canFullScreenIntentState
            val accessibilityRecordingEnabled by accessibilityRecordingEnabledState
            val refreshInfo by refreshInfoState

            LaunchedEffect(uiState.settings.highRefreshRateEnabled) {
                val info = MetroRefreshEngine.applyToActivity(
                    this@MainActivity,
                    uiState.settings.highRefreshRateEnabled
                )
                refreshInfoState.value = info
                if (uiState.settings.highRefreshRateEnabled) {
                    performanceHintEngine.start(this@MainActivity, info.targetHz)
                } else {
                    performanceHintEngine.stop()
                }
            }

            LaunchedEffect(uiState.themeMode) {
                val isDark = uiState.themeMode == MetroThemeMode.DARK
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.BLACK)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.WHITE, android.graphics.Color.WHITE)
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.parseColor("#1F1F1F"))
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.parseColor("#DDDDDD"),
                            android.graphics.Color.parseColor("#DDDDDD")
                        )
                    }
                )
            }

            MetroTheme(accent = uiState.accent, themeMode = uiState.themeMode) {
                MetroDialerRoot(
                    uiState = uiState,
                    refreshInfo = refreshInfo,
                    accessibilityRecordingEnabled = accessibilityRecordingEnabled,
                    isDefaultDialer = isDefaultDialer,
                    canFullScreenIntent = canFullScreenIntent,
                    requestedTab = requestedTabState.value,
                    onConsumeRequestedTab = { requestedTabState.value = null },
                    onRefreshDialerStatus = { refreshSystemDialerStatus() },
                    hasActiveCall = activeCall != null,
                    activeCallLabel = activeCall?.let {
                        "통화 중 (${it.callerName ?: it.phoneNumber})"
                    },
                    viewModel = viewModel,
                    dtmfTonePlayer = dtmfTonePlayer,
                    onReturnToActiveCall = {
                        startActivity(
                            Intent(this@MainActivity, InCallActivity::class.java).apply {
                                addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                            }
                        )
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleDialIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        refreshSystemDialerStatus()
        val highHz = viewModel.uiState.value.settings.highRefreshRateEnabled
        val info = MetroRefreshEngine.applyToActivity(this, highHz)
        refreshInfoState.value = info
        if (highHz) {
            performanceHintEngine.start(this, info.targetHz)
        } else {
            performanceHintEngine.stop()
        }
        viewModel.refreshAll()
    }

    override fun onPause() {
        performanceHintEngine.stop()
        super.onPause()
    }

    private fun refreshSystemDialerStatus() {
        isDefaultDialerState.value = CallManager.isDefaultDialer(this)
        canFullScreenIntentState.value = CallNotificationManager.canUseFullScreenIntent(this)
        accessibilityRecordingEnabledState.value = MetroRecordingAccessibilityService.isEnabled(this)
    }

    override fun onDestroy() {
        performanceHintEngine.stop()
        dtmfTonePlayer.release()
        super.onDestroy()
    }

    private fun handleDialIntent(intent: Intent?) {
        val tab = intent?.getStringExtra(EXTRA_INITIAL_TAB)
        if (!tab.isNullOrBlank()) {
            requestedTabState.value = tab
        }
        val data = intent?.data ?: return
        if (data.scheme == "tel") {
            val number = data.schemeSpecificPart.orEmpty()
            if (number.isNotBlank()) {
                viewModel.setDialedNumber(number)
            }
        }
    }

    companion object {
        const val EXTRA_INITIAL_TAB = "extra_initial_tab"
        const val TAB_CONTACTS = "contacts"
    }
}

/** Compact phones and foldable cover screens: 4-tab infinite ring pivot. */
private val SINGLE_TABS = listOf("키패드", "최근 통화", "연락처", "단축번호")

/** Foldable inner displays: keypad is a fixed left pane, these 3 tabs live in the right pane. */
private val SPLIT_TABS = listOf("최근 통화", "연락처", "단축번호")

private class DialerActions(
    val requestPermissions: () -> Unit,
    val startCall: (number: String, knownName: String?, knownPhotoUri: String?) -> Unit,
    val openSms: (String) -> Unit,
    val openAddContact: (String) -> Unit,
    val openContactDetail: (ContactItem) -> Unit,
    val copyNumber: (String) -> Unit
)

@Composable
private fun MetroDialerRoot(
    uiState: DialerUiState,
    refreshInfo: DisplayRefreshInfo,
    accessibilityRecordingEnabled: Boolean,
    isDefaultDialer: Boolean,
    canFullScreenIntent: Boolean,
    requestedTab: String?,
    onConsumeRequestedTab: () -> Unit,
    onRefreshDialerStatus: () -> Unit,
    hasActiveCall: Boolean,
    activeCallLabel: String?,
    viewModel: DialerViewModel,
    dtmfTonePlayer: DtmfTonePlayer,
    onReturnToActiveCall: () -> Unit
) {
    val context = LocalContext.current
    val colors = LocalMetroColors.current
    val spec = rememberAdaptiveSpec()
    val twoPane = spec.twoPane

    val singleState = rememberMetroPivotState(pageCount = SINGLE_TABS.size, initialPage = 0)
    val splitState = rememberMetroPivotState(pageCount = SPLIT_TABS.size, initialPage = 0)
    val pivotState = if (twoPane) splitState else singleState
    val contactsPage = if (twoPane) 1 else 2

    var appBarExpanded by remember { mutableStateOf(false) }
    var settingsTabOpen by remember { mutableStateOf<Int?>(null) }
    var showRecordingsOverlay by remember { mutableStateOf(false) }
    var showUpdateOverlay by remember { mutableStateOf(false) }
    var detailContactId by remember { mutableStateOf<String?>(null) }
    var editorVisible by remember { mutableStateOf(false) }
    var editingContact by remember { mutableStateOf<ContactItem?>(null) }
    var editorInitialPhone by remember { mutableStateOf("") }
    var contactsSearchVisible by remember { mutableStateOf(false) }
    var pendingCallAfterPerm by remember { mutableStateOf<Triple<String, String?, String?>?>(null) }
    val appVersion = remember { AppUpdater.getCurrentVersionName(context) }

    LaunchedEffect(requestedTab, twoPane) {
        if (requestedTab == MainActivity.TAB_CONTACTS) {
            appBarExpanded = false
            settingsTabOpen = null
            showRecordingsOverlay = false
            showUpdateOverlay = false
            detailContactId = null
            editorVisible = false
            editingContact = null
            pivotState.jumpTo(contactsPage)
            onConsumeRequestedTab()
        }
    }

    // Keep the user on the same list page while the device is folded / unfolded.
    var wasTwoPane by remember { mutableStateOf(twoPane) }
    LaunchedEffect(twoPane) {
        if (twoPane != wasTwoPane) {
            if (twoPane) {
                splitState.jumpTo((singleState.currentPage - 1).coerceAtLeast(0))
            } else {
                singleState.jumpTo(splitState.currentPage + 1)
            }
            wasTwoPane = twoPane
        }
    }

    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        viewModel.refreshAll()
        onRefreshDialerStatus()
        val pending = pendingCallAfterPerm
        pendingCallAfterPerm = null
        if (pending != null && result[Manifest.permission.CALL_PHONE] == true) {
            viewModel.recordLastDialed(pending.first)
            CallManager.placeRealCall(context, pending.first, pending.second, pending.third)
        }
    }

    val defaultDialerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        onRefreshDialerStatus()
        viewModel.refreshAll()
        val nowDefault = CallManager.isDefaultDialer(context)
        val msg = if (nowDefault) {
            "메트로 전화가 기본 전화 앱으로 설정되었습니다."
        } else {
            "기본 전화 앱으로 설정해야 자체 통화 화면이 표시됩니다."
        }
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }

    val requestDialerPermissions: () -> Unit = {
        val perms = buildList {
            add(Manifest.permission.READ_CONTACTS)
            add(Manifest.permission.WRITE_CONTACTS)
            add(Manifest.permission.READ_CALL_LOG)
            add(Manifest.permission.WRITE_CALL_LOG)
            add(Manifest.permission.CALL_PHONE)
            add(Manifest.permission.READ_PHONE_STATE)
            add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
        permissionsLauncher.launch(perms)
    }

    val requestDefaultDialer: () -> Unit = {
        val roleIntent = CallManager.createRequestDefaultDialerIntent(context)
        if (roleIntent != null) {
            try {
                defaultDialerLauncher.launch(roleIntent)
            } catch (_: Throwable) {
                Toast.makeText(context, "설정 > 기본 앱 > 전화 앱에서 메트로 전화를 선택해 주세요.", Toast.LENGTH_LONG).show()
            }
        } else {
            Toast.makeText(
                context,
                if (CallManager.isDefaultDialer(context)) "이미 기본 전화 앱입니다." else "설정 > 기본 앱 > 전화 앱에서 메트로 전화를 선택해 주세요.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val openFullScreenIntentSettings: () -> Unit = {
        val intent = CallNotificationManager.createFullScreenIntentSettingsIntent(context)
        if (intent != null) {
            try {
                context.startActivity(intent)
            } catch (_: Throwable) {
            }
        }
    }

    val startCall: (String, String?, String?) -> Unit = { number, knownName, knownPhotoUri ->
        val clean = number.trim()
        if (clean.isNotEmpty()) {
            when (CallManager.placeRealCall(context, clean, knownName, knownPhotoUri)) {
                CallPlacementResult.PLACED_AS_DEFAULT_DIALER,
                CallPlacementResult.PLACED_VIA_SYSTEM -> {
                    viewModel.recordLastDialed(clean)
                }
                CallPlacementResult.NEED_CALL_PERMISSION -> {
                    pendingCallAfterPerm = Triple(clean, knownName, knownPhotoUri)
                    Toast.makeText(context, "전화 걸기 권한을 허용해 주세요.", Toast.LENGTH_SHORT).show()
                    requestDialerPermissions()
                }
                CallPlacementResult.FAILED -> {
                    Toast.makeText(context, "이 기기에서는 전화를 걸 수 없습니다.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val openSms: (String) -> Unit = { number ->
        try {
            val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$number"))
            context.startActivity(smsIntent)
        } catch (_: Throwable) {
            Toast.makeText(context, "문자 앱을 열 수 없습니다.", Toast.LENGTH_SHORT).show()
        }
    }

    val openAddContact: (String) -> Unit = { number ->
        editingContact = null
        editorInitialPhone = number
        editorVisible = true
    }

    val openContactDetail: (ContactItem) -> Unit = { contact ->
        detailContactId = contact.id
    }

    val copyNumber: (String) -> Unit = { number ->
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("phone", number))
        Toast.makeText(context, "번호를 복사했습니다: $number", Toast.LENGTH_SHORT).show()
    }

    val actions = DialerActions(
        requestPermissions = requestDialerPermissions,
        startCall = startCall,
        openSms = openSms,
        openAddContact = openAddContact,
        openContactDetail = openContactDetail,
        copyNumber = copyNumber
    )

    LaunchedEffect(pivotState.currentPage, twoPane) {
        appBarExpanded = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(bottom = MetroSpec.APP_BAR_HEIGHT)
        ) {
            if (hasActiveCall && activeCallLabel != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.callGreen)
                        .statusBarsPadding()
                        .clickable(onClick = onReturnToActiveCall)
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MetroIcon(
                        type = MetroIconType.PHONE,
                        tint = Color.White,
                        size = 15.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = activeCallLabel,
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            val defaultBadge: @Composable () -> Unit = {
                if (isDefaultDialer) {
                    Text(
                        text = "기본 전화",
                        color = colors.accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (twoPane) {
                // Foldable inner display: fixed keypad pane | list pivot pane
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(spec.keypadPaneWeight)
                            .fillMaxHeight()
                    ) {
                        KeypadPaneHeader()
                        KeypadPage(
                            modifier = Modifier.weight(1f),
                            uiState = uiState,
                            viewModel = viewModel,
                            dtmfTonePlayer = dtmfTonePlayer,
                            actions = actions
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(colors.divider)
                    )

                    MetroRingPivot(
                        appTitle = " ",
                        tabs = SPLIT_TABS,
                        state = splitState,
                        modifier = Modifier
                            .weight(1f - spec.keypadPaneWeight)
                            .fillMaxHeight(),
                        trailingBadge = defaultBadge
                    ) { page ->
                        when (page) {
                            0 -> RecentsPage(
                                uiState = uiState,
                                visitTrigger = splitState.pageVisitCounter,
                                viewModel = viewModel,
                                actions = actions,
                                onEditInKeypad = { number -> viewModel.setDialedNumber(number) }
                            )

                            1 -> ContactsPage(
                                uiState = uiState,
                                visitTrigger = splitState.pageVisitCounter,
                                searchVisible = contactsSearchVisible,
                                viewModel = viewModel,
                                actions = actions,
                                onEditInKeypad = { number -> viewModel.setDialedNumber(number) }
                            )

                            2 -> SpeedDialPage(
                                uiState = uiState,
                                visitTrigger = splitState.pageVisitCounter,
                                viewModel = viewModel,
                                actions = actions
                            )
                        }
                    }
                }
            } else {
                MetroRingPivot(
                    appTitle = "전화",
                    tabs = SINGLE_TABS,
                    state = singleState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    trailingBadge = defaultBadge
                ) { page ->
                    when (page) {
                        0 -> KeypadPage(
                            modifier = Modifier,
                            uiState = uiState,
                            viewModel = viewModel,
                            dtmfTonePlayer = dtmfTonePlayer,
                            actions = actions
                        )

                        1 -> RecentsPage(
                            uiState = uiState,
                            visitTrigger = singleState.pageVisitCounter,
                            viewModel = viewModel,
                            actions = actions,
                            onEditInKeypad = { number ->
                                viewModel.setDialedNumber(number)
                                singleState.flyToPage(0)
                            }
                        )

                        2 -> ContactsPage(
                            uiState = uiState,
                            visitTrigger = singleState.pageVisitCounter,
                            searchVisible = contactsSearchVisible,
                            viewModel = viewModel,
                            actions = actions,
                            onEditInKeypad = { number ->
                                viewModel.setDialedNumber(number)
                                singleState.flyToPage(0)
                            }
                        )

                        3 -> SpeedDialPage(
                            uiState = uiState,
                            visitTrigger = singleState.pageVisitCounter,
                            viewModel = viewModel,
                            actions = actions
                        )
                    }
                }
            }

            if (!isDefaultDialer) {
                MetroInfoBanner(
                    title = "자체 통화 화면을 쓰려면 기본 전화 앱으로 설정하세요",
                    actionLabel = "설정",
                    onAction = requestDefaultDialer,
                    modifier = Modifier.padding(horizontal = MetroSpec.PAGE_PAD, vertical = 4.dp)
                )
            } else if (!canFullScreenIntent) {
                MetroInfoBanner(
                    title = "잠금 화면 수신 전화 표시 권한을 허용하세요",
                    actionLabel = "허용",
                    onAction = openFullScreenIntentSettings,
                    modifier = Modifier.padding(horizontal = MetroSpec.PAGE_PAD, vertical = 4.dp)
                )
            }
        }

        // Full-screen scrim rendered BEHIND the bottom Application Bar so menu items are never overlapped or clipped!
        AnimatedVisibility(
            visible = appBarExpanded,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(120))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.52f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { appBarExpanded = false }
            )
        }

        // Authentic WP8.1 bottom overlay Application Bar (expands upward cleanly without squishing content)
        val barActions = buildList {
            // The keypad is always on screen in two-pane mode, so no keypad shortcut is needed.
            if (!twoPane) {
                add(
                    MetroAppBarAction(
                        icon = MetroIconType.DIALPAD,
                        label = "키패드",
                        active = pivotState.currentPage == 0,
                        onClick = { pivotState.flyToPage(0) }
                    )
                )
            }
            add(
                MetroAppBarAction(
                    icon = MetroIconType.SEARCH,
                    label = "검색",
                    active = pivotState.currentPage == contactsPage && contactsSearchVisible,
                    onClick = {
                        if (pivotState.currentPage != contactsPage) {
                            contactsSearchVisible = true
                            pivotState.flyToPage(contactsPage)
                        } else {
                            contactsSearchVisible = !contactsSearchVisible
                        }
                    }
                )
            )
            add(
                MetroAppBarAction(
                    icon = MetroIconType.PERSON_ADD,
                    label = "새 연락처",
                    onClick = { openAddContact(uiState.dialedNumber) }
                )
            )
            add(
                MetroAppBarAction(
                    icon = MetroIconType.PALETTE,
                    label = "테마",
                    onClick = { settingsTabOpen = 3 }
                )
            )
        }

        val barMenuItems = listOf(
            MetroAppBarMenuItem(
                label = "통화 녹음 보관함",
                onClick = { showRecordingsOverlay = true }
            ),
            MetroAppBarMenuItem(
                label = "설정",
                onClick = { settingsTabOpen = 0 }
            ),
            MetroAppBarMenuItem(
                label = "배경 모드 (${uiState.themeMode.displayName})",
                onClick = { viewModel.toggleThemeMode() }
            ),
            MetroAppBarMenuItem(
                label = "업데이트 확인 (v$appVersion)",
                onClick = { showUpdateOverlay = true }
            )
        )

        MetroApplicationBar(
            actions = barActions,
            menuItems = barMenuItems,
            expanded = appBarExpanded,
            onSetExpanded = { appBarExpanded = it },
            modifier = Modifier.align(Alignment.BottomCenter)
        )

        var lastSettingsTab by remember { mutableIntStateOf(0) }
        if (settingsTabOpen != null) {
            lastSettingsTab = settingsTabOpen ?: 0
        }

        MetroTurnstileOverlayHost(
            visible = settingsTabOpen != null,
            modifier = Modifier.fillMaxSize()
        ) {
            MetroSettingsOverlay(
                initialTab = lastSettingsTab,
                settings = uiState.settings,
                currentAccent = uiState.accent,
                currentThemeMode = uiState.themeMode,
                isDefaultDialer = isDefaultDialer,
                refreshInfo = refreshInfo,
                accessibilityRecordingEnabled = accessibilityRecordingEnabled,
                blockingSupported = uiState.blockingSupported,
                blockedNumbers = uiState.blockedNumbers,
                appVersion = appVersion,
                onUpdateSettings = { transform ->
                    val next = transform(uiState.settings)
                    viewModel.updateSettings(transform)
                    if (next.autoRecordMode != CallAutoRecordMode.MANUAL &&
                        !CallRecorderEngine.hasRecordPermission(context)
                    ) {
                        requestDialerPermissions()
                    }
                },
                onSelectAccent = { viewModel.setAccent(it) },
                onSelectThemeMode = { viewModel.setThemeMode(it) },
                onOpenRecordings = { showRecordingsOverlay = true },
                onOpenAccessibilitySettings = {
                    try {
                        context.startActivity(MetroRecordingAccessibilityService.createSettingsIntent())
                    } catch (_: Throwable) {
                        Toast.makeText(context, "접근성 설정을 열 수 없습니다.", Toast.LENGTH_SHORT).show()
                    }
                },
                onBlockNumber = { number ->
                    viewModel.blockNumber(number) { ok ->
                        Toast.makeText(
                            context,
                            if (ok) "차단 목록에 추가했습니다: $number" else "차단에 실패했습니다. 기본 전화 앱 권한을 확인하세요.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                },
                onUnblockNumber = { item ->
                    viewModel.unblockNumber(item.number) { ok ->
                        Toast.makeText(
                            context,
                            if (ok) "차단을 해제했습니다." else "차단 해제에 실패했습니다.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                },
                onRequestDefaultDialer = requestDefaultDialer,
                onRequestPermissions = requestDialerPermissions,
                onPinPhoneTile = {
                    val requested = MetroWidgetUpdater.requestPinPhoneTile(context)
                    if (!requested) {
                        Toast.makeText(
                            context,
                            "홈 화면 빈 곳을 길게 눌러 위젯에서 WP8 전화 타일을 추가하세요.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                },
                onPinPeopleTile = {
                    val requested = MetroWidgetUpdater.requestPinPeopleTile(context)
                    if (!requested) {
                        Toast.makeText(
                            context,
                            "홈 화면 빈 곳을 길게 눌러 위젯에서 WP8 피플 타일을 추가하세요.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                },
                onOpenUpdateCheck = { showUpdateOverlay = true },
                onDismiss = { settingsTabOpen = null }
            )
        }

        MetroTurnstileOverlayHost(
            visible = showRecordingsOverlay,
            modifier = Modifier.fillMaxSize()
        ) {
            MetroRecordingsOverlay(
                onDismiss = { showRecordingsOverlay = false }
            )
        }

        MetroTurnstileOverlayHost(
            visible = showUpdateOverlay,
            modifier = Modifier.fillMaxSize()
        ) {
            MetroUpdateOverlay(
                onDismiss = { showUpdateOverlay = false }
            )
        }

        val liveDetailContact = detailContactId?.let { id ->
            uiState.contacts.firstOrNull { it.id == id }
        }
        var lastDetailContact by remember { mutableStateOf<ContactItem?>(null) }
        if (liveDetailContact != null) {
            lastDetailContact = liveDetailContact
        }
        var loadedDetail by remember { mutableStateOf<ContactDetailInfo?>(null) }
        LaunchedEffect(liveDetailContact?.id, uiState.contacts) {
            val target = liveDetailContact
            if (target == null) {
                loadedDetail = null
            } else {
                viewModel.loadContactDetail(target) { loaded ->
                    loadedDetail = loaded
                }
            }
        }

        MetroTurnstileOverlayHost(
            visible = liveDetailContact != null,
            modifier = Modifier.fillMaxSize()
        ) {
            val current = liveDetailContact ?: lastDetailContact
            if (current != null) {
                MetroContactDetailOverlay(
                    contact = current,
                    detail = loadedDetail?.takeIf { it.systemContactId == current.systemContactId },
                    allGroups = uiState.contactGroups,
                    callLogs = uiState.callLogs,
                    onCall = { number -> startCall(number, current.name, current.photoUri) },
                    onSendSms = { number -> openSms(number) },
                    onEditInKeypad = { number ->
                        detailContactId = null
                        viewModel.setDialedNumber(number)
                        if (!twoPane) singleState.flyToPage(0)
                    },
                    onPinToSpeedDial = {
                        val slot = viewModel.pinContactToFirstEmptySlot(current)
                        Toast.makeText(context, "${current.name}님을 단축번호 ${slot}번에 등록했습니다.", Toast.LENGTH_SHORT).show()
                    },
                    onPinHomeTile = {
                        val requested = MetroWidgetUpdater.requestPinSpeedDialTile(
                            context,
                            PinnedContactWidgetConfig(current.name, current.phoneNumber, current.photoUri)
                        )
                        if (!requested) {
                            Toast.makeText(context, "홈 화면 빈 곳을 길게 눌러 WP8 단축 타일을 추가하세요.", Toast.LENGTH_LONG).show()
                        }
                    },
                    onToggleFavorite = {
                        if (!viewModel.hasWriteContactsPermission()) {
                            requestDialerPermissions()
                        } else {
                            viewModel.toggleContactFavorite(current) { ok ->
                                if (!ok) {
                                    Toast.makeText(context, "즐겨찾기 변경에 실패했습니다.", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    },
                    onEdit = {
                        editingContact = current
                        editorInitialPhone = current.phoneNumber
                        editorVisible = true
                    },
                    onDelete = {
                        if (!viewModel.hasWriteContactsPermission()) {
                            requestDialerPermissions()
                        } else {
                            viewModel.deleteContact(current) { ok ->
                                if (ok) {
                                    detailContactId = null
                                    Toast.makeText(context, "${current.name} 연락처를 삭제했습니다.", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "연락처 삭제 권한을 확인하세요.", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    },
                    onDismiss = { detailContactId = null }
                )
            }
        }

        MetroTurnstileOverlayHost(
            visible = editorVisible,
            modifier = Modifier.fillMaxSize()
        ) {
            MetroContactEditorOverlay(
                editingContact = editingContact,
                initialDetail = editingContact?.let { target ->
                    loadedDetail?.takeIf { it.systemContactId == target.systemContactId }
                },
                allGroups = uiState.contactGroups,
                initialPhoneNumber = editorInitialPhone,
                onDecodePhoto = { uri, onDecoded ->
                    viewModel.decodeSquarePhotoBytes(uri, onDecoded)
                },
                onCreateGroup = { title, onDone ->
                    if (!viewModel.hasWriteContactsPermission()) {
                        Toast.makeText(context, "연락처 쓰기 권한을 허용해 주세요.", Toast.LENGTH_SHORT).show()
                        requestDialerPermissions()
                        onDone(null)
                    } else {
                        viewModel.createContactGroup(title) { newId ->
                            if (newId != null) {
                                Toast.makeText(context, "'$title' 그룹을 추가했습니다.", Toast.LENGTH_SHORT).show()
                            }
                            onDone(newId)
                        }
                    }
                },
                onSave = { draft ->
                    if (!viewModel.hasWriteContactsPermission()) {
                        Toast.makeText(context, "연락처 쓰기 권한을 허용해 주세요.", Toast.LENGTH_SHORT).show()
                        requestDialerPermissions()
                    } else {
                        val isNew = editingContact == null
                        viewModel.saveFullContact(draft) { ok ->
                            if (ok) {
                                editorVisible = false
                                if (!isNew) detailContactId = null
                                Toast.makeText(
                                    context,
                                    if (isNew) "${draft.name} 연락처를 저장했습니다." else "${draft.name} 연락처를 수정했습니다.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                Toast.makeText(context, "연락처 저장에 실패했습니다.", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                },
                onDismiss = { editorVisible = false }
            )
        }
    }
}

/**
 * Left-pane title block. Mirrors the exact metrics of the pivot header (12sp tracked app title +
 * 46sp ExtraLight tab title) so both panes share the same baseline on foldable screens.
 */
@Composable
private fun KeypadPaneHeader() {
    val colors = LocalMetroColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 10.dp, bottom = 2.dp)
    ) {
        Text(
            text = "전화".uppercase(),
            color = colors.textPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.6.sp,
            modifier = Modifier.padding(horizontal = MetroSpec.PAGE_PAD)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "키패드",
            color = colors.textPrimary,
            style = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Light,
                fontSize = 51.sp,
                letterSpacing = (-1.0).sp
            ),
            modifier = Modifier
                .padding(horizontal = MetroSpec.PAGE_PAD)
                .padding(bottom = 4.dp)
        )
    }
}

@Composable
private fun KeypadPage(
    modifier: Modifier,
    uiState: DialerUiState,
    viewModel: DialerViewModel,
    dtmfTonePlayer: DtmfTonePlayer,
    actions: DialerActions
) {
    val context = LocalContext.current
    KeypadScreen(
        modifier = modifier,
        dialedNumber = uiState.dialedNumber,
        t9Matches = uiState.t9Matches,
        lastDialedNumber = uiState.lastDialedNumber,
        hapticEnabled = uiState.settings.hapticEnabled,
        onDigitPressed = { digit ->
            if (uiState.settings.dtmfSoundEnabled) {
                digit.firstOrNull()?.let { dtmfTonePlayer.playDigit(it) }
            }
            viewModel.appendDigit(digit)
        },
        onBackspace = { viewModel.backspace() },
        onClearAll = { viewModel.clearDialedNumber() },
        onCallClick = {
            if (uiState.dialedNumber.isNotEmpty()) {
                actions.startCall(uiState.dialedNumber, null, null)
            } else if (!uiState.lastDialedNumber.isNullOrEmpty()) {
                viewModel.setDialedNumber(uiState.lastDialedNumber)
            }
        },
        onQuickCallContact = { contact -> actions.startCall(contact.phoneNumber, contact.name, contact.photoUri) },
        onSelectMatch = { contact -> viewModel.setDialedNumber(contact.phoneNumber) },
        onAddContact = { num -> actions.openAddContact(num) },
        onSpeedDialOneLongPress = {
            val slot1 = uiState.speedDialSlots.firstOrNull { it.slotNumber == 1 }?.contact
            if (slot1 != null) {
                actions.startCall(slot1.phoneNumber, slot1.name, slot1.photoUri)
            } else {
                Toast.makeText(context, "단축번호 1번이 지정되어 있지 않습니다.", Toast.LENGTH_SHORT).show()
            }
        }
    )
}

@Composable
private fun RecentsPage(
    uiState: DialerUiState,
    visitTrigger: Int,
    viewModel: DialerViewModel,
    actions: DialerActions,
    onEditInKeypad: (String) -> Unit
) {
    val context = LocalContext.current
    RecentsScreen(
        callLogs = uiState.callLogs,
        permissionGranted = uiState.callLogsPermissionGranted,
        visitTrigger = visitTrigger,
        blockingSupported = uiState.blockingSupported,
        onRequestPermissions = actions.requestPermissions,
        onCallNumber = { number, name -> actions.startCall(number, name, null) },
        onSendSms = actions.openSms,
        onEditInKeypad = onEditInKeypad,
        onAddContact = actions.openAddContact,
        onCopyNumber = actions.copyNumber,
        onDeleteLog = { item ->
            viewModel.deleteCallLog(item) { ok ->
                if (ok) {
                    Toast.makeText(context, "통화 기록을 삭제했습니다.", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "통화 기록 삭제 권한이 필요합니다.", Toast.LENGTH_SHORT).show()
                    actions.requestPermissions()
                }
            }
        },
        onBlockNumber = { number ->
            viewModel.blockNumber(number) { ok ->
                Toast.makeText(
                    context,
                    if (ok) "스팸 차단 목록에 추가했습니다: $number" else "차단에 실패했습니다. 기본 전화 앱 권한을 확인하세요.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    )
}

@Composable
private fun ContactsPage(
    uiState: DialerUiState,
    visitTrigger: Int,
    searchVisible: Boolean,
    viewModel: DialerViewModel,
    actions: DialerActions,
    onEditInKeypad: (String) -> Unit
) {
    val context = LocalContext.current
    ContactsScreen(
        contacts = uiState.contacts,
        permissionGranted = uiState.contactsPermissionGranted,
        searchVisible = searchVisible,
        visitTrigger = visitTrigger,
        onRequestPermissions = actions.requestPermissions,
        onCallContact = { contact -> actions.startCall(contact.phoneNumber, contact.name, contact.photoUri) },
        onOpenContactDetail = actions.openContactDetail,
        onAddNewContact = { actions.openAddContact("") },
        onSendSms = actions.openSms,
        onEditInKeypad = onEditInKeypad,
        callLogs = uiState.callLogs,
        contactGroups = uiState.contactGroups,
        sortMode = uiState.contactSortMode,
        selectedGroupId = uiState.selectedGroupId,
        onCycleSortMode = viewModel::cycleContactSortMode,
        onSelectGroup = viewModel::selectContactGroup,
        onPinToSpeedDial = { contact ->
            val slot = viewModel.pinContactToFirstEmptySlot(contact)
            Toast.makeText(
                context,
                "${contact.name}님을 단축번호 ${slot}번에 등록했습니다.",
                Toast.LENGTH_SHORT
            ).show()
        }
    )
}

@Composable
private fun SpeedDialPage(
    uiState: DialerUiState,
    visitTrigger: Int,
    viewModel: DialerViewModel,
    actions: DialerActions
) {
    val context = LocalContext.current
    SpeedDialScreen(
        slots = uiState.speedDialSlots,
        contacts = uiState.contacts,
        callLogs = uiState.callLogs,
        visitTrigger = visitTrigger,
        onCallContact = { contact -> actions.startCall(contact.phoneNumber, contact.name, contact.photoUri) },
        onAssignSlot = { slot, contact -> viewModel.assignSpeedDial(slot, contact) },
        onPinTileToHome = { contact ->
            val requested = MetroWidgetUpdater.requestPinSpeedDialTile(
                context,
                PinnedContactWidgetConfig(
                    name = contact.name,
                    phoneNumber = contact.phoneNumber,
                    photoUri = contact.photoUri
                )
            )
            if (!requested) {
                Toast.makeText(
                    context,
                    "홈 화면 빈 곳을 길게 눌러 위젯에서 WP8 단축번호 타일을 추가하세요.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    )
}
