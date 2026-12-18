package com.example.ui.components.ios

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.height
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * Drop-in replacement for Material's `AlertDialog` with the look of a UIAlertController:
 * a translucent graphite card, a centred title, and the buttons in a bar along the bottom
 * separated by hairlines. Buttons placed in the slots pick up the iOS tint colour.
 *
 * [shape] and [containerColor] are accepted for source compatibility and ignored, so every
 * pop-up in the app looks the same.
 */
@Composable
fun IosAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    @Suppress("UNUSED_PARAMETER") shape: Shape? = null,
    @Suppress("UNUSED_PARAMETER") containerColor: Color? = null,
    properties: DialogProperties = DialogProperties()
) {
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.88f).dp
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            dismissOnBackPress = properties.dismissOnBackPress,
            dismissOnClickOutside = properties.dismissOnClickOutside,
            securePolicy = properties.securePolicy,
            usePlatformDefaultWidth = false
        )
    ) {
        val iosScheme = MaterialTheme.colorScheme.copy(primary = IosColors.tint, onPrimary = Color.White)
        MaterialTheme(colorScheme = iosScheme, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
            Column(
                modifier = modifier
                    .padding(horizontal = 24.dp)
                    .widthIn(min = 290.dp, max = 440.dp)
                    .heightIn(max = maxHeight)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xF2232325))
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(start = 18.dp, end = 18.dp, top = 20.dp, bottom = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CompositionLocalProvider(LocalContentColor provides IosColors.label) {
                        if (icon != null) {
                            CompositionLocalProvider(LocalContentColor provides IosColors.tint) { icon() }
                        }
                        if (title != null) {
                            Box(Modifier.semantics { heading() }) {
                                CompositionLocalProvider(
                                    LocalTextStyle provides IosType.title.copy(textAlign = TextAlign.Center, color = IosColors.label)
                                ) { title() }
                            }
                        }
                        if (text != null) {
                            Box(Modifier.fillMaxWidth()) {
                                CompositionLocalProvider(
                                    LocalTextStyle provides IosType.subhead.copy(color = IosColors.label),
                                    LocalContentColor provides IosColors.label
                                ) { text() }
                            }
                        }
                    }
                }
                HorizontalDivider(thickness = 0.5.dp, color = IosColors.separator)
                CompositionLocalProvider(
                    LocalContentColor provides IosColors.tint,
                    LocalTextStyle provides IosType.body
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .height(IntrinsicSize.Min),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (dismissButton != null) {
                            Box(Modifier.weight(1f).padding(vertical = 4.dp), contentAlignment = Alignment.Center) { AlertSlotTypography(bold = false) { dismissButton() } }
                            VerticalDivider(thickness = 0.5.dp, color = IosColors.separator)
                        }
                        Box(Modifier.weight(1f).padding(vertical = 4.dp), contentAlignment = Alignment.Center) { AlertSlotTypography(bold = true) { confirmButton() } }
                    }
                }
            }
        }
    }
}

/** Material buttons read `labelLarge`; give the alert's buttons the iOS 17sp label instead. */
@Composable
private fun AlertSlotTypography(bold: Boolean, content: @Composable () -> Unit) {
    val base = MaterialTheme.typography
    val label = IosType.body.copy(
        fontSize = IosType.title.fontSize,
        fontWeight = if (bold) androidx.compose.ui.text.font.FontWeight.SemiBold else androidx.compose.ui.text.font.FontWeight.Normal
    )
    MaterialTheme(colorScheme = MaterialTheme.colorScheme, typography = base.copy(labelLarge = label), shapes = MaterialTheme.shapes) {
        content()
    }
}
