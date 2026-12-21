package dev.glisscall.phone

import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.CallEndpoint
import android.telecom.InCallService
import dev.glisscall.CallActivity

class GlisscallInCallService : InCallService() {
    private var proximityLock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        CallController.attachService(this)
        CallNotifications.ensureChannels(this)
    }

    override fun onDestroy() {
        releaseProximityLock()
        CallNotifications.cancel(this)
        CallController.detachService(this)
        super.onDestroy()
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        CallController.onCallAdded(call)
        startActivity(
            Intent(this, CallActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
        )
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)
        CallController.onCallRemoved(call)
    }

    override fun onCallEndpointChanged(callEndpoint: CallEndpoint) {
        super.onCallEndpointChanged(callEndpoint)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            CallController.onEndpointChanged(callEndpoint)
        }
    }

    override fun onAvailableCallEndpointsChanged(availableEndpoints: List<CallEndpoint>) {
        super.onAvailableCallEndpointsChanged(availableEndpoints)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            CallController.onAvailableEndpointsChanged(availableEndpoints)
        }
    }

    override fun onMuteStateChanged(isMuted: Boolean) {
        super.onMuteStateChanged(isMuted)
        CallController.onMuteStateChanged(isMuted)
    }

    @Deprecated("Deprecated in Java")
    @Suppress("DEPRECATION")
    override fun onCallAudioStateChanged(audioState: CallAudioState) {
        super.onCallAudioStateChanged(audioState)
        CallController.onLegacyAudioStateChanged(audioState)
    }

    internal fun updateNotifications(snapshot: CallsSnapshot) {
        CallNotifications.updateForCalls(this, snapshot)
    }

    internal fun updateProximityLock(snapshot: CallsSnapshot) {
        val primary = snapshot.primaryCall
        val shouldHoldProximity = primary != null &&
            (primary.phase == CallPhase.Active || primary.phase == CallPhase.Dialing || primary.phase == CallPhase.Connecting) &&
            snapshot.audio.currentRoute == AudioRoute.Earpiece
        if (shouldHoldProximity) acquireProximityLock() else releaseProximityLock()
    }

    private fun acquireProximityLock() {
        val power = getSystemService(PowerManager::class.java) ?: return
        if (!power.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) return
        val lock = proximityLock ?: power.newWakeLock(
            PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK,
            "glisscall:proximity",
        ).also { proximityLock = it }
        if (!lock.isHeld) {
            runCatching { lock.acquire(4 * 60 * 60 * 1000L) }
        }
    }

    private fun releaseProximityLock() {
        val lock = proximityLock ?: return
        if (lock.isHeld) {
            runCatching { lock.release() }
        }
    }
}
