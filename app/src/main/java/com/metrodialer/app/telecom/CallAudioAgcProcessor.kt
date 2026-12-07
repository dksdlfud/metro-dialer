package com.metrodialer.app.telecom

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Pure-Kotlin Real-Time Adaptive Gain Control (AGC) + Soft Limiter for 16-bit PCM voice audio.
 *
 * Designed specifically for foreign/China-ROM devices recording calls via standard acoustic paths:
 * - Boosts quiet remote earpiece voice up to +18 dB (8.0x) toward a comfortable target RMS.
 * - Keeps noise floor below -52 dBFS unamplified so dead silence does not hiss.
 * - Applies fast attack + rational soft-clipping above 26,000 so nearby local speech never clips.
 * - Zero heap allocations per audio frame.
 */
class CallAudioAgcProcessor(
    private val targetRms: Float = 6800f,
    private val maxGain: Float = 8.0f,
    private val minGain: Float = 0.65f,
    private val noiseGateRms: Float = 85f
) {
    private var currentGain: Float = 1.0f

    fun reset() {
        currentGain = 1.0f
    }

    /** Processes [count] 16-bit PCM samples in-place inside [buffer] starting at offset 0. */
    fun processInPlace(buffer: ShortArray, count: Int) {
        if (count <= 0) return

        var sumSq = 0.0
        for (i in 0 until count) {
            val s = buffer[i].toDouble()
            sumSq += s * s
        }
        val rms = sqrt(sumSq / count.toDouble()).toFloat()

        val desiredGain = if (rms < noiseGateRms) {
            // Below noise gate: gently decay gain toward 1.0 so background hiss isn't boosted
            1.0f
        } else {
            (targetRms / rms).coerceIn(minGain, maxGain)
        }

        // Fast attack when reducing gain (prevent loud speech burst), smooth release when boosting quiet voice
        val alpha = if (desiredGain < currentGain) 0.38f else 0.09f
        val startGain = currentGain
        val endGain = startGain + (desiredGain - startGain) * alpha
        currentGain = endGain

        val gainStep = (endGain - startGain) / count.toFloat()
        var g = startGain
        for (i in 0 until count) {
            val amplified = buffer[i].toFloat() * g
            buffer[i] = softLimit(amplified)
            g += gainStep
        }
    }

    private fun softLimit(sample: Float): Short {
        val a = abs(sample)
        if (a <= 26000f) return sample.toInt().toShort()
        // Smooth asymptotic knee from 26,000 -> 32,760 (never hard-clips)
        val excess = a - 26000f
        val compressed = 26000f + (6760f * excess) / (excess + 6760f)
        val signed = if (sample >= 0f) compressed else -compressed
        return signed.toInt().coerceIn(-32767, 32767).toShort()
    }
}
