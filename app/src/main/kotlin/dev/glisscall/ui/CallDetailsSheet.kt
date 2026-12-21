package dev.glisscall.ui

import android.graphics.Bitmap
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeSourceRetention
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import dev.gliss.ui.Atmosphere
import dev.gliss.ui.AvatarCircle
import dev.gliss.ui.GlassPanelShape
import dev.gliss.ui.GlassPill
import dev.gliss.ui.GlassSurface
import dev.gliss.ui.Glyph
import dev.gliss.ui.Symbol
import dev.gliss.ui.glassPanelColour
import dev.glisscall.phone.CallDirection
import dev.glisscall.phone.RecentCallGroup
import dev.glisscall.phone.formatDuration

@Composable
internal fun CallDetailsSheet(
    group: RecentCallGroup,
    displayTitle: String,
    photo: Bitmap?,
    isBlocked: Boolean,
    canBlock: Boolean,
    onBack: () -> Unit,
    onCall: (String) -> Unit,
    onMessage: (String) -> Unit,
    onCopy: (String) -> Unit,
    onEditContact: (String) -> Unit,
    onToggleBlock: ((String) -> Unit)?,
    onDeleteHistory: (() -> Unit)?,
) {
    BackHandler(onBack = onBack)
    val colours = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val backdropHaze = rememberHazeState()
    val backdropInput = remember(backdropHaze) {
        HazeInput.Sources(state = backdropHaze, retention = HazeSourceRetention.ClearWhenUnavailable)
    }
    var confirmDelete by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(colours.background)) {
        Box(Modifier.fillMaxSize().hazeSource(backdropHaze)) {
            Atmosphere(Modifier.fillMaxSize())
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().navigationBarsPadding(),
            contentPadding = PaddingValues(start = 21.dp, end = 21.dp, top = topInset + 72.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "details-header") {
                Column(
                    Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AvatarCircle(
                        avatarKey = group.number.ifBlank { group.displayNumber },
                        title = displayTitle,
                        photo = photo,
                        modifier = Modifier.size(96.dp),
                        initialsStyle = type.displaySmall,
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        Modifier.clip(GlassPill)
                            .then(
                                if (group.number.isNotBlank()) Modifier.clickable(role = Role.Button) {
                                    onEditContact(group.number)
                                } else Modifier,
                            )
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            displayTitle,
                            style = type.headlineSmall,
                            color = colours.onBackground,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.semantics { heading() },
                        )
                        if (group.number.isNotBlank()) {
                            Spacer(Modifier.width(7.dp))
                            Glyph(Symbol.Edit, "Edit contact", colours.primary, size = 16.dp)
                        }
                    }
                    if (group.displayNumber != displayTitle) {
                        Text(
                            group.displayNumber,
                            style = type.bodyMedium,
                            color = colours.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (group.number.isNotBlank()) {
                            GlassSurface(
                                input = backdropInput,
                                tint = colours.primary.copy(alpha = 0.30f),
                                onClick = { onCall(group.number) },
                            ) {
                                Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Glyph(Symbol.Call, null, colours.onBackground, size = 18.dp)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Call", style = type.labelMedium, color = colours.onBackground)
                                }
                            }
                            GlassSurface(
                                input = backdropInput,
                                onClick = { onMessage(group.number) },
                            ) {
                                Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Glyph(Symbol.Message, null, colours.primary, size = 18.dp)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Message", style = type.labelMedium, color = colours.onBackground)
                                }
                            }
                            GlassSurface(
                                input = backdropInput,
                                modifier = Modifier.size(48.dp),
                                onClick = { onCopy(group.number) },
                            ) {
                                Glyph(Symbol.Copy, "Copy number", colours.onBackground, size = 18.dp)
                            }
                        }
                    }
                }
            }
            item(key = "details-history-label") {
                Text(
                    "Call history",
                    style = type.labelMedium,
                    color = colours.onSurfaceVariant,
                    modifier = Modifier.padding(start = 6.dp, top = 6.dp).semantics { heading() },
                )
            }
            item(key = "details-history-card") {
                Column(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(colours.surface.copy(alpha = 0.56f))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    group.records.forEachIndexed { index, record ->
                        val (glyph, label, tint) = when (record.direction) {
                            CallDirection.Incoming -> Triple(Symbol.IncomingCall, "Incoming call", colours.primary)
                            CallDirection.Outgoing -> Triple(Symbol.OutgoingCall, "Outgoing call", colours.onSurfaceVariant)
                            CallDirection.Missed -> Triple(Symbol.MissedCall, "Missed call", colours.error)
                            CallDirection.Voicemail -> Triple(Symbol.Voicemail, "Voicemail", colours.primary)
                            CallDirection.Rejected -> Triple(Symbol.MissedCall, "Declined call", colours.onSurfaceVariant)
                            CallDirection.Blocked -> Triple(Symbol.BlockedCall, "Blocked call", colours.error)
                        }
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Glyph(glyph, null, tint, size = 18.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(label, style = type.bodyLarge, color = colours.onSurface)
                                Text(
                                    DateUtils.formatDateTime(
                                        androidx.compose.ui.platform.LocalContext.current,
                                        record.timestampMs,
                                        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH,
                                    ),
                                    style = type.labelMedium,
                                    color = colours.onSurfaceVariant,
                                )
                            }
                            if (record.durationSec > 0L) {
                                Text(
                                    formatDuration(record.durationSec),
                                    style = type.labelMedium,
                                    color = colours.onSurfaceVariant,
                                )
                            }
                        }
                        if (index < group.records.lastIndex) {
                            HorizontalDivider(color = colours.outlineVariant.copy(alpha = 0.4f))
                        }
                    }
                }
            }
            if ((canBlock && onToggleBlock != null && group.number.isNotBlank()) || onDeleteHistory != null) {
                item(key = "details-actions") {
                    Column(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(colours.surface.copy(alpha = 0.56f))
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                    ) {
                        if (canBlock && onToggleBlock != null && group.number.isNotBlank()) {
                            Row(
                                Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(role = Role.Button) { onToggleBlock(group.number) }
                                    .padding(horizontal = 4.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Glyph(Symbol.BlockedCall, null, colours.onBackground, size = 20.dp)
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    if (isBlocked) "Unblock number" else "Block number",
                                    style = type.bodyLarge,
                                    color = colours.onBackground,
                                )
                            }
                            if (onDeleteHistory != null) {
                                HorizontalDivider(color = colours.outlineVariant.copy(alpha = 0.4f))
                            }
                        }
                        if (onDeleteHistory != null) {
                            Row(
                                Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(role = Role.Button) { confirmDelete = true }
                                    .padding(horizontal = 4.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Glyph(Symbol.Delete, null, colours.error, size = 20.dp)
                                Spacer(Modifier.width(12.dp))
                                Text("Delete call history", style = type.bodyLarge, color = colours.error)
                            }
                        }
                    }
                }
            }
        }

        // Top floating back bar
        Row(
            Modifier.align(Alignment.TopStart).statusBarsPadding()
                .padding(start = 24.dp, top = 17.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassSurface(backdropInput, Modifier.size(49.dp), onClick = onBack) {
                Glyph(Symbol.Back, "Back")
            }
        }
    }

    if (confirmDelete && onDeleteHistory != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = glassPanelColour(),
            shape = GlassPanelShape,
            title = { Text("Delete call history?") },
            text = { Text("Remove ${group.records.size} call ${if (group.records.size == 1) "entry" else "entries"} for $displayTitle from this device?") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDeleteHistory()
                }) { Text("Delete", color = colours.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            },
        )
    }
}
