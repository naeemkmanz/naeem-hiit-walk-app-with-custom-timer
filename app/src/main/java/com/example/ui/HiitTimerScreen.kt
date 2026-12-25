package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.core.content.ContextCompat
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.DefaultPresets
import com.example.model.FlashType
import com.example.model.TimerPreset
import com.example.model.TimerStatus
import com.example.model.TimerUiState
import com.example.ui.components.SettingsCard
import com.example.ui.components.TimerHeroCard
import com.example.ui.theme.FinishEmerald
import com.example.ui.theme.FinishEmeraldBright
import com.example.ui.theme.HiitAmber
import com.example.ui.theme.HiitOrange
import com.example.ui.theme.HiitOrangeDeep
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateDeep
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateTextMuted
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.SlateVoid

@Composable
fun HiitTimerScreen(
    viewModel: TimerViewModel,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
        // Always start timer regardless of notification permission result
        viewModel.toggleStartPause()
    }

    val onStartPauseClick: () -> Unit = {
        val willStart = !uiState.isRunning
        if (willStart && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                viewModel.toggleStartPause()
            }
        } else {
            viewModel.toggleStartPause()
        }
    }

    val flashOverlay by animateColorAsState(
        targetValue = when (uiState.flashType) {
            FlashType.INTERVAL -> HiitOrangeDeep.copy(alpha = 0.34f)
            FlashType.FINISH -> FinishEmerald.copy(alpha = 0.40f)
            FlashType.NONE -> Color.Transparent
        },
        animationSpec = tween(durationMillis = if (uiState.flashType == FlashType.NONE) 280 else 90),
        label = "flash_overlay",
    )

    Scaffold(
        containerColor = SlateDeep,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { _ ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(SlateVoid, SlateDeep, SlateDeep)
                    )
                )
        ) {
            // Subtle single-flash overlay on interval or finish cue
            if (flashOverlay.alpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(flashOverlay)
                )
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                val isWide = maxWidth >= 720.dp
                val scrollState = rememberScrollState()

                if (isWide) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                            .padding(horizontal = 24.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            HeaderBar(
                                uiState = uiState,
                                onToggleMute = viewModel::toggleMute,
                            )
                            TimerHeroCard(uiState = uiState)
                            PrimaryControlsRow(
                                uiState = uiState,
                                onToggleStartPause = onStartPauseClick,
                                onReset = viewModel::resetTimer,
                            )
                            PocketModeIndicator(isRunning = uiState.isRunning)
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            Spacer(modifier = Modifier.height(4.dp))
                            PresetsRow(
                                uiState = uiState,
                                onApplyPreset = viewModel::applyPreset,
                            )
                            SettingsCard(
                                uiState = uiState,
                                onTotalInputChanged = viewModel::onTotalInputChanged,
                                onIntervalInputChanged = viewModel::onIntervalInputChanged,
                                onAdjustTotal = viewModel::adjustTotalMinutes,
                                onAdjustInterval = viewModel::adjustIntervalMinutes,
                                onLengthScaleChanged = viewModel::onLengthScaleChanged,
                                onIntervalSoundSelected = viewModel::onIntervalSoundSelected,
                                onFinishSoundSelected = viewModel::onFinishSoundSelected,
                                onTestBeep = viewModel::testBeep,
                                onTestFinish = viewModel::testFinish,
                                onToggleVibrate = viewModel::toggleVibrate,
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 500.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            HeaderBar(
                                uiState = uiState,
                                onToggleMute = viewModel::toggleMute,
                            )
                            TimerHeroCard(uiState = uiState)
                            PresetsRow(
                                uiState = uiState,
                                onApplyPreset = viewModel::applyPreset,
                            )
                            PrimaryControlsRow(
                                uiState = uiState,
                                onToggleStartPause = onStartPauseClick,
                                onReset = viewModel::resetTimer,
                            )
                            PocketModeIndicator(isRunning = uiState.isRunning)
                            SettingsCard(
                                uiState = uiState,
                                onTotalInputChanged = viewModel::onTotalInputChanged,
                                onIntervalInputChanged = viewModel::onIntervalInputChanged,
                                onAdjustTotal = viewModel::adjustTotalMinutes,
                                onAdjustInterval = viewModel::adjustIntervalMinutes,
                                onLengthScaleChanged = viewModel::onLengthScaleChanged,
                                onIntervalSoundSelected = viewModel::onIntervalSoundSelected,
                                onFinishSoundSelected = viewModel::onFinishSoundSelected,
                                onTestBeep = viewModel::testBeep,
                                onTestFinish = viewModel::testFinish,
                                onToggleVibrate = viewModel::toggleVibrate,
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderBar(
    uiState: TimerUiState,
    onToggleMute: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = HiitOrange.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, HiitOrange.copy(alpha = 0.35f)),
            ) {
                Icon(
                    imageVector = Icons.Filled.Bolt,
                    contentDescription = null,
                    tint = HiitOrange,
                    modifier = Modifier
                        .padding(6.dp)
                        .size(20.dp),
                )
            }
            Text(
                text = "HIIT TIMER",
                style = MaterialTheme.typography.headlineSmall,
                color = HiitOrange,
                letterSpacing = 1.sp,
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            StatusBadge(status = uiState.status)
            IconButton(
                onClick = onToggleMute,
                modifier = Modifier.testTag("header_mute_button"),
            ) {
                Icon(
                    imageVector = if (uiState.settings.isMuted) {
                        Icons.AutoMirrored.Filled.VolumeOff
                    } else {
                        Icons.AutoMirrored.Filled.VolumeUp
                    },
                    contentDescription = stringResource(R.string.cd_sound_toggle),
                    tint = if (uiState.settings.isMuted) SlateTextMuted else SlateTextPrimary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun StatusBadge(status: TimerStatus) {
    val bgColor = when (status) {
        TimerStatus.DONE -> FinishEmerald
        TimerStatus.RUNNING -> HiitOrange.copy(alpha = 0.2f)
        TimerStatus.PAUSED -> HiitAmber.copy(alpha = 0.2f)
        TimerStatus.READY -> SlateSurface
    }
    val borderColor = when (status) {
        TimerStatus.DONE -> FinishEmeraldBright
        TimerStatus.RUNNING -> HiitOrange.copy(alpha = 0.6f)
        TimerStatus.PAUSED -> HiitAmber.copy(alpha = 0.6f)
        TimerStatus.READY -> SlateBorder
    }
    val textColor = when (status) {
        TimerStatus.DONE -> SlateTextPrimary
        TimerStatus.RUNNING -> HiitOrange
        TimerStatus.PAUSED -> HiitAmber
        TimerStatus.READY -> SlateTextSecondary
    }
    val textRes = when (status) {
        TimerStatus.READY -> R.string.status_ready
        TimerStatus.RUNNING -> R.string.status_running
        TimerStatus.PAUSED -> R.string.status_paused
        TimerStatus.DONE -> R.string.status_done
    }

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Text(
            text = stringResource(textRes),
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun PresetsRow(
    uiState: TimerUiState,
    onApplyPreset: (TimerPreset) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        DefaultPresets.forEach { preset ->
            val isSelected = kotlin.math.abs(uiState.settings.totalMinutes - preset.totalMinutes) < 0.05 &&
                kotlin.math.abs(uiState.settings.intervalMinutes - preset.intervalMinutes) < 0.05

            Surface(
                onClick = { onApplyPreset(preset) },
                shape = RoundedCornerShape(14.dp),
                color = if (isSelected) HiitOrange.copy(alpha = 0.18f) else SlateSurface,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isSelected) HiitOrange else SlateBorder,
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("preset_${preset.totalMinutes.toInt()}_${(preset.intervalMinutes * 60).toInt()}"),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp),
                ) {
                    Text(
                        text = stringResource(preset.labelRes),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSelected) HiitOrange else SlateTextSecondary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                    )
                }
            }
        }
    }
}

@Composable
private fun PrimaryControlsRow(
    uiState: TimerUiState,
    onToggleStartPause: () -> Unit,
    onReset: () -> Unit,
) {
    val mainBg = when (uiState.status) {
        TimerStatus.RUNNING -> HiitAmber
        TimerStatus.DONE -> FinishEmerald
        TimerStatus.READY, TimerStatus.PAUSED -> HiitOrange
    }
    val mainFg = if (uiState.status == TimerStatus.DONE) SlateTextPrimary else SlateVoid
    val mainLabel = when (uiState.status) {
        TimerStatus.RUNNING -> R.string.action_pause
        TimerStatus.DONE -> R.string.action_restart
        TimerStatus.READY, TimerStatus.PAUSED -> R.string.action_start
    }
    val mainIcon = when (uiState.status) {
        TimerStatus.RUNNING -> Icons.Filled.Pause
        TimerStatus.DONE -> Icons.Filled.Refresh
        TimerStatus.READY, TimerStatus.PAUSED -> Icons.Filled.PlayArrow
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Button(
            onClick = onToggleStartPause,
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = mainBg,
                contentColor = mainFg,
            ),
            contentPadding = PaddingValues(vertical = 18.dp),
            modifier = Modifier
                .weight(2f)
                .heightIn(min = 60.dp)
                .testTag("start_pause_button"),
        ) {
            Icon(
                imageVector = mainIcon,
                contentDescription = stringResource(R.string.cd_start_pause),
                modifier = Modifier.size(26.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(mainLabel),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                ),
            )
        }

        Button(
            onClick = onReset,
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = SlateElevated,
                contentColor = SlateTextPrimary,
            ),
            contentPadding = PaddingValues(vertical = 18.dp),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 60.dp)
                .testTag("reset_button"),
        ) {
            Text(
                text = stringResource(R.string.action_reset),
                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 0.8.sp),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun PocketModeIndicator(isRunning: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Filled.Lock,
            contentDescription = null,
            tint = if (isRunning) FinishEmeraldBright else SlateTextMuted,
            modifier = Modifier.size(14.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = stringResource(R.string.pocket_mode_active),
            style = MaterialTheme.typography.bodyMedium,
            color = if (isRunning) FinishEmeraldBright else SlateTextMuted,
        )
    }
}
