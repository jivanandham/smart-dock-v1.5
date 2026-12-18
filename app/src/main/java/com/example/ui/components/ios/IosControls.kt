package com.example.ui.components.ios

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.PlusJakartaSansFontFamily
import kotlin.math.roundToInt

/**
 * iOS system palette (dark appearance) used by the settings kit. Values follow the
 * UIKit semantic colours so grouped lists, fills and tints read like the iPhone.
 */
object IosColors {
    val groupedBackground = Color(0xFF000000)
    val cell = Color(0xFF1C1C1E)
    val cellPressed = Color(0xFF2C2C2E)
    val elevated = Color(0xFF2C2C2E)
    val separator = Color(0xFF38383A)
    val label = Color(0xFFFFFFFF)
    val secondaryLabel = Color(0xFF98989F)
    val tertiaryLabel = Color(0xFF5C5C61)
    val fill = Color(0x3D767680) // tertiarySystemFill
    val tint = Color(0xFF0A84FF)
    val green = Color(0xFF30D158)
    val red = Color(0xFFFF453A)
    val orange = Color(0xFFFF9F0A)
    val yellow = Color(0xFFFFD60A)
    val indigo = Color(0xFF5E5CE6)
    val purple = Color(0xFFBF5AF2)
    val pink = Color(0xFFFF375F)
    val teal = Color(0xFF40C8E0)
    val gray = Color(0xFF8E8E93)
    val switchOff = Color(0xFF39393D)
}

/** iOS text styles (Large Title, Body, Footnote...) mapped onto the app font. */
object IosType {
    val largeTitle = TextStyle(fontFamily = PlusJakartaSansFontFamily, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 40.sp)
    val title = TextStyle(fontFamily = PlusJakartaSansFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 22.sp)
    val body = TextStyle(fontFamily = PlusJakartaSansFontFamily, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 21.sp)
    val subhead = TextStyle(fontFamily = PlusJakartaSansFontFamily, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 19.sp)
    val footnote = TextStyle(fontFamily = PlusJakartaSansFontFamily, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp)
    val caption = TextStyle(fontFamily = PlusJakartaSansFontFamily, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp)
}

/** Spring with an iOS-style response (seconds) and damping ratio. */
internal fun <T> iosSpring(response: Float = 0.35f, damping: Float = 0.86f) = spring<T>(
    dampingRatio = damping,
    stiffness = ((2 * Math.PI / response) * (2 * Math.PI / response)).toFloat()
)

/** Leading inset of separators for rows that carry a 29dp icon tile. */
val IosIconRowDividerInset: Dp = 60.dp

/** Leading inset of separators for rows without an icon. */
val IosPlainRowDividerInset: Dp = 16.dp

// ---------------------------------------------------------------------------------------------
// Grouped list
// ---------------------------------------------------------------------------------------------

/**
 * Inset grouped section: an optional header, rounded card of rows with hairline separators
 * drawn *between* children (never above the first or below the last), and an optional footer.
 */
@Composable
fun IosGroupedSection(
    modifier: Modifier = Modifier,
    header: String? = null,
    footer: String? = null,
    dividerInset: Dp = IosIconRowDividerInset,
    content: @Composable () -> Unit
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (header != null) {
            Text(
                text = header,
                style = IosType.footnote,
                color = IosColors.secondaryLabel,
                modifier = Modifier
                    .padding(start = 16.dp, end = 16.dp, bottom = 7.dp)
                    .semantics { heading() }
            )
        }
        IosSeparatedColumn(
            dividerInset = dividerInset,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(IosColors.cell),
            content = content
        )
        if (footer != null) {
            Text(
                text = footer,
                style = IosType.footnote,
                color = IosColors.secondaryLabel,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 7.dp)
            )
        }
    }
}

