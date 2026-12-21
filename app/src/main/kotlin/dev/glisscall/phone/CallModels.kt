package dev.glisscall.phone

import android.telecom.Call
import android.telecom.Call.Details

internal enum class CallDirection {
    Incoming,
    Outgoing,
    Missed,
    Voicemail,
    Rejected,
    Blocked,
}

internal data class CallRecord(
    val id: Long,
    val number: String,
    val formattedNumber: String,
    val cachedName: String?,
    val direction: CallDirection,
    val timestampMs: Long,
    val durationSec: Long,
    val geocodedLocation: String?,
    val presentation: Int,
    val isRead: Boolean,
)

internal data class RecentCallGroup(
    val id: Long,
    val number: String,
    val displayNumber: String,
    val cachedName: String?,
    val latestDirection: CallDirection,
    val latestTimestampMs: Long,
    val totalCount: Int,
    val unreadMissedCount: Int,
    val records: List<CallRecord>,
)

internal enum class CallPhase {
    Dialing,
    Ringing,
    Connecting,
    Active,
    Holding,
    Disconnecting,
    Disconnected,
}

internal enum class AudioRoute {
    Earpiece,
    Speaker,
    Bluetooth,
    WiredHeadset,
}

internal data class AudioRouteOption(
    val id: String,
    val route: AudioRoute,
    val label: String,
)

internal data class AudioState(
    val muted: Boolean = false,
    val currentRoute: AudioRoute = AudioRoute.Earpiece,
    val currentLabel: String = "Earpiece",
    val availableRoutes: List<AudioRouteOption> = listOf(
        AudioRouteOption("earpiece", AudioRoute.Earpiece, "Earpiece"),
        AudioRouteOption("speaker", AudioRoute.Speaker, "Speaker"),
    ),
)

internal data class CallCapabilities(
    val canHold: Boolean = true,
    val canSwap: Boolean = false,
    val canMerge: Boolean = false,
    val canMute: Boolean = true,
    val canRespondSms: Boolean = true,
) {
    companion object {
        fun from(details: Details?): CallCapabilities {
            val caps = details?.callCapabilities ?: 0
            return CallCapabilities(
                canHold = (caps and Details.CAPABILITY_HOLD) != 0 || (caps and Details.CAPABILITY_SUPPORT_HOLD) != 0,
                canSwap = (caps and Details.CAPABILITY_SWAP_CONFERENCE) != 0,
                canMerge = (caps and Details.CAPABILITY_MERGE_CONFERENCE) != 0,
                canMute = (caps and Details.CAPABILITY_MUTE) != 0,
                canRespondSms = (caps and Details.CAPABILITY_RESPOND_VIA_TEXT) != 0,
            )
        }
    }
}

internal data class ActiveCallState(
    val id: String,
    val number: String,
    val callerName: String?,
    val phase: CallPhase,
    val connectTimeMillis: Long = 0L,
    val capabilities: CallCapabilities = CallCapabilities(),
    val disconnectReason: String? = null,
    val isConference: Boolean = false,
    val isBlockedHint: Boolean = false,
) {
    val canHold: Boolean get() = capabilities.canHold
    val canSwap: Boolean get() = capabilities.canSwap
    val canMerge: Boolean get() = capabilities.canMerge
    val canMute: Boolean get() = capabilities.canMute
}

internal data class CallsSnapshot(
    val calls: List<ActiveCallState> = emptyList(),
    val audio: AudioState = AudioState(),
    val isDemo: Boolean = false,
) {
    val primaryCall: ActiveCallState?
        get() = calls.firstOrNull { it.phase == CallPhase.Ringing }
            ?: calls.firstOrNull { it.phase == CallPhase.Active || it.phase == CallPhase.Dialing || it.phase == CallPhase.Connecting }
            ?: calls.firstOrNull { it.phase == CallPhase.Holding }
            ?: calls.firstOrNull()

    val secondaryCall: ActiveCallState?
        get() {
            val primary = primaryCall ?: return null
            return calls.firstOrNull { it.id != primary.id && it.phase != CallPhase.Disconnected }
        }
}

internal fun mapCallState(state: Int): CallPhase = when (state) {
    Call.STATE_DIALING, Call.STATE_SELECT_PHONE_ACCOUNT -> CallPhase.Dialing
    Call.STATE_RINGING -> CallPhase.Ringing
    Call.STATE_CONNECTING, Call.STATE_PULLING_CALL -> CallPhase.Connecting
    Call.STATE_ACTIVE -> CallPhase.Active
    Call.STATE_HOLDING -> CallPhase.Holding
    Call.STATE_DISCONNECTING -> CallPhase.Disconnecting
    else -> CallPhase.Disconnected
}
