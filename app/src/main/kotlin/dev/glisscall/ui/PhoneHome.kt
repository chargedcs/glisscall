package dev.glisscall.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeSourceRetention
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import dev.gliss.ui.Atmosphere
import dev.gliss.ui.BottomDockScrim
import dev.gliss.ui.ContactDirectoryEntry
import dev.gliss.ui.ContactNames
import dev.gliss.ui.ContactsDirectoryTab
import dev.gliss.ui.DockTabItem
import dev.gliss.ui.GlassAppearance
import dev.gliss.ui.GlassPill
import dev.gliss.ui.GlassSurface
import dev.gliss.ui.Glyph
import dev.gliss.ui.LiquidDock
import dev.gliss.ui.SettingsLink
import dev.gliss.ui.SettingsSectionCard
import dev.gliss.ui.SettingsSwitchRow
import dev.gliss.ui.SettingsTabLayout
import dev.gliss.ui.Symbol
import dev.gliss.ui.TopScrollScrim
import dev.glisscall.BuildConfig
import dev.glisscall.phone.ActiveCallState
import dev.glisscall.phone.CallPhase
import dev.glisscall.phone.RecentCallGroup
import dev.glisscall.phone.formatDuration
import kotlinx.coroutines.delay

private val PhoneDockTabs = listOf(
    DockTabItem("recents", "Recents", "Recent calls", Symbol.Recents),
    DockTabItem("contacts", "Contacts", "Contacts", Symbol.Contact),
    DockTabItem("settings", "Settings", "Settings", Symbol.Settings),
)

private val PhoneSourceLinks = listOf(
    SettingsLink("Source Code", "https://worktree.ca/charged/glisscall"),
    SettingsLink("Source Code (Mirror)", "https://github.com/chargedcs/glisscall"),
)

