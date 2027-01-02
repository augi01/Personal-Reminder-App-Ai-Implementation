package com.augi.kyutreminder.alarm

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import java.io.File

// Plays the alarm sound and vibration until stopped.
// One shared player, so the alarm screen and the notification
// buttons stop the same sound.
object AlarmSoundPlayer {

    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private val handler = Handler(Looper.getMainLooper())
    private var volumeStep = 0
    private var escalating = false
    private var previewStop: Runnable? = null

    // True while a real alarm is ringing. AlarmService starts
    // the sound, AlarmActivity also calls start when it opens.
    // This flag makes the second call a no-op, so the sound
    // never restarts or doubles.
    private var ringing = false

    // True while a real alarm is ringing right now.
    fun isRinging(): Boolean = ringing

    private val volumeRunnable = object : Runnable {
        override fun run() {
            // Louder every 15 seconds until I act.
            volumeStep++
            val volume = (0.35f + volumeStep * 0.16f).coerceAtMost(1.0f)
            try {
                player?.setVolume(volume, volume)
            } catch (e: Exception) {
                // Player may already be released. Nothing to do.
            }
            if (volume < 1.0f) {
                handler.postDelayed(this, 15_000L)
            }
        }
    }

    // Start ringing with the sound chosen in settings.
    // Already ringing means do nothing, keep the same sound.
    fun start(context: Context) {
        if (ringing) return
        ringing = true
        previewStop?.let { handler.removeCallbacks(it) }
        previewStop = null
        stopPlayerOnly()
        val appContext = context.applicationContext
        escalating = AlarmPrefs.escalating(appContext)
        volumeStep = 0

        val uri = soundUri(appContext, AlarmPrefs.sound(appContext))
        try {
            player = createRingingPlayer(appContext, uri, isFallback = false)
            player?.start()
        } catch (e: Exception) {
            // If the chosen file is broken, fall back to the
            // system alarm sound so the alarm still makes noise.
            playSystemAlarm(appContext)
        }

        if (escalating) {
            handler.postDelayed(volumeRunnable, 15_000L)
        }
        if (AlarmPrefs.vibration(appContext)) {
            startVibration(appContext)
        }
    }

    // Short preview from settings. Stops by itself after 4 seconds.
    fun preview(context: Context, sound: String) {
        stop()
        val appContext = context.applicationContext
        val uri = soundUri(appContext, sound)
        try {
            player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(appContext, uri)
                isLooping = false
                prepare()
                start()
            }
        } catch (e: Exception) {
            playSystemAlarm(appContext)
        }
        val stopPreview = Runnable { stop() }
        previewStop = stopPreview
        handler.postDelayed(stopPreview, 4_000L)
    }

    fun stop() {
        ringing = false
        stopPlayerOnly()
    }

    // Stops the player and vibration without touching the
    // ringing flag. start uses this so it can replace a
    // settings preview with the real alarm.
    private fun stopPlayerOnly() {
        handler.removeCallbacks(volumeRunnable)
        try {
            player?.stop()
        } catch (e: Exception) {
            // Already stopped. Fine.
        }
        player?.release()
        player = null
        vibrator?.cancel()
        vibrator = null
    }

    // Which file or system sound to play for each choice.
    private fun soundUri(context: Context, sound: String): Uri {
        return when (sound) {
            AlarmPrefs.SOUND_CUSTOM -> {
                val path = AlarmPrefs.customPath(context)
                if (path != null && File(path).exists()) {
                    Uri.fromFile(File(path))
                } else {
                    systemAlarmUri()
                }
            }
            AlarmPrefs.SOUND_CHIME -> {
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                    ?: systemAlarmUri()
            }
            AlarmPrefs.SOUND_BELL -> systemAlarmUri()
            else -> systemAlarmUri()
        }
    }

    private fun systemAlarmUri(): Uri {
        return RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: Uri.EMPTY
    }

    private fun playSystemAlarm(context: Context) {
        try {
            player = createRingingPlayer(context, systemAlarmUri(), isFallback = true)
            player?.start()
        } catch (e: Exception) {
            // No sound available. Vibration and screen still work.
        }
    }

    // Builds a ringing player that repeats by completion, not
    // by isLooping. Looping an mp4 can jump back early because
    // of container timestamps, cutting a song after a few
    // seconds. Waiting for completion plays the whole file,
    // then starts it again from the top.
    private fun createRingingPlayer(
        context: Context,
        uri: Uri,
        isFallback: Boolean
    ): MediaPlayer {
        val appContext = context.applicationContext
        return MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    // Alarm stream, so it rings even on silent mode.
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            // Keep the CPU awake while ringing. The wake lock
            // permission is already in the manifest.
            setWakeMode(appContext, PowerManager.PARTIAL_WAKE_LOCK)
            setDataSource(appContext, uri)
            isLooping = false
            setOnCompletionListener { finished ->
                // Repeat only while this alarm is still ringing
                // and this is still the active player. Volume
                // step is kept, so escalation does not reset.
                if (ringing && player === finished) {
                    try {
                        val volume = currentVolume()
                        finished.seekTo(0)
                        finished.setVolume(volume, volume)
                        finished.start()
                    } catch (e: Exception) {
                        // Player died at the seam. Fall back once.
                        if (!isFallback) {
                            stopPlayerOnlyKeepRinging()
                            playSystemAlarm(appContext)
                        }
                    }
                }
            }
            setOnErrorListener { failed, _, _ ->
                // Broken file: fall back to system alarm once.
                // The fallback itself never retries, so there
                // is no error loop.
                if (!isFallback && ringing && player === failed) {
                    stopPlayerOnlyKeepRinging()
                    playSystemAlarm(appContext)
                }
                true
            }
            prepare()
            val startVolume = currentVolume()
            setVolume(startVolume, startVolume)
        }
    }

    // Volume for the current escalation step.
    private fun currentVolume(): Float {
        return if (escalating) {
            (0.35f + volumeStep * 0.16f).coerceAtMost(1.0f)
        } else {
            1.0f
        }
    }

    // Releases the player without cancelling vibration or
    // the escalation timer. Used when swapping to fallback.
    private fun stopPlayerOnlyKeepRinging() {
        try {
            player?.stop()
        } catch (e: Exception) {
            // Already stopped. Fine.
        }
        player?.release()
        player = null
    }

    private fun startVibration(context: Context) {
        vibrator = if (Build.VERSION.SDK_INT >= 31) {
            val manager = context.getSystemService(VibratorManager::class.java)
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        // Pulse, pause, pulse. Repeats until stopped.
        val pattern = longArrayOf(0, 600, 400, 600, 400)
        if (Build.VERSION.SDK_INT >= 26) {
            vibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
        } else {
            @Suppress("DEPRECATION")
            vibrator?.vibrate(pattern, 0)
        }
    }
}
