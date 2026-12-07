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
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telecom.VideoProfile
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import com.metrodialer.app.data.CallAutoRecordMode
import com.metrodialer.app.data.DialerRepository
import com.metrodialer.app.util.PhoneFormatUtil
import com.metrodialer.app.widget.MetroWidgetUpdater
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

@Immutable
data class SimAccountOption(
    val handle: PhoneAccountHandle,
    val label: String
)

@Immutable
data class ActiveCallUiState(
    val callerName: String?,
    val callerPhotoUri: String? = null,
    val phoneNumber: String,
    val status: CallStatus,
    val connectedAtMillis: Long? = null,
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = false,
    val isBluetoothOn: Boolean = false,
    val isOnHold: Boolean = false,
    val isRecording: Boolean = false,
    val recordingStartedAtMillis: Long? = null,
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
    private var autoRecordAttemptedToken: Long = -1L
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

    fun prepareOutgoingCallUi(
        context: Context,
        rawNumber: String,
        knownName: String? = null,
        knownPhotoUri: String? = null
    ) {
        val formatted = PhoneFormatUtil.formatKoreanPhoneNumber(rawNumber)
        clearJob?.cancel()
        optimisticTimeoutJob?.cancel()
        val token = ++sessionToken

        val optimisticState = ActiveCallUiState(
            callerName = knownName,
            callerPhotoUri = knownPhotoUri,
            phoneNumber = formatted,
            status = CallStatus.DIALING
        )
        _activeCall.value = optimisticState

        if ((knownName == null || knownPhotoUri == null) && rawNumber.isNotBlank()) {
            val appCtx = context.applicationContext
            scope.launch {
                val profile = withContext(Dispatchers.IO) {
                    DialerRepository(appCtx).lookupContactProfileSync(rawNumber)
                }
                if (sessionToken == token && (profile.displayName != null || profile.photoUri != null)) {
                    _activeCall.update {
                        it?.copy(
                            callerName = it.callerName ?: profile.displayName,
                            callerPhotoUri = it.callerPhotoUri ?: profile.photoUri
                        )
                    }
                }
            }
        }

        val intent = Intent(context, InCallActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        }
        try {
            context.startActivity(intent)
        } catch (_: Throwable) {
        }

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
        val sameNumber = rawNumber.isBlank() ||
            (existing != null && PhoneFormatUtil.digitsOnly(existing.phoneNumber) == PhoneFormatUtil.digitsOnly(rawNumber))

        val displayName = call.details?.callerDisplayName?.takeIf { it.isNotBlank() }
            ?: if (sameNumber) existing?.callerName else null
        val photoUri = if (sameNumber) existing?.callerPhotoUri else null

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
            callerPhotoUri = photoUri,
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

        if ((displayName == null || photoUri == null) && rawNumber.isNotBlank()) {
            val appCtx = context.applicationContext
            scope.launch {
                val profile = withContext(Dispatchers.IO) {
                    DialerRepository(appCtx).lookupContactProfileSync(rawNumber)
                }
                if (sessionToken == token && (profile.displayName != null || profile.photoUri != null)) {
                    var updated: ActiveCallUiState? = null
                    _activeCall.update { prev ->
                        prev?.copy(
                            callerName = prev.callerName ?: profile.displayName,
                            callerPhotoUri = prev.callerPhotoUri ?: profile.photoUri
                        ).also { updated = it }
                    }
                    CallNotificationManager.update(appCtx, updated)
                }
            }
        }
    }

    fun onCallRemoved(call: Call) {
        if (currentCall == call) {
            val prevStatus = _activeCall.value?.status
            stopRecordingIfActive()
            call.unregisterCallback(callCallback)
            currentCall = null
            val token = sessionToken
            _activeCall.update {
                it?.copy(
                    status = CallStatus.DISCONNECTED,
                    isRecording = false,
                    recordingStartedAtMillis = null,
                    pendingSimOptions = emptyList()
                )
            }
            inCallService?.let { svc ->
                CallNotificationManager.cancel(svc.applicationContext)
                if (prevStatus == CallStatus.ACTIVE || prevStatus == CallStatus.HOLDING) {
                    vibrateShortIfEnabled(svc.applicationContext, 45L)
                }
                MetroWidgetUpdater.refreshAllWidgetsAsync(svc.applicationContext)
            }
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

        val prevStatus = _activeCall.value?.status
        if (ctx != null && prevStatus == CallStatus.DIALING && status == CallStatus.ACTIVE) {
            // Short tactile pulse when the remote party answers an outgoing call
            vibrateShortIfEnabled(ctx, 60L)
        }

        var latest: ActiveCallUiState? = null
        _activeCall.update { prev ->
            val connectedAt = when {
                status == CallStatus.ACTIVE && prev?.connectedAtMillis == null -> System.currentTimeMillis()
                else -> prev?.connectedAtMillis
            }
            ActiveCallUiState(
                callerName = displayName ?: prev?.callerName,
                callerPhotoUri = prev?.callerPhotoUri,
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
                isRecording = prev?.isRecording ?: false,
                recordingStartedAtMillis = prev?.recordingStartedAtMillis,
                dtmfSent = prev?.dtmfSent.orEmpty(),
                pendingSimOptions = simOptions
            ).also { latest = it }
        }
        ctx?.let { appCtx ->
            CallNotificationManager.update(appCtx, latest)
            if (status == CallStatus.DISCONNECTED) {
                stopRecordingIfActive()
            } else if (status == CallStatus.ACTIVE && autoRecordAttemptedToken != sessionToken) {
                autoRecordAttemptedToken = sessionToken
                maybeStartAutoRecording(appCtx, latest)
            }
        }
    }

    private fun maybeStartAutoRecording(context: Context, state: ActiveCallUiState?) {
        if (state == null || state.isRecording) return
        val settings = DialerRepository(context).loadSettings()
        val shouldRecord = when (settings.autoRecordMode) {
            CallAutoRecordMode.MANUAL -> false
            CallAutoRecordMode.ALL -> true
            CallAutoRecordMode.UNKNOWN_ONLY -> state.callerName == null
        }
        if (shouldRecord && CallRecorderEngine.hasRecordPermission(context)) {
            startRecordingInternal(context, state, settings.recordAudioSource, settings.recordAgcBoostEnabled)
        }
    }

    fun toggleRecording(context: Context): Boolean {
        val state = _activeCall.value ?: return false
        if (state.isRecording || CallRecorderEngine.isRecording) {
            stopRecordingIfActive()
            return true
        }
        val appCtx = context.applicationContext
        if (!CallRecorderEngine.hasRecordPermission(appCtx)) return false
        val settings = DialerRepository(appCtx).loadSettings()
        return startRecordingInternal(appCtx, state, settings.recordAudioSource, settings.recordAgcBoostEnabled)
    }

    private fun startRecordingInternal(
        context: Context,
        state: ActiveCallUiState,
        source: com.metrodialer.app.data.CallRecordAudioSource,
        agcEnabled: Boolean
    ): Boolean {
        val started = CallRecorderEngine.startRecording(
            context = context,
            phoneNumber = state.phoneNumber,
            callerName = state.callerName,
            audioSource = source,
            agcEnabled = agcEnabled,
            onStoppedUnexpectedly = {
                _activeCall.update { prev ->
                    prev?.copy(isRecording = false, recordingStartedAtMillis = null)
                }
            }
        )
        if (started) {
            val now = System.currentTimeMillis()
            _activeCall.update { prev ->
                prev?.copy(isRecording = true, recordingStartedAtMillis = now)
            }
        }
        return started
    }

    fun stopRecordingIfActive() {
        if (CallRecorderEngine.isRecording) {
            CallRecorderEngine.stopRecording()
        }
        _activeCall.update { prev ->
            if (prev != null && (prev.isRecording || prev.recordingStartedAtMillis != null)) {
                prev.copy(isRecording = false, recordingStartedAtMillis = null)
            } else {
                prev
            }
        }
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    private fun vibrateShortIfEnabled(context: Context, durationMs: Long) {
        try {
            if (!DialerRepository(context).loadSettings().vibrateOnConnect) return
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                context.getSystemService(Vibrator::class.java)
            }
            if (vibrator == null || !vibrator.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                vibrator.vibrate(durationMs)
            }
        } catch (_: Throwable) {
        }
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

    /**
     * Rejects an incoming call with a quick SMS preset message and opens the user's SMS app
     * pre-populated with the reply (works reliably across Korean VoLTE carriers without SEND_SMS).
     */
    fun rejectWithQuickReply(context: Context, message: String) {
        val number = _activeCall.value?.phoneNumber.orEmpty()
        val call = currentCall
        if (call != null) {
            try {
                call.reject(true, message)
            } catch (_: Throwable) {
                call.reject(false, null)
            }
        } else {
            optimisticTimeoutJob?.cancel()
            _activeCall.value = null
        }

        val cleanNum = PhoneFormatUtil.stripToDialable(number)
        if (cleanNum.isNotEmpty()) {
            try {
                val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$cleanNum")).apply {
                    putExtra("sms_body", message)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(smsIntent)
            } catch (_: Throwable) {
            }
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

    @SuppressLint("MissingPermission")
    fun placeRealCall(
        context: Context,
        rawNumber: String,
        knownName: String? = null,
        knownPhotoUri: String? = null
    ): CallPlacementResult {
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
                prepareOutgoingCallUi(context, dialable, knownName, knownPhotoUri)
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
