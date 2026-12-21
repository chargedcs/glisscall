package dev.glisscall.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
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
import dev.gliss.ui.ContactDirectoryEntry
import dev.gliss.ui.GlassAppearance
import dev.gliss.ui.GlassPill
import dev.gliss.ui.GlassSurface
import dev.gliss.ui.Glyph
import dev.gliss.ui.LocalGlassAppearance
import dev.gliss.ui.Symbol
import dev.gliss.ui.glassRimBrush
import dev.glisscall.phone.rememberDtmfFeedback
import dev.glisscall.phone.t9DigitSignature

internal data class DialKey(val digit: String, val letters: String = "")

internal val KeypadRows: List<List<DialKey>> = listOf(
    listOf(DialKey("1", ""), DialKey("2", "ABC"), DialKey("3", "DEF")),
    listOf(DialKey("4", "GHI"), DialKey("5", "JKL"), DialKey("6", "MNO")),
    listOf(DialKey("7", "PQRS"), DialKey("8", "TUV"), DialKey("9", "WXYZ")),
    listOf(DialKey("*", ""), DialKey("0", "+"), DialKey("#", "")),
)

@Composable
internal fun LiquidKeypadSheet(
    digits: String,
    contacts: List<ContactDirectoryEntry>,
    playTones: Boolean,
    enableHaptics: Boolean,
    onDigitsChange: (String) -> Unit,
    onPlaceCall: (String) -> Unit,
    onDialVoicemail: () -> Unit,
    onAddContact: (String) -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    val colours = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val haptic = LocalHapticFeedback.current
    val tones = rememberDtmfFeedback()
    val haze = rememberHazeState()
    val input = remember(haze) {
        HazeInput.Sources(state = haze, retention = HazeSourceRetention.ClearWhenUnavailable)
    }

    val t9Matches = remember(digits, contacts) {
        val stripped = digits.filter { it.isDigit() }
        if (stripped.length < 2) emptyList()
        else contacts.filter { entry ->
            entry.number.filter(Char::isDigit).contains(stripped) ||
                t9DigitSignature(entry.name).contains(stripped)
        }.take(6)
    }

    val fontSize = when {
        digits.length > 16 -> 26.sp
        digits.length > 12 -> 32.sp
        else -> 38.sp
    }

    Box(
        Modifier.fillMaxSize()
            .background(colours.background)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {}),
    ) {
        Box(Modifier.fillMaxSize().hazeSource(haze)) {
            Atmosphere(Modifier.fillMaxSize())
        }

        Column(
            Modifier.fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top bar with Close button
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                GlassSurface(input, Modifier.size(49.dp), onClick = onClose) {
                    Glyph(Symbol.Close, "Close keypad")
                }
                Spacer(Modifier.weight(1f))
                Text("Keypad", style = type.titleMedium, color = colours.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                Spacer(Modifier.size(49.dp))
            }

            Spacer(Modifier.weight(1f))

            // Number readout
            Text(
                text = digits.ifEmpty { "Enter number" },
                color = if (digits.isEmpty()) colours.onSurfaceVariant.copy(alpha = 0.55f) else colours.onBackground,
                style = type.displaySmall.copy(
                    fontSize = fontSize,
                    fontFeatureSettings = "tnum",
                    letterSpacing = if (digits.isEmpty()) (-0.5).sp else 0.5.sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            )

            Spacer(Modifier.height(14.dp))

            // T9 matching strip
            AnimatedVisibility(
                visible = t9Matches.isNotEmpty(),
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(120)),
            ) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
                ) {
                    items(t9Matches, key = { "${it.contactId}:${it.number}" }) { entry ->
                        val isFrosted = LocalGlassAppearance.current == GlassAppearance.Frosted
                        GlassSurface(
                            input = input,
                            tint = colours.surface.copy(alpha = if (isFrosted) 0.72f else 0.44f),
                            modifier = Modifier.clip(GlassPill).border(0.8.dp, glassRimBrush(isFrosted), GlassPill),
                            onClick = { onPlaceCall(entry.number) },
                        ) {
                            Row(
                                Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AvatarCircle(
                                    avatarKey = entry.number,
                                    title = entry.name,
                                    photo = null,
                                    modifier = Modifier.size(34.dp),
                                    initialsStyle = type.labelMedium,
                                )
                                Spacer(Modifier.width(9.dp))
                                Column {
                                    Text(entry.name, style = type.labelMedium, color = colours.onBackground, maxLines = 1)
                                    Text(entry.number, style = type.labelMedium.copy(fontSize = 10.sp), color = colours.onSurfaceVariant, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
            if (t9Matches.isEmpty()) {
                Spacer(Modifier.height(18.dp))
            }

            // 3x4 Liquid Glass key grid
            Column(
                modifier = Modifier.widthIn(max = 318.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                KeypadRows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        row.forEach { key ->
                            GlassDialButton(
                                input = input,
                                digit = key.digit,
                                letters = key.letters,
                                showVoicemailIcon = key.digit == "1",
                                onTap = {
                                    if (enableHaptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    if (playTones) tones.playDigit(key.digit[0])
                                    onDigitsChange(digits + key.digit)
                                },
                                onLongTap = when (key.digit) {
                                    "0" -> {
                                        {
                                            if (enableHaptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onDigitsChange("$digits+")
                                        }
                                    }
                                    "1" -> {
                                        {
                                            if (enableHaptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onDialVoicemail()
                                        }
                                    }
                                    else -> null
                                },
                            )
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))

                // Bottom action row: Add contact | Call pill | Backspace
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                        androidx.compose.animation.AnimatedVisibility(visible = digits.isNotBlank(), enter = fadeIn(), exit = fadeOut()) {
                            GlassSurface(
                                input = input,
                                modifier = Modifier.size(54.dp),
                                onClick = { onAddContact(digits) },
                            ) {
                                Glyph(Symbol.Plus, "Add contact", colours.onBackground, size = 22.dp)
                            }
                        }
                    }

                    GlassSurface(
                        input = input,
                        modifier = Modifier.size(width = 86.dp, height = 70.dp),
                        tint = colours.primary.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(percent = 50),
                        onClick = {
                            if (digits.isNotBlank()) onPlaceCall(digits)
                        },
                    ) {
                        Glyph(Symbol.Call, "Place call", colours.onPrimary, size = 28.dp)
                    }

                    Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                        androidx.compose.animation.AnimatedVisibility(visible = digits.isNotEmpty(), enter = fadeIn(), exit = fadeOut()) {
                            GlassBackspaceButton(
                                input = input,
                                onDeleteOne = { onDigitsChange(digits.dropLast(1)) },
                                onClearAll = { onDigitsChange("") },
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun GlassDialButton(
    input: HazeInput,
    digit: String,
    letters: String,
    showVoicemailIcon: Boolean = false,
    onTap: () -> Unit,
    onLongTap: (() -> Unit)? = null,
) {
    val colours = MaterialTheme.colorScheme
    val isFrosted = LocalGlassAppearance.current == GlassAppearance.Frosted
    val rimBrush = glassRimBrush(isFrosted)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.91f else 1f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 500f),
        label = "Dial key scale",
    )
    val style = remember(colours.surface, isFrosted) {
        GlassStyle.regular.then {
            shape(GlassPill)
            surfaceProfile(SurfaceProfile.Squircle)
            tint(colours.surface.copy(alpha = if (isFrosted) 0.72f else 0.36f))
            optics {
                copy(
                    blurRadius = OpticalSizeValue.Fixed(if (isFrosted) 28.dp else 14.dp),
                    refractionDisplacement = if (isFrosted) 8.dp else 22.dp,
                    refractionProfile = RefractionProfile.Edge(if (isFrosted) 8.dp else 18.dp),
                    refractionStrength = if (isFrosted) 0.28f else 0.80f,
                )
            }
            if (!isFrosted) {
                chromaticAberrationMode(ChromaticAberrationMode.Simple)
                chromaticAberrationStrength(0.08f)
            }
            specularIntensity(if (isFrosted) 0.24f else 0.64f)
            edgeShadow(Color.Black.copy(alpha = 0.20f))
        }
    }

    Box(
        Modifier.size(72.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .hazeGlass(
                input = input,
                style = style,
                interactionSource = interaction,
                interactionTransformTarget = GlassTransformTarget.MaterialAndContent,
            )
            .clip(CircleShape)
            .background(
                lerp(
                    colours.surface.copy(alpha = if (isFrosted) 0.72f else 0.28f),
                    colours.primary.copy(alpha = 0.24f),
                    if (pressed) 1f else 0f,
                ),
            )
            .border(0.8.dp, rimBrush, CircleShape)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onTap,
                onLongClick = onLongTap,
            )
            .semantics { contentDescription = digit },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                digit,
                color = colours.onBackground,
                fontSize = if (digit == "*") 32.sp else 27.sp,
                fontWeight = FontWeight.Medium,
                lineHeight = if (digit == "*") 32.sp else 29.sp,
                modifier = if (digit == "*") Modifier.padding(top = 6.dp) else Modifier,
            )
            if (showVoicemailIcon) {
                Glyph(Symbol.Voicemail, null, colours.onSurfaceVariant, size = 13.dp)
            } else if (letters.isNotEmpty()) {
                Text(
                    letters,
                    color = colours.onSurfaceVariant,
                    fontSize = 9.5.sp,
                    letterSpacing = 1.2.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GlassBackspaceButton(
    input: HazeInput,
    onDeleteOne: () -> Unit,
    onClearAll: () -> Unit,
) {
    val colours = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier.size(54.dp)
            .clip(CircleShape)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onDeleteOne,
                onLongClick = onClearAll,
            )
            .semantics { contentDescription = "Delete digit" },
        contentAlignment = Alignment.Center,
    ) {
        Glyph(Symbol.Backspace, null, colours.onSurface, size = 23.dp)
    }
}
