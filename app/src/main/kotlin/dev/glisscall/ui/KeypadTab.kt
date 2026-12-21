package dev.glisscall.ui

import android.telephony.PhoneNumberUtils
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.gliss.ui.AvatarCircle
import dev.gliss.ui.ContactDirectoryEntry
import dev.gliss.ui.GlassAppearance
import dev.gliss.ui.GlassPill
import dev.gliss.ui.Glyph
import dev.gliss.ui.LocalGlassAppearance
import dev.gliss.ui.Symbol
import dev.glisscall.phone.rememberDtmfFeedback
import dev.glisscall.phone.t9DigitSignature
import java.util.Locale

internal data class DialKey(val digit: String, val letters: String = "")

internal val KeypadRows: List<List<DialKey>> = listOf(
    listOf(DialKey("1", ""), DialKey("2", "ABC"), DialKey("3", "DEF")),
    listOf(DialKey("4", "GHI"), DialKey("5", "JKL"), DialKey("6", "MNO")),
    listOf(DialKey("7", "PQRS"), DialKey("8", "TUV"), DialKey("9", "WXYZ")),
    listOf(DialKey("*", ""), DialKey("0", "+"), DialKey("#", "")),
)

@Composable
internal fun KeypadTab(
    digits: String,
    contacts: List<ContactDirectoryEntry>,
    playTones: Boolean,
    enableHaptics: Boolean,
    topPadding: Dp,
    compact: Boolean,
    onDigitsChange: (String) -> Unit,
    onPlaceCall: (String) -> Unit,
    onDialVoicemail: () -> Unit,
    onAddContact: (String) -> Unit,
) {
    val colours = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val haptic = LocalHapticFeedback.current
    val tones = rememberDtmfFeedback()
    val isDark = colours.background.luminance() < 0.5f
    val isFrosted = LocalGlassAppearance.current == GlassAppearance.Frosted

    val formattedDigits = remember(digits) {
        if (digits.isEmpty()) ""
        else PhoneNumberUtils.formatNumber(digits, Locale.getDefault().country) ?: digits
    }

    val t9Matches = remember(digits, contacts) {
        val stripped = digits.filter { it.isDigit() }
        if (stripped.length < 2) emptyList()
        else contacts.filter { entry ->
            entry.number.filter(Char::isDigit).contains(stripped) ||
                t9DigitSignature(entry.name).contains(stripped)
        }.take(6)
    }

    val keySize = if (compact) 62.dp else 78.dp
    val rowSpacing = if (compact) 10.dp else 14.dp
    val readoutSize = when {
        compact -> when {
            formattedDigits.length > 14 -> 22.sp
            formattedDigits.length > 10 -> 26.sp
            else -> 30.sp
        }
        formattedDigits.length > 16 -> 26.sp
        formattedDigits.length > 12 -> 31.sp
        else -> 38.sp
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(
                start = if (compact) 16.dp else 28.dp,
                end = if (compact) 16.dp else 28.dp,
                top = topPadding,
                bottom = if (compact) 86.dp else 98.dp,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(if (compact) 0.35f else 0.7f))

        // Clean live number readout (empty space when no digits entered)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact) 46.dp else 54.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (formattedDigits.isNotEmpty()) {
                Text(
                    text = formattedDigits,
                    color = colours.onBackground,
                    style = type.displaySmall.copy(
                        fontSize = readoutSize,
                        fontWeight = FontWeight(460),
                        fontFeatureSettings = "tnum",
                        letterSpacing = 0.2.sp,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }

        // T9 match strip or subtle "Add number" pill
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact) 46.dp else 56.dp),
            contentAlignment = Alignment.Center,
        ) {
            when {
                t9Matches.isNotEmpty() -> {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        items(t9Matches, key = { "${it.contactId}:${it.number}" }) { entry ->
                            GlassChip(
                                isDark = isDark,
                                isFrosted = isFrosted,
                                onClick = { onPlaceCall(entry.number) },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    AvatarCircle(
                                        avatarKey = entry.number,
                                        title = entry.name,
                                        photo = null,
                                        modifier = Modifier.size(30.dp),
                                        initialsStyle = type.labelMedium,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            entry.name,
                                            style = type.labelMedium,
                                            color = colours.onBackground,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            entry.number,
                                            style = type.labelMedium.copy(fontSize = 10.sp, fontFeatureSettings = "tnum"),
                                            color = colours.onSurfaceVariant,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                digits.isNotBlank() -> {
                    GlassChip(
                        isDark = isDark,
                        isFrosted = isFrosted,
                        onClick = { onAddContact(digits) },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Glyph(Symbol.Plus, null, colours.primary, size = 14.dp)
                            Text("Add number", style = type.labelMedium, color = colours.primary)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(if (compact) 8.dp else 16.dp))

        // 3x4 luminous glass dial grid — zero per-key Haze passes for 120Hz fluidity
        Column(
            modifier = Modifier
                .widthIn(max = if (compact) 256.dp else 308.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(rowSpacing),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            KeypadRows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    row.forEach { key ->
                        GlassDialKey(
                            digit = key.digit,
                            letters = key.letters,
                            size = keySize,
                            compact = compact,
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

            // Bottom action row aligned strictly to the 3 keypad columns
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(keySize), contentAlignment = Alignment.Center) {
                    if (digits.isEmpty()) {
                        GlassVoicemailKey(
                            size = if (compact) 48.dp else 56.dp,
                            isDark = isDark,
                            isFrosted = isFrosted,
                            onClick = onDialVoicemail,
                        )
                    }
                }

                VibrantActionOrb(
                    symbol = Symbol.CallFilled,
                    label = "Place call",
                    size = keySize,
                    topColor = if (isDark) Color(0xFF2ED982) else Color(0xFF14AD70),
                    bottomColor = if (isDark) Color(0xFF17A865) else Color(0xFF0A8655),
                    glowColor = if (isDark) Color(0xFF2ED982) else Color(0xFF14AD70),
                    iconSize = if (compact) 26.dp else 32.dp,
                    onClick = {
                        if (digits.isNotBlank()) {
                            if (enableHaptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onPlaceCall(digits)
                        }
                    },
                )

                Box(Modifier.size(keySize), contentAlignment = Alignment.Center) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = digits.isNotEmpty(),
                        enter = fadeIn(tween(130)),
                        exit = fadeOut(tween(110)),
                    ) {
                        GlassBackspaceKey(
                            size = if (compact) 48.dp else 56.dp,
                            onDeleteOne = {
                                if (enableHaptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onDigitsChange(digits.dropLast(1))
                            },
                            onClearAll = {
                                if (enableHaptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onDigitsChange("")
                            },
                        )
                    }
                }
            }
        }

        Spacer(Modifier.weight(if (compact) 0.1f else 0.25f))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun GlassDialKey(
    digit: String,
    letters: String,
    size: Dp,
    compact: Boolean = false,
    showVoicemailIcon: Boolean = false,
    onTap: () -> Unit,
    onLongTap: (() -> Unit)? = null,
) {
    val colours = MaterialTheme.colorScheme
    val isDark = colours.background.luminance() < 0.5f
    val isFrosted = LocalGlassAppearance.current == GlassAppearance.Frosted
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium),
        label = "Dial key spring",
    )
    val pressAlpha by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = tween(durationMillis = if (pressed) 55 else 240),
        label = "Dial key bloom",
    )

    val topFill = remember(isDark, isFrosted, colours.surface) {
        when {
            isDark && isFrosted -> lerp(colours.surface, Color.White, 0.16f).copy(alpha = 0.86f)
            isDark -> Color.White.copy(alpha = 0.17f)
            isFrosted -> Color.White.copy(alpha = 0.92f)
            else -> Color.White.copy(alpha = 0.80f)
        }
    }
    val bottomFill = remember(isDark, isFrosted, colours.surface) {
        when {
            isDark && isFrosted -> lerp(colours.surface, Color.White, 0.10f).copy(alpha = 0.82f)
            isDark -> Color.White.copy(alpha = 0.08f)
            isFrosted -> Color.White.copy(alpha = 0.84f)
            else -> Color.White.copy(alpha = 0.56f)
        }
    }
    val bloomColor = remember(isDark, colours.primary) {
        if (isDark) Color.White.copy(alpha = 0.36f)
        else colours.primary.copy(alpha = 0.20f)
    }
    val rimBrush = remember(isDark, isFrosted, colours.outlineVariant) {
        if (isDark) {
            Brush.linearGradient(
                0f to Color.White.copy(alpha = if (isFrosted) 0.22f else 0.48f),
                0.45f to Color.White.copy(alpha = if (isFrosted) 0.10f else 0.12f),
                1f to Color.White.copy(alpha = if (isFrosted) 0.14f else 0.24f),
            )
        } else {
            Brush.linearGradient(
                0f to Color.White.copy(alpha = 0.98f),
                0.55f to colours.outlineVariant.copy(alpha = if (isFrosted) 0.44f else 0.28f),
                1f to colours.outlineVariant.copy(alpha = if (isFrosted) 0.34f else 0.18f),
            )
        }
    }

    val numeralSize = if (compact) {
        if (digit == "*") 28.sp else 24.sp
    } else {
        if (digit == "*") 38.sp else 32.sp
    }

    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(topFill, bottomFill)))
            .drawBehind {
                // Subtle upper crescent specular sheen (Liquid Glass only)
                if (!isFrosted) {
                    val sheen = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isDark) 0.18f else 0.52f),
                            Color.Transparent,
                        ),
                        center = Offset(this.size.width * 0.5f, this.size.height * 0.06f),
                        radius = this.size.width * 0.62f,
                    )
                    drawCircle(sheen)
                }
                if (pressAlpha > 0.01f) {
                    drawCircle(bloomColor.copy(alpha = bloomColor.alpha * pressAlpha))
                }
            }
            .border(if (isDark) 0.9.dp else 1.dp, rimBrush, CircleShape)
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
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = digit,
                color = colours.onBackground,
                fontSize = numeralSize,
                fontWeight = FontWeight(420),
                lineHeight = numeralSize,
                modifier = if (digit == "*") Modifier.padding(top = if (compact) 6.dp else 8.dp) else Modifier,
            )
            if (showVoicemailIcon) {
                Glyph(
                    Symbol.Voicemail,
                    null,
                    colours.onSurfaceVariant.copy(alpha = 0.85f),
                    size = if (compact) 11.dp else 13.dp,
                )
            } else if (letters.isNotEmpty()) {
                Text(
                    text = letters,
                    color = colours.onSurfaceVariant.copy(alpha = 0.88f),
                    fontSize = if (compact) 8.sp else 9.5.sp,
                    letterSpacing = if (compact) 0.9.sp else 1.4.sp,
                    fontWeight = FontWeight(650),
                    lineHeight = if (compact) 9.sp else 11.sp,
                )
            } else if (digit == "*" || digit == "#") {
                Spacer(Modifier.height(if (compact) 0.dp else 2.dp))
            }
        }
    }
}