@Composable
internal fun PhoneHome(
    recents: List<RecentCallGroup>,
    directoryContacts: List<ContactDirectoryEntry>,
    contactNames: ContactNames?,
    contactPhotos: ContactNames?,
    hasCallLogPermission: Boolean,
    hasContactsPermission: Boolean,
    contactsDenied: Boolean,
    recentsLoading: Boolean,
    error: String?,
    activeCall: ActiveCallState?,
    initialDialDigits: String?,
    onConsumeDialDigits: () -> Unit,
    openKeypadSignal: Int,
    wallpaperAccent: Boolean,
    onWallpaperAccentChange: (Boolean) -> Unit,
    glassAppearance: GlassAppearance,
    onGlassAppearanceChange: (GlassAppearance) -> Unit,
    hideContactNames: Boolean,
    onChangeHideContactNames: (Boolean) -> Unit,
    hideContactPhotos: Boolean,
    onChangeHideContactPhotos: (Boolean) -> Unit,
    dialpadTones: Boolean,
    onChangeDialpadTones: (Boolean) -> Unit,
    keypadHaptics: Boolean,
    onChangeKeypadHaptics: (Boolean) -> Unit,
    onRequestCallLogPermission: () -> Unit,
    onRequestContactsPermission: () -> Unit,
    onPlaceCall: (number: String, displayName: String?) -> Unit,
    onDialVoicemail: () -> Unit,
    onSendMessage: (String) -> Unit,
    onEditContact: (String) -> Unit,
    onOpenBlockedNumbers: (() -> Unit)?,
    isBlockedProvider: (String) -> Boolean,
    onToggleBlock: ((String) -> Unit)?,
    onDeleteGroup: ((RecentCallGroup) -> Unit)?,
    onReturnToCall: () -> Unit,
    onOpenLink: (String) -> Unit,
    onPreviewIncomingCall: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val colours = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val density = LocalDensity.current
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val compact = LocalConfiguration.current.screenWidthDp.dp <=
        with(density) { type.bodyLarge.fontSize.toDp() * 20 }
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1

    var activeTabIndex by remember { mutableIntStateOf(0) }
    var recentsFilterIndex by remember { mutableIntStateOf(0) }
    var searching by remember { mutableStateOf(false) }
    val queryState = remember { TextFieldState() }
    val query = queryState.text.toString()

    var keypadOpen by remember { mutableStateOf(false) }
    var dialDigits by remember { mutableStateOf("") }
    var detailGroup by remember { mutableStateOf<RecentCallGroup?>(null) }
    var actionGroup by remember { mutableStateOf<RecentCallGroup?>(null) }
    var lastActionGroup by remember { mutableStateOf<RecentCallGroup?>(null) }
    if (actionGroup != null) SideEffect { lastActionGroup = actionGroup }

    LaunchedEffect(initialDialDigits) {
        if (!initialDialDigits.isNullOrEmpty()) {
            dialDigits = initialDialDigits
            keypadOpen = true
            onConsumeDialDigits()
        }
    }
    LaunchedEffect(openKeypadSignal) {
        if (openKeypadSignal > 0) keypadOpen = true
    }

    val recentsScroll = rememberLazyListState()
    val contactsScroll = rememberLazyListState()
    val settingsScroll = rememberLazyListState()
    val haze = rememberHazeState()
    val input = remember(haze) {
        HazeInput.Sources(state = haze, retention = HazeSourceRetention.ClearWhenUnavailable)
    }

    val topScrimRampPx = with(density) { 44.dp.toPx() }
    val rawTopScrim by remember(activeTabIndex, recentsScroll, contactsScroll, settingsScroll, topScrimRampPx) {
        derivedStateOf {
            val state = when (activeTabIndex) {
                0 -> recentsScroll
                1 -> contactsScroll
                else -> settingsScroll
            }
            if (state.firstVisibleItemIndex > 0) 1f
            else (state.firstVisibleItemScrollOffset / topScrimRampPx).coerceIn(0f, 1f)
        }
    }
    val topScrimAlpha by animateFloatAsState(
        targetValue = rawTopScrim,
        animationSpec = tween(160),
        label = "Top scrim alpha",
    )

    val overlayActive = actionGroup != null || detailGroup != null || keypadOpen
    BackHandler(overlayActive || searching || activeTabIndex != 0) {
        when {
            actionGroup != null -> actionGroup = null
            detailGroup != null -> detailGroup = null
            keypadOpen -> keypadOpen = false
            searching -> {
                searching = false
                queryState.clearText()
            }
            activeTabIndex != 0 -> activeTabIndex = 0
        }
    }

    var callBannerNow by remember(activeCall?.id) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(activeCall?.phase, activeCall?.connectTimeMillis) {
        while (activeCall != null && (activeCall.phase == CallPhase.Active || activeCall.phase == CallPhase.Holding)) {
            callBannerNow = System.currentTimeMillis()
            delay(1000L)
        }
    }

    Box(Modifier.fillMaxSize().background(colours.background)) {
        Box(
            Modifier.fillMaxSize()
                .then(if (!overlayActive) Modifier else Modifier.clearAndSetSemantics {}),
        ) {
            Box(Modifier.fillMaxSize().hazeSource(haze)) {
                Atmosphere(Modifier.fillMaxSize())
                AnimatedContent(
                    targetState = activeTabIndex,
                    transitionSpec = {
                        val forward = targetState > initialState
                        (fadeIn(tween(200)) + slideInHorizontally(tween(260, easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f))) {
                            direction * if (forward) it / 8 else -it / 8
                        }).togetherWith(
                            fadeOut(tween(140)) + slideOutHorizontally(tween(220)) {
                                direction * if (forward) -it / 8 else it / 8
                            },
                        )
                    },
                    label = "Phone dock tab switch",
                ) { tabIndex ->
                    when (tabIndex) {
                        0 -> RecentsTab(
                            input = input,
                            groups = recents,
                            filterIndex = recentsFilterIndex,
                            onFilterChange = { recentsFilterIndex = it },
                            contactNames = contactNames,
                            contactPhotos = contactPhotos,
                            hasCallLogPermission = hasCallLogPermission,
                            query = query,
                            searching = searching,
                            loading = recentsLoading,
                            error = error,
                            topPadding = topInset + 77.dp + if (activeCall != null) 46.dp else 0.dp,
                            compact = compact,
                            onRequestCallLogPermission = onRequestCallLogPermission,
                            onCallGroup = { group ->
                                if (group.number.isNotBlank()) {
                                    onPlaceCall(group.number, group.cachedName)
                                } else {
                                    detailGroup = group
                                }
                            },
                            onOpenDetails = { detailGroup = it },
                            onLongPressGroup = { actionGroup = it },
                            listState = recentsScroll,
                        )
                        1 -> ContactsDirectoryTab(
                            contacts = directoryContacts,
                            contactPhotos = contactPhotos,
                            hasPermission = hasContactsPermission,
                            query = query,
                            searching = searching,
                            topPadding = topInset + 77.dp + if (activeCall != null) 46.dp else 0.dp,
                            compact = compact,
                            permissionDescription = "Allow Contacts access to browse your contacts and place calls with one tap.",
                            onRequestPermission = onRequestContactsPermission,
                            onOpenContact = { entry -> onPlaceCall(entry.number, entry.name) },
                            trailingAction = { entry ->
                                Box(
                                    Modifier.size(40.dp)
                                        .clip(GlassPill)
                                        .background(colours.primary.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Glyph(Symbol.Call, "Call ${entry.name}", colours.primary, size = 18.dp)
                                }
                            },
                            listState = contactsScroll,
                        )
                        else -> SettingsTabLayout(
                            appName = "Glisscall",
                            versionName = BuildConfig.VERSION_NAME,
                            defaultThemeLabel = "Glisscall green",
                            aboutDescription = "Glisscall’s original code is dedicated to the public domain under the Unlicense. Third-party notices are included in this app.",
                            sourceLinks = PhoneSourceLinks,
                            wallpaperAccent = wallpaperAccent,
                            onWallpaperAccentChange = onWallpaperAccentChange,
                            glassAppearance = glassAppearance,
                            onGlassAppearanceChange = onGlassAppearanceChange,
                            hideContactNames = hideContactNames,
                            changeHideContactNames = onChangeHideContactNames,
                            hideContactPhotos = hideContactPhotos,
                            changeHideContactPhotos = onChangeHideContactPhotos,
                            contactsPermissionGranted = hasContactsPermission,
                            onRequestContactsPermission = onRequestContactsPermission,
                            contactsDenied = contactsDenied,
                            onOpenLink = onOpenLink,
                            topPadding = topInset + 77.dp + if (activeCall != null) 46.dp else 0.dp,
                            extraSections = {
                                item(key = "settings-calling") {
                                    SettingsSectionCard {
                                        Text(
                                            "Calling",
                                            Modifier.semantics { heading() },
                                            color = colours.onSurfaceVariant,
                                            style = type.labelMedium,
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        SettingsSwitchRow("Dial pad tones", dialpadTones, onChangeDialpadTones)
                                        HorizontalDivider(color = colours.outlineVariant.copy(alpha = 0.5f))
                                        SettingsSwitchRow("Keypad haptics", keypadHaptics, onChangeKeypadHaptics)
                                        if (onOpenBlockedNumbers != null) {
                                            HorizontalDivider(color = colours.outlineVariant.copy(alpha = 0.5f))
                                            Row(
                                                Modifier.fillMaxWidth().heightIn(min = 52.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .clickable(role = Role.Button, onClick = onOpenBlockedNumbers)
                                                    .padding(horizontal = 4.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Glyph(Symbol.BlockedCall, null, colours.primary, size = 20.dp)
                                                Spacer(Modifier.width(12.dp))
                                                Text("Blocked numbers", color = colours.onSurface, style = type.bodyLarge)
                                            }
                                        }
                                        if (onPreviewIncomingCall != null) {
                                            HorizontalDivider(color = colours.outlineVariant.copy(alpha = 0.5f))
                                            Row(
                                                Modifier.fillMaxWidth().heightIn(min = 52.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .clickable(role = Role.Button, onClick = onPreviewIncomingCall)
                                                    .padding(horizontal = 4.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Glyph(Symbol.IncomingCall, null, colours.primary, size = 20.dp)
                                                Spacer(Modifier.width(12.dp))
                                                Text("Preview incoming call", color = colours.onSurface, style = type.bodyLarge)
                                            }
                                        }
                                    }
                                }
                            },
                            listState = settingsScroll,
                        )
                    }
                }
                TopScrollScrim(
                    topInset = topInset,
                    alpha = topScrimAlpha,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
                Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                    BottomDockScrim(searching = searching)
                    Box(
                        Modifier.fillMaxWidth()
                            .background(colours.background)
                            .navigationBarsPadding()
                            .imePadding(),
                    )
                }
            }

            // Floating top bar
            Column(
                Modifier.align(Alignment.TopCenter).fillMaxWidth().statusBarsPadding()
                    .padding(start = 24.dp, end = 24.dp, top = 17.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 49.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlassSurface(input, tint = colours.surface.copy(alpha = 0.35f)) {
                        Row(
                            Modifier.sizeIn(minHeight = 42.dp).padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Glyph(Symbol.Call, null, colours.primary, size = 20.dp)
                            Spacer(Modifier.width(7.dp))
                            Text("Glisscall", color = colours.onBackground, style = type.titleMedium)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    AnimatedVisibility(
                        visible = activeTabIndex != 2,
                        enter = fadeIn(tween(180)) + scaleIn(
                            initialScale = 0.80f,
                            animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
                        ),
                        exit = fadeOut(tween(130)) + scaleOut(targetScale = 0.80f),
                    ) {
                        GlassSurface(
                            input = input,
                            modifier = Modifier.size(49.dp),
                            tint = colours.primary.copy(alpha = 0.28f),
                            onClick = { keypadOpen = true },
                        ) {
                            Glyph(Symbol.Keypad, "Open keypad", colours.onBackground, size = 22.dp)
                        }
                    }
                }

                // Active call return pill
                AnimatedVisibility(visible = activeCall != null) {
                    if (activeCall != null) {
                        val elapsed = if (activeCall.connectTimeMillis > 0L) {
                            formatDuration(((callBannerNow - activeCall.connectTimeMillis) / 1000L).coerceAtLeast(0L))
                        } else {
                            when (activeCall.phase) {
                                CallPhase.Ringing -> "Incoming"
                                CallPhase.Holding -> "On hold"
                                else -> "Calling…"
                            }
                        }
                        GlassSurface(
                            input = input,
                            modifier = Modifier.fillMaxWidth(),
                            tint = Color(0xFF1EB980).copy(alpha = 0.32f),
                            onClick = onReturnToCall,
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Glyph(Symbol.Call, null, colours.onBackground, size = 18.dp)
                                Text(
                                    activeCall.callerName ?: activeCall.number,
                                    color = colours.onBackground,
                                    style = type.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    elapsed,
                                    color = colours.onBackground,
                                    style = type.labelMedium.copy(fontFeatureSettings = "tnum"),
                                )
                            }
                        }
                    }
                }
            }

            // Bottom floating refractive glass dock (Recents | Contacts | Settings + Search orb)
            val searchPlaceholder = when {
                compact -> "Search"
                activeTabIndex == 1 -> "Search contacts"
                else -> "Search recents"
            }
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().imePadding()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
            ) {
                LiquidDock(
                    input = input,
                    tabs = PhoneDockTabs,
                    selectedIndex = activeTabIndex,
                    searching = searching,
                    queryState = queryState,
                    searchHint = if (activeTabIndex == 1) "Search contacts" else "Search recents",
                    searchPlaceholder = searchPlaceholder,
                    compact = compact,
                    active = !overlayActive,
                    onSelectIndex = { index ->
                        if (searching) {
                            searching = false
                            queryState.clearText()
                        }
                        activeTabIndex = index
                    },
                    onStartSearch = {
                        if (activeTabIndex == 2) activeTabIndex = 0
                        searching = true
                    },
                    onCloseSearch = {
                        searching = false
                        queryState.clearText()
                    },
                )
            }
        }

        // Long-press Liquid Glass Call Action Overlay
        val overlayTarget = actionGroup ?: lastActionGroup
        AnimatedVisibility(
            visible = actionGroup != null,
            enter = fadeIn(tween(160)),
            exit = fadeOut(tween(170)),
        ) {
            if (overlayTarget != null) {
                val title = overlayTarget.displayTitle(contactNames)
                val photo = overlayTarget.contactPhoto(contactPhotos)
                CallActionOverlay(
                    input = input,
                    visible = actionGroup != null,
                    group = overlayTarget,
                    title = title,
                    photo = photo,
                    canDelete = onDeleteGroup != null,
                    onCall = { onPlaceCall(overlayTarget.number, overlayTarget.cachedName) },
                    onMessage = { onSendMessage(overlayTarget.number) },
                    onCopy = {
                        context.getSystemService(ClipboardManager::class.java)
                            ?.setPrimaryClip(ClipData.newPlainText("Phone number", overlayTarget.number))
                    },
                    onDetails = { detailGroup = overlayTarget },
                    onDelete = { onDeleteGroup?.invoke(overlayTarget) },
                    onDismiss = { actionGroup = null },
                )
            }
        }

        // Slide-over Call Details profile sheet
        AnimatedVisibility(
            visible = detailGroup != null,
            enter = slideInHorizontally(tween(300, easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f))) { direction * it } + fadeIn(tween(180)),
            exit = slideOutHorizontally(tween(260, easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f))) { direction * it } + fadeOut(tween(160)),
        ) {
            detailGroup?.let { group ->
                val title = group.displayTitle(contactNames)
                val photo: Bitmap? = group.contactPhoto(contactPhotos)
                CallDetailsSheet(
                    group = group,
                    displayTitle = title,
                    photo = photo,
                    isBlocked = isBlockedProvider(group.number),
                    canBlock = onToggleBlock != null,
                    onBack = { detailGroup = null },
                    onCall = { number -> onPlaceCall(number, group.cachedName) },
                    onMessage = onSendMessage,
                    onCopy = { number ->
                        context.getSystemService(ClipboardManager::class.java)
                            ?.setPrimaryClip(ClipData.newPlainText("Phone number", number))
                    },
                    onEditContact = onEditContact,
                    onToggleBlock = onToggleBlock,
                    onDeleteHistory = onDeleteGroup?.let { del ->
                        {
                            detailGroup = null
                            del(group)
                        }
                    },
                )
            }
        }

        // Liquid Glass Keypad Sheet
        AnimatedVisibility(
            visible = keypadOpen,
            enter = slideInVertically(tween(300, easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f))) { it } + fadeIn(tween(160)),
            exit = slideOutVertically(tween(240, easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f))) { it } + fadeOut(tween(140)),
        ) {
            LiquidKeypadSheet(
                digits = dialDigits,
                contacts = directoryContacts,
                playTones = dialpadTones,
                enableHaptics = keypadHaptics,
                onDigitsChange = { dialDigits = it },
                onPlaceCall = { number ->
                    keypadOpen = false
                    dialDigits = ""
                    onPlaceCall(number, null)
                },
                onDialVoicemail = {
                    keypadOpen = false
                    onDialVoicemail()
                },
                onAddContact = { number -> onEditContact(number) },
                onClose = { keypadOpen = false },
            )
        }
    }
}
