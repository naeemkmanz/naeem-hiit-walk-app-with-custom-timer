package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.TimerStatus
import com.example.model.TimerUiState
import com.example.ui.formatTimeMs
import com.example.ui.theme.FinishEmeraldBright
import com.example.ui.theme.HiitAmber
import com.example.ui.theme.HiitOrange
import com.example.ui.theme.HiitOrangeBright
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateBorderSubtle
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateTextMuted
import com.example.ui.theme.SlateTextPrimary
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun TimerHeroCard(
    uiState: TimerUiState,
    modifier: Modifier = Modifier,
) {
    val accentColor by animateColorAsState(
        targetValue = when (uiState.status) {
            TimerStatus.DONE -> FinishEmeraldBright
            TimerStatus.PAUSED -> HiitAmber
            TimerStatus.READY, TimerStatus.RUNNING -> HiitOrange
        },
        animationSpec = tween(durationMillis = 280),
        label = "timer_accent",
    )

    val secondaryAccent by animateColorAsState(
        targetValue = when (uiState.status) {
            TimerStatus.DONE -> FinishEmeraldBright.copy(alpha = 0.7f)
            TimerStatus.PAUSED -> HiitAmber.copy(alpha = 0.75f)
            TimerStatus.READY, TimerStatus.RUNNING -> HiitOrangeBright
        },
        animationSpec = tween(durationMillis = 280),
        label = "timer_secondary_accent",
    )

    val animatedTotalProgress by animateFloatAsState(
        targetValue = uiState.totalProgress,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "total_progress",
    )

    val animatedIntervalProgress by animateFloatAsState(
        targetValue = uiState.intervalProgress,
        animationSpec = tween(durationMillis = 120),
        label = "interval_progress",
    )

    val ringDescription = stringResource(R.string.cd_progress_ring)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = SlateSurface,
        border = BorderStroke(1.dp, if (uiState.isDone) FinishEmeraldBright.copy(alpha = 0.5f) else SlateBorder),
        tonalElevation = 4.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 264.dp)
                    .aspectRatio(1f)
                    .semantics { contentDescription = ringDescription },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeOuter = 11.dp.toPx()
                    val strokeInner = 5.dp.toPx()
                    val diameterOuter = size.minDimension - strokeOuter - 12.dp.toPx()
                    val topLeftOuter = Offset(
                        (size.width - diameterOuter) / 2f,
                        (size.height - diameterOuter) / 2f,
                    )
                    val outerSize = Size(diameterOuter, diameterOuter)

                    val gap = 14.dp.toPx()
                    val diameterInner = diameterOuter - (strokeOuter + strokeInner) - gap
                    val topLeftInner = Offset(
                        (size.width - diameterInner) / 2f,
                        (size.height - diameterInner) / 2f,
                    )
                    val innerSize = Size(diameterInner, diameterInner)

                    // Subtle atmospheric radial glow behind clock
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                accentColor.copy(alpha = if (uiState.isRunning || uiState.isDone) 0.16f else 0.08f),
                                Color.Transparent,
                            ),
                            center = center,
                            radius = size.minDimension * 0.52f,
                        ),
                        radius = size.minDimension * 0.52f,
                        center = center,
                    )

                    // Outer track (Total workout)
                    drawArc(
                        color = SlateBorderSubtle,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeftOuter,
                        size = outerSize,
                        style = Stroke(width = strokeOuter, cap = StrokeCap.Round),
                    )

                    // Outer active arc (Total workout progress)
                    val totalSweep = (animatedTotalProgress * 360f).coerceIn(0f, 360f)
                    if (totalSweep > 0.5f) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = listOf(accentColor, secondaryAccent, accentColor),
                                center = center,
                            ),
                            startAngle = -90f,
                            sweepAngle = totalSweep,
                            useCenter = false,
                            topLeft = topLeftOuter,
                            size = outerSize,
                            style = Stroke(width = strokeOuter, cap = StrokeCap.Round),
                        )

                        // Glowing head dot on total arc
                        val angleRad = ((-90f + totalSweep) * PI / 180.0).toFloat()
                        val radius = diameterOuter / 2f
                        val dotCenter = Offset(
                            center.x + radius * cos(angleRad),
                            center.y + radius * sin(angleRad),
                        )
                        drawCircle(
                            color = accentColor.copy(alpha = 0.35f),
                            radius = strokeOuter * 0.95f,
                            center = dotCenter,
                        )
                        drawCircle(
                            color = Color.White,
                            radius = strokeOuter * 0.32f,
                            center = dotCenter,
                        )
                    }

                    // Inner track (Current interval)
                    drawArc(
                        color = SlateBorderSubtle.copy(alpha = 0.65f),
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeftInner,
                        size = innerSize,
                        style = Stroke(width = strokeInner, cap = StrokeCap.Round),
                    )

                    // Inner active arc (Remaining interval countdown sweep)
                    val intervalSweep = ((1f - animatedIntervalProgress) * 360f).coerceIn(0f, 360f)
                    if (intervalSweep > 0.5f && !uiState.isDone) {
                        drawArc(
                            color = accentColor.copy(alpha = 0.68f),
                            startAngle = -90f,
                            sweepAngle = intervalSweep,
                            useCenter = false,
                            topLeft = topLeftInner,
                            size = innerSize,
                            style = Stroke(width = strokeInner, cap = StrokeCap.Round),
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 24.dp),
                ) {
                    Text(
                        text = stringResource(
                            if (uiState.isDone) R.string.phase_workout_complete else R.string.phase_next_beep
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (uiState.isDone) FinishEmeraldBright else SlateTextMuted,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = formatTimeMs(uiState.remainingIntervalMs),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 50.sp,
                        lineHeight = 54.sp,
                        letterSpacing = (-1.5).sp,
                        color = if (uiState.isDone) FinishEmeraldBright else SlateTextPrimary,
                        maxLines = 1,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    val pct = (uiState.totalProgress * 100f).toInt().coerceIn(0, 100)
                    Text(
                        text = "$pct%",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = accentColor,
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            HorizontalDivider(color = SlateBorderSubtle, thickness = 1.dp)
            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatCell(
                    label = stringResource(R.string.stat_total_left),
                    value = formatTimeMs(uiState.remainingTotalMs),
                    modifier = Modifier.weight(1f),
                )
                VerticalDivider(
                    modifier = Modifier
                        .height(34.dp)
                        .width(1.dp),
                    color = SlateBorderSubtle,
                )
                StatCell(
                    label = stringResource(R.string.stat_round),
                    value = "${uiState.currentRound} / ${uiState.totalRounds}",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun StatCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp,
            color = SlateTextPrimary,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = SlateTextMuted,
            maxLines = 1,
        )
    }
}
