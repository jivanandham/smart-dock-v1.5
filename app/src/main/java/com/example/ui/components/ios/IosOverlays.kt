package com.example.ui.components.ios

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBackIos
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.abs

// ---------------------------------------------------------------------------------------------
// Navigation bar
// ---------------------------------------------------------------------------------------------

/**
 * iOS navigation bar: a "‹ Back" button in the tint colour, a centred inline title and an
 * optional trailing action. When [onBack] is null only the title is shown.
 */
@Composable
fun IosNavigationBar(
    title: String,
    modifier: Modifier = Modifier,
    backLabel: String = "Back",
    onBack: (() -> Unit)? = null,
    titleAlpha: Float = 1f,
    trailing: (@Composable () -> Unit)? = null
) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
    ) {
        // Like UINavigationBar: if "‹ Back label" would run into the centred title, show the
        // chevron alone. Trailing items reserve the same width on both sides.
        val titleWidth = with(density) { measurer.measure(title, IosType.title).size.width.toDp() }
        val labelWidth = with(density) {
            measurer.measure(backLabel, IosType.body.copy(fontSize = IosType.title.fontSize)).size.width.toDp()
        }
        val sideRoom = (maxWidth - titleWidth.coerceAtMost(maxWidth * 0.6f)) / 2
        val showBackText = labelWidth + 34.dp <= sideRoom
        if (onBack != null) {
            Row(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .heightIn(min = 48.dp)
                    .widthIn(min = 48.dp)
                    .clickable(role = Role.Button, onClick = onBack)
                    .semantics { contentDescription = "Back to $backLabel" }
                    .padding(start = 4.dp, end = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBackIos,
                    contentDescription = null,
                    tint = IosColors.tint,
                    modifier = Modifier.size(20.dp)
                )
                if (showBackText) {
                    Text(backLabel, style = IosType.body.copy(fontSize = IosType.title.fontSize), color = IosColors.tint, maxLines = 1)
                }
            }
        }
        Text(
            text = title,
            style = IosType.title,
            color = IosColors.label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.Center)
                .widthIn(max = maxWidth * 0.6f)
                .graphicsLayer { alpha = titleAlpha }
                .semantics { heading() }
        )
        if (trailing != null) {
            Box(Modifier.align(Alignment.CenterEnd).padding(end = 8.dp)) { trailing() }
        }
    }
}

/** Large title shown at the top of a scrolling page, collapsing into the nav bar title. */
@Composable
fun IosLargeTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = IosType.largeTitle,
        color = IosColors.label,
        modifier = modifier
            .padding(start = 16.dp, top = 2.dp, bottom = 8.dp)
            .semantics { heading() }
    )
}

/** Plain tinted text button used in nav bars and sheets ("Done", "Cancel", "Save"). */
@Composable
fun IosTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    bold: Boolean = false,
    enabled: Boolean = true,
    color: Color = IosColors.tint
) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            style = IosType.body.copy(
                fontSize = IosType.title.fontSize,
                fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = if (enabled) color else IosColors.tertiaryLabel
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Alert
// ---------------------------------------------------------------------------------------------

data class IosAlertAction(
    val label: String,
    val onClick: () -> Unit,
    val style: Style = Style.Default
) {
    enum class Style { Default, Preferred, Cancel, Destructive }
}

/**
 * UIAlertController-style alert: 270dp card, centred title and message, actions side by side
 * when there are two, stacked otherwise, separated by hairlines.
 */
@Composable
fun IosAlert(
    title: String,
    onDismissRequest: () -> Unit,
    actions: List<IosAlertAction>,
    message: String? = null,
    content: (@Composable () -> Unit)? = null
) {
    Dialog(onDismissRequest = onDismissRequest, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .width(290.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xF2252527))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 19.dp, bottom = 17.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    title,
                    style = IosType.title,
                    color = IosColors.label,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() }
                )
                if (message != null) {
                    Text(message, style = IosType.footnote, color = IosColors.label, textAlign = TextAlign.Center)
                }
                if (content != null) {
                    Spacer(Modifier.height(8.dp))
                    content()
                }
            }
            HorizontalDivider(thickness = 0.5.dp, color = IosColors.separator)
            if (actions.size == 2) {
                Row(Modifier.fillMaxWidth().height(48.dp)) {
                    AlertButton(actions[0], Modifier.weight(1f))
                    VerticalDivider(thickness = 0.5.dp, color = IosColors.separator)
                    AlertButton(actions[1], Modifier.weight(1f))
                }
            } else {
                actions.forEachIndexed { i, action ->
                    if (i > 0) HorizontalDivider(thickness = 0.5.dp, color = IosColors.separator)
                    AlertButton(action, Modifier.fillMaxWidth().height(48.dp))
                }
            }
        }
    }
}

