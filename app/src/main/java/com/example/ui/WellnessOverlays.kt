package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.wellness.DailyHabitGoal
import com.example.wellness.HabitDayStatus
import com.example.wellness.HabitMonthCalendar
import com.example.wellness.HabitMonthDayCell
import com.example.wellness.MissedNudge
import com.example.wellness.Nudge
import com.example.wellness.NudgeType
import com.example.wellness.WellnessSettings
import com.example.wellness.WellnessStats
import com.example.wellness.formatWhileAwaySummary
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay

// Apple StandBy iOS liquid-glass translucent palette so reminders remain visually secondary to the clock digits
private val SoftBubbleSurface = Color(0xFF1F1F21).copy(alpha = 0.88f)
private val SoftBubbleBorder = Color.White.copy(alpha = 0.12f)
private val SoftWarmAccent = Color(0xFFFFD60A)
private val SoftAquaAccent = Color(0xFF64D2FF)
private val SoftPrimaryText = Color(0xFFF5F7FA)
private val SoftSecondaryText = Color(0xFFA5B0C2)
private val NightDimDotColor = Color(0xFFFF9F0A).copy(alpha = 0.34f)

/**
 * Result of evaluating the protected clock bounds against the current screen height.
 */
data class ClockSafeStagePlacement(
    val safeStageHeightPx: Float,
    val canFitFullBubble: Boolean
)

/**
 * Rule 1: The clock is never covered.
 * Computes the vertical safe zone above the clock's top edge ([clockBounds].top) and determines
 * whether the full companion speech bubble fits without touching the clock digits, or if it
 * must shrink to the compact floating icon instead.
 */
internal fun computeClockSafeStagePlacement(
    windowHeightPx: Float,
    clockBounds: Rect,
    minFullBubbleHeightPx: Float
): ClockSafeStagePlacement {
    if (windowHeightPx <= 0f) {
        return ClockSafeStagePlacement(safeStageHeightPx = 0f, canFitFullBubble = false)
    }
    val hasValidClockRect = !clockBounds.isEmpty && clockBounds.top > 1f && clockBounds.top <= windowHeightPx
    val safeHeight = if (hasValidClockRect) {
        clockBounds.top.coerceIn(0f, windowHeightPx)
    } else {
        // Fallback before first layout pass: top 44% companion stage
        windowHeightPx * 0.44f
    }
    return ClockSafeStagePlacement(
        safeStageHeightPx = safeHeight,
        canFitFullBubble = safeHeight >= minFullBubbleHeightPx
    )
}

/**
 * Clock-safe companion reminders, speech bubble, "while you were away" summary,
 * guided sessions, Top-3 priorities dialog, and the Wellness sheet.
 */
@Composable
fun WellnessOverlays(viewModel: DockViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val ws by viewModel.wellnessSettings.collectAsStateWithLifecycle()
    val stats by viewModel.wellnessStats.collectAsStateWithLifecycle()
    val nudgeQueue by viewModel.nudgeQueue.collectAsStateWithLifecycle()
    val activeNudge by viewModel.activeNudge.collectAsStateWithLifecycle()
    val isBubbleExpanded by viewModel.isBubbleExpanded.collectAsStateWithLifecycle()
    val missedNudges by viewModel.missedNudges.collectAsStateWithLifecycle()
    val whileAwayDismissed by viewModel.whileAwayBannerDismissed.collectAsStateWithLifecycle()
    val clockBounds by viewModel.clockProtectedBounds.collectAsStateWithLifecycle()
    val currentTimeMillis by viewModel.currentTimeMillis.collectAsStateWithLifecycle()
    val guided by viewModel.guidedSession.collectAsStateWithLifecycle()
    val top3Open by viewModel.top3DialogOpen.collectAsStateWithLifecycle()
    val sheetOpen by viewModel.wellnessSheetOpen.collectAsStateWithLifecycle()
    val prios by viewModel.priorities.collectAsStateWithLifecycle()
    val fitbitBpmState by viewModel.fitbitBpmState.collectAsStateWithLifecycle()
    val rationaleOpen by viewModel.healthConnectRationaleOpen.collectAsStateWithLifecycle()
    val hcActions = com.example.ui.components.LocalHealthConnectActions.current
    val buddy = settings.catName.ifBlank { "Mochi" }

    val isNightSilent = remember(currentTimeMillis, settings) {
        viewModel.isNightReminderSilent(currentTimeMillis)
    }

    var queueListExpanded by remember { mutableStateOf(false) }
    LaunchedEffect(nudgeQueue.size) {
        if (nudgeQueue.size <= 1) queueListExpanded = false
    }

    val density = LocalDensity.current
    val minBubbleHeightPx = with(density) { 82.dp.toPx() }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val windowHeightPx = constraints.maxHeight.toFloat()
        val placement = computeClockSafeStagePlacement(
            windowHeightPx = windowHeightPx,
            clockBounds = clockBounds,
            minFullBubbleHeightPx = minBubbleHeightPx
        )
        val stageMaxHeightDp = with(density) {
            placement.safeStageHeightPx.toDp().coerceAtLeast(44.dp)
        }

        // Rule 1 & Rule 2: Companion Stage Area strictly above the protected clock space
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .heightIn(max = stageMaxHeightDp)
                .padding(top = 10.dp, start = 16.dp, end = 16.dp, bottom = 4.dp)
                .testTag("companion_clock_safe_stage_overlay"),
            contentAlignment = Alignment.TopCenter
        ) {
            val currentNudge = activeNudge
            when {
                // Rule 7: In night mode, reminders become a very dim dot near the sleeping companion
                currentNudge != null && isNightSilent -> {
                    NightModeDimReminderDot(
                        queuedCount = nudgeQueue.size,
                        onClick = { viewModel.openWellnessSheet() }
                    )
                }

                // Active reminder in the companion stage above the clock
                currentNudge != null -> {
                    val showFullBubble = isBubbleExpanded && placement.canFitFullBubble
                    CompanionStageReminderContainer(
                        nudge = currentNudge,
                        queuedNudges = nudgeQueue,
                        useCatCompanion = settings.useCatCompanion,
                        showFullBubble = showFullBubble,
                        queueListExpanded = queueListExpanded,
                        onToggleQueueList = { queueListExpanded = !queueListExpanded },
                        onExpandBubble = { viewModel.expandNudgeBubble() },
                        onPrimaryAction = { target -> viewModel.onNudgeAction(target) },
                        onSnooze = { target -> viewModel.snoozeNudge(10, target) },
                        onDismiss = { target -> viewModel.dismissNudge(target) }
                    )
                }

                // Rule 6: "While you were away" soft summary line when no active reminder is showing
                !isNightSilent && !whileAwayDismissed && missedNudges.isNotEmpty() -> {
                    val summaryLine = formatWhileAwaySummary(missedNudges)
                    if (summaryLine != null) {
                        WhileYouWereAwaySummaryPill(
                            summaryText = summaryLine,
                            onOpenWellness = {
                                viewModel.dismissWhileAwayBanner()
                                viewModel.openWellnessSheet()
                            },
                            onDismiss = { viewModel.dismissWhileAwayBanner() }
                        )
                    }
                }
            }
        }
    }

    when (guided) {
        "STRETCH" -> GuidedStretchDialog(buddy = buddy, onFinish = { viewModel.finishGuidedSession(it) })
        "BREATHE" -> BreathingDialog(buddy = buddy, onFinish = { viewModel.finishGuidedSession(it) })
    }

    if (top3Open) {
        Top3Dialog(
            initial = prios.map { it.text },
            onSave = { viewModel.saveTop3(it) },
            onDismiss = { viewModel.closeTop3() }
        )
    }

    if (sheetOpen) {
        WellnessSheet(
            settings = ws,
            stats = stats,
            buddy = buddy,
            currentTimeMillis = currentTimeMillis,
            fitbitBpmState = fitbitBpmState,
            missedNudges = missedNudges,
            priorities = prios.map { Triple(it.id, it.text, it.done) },
            onConnectHealthConnect = { hcActions.requestPermissions() },
            onUpdateHealthConnect = { hcActions.openPlayStore() },
            onRefreshHeartRate = { viewModel.refreshHeartRate(showRefreshingIndicator = true) },
            onOpenHealthConnectSettings = { hcActions.openSettings() },
            onOpenFitbitApp = { hcActions.openFitbitApp() },
            onShowHealthConnectRationale = { viewModel.openHealthConnectRationale() },
            onActOnMissed = { viewModel.actOnMissedNudge(it) },
            onClearMissed = { viewModel.clearMissedNudges() },
            onTogglePriority = { id, done -> viewModel.togglePriority(id, done) },
            onEditTop3 = {
                viewModel.closeWellnessSheet()
                viewModel.openTop3()
            },
            onLogWater = { viewModel.logWellness("WATER") },
            onDecrementWater = { viewModel.decrementWater() },
            onIncrementBreak = { viewModel.logWellness("STRETCH") },
            onDecrementBreak = { viewModel.decrementBreak() },
            onIncrementHabit = { viewModel.incrementHabit(it) },
            onDecrementHabit = { viewModel.decrementHabit(it) },
            onAddHabitGoal = { title, emoji, target -> viewModel.addHabitGoal(title, emoji, target) },
            onUpdateHabitTarget = { id, target -> viewModel.updateHabitGoalTarget(id, target) },
            onRemoveHabitGoal = { viewModel.removeHabitGoal(it) },
            onStretch = {
                viewModel.closeWellnessSheet()
                viewModel.startGuidedSession("STRETCH")
            },
            onBreathe = {
                viewModel.closeWellnessSheet()
                viewModel.startGuidedSession("BREATHE")
            },
            onSave = {
                viewModel.saveWellnessSettings(it)
                viewModel.closeWellnessSheet()
            },
            onDismiss = { viewModel.closeWellnessSheet() }
        )
    }

    if (rationaleOpen) {
        com.example.ui.components.HealthConnectRationaleDialog(
            onRequestPermissions = { hcActions.requestPermissions() },
            onOpenSettings = { hcActions.openSettings() },
            onDismiss = { viewModel.dismissHealthConnectRationale() }
        )
    }
}

