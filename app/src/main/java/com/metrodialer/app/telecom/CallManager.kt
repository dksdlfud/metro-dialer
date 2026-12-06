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
import android.provider.Settings
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telecom.VideoProfile
import androidx.core.content.ContextCompat
import com.metrodialer.app.data.DialerRepository
import com.metrodialer.app.util.PhoneFormatUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class CallStatus {
    RINGING,
    DIALING,
    ACTIVE,
    HOLDING,
    DISCONNECTING,
    DISCONNECTED
}

data class SimAccountOption(
    val handle: PhoneAccountHandle,
    val label: String
)

data class ActiveCallUiState(
    val callerName: String?,
    val phoneNumber: String,
    val status: CallStatus,
    val connectedAtMillis: Long? = null,
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = false,
    val isBluetoothOn: Boolean = false,
    val isOnHold: Boolean = false,
    val dtmfSent: String = "",
    val pendingSimOptions: List<SimAccountOption> = emptyList()
)

enum class CallPlacementResult {
    PLACED_AS_DEFAULT_DIALER,
    PLACED_VIA_SYSTEM,
    NEED_CALL_PERMISSION,
    FAILED
}

object CallManager {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var inCallService: InCallService? = null
    private var currentCall: Call? = null
    private var sessionToken: Long = 0L
    private var optimisticTimeoutJob: Job? = null
    private var clearJob: Job? = null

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

    /**
     * Sets an immediate optimistic DIALING state and launches InCallActivity from foreground
     * MainActivity before Telecom binds InCallService. Prevents Android 14+/OEM BAL blocks on
     * outgoing calls and gives instant visual feedback.
     */
    fun prepareOutgoingCallUi(context: Context, rawNumber: String, knownName: String? = null) {
        val formatted = PhoneFormatUtil.formatKoreanPhoneNumber(rawNumber)
        clearJob?.cancel()
        optimisticTimeoutJob?.cancel()
        val token = ++sessionToken

        val optimisticState = ActiveCallUiState(
            callerName = knownName,
            phoneNumber = formatted,
            status = CallStatus.DIALING
        )
        _activeCall.value = optimisticState

        // Resolve contact name asynchronously while dialing
        if (knownName == null && rawNumber.isNotBlank()) {
            val appCtx = context.applicationContext
            scope.launch {
                val resolved = withContext(Dispatchers.IO) {
                    DialerRepository(appCtx).lookupContactNameSync(rawNumber)
                }
                if (resolved != null && sessionToken == token) {
                    _activeCall.update { it?.copy(callerName = it.callerName ?: resolved) }
                }
            }
        }

        // Launch InCallActivity from foreground context so BAL never blocks it
        val intent = Intent(context, InCallActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        }
        try {
            context.startActivity(intent)
        } catch (_: Throwable) {
        }

        // Safety watchdog: if Telecom never delivers onCallAdded within 5s, clear optimistic state
        optimisticTimeoutJob = scope.launch {
            delay(5000L)
            if (currentCall == null && sessionToken == token) {
                _activeCall.value = null
            }
        }
    }

    fun onCallAdded(context: Context, call: Call) {
        clearJob?.cancel()
        optimisticTimeoutJob?.cancel()
        val token = ++sessionToken

        currentCall?.unregisterCallback(callCallback)
        currentCall = call
        call.registerCallback(callCallback)

        val rawNumber = call.details?.handle?.schemeSpecificPart.orEmpty()
        val existing = _activeCall.value
        val displayName = call.details?.callerDisplayName?.takeIf { it.isNotBlank() }
            ?: existing?.callerName?.takeIf {
                rawNumber.isBlank() ||
                    PhoneFormatUtil.digitsOnly(existing.phoneNumber) == PhoneFormatUtil.digitsOnly(rawNumber)
            }

        val stateInt = getCallState(call)
        val status = mapState(stateInt)
        val simOptions = resolveSimOptionsIfNeeded(context, call, stateInt)

        val formattedNumber = if (rawNumber.isNotEmpty()) {
            PhoneFormatUtil.formatKoreanPhoneNumber(rawNumber)
        } else {
            existing?.phoneNumber.orEmpty()
        }

        val newState = ActiveCallUiState(
            callerName = displayName,
            phoneNumber = formattedNumber,
            status = status,
            connectedAtMillis = if (status == CallStatus.ACTIVE) System.currentTimeMillis() else null,
            isMuted = existing?.isMuted ?: false,
            isSpeakerOn = existing?.isSpeakerOn ?: false,
            isBluetoothOn = existing?.isBluetoothOn ?: false,
            isOnHold = status == CallStatus.HOLDING,
            pendingSimOptions = simOptions
        )
        _activeCall.value = newState
        CallNotificationManager.update(context.applicationContext, newState)

        // Resolve contact name asynchronously so onCallAdded never blocks UI launch
        if (displayName == null && rawNumber.isNotBlank()) {
            val appCtx = context.applicationContext
            scope.launch {
                val resolved = withContext(Dispatchers.IO) {
                    DialerRepository(appCtx).lookupContactNameSync(rawNumber)
                }
                if (resolved != null && sessionToken == token) {
                    var updated: ActiveCallUiState? = null
                    _activeCall.update { prev ->
                        prev?.copy(callerName = prev.callerName ?: resolved).also { updated = it }
                    }
                    CallNotificationManager.update(appCtx, updated)
                }
            }
        }
    }

