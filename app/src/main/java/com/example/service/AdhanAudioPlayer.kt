package com.example.service

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.os.Build
import com.example.model.AdhanSound

class AdhanAudioPlayer(private val context: Context) {
  private var mediaPlayer: MediaPlayer? = null
  private var loudnessEnhancer: LoudnessEnhancer? = null
  private var activeRingtone: Ringtone? = null

  fun playPreview(sound: AdhanSound, onCompleted: () -> Unit = {}) {
    stop()
    when {
      sound == AdhanSound.SILENT -> {
        onCompleted()
      }
      sound == AdhanSound.DEFAULT_SYSTEM -> {
        try {
          val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
          val ringtone = RingtoneManager.getRingtone(context, uri)
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ringtone?.volume = 1.0f
          }
          activeRingtone = ringtone
          ringtone?.play()
        } catch (_: Throwable) {
          onCompleted()
        }
      }
      sound.rawResId != null -> {
        try {
          val uri = Uri.parse("android.resource://${context.packageName}/${sound.rawResId}")
          val player =
            MediaPlayer().apply {
              setAudioAttributes(
                AudioAttributes.Builder()
                  .setUsage(AudioAttributes.USAGE_MEDIA)
                  .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                  .build()
              )
              setDataSource(context, uri)
              setVolume(1.0f, 1.0f)
              setOnCompletionListener {
                stop()
                onCompleted()
              }
              setOnErrorListener { _, _, _ ->
                stop()
                onCompleted()
                true
              }
              prepare()
            }
          try {
            loudnessEnhancer =
              LoudnessEnhancer(player.audioSessionId).apply {
                setTargetGain(300) // +3 dB gentle hardware gain boost
                enabled = true
              }
          } catch (_: Throwable) {
            // Device may not support LoudnessEnhancer effect
          }
          player.start()
          mediaPlayer = player
        } catch (_: Throwable) {
          stop()
          onCompleted()
        }
      }
    }
  }

  fun stop() {
    try {
      loudnessEnhancer?.apply {
        enabled = false
        release()
      }
    } catch (_: Throwable) {
      // Ignore cleanup failures
    } finally {
      loudnessEnhancer = null
    }
    try {
      mediaPlayer?.let { player ->
        if (player.isPlaying) {
          player.stop()
        }
        player.release()
      }
    } catch (_: Throwable) {
      // Ignore cleanup failures
    } finally {
      mediaPlayer = null
    }
    try {
      activeRingtone?.stop()
    } catch (_: Throwable) {
      // Ignore
    } finally {
      activeRingtone = null
    }
  }
}
