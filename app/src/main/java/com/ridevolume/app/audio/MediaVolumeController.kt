package com.ridevolume.app.audio

import android.content.Context
import android.media.AudioManager
import kotlin.math.roundToInt

class MediaVolumeController(context: Context) {
    private val audioManager =
        context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    fun maxIndex(): Int = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)

    fun currentPercent(): Int {
        val max = maxIndex().coerceAtLeast(1)
        val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        return ((current.toFloat() / max) * 100f).roundToInt().coerceIn(0, 100)
    }

    fun setPercent(percent: Int) {
        val max = maxIndex()
        if (max <= 0) return
        val clamped = percent.coerceIn(0, 100)
        val index = ((clamped / 100f) * max).roundToInt().coerceIn(0, max)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, index, 0)
    }
}
