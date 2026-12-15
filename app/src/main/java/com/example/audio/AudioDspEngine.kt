package com.example.audio

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.os.Build
import android.os.Process
import androidx.compose.runtime.Immutable
import com.example.model.CurveInterpolator
import com.example.model.FrequencyRangeMode
import com.example.model.Oc5Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.max
import kotlin.math.roundToInt

@Immutable
data class DspEngineState(
    val isRunning: Boolean = false,
    val sampleRateHz: Int = 48_000,
    val sourceSpectrum: SpectrumSnapshot = SpectrumSnapshot.empty(),
    val resultantSpectrum: SpectrumSnapshot = SpectrumSnapshot.empty(),
    val isClipping: Boolean = false,
    val errorMessage: String? = null
)

/**
 * Full-duplex real-time audio engine:
 * Captures PCM audio from the Fender Mustang Micro Plus (via USB-C AudioRecord preferred device),
 * processes Pre-EQ M108S #1 and computes the Source FFT spectrum entering OctavePitchShifter,
 * applies the speed/accel-modulated OctavePitchShifter and Post-EQ M108S #2,
 * computes the Resultant FFT spectrum entering Audio Out, and optionally streams audio to AudioTrack output.
 */
class AudioDspEngine(
    private val deviceMonitor: UsbAudioDeviceMonitor
) {
    private val _state = MutableStateFlow(DspEngineState())
    val state: StateFlow<DspEngineState> = _state.asStateFlow()

    private val preGraphicEq = TenBandGraphicEq()
    private val pitchShifter = OctavePitchShifter(windowSize = 2048)
    private val oc5Processor = BossOc5OctaveProcessor(windowSize = 2048)
    private val postGraphicEq = TenBandGraphicEq()
    private val sourceFft = RealTimeFftAnalyzer(fftSize = 4096)
    private val resultantFft = RealTimeFftAnalyzer(fftSize = 4096)

    @Volatile private var running = false
    private var workerThread: Thread? = null

    @Volatile private var targetOctaveShift = 0f
    @Volatile private var wetMix = 1.0f
    @Volatile private var inputGain = 1.0f
    @Volatile private var targetOutputVolumeGain = 1.0f
    private var smoothedOutputVolumeGain = 1.0f
    @Volatile private var monitorOutputEnabled = true
    @Volatile private var peakHoldEnabled = true
    @Volatile private var aWeightingEnabled = false
    @Volatile private var freqRange = FrequencyRangeMode.FULL_20_20K
    @Volatile private var pendingPeakReset = false
    @Volatile private var preferredInputId: Int? = null
    @Volatile private var preferredOutputId: Int? = null
    @Volatile private var routingDirty = false

    fun setTargetOctaveShift(octave: Float) {
        targetOctaveShift = octave.coerceIn(-4.0f, 4.0f)
        pitchShifter.setTargetOctave(targetOctaveShift)
    }

    fun setWetMix(mix: Float) {
        wetMix = mix.coerceIn(0f, 1f)
        pitchShifter.setWetMix(wetMix)
    }

    fun setInputGain(gain: Float) {
        inputGain = gain.coerceIn(0.25f, 3.0f)
    }

    fun setOutputVolumePercent(volumePercent: Float) {
        targetOutputVolumeGain = CurveInterpolator.volumePercentToGain(volumePercent)
    }

    fun setMonitorOutputEnabled(enabled: Boolean) {
        monitorOutputEnabled = enabled
    }

    fun setAnalyzerOptions(range: FrequencyRangeMode, peakHold: Boolean, aWeighting: Boolean) {
        freqRange = range
        peakHoldEnabled = peakHold
        aWeightingEnabled = aWeighting
    }

    fun setGraphicEq(enabled: Boolean, gainDb: Float, volumeDb: Float, bandsDb: List<Float>) {
        preGraphicEq.updateParameters(enabled, gainDb, volumeDb, bandsDb)
    }

    fun setPostGraphicEq(enabled: Boolean, gainDb: Float, volumeDb: Float, bandsDb: List<Float>) {
        postGraphicEq.updateParameters(enabled, gainDb, volumeDb, bandsDb)
    }

    fun setOc5Settings(settings: Oc5Settings) {
        oc5Processor.updateSettings(settings)
    }

    fun updatePreferredDevices(inputId: Int?, outputId: Int?) {
        if (preferredInputId != inputId || preferredOutputId != outputId) {
            preferredInputId = inputId
            preferredOutputId = outputId
            routingDirty = true
        }
    }

    fun resetPeaks() {
        pendingPeakReset = true
    }

    @SuppressLint("MissingPermission")
    fun start() {
        if (running) return
        running = true
        _state.value = _state.value.copy(isRunning = true, errorMessage = null)

        workerThread = Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
            runAudioLoop()
        }, "OctaveDrive-DSP").apply { start() }
    }

    fun stop() {
        running = false
        workerThread?.join(600)
        workerThread = null
        sourceFft.resetAll()
        resultantFft.resetAll()
        preGraphicEq.reset()
        postGraphicEq.reset()
        pitchShifter.reset()
        oc5Processor.reset()
        _state.value = DspEngineState(isRunning = false)
    }

    @SuppressLint("MissingPermission")
    private fun runAudioLoop() {
        val inputDevice = deviceMonitor.findInputDeviceInfo(preferredInputId)
        val candidateRates = buildList {
            inputDevice?.sampleRates?.sortedDescending()?.forEach { add(it) }
            add(48_000)
            add(44_100)
        }.distinct()

        var audioRecord: AudioRecord? = null
        var activeSampleRate = 48_000
        var minRecBytes = 0

        val audioSource = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            MediaRecorder.AudioSource.UNPROCESSED
        } else {
            MediaRecorder.AudioSource.MIC
        }

        for (rate in candidateRates) {
            val minBuf = AudioRecord.getMinBufferSize(
                rate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf <= 0) continue

            val rec = tryCreateAudioRecord(audioSource, rate, minBuf * 2)
                ?: tryCreateAudioRecord(MediaRecorder.AudioSource.MIC, rate, minBuf * 2)
            if (rec != null) {
                audioRecord = rec
                activeSampleRate = rate
                minRecBytes = minBuf
                break
            }
        }

        if (audioRecord == null) {
            running = false
            _state.value = _state.value.copy(
                isRunning = false,
                errorMessage = "Unable to open audio input. Check microphone permission and USB-C connection."
            )
            return
        }

        applyPreferredInput(audioRecord, inputDevice)

        val outputDevice = deviceMonitor.findOutputDeviceInfo(preferredOutputId)
        val audioTrack = createLowLatencyAudioTrack(activeSampleRate, outputDevice)
        routingDirty = false

        val blockFrames = 512
        val shortIn = ShortArray(blockFrames)
        val floatIn = FloatArray(blockFrames)
        val floatPreEq = FloatArray(blockFrames)
        val floatShifted = FloatArray(blockFrames)
        val floatOc5 = FloatArray(blockFrames)
        val floatOut = FloatArray(blockFrames)
        val shortOut = ShortArray(blockFrames)

        try {
            audioRecord.startRecording()
            audioTrack?.play()
            smoothedOutputVolumeGain = targetOutputVolumeGain

            var lastUiPushMs = 0L

            while (running) {
                if (routingDirty) {
                    routingDirty = false
                    applyPreferredInput(audioRecord, deviceMonitor.findInputDeviceInfo(preferredInputId))
                    applyPreferredOutput(audioTrack, deviceMonitor.findOutputDeviceInfo(preferredOutputId))
                }

                if (pendingPeakReset) {
                    pendingPeakReset = false
                    sourceFft.resetPeaks()
                    resultantFft.resetPeaks()
                }

                val readCount = audioRecord.read(shortIn, 0, blockFrames, AudioRecord.READ_BLOCKING)
                if (readCount <= 0) {
                    if (readCount == AudioRecord.ERROR_INVALID_OPERATION || readCount == AudioRecord.ERROR_DEAD_OBJECT) {
                        _state.value = _state.value.copy(
                            errorMessage = "USB-C audio stream interrupted. Reconnect device."
                        )
                        break
                    }
                    continue
                }

                var clipping = false
                val gain = inputGain
                for (i in 0 until readCount) {
                    val norm = (shortIn[i] / 32768.0f) * gain
                    if (norm > 0.99f || norm < -0.99f) clipping = true
                    floatIn[i] = norm.coerceIn(-1f, 1f)
                }

                // Stage 1: MXR M108S-style Pre-Octave 10-band graphic EQ
                preGraphicEq.processBlock(floatIn, floatPreEq, readCount, activeSampleRate)

                // Feed Source Audio FFT from Pre-EQ output (exact signal entering OctaveDrive)
                sourceFft.pushSamples(floatPreEq, readCount)

                // Stage 2: Speed/Accel modulated OctavePitchShifter
                pitchShifter.setTargetOctave(targetOctaveShift)
                pitchShifter.setWetMix(wetMix)
                pitchShifter.processBlock(floatPreEq, floatShifted, readCount)

                // Stage 3: Boss OC-5 Octave Pedal between OctaveDrive Engine and Post-EQ
                oc5Processor.processBlock(floatShifted, floatOc5, readCount, activeSampleRate)

                // Stage 4: MXR M108S-style Post-Octave 10-band graphic EQ before Audio Output
                postGraphicEq.processBlock(floatOc5, floatOut, readCount, activeSampleRate)

                // Stage 5: Speed Curve Z-axis volume (0%..100%) sent to Audio Out
                val targetVol = targetOutputVolumeGain
                for (i in 0 until readCount) {
                    val diff = targetVol - smoothedOutputVolumeGain
                    if (kotlin.math.abs(diff) < 1e-5f) {
                        smoothedOutputVolumeGain = targetVol
                    } else {
                        smoothedOutputVolumeGain += diff * 0.005f
                    }
                    floatOut[i] = (floatOut[i] * smoothedOutputVolumeGain).coerceIn(-1f, 1f)
                }

                // Feed Resultant Audio FFT from Audio Out signal
                resultantFft.pushSamples(floatOut, readCount)

                // Optional live audio monitoring output
                if (audioTrack != null) {
                    if (monitorOutputEnabled) {
                        for (i in 0 until readCount) {
                            val clamped = (floatOut[i] * 32767.0f).roundToInt().coerceIn(-32768, 32767)
                            shortOut[i] = clamped.toShort()
                        }
                    } else {
                        shortOut.fill(0, 0, readCount)
                    }
                    audioTrack.write(shortOut, 0, readCount, AudioTrack.WRITE_NON_BLOCKING)
                }

                // Publish FFT snapshots at ~30 Hz to keep Compose UI fluid without allocation pressure
                val nowMs = System.currentTimeMillis()
                if (nowMs - lastUiPushMs >= 33L) {
                    lastUiPushMs = nowMs
                    val range = freqRange
                    val hold = peakHoldEnabled
                    val aWeight = aWeightingEnabled
                    val minHz = range.effectiveMinHz(aWeight)
                    val maxHz = range.effectiveMaxHz(aWeight)
                    val srcSnap = sourceFft.computeSnapshot(activeSampleRate, minHz, maxHz, hold, aWeight)
                    val resSnap = resultantFft.computeSnapshot(activeSampleRate, minHz, maxHz, hold, aWeight)
                    _state.value = DspEngineState(
                        isRunning = true,
                        sampleRateHz = activeSampleRate,
                        sourceSpectrum = srcSnap,
                        resultantSpectrum = resSnap,
                        isClipping = clipping,
                        errorMessage = null
                    )
                }
            }
        } catch (t: Throwable) {
            _state.value = _state.value.copy(
                isRunning = false,
                errorMessage = t.message ?: "Audio DSP error"
            )
        } finally {
            running = false
            runCatching { audioRecord.stop() }
            runCatching { audioRecord.release() }
            runCatching { audioTrack?.stop() }
            runCatching { audioTrack?.release() }
        }
    }

    @SuppressLint("MissingPermission")
    private fun tryCreateAudioRecord(source: Int, sampleRate: Int, bufferBytes: Int): AudioRecord? {
        return try {
            val rec = AudioRecord(
                source,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                max(bufferBytes, 4096)
            )
            if (rec.state == AudioRecord.STATE_INITIALIZED) rec else {
                rec.release()
                null
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun createLowLatencyAudioTrack(sampleRate: Int, outputDevice: AudioDeviceInfo?): AudioTrack? {
        return try {
            val minOutBytes = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minOutBytes <= 0) return null

            val builder = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(max(minOutBytes, 2048))
                .setTransferMode(AudioTrack.MODE_STREAM)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                builder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            }
            val track = builder.build()
            if (track.state == AudioTrack.STATE_INITIALIZED) {
                applyPreferredOutput(track, outputDevice)
                track
            } else {
                track.release()
                null
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun applyPreferredInput(record: AudioRecord, device: AudioDeviceInfo?) {
        if (device != null) {
            record.preferredDevice = device
        }
    }

    private fun applyPreferredOutput(track: AudioTrack?, device: AudioDeviceInfo?) {
        if (track != null && device != null) {
            track.preferredDevice = device
        }
    }
}
