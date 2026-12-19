package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.calendar.AccountProviderBadge
import com.example.data.calendar.MeetingLinks
import com.example.data.calendar.UnifiedScheduleItem
import com.example.ui.components.chrono.CapsuleButton
import com.example.ui.components.chrono.DockPageHeader
import com.example.ui.components.chrono.HeaderIconButton
import com.example.ui.components.chrono.PagePanel
import com.example.ui.components.chrono.ScheduleDay
import com.example.ui.components.chrono.clockText
import com.example.ui.components.chrono.currentOrNext
import com.example.ui.components.chrono.groupScheduleByDay
import com.example.ui.components.chrono.isLive
import com.example.ui.components.chrono.relativeWhen
import com.example.ui.components.chrono.timeRange
import com.example.ui.components.ios.IosColors
import com.example.ui.components.ios.IosSegmentedControl
import com.example.ui.components.ios.IosType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Calendar colour and short name for each source, as Apple Calendar shows them. */
internal fun sourceColor(item: UnifiedScheduleItem): Color = when {
    item.isCustomLocalItem -> IosColors.orange
    item.providerBadge == AccountProviderBadge.GMAIL -> IosColors.tint
    item.providerBadge == AccountProviderBadge.OUTLOOK -> IosColors.teal
    else -> IosColors.green
}

internal fun sourceName(item: UnifiedScheduleItem): String = when {
    item.isCustomLocalItem -> "Dock"
    item.providerBadge == AccountProviderBadge.GMAIL -> "Google"
    item.providerBadge == AccountProviderBadge.OUTLOOK -> "Outlook"
    else -> item.calendarDisplayName.ifBlank { "Calendar" }
}

private val FilterOptions = listOf<Pair<String, AccountProviderBadge?>>(
    "All" to null,
    "Google" to AccountProviderBadge.GMAIL,
    "Outlook" to AccountProviderBadge.OUTLOOK,
    "Dock" to AccountProviderBadge.SYSTEM
)

/**
 * Calendar & Schedule page in the style of Apple Calendar's list view: an "Up next" card with
 * a Join button, quick time blocks, and the agenda grouped by day with calendar colours.
 */
