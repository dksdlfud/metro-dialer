package com.metrodialer.app.telecom

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.metrodialer.app.MainActivity
import com.metrodialer.app.data.DialerRepository
import com.metrodialer.app.engine.MetroRefreshEngine
import com.metrodialer.app.ui.theme.MetroTheme
import com.metrodialer.app.ui.theme.MetroThemeMode
import com.metrodialer.app.util.DtmfTonePlayer
import kotlinx.coroutines.delay

class InCallActivity : ComponentActivity() {

    private lateinit var dtmfPlayer: DtmfTonePlayer
    private var proximityWakeLock: PowerManager.WakeLock? = null
    private val requestedKeypad = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        requestedKeypad.value = intent?.getBooleanExtra(EXTRA_SHOW_KEYPAD, false) == true

        val repo = DialerRepository(applicationContext)
        val accent = repo.loadAccent()
        val themeMode = repo.loadThemeMode()
        val settings = repo.loadSettings()
        val isDark = themeMode == MetroThemeMode.DARK
        MetroRefreshEngine.applyToActivity(this, settings.highRefreshRateEnabled)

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

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }

        dtmfPlayer = DtmfTonePlayer()
        initProximityWakeLock()

        setContent {
            val callState by CallManager.activeCall.collectAsStateWithLifecycle()
            val showKeypadRequested by requestedKeypad
            val recordPermLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { granted ->
                if (granted) {
                    val ok = CallManager.toggleRecording(this@InCallActivity)
                    if (!ok) {
                        Toast.makeText(this@InCallActivity, "녹음을 시작할 수 없습니다.", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    Toast.makeText(this@InCallActivity, "통화 녹음을 위해 마이크 권한이 필요합니다.", Toast.LENGTH_SHORT).show()
                }
            }

            LaunchedEffect(callState) {
                val state = callState
                if (state == null) {
                    // Brief grace window in case onCallAdded delivers state right after launch
                    delay(350L)
                    if (CallManager.activeCall.value == null) {
                        releaseProximityWakeLock()
                        finish()
                    }
                } else {
                    if (state.status == CallStatus.RINGING) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                    updateProximityWakeLock(state)
                }
            }

            MetroTheme(accent = accent, themeMode = themeMode) {
                val active = callState ?: return@MetroTheme
                InCallScreen(
                    callState = active,
                    initialShowKeypad = showKeypadRequested,
                    swipeUpToAnswer = settings.swipeUpToAnswer,
                    onSelectSimAccount = { handle -> CallManager.selectPhoneAccount(handle) },
                    onAnswer = { CallManager.answer() },
                    onEndCall = { CallManager.rejectOrDisconnect() },
                    onRejectWithMessage = { msg ->
                        CallManager.rejectWithQuickReply(this@InCallActivity, msg)
                    },
                    onToggleSpeaker = { CallManager.toggleSpeaker() },
                    onToggleMute = { CallManager.toggleMute() },
                    onToggleHold = { CallManager.toggleHold() },
                    onToggleBluetooth = { CallManager.toggleBluetooth() },
                    onToggleRecord = {
                        if (!CallRecorderEngine.hasRecordPermission(this@InCallActivity)) {
                            recordPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        } else {
                            val ok = CallManager.toggleRecording(this@InCallActivity)
                            if (!ok) {
                                Toast.makeText(this@InCallActivity, "녹음을 시작할 수 없습니다.", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    onSendDtmf = { digit ->
                        dtmfPlayer.playDigit(digit)
                        CallManager.sendDtmf(digit)
                    },
                    onOpenDialer = {
                        startActivity(
                            Intent(this@InCallActivity, MainActivity::class.java).apply {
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
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_SHOW_KEYPAD, false)) {
            requestedKeypad.value = true
        }
    }

    private fun initProximityWakeLock() {
        try {
            val pm = getSystemService(PowerManager::class.java) ?: return
            if (pm.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) {
                proximityWakeLock = pm.newWakeLock(
                    PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK,
                    "MetroDialer:InCallProximity"
                )
            }
        } catch (_: Throwable) {
            proximityWakeLock = null
        }
    }

    private fun updateProximityWakeLock(state: ActiveCallUiState) {
        val shouldEnable = (state.status == CallStatus.DIALING || state.status == CallStatus.ACTIVE) &&
            !state.isSpeakerOn &&
            !state.isBluetoothOn

        val lock = proximityWakeLock ?: return
        try {
            if (shouldEnable && !lock.isHeld) {
                lock.acquire(30 * 60 * 1000L)
            } else if (!shouldEnable && lock.isHeld) {
                lock.release(PowerManager.RELEASE_FLAG_WAIT_FOR_NO_PROXIMITY)
            }
        } catch (_: Throwable) {
        }
    }

    private fun releaseProximityWakeLock() {
        val lock = proximityWakeLock ?: return
        try {
            if (lock.isHeld) {
                lock.release(PowerManager.RELEASE_FLAG_WAIT_FOR_NO_PROXIMITY)
            }
        } catch (_: Throwable) {
        }
    }

    override fun onPause() {
        releaseProximityWakeLock()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        val settings = DialerRepository(applicationContext).loadSettings()
        MetroRefreshEngine.applyToActivity(this, settings.highRefreshRateEnabled)
        CallManager.activeCall.value?.let { updateProximityWakeLock(it) }
    }

    override fun onDestroy() {
        releaseProximityWakeLock()
        dtmfPlayer.release()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_SHOW_KEYPAD = "extra_show_keypad"
    }
}
