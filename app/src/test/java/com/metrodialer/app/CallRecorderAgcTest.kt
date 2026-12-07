package com.metrodialer.app

import com.metrodialer.app.telecom.CallAudioAgcProcessor
import com.metrodialer.app.telecom.CallRecorderEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

class CallRecorderAgcTest {

    private fun rmsOf(samples: ShortArray): Float {
        var sumSq = 0.0
        for (s in samples) sumSq += s.toDouble() * s.toDouble()
        return sqrt(sumSq / samples.size.toDouble()).toFloat()
    }

    @Test
    fun agcBoostsQuietRemoteVoiceWithoutBoostingSilence() {
        val agc = CallAudioAgcProcessor()

        // 1. Quiet noise floor below gate (~20 RMS) must stay unboosted
        val silence = ShortArray(320) { i -> (20.0 * sin(i * 0.3)).toInt().toShort() }
        val silenceBefore = rmsOf(silence)
        repeat(10) {
            val frame = silence.copyOf()
            agc.processInPlace(frame, frame.size)
            assertTrue("Silence should not be amplified", rmsOf(frame) <= silenceBefore * 1.15f)
        }

        // 2. Quiet remote earpiece speech (~450 RMS) should smoothly boost > 3x over ~30 frames
        val quietTemplate = ShortArray(320) { i -> (640.0 * sin(i * 0.2)).toInt().toShort() }
        val quietBefore = rmsOf(quietTemplate)
        var lastRms = quietBefore
        repeat(35) {
            val frame = quietTemplate.copyOf()
            agc.processInPlace(frame, frame.size)
            lastRms = rmsOf(frame)
        }
        assertTrue(
            "Expected quiet voice to boost > 3x, got before=$quietBefore after=$lastRms",
            lastRms > quietBefore * 3.0f
        )
    }

    @Test
    fun agcSoftLimitsLoudLocalSpeechWithoutWrapping() {
        val agc = CallAudioAgcProcessor()
        // Warm up at high gain on quiet voice first, then hit a sudden loud local speech burst
        val quiet = ShortArray(320) { i -> (500.0 * sin(i * 0.25)).toInt().toShort() }
        repeat(30) { agc.processInPlace(quiet.copyOf(), quiet.size) }

        val loud = ShortArray(320) { i -> (28000.0 * sin(i * 0.25)).toInt().toShort() }
        agc.processInPlace(loud, loud.size)
        for (i in loud.indices) {
            val orig = (28000.0 * sin(i * 0.25))
            // Sign must be preserved (no 16-bit integer overflow/wraparound)
            if (orig > 100.0) assertTrue("Sample wrapped at $i: ${loud[i]}", loud[i] > 0)
            if (orig < -100.0) assertTrue("Sample wrapped at $i: ${loud[i]}", loud[i] < 0)
            assertTrue(abs(loud[i].toInt()) <= 32767)
        }
    }

    @Test
    fun recordingFileNameRoundTripsMetadataCleanly() {
        val ts = 1796650000000L
        val fileName = CallRecorderEngine.buildFileName(ts, "010-1234-5678", "김민수")
        val parsed = CallRecorderEngine.parseRecordingMetadata(
            fileName = fileName,
            filePath = "/storage/emulated/0/$fileName",
            lastModifiedMillis = ts,
            fileSizeBytes = 128_000L,
            durationSeconds = 95L
        )
        assertEquals("김민수", parsed.callerName)
        assertEquals("010-1234-5678", parsed.phoneNumber)
        assertEquals(ts, parsed.timestampMillis)
        assertEquals(95L, parsed.durationSeconds)

        val unknownName = CallRecorderEngine.buildFileName(ts, "025428100", null)
        val parsedUnknown = CallRecorderEngine.parseRecordingMetadata(
            fileName = unknownName,
            filePath = "/storage/emulated/0/$unknownName",
            lastModifiedMillis = ts,
            fileSizeBytes = 40_000L,
            durationSeconds = 30L
        )
        assertNull(parsedUnknown.callerName)
        assertEquals("02-542-8100", parsedUnknown.phoneNumber)
    }
}
