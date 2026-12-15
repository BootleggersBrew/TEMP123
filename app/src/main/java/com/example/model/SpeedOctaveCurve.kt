package com.example.model

import androidx.compose.runtime.Immutable
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

@Immutable
data class CurvePoint(
    val id: String,
    val speed: Float,
    val octaveShift: Float,
    val volumePercent: Float = 100.0f
)

enum class SpeedUnit(
    val label: String,
    val mpsMultiplier: Float,
    val defaultMaxSpeed: Float,
    val stepSize: Float
) {
    MPH(label = "MPH", mpsMultiplier = 2.2369363f, defaultMaxSpeed = 100f, stepSize = 5f),
    KMH(label = "KM/H", mpsMultiplier = 3.6f, defaultMaxSpeed = 160f, stepSize = 10f)
}

enum class AnalyzerDisplayMode(val label: String) {
    HYBRID("Both"),
    TRACE("Trace"),
    BARS("Bars")
}

enum class FrequencyRangeMode(
    val label: String,
    val minHz: Float,
    val maxHz: Float
) {
    FULL_20_20K("20Hz–20kHz", 20f, 20_000f),
    GUITAR_60_5K("60Hz–5kHz", 60f, 5_000f);

    fun effectiveMinHz(aWeightingEnabled: Boolean): Float =
        if (this == GUITAR_60_5K && aWeightingEnabled) 20f else minHz

    fun effectiveMaxHz(aWeightingEnabled: Boolean): Float = maxHz

    fun effectiveLabel(aWeightingEnabled: Boolean): String =
        if (this == GUITAR_60_5K && aWeightingEnabled) "20Hz–5kHz" else label
}

@Immutable
data class SavedSpeedCurveFile(
    val fileName: String,
    val speedUnit: SpeedUnit,
    val points: List<CurvePoint>,
    val updatedAtMs: Long
)

object CurveInterpolator {
    const val MIN_OCTAVE = -4.0f
    const val MAX_OCTAVE = 4.0f
    const val MIN_VOLUME_PERCENT = 0.0f
    const val MAX_VOLUME_PERCENT = 100.0f

    fun defaultPoints(unit: SpeedUnit = SpeedUnit.MPH): List<CurvePoint> {
        val factor = if (unit == SpeedUnit.MPH) 1.0f else 1.6f
        return listOf(
            CurvePoint("p1", 0f * factor, 0.0f, 100.0f),
            CurvePoint("p2", 15f * factor, 0.25f, 100.0f),
            CurvePoint("p3", 35f * factor, 0.50f, 100.0f),
            CurvePoint("p4", 55f * factor, 1.00f, 100.0f),
            CurvePoint("p5", 80f * factor, 1.50f, 100.0f)
        )
    }

    fun newBlankPoints(unit: SpeedUnit = SpeedUnit.MPH): List<CurvePoint> {
        return listOf(
            CurvePoint(java.util.UUID.randomUUID().toString(), 0f, 0.0f, 100.0f),
            CurvePoint(java.util.UUID.randomUUID().toString(), unit.defaultMaxSpeed, 0.0f, 100.0f)
        )
    }

    fun evaluateOctave(points: List<CurvePoint>, speed: Float): Float {
        if (points.isEmpty()) return 0f
        val sorted = points.sortedBy { it.speed }
        if (speed <= sorted.first().speed) return sorted.first().octaveShift.coerceIn(MIN_OCTAVE, MAX_OCTAVE)
        if (speed >= sorted.last().speed) return sorted.last().octaveShift.coerceIn(MIN_OCTAVE, MAX_OCTAVE)

        for (i in 0 until sorted.lastIndex) {
            val a = sorted[i]
            val b = sorted[i + 1]
            if (speed >= a.speed && speed <= b.speed) {
                val dx = b.speed - a.speed
                if (dx <= 1e-4f) return b.octaveShift.coerceIn(MIN_OCTAVE, MAX_OCTAVE)
                val t = (speed - a.speed) / dx
                val interpolated = a.octaveShift + t * (b.octaveShift - a.octaveShift)
                return interpolated.coerceIn(MIN_OCTAVE, MAX_OCTAVE)
            }
        }
        return sorted.last().octaveShift.coerceIn(MIN_OCTAVE, MAX_OCTAVE)
    }

    fun evaluateVolumePercent(points: List<CurvePoint>, speed: Float): Float {
        if (points.isEmpty()) return MAX_VOLUME_PERCENT
        val sorted = points.sortedBy { it.speed }
        if (speed <= sorted.first().speed) {
            return sorted.first().volumePercent.coerceIn(MIN_VOLUME_PERCENT, MAX_VOLUME_PERCENT)
        }
        if (speed >= sorted.last().speed) {
            return sorted.last().volumePercent.coerceIn(MIN_VOLUME_PERCENT, MAX_VOLUME_PERCENT)
        }

        for (i in 0 until sorted.lastIndex) {
            val a = sorted[i]
            val b = sorted[i + 1]
            if (speed >= a.speed && speed <= b.speed) {
                val dx = b.speed - a.speed
                if (dx <= 1e-4f) return b.volumePercent.coerceIn(MIN_VOLUME_PERCENT, MAX_VOLUME_PERCENT)
                val t = (speed - a.speed) / dx
                val interpolated = a.volumePercent + t * (b.volumePercent - a.volumePercent)
                return interpolated.coerceIn(MIN_VOLUME_PERCENT, MAX_VOLUME_PERCENT)
            }
        }
        return sorted.last().volumePercent.coerceIn(MIN_VOLUME_PERCENT, MAX_VOLUME_PERCENT)
    }

