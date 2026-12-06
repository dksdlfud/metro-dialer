package com.metrodialer.app.ui.preview

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.metrodialer.app.data.ContactItem
import com.metrodialer.app.telecom.ActiveCallUiState
import com.metrodialer.app.telecom.CallStatus
import com.metrodialer.app.telecom.InCallScreen
import com.metrodialer.app.ui.screens.ContactsScreen
import com.metrodialer.app.ui.screens.KeypadScreen
import com.metrodialer.app.ui.theme.MetroAccent
import com.metrodialer.app.ui.theme.MetroTheme
import com.metrodialer.app.ui.theme.MetroThemeMode
import com.metrodialer.app.util.T9SearchEngine

private val PREVIEW_CONTACTS = listOf(
    ContactItem("p1", "김민수", "010-3829-1140", "01038291140", "휴대전화", true),
    ContactItem("p2", "박소희", "010-3318-6245", "01033186245", "휴대전화", true),
    ContactItem("p3", "이도윤", "010-8115-9072", "01081159072", "직장", false)
)

@Preview(showBackground = true, backgroundColor = 0xFF000000, widthDp = 412, heightDp = 820)
@Composable
fun MetroKeypadPreview() {
    MetroTheme(accent = MetroAccent.COBALT, themeMode = MetroThemeMode.DARK) {
        KeypadScreen(
            dialedNumber = "157",
            t9Matches = T9SearchEngine.searchByT9(PREVIEW_CONTACTS, "157"),
            lastDialedNumber = "010-3829-1140",
            onDigitPressed = {},
            onBackspace = {},
            onClearAll = {},
            onCallClick = {},
            onQuickCallContact = {},
            onSelectMatch = {},
            onAddContact = {},
            onSpeedDialOneLongPress = {}
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFFFFFF, widthDp = 412, heightDp = 820)
@Composable
fun MetroContactsLightPreview() {
    MetroTheme(accent = MetroAccent.CYAN, themeMode = MetroThemeMode.LIGHT) {
        ContactsScreen(
            contacts = PREVIEW_CONTACTS,
            permissionGranted = true,
            searchVisible = true,
            visitTrigger = 0,
            onRequestPermissions = {},
            onCallContact = {},
            onSendSms = {},
            onEditInKeypad = {},
            onPinToSpeedDial = {}
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000, widthDp = 412, heightDp = 820)
@Composable
fun MetroInCallPreview() {
    MetroTheme(accent = MetroAccent.COBALT, themeMode = MetroThemeMode.DARK) {
        InCallScreen(
            callState = ActiveCallUiState(
                callerName = "김민수",
                phoneNumber = "010-3829-1140",
                status = CallStatus.DIALING,
                connectedAtMillis = null,
                isSpeakerOn = true
            ),
            onAnswer = {},
            onEndCall = {},
            onToggleSpeaker = {},
            onToggleMute = {},
            onToggleHold = {},
            onToggleBluetooth = {},
            onSendDtmf = {},
            onOpenDialer = {}
        )
    }
}
