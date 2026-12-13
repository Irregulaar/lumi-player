package com.lumi.player.data.audio

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.log10
import kotlin.math.pow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Estimates the integrated loudness (LUFS) of a local audio file with a
 * BS.1770-style algorithm, so playback can normalize volume without a native
 * library.
 *
 * Pipeline: MediaExtractor -> MediaCodec (synchronous decode, audio track only)
 * -> PCM16 (or float) -> mono mix -> K-weighting -> 400 ms blocks with 75 %
 * overlap -> absolute gate (-70 LUFS) -> relative gate (-10 LU below the
 * absolute-gated mean) -> `-0.691 + 10 * log10(mean square)`.
 *
 * Known approximations / limits (deliberate):
 * - K-weighting uses the standard 48 kHz biquad coefficients. When the codec
 *   outputs another rate the same coefficients are applied, which shifts the
 *   shelf corner slightly; the error is well under 0.5 LU for music.
 * - Channels are down-mixed to mono before filtering instead of summing
 *   per-channel powers (BS.1770 proper). Good enough for stereo music, which is
 *   all this app normalizes.
 * - Decoding is capped at [maxDecodeSeconds] (default 30 min). Songs never hit
 *   it; the cap only protects against pathological files.
 *
 * All failures (no audio track, unsupported codec, unreadable URI, no blocks)
 * return null so callers can simply skip the track.
 */
class LoudnessAnalyzer(
    private val maxDecodeSeconds: Long = DEFAULT_MAX_DECODE_SECONDS,
) {
    suspend fun analyze(context: Context, uri: Uri): Double? = withContext(Dispatchers.IO) {
        runCatching { decodeLoudness(context, uri) }.getOrNull()
    }

    private fun decodeLoudness(context: Context, uri: Uri): Double? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)

            var audioTrack = -1
            for (index in 0 until extractor.trackCount) {
                val mime = extractor.getTrackFormat(index).getString(MediaFormat.KEY_MIME)
                if (mime != null && mime.startsWith("audio/")) {
                    audioTrack = index
                    break
                }
            }
            if (audioTrack < 0) return null
            extractor.selectTrack(audioTrack)

            val inputFormat = extractor.getTrackFormat(audioTrack)
            val mime = inputFormat.getString(MediaFormat.KEY_MIME) ?: return null
            var channels = inputFormat.intOr(MediaFormat.KEY_CHANNEL_COUNT, 2).coerceAtLeast(1)
            var sampleRate = inputFormat.intOr(MediaFormat.KEY_SAMPLE_RATE, 48_000).coerceAtLeast(8_000)
            var pcmEncoding = AudioFormat.ENCODING_PCM_16BIT

            val decoder = MediaCodec.createDecoderByType(mime)
            codec = decoder
            decoder.configure(inputFormat, null, null, 0)
            decoder.start()

            var collector = BlockCollector(sampleRate)
            val filter = KWeighting()
            var decodedFrames = 0L
            var maxFrames = maxDecodeSeconds.coerceAtLeast(1L) * sampleRate
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var idleLoops = 0

            while (!outputDone) {
                var progressed = false

                if (!inputDone) {
                    val inIndex = decoder.dequeueInputBuffer(TIMEOUT_US)
                    if (inIndex >= 0) {
                        val inputBuffer = decoder.getInputBuffer(inIndex)
                        if (inputBuffer != null) {
                            inputBuffer.clear()
                            val size = extractor.readSampleData(inputBuffer, 0)
                            if (size < 0) {
                                decoder.queueInputBuffer(
                                    inIndex,
                                    0,
                                    0,
                                    0,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                                )
                                inputDone = true
                            } else {
                                decoder.queueInputBuffer(inIndex, 0, size, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        } else {
                            decoder.queueInputBuffer(inIndex, 0, 0, 0, 0)
                        }
                        progressed = true
                    }
                }

                when (val outIndex = decoder.dequeueOutputBuffer(info, TIMEOUT_US)) {
                    MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFormat = decoder.outputFormat
                        val outChannels =
                            outFormat.intOr(MediaFormat.KEY_CHANNEL_COUNT, channels).coerceAtLeast(1)
                        val outRate =
                            outFormat.intOr(MediaFormat.KEY_SAMPLE_RATE, sampleRate).coerceAtLeast(8_000)
                        pcmEncoding = outFormat.intOr(
                            MediaFormat.KEY_PCM_ENCODING,
                            AudioFormat.ENCODING_PCM_16BIT,
                        )
                        if (outChannels != channels || outRate != sampleRate) {
                            channels = outChannels
                            sampleRate = outRate
                            maxFrames = maxDecodeSeconds.coerceAtLeast(1L) * sampleRate
                            collector = BlockCollector(sampleRate)
                        }
                        progressed = true
                    }

                    MediaCodec.INFO_TRY_AGAIN_LATER -> Unit

                    else -> {
                        if (outIndex >= 0) {
                            if (info.size > 0) {
                                val outputBuffer = decoder.getOutputBuffer(outIndex)
                                if (outputBuffer != null) {
                                    outputBuffer.position(info.offset)
                                    outputBuffer.limit(info.offset + info.size)
                                    val slice = outputBuffer.slice().order(ByteOrder.LITTLE_ENDIAN)
                                    decodedFrames += feed(slice, channels, pcmEncoding, filter, collector)
                                }
                            }
                            if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                outputDone = true
                            }
                            decoder.releaseOutputBuffer(outIndex, false)
                            progressed = true
                        }
                    }
                }

                if (decodedFrames >= maxFrames) break
                idleLoops = if (progressed) 0 else idleLoops + 1
                if (idleLoops > MAX_IDLE_LOOPS) break
            }

            return collector.finish()
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    /** Mixes [channels] interleaved PCM samples to mono and feeds the filter. */
    private fun feed(
        buffer: ByteBuffer,
        channels: Int,
        pcmEncoding: Int,
        filter: KWeighting,
        collector: BlockCollector,
    ): Long {
        if (pcmEncoding == AudioFormat.ENCODING_PCM_FLOAT) {
            val floats = buffer.asFloatBuffer()
            val frames = floats.remaining() / channels
            for (frame in 0 until frames) {
                var sum = 0.0
                for (channel in 0 until channels) sum += floats.get().toDouble()
                collector.add(filter.process(sum / channels))
            }
            return frames.toLong()
        }

        val shorts = buffer.asShortBuffer()
        val frames = shorts.remaining() / channels
        for (frame in 0 until frames) {
            var sum = 0.0
            for (channel in 0 until channels) sum += shorts.get() / PCM16_SCALE
            collector.add(filter.process(sum / channels))
        }
        return frames.toLong()
    }

    private fun MediaFormat.intOr(key: String, fallback: Int): Int =
        runCatching { getInteger(key) }.getOrDefault(fallback)

    /**
     * BS.1770 K-weighting: high-shelf pre-filter followed by the RLB high-pass,
     * both as direct-form-I biquads. Coefficients are the standard 48 kHz set;
     * other sample rates reuse them (documented approximation).
     */
    private class KWeighting {
        private var s1x1 = 0.0
        private var s1x2 = 0.0
        private var s1y1 = 0.0
        private var s1y2 = 0.0
        private var s2x1 = 0.0
        private var s2x2 = 0.0
        private var s2y1 = 0.0
        private var s2y2 = 0.0

        fun process(input: Double): Double {
            val stage1 = S1_B0 * input + S1_B1 * s1x1 + S1_B2 * s1x2 -
                S1_A1 * s1y1 - S1_A2 * s1y2
            s1x2 = s1x1
            s1x1 = input
            s1y2 = s1y1
            s1y1 = stage1

            val stage2 = S2_B0 * stage1 + S2_B1 * s2x1 + S2_B2 * s2x2 -
                S2_A1 * s2y1 - S2_A2 * s2y2
            s2x2 = s2x1
            s2x1 = stage1
            s2y2 = s2y1
            s2y1 = stage2
            return stage2
        }

        companion object {
            private const val S1_B0 = 1.53512485958697
            private const val S1_B1 = -2.69169618940638
            private const val S1_B2 = 1.19839281085285
            private const val S1_A1 = -1.69065929318241
            private const val S1_A2 = 0.73248077421585

            private const val S2_B0 = 1.0
            private const val S2_B1 = -2.0
            private const val S2_B2 = 1.0
            private const val S2_A1 = -1.99004745483398
            private const val S2_A2 = 0.99007225036621
        }
    }

    /**
     * Sliding 400 ms mean-square window with 75 % overlap (hop = 100 ms),
     * kept as a ring buffer so memory stays constant.
     */
    private class BlockCollector(sampleRate: Int) {
        private val blockSize = (sampleRate * 0.4).toInt().coerceAtLeast(1)
        private val hop = (blockSize / 4).coerceAtLeast(1)
        private val window = DoubleArray(blockSize)
        private val blocks = ArrayList<Double>(1024)
        private var writeIndex = 0
        private var filled = 0
        private var sumSquares = 0.0
        private var total = 0L

        fun add(sample: Double) {
            val square = sample * sample
            if (filled == blockSize) {
                sumSquares -= window[writeIndex]
            } else {
                filled++
            }
            window[writeIndex] = square
            sumSquares += square
            writeIndex = (writeIndex + 1) % blockSize
            total++
            if (filled == blockSize && (total - blockSize) % hop == 0L) {
                blocks.add(sumSquares / blockSize)
            }
        }

        fun finish(): Double? = gatedLoudness(blocks.toDoubleArray())
    }

    companion object {
        const val DEFAULT_MAX_DECODE_SECONDS: Long = 30L * 60L

        private const val TIMEOUT_US = 10_000L
        private const val MAX_IDLE_LOOPS = 200
        private const val PCM16_SCALE = 32_768.0
    }
}

