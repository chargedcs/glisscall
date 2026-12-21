package dev.glisscall.ui

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.OpticalSizeValue
import dev.chrisbanes.haze.glass.RefractionProfile
import dev.chrisbanes.haze.glass.SurfaceProfile
import dev.chrisbanes.haze.glass.hazeGlass
import dev.gliss.ui.AvatarCircle
import dev.gliss.ui.ContactNames
import dev.gliss.ui.GlassAppearance
import dev.gliss.ui.GlassPanelShape
import dev.gliss.ui.GlassPill
import dev.gliss.ui.GlassSegmentedTabs
import dev.gliss.ui.Glyph
import dev.gliss.ui.LocalGlassAppearance
import dev.gliss.ui.Symbol
import dev.gliss.ui.glassRimBrush
import dev.gliss.ui.relativeTimeLabel
import dev.glisscall.phone.CallDirection
import dev.glisscall.phone.RecentCallGroup
import dev.glisscall.phone.formatDuration

@Composable
internal fun RecentsTab(
    input: HazeInput,
    groups: List<RecentCallGroup>,
    filterIndex: Int,
    onFilterChange: (Int) -> Unit,
    contactNames: ContactNames?,
    contactPhotos: ContactNames?,
    hasCallLogPermission: Boolean,
    query: String,
    searching: Boolean,
    loading: Boolean,
    error: String?,
    topPadding: Dp,
    compact: Boolean,
    onRequestCallLogPermission: () -> Unit,
    onCallGroup: (RecentCallGroup) -> Unit,
    onOpenDetails: (RecentCallGroup) -> Unit,
    onLongPressGroup: (RecentCallGroup) -> Unit,
    listState: LazyListState = rememberLazyListState(),
) {
    val colours = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val haptic = LocalHapticFeedback.current

    val filtered = remember(groups, filterIndex, query) {
        groups.filter { group ->
            val matchesFilter = filterIndex == 0 || group.latestDirection == CallDirection.Missed
            val matchesQuery = query.isBlank() ||
                group.displayNumber.contains(query, ignoreCase = true) ||
                group.number.contains(query, ignoreCase = true) ||
                group.cachedName?.contains(query, ignoreCase = true) == true
            matchesFilter && matchesQuery
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().navigationBarsPadding(),
        contentPadding = PaddingValues(start = 21.dp, end = 21.dp, top = topPadding, bottom = 112.dp),
    ) {
        item(key = "recents-heading") {
            Text(
                "Recents",
                style = type.displaySmall,
                color = colours.onBackground,
                modifier = Modifier.padding(start = 3.dp, bottom = 18.dp).semantics { heading() },
            )
        }
        if (hasCallLogPermission) {
            item(key = "recents-filter") {
                GlassSegmentedTabs(
                    input = input,
                    labels = remember { listOf("All", "Missed") },
                    selectedIndex = filterIndex,
                    onSelect = onFilterChange,
                    modifier = Modifier.padding(bottom = 16.dp),
                )
            }
        }
        if (!hasCallLogPermission) {
            item(key = "recents-permission") {
                Column(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(colours.surface.copy(alpha = 0.56f))
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("View your call history", style = type.titleMedium, color = colours.onBackground)
                    Text(
                        "Allow Call Log access to see recent and missed calls right here.",
                        style = type.bodyMedium,
                        color = colours.onSurfaceVariant,
                    )
                    Button(onClick = onRequestCallLogPermission, shape = GlassPill) {
                        Text("Allow Call Log")
                    }
                }
            }
            return@LazyColumn
        }
        item(key = "recents-count") {
            Row(
                Modifier.fillMaxWidth().padding(start = 7.dp, end = 7.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    when {
                        searching -> "Search results"
                        filterIndex == 1 -> "Missed calls"
                        else -> "Recent calls"
                    },
                    color = colours.onSurfaceVariant,
                    style = type.labelMedium,
                )
                Text(filtered.size.toString(), color = colours.onSurfaceVariant, style = type.labelMedium)
            }
        }
        if (error != null) {
            item(key = "recents-error") {
                Text(error, Modifier.padding(12.dp), color = colours.error, style = type.bodyMedium)
            }
        }
        if (!loading && filtered.isEmpty() && error == null) {
            item(key = "recents-empty") {
                Text(
                    when {
                        searching -> "No matching calls"
                        filterIndex == 1 -> "No missed calls"
                        else -> "No recent calls yet"
                    },
                    color = colours.onBackground,
                    style = type.titleMedium,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }
        items(filtered, key = { it.id }) { group ->
            val resolvedName = group.displayTitle(contactNames)
            val photo = group.contactPhoto(contactPhotos)
            Column(
                Modifier.animateItem(
                    fadeInSpec = null,
                    fadeOutSpec = null,
                ),
            ) {
                RecentCallRow(
                    group = group,
                    title = resolvedName,
                    photo = photo,
                    compact = compact,
                    onClick = { onCallGroup(group) },
                    onInfoClick = { onOpenDetails(group) },
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongPressGroup(group)
                    },
                )
                Spacer(Modifier.height(5.dp))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RecentCallRow(
    group: RecentCallGroup,
    title: String,
    photo: Bitmap?,
    compact: Boolean,
    onClick: () -> Unit,
    onInfoClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val colours = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val isMissed = group.latestDirection == CallDirection.Missed
    val isUnreadMissed = group.unreadMissedCount > 0
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.975f else 1f,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = 460f),
        label = "Recent row press",
    )

    val (directionGlyph, directionLabel, directionTint) = when (group.latestDirection) {
        CallDirection.Incoming -> Triple(Symbol.IncomingCall, "Incoming", colours.primary)
        CallDirection.Outgoing -> Triple(Symbol.OutgoingCall, "Outgoing", colours.onSurfaceVariant)
        CallDirection.Missed -> Triple(Symbol.MissedCall, "Missed", colours.error)
        CallDirection.Voicemail -> Triple(Symbol.Voicemail, "Voicemail", colours.primary)
        CallDirection.Rejected -> Triple(Symbol.MissedCall, "Declined", colours.onSurfaceVariant)
        CallDirection.Blocked -> Triple(Symbol.BlockedCall, "Blocked", colours.error)
    }

    val latestDuration = group.records.firstOrNull()?.durationSec ?: 0L
    val subtitle = buildString {
        append(directionLabel)
        if (latestDuration > 0L) {
            append(" · ")
            append(formatDuration(latestDuration))
        }
    }

    Row(
        Modifier.fillMaxWidth()
            .then(
                if (scale != 1f) Modifier.graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                } else Modifier,
            )
            .clip(RoundedCornerShape(22.dp))
            .background(colours.surface.copy(alpha = if (isUnreadMissed) 0.68f else 0.32f))
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(start = 13.dp, end = 9.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AvatarCircle(
            avatarKey = group.number.ifBlank { group.displayNumber },
            title = title,
            photo = photo,
            modifier = Modifier.size(48.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    title,
                    color = if (isMissed) colours.error else colours.onBackground,
                    style = type.titleMedium,
                    maxLines = if (compact) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (group.totalCount > 1) {
                    Text(
                        "(${group.totalCount})",
                        color = colours.onSurfaceVariant,
                        style = type.labelMedium,
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Glyph(directionGlyph, null, directionTint, size = 14.dp)
                Text(
                    subtitle,
                    color = colours.onSurfaceVariant,
                    style = type.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (compact) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(relativeTimeLabel(group.latestTimestampMs), color = colours.onSurfaceVariant, style = type.labelMedium)
                    if (isUnreadMissed) {
                        Box(Modifier.size(7.dp).clip(CircleShape).background(colours.error))
                    }
                }
            }
        }
        if (!compact) {
            Spacer(Modifier.width(6.dp))
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    relativeTimeLabel(group.latestTimestampMs),
                    color = colours.onSurfaceVariant,
                    style = type.labelMedium,
                    maxLines = 1,
                )
                if (isUnreadMissed) {
                    Box(
                        Modifier.size(7.dp).clip(CircleShape).background(colours.error)
                            .semantics { contentDescription = "Unread missed call" },
                    )
                }
            }
        }
        Spacer(Modifier.width(4.dp))
        Box(
            Modifier.size(44.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onInfoClick)
                .semantics { contentDescription = "Call details for $title" },
            contentAlignment = Alignment.Center,
        ) {
            Glyph(Symbol.Info, null, colours.onSurfaceVariant, size = 19.dp)
        }
    }
}

@Composable
internal fun RecentCallGroup.displayTitle(contactNames: ContactNames?): String {
    val fallback = cachedName?.takeIf(String::isNotBlank) ?: displayNumber
    if (contactNames == null || number.isBlank()) return fallback
    return key(contactNames, number) {
        val lookedUp by produceState("") {
            value = contactNames.nameForNumber(number)
        }
        lookedUp.ifEmpty { fallback }
    }
}

@Composable
internal fun RecentCallGroup.contactPhoto(contactPhotos: ContactNames?): Bitmap? {
    if (contactPhotos == null || number.isBlank()) return null
    return key(contactPhotos, number) {
        val photo by produceState<Bitmap?>(null) {
            value = contactPhotos.photo(number)
        }
        photo
    }
}

@Composable
internal fun CallActionOverlay(
    input: HazeInput,
    visible: Boolean,
    group: RecentCallGroup,
    title: String,
    photo: Bitmap?,
    canDelete: Boolean,
    onCall: () -> Unit,
    onMessage: () -> Unit,
    onCopy: () -> Unit,
    onDetails: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (visible) BackHandler(onBack = onDismiss)
    val colours = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val isFrosted = LocalGlassAppearance.current == GlassAppearance.Frosted
    val rimBrush = glassRimBrush(isFrosted)
    val cardBacking = colours.surface.copy(alpha = if (isFrosted) 0.92f else 0.68f)

    val scrimAlpha by animateFloatAsState(
        targetValue = if (visible) (if (isFrosted) 0.62f else 0.50f) else 0f,
        animationSpec = tween(if (visible) 220 else 170),
        label = "Call action scrim",
    )
    val progress = remember(visible) { Animatable(if (visible) 0f else 1f) }
    LaunchedEffect(visible) {
        if (visible) {
            progress.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 400f))
        }
    }
    val cardStyle = remember(colours.surface, isFrosted) {
        GlassStyle.regular.then {
            shape(GlassPanelShape)
            surfaceProfile(SurfaceProfile.Squircle)
            tint(colours.surface.copy(alpha = if (isFrosted) 0.78f else 0.48f))
            optics {
                copy(
                    blurRadius = OpticalSizeValue.Fixed(if (isFrosted) 26.dp else 20.dp),
                    refractionDisplacement = if (isFrosted) 12.dp else 24.dp,
                    refractionProfile = RefractionProfile.Edge(if (isFrosted) 10.dp else 18.dp),
                )
            }
            specularIntensity(if (isFrosted) 0.44f else 0.62f)
            edgeShadow(Color.Black.copy(alpha = 0.28f))
        }
    }

    Box(
        Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = scrimAlpha))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.widthIn(min = 250.dp, max = 300.dp)
                .graphicsLayer {
                    val p = progress.value
                    alpha = p.coerceIn(0f, 1f)
                    val s = 0.90f + 0.10f * p
                    scaleX = s
                    scaleY = s
                    transformOrigin = TransformOrigin.Center
                }
                .hazeGlass(input = input, style = cardStyle)
                .clip(GlassPanelShape)
                .background(cardBacking)
                .border(0.9.dp, rimBrush, GlassPanelShape)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})
                .padding(vertical = 8.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AvatarCircle(group.number.ifBlank { group.displayNumber }, title, photo, Modifier.size(40.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, style = type.titleMedium, color = colours.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (group.displayNumber != title) {
                        Text(group.displayNumber, style = type.labelMedium, color = colours.onSurfaceVariant, maxLines = 1)
                    }
                }
            }
            HorizontalDivider(color = colours.outlineVariant.copy(alpha = 0.35f), modifier = Modifier.padding(horizontal = 14.dp))
            if (group.number.isNotBlank()) {
                CallOverlayRow("Call", Symbol.Call, colours.primary) { onDismiss(); onCall() }
                HorizontalDivider(color = colours.outlineVariant.copy(alpha = 0.30f), modifier = Modifier.padding(horizontal = 14.dp))
                CallOverlayRow("Send message", Symbol.Message, colours.onBackground) { onDismiss(); onMessage() }
                HorizontalDivider(color = colours.outlineVariant.copy(alpha = 0.30f), modifier = Modifier.padding(horizontal = 14.dp))
                CallOverlayRow("Copy number", Symbol.Copy, colours.onBackground) { onDismiss(); onCopy() }
                HorizontalDivider(color = colours.outlineVariant.copy(alpha = 0.30f), modifier = Modifier.padding(horizontal = 14.dp))
            }
            CallOverlayRow("Call details", Symbol.Info, colours.onBackground) { onDismiss(); onDetails() }
            if (canDelete) {
                HorizontalDivider(color = colours.outlineVariant.copy(alpha = 0.30f), modifier = Modifier.padding(horizontal = 14.dp))
                CallOverlayRow("Delete from recents", Symbol.Delete, colours.error) { onDismiss(); onDelete() }
            }
        }
    }
}

@Composable
private fun CallOverlayRow(
    label: String,
    symbol: Symbol,
    colour: Color,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f),
        label = "Call overlay row press",
    )
    Row(
        Modifier.fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Glyph(symbol, null, colour, size = 20.dp)
        Spacer(Modifier.width(12.dp))
        Text(label, color = colour, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
