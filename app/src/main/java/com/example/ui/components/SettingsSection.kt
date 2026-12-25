package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.FinishSoundStyle
import com.example.model.IntervalSoundStyle
import com.example.model.TimerUiState
import com.example.ui.theme.FinishEmerald
import com.example.ui.theme.FinishEmeraldBright
import com.example.ui.theme.HiitOrange
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateDeep
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateTextMuted
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsCard(
    uiState: TimerUiState,
    onTotalInputChanged: (String) -> Unit,
    onIntervalInputChanged: (String) -> Unit,
    onAdjustTotal: (Double) -> Unit,
    onAdjustInterval: (Double) -> Unit,
    onLengthScaleChanged: (Float) -> Unit,
    onIntervalSoundSelected: (IntervalSoundStyle) -> Unit,
    onFinishSoundSelected: (FinishSoundStyle) -> Unit,
    onTestBeep: () -> Unit,
    onTestFinish: () -> Unit,
    onToggleVibrate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var intervalMenuExpanded by remember { mutableStateOf(false) }
    var finishMenuExpanded by remember { mutableStateOf(false) }

    val settings = uiState.settings

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = SlateSurface,
        border = BorderStroke(1.dp, SlateBorder),
        tonalElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Tune,
                    contentDescription = null,
                    tint = HiitOrange,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = HiitOrange,
                )
            }

            // Duration Inputs with 48dp accessible +/- steppers
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DurationStepperField(
                    label = stringResource(R.string.label_total_time),
                    value = uiState.totalInputText,
                    onValueChange = onTotalInputChanged,
                    onDecrement = { onAdjustTotal(-1.0) },
                    onIncrement = { onAdjustTotal(1.0) },
                    testTagPrefix = "total_time",
                    modifier = Modifier.weight(1f),
                )
                DurationStepperField(
                    label = stringResource(R.string.label_interval_time),
                    value = uiState.intervalInputText,
                    onValueChange = onIntervalInputChanged,
                    onDecrement = { onAdjustInterval(-0.5) },
                    onIncrement = { onAdjustInterval(0.5) },
                    testTagPrefix = "interval_time",
                    modifier = Modifier.weight(1f),
                )
            }

            // Length Scale Slider
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.label_length_scale),
                        style = MaterialTheme.typography.labelMedium,
                        color = SlateTextSecondary,
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = SlateDeep,
                        border = BorderStroke(1.dp, SlateBorder),
                    ) {
                        Text(
                            text = String.format("%.1fs", settings.lengthScale),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelMedium,
                            color = HiitOrange,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
                Slider(
                    value = settings.lengthScale,
                    onValueChange = onLengthScaleChanged,
                    valueRange = 0.4f..2.5f,
                    colors = SliderDefaults.colors(
                        thumbColor = HiitOrange,
                        activeTrackColor = HiitOrange,
                        inactiveTrackColor = SlateDeep,
                    ),
                    modifier = Modifier.testTag("length_scale_slider"),
                )
            }

            // Interval Sound Dropdown (3x Beep)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.label_interval_sound),
                        style = MaterialTheme.typography.labelMedium,
                        color = SlateTextSecondary,
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = HiitOrange.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, HiitOrange.copy(alpha = 0.5f)),
                    ) {
                        Text(
                            text = stringResource(R.string.badge_3x_beep),
                            style = MaterialTheme.typography.labelSmall,
                            color = HiitOrange,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
                ExposedDropdownMenuBox(
                    expanded = intervalMenuExpanded,
                    onExpandedChange = { intervalMenuExpanded = it },
                ) {
                    OutlinedTextField(
                        value = stringResource(settings.intervalSound.labelRes),
                        onValueChange = {},
                        readOnly = true,
                        singleLine = true,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.MusicNote,
                                contentDescription = null,
                                tint = HiitOrange,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = intervalMenuExpanded)
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = darkFieldColors(),
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                            .testTag("interval_sound_dropdown"),
                    )
                    ExposedDropdownMenu(
                        expanded = intervalMenuExpanded,
                        onDismissRequest = { intervalMenuExpanded = false },
                        containerColor = SlateElevated,
                    ) {
                        IntervalSoundStyle.entries.forEach { style ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(style.labelRes),
                                        color = if (style == settings.intervalSound) HiitOrange else SlateTextPrimary,
                                        fontWeight = if (style == settings.intervalSound) FontWeight.Bold else FontWeight.Normal,
                                    )
                                },
                                onClick = {
                                    intervalMenuExpanded = false
                                    onIntervalSoundSelected(style)
                                },
                            )
                        }
                    }
                }
            }

            // Finish Sound Dropdown (Full 5-Second Celebration Finale)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.label_finish_sound),
                        style = MaterialTheme.typography.labelMedium,
                        color = SlateTextSecondary,
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = FinishEmerald.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, FinishEmeraldBright.copy(alpha = 0.5f)),
                    ) {
                        Text(
                            text = stringResource(R.string.badge_5s_finale),
                            style = MaterialTheme.typography.labelSmall,
                            color = FinishEmeraldBright,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
                ExposedDropdownMenuBox(
                    expanded = finishMenuExpanded,
                    onExpandedChange = { finishMenuExpanded = it },
                ) {
                    OutlinedTextField(
                        value = stringResource(settings.finishSound.labelRes),
                        onValueChange = {},
                        readOnly = true,
                        singleLine = true,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.EmojiEvents,
                                contentDescription = null,
                                tint = FinishEmeraldBright,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = finishMenuExpanded)
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = darkFieldColors(focusedBorder = FinishEmeraldBright),
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                            .testTag("finish_sound_dropdown"),
                    )
                    ExposedDropdownMenu(
                        expanded = finishMenuExpanded,
                        onDismissRequest = { finishMenuExpanded = false },
                        containerColor = SlateElevated,
                    ) {
                        FinishSoundStyle.entries.forEach { style ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(style.labelRes),
                                        color = if (style == settings.finishSound) FinishEmeraldBright else SlateTextPrimary,
                                        fontWeight = if (style == settings.finishSound) FontWeight.Bold else FontWeight.Normal,
                                    )
                                },
                                onClick = {
                                    finishMenuExpanded = false
                                    onFinishSoundSelected(style)
                                },
                            )
                        }
                    }
                }
            }

            // Test & Haptics Action Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onTestBeep,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SlateElevated,
                        contentColor = SlateTextPrimary,
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("test_beep_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.NotificationsActive,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.btn_test_beep),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Button(
                    onClick = onTestFinish,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FinishEmerald,
                        contentColor = SlateTextPrimary,
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("test_finish_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.EmojiEvents,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.btn_test_finish),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Haptics toggle pill
            Surface(
                onClick = onToggleVibrate,
                shape = RoundedCornerShape(12.dp),
                color = if (settings.isVibrateEnabled) HiitOrange.copy(alpha = 0.14f) else SlateDeep,
                border = BorderStroke(
                    1.dp,
                    if (settings.isVibrateEnabled) HiitOrange.copy(alpha = 0.45f) else SlateBorder,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("haptics_toggle_button"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Vibration,
                        contentDescription = stringResource(R.string.cd_vibrate_toggle),
                        tint = if (settings.isVibrateEnabled) HiitOrange else SlateTextMuted,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            if (settings.isVibrateEnabled) R.string.btn_vibrate_on else R.string.btn_vibrate_off
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (settings.isVibrateEnabled) SlateTextPrimary else SlateTextMuted,
                    )
                }
            }
        }
    }
}