/**
 * BS.1770 gating over per-block mean squares.
 * Pure function so the gating math can be unit-tested without decoding.
 * Returns null when every block falls below the absolute gate.
 */
internal fun gatedLoudness(blockMeanSquares: DoubleArray): Double? {
    if (blockMeanSquares.isEmpty()) return null

    val absoluteThreshold = lufsToMeanSquare(ABSOLUTE_GATE_LUFS)
    val absoluteGated = blockMeanSquares.filter { it > absoluteThreshold && it.isFinite() }
    if (absoluteGated.isEmpty()) return null

    val absoluteMean = absoluteGated.average()
    if (absoluteMean <= 0.0) return null
    val absoluteLoudness = meanSquareToLufs(absoluteMean)

    val relativeThreshold = lufsToMeanSquare(absoluteLoudness - RELATIVE_GATE_LU)
    val relativeGated = absoluteGated.filter { it > relativeThreshold }
    if (relativeGated.isEmpty()) return null

    val relativeMean = relativeGated.average()
    return if (relativeMean > 0.0) meanSquareToLufs(relativeMean) else null
}

internal fun meanSquareToLufs(meanSquare: Double): Double = -0.691 + 10.0 * log10(meanSquare)

internal fun lufsToMeanSquare(lufs: Double): Double = 10.0.pow((lufs + 0.691) / 10.0)

private const val ABSOLUTE_GATE_LUFS = -70.0

private const val RELATIVE_GATE_LU = -10.0
