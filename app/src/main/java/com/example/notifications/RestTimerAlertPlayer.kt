package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.AudioTrack
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.os.Build
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

object RestTimerAlertPlayer {

    private val alertScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    suspend fun triggerRestEndAlert(context: Context) {
        triggerVibration(context)
        withContext(Dispatchers.IO) {
            val played = playSynthesizedBeep(context)
            if (!played) {
                playToneGeneratorFallback(context)
            }
        }
    }

    fun triggerRestEndAlertInBackground(
        context: Context,
        pendingResult: BroadcastReceiver.PendingResult? = null
    ) {
        val appContext = context.applicationContext
        val wakeLock = runCatching {
            val pm = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
            pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "StrengthForge:RestAlertWakeLock")?.apply {
                setReferenceCounted(false)
                acquire(4_000L)
            }
        }.getOrNull()

        alertScope.launch {
            try {
                triggerRestEndAlert(appContext)
            } finally {
                runCatching {
                    if (wakeLock?.isHeld == true) {
                        wakeLock.release()
                    }
                }
                runCatching { pendingResult?.finish() }
            }
        }
    }

    private suspend fun playSynthesizedBeep(context: Context): Boolean {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val mediaVol = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 1
        val usage = if (mediaVol > 0) AudioAttributes.USAGE_MEDIA else AudioAttributes.USAGE_ALARM

        val sampleRate = 44100
        val samples = generateDualBeepPcm(sampleRate)
        val bufferBytes = samples.size * 2

        val attributes = AudioAttributes.Builder()
            .setUsage(usage)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val format = AudioFormat.Builder()
            .setSampleRate(sampleRate)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()

        var focusRequest: AudioFocusRequest? = null
        if (audioManager != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(attributes)
                .build()
            try {
                audioManager.requestAudioFocus(focusRequest)
            } catch (_: Exception) {
            }
        } else if (audioManager != null) {
            @Suppress("DEPRECATION")
            try {
                audioManager.requestAudioFocus(
                    null,
                    if (usage == AudioAttributes.USAGE_MEDIA) AudioManager.STREAM_MUSIC else AudioManager.STREAM_ALARM,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
                )
            } catch (_: Exception) {
            }
        }

        var track: AudioTrack? = null
        return try {
            track = AudioTrack(
                attributes,
                format,
                bufferBytes,
                AudioTrack.MODE_STATIC,
                AudioManager.AUDIO_SESSION_ID_GENERATE
            )
            if (track.state != AudioTrack.STATE_INITIALIZED) {
                return false
            }
            val written = track.write(samples, 0, samples.size)
            if (written <= 0) {
                return false
            }
            track.play()
            delay(650)
            true
        } catch (_: Exception) {
            false
        } finally {
            try {
                track?.stop()
            } catch (_: Exception) {
            }
            try {
                track?.release()
            } catch (_: Exception) {
            }
            if (audioManager != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && focusRequest != null) {
                    try {
                        audioManager.abandonAudioFocusRequest(focusRequest)
                    } catch (_: Exception) {
                    }
                } else {
                    @Suppress("DEPRECATION")
                    try {
                        audioManager.abandonAudioFocus(null)
                    } catch (_: Exception) {
                    }
                }
            }
        }
    }

    fun generateDualBeepPcm(sampleRate: Int = 44100): ShortArray {
        val beep1Ms = 180
        val gapMs = 80
        val beep2Ms = 280
        val totalMs = beep1Ms + gapMs + beep2Ms
        val totalSamples = (sampleRate * totalMs) / 1000
        val samples = ShortArray(totalSamples)

        val beep1Samples = (sampleRate * beep1Ms) / 1000
        val gapSamples = (sampleRate * gapMs) / 1000
        val beep2Start = beep1Samples + gapSamples
        val beep2Samples = totalSamples - beep2Start
        val fadeSamples = (sampleRate * 12) / 1000

        fun writeTone(startIdx: Int, count: Int, freqHz: Double) {
            for (i in 0 until count) {
                val env = when {
                    i < fadeSamples -> i.toDouble() / fadeSamples
                    i > count - fadeSamples -> (count - i).toDouble() / fadeSamples
                    else -> 1.0
                }.coerceIn(0.0, 1.0)
                val angle = 2.0 * PI * freqHz * i / sampleRate
                val amplitude = sin(angle) * env * 0.85 * Short.MAX_VALUE
                samples[startIdx + i] = amplitude.roundToInt().toShort()
            }
        }

        writeTone(0, beep1Samples, 880.0)
        writeTone(beep2Start, beep2Samples, 1174.66)
        return samples
    }

    private suspend fun playToneGeneratorFallback(context: Context) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val mediaVol = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 1
        val stream = if (mediaVol > 0) AudioManager.STREAM_MUSIC else AudioManager.STREAM_ALARM
        try {
            val toneGen = ToneGenerator(stream, 100)
            try {
                toneGen.startTone(ToneGenerator.TONE_PROP_BEEP2, 350)
                delay(420)
                toneGen.startTone(ToneGenerator.TONE_PROP_BEEP, 250)
                delay(300)
            } finally {
                toneGen.release()
            }
        } catch (_: Exception) {
            try {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                RingtoneManager.getRingtone(context, uri)?.play()
            } catch (_: Exception) {
            }
        }
    }

    fun triggerVibration(context: Context) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vibratorManager?.defaultVibrator?.vibrate(
                    VibrationEffect.createOneShot(500, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                @Suppress("DEPRECATION")
                vibrator?.vibrate(500)
            }
        } catch (_: Exception) {
        }
    }
}
