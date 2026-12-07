package com.metrodialer.app.telecom

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.media.MediaRecorder
import android.os.Environment
import androidx.core.content.ContextCompat
import com.metrodialer.app.data.CallRecordAudioSource
import com.metrodialer.app.data.CallRecordingItem
import com.metrodialer.app.util.PhoneFormatUtil
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Pure Android SDK Silent Call Recording Engine (no announcement sound, zero external libraries):
 * - Captures 16kHz mono 16-bit PCM via [AudioRecord] with smart AudioSource probing.
 * - Optionally applies [CallAudioAgcProcessor] to boost quiet remote earpiece voice up to +18 dB.
 * - Encodes live to compact AAC-LC (.m4a) via [MediaCodec] + [MediaMuxer].
 * - Saves to app-scoped Music/MetroRecordings (zero legacy storage permission friction on Android 6-15).
 */
object CallRecorderEngine {

    private const val SAMPLE_RATE = 16_000
    private const val CHANNEL_COUNT = 1
    private const val BIT_RATE = 64_000
    private const val FRAME_SAMPLES = 320 // 20ms @ 16kHz
    private const val RECORDINGS_SUBDIR = "MetroRecordings"

    private val recording = AtomicBoolean(false)
    private var workerThread: Thread? = null
    private var activeFile: File? = null
    private var startedAtMillis: Long = 0L

    val isRecording: Boolean
        get() = recording.get()

    fun hasRecordPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

    fun getRecordingsDir(context: Context): File {
        val externalMusic = context.getExternalFilesDir(Environment.DIRECTORY_MUSIC)
        val base = externalMusic ?: context.filesDir
        val dir = File(base, RECORDINGS_SUBDIR)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    /**
     * Starts silent recording for the current call.
     * Returns true if recording started cleanly; false if permission is missing or audio init failed.
     */
    @Synchronized
    fun startRecording(
        context: Context,
        phoneNumber: String,
        callerName: String?,
        audioSource: CallRecordAudioSource,
        agcEnabled: Boolean,
        onStoppedUnexpectedly: () -> Unit = {}
    ): Boolean {
        if (recording.get()) return true
        if (!hasRecordPermission(context)) return false

        val minBufBytes = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(FRAME_SAMPLES * 2 * 4)

        val audioRecord = openAudioRecordWithFallback(audioSource, minBufBytes * 2) ?: return false

        val now = System.currentTimeMillis()
        val outFile = File(
            getRecordingsDir(context),
            buildFileName(now, phoneNumber, callerName)
        )

        recording.set(true)
        activeFile = outFile
        startedAtMillis = now

        val thread = Thread({
            runEncodeLoop(
                audioRecord = audioRecord,
                outFile = outFile,
                agcEnabled = agcEnabled,
                onFinished = {
                    val wasStillMarked = recording.getAndSet(false)
                    if (wasStillMarked) {
                        onStoppedUnexpectedly()
                    }
                }
            )
        }, "MetroCallRecorder")
        thread.priority = Thread.MAX_PRIORITY
        workerThread = thread
        thread.start()
        return true
    }

    @Synchronized
    fun stopRecording(): File? {
        if (!recording.getAndSet(false)) return null
        val t = workerThread
        workerThread = null
        try {
            t?.join(2500L)
        } catch (_: InterruptedException) {
        }
        val saved = activeFile
        activeFile = null
        return if (saved != null && saved.exists() && saved.length() > 1024L) saved else null
    }

    @SuppressLint("MissingPermission")
    private fun openAudioRecordWithFallback(
        preference: CallRecordAudioSource,
        bufferSizeBytes: Int
    ): AudioRecord? {
        val candidates = when (preference) {
            CallRecordAudioSource.AUTO -> intArrayOf(
                MediaRecorder.AudioSource.VOICE_CALL,
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                MediaRecorder.AudioSource.MIC
            )
            CallRecordAudioSource.VOICE_RECOGNITION -> intArrayOf(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                MediaRecorder.AudioSource.MIC
            )
            CallRecordAudioSource.VOICE_COMMUNICATION -> intArrayOf(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                MediaRecorder.AudioSource.MIC
            )
            CallRecordAudioSource.VOICE_CALL -> intArrayOf(
                MediaRecorder.AudioSource.VOICE_CALL,
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                MediaRecorder.AudioSource.MIC
            )
            CallRecordAudioSource.MIC -> intArrayOf(
                MediaRecorder.AudioSource.MIC,
                MediaRecorder.AudioSource.VOICE_RECOGNITION
            )
        }

        for (src in candidates) {
            var rec: AudioRecord? = null
            try {
                rec = AudioRecord(
                    src,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSizeBytes
                )
                if (rec.state == AudioRecord.STATE_INITIALIZED) {
                    rec.startRecording()
                    if (rec.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                        return rec
                    }
                }
            } catch (_: Throwable) {
            }
            try {
                rec?.stop()
            } catch (_: Throwable) {
            }
            try {
                rec?.release()
            } catch (_: Throwable) {
            }
        }
        return null
    }

    private fun runEncodeLoop(
        audioRecord: AudioRecord,
        outFile: File,
        agcEnabled: Boolean,
        onFinished: () -> Unit
    ) {
        var codec: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var trackIndex = -1
        var wroteAnyBytes = false

        try {
            val format = MediaFormat.createAudioFormat(
                MediaFormat.MIMETYPE_AUDIO_AAC,
                SAMPLE_RATE,
                CHANNEL_COUNT
            ).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, BIT_RATE)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16_384)
            }

            codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()

            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            val pcmShorts = ShortArray(FRAME_SAMPLES)
            val pcmBytes = ByteArray(FRAME_SAMPLES * 2)
            val agc = if (agcEnabled) CallAudioAgcProcessor() else null
            val bufferInfo = MediaCodec.BufferInfo()
            var totalSamples = 0L

            while (recording.get()) {
                val read = audioRecord.read(pcmShorts, 0, FRAME_SAMPLES)
                if (read <= 0) continue

                agc?.processInPlace(pcmShorts, read)
                shortsToLittleEndianBytes(pcmShorts, read, pcmBytes)

                val byteCount = read * 2
                val ptsUs = (totalSamples * 1_000_000L) / SAMPLE_RATE
                totalSamples += read

                val inIdx = codec.dequeueInputBuffer(10_000L)
                if (inIdx >= 0) {
                    val inBuf = codec.getInputBuffer(inIdx)
                    if (inBuf != null) {
                        inBuf.clear()
                        inBuf.put(pcmBytes, 0, byteCount)
                        codec.queueInputBuffer(inIdx, 0, byteCount, ptsUs, 0)
                    }
                }

                drainEncoder(
                    codec = codec,
                    muxer = muxer,
                    bufferInfo = bufferInfo,
                    trackIndexRef = { trackIndex },
                    setTrackIndex = { trackIndex = it },
                    muxerStartedRef = { muxerStarted },
                    setMuxerStarted = { muxerStarted = it },
                    onSampleWritten = { wroteAnyBytes = true }
                )
            }

