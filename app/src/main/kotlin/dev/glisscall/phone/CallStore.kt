package dev.glisscall.phone

import android.Manifest
import android.app.Activity
import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.database.sqlite.SQLiteException
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.BlockedNumberContract
import android.provider.CallLog
import android.telecom.TelecomManager
import android.telephony.PhoneNumberUtils
import android.telephony.TelephonyManager
import dev.gliss.ui.dialablePhoneNumber
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.withContext

internal fun Context.isDefaultDialer(): Boolean = getSystemService(RoleManager::class.java)?.let {
    it.isRoleAvailable(RoleManager.ROLE_DIALER) && it.isRoleHeld(RoleManager.ROLE_DIALER)
} == true

internal class CallStore(private val context: Context) {
    private val resolver = context.contentResolver

    fun changes(): Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        val registered = try {
            resolver.registerContentObserver(CallLog.Calls.CONTENT_URI, true, observer)
            true
        } catch (_: SecurityException) {
            false
        }
        trySend(Unit)
        awaitClose {
            if (registered) {
                runCatching { resolver.unregisterContentObserver(observer) }
            }
        }
    }.conflate()

    suspend fun recentCallGroups(limit: Int = 200): List<RecentCallGroup> = withContext(Dispatchers.IO) {
        if (context.checkSelfPermission(Manifest.permission.READ_CALL_LOG) != PackageManager.PERMISSION_GRANTED) {
            return@withContext emptyList()
        }
        val projection = arrayOf(
            CallLog.Calls._ID,
            CallLog.Calls.NUMBER,
            CallLog.Calls.CACHED_FORMATTED_NUMBER,
            CallLog.Calls.CACHED_NAME,
            CallLog.Calls.TYPE,
            CallLog.Calls.DATE,
            CallLog.Calls.DURATION,
            CallLog.Calls.GEOCODED_LOCATION,
            CallLog.Calls.NUMBER_PRESENTATION,
            CallLog.Calls.IS_READ,
        )
        val records = mutableListOf<CallRecord>()
        try {
            val uri = CallLog.Calls.CONTENT_URI.buildUpon()
                .appendQueryParameter(CallLog.Calls.LIMIT_PARAM_KEY, limit.toString())
                .build()
            resolver.query(uri, projection, null, null, "${CallLog.Calls.DATE} DESC")?.use { cursor ->
                while (cursor.moveToNext()) {
                    ensureActive()
                    val id = cursor.getLong(0)
                    val rawNumber = cursor.getString(1).orEmpty().trim()
                    val presentation = cursor.getInt(8)
                    val formatted = cursor.getString(2)?.takeIf(String::isNotBlank)
                        ?: formatNumberForDisplay(rawNumber, presentation)
                    val cachedName = cursor.getString(3)?.takeIf(String::isNotBlank)
                    val type = mapCallLogType(cursor.getInt(4))
                    val timestampMs = cursor.getLong(5)
                    val durationSec = cursor.getLong(6).coerceAtLeast(0L)
                    val location = cursor.getString(7)?.takeIf(String::isNotBlank)
                    val isRead = cursor.getInt(9) != 0
                    records.add(
                        CallRecord(
                            id = id,
                            number = rawNumber,
                            formattedNumber = formatted,
                            cachedName = cachedName,
                            direction = type,
                            timestampMs = timestampMs,
                            durationSec = durationSec,
                            geocodedLocation = location,
                            presentation = presentation,
                            isRead = isRead,
                        ),
                    )
                }
            }
        } catch (_: SecurityException) {
            return@withContext emptyList()
        } catch (_: SQLiteException) {
            return@withContext emptyList()
        }
        groupCallRecords(records)
    }

    suspend fun markMissedCallsRead(): Boolean = withContext(Dispatchers.IO) {
        if (context.checkSelfPermission(Manifest.permission.WRITE_CALL_LOG) != PackageManager.PERMISSION_GRANTED) {
            return@withContext false
        }
        try {
            val values = ContentValues().apply {
                put(CallLog.Calls.NEW, 0)
                put(CallLog.Calls.IS_READ, 1)
            }
            resolver.update(
                CallLog.Calls.CONTENT_URI,
                values,
                "${CallLog.Calls.TYPE} = ? AND (${CallLog.Calls.IS_READ} = 0 OR ${CallLog.Calls.NEW} = 1)",
                arrayOf(CallLog.Calls.MISSED_TYPE.toString()),
            )
            true
        } catch (_: SecurityException) {
            false
        } catch (_: SQLiteException) {
            false
        }
    }

    suspend fun deleteRecords(ids: List<Long>): Boolean = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext true
        if (context.checkSelfPermission(Manifest.permission.WRITE_CALL_LOG) != PackageManager.PERMISSION_GRANTED) {
            return@withContext false
        }
        try {
            ids.forEach { id ->
                resolver.delete(ContentUris.withAppendedId(CallLog.Calls.CONTENT_URI, id), null, null)
            }
            true
        } catch (_: SecurityException) {
            false
        } catch (_: SQLiteException) {
            false
        }
    }

    fun placeCall(activityOrContext: Context, number: String): String? {
        val cleaned = number.trim().filter { it in '0'..'9' || it == '+' || it == '*' || it == '#' || it == ',' || it == ';' }
        if (cleaned.isBlank()) return "Enter a valid phone number."
        val uri = Uri.fromParts("tel", cleaned, null)
        val telecom = activityOrContext.getSystemService(TelecomManager::class.java)
        if (telecom != null && activityOrContext.checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED) {
            try {
                telecom.placeCall(uri, Bundle())
                return null
            } catch (_: SecurityException) {
                // Fall back to ACTION_DIAL below.
            } catch (_: IllegalArgumentException) {
                return "Could not dial this number."
            }
        }
        val dialIntent = Intent(Intent.ACTION_DIAL, uri).apply {
            if (activityOrContext !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            activityOrContext.startActivity(dialIntent)
            null
        } catch (_: ActivityNotFoundException) {
            "No phone handler is available."
        }
    }

    fun dialVoicemail(context: Context): String? {
        val telephony = context.getSystemService(TelephonyManager::class.java)
        val voicemail = try {
            if (context.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED) {
                telephony?.voiceMailNumber
            } else null
        } catch (_: SecurityException) {
            null
        }
        val uri = if (!voicemail.isNullOrBlank()) {
            Uri.fromParts("tel", voicemail, null)
        } else {
            Uri.parse("voicemail:")
        }
        val telecom = context.getSystemService(TelecomManager::class.java)
        if (telecom != null && context.checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED) {
            try {
                telecom.placeCall(uri, Bundle())
                return null
            } catch (_: SecurityException) {
                // Fallback below.
            } catch (_: IllegalArgumentException) {
                // Fallback below.
            }
        }
        return try {
            context.startActivity(Intent(Intent.ACTION_DIAL, uri).apply {
                if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            null
        } catch (_: ActivityNotFoundException) {
            "Voicemail number is not configured."
        }
    }

    fun openBlockedNumbers(context: Context): Boolean {
        val telecom = context.getSystemService(TelecomManager::class.java) ?: return false
        return try {
            val intent = telecom.createManageBlockedNumbersIntent()
            if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    suspend fun isBlocked(number: String): Boolean = withContext(Dispatchers.IO) {
        val dialled = dialablePhoneNumber(number) ?: return@withContext false
        try {
            if (!BlockedNumberContract.canCurrentUserBlockNumbers(context)) return@withContext false
            BlockedNumberContract.isBlocked(context, dialled)
        } catch (_: SecurityException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    suspend fun toggleBlocked(number: String): Boolean? = withContext(Dispatchers.IO) {
        val dialled = dialablePhoneNumber(number) ?: return@withContext null
        try {
            if (!BlockedNumberContract.canCurrentUserBlockNumbers(context)) return@withContext null
            val currentlyBlocked = BlockedNumberContract.isBlocked(context, dialled)
            if (currentlyBlocked) {
                BlockedNumberContract.unblock(context, dialled)
                false
            } else {
                val values = ContentValues().apply {
                    put(BlockedNumberContract.BlockedNumbers.COLUMN_ORIGINAL_NUMBER, dialled)
                }
                resolver.insert(BlockedNumberContract.BlockedNumbers.CONTENT_URI, values)
                true
            }
        } catch (_: SecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}

internal fun mapCallLogType(type: Int): CallDirection = when (type) {
    CallLog.Calls.INCOMING_TYPE, CallLog.Calls.ANSWERED_EXTERNALLY_TYPE -> CallDirection.Incoming
    CallLog.Calls.OUTGOING_TYPE -> CallDirection.Outgoing
    CallLog.Calls.MISSED_TYPE -> CallDirection.Missed
    CallLog.Calls.VOICEMAIL_TYPE -> CallDirection.Voicemail
    CallLog.Calls.REJECTED_TYPE -> CallDirection.Rejected
    CallLog.Calls.BLOCKED_TYPE -> CallDirection.Blocked
    else -> CallDirection.Incoming
}

internal fun formatNumberForDisplay(number: String, presentation: Int = CallLog.Calls.PRESENTATION_ALLOWED): String = when {
    presentation == CallLog.Calls.PRESENTATION_RESTRICTED -> "Private number"
    presentation == CallLog.Calls.PRESENTATION_PAYPHONE -> "Payphone"
    presentation == CallLog.Calls.PRESENTATION_UNKNOWN || number.isBlank() -> "Unknown caller"
    else -> PhoneNumberUtils.formatNumber(number, Locale.getDefault().country) ?: number
}

internal fun groupCallRecords(records: List<CallRecord>): List<RecentCallGroup> {
    if (records.isEmpty()) return emptyList()
    val groups = mutableListOf<RecentCallGroup>()
    var bucket = mutableListOf<CallRecord>()

    fun flush() {
        if (bucket.isEmpty()) return
        val first = bucket.first()
        groups.add(
            RecentCallGroup(
                id = first.id,
                number = first.number,
                displayNumber = first.formattedNumber,
                cachedName = bucket.firstNotNullOfOrNull { it.cachedName },
                latestDirection = first.direction,
                latestTimestampMs = first.timestampMs,
                totalCount = bucket.size,
                unreadMissedCount = bucket.count { it.direction == CallDirection.Missed && !it.isRead },
                records = bucket.toList(),
            ),
        )
        bucket = mutableListOf()
    }

    for (record in records) {
        val previous = bucket.lastOrNull()
        val sameKey = previous != null &&
            previous.number.isNotBlank() &&
            previous.number == record.number &&
            (previous.direction == CallDirection.Missed) == (record.direction == CallDirection.Missed) &&
            (previous.direction == CallDirection.Blocked) == (record.direction == CallDirection.Blocked)
        if (!sameKey) flush()
        bucket.add(record)
    }
    flush()
    return groups
}

internal fun formatDuration(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    val hrs = safe / 3600L
    val mins = (safe % 3600L) / 60L
    val secs = safe % 60L
    return if (hrs > 0L) "%d:%02d:%02d".format(Locale.ROOT, hrs, mins, secs)
    else "%02d:%02d".format(Locale.ROOT, mins, secs)
}

internal fun t9DigitSignature(text: String): String = buildString(text.length) {
    for (ch in text.lowercase(Locale.ROOT)) {
        when (ch) {
            'a', 'b', 'c' -> append('2')
            'd', 'e', 'f' -> append('3')
            'g', 'h', 'i' -> append('4')
            'j', 'k', 'l' -> append('5')
            'm', 'n', 'o' -> append('6')
            'p', 'q', 'r', 's' -> append('7')
            't', 'u', 'v' -> append('8')
            'w', 'x', 'y', 'z' -> append('9')
            in '0'..'9' -> append(ch)
        }
    }
}
