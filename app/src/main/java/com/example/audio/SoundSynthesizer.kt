package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import com.example.model.FinishSoundStyle
import com.example.model.IntervalSoundStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Studio-grade 44.1 kHz PCM synthesizer using USAGE_MEDIA (routed reliably across
 * speakers, Bluetooth, and streaming emulators).
 *
 * - Interval cues ALWAYS play 3 crisp times ("beep-beep-beep").
 * - Finish cues play rich, full 5-second finish-line celebrations (crowd applause,
 *   clapping bursts, cheering ambience, finish bells, and victory brass fanfares).
 */
class SoundSynthesizer(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val audioManager = appContext.getSystemService(AudioManager::class.java)

    private val lock = Any()
    private var activePlayer: MediaPlayer? = null
    private var activeTrack: AudioTrack? = null
    private var activeJob: Job? = null
    private var playbackCounter = 0

    fun isMediaVolumeZero(): Boolean {
        return runCatching {
            (audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 1) <= 0
        }.getOrDefault(false)
    }

    fun playIntervalCue(
        style: IntervalSoundStyle,
        lengthScale: Float,
        isMuted: Boolean,
        isVibrateEnabled: Boolean,
    ) {
        if (isVibrateEnabled) {
            triggerVibration(isFinal = false)
        }
        if (isMuted) return

        val scale = lengthScale.coerceIn(0.4f, 2.5f)
        launchPlayback(isFinal = false) {
            synthesizeTripleInterval(style, scale)
        }
    }

    fun playFinishCue(
        style: FinishSoundStyle,
        isMuted: Boolean,
        isVibrateEnabled: Boolean,
    ) {
        if (isVibrateEnabled) {
            triggerVibration(isFinal = true)
        }
        if (isMuted) return

        launchPlayback(isFinal = true) {
            synthesizeFiveSecondFinish(style)
        }
    }

    fun release() {
        synchronized(lock) {
            activeJob?.cancel()
            activeJob = null
            stopActiveLocked()
        }
    }

    private fun launchPlayback(
        isFinal: Boolean,
        synthesize: () -> ShortArray,
    ) {
        synchronized(lock) {
            activeJob?.cancel()
            stopActiveLocked()
            val token = ++playbackCounter
            activeJob = scope.launch {
                val samples = synthesize()
                if (samples.isEmpty()) return@launch

                val played = playViaMediaPlayer(samples, token)
                if (!played) {
                    Log.w(TAG, "MediaPlayer failed, falling back to AudioTrack STREAM")
                    val streamed = playViaAudioTrackStream(samples, token)
                    if (!streamed) {
                        Log.w(TAG, "AudioTrack failed, falling back to ToneGenerator")
                        playViaToneGenerator(isFinal)
                    }
                }
            }
        }
    }

    private suspend fun playViaMediaPlayer(samples: ShortArray, token: Int): Boolean {
        return try {
            val wavBytes = buildWavBytes(samples, SAMPLE_RATE)
            val wavFile = File(appContext.cacheDir, "hiit_cue_$token.wav")
            appContext.cacheDir.listFiles { f ->
                f.name.startsWith("hiit_cue_") && f.name != wavFile.name
            }?.forEach { old -> runCatching { old.delete() } }

            FileOutputStream(wavFile).use { fos ->
                fos.write(wavBytes)
                fos.flush()
            }

            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()

            val player = MediaPlayer().apply {
                setAudioAttributes(attrs)
                setDataSource(wavFile.absolutePath)
                setVolume(1.0f, 1.0f)
                prepare()
            }

            val shouldPlay = synchronized(lock) {
                if (token != playbackCounter) {
                    runCatching { player.release() }
                    false
                } else {
                    stopActiveLocked()
                    activePlayer = player
                    true
                }
            }
            if (!shouldPlay) return true

            withContext(Dispatchers.Main) {
                player.setOnCompletionListener { mp ->
                    synchronized(lock) {
                        if (activePlayer === mp) {
                            activePlayer = null
                        }
                    }
                    runCatching { mp.release() }
                }
                player.setOnErrorListener { mp, what, extra ->
                    Log.e(TAG, "MediaPlayer error what=$what extra=$extra")
                    synchronized(lock) {
                        if (activePlayer === mp) {
                            activePlayer = null
                        }
                    }
                    runCatching { mp.release() }
                    true
                }
                val isStillCurrent = synchronized(lock) { activePlayer === player }
                if (isStillCurrent) {
                    player.start()
                } else {
                    runCatching { player.release() }
                }
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "MediaPlayer playback error", e)
            false
        }
    }

    private suspend fun playViaAudioTrackStream(samples: ShortArray, token: Int): Boolean {
        return try {
            val minBuf = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(4096)

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(SAMPLE_RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            if (track.state != AudioTrack.STATE_INITIALIZED) {
                track.release()
                return false
            }

            synchronized(lock) {
                if (token != playbackCounter) {
                    track.release()
                    return true
                }
                stopActiveLocked()
                activeTrack = track
            }

            track.setVolume(1.0f)
            track.play()

            val chunkSize = 2048
            var offset = 0
            while (offset < samples.size) {
                val stillActive = synchronized(lock) { token == playbackCounter }
                if (!stillActive) break
                val count = min(chunkSize, samples.size - offset)
                val written = track.write(samples, offset, count)
                if (written < 0) break
                offset += written
            }

            delay(220L)
            synchronized(lock) {
                if (activeTrack === track) {
                    activeTrack = null
                }
            }
            runCatching {
                track.stop()
                track.release()
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "AudioTrack stream playback error", e)
            false
        }
    }

    private fun playViaToneGenerator(isFinal: Boolean) {
        scope.launch {
            runCatching {
                val tg = ToneGenerator(AudioManager.STREAM_MUSIC, 100)
                if (isFinal) {
                    tg.startTone(ToneGenerator.TONE_PROP_ACK, 700)
                    delay(900L)
                } else {
                    repeat(3) { idx ->
                        tg.startTone(ToneGenerator.TONE_PROP_BEEP, 160)
                        if (idx < 2) delay(280L)
                    }
                    delay(260L)
                }
                tg.release()
            }
        }
    }

    private fun stopActiveLocked() {
        activePlayer?.let { p ->
            runCatching {
                if (p.isPlaying) p.stop()
                p.release()
            }
        }
        activePlayer = null
        activeTrack?.let { t ->
            runCatching {
                t.stop()
                t.release()
            }
        }
        activeTrack = null
    }

    private fun buildWavBytes(samples: ShortArray, sampleRate: Int): ByteArray {
        val dataSize = samples.size * 2
        val totalSize = 36 + dataSize
        val out = ByteArrayOutputStream(44 + dataSize)
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)

        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt(totalSize)
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        header.put("fmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16)
        header.putShort(1.toShort())
        header.putShort(1.toShort())
        header.putInt(sampleRate)
        header.putInt(sampleRate * 2)
        header.putShort(2.toShort())
        header.putShort(16.toShort())
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(dataSize)
        out.write(header.array())

        val pcmBuffer = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
        for (s in samples) {
            pcmBuffer.putShort(s)
        }
        out.write(pcmBuffer.array())
        return out.toByteArray()
    }

    /**
     * Synthesizes 3 unmistakable, energetic hits ("beep-beep-beep") for EVERY interval sound style.
     */
    private fun synthesizeTripleInterval(style: IntervalSoundStyle, scale: Float): ShortArray {
        val spacing = (0.31 * scale).coerceIn(0.22, 0.52)
        val hitDur = (0.28 * scale).coerceIn(0.18, 0.55)
        val tailPad = when (style) {
            IntervalSoundStyle.BELL -> 0.55 * scale
            else -> 0.25 * scale
        }
        val totalSec = (spacing * 2 + hitDur + tailPad).coerceIn(0.95, 3.2)
        val mix = FloatArray((totalSec * SAMPLE_RATE).toInt())

        for (hit in 0..2) {
            val offset = hit * spacing
            val isLast = hit == 2
            val boost = if (isLast) 1.18 else 1.0

            when (style) {
                IntervalSoundStyle.BELL -> {
                    val base = if (isLast) 880.0 else 800.0
                    val ring = if (isLast) hitDur + tailPad * 0.8 else hitDur * 1.45
                    addDecayPartialAt(mix, offset, base, 0.62 * boost, ring * 0.52, 2.0)
                    addDecayPartialAt(mix, offset, base * 2.015, 0.30 * boost, ring * 0.34, 1.5)
                    addDecayPartialAt(mix, offset, base * 3.01, 0.18 * boost, ring * 0.22, 1.2)
                }

                IntervalSoundStyle.POWERUP -> {
                    val startF = if (isLast) 660.0 else 520.0 + hit * 55.0
                    val endF = if (isLast) 1320.0 else startF * 1.5
                    addSweepTone(mix, startF, endF, offset, hitDur * 0.88, Wave.TRIANGLE, 0.62 * boost)
                    addSweepTone(mix, startF, endF, offset, hitDur * 0.82, Wave.SQUARE, 0.20 * boost)
                }

                IntervalSoundStyle.TRIPLE -> {
                    val freq = if (isLast) 1244.5 else 932.3
                    addHarmonicTone(mix, freq, offset, hitDur * 0.78, Wave.SAW, 0.32 * boost)
                    addHarmonicTone(mix, freq, offset, hitDur * 0.78, Wave.SINE, 0.45 * boost)
                }

                IntervalSoundStyle.LASER -> {
                    val top = if (isLast) 1680.0 else 1380.0
                    addSweepTone(mix, top, 310.0, offset, hitDur * 0.85, Wave.SAW, 0.30 * boost)
                    addSweepTone(mix, top * 0.5, 980.0, offset + 0.04, hitDur * 0.72, Wave.TRIANGLE, 0.42 * boost)
                }

                IntervalSoundStyle.BUZZ -> {
                    val f = if (isLast) 260.0 else 210.0
                    addSweepTone(mix, f, f * 0.85, offset, hitDur * 0.82, Wave.SAW, 0.36 * boost)
                    addHarmonicTone(mix, f * 0.5, offset, hitDur * 0.82, Wave.SINE, 0.48 * boost)
                }
            }
        }

        return finalizePcm(mix, masterDrive = 1.25)
    }

    /**
     * Synthesizes a thrilling, full 5.0-second finish-line celebration with genuine layered
     * hand-clap applause, crowd cheering ambience, finish bells, and victory brass fanfare.
     */
    private fun synthesizeFiveSecondFinish(style: FinishSoundStyle): ShortArray {
        val totalSec = 5.0
        val mix = FloatArray((totalSec * SAMPLE_RATE).toInt())

        when (style) {
            FinishSoundStyle.APPLAUSE_FANFARE -> {
                // Realistic 5s crowd clapping & cheer bed swelling right after the finish line horn
                addCrowdApplause(mix, startSec = 0.12, endSec = 5.0, clapDensity = 48.0, intensity = 0.88, seed = 42)
                addCrowdCheerAmbience(mix, startSec = 0.25, endSec = 5.0, intensity = 0.36, seed = 108)

                // Bright finish-line triumphant fanfare (C5 -> E5 -> G5 -> soaring C6 chord)
                addBrassNote(mix, 523.25, 0.00, 0.30, 0.48) // C5
                addBrassNote(mix, 659.25, 0.20, 0.30, 0.48) // E5
                addBrassNote(mix, 783.99, 0.40, 0.34, 0.54) // G5
                addBrassNote(mix, 1046.50, 0.66, 2.25, 0.52) // C6 triumphant hold
                addBrassNote(mix, 523.25, 0.66, 2.25, 0.30) // C5 support
                addBrassNote(mix, 659.25, 0.66, 2.10, 0.26) // E5 warm third
                addBrassNote(mix, 783.99, 0.66, 2.20, 0.28) // G5 fifth

                // Sparkling finish shimmer chimes over the applause
                addDecayPartialAt(mix, 0.66, 1046.50, 0.26, 1.8, 3.0)
                addDecayPartialAt(mix, 0.66, 1567.98, 0.18, 1.4, 3.0)
                addDecayPartialAt(mix, 0.66, 2093.00, 0.12, 1.1, 2.5)
            }

            FinishSoundStyle.BELL_CHEERS -> {
                // Triple authentic ringside finish-line bell (Ding-Ding-Ding!)
                val hits = doubleArrayOf(0.0, 0.34, 0.68)
                for ((i, t) in hits.withIndex()) {
                    val b = if (i == 2) 1.12 else 1.0
                    addDecayPartialAt(mix, t, 820.0, 0.62 * b, 1.3, 1.8)
                    addDecayPartialAt(mix, t, 1646.0, 0.34 * b, 0.9, 1.5)
                    addDecayPartialAt(mix, t, 2475.0, 0.20 * b, 0.55, 1.2)
                    addDecayPartialAt(mix, t, 3310.0, 0.10 * b, 0.30, 1.0)
                }

                // Huge stadium crowd applause + cheering erupting across the 5 seconds
                addCrowdApplause(mix, startSec = 0.28, endSec = 5.0, clapDensity = 54.0, intensity = 0.95, seed = 77)
                addCrowdCheerAmbience(mix, startSec = 0.35, endSec = 5.0, intensity = 0.42, seed = 211)

                // Warm celebratory chord tail
                addBrassNote(mix, 523.25, 1.05, 2.6, 0.28)
                addBrassNote(mix, 783.99, 1.05, 2.6, 0.24)
                addBrassNote(mix, 1046.50, 1.05, 2.8, 0.28)
            }

            FinishSoundStyle.GRAND_FANFARE -> {
                // Quick celebratory drum build -> soaring anthem chords -> applause outro
                addSnareBuild(mix, startSec = 0.0, endSec = 0.55, intensity = 0.40, seed = 19)
                addBrassNote(mix, 392.00, 0.50, 0.28, 0.44) // G4
                addBrassNote(mix, 523.25, 0.76, 0.28, 0.48) // C5
                addBrassNote(mix, 659.25, 1.02, 0.30, 0.50) // E5
                addBrassNote(mix, 783.99, 1.28, 0.46, 0.54) // G5
                // Grand C-major anthem hold
                addBrassNote(mix, 261.63, 1.72, 2.75, 0.30) // C4 bass
                addBrassNote(mix, 523.25, 1.72, 2.75, 0.38) // C5
                addBrassNote(mix, 659.25, 1.72, 2.75, 0.34) // E5
                addBrassNote(mix, 783.99, 1.72, 2.75, 0.36) // G5
                addBrassNote(mix, 1046.50, 1.72, 2.95, 0.44) // C6 soaring top
                addDecayPartialAt(mix, 1.72, 2093.0, 0.16, 1.8, 3.0)
                // Crowd applause swelling into the finale
                addCrowdApplause(mix, startSec = 1.65, endSec = 5.0, clapDensity = 42.0, intensity = 0.75, seed = 333)
                addCrowdCheerAmbience(mix, startSec = 1.75, endSec = 5.0, intensity = 0.28, seed = 444)
            }

            FinishSoundStyle.CROWD_APPLAUSE -> {
                // Full, lush 5-second stadium standing ovation (clapping + cheering roar!)
                addCrowdApplause(mix, startSec = 0.0, endSec = 5.0, clapDensity = 64.0, intensity = 1.05, seed = 99)
                addCrowdCheerAmbience(mix, startSec = 0.05, endSec = 5.0, intensity = 0.48, seed = 515)
                // Crisp finish-line chime cue at t = 0 so user immediately knows workout ended
                addDecayPartialAt(mix, 0.0, 880.0, 0.34, 0.85, 2.0)
                addDecayPartialAt(mix, 0.0, 1318.5, 0.22, 0.65, 2.0)
            }

            FinishSoundStyle.VICTORY_CHIMES -> {
                // Sparkling ascending golden victory bell arpeggio + gentle celebration applause
                val notes = doubleArrayOf(523.25, 659.25, 783.99, 987.77, 1046.50, 1318.51, 1567.98)
                val times = doubleArrayOf(0.0, 0.24, 0.48, 0.72, 0.96, 1.24, 1.56)
                for (i in notes.indices) {
                    val decay = if (i == notes.lastIndex) 2.8 else 1.7
                    addDecayPartialAt(mix, times[i], notes[i], 0.36, decay, 3.0)
                    addDecayPartialAt(mix, times[i], notes[i] * 2.0, 0.14, decay * 0.55, 2.0)
                }
                // Warm harmonic bed sustaining across seconds 2..5
                addDecayPartialAt(mix, 1.56, 523.25, 0.30, 2.9, 10.0)
                addDecayPartialAt(mix, 1.56, 783.99, 0.24, 2.8, 10.0)
                addDecayPartialAt(mix, 1.56, 1046.50, 0.28, 3.0, 8.0)
                addCrowdApplause(mix, startSec = 1.4, endSec = 5.0, clapDensity = 34.0, intensity = 0.62, seed = 616)
            }
        }

        return finalizePcm(mix, masterDrive = 1.18)
    }

    /**
     * Synthesizes realistic multi-person stadium clapping by layering randomized,
     * resonant bandpass-filtered hand-clap bursts with a natural ovation swell envelope.
     */
    private fun addCrowdApplause(
        mix: FloatArray,
        startSec: Double,
        endSec: Double,
        clapDensity: Double,
        intensity: Double,
        seed: Int,
    ) {
        val rng = Random(seed)
        val duration = (endSec - startSec).coerceAtLeast(0.5)
        val totalClaps = (duration * clapDensity).toInt().coerceIn(30, 420)

        for (c in 0 until totalClaps) {
            val tRel = rng.nextDouble() * duration
            val tAbs = startSec + tRel
            val normPos = tRel / duration

            // Natural crowd swell: energetic burst quickly, full roar through middle, graceful fade at end
            val swell = when {
                normPos < 0.14 -> (normPos / 0.14).pow(0.75)
                normPos > 0.72 -> ((1.0 - normPos) / 0.28).coerceAtLeast(0.0).pow(1.25)
                else -> 1.0 - 0.08 * sin(PI * (normPos - 0.14) / 0.58)
            }

            // Each individual clap is a crisp resonant burst (slightly varied hand size pitch)
            val clapFreq = 950.0 + rng.nextDouble() * 1950.0
            val clapLenSec = 0.018 + rng.nextDouble() * 0.028
            val clapAmp = (0.14 + rng.nextDouble() * 0.22) * swell * intensity
            val startIdx = (tAbs * SAMPLE_RATE).toInt()
            val clapSamples = (clapLenSec * SAMPLE_RATE).toInt()
            val endIdx = min(mix.size, startIdx + clapSamples)

            // 2-tap palm smack filter approximation (resonated filtered noise)
            var y1 = 0.0
            var y2 = 0.0
            val r = 0.78 + rng.nextDouble() * 0.10
            val omega = 2.0 * PI * clapFreq / SAMPLE_RATE
            val a1 = -2.0 * r * cos(omega)
            val a2 = r * r

            for (i in startIdx until endIdx) {
                val local = i - startIdx
                val frac = local.toDouble() / clapSamples
                val noise = (rng.nextDouble() * 2.0 - 1.0)
                val out = noise - a1 * y1 - a2 * y2
                y2 = y1
                y1 = out * 0.26
                // Crisp double micro-transient mimics cupped hands slapping together
                val env = exp(-local * (6.2 / clapSamples)) *
                    (1.0 + 0.35 * exp(-((frac - 0.18) * 14.0).pow(2.0)))
                mix[i] += (y1 * env * clapAmp).toFloat()
            }
        }
    }

    /**
     * Adds warm crowd cheering air/roar using softly modulated bandpass noise + subtle vocal formants.
     */
    private fun addCrowdCheerAmbience(
        mix: FloatArray,
        startSec: Double,
        endSec: Double,
        intensity: Double,
        seed: Int,
    ) {
        val rng = Random(seed)
        val startIdx = (startSec * SAMPLE_RATE).toInt().coerceAtLeast(0)
        val endIdx = min(mix.size, (endSec * SAMPLE_RATE).toInt())
        val len = (endIdx - startIdx).coerceAtLeast(1)

        var bp1Y1 = 0.0
        var bp1Y2 = 0.0
        var bp2Y1 = 0.0
        var bp2Y2 = 0.0

        val r1 = 0.96
        val a11 = -2.0 * r1 * cos(2.0 * PI * 720.0 / SAMPLE_RATE) // warm chest/cheer vowel formant
        val a12 = r1 * r1

        val r2 = 0.95
        val a21 = -2.0 * r2 * cos(2.0 * PI * 1450.0 / SAMPLE_RATE) // bright crowd shimmer
        val a22 = r2 * r2

        for (i in startIdx until endIdx) {
            val norm = (i - startIdx).toDouble() / len
            val swell = when {
                norm < 0.18 -> (norm / 0.18)
                norm > 0.70 -> ((1.0 - norm) / 0.30).coerceAtLeast(0.0).pow(1.3)
                else -> 1.0
            }
            val shimmer = 0.85 + 0.15 * sin(2.0 * PI * 2.4 * norm)
            val noise = rng.nextDouble() * 2.0 - 1.0

            val o1 = noise * 0.045 - a11 * bp1Y1 - a12 * bp1Y2
            bp1Y2 = bp1Y1
            bp1Y1 = o1

            val o2 = noise * 0.032 - a21 * bp2Y1 - a22 * bp2Y2
            bp2Y2 = bp2Y1
            bp2Y1 = o2

            mix[i] += ((bp1Y1 + bp2Y1 * 0.75) * swell * shimmer * intensity).toFloat()
        }
    }

    private fun addSnareBuild(
        mix: FloatArray,
        startSec: Double,
        endSec: Double,
        intensity: Double,
        seed: Int,
    ) {
        val rng = Random(seed)
        val hits = 10
        val dur = endSec - startSec
        for (h in 0 until hits) {
            val p = h.toDouble() / hits
            val t = startSec + p * dur
            val amp = intensity * (0.35 + 0.65 * p)
            val startIdx = (t * SAMPLE_RATE).toInt()
            val len = (0.065 * SAMPLE_RATE).toInt()
            val endIdx = min(mix.size, startIdx + len)
            for (i in startIdx until endIdx) {
                val local = i - startIdx
                val env = exp(-local * (6.5 / len))
                val body = sin(2.0 * PI * 195.0 * local / SAMPLE_RATE) * 0.4
                val rattle = (rng.nextDouble() * 2.0 - 1.0) * 0.6
                mix[i] += ((body + rattle) * env * amp).toFloat()
            }
        }
    }

    /**
     * Warm, bright athletic brass/horn chord voice (layered sawtooth + triangle + sine body).
     */
    private fun addBrassNote(
        mix: FloatArray,
        freq: Double,
        startOffsetSec: Double,
        durationSec: Double,
        peakGain: Double,
    ) {
        val startIdx = (startOffsetSec * SAMPLE_RATE).toInt().coerceAtLeast(0)
        val len = (durationSec * SAMPLE_RATE).toInt().coerceAtLeast(1)
        val endIdx = min(mix.size, startIdx + len)
        val attackSamples = maxOf(1, (0.025 * SAMPLE_RATE).toInt())
        val releaseSamples = maxOf(1, (0.32 * SAMPLE_RATE).toInt())

        var p1 = 0.0
        var p2 = 0.0
        val inc1 = freq / SAMPLE_RATE
        val inc2 = (freq * 1.003) / SAMPLE_RATE // subtle rich unison chorus detune

        var lpState = 0.0
        for (i in startIdx until endIdx) {
            val local = i - startIdx
            val attack = if (local < attackSamples) local.toDouble() / attackSamples else 1.0
            val sustainDecay = exp(-0.55 * (local.toDouble() / len))
            val release = if (local > len - releaseSamples) {
                ((len - local).toDouble() / releaseSamples).coerceAtLeast(0.0)
            } else {
                1.0
            }
            val env = attack * sustainDecay * release
            val raw = sampleWave(Wave.SAW, p1) * 0.36 +
                sampleWave(Wave.SAW, p2) * 0.24 +
                sampleWave(Wave.TRIANGLE, p1) * 0.40
            // Soft low-pass warmth so horns sound heroic, not harsh/buzzy
            lpState += 0.28 * (raw - lpState)
            mix[i] += (lpState * peakGain * env).toFloat()
            p1 += inc1
            p2 += inc2
        }
    }

    private fun addDecayPartialAt(
        mix: FloatArray,
        startOffsetSec: Double,
        freq: Double,
        amp: Double,
        decaySec: Double,
        attackMs: Double,
    ) {
        val startIdx = (startOffsetSec * SAMPLE_RATE).toInt().coerceAtLeast(0)
        val attackSamples = maxOf(1, ((attackMs / 1000.0) * SAMPLE_RATE).toInt())
        val twoPiFreq = 2.0 * PI * freq / SAMPLE_RATE
        val decayRate = 1.0 / (decaySec * SAMPLE_RATE)

        for (i in startIdx until mix.size) {
            val local = i - startIdx
            val attack = if (local < attackSamples) {
                val p = local.toDouble() / attackSamples
                0.5 - 0.5 * cos(PI * p)
            } else {
                1.0
            }
            val env = attack * exp(-local * decayRate)
            if (env < 0.0005 && local > attackSamples) break
            mix[i] += (sin(twoPiFreq * local) * amp * env).toFloat()
        }
    }

    private fun addHarmonicTone(
        mix: FloatArray,
        freq: Double,
        startOffsetSec: Double,
        durationSec: Double,
        wave: Wave,
        peakGain: Double,
    ) {
        val startIdx = (startOffsetSec * SAMPLE_RATE).toInt().coerceAtLeast(0)
        val len = (durationSec * SAMPLE_RATE).toInt().coerceAtLeast(1)
        val endIdx = min(mix.size, startIdx + len)
        val attackSamples = maxOf(1, (0.012 * SAMPLE_RATE).toInt())

        var phase = 0.0
        val phaseInc = freq / SAMPLE_RATE
        for (i in startIdx until endIdx) {
            val local = i - startIdx
            val norm = local.toDouble() / len
            val attack = if (local < attackSamples) local.toDouble() / attackSamples else 1.0
            val decay = exp(-2.9 * norm)
            val env = attack * decay
            mix[i] += (sampleWave(wave, phase) * peakGain * env).toFloat()
            phase += phaseInc
        }
    }

    private fun addSweepTone(
        mix: FloatArray,
        startFreq: Double,
        endFreq: Double,
        startOffsetSec: Double,
        durationSec: Double,
        wave: Wave,
        peakGain: Double,
    ) {
        val startIdx = (startOffsetSec * SAMPLE_RATE).toInt().coerceAtLeast(0)
        val len = (durationSec * SAMPLE_RATE).toInt().coerceAtLeast(1)
        val endIdx = min(mix.size, startIdx + len)
        val attackSamples = maxOf(1, (0.010 * SAMPLE_RATE).toInt())

        var phase = 0.0
        val ratio = endFreq / startFreq
        for (i in startIdx until endIdx) {
            val local = i - startIdx
            val norm = local.toDouble() / len
            val freq = startFreq * ratio.pow(norm)
            val attack = if (local < attackSamples) local.toDouble() / attackSamples else 1.0
            val decay = exp(-2.6 * norm)
            val env = attack * decay
            mix[i] += (sampleWave(wave, phase) * peakGain * env).toFloat()
            phase += freq / SAMPLE_RATE
        }
    }

    private fun sampleWave(wave: Wave, phase: Double): Double {
        val frac = phase - floor(phase)
        return when (wave) {
            Wave.SINE -> sin(2.0 * PI * frac)
            Wave.TRIANGLE -> 1.0 - 4.0 * abs(frac - 0.5)
            Wave.SQUARE -> if (frac < 0.5) 1.0 else -1.0
            Wave.SAW -> 2.0 * frac - 1.0
        }
    }

    private fun finalizePcm(mix: FloatArray, masterDrive: Double): ShortArray {
        val fadeOutSamples = min(mix.size, (0.12 * SAMPLE_RATE).toInt())
        val fadeStart = mix.size - fadeOutSamples
        val out = ShortArray(mix.size)

        for (i in mix.indices) {
            var v = mix[i].toDouble() * masterDrive
            if (i >= fadeStart && fadeOutSamples > 0) {
                val p = (mix.size - 1 - i).toDouble() / fadeOutSamples
                v *= (0.5 - 0.5 * cos(PI * p))
            }
            val limited = tanh(v) * 0.94
            out[i] = (limited * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
        return out
    }

    private fun triggerVibration(isFinal: Boolean) {
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            appContext.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (vibrator == null || !vibrator.hasVibrator()) return

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (isFinal) {
                    // Celebratory finish-line vibration pattern
                    val timings = longArrayOf(0L, 200L, 90L, 200L, 90L, 380L, 120L, 240L)
                    val amps = intArrayOf(0, 210, 0, 230, 0, 255, 0, 220)
                    vibrator.vibrate(VibrationEffect.createWaveform(timings, amps, -1))
                } else {
                    // Crisp 3x beep haptic tap matching the 3x interval sound
                    val timings = longArrayOf(0L, 110L, 110L, 110L, 110L, 140L)
                    val amps = intArrayOf(0, 195, 0, 195, 0, 235)
                    vibrator.vibrate(VibrationEffect.createWaveform(timings, amps, -1))
                }
            } else {
                @Suppress("DEPRECATION")
                if (isFinal) {
                    vibrator.vibrate(longArrayOf(0L, 200L, 90L, 200L, 90L, 380L, 120L, 240L), -1)
                } else {
                    vibrator.vibrate(longArrayOf(0L, 110L, 110L, 110L, 110L, 140L), -1)
                }
            }
        }
    }

    private enum class Wave {
        SINE,
        TRIANGLE,
        SQUARE,
        SAW,
    }

    companion object {
        private const val TAG = "SoundSynthesizer"
        private const val SAMPLE_RATE = 44100
    }
}
