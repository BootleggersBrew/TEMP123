package com.example.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class EqPreset(val title: String, val bandsDb: List<Float>, val gainDb: Float = 0f, val volumeDb: Float = 0f) {
    FLAT("Flat", listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
    MID_SCOOP("Mid Scoop", listOf(3f, 5f, 3f, -2f, -6f, -5f, -1f, 3f, 5f, 2f), gainDb = 0f, volumeDb = 1f),
    LEAD_BOOST("Lead Boost", listOf(-3f, -1f, 1f, 3f, 5f, 6f, 4f, 2f, 0f, -1f), gainDb = 2f, volumeDb = 2f),
    TIGHT_CRUNCH("Tight Crunch", listOf(-6f, -2f, 2f, 1f, 0f, 2f, 4f, 5f, 3f, 0f), gainDb = 1.5f, volumeDb = 0f),
    WARM_CLEAN("Warm Clean", listOf(1f, 3f, 3f, 2f, 1f, 0f, -1f, -2f, -3f, -4f), gainDb = 0f, volumeDb = 1f)
}

/**
 * Real-time zero-allocation 10-band peaking biquad graphic equalizer modeled after the
 * MXR M108S Ten Band EQ pedal (31.25 Hz – 16 kHz, +/-12 dB cut/boost + input Gain & output Volume).
 */
class TenBandGraphicEq {

    companion object {
        val BAND_FREQUENCIES_HZ = floatArrayOf(
            31.25f, 62.5f, 125f, 250f, 500f,
            1000f, 2000f, 4000f, 8000f, 16000f
        )
        val BAND_LABELS = listOf(
            "31.25", "62.5", "125", "250", "500",
            "1K", "2K", "4K", "8K", "16K"
        )
        const val BAND_COUNT = 10
        const val MIN_DB = -12f
        const val MAX_DB = 12f
        private const val BAND_Q = 1.4142135f // ~1 octave bandwidth for ISO centers
    }

    @Volatile private var enabled: Boolean = true
    @Volatile private var inputGainDb: Float = 0f
    @Volatile private var outputVolumeDb: Float = 0f
    private val bandGainsDb = FloatArray(BAND_COUNT) { 0f }

    // Biquad coefficients and state per band
    private val b0 = FloatArray(BAND_COUNT) { 1f }
    private val b1 = FloatArray(BAND_COUNT)
    private val b2 = FloatArray(BAND_COUNT)
    private val a1 = FloatArray(BAND_COUNT)
    private val a2 = FloatArray(BAND_COUNT)
    private val z1 = FloatArray(BAND_COUNT)
    private val z2 = FloatArray(BAND_COUNT)
    private val bandBypassed = BooleanArray(BAND_COUNT) { true }

    private var activeSampleRate: Int = 48_000
    @Volatile private var coefficientsDirty: Boolean = true

    fun updateParameters(
        enabled: Boolean,
        gainDb: Float,
        volumeDb: Float,
        bandsDb: List<Float>
    ) {
        this.enabled = enabled
        this.inputGainDb = gainDb.coerceIn(MIN_DB, MAX_DB)
        this.outputVolumeDb = volumeDb.coerceIn(MIN_DB, MAX_DB)
        for (i in 0 until BAND_COUNT) {
            bandGainsDb[i] = (bandsDb.getOrNull(i) ?: 0f).coerceIn(MIN_DB, MAX_DB)
        }
        coefficientsDirty = true
    }

    fun reset() {
        z1.fill(0f)
        z2.fill(0f)
    }

    fun processBlock(input: FloatArray, output: FloatArray, count: Int, sampleRate: Int) {
        if (!enabled) {
            for (i in 0 until count) {
                output[i] = input[i]
            }
            return
        }

        if (coefficientsDirty || activeSampleRate != sampleRate) {
            activeSampleRate = sampleRate
            recomputeCoefficients(sampleRate)
            coefficientsDirty = false
        }

        val inScale = dbToLinear(inputGainDb)
        val outScale = dbToLinear(outputVolumeDb)

        for (i in 0 until count) {
            var sample = input[i] * inScale
            for (band in 0 until BAND_COUNT) {
                if (bandBypassed[band]) continue
                val y = b0[band] * sample + z1[band]
                z1[band] = b1[band] * sample - a1[band] * y + z2[band]
                z2[band] = b2[band] * sample - a2[band] * y
                sample = y
            }
            output[i] = (sample * outScale).coerceIn(-1f, 1f)
        }
    }

    private fun recomputeCoefficients(sampleRate: Int) {
        val fs = sampleRate.toDouble().coerceAtLeast(8000.0)
        val maxSafeFreq = fs * 0.45

        for (band in 0 until BAND_COUNT) {
            val gainDb = bandGainsDb[band]
            if (kotlin.math.abs(gainDb) < 0.05f) {
                bandBypassed[band] = true
                b0[band] = 1f
                b1[band] = 0f
                b2[band] = 0f
                a1[band] = 0f
                a2[band] = 0f
                continue
            }
            bandBypassed[band] = false

            val fc = BAND_FREQUENCIES_HZ[band].toDouble().coerceAtMost(maxSafeFreq)
            val aAmp = 10.0.pow(gainDb / 40.0)
            val w0 = 2.0 * PI * fc / fs
            val cosW0 = cos(w0)
            val alpha = sin(w0) / (2.0 * BAND_Q)

            val rawB0 = 1.0 + alpha * aAmp
            val rawB1 = -2.0 * cosW0
            val rawB2 = 1.0 - alpha * aAmp
            val rawA0 = 1.0 + alpha / aAmp
            val rawA1 = -2.0 * cosW0
            val rawA2 = 1.0 - alpha / aAmp

            val invA0 = 1.0 / rawA0
            b0[band] = (rawB0 * invA0).toFloat()
            b1[band] = (rawB1 * invA0).toFloat()
            b2[band] = (rawB2 * invA0).toFloat()
            a1[band] = (rawA1 * invA0).toFloat()
            a2[band] = (rawA2 * invA0).toFloat()
        }
    }

    private fun dbToLinear(db: Float): Float {
        return if (kotlin.math.abs(db) < 0.01f) 1.0f else 10.0.pow(db / 20.0).toFloat()
    }
}