@Composable
private fun AlertButton(action: IosAlertAction, modifier: Modifier) {
    Box(
        modifier = modifier.clickable(role = Role.Button, onClick = action.onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            action.label,
            style = IosType.body.copy(
                fontSize = IosType.title.fontSize,
                fontWeight = if (action.style == IosAlertAction.Style.Preferred) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = if (action.style == IosAlertAction.Style.Destructive) IosColors.red else IosColors.tint
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Sheet
// ---------------------------------------------------------------------------------------------

/**
 * Bottom sheet with iOS detents: it opens at the medium detent and can be dragged to large.
 * The header has Cancel on the left, the title in the middle and a bold confirm on the right.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IosSheet(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    confirmLabel: String? = null,
    onConfirm: (() -> Unit)? = null,
    confirmEnabled: Boolean = true,
    startExpanded: Boolean = false,
    content: @Composable () -> Unit
) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = startExpanded)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        containerColor = Color(0xFF1C1C1E),
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 6.dp, bottom = 4.dp)
                    .size(width = 36.dp, height = 5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color(0xFF5A5A5F))
            )
        },
        modifier = modifier
    ) {
        Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Box(Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 6.dp)) {
                IosTextButton("Cancel", onDismiss, Modifier.align(Alignment.CenterStart))
                Text(
                    title,
                    style = IosType.title,
                    color = IosColors.label,
                    modifier = Modifier.align(Alignment.Center).semantics { heading() }
                )
                if (confirmLabel != null && onConfirm != null) {
                    IosTextButton(
                        confirmLabel,
                        onConfirm,
                        Modifier.align(Alignment.CenterEnd),
                        bold = true,
                        enabled = confirmEnabled
                    )
                }
            }
            content()
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Wheel picker
// ---------------------------------------------------------------------------------------------

private val WheelRowHeight: Dp = 34.dp
private const val WheelVisibleRows = 5

/**
 * UIPickerView-style wheel. Rows curve away from the centre (scale, fade and a slight
 * rotationX), the list snaps to a row, and the selection band sits behind the centre row.
 * When [cyclic] is true the list repeats so it can be scrolled endlessly.
 */
@Composable
fun IosWheelPicker(
    items: List<String>,
    selectedIndex: Int,
    onSelectedIndexChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    cyclic: Boolean = false,
    contentDescription: String? = null,
    showSelectionBand: Boolean = true
) {
    if (items.isEmpty()) return
    val repeat = if (cyclic) 200 else 1
    val total = items.size * repeat
    val base = if (cyclic) items.size * (repeat / 2) else 0
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = base + selectedIndex.coerceIn(0, items.lastIndex))
    val pad = WheelRowHeight * (WheelVisibleRows / 2)

    val centred by remember {
        derivedStateOf { centredIndex(listState) }
    }
    LaunchedEffect(listState, items.size) {
        snapshotFlow { listState.isScrollInProgress to centredIndex(listState) }
            .distinctUntilChanged()
            .collect { (scrolling, idx) ->
                if (!scrolling) onSelectedIndexChange(idx.mod(items.size))
            }
    }
    LaunchedEffect(selectedIndex) {
        val current = centredIndex(listState).mod(items.size)
        if (current != selectedIndex && !listState.isScrollInProgress) {
            val target = listState.firstVisibleItemIndex - current + selectedIndex
            listState.animateScrollToItem(target.coerceIn(0, total - 1))
        }
    }

    Box(
        modifier = modifier
            .height(WheelRowHeight * WheelVisibleRows)
            .semantics {
                if (contentDescription != null) {
                    this.contentDescription = "$contentDescription, ${items[centred.mod(items.size)]}"
                }
            },
        contentAlignment = Alignment.Center
    ) {
        if (showSelectionBand) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(WheelRowHeight)
                    .clip(RoundedCornerShape(8.dp))
                    .background(IosColors.fill)
            )
        }
        LazyColumn(
            state = listState,
            flingBehavior = rememberSnapFlingBehavior(listState),
            contentPadding = PaddingValues(vertical = pad),
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            items(total) { i ->
                val label = items[i % items.size]
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(WheelRowHeight)
                        .graphicsLayer {
                            val info = listState.layoutInfo
                            val item = info.visibleItemsInfo.firstOrNull { it.index == i }
                            if (item != null) {
                                val viewportCentre = (info.viewportStartOffset + info.viewportEndOffset) / 2f
                                val itemCentre = item.offset + item.size / 2f
                                val d = ((itemCentre - viewportCentre) / (item.size * (WheelVisibleRows / 2f + 0.5f)))
                                    .coerceIn(-1f, 1f)
                                val k = abs(d)
                                alpha = 1f - 0.75f * k
                                scaleX = 1f - 0.12f * k
                                scaleY = 1f - 0.22f * k
                                rotationX = -d * 38f
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        style = IosType.body.copy(fontSize = IosType.title.fontSize),
                        color = IosColors.label,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

private fun centredIndex(state: LazyListState): Int {
    val info = state.layoutInfo
    if (info.visibleItemsInfo.isEmpty()) return state.firstVisibleItemIndex
    val centre = (info.viewportStartOffset + info.viewportEndOffset) / 2
    // contentPadding shifts items by the top padding; offsets are already relative to it.
    return info.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - centre) }?.index
        ?: state.firstVisibleItemIndex
}

/** Labels for a time wheel's hour column. 12-hour labels run 12, 1, 2 … 11. */
fun iosHourLabels(use24h: Boolean): List<String> =
    if (use24h) (0..23).map { "%02d".format(it) } else (0..11).map { if (it == 0) "12" else "$it" }

/** Converts a 24h hour to (hourIndex, isPm) for the 12-hour wheel. */
fun iosTo12h(hour24: Int): Pair<Int, Boolean> = (hour24 % 12) to (hour24 >= 12)

/** Converts a 12-hour wheel selection back to a 24h hour. */
fun iosFrom12h(hourIndex: Int, pm: Boolean): Int = (hourIndex % 12) + if (pm) 12 else 0

/**
 * Time picker in the style of the iOS Clock app: hour and minute wheels sharing one
 * selection band, plus an AM/PM wheel when [use24h] is false.
 */
@Composable
fun IosTimeWheel(
    hour: Int,
    minute: Int,
    use24h: Boolean,
    onTimeChange: (hour: Int, minute: Int) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Time"
) {
    val minutes = remember { (0..59).map { "%02d".format(it) } }
    val (h12, pm) = iosTo12h(hour)
    Box(modifier.fillMaxWidth().height(WheelRowHeight * WheelVisibleRows), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .height(WheelRowHeight)
                .clip(RoundedCornerShape(8.dp))
                .background(IosColors.fill)
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 40.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IosWheelPicker(
                items = iosHourLabels(use24h),
                selectedIndex = if (use24h) hour else h12,
                onSelectedIndexChange = { idx ->
                    val newHour = if (use24h) idx else iosFrom12h(idx, pm)
                    if (newHour != hour) onTimeChange(newHour, minute)
                },
                cyclic = true,
                contentDescription = "$label hour",
                showSelectionBand = false,
                modifier = Modifier.width(72.dp)
            )
            Text(":", style = IosType.title, color = IosColors.label)
            IosWheelPicker(
                items = minutes,
                selectedIndex = minute,
                onSelectedIndexChange = { m -> if (m != minute) onTimeChange(hour, m) },
                cyclic = true,
                contentDescription = "$label minute",
                showSelectionBand = false,
                modifier = Modifier.width(72.dp)
            )
            if (!use24h) {
                IosWheelPicker(
                    items = listOf("AM", "PM"),
                    selectedIndex = if (pm) 1 else 0,
                    onSelectedIndexChange = { idx ->
                        val newHour = iosFrom12h(h12, idx == 1)
                        if (newHour != hour) onTimeChange(newHour, minute)
                    },
                    contentDescription = "$label AM or PM",
                    showSelectionBand = false,
                    modifier = Modifier.width(72.dp)
                )
            }
        }
    }
}
