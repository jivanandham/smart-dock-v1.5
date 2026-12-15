package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.health.FitbitBpmUiState
import com.example.data.health.HeartRateAnalytics
import com.example.data.health.HeartRateConnectionStatus
import com.example.data.health.HeartRateSamplePoint
import com.example.data.health.HeartRateZone
import com.example.ui.theme.AppleAmberGold
import com.example.ui.theme.AppleCoralRed
import com.example.ui.theme.AppleCyanTeal
import com.example.ui.theme.AppleGlassElevated
import com.example.ui.theme.AppleLabelPrimary
import com.example.ui.theme.AppleLabelSecondary
import com.example.ui.theme.AppleLabelTertiary
import com.example.ui.theme.AppleMidnightSurface
import com.example.ui.theme.AppleSpringEmerald
import com.example.ui.theme.AppleWarmOrange
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.appleGlassBorderBrush
import com.example.ui.theme.appleGlassCardBrush
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class HealthConnectUiActions(
    val requestPermissions: () -> Unit = {},
    val openPlayStore: () -> Unit = {},
    val openSettings: () -> Unit = {},
    val openFitbitApp: () -> Unit = {},
    val showRationale: () -> Unit = {}
)

val LocalHealthConnectActions = compositionLocalOf { HealthConnectUiActions() }

@Composable
private fun rememberHeartPulseScale(bpm: Int?, active: Boolean): Float {
    if (!active) return 1f
    val periodMs = HeartRateAnalytics.pulsePeriodMs(bpm)
    val transition = rememberInfiniteTransition(label = "heart_bpm_pulse")
    val scale by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.16f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = (periodMs / 2).coerceAtLeast(240), easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "heart_pulse_scale"
    )
    return scale
}

private fun zoneAccentColor(zone: HeartRateZone?): Color = when (zone) {
    HeartRateZone.RESTING -> AppleSpringEmerald
    HeartRateZone.LIGHT -> AppleCyanTeal
    HeartRateZone.FAT_BURN -> AppleAmberGold
    HeartRateZone.CARDIO -> AppleWarmOrange
    HeartRateZone.PEAK -> AppleCoralRed
    null -> AppleCoralRed
}

/**
 * Compact Liquid-Glass BPM pill integrated into the always-dark StandBy Home clock screen.
 */