@Composable
private fun CompanionStageReminderContainer(
    nudge: Nudge,
    queuedNudges: List<Nudge>,
    useCatCompanion: Boolean,
    showFullBubble: Boolean,
    queueListExpanded: Boolean,
    onToggleQueueList: () -> Unit,
    onExpandBubble: () -> Unit,
    onPrimaryAction: (Nudge) -> Unit,
    onSnooze: (Nudge) -> Unit,
    onDismiss: (Nudge) -> Unit
) {
    val extraCount = (queuedNudges.size - 1).coerceAtLeast(0)

    AnimatedContent(
        targetState = showFullBubble,
        transitionSpec = {
            (fadeIn(tween(220)) + scaleIn(initialScale = 0.88f, animationSpec = tween(220))) togetherWith
                (fadeOut(tween(180)) + scaleOut(targetScale = 0.88f, animationSpec = tween(180)))
        },
        label = "companion_bubble_shrink_transition"
    ) { expanded ->
        if (expanded) {
            CompanionFullSpeechBubble(
                nudge = nudge,
                extraQueuedCount = extraCount,
                queuedNudges = queuedNudges,
                useCatCompanion = useCatCompanion,
                queueListExpanded = queueListExpanded,
                onToggleQueueList = onToggleQueueList,
                onPrimaryAction = onPrimaryAction,
                onSnooze = onSnooze,
                onDismiss = onDismiss
            )
        } else {
            ShrunkCompanionFloatingIcon(
                nudge = nudge,
                extraQueuedCount = extraCount,
                onClick = onExpandBubble
            )
        }
    }
}

/**
 * Rule 2, 4, 5 & 7: Translucent companion speech bubble in the stage area above the clock.
 * - Swipe horizontally to dismiss.
 * - Swipe up to snooze for 10 minutes.
 * - Shows "+N" badge when multiple reminders pile up; tapping "+N" reveals the short list.
 */