@Composable
fun CalendarSchedulePage(
    isLandscape: Boolean,
    currentTimeMillis: Long,
    use24Hour: Boolean,
    calendarPermissionGranted: Boolean,
    scheduleItems: List<UnifiedScheduleItem>,
    autoRefreshBanner: String?,
    onDismissAutoRefreshBanner: () -> Unit,
    selectedFilter: AccountProviderBadge?,
    onSelectFilter: (AccountProviderBadge?) -> Unit,
    onBackToClock: () -> Unit,
    onOpenChronoScreen: () -> Unit,
    onOpenAddMeeting: () -> Unit,
    onQuickStartMeetingNow: () -> Unit,
    onQuickScheduleActivity: (AiToyActivity) -> Unit,
    onRequestOrRefreshCalendar: () -> Unit,
    onToggleCompleted: (UnifiedScheduleItem) -> Unit,
    onRescheduleItem: (UnifiedScheduleItem, Int) -> Unit,
    onDeleteItem: (UnifiedScheduleItem) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val days = groupScheduleByDay(scheduleItems, currentTimeMillis)
    val next = currentOrNext(scheduleItems, currentTimeMillis)
    val filterIndex = FilterOptions.indexOfFirst { it.second == selectedFilter }.coerceAtLeast(0)
    val today = SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(Date(currentTimeMillis))

    Column(
        modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .testTag("meeting_schedules_page"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        DockPageHeader(
            title = "Calendar & Schedule",
            subtitle = today,
            clockText = clockText(currentTimeMillis, use24Hour),
            onBack = onBackToClock,
            isLandscape = isLandscape,
            backTag = "btn_back_to_clock",
            centerWidth = 300.dp,
            center = {
                IosSegmentedControl(
                    options = FilterOptions.map { it.first },
                    selectedIndex = filterIndex,
                    onSelect = { onSelectFilter(FilterOptions[it].second) },
                    modifier = Modifier.testTag("schedule_filter")
                )
            }
        ) {
            HeaderIconButton(Icons.Default.Add, "New event", onOpenAddMeeting, Modifier.testTag("btn_add_meeting_page"), tint = IosColors.red)
            HeaderIconButton(Icons.Default.Refresh, "Refresh calendars", onRequestOrRefreshCalendar, Modifier.testTag("btn_refresh_meeting_page"))
            HeaderIconButton(Icons.Default.Alarm, "Alarms, Timer & Focus", onOpenChronoScreen, Modifier.testTag("btn_open_chrono_from_schedules"))
            HeaderIconButton(Icons.Default.Tune, "Settings", onOpenSettings)
        }

        if (!autoRefreshBanner.isNullOrBlank()) {
            Notice(autoRefreshBanner, onDismissAutoRefreshBanner)
        }

        val upNext: @Composable () -> Unit = {
            UpNextCard(next, currentTimeMillis, use24Hour, calendarPermissionGranted, onRequestOrRefreshCalendar)
        }
        val quickAdd: @Composable () -> Unit = {
            QuickBlocks(onOpenAddMeeting, onQuickStartMeetingNow, onQuickScheduleActivity)
        }

        if (isLandscape) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                PagePanel(Modifier.weight(0.4f).fillMaxHeight()) {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        upNext()
                        quickAdd()
                    }
                }
                PagePanel(Modifier.weight(0.6f).fillMaxHeight()) {
                    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        agenda(days, currentTimeMillis, use24Hour, calendarPermissionGranted, onRequestOrRefreshCalendar, onOpenAddMeeting, onToggleCompleted, onRescheduleItem, onDeleteItem)
                    }
                }
            }
        } else {
            LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                item(key = "upnext") { PagePanel(Modifier.fillMaxWidth()) { upNext() } }
                item(key = "quick") { quickAdd() }
                agenda(days, currentTimeMillis, use24Hour, calendarPermissionGranted, onRequestOrRefreshCalendar, onOpenAddMeeting, onToggleCompleted, onRescheduleItem, onDeleteItem)
            }
        }
    }
}