@Composable
fun StandByBpmPill(
    state: FitbitBpmUiState,
    currentTimeMillis: Long,
    compact: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isConnectedWithReading = state.status == HeartRateConnectionStatus.CONNECTED &&
        state.hasAnyBpmReading
    val heroNumber = state.latestBpm ?: state.avgBpmToday ?: state.restingBpm ?: state.maxBpmToday
    val pulseScale = rememberHeartPulseScale(
        bpm = heroNumber,
        active = isConnectedWithReading
    )
    val pillAccent = if (isConnectedWithReading) AppleCoralRed else AppleLabelSecondary
    val cornerShape = RoundedCornerShape(50)

    Surface(
        shape = cornerShape,
        color = Color.Transparent,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .defaultMinSize(minHeight = if (compact) 36.dp else 48.dp)
            .clip(cornerShape)
            .background(appleGlassCardBrush())
            .border(
                width = 0.9.dp,
                brush = appleGlassBorderBrush(pillAccent, topAlpha = 0.34f, bottomAlpha = 0.10f),
                shape = cornerShape
            )
            .clickable { onClick() }
            .testTag("standby_bpm_pill")
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 11.dp else 16.dp,
                vertical = if (compact) 6.dp else 9.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = if (isConnectedWithReading) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                contentDescription = "Fitbit heart rate",
                tint = AppleCoralRed,
                modifier = Modifier
                    .size(if (compact) 14.dp else 17.dp)
                    .graphicsLayer {
                        scaleX = pulseScale
                        scaleY = pulseScale
                    }
            )
            Spacer(modifier = Modifier.width(if (compact) 6.dp else 8.dp))

            when {
                isConnectedWithReading && heroNumber != null -> {
                    Text(
                        text = "$heroNumber",
                        style = TextStyle(
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (compact) 14.sp else 17.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = AppleLabelPrimary,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (state.latestBpm != null) "BPM" else "RHR",
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (compact) 10.sp else 11.sp,
                        letterSpacing = 0.5.sp,
                        color = AppleCoralRed,
                        maxLines = 1
                    )
                    if (!compact) {
                        val resting = state.restingBpm
                        val minToday = state.minBpmToday
                        val maxToday = state.maxBpmToday
                        if (resting != null && state.latestBpm != null) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "·  RHR $resting",
                                style = TextStyle(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.5.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = AppleSpringEmerald,
                                maxLines = 1
                            )
                        }
                        if (minToday != null && maxToday != null) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "·  $minToday–$maxToday",
                                style = TextStyle(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 11.5.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = AppleLabelSecondary,
                                maxLines = 1
                            )
                        } else if (state.latestSampleTimeMillis != null) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "·  ${HeartRateAnalytics.formatRelativeSampleAge(state.latestSampleTimeMillis, currentTimeMillis)}",
                                fontFamily = PlusJakartaSansFontFamily,
                                fontSize = 11.sp,
                                color = AppleLabelSecondary,
                                maxLines = 1
                            )
                        }
                    } else if (state.restingBpm != null && state.latestBpm != null) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "· ${state.restingBpm}",
                            style = TextStyle(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = AppleSpringEmerald,
                            maxLines = 1
                        )
                    }
                }

                state.status == HeartRateConnectionStatus.CONNECTED_EMPTY -> {
                    Text(
                        text = if (compact) "Fitbit Sync" else "Fitbit HR · Tap to sync in Health Connect",
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = if (compact) 11.5.sp else 12.5.sp,
                        color = AppleLabelSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                state.status == HeartRateConnectionStatus.PERMISSION_REQUIRED -> {
                    Text(
                        text = if (compact) "BPM · Connect" else "Fitbit BPM · Connect Health Connect",
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = if (compact) 11.5.sp else 13.sp,
                        color = AppleLabelPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                state.status == HeartRateConnectionStatus.UPDATE_REQUIRED -> {
                    Text(
                        text = if (compact) "BPM · Update" else "Health Connect · Update Required",
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = if (compact) 11.5.sp else 13.sp,
                        color = AppleWarmOrange,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                state.status == HeartRateConnectionStatus.CHECKING -> {
                    Text(
                        text = if (compact) "BPM…" else "Fitbit BPM · Checking…",
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = if (compact) 11.5.sp else 13.sp,
                        color = AppleLabelSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                else -> {
                    Text(
                        text = if (compact) "BPM · Setup" else "Fitbit BPM · Health Connect",
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = if (compact) 11.5.sp else 13.sp,
                        color = AppleLabelSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Full Wellness sheet card showing Fitbit/Google Fit heart rate telemetry, resting HR,
 * today's min–max range, intraday sparkline, and Health Connect onboarding/refresh controls.
 */
@Composable
fun WellnessHeartRateCard(
    state: FitbitBpmUiState,
    currentTimeMillis: Long,
    onConnectClick: () -> Unit,
    onUpdateHealthConnectClick: () -> Unit,
    onRefreshClick: () -> Unit,
    onOpenHealthSettingsClick: () -> Unit,
    onOpenFitbitClick: () -> Unit = {},
    onShowRationaleClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(22.dp)
    val accent = AppleCoralRed
    val pulseScale = rememberHeartPulseScale(
        bpm = state.latestBpm ?: state.restingBpm,
        active = state.status == HeartRateConnectionStatus.CONNECTED && state.hasAnyBpmReading
    )

    Surface(
        shape = cardShape,
        color = Color.Transparent,
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(appleGlassCardBrush())
            .border(
                width = 1.dp,
                brush = appleGlassBorderBrush(accent, topAlpha = 0.36f, bottomAlpha = 0.10f),
                shape = cardShape
            )
            .testTag("wellness_heart_rate_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Card Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "FITBIT HEART RATE",
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        letterSpacing = 1.1.sp,
                        color = AppleCoralRed
                    )
                    val sourceSub = buildString {
                        append(state.sourceLabel ?: "Fitbit / Google Fit")
                        append(" · Health Connect")
                    }
                    Text(
                        text = sourceSub,
                        fontFamily = PlusJakartaSansFontFamily,
                        fontSize = 11.5.sp,
                        color = AppleLabelSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onShowRationaleClick,
                        modifier = Modifier.testTag("wellness_bpm_info_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = "Heart rate privacy details",
                            tint = AppleLabelSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onRefreshClick,
                        enabled = !state.isRefreshing,
                        modifier = Modifier.testTag("wellness_bpm_refresh_button")
                    ) {
                        if (state.isRefreshing) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = AppleCoralRed,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Refresh Fitbit heart rate",
                                tint = AppleCoralRed,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }

            when (state.status) {
                HeartRateConnectionStatus.CHECKING -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = AppleCoralRed,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Checking Health Connect heart rate permissions…",
                            fontFamily = PlusJakartaSansFontFamily,
                            fontSize = 12.5.sp,
                            color = AppleLabelSecondary
                        )
                    }
                }

                HeartRateConnectionStatus.PERMISSION_REQUIRED -> {
                    Text(
                        text = "Allow read-only Heart Rate & Resting Heart Rate access in Health Connect to show live Fitbit BPM and your daily range.",
                        fontFamily = PlusJakartaSansFontFamily,
                        fontSize = 12.5.sp,
                        color = AppleLabelSecondary
                    )
                    Button(
                        onClick = onConnectClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AppleCoralRed,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("wellness_bpm_connect_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Favorite,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.hc_connect_cta),
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                    }
                }

                HeartRateConnectionStatus.UPDATE_REQUIRED -> {
                    Text(
                        text = "Android Health Connect needs an update or installation on this device before Fitbit BPM can sync.",
                        fontFamily = PlusJakartaSansFontFamily,
                        fontSize = 12.5.sp,
                        color = AppleLabelSecondary
                    )
                    Button(
                        onClick = onUpdateHealthConnectClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AppleWarmOrange,
                            contentColor = Color.Black
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("wellness_bpm_update_button")
                    ) {
                        Text(
                            text = stringResource(R.string.hc_update_cta),
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }

                HeartRateConnectionStatus.UNAVAILABLE -> {
                    Text(
                        text = "Android Health Connect isn't available on this Android build or emulator. On a phone with Fitbit + Health Connect enabled, your BPM telemetry appears here automatically.",
                        fontFamily = PlusJakartaSansFontFamily,
                        fontSize = 12.5.sp,
                        color = AppleLabelSecondary
                    )
                }

                HeartRateConnectionStatus.CONNECTED_EMPTY -> {
                    Text(
                        text = "Permissions are active, but Health Connect currently has 0 heart rate records from Fitbit in the last 29 days.\n• Open Fitbit → You/Settings → Health Connect and allow Heart Rate write.\n• Pull down on Fitbit Today to sync your tracker, then tap Refresh.",
                        fontFamily = PlusJakartaSansFontFamily,
                        fontSize = 12.5.sp,
                        color = AppleLabelSecondary
                    )
                    state.diagnosticsHint?.let { diag ->
                        Text(
                            text = diag,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = AppleLabelTertiary
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (state.hasFitbitInstalled) {
                            Button(
                                onClick = onOpenFitbitClick,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AppleCoralRed,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("wellness_bpm_open_fitbit_button")
                            ) {
                                Text(
                                    text = "Open Fitbit",
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.5.sp
                                )
                            }
                        }
                        Button(
                            onClick = onRefreshClick,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AppleCoralRed.copy(alpha = 0.22f),
                                contentColor = AppleCoralRed
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("wellness_bpm_empty_refresh_button")
                        ) {
                            Text(
                                text = stringResource(R.string.hc_refresh_cta),
                                fontFamily = PlusJakartaSansFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.5.sp
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenHealthSettingsClick,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("wellness_bpm_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Settings,
                                contentDescription = "Open Health Connect settings",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Settings", fontSize = 12.5.sp)
                        }
                    }
                }

                HeartRateConnectionStatus.ERROR -> {
                    Text(
                        text = state.errorMessage ?: "Couldn't read Health Connect heart rate right now.",
                        fontFamily = PlusJakartaSansFontFamily,
                        fontSize = 12.5.sp,
                        color = AppleCoralRed
                    )
                    Button(
                        onClick = onRefreshClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AppleCoralRed,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("wellness_bpm_retry_button")
                    ) {
                        Text("Retry Sync", fontWeight = FontWeight.SemiBold)
                    }
                }

                HeartRateConnectionStatus.CONNECTED -> {
                    val heroBpm = state.latestBpm ?: state.avgBpmToday ?: state.restingBpm ?: state.maxBpmToday
                    val zone = state.zone
                    val zoneColor = zoneAccentColor(zone)

                    // Hero BPM Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = heroBpm?.toString() ?: "--",
                                    style = TextStyle(
                                        fontFamily = SpaceGroteskFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 40.sp,
                                        letterSpacing = (-1).sp,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = AppleLabelPrimary
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (state.latestBpm != null) "BPM" else "RHR BPM",
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = AppleCoralRed,
                                    modifier = Modifier.padding(bottom = 7.dp)
                                )
                            }
                            val sampleAgeText = state.latestSampleTimeMillis?.let { ts ->
                                "Updated ${HeartRateAnalytics.formatRelativeSampleAge(ts, currentTimeMillis)}"
                            } ?: "Today's baseline"
                            Text(
                                text = sampleAgeText,
                                fontFamily = PlusJakartaSansFontFamily,
                                fontSize = 11.5.sp,
                                color = AppleLabelSecondary
                            )
                        }

                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(AppleCoralRed.copy(alpha = 0.16f))
                                    .border(1.dp, AppleCoralRed.copy(alpha = 0.35f), CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Favorite,
                                    contentDescription = "Active heart rate indicator",
                                    tint = AppleCoralRed,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .graphicsLayer {
                                            scaleX = pulseScale
                                            scaleY = pulseScale
                                        }
                                )
                            }
                            if (zone != null) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = zoneColor.copy(alpha = 0.16f),
                                    modifier = Modifier.border(
                                        width = 0.8.dp,
                                        color = zoneColor.copy(alpha = 0.45f),
                                        shape = RoundedCornerShape(50)
                                    )
                                ) {
                                    Text(
                                        text = zone.label,
                                        fontFamily = PlusJakartaSansFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 10.5.sp,
                                        color = zoneColor,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Intraday Sparkline
                    HeartRateSparklineSection(
                        points = state.intradayPoints,
                        isTodayData = state.isTodayData
                    )

                    // 3-Column Telemetry Strip: Resting HR, Daily Min–Max, Daily Avg
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BpmStatTile(
                            label = "RESTING",
                            value = state.restingBpm?.let { "$it bpm" } ?: "--",
                            accentColor = AppleSpringEmerald,
                            modifier = Modifier.weight(1f)
                        )
                        BpmStatTile(
                            label = "TODAY RANGE",
                            value = if (state.minBpmToday != null && state.maxBpmToday != null) {
                                "${state.minBpmToday}–${state.maxBpmToday}"
                            } else {
                                "--"
                            },
                            accentColor = AppleCoralRed,
                            modifier = Modifier.weight(1f)
                        )
                        BpmStatTile(
                            label = "TODAY AVG",
                            value = state.avgBpmToday?.let { "$it bpm" } ?: "--",
                            accentColor = AppleCyanTeal,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = onOpenHealthSettingsClick,
                            modifier = Modifier.testTag("wellness_bpm_manage_access")
                        ) {
                            Text(
                                text = "Health Connect Access",
                                fontFamily = PlusJakartaSansFontFamily,
                                fontSize = 11.5.sp,
                                color = AppleLabelSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeartRateSparklineSection(
    points: List<HeartRateSamplePoint>,
    isTodayData: Boolean = true,
    modifier: Modifier = Modifier
) {
    val timeFormatter = SimpleDateFormat("HH:mm", Locale.getDefault())
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = AppleMidnightSurface.copy(alpha = 0.72f),
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 0.8.dp,
                color = Color.White.copy(alpha = 0.08f),
                shape = RoundedCornerShape(14.dp)
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (points.size >= 2) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                ) {
                    val minVal = points.minOf { it.bpm }.toFloat()
                    val maxVal = points.maxOf { it.bpm }.toFloat()
                    val span = (maxVal - minVal).coerceAtLeast(10f)
                    val padTop = 6f
                    val padBottom = 6f
                    val drawHeight = (size.height - padTop - padBottom).coerceAtLeast(1f)

                    // Subtle dashed midline guide
                    drawLine(
                        color = Color.White.copy(alpha = 0.09f),
                        start = Offset(0f, size.height * 0.5f),
                        end = Offset(size.width, size.height * 0.5f),
                        strokeWidth = 1.5f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                    )

                    val coords = points.mapIndexed { index, pt ->
                        val x = (index.toFloat() / (points.size - 1).toFloat()) * size.width
                        val normY = ((pt.bpm - minVal) / span).coerceIn(0f, 1f)
                        val y = padTop + drawHeight * (1f - normY)
                        Offset(x, y)
                    }

                    val linePath = Path().apply {
                        moveTo(coords.first().x, coords.first().y)
                        for (i in 1 until coords.size) {
                            val prev = coords[i - 1]
                            val curr = coords[i]
                            val midX = (prev.x + curr.x) * 0.5f
                            cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                        }
                    }

                    val fillPath = Path().apply {
                        addPath(linePath)
                        lineTo(coords.last().x, size.height)
                        lineTo(coords.first().x, size.height)
                        close()
                    }

                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                AppleCoralRed.copy(alpha = 0.28f),
                                Color.Transparent
                            )
                        )
                    )

                    drawPath(
                        path = linePath,
                        color = AppleCoralRed,
                        style = Stroke(
                            width = 4f,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )

                    val lastPt = coords.last()
                    drawCircle(
                        color = AppleCoralRed.copy(alpha = 0.30f),
                        radius = 10f,
                        center = lastPt
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 4.5f,
                        center = lastPt
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = timeFormatter.format(Date(points.first().timestampMillis)),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        color = AppleLabelTertiary
                    )
                    Text(
                        text = if (isTodayData) "Today's BPM Trend" else "Recent 30d BPM Trend",
                        fontFamily = PlusJakartaSansFontFamily,
                        fontSize = 10.sp,
                        color = AppleLabelTertiary
                    )
                    Text(
                        text = timeFormatter.format(Date(points.last().timestampMillis)),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        color = AppleLabelTertiary
                    )
                }
            } else {
                Text(
                    text = "Intraday trend fills automatically as Fitbit syncs additional heart rate samples today.",
                    fontFamily = PlusJakartaSansFontFamily,
                    fontSize = 11.sp,
                    color = AppleLabelTertiary
                )
            }
        }
    }
}

@Composable
private fun BpmStatTile(
    label: String,
    value: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = AppleGlassElevated.copy(alpha = 0.56f),
        modifier = modifier.border(
            width = 0.8.dp,
            color = accentColor.copy(alpha = 0.22f),
            shape = RoundedCornerShape(14.dp)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = label,
                fontFamily = PlusJakartaSansFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 9.5.sp,
                letterSpacing = 0.7.sp,
                color = AppleLabelSecondary,
                maxLines = 1
            )
            Text(
                text = value,
                style = TextStyle(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.5.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun HealthConnectRationaleDialog(
    onRequestPermissions: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppleMidnightSurface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Favorite,
                    contentDescription = null,
                    tint = AppleCoralRed,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.hc_rationale_title),
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = AppleLabelPrimary
                )
            }
        },
        text = {
            Text(
                text = stringResource(R.string.hc_rationale_body),
                fontFamily = PlusJakartaSansFontFamily,
                fontSize = 13.5.sp,
                color = AppleLabelSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    onDismiss()
                    onRequestPermissions()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = AppleCoralRed,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("hc_rationale_grant_button")
            ) {
                Text("Allow Access")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = {
                        onDismiss()
                        onOpenSettings()
                    },
                    modifier = Modifier.testTag("hc_rationale_settings_button")
                ) {
                    Text("Settings")
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("hc_rationale_close_button")
                ) {
                    Text("Close")
                }
            }
        }
    )
}
