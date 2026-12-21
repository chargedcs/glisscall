package dev.glisscall.ui

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeSourceRetention
import dev.chrisbanes.haze.glass.ChromaticAberrationMode
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.GlassTransformTarget
import dev.chrisbanes.haze.glass.OpticalSizeValue
import dev.chrisbanes.haze.glass.RefractionProfile
import dev.chrisbanes.haze.glass.SurfaceProfile
import dev.chrisbanes.haze.glass.hazeGlass
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import dev.gliss.ui.Atmosphere
import dev.gliss.ui.AvatarCircle
import dev.gliss.ui.GlassAppearance
import dev.gliss.ui.GlassMenu
import dev.gliss.ui.GlassPanelShape
import dev.gliss.ui.GlassPill
import dev.gliss.ui.GlassSurface
import dev.gliss.ui.Glyph
import dev.gliss.ui.LocalGlassAppearance
import dev.gliss.ui.Symbol
import dev.gliss.ui.glassRimBrush
import dev.glisscall.phone.ActiveCallState
import dev.glisscall.phone.AudioRoute
import dev.glisscall.phone.CallPhase
import dev.glisscall.phone.CallsSnapshot
import dev.glisscall.phone.formatDuration
import dev.glisscall.phone.rememberDtmfFeedback
import kotlinx.coroutines.delay

private val CrimsonEnd = Color(0xFFE0484D)
private val EmeraldAnswer = Color(0xFF1EB980)

private val QuickReplies = listOf(
    "Can’t talk right now. What’s up?",
    "I’ll call you right back.",
    "On my way!",
    "Could you text me instead?",
)

