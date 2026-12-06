package com.metrodialer.app.telecom

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.metrodialer.app.MainActivity
import com.metrodialer.app.data.DialerRepository
import com.metrodialer.app.ui.theme.DesignStyle
import com.metrodialer.app.ui.theme.MetroTheme
import com.metrodialer.app.ui.theme.MetroThemeMode
import com.metrodialer.app.util.DtmfTonePlayer

class InCallActivity : ComponentActivity() {

    private lateinit var dtmfPlayer: DtmfTonePlayer
    private var proximityWakeLock: PowerManager.WakeLock? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val repo = DialerRepository(applicationContext)
        val accent = repo.loadAccent()
        val themeMode = repo.loadThemeMode()
        val designStyle = repo.loadDesignStyle()
        val isDark = themeMode == MetroThemeMode.DARK || designStyle == DesignStyle.HARMONY

        enableEdgeToEdge(
            statusBarStyle = if (isDark) {
                SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            } else {
                SystemBarStyle.light(android.graphics.Color.WHITE, android.graphics.Color.WHITE)
            },
            navigationBarStyle = if (isDark) {
                SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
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

            LaunchedEffect(callState) {
                if (callState == null) {
                    releaseProximityWakeLock()
                    finish()
                } else {
                    updateProximityWakeLock(callState!!)
                }
            }

            MetroTheme(accent = accent, themeMode = themeMode, designStyle = designStyle) {
                val active = callState ?: return@MetroTheme
                InCallScreen(
                    callState = active,
                    onAnswer = { CallManager.answer() },
                    onEndCall = { CallManager.rejectOrDisconnect() },
                    onToggleSpeaker = { CallManager.toggleSpeaker() },
                    onToggleMute = { CallManager.toggleMute() },
                    onToggleHold = { CallManager.toggleHold() },
                    onToggleBluetooth = { CallManager.toggleBluetooth() },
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
                // 30-minute safety cap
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
        CallManager.activeCall.value?.let { updateProximityWakeLock(it) }
    }

    override fun onDestroy() {
        releaseProximityWakeLock()
        dtmfPlayer.release()
        super.onDestroy()
    }
}
