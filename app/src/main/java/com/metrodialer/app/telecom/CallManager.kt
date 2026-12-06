package com.metrodialer.app.telecom

import android.Manifest
import android.annotation.SuppressLint
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import android.telecom.TelecomManager
import android.telecom.VideoProfile
import androidx.core.content.ContextCompat
import com.metrodialer.app.util.PhoneFormatUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class CallStatus {
    RINGING,
    DIALING,
    ACTIVE,
    HOLDING,
    DISCONNECTING,
    DISCONNECTED
}

data class ActiveCallUiState(
    val callerName: String?,
    val phoneNumber: String,
    val status: CallStatus,
    val connectedAtMillis: Long? = null,
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = false,
    val isBluetoothOn: Boolean = false,
    val isOnHold: Boolean = false,
    val dtmfSent: String = ""
)

object CallManager {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var inCallService: InCallService? = null
    private var currentCall: Call? = null

    private val _activeCall = MutableStateFlow<ActiveCallUiState?>(null)
    val activeCall: StateFlow<ActiveCallUiState?> = _activeCall.asStateFlow()

    private val callCallback = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) {
            updateFromSystemCall(call)
        }

        override fun onDetailsChanged(call: Call, details: Call.Details) {
            updateFromSystemCall(call)
        }
    }

    fun attachService(service: InCallService) {
        inCallService = service
    }

    fun detachService(service: InCallService) {
        if (inCallService == service) {
            CallNotificationManager.cancel(service.applicationContext)
            inCallService = null
        }
    }

    fun onCallAdded(call: Call, resolvedName: String? = null) {
        currentCall?.unregisterCallback(callCallback)
        currentCall = call
        call.registerCallback(callCallback)

        val rawNumber = call.details?.handle?.schemeSpecificPart.orEmpty()
        val displayName = resolvedName
            ?: call.details?.callerDisplayName?.takeIf { it.isNotBlank() }

        val status = mapState(getCallState(call))
        val newState = ActiveCallUiState(
            callerName = displayName,
            phoneNumber = PhoneFormatUtil.formatKoreanPhoneNumber(rawNumber),
            status = status,
            connectedAtMillis = if (status == CallStatus.ACTIVE) System.currentTimeMillis() else null,
            isOnHold = status == CallStatus.HOLDING
        )
        _activeCall.value = newState
        inCallService?.let { CallNotificationManager.update(it.applicationContext, newState) }
    }

    fun onCallRemoved(call: Call) {
        if (currentCall == call) {
            call.unregisterCallback(callCallback)
            currentCall = null
            _activeCall.update { it?.copy(status = CallStatus.DISCONNECTED) }
            inCallService?.let { CallNotificationManager.cancel(it.applicationContext) }
            scope.launch {
                delay(650)
                if (currentCall == null) {
                    _activeCall.value = null
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    fun onAudioStateChanged(audioState: CallAudioState?) {
        if (audioState == null) return
        _activeCall.update { state ->
            state?.copy(
                isMuted = audioState.isMuted,
                isSpeakerOn = audioState.route == CallAudioState.ROUTE_SPEAKER,
                isBluetoothOn = audioState.route == CallAudioState.ROUTE_BLUETOOTH
            )
        }
    }

    private fun updateFromSystemCall(call: Call) {
        val status = mapState(getCallState(call))
        val rawNumber = call.details?.handle?.schemeSpecificPart.orEmpty()
        val displayName = call.details?.callerDisplayName?.takeIf { it.isNotBlank() }

        var latest: ActiveCallUiState? = null
        _activeCall.update { prev ->
            val connectedAt = when {
                status == CallStatus.ACTIVE && prev?.connectedAtMillis == null -> System.currentTimeMillis()
                else -> prev?.connectedAtMillis
            }
            ActiveCallUiState(
                callerName = displayName ?: prev?.callerName,
                phoneNumber = if (rawNumber.isNotEmpty()) {
                    PhoneFormatUtil.formatKoreanPhoneNumber(rawNumber)
                } else {
                    prev?.phoneNumber.orEmpty()
                },
                status = status,
                connectedAtMillis = connectedAt,
                isMuted = prev?.isMuted ?: false,
                isSpeakerOn = prev?.isSpeakerOn ?: false,
                isBluetoothOn = prev?.isBluetoothOn ?: false,
                isOnHold = status == CallStatus.HOLDING,
                dtmfSent = prev?.dtmfSent.orEmpty()
            ).also { latest = it }
        }
        inCallService?.let { CallNotificationManager.update(it.applicationContext, latest) }
    }

    @Suppress("DEPRECATION")
    private fun getCallState(call: Call): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            call.details.state
        } else {
            call.state
        }
    }

    private fun mapState(state: Int): CallStatus = when (state) {
        Call.STATE_RINGING -> CallStatus.RINGING
        Call.STATE_DIALING, Call.STATE_CONNECTING, Call.STATE_SELECT_PHONE_ACCOUNT -> CallStatus.DIALING
        Call.STATE_ACTIVE -> CallStatus.ACTIVE
        Call.STATE_HOLDING -> CallStatus.HOLDING
        Call.STATE_DISCONNECTING -> CallStatus.DISCONNECTING
        Call.STATE_DISCONNECTED -> CallStatus.DISCONNECTED
        else -> CallStatus.DIALING
    }

    fun answer() {
        currentCall?.answer(VideoProfile.STATE_AUDIO_ONLY)
    }

    fun rejectOrDisconnect() {
        val state = _activeCall.value ?: return
        val call = currentCall ?: return
        if (state.status == CallStatus.RINGING) {
            call.reject(false, null)
        } else {
            call.disconnect()
        }
    }

    fun toggleHold() {
        val state = _activeCall.value ?: return
        val call = currentCall ?: return
        if (state.isOnHold) call.unhold() else call.hold()
    }

    @Suppress("DEPRECATION")
    fun toggleMute() {
        val state = _activeCall.value ?: return
        val next = !state.isMuted
        inCallService?.setMuted(next)
        _activeCall.update { it?.copy(isMuted = next) }
    }

    @Suppress("DEPRECATION")
    fun toggleSpeaker() {
        val state = _activeCall.value ?: return
        val next = !state.isSpeakerOn
        val targetRoute = if (next) CallAudioState.ROUTE_SPEAKER else CallAudioState.ROUTE_EARPIECE
        inCallService?.setAudioRoute(targetRoute)
        _activeCall.update { it?.copy(isSpeakerOn = next, isBluetoothOn = if (next) false else it.isBluetoothOn) }
    }

    @Suppress("DEPRECATION")
    fun toggleBluetooth() {
        val state = _activeCall.value ?: return
        val next = !state.isBluetoothOn
        val targetRoute = if (next) CallAudioState.ROUTE_BLUETOOTH else CallAudioState.ROUTE_EARPIECE
        inCallService?.setAudioRoute(targetRoute)
        _activeCall.update { it?.copy(isBluetoothOn = next, isSpeakerOn = if (next) false else it.isSpeakerOn) }
    }

    fun sendDtmf(digit: Char) {
        val call = currentCall ?: return
        _activeCall.update { it?.copy(dtmfSent = (it.dtmfSent + digit).takeLast(24)) }
        call.playDtmfTone(digit)
        scope.launch {
            delay(120)
            call.stopDtmfTone()
        }
    }

    /**
     * Places a phone call via Android TelecomManager / ACTION_CALL (with ACTION_DIAL fallback).
     */
    @SuppressLint("MissingPermission")
    fun placeRealCall(context: Context, rawNumber: String): Boolean {
        val dialable = PhoneFormatUtil.stripToDialable(rawNumber)
        if (dialable.isEmpty()) return false

        val uri = Uri.fromParts("tel", dialable, null)
        val hasCallPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        return try {
            if (hasCallPerm) {
                val telecom = context.getSystemService(TelecomManager::class.java)
                if (telecom != null) {
                    telecom.placeCall(uri, Bundle())
                    true
                } else {
                    val callIntent = Intent(Intent.ACTION_CALL, uri).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(callIntent)
                    true
                }
            } else {
                val dialIntent = Intent(Intent.ACTION_DIAL, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(dialIntent)
                true
            }
        } catch (_: Throwable) {
            try {
                val fallback = Intent(Intent.ACTION_DIAL, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
                true
            } catch (_: Throwable) {
                false
            }
        }
    }

    fun isDefaultDialer(context: Context): Boolean {
        val telecom = context.getSystemService(TelecomManager::class.java)
        return telecom?.defaultDialerPackage == context.packageName
    }

    @Suppress("DEPRECATION")
    fun createRequestDefaultDialerIntent(context: Context): Intent? {
        if (isDefaultDialer(context)) return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_DIALER)) {
                roleManager.createRequestRoleIntent(RoleManager.ROLE_DIALER)
            } else {
                null
            }
        } else {
            Intent(TelecomManager.ACTION_CHANGE_DEFAULT_DIALER).apply {
                putExtra(TelecomManager.EXTRA_CHANGE_DEFAULT_DIALER_PACKAGE_NAME, context.packageName)
            }
        }
    }
}
