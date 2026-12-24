package com.ridevolume.app.audio

import android.content.Context
import android.media.AudioManager
import kotlin.math.roundToInt

class MediaVolumeController(context: Context) {
    private val audioManager =
        context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private var lastWrittenIndex: Int? = null

    fun maxIndex(): Int = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)

    fun currentIndex(): Int = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)

    fun currentPercent(): Int {
        val max = maxIndex().coerceAtLeast(1)
        val current = currentIndex()
        return ((current.toFloat() / max) * 100f).roundToInt().coerceIn(0, 100)
    }

    fun percentToIndex(percent: Int): Int {
        val max = maxIndex()
        if (max <= 0) return 0
        val clamped = percent.coerceIn(0, 100)
        return ((clamped / 100f) * max).roundToInt().coerceIn(0, max)
    }

    fun isMusicActive(): Boolean = audioManager.isMusicActive

    /**
     * Writes STREAM_MUSIC only when the target step actually changes.
     * @return the stream index after this call.
     */
    fun setPercent(percent: Int): Int {
        val max = maxIndex()
        if (max <= 0) return 0
        val index = percentToIndex(percent)
        val current = currentIndex()
        if (index != current) {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, index, 0)
        }
        lastWrittenIndex = index
        return index
    }

    fun lastWrittenIndex(): Int? = lastWrittenIndex

    fun rememberCurrentAsWritten() {
        lastWrittenIndex = currentIndex()
    }
}
