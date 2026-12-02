package com.example.engine

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class SoundEffectsManager {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  fun playClearPop(comboCount: Int = 1) {
    val baseFreq = 520.0 + (comboCount.coerceAtMost(8) * 45.0)
    playTone(
      frequencies = listOf(baseFreq, baseFreq * 1.25),
      durationMs = 85,
      amplitude = 0.22,
    )
  }

  fun playBlockedBump() {
    playTone(
      frequencies = listOf(190.0, 145.0),
      durationMs = 120,
      amplitude = 0.25,
    )
  }

  fun playLevelComplete() {
    scope.launch {
      val notes = listOf(523.25, 659.25, 783.99, 1046.50)
      for ((idx, freq) in notes.withIndex()) {
        playToneSync(
          frequencies = listOf(freq),
          durationMs = if (idx == notes.lastIndex) 280 else 110,
          amplitude = 0.24,
        )
      }
    }
  }

  private fun playTone(
    frequencies: List<Double>,
    durationMs: Int,
    amplitude: Double,
  ) {
    scope.launch {
      playToneSync(frequencies, durationMs, amplitude)
    }
  }

  private fun playToneSync(
    frequencies: List<Double>,
    durationMs: Int,
    amplitude: Double,
  ) {
    try {
      val sampleRate = 22050
      val numSamples = (sampleRate * durationMs) / 1000
      if (numSamples <= 0) return
      val buffer = ShortArray(numSamples)
      val segLen = (numSamples / frequencies.size.coerceAtLeast(1)).coerceAtLeast(1)

      for (i in 0 until numSamples) {
        val segIndex = (i / segLen).coerceAtMost(frequencies.lastIndex)
        val freq = frequencies[segIndex]
        val t = i.toDouble() / sampleRate
        val env = exp(-4.5 * i.toDouble() / numSamples) *
          (if (i < 120) i / 120.0 else 1.0)
        val sample = sin(2.0 * PI * freq * t) * amplitude * env
        buffer[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
      }

      val minBuf = AudioTrack.getMinBufferSize(
        sampleRate,
        AudioFormat.CHANNEL_OUT_MONO,
        AudioFormat.ENCODING_PCM_16BIT,
      )
      val track = AudioTrack.Builder()
        .setAudioAttributes(
          AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        )
        .setAudioFormat(
          AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
        )
        .setBufferSizeInBytes(maxOf(minBuf, buffer.size * 2))
        .setTransferMode(AudioTrack.MODE_STATIC)
        .build()

      track.write(buffer, 0, buffer.size)
      track.play()
      Thread.sleep(durationMs.toLong() + 30L)
      track.stop()
      track.release()
    } catch (_: Throwable) {
      // Ignore audio failures on headless/muted environments
    }
  }

  fun release() {
    scope.cancel()
  }
}