@Composable
private fun DurationStepperField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    testTagPrefix: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = SlateTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = RoundedCornerShape(12.dp),
            colors = darkFieldColors(),
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = SlateTextPrimary,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("${testTagPrefix}_input"),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = SlateDeep,
                border = BorderStroke(1.dp, SlateBorder),
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 3.dp),
            ) {
                IconButton(
                    onClick = onDecrement,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("${testTagPrefix}_minus"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Remove,
                        contentDescription = "Decrease $label",
                        tint = SlateTextSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = SlateDeep,
                border = BorderStroke(1.dp, SlateBorder),
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 3.dp),
            ) {
                IconButton(
                    onClick = onIncrement,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("${testTagPrefix}_plus"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Increase $label",
                        tint = HiitOrange,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun darkFieldColors(focusedBorder: androidx.compose.ui.graphics.Color = HiitOrange) =
    OutlinedTextFieldDefaults.colors(
        focusedContainerColor = SlateDeep,
        unfocusedContainerColor = SlateDeep,
        focusedBorderColor = focusedBorder,
        unfocusedBorderColor = SlateBorder,
        focusedTextColor = SlateTextPrimary,
        unfocusedTextColor = SlateTextPrimary,
        focusedTrailingIconColor = SlateTextPrimary,
        unfocusedTrailingIconColor = SlateTextMuted,
        cursorColor = HiitOrange,
    )
