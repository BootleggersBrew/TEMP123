package com.example.audio

import androidx.compose.runtime.Immutable
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

@Immutable
data class SpectrumSnapshot(
    val traceDb: FloatArray,
    val peakHoldDb: FloatArray,
    val bandDb: FloatArray,
    val peakFreqHz: Float,
    val peakLevelDb: Float,
    val rmsDb: Float,
    val isAWeighted: Boolean = false
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SpectrumSnapshot) return false
        return peakFreqHz == other.peakFreqHz &&
            peakLevelDb == other.peakLevelDb &&
            rmsDb == other.rmsDb &&
            isAWeighted == other.isAWeighted &&
            traceDb.contentEquals(other.traceDb)
    }

    override fun hashCode(): Int {
        var result = traceDb.contentHashCode()
        result = 31 * result + peakFreqHz.hashCode()
        result = 31 * result + rmsDb.hashCode()
        return result
    }

    companion object {
        const val TRACE_POINTS = 140
        const val BAR_COUNT = 31

        fun empty(): SpectrumSnapshot = SpectrumSnapshot(
            traceDb = FloatArray(TRACE_POINTS) { -90f },
            peakHoldDb = FloatArray(TRACE_POINTS) { -90f },
            bandDb = FloatArray(BAR_COUNT) { -90f },
            peakFreqHz = 0f,
            peakLevelDb = -90f,
            rmsDb = -90f,
            isAWeighted = false
        )
    }
}

/**
 * Standard IEC 61672-1 A-weighting frequency response curve, normalized to 0.0 dB at 1000 Hz.
 */
object AWeighting {
    private const val F1_SQ = 20.598997 * 20.598997
    private const val F2_SQ = 107.65265 * 107.65265
    private const val F3_SQ = 737.86223 * 737.86223
    private const val F4_SQ = 12194.217 * 12194.217

    private fun rawRatio(freqHz: Float): Double {
        if (freqHz <= 0f) return 0.0
        val fSq = freqHz.toDouble() * freqHz.toDouble()
        val num = F4_SQ * fSq * fSq
        val den = (fSq + F1_SQ) * sqrt((fSq + F2_SQ) * (fSq + F3_SQ)) * (fSq + F4_SQ)
        return if (den > 0.0) num / den else 0.0
    }

    private val ref1kRatio: Double = rawRatio(1000.0f)

    fun gainFactor(freqHz: Float): Float {
        if (freqHz <= 0f) return 0f
        return (rawRatio(freqHz) / ref1kRatio).toFloat()
    }

    fun offsetDb(freqHz: Float): Float {
        val g = gainFactor(freqHz)
        return if (g <= 1e-6f) -120f else (20.0 * log10(g.toDouble())).toFloat()
    }
}

/**
 * 4096-point Hann-windowed Radix-2 FFT analyzer producing logarithmic spectrum traces,
 * 31-band 1/3-octave bar levels, decaying peak-hold traces, and interpolated peak frequency detection.
 */