/** Vertical layout that draws an inset hairline between consecutive children. */
@Composable
fun IosSeparatedColumn(
    modifier: Modifier = Modifier,
    dividerInset: Dp = IosIconRowDividerInset,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val boundaries = remember { mutableListOf<Int>() }
    Layout(
        content = content,
        modifier = modifier.drawWithContent {
            drawContent()
            val inset = with(density) { dividerInset.toPx() }
            val stroke = with(density) { 0.5.dp.toPx() }.coerceAtLeast(1f)
            boundaries.forEach { y ->
                drawLine(
                    color = IosColors.separator,
                    start = Offset(inset, y - stroke / 2f),
                    end = Offset(size.width, y - stroke / 2f),
                    strokeWidth = stroke
                )
            }
        }
    ) { measurables, constraints ->
        val placeables = measurables.map { it.measure(constraints.copy(minHeight = 0)) }
        val width = placeables.maxOfOrNull { it.width }?.coerceAtLeast(constraints.minWidth) ?: constraints.minWidth
        val height = placeables.sumOf { it.height }
        layout(width, height) {
            boundaries.clear()
            var y = 0
            placeables.forEachIndexed { index, placeable ->
                if (index > 0 && placeable.height > 0) boundaries.add(y)
                placeable.placeRelative(0, y)
                y += placeable.height
            }
        }
    }
}

/** Rounded square tile with a white glyph, like the icons in the iPhone Settings app. */
@Composable
fun IosIconTile(icon: ImageVector, background: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(29.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(
                Brush.verticalGradient(listOf(background.copy(alpha = 1f), lerpDarker(background)))
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
    }
}

private fun lerpDarker(c: Color) = Color(c.red * 0.86f, c.green * 0.86f, c.blue * 0.86f, c.alpha)

/**
 * Generic settings row. [trailing] replaces the value/chevron when given.
 * Rows are at least 48dp tall so they satisfy Android touch-target guidance.
 */
@Composable
fun IosRow(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconBackground: Color = IosColors.gray,
    subtitle: String? = null,
    value: String? = null,
    titleColor: Color = IosColors.label,
    showChevron: Boolean = false,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val bg by animateColorAsState(
        if (pressed && onClick != null) IosColors.cellPressed else Color.Transparent,
        label = "iosRowPress"
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .background(bg)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interaction,
                        indication = null,
                        role = Role.Button,
                        onClick = onClick
                    )
                } else Modifier
            )
            .padding(start = 16.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            IosIconTile(icon, iconBackground)
            Spacer(Modifier.width(15.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = IosType.body, color = titleColor, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = IosType.footnote,
                    color = IosColors.secondaryLabel,
                    modifier = Modifier.padding(top = 1.dp)
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        } else {
            if (value != null) {
                Spacer(Modifier.width(8.dp))
                Text(
                    value,
                    style = IosType.body,
                    color = IosColors.secondaryLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 150.dp)
                )
            }
            if (showChevron) {
                Spacer(Modifier.width(4.dp))
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = IosColors.tertiaryLabel,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

/** Row with a trailing [IosSwitch]; the whole row toggles, and TalkBack reads it as a switch. */
@Composable
fun IosToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconBackground: Color = IosColors.gray,
    subtitle: String? = null,
    enabled: Boolean = true
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onValueChange = onCheckedChange
            )
            .padding(start = 16.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            IosIconTile(icon, iconBackground)
            Spacer(Modifier.width(15.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = IosType.body, color = if (enabled) IosColors.label else IosColors.tertiaryLabel)
            if (subtitle != null) {
                Text(subtitle, style = IosType.footnote, color = IosColors.secondaryLabel, modifier = Modifier.padding(top = 1.dp))
            }
        }
        Spacer(Modifier.width(10.dp))
        IosSwitchVisual(checked = checked, enabled = enabled)
    }
}

/** Row with a checkmark when [selected], used for single-choice lists. */
@Composable
fun IosCheckRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = IosType.body, color = IosColors.label)
            if (subtitle != null) Text(subtitle, style = IosType.footnote, color = IosColors.secondaryLabel)
        }
        if (selected) {
            Icon(Icons.Default.Check, contentDescription = null, tint = IosColors.tint, modifier = Modifier.size(20.dp))
        }
    }
}

/** Plain tinted action row ("Add Alarm", "Reset", destructive actions in red). */
@Composable
fun IosActionRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    destructive: Boolean = false,
    enabled: Boolean = true
) {
    IosRow(
        title = title,
        modifier = modifier,
        titleColor = when {
            !enabled -> IosColors.tertiaryLabel
            destructive -> IosColors.red
            else -> IosColors.tint
        },
        onClick = if (enabled) onClick else null
    )
}