@Composable
private fun Notice(text: String, onDismiss: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(IosColors.cell)
            .padding(start = 14.dp)
            .testTag("calendar_auto_refresh_banner"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Refresh, contentDescription = null, tint = IosColors.tint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, style = IosType.subhead, color = IosColors.label, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
        Box(
            Modifier.size(48.dp).clickable(role = Role.Button, onClick = onDismiss).semantics { contentDescription = "Dismiss" },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Close, contentDescription = null, tint = IosColors.secondaryLabel, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun UpNextCard(
    item: UnifiedScheduleItem?,
    nowMillis: Long,
    use24Hour: Boolean,
    calendarPermissionGranted: Boolean,
    onRequestOrRefreshCalendar: () -> Unit
) {
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth().testTag("up_next_card"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (item == null) {
            SectionLabel("UP NEXT")
            Text("Nothing else today", style = IosType.title.copy(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold), color = IosColors.label)
            Text(
                if (calendarPermissionGranted) "Your calendar is clear. Add an event or block some time below."
                else "Only events made on the dock are shown while calendar access is off.",
                style = IosType.subhead,
                color = IosColors.secondaryLabel
            )
            return@Column
        }
        val live = isLive(item, nowMillis)
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (live) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(IosColors.red))
                Spacer(Modifier.width(6.dp))
            }
            SectionLabel(if (live) "NOW" else "UP NEXT", color = if (live) IosColors.red else IosColors.secondaryLabel)
        }
        Text(
            item.title.ifBlank { "Untitled event" },
            style = IosType.title.copy(fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold),
            color = IosColors.label,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            "${timeRange(item, use24Hour)} · ${relativeWhen(item, nowMillis, use24Hour)}",
            style = IosType.body,
            color = if (live) IosColors.red else IosColors.label
        )
        val detail = listOfNotNull(
            item.location.takeIf { it.isNotBlank() && !it.contains("http") },
            sourceName(item)
        ).joinToString(" · ")
        Text(detail, style = IosType.subhead, color = IosColors.secondaryLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
        val joinUrl = item.joinUrl
        if (joinUrl != null && !item.isCompleted) {
            Spacer(Modifier.height(6.dp))
            Box(
                Modifier
                    .heightIn(min = 48.dp)
                    .widthIn(min = 180.dp)
                    .clip(CircleShape)
                    .background(IosColors.green)
                    .clickable(role = Role.Button) {
                        if (!MeetingLinks.open(context, joinUrl)) {
                            Toast.makeText(context, "No app found to open this meeting link", Toast.LENGTH_SHORT).show()
                        }
                    }
                    .padding(horizontal = 22.dp)
                    .testTag("btn_join_meeting"),
                contentAlignment = Alignment.Center
            ) {
                Text("Join ${MeetingLinks.platformLabel(joinUrl)}", style = IosType.body.copy(fontWeight = FontWeight.SemiBold), color = Color.Black)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickBlocks(
    onOpenAddMeeting: () -> Unit,
    onQuickStartMeetingNow: () -> Unit,
    onQuickScheduleActivity: (AiToyActivity) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel("BLOCK TIME")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CapsuleButton("New event", onClick = onOpenAddMeeting, icon = Icons.Default.Add, color = IosColors.red, modifier = Modifier.testTag("btn_new_event"))
            CapsuleButton("Meeting now", onClick = onQuickStartMeetingNow, color = IosColors.label, modifier = Modifier.testTag("btn_meeting_now"))
            listOf(AiToyActivity.EATING to "Lunch", AiToyActivity.GYM to "Gym", AiToyActivity.SLEEPING to "Sleep").forEach { (act, label) ->
                CapsuleButton(label, onClick = { onQuickScheduleActivity(act) }, color = IosColors.label, modifier = Modifier.testTag("btn_block_${label.lowercase()}"))
            }
        }
        Text("Adds a block to the dock's schedule starting now.", style = IosType.footnote, color = IosColors.secondaryLabel)
    }
}

@Composable
private fun SectionLabel(text: String, color: Color = IosColors.secondaryLabel) {
    Text(text, style = IosType.footnote.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp), color = color, modifier = Modifier.semantics { heading() })
}

private fun LazyListScope.agenda(
    days: List<ScheduleDay>,
    nowMillis: Long,
    use24Hour: Boolean,
    calendarPermissionGranted: Boolean,
    onRequestOrRefreshCalendar: () -> Unit,
    onOpenAddMeeting: () -> Unit,
    onToggleCompleted: (UnifiedScheduleItem) -> Unit,
    onRescheduleItem: (UnifiedScheduleItem, Int) -> Unit,
    onDeleteItem: (UnifiedScheduleItem) -> Unit
) {
    if (!calendarPermissionGranted) {
        item(key = "access") {
            AgendaMessage(
                icon = Icons.Default.CalendarMonth,
                title = "Calendar access is off",
                body = "Allow access to show your Google, Outlook and phone calendars here.",
                action = "Allow access",
                onAction = onRequestOrRefreshCalendar,
                tag = "calendar_access_notice"
            )
        }
    }
    if (days.isEmpty()) {
        if (!calendarPermissionGranted) return
        item(key = "empty") {
            AgendaMessage(
                icon = Icons.Default.CalendarMonth,
                title = "No upcoming events",
                body = "Events from your calendars will show up here.",
                action = "Add event",
                onAction = onOpenAddMeeting,
                tag = "schedule_empty"
            )
        }
        return
    }
    days.forEach { day ->
        item(key = "day_${day.title}") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    day.title,
                    style = IosType.title.copy(fontWeight = FontWeight.Bold),
                    color = if (day.title == "Today") IosColors.red else IosColors.label,
                    modifier = Modifier.padding(start = 4.dp).semantics { heading() }
                )
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(IosColors.cell)) {
                    day.items.forEachIndexed { i, item ->
                        if (i > 0) Box(Modifier.padding(start = 92.dp).fillMaxWidth().height(0.5.dp).background(IosColors.separator))
                        AgendaRow(item, nowMillis, use24Hour, onToggleCompleted, onRescheduleItem, onDeleteItem)
                    }
                }
            }
        }
    }
}

