package com.example.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * Real-time zero-allocation dual-tap Hann-windowed delay-line pitch/octave shifter.
 *
 * Supports continuous fractional octave shifting from -4.0 octaves (0.0625x) to +4.0 octaves (16.0x)
 * with smooth parameter ramping so vehicle speed changes glide seamlessly without clicks.
 */
class OctavePitchShifter(
    private val windowSize: Int = 2048
) {
    companion object {
        private const val BUFFER_SIZE = 8192
        private const val BUFFER_MASK = BUFFER_SIZE - 1
    }

    private val ringBuffer = FloatArray(BUFFER_SIZE)
    private var writeIndex = 0
    private var phase = 0.0f
    private var smoothedOctave = 0.0f
    private var targetOctave = 0.0f
    private var wetMix = 1.0f

    // Precomputed 1024-entry raised-cosine table for fast click-free crossfading
    private val hannTable = FloatArray(1024) { i ->
        (0.5 * (1.0 - cos(2.0 * PI * i / 1024.0))).toFloat()
    }

    fun setTargetOctave(octaveShift: Float) {
        targetOctave = octaveShift.coerceIn(-4.0f, 4.0f)
    }

    fun setWetMix(mix: Float) {
        wetMix = mix.coerceIn(0f, 1f)
    }

    fun reset() {
        ringBuffer.fill(0f)
        writeIndex = 0
        phase = 0f
        smoothedOctave = targetOctave
    }

    fun processBlock(input: FloatArray, output: FloatArray, count: Int) {
        val wSize = windowSize.toFloat()
        for (i in 0 until count) {
            val x = input[i]
            ringBuffer[writeIndex] = x

            // Smooth octave target (~25ms time constant at 48kHz)
            smoothedOctave += 0.0008f * (targetOctave - smoothedOctave)

            val wetSample = if (kotlin.math.abs(smoothedOctave) < 0.002f) {
                x
            } else {
                val ratio = Math.pow(2.0, smoothedOctave.toDouble()).toFloat()
                val rate = (1.0f - ratio) / wSize

                var p1 = phase + rate
                p1 -= floor(p1)
                phase = p1

                var p2 = p1 + 0.5f
                if (p2 >= 1.0f) p2 -= 1.0f

                val delay1 = p1 * wSize
                val delay2 = p2 * wSize

                val s1 = readInterpolated(delay1)
                val s2 = readInterpolated(delay2)

                val tableIdx1 = ((p1 * 1024f).toInt()) and 1023
                val w1 = hannTable[tableIdx1]
                val w2 = 1.0f - w1
                s1 * w1 + s2 * w2
            }

            val mixed = x * (1.0f - wetMix) + wetSample * wetMix
            // Soft limiter to prevent digital clipping on high harmonics
            output[i] = softClip(mixed)

            writeIndex = (writeIndex + 1) and BUFFER_MASK
        }
    }

    private fun readInterpolated(delaySamples: Float): Float {
        val dFloor = floor(delaySamples).toInt()
        val frac = delaySamples - dFloor
        val idx0 = (writeIndex - dFloor) and BUFFER_MASK
        val idx1 = (idx0 - 1) and BUFFER_MASK
        val s0 = ringBuffer[idx0]
        val s1 = ringBuffer[idx1]
        return s0 + frac * (s1 - s0)
    }

    private fun softClip(sample: Float): Float {
        return when {
            sample > 0.98f -> 0.98f + 0.02f * kotlin.math.tanh((sample - 0.98f) * 10f)
            sample < -0.98f -> -0.98f + 0.02f * kotlin.math.tanh((sample + 0.98f) * 10f)
            else -> sample
        }
    }
}
