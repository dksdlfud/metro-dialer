package com.metrodialer.app.util

import android.media.AudioManager
import android.media.ToneGenerator
import java.util.concurrent.Executors

/**
 * Plays authentic DTMF keypad tones on a dedicated single background thread
 * so AudioFlinger IPC can never block or jank the UI main thread.
 */
class DtmfTonePlayer {
    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "metro-dtmf-audio").apply { isDaemon = true }
    }

    @Volatile
    private var released = false
    private var toneGenerator: ToneGenerator? = null

    private fun ensureGenerator(): ToneGenerator? {
        if (released) return null
        if (toneGenerator == null) {
            toneGenerator = try {
                ToneGenerator(AudioManager.STREAM_DTMF, 72)
            } catch (_: Throwable) {
                null
            }
        }
        return toneGenerator
    }

    fun playDigit(digit: Char) {
        if (released) return
        val tone = when (digit) {
            '0' -> ToneGenerator.TONE_DTMF_0
            '1' -> ToneGenerator.TONE_DTMF_1
            '2' -> ToneGenerator.TONE_DTMF_2
            '3' -> ToneGenerator.TONE_DTMF_3
            '4' -> ToneGenerator.TONE_DTMF_4
            '5' -> ToneGenerator.TONE_DTMF_5
            '6' -> ToneGenerator.TONE_DTMF_6
            '7' -> ToneGenerator.TONE_DTMF_7
            '8' -> ToneGenerator.TONE_DTMF_8
            '9' -> ToneGenerator.TONE_DTMF_9
            '*' -> ToneGenerator.TONE_DTMF_S
            '#' -> ToneGenerator.TONE_DTMF_P
            else -> return
        }
        try {
            executor.execute {
                if (released) return@execute
                try {
                    ensureGenerator()?.startTone(tone, 110)
                } catch (_: Throwable) {
                }
            }
        } catch (_: Throwable) {
        }
    }

    fun release() {
        released = true
        try {
            executor.execute {
                try {
                    toneGenerator?.release()
                } catch (_: Throwable) {
                }
                toneGenerator = null
            }
            executor.shutdown()
        } catch (_: Throwable) {
        }
    }
}