@Composable
private fun CompanionFullSpeechBubble(
    nudge: Nudge,
    extraQueuedCount: Int,
    queuedNudges: List<Nudge>,
    useCatCompanion: Boolean,
    queueListExpanded: Boolean,
    onToggleQueueList: () -> Unit,
    onPrimaryAction: (Nudge) -> Unit,
    onSnooze: (Nudge) -> Unit,
    onDismiss: (Nudge) -> Unit
) {
    var dragX by remember(nudge) { mutableFloatStateOf(0f) }
    var dragY by remember(nudge) { mutableFloatStateOf(0f) }
    val animatedOffsetX by animateFloatAsState(dragX, tween(90), label = "bubble_drag_x")
    val animatedOffsetY by animateFloatAsState(dragY, tween(90), label = "bubble_drag_y")

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .offset { IntOffset(animatedOffsetX.roundToInt(), animatedOffsetY.roundToInt()) }
            .widthIn(max = 430.dp)
            .pointerInput(nudge) {
                detectDragGestures(
                    onDragEnd = {
                        when {
                            // Rule 5: Swipe up to snooze for 10 minutes
                            dragY < -72f && abs(dragY) > abs(dragX) -> {
                                dragX = 0f
                                dragY = 0f
                                onSnooze(nudge)
                            }
                            // Rule 5: Swipe horizontally to dismiss
                            abs(dragX) > 110f -> {
                                dragX = 0f
                                dragY = 0f
                                onDismiss(nudge)
                            }
                            else -> {
                                dragX = 0f
                                dragY = 0f
                            }
                        }
                    },
                    onDragCancel = {
                        dragX = 0f
                        dragY = 0f
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        dragX = (dragX + dragAmount.x).coerceIn(-220f, 220f)
                        dragY = (dragY + dragAmount.y).coerceIn(-140f, 40f)
                    }
                )
            }
            .testTag("companion_speech_bubble")
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = SoftBubbleSurface,
            modifier = Modifier
                .border(0.9.dp, SoftBubbleBorder, RoundedCornerShape(18.dp))
                .clip(RoundedCornerShape(18.dp))
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = nudge.type.companionHeadline(useCatCompanion),
                                color = SoftPrimaryText,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            // Rule 4: "+N" badge when several reminders pile up
                            if (extraQueuedCount > 0) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = SoftAquaAccent.copy(alpha = 0.22f),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable { onToggleQueueList() }
                                        .testTag("nudge_queue_count_badge")
                                ) {
                                    Text(
                                        text = "+$extraQueuedCount",
                                        color = SoftAquaAccent,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        if (nudge.message.isNotBlank()) {
                            Text(
                                text = nudge.message,
                                color = SoftSecondaryText,
                                fontSize = 11.5.sp,
                                lineHeight = 15.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Compact action buttons ("Done" and "Later")
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val actionLabel = nudge.type.action ?: "Done"
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = SoftWarmAccent.copy(alpha = 0.22f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { onPrimaryAction(nudge) }
                                .testTag("nudge_done_button")
                        ) {
                            Text(
                                text = actionLabel,
                                color = SoftWarmAccent,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.06f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { onSnooze(nudge) }
                                .testTag("nudge_later_button")
                        ) {
                            Text(
                                text = "Later",
                                color = SoftSecondaryText,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                // Rule 4: Short expandable list of other queued reminders when "+N" is tapped
                AnimatedVisibility(visible = queueListExpanded && queuedNudges.size > 1) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        queuedNudges.drop(1).take(3).forEach { queued ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.White.copy(alpha = 0.04f))
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${queued.type.emoji} ${queued.type.title}",
                                    color = SoftPrimaryText,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = queued.type.action ?: "Done",
                                        color = SoftWarmAccent,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { onPrimaryAction(queued) }
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                    Text(
                                        text = "×",
                                        color = SoftSecondaryText,
                                        fontSize = 12.sp,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { onDismiss(queued) }
                                            .padding(horizontal = 5.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Subtle speech-bubble tail pointing down toward the companion
        Canvas(modifier = Modifier.size(width = 14.dp, height = 6.dp)) {
            val path = Path().apply {
                moveTo(0f, 0f)
                lineTo(size.width, 0f)
                lineTo(size.width * 0.5f, size.height)
                close()
            }
            drawPath(path = path, color = SoftBubbleSurface)
        }
    }
}

/**
 * Rule 3: After 20 seconds (or on compact screens where nothing fits above the clock),
 * the bubble shrinks to a small floating icon near the companion with a gentle pulse.
 * Tap it to reopen the full bubble.
 */
@Composable
private fun ShrunkCompanionFloatingIcon(
    nudge: Nudge,
    extraQueuedCount: Int,
    onClick: () -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "shrunk_nudge_pulse")
    val pulseAlpha by infinite.animateFloat(
        initialValue = 0.62f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shrunk_icon_alpha"
    )

    Surface(
        shape = RoundedCornerShape(50),
        color = SoftBubbleSurface.copy(alpha = 0.78f * pulseAlpha),
        modifier = Modifier
            .border(0.8.dp, SoftBubbleBorder.copy(alpha = 0.45f * pulseAlpha), RoundedCornerShape(50))
            .clip(RoundedCornerShape(50))
            .clickable { onClick() }
            .semantics {
                contentDescription = "Reopen ${nudge.type.title} reminder"
            }
            .testTag("companion_shrunk_reminder_icon")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(text = nudge.type.emoji, fontSize = 14.sp)
            if (extraQueuedCount > 0) {
                Text(
                    text = "+$extraQueuedCount",
                    color = SoftAquaAccent,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

/**
 * Rule 7: In night mode, reminders become a very dim dot near the sleeping companion.
 */
@Composable
private fun NightModeDimReminderDot(
    queuedCount: Int,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .clickable { onClick() }
            .semantics {
                contentDescription = "$queuedCount quiet night reminder"
            }
            .testTag("night_mode_dim_reminder_dot"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(NightDimDotColor)
        )
    }
}

/**
 * Rule 6: "While you were away" single-line summary near the companion.
 * Tapping opens the Wellness sheet.
 */
@Composable
private fun WhileYouWereAwaySummaryPill(
    summaryText: String,
    onOpenWellness: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = SoftBubbleSurface.copy(alpha = 0.78f),
        modifier = Modifier
            .border(0.8.dp, SoftBubbleBorder, RoundedCornerShape(50))
            .clip(RoundedCornerShape(50))
            .clickable { onOpenWellness() }
            .testTag("while_you_were_away_summary")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("🐾", fontSize = 12.sp)
            Text(
                text = summaryText,
                color = SoftSecondaryText,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "×",
                color = SoftSecondaryText,
                fontSize = 13.sp,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onDismiss() }
                    .padding(horizontal = 4.dp)
                    .testTag("dismiss_while_away_summary")
            )
        }
    }
}

// -------------------------------------------------------------------------------------------
// Guided 1-minute stretch & box breathing
// -------------------------------------------------------------------------------------------

private val StretchSteps = listOf(
    "Roll your shoulders back slowly, five times.",
    "Tilt your head gently left, then right.",
    "Reach both arms overhead and take a deep breath.",
    "Stand up, shake out your hands and ankles."
)

@Composable
private fun GuidedStretchDialog(buddy: String, onFinish: (Boolean) -> Unit) {
    var step by remember { mutableIntStateOf(0) }
    var secondsLeft by remember { mutableIntStateOf(10) }
    LaunchedEffect(step) {
        secondsLeft = 10
        while (secondsLeft > 0) {
            delay(1000L)
            secondsLeft--
        }
        if (step < StretchSteps.lastIndex) step++ else onFinish(true)
    }
    com.example.ui.components.ios.IosAlertDialog(
        onDismissRequest = { onFinish(false) },
        title = { Text("Stretch with $buddy") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Step ${step + 1} of ${StretchSteps.size}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(StretchSteps[step], fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                LinearProgressIndicator(
                    progress = { (step * 10 + (10 - secondsLeft)) / (StretchSteps.size * 10f) },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Move gently and stop if anything hurts.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton(onClick = { if (step < StretchSteps.lastIndex) step++ else onFinish(true) }) {
                Text(if (step < StretchSteps.lastIndex) "Next" else "Done")
            }
        },
        dismissButton = { TextButton(onClick = { onFinish(false) }) { Text("Stop") } }
    )
}

/** Box breathing: in 4 s, hold 4 s, out 4 s, hold 4 s, four rounds (about one minute). */
@Composable
private fun BreathingDialog(buddy: String, onFinish: (Boolean) -> Unit) {
    val phases = listOf("Breathe in", "Hold", "Breathe out", "Hold")
    var phase by remember { mutableIntStateOf(0) }
    var round by remember { mutableIntStateOf(1) }
    LaunchedEffect(Unit) {
        while (round <= 4) {
            for (p in phases.indices) {
                phase = p
                delay(4000L)
            }
            round++
        }
        onFinish(true)
    }
    val target = when (phase) { 0 -> 1f; 1 -> 1f; else -> 0.45f }
    val scale by animateFloatAsState(target, tween(if (phase == 0 || phase == 2) 4000 else 300, easing = FastOutSlowInEasing), label = "breath")
    com.example.ui.components.ios.IosAlertDialog(
        onDismissRequest = { onFinish(false) },
        title = { Text("Breathe with $buddy") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Box(modifier = Modifier.size(170.dp), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.size(170.dp)) {
                        val r = size.minDimension / 2f
                        drawCircle(SoftWarmAccent.copy(alpha = 0.18f), radius = r * scale)
                        drawCircle(SoftWarmAccent, radius = r * scale, style = Stroke(width = 3.dp.toPx()))
                        drawCircle(SoftWarmAccent.copy(alpha = 0.35f), radius = r, center = Offset(size.width / 2f, size.height / 2f), style = Stroke(width = 1.dp.toPx()))
                    }
                    Text(phases[phase], fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(8.dp))
                Text("Round ${round.coerceAtMost(4)} of 4", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton(onClick = { onFinish(round > 2) }) { Text("Finish") } }
    )
}

// -------------------------------------------------------------------------------------------
// Top 3
// -------------------------------------------------------------------------------------------

@Composable
private fun Top3Dialog(initial: List<String>, onSave: (List<String>) -> Unit, onDismiss: () -> Unit) {
    var a by remember { mutableStateOf(initial.getOrElse(0) { "" }) }
    var b by remember { mutableStateOf(initial.getOrElse(1) { "" }) }
    var c by remember { mutableStateOf(initial.getOrElse(2) { "" }) }
    com.example.ui.components.ios.IosAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Top 3 for today") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("The three things that matter most today. Your buddy will cheer each one you finish.", fontSize = 13.sp)
                OutlinedTextField(a, { a = it.take(80) }, label = { Text("1") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(b, { b = it.take(80) }, label = { Text("2") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(c, { c = it.take(80) }, label = { Text("3") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton(onClick = { onSave(listOf(a, b, c)) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// -------------------------------------------------------------------------------------------
// Wellness sheet: today, while-you-were-away missed list, weekly recap, settings
// -------------------------------------------------------------------------------------------

@Composable
private fun WellnessSheet(
    settings: WellnessSettings,
    stats: WellnessStats,
    buddy: String,
    currentTimeMillis: Long = System.currentTimeMillis(),
    fitbitBpmState: com.example.data.health.FitbitBpmUiState = com.example.data.health.FitbitBpmUiState(),
    missedNudges: List<MissedNudge>,
    priorities: List<Triple<Long, String, Boolean>>,
    onConnectHealthConnect: () -> Unit = {},
    onUpdateHealthConnect: () -> Unit = {},
    onRefreshHeartRate: () -> Unit = {},
    onOpenHealthConnectSettings: () -> Unit = {},
    onOpenFitbitApp: () -> Unit = {},
    onShowHealthConnectRationale: () -> Unit = {},
    onActOnMissed: (MissedNudge) -> Unit,
    onClearMissed: () -> Unit,
    onTogglePriority: (Long, Boolean) -> Unit,
    onEditTop3: () -> Unit,
    onLogWater: () -> Unit,
    onDecrementWater: () -> Unit = {},
    onIncrementBreak: () -> Unit = {},
    onDecrementBreak: () -> Unit = {},
    onIncrementHabit: (String) -> Unit = {},
    onDecrementHabit: (String) -> Unit = {},
    onAddHabitGoal: (String, String, Int) -> Unit = { _, _, _ -> },
    onUpdateHabitTarget: (String, Int) -> Unit = { _, _ -> },
    onRemoveHabitGoal: (String) -> Unit = {},
    onStretch: () -> Unit,
    onBreathe: () -> Unit,
    onSave: (WellnessSettings) -> Unit,
    onDismiss: () -> Unit
) {
    var s by remember { mutableStateOf(settings) }
    LaunchedEffect(settings.dailyHabits) {
        s = s.copy(dailyHabits = settings.dailyHabits)
    }
    var showAddHabitForm by remember { mutableStateOf(false) }
    var newHabitTitle by remember { mutableStateOf("") }
    var newHabitEmoji by remember { mutableStateOf("📖") }
    var newHabitTarget by remember { mutableIntStateOf(1) }

    val habitEmojiChoices = remember { listOf("📖", "🧘", "🚶", "✍️", "💪", "🍎", "🧠", "✨") }
    val quickHabitPresets = remember {
        listOf(
            Triple("Read 15 minutes", "📖", 1),
            Triple("Stretch", "🧘", 2),
            Triple("Walk 10 minutes", "🚶", 1),
            Triple("Journal 5 minutes", "✍️", 1)
        )
    }

    // Celebratory confetti / particle burst state when a habit goal is met or streak increases
    var celebrationBurstId by remember { mutableIntStateOf(0) }
    var celebrationHeadline by remember { mutableStateOf<String?>(null) }
    var prevGoalsMet by remember { mutableIntStateOf(stats.habitsGoalMetToday) }
    var prevStreakDays by remember { mutableIntStateOf(stats.habitStreakDays) }
    var prevStreaksById by remember { mutableStateOf(stats.habitStreaksById) }

    LaunchedEffect(stats.habitsGoalMetToday, stats.habitStreakDays, stats.habitStreaksById) {
        if (shouldTriggerHabitCelebrationBurst(
                previousGoalsMet = prevGoalsMet,
                currentGoalsMet = stats.habitsGoalMetToday,
                previousStreakDays = prevStreakDays,
                currentStreakDays = stats.habitStreakDays,
                previousStreaksById = prevStreaksById,
                currentStreaksById = stats.habitStreaksById
            )
        ) {
            celebrationHeadline = when {
                stats.habitStreakDays > prevStreakDays ->
                    "🎉 ${stats.habitStreakDays}-day habit streak unlocked! 🔥"
                stats.habitsTotalGoals > 0 && stats.habitsGoalMetToday >= stats.habitsTotalGoals ->
                    "🎉 All ${stats.habitsTotalGoals} daily habit goals complete! 🔥"
                else ->
                    "✨ Habit goal met! (${stats.habitsGoalMetToday} of ${stats.habitsTotalGoals} today)"
            }
            celebrationBurstId++
        }
        prevGoalsMet = stats.habitsGoalMetToday
        prevStreakDays = stats.habitStreakDays
        prevStreaksById = stats.habitStreaksById
    }

    com.example.ui.components.ios.IosAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Wellness") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Today
                Text("$buddy is ${stats.moodLabel} today", fontWeight = FontWeight.SemiBold)
                Text("💧 ${stats.waterToday} of ${stats.waterGoal} glasses   ·   🧘 ${stats.breaksToday} breaks", fontSize = 13.sp)
                LinearProgressIndicator(
                    progress = { (stats.waterToday / stats.waterGoal.coerceAtLeast(1).toFloat()).coerceAtMost(1f) },
                    modifier = Modifier.fillMaxWidth()
                )
                // Water & Break +/- steppers
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        TextButton(
                            onClick = onDecrementWater,
                            enabled = stats.waterToday > 0,
                            modifier = Modifier.testTag("wellness_sheet_water_minus")
                        ) { Text("−1 💧") }
                        TextButton(
                            onClick = onLogWater,
                            modifier = Modifier.testTag("wellness_sheet_water_plus")
                        ) { Text("+1 💧") }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        TextButton(
                            onClick = onDecrementBreak,
                            enabled = stats.breaksToday > 0,
                            modifier = Modifier.testTag("wellness_sheet_break_minus")
                        ) { Text("−1 🧘") }
                        TextButton(
                            onClick = onIncrementBreak,
                            modifier = Modifier.testTag("wellness_sheet_break_plus")
                        ) { Text("+1 🧘") }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = onStretch) { Text("Guided Stretch") }
                    TextButton(onClick = onBreathe) { Text("Guided Breathe") }
                }

                // Fitbit Heart Rate BPM Card (via Android Health Connect)
                com.example.ui.components.WellnessHeartRateCard(
                    state = fitbitBpmState,
                    currentTimeMillis = currentTimeMillis,
                    onConnectClick = onConnectHealthConnect,
                    onUpdateHealthConnectClick = onUpdateHealthConnect,
                    onRefreshClick = onRefreshHeartRate,
                    onOpenHealthSettingsClick = onOpenHealthConnectSettings,
                    onOpenFitbitClick = onOpenFitbitApp,
                    onShowRationaleClick = onShowHealthConnectRationale
                )

                // Daily Habit Goals with completion counters & visual streak counter
                Spacer(Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Daily Habit Goals", fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "${stats.habitsGoalMetToday} of ${s.dailyHabits.size} goals met today · ${stats.habitCompletionsToday} check-ins",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(
                        onClick = { showAddHabitForm = !showAddHabitForm },
                        modifier = Modifier.testTag("wellness_add_habit_toggle")
                    ) {
                        Text(if (showAddHabitForm) "Cancel" else "+ Add Habit")
                    }
                }

                // Visual Streak Counter Card highlighting consecutive days of meeting habit goals + celebratory burst
                if (s.dailyHabits.isNotEmpty()) {
                    HabitStreakVisualCounterCard(
                        stats = stats,
                        celebrationBurstId = celebrationBurstId,
                        celebrationHeadline = celebrationHeadline
                    )
                    stats.currentMonthHabitCalendar?.let { monthCalendar ->
                        HabitMonthlyCalendarGridCard(calendar = monthCalendar)
                    }
                }

                AnimatedVisibility(visible = showAddHabitForm) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = 1.dp,
                                color = Color.White.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .testTag("wellness_add_habit_form")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Quick presets",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                quickHabitPresets.take(2).forEach { (presetTitle, presetEmoji, presetTarget) ->
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(50))
                                            .clickable {
                                                onAddHabitGoal(presetTitle, presetEmoji, presetTarget)
                                                showAddHabitForm = false
                                            }
                                    ) {
                                        Text(
                                            text = "$presetEmoji $presetTitle",
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                quickHabitPresets.drop(2).forEach { (presetTitle, presetEmoji, presetTarget) ->
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(50))
                                            .clickable {
                                                onAddHabitGoal(presetTitle, presetEmoji, presetTarget)
                                                showAddHabitForm = false
                                            }
                                    ) {
                                        Text(
                                            text = "$presetEmoji $presetTitle",
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = newHabitTitle,
                                onValueChange = { newHabitTitle = it.take(48) },
                                label = { Text("Habit goal (e.g., Read 15 minutes)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("wellness_habit_title_input")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                habitEmojiChoices.forEach { emojiChoice ->
                                    val selected = emojiChoice == newHabitEmoji
                                    Surface(
                                        shape = CircleShape,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                                        } else {
                                            Color.Transparent
                                        },
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .clickable { newHabitEmoji = emojiChoice }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(text = emojiChoice, fontSize = 14.sp)
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text("Daily target:", fontSize = 12.sp)
                                    TextButton(
                                        onClick = { if (newHabitTarget > 1) newHabitTarget-- },
                                        enabled = newHabitTarget > 1,
                                        modifier = Modifier.testTag("wellness_habit_target_minus")
                                    ) { Text("−") }
                                    Text(
                                        text = "${newHabitTarget}×",
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        modifier = Modifier.testTag("wellness_habit_target_value")
                                    )
                                    TextButton(
                                        onClick = { if (newHabitTarget < 20) newHabitTarget++ },
                                        enabled = newHabitTarget < 20,
                                        modifier = Modifier.testTag("wellness_habit_target_plus")
                                    ) { Text("+") }
                                }
                                Button(
                                    onClick = {
                                        if (newHabitTitle.isNotBlank()) {
                                            onAddHabitGoal(newHabitTitle, newHabitEmoji, newHabitTarget)
                                            newHabitTitle = ""
                                            newHabitTarget = 1
                                            showAddHabitForm = false
                                        }
                                    },
                                    enabled = newHabitTitle.isNotBlank(),
                                    modifier = Modifier.testTag("wellness_habit_confirm_add")
                                ) {
                                    Text("Add")
                                }
                            }
                        }
                    }
                }

                if (s.dailyHabits.isEmpty()) {
                    Text(
                        text = "No daily habits configured yet. Tap + Add Habit to set goals like reading or stretching.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        s.dailyHabits.forEach { habit ->
                            val count = stats.countForHabit(habit.id)
                            val target = habit.targetCount.coerceAtLeast(1)
                            val isMet = count >= target
                            val progress = (count / target.toFloat()).coerceIn(0f, 1f)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isMet) {
                                    SoftAquaAccent.copy(alpha = 0.14f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        width = 0.8.dp,
                                        color = if (isMet) {
                                            SoftAquaAccent.copy(alpha = 0.55f)
                                        } else {
                                            MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
                                        },
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .testTag("habit_goal_row_${habit.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            val habitStreak = stats.streakForHabit(habit.id)
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = "${habit.emoji} ${habit.title}",
                                                    fontSize = 13.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    textDecoration = if (isMet) TextDecoration.None else null,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (habitStreak > 0) {
                                                    Surface(
                                                        shape = RoundedCornerShape(50),
                                                        color = SoftWarmAccent.copy(alpha = 0.20f),
                                                        modifier = Modifier
                                                            .border(
                                                                width = 0.7.dp,
                                                                color = Color.White.copy(alpha = 0.12f),
                                                                shape = RoundedCornerShape(50)
                                                            )
                                                            .testTag("habit_streak_badge_${habit.id}")
                                                    ) {
                                                        Text(
                                                            text = "🔥 ${habitStreak}d",
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = SoftWarmAccent,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = if (isMet) {
                                                    "Goal complete! ($count of $target today) ✓"
                                                } else {
                                                    "$count of $target completed today"
                                                },
                                                fontSize = 11.sp,
                                                color = if (isMet) SoftAquaAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.testTag("habit_counter_${habit.id}")
                                            )
                                        }

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            TextButton(
                                                onClick = { onDecrementHabit(habit.id) },
                                                enabled = count > 0,
                                                modifier = Modifier.testTag("habit_minus_${habit.id}")
                                            ) {
                                                Text("−1", fontWeight = FontWeight.Bold)
                                            }
                                            Text(
                                                text = "$count/$target",
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            TextButton(
                                                onClick = {
                                                    if (count + 1 == target) {
                                                        celebrationHeadline = "🎉 ${habit.emoji} ${habit.title} goal complete! 🔥"
                                                        celebrationBurstId++
                                                    }
                                                    onIncrementHabit(habit.id)
                                                },
                                                modifier = Modifier.testTag("habit_plus_${habit.id}")
                                            ) {
                                                Text("+1", fontWeight = FontWeight.Bold)
                                            }
                                            Text(
                                                text = "×",
                                                fontSize = 14.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .clickable { onRemoveHabitGoal(habit.id) }
                                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                                    .semantics {
                                                        contentDescription = "Remove ${habit.title} habit goal"
                                                    }
                                                    .testTag("habit_remove_${habit.id}")
                                            )
                                        }
                                    }

                                    LinearProgressIndicator(
                                        progress = { progress },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                    )
                                }
                            }
                        }
                    }
                }

                // Rule 6: While you were away missed reminders list
                if (missedNudges.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("While you were away", fontWeight = FontWeight.SemiBold)
                        TextButton(onClick = onClearMissed) { Text("Clear") }
                    }
                    missedNudges.asReversed().forEach { missed ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${missed.type.emoji} ${missed.type.title}",
                                fontSize = 13.sp,
                                modifier = Modifier.weight(1f)
                            )
                            if (missed.type.action != null) {
                                TextButton(onClick = { onActOnMissed(missed) }) {
                                    Text(missed.type.action)
                                }
                            }
                        }
                    }
                }

                // Top 3
                Text("Top 3 for today", fontWeight = FontWeight.SemiBold)
                if (priorities.isEmpty()) {
                    TextButton(onClick = onEditTop3) { Text("Set your top 3") }
                } else {
                    priorities.forEach { (id, text, done) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = done, onCheckedChange = { onTogglePriority(id, it) })
                            Text(text, fontSize = 14.sp, textDecoration = if (done) TextDecoration.LineThrough else null)
                        }
                    }
                    TextButton(onClick = onEditTop3) { Text("Edit") }
                }

                // Weekly recap
                Text("This week", fontWeight = FontWeight.SemiBold)
                Text(
                    buildString {
                        append("${stats.breaksWeek} breaks, ${stats.waterWeek} glasses of water, and ${stats.habitCompletionsWeek} habit check-ins.")
                        if (stats.habitStreakDays > 0) {
                            append(" Habit streak: ${stats.habitStreakDays} ${if (stats.habitStreakDays == 1) "day" else "days"} 🔥")
                        }
                        if (stats.waterStreakDays > 1) {
                            append(" · Water streak: ${stats.waterStreakDays} days 💧")
                        }
                    },
                    fontSize = 13.sp
                )

                // Settings
                Spacer(Modifier.height(4.dp))
                Text("Reminders", fontWeight = FontWeight.SemiBold)
                SettingSwitch("All wellness reminders", s.enabled) { s = s.copy(enabled = it) }
                if (s.enabled) {
                    SettingSwitch("Drink water", s.waterEnabled) { s = s.copy(waterEnabled = it) }
                    if (s.waterEnabled) {
                        SettingSlider("Every ${s.waterIntervalMin} min", s.waterIntervalMin, 30, 120, 15) { s = s.copy(waterIntervalMin = it) }
                        SettingSlider("Daily goal: ${s.waterGoal} glasses", s.waterGoal, 4, 14, 1) { s = s.copy(waterGoal = it) }
                    }
                    SettingSwitch("Stretch breaks", s.stretchEnabled) { s = s.copy(stretchEnabled = it) }
                    if (s.stretchEnabled) {
                        SettingSlider("After ${s.stretchIntervalMin} min of sitting", s.stretchIntervalMin, 30, 90, 5) { s = s.copy(stretchIntervalMin = it) }
                    }
                    SettingSwitch("Eye rest (20-20-20)", s.eyeRestEnabled) { s = s.copy(eyeRestEnabled = it) }
                    SettingSwitch("Breathing before meetings & after many calls", s.breathingEnabled) { s = s.copy(breathingEnabled = it) }
                    SettingSwitch("Suggest a walk on nice days", s.walkEnabled) { s = s.copy(walkEnabled = it) }
                    SettingSwitch("Lunch break reminder", s.lunchEnabled) { s = s.copy(lunchEnabled = it) }
                    SettingSwitch("Meeting marathon check", s.fatigueEnabled) { s = s.copy(fatigueEnabled = it) }
                    SettingSwitch("Top 3 every morning", s.top3Enabled) { s = s.copy(top3Enabled = it) }
                    SettingSwitch("End of workday", s.endOfDayEnabled) { s = s.copy(endOfDayEnabled = it) }
                    SettingSwitch("Wind-down before bed", s.windDownEnabled) { s = s.copy(windDownEnabled = it) }
                    if (s.windDownEnabled) {
                        SettingSlider("Bedtime: %02d:00".format(s.bedtimeHour), s.bedtimeHour, 20, 23, 1) { s = s.copy(bedtimeHour = it) }
                    }
                    SettingSwitch("Celebrations (Fridays, birthdays, holidays)", s.celebrationsEnabled) { s = s.copy(celebrationsEnabled = it) }
                    SettingSlider("Active from %02d:00".format(s.workStartHour), s.workStartHour, 5, 12, 1) { s = s.copy(workStartHour = it) }
                    SettingSlider("Until %02d:00".format(s.workEndHour), s.workEndHour, 14, 22, 1) { s = s.copy(workEndHour = it) }
                    SettingSwitch("Weekdays only", s.weekdaysOnly) { s = s.copy(weekdaysOnly = it) }
                }
                Text(
                    "Reminders pause during meetings, Focus sessions, Do Not Disturb and at night. " +
                        "Everything stays on this phone. These are healthy-habit nudges, not medical advice.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSave(s) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

/**
 * One particle in the celebratory confetti & spark burst inside the Wellness sheet.
 */
data class HabitCelebrationParticle(
    val id: Int,
    val angleRad: Float,
    val speedNorm: Float,
    val sizeDp: Float,
    val colorHex: Long,
    val isRibbon: Boolean,
    val spinSpeed: Float
)

/**
 * Pure helper that determines whether a change in [WellnessStats] should fire the celebratory
 * confetti/particle burst inside the Wellness sheet:
 * - When the number of daily habit goals met today increases (`currentGoalsMet > previousGoalsMet`)
 * - When the overall consecutive-day habit streak increases (`currentStreakDays > previousStreakDays`)
 * - Or when any individual habit's consecutive-day streak increases.
 */
internal fun shouldTriggerHabitCelebrationBurst(
    previousGoalsMet: Int,
    currentGoalsMet: Int,
    previousStreakDays: Int,
    currentStreakDays: Int,
    previousStreaksById: Map<String, Int> = emptyMap(),
    currentStreaksById: Map<String, Int> = emptyMap()
): Boolean {
    if (currentGoalsMet > previousGoalsMet) return true
    if (currentStreakDays > previousStreakDays) return true
    return currentStreaksById.any { (id, streak) ->
        streak > (previousStreaksById[id] ?: 0)
    }
}

private val CelebrationConfettiPalette = longArrayOf(
    0xFFFFD166L, // Warm Gold
    0xFF06D6A0L, // Emerald Mint
    0xFF7CC6D6L, // Soft Aqua
    0xFFFF6B6BL, // Coral Spark
    0xFFC084FCL, // Festive Violet
    0xFFFF9F1CL  // Amber Flame
)

/**
 * Generates a deterministic radial burst of confetti ribbons and glowing star sparks for [burstSeed].
 */
internal fun generateHabitCelebrationParticles(
    burstSeed: Int,
    particleCount: Int = 28
): List<HabitCelebrationParticle> {
    val count = particleCount.coerceIn(8, 64)
    val goldenAngle = (PI * (3.0 - kotlin.math.sqrt(5.0))).toFloat()
    val seedOffset = (burstSeed * 0.6180339f)
    return List(count) { i ->
        val angle = (i * goldenAngle + seedOffset) % (2f * PI.toFloat())
        val tier = (i % 4) / 3f
        val speedNorm = 0.42f + 0.58f * tier
        val sizeDp = if (i % 3 == 0) 6.5f else 4.5f
        val colorHex = CelebrationConfettiPalette[(i + burstSeed.coerceAtLeast(0)) % CelebrationConfettiPalette.size]
        val isRibbon = i % 2 == 0
        val spinSpeed = (if (i % 2 == 0) 1f else -1f) * (180f + (i % 5) * 72f)
        HabitCelebrationParticle(
            id = i,
            angleRad = angle,
            speedNorm = speedNorm,
            sizeDp = sizeDp,
            colorHex = colorHex,
            isRibbon = isRibbon,
            spinSpeed = spinSpeed
        )
    }
}

/**
 * Computes the normalized offset `(dx, dy)` in `[-1, 1]` and opacity `[0, 1]` of a celebration
 * particle at animation [progress] (`0f..1f`), combining radial outward velocity with a gentle
 * downward gravity arc.
 */
internal fun computeHabitParticlePosition(
    particle: HabitCelebrationParticle,
    progress: Float,
    maxRadiusPx: Float
): Triple<Float, Float, Float> {
    val p = progress.coerceIn(0f, 1f)
    // Fast initial burst that decelerates smoothly
    val radialProgress = 1f - (1f - p) * (1f - p)
    val distance = maxRadiusPx * particle.speedNorm * radialProgress
    val dx = cos(particle.angleRad) * distance
    // Slight upward lift early, then gentle confetti gravity drift
    val gravityDrift = maxRadiusPx * 0.32f * (p * p)
    val dy = sin(particle.angleRad) * distance * 0.72f + gravityDrift
    val alpha = when {
        p < 0.12f -> (p / 0.12f).coerceIn(0f, 1f)
        p < 0.65f -> 1f
        else -> ((1f - p) / 0.35f).coerceIn(0f, 1f)
    }
    return Triple(dx, dy, alpha)
}

@Composable
private fun HabitStreakVisualCounterCard(
    stats: WellnessStats,
    celebrationBurstId: Int = 0,
    celebrationHeadline: String? = null
) {
    val streakDays = stats.habitStreakDays
    val isActiveStreak = streakDays > 0
    val allMetToday = stats.habitsTotalGoals > 0 && stats.habitsGoalMetToday >= stats.habitsTotalGoals

    val infinite = rememberInfiniteTransition(label = "habit_streak_glow")
    val glowPulse by infinite.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "habit_streak_pulse"
    )

    // Celebratory burst progress (0f -> 1f over 1350ms) and emblem spring pop when celebrationBurstId increments
    val burstProgress = remember { Animatable(1f) }
    val emblemPopScale = remember { Animatable(1f) }
    val particles = remember(celebrationBurstId) {
        generateHabitCelebrationParticles(burstSeed = celebrationBurstId)
    }
    val isBurstAnimating = celebrationBurstId > 0 && burstProgress.value < 0.99f

    LaunchedEffect(celebrationBurstId) {
        if (celebrationBurstId > 0) {
            burstProgress.snapTo(0f)
            emblemPopScale.snapTo(1.28f)
            emblemPopScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                )
            )
        }
    }
    LaunchedEffect(celebrationBurstId) {
        if (celebrationBurstId > 0) {
            burstProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1350, easing = FastOutSlowInEasing)
            )
        }
    }

    val badgeAccent = if (isActiveStreak) SoftWarmAccent else SoftAquaAccent
    val cardBackground = if (isActiveStreak) {
        SoftWarmAccent.copy(alpha = 0.11f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f)
    }
    val cardBorder = if (isActiveStreak) {
        SoftWarmAccent.copy(alpha = 0.48f * glowPulse)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.24f)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = cardBackground,
        modifier = Modifier
            .fillMaxWidth()
            .border(width = 1.dp, color = cardBorder, shape = RoundedCornerShape(14.dp))
            .testTag("wellness_habit_streak_card")
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Visual circular streak counter emblem with spring pop on goal completion
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .graphicsLayer {
                                scaleX = emblemPopScale.value
                                scaleY = emblemPopScale.value
                            }
                            .testTag("wellness_habit_streak_emblem"),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val radius = size.minDimension / 2f
                            drawCircle(
                                color = badgeAccent.copy(alpha = if (isActiveStreak) 0.20f * glowPulse else 0.10f),
                                radius = radius
                            )
                            drawCircle(
                                color = badgeAccent.copy(alpha = if (isActiveStreak) 0.85f else 0.35f),
                                radius = radius - 1.5.dp.toPx(),
                                style = Stroke(width = 2.2.dp.toPx())
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = if (isActiveStreak) "🔥$streakDays" else "🌱0",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isActiveStreak) SoftWarmAccent else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("wellness_habit_streak_count")
                            )
                            Text(
                                text = if (streakDays == 1) "DAY" else "DAYS",
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                streakDays >= 7 -> "$streakDays-Day Habit Streak! Unstoppable 🔥"
                                streakDays >= 2 -> "$streakDays Consecutive Days of Habits 🔥"
                                streakDays == 1 -> "1-Day Habit Streak Started! ✨"
                                else -> "Start Your Habit Consistency Streak"
                            },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isActiveStreak) SoftWarmAccent else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = when {
                                allMetToday -> "All ${stats.habitsTotalGoals} daily habit goals met today! Keep the momentum going."
                                isActiveStreak -> "${stats.habitsGoalMetToday} of ${stats.habitsTotalGoals} met today — finish all to extend your $streakDays-day streak."
                                else -> "Complete all ${stats.habitsTotalGoals} daily habit goals today to ignite a new streak."
                            },
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Celebratory banner toast when a habit goal is completed or streak increases
                AnimatedVisibility(
                    visible = isBurstAnimating && !celebrationHeadline.isNullOrBlank(),
                    enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.88f, animationSpec = tween(180)),
                    exit = fadeOut(tween(240))
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = SoftWarmAccent.copy(alpha = 0.22f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.8.dp, SoftWarmAccent.copy(alpha = 0.65f), RoundedCornerShape(50))
                            .testTag("wellness_habit_celebration_banner")
                    ) {
                        Text(
                            text = celebrationHeadline.orEmpty(),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = SoftWarmAccent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                // 7-Day Visual Consistency Strip
                if (stats.last7DaysHabitStatus.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp)
                            .testTag("wellness_habit_streak_7day_strip"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        stats.last7DaysHabitStatus.forEach { dayStatus ->
                            HabitDayNode(dayStatus = dayStatus)
                        }
                    }
                }
            }

            // Confetti & particle burst canvas overlay rendered across the streak card on goal completion
            if (isBurstAnimating) {
                val p = burstProgress.value
                Canvas(
                    modifier = Modifier
                        .matchParentSize()
                        .testTag("wellness_habit_celebration_burst")
                ) {
                    val originX = 35.dp.toPx().coerceAtMost(size.width * 0.35f)
                    val originY = 33.dp.toPx().coerceAtMost(size.height * 0.5f)
                    val maxRadiusPx = size.width.coerceAtLeast(180.dp.toPx()) * 0.72f

                    // Expanding golden shockwave ring around the streak emblem
                    val ringRadius = (18.dp.toPx() + maxRadiusPx * 0.42f * p)
                    val ringAlpha = ((1f - p) * 0.55f).coerceIn(0f, 1f)
                    drawCircle(
                        color = SoftWarmAccent.copy(alpha = ringAlpha),
                        radius = ringRadius,
                        center = Offset(originX, originY),
                        style = Stroke(width = (3.dp.toPx() * (1f - p * 0.6f)).coerceAtLeast(1f))
                    )

                    particles.forEach { particle ->
                        val (dx, dy, alpha) = computeHabitParticlePosition(
                            particle = particle,
                            progress = p,
                            maxRadiusPx = maxRadiusPx
                        )
                        if (alpha > 0.01f) {
                            val px = originX + dx
                            val py = originY + dy
                            val particleColor = Color(particle.colorHex).copy(alpha = alpha)
                            val baseSizePx = particle.sizeDp.dp.toPx()
                            if (particle.isRibbon) {
                                rotate(
                                    degrees = particle.spinSpeed * p,
                                    pivot = Offset(px, py)
                                ) {
                                    drawRect(
                                        color = particleColor,
                                        topLeft = Offset(px - baseSizePx * 0.7f, py - baseSizePx * 0.32f),
                                        size = Size(baseSizePx * 1.4f, baseSizePx * 0.64f)
                                    )
                                }
                            } else {
                                drawCircle(
                                    color = particleColor,
                                    radius = baseSizePx * 0.55f,
                                    center = Offset(px, py)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HabitDayNode(dayStatus: HabitDayStatus) {
    val isMet = dayStatus.allGoalsMet
    val fraction = dayStatus.completionFraction
    val ringColor = when {
        isMet -> SoftWarmAccent
        fraction > 0f -> SoftAquaAccent
        dayStatus.isToday -> MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.30f)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier.testTag("habit_streak_day_${dayStatus.dayKey}")
    ) {
        Box(
            modifier = Modifier.size(28.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokePx = 2.2.dp.toPx()
                val radius = (size.minDimension - strokePx) / 2f
                if (isMet) {
                    drawCircle(
                        color = SoftWarmAccent.copy(alpha = 0.24f),
                        radius = radius
                    )
                    drawCircle(
                        color = SoftWarmAccent,
                        radius = radius,
                        style = Stroke(width = strokePx)
                    )
                } else {
                    drawCircle(
                        color = ringColor.copy(alpha = 0.22f),
                        radius = radius,
                        style = Stroke(width = strokePx)
                    )
                    if (fraction > 0f) {
                        drawArc(
                            color = SoftAquaAccent,
                            startAngle = -90f,
                            sweepAngle = 360f * fraction,
                            useCenter = false,
                            style = Stroke(width = strokePx)
                        )
                    } else if (dayStatus.isToday) {
                        drawCircle(
                            color = ringColor,
                            radius = radius,
                            style = Stroke(width = 1.4.dp.toPx())
                        )
                    }
                }
            }
            Text(
                text = when {
                    isMet -> "✓"
                    dayStatus.goalsMet > 0 -> "${dayStatus.goalsMet}"
                    else -> "·"
                },
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = when {
                    isMet -> SoftWarmAccent
                    dayStatus.goalsMet > 0 -> SoftAquaAccent
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
        Text(
            text = if (dayStatus.isToday) "Today" else dayStatus.dayLabel,
            fontSize = 9.5.sp,
            fontWeight = if (dayStatus.isToday || isMet) FontWeight.Bold else FontWeight.Normal,
            color = when {
                isMet -> SoftWarmAccent
                dayStatus.isToday -> MaterialTheme.colorScheme.onSurface
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
    }
}

/**
 * Pure helper that converts [HabitMonthCalendar] into 7-column week rows (`Sunday..Saturday`),
 * padding leading and trailing positions in the first and last week with `null`.
 */
internal fun buildHabitMonthGridRows(
    calendar: HabitMonthCalendar
): List<List<HabitMonthDayCell?>> {
    if (calendar.days.isEmpty()) return emptyList()
    val leading = calendar.leadingEmptyCells.coerceIn(0, 6)
    val totalSlots = leading + calendar.days.size
    val rowCount = (totalSlots + 6) / 7
    val padded = ArrayList<HabitMonthDayCell?>(rowCount * 7)
    repeat(leading) { padded.add(null) }
    padded.addAll(calendar.days)
    while (padded.size < rowCount * 7) {
        padded.add(null)
    }
    return padded.chunked(7)
}

/**
 * Calendar-style monthly grid card inside the Wellness sheet that visualizes habit completion
 * across the entire current month at a glance.
 */
@Composable
private fun HabitMonthlyCalendarGridCard(
    calendar: HabitMonthCalendar
) {
    val weekRows = remember(calendar) { buildHabitMonthGridRows(calendar) }
    val todayDayNumber = remember(calendar) {
        calendar.days.firstOrNull { it.isToday }?.dayOfMonth ?: 1
    }
    var selectedDayOfMonth by remember(calendar.year, calendar.monthZeroBased) {
        mutableIntStateOf(todayDayNumber)
    }
    val selectedCell = remember(calendar, selectedDayOfMonth) {
        calendar.days.firstOrNull { it.dayOfMonth == selectedDayOfMonth }
            ?: calendar.days.firstOrNull { it.isToday }
            ?: calendar.days.firstOrNull()
    }

    val weekdayHeaders = remember { listOf("S", "M", "T", "W", "T", "F", "S") }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 0.9.dp,
                color = Color.White.copy(alpha = 0.12f),
                shape = RoundedCornerShape(14.dp)
            )
            .testTag("wellness_habit_month_calendar_card")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Month header & at-a-glance monthly consistency pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "📅 ${calendar.monthTitle}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("wellness_habit_month_title")
                    )
                    Text(
                        text = "${calendar.perfectDaysCount} full-goal ${if (calendar.perfectDaysCount == 1) "day" else "days"} · ${calendar.activeDaysCount} active this month",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("wellness_habit_month_summary")
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (calendar.perfectDaysCount > 0) {
                        SoftWarmAccent.copy(alpha = 0.18f)
                    } else {
                        SoftAquaAccent.copy(alpha = 0.15f)
                    },
                    modifier = Modifier
                        .border(
                            width = 0.8.dp,
                            color = if (calendar.perfectDaysCount > 0) {
                                SoftWarmAccent.copy(alpha = 0.55f)
                            } else {
                                SoftAquaAccent.copy(alpha = 0.45f)
                            },
                            shape = RoundedCornerShape(50)
                        )
                        .testTag("wellness_habit_month_consistency_badge")
                ) {
                    Text(
                        text = "${calendar.monthlyConsistencyPercent}% month",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (calendar.perfectDaysCount > 0) SoftWarmAccent else SoftAquaAccent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // 7-column weekday header (Sun..Sat)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wellness_habit_month_weekday_header"),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                weekdayHeaders.forEach { label ->
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                        )
                    }
                }
            }

            // Calendar week rows (7 columns per row)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wellness_habit_month_grid"),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                weekRows.forEach { week ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        week.forEach { cell ->
                            if (cell == null) {
                                Spacer(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(32.dp)
                                )
                            } else {
                                HabitMonthGridCell(
                                    cell = cell,
                                    isSelected = selectedCell?.dayOfMonth == cell.dayOfMonth,
                                    onClick = { selectedDayOfMonth = cell.dayOfMonth },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // Selected day detail strip + compact legend
            if (selectedCell != null) {
                val detailText = when {
                    selectedCell.isFuture ->
                        "Day ${selectedCell.dayOfMonth}: Upcoming day (${selectedCell.totalGoals} daily ${if (selectedCell.totalGoals == 1) "goal" else "goals"} scheduled)"
                    selectedCell.allGoalsMet -> {
                        val emojis = if (selectedCell.completedHabitEmojis.isNotEmpty()) {
                            " · " + selectedCell.completedHabitEmojis.joinToString(" ")
                        } else ""
                        val todaySuffix = if (selectedCell.isToday) " (Today)" else ""
                        "Day ${selectedCell.dayOfMonth}$todaySuffix: All ${selectedCell.totalGoals} habit goals met!$emojis"
                    }
                    selectedCell.goalsMet > 0 || selectedCell.totalCheckIns > 0 -> {
                        val emojis = if (selectedCell.completedHabitEmojis.isNotEmpty()) {
                            " · " + selectedCell.completedHabitEmojis.joinToString(" ")
                        } else ""
                        val todaySuffix = if (selectedCell.isToday) " (Today)" else ""
                        "Day ${selectedCell.dayOfMonth}$todaySuffix: ${selectedCell.goalsMet} of ${selectedCell.totalGoals} goals met (${selectedCell.totalCheckIns} check-ins)$emojis"
                    }
                    selectedCell.isToday ->
                        "Day ${selectedCell.dayOfMonth} (Today): 0 of ${selectedCell.totalGoals} goals met so far"
                    else ->
                        "Day ${selectedCell.dayOfMonth}: No habit check-ins logged"
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.45f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wellness_habit_month_selected_day_detail")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = detailText,
                            fontSize = 10.5.sp,
                            color = when {
                                selectedCell.allGoalsMet -> SoftWarmAccent
                                selectedCell.goalsMet > 0 -> SoftAquaAccent
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Legend row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wellness_habit_month_legend"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CalendarLegendItem(color = SoftWarmAccent, label = "All goals met")
                CalendarLegendItem(color = SoftAquaAccent, label = "Partial progress")
                CalendarLegendItem(
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                    label = "Upcoming / missed"
                )
            }
        }
    }
}

@Composable
private fun HabitMonthGridCell(
    cell: HabitMonthDayCell,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fraction = cell.completionFraction
    val hasPartialProgress = !cell.allGoalsMet && (cell.goalsMet > 0 || cell.totalCheckIns > 0)

    val backgroundColor = when {
        cell.allGoalsMet -> SoftWarmAccent.copy(alpha = 0.24f)
        hasPartialProgress -> SoftAquaAccent.copy(alpha = (0.12f + 0.16f * fraction).coerceIn(0.12f, 0.28f))
        cell.isToday -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
        cell.isFuture -> Color.Transparent
        else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.25f)
    }

    val borderColor = when {
        isSelected && cell.allGoalsMet -> SoftWarmAccent
        isSelected -> SoftAquaAccent
        cell.isToday && cell.allGoalsMet -> SoftWarmAccent
        cell.isToday -> SoftAquaAccent.copy(alpha = 0.85f)
        cell.allGoalsMet -> SoftWarmAccent.copy(alpha = 0.65f)
        hasPartialProgress -> SoftAquaAccent.copy(alpha = 0.50f)
        cell.isFuture -> MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
    }

    val textColor = when {
        cell.allGoalsMet -> SoftWarmAccent
        hasPartialProgress -> SoftAquaAccent
        cell.isToday -> MaterialTheme.colorScheme.onSurface
        cell.isFuture -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
    }

    Box(
        modifier = modifier
            .height(32.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(backgroundColor)
            .border(
                width = if (cell.isToday || isSelected) 1.4.dp else 0.8.dp,
                color = borderColor,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable { onClick() }
            .semantics {
                contentDescription = "Day ${cell.dayOfMonth}: ${cell.goalsMet} of ${cell.totalGoals} habit goals met"
            }
            .testTag("habit_month_day_${cell.dayOfMonth}"),
        contentAlignment = Alignment.Center
    ) {
        // Subtle progress arc on partial days
        if (hasPartialProgress && fraction > 0f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 1.6.dp.toPx()
                val arcDiameter = (size.minDimension - strokeWidth * 2f).coerceAtLeast(4f)
                val topLeft = Offset((size.width - arcDiameter) / 2f, (size.height - arcDiameter) / 2f)
                drawArc(
                    color = SoftAquaAccent.copy(alpha = 0.55f),
                    startAngle = -90f,
                    sweepAngle = 360f * fraction,
                    useCenter = false,
                    topLeft = topLeft,
                    size = Size(arcDiameter, arcDiameter),
                    style = Stroke(width = strokeWidth)
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = cell.dayOfMonth.toString(),
                fontSize = 10.5.sp,
                fontWeight = if (cell.isToday || cell.allGoalsMet || isSelected) {
                    FontWeight.Bold
                } else {
                    FontWeight.Medium
                },
                color = textColor
            )
            // Tiny completion status dot under the date number
            if (!cell.isFuture && (cell.allGoalsMet || hasPartialProgress || cell.isToday)) {
                Box(
                    modifier = Modifier
                        .size(3.5.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                cell.allGoalsMet -> SoftWarmAccent
                                hasPartialProgress -> SoftAquaAccent
                                else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                            }
                        )
                )
            }
        }
    }
}

@Composable
private fun CalendarLegendItem(
    color: Color,
    label: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            fontSize = 9.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        com.example.ui.components.ios.IosSwitch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SettingSlider(label: String, value: Int, min: Int, max: Int, step: Int, onChange: (Int) -> Unit) {
    Column {
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Slider(
            value = value.toFloat(),
            onValueChange = { v -> onChange(((v / step).toInt() * step).coerceIn(min, max)) },
            valueRange = min.toFloat()..max.toFloat(),
            steps = ((max - min) / step - 1).coerceAtLeast(0)
        )
    }
}


