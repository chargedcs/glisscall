package dev.glisscall

import android.Manifest
import android.app.Activity
import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.gliss.ui.AppearancePreferences
import dev.gliss.ui.ContactDirectoryEntry
import dev.gliss.ui.GlassAppearance
import dev.gliss.ui.GlissTheme
import dev.gliss.ui.RolePromptScreen
import dev.gliss.ui.openContactEditor
import dev.gliss.ui.rememberContactNames
import dev.glisscall.phone.CallController
import dev.glisscall.phone.CallDirection
import dev.glisscall.phone.CallPhase
import dev.glisscall.phone.CallRecord
import dev.glisscall.phone.CallStore
import dev.glisscall.phone.PhonePreferences
import dev.glisscall.phone.RecentCallGroup
import dev.glisscall.phone.isDefaultDialer
import dev.glisscall.ui.CallerScreen
import dev.glisscall.ui.PhoneHome
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var defaultDialer by mutableStateOf(false)
    private var foreground by mutableStateOf(false)
    private var pendingDialDigits by mutableStateOf<String?>(null)
    private var openKeypadSignal by mutableIntStateOf(0)

    private val roleLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        refreshRole()
    }
    private val notificationsLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setRecentsScreenshotEnabled(false)
        refreshRole()
        if (savedInstanceState == null) handleDialIntent(intent)

        val demo = BuildConfig.DEMO_ALLOWED && intent.getBooleanExtra("demo", false)
        val demoIncoming = BuildConfig.DEMO_ALLOWED && intent.getBooleanExtra("demo_incoming", false)
        if (demo && demoIncoming) {
            CallController.startDemoIncomingCall("+1 (202) 555-0110", "Mira Chen")
        }

        val role = getSystemService(RoleManager::class.java)
        val roleAvailable = role?.isRoleAvailable(RoleManager.ROLE_DIALER) == true
        val appearancePrefs = AppearancePreferences(this)
        val phonePrefs = PhonePreferences(this)

        setContent {
            var wallpaperAccent by remember { mutableStateOf(appearancePrefs.isWallpaperAccentEnabled()) }
            var glassAppearance by remember { mutableStateOf(appearancePrefs.glassAppearance()) }
            var dialpadTones by remember { mutableStateOf(phonePrefs.dialpadTones()) }
            var keypadHaptics by remember { mutableStateOf(phonePrefs.keypadHaptics()) }

            GlissTheme(wallpaperAccent, glassAppearance) {
                if (demo) {
                    DemoPhoneApp(
                        wallpaperAccent = wallpaperAccent,
                        onWallpaperAccentChange = {
                            appearancePrefs.setWallpaperAccentEnabled(it)
                            wallpaperAccent = it
                        },
                        glassAppearance = glassAppearance,
                        onGlassAppearanceChange = {
                            appearancePrefs.setGlassAppearance(it)
                            glassAppearance = it
                        },
                        dialpadTones = dialpadTones,
                        onChangeDialpadTones = {
                            phonePrefs.setDialpadTones(it)
                            dialpadTones = it
                        },
                        keypadHaptics = keypadHaptics,
                        onChangeKeypadHaptics = {
                            phonePrefs.setKeypadHaptics(it)
                            keypadHaptics = it
                        },
                        initialDialDigits = pendingDialDigits,
                        onConsumeDialDigits = { pendingDialDigits = null },
                        openKeypadSignal = openKeypadSignal,
                        onOpenLink = ::openExternalLink,
                        onSendMessage = ::openSmsApp,
                    )
                } else {
                    LivePhoneApp(
                        hasRole = defaultDialer,
                        roleAvailable = roleAvailable,
                        foreground = foreground,
                        wallpaperAccent = wallpaperAccent,
                        onWallpaperAccentChange = {
                            appearancePrefs.setWallpaperAccentEnabled(it)
                            wallpaperAccent = it
                        },
                        glassAppearance = glassAppearance,
                        onGlassAppearanceChange = {
                            appearancePrefs.setGlassAppearance(it)
                            glassAppearance = it
                        },
                        dialpadTones = dialpadTones,
                        onChangeDialpadTones = {
                            phonePrefs.setDialpadTones(it)
                            dialpadTones = it
                        },
                        keypadHaptics = keypadHaptics,
                        onChangeKeypadHaptics = {
                            phonePrefs.setKeypadHaptics(it)
                            keypadHaptics = it
                        },
                        initialDialDigits = pendingDialDigits,
                        onConsumeDialDigits = { pendingDialDigits = null },
                        openKeypadSignal = openKeypadSignal,
                        onRequestRole = {
                            if (roleAvailable && !defaultDialer) {
                                roleLauncher.launch(role.createRequestRoleIntent(RoleManager.ROLE_DIALER))
                            }
                        },
                        onRequestNotifications = ::askForNotifications,
                        onOpenLink = ::openExternalLink,
                        onSendMessage = ::openSmsApp,
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshRole()
        foreground = true
    }

    override fun onPause() {
        foreground = false
        super.onPause()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleDialIntent(intent)
    }

    private fun refreshRole() {
        defaultDialer = isDefaultDialer()
    }

    private fun handleDialIntent(intent: Intent) {
        when (intent.action) {
            Intent.ACTION_DIAL, Intent.ACTION_VIEW -> {
                val uri = intent.data
                if (uri?.scheme == "tel") {
                    val number = uri.schemeSpecificPart.orEmpty().take(40)
                    pendingDialDigits = number
                }
                openKeypadSignal++
            }
            Intent.ACTION_CALL_BUTTON -> {
                openKeypadSignal++
            }
        }
    }

    private fun askForNotifications() {
        val permission = Manifest.permission.POST_NOTIFICATIONS
        val prefs = getPreferences(MODE_PRIVATE)
        if (checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED ||
            prefs.getBoolean("asked_for_notifications", false)
        ) return
        prefs.edit().putBoolean("asked_for_notifications", true).apply()
        notificationsLauncher.launch(permission)
    }

    private fun openExternalLink(url: String) {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return
        if (uri.scheme in listOf("http", "https")) {
            runCatching { startActivity(Intent(Intent.ACTION_VIEW, uri)) }
        }
    }

    private fun openSmsApp(number: String) {
        val uri = Uri.fromParts("smsto", number.trim(), null)
        try {
            startActivity(Intent(Intent.ACTION_SENDTO, uri))
        } catch (_: ActivityNotFoundException) {
            // No messaging app installed.
        }
    }
}

@Composable
private fun LivePhoneApp(
    hasRole: Boolean,
    roleAvailable: Boolean,
    foreground: Boolean,
    wallpaperAccent: Boolean,
    onWallpaperAccentChange: (Boolean) -> Unit,
    glassAppearance: GlassAppearance,
    onGlassAppearanceChange: (GlassAppearance) -> Unit,
    dialpadTones: Boolean,
    onChangeDialpadTones: (Boolean) -> Unit,
    keypadHaptics: Boolean,
    onChangeKeypadHaptics: (Boolean) -> Unit,
    initialDialDigits: String?,
    onConsumeDialDigits: () -> Unit,
    openKeypadSignal: Int,
    onRequestRole: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenLink: (String) -> Unit,
    onSendMessage: (String) -> Unit,
) {
    if (!hasRole) {
        RolePromptScreen(
            appName = "Glisscall",
            message = if (roleAvailable) "Set Glisscall as your default phone app to place calls and view call history on this device."
            else "Android calling is unavailable on this device or build.",
            actionLabel = "Set as default phone app",
            available = roleAvailable,
            onRequestRole = onRequestRole,
        )
        return
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val store = remember(context) { CallStore(context.applicationContext) }
    val contactChoices = remember(context) { context.getSharedPreferences("contact_names", Activity.MODE_PRIVATE) }

    var hideContactNames by remember { mutableStateOf(contactChoices.getBoolean("hide_names", false)) }
    var hideContactPhotos by remember { mutableStateOf(contactChoices.getBoolean("hide_photos", false)) }
    var contactsDenied by remember { mutableStateOf(false) }
    var pendingContactsAction by remember { mutableStateOf<String?>(null) }

    var canReadCallLog by remember {
        mutableStateOf(context.checkSelfPermission(Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED)
    }
    var canReadContacts by remember {
        mutableStateOf(context.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED)
    }

    fun setHideNames(hide: Boolean) {
        contactChoices.edit().putBoolean("hide_names", hide).apply()
        hideContactNames = hide
        contactsDenied = false
    }

    fun setHidePhotos(hide: Boolean) {
        contactChoices.edit().putBoolean("hide_photos", hide).apply()
        hideContactPhotos = hide
        contactsDenied = false
    }

    val callLogPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        canReadCallLog = context.checkSelfPermission(Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED
    }
    val contactsPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        canReadContacts = allowed
        if (allowed) {
            when (pendingContactsAction) {
                "names" -> setHideNames(false)
                "photos" -> setHidePhotos(false)
                else -> contactsDenied = false
            }
        } else {
            contactsDenied = true
        }
        pendingContactsAction = null
    }

    LaunchedEffect(foreground) {
        if (foreground) {
            canReadCallLog = context.checkSelfPermission(Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED
            canReadContacts = context.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
            onRequestNotifications()
        }
    }

    val contacts = rememberContactNames(canReadContacts && foreground, context.contentResolver)
    val contactNames = contacts.takeIf { !hideContactNames }
    val contactPhotos = contacts.takeIf { !hideContactPhotos }

    var recents by remember { mutableStateOf<List<RecentCallGroup>>(emptyList()) }
    var recentsLoaded by remember { mutableStateOf(false) }
    var directoryContacts by remember { mutableStateOf<List<ContactDirectoryEntry>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var blockedCache by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
    val callSnapshot by CallController.snapshot.collectAsState()

    LaunchedEffect(store, lifecycle, canReadCallLog) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (!canReadCallLog) {
                recents = emptyList()
                recentsLoaded = true
                return@repeatOnLifecycle
            }
            store.changes().collectLatest {
                val loaded = store.recentCallGroups()
                recents = loaded
                recentsLoaded = true
                store.markMissedCallsRead()
            }
        }
    }

    LaunchedEffect(contacts, canReadContacts, foreground) {
        directoryContacts = if (canReadContacts && foreground && contacts != null) {
            contacts.allContacts()
        } else emptyList()
    }

    LaunchedEffect(recents) {
        val map = mutableMapOf<String, Boolean>()
        for (group in recents.take(40)) {
            if (group.number.isNotBlank()) {
                map[group.number] = store.isBlocked(group.number)
            }
        }
        blockedCache = map
    }

    PhoneHome(
        recents = recents,
        directoryContacts = directoryContacts,
        contactNames = contactNames,
        contactPhotos = contactPhotos,
        hasCallLogPermission = canReadCallLog,
        hasContactsPermission = canReadContacts,
        contactsDenied = contactsDenied,
        recentsLoading = !recentsLoaded,
        error = error,
        activeCall = callSnapshot.primaryCall?.takeIf { it.phase != CallPhase.Disconnected },
        initialDialDigits = initialDialDigits,
        onConsumeDialDigits = onConsumeDialDigits,
        openKeypadSignal = openKeypadSignal,
        wallpaperAccent = wallpaperAccent,
        onWallpaperAccentChange = onWallpaperAccentChange,
        glassAppearance = glassAppearance,
        onGlassAppearanceChange = onGlassAppearanceChange,
        hideContactNames = hideContactNames,
        onChangeHideContactNames = { hide ->
            if (hide) setHideNames(true)
            else if (canReadContacts) setHideNames(false)
            else {
                pendingContactsAction = "names"
                contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
            }
        },
        hideContactPhotos = hideContactPhotos,
        onChangeHideContactPhotos = { hide ->
            if (hide) setHidePhotos(true)
            else if (canReadContacts) setHidePhotos(false)
            else {
                pendingContactsAction = "photos"
                contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
            }
        },
        dialpadTones = dialpadTones,
        onChangeDialpadTones = onChangeDialpadTones,
        keypadHaptics = keypadHaptics,
        onChangeKeypadHaptics = onChangeKeypadHaptics,
        onRequestCallLogPermission = {
            callLogPermissionLauncher.launch(
                arrayOf(Manifest.permission.READ_CALL_LOG, Manifest.permission.WRITE_CALL_LOG, Manifest.permission.CALL_PHONE),
            )
        },
        onRequestContactsPermission = {
            pendingContactsAction = "directory"
            contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
        },
        onPlaceCall = { number, _ ->
            error = store.placeCall(context, number)
        },
        onDialVoicemail = {
            error = store.dialVoicemail(context)
        },
        onSendMessage = onSendMessage,
        onEditContact = { number ->
            scope.launch {
                val lookup = if (canReadContacts && contacts != null) contacts.contactLookupUri(number) else null
                if (!openContactEditor(context, number, lookup)) {
                    error = "Could not open the contacts editor."
                }
            }
        },
        onOpenBlockedNumbers = {
            if (!store.openBlockedNumbers(context)) {
                error = "Blocked numbers settings are unavailable."
            }
        },
        isBlockedProvider = { number -> blockedCache[number] == true },
        onToggleBlock = { number ->
            scope.launch {
                val updated = store.toggleBlocked(number)
                if (updated != null) {
                    blockedCache = blockedCache + (number to updated)
                }
            }
        },
        onDeleteGroup = { group ->
            scope.launch {
                store.deleteRecords(group.records.map { it.id })
            }
        },
        onReturnToCall = {
            context.startActivity(
                Intent(context, CallActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                },
            )
        },
        onOpenLink = onOpenLink,
    )
}

@Composable
private fun DemoPhoneApp(
    wallpaperAccent: Boolean,
    onWallpaperAccentChange: (Boolean) -> Unit,
    glassAppearance: GlassAppearance,
    onGlassAppearanceChange: (GlassAppearance) -> Unit,
    dialpadTones: Boolean,
    onChangeDialpadTones: (Boolean) -> Unit,
    keypadHaptics: Boolean,
    onChangeKeypadHaptics: (Boolean) -> Unit,
    initialDialDigits: String?,
    onConsumeDialDigits: () -> Unit,
    openKeypadSignal: Int,
    onOpenLink: (String) -> Unit,
    onSendMessage: (String) -> Unit,
) {
    var recents by remember { mutableStateOf(sampleRecents()) }
    val directory = remember { sampleContacts() }
    var hideNames by remember { mutableStateOf(false) }
    var hidePhotos by remember { mutableStateOf(false) }
    var blockedSet by remember { mutableStateOf<Set<String>>(emptySet()) }
    var callerMinimised by remember { mutableStateOf(false) }
    var demoKeypadSignal by remember { mutableIntStateOf(0) }
    val snapshot by CallController.snapshot.collectAsState()
    val hasCall = snapshot.primaryCall != null

    LaunchedEffect(snapshot.primaryCall?.id) {
        if (snapshot.primaryCall != null) callerMinimised = false
    }

    Box(Modifier.then(if (hasCall && !callerMinimised) Modifier.clearAndSetSemantics {} else Modifier)) {
        PhoneHome(
            recents = recents,
        directoryContacts = directory,
        contactNames = null,
        contactPhotos = null,
        hasCallLogPermission = true,
        hasContactsPermission = true,
        contactsDenied = false,
        recentsLoading = false,
        error = null,
        activeCall = snapshot.primaryCall?.takeIf { it.phase != CallPhase.Disconnected },
        initialDialDigits = initialDialDigits,
        onConsumeDialDigits = onConsumeDialDigits,
        openKeypadSignal = openKeypadSignal + demoKeypadSignal,
        wallpaperAccent = wallpaperAccent,
        onWallpaperAccentChange = onWallpaperAccentChange,
        glassAppearance = glassAppearance,
        onGlassAppearanceChange = onGlassAppearanceChange,
        hideContactNames = hideNames,
        onChangeHideContactNames = { hideNames = it },
        hideContactPhotos = hidePhotos,
        onChangeHideContactPhotos = { hidePhotos = it },
        dialpadTones = dialpadTones,
        onChangeDialpadTones = onChangeDialpadTones,
        keypadHaptics = keypadHaptics,
        onChangeKeypadHaptics = onChangeKeypadHaptics,
        onRequestCallLogPermission = {},
        onRequestContactsPermission = {},
        onPlaceCall = { number, name ->
            val resolved = name ?: directory.firstOrNull { it.number == number }?.name
            callerMinimised = false
            CallController.startDemoCall(number, resolved)
            val now = System.currentTimeMillis()
            val newRecord = CallRecord(now, number, number, resolved, CallDirection.Outgoing, now, 0L, null, 1, true)
            recents = listOf(
                RecentCallGroup(now, number, number, resolved, CallDirection.Outgoing, now, 1, 0, listOf(newRecord)),
            ) + recents
        },
        onDialVoicemail = {
            callerMinimised = false
            CallController.startDemoCall("*86", "Voicemail")
        },
        onSendMessage = onSendMessage,
        onEditContact = {},
        onOpenBlockedNumbers = null,
        isBlockedProvider = { it in blockedSet },
        onToggleBlock = { number ->
            blockedSet = if (number in blockedSet) blockedSet - number else blockedSet + number
        },
        onDeleteGroup = { group ->
            recents = recents.filterNot { it.id == group.id }
        },
        onReturnToCall = { callerMinimised = false },
        onOpenLink = onOpenLink,
        onPreviewIncomingCall = {
            callerMinimised = false
            CallController.startDemoIncomingCall("+1 (202) 555-0110", "Mira Chen")
        },
    )
    }

    AnimatedVisibility(
        visible = hasCall && !callerMinimised,
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        CallerScreen(
            snapshot = snapshot,
            callerPhoto = null,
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
            onSilenceRinger = {},
            onAddCall = { callerMinimised = true; demoKeypadSignal++ },
            onOpenContacts = { callerMinimised = true },
        )
    }
}

private fun sampleContacts(): List<ContactDirectoryEntry> = listOf(
    ContactDirectoryEntry(1L, null, "Ash Okafor", "+1 (202) 555-0118"),
    ContactDirectoryEntry(2L, null, "Benji Brooks", "+1 (202) 555-0199"),
    ContactDirectoryEntry(3L, null, "Dad", "+1 (202) 555-0113"),
    ContactDirectoryEntry(4L, null, "Emery Cole", "+1 (202) 555-0112"),
    ContactDirectoryEntry(5L, null, "Jules Rivera", "+1 (202) 555-0111"),
    ContactDirectoryEntry(6L, null, "Leah Ross", "+1 (202) 555-0117"),
    ContactDirectoryEntry(7L, null, "Mira Chen", "+1 (202) 555-0110"),
    ContactDirectoryEntry(8L, null, "Nico Baptiste", "+1 (202) 555-0114"),
    ContactDirectoryEntry(9L, null, "Priya Nair", "+1 (202) 555-0198"),
    ContactDirectoryEntry(10L, null, "Rowan Kim", "+1 (202) 555-0119"),
    ContactDirectoryEntry(11L, null, "Samira Patel", "+1 (202) 555-0115"),
)

private fun sampleRecents(): List<RecentCallGroup> {
    val now = System.currentTimeMillis()
    val items = listOf(
        Triple("Mira Chen", "+1 (202) 555-0110", CallDirection.Incoming) to (342L to 2),
        Triple("Jules Rivera", "+1 (202) 555-0111", CallDirection.Missed) to (0L to 1),
        Triple("Emery Cole", "+1 (202) 555-0112", CallDirection.Outgoing) to (128L to 1),
        Triple("Dad", "+1 (202) 555-0113", CallDirection.Incoming) to (615L to 3),
        Triple("Nico Baptiste", "+1 (202) 555-0114", CallDirection.Missed) to (0L to 2),
        Triple("Samira Patel", "+1 (202) 555-0115", CallDirection.Outgoing) to (84L to 1),
        Triple("Studio", "+1 (202) 555-0116", CallDirection.Voicemail) to (47L to 1),
        Triple("Leah Ross", "+1 (202) 555-0117", CallDirection.Incoming) to (203L to 1),
        Triple("Ash Okafor", "+1 (202) 555-0118", CallDirection.Outgoing) to (91L to 1),
        Triple("Rowan Kim", "+1 (202) 555-0119", CallDirection.Rejected) to (0L to 1),
    )
    return items.mapIndexed { index, (meta, extra) ->
        val (name, number, direction) = meta
        val (duration, count) = extra
        val baseTime = now - (index + 1) * (index + 1) * 180_000L
        val records = (0 until count).map { sub ->
            CallRecord(
                id = (index + 1) * 100L + sub,
                number = number,
                formattedNumber = number,
                cachedName = name,
                direction = if (sub == 0) direction else CallDirection.Incoming,
                timestampMs = baseTime - sub * 900_000L,
                durationSec = if (sub == 0) duration else 64L,
                geocodedLocation = "Ottawa, ON",
                presentation = 1,
                isRead = !(direction == CallDirection.Missed && index == 1),
            )
        }
        RecentCallGroup(
            id = (index + 1).toLong(),
            number = number,
            displayNumber = number,
            cachedName = name,
            latestDirection = direction,
            latestTimestampMs = baseTime,
            totalCount = count,
            unreadMissedCount = if (direction == CallDirection.Missed && index == 1) 1 else 0,
            records = records,
        )
    }
}