@Composable
internal fun VibrantActionOrb(
    symbol: Symbol,
    label: String,
    size: Dp,
    topColor: Color,
    bottomColor: Color,
    glowColor: Color,
    iconSize: Dp,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium),
        label = "Vibrant orb spring",
    )
    val rim = remember {
        Brush.linearGradient(
            0f to Color.White.copy(alpha = 0.62f),
            0.5f to Color.White.copy(alpha = 0.16f),
            1f to Color.White.copy(alpha = 0.24f),
        )
    }

    Box(
        modifier = Modifier
            .size(size)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glowColor.copy(alpha = 0.34f), Color.Transparent),
                        center = Offset(this.size.width / 2f, this.size.height / 2f),
                        radius = this.size.width * 0.72f,
                    ),
                    radius = this.size.width * 0.72f,
                )
            }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(topColor, bottomColor)))
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.30f), Color.Transparent),
                        center = Offset(this.size.width * 0.5f, this.size.height * 0.08f),
                        radius = this.size.width * 0.58f,
                    ),
                )
            }
            .border(1.dp, rim, CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Glyph(symbol = symbol, label = null, colour = Color.White, size = iconSize)
    }
}

@Composable
private fun GlassChip(
    isDark: Boolean,
    isFrosted: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val colours = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val bg by animateColorAsState(
        targetValue = when {
            pressed && isDark -> Color.White.copy(alpha = 0.26f)
            pressed -> colours.primary.copy(alpha = 0.14f)
            isDark && isFrosted -> lerp(colours.surface, Color.White, 0.16f).copy(alpha = 0.86f)
            isDark -> Color.White.copy(alpha = 0.14f)
            else -> Color.White.copy(alpha = if (isFrosted) 0.90f else 0.74f)
        },
        animationSpec = tween(140),
        label = "Chip bg",
    )
    val rim = remember(isDark, isFrosted, colours.outlineVariant) {
        if (isDark) {
            Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.42f), Color.White.copy(alpha = 0.14f)),
            )
        } else {
            Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.96f), colours.outlineVariant.copy(alpha = 0.36f)),
            )
        }
    }
    Box(
        modifier = Modifier
            .clip(GlassPill)
            .background(bg)
            .border(0.9.dp, rim, GlassPill)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun GlassVoicemailKey(
    size: Dp,
    isDark: Boolean,
    isFrosted: Boolean,
    onClick: () -> Unit,
) {
    val colours = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "Voicemail orb",
    )
    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(
                if (isDark) Color.White.copy(alpha = if (isFrosted) 0.12f else 0.08f)
                else Color.White.copy(alpha = 0.48f),
            )
            .border(
                0.8.dp,
                if (isDark) Color.White.copy(alpha = 0.20f) else colours.outlineVariant.copy(alpha = 0.32f),
                CircleShape,
            )
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Voicemail" },
        contentAlignment = Alignment.Center,
    ) {
        Glyph(Symbol.Voicemail, null, colours.onSurfaceVariant, size = 20.dp)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GlassBackspaceKey(
    size: Dp,
    onDeleteOne: () -> Unit,
    onClearAll: () -> Unit,
) {
    val colours = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "Backspace spring",
    )
    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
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
        Glyph(Symbol.Backspace, null, colours.onBackground.copy(alpha = 0.82f), size = 24.dp)
    }
}
