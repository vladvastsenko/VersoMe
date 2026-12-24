package fi.vladi.versome.ui

import android.media.AudioManager
import android.media.ToneGenerator

internal class SceneAudio : AutoCloseable {
    private var tone: ToneGenerator? = runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 35) }.getOrNull()
    fun cue(stage: Int) {
        val sound = when(stage) {
            1, 4 -> ToneGenerator.TONE_PROP_BEEP2
            2 -> ToneGenerator.TONE_PROP_ACK
            5 -> ToneGenerator.TONE_PROP_ACK
            3, 6 -> ToneGenerator.TONE_PROP_BEEP
            else -> return
        }
        runCatching { tone?.startTone(sound, 180) }
    }
    fun stop() { runCatching { tone?.stopTone() } }
    override fun close() {
        stop()
        tone?.release()
        tone = null
    }
}
