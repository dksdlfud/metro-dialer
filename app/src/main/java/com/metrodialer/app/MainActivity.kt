package com.metrodialer.app

import android.Manifest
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
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.metrodialer.app.telecom.CallManager
import com.metrodialer.app.telecom.InCallActivity
import com.metrodialer.app.ui.components.MetroAccentPickerOverlay
import com.metrodialer.app.ui.components.MetroAppBarAction
import com.metrodialer.app.ui.components.MetroAppBarMenuItem
import com.metrodialer.app.ui.components.MetroApplicationBar
import com.metrodialer.app.ui.components.MetroRingPivot
import com.metrodialer.app.ui.components.rememberMetroPivotState
import com.metrodialer.app.ui.harmony.HarmonyBottomNavBar
import com.metrodialer.app.ui.harmony.HarmonyContactsScreen
import com.metrodialer.app.ui.harmony.HarmonyKeypadScreen
import com.metrodialer.app.ui.harmony.HarmonyMoreSheet
import com.metrodialer.app.ui.harmony.HarmonyNavTab
import com.metrodialer.app.ui.harmony.HarmonyRecentsScreen
import com.metrodialer.app.ui.harmony.HarmonySheetItem
import com.metrodialer.app.ui.harmony.HarmonySpeedDialScreen
import com.metrodialer.app.ui.harmony.HarmonyThemePickerOverlay
import com.metrodialer.app.ui.harmony.HarmonyTopBar
import com.metrodialer.app.ui.icons.MetroIcon
import com.metrodialer.app.ui.icons.MetroIconType
import com.metrodialer.app.ui.screens.ContactsScreen
import com.metrodialer.app.ui.screens.KeypadScreen
import com.metrodialer.app.ui.screens.RecentsScreen
import com.metrodialer.app.ui.screens.SpeedDialScreen
import com.metrodialer.app.ui.theme.DesignStyle
import com.metrodialer.app.ui.theme.LocalMetroColors
import com.metrodialer.app.ui.theme.MetroTheme
import com.metrodialer.app.ui.theme.MetroThemeMode
import com.metrodialer.app.util.DtmfTonePlayer
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: DialerViewModel by viewModels()
    private lateinit var dtmfTonePlayer: DtmfTonePlayer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        dtmfTonePlayer = DtmfTonePlayer()
        handleDialIntent(intent)

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val activeCall by CallManager.activeCall.collectAsStateWithLifecycle()

            LaunchedEffect(uiState.themeMode, uiState.designStyle) {
                val isDark = uiState.themeMode == MetroThemeMode.DARK
                val isHarmony = uiState.designStyle == DesignStyle.HARMONY
                val lightStatus = if (isHarmony) android.graphics.Color.parseColor("#F1F3F5") else android.graphics.Color.WHITE
                val darkNav = if (isHarmony) android.graphics.Color.parseColor("#1C1C1E") else android.graphics.Color.parseColor("#1F1F1F")
                val lightNav = if (isHarmony) android.graphics.Color.WHITE else android.graphics.Color.parseColor("#DDDDDD")

                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.BLACK)
                    } else {
                        SystemBarStyle.light(lightStatus, lightStatus)
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(darkNav)
                    } else {
                        SystemBarStyle.light(lightNav, lightNav)
                    }
                )
            }

            MetroTheme(
                accent = uiState.accent,
                themeMode = uiState.themeMode,
                designStyle = uiState.designStyle
            ) {
                DialerAppShell(
                    uiState = uiState,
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
        viewModel.refreshAll()
    }

    override fun onDestroy() {
        dtmfTonePlayer.release()
        super.onDestroy()
    }

    private fun handleDialIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "tel") {
            val number = data.schemeSpecificPart.orEmpty()
            if (number.isNotBlank()) {
                viewModel.setDialedNumber(number)
            }
        }
    }
}

private val PIVOT_TABS = listOf("키패드", "최근 통화", "연락처", "단축번호")

private val HARMONY_TABS = listOf(
    HarmonyNavTab("키패드", MetroIconType.DIALPAD),
    HarmonyNavTab("최근 통화", MetroIconType.CLOCK),
    HarmonyNavTab("연락처", MetroIconType.PERSON),
    HarmonyNavTab("단축번호", MetroIconType.STAR)
)

