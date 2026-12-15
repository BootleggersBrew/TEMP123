package com.example.audio

import com.example.model.Oc5Instrument
import com.example.model.Oc5Mode
import com.example.model.Oc5Settings
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.tanh

/**
 * Real-time zero-allocation octave synthesizer modeled after the Boss OC-5 Octave pedal.
 * Placed between OctaveDrive's pitch engine and Post-EQ M108S #2.
 *
 * Features:
 * - DIRECT level (0..100%)
 * - +1 OCT level (active in POLY mode)
 * - -1 OCT level (sub-octave 1)
 * - -2 OCT level (sub-octave 2)
 * - RANGE control (POLY mode: sweeps sub-octave tracking cutoff from LOWEST bass notes to full range)
 * - VINTAGE / POLY voicing mode & GUITAR / BASS range scaling
 */
class BossOc5OctaveProcessor(
    windowSize: Int = 2048
) {
    private val sub1Shifter = OctavePitchShifter(windowSize = windowSize).apply {
        setTargetOctave(-1.0f)
        setWetMix(1.0f)
        reset()
    }
    private val sub2Shifter = OctavePitchShifter(windowSize = windowSize).apply {
        setTargetOctave(-2.0f)
        setWetMix(1.0f)
        reset()
    }
    private val plus1Shifter = OctavePitchShifter(windowSize = windowSize).apply {
        setTargetOctave(1.0f)
        setWetMix(1.0f)
        reset()
    }

    @Volatile private var settings = Oc5Settings.cleanDefault()

    // Pre-allocated scratch buffers so real-time audio loop performs zero heap allocations
    private var subInBuf = FloatArray(1024)
    private var sub1Buf = FloatArray(1024)
    private var sub2Buf = FloatArray(1024)
    private var plus1Buf = FloatArray(1024)

    // Simple 1-pole cascade low-pass filter state for RANGE / VINTAGE sub-octave filtering
    private var lpStage1 = 0f
    private var lpStage2 = 0f

    fun updateSettings(newSettings: Oc5Settings) {
        settings = newSettings.normalized()
    }

    fun reset() {
        sub1Shifter.reset()
        sub2Shifter.reset()
        plus1Shifter.reset()
        lpStage1 = 0f
        lpStage2 = 0f
    }

    fun processBlock(input: FloatArray, output: FloatArray, count: Int, sampleRate: Int) {
        val cfg = settings
        if (!cfg.enabled) {
            for (i in 0 until count) {
                output[i] = input[i]
            }
            return
        }

        ensureScratchCapacity(count)

        val needSub1 = cfg.octMinus1Level > 0.005f
        val needSub2 = cfg.octMinus2Level > 0.005f
        val needPlus1 = cfg.mode == Oc5Mode.POLY && cfg.octPlus1Level > 0.005f

        if (!needSub1 && !needSub2 && !needPlus1) {
            val d = cfg.directLevel
            for (i in 0 until count) {
                output[i] = (input[i] * d).coerceIn(-1f, 1f)
            }
            return
        }

        if (needSub1 || needSub2) {
            val fs = sampleRate.coerceAtLeast(8000).toFloat()
            val bassScale = if (cfg.instrument == Oc5Instrument.BASS) 0.55f else 1.0f
            val cutoffHz = if (cfg.mode == Oc5Mode.VINTAGE) {
                680f * bassScale
            } else {
                // POLY RANGE knob: 0.0 (LOWEST ~115 Hz) -> 1.0 (FULL ~2400 Hz)
                (115.0 * (21.0).pow(cfg.rangeLevel.toDouble())).toFloat() * bassScale
            }.coerceIn(55f, fs * 0.42f)

            val alpha = (1.0f - exp((-2.0 * PI * cutoffHz / fs).toFloat()))
            for (i in 0 until count) {
                lpStage1 += alpha * (input[i] - lpStage1)
                lpStage2 += alpha * (lpStage1 - lpStage2)
                subInBuf[i] = if (cfg.mode == Oc5Mode.VINTAGE) {
                    tanh((lpStage2 * 1.15f).toDouble()).toFloat()
                } else {
                    lpStage2
                }
            }
        }

        if (needSub1) {
            sub1Shifter.processBlock(subInBuf, sub1Buf, count)
        }
        if (needSub2) {
            sub2Shifter.processBlock(subInBuf, sub2Buf, count)
        }
        if (needPlus1) {
            plus1Shifter.processBlock(input, plus1Buf, count)
        }

        val d = cfg.directLevel
        val m1 = cfg.octMinus1Level
        val m2 = cfg.octMinus2Level
        val p1 = if (cfg.mode == Oc5Mode.POLY) cfg.octPlus1Level else 0f

        for (i in 0 until count) {
            var sum = input[i] * d
            if (needSub1) sum += sub1Buf[i] * m1
            if (needSub2) sum += sub2Buf[i] * m2
            if (needPlus1) sum += plus1Buf[i] * p1
            output[i] = softClip(sum)
        }
    }

    private fun ensureScratchCapacity(count: Int) {
        if (subInBuf.size < count) {
            subInBuf = FloatArray(count)
            sub1Buf = FloatArray(count)
            sub2Buf = FloatArray(count)
            plus1Buf = FloatArray(count)
        }
    }

    private fun softClip(sample: Float): Float {
        return when {
            sample > 0.98f -> 0.98f + 0.02f * tanh(((sample - 0.98f) * 10f).toDouble()).toFloat()
            sample < -0.98f -> -0.98f + 0.02f * tanh(((sample + 0.98f) * 10f).toDouble()).toFloat()
            else -> sample
        }
    }
}
