package com.example

import com.example.audio.EqPreset
import com.example.audio.OctavePitchShifter
import com.example.audio.RealTimeFftAnalyzer
import com.example.audio.TenBandGraphicEq
import com.example.model.CurveInterpolator
import com.example.model.CurvePoint
import com.example.model.SpeedUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class AudioDspMathTest {

    @Test
    fun `curve interpolator evaluates linear segments and clamps endpoints`() {
        val points = listOf(
            CurvePoint("b", 50f, 1.0f),
            CurvePoint("a", 10f, 0.0f),
            CurvePoint("c", 90f, -1.0f)
        )

        assertEquals(0.0f, CurveInterpolator.evaluateOctave(points, 0f), 1e-4f)
        assertEquals(0.5f, CurveInterpolator.evaluateOctave(points, 30f), 1e-4f)
        assertEquals(0.0f, CurveInterpolator.evaluateOctave(points, 70f), 1e-4f)
        assertEquals(-1.0f, CurveInterpolator.evaluateOctave(points, 120f), 1e-4f)
    }

    @Test
    fun `unit conversion scales speeds between mph and kmh`() {
        val mphPoints = listOf(CurvePoint("p1", 50f, 1.0f))
        val kmhPoints = CurveInterpolator.convertUnit(mphPoints, SpeedUnit.MPH, SpeedUnit.KMH)
        assertEquals(80.5f, kmhPoints.first().speed, 0.2f)
        assertEquals(1.0f, kmhPoints.first().octaveShift, 1e-4f)
    }

    @Test
    fun `fft and octave shifter double frequency for +1 octave shift`() {
        val sampleRate = 48_000
        val sourceFft = RealTimeFftAnalyzer(fftSize = 4096)
        val resultantFft = RealTimeFftAnalyzer(fftSize = 4096)
        val shifter = OctavePitchShifter(windowSize = 2048)
        shifter.setTargetOctave(1.0f)
        shifter.setWetMix(1.0f)

        val blockSize = 512
        val inBuf = FloatArray(blockSize)
        val outBuf = FloatArray(blockSize)
        var phase = 0.0
        val phaseInc = 2.0 * PI * 220.0 / sampleRate

        // Run ~12000 samples (~250ms) so the octave ramp & 4096-pt FFT window settle cleanly
        repeat(24) {
            for (i in 0 until blockSize) {
                inBuf[i] = (0.7 * sin(phase)).toFloat()
                phase += phaseInc
            }
            shifter.processBlock(inBuf, outBuf, blockSize)
            sourceFft.pushSamples(inBuf, blockSize)
            resultantFft.pushSamples(outBuf, blockSize)
        }

        val srcSnap = sourceFft.computeSnapshot(sampleRate, 20f, 20_000f, peakHoldEnabled = true)
        val resSnap = resultantFft.computeSnapshot(sampleRate, 20f, 20_000f, peakHoldEnabled = true)

        assertTrue("Expected source peak near 220 Hz, got ${srcSnap.peakFreqHz}", srcSnap.peakFreqHz in 210f..230f)
        assertTrue("Expected resultant peak near 440 Hz, got ${resSnap.peakFreqHz}", resSnap.peakFreqHz in 420f..460f)
    }

    @Test
    fun `curve interpolator and pitch shifter support full -4 to +4 octave range`() {
        val points = listOf(
            CurvePoint("low", 0f, -4.5f),
            CurvePoint("high", 100f, 4.5f)
        )
        assertEquals(-4.0f, CurveInterpolator.evaluateOctave(points, 0f), 1e-4f)
        assertEquals(4.0f, CurveInterpolator.evaluateOctave(points, 100f), 1e-4f)
        assertEquals(16.0f, CurveInterpolator.octaveToRatio(4.0f), 1e-3f)
        assertEquals(0.0625f, CurveInterpolator.octaveToRatio(-4.0f), 1e-4f)

        val sampleRate = 48_000
        val resultantFft = RealTimeFftAnalyzer(fftSize = 4096)
        val shifter = OctavePitchShifter(windowSize = 2048)
        shifter.setTargetOctave(4.0f)
        shifter.reset()
        shifter.setWetMix(1.0f)

        val blockSize = 512
        val inBuf = FloatArray(blockSize)
        val outBuf = FloatArray(blockSize)
        var phase = 0.0
        val baseFreq = 93.75 // 4.0 exact cycles in 2048-sample grain window -> 1500 Hz at +4 octaves
        val phaseInc = 2.0 * PI * baseFreq / sampleRate

        repeat(24) {
            for (i in 0 until blockSize) {
                inBuf[i] = (0.7 * sin(phase)).toFloat()
                phase += phaseInc
            }
            shifter.processBlock(inBuf, outBuf, blockSize)
            resultantFft.pushSamples(outBuf, blockSize)
        }

        val resSnap = resultantFft.computeSnapshot(sampleRate, 20f, 20_000f, peakHoldEnabled = true)
        assertTrue(
            "Expected resultant peak near 1500 Hz (+4 oct from 93.75 Hz), got ${resSnap.peakFreqHz}",
            resSnap.peakFreqHz in 1470f..1530f
        )
    }

    @Test
    fun `acceleration table modifies octave when positive g levels crossed and resumes speed curve below lowest level`() {
        val speedCurve = listOf(
            CurvePoint("s1", 0f, 0.0f),
            CurvePoint("s2", 60f, 1.0f)
        )
        val accelLevels = listOf(
            com.example.model.AccelThresholdPoint("a2", 0.25f, 6.0f),
            com.example.model.AccelThresholdPoint("a1", 0.10f, 2.0f),
            com.example.model.AccelThresholdPoint("a3", 0.45f, 12.0f)
        )

        // At 30 mph, base Speed Curve octave is +0.50 oct.
        // Below lowest acceleration level (0.10 g): resumes Speed Curve (0 semitone offset -> +0.50 oct)
        assertEquals(0f, com.example.model.AccelCurveEvaluator.evaluateSemitoneOffset(accelLevels, 0.05f), 1e-4f)
        assertEquals(0.50f, com.example.model.AccelCurveEvaluator.evaluateRevisedOctave(speedCurve, accelLevels, 30f, 0.05f), 1e-4f)
        assertEquals(0.50f, com.example.model.AccelCurveEvaluator.evaluateRevisedOctave(speedCurve, accelLevels, 30f, -0.20f), 1e-4f)

        // Crosses L1 (0.10 g): +2.0 st = +1/6 oct -> 0.50 + 0.1667 = 0.6667 oct
        assertEquals(2.0f, com.example.model.AccelCurveEvaluator.evaluateSemitoneOffset(accelLevels, 0.10f), 1e-4f)
        assertEquals(0.50f + 2f / 12f, com.example.model.AccelCurveEvaluator.evaluateRevisedOctave(speedCurve, accelLevels, 30f, 0.10f), 1e-4f)

        // Between L1 (0.10 g -> 2 st) and L2 (0.25 g -> 6 st) at 0.175 g: holds L1 step (+2.0 st) until L2 is crossed
        assertEquals(2.0f, com.example.model.AccelCurveEvaluator.evaluateSemitoneOffset(accelLevels, 0.175f), 1e-4f)
        assertEquals(2.0f, com.example.model.AccelCurveEvaluator.evaluateSemitoneOffset(accelLevels, 0.249f), 1e-4f)

        // Crosses L2 (0.25 g): +6.0 st = +0.50 oct -> revised octave = 0.50 + 0.50 = +1.00 oct
        val revisedAtL2 = com.example.model.AccelCurveEvaluator.evaluateRevisedOctave(speedCurve, accelLevels, 30f, 0.25f)
        assertEquals(1.00f, revisedAtL2, 1e-4f)

        // Crosses L3 and above (0.60 g >= 0.45 g): +12.0 st = +1.00 oct -> 0.50 + 1.00 = +1.50 oct
        assertEquals(1.50f, com.example.model.AccelCurveEvaluator.evaluateRevisedOctave(speedCurve, accelLevels, 30f, 0.60f), 1e-4f)

        // Verify revised octave (+1.00 oct at L2) shifts 220 Hz audio to ~440 Hz in resultant spectrum
        val sampleRate = 48_000
        val resultantFft = RealTimeFftAnalyzer(fftSize = 4096)
        val shifter = OctavePitchShifter(windowSize = 2048)
        shifter.setTargetOctave(revisedAtL2)
        shifter.reset()
        shifter.setWetMix(1.0f)

        val blockSize = 512
        val inBuf = FloatArray(blockSize)
        val outBuf = FloatArray(blockSize)
        var phase = 0.0
        val phaseInc = 2.0 * PI * 220.0 / sampleRate
        repeat(24) {
            for (i in 0 until blockSize) {
                inBuf[i] = (0.7 * sin(phase)).toFloat()
                phase += phaseInc
            }
            shifter.processBlock(inBuf, outBuf, blockSize)
            resultantFft.pushSamples(outBuf, blockSize)
        }
        val resSnap = resultantFft.computeSnapshot(sampleRate, 20f, 20_000f, peakHoldEnabled = true)
        assertTrue("Expected resultant peak near 440 Hz for revised +1.0 oct, got ${resSnap.peakFreqHz}", resSnap.peakFreqHz in 420f..460f)
    }

    @Test
    fun `acceleration table supports more than 3 levels including negative braking and deadband`() {
        val speedCurve = listOf(
            CurvePoint("s1", 0f, 0.0f),
            CurvePoint("s2", 60f, 1.0f)
        )
        val levels = listOf(
            com.example.model.AccelThresholdPoint("a1", -0.45f, -12.0f),
            com.example.model.AccelThresholdPoint("a2", -0.25f, -5.0f),
            com.example.model.AccelThresholdPoint("a3", -0.10f, -2.0f),
            com.example.model.AccelThresholdPoint("a4", 0.10f, 2.0f),
            com.example.model.AccelThresholdPoint("a5", 0.25f, 5.0f),
            com.example.model.AccelThresholdPoint("a6", 0.45f, 12.0f)
        )
        assertTrue("Expected > 3 levels", levels.size == 6)

        // Inside deadband (-0.10 g .. +0.10 g): inactive, 0 st, resumes Speed Curve (+0.50 oct at 30 mph)
        for (idleG in listOf(-0.09f, -0.05f, 0.0f, 0.05f, 0.09f)) {
            assertTrue("Expected inactive at $idleG g", !com.example.model.AccelCurveEvaluator.isAccelBoostActive(levels, idleG))
            assertEquals(0f, com.example.model.AccelCurveEvaluator.evaluateSemitoneOffset(levels, idleG), 1e-4f)
            assertEquals(0.50f, com.example.model.AccelCurveEvaluator.evaluateRevisedOctave(speedCurve, levels, 30f, idleG), 1e-4f)
        }

        // Braking step levels (-0.10 g -> -2 st, -0.25 g -> -5 st, -0.45 g -> -12 st)
        assertTrue(com.example.model.AccelCurveEvaluator.isAccelBoostActive(levels, -0.10f))
        assertEquals(-2.0f, com.example.model.AccelCurveEvaluator.evaluateSemitoneOffset(levels, -0.10f), 1e-4f)
        assertEquals(-2.0f, com.example.model.AccelCurveEvaluator.evaluateSemitoneOffset(levels, -0.175f), 1e-4f)
        assertEquals(-5.0f, com.example.model.AccelCurveEvaluator.evaluateSemitoneOffset(levels, -0.25f), 1e-4f)
        assertEquals(-5.0f, com.example.model.AccelCurveEvaluator.evaluateSemitoneOffset(levels, -0.44f), 1e-4f)
        assertEquals(-12.0f, com.example.model.AccelCurveEvaluator.evaluateSemitoneOffset(levels, -0.45f), 1e-4f)
        assertEquals(-12.0f, com.example.model.AccelCurveEvaluator.evaluateSemitoneOffset(levels, -0.80f), 1e-4f)

        // Revised octave at -0.45 g (-12 st = -1.0 oct) from base +0.50 oct -> -0.50 oct
        assertEquals(-0.50f, com.example.model.AccelCurveEvaluator.evaluateRevisedOctave(speedCurve, levels, 30f, -0.45f), 1e-4f)

        // Positive step levels (+0.10 g -> +2 st, +0.25 g -> +5 st, +0.45 g -> +12 st)
        assertTrue(com.example.model.AccelCurveEvaluator.isAccelBoostActive(levels, 0.10f))
        assertEquals(2.0f, com.example.model.AccelCurveEvaluator.evaluateSemitoneOffset(levels, 0.10f), 1e-4f)
        assertEquals(5.0f, com.example.model.AccelCurveEvaluator.evaluateSemitoneOffset(levels, 0.35f), 1e-4f)
        assertEquals(12.0f, com.example.model.AccelCurveEvaluator.evaluateSemitoneOffset(levels, 0.60f), 1e-4f)
        assertEquals(1.50f, com.example.model.AccelCurveEvaluator.evaluateRevisedOctave(speedCurve, levels, 30f, 0.45f), 1e-4f)
    }

    @Test
    fun `acceleration table with explicit zero g threshold holds step values across zero`() {
        val steppedLevels = listOf(
            com.example.model.AccelThresholdPoint("a1", -0.40f, -12.0f),
            com.example.model.AccelThresholdPoint("a2", -0.20f, -6.0f),
            com.example.model.AccelThresholdPoint("a3", 0.00f, 0.0f),
            com.example.model.AccelThresholdPoint("a4", 0.20f, 6.0f),
            com.example.model.AccelThresholdPoint("a5", 0.40f, 12.0f)
        )

        assertEquals(0.0f, com.example.model.AccelCurveEvaluator.evaluateSemitoneOffset(steppedLevels, -0.10f), 1e-4f)
        assertEquals(0.0f, com.example.model.AccelCurveEvaluator.evaluateSemitoneOffset(steppedLevels, 0.00f), 1e-4f)
        assertEquals(0.0f, com.example.model.AccelCurveEvaluator.evaluateSemitoneOffset(steppedLevels, 0.10f), 1e-4f)
        assertTrue(!com.example.model.AccelCurveEvaluator.isAccelBoostActive(steppedLevels, -0.10f))
        assertTrue(!com.example.model.AccelCurveEvaluator.isAccelBoostActive(steppedLevels, 0.00f))
        assertTrue(com.example.model.AccelCurveEvaluator.isAccelBoostActive(steppedLevels, -0.20f))
        assertEquals(-6.0f, com.example.model.AccelCurveEvaluator.evaluateSemitoneOffset(steppedLevels, -0.20f), 1e-4f)
        assertEquals(6.0f, com.example.model.AccelCurveEvaluator.evaluateSemitoneOffset(steppedLevels, 0.25f), 1e-4f)
        assertEquals(12.0f, com.example.model.AccelCurveEvaluator.evaluateSemitoneOffset(steppedLevels, 0.40f), 1e-4f)
    }

    @Test
    fun `a weighting curve matches standard iec offsets and attenuates low frequencies on both spectrums`() {
        // Standard IEC 61672-1 A-weighting checkpoints
        assertEquals(0.0f, com.example.audio.AWeighting.offsetDb(1000f), 0.05f)
        assertEquals(-19.1f, com.example.audio.AWeighting.offsetDb(100f), 0.2f)
        assertEquals(-39.4f, com.example.audio.AWeighting.offsetDb(31.5f), 0.3f)
        assertEquals(1.27f, com.example.audio.AWeighting.offsetDb(2500f), 0.2f)

        val sampleRate = 48_000
        val sourceFlat = RealTimeFftAnalyzer(fftSize = 4096)
        val sourceAWeighted = RealTimeFftAnalyzer(fftSize = 4096)
        val resultantAWeighted = RealTimeFftAnalyzer(fftSize = 4096)
        val shifter = OctavePitchShifter(windowSize = 2048)
        shifter.setTargetOctave(3.0f) // +3 octaves: 100 Hz -> 800 Hz (much less A-weight attenuation)
        shifter.reset()
        shifter.setWetMix(1.0f)

        val blockSize = 512
        val inBuf = FloatArray(blockSize)
        val outBuf = FloatArray(blockSize)
        var phase = 0.0
        val phaseInc = 2.0 * PI * 100.0 / sampleRate

        repeat(24) {
            for (i in 0 until blockSize) {
                inBuf[i] = (0.5 * sin(phase)).toFloat()
                phase += phaseInc
            }
            shifter.processBlock(inBuf, outBuf, blockSize)
            sourceFlat.pushSamples(inBuf, blockSize)
            sourceAWeighted.pushSamples(inBuf, blockSize)
            resultantAWeighted.pushSamples(outBuf, blockSize)
        }

        val flatSnap = sourceFlat.computeSnapshot(sampleRate, 20f, 20_000f, peakHoldEnabled = false, aWeightingEnabled = false)
        val srcASnap = sourceAWeighted.computeSnapshot(sampleRate, 20f, 20_000f, peakHoldEnabled = false, aWeightingEnabled = true)
        val resASnap = resultantAWeighted.computeSnapshot(sampleRate, 20f, 20_000f, peakHoldEnabled = false, aWeightingEnabled = true)

        assertTrue(srcASnap.isAWeighted)
        assertTrue(resASnap.isAWeighted)
        assertTrue(!flatSnap.isAWeighted)

        // At 100 Hz, A-weighting attenuates source by ~19.1 dB vs flat
        val srcDropDb = flatSnap.peakLevelDb - srcASnap.peakLevelDb
        assertTrue("Expected ~19 dB drop at 100 Hz, got $srcDropDb", srcDropDb in 17.5f..20.5f)
        val rmsDropDb = flatSnap.rmsDb - srcASnap.rmsDb
        assertTrue("Expected ~19 dB RMS drop at 100 Hz, got $rmsDropDb", rmsDropDb in 17.0f..21.0f)

        // Shifted +3 octaves (~800 Hz) has only ~0.8 dB attenuation, so resultant dBA level is much higher than source dBA
        assertTrue(
            "Expected 800 Hz resultant A-weighted peak (${resASnap.peakLevelDb}) > 100 Hz source (${srcASnap.peakLevelDb})",
            resASnap.peakLevelDb > srcASnap.peakLevelDb + 12f
        )

        // When A-WT is selected, the 60Hz-5kHz span expands to 20Hz-5kHz
        assertEquals(60f, com.example.model.FrequencyRangeMode.GUITAR_60_5K.effectiveMinHz(aWeightingEnabled = false), 1e-4f)
        assertEquals(20f, com.example.model.FrequencyRangeMode.GUITAR_60_5K.effectiveMinHz(aWeightingEnabled = true), 1e-4f)
        assertEquals(5000f, com.example.model.FrequencyRangeMode.GUITAR_60_5K.effectiveMaxHz(aWeightingEnabled = true), 1e-4f)
        assertEquals("60Hz–5kHz", com.example.model.FrequencyRangeMode.GUITAR_60_5K.effectiveLabel(aWeightingEnabled = false))
        assertEquals("20Hz–5kHz", com.example.model.FrequencyRangeMode.GUITAR_60_5K.effectiveLabel(aWeightingEnabled = true))
        assertEquals("20Hz–20kHz", com.example.model.FrequencyRangeMode.FULL_20_20K.effectiveLabel(aWeightingEnabled = true))
    }

    @Test
    fun `recalculates octave from speed curve reference at all acceleration set points`() {
        val speedCurve = listOf(
            CurvePoint("s1", 0f, 0.0f),
            CurvePoint("s2", 40f, 1.0f),
            CurvePoint("s3", 80f, 2.0f)
        )
        val accelSetPoints = listOf(
            com.example.model.AccelThresholdPoint("n4", -1.20f, -24.0f),
            com.example.model.AccelThresholdPoint("n3", -0.60f, -12.0f),
            com.example.model.AccelThresholdPoint("n2", -0.30f, -6.0f),
            com.example.model.AccelThresholdPoint("n1", -0.10f, -2.0f),
            com.example.model.AccelThresholdPoint("p1", 0.10f, 2.0f),
            com.example.model.AccelThresholdPoint("p2", 0.30f, 6.0f),
            com.example.model.AccelThresholdPoint("p3", 0.60f, 12.0f),
            com.example.model.AccelThresholdPoint("p4", 1.20f, 24.0f)
        )

        // At 40 mph, base Speed Curve reference octave = +1.00 oct
        val baseOct = CurveInterpolator.evaluateOctave(speedCurve, 40f)
        assertEquals(1.0f, baseOct, 1e-4f)

        // Every single set point (all 8) must trigger active override and recalculate octave from Speed Curve
        for (pt in accelSetPoints) {
            assertTrue(
                "Expected set point ${pt.accelG}g to be active",
                com.example.model.AccelCurveEvaluator.isAccelBoostActive(accelSetPoints, pt.accelG)
            )
            assertEquals(
                pt.semitones,
                com.example.model.AccelCurveEvaluator.evaluateSemitoneOffset(accelSetPoints, pt.accelG),
                1e-4f
            )
            val expectedOct = (baseOct + pt.semitones / 12.0f)
                .coerceIn(CurveInterpolator.MIN_OCTAVE, CurveInterpolator.MAX_OCTAVE)
            assertEquals(
                expectedOct,
                com.example.model.AccelCurveEvaluator.evaluateRevisedOctave(speedCurve, accelSetPoints, 40f, pt.accelG),
                1e-4f
            )
        }

        // Between set points: discrete step hold until the next threshold is crossed
        assertEquals(1.0f + 2.0f / 12.0f, com.example.model.AccelCurveEvaluator.evaluateRevisedOctave(speedCurve, accelSetPoints, 40f, 0.29f), 1e-4f)
        assertEquals(1.0f + 6.0f / 12.0f, com.example.model.AccelCurveEvaluator.evaluateRevisedOctave(speedCurve, accelSetPoints, 40f, 0.59f), 1e-4f)
        assertEquals(1.0f - 6.0f / 12.0f, com.example.model.AccelCurveEvaluator.evaluateRevisedOctave(speedCurve, accelSetPoints, 40f, -0.59f), 1e-4f)
    }

    @Test
    fun `ten band graphic eq boosts cuts and feeds octave pitch shifter cleanly`() {
        val sampleRate = 48_000
        val blockSize = 512
        val eq = TenBandGraphicEq()

        fun measureSteadyDb(freqHz: Double, enabled: Boolean, bandIdx: Int, bandDb: Float): Float {
            eq.reset()
            val bands = MutableList(TenBandGraphicEq.BAND_COUNT) { 0f }
            bands[bandIdx] = bandDb
            eq.updateParameters(enabled = enabled, gainDb = 0f, volumeDb = 0f, bandsDb = bands)

            val inBuf = FloatArray(blockSize)
            val outBuf = FloatArray(blockSize)
            var phase = 0.0
            val inc = 2.0 * PI * freqHz / sampleRate
            var sumSq = 0.0
            var count = 0

            repeat(20) { block ->
                for (i in 0 until blockSize) {
                    inBuf[i] = (0.25 * sin(phase)).toFloat()
                    phase += inc
                }
                eq.processBlock(inBuf, outBuf, blockSize, sampleRate)
                if (block >= 8) {
                    for (i in 0 until blockSize) {
                        val s = outBuf[i].toDouble()
                        sumSq += s * s
                        count++
                    }
                }
            }
            val rms = kotlin.math.sqrt((sumSq / count).coerceAtLeast(1e-12))
            return (20.0 * kotlin.math.log10(rms)).toFloat()
        }

        // Bypass leaves signal identical to flat
        val flat1k = measureSteadyDb(1000.0, enabled = true, bandIdx = 5, bandDb = 0f)
        val bypassedBoost = measureSteadyDb(1000.0, enabled = false, bandIdx = 5, bandDb = 12f)
        assertEquals(flat1k, bypassedBoost, 0.05f)

        // +12 dB at 1 kHz (band 5) boosts ~+12 dB
        val boosted1k = measureSteadyDb(1000.0, enabled = true, bandIdx = 5, bandDb = 12f)
        assertTrue("Expected +12 dB 1kHz boost >= +10 dB, got ${boosted1k - flat1k}", (boosted1k - flat1k) in 10.5f..13.5f)

        // -12 dB at 250 Hz (band 3) cuts ~-12 dB
        val flat250 = measureSteadyDb(250.0, enabled = true, bandIdx = 3, bandDb = 0f)
        val cut250 = measureSteadyDb(250.0, enabled = true, bandIdx = 3, bandDb = -12f)
        assertTrue("Expected -12 dB 250Hz cut <= -10 dB, got ${cut250 - flat250}", (flat250 - cut250) in 10.5f..13.5f)

        // Full chain test: EQ (+12 dB at 250 Hz) -> OctavePitchShifter (+1 oct) -> FFT (~500 Hz resultant)
        eq.reset()
        eq.updateParameters(
            enabled = true,
            gainDb = 0f,
            volumeDb = 0f,
            bandsDb = List(TenBandGraphicEq.BAND_COUNT) { idx -> if (idx == 3) 12f else 0f }
        )
        val shifter = OctavePitchShifter(windowSize = 2048).apply {
            setTargetOctave(1.0f)
            reset()
            setWetMix(1.0f)
        }
        val resFft = RealTimeFftAnalyzer(fftSize = 4096)
        val inBuf = FloatArray(blockSize)
        val eqBuf = FloatArray(blockSize)
        val outBuf = FloatArray(blockSize)
        var phase = 0.0
        val inc = 2.0 * PI * 250.0 / sampleRate
        repeat(24) {
            for (i in 0 until blockSize) {
                inBuf[i] = (0.2 * sin(phase)).toFloat()
                phase += inc
            }
            eq.processBlock(inBuf, eqBuf, blockSize, sampleRate)
            shifter.processBlock(eqBuf, outBuf, blockSize)
            resFft.pushSamples(outBuf, blockSize)
        }
        val snap = resFft.computeSnapshot(sampleRate, 20f, 5000f, peakHoldEnabled = false, aWeightingEnabled = false)
        assertTrue("Expected resultant shifted peak near 500 Hz, got ${snap.peakFreqHz}", snap.peakFreqHz in 480f..520f)
        assertEquals(5, EqPreset.entries.size)
    }

    @Test
    fun `post octave ten band graphic eq independently shapes pitch shifted output`() {
        val sampleRate = 48_000
        val blockSize = 512

        fun runFullDualEqChain(post500HzDb: Float, postEnabled: Boolean): com.example.audio.SpectrumSnapshot {
            val preEq = TenBandGraphicEq().apply {
                updateParameters(
                    enabled = true,
                    gainDb = 0f,
                    volumeDb = 0f,
                    bandsDb = List(TenBandGraphicEq.BAND_COUNT) { 0f }
                )
            }
            val shifter = OctavePitchShifter(windowSize = 2048).apply {
                setTargetOctave(1.0f) // 250 Hz -> 500 Hz
                reset()
                setWetMix(1.0f)
            }
            val postEq = TenBandGraphicEq().apply {
                // Band index 4 corresponds to 500 Hz
                updateParameters(
                    enabled = postEnabled,
                    gainDb = 0f,
                    volumeDb = 0f,
                    bandsDb = List(TenBandGraphicEq.BAND_COUNT) { idx -> if (idx == 4) post500HzDb else 0f }
                )
            }
            val resFft = RealTimeFftAnalyzer(fftSize = 4096)

            val inBuf = FloatArray(blockSize)
            val preBuf = FloatArray(blockSize)
            val shiftedBuf = FloatArray(blockSize)
            val outBuf = FloatArray(blockSize)
            var phase = 0.0
            val inc = 2.0 * PI * 250.0 / sampleRate

            repeat(24) {
                for (i in 0 until blockSize) {
                    inBuf[i] = (0.2 * sin(phase)).toFloat()
                    phase += inc
                }
                preEq.processBlock(inBuf, preBuf, blockSize, sampleRate)
                shifter.processBlock(preBuf, shiftedBuf, blockSize)
                postEq.processBlock(shiftedBuf, outBuf, blockSize, sampleRate)
                resFft.pushSamples(outBuf, blockSize)
            }
            return resFft.computeSnapshot(sampleRate, 20f, 5000f, peakHoldEnabled = false, aWeightingEnabled = false)
        }

        val flatOut = runFullDualEqChain(post500HzDb = 0f, postEnabled = true)
        val bypassedOut = runFullDualEqChain(post500HzDb = -12f, postEnabled = false)
        val boostedOut = runFullDualEqChain(post500HzDb = 12f, postEnabled = true)
        val cutOut = runFullDualEqChain(post500HzDb = -12f, postEnabled = true)

        assertTrue("Expected shifted peak near 500 Hz, got ${flatOut.peakFreqHz}", flatOut.peakFreqHz in 480f..520f)
        assertEquals(flatOut.peakLevelDb, bypassedOut.peakLevelDb, 0.1f)
        assertTrue(
            "Expected post-EQ +12 dB at 500 Hz to boost peak >= +10 dB, got ${boostedOut.peakLevelDb - flatOut.peakLevelDb}",
            (boostedOut.peakLevelDb - flatOut.peakLevelDb) >= 10.0f
        )
        assertTrue(
            "Expected post-EQ -12 dB at 500 Hz to cut peak >= 10 dB, got ${flatOut.peakLevelDb - cutOut.peakLevelDb}",
            (flatOut.peakLevelDb - cutOut.peakLevelDb) >= 10.0f
        )
    }

    @Test
    fun `source fft measures pre eq output and resultant fft measures post eq output`() {
        val sampleRate = 48_000
        val blockSize = 512

        fun runTapCheck(pre250HzDb: Float, post500HzDb: Float): Pair<com.example.audio.SpectrumSnapshot, com.example.audio.SpectrumSnapshot> {
            val preEq = TenBandGraphicEq().apply {
                // Band index 3 is 250 Hz
                updateParameters(
                    enabled = true,
                    gainDb = 0f,
                    volumeDb = 0f,
                    bandsDb = List(TenBandGraphicEq.BAND_COUNT) { idx -> if (idx == 3) pre250HzDb else 0f }
                )
            }
            val sourceFft = RealTimeFftAnalyzer(fftSize = 4096)
            val shifter = OctavePitchShifter(windowSize = 2048).apply {
                setTargetOctave(1.0f) // 250 Hz -> 500 Hz
                reset()
                setWetMix(1.0f)
            }
            val postEq = TenBandGraphicEq().apply {
                // Band index 4 is 500 Hz
                updateParameters(
                    enabled = true,
                    gainDb = 0f,
                    volumeDb = 0f,
                    bandsDb = List(TenBandGraphicEq.BAND_COUNT) { idx -> if (idx == 4) post500HzDb else 0f }
                )
            }
            val resultantFft = RealTimeFftAnalyzer(fftSize = 4096)

            val inBuf = FloatArray(blockSize)
            val preBuf = FloatArray(blockSize)
            val shiftedBuf = FloatArray(blockSize)
            val outBuf = FloatArray(blockSize)
            var phase = 0.0
            val inc = 2.0 * PI * 250.0 / sampleRate

            repeat(24) {
                for (i in 0 until blockSize) {
                    inBuf[i] = (0.15 * sin(phase)).toFloat()
                    phase += inc
                }
                preEq.processBlock(inBuf, preBuf, blockSize, sampleRate)
                sourceFft.pushSamples(preBuf, blockSize)
                shifter.processBlock(preBuf, shiftedBuf, blockSize)
                postEq.processBlock(shiftedBuf, outBuf, blockSize, sampleRate)
                resultantFft.pushSamples(outBuf, blockSize)
            }
            val src = sourceFft.computeSnapshot(sampleRate, 20f, 5000f, peakHoldEnabled = false, aWeightingEnabled = false)
            val res = resultantFft.computeSnapshot(sampleRate, 20f, 5000f, peakHoldEnabled = false, aWeightingEnabled = false)
            return src to res
        }

        val (flatSrc, flatRes) = runTapCheck(pre250HzDb = 0f, post500HzDb = 0f)
        val (boostedPreSrc, boostedPreRes) = runTapCheck(pre250HzDb = 12f, post500HzDb = -12f)

        // Source FFT captures Pre-EQ output (boosted by ~12 dB at 250 Hz)
        assertTrue("Expected source peak near 250 Hz, got ${boostedPreSrc.peakFreqHz}", boostedPreSrc.peakFreqHz in 240f..260f)
        assertTrue(
            "Expected source FFT to reflect Pre-EQ +12 dB boost, got ${boostedPreSrc.peakLevelDb - flatSrc.peakLevelDb}",
            (boostedPreSrc.peakLevelDb - flatSrc.peakLevelDb) >= 10.0f
        )
        // Resultant FFT captures Post-EQ output (+12 dB Pre-EQ shifted to 500 Hz, then -12 dB Post-EQ cancels back near flatRes)
        assertTrue("Expected resultant peak near 500 Hz, got ${boostedPreRes.peakFreqHz}", boostedPreRes.peakFreqHz in 480f..520f)
        assertTrue(
            "Expected resultant FFT (+12 dB Pre-EQ & -12 dB Post-EQ) within 3 dB of flat resultant (${boostedPreRes.peakLevelDb} vs ${flatRes.peakLevelDb})",
            kotlin.math.abs(boostedPreRes.peakLevelDb - flatRes.peakLevelDb) <= 3.0f
        )
    }

    @Test
    fun `speed curve file manager saves lists recalls overwrites and deletes custom named tables`() {
        val tempDir = java.nio.file.Files.createTempDirectory("speed_curve_test").toFile()
        try {
            val manager = com.example.data.SpeedCurveFileManager(tempDir)
            val canyonPoints = listOf(
                CurvePoint("c1", 0f, 0.0f),
                CurvePoint("c2", 30f, -1.0f),
                CurvePoint("c3", 65f, 2.5f)
            )
            val trackPoints = listOf(
                CurvePoint("t1", 0f, 0.0f),
                CurvePoint("t2", 120f, 4.0f)
            )

            // Save As custom names
            val savedCanyon = manager.saveCurveFile("Canyon Run #1", canyonPoints, SpeedUnit.MPH, nowMs = 1000L)
            assertEquals("Canyon Run #1", savedCanyon.fileName)
            manager.saveCurveFile("Track Day +4", trackPoints, SpeedUnit.KMH, nowMs = 2000L)

            // List returns sorted in rising numeric / alphabetical order
            val listed = manager.listCurveFiles()
            assertEquals(2, listed.size)
            assertEquals("Canyon Run #1", listed[0].fileName)
            assertEquals("Track Day +4", listed[1].fileName)

            // Open recalls exact table values & unit
            val recalled = manager.loadCurveFile("Canyon Run #1")!!
            assertEquals(SpeedUnit.MPH, recalled.speedUnit)
            assertEquals(3, recalled.points.size)
            assertEquals(-1.0f, recalled.points[1].octaveShift, 1e-4f)
            assertTrue(
                com.example.data.SpeedCurveFileManager.pointsMatch(
                    recalled.points,
                    recalled.speedUnit,
                    canyonPoints,
                    SpeedUnit.MPH
                )
            )

            // Overwrite Save
            val updatedCanyon = canyonPoints + CurvePoint("c4", 90f, 3.5f)
            manager.saveCurveFile("Canyon Run #1", updatedCanyon, SpeedUnit.MPH, nowMs = 3000L)
            val recalledAfterOverwrite = manager.loadCurveFile("Canyon Run #1")!!
            assertEquals(4, recalledAfterOverwrite.points.size)
            assertEquals(3.5f, recalledAfterOverwrite.points[3].octaveShift, 1e-4f)

            // New blank table resets to 2 flat 0-octave points
            val blank = CurveInterpolator.newBlankPoints(SpeedUnit.MPH)
            assertEquals(2, blank.size)
            assertEquals(0f, blank[0].octaveShift, 1e-4f)
            assertEquals(0f, blank[1].octaveShift, 1e-4f)

            // Delete removes saved file cleanly
            assertTrue(manager.deleteCurveFile("Canyon Run #1"))
            assertEquals(1, manager.listCurveFiles().size)
            assertEquals(null, manager.loadCurveFile("Canyon Run #1"))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `open file list sorts saved mapping tables in rising numeric and alphabetical order`() {
        val tempDir = java.nio.file.Files.createTempDirectory("speed_curve_sort_test").toFile()
        try {
            val manager = com.example.data.SpeedCurveFileManager(tempDir)
            val samplePts = CurveInterpolator.newBlankPoints(SpeedUnit.MPH)

            val insertOrder = listOf(
                "10 Tenth",
                "Track 10",
                "alpine",
                "2 Second",
                "Track 2",
                "1 First",
                "Canyon",
                "Track 1"
            )
            insertOrder.forEachIndexed { idx, name ->
                manager.saveCurveFile(name, samplePts, SpeedUnit.MPH, nowMs = (1000L + idx * 100L))
            }

            val actualOrder = manager.listCurveFiles().map { it.fileName }
            val expectedOrder = listOf(
                "1 First",
                "2 Second",
                "10 Tenth",
                "alpine",
                "Canyon",
                "Track 1",
                "Track 2",
                "Track 10"
            )
            assertEquals(expectedOrder, actualOrder)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `accel curve file manager saves lists recalls overwrites and deletes custom named trim tables`() {
        val tempDir = java.nio.file.Files.createTempDirectory("accel_curve_test").toFile()
        try {
            val manager = com.example.data.AccelCurveFileManager(tempDir)
            val launchLevels = listOf(
                com.example.model.AccelThresholdPoint("l1", -0.35f, -7.0f),
                com.example.model.AccelThresholdPoint("l2", 0.15f, 4.0f),
                com.example.model.AccelThresholdPoint("l3", 0.40f, 12.0f)
            )
            val driftLevels = listOf(
                com.example.model.AccelThresholdPoint("d1", -0.20f, -5.0f),
                com.example.model.AccelThresholdPoint("d2", 0.25f, 7.0f)
            )

            // Save As custom names
            val savedLaunch = manager.saveAccelFile("Launch +g #1", launchLevels, nowMs = 1000L)
            assertEquals("Launch +g #1", savedLaunch.fileName)
            manager.saveAccelFile("Street Brake", driftLevels, nowMs = 2000L)

            // Open recalls exact acceleration trim rows
            val recalled = manager.loadAccelFile("Launch +g #1")!!
            assertEquals(3, recalled.levels.size)
            assertEquals(-7.0f, recalled.levels[0].semitones, 1e-4f)
            assertTrue(com.example.data.AccelCurveFileManager.levelsMatch(recalled.levels, launchLevels))

            // Overwrite Save
            val updatedLaunch = launchLevels + com.example.model.AccelThresholdPoint("l4", 0.65f, 24.0f)
            manager.saveAccelFile("Launch +g #1", updatedLaunch, nowMs = 3000L)
            val recalledAfterOverwrite = manager.loadAccelFile("Launch +g #1")!!
            assertEquals(4, recalledAfterOverwrite.levels.size)
            assertEquals(24.0f, recalledAfterOverwrite.levels[3].semitones, 1e-4f)

            // New blank trim table resets to 2 flat 0-semitone threshold levels
            val blank = com.example.model.AccelCurveEvaluator.newBlankLevels()
            assertEquals(2, blank.size)
            assertEquals(0f, blank[0].semitones, 1e-4f)
            assertEquals(0f, blank[1].semitones, 1e-4f)

            // Delete removes saved trim file cleanly
            assertTrue(manager.deleteAccelFile("Launch +g #1"))
            assertEquals(1, manager.listAccelFiles().size)
            assertEquals(null, manager.loadAccelFile("Launch +g #1"))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `open accel trim file list sorts saved tables in rising numeric and alphabetical order`() {
        val tempDir = java.nio.file.Files.createTempDirectory("accel_curve_sort_test").toFile()
        try {
            val manager = com.example.data.AccelCurveFileManager(tempDir)
            val sampleLevels = com.example.model.AccelCurveEvaluator.newBlankLevels()

            val insertOrder = listOf(
                "10 Tenth",
                "Trim 10",
                "braking",
                "2 Second",
                "Trim 2",
                "1 First",
                "Boost",
                "Trim 1"
            )
            insertOrder.forEachIndexed { idx, name ->
                manager.saveAccelFile(name, sampleLevels, nowMs = (1000L + idx * 100L))
            }

            val actualOrder = manager.listAccelFiles().map { it.fileName }
            val expectedOrder = listOf(
                "1 First",
                "2 Second",
                "10 Tenth",
                "Boost",
                "braking",
                "Trim 1",
                "Trim 2",
                "Trim 10"
            )
            assertEquals(expectedOrder, actualOrder)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `eq pair file manager saves recalls overwrites deletes Pre and Post EQ together`() {
        val tempDir = java.nio.file.Files.createTempDirectory("eq_pair_test").toFile()
        try {
            val manager = com.example.data.EqPairFileManager(tempDir)
            val preEq = com.example.model.EqStageSettings(
                enabled = true,
                gainDb = 2.5f,
                volumeDb = -1.0f,
                bandsDb = listOf(-6f, -3f, 0f, 3f, 5f, 4f, 2f, 0f, -2f, -4f)
            )
            val postEq = com.example.model.EqStageSettings(
                enabled = false,
                gainDb = -1.5f,
                volumeDb = 3.0f,
                bandsDb = listOf(4f, 2f, 0f, -2f, -5f, -3f, 1f, 3f, 4f, 2f)
            )

            // Save As custom pair name
            val saved = manager.saveEqPairFile("Track Tight #1", preEq, postEq, nowMs = 1000L)
            assertEquals("Track Tight #1", saved.fileName)

            // Open recalls BOTH Pre-EQ and Post-EQ cleanly
            val recalled = manager.loadEqPairFile("Track Tight #1")!!
            assertEquals(true, recalled.preEq.enabled)
            assertEquals(2.5f, recalled.preEq.gainDb, 1e-3f)
            assertEquals(-1.0f, recalled.preEq.volumeDb, 1e-3f)
            assertEquals(5.0f, recalled.preEq.bandsDb[4], 1e-3f)
            assertEquals(false, recalled.postEq.enabled)
            assertEquals(-1.5f, recalled.postEq.gainDb, 1e-3f)
            assertEquals(3.0f, recalled.postEq.volumeDb, 1e-3f)
            assertEquals(-5.0f, recalled.postEq.bandsDb[4], 1e-3f)
            assertTrue(com.example.data.EqPairFileManager.pairsMatch(recalled.preEq, recalled.postEq, preEq, postEq))

            // Overwrite Save updates paired values
            val updatedPost = postEq.copy(enabled = true, volumeDb = 6.0f)
            manager.saveEqPairFile("Track Tight #1", preEq, updatedPost, nowMs = 2000L)
            val afterOverwrite = manager.loadEqPairFile("Track Tight #1")!!
            assertEquals(true, afterOverwrite.postEq.enabled)
            assertEquals(6.0f, afterOverwrite.postEq.volumeDb, 1e-3f)

            // Flat reset for New blank pair
            val flat = com.example.model.EqStageSettings.flat()
            assertTrue(flat.enabled)
            assertEquals(0f, flat.gainDb, 1e-4f)
            assertEquals(0f, flat.volumeDb, 1e-4f)
            assertTrue(flat.bandsDb.all { it == 0f })

            // Delete removes saved file cleanly
            assertTrue(manager.deleteEqPairFile("Track Tight #1"))
            assertEquals(0, manager.listEqPairFiles().size)
            assertEquals(null, manager.loadEqPairFile("Track Tight #1"))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `open eq pair file list sorts saved files in rising numeric and alphabetical order`() {
        val tempDir = java.nio.file.Files.createTempDirectory("eq_pair_sort_test").toFile()
        try {
            val manager = com.example.data.EqPairFileManager(tempDir)
            val flat = com.example.model.EqStageSettings.flat()

            val insertOrder = listOf(
                "10 Tenth",
                "EQ 10",
                "ambient",
                "2 Second",
                "EQ 2",
                "1 First",
                "Crunch",
                "EQ 1"
            )
            insertOrder.forEachIndexed { idx, name ->
                manager.saveEqPairFile(name, flat, flat, nowMs = (1000L + idx * 100L))
            }

            val actualOrder = manager.listEqPairFiles().map { it.fileName }
            val expectedOrder = listOf(
                "1 First",
                "2 Second",
                "10 Tenth",
                "ambient",
                "Crunch",
                "EQ 1",
                "EQ 2",
                "EQ 10"
            )
            assertEquals(expectedOrder, actualOrder)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `boss oc5 processor handles bypass, poly +1, -1 octave, and vintage +1 mute`() {
        val sampleRate = 48_000
        val blockSize = 512

        // 1. Bypass passes signal cleanly without modification
        val bypassProc = com.example.audio.BossOc5OctaveProcessor(windowSize = 2048)
        bypassProc.updateSettings(
            com.example.model.Oc5Settings(
                enabled = false,
                octPlus1Level = 1.0f,
                octMinus1Level = 1.0f,
                directLevel = 0.0f
            )
        )
        val inBuf = FloatArray(blockSize) { i -> (0.5 * sin(2.0 * PI * 330.0 * i / sampleRate)).toFloat() }
        val outBuf = FloatArray(blockSize)
        bypassProc.processBlock(inBuf, outBuf, blockSize, sampleRate)
        for (i in 0 until blockSize) {
            assertEquals(inBuf[i], outBuf[i], 1e-6f)
        }

        // 2. POLY mode +1 OCT shifts 220 Hz to ~440 Hz peak
        val polyPlus1Proc = com.example.audio.BossOc5OctaveProcessor(windowSize = 2048)
        polyPlus1Proc.updateSettings(
            com.example.model.Oc5Settings(
                enabled = true,
                mode = com.example.model.Oc5Mode.POLY,
                instrument = com.example.model.Oc5Instrument.GUITAR,
                directLevel = 0.0f,
                octPlus1Level = 1.0f,
                octMinus1Level = 0.0f,
                octMinus2Level = 0.0f,
                rangeLevel = 1.0f
            )
        )
        val plus1Fft = RealTimeFftAnalyzer(fftSize = 4096)
        var phase = 0.0
        val phaseInc220 = 2.0 * PI * 220.0 / sampleRate
        repeat(24) {
            for (i in 0 until blockSize) {
                inBuf[i] = (0.7 * sin(phase)).toFloat()
                phase += phaseInc220
            }
            polyPlus1Proc.processBlock(inBuf, outBuf, blockSize, sampleRate)
            plus1Fft.pushSamples(outBuf, blockSize)
        }
        val plus1Snap = plus1Fft.computeSnapshot(sampleRate, 20f, 20_000f, peakHoldEnabled = true)
        assertTrue(
            "Expected POLY +1 OCT peak near 440 Hz, got ${plus1Snap.peakFreqHz}",
            plus1Snap.peakFreqHz in 400f..485f
        )

        // 3. POLY mode -1 OCT shifts 440 Hz to ~220 Hz peak with RANGE at FULL
        val sub1Proc = com.example.audio.BossOc5OctaveProcessor(windowSize = 2048)
        sub1Proc.updateSettings(
            com.example.model.Oc5Settings(
                enabled = true,
                mode = com.example.model.Oc5Mode.POLY,
                instrument = com.example.model.Oc5Instrument.GUITAR,
                directLevel = 0.0f,
                octPlus1Level = 0.0f,
                octMinus1Level = 1.0f,
                octMinus2Level = 0.0f,
                rangeLevel = 1.0f
            )
        )
        val sub1Fft = RealTimeFftAnalyzer(fftSize = 4096)
        phase = 0.0
        val phaseInc440 = 2.0 * PI * 440.0 / sampleRate
        repeat(24) {
            for (i in 0 until blockSize) {
                inBuf[i] = (0.7 * sin(phase)).toFloat()
                phase += phaseInc440
            }
            sub1Proc.processBlock(inBuf, outBuf, blockSize, sampleRate)
            sub1Fft.pushSamples(outBuf, blockSize)
        }
        val sub1Snap = sub1Fft.computeSnapshot(sampleRate, 20f, 20_000f, peakHoldEnabled = true)
        assertTrue(
            "Expected -1 OCT peak near 220 Hz, got ${sub1Snap.peakFreqHz}",
            sub1Snap.peakFreqHz in 190f..250f
        )

        // 4. VINTAGE mode mutes +1 OCT while keeping -1 OCT active
        val vintageMuteProc = com.example.audio.BossOc5OctaveProcessor(windowSize = 2048)
        vintageMuteProc.updateSettings(
            com.example.model.Oc5Settings(
                enabled = true,
                mode = com.example.model.Oc5Mode.VINTAGE,
                instrument = com.example.model.Oc5Instrument.GUITAR,
                directLevel = 0.0f,
                octPlus1Level = 1.0f,
                octMinus1Level = 0.0f,
                octMinus2Level = 0.0f
            )
        )
        vintageMuteProc.processBlock(inBuf, outBuf, blockSize, sampleRate)
        for (i in 0 until blockSize) {
            assertEquals(0.0f, outBuf[i], 1e-6f)
        }

        val vintageSubProc = com.example.audio.BossOc5OctaveProcessor(windowSize = 2048)
        vintageSubProc.updateSettings(
            com.example.model.Oc5Settings(
                enabled = true,
                mode = com.example.model.Oc5Mode.VINTAGE,
                instrument = com.example.model.Oc5Instrument.GUITAR,
                directLevel = 0.0f,
                octPlus1Level = 1.0f,
                octMinus1Level = 1.0f,
                octMinus2Level = 0.0f
            )
        )
        val vintageSubFft = RealTimeFftAnalyzer(fftSize = 4096)
        phase = 0.0
        repeat(24) {
            for (i in 0 until blockSize) {
                inBuf[i] = (0.7 * sin(phase)).toFloat()
                phase += phaseInc440
            }
            vintageSubProc.processBlock(inBuf, outBuf, blockSize, sampleRate)
            vintageSubFft.pushSamples(outBuf, blockSize)
        }
        val vintageSubSnap = vintageSubFft.computeSnapshot(sampleRate, 20f, 20_000f, peakHoldEnabled = true)
        assertTrue(
            "Expected VINTAGE -1 OCT peak near 220 Hz, got ${vintageSubSnap.peakFreqHz}",
            vintageSubSnap.peakFreqHz in 190f..250f
        )
    }

    @Test
    fun `oc5 file manager saves, overwrites, resets, deletes, and recalls settings`() {
        val tempDir = java.nio.file.Files.createTempDirectory("oc5_file_test").toFile()
        try {
            val manager = com.example.data.Oc5FileManager(tempDir)
            val customSettings = com.example.model.Oc5Settings(
                enabled = true,
                mode = com.example.model.Oc5Mode.VINTAGE,
                instrument = com.example.model.Oc5Instrument.BASS,
                directLevel = 0.65f,
                octPlus1Level = 0.25f,
                octMinus1Level = 0.85f,
                octMinus2Level = 0.40f,
                rangeLevel = 0.30f
            )

            val saved = manager.saveOc5File("Bass Sub Riff", customSettings, nowMs = 1000L)
            assertEquals("Bass Sub Riff", saved.fileName)

            val recalled = manager.loadOc5File("Bass Sub Riff")!!
            assertEquals(true, recalled.settings.enabled)
            assertEquals(com.example.model.Oc5Mode.VINTAGE, recalled.settings.mode)
            assertEquals(com.example.model.Oc5Instrument.BASS, recalled.settings.instrument)
            assertEquals(0.65f, recalled.settings.directLevel, 1e-3f)
            assertEquals(0.25f, recalled.settings.octPlus1Level, 1e-3f)
            assertEquals(0.85f, recalled.settings.octMinus1Level, 1e-3f)
            assertEquals(0.40f, recalled.settings.octMinus2Level, 1e-3f)
            assertEquals(0.30f, recalled.settings.rangeLevel, 1e-3f)
            assertTrue(com.example.data.Oc5FileManager.settingsMatch(recalled.settings, customSettings))

            // Overwrite Save updates preset file
            val updated = customSettings.copy(mode = com.example.model.Oc5Mode.POLY, octPlus1Level = 0.90f)
            manager.saveOc5File("Bass Sub Riff", updated, nowMs = 2000L)
            val afterOverwrite = manager.loadOc5File("Bass Sub Riff")!!
            assertEquals(com.example.model.Oc5Mode.POLY, afterOverwrite.settings.mode)
            assertEquals(0.90f, afterOverwrite.settings.octPlus1Level, 1e-3f)

            // Clean default resets for New
            val clean = com.example.model.Oc5Settings.cleanDefault()
            assertTrue(clean.enabled)
            assertEquals(com.example.model.Oc5Mode.POLY, clean.mode)
            assertEquals(com.example.model.Oc5Instrument.GUITAR, clean.instrument)
            assertEquals(1.0f, clean.directLevel, 1e-4f)
            assertEquals(0.0f, clean.octPlus1Level, 1e-4f)
            assertEquals(0.0f, clean.octMinus1Level, 1e-4f)
            assertEquals(0.0f, clean.octMinus2Level, 1e-4f)
            assertEquals(0.50f, clean.rangeLevel, 1e-4f)

            // Delete removes saved file cleanly
            assertTrue(manager.deleteOc5File("Bass Sub Riff"))
            assertEquals(0, manager.listOc5Files().size)
            assertEquals(null, manager.loadOc5File("Bass Sub Riff"))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `open oc5 file list sorts saved files in rising numeric and alphabetical order`() {
        val tempDir = java.nio.file.Files.createTempDirectory("oc5_sort_test").toFile()
        try {
            val manager = com.example.data.Oc5FileManager(tempDir)
            val defaultSettings = com.example.model.Oc5Settings.cleanDefault()

            val insertOrder = listOf(
                "10 Tenth",
                "OC5 10",
                "ambient",
                "2 Second",
                "OC5 2",
                "1 First",
                "Crunch",
                "OC5 1"
            )
            insertOrder.forEachIndexed { idx, name ->
                manager.saveOc5File(name, defaultSettings, nowMs = (1000L + idx * 100L))
            }

            val actualOrder = manager.listOc5Files().map { it.fileName }
            val expectedOrder = listOf(
                "1 First",
                "2 Second",
                "10 Tenth",
                "ambient",
                "Crunch",
                "OC5 1",
                "OC5 2",
                "OC5 10"
            )
            assertEquals(expectedOrder, actualOrder)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `z-axis volume percent interpolates linearly between speed breakpoints and converts to gain`() {
        val points = listOf(
            CurvePoint("z1", 10f, 0.0f, 20.0f),
            CurvePoint("z2", 50f, 1.0f, 80.0f),
            CurvePoint("z3", 90f, 2.0f, 40.0f)
        )

        // Clamps below first and above last speed
        assertEquals(20.0f, CurveInterpolator.evaluateVolumePercent(points, 0f), 1e-4f)
        assertEquals(20.0f, CurveInterpolator.evaluateVolumePercent(points, 10f), 1e-4f)
        // Midpoint between 10 (20%) and 50 (80%) -> 50%
        assertEquals(50.0f, CurveInterpolator.evaluateVolumePercent(points, 30f), 1e-4f)
        // Midpoint between 50 (80%) and 90 (40%) -> 60%
        assertEquals(60.0f, CurveInterpolator.evaluateVolumePercent(points, 70f), 1e-4f)
        assertEquals(40.0f, CurveInterpolator.evaluateVolumePercent(points, 120f), 1e-4f)

        // Gain mapping (0%..100% -> 0.0f..1.0f)
        assertEquals(0.0f, CurveInterpolator.volumePercentToGain(-15f), 1e-4f)
        assertEquals(0.5f, CurveInterpolator.volumePercentToGain(50f), 1e-4f)
        assertEquals(1.0f, CurveInterpolator.volumePercentToGain(125f), 1e-4f)

        // Unit conversion preserves Z-axis volumePercent
        val converted = CurveInterpolator.convertUnit(points, SpeedUnit.MPH, SpeedUnit.KMH)
        assertEquals(20.0f, converted[0].volumePercent, 1e-4f)
        assertEquals(80.0f, converted[1].volumePercent, 1e-4f)
        assertEquals(40.0f, converted[2].volumePercent, 1e-4f)
    }

    @Test
    fun `speed curve file manager saves recalls overwrites detects edits and supports legacy files for Z-axis`() {
        val tempDir = java.nio.file.Files.createTempDirectory("speed_curve_z_test").toFile()
        try {
            val manager = com.example.data.SpeedCurveFileManager(tempDir)
            val pointsWithZ = listOf(
                CurvePoint("p1", 0f, 0.0f, 15.0f),
                CurvePoint("p2", 35f, 0.5f, 65.0f),
                CurvePoint("p3", 80f, 1.5f, 100.0f)
            )

            // Save As & Open preserves Z-axis volumePercent
            manager.saveCurveFile("Highway Fade", pointsWithZ, SpeedUnit.MPH, nowMs = 1000L)
            val recalled = manager.loadCurveFile("Highway Fade")!!
            assertEquals(3, recalled.points.size)
            assertEquals(15.0f, recalled.points[0].volumePercent, 1e-2f)
            assertEquals(65.0f, recalled.points[1].volumePercent, 1e-2f)
            assertEquals(100.0f, recalled.points[2].volumePercent, 1e-2f)
            assertTrue(
                com.example.data.SpeedCurveFileManager.pointsMatch(
                    recalled.points,
                    recalled.speedUnit,
                    pointsWithZ,
                    SpeedUnit.MPH
                )
            )

            // pointsMatch detects Z-axis-only changes
            val modifiedZOnly = pointsWithZ.mapIndexed { idx, pt ->
                if (idx == 1) pt.copy(volumePercent = 42.0f) else pt
            }
            assertTrue(
                !com.example.data.SpeedCurveFileManager.pointsMatch(
                    recalled.points,
                    recalled.speedUnit,
                    modifiedZOnly,
                    SpeedUnit.MPH
                )
            )

            // Save overwrites Z-axis values
            manager.saveCurveFile("Highway Fade", modifiedZOnly, SpeedUnit.MPH, nowMs = 2000L)
            val afterSave = manager.loadCurveFile("Highway Fade")!!
            assertEquals(42.0f, afterSave.points[1].volumePercent, 1e-2f)

            // New blank table resets Z-axis to 100%
            val blank = CurveInterpolator.newBlankPoints(SpeedUnit.MPH)
            assertEquals(100.0f, blank[0].volumePercent, 1e-4f)
            assertEquals(100.0f, blank[1].volumePercent, 1e-4f)

            // Legacy 3-column .odcurve file loads cleanly with default 100% Z-axis
            val legacyFile = java.io.File(tempDir, "Legacy+Curve.odcurve")
            legacyFile.writeText(
                """
                ODCURVE_V1
                name=Legacy Curve
                unit=MPH
                updatedAtMs=500
                points=a,0.0,0.0;b,60.0,1.0
                """.trimIndent(),
                Charsets.UTF_8
            )
            val legacyLoaded = manager.loadCurveFile("Legacy Curve")!!
            assertEquals(2, legacyLoaded.points.size)
            assertEquals(100.0f, legacyLoaded.points[0].volumePercent, 1e-4f)
            assertEquals(100.0f, legacyLoaded.points[1].volumePercent, 1e-4f)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}