@Composable
private fun AgendaMessage(icon: ImageVector, title: String, body: String, action: String, onAction: () -> Unit, tag: String) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(IosColors.cell).padding(18.dp).testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, contentDescription = null, tint = IosColors.secondaryLabel, modifier = Modifier.size(30.dp))
        Text(title, style = IosType.title, color = IosColors.label)
        Text(body, style = IosType.subhead, color = IosColors.secondaryLabel, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        CapsuleButton(action, onClick = onAction, color = IosColors.tint)
    }
}

@Composable
private fun AgendaRow(
    item: UnifiedScheduleItem,
    nowMillis: Long,
    use24Hour: Boolean,
    onToggleCompleted: (UnifiedScheduleItem) -> Unit,
    onRescheduleItem: (UnifiedScheduleItem, Int) -> Unit,
    onDeleteItem: (UnifiedScheduleItem) -> Unit
) {
    val live = isLive(item, nowMillis)
    val done = item.isCompleted || (item.endTimeMillis < nowMillis && !live)
    val primary = if (done) IosColors.tertiaryLabel else IosColors.label
    val secondary = if (done) IosColors.tertiaryLabel else IosColors.secondaryLabel
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp).testTag("agenda_row_${item.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.width(68.dp), horizontalAlignment = Alignment.End) {
            if (item.isAllDay) {
                Text("all-day", style = IosType.footnote, color = secondary)
            } else {
                Text(clockText(item.startTimeMillis, use24Hour), style = IosType.footnote.copy(fontWeight = FontWeight.SemiBold), color = primary, maxLines = 1)
                Text(clockText(item.endTimeMillis, use24Hour), style = IosType.footnote, color = secondary, maxLines = 1)
            }
        }
        Spacer(Modifier.width(8.dp))
        Box(Modifier.width(4.dp).height(38.dp).clip(RoundedCornerShape(2.dp)).background(sourceColor(item).copy(alpha = if (done) 0.4f else 1f)))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    item.title.ifBlank { "Untitled event" },
                    style = IosType.body.copy(fontWeight = FontWeight.SemiBold, textDecoration = if (item.isCompleted) TextDecoration.LineThrough else null),
                    color = primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (live) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Now",
                        style = IosType.caption.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        modifier = Modifier.clip(CircleShape).background(IosColors.red).padding(horizontal = 7.dp, vertical = 1.dp)
                    )
                }
            }
            val detail = listOfNotNull(item.location.takeIf { it.isNotBlank() && !it.contains("http") }, sourceName(item)).joinToString(" · ")
            Text(detail, style = IosType.footnote, color = secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (item.isCustomLocalItem) {
            RowIcon(
                if (item.isCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                if (item.isCompleted) "Mark not done" else "Mark done",
                if (item.isCompleted) IosColors.green else IosColors.secondaryLabel,
                Modifier.testTag("complete_item_${item.id}")
            ) { onToggleCompleted(item) }
            Text(
                "+30m",
                style = IosType.footnote.copy(fontWeight = FontWeight.SemiBold),
                color = IosColors.tint,
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .clickable(role = Role.Button, onClickLabel = "Move 30 minutes later") { onRescheduleItem(item, 30) }
                    .padding(horizontal = 8.dp, vertical = 13.dp)
                    .testTag("reschedule_item_${item.id}")
            )
            RowIcon(Icons.Default.DeleteOutline, "Delete", IosColors.red, Modifier.testTag("delete_item_${item.id}")) { onDeleteItem(item) }
        }
    }
}

@Composable
private fun RowIcon(icon: ImageVector, description: String, tint: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.size(44.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
    }
}
