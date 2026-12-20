package com.nightwalk

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager

/**
 * Global Singleton for managing alarm sound playback.
 * Guarantees that EXACTLY ONE sound stream plays at any time across notification clicks,
 * activity re-launches, or back-button presses.
 */
object AlarmSoundManager {

    private var mediaPlayer: MediaPlayer? = null
    private var previousVolume: Int = -1

    @Synchronized
    fun startSound(context: Context, volumePercent: Int = 15) {
        if (mediaPlayer?.isPlaying == true) {
            return // Sound is already playing cleanly; do not duplicate
        }

        stopSound(context)

        val am = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        previousVolume = am.getStreamVolume(AudioManager.STREAM_ALARM)

        val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_ALARM)
        val targetVol = ((maxVol * (volumePercent / 100f))).toInt().coerceIn(1, maxVol)

        am.setStreamVolume(AudioManager.STREAM_ALARM, targetVol, 0)

        val uri = RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_RINGTONE)

        try {
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(context.applicationContext, uri)
                isLooping = true
                prepare()
                start()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    @Synchronized
    fun stopSound(context: Context) {
        try {
            mediaPlayer?.run {
                if (isPlaying) stop()
                release()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            mediaPlayer = null
        }
        restoreVolume(context)
    }

    private fun restoreVolume(context: Context) {
        if (previousVolume >= 0) {
            try {
                val am = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                am.setStreamVolume(AudioManager.STREAM_ALARM, previousVolume, 0)
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                previousVolume = -1
            }
        }
    }

    fun isPlaying(): Boolean = mediaPlayer?.isPlaying == true
}