// ---------------------------------------------------------------------------------------------
// Switch
// ---------------------------------------------------------------------------------------------

/** Stand-alone iOS switch (51 × 31) that handles its own clicks. */
@Composable
fun IosSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentDescription: String? = null
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier = modifier
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = interaction,
                indication = null,
                onValueChange = onCheckedChange
            )
            .then(if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription } else Modifier)
            .padding(vertical = 8.dp)
    ) {
        IosSwitchVisual(checked = checked, enabled = enabled, pressed = pressed)
    }
}

/** Drawing of the switch only; the parent supplies the toggle semantics. */
@Composable
fun IosSwitchVisual(checked: Boolean, enabled: Boolean = true, pressed: Boolean = false) {
    val track by animateColorAsState(
        if (checked) IosColors.green else IosColors.switchOff,
        animationSpec = iosSpring(0.3f, 1f),
        label = "switchTrack"
    )
    val thumbWidth by animateDpAsState(if (pressed) 33.dp else 27.dp, iosSpring(0.25f, 0.9f), label = "switchThumbW")
    val progress by animateFloatAsState(if (checked) 1f else 0f, iosSpring(0.32f, 0.78f), label = "switchPos")
    Box(
        modifier = Modifier
            .size(width = 51.dp, height = 31.dp)
            .clip(CircleShape)
            .background(if (enabled) track else track.copy(alpha = 0.45f))
    ) {
        BoxWithConstraints(Modifier.padding(2.dp)) {
            val travel = maxWidth - thumbWidth
            Box(
                modifier = Modifier
                    .offset(x = travel * progress)
                    .size(width = thumbWidth, height = 27.dp)
                    .shadow(3.dp, CircleShape, clip = false)
                    .clip(CircleShape)
                    .background(Color.White)
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Segmented control
// ---------------------------------------------------------------------------------------------

/** iOS segmented control with a sliding selection pill. */
@Composable
fun IosSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (options.isEmpty()) return
    val position by animateFloatAsState(
        selectedIndex.coerceIn(0, options.lastIndex).toFloat(),
        iosSpring(0.32f, 0.86f),
        label = "segmentPos"
    )
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.5f))
            .clip(RoundedCornerShape(9.dp))
            .background(IosColors.fill)
            .padding(2.dp)
    ) {
        val segmentWidth = maxWidth / options.size
        val segmentHeight = maxHeight
        Box(
            modifier = Modifier
                .offset(x = segmentWidth * position)
                .width(segmentWidth)
                .height(segmentHeight)
                .shadow(2.dp, RoundedCornerShape(7.dp), clip = false)
                .clip(RoundedCornerShape(7.dp))
                .background(Color(0xFF636366))
        )
        Row(Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, label ->
                val isSelected = index == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(segmentHeight)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Tab,
                            onClick = { onSelect(index) }
                        )
                        .semantics { this.selected = isSelected },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = IosType.footnote.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = IosColors.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Slider
// ---------------------------------------------------------------------------------------------

/** iOS slider: thin track, tinted fill, white 28dp knob. Accessible as an adjustable value. */
@Composable
fun IosSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    tint: Color = IosColors.tint,
    contentDescription: String? = null,
    onValueChangeFinished: () -> Unit = {}
) {
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1e-6f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    val knob = 28.dp
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .semantics {
                if (contentDescription != null) this.contentDescription = contentDescription
                stateDescription = "${(fraction * 100).roundToInt()}%"
                progressBarRangeInfo = ProgressBarRangeInfo(value, valueRange)
                setProgress { target ->
                    onValueChange(target.coerceIn(valueRange.start, valueRange.endInclusive))
                    onValueChangeFinished()
                    true
                }
            }
    ) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val knobPx = with(density) { knob.toPx() }
        val usable = (widthPx - knobPx).coerceAtLeast(1f)
        fun valueAt(x: Float): Float {
            val f = ((x - knobPx / 2f) / usable).coerceIn(0f, 1f)
            return valueRange.start + f * span
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(44.dp)
                .pointerInput(valueRange, widthPx) {
                    detectTapGestures { offset ->
                        onValueChange(valueAt(offset.x))
                        onValueChangeFinished()
                    }
                }
                .pointerInput(valueRange, widthPx) {
                    detectDragGestures(
                        onDragEnd = onValueChangeFinished,
                        onDragCancel = onValueChangeFinished
                    ) { change, _ ->
                        change.consume()
                        onValueChange(valueAt(change.position.x))
                    }
                }
        ) {
            Canvas(Modifier.fillMaxWidth().height(44.dp)) {
                val cy = size.height / 2f
                val track = 4.dp.toPx()
                val start = knobPx / 2f
                val end = size.width - knobPx / 2f
                val x = start + usable * fraction
                drawLine(IosColors.fill.copy(alpha = 0.6f), Offset(start, cy), Offset(end, cy), track, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                drawLine(tint, Offset(start, cy), Offset(x, cy), track, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            }
            Box(
                Modifier
                    .offset { IntOffset((usable * fraction).roundToInt(), 0) }
                    .align(Alignment.CenterStart)
                    .size(knob)
                    .shadow(4.dp, CircleShape, clip = false)
                    .clip(CircleShape)
                    .background(Color.White)
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Search field and text field
// ---------------------------------------------------------------------------------------------

@Composable
fun IosSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Search"
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(IosColors.fill)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Search, contentDescription = null, tint = IosColors.secondaryLabel, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(placeholder, style = IosType.body, color = IosColors.secondaryLabel)
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = IosType.body.copy(color = IosColors.label),
                cursorBrush = SolidColor(IosColors.tint),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = placeholder }
            )
        }
        if (query.isNotEmpty()) {
            Box(
                Modifier
                    .size(32.dp)
                    .clickable(role = Role.Button) { onQueryChange("") }
                    .semantics { contentDescription = "Clear search" },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Cancel, contentDescription = null, tint = IosColors.secondaryLabel, modifier = Modifier.size(17.dp))
            }
        }
    }
}