            // Signal End-of-Stream so M4A moov atom finalizes cleanly
            val eosIdx = codec.dequeueInputBuffer(20_000L)
            if (eosIdx >= 0) {
                val ptsUs = (totalSamples * 1_000_000L) / SAMPLE_RATE
                codec.queueInputBuffer(eosIdx, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            }
            var eosWait = 0
            while (eosWait < 30) {
                val done = drainEncoder(
                    codec = codec,
                    muxer = muxer,
                    bufferInfo = bufferInfo,
                    trackIndexRef = { trackIndex },
                    setTrackIndex = { trackIndex = it },
                    muxerStartedRef = { muxerStarted },
                    setMuxerStarted = { muxerStarted = it },
                    onSampleWritten = { wroteAnyBytes = true }
                )
                if (done) break
                eosWait++
            }
        } catch (_: Throwable) {
        } finally {
            try {
                audioRecord.stop()
            } catch (_: Throwable) {
            }
            try {
                audioRecord.release()
            } catch (_: Throwable) {
            }
            try {
                codec?.stop()
            } catch (_: Throwable) {
            }
            try {
                codec?.release()
            } catch (_: Throwable) {
            }
            try {
                if (muxerStarted) muxer?.stop()
            } catch (_: Throwable) {
            }
            try {
                muxer?.release()
            } catch (_: Throwable) {
            }
            if (!wroteAnyBytes && outFile.exists()) {
                outFile.delete()
            }
            onFinished()
        }
    }

    private fun drainEncoder(
        codec: MediaCodec,
        muxer: MediaMuxer,
        bufferInfo: MediaCodec.BufferInfo,
        trackIndexRef: () -> Int,
        setTrackIndex: (Int) -> Unit,
        muxerStartedRef: () -> Boolean,
        setMuxerStarted: (Boolean) -> Unit,
        onSampleWritten: () -> Unit
    ): Boolean {
        while (true) {
            val outIdx = codec.dequeueOutputBuffer(bufferInfo, 2_000L)
            when {
                outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> return false
                outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    if (!muxerStartedRef()) {
                        val idx = muxer.addTrack(codec.outputFormat)
                        setTrackIndex(idx)
                        muxer.start()
                        setMuxerStarted(true)
                    }
                }
                outIdx >= 0 -> {
                    val outBuf: ByteBuffer? = codec.getOutputBuffer(outIdx)
                    val isConfig = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
                    val isEos = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                    if (!isConfig && bufferInfo.size > 0 && outBuf != null && muxerStartedRef()) {
                        outBuf.position(bufferInfo.offset)
                        outBuf.limit(bufferInfo.offset + bufferInfo.size)
                        muxer.writeSampleData(trackIndexRef(), outBuf, bufferInfo)
                        onSampleWritten()
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if (isEos) return true
                }
            }
        }
    }

    private fun shortsToLittleEndianBytes(src: ShortArray, count: Int, dst: ByteArray) {
        ByteBuffer.wrap(dst, 0, count * 2)
            .order(ByteOrder.LITTLE_ENDIAN)
            .asShortBuffer()
            .put(src, 0, count)
    }

    fun buildFileName(timestampMillis: Long, phoneNumber: String, callerName: String?): String {
        val safePhone = sanitizeToken(PhoneFormatUtil.stripToDialable(phoneNumber).ifEmpty { "unknown" })
        val safeName = sanitizeToken(callerName?.trim().orEmpty().ifEmpty { "_" })
        return "MR_${timestampMillis}__${safePhone}__${safeName}.m4a"
    }

    fun parseRecordingMetadata(
        fileName: String,
        filePath: String,
        lastModifiedMillis: Long,
        fileSizeBytes: Long,
        durationSeconds: Long
    ): CallRecordingItem {
        val stem = fileName.removeSuffix(".m4a")
        val parts = stem.removePrefix("MR_").split("__")
        val ts = parts.getOrNull(0)?.toLongOrNull() ?: lastModifiedMillis
        val rawPhone = parts.getOrNull(1)?.takeIf { it != "unknown" } ?: ""
        val formattedPhone = if (rawPhone.isNotEmpty()) {
            PhoneFormatUtil.formatKoreanPhoneNumber(rawPhone)
        } else {
            "알 수 없음"
        }
        val rawName = parts.getOrNull(2)?.takeIf { it.isNotBlank() && it != "_" }
        return CallRecordingItem(
            id = fileName,
            filePath = filePath,
            fileName = fileName,
            callerName = rawName,
            phoneNumber = formattedPhone,
            timestampMillis = ts,
            durationSeconds = durationSeconds,
            fileSizeBytes = fileSizeBytes
        )
    }

    fun listRecordings(context: Context): List<CallRecordingItem> {
        val dir = getRecordingsDir(context)
        val files = dir.listFiles { f -> f.isFile && f.name.endsWith(".m4a") && f.length() > 1024L }
            ?: return emptyList()
        return files
            .sortedByDescending { it.lastModified() }
            .map { file ->
                val durSec = readDurationSeconds(file)
                parseRecordingMetadata(
                    fileName = file.name,
                    filePath = file.absolutePath,
                    lastModifiedMillis = file.lastModified(),
                    fileSizeBytes = file.length(),
                    durationSeconds = durSec
                )
            }
    }

    fun deleteRecording(filePath: String): Boolean = try {
        File(filePath).delete()
    } catch (_: Throwable) {
        false
    }

    private fun readDurationSeconds(file: File): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val ms = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            (ms / 1000L).coerceAtLeast(0L)
        } catch (_: Throwable) {
            0L
        } finally {
            try {
                retriever.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun sanitizeToken(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            if (ch.isLetterOrDigit() || ch == '+' || ch == '-' || ch in '\uAC00'..'\uD7A3') {
                sb.append(ch)
            } else if (ch == ' ') {
                sb.append('_')
            }
        }
        return sb.toString().take(28).ifEmpty { "_" }
    }
}