    fun onCallRemoved(call: Call) {
        if (currentCall == call) {
            call.unregisterCallback(callCallback)
            currentCall = null
            val token = sessionToken
            _activeCall.update { it?.copy(status = CallStatus.DISCONNECTED, pendingSimOptions = emptyList()) }
            inCallService?.let { CallNotificationManager.cancel(it.applicationContext) }
            clearJob?.cancel()
            clearJob = scope.launch {
                delay(650L)
                if (currentCall == null && sessionToken == token) {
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
        val stateInt = getCallState(call)
        val status = mapState(stateInt)
        val rawNumber = call.details?.handle?.schemeSpecificPart.orEmpty()
        val displayName = call.details?.callerDisplayName?.takeIf { it.isNotBlank() }
        val ctx = inCallService?.applicationContext
        val simOptions = if (ctx != null) resolveSimOptionsIfNeeded(ctx, call, stateInt) else emptyList()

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
                dtmfSent = prev?.dtmfSent.orEmpty(),
                pendingSimOptions = simOptions
            ).also { latest = it }
        }
        ctx?.let { CallNotificationManager.update(it, latest) }
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    private fun resolveSimOptionsIfNeeded(
        context: Context,
        call: Call,
        stateInt: Int
    ): List<SimAccountOption> {
        if (stateInt != Call.STATE_SELECT_PHONE_ACCOUNT) return emptyList()
        val telecom = context.getSystemService(TelecomManager::class.java) ?: return emptyList()
        val handles: List<PhoneAccountHandle> = try {
            val fromExtras = call.details?.intentExtras?.getParcelableArrayList<PhoneAccountHandle>(
                Call.AVAILABLE_PHONE_ACCOUNTS
            )
            if (!fromExtras.isNullOrEmpty()) fromExtras else telecom.callCapablePhoneAccounts
        } catch (_: Throwable) {
            emptyList()
        }
        if (handles.size == 1) {
            call.phoneAccountSelected(handles.first(), false)
            return emptyList()
        }
        return handles.mapIndexed { idx, handle ->
            val label = try {
                telecom.getPhoneAccount(handle)?.label?.toString()?.takeIf { it.isNotBlank() }
            } catch (_: Throwable) {
                null
            } ?: "SIM ${idx + 1}"
            SimAccountOption(handle = handle, label = label)
        }
    }

    fun selectPhoneAccount(handle: PhoneAccountHandle) {
        val call = currentCall ?: return
        call.phoneAccountSelected(handle, false)
        _activeCall.update { it?.copy(pendingSimOptions = emptyList()) }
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
        val call = currentCall
        if (call == null) {
            // Canceling an optimistic dialing UI before Telecom bound
            optimisticTimeoutJob?.cancel()
            _activeCall.value = null
            return
        }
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
     * Places a phone call via Android TelecomManager.
     * - If CALL_PHONE permission is missing, returns NEED_CALL_PERMISSION so UI requests it
     *   (avoiding an ACTION_DIAL loop back into our own MainActivity when we are the default dialer).
     * - When we ARE the default dialer, prepares and opens InCallActivity from foreground first
     *   so Android 14+/OEM BAL never suppresses our own In-Call UI.
     */
    @SuppressLint("MissingPermission")
    fun placeRealCall(context: Context, rawNumber: String, knownName: String? = null): CallPlacementResult {
        val dialable = PhoneFormatUtil.stripToDialable(rawNumber)
        if (dialable.isEmpty()) return CallPlacementResult.FAILED

        val hasCallPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasCallPerm) {
            return CallPlacementResult.NEED_CALL_PERMISSION
        }

        val uri = Uri.fromParts("tel", dialable, null)
        val defaultDialer = isDefaultDialer(context)

        return try {
            val telecom = context.getSystemService(TelecomManager::class.java)
            if (defaultDialer) {
                prepareOutgoingCallUi(context, dialable, knownName)
            }
            if (telecom != null) {
                telecom.placeCall(uri, Bundle())
                if (defaultDialer) CallPlacementResult.PLACED_AS_DEFAULT_DIALER
                else CallPlacementResult.PLACED_VIA_SYSTEM
            } else {
                val callIntent = Intent(Intent.ACTION_CALL, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(callIntent)
                if (defaultDialer) CallPlacementResult.PLACED_AS_DEFAULT_DIALER
                else CallPlacementResult.PLACED_VIA_SYSTEM
            }
        } catch (_: Throwable) {
            if (defaultDialer) {
                optimisticTimeoutJob?.cancel()
                if (currentCall == null) _activeCall.value = null
            }
            try {
                val callIntent = Intent(Intent.ACTION_CALL, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(callIntent)
                CallPlacementResult.PLACED_VIA_SYSTEM
            } catch (_: Throwable) {
                CallPlacementResult.FAILED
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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_DIALER)) {
                return roleManager.createRequestRoleIntent(RoleManager.ROLE_DIALER)
            }
        }
        val legacy = Intent(TelecomManager.ACTION_CHANGE_DEFAULT_DIALER).apply {
            putExtra(TelecomManager.EXTRA_CHANGE_DEFAULT_DIALER_PACKAGE_NAME, context.packageName)
        }
        return if (legacy.resolveActivity(context.packageManager) != null) {
            legacy
        } else {
            Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
        }
    }
}