@Composable
internal fun CallerScreen(
    snapshot: CallsSnapshot,
    callerPhoto: Bitmap?,
    playTones: Boolean,
    enableHaptics: Boolean,
    onAnswer: (String) -> Unit,
    onDecline: (String, String?) -> Unit,
    onHangup: (String) -> Unit,
    onToggleMute: () -> Unit,
    onToggleHold: (String, Boolean) -> Unit,
    onToggleSpeaker: () -> Unit,
    onSelectAudioRoute: (String) -> Unit,
    onSwapCalls: () -> Unit,
    onMergeCalls: () -> Unit,
    onDtmf: (String, Char) -> Unit,
    onSilenceRinger: () -> Unit,
    onAddCall: () -> Unit,
    onOpenContacts: () -> Unit,
) {
    val call = snapshot.primaryCall ?: return
    val secondary = snapshot.secondaryCall
    val colours = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val haptic = LocalHapticFeedback.current
    val isFrosted = LocalGlassAppearance.current == GlassAppearance.Frosted
    val rimBrush = glassRimBrush(isFrosted)
    val tones = rememberDtmfFeedback()

    val haze = rememberHazeState()
    val input = remember(haze) {
        HazeInput.Sources(state = haze, retention = HazeSourceRetention.ClearWhenUnavailable)
    }

    var keypadOpen by remember(call.id) { mutableStateOf(false) }
    var dtmfBuffer by remember(call.id) { mutableStateOf("") }
    var audioMenuOpen by remember { mutableStateOf(false) }
    var replyMenuOpen by remember { mutableStateOf(false) }

    var nowMs by remember(call.id, call.connectTimeMillis) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(call.phase, call.connectTimeMillis) {
        while (call.phase == CallPhase.Active || call.phase == CallPhase.Holding) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val statusText = when (call.phase) {
        CallPhase.Ringing -> "Incoming call"
        CallPhase.Dialing -> "Calling…"
        CallPhase.Connecting -> "Connecting…"
        CallPhase.Holding -> "On hold"
        CallPhase.Disconnecting -> "Ending…"
        CallPhase.Disconnected -> call.disconnectReason ?: "Call ended"
        CallPhase.Active -> {
            val start = call.connectTimeMillis.takeIf { it > 0L } ?: nowMs
            formatDuration(((nowMs - start) / 1000L).coerceAtLeast(0L))
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "Caller halo")
    val pulse by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "Halo wave",
    )

    val displayName = call.callerName?.takeIf(String::isNotBlank) ?: call.number
    val audio = snapshot.audio

    Box(Modifier.fillMaxSize().background(colours.background)) {
        // Rich animated ambient backdrop captured by every liquid glass orb in the Caller Menu
        Box(Modifier.fillMaxSize().hazeSource(haze)) {
            Atmosphere(Modifier.fillMaxSize())
            Box(
                Modifier.fillMaxSize().drawWithCache {
                    val accent = when (call.phase) {
                        CallPhase.Ringing -> EmeraldAnswer.copy(alpha = 0.28f)
                        CallPhase.Disconnected -> CrimsonEnd.copy(alpha = 0.24f)
                        CallPhase.Holding -> Color(0xFFF3B35C).copy(alpha = 0.22f)
                        else -> colours.primary.copy(alpha = 0.22f)
                    }
                    val aura = Brush.radialGradient(
                        colors = listOf(accent, Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.28f),
                        radius = size.width * 0.85f,
                    )
                    onDrawBehind { drawRect(aura) }
                },
            )
        }

        Column(
            modifier = Modifier.fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top status pill
            GlassSurface(
                input = input,
                tint = when (call.phase) {
                    CallPhase.Ringing -> EmeraldAnswer.copy(alpha = 0.26f)
                    CallPhase.Disconnected -> CrimsonEnd.copy(alpha = 0.24f)
                    else -> colours.surface.copy(alpha = 0.36f)
                },
            ) {
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (snapshot.isDemo) {
                        Box(Modifier.size(7.dp).clip(CircleShape).background(colours.primary))
                    }
                    Text(
                        text = statusText,
                        style = type.labelMedium.copy(
                            fontSize = 13.sp,
                            fontFeatureSettings = "tnum",
                        ),
                        color = colours.onBackground,
                    )
                }
            }

            // Secondary / Held call swap capsule
            if (secondary != null) {
                Spacer(Modifier.height(10.dp))
                GlassSurface(
                    input = input,
                    tint = colours.surface.copy(alpha = 0.40f),
                    onClick = onSwapCalls,
                ) {
                    Row(
                        Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Glyph(Symbol.Swap, null, colours.primary, size = 16.dp)
                        Text(
                            "${secondary.callerName ?: secondary.number} · On hold",
                            style = type.labelMedium,
                            color = colours.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(Modifier.weight(if (keypadOpen) 0.12f else 0.7f))

            if (!keypadOpen) {
                // Hero Caller Identity + luminous breathing glass halo
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(172.dp),
                ) {
                    if (call.phase == CallPhase.Ringing || call.phase == CallPhase.Dialing || call.phase == CallPhase.Connecting) {
                        for (offset in listOf(0f, 0.5f)) {
                            val phase = (pulse + offset) % 1f
                            val scale = 0.68f + phase * 0.52f
                            val alpha = (1f - phase) * 0.36f
                            Box(
                                Modifier.size(164.dp)
                                    .graphicsLayer {
                                        scaleX = scale
                                        scaleY = scale
                                        this.alpha = alpha
                                    }
                                    .clip(CircleShape)
                                    .border(
                                        width = 1.6.dp,
                                        color = if (call.phase == CallPhase.Ringing) EmeraldAnswer else colours.primary,
                                        shape = CircleShape,
                                    ),
                            )
                        }
                    }
                    AvatarCircle(
                        avatarKey = call.number,
                        title = displayName,
                        photo = callerPhoto,
                        modifier = Modifier.size(108.dp)
                            .border(1.4.dp, rimBrush, CircleShape),
                        initialsStyle = type.displaySmall,
                    )
                }

                Spacer(Modifier.height(14.dp))
            }

            Text(
                text = displayName,
                style = if (keypadOpen) type.headlineSmall else type.displaySmall.copy(fontSize = 34.sp),
                color = colours.onBackground,
                textAlign = TextAlign.Center,
                maxLines = if (keypadOpen) 1 else 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (call.callerName != null && call.callerName != call.number) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = call.number,
                    style = type.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    color = colours.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }

            if (keypadOpen && dtmfBuffer.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = dtmfBuffer,
                    style = type.headlineSmall.copy(fontFeatureSettings = "tnum", letterSpacing = 2.sp),
                    color = colours.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.weight(1f))

            if (call.phase == CallPhase.Ringing) {
                // Incoming call controls
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 26.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box {
                        CallerOrbControl(
                            input = input,
                            symbol = Symbol.Message,
                            label = "Message",
                            active = false,
                            onClick = { replyMenuOpen = true },
                        )
                        GlassMenu(expanded = replyMenuOpen, dismiss = { replyMenuOpen = false }) {
                            QuickReplies.forEach { reply ->
                                DropdownMenuItem(
                                    text = { Text(reply) },
                                    onClick = {
                                        replyMenuOpen = false
                                        onDecline(call.id, reply)
                                    },
                                )
                            }
                        }
                    }
                    CallerOrbControl(
                        input = input,
                        symbol = Symbol.VolumeOff,
                        label = "Silence",
                        active = false,
                        onClick = onSilenceRinger,
                    )
                }

                Row(
                    Modifier.fillMaxWidth().padding(bottom = 18.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassSurface(
                            input = input,
                            modifier = Modifier.size(76.dp),
                            tint = CrimsonEnd.copy(alpha = 0.88f),
                            onClick = { onDecline(call.id, null) },
                        ) {
                            Glyph(Symbol.EndCall, "Decline", Color.White, size = 30.dp)
                        }
                        Text("Decline", style = type.labelMedium, color = colours.onBackground)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassSurface(
                            input = input,
                            modifier = Modifier.size(76.dp),
                            tint = EmeraldAnswer.copy(alpha = 0.90f),
                            onClick = { onAnswer(call.id) },
                        ) {
                            Glyph(Symbol.Call, "Answer", Color.White, size = 30.dp)
                        }
                        Text("Answer", style = type.labelMedium, color = colours.onBackground)
                    }
                }
            } else {
                // Active / Dialing / Holding call deck — smooth cross-fade between 3x2 glass controls and DTMF keypad
                AnimatedContent(
                    targetState = keypadOpen,
                    transitionSpec = {
                        (fadeIn(tween(190)) + scaleIn(initialScale = 0.94f))
                            .togetherWith(fadeOut(tween(140)) + scaleOut(targetScale = 0.94f))
                    },
                    label = "Caller deck switch",
                ) { showKeypad ->
                    if (showKeypad) {
                        Column(
                            modifier = Modifier.widthIn(max = 310.dp).fillMaxWidth()
                                .clip(GlassPanelShape)
                                .background(colours.surface.copy(alpha = if (isFrosted) 0.68f else 0.24f))
                                .border(0.9.dp, rimBrush, GlassPanelShape)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            KeypadRows.forEach { row ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                ) {
                                    row.forEach { key ->
                                        GlassDialButton(
                                            input = input,
                                            digit = key.digit,
                                            letters = key.letters,
                                            onTap = {
                                                if (enableHaptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                if (playTones) tones.playDigit(key.digit[0])
                                                dtmfBuffer += key.digit
                                                onDtmf(call.id, key.digit[0])
                                            },
                                        )
                                    }
                                }
                            }
                            GlassSurface(
                                input = input,
                                onClick = { keypadOpen = false },
                            ) {
                                Text(
                                    "Hide keypad",
                                    style = type.labelMedium,
                                    color = colours.onBackground,
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                                )
                            }
                        }
                    } else {
                        val deckStyle = remember(colours.surface, isFrosted) {
                            GlassStyle.regular.then {
                                shape(GlassPanelShape)
                                surfaceProfile(SurfaceProfile.Squircle)
                                tint(colours.surface.copy(alpha = if (isFrosted) 0.64f else 0.26f))
                                optics {
                                    copy(
                                        blurRadius = OpticalSizeValue.Fixed(if (isFrosted) 32.dp else 18.dp),
                                        refractionDisplacement = if (isFrosted) 8.dp else 24.dp,
                                        refractionProfile = RefractionProfile.Edge(if (isFrosted) 8.dp else 18.dp),
                                        refractionStrength = if (isFrosted) 0.28f else 0.80f,
                                    )
                                }
                                if (!isFrosted) {
                                    chromaticAberrationMode(ChromaticAberrationMode.Simple)
                                    chromaticAberrationStrength(0.08f)
                                }
                                specularIntensity(if (isFrosted) 0.24f else 0.60f)
                                edgeShadow(Color.Black.copy(alpha = 0.24f))
                            }
                        }
                        val audioSymbol = when (audio.currentRoute) {
                            AudioRoute.Bluetooth -> Symbol.Bluetooth
                            AudioRoute.Speaker -> Symbol.Speaker
                            else -> Symbol.Speaker
                        }
                        Column(
                            modifier = Modifier.widthIn(max = 326.dp).fillMaxWidth()
                                .hazeGlass(input = input, style = deckStyle)
                                .clip(GlassPanelShape)
                                .background(colours.surface.copy(alpha = if (isFrosted) 0.72f else 0.24f))
                                .border(0.9.dp, rimBrush, GlassPanelShape)
                                .padding(horizontal = 14.dp, vertical = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                            ) {
                                CallerOrbControl(
                                    input = input,
                                    symbol = if (audio.muted) Symbol.MicOff else Symbol.Mic,
                                    label = "Mute",
                                    active = audio.muted,
                                    enabled = call.canMute,
                                    onClick = onToggleMute,
                                )
                                CallerOrbControl(
                                    input = input,
                                    symbol = Symbol.Keypad,
                                    label = "Keypad",
                                    active = keypadOpen,
                                    onClick = { keypadOpen = true },
                                )
                                Box {
                                    CallerOrbControl(
                                        input = input,
                                        symbol = audioSymbol,
                                        label = audio.currentLabel.takeIf { audio.currentRoute == AudioRoute.Bluetooth } ?: "Speaker",
                                        active = audio.currentRoute != AudioRoute.Earpiece,
                                        onClick = {
                                            if (audio.availableRoutes.size > 2) audioMenuOpen = true
                                            else onToggleSpeaker()
                                        },
                                    )
                                    GlassMenu(expanded = audioMenuOpen, dismiss = { audioMenuOpen = false }) {
                                        audio.availableRoutes.forEach { option ->
                                            val icon = when (option.route) {
                                                AudioRoute.Speaker -> Symbol.Speaker
                                                AudioRoute.Bluetooth -> Symbol.Bluetooth
                                                else -> Symbol.Call
                                            }
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        option.label,
                                                        fontWeight = if (option.route == audio.currentRoute) FontWeight.SemiBold else FontWeight.Normal,
                                                    )
                                                },
                                                leadingIcon = {
                                                    Glyph(
                                                        icon,
                                                        null,
                                                        if (option.route == audio.currentRoute) colours.primary else colours.onSurface,
                                                    )
                                                },
                                                onClick = {
                                                    audioMenuOpen = false
                                                    onSelectAudioRoute(option.id)
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                            ) {
                                CallerOrbControl(
                                    input = input,
                                    symbol = if (call.phase == CallPhase.Holding) Symbol.Play else Symbol.Pause,
                                    label = if (call.phase == CallPhase.Holding) "Resume" else "Hold",
                                    active = call.phase == CallPhase.Holding,
                                    enabled = call.canHold && call.phase != CallPhase.Disconnected,
                                    onClick = { onToggleHold(call.id, call.phase != CallPhase.Holding) },
                                )
                                if (secondary != null && call.canMerge) {
                                    CallerOrbControl(
                                        input = input,
                                        symbol = Symbol.Merge,
                                        label = "Merge",
                                        active = false,
                                        onClick = onMergeCalls,
                                    )
                                } else {
                                    CallerOrbControl(
                                        input = input,
                                        symbol = Symbol.AddCall,
                                        label = "Add call",
                                        active = false,
                                        onClick = onAddCall,
                                    )
                                }
                                CallerOrbControl(
                                    input = input,
                                    symbol = Symbol.Contact,
                                    label = "Contacts",
                                    active = false,
                                    onClick = onOpenContacts,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(22.dp))

                // Prominent crimson End Call glass pill
                GlassSurface(
                    input = input,
                    modifier = Modifier.size(width = 160.dp, height = 66.dp),
                    tint = CrimsonEnd.copy(alpha = 0.88f),
                    shape = GlassPill,
                    onClick = { onHangup(call.id) },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Glyph(Symbol.EndCall, "End call", Color.White, size = 26.dp)
                        Text("End", color = Color.White, style = type.titleMedium)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun CallerOrbControl(
    input: HazeInput,
    symbol: Symbol,
    label: String,
    active: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val colours = MaterialTheme.colorScheme
    val isFrosted = LocalGlassAppearance.current == GlassAppearance.Frosted
    val rimBrush = glassRimBrush(isFrosted)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 480f),
        label = "Caller orb scale",
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp),
        modifier = Modifier.width(84.dp),
    ) {
        Box(
            Modifier.size(64.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    alpha = if (enabled) 1f else 0.42f
                }
                .hazeGlass(
                    input = input,
                    style = remember(active, colours.primary, colours.surface, isFrosted) {
                        GlassStyle.regular.then {
                            shape(GlassPill)
                            surfaceProfile(SurfaceProfile.Squircle)
                            tint(
                                if (active) colours.primary.copy(alpha = 0.86f)
                                else colours.surface.copy(alpha = if (isFrosted) 0.72f else 0.34f),
                            )
                            optics {
                                copy(
                                    blurRadius = OpticalSizeValue.Fixed(if (isFrosted) 24.dp else 14.dp),
                                    refractionDisplacement = if (isFrosted) 6.dp else 18.dp,
                                    refractionProfile = RefractionProfile.Edge(if (isFrosted) 6.dp else 14.dp),
                                )
                            }
                            specularIntensity(if (active) 0.72f else 0.50f)
                            edgeShadow(Color.Black.copy(alpha = 0.18f))
                        }
                    },
                    interactionSource = interaction,
                    interactionTransformTarget = GlassTransformTarget.MaterialAndContent,
                )
                .clip(CircleShape)
                .background(
                    if (active) colours.primary.copy(alpha = 0.88f)
                    else colours.surface.copy(alpha = if (isFrosted) 0.68f else 0.24f),
                )
                .border(0.8.dp, rimBrush, CircleShape)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick,
                )
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            Glyph(
                symbol = symbol,
                label = null,
                colour = if (active) colours.onPrimary else colours.onBackground,
                size = 24.dp,
            )
        }
        Text(
            label,
            color = if (active) colours.primary else colours.onBackground.copy(alpha = if (enabled) 0.90f else 0.45f),
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