class RealTimeFftAnalyzer(
    private val fftSize: Int = 4096
) {
    companion object {
        const val MIN_DB = -90f
        const val MAX_DB = 0f
    }

    private val halfSize = fftSize / 2
    private val ringBuffer = FloatArray(fftSize)
    private var ringPos = 0

    private val hannWindow = FloatArray(fftSize) { i ->
        (0.5 * (1.0 - cos(2.0 * PI * i / (fftSize - 1)))).toFloat()
    }
    private val hannSqSum = hannWindow.sumOf { (it * it).toDouble() }
    private val coherentGainCorrection = 2.0f // compensates Hann window 0.5 amplitude average

    private val real = FloatArray(fftSize)
    private val imag = FloatArray(fftSize)
    private val magDb = FloatArray(halfSize)
    private val smoothedTraceDb = FloatArray(SpectrumSnapshot.TRACE_POINTS) { MIN_DB }
    private val peakHoldTraceDb = FloatArray(SpectrumSnapshot.TRACE_POINTS) { MIN_DB }
    private val bandLevelsDb = FloatArray(SpectrumSnapshot.BAR_COUNT) { MIN_DB }

    private var cachedAWeightSampleRate = -1
    private val aWeightDbTable = FloatArray(halfSize)
    private val aWeightGainSqTable = FloatArray(halfSize)

    // Precomputed bit-reversal and twiddle tables for fast zero-allocation FFT
    private val bitRev = IntArray(fftSize)
    private val cosTable = FloatArray(halfSize)
    private val sinTable = FloatArray(halfSize)

    init {
        val logN = Integer.numberOfTrailingZeros(fftSize)
        for (i in 0 until fftSize) {
            var rev = 0
            var x = i
            for (b in 0 until logN) {
                rev = (rev shl 1) or (x and 1)
                x = x ushr 1
            }
            bitRev[i] = rev
        }
        for (i in 0 until halfSize) {
            val angle = -2.0 * PI * i / fftSize
            cosTable[i] = cos(angle).toFloat()
            sinTable[i] = sin(angle).toFloat()
        }
    }

    fun pushSamples(samples: FloatArray, count: Int) {
        for (i in 0 until count) {
            ringBuffer[ringPos] = samples[i]
            ringPos = (ringPos + 1) and (fftSize - 1)
        }
    }

    fun resetPeaks() {
        peakHoldTraceDb.fill(MIN_DB)
    }

    fun resetAll() {
        ringBuffer.fill(0f)
        smoothedTraceDb.fill(MIN_DB)
        peakHoldTraceDb.fill(MIN_DB)
        bandLevelsDb.fill(MIN_DB)
    }

    private fun ensureAWeightTables(sampleRate: Int) {
        if (cachedAWeightSampleRate == sampleRate) return
        cachedAWeightSampleRate = sampleRate
        val binHz = sampleRate.toFloat() / fftSize.toFloat()
        aWeightDbTable[0] = -120f
        aWeightGainSqTable[0] = 0f
        for (b in 1 until halfSize) {
            val gain = AWeighting.gainFactor(b * binHz)
            aWeightGainSqTable[b] = gain * gain
            aWeightDbTable[b] = if (gain <= 1e-6f) -120f else (20f * log10(gain))
        }
    }

    fun computeSnapshot(
        sampleRate: Int,
        minFreqHz: Float,
        maxFreqHz: Float,
        peakHoldEnabled: Boolean,
        aWeightingEnabled: Boolean = false
    ): SpectrumSnapshot {
        if (aWeightingEnabled) {
            ensureAWeightTables(sampleRate)
        }

        // 1. Copy ring buffer with Hann window & compute flat RMS
        var sumSq = 0.0
        var idx = ringPos
        for (i in 0 until fftSize) {
            val s = ringBuffer[idx]
            sumSq += s * s
            real[bitRev[i]] = s * hannWindow[i]
            imag[bitRev[i]] = 0f
            idx = (idx + 1) and (fftSize - 1)
        }
        val flatRms = sqrt(sumSq / fftSize).toFloat()

        // 2. Iterative Cooley-Tukey Radix-2 FFT
        var len = 2
        while (len <= fftSize) {
            val halfLen = len ushr 1
            val step = fftSize / len
            var start = 0
            while (start < fftSize) {
                var k = 0
                for (j in 0 until halfLen) {
                    val c = cosTable[k]
                    val s = sinTable[k]
                    val evenIdx = start + j
                    val oddIdx = evenIdx + halfLen
                    val oddRe = real[oddIdx]
                    val oddIm = imag[oddIdx]
                    val tRe = oddRe * c - oddIm * s
                    val tIm = oddRe * s + oddIm * c
                    real[oddIdx] = real[evenIdx] - tRe
                    imag[oddIdx] = imag[evenIdx] - tIm
                    real[evenIdx] += tRe
                    imag[evenIdx] += tIm
                    k += step
                }
                start += len
            }
            len = len shl 1
        }

        // 3. Convert bins to dBFS (optionally A-weighted in dBA) and locate dominant peak
        val invNorm = coherentGainCorrection / fftSize
        var maxBin = 1
        var maxMagDb = MIN_DB
        var aWeightedEnergy = 0.0
        val nyquistBin = halfSize - 1
        val binHz = sampleRate.toFloat() / fftSize.toFloat()
        val minSearchBin = max(1, (minFreqHz / binHz).toInt())
        val maxSearchBin = nyquistBin.coerceAtMost((maxFreqHz / binHz).toInt())

        for (b in 0..nyquistBin) {
            val re = real[b]
            val im = imag[b]
            val magSq = re * re + im * im
            val mag = sqrt(magSq) * invNorm
            val rawDb = 20f * log10(max(mag, 1e-5f))
            val db = if (aWeightingEnabled) {
                if (b >= 1) {
                    aWeightedEnergy += 2.0 * magSq * aWeightGainSqTable[b]
                }
                (rawDb + aWeightDbTable[b]).coerceIn(MIN_DB, MAX_DB)
            } else {
                rawDb.coerceIn(MIN_DB, MAX_DB)
            }
            magDb[b] = db
            if (b in minSearchBin..maxSearchBin && db > maxMagDb) {
                maxMagDb = db
                maxBin = b
            }
        }

        val rmsDb = if (aWeightingEnabled) {
            val weightedRms = sqrt(aWeightedEnergy / (fftSize.toDouble() * hannSqSum)).toFloat()
            (20f * log10(max(weightedRms, 1e-5f))).coerceIn(MIN_DB, MAX_DB)
        } else {
            (20f * log10(max(flatRms, 1e-5f))).coerceIn(MIN_DB, MAX_DB)
        }

        // Parabolic interpolation around peak bin for crisp Hz readout
        val peakFreqHz = if (maxMagDb > -78f && maxBin in 1 until nyquistBin) {
            val alpha = magDb[maxBin - 1]
            val beta = magDb[maxBin]
            val gamma = magDb[maxBin + 1]
            val denom = alpha - 2f * beta + gamma
            val delta = if (kotlin.math.abs(denom) > 1e-6f) 0.5f * (alpha - gamma) / denom else 0f
            ((maxBin + delta.coerceIn(-0.5f, 0.5f)) * binHz).coerceIn(minFreqHz, maxFreqHz)
        } else {
            0f
        }

        // 4. Resample onto logarithmic frequency trace points
        val logMin = ln(minFreqHz.toDouble())
        val logMax = ln(maxFreqHz.toDouble())
        val traceCount = SpectrumSnapshot.TRACE_POINTS
        for (p in 0 until traceCount) {
            val t0 = p.toDouble() / (traceCount - 1)
            val t1 = ((p + 1).coerceAtMost(traceCount - 1)).toDouble() / (traceCount - 1)
            val fCenter = kotlin.math.exp(logMin + t0 * (logMax - logMin)).toFloat()
            val fNext = kotlin.math.exp(logMin + t1 * (logMax - logMin)).toFloat()

            val binCenter = fCenter / binHz
            val binNext = fNext / binHz
            val targetDb = if (binNext - binCenter <= 1.2f) {
                // Low-frequency zoom: interpolate between adjacent FFT bins
                val b0 = binCenter.toInt().coerceIn(1, nyquistBin - 1)
                val frac = (binCenter - b0).coerceIn(0f, 1f)
                magDb[b0] + frac * (magDb[b0 + 1] - magDb[b0])
            } else {
                // High-frequency compression: max-pool across covered FFT bins so peaks stay sharp
                val bStart = binCenter.toInt().coerceIn(1, nyquistBin)
                val bEnd = binNext.toInt().coerceIn(bStart, nyquistBin)
                var m = MIN_DB
                for (b in bStart..bEnd) {
                    if (magDb[b] > m) m = magDb[b]
                }
                m
            }

            // Fast attack, smooth exponential release (Loop Sessions analyzer feel)
            val prev = smoothedTraceDb[p]
            val nextVal = if (targetDb > prev) {
                prev + 0.65f * (targetDb - prev)
            } else {
                prev + 0.22f * (targetDb - prev)
            }
            smoothedTraceDb[p] = nextVal

            if (peakHoldEnabled) {
                if (nextVal >= peakHoldTraceDb[p]) {
                    peakHoldTraceDb[p] = nextVal
                } else {
                    peakHoldTraceDb[p] = (peakHoldTraceDb[p] - 0.35f).coerceAtLeast(nextVal)
                }
            } else {
                peakHoldTraceDb[p] = nextVal
            }
        }

        // 5. Compute 31-band ISO-style logarithmic bar levels
        val barCount = SpectrumSnapshot.BAR_COUNT
        for (band in 0 until barCount) {
            val fLow = kotlin.math.exp(logMin + (band.toDouble() / barCount) * (logMax - logMin)).toFloat()
            val fHigh = kotlin.math.exp(logMin + ((band + 1).toDouble() / barCount) * (logMax - logMin)).toFloat()
            val bStart = (fLow / binHz).toInt().coerceIn(1, nyquistBin)
            val bEnd = (fHigh / binHz).toInt().coerceIn(bStart, nyquistBin)
            var peakBandDb = MIN_DB
            for (b in bStart..bEnd) {
                if (magDb[b] > peakBandDb) peakBandDb = magDb[b]
            }
            val prevBand = bandLevelsDb[band]
            bandLevelsDb[band] = if (peakBandDb > prevBand) {
                prevBand + 0.72f * (peakBandDb - prevBand)
            } else {
                prevBand + 0.25f * (peakBandDb - prevBand)
            }
        }

        return SpectrumSnapshot(
            traceDb = smoothedTraceDb.copyOf(),
            peakHoldDb = peakHoldTraceDb.copyOf(),
            bandDb = bandLevelsDb.copyOf(),
            peakFreqHz = peakFreqHz,
            peakLevelDb = maxMagDb,
            rmsDb = rmsDb,
            isAWeighted = aWeightingEnabled
        )
    }
}
