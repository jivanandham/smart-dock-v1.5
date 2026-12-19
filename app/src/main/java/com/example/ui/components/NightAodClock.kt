package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.SpaceGroteskFontFamily
import kotlin.math.min

/** Always-on-display palette: true black, white digits, everything else barely there. */
object NightAodColors {
    val Background = Color(0xFF000000)
    val Digits = Color(0xFFFFFFFF)
    /** Colon between hours and minutes. */
    val Separator = Color(0xFF2C2C2E)
    /** AM/PM and the date line. */
    val Secondary = Color(0xFF3A3A3C)
}

/**
 * Small burn-in guard used by OLED always-on displays: the clock drifts a few dp to one of
 * nine positions, moving once a minute. Pure so it can be unit tested.
 */
internal fun aodPixelShift(currentTimeMillis: Long, stepDp: Float = 6f): Pair<Float, Float> {
    val minute = Math.floorDiv(currentTimeMillis, 60_000L)
    val slot = Math.floorMod(minute, 9L).toInt()
    return ((slot % 3) - 1) * stepDp to ((slot / 3) - 1) * stepDp
}

/**
 * Night time-only clock, styled like an always-on display.
 * The background is pure #000 so OLED pixels stay off. Only the hour and minute digits are
 * white; the colon, AM/PM and date are dark grey so they don't glow across the room.
 */
@Composable
fun NightAodClock(
    hour: String,
    minute: String,
    amPm: String?,
    dateText: String,
    currentTimeMillis: Long,
    modifier: Modifier = Modifier
) {
    val (shiftX, shiftY) = aodPixelShift(currentTimeMillis)
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(NightAodColors.Background)
            .testTag("night_time_only_fullscreen"),
        contentAlignment = Alignment.Center
    ) {
        // Size digits from whichever side is tighter, so it fills landscape and portrait alike.
        val byWidth = maxWidth.value / 3.7f
        val byHeight = maxHeight.value / 1.9f
        val digitSize = min(byWidth, byHeight).coerceIn(72f, 260f)
        val digitStyle = TextStyle(
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = digitSize.sp,
            letterSpacing = (-digitSize * 0.03f).sp,
            fontFeatureSettings = "tnum"
        )

        Column(
            modifier = Modifier.offset(shiftX.dp, shiftY.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = dateText,
                color = NightAodColors.Secondary,
                fontSize = (digitSize * 0.13f).coerceIn(14f, 26f).sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.5.sp,
                modifier = Modifier.testTag("night_aod_date")
            )
            Spacer(Modifier.height(gap(digitSize, 0.02f)))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = hour,
                    style = digitStyle,
                    color = NightAodColors.Digits,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.testTag("night_aod_hour")
                )
                Text(
                    text = ":",
                    style = digitStyle,
                    color = NightAodColors.Separator,
                    maxLines = 1,
                    modifier = Modifier.offset(y = -(digitSize * 0.06f).dp)
                )
                Text(
                    text = minute,
                    style = digitStyle,
                    color = NightAodColors.Digits,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.testTag("night_aod_minute")
                )
                if (amPm != null) {
                    Spacer(Modifier.width(gap(digitSize, 0.08f)))
                    Text(
                        text = amPm,
                        color = NightAodColors.Secondary,
                        fontSize = (digitSize * 0.16f).coerceIn(14f, 34f).sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.align(Alignment.Bottom).offset(y = -(digitSize * 0.2f).dp)
                    )
                }
            }
        }
    }
}

private fun gap(digitSize: Float, factor: Float): Dp = (digitSize * factor).dp