    fun volumePercentToGain(volumePercent: Float): Float {
        return volumePercent.coerceIn(MIN_VOLUME_PERCENT, MAX_VOLUME_PERCENT) / 100.0f
    }

    fun octaveToRatio(octaveShift: Float): Float {
        return 2.0.pow(octaveShift.coerceIn(MIN_OCTAVE, MAX_OCTAVE).toDouble()).toFloat()
    }

    fun convertUnit(points: List<CurvePoint>, from: SpeedUnit, to: SpeedUnit): List<CurvePoint> {
        if (from == to) return points
        val ratio = to.mpsMultiplier / from.mpsMultiplier
        return points.map { point ->
            point.copy(speed = ((point.speed * ratio) * 10f).roundToInt() / 10f)
        }
    }
}

object NotePitchHelper {
    private val noteNames = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

    fun formatNote(freqHz: Float): String {
        if (freqHz < 18f || freqHz > 18_000f) return "--"
        val midiFloat = 69.0 + 12.0 * (ln(freqHz / 440.0) / ln(2.0))
        val midi = midiFloat.roundToInt()
        val cents = ((midiFloat - midi) * 100.0).roundToInt()
        val noteIdx = ((midi % 12) + 12) % 12
        val octave = (midi / 12) - 1
        val centsSign = if (cents >= 0) "+$cents" else "$cents"
        return "${noteNames[noteIdx]}$octave $centsSign¢"
    }

    fun formatFrequency(freqHz: Float): String {
        return when {
            freqHz <= 0f -> "-- Hz"
            freqHz >= 1000f -> String.format(java.util.Locale.US, "%.2f kHz", freqHz / 1000f)
            else -> String.format(java.util.Locale.US, "%.1f Hz", freqHz)
        }
    }
}

@Immutable
data class AccelThresholdPoint(
    val id: String,
    val accelG: Float,
    val semitones: Float
)

@Immutable
data class SavedAccelCurveFile(
    val fileName: String,
    val levels: List<AccelThresholdPoint>,
    val updatedAtMs: Long
)

object AccelCurveEvaluator {
    const val STANDARD_GRAVITY_MPS2 = 9.80665f
    const val MIN_ACCEL_G = -2.50f
    const val MAX_ACCEL_G = 2.50f
    const val MIN_SEMITONES = -48.0f
    const val MAX_SEMITONES = 48.0f

    fun defaultLevels(): List<AccelThresholdPoint> = listOf(
        AccelThresholdPoint("a1", 0.10f, 2.0f),
        AccelThresholdPoint("a2", 0.25f, 5.0f),
        AccelThresholdPoint("a3", 0.45f, 12.0f)
    )

    fun newBlankLevels(): List<AccelThresholdPoint> = listOf(
        AccelThresholdPoint(java.util.UUID.randomUUID().toString(), -0.25f, 0.0f),
        AccelThresholdPoint(java.util.UUID.randomUUID().toString(), 0.25f, 0.0f)
    )

    fun isAccelBoostActive(levels: List<AccelThresholdPoint>, accelG: Float): Boolean {
        if (levels.isEmpty()) return false
        val sorted = levels.sortedBy { it.accelG }
        val zeroLevel = sorted.lastOrNull { kotlin.math.abs(it.accelG) < 1e-4f }
        val lowestPos = sorted.firstOrNull { it.accelG >= 1e-4f }?.accelG
        val highestNeg = sorted.lastOrNull { it.accelG <= -1e-4f }?.accelG
        val posCrossed = lowestPos != null && accelG >= lowestPos
        val negCrossed = highestNeg != null && accelG <= highestNeg

        if (posCrossed || negCrossed) return true
        return zeroLevel != null && kotlin.math.abs(zeroLevel.semitones) > 1e-3f
    }

    /**
     * Evaluates a stepped semitone override relative to the reference Speed Curve whenever
     * live acceleration crosses an acceleration threshold (in g's).
     *
     * Each crossed threshold acts as a discrete step-change override to the Speed Curve until
     * the next threshold is crossed. Inside the resting deadband (between the highest negative
     * and lowest positive thresholds, unless an explicit 0 g threshold exists), returns 0f
     * so octave shift resumes strictly per the reference Speed Curve.
     */
    fun evaluateSemitoneOffset(levels: List<AccelThresholdPoint>, accelG: Float): Float {
        if (levels.isEmpty()) return 0f
        val sorted = levels.sortedBy { it.accelG }
        val zeroLevel = sorted.lastOrNull { kotlin.math.abs(it.accelG) < 1e-4f }
        val negLevels = sorted.filter { it.accelG <= -1e-4f }
        val posLevels = sorted.filter { it.accelG >= 1e-4f }

        val rawSemitones = when {
            accelG >= 0f -> {
                val crossedPos = posLevels.lastOrNull { accelG >= it.accelG }
                crossedPos?.semitones ?: zeroLevel?.semitones ?: 0f
            }
            else -> {
                val crossedNeg = negLevels.firstOrNull { accelG <= it.accelG }
                crossedNeg?.semitones ?: zeroLevel?.semitones ?: 0f
            }
        }
        return rawSemitones.coerceIn(MIN_SEMITONES, MAX_SEMITONES)
    }

    fun evaluateRevisedOctave(
        speedCurve: List<CurvePoint>,
        accelLevels: List<AccelThresholdPoint>,
        speed: Float,
        accelG: Float
    ): Float {
        val baseOctave = CurveInterpolator.evaluateOctave(speedCurve, speed)
        val semitoneOffset = evaluateSemitoneOffset(accelLevels, accelG)
        return (baseOctave + semitoneOffset / 12.0f)
            .coerceIn(CurveInterpolator.MIN_OCTAVE, CurveInterpolator.MAX_OCTAVE)
    }
}

