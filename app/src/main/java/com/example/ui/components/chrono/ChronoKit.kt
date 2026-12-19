package com.example.ui.components.chrono

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.ios.IosColors
import com.example.ui.components.ios.IosType
import com.example.ui.components.ios.rememberPressScale

/** Large, light digits used for alarm times and countdowns (the iOS Clock look). */
internal val ClockDigits = IosType.largeTitle.copy(fontWeight = FontWeight.Light, letterSpacing = (-0.5).sp)

/**
 * Top bar shared by the dock's full-screen pages: a back capsule showing the time, the page
 * title, and trailing icon buttons. [center] sits between title and actions (landscape) or
 * on its own row below (portrait).
 */
@Composable
internal fun DockPageHeader(
    title: String,
    clockText: String,
    onBack: () -> Unit,
    isLandscape: Boolean,
    backTag: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    centerWidth: Dp = 380.dp,
    center: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BackCapsule(clockText, onBack, Modifier.testTag(backTag))
            if (isLandscape) {
                PageTitle(title, subtitle, Modifier.weight(1f, fill = false))
                Spacer(Modifier.weight(0.01f))
                if (center != null) Box(Modifier.width(centerWidth)) { center() }
            } else {
                Spacer(Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), content = actions)
        }
        if (!isLandscape) {
            PageTitle(title, subtitle, large = true)
            center?.invoke()
        }
    }
}

@Composable
private fun PageTitle(title: String, subtitle: String?, modifier: Modifier = Modifier, large: Boolean = false) {
    Column(modifier) {
        Text(
            title,
            style = if (large) IosType.largeTitle.copy(fontSize = 30.sp, lineHeight = 36.sp) else IosType.title.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
            color = IosColors.label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { heading() }
        )
        if (subtitle != null) {
            Text(subtitle, style = IosType.footnote, color = IosColors.secondaryLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun BackCapsule(clockText: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .heightIn(min = 40.dp)
            .clip(CircleShape)
            .background(IosColors.cell)
            .clickable(role = Role.Button, onClickLabel = "Back to clock", onClick = onBack)
            .padding(start = 10.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to clock", tint = IosColors.tint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(clockText, style = IosType.subhead.copy(fontWeight = FontWeight.SemiBold), color = IosColors.label)
    }
}

/** Round grey icon button for the header (calendar, settings...). */
@Composable
internal fun HeaderIconButton(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color = IosColors.label) {
    Box(
        modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(IosColors.cell)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
    }
}

/** Dark rounded panel the page content sits on. */
@Composable
internal fun PagePanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xFF111113))
            .border(0.5.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(22.dp))
            .padding(16.dp),
        content = content
    )
}

/**
 * The iOS Clock circle button: a tinted disc with a thin ring around it. [filled] gives the
 * primary look (Start, Pause); otherwise it is the grey secondary (Cancel).
 */
@Composable
internal fun RoundActionButton(
    text: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 76.dp,
    enabled: Boolean = true
) {
    val (interaction, pressScale) = rememberPressScale()
    val alpha = if (enabled) 1f else 0.4f
    Box(
        modifier
            .size(size)
            .scale(pressScale)
            .clip(CircleShape)
            .background(color.copy(alpha = 0.22f * alpha))
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(3.dp)
            .border(1.5.dp, Color.Black, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            style = IosType.body.copy(fontWeight = FontWeight.Medium),
            color = (if (color == IosColors.gray) IosColors.label else color).copy(alpha = alpha),
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

/** Small capsule button ("+5 min", "5 min" presets). */
@Composable
internal fun CapsuleButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = IosColors.label,
    background: Color = IosColors.cell,
    selected: Boolean = false,
    icon: ImageVector? = null
) {
    Row(
        modifier
            .heightIn(min = 40.dp)
            .clip(CircleShape)
            .background(if (selected) color.copy(alpha = 0.22f) else background)
            .then(if (selected) Modifier.border(1.dp, color.copy(alpha = 0.8f), CircleShape) else Modifier)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, style = IosType.subhead.copy(fontWeight = FontWeight.Medium), color = color, maxLines = 1)
    }
}

/** Countdown ring: a dim track with the remaining fraction drawn in [color], content centred. */
@Composable
internal fun CountdownRing(
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier,
    stroke: Dp = 8.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val animated by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(400, easing = FastOutSlowInEasing), label = "ring")
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = stroke.toPx()
            val d = size.minDimension - w
            val tl = Offset((size.width - d) / 2f, (size.height - d) / 2f)
            drawArc(IosColors.fill, 0f, 360f, false, tl, Size(d, d), style = Stroke(w))
            drawArc(color, -90f, 360f * animated, false, tl, Size(d, d), style = Stroke(w, cap = StrokeCap.Round))
        }
        content()
    }
}