/** Inline text-entry row: a label on the left, the editable value on the right. */
@Composable
fun IosTextFieldRow(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = IosType.body, color = IosColors.label, modifier = Modifier.width(110.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(placeholder, style = IosType.body, color = IosColors.tertiaryLabel, maxLines = 1)
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = IosType.body.copy(color = IosColors.label),
                cursorBrush = SolidColor(IosColors.tint),
                keyboardOptions = keyboardOptions,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = label }
            )
        }
    }
}

/** Free-standing padded container inside a grouped card (segmented controls, sliders...). */
@Composable
fun IosCellContent(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) { content() }
}

/** Tappable colour swatch used by the accent picker. */
@Composable
fun IosColorSwatch(
    color: Color,
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ring by animateFloatAsState(if (selected) 1f else 0f, iosSpring(0.3f, 0.8f), label = "swatchRing")
    Column(
        modifier = modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.RadioButton,
                onClick = onClick
            )
            .semantics {
                this.selected = selected
                contentDescription = label
            }
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(Modifier.size(40.dp)) {
            val r = size.minDimension / 2f
            drawCircle(color = Color.White.copy(alpha = 0.9f * ring), radius = r, style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
            drawCircle(color = color, radius = r - 5.dp.toPx())
        }
        Spacer(Modifier.height(4.dp))
        Text(label, style = IosType.caption, color = if (selected) IosColors.label else IosColors.secondaryLabel)
    }
}

/** Animated press scale for custom buttons, used by alerts and sheets. */
@Composable
internal fun rememberPressScale(): Pair<MutableInteractionSource, Float> {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, iosSpring(0.25f, 0.8f), label = "pressScale")
    return interaction to scale
}

/** Horizontal "rubber band" helper for gestures past their limits (UIScrollView formula). */
fun rubberBand(offset: Float, dimension: Float, constant: Float = 0.55f): Float {
    if (dimension <= 0f) return 0f
    val sign = if (offset < 0) -1f else 1f
    val x = kotlin.math.abs(offset)
    return sign * (1f - (1f / ((x * constant / dimension) + 1f))) * dimension
}
