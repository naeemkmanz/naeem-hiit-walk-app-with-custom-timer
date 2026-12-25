package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.audio.SoundSynthesizer
import com.example.model.FlashType
import com.example.model.TimerSettings
import com.example.model.TimerStatus
import com.example.ui.formatTimeMs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.max

/**
 * Foreground Service keeping the HIIT Timer running accurately with the screen OFF
 * in the user's pocket. Holds a PARTIAL_WAKE_LOCK while active and owns audio cue
 * synthesis so 3x interval beeps and the 5-second clapping finale play on time.
 */
class HiitTimerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var synthesizer: SoundSynthesizer
    private lateinit var notificationManager: NotificationManager
    private var wakeLock: PowerManager.WakeLock? = null
    private var timerJob: Job? = null
    private var flashJob: Job? = null
    private var stopDelayJob: Job? = null
    private var lastNotifiedSecond: Long = -1L

    override fun onCreate() {
        super.onCreate()
        synthesizer = SoundSynthesizer(this)
        notificationManager = getSystemService(NotificationManager::class.java)
        ensureNotificationChannel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> handleStart()
            ACTION_PAUSE -> handlePause()
            ACTION_RESET -> handleReset()
            ACTION_TEST_BEEP -> {
                promoteIfNeeded()
                triggerIntervalCue(TimerStateHolder.uiState.value.settings)
            }
            ACTION_TEST_FINISH -> {
                promoteIfNeeded()
                triggerFinishCue(TimerStateHolder.uiState.value.settings)
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        timerJob?.cancel()
        flashJob?.cancel()
        stopDelayJob?.cancel()
        releaseWakeLock()
        synthesizer.release()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun handleStart() {
        stopDelayJob?.cancel()
        val state = TimerStateHolder.uiState.value
        val totalMs = state.totalSeconds * 1000L
        if (TimerStateHolder.elapsedBeforePauseMs >= totalMs || state.status == TimerStatus.DONE) {
            TimerStateHolder.elapsedBeforePauseMs = 0L
            TimerStateHolder.lastBeepIndex = 0
        }

        TimerStateHolder.startRealtimeMs = SystemClock.elapsedRealtime()
        TimerStateHolder.updateStatus(TimerStatus.RUNNING)

        acquireWakeLock(timeoutMs = totalMs + 120_000L)
        startForegroundWithType(buildNotification())

        lastNotifiedSecond = -1L
        timerJob?.cancel()
        timerJob = serviceScope.launch {
            while (isActive) {
                tick()
                delay(120L)
            }
        }
    }

    private fun handlePause() {
        if (TimerStateHolder.uiState.value.status == TimerStatus.RUNNING) {
            TimerStateHolder.elapsedBeforePauseMs +=
                (SystemClock.elapsedRealtime() - TimerStateHolder.startRealtimeMs)
        }
        timerJob?.cancel()
        timerJob = null
        releaseWakeLock()
        TimerStateHolder.updateStatus(TimerStatus.PAUSED)
        notificationManager.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun handleReset() {
        stopDelayJob?.cancel()
        timerJob?.cancel()
        timerJob = null
        releaseWakeLock()
        TimerStateHolder.elapsedBeforePauseMs = 0L
        TimerStateHolder.lastBeepIndex = 0
        TimerStateHolder.updateSettings(TimerStateHolder.uiState.value.settings, resetElapsed = true)
        TimerStateHolder.updateStatus(TimerStatus.READY)
        TimerStateHolder.setFlash(FlashType.NONE)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun tick() {
        val state = TimerStateHolder.uiState.value
        if (state.status != TimerStatus.RUNNING) return

        val totalMs = state.totalSeconds * 1000L
        val intervalMs = max(1000L, state.intervalSeconds * 1000L)
        val elapsedMs = TimerStateHolder.elapsedBeforePauseMs +
            (SystemClock.elapsedRealtime() - TimerStateHolder.startRealtimeMs)

        if (elapsedMs >= totalMs) {
            timerJob?.cancel()
            timerJob = null
            TimerStateHolder.elapsedBeforePauseMs = totalMs
            TimerStateHolder.updateMetrics(totalMs, state.totalSeconds, state.intervalSeconds, TimerStatus.DONE)
            // Keep wake lock briefly so the full 5-second clapping/fanfare plays cleanly with screen off!
            acquireWakeLock(timeoutMs = 9_000L)
            triggerFinishCue(state.settings)
            notificationManager.notify(NOTIFICATION_ID, buildNotification())

            stopDelayJob?.cancel()
            stopDelayJob = serviceScope.launch {
                delay(6_500L)
                releaseWakeLock()
            }
            return
        }

        val currentBeepIndex = (elapsedMs / intervalMs).toInt()
        if (currentBeepIndex > TimerStateHolder.lastBeepIndex) {
            TimerStateHolder.lastBeepIndex = currentBeepIndex
            triggerIntervalCue(state.settings)
        }

        TimerStateHolder.updateMetrics(elapsedMs, state.totalSeconds, state.intervalSeconds, TimerStatus.RUNNING)

        val secRemaining = (totalMs - elapsedMs) / 1000L
        if (secRemaining != lastNotifiedSecond) {
            lastNotifiedSecond = secRemaining
            notificationManager.notify(NOTIFICATION_ID, buildNotification())
        }
    }

    private fun triggerIntervalCue(settings: TimerSettings) {
        triggerFlash(FlashType.INTERVAL, durationMs = 450L)
        synthesizer.playIntervalCue(
            style = settings.intervalSound,
            lengthScale = settings.lengthScale,
            isMuted = settings.isMuted,
            isVibrateEnabled = settings.isVibrateEnabled,
        )
    }

    private fun triggerFinishCue(settings: TimerSettings) {
        triggerFlash(FlashType.FINISH, durationMs = 1_400L)
        synthesizer.playFinishCue(
            style = settings.finishSound,
            isMuted = settings.isMuted,
            isVibrateEnabled = settings.isVibrateEnabled,
        )
    }

    private fun triggerFlash(type: FlashType, durationMs: Long) {
        flashJob?.cancel()
        TimerStateHolder.setFlash(type)
        flashJob = serviceScope.launch {
            delay(durationMs)
            TimerStateHolder.setFlash(FlashType.NONE)
        }
    }

    private fun promoteIfNeeded() {
        if (TimerStateHolder.uiState.value.status == TimerStatus.RUNNING) {
            startForegroundWithType(buildNotification())
        }
    }

    private fun startForegroundWithType(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.notif_channel_desc)
                setShowBadge(false)
                enableVibration(false)
                setSound(null, null)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val state = TimerStateHolder.uiState.value

        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val toggleAction = if (state.status == TimerStatus.RUNNING) ACTION_PAUSE else ACTION_START
        val toggleLabel = when (state.status) {
            TimerStatus.RUNNING -> getString(R.string.action_pause)
            TimerStatus.DONE -> getString(R.string.action_restart)
            else -> getString(R.string.action_resume)
        }
        val togglePending = PendingIntent.getService(
            this,
            1,
            Intent(this, HiitTimerService::class.java).apply { action = toggleAction },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val resetPending = PendingIntent.getService(
            this,
            2,
            Intent(this, HiitTimerService::class.java).apply { action = ACTION_RESET },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val title = when (state.status) {
            TimerStatus.DONE -> "HIIT Timer • Finish Line!"
            TimerStatus.PAUSED -> "HIIT Timer • Paused"
            else -> "HIIT Timer • Round ${state.currentRound} / ${state.totalRounds}"
        }
        val text = when (state.status) {
            TimerStatus.DONE -> "Workout complete! Great job!"
            else -> "Next beep: ${formatTimeMs(state.remainingIntervalMs)}  •  Total left: ${formatTimeMs(state.remainingTotalMs)}"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openPending)
            .setOngoing(state.status == TimerStatus.RUNNING)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(0, toggleLabel, togglePending)
            .addAction(0, getString(R.string.action_reset), resetPending)
            .build()
    }

    private fun acquireWakeLock(timeoutMs: Long) {
        val pm = getSystemService(PowerManager::class.java) ?: return
        runCatching {
            releaseWakeLock()
            val lock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKE_LOCK_TAG).apply {
                setReferenceCounted(false)
                acquire(timeoutMs.coerceAtLeast(10_000L))
            }
            wakeLock = lock
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            wakeLock?.let { if (it.isHeld) it.release() }
        }
        wakeLock = null
    }

    companion object {
        private const val CHANNEL_ID = "hiit_timer_active_channel"
        private const val NOTIFICATION_ID = 4201
        private const val WAKE_LOCK_TAG = "HiitTimer:PocketWakeLock"

        const val ACTION_START = "com.example.hiit.ACTION_START"
        const val ACTION_PAUSE = "com.example.hiit.ACTION_PAUSE"
        const val ACTION_RESET = "com.example.hiit.ACTION_RESET"
        const val ACTION_TEST_BEEP = "com.example.hiit.ACTION_TEST_BEEP"
        const val ACTION_TEST_FINISH = "com.example.hiit.ACTION_TEST_FINISH"

        fun sendCommand(context: Context, action: String) {
            val intent = Intent(context, HiitTimerService::class.java).apply {
                this.action = action
            }
            if (action == ACTION_START) {
                ContextCompat.startForegroundService(context, intent)
            } else {
                context.startService(intent)
            }
        }
    }
}
