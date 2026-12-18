package com.example.data.calendar

import com.example.core.DockLog
import android.Manifest
import android.content.BroadcastReceiver
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.CalendarContract
import android.util.Log
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext

enum class AccountProviderBadge(val label: String) {
    GMAIL("Gmail / Google"),
    OUTLOOK("Microsoft Outlook"),
    SYSTEM("Device Calendar")
}

data class UnifiedScheduleItem(
    val id: String,
    val title: String,
    val accountName: String,
    val calendarDisplayName: String,
    val providerBadge: AccountProviderBadge,
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val location: String,
    val isAllDay: Boolean = false,
    val isCustomLocalItem: Boolean = false,
    val localEntityId: Long? = null,
    val isCompleted: Boolean = false,
    /** Event notes/body from the provider (used to find join links). */
    val description: String = "",
    /** Google Meet / Teams / Zoom / Webex link, if one was found. */
    val joinUrl: String? = null,
    /** Other accounts that hold the same event (same invite sent to several addresses). */
    val alsoInAccounts: List<String> = emptyList(),
    /** Stable underlying CalendarContract EVENT_ID (or local entity ID) so reschedules can be tracked across time changes. */
    val sourceEventId: Long? = null
)

data class RescheduledMeetingChange(
    val previous: UnifiedScheduleItem,
    val updated: UnifiedScheduleItem
)

data class UpdatedMeetingChange(
    val previous: UnifiedScheduleItem,
    val updated: UnifiedScheduleItem
)

/**
 * Summary of what changed between two calendar snapshots (e.g. when a meeting is edited,
 * rescheduled to a new time slot, or cancelled/deleted).
 */
data class CalendarScheduleDiff(
    val rescheduled: List<RescheduledMeetingChange> = emptyList(),
    val updated: List<UpdatedMeetingChange> = emptyList(),
    val cancelled: List<UnifiedScheduleItem> = emptyList(),
    val added: List<UnifiedScheduleItem> = emptyList()
) {
    val hasChanges: Boolean
        get() = rescheduled.isNotEmpty() || updated.isNotEmpty() || cancelled.isNotEmpty() || added.isNotEmpty()

    val hasModifiedOrCancelledMeetings: Boolean
        get() = rescheduled.isNotEmpty() || updated.isNotEmpty() || cancelled.isNotEmpty()

    fun formatBannerSummary(use24Hour: Boolean = false): String? {
        if (!hasChanges) return null
        val fmt = SimpleDateFormat(if (use24Hour) "HH:mm" else "h:mm a", Locale.US)
        return when {
            cancelled.isNotEmpty() -> {
                val first = cancelled.first()
                val extra = if (cancelled.size > 1) " (+${cancelled.size - 1} more)" else ""
                "Calendar auto-refreshed • Cancelled: ${first.title}$extra"
            }
            rescheduled.isNotEmpty() -> {
                val first = rescheduled.first()
                val newTime = fmt.format(Date(first.updated.startTimeMillis))
                val extra = if (rescheduled.size > 1) " (+${rescheduled.size - 1} more)" else ""
                "Calendar auto-refreshed • Rescheduled: ${first.updated.title} → $newTime$extra"
            }
            updated.isNotEmpty() -> {
                val first = updated.first()
                val extra = if (updated.size > 1) " (+${updated.size - 1} more)" else ""
                "Calendar auto-refreshed • Updated: ${first.updated.title}$extra"
            }
            added.isNotEmpty() -> {
                val first = added.first()
                val startText = if (first.isAllDay) "All day" else fmt.format(Date(first.startTimeMillis))
                val extra = if (added.size > 1) " (+${added.size - 1} more)" else ""
                "Calendar auto-refreshed • Added: ${first.title} ($startText)$extra"
            }
            else -> null
        }
    }
}

class NativeCalendarReader(private val context: Context) {

    /** Last query error, or null if the last query succeeded. */
    @Volatile
    var lastError: String? = null
        private set