@Composable
private fun DialerAppShell(
    uiState: DialerUiState,
    hasActiveCall: Boolean,
    activeCallLabel: String?,
    viewModel: DialerViewModel,
    dtmfTonePlayer: DtmfTonePlayer,
    onReturnToActiveCall: () -> Unit
) {
    val context = LocalContext.current
    var showThemePicker by remember { mutableStateOf(false) }
    var isDefaultDialer by remember { mutableStateOf(CallManager.isDefaultDialer(context)) }

    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshAll()
    }

    val defaultDialerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        isDefaultDialer = CallManager.isDefaultDialer(context)
        val msg = if (isDefaultDialer) {
            "메트로 전화가 기본 전화 앱으로 설정되었습니다."
        } else {
            "기본 전화 앱 설정이 변경되지 않았습니다."
        }
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }

    val requestDialerPermissions: () -> Unit = {
        val perms = buildList {
            add(Manifest.permission.READ_CONTACTS)
            add(Manifest.permission.READ_CALL_LOG)
            add(Manifest.permission.CALL_PHONE)
            add(Manifest.permission.READ_PHONE_STATE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
        permissionsLauncher.launch(perms)
    }

    val requestDefaultDialer: () -> Unit = {
        val roleIntent = CallManager.createRequestDefaultDialerIntent(context)
        if (roleIntent != null) {
            defaultDialerLauncher.launch(roleIntent)
        } else {
            Toast.makeText(
                context,
                if (CallManager.isDefaultDialer(context)) "이미 기본 전화 앱입니다." else "이 기기에서 기본 전화 앱 설정을 지원하지 않습니다.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val startCall: (String) -> Unit = { number ->
        val clean = number.trim()
        if (clean.isNotEmpty()) {
            viewModel.recordLastDialed(clean)
            val placed = CallManager.placeRealCall(context, clean)
            if (!placed) {
                Toast.makeText(context, "이 기기에서는 전화를 걸 수 없습니다.", Toast.LENGTH_SHORT).show()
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
        try {
            val insertIntent = Intent(ContactsContract.Intents.Insert.ACTION).apply {
                type = ContactsContract.RawContacts.CONTENT_TYPE
                if (number.isNotBlank()) {
                    putExtra(ContactsContract.Intents.Insert.PHONE, number)
                }
            }
            context.startActivity(insertIntent)
        } catch (_: Throwable) {
            Toast.makeText(context, "연락처 앱을 열 수 없습니다.", Toast.LENGTH_SHORT).show()
        }
    }

    val speedDialOneLongPress: () -> Unit = {
        val slot1 = uiState.speedDialSlots.firstOrNull { it.slotNumber == 1 }?.contact
        if (slot1 != null) {
            startCall(slot1.phoneNumber)
        } else {
            Toast.makeText(context, "단축번호 1번이 지정되어 있지 않습니다.", Toast.LENGTH_SHORT).show()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (uiState.designStyle == DesignStyle.HARMONY) {
            HarmonyDialerRoot(
                uiState = uiState,
                isDefaultDialer = isDefaultDialer,
                hasActiveCall = hasActiveCall,
                activeCallLabel = activeCallLabel,
                viewModel = viewModel,
                dtmfTonePlayer = dtmfTonePlayer,
                onReturnToActiveCall = onReturnToActiveCall,
                onRequestPermissions = requestDialerPermissions,
                onRequestDefaultDialer = requestDefaultDialer,
                onStartCall = startCall,
                onOpenSms = openSms,
                onOpenAddContact = openAddContact,
                onSpeedDialOneLongPress = speedDialOneLongPress,
                onOpenThemePicker = { showThemePicker = true }
            )
        } else {
            MetroDialerRoot(
                uiState = uiState,
                isDefaultDialer = isDefaultDialer,
                hasActiveCall = hasActiveCall,
                activeCallLabel = activeCallLabel,
                viewModel = viewModel,
                dtmfTonePlayer = dtmfTonePlayer,
                onReturnToActiveCall = onReturnToActiveCall,
                onRequestPermissions = requestDialerPermissions,
                onRequestDefaultDialer = requestDefaultDialer,
                onStartCall = startCall,
                onOpenSms = openSms,
                onOpenAddContact = openAddContact,
                onSpeedDialOneLongPress = speedDialOneLongPress,
                onOpenThemePicker = { showThemePicker = true }
            )
        }

        AnimatedVisibility(
            visible = showThemePicker,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            if (uiState.designStyle == DesignStyle.HARMONY) {
                HarmonyThemePickerOverlay(
                    currentStyle = uiState.designStyle,
                    currentAccent = uiState.accent,
                    currentThemeMode = uiState.themeMode,
                    onSelectStyle = { viewModel.setDesignStyle(it) },
                    onSelectAccent = { viewModel.setAccent(it) },
                    onSelectThemeMode = { viewModel.setThemeMode(it) },
                    onDismiss = { showThemePicker = false }
                )
            } else {
                MetroAccentPickerOverlay(
                    currentStyle = uiState.designStyle,
                    currentAccent = uiState.accent,
                    currentThemeMode = uiState.themeMode,
                    onSelectStyle = { viewModel.setDesignStyle(it) },
                    onSelectAccent = { viewModel.setAccent(it) },
                    onSelectThemeMode = { viewModel.setThemeMode(it) },
                    onDismiss = { showThemePicker = false }
                )
            }
        }
    }
}

@Composable
private fun MetroDialerRoot(
    uiState: DialerUiState,
    isDefaultDialer: Boolean,
    hasActiveCall: Boolean,
    activeCallLabel: String?,
    viewModel: DialerViewModel,
    dtmfTonePlayer: DtmfTonePlayer,
    onReturnToActiveCall: () -> Unit,
    onRequestPermissions: () -> Unit,
    onRequestDefaultDialer: () -> Unit,
    onStartCall: (String) -> Unit,
    onOpenSms: (String) -> Unit,
    onOpenAddContact: (String) -> Unit,
    onSpeedDialOneLongPress: () -> Unit,
    onOpenThemePicker: () -> Unit
) {
    val context = LocalContext.current
    val colors = LocalMetroColors.current

    val pivotState = rememberMetroPivotState(pageCount = PIVOT_TABS.size, initialPage = 0)
    var appBarExpanded by remember { mutableStateOf(false) }
    var contactsSearchVisible by remember { mutableStateOf(false) }

    LaunchedEffect(pivotState.currentPage) {
        appBarExpanded = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (hasActiveCall && activeCallLabel != null) {
                ActiveCallReturnBanner(
                    label = activeCallLabel,
                    bgColor = colors.callGreen,
                    onClick = onReturnToActiveCall
                )
            }

            MetroRingPivot(
                appTitle = "전화",
                tabs = PIVOT_TABS,
                state = pivotState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                trailingBadge = {
                    if (isDefaultDialer) {
                        Text(
                            text = "기본 전화",
                            color = colors.accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            ) { page ->
                when (page) {
                    0 -> KeypadScreen(
                        dialedNumber = uiState.dialedNumber,
                        t9Matches = uiState.t9Matches,
                        lastDialedNumber = uiState.lastDialedNumber,
                        onDigitPressed = { digit ->
                            digit.firstOrNull()?.let { dtmfTonePlayer.playDigit(it) }
                            viewModel.appendDigit(digit)
                        },
                        onBackspace = { viewModel.backspace() },
                        onClearAll = { viewModel.clearDialedNumber() },
                        onCallClick = {
                            if (uiState.dialedNumber.isNotEmpty()) {
                                onStartCall(uiState.dialedNumber)
                            } else if (!uiState.lastDialedNumber.isNullOrEmpty()) {
                                viewModel.setDialedNumber(uiState.lastDialedNumber)
                            }
                        },
                        onQuickCallContact = { contact -> onStartCall(contact.phoneNumber) },
                        onSelectMatch = { contact -> viewModel.setDialedNumber(contact.phoneNumber) },
                        onAddContact = onOpenAddContact,
                        onSpeedDialOneLongPress = onSpeedDialOneLongPress
                    )

                    1 -> RecentsScreen(
                        callLogs = uiState.callLogs,
                        permissionGranted = uiState.callLogsPermissionGranted,
                        visitTrigger = pivotState.pageVisitCounter,
                        onRequestPermissions = onRequestPermissions,
                        onCallNumber = { number, _ -> onStartCall(number) },
                        onSendSms = onOpenSms,
                        onEditInKeypad = { number ->
                            viewModel.setDialedNumber(number)
                            pivotState.flyToPage(0)
                        },
                        onAddContact = onOpenAddContact
                    )

                    2 -> ContactsScreen(
                        contacts = uiState.contacts,
                        permissionGranted = uiState.contactsPermissionGranted,
                        searchVisible = contactsSearchVisible,
                        visitTrigger = pivotState.pageVisitCounter,
                        onRequestPermissions = onRequestPermissions,
                        onCallContact = { contact -> onStartCall(contact.phoneNumber) },
                        onSendSms = onOpenSms,
                        onEditInKeypad = { number ->
                            viewModel.setDialedNumber(number)
                            pivotState.flyToPage(0)
                        },
                        onPinToSpeedDial = { contact ->
                            val slot = viewModel.pinContactToFirstEmptySlot(contact)
                            Toast.makeText(
                                context,
                                "${contact.name}님을 단축번호 ${slot}번에 등록했습니다.",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    )

                    3 -> SpeedDialScreen(
                        slots = uiState.speedDialSlots,
                        contacts = uiState.contacts,
                        callLogs = uiState.callLogs,
                        visitTrigger = pivotState.pageVisitCounter,
                        onCallContact = { contact -> onStartCall(contact.phoneNumber) },
                        onAssignSlot = { slot, contact -> viewModel.assignSpeedDial(slot, contact) }
                    )
                }
            }

            Box(modifier = Modifier.fillMaxWidth()) {
                val barActions = listOf(
                    MetroAppBarAction(
                        icon = MetroIconType.DIALPAD,
                        label = "키패드",
                        active = pivotState.currentPage == 0,
                        onClick = { pivotState.flyToPage(0) }
                    ),
                    MetroAppBarAction(
                        icon = MetroIconType.SEARCH,
                        label = "검색",
                        active = pivotState.currentPage == 2 && contactsSearchVisible,
                        onClick = {
                            if (pivotState.currentPage != 2) {
                                contactsSearchVisible = true
                                pivotState.flyToPage(2)
                            } else {
                                contactsSearchVisible = !contactsSearchVisible
                            }
                        }
                    ),
                    MetroAppBarAction(
                        icon = MetroIconType.PERSON_ADD,
                        label = "새 연락처",
                        onClick = { onOpenAddContact(uiState.dialedNumber) }
                    ),
                    MetroAppBarAction(
                        icon = MetroIconType.PALETTE,
                        label = "테마",
                        onClick = onOpenThemePicker
                    )
                )

                val barMenuItems = listOf(
                    MetroAppBarMenuItem(
                        label = "HarmonyOS 스타일로 전환",
                        onClick = { viewModel.setDesignStyle(DesignStyle.HARMONY) }
                    ),
                    MetroAppBarMenuItem(
                        label = "기본 전화 앱 설정",
                        onClick = onRequestDefaultDialer
                    ),
                    MetroAppBarMenuItem(
                        label = "권한 설정",
                        onClick = onRequestPermissions
                    ),
                    MetroAppBarMenuItem(
                        label = "배경 모드 (${uiState.themeMode.displayName})",
                        onClick = { viewModel.toggleThemeMode() }
                    ),
                    MetroAppBarMenuItem(
                        label = "테마 및 액센트",
                        onClick = onOpenThemePicker
                    )
                )

                MetroApplicationBar(
                    actions = barActions,
                    menuItems = barMenuItems,
                    expanded = appBarExpanded,
                    onSetExpanded = { appBarExpanded = it }
                )
            }
        }

        if (appBarExpanded) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 360.dp)
                    .fillMaxSize()
                    .background(colors.background.copy(alpha = 0.45f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { appBarExpanded = false }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HarmonyDialerRoot(
    uiState: DialerUiState,
    isDefaultDialer: Boolean,
    hasActiveCall: Boolean,
    activeCallLabel: String?,
    viewModel: DialerViewModel,
    dtmfTonePlayer: DtmfTonePlayer,
    onReturnToActiveCall: () -> Unit,
    onRequestPermissions: () -> Unit,
    onRequestDefaultDialer: () -> Unit,
    onStartCall: (String) -> Unit,
    onOpenSms: (String) -> Unit,
    onOpenAddContact: (String) -> Unit,
    onSpeedDialOneLongPress: () -> Unit,
    onOpenThemePicker: () -> Unit
) {
    val context = LocalContext.current
    val colors = LocalMetroColors.current
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { HARMONY_TABS.size })
    val scope = rememberCoroutineScope()
    var showMoreSheet by remember { mutableStateOf(false) }

    val pageTitles = listOf("전화", "최근 통화", "연락처", "단축번호")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            HarmonyTopBar(
                title = pageTitles[pagerState.currentPage],
                isDefaultDialer = isDefaultDialer,
                onAddContact = { onOpenAddContact(uiState.dialedNumber) },
                onOpenTheme = onOpenThemePicker,
                onOpenMore = { showMoreSheet = true }
            )

            if (hasActiveCall && activeCallLabel != null) {
                ActiveCallReturnBanner(
                    label = activeCallLabel,
                    bgColor = colors.callGreen,
                    onClick = onReturnToActiveCall
                )
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) { page ->
                when (page) {
                    0 -> HarmonyKeypadScreen(
                        dialedNumber = uiState.dialedNumber,
                        t9Matches = uiState.t9Matches,
                        lastDialedNumber = uiState.lastDialedNumber,
                        onDigitPressed = { digit ->
                            digit.firstOrNull()?.let { dtmfTonePlayer.playDigit(it) }
                            viewModel.appendDigit(digit)
                        },
                        onBackspace = { viewModel.backspace() },
                        onClearAll = { viewModel.clearDialedNumber() },
                        onCallClick = {
                            if (uiState.dialedNumber.isNotEmpty()) {
                                onStartCall(uiState.dialedNumber)
                            } else if (!uiState.lastDialedNumber.isNullOrEmpty()) {
                                viewModel.setDialedNumber(uiState.lastDialedNumber)
                            }
                        },
                        onQuickCallContact = { contact -> onStartCall(contact.phoneNumber) },
                        onSelectMatch = { contact -> viewModel.setDialedNumber(contact.phoneNumber) },
                        onAddContact = onOpenAddContact,
                        onSpeedDialOneLongPress = onSpeedDialOneLongPress
                    )

                    1 -> HarmonyRecentsScreen(
                        callLogs = uiState.callLogs,
                        permissionGranted = uiState.callLogsPermissionGranted,
                        onRequestPermissions = onRequestPermissions,
                        onCallNumber = { number, _ -> onStartCall(number) },
                        onSendSms = onOpenSms,
                        onEditInKeypad = { number ->
                            viewModel.setDialedNumber(number)
                            scope.launch { pagerState.animateScrollToPage(0) }
                        },
                        onAddContact = onOpenAddContact
                    )

                    2 -> HarmonyContactsScreen(
                        contacts = uiState.contacts,
                        permissionGranted = uiState.contactsPermissionGranted,
                        onRequestPermissions = onRequestPermissions,
                        onCallContact = { contact -> onStartCall(contact.phoneNumber) },
                        onSendSms = onOpenSms,
                        onEditInKeypad = { number ->
                            viewModel.setDialedNumber(number)
                            scope.launch { pagerState.animateScrollToPage(0) }
                        },
                        onPinToSpeedDial = { contact ->
                            val slot = viewModel.pinContactToFirstEmptySlot(contact)
                            Toast.makeText(
                                context,
                                "${contact.name}님을 단축번호 ${slot}번에 등록했습니다.",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    )

                    3 -> HarmonySpeedDialScreen(
                        slots = uiState.speedDialSlots,
                        contacts = uiState.contacts,
                        callLogs = uiState.callLogs,
                        onCallContact = { contact -> onStartCall(contact.phoneNumber) },
                        onAssignSlot = { slot, contact -> viewModel.assignSpeedDial(slot, contact) }
                    )
                }
            }

            HarmonyBottomNavBar(
                tabs = HARMONY_TABS,
                selectedIndex = pagerState.currentPage,
                onSelectTab = { target ->
                    scope.launch { pagerState.animateScrollToPage(target) }
                }
            )
        }

        HarmonyMoreSheet(
            visible = showMoreSheet,
            items = listOf(
                HarmonySheetItem(
                    label = "Windows Phone 스타일로 전환",
                    trailingText = "WP 8.1",
                    onClick = { viewModel.setDesignStyle(DesignStyle.METRO) }
                ),
                HarmonySheetItem(
                    label = "배경 모드 전환",
                    trailingText = uiState.themeMode.displayName,
                    onClick = { viewModel.toggleThemeMode() }
                ),
                HarmonySheetItem(
                    label = "테마 및 강조 색상",
                    onClick = onOpenThemePicker
                ),
                HarmonySheetItem(
                    label = "기본 전화 앱 설정",
                    onClick = onRequestDefaultDialer
                ),
                HarmonySheetItem(
                    label = "권한 설정",
                    onClick = onRequestPermissions
                )
            ),
            onDismiss = { showMoreSheet = false }
        )
    }
}

@Composable
private fun ActiveCallReturnBanner(
    label: String,
    bgColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bgColor)
            .clickable(onClick = onClick)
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
            text = label,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
