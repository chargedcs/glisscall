package dev.glisscall

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import dev.gliss.ui.AppearancePreferences
import dev.gliss.ui.GlissTheme
import dev.gliss.ui.rememberContactNames
import dev.glisscall.phone.CallController
import dev.glisscall.phone.CallPhase
import dev.glisscall.phone.PhonePreferences
import dev.glisscall.ui.CallerScreen
import kotlinx.coroutines.delay

class CallActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        setRecentsScreenshotEnabled(false)

        val appearancePrefs = AppearancePreferences(this)
        val phonePrefs = PhonePreferences(this)

        setContent {
            val wallpaperAccent = remember { appearancePrefs.isWallpaperAccentEnabled() }
            val glassAppearance = remember { appearancePrefs.glassAppearance() }
            val dialpadTones = remember { phonePrefs.dialpadTones() }
            val keypadHaptics = remember { phonePrefs.keypadHaptics() }
            val snapshot by CallController.snapshot.collectAsState()
            val primary = snapshot.primaryCall

            val canReadContacts = remember {
                checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
            }
            val contactNames = rememberContactNames(canReadContacts, contentResolver)
            val callerPhoto by produceState<Bitmap?>(null, primary?.number, contactNames) {
                value = primary?.number?.let { contactNames?.photo(it) }
            }

            LaunchedEffect(primary?.id, primary?.phase) {
                if (primary == null) {
                    finish()
                } else if (primary.phase == CallPhase.Disconnected) {
                    delay(1000L)
                    if (CallController.snapshot.value.primaryCall == null ||
                        CallController.snapshot.value.primaryCall?.phase == CallPhase.Disconnected
                    ) {
                        finish()
                    }
                }
            }

            GlissTheme(wallpaperAccent, glassAppearance) {
                CallerScreen(
                    snapshot = snapshot,
                    callerPhoto = callerPhoto,
                    playTones = dialpadTones,
                    enableHaptics = keypadHaptics,
                    onAnswer = CallController::answer,
                    onDecline = CallController::reject,
                    onHangup = CallController::disconnect,
                    onToggleMute = CallController::toggleMute,
                    onToggleHold = CallController::setHold,
                    onToggleSpeaker = CallController::toggleSpeaker,
                    onSelectAudioRoute = CallController::selectAudioRoute,
                    onSwapCalls = CallController::swapCalls,
                    onMergeCalls = CallController::mergeCalls,
                    onDtmf = CallController::playDtmf,
                    onSilenceRinger = { CallController.silenceRinger(this) },
                    onAddCall = {
                        startActivity(
                            Intent(this, MainActivity::class.java).apply {
                                action = Intent.ACTION_DIAL
                                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
                            },
                        )
                    },
                    onOpenContacts = {
                        startActivity(
                            Intent(this, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
                            },
                        )
                    },
                )
            }
        }
    }
}