    fun hasCalendarPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Emits whenever any calendar on the device changes (new invite synced, meeting edited,
     * rescheduled, or cancelled). Observes both [ContentObserver] across CalendarContract URIs
     * and system [Intent.ACTION_PROVIDER_CHANGED] / time-change broadcasts.
     */
    fun observeCalendarChanges(): Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }

            override fun onChange(selfChange: Boolean, uri: Uri?) {
                trySend(Unit)
            }
        }
        val urisToWatch = listOf(
            CalendarContract.CONTENT_URI,
            CalendarContract.Events.CONTENT_URI,
            CalendarContract.Instances.CONTENT_URI,
            CalendarContract.Attendees.CONTENT_URI,
            CalendarContract.Calendars.CONTENT_URI
        )
        for (uri in urisToWatch) {
            try {
                context.contentResolver.registerContentObserver(uri, true, observer)
            } catch (e: SecurityException) {
                Log.w(TAG, "Cannot observe calendar URI $uri", e)
            } catch (e: Exception) {
                Log.w(TAG, "Error registering observer for $uri", e)
            }
        }

        val providerReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                trySend(Unit)
            }
        }
        var receiverRegistered = false
        var timeReceiverRegistered = false
        val timeReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                trySend(Unit)
            }
        }
        try {
            val providerFilter = IntentFilter(Intent.ACTION_PROVIDER_CHANGED).apply {
                addDataScheme("content")
                addDataAuthority(CalendarContract.AUTHORITY, null)
            }
            context.registerReceiver(providerReceiver, providerFilter)
            receiverRegistered = true
        } catch (e: Exception) {
            Log.w(TAG, "Cannot register calendar provider broadcast receiver", e)
        }
        try {
            val timeFilter = IntentFilter().apply {
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
                addAction(Intent.ACTION_DATE_CHANGED)
            }
            context.registerReceiver(timeReceiver, timeFilter)
            timeReceiverRegistered = true
        } catch (e: Exception) {
            Log.w(TAG, "Cannot register time change broadcast receiver", e)
        }

        awaitClose {
            try {
                context.contentResolver.unregisterContentObserver(observer)
            } catch (e: Exception) {
                DockLog.d("calendar", "Calendar observer already unregistered", "error" to e.toString())
            }
            if (receiverRegistered) {
                try {
                    context.unregisterReceiver(providerReceiver)
                } catch (e: Exception) {
                    DockLog.d("calendar", "Calendar provider receiver already unregistered", "error" to e.toString())
                }
            }
            if (timeReceiverRegistered) {
                try {
                    context.unregisterReceiver(timeReceiver)
                } catch (e: Exception) {
                    DockLog.d("calendar", "Time-change receiver already unregistered", "error" to e.toString())
                }
            }
        }
    }

    suspend fun queryUpcomingSystemEvents(windowHours: Int = 48): List<UnifiedScheduleItem> =
        withContext(Dispatchers.IO) {
            if (!hasCalendarPermission()) {
                lastError = null
                return@withContext emptyList()
            }

            val results = mutableListOf<UnifiedScheduleItem>()
            val now = System.currentTimeMillis()
            // Look back 24h so all-day events (stored as UTC midnight) are not missed.
            val startRange = now - (24 * 60 * 60 * 1000L)
            val endRange = now + (windowHours * 60 * 60 * 1000L)

            val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
            ContentUris.appendId(builder, startRange)
            ContentUris.appendId(builder, endRange)

            val projection = arrayOf(
                CalendarContract.Instances.EVENT_ID,
                CalendarContract.Instances.TITLE,
                CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.END,
                CalendarContract.Instances.EVENT_LOCATION,
                CalendarContract.Instances.DESCRIPTION,
                CalendarContract.Instances.ALL_DAY,
                CalendarContract.Instances.STATUS,
                CalendarContract.Instances.SELF_ATTENDEE_STATUS,
                CalendarContract.Instances.VISIBLE,
                CalendarContract.Events.DELETED,
                CalendarContract.Calendars.ACCOUNT_NAME,
                CalendarContract.Calendars.ACCOUNT_TYPE,
                CalendarContract.Instances.CALENDAR_DISPLAY_NAME
            )

            try {
                context.contentResolver.query(
                    builder.build(),
                    projection,
                    null,
                    null,
                    "${CalendarContract.Instances.BEGIN} ASC"
                )?.use { cursor ->
                    val idIdx = cursor.getColumnIndex(CalendarContract.Instances.EVENT_ID)
                    val titleIdx = cursor.getColumnIndex(CalendarContract.Instances.TITLE)
                    val beginIdx = cursor.getColumnIndex(CalendarContract.Instances.BEGIN)
                    val endIdx = cursor.getColumnIndex(CalendarContract.Instances.END)
                    val locIdx = cursor.getColumnIndex(CalendarContract.Instances.EVENT_LOCATION)
                    val descIdx = cursor.getColumnIndex(CalendarContract.Instances.DESCRIPTION)
                    val allDayIdx = cursor.getColumnIndex(CalendarContract.Instances.ALL_DAY)
                    val statusIdx = cursor.getColumnIndex(CalendarContract.Instances.STATUS)
                    val selfStatusIdx = cursor.getColumnIndex(CalendarContract.Instances.SELF_ATTENDEE_STATUS)
                    val visibleIdx = cursor.getColumnIndex(CalendarContract.Instances.VISIBLE)
                    val deletedIdx = cursor.getColumnIndex(CalendarContract.Events.DELETED)
                    val accNameIdx = cursor.getColumnIndex(CalendarContract.Calendars.ACCOUNT_NAME)
                    val accTypeIdx = cursor.getColumnIndex(CalendarContract.Calendars.ACCOUNT_TYPE)
                    val calNameIdx = cursor.getColumnIndex(CalendarContract.Instances.CALENDAR_DISPLAY_NAME)

                    while (cursor.moveToNext()) {
                        // Skip soft-deleted events, cancelled events, declined invites, and hidden calendars.
                        if (deletedIdx >= 0 && !cursor.isNull(deletedIdx) && cursor.getInt(deletedIdx) != 0) {
                            continue
                        }
                        if (statusIdx >= 0 && !cursor.isNull(statusIdx) &&
                            cursor.getInt(statusIdx) == CalendarContract.Events.STATUS_CANCELED
                        ) continue
                        if (selfStatusIdx >= 0 && !cursor.isNull(selfStatusIdx) &&
                            cursor.getInt(selfStatusIdx) == CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED
                        ) continue
                        if (visibleIdx >= 0 && !cursor.isNull(visibleIdx) && cursor.getInt(visibleIdx) == 0) continue

                        val eventId = if (idIdx >= 0) cursor.getLong(idIdx) else 0L
                        val rawTitle = (if (titleIdx >= 0) cursor.getString(titleIdx) else null)
                            ?.takeIf { it.isNotBlank() } ?: "Scheduled Event"
                        if (isCancelledEventTitle(rawTitle)) continue

                        val rawBegin = if (beginIdx >= 0) cursor.getLong(beginIdx) else now
                        val rawEnd = if (endIdx >= 0) cursor.getLong(endIdx) else (rawBegin + 3600_000L)
                        val location = (if (locIdx >= 0) cursor.getString(locIdx) else null).orEmpty()
                        val description = (if (descIdx >= 0) cursor.getString(descIdx) else null).orEmpty()
                        val allDay = (if (allDayIdx >= 0) cursor.getInt(allDayIdx) else 0) == 1
                        val accountName = (if (accNameIdx >= 0) cursor.getString(accNameIdx) else null).orEmpty()
                        val accountType = (if (accTypeIdx >= 0) cursor.getString(accTypeIdx) else null).orEmpty()
                        val calName = (if (calNameIdx >= 0) cursor.getString(calNameIdx) else null).orEmpty()

                        // All-day instances are stored as UTC midnights; shift them to local midnights
                        // so they land on the right day in every time zone.
                        val begin = if (allDay) utcMidnightToLocalMidnight(rawBegin) else rawBegin
                        val end = if (allDay) utcMidnightToLocalMidnight(rawEnd) else rawEnd
                        if (end < now - (2 * 60 * 60 * 1000L)) continue

                        val badge = classifyProvider(accountName, accountType, calName)

                        results.add(
                            UnifiedScheduleItem(
                                id = "sys_${eventId}_$begin",
                                title = rawTitle,
                                accountName = accountName.ifBlank { "Device Account" },
                                calendarDisplayName = calName.ifBlank { badge.label },
                                providerBadge = badge,
                                startTimeMillis = begin,
                                endTimeMillis = end,
                                location = location,
                                isAllDay = allDay,
                                isCustomLocalItem = false,
                                description = description,
                                joinUrl = MeetingLinks.find(location, description),
                                sourceEventId = eventId.takeIf { it > 0L }
                            )
                        )
                    }
                }
                lastError = null
            } catch (e: SecurityException) {
                Log.w(TAG, "Calendar permission revoked during query", e)
                lastError = "Calendar permission was revoked"
                return@withContext emptyList()
            } catch (e: Exception) {
                Log.e(TAG, "Calendar query failed", e)
                lastError = e.message ?: "Calendar query failed"
                return@withContext emptyList()
            }

            deduplicate(results)
        }

    fun getSyncedCalendarAccountsSummary(): List<Pair<String, AccountProviderBadge>> {
        if (!hasCalendarPermission()) return emptyList()
        val accounts = linkedMapOf<String, AccountProviderBadge>()
        val projection = arrayOf(
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.ACCOUNT_TYPE,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME
        )
        try {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                null,
                null,
                null
            )?.use { cursor ->
                val nameIdx = cursor.getColumnIndex(CalendarContract.Calendars.ACCOUNT_NAME)
                val typeIdx = cursor.getColumnIndex(CalendarContract.Calendars.ACCOUNT_TYPE)
                val dispIdx = cursor.getColumnIndex(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    val accName = (if (nameIdx >= 0) cursor.getString(nameIdx) else null).orEmpty()
                    val accType = (if (typeIdx >= 0) cursor.getString(typeIdx) else null).orEmpty()
                    val disp = (if (dispIdx >= 0) cursor.getString(dispIdx) else null).orEmpty()
                    if (accName.isNotBlank()) {
                        accounts[accName] = classifyProvider(accName, accType, disp)
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to list calendar accounts", e)
        }
        return accounts.entries.map { it.key to it.value }
    }

    companion object {
        private const val TAG = "NativeCalendarReader"

        private val CANCELLED_PREFIXES = listOf(
            "canceled:",
            "cancelled:",
            "[canceled]",
            "[cancelled]",
            "(canceled)",
            "(cancelled)"
        )

        /**
         * Returns true when a calendar provider marks an invite as cancelled in its subject/title
         * (e.g. `"Canceled: Weekly Sync"` or `"Cancelled: Design Review"`).
         */
        fun isCancelledEventTitle(title: String): Boolean {
            val normalized = title.trim().lowercase(Locale.US)
            return CANCELLED_PREFIXES.any { normalized.startsWith(it) }
        }

        /**
         * Computes a structured diff between [previous] and [current] schedule snapshots so the app
         * can immediately detect when a meeting was changed, rescheduled, or cancelled.
         */
        fun computeScheduleDiff(
            previous: List<UnifiedScheduleItem>,
            current: List<UnifiedScheduleItem>,
            nowMillis: Long = System.currentTimeMillis()
        ): CalendarScheduleDiff {
            if (previous.isEmpty() && current.isEmpty()) return CalendarScheduleDiff()

            val matchedPrevIds = mutableSetOf<String>()
            val matchedCurrIds = mutableSetOf<String>()
            val rescheduled = mutableListOf<RescheduledMeetingChange>()
            val updated = mutableListOf<UpdatedMeetingChange>()

            // 1. Exact ID match (same event ID and start time, or same local entity ID)
            val prevById = previous.associateBy { it.id }
            for (curr in current) {
                val prev = prevById[curr.id] ?: continue
                matchedPrevIds += prev.id
                matchedCurrIds += curr.id
                if (prev.startTimeMillis != curr.startTimeMillis || prev.endTimeMillis != curr.endTimeMillis) {
                    rescheduled += RescheduledMeetingChange(prev, curr)
                } else if (
                    prev.title != curr.title ||
                    prev.location != curr.location ||
                    prev.joinUrl != curr.joinUrl
                ) {
                    updated += UpdatedMeetingChange(prev, curr)
                }
            }

            // 2. Match remaining items by stable sourceEventId or localEntityId (rescheduled to a new start time!)
            val unmatchedPrev = previous.filter { it.id !in matchedPrevIds }.toMutableList()
            val unmatchedCurr = current.filter { it.id !in matchedCurrIds }.toMutableList()

            val currIter = unmatchedCurr.iterator()
            while (currIter.hasNext()) {
                val curr = currIter.next()
                val matchByIdentity = unmatchedPrev.firstOrNull { prev ->
                    (curr.sourceEventId != null && curr.sourceEventId == prev.sourceEventId) ||
                        (curr.localEntityId != null && curr.localEntityId == prev.localEntityId)
                } ?: unmatchedPrev.firstOrNull { prev ->
                    // Or same normalized title + accountName rescheduled to a different time
                    prev.title.trim().equals(curr.title.trim(), ignoreCase = true) &&
                        prev.accountName.equals(curr.accountName, ignoreCase = true)
                }

                if (matchByIdentity != null) {
                    unmatchedPrev.remove(matchByIdentity)
                    currIter.remove()
                    matchedPrevIds += matchByIdentity.id
                    matchedCurrIds += curr.id
                    if (
                        matchByIdentity.startTimeMillis != curr.startTimeMillis ||
                        matchByIdentity.endTimeMillis != curr.endTimeMillis
                    ) {
                        rescheduled += RescheduledMeetingChange(matchByIdentity, curr)
                    } else if (
                        matchByIdentity.title != curr.title ||
                        matchByIdentity.location != curr.location ||
                        matchByIdentity.joinUrl != curr.joinUrl
                    ) {
                        updated += UpdatedMeetingChange(matchByIdentity, curr)
                    }
                }
            }

            // 3. Remaining unmatched previous items whose endTimeMillis is still in the future (or within last 5m)
            //    were cancelled / removed rather than naturally expiring in the past.
            val cancelled = unmatchedPrev.filter { prev ->
                !prev.isCompleted && prev.endTimeMillis > nowMillis - 5 * 60_000L
            }

            // 4. Remaining unmatched current items are newly added meetings.
            val added = unmatchedCurr.toList()

            return CalendarScheduleDiff(
                rescheduled = rescheduled,
                updated = updated,
                cancelled = cancelled,
                added = added
            )
        }

        fun classifyProvider(
            accountName: String,
            accountType: String,
            calendarName: String
        ): AccountProviderBadge {
            val combined = "${accountName.lowercase()} ${accountType.lowercase()} ${calendarName.lowercase()}"
            return when {
                combined.contains("outlook") ||
                    combined.contains("microsoft") ||
                    combined.contains("hotmail") ||
                    combined.contains("live.com") ||
                    combined.contains("office365") ||
                    combined.contains("exchange") -> AccountProviderBadge.OUTLOOK
                combined.contains("gmail") ||
                    combined.contains("com.google") ||
                    combined.contains("google") -> AccountProviderBadge.GMAIL
                else -> AccountProviderBadge.SYSTEM
            }
        }

        /**
         * Merges copies of the same meeting that appear in several accounts (e.g. an invite sent
         * to both a Gmail and an Outlook address). The first copy is kept; the others are listed
         * in [UnifiedScheduleItem.alsoInAccounts]. A join link from any copy is preserved.
         */
        fun deduplicate(items: List<UnifiedScheduleItem>): List<UnifiedScheduleItem> {
            return items
                .filterNot { isCancelledEventTitle(it.title) }
                .groupBy { Triple(it.title.trim().lowercase(), it.startTimeMillis, it.endTimeMillis) }
                .values
                .map { copies ->
                    val primary = copies.first()
                    if (copies.size == 1) {
                        primary
                    } else {
                        primary.copy(
                            joinUrl = primary.joinUrl ?: copies.firstNotNullOfOrNull { it.joinUrl },
                            alsoInAccounts = copies.drop(1)
                                .map { it.accountName }
                                .filter { it != primary.accountName }
                                .distinct()
                        )
                    }
                }
                .sortedBy { it.startTimeMillis }
        }

        private fun utcMidnightToLocalMidnight(utcMillis: Long): Long {
            val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcMillis }
            return Calendar.getInstance().apply {
                clear()
                set(
                    utc.get(Calendar.YEAR),
                    utc.get(Calendar.MONTH),
                    utc.get(Calendar.DAY_OF_MONTH),
                    0,
                    0,
                    0
                )
            }.timeInMillis
        }
    }
}

