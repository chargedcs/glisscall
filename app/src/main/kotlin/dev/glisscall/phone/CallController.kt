package dev.glisscall.phone

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.CallEndpoint
import android.telecom.DisconnectCause
import android.telecom.InCallService
import android.telecom.TelecomManager
import android.telecom.VideoProfile
import dev.glisscall.BuildConfig
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal object CallController {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val callsById = ConcurrentHashMap<String, Call>()
    private val callbacksById = ConcurrentHashMap<String, Call.Callback>()
    private val idsByCall = ConcurrentHashMap<Call, String>()
    private val endpointsById = ConcurrentHashMap<String, CallEndpoint>()
    private var service: GlisscallInCallService? = null
    private var demoCleanupJob: Job? = null
    private var demoConnectJob: Job? = null

    private val _snapshot = MutableStateFlow(CallsSnapshot())
    val snapshot: StateFlow<CallsSnapshot> = _snapshot.asStateFlow()

    fun attachService(inCallService: GlisscallInCallService) {
        service = inCallService
    }

    fun detachService(inCallService: GlisscallInCallService) {
        if (service === inCallService) {
            service = null
            callsById.forEach { (id, call) ->
                callbacksById.remove(id)?.let(call::unregisterCallback)
            }
            callsById.clear()
            idsByCall.clear()
            endpointsById.clear()
            if (!_snapshot.value.isDemo) {
                _snapshot.value = CallsSnapshot()
            }
        }
    }

    fun onCallAdded(call: Call) {
        if (_snapshot.value.isDemo) return
        val id = UUID.randomUUID().toString()
        val callback = object : Call.Callback() {
            override fun onStateChanged(call: Call, state: Int) {
                refreshFromPlatform()
            }

            override fun onDetailsChanged(call: Call, details: Call.Details) {
                refreshFromPlatform()
            }

            override fun onConferenceableCallsChanged(call: Call, conferenceableCalls: MutableList<Call>) {
                refreshFromPlatform()
            }
        }
        callsById[id] = call
        idsByCall[call] = id
        callbacksById[id] = callback
        call.registerCallback(callback)
        refreshFromPlatform()
    }

    fun onCallRemoved(call: Call) {
        val id = idsByCall.remove(call) ?: return
        callsById.remove(id)
        callbacksById.remove(id)?.let(call::unregisterCallback)
        refreshFromPlatform()
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    fun onEndpointChanged(endpoint: CallEndpoint) {
        if (_snapshot.value.isDemo) return
        val current = _snapshot.value.audio
        val option = endpoint.toOption()
        endpointsById[option.id] = endpoint
        _snapshot.value = _snapshot.value.copy(
            audio = current.copy(
                currentRoute = option.route,
                currentLabel = option.label,
            ),
        )
        service?.updateProximityLock(_snapshot.value)
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    fun onAvailableEndpointsChanged(endpoints: List<CallEndpoint>) {
        if (_snapshot.value.isDemo) return
        endpointsById.clear()
        val options = endpoints.map { endpoint ->
            val option = endpoint.toOption()
            endpointsById[option.id] = endpoint
            option
        }
        val current = _snapshot.value.audio
        _snapshot.value = _snapshot.value.copy(
            audio = current.copy(availableRoutes = options.ifEmpty { current.availableRoutes }),
        )
    }

    fun onMuteStateChanged(isMuted: Boolean) {
        if (_snapshot.value.isDemo) return
        _snapshot.value = _snapshot.value.copy(audio = _snapshot.value.audio.copy(muted = isMuted))
    }

    @Suppress("DEPRECATION")
    fun onLegacyAudioStateChanged(audioState: CallAudioState) {
        if (_snapshot.value.isDemo) return
        val route = maskToRoute(audioState.route)
        val routes = buildList {
            if ((audioState.supportedRouteMask and CallAudioState.ROUTE_EARPIECE) != 0) {
                add(AudioRouteOption("earpiece", AudioRoute.Earpiece, "Earpiece"))
            }
            if ((audioState.supportedRouteMask and CallAudioState.ROUTE_WIRED_HEADSET) != 0) {
                add(AudioRouteOption("wired", AudioRoute.WiredHeadset, "Headset"))
            }
            if ((audioState.supportedRouteMask and CallAudioState.ROUTE_BLUETOOTH) != 0) {
                add(AudioRouteOption("bluetooth", AudioRoute.Bluetooth, "Bluetooth"))
            }
            if ((audioState.supportedRouteMask and CallAudioState.ROUTE_SPEAKER) != 0) {
                add(AudioRouteOption("speaker", AudioRoute.Speaker, "Speaker"))
            }
        }
        _snapshot.value = _snapshot.value.copy(
            audio = AudioState(
                muted = audioState.isMuted,
                currentRoute = route,
                currentLabel = routeLabel(route),
                availableRoutes = routes.ifEmpty { AudioState().availableRoutes },
            ),
        )
        service?.updateProximityLock(_snapshot.value)
    }

    fun answer(callId: String) {
        if (_snapshot.value.isDemo) {
            demoConnectJob?.cancel()
            updateDemoCall(callId) {
                it.copy(phase = CallPhase.Active, connectTimeMillis = System.currentTimeMillis())
            }
            return
        }
        callsById[callId]?.answer(VideoProfile.STATE_AUDIO_ONLY)
    }

    fun reject(callId: String, smsReply: String? = null) {
        if (_snapshot.value.isDemo) {
            endDemoCall(callId, if (smsReply != null) "Sent message" else "Declined")
            return
        }
        if (smsReply != null) callsById[callId]?.reject(true, smsReply)
        else callsById[callId]?.reject(false, null)
    }

    fun disconnect(callId: String) {
        if (_snapshot.value.isDemo) {
            endDemoCall(callId, "Call ended")
            return
        }
        callsById[callId]?.disconnect()
    }

    fun setHold(callId: String, hold: Boolean) {
        if (_snapshot.value.isDemo) {
            updateDemoCall(callId) { it.copy(phase = if (hold) CallPhase.Holding else CallPhase.Active) }
            return
        }
        val call = callsById[callId] ?: return
        if (hold) call.hold() else call.unhold()
    }

    fun swapCalls() {
        val snap = _snapshot.value
        val active = snap.primaryCall ?: return
        val secondary = snap.secondaryCall ?: return
        if (snap.isDemo) {
            _snapshot.value = snap.copy(
                calls = snap.calls.map { call ->
                    when (call.id) {
                        active.id -> call.copy(phase = CallPhase.Holding)
                        secondary.id -> call.copy(phase = CallPhase.Active)
                        else -> call
                    }
                },
            )
            return
        }
        callsById[active.id]?.hold()
        callsById[secondary.id]?.unhold()
    }

    fun mergeCalls() {
        val snap = _snapshot.value
        if (snap.isDemo) {
            val active = snap.primaryCall ?: return
            val secondary = snap.secondaryCall ?: return
            val merged = active.copy(
                callerName = "Conference call",
                number = "${active.callerName ?: active.number} & ${secondary.callerName ?: secondary.number}",
                isConference = true,
                phase = CallPhase.Active,
            )
            _snapshot.value = snap.copy(calls = listOf(merged))
            return
        }
        val active = snap.primaryCall ?: return
        val secondary = snap.secondaryCall ?: return
        val activeCall = callsById[active.id] ?: return
        val secondaryCall = callsById[secondary.id] ?: return
        activeCall.conference(secondaryCall)
    }

    fun toggleMute() {
        val current = _snapshot.value.audio
        val next = !current.muted
        if (_snapshot.value.isDemo) {
            _snapshot.value = _snapshot.value.copy(audio = current.copy(muted = next))
            return
        }
        service?.setMuted(next)
        _snapshot.value = _snapshot.value.copy(audio = current.copy(muted = next))
    }

    fun selectAudioRoute(optionId: String) {
        val current = _snapshot.value.audio
        val option = current.availableRoutes.firstOrNull { it.id == optionId } ?: return
        if (_snapshot.value.isDemo) {
            _snapshot.value = _snapshot.value.copy(
                audio = current.copy(currentRoute = option.route, currentLabel = option.label),
            )
            return
        }
        val inCall = service ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val endpoint = endpointsById[optionId]
            if (endpoint != null) {
                inCall.requestCallEndpointChange(endpoint, inCall.mainExecutor) { }
            }
        } else {
            @Suppress("DEPRECATION")
            inCall.setAudioRoute(routeToMask(option.route))
        }
    }

    fun toggleSpeaker() {
        val current = _snapshot.value.audio
        val target = if (current.currentRoute == AudioRoute.Speaker) AudioRoute.Earpiece else AudioRoute.Speaker
        val option = current.availableRoutes.firstOrNull { it.route == target }
            ?: current.availableRoutes.firstOrNull()
            ?: return
        selectAudioRoute(option.id)
    }

    fun playDtmf(callId: String, digit: Char) {
        if (_snapshot.value.isDemo) return
        callsById[callId]?.playDtmfTone(digit)
    }

    fun stopDtmf(callId: String) {
        if (_snapshot.value.isDemo) return
        callsById[callId]?.stopDtmfTone()
    }

    @SuppressLint("MissingPermission")
    fun silenceRinger(context: Context) {
        if (_snapshot.value.isDemo || !context.isDefaultDialer()) return
        val telecom = context.getSystemService(TelecomManager::class.java) ?: return
        runCatching { telecom.silenceRinger() }
    }

    fun startDemoCall(number: String, callerName: String?, autoConnectMs: Long = 1600L) {
        if (!BuildConfig.DEMO_ALLOWED) return
        demoCleanupJob?.cancel()
        demoConnectJob?.cancel()
        val id = "demo-${System.currentTimeMillis()}"
        val call = ActiveCallState(
            id = id,
            number = number,
            callerName = callerName,
            phase = if (autoConnectMs <= 0L) CallPhase.Active else CallPhase.Dialing,
            connectTimeMillis = if (autoConnectMs <= 0L) System.currentTimeMillis() else 0L,
            capabilities = CallCapabilities(canHold = true, canSwap = false, canMerge = false, canMute = true),
        )
        _snapshot.value = CallsSnapshot(
            calls = listOf(call),
            audio = AudioState(
                availableRoutes = listOf(
                    AudioRouteOption("earpiece", AudioRoute.Earpiece, "Earpiece"),
                    AudioRouteOption("speaker", AudioRoute.Speaker, "Speaker"),
                    AudioRouteOption("bluetooth", AudioRoute.Bluetooth, "Bluetooth"),
                ),
            ),
            isDemo = true,
        )
        if (autoConnectMs > 0L) {
            demoConnectJob = scope.launch {
                delay(autoConnectMs)
                updateDemoCall(id) {
                    if (it.phase == CallPhase.Dialing) {
                        it.copy(phase = CallPhase.Active, connectTimeMillis = System.currentTimeMillis())
                    } else it
                }
            }
        }
    }

    fun startDemoIncomingCall(number: String, callerName: String?) {
        if (!BuildConfig.DEMO_ALLOWED) return
        demoCleanupJob?.cancel()
        demoConnectJob?.cancel()
        val id = "demo-in-${System.currentTimeMillis()}"
        _snapshot.value = CallsSnapshot(
            calls = listOf(
                ActiveCallState(
                    id = id,
                    number = number,
                    callerName = callerName,
                    phase = CallPhase.Ringing,
                    capabilities = CallCapabilities(canHold = true, canMute = true, canRespondSms = true),
                ),
            ),
            audio = AudioState(
                availableRoutes = listOf(
                    AudioRouteOption("earpiece", AudioRoute.Earpiece, "Earpiece"),
                    AudioRouteOption("speaker", AudioRoute.Speaker, "Speaker"),
                    AudioRouteOption("bluetooth", AudioRoute.Bluetooth, "Bluetooth"),
                ),
            ),
            isDemo = true,
        )
    }

    fun clearDemo() {
        demoCleanupJob?.cancel()
        demoConnectJob?.cancel()
        if (_snapshot.value.isDemo) {
            _snapshot.value = CallsSnapshot()
        }
    }

    private fun updateDemoCall(callId: String, transform: (ActiveCallState) -> ActiveCallState) {
        val current = _snapshot.value
        _snapshot.value = current.copy(
            calls = current.calls.map { if (it.id == callId) transform(it) else it },
        )
    }

    private fun endDemoCall(callId: String, reason: String) {
        demoConnectJob?.cancel()
        updateDemoCall(callId) { it.copy(phase = CallPhase.Disconnected, disconnectReason = reason) }
        demoCleanupJob?.cancel()
        demoCleanupJob = scope.launch {
            delay(950)
            val remaining = _snapshot.value.calls.filterNot { it.id == callId }
            _snapshot.value = if (remaining.isEmpty()) CallsSnapshot()
            else _snapshot.value.copy(calls = remaining)
        }
    }

    private fun refreshFromPlatform() {
        val mapped = callsById.entries.map { (id, call) ->
            val details = call.details
            val number = details?.handle?.schemeSpecificPart.orEmpty()
            val callerName = details?.callerDisplayName?.takeIf(String::isNotBlank)
                ?: details?.contactDisplayName?.takeIf(String::isNotBlank)
            val isConference = details?.hasProperty(Call.Details.PROPERTY_CONFERENCE) == true
            val disconnectReason = details?.disconnectCause?.let(::formatDisconnectCause)
            @Suppress("DEPRECATION")
            val rawState = details?.state ?: call.state
            ActiveCallState(
                id = id,
                number = if (number.isBlank()) "Unknown caller" else formatNumberForDisplay(number),
                callerName = callerName,
                phase = mapCallState(rawState),
                connectTimeMillis = details?.connectTimeMillis ?: 0L,
                capabilities = CallCapabilities.from(details),
                disconnectReason = disconnectReason,
                isConference = isConference,
            )
        }.sortedBy { call ->
            when (call.phase) {
                CallPhase.Ringing -> 0
                CallPhase.Active -> 1
                CallPhase.Dialing, CallPhase.Connecting -> 2
                CallPhase.Holding -> 3
                CallPhase.Disconnecting -> 4
                CallPhase.Disconnected -> 5
            }
        }
        val next = _snapshot.value.copy(calls = mapped, isDemo = false)
        _snapshot.value = next
        service?.updateNotifications(next)
        service?.updateProximityLock(next)
    }

    private fun formatDisconnectCause(cause: DisconnectCause): String? = when (cause.code) {
        DisconnectCause.BUSY -> "Line busy"
        DisconnectCause.REJECTED -> "Declined"
        DisconnectCause.MISSED -> "Missed call"
        DisconnectCause.LOCAL, DisconnectCause.REMOTE -> "Call ended"
        DisconnectCause.CANCELED -> "Cancelled"
        DisconnectCause.ERROR -> cause.label?.toString()?.takeIf(String::isNotBlank) ?: "Call failed"
        else -> null
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun CallEndpoint.toOption(): AudioRouteOption {
        val route = when (endpointType) {
            CallEndpoint.TYPE_SPEAKER -> AudioRoute.Speaker
            CallEndpoint.TYPE_BLUETOOTH -> AudioRoute.Bluetooth
            CallEndpoint.TYPE_WIRED_HEADSET -> AudioRoute.WiredHeadset
            else -> AudioRoute.Earpiece
        }
        val label = endpointName.toString().takeIf(String::isNotBlank) ?: routeLabel(route)
        return AudioRouteOption(identifier.toString(), route, label)
    }

    private fun routeLabel(route: AudioRoute): String = when (route) {
        AudioRoute.Earpiece -> "Earpiece"
        AudioRoute.Speaker -> "Speaker"
        AudioRoute.Bluetooth -> "Bluetooth"
        AudioRoute.WiredHeadset -> "Headset"
    }

    @Suppress("DEPRECATION")
    private fun maskToRoute(mask: Int): AudioRoute = when (mask) {
        CallAudioState.ROUTE_SPEAKER -> AudioRoute.Speaker
        CallAudioState.ROUTE_BLUETOOTH -> AudioRoute.Bluetooth
        CallAudioState.ROUTE_WIRED_HEADSET -> AudioRoute.WiredHeadset
        else -> AudioRoute.Earpiece
    }

    @Suppress("DEPRECATION")
    private fun routeToMask(route: AudioRoute): Int = when (route) {
        AudioRoute.Speaker -> CallAudioState.ROUTE_SPEAKER
        AudioRoute.Bluetooth -> CallAudioState.ROUTE_BLUETOOTH
        AudioRoute.WiredHeadset -> CallAudioState.ROUTE_WIRED_HEADSET
        AudioRoute.Earpiece -> CallAudioState.ROUTE_EARPIECE
    }
}
