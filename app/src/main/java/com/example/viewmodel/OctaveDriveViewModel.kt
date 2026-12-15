package com.example.viewmodel

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioDspEngine
import com.example.audio.AudioHardwareState
import com.example.audio.DspEngineState
import com.example.audio.EqPreset
import com.example.audio.TenBandGraphicEq
import com.example.audio.UsbAudioDeviceMonitor
import com.example.data.AccelCurveFileManager
import com.example.data.CurvePreferencesRepository
import com.example.data.EqPairFileManager
import com.example.data.Oc5FileManager
import com.example.data.SpeedCurveFileManager
import com.example.data.StoredRigPreferences
import com.example.location.GpsSpeedTracker
import com.example.location.GpsTelemetryState
import com.example.model.AccelCurveEvaluator
import com.example.model.AccelThresholdPoint
import com.example.model.AnalyzerDisplayMode
import com.example.model.CurveInterpolator
import com.example.model.CurvePoint
import com.example.model.EqStageSettings
import com.example.model.FrequencyRangeMode
import com.example.model.Oc5Instrument
import com.example.model.Oc5Mode
import com.example.model.Oc5Settings
import com.example.model.SavedAccelCurveFile
import com.example.model.SavedEqPairFile
import com.example.model.SavedOc5File
import com.example.model.SavedSpeedCurveFile
import com.example.model.SpeedUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.roundToInt

@Immutable
data class OctaveDriveUiState(
    val curvePoints: List<CurvePoint> = CurveInterpolator.defaultPoints(SpeedUnit.MPH),
    val accelLevels: List<AccelThresholdPoint> = AccelCurveEvaluator.defaultLevels(),
    val speedUnit: SpeedUnit = SpeedUnit.MPH,
    val displayMode: AnalyzerDisplayMode = AnalyzerDisplayMode.HYBRID,
    val freqRangeMode: FrequencyRangeMode = FrequencyRangeMode.FULL_20_20K,
    val peakHoldEnabled: Boolean = true,
    val aWeightingEnabled: Boolean = false,
    val wetMix: Float = 1.0f,
    val inputGain: Float = 1.0f,
    val monitorOutputEnabled: Boolean = true,
    val eqEnabled: Boolean = true,
    val eqGainDb: Float = 0f,
    val eqVolumeDb: Float = 0f,
    val eqBandsDb: List<Float> = List(TenBandGraphicEq.BAND_COUNT) { 0f },
    val postEqEnabled: Boolean = true,
    val postEqGainDb: Float = 0f,
    val postEqVolumeDb: Float = 0f,
    val postEqBandsDb: List<Float> = List(TenBandGraphicEq.BAND_COUNT) { 0f },
    val hardware: AudioHardwareState = AudioHardwareState(),
    val dsp: DspEngineState = DspEngineState(),
    val gps: GpsTelemetryState = GpsTelemetryState(),
    val hasAudioPermission: Boolean = false,
    val hasLocationPermission: Boolean = false,
    val isBenchTestOverrideEnabled: Boolean = false,
    val benchOverrideSpeed: Float = 0f,
    val benchOverrideAccelG: Float = 0f,
    val effectiveSpeed: Float = 0f,
    val effectiveAccelG: Float = 0f,
    val baseSpeedOctaveShift: Float = 0f,
    val accelSemitoneOffset: Float = 0f,
    val isAccelOverrideActive: Boolean = false,
    val activeOctaveShift: Float = 0f,
    val activeOutputVolumePercent: Float = 100f,
    val pitchRatio: Float = 1.0f,
    val activeCurveFileName: String? = null,
    val savedCurveFiles: List<SavedSpeedCurveFile> = emptyList(),
    val hasUnsavedCurveChanges: Boolean = false,
    val curveFileStatusMessage: String? = null,
    val activeAccelFileName: String? = null,
    val savedAccelFiles: List<SavedAccelCurveFile> = emptyList(),
    val hasUnsavedAccelChanges: Boolean = false,
    val accelFileStatusMessage: String? = null,
    val activeEqPairFileName: String? = null,
    val savedEqPairFiles: List<SavedEqPairFile> = emptyList(),
    val hasUnsavedEqPairChanges: Boolean = false,
    val eqPairFileStatusMessage: String? = null,
    val oc5Settings: Oc5Settings = Oc5Settings.cleanDefault(),
    val activeOc5FileName: String? = null,
    val savedOc5Files: List<SavedOc5File> = emptyList(),
    val hasUnsavedOc5Changes: Boolean = false,
    val oc5FileStatusMessage: String? = null
)

private data class LocalControlState(
    val hasAudioPermission: Boolean = false,
    val hasLocationPermission: Boolean = false,
    val isBenchTestOverrideEnabled: Boolean = false,
    val benchOverrideSpeed: Float = 0f,
    val benchOverrideAccelG: Float = 0f,
    val curveFileStatusMessage: String? = null,
    val accelFileStatusMessage: String? = null,
    val eqPairFileStatusMessage: String? = null,
    val oc5FileStatusMessage: String? = null
)

private data class PersistedRigBundle(
    val prefs: StoredRigPreferences,
    val savedCurves: List<SavedSpeedCurveFile>,
    val savedAccels: List<SavedAccelCurveFile>,
    val savedEqPairs: List<SavedEqPairFile>,
    val savedOc5s: List<SavedOc5File>
)

class OctaveDriveViewModel(application: Application) : AndroidViewModel(application) {

    private val deviceMonitor = UsbAudioDeviceMonitor(application)
    private val dspEngine = AudioDspEngine(deviceMonitor)
    private val gpsTracker = GpsSpeedTracker(application)
    private val prefsRepo = CurvePreferencesRepository(application)

    private val localControls = MutableStateFlow(LocalControlState())

    private val persistedStateFlow = combine(
        prefsRepo.preferencesFlow,
        prefsRepo.savedCurveFilesFlow,
        prefsRepo.savedAccelFilesFlow,
        prefsRepo.savedEqPairFilesFlow,
        prefsRepo.savedOc5FilesFlow
    ) { prefs: StoredRigPreferences,
        savedCurves: List<SavedSpeedCurveFile>,
        savedAccels: List<SavedAccelCurveFile>,
        savedEqPairs: List<SavedEqPairFile>,
        savedOc5s: List<SavedOc5File> ->
        PersistedRigBundle(prefs, savedCurves, savedAccels, savedEqPairs, savedOc5s)
    }

    val uiState: StateFlow<OctaveDriveUiState> = combine(
        persistedStateFlow,
        deviceMonitor.state,
        dspEngine.state,
        gpsTracker.state,
        localControls
    ) { bundle, hw: AudioHardwareState, dsp: DspEngineState, gps: GpsTelemetryState, ctrl: LocalControlState ->
        val prefs = bundle.prefs
        val savedFiles = bundle.savedCurves
        val savedAccelFiles = bundle.savedAccels
        val savedEqPairFiles = bundle.savedEqPairs
        val savedOc5Files = bundle.savedOc5s
        val liveGpsSpeed = gps.speedMetersPerSecond * prefs.speedUnit.mpsMultiplier
        val effectiveSpeed = if (ctrl.isBenchTestOverrideEnabled) {
            ctrl.benchOverrideSpeed
        } else {
            liveGpsSpeed
        }
        val effectiveAccelG = if (ctrl.isBenchTestOverrideEnabled) {
            ctrl.benchOverrideAccelG
        } else {
            gps.accelerationG
        }

        val baseSpeedOctave = CurveInterpolator.evaluateOctave(prefs.curvePoints, effectiveSpeed)
        val accelActive = AccelCurveEvaluator.isAccelBoostActive(prefs.accelLevels, effectiveAccelG)
        val semitoneOffset = AccelCurveEvaluator.evaluateSemitoneOffset(prefs.accelLevels, effectiveAccelG)
        val revisedOctave = AccelCurveEvaluator.evaluateRevisedOctave(
            speedCurve = prefs.curvePoints,
            accelLevels = prefs.accelLevels,
            speed = effectiveSpeed,
            accelG = effectiveAccelG
        )
        val ratio = CurveInterpolator.octaveToRatio(revisedOctave)
        val outputVolumePercent = CurveInterpolator.evaluateVolumePercent(prefs.curvePoints, effectiveSpeed)

        // Synchronize live parameters to the DSP audio worker
        dspEngine.setTargetOctaveShift(revisedOctave)
        dspEngine.setOutputVolumePercent(outputVolumePercent)
        dspEngine.setWetMix(prefs.wetMix)
        dspEngine.setInputGain(prefs.inputGain)
        dspEngine.setMonitorOutputEnabled(prefs.monitorOutputEnabled)
        dspEngine.setAnalyzerOptions(prefs.freqRangeMode, prefs.peakHoldEnabled, prefs.aWeightingEnabled)
        dspEngine.setGraphicEq(prefs.eqEnabled, prefs.eqGainDb, prefs.eqVolumeDb, prefs.eqBandsDb)
        dspEngine.setOc5Settings(prefs.oc5Settings)
        dspEngine.setPostGraphicEq(prefs.postEqEnabled, prefs.postEqGainDb, prefs.postEqVolumeDb, prefs.postEqBandsDb)
        dspEngine.updatePreferredDevices(hw.activeInput?.id, hw.selectedOutputId)

        val savedFile = prefs.activeCurveFileName?.let { activeName ->
            savedFiles.firstOrNull { it.fileName == activeName }
        }
        val hasUnsavedChanges = if (savedFile != null) {
            !SpeedCurveFileManager.pointsMatch(prefs.curvePoints, prefs.speedUnit, savedFile.points, savedFile.speedUnit)
        } else {
            prefs.curvePoints.size > 2 || prefs.curvePoints.any {
                kotlin.math.abs(it.octaveShift) > 1e-3f ||
                    kotlin.math.abs(it.volumePercent - CurveInterpolator.MAX_VOLUME_PERCENT) > 1e-2f
            }
        }

        val savedAccelFile = prefs.activeAccelFileName?.let { activeName ->
            savedAccelFiles.firstOrNull { it.fileName == activeName }
        }
        val hasUnsavedAccelChanges = if (savedAccelFile != null) {
            !AccelCurveFileManager.levelsMatch(prefs.accelLevels, savedAccelFile.levels)
        } else {
            prefs.accelLevels.size > 2 || prefs.accelLevels.any { kotlin.math.abs(it.semitones) > 1e-3f }
        }

        val currentPreEq = EqStageSettings(
            enabled = prefs.eqEnabled,
            gainDb = prefs.eqGainDb,
            volumeDb = prefs.eqVolumeDb,
            bandsDb = prefs.eqBandsDb
        )
        val currentPostEq = EqStageSettings(
            enabled = prefs.postEqEnabled,
            gainDb = prefs.postEqGainDb,
            volumeDb = prefs.postEqVolumeDb,
            bandsDb = prefs.postEqBandsDb
        )
        val savedEqPairFile = prefs.activeEqPairFileName?.let { activeName ->
            savedEqPairFiles.firstOrNull { it.fileName == activeName }
        }
        val hasUnsavedEqPairChanges = if (savedEqPairFile != null) {
            !EqPairFileManager.pairsMatch(currentPreEq, currentPostEq, savedEqPairFile.preEq, savedEqPairFile.postEq)
        } else {
            !EqPairFileManager.pairsMatch(currentPreEq, currentPostEq, EqStageSettings.flat(), EqStageSettings.flat())
        }

        val savedOc5File = prefs.activeOc5FileName?.let { activeName ->
            savedOc5Files.firstOrNull { it.fileName == activeName }
        }
        val hasUnsavedOc5Changes = if (savedOc5File != null) {
            !Oc5FileManager.settingsMatch(prefs.oc5Settings, savedOc5File.settings)
        } else {
            !Oc5FileManager.settingsMatch(prefs.oc5Settings, Oc5Settings.cleanDefault())
        }

        OctaveDriveUiState(
            curvePoints = prefs.curvePoints,
            accelLevels = prefs.accelLevels,
            speedUnit = prefs.speedUnit,
            displayMode = prefs.displayMode,
            freqRangeMode = prefs.freqRangeMode,
            peakHoldEnabled = prefs.peakHoldEnabled,
            aWeightingEnabled = prefs.aWeightingEnabled,
            wetMix = prefs.wetMix,
            inputGain = prefs.inputGain,
            monitorOutputEnabled = prefs.monitorOutputEnabled,
            eqEnabled = prefs.eqEnabled,
            eqGainDb = prefs.eqGainDb,
            eqVolumeDb = prefs.eqVolumeDb,
            eqBandsDb = prefs.eqBandsDb,
            postEqEnabled = prefs.postEqEnabled,
            postEqGainDb = prefs.postEqGainDb,
            postEqVolumeDb = prefs.postEqVolumeDb,
            postEqBandsDb = prefs.postEqBandsDb,
            hardware = hw,
            dsp = dsp,
            gps = gps,
            hasAudioPermission = ctrl.hasAudioPermission,
            hasLocationPermission = ctrl.hasLocationPermission,
            isBenchTestOverrideEnabled = ctrl.isBenchTestOverrideEnabled,
            benchOverrideSpeed = ctrl.benchOverrideSpeed,
            benchOverrideAccelG = ctrl.benchOverrideAccelG,
            effectiveSpeed = effectiveSpeed,
            effectiveAccelG = effectiveAccelG,
            baseSpeedOctaveShift = baseSpeedOctave,
            accelSemitoneOffset = semitoneOffset,
            isAccelOverrideActive = accelActive,
            activeOctaveShift = revisedOctave,
            activeOutputVolumePercent = outputVolumePercent,
            pitchRatio = ratio,
            activeCurveFileName = prefs.activeCurveFileName,
            savedCurveFiles = savedFiles,
            hasUnsavedCurveChanges = hasUnsavedChanges,
            curveFileStatusMessage = ctrl.curveFileStatusMessage,
            activeAccelFileName = prefs.activeAccelFileName,
            savedAccelFiles = savedAccelFiles,
            hasUnsavedAccelChanges = hasUnsavedAccelChanges,
            accelFileStatusMessage = ctrl.accelFileStatusMessage,
            activeEqPairFileName = prefs.activeEqPairFileName,
            savedEqPairFiles = savedEqPairFiles,
            hasUnsavedEqPairChanges = hasUnsavedEqPairChanges,
            eqPairFileStatusMessage = ctrl.eqPairFileStatusMessage,
            oc5Settings = prefs.oc5Settings,
            activeOc5FileName = prefs.activeOc5FileName,
            savedOc5Files = savedOc5Files,
            hasUnsavedOc5Changes = hasUnsavedOc5Changes,
            oc5FileStatusMessage = ctrl.oc5FileStatusMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = OctaveDriveUiState()
    )

    fun updatePermissions(audioGranted: Boolean, locationGranted: Boolean) {
        localControls.value = localControls.value.copy(
            hasAudioPermission = audioGranted,
            hasLocationPermission = locationGranted
        )
        gpsTracker.start(locationGranted)
    }

    fun toggleDspEngine() {
        if (!uiState.value.hasAudioPermission) return
        if (uiState.value.dsp.isRunning) {
            dspEngine.stop()
        } else {
            dspEngine.start()
        }
    }

    fun stopDspEngine() {
        dspEngine.stop()
    }

    fun resetSpectrumPeaks() {
        dspEngine.resetPeaks()
    }

    fun setDisplayMode(mode: AnalyzerDisplayMode) {
        viewModelScope.launch { prefsRepo.saveDisplayMode(mode) }
    }

    fun setFrequencyRange(range: FrequencyRangeMode) {
        viewModelScope.launch { prefsRepo.saveFrequencyRange(range) }
        dspEngine.resetPeaks()
    }

    fun togglePeakHold() {
        val next = !uiState.value.peakHoldEnabled
        viewModelScope.launch { prefsRepo.savePeakHold(next) }
        if (!next) dspEngine.resetPeaks()
    }

    fun toggleAWeighting() {
        val next = !uiState.value.aWeightingEnabled
        viewModelScope.launch { prefsRepo.saveAWeighting(next) }
        dspEngine.resetPeaks()
    }

    fun setWetMix(mix: Float) {
        val clamped = mix.coerceIn(0f, 1f)
        viewModelScope.launch {
            prefsRepo.saveAudioMix(clamped, uiState.value.inputGain, uiState.value.monitorOutputEnabled)
        }
    }

    fun setInputGain(gain: Float) {
        val clamped = gain.coerceIn(0.25f, 3.0f)
        viewModelScope.launch {
            prefsRepo.saveAudioMix(uiState.value.wetMix, clamped, uiState.value.monitorOutputEnabled)
        }
    }

    fun setMonitorOutputEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.saveAudioMix(uiState.value.wetMix, uiState.value.inputGain, enabled)
        }
    }

    fun toggleEqEnabled() {
        val cur = uiState.value
        viewModelScope.launch {
            prefsRepo.saveEqSettings(!cur.eqEnabled, cur.eqGainDb, cur.eqVolumeDb, cur.eqBandsDb)
        }
    }

    fun setEqBandDb(index: Int, db: Float) {
        if (index !in 0 until TenBandGraphicEq.BAND_COUNT) return
        val cur = uiState.value
        val snapped = ((db.coerceIn(TenBandGraphicEq.MIN_DB, TenBandGraphicEq.MAX_DB)) * 2f).roundToInt() / 2f
        val updated = cur.eqBandsDb.toMutableList().apply {
            while (size < TenBandGraphicEq.BAND_COUNT) add(0f)
            set(index, snapped)
        }
        viewModelScope.launch {
            prefsRepo.saveEqSettings(cur.eqEnabled, cur.eqGainDb, cur.eqVolumeDb, updated)
        }
    }

    fun setEqGainDb(db: Float) {
        val cur = uiState.value
        val snapped = ((db.coerceIn(TenBandGraphicEq.MIN_DB, TenBandGraphicEq.MAX_DB)) * 2f).roundToInt() / 2f
        viewModelScope.launch {
            prefsRepo.saveEqSettings(cur.eqEnabled, snapped, cur.eqVolumeDb, cur.eqBandsDb)
        }
    }

    fun setEqVolumeDb(db: Float) {
        val cur = uiState.value
        val snapped = ((db.coerceIn(TenBandGraphicEq.MIN_DB, TenBandGraphicEq.MAX_DB)) * 2f).roundToInt() / 2f
        viewModelScope.launch {
            prefsRepo.saveEqSettings(cur.eqEnabled, cur.eqGainDb, snapped, cur.eqBandsDb)
        }
    }

    fun applyEqPreset(preset: EqPreset) {
        val cur = uiState.value
        viewModelScope.launch {
            prefsRepo.saveEqSettings(
                enabled = true,
                gainDb = preset.gainDb,
                volumeDb = preset.volumeDb,
                bandsDb = preset.bandsDb
            )
        }
    }

    fun resetEq() {
        applyEqPreset(EqPreset.FLAT)
    }

    fun togglePostEqEnabled() {
        val cur = uiState.value
        viewModelScope.launch {
            prefsRepo.savePostEqSettings(!cur.postEqEnabled, cur.postEqGainDb, cur.postEqVolumeDb, cur.postEqBandsDb)
        }
    }

    fun setPostEqBandDb(index: Int, db: Float) {
        if (index !in 0 until TenBandGraphicEq.BAND_COUNT) return
        val cur = uiState.value
        val snapped = ((db.coerceIn(TenBandGraphicEq.MIN_DB, TenBandGraphicEq.MAX_DB)) * 2f).roundToInt() / 2f
        val updated = cur.postEqBandsDb.toMutableList().apply {
            while (size < TenBandGraphicEq.BAND_COUNT) add(0f)
            set(index, snapped)
        }
        viewModelScope.launch {
            prefsRepo.savePostEqSettings(cur.postEqEnabled, cur.postEqGainDb, cur.postEqVolumeDb, updated)
        }
    }

    fun setPostEqGainDb(db: Float) {
        val cur = uiState.value
        val snapped = ((db.coerceIn(TenBandGraphicEq.MIN_DB, TenBandGraphicEq.MAX_DB)) * 2f).roundToInt() / 2f
        viewModelScope.launch {
            prefsRepo.savePostEqSettings(cur.postEqEnabled, snapped, cur.postEqVolumeDb, cur.postEqBandsDb)
        }
    }

    fun setPostEqVolumeDb(db: Float) {
        val cur = uiState.value
        val snapped = ((db.coerceIn(TenBandGraphicEq.MIN_DB, TenBandGraphicEq.MAX_DB)) * 2f).roundToInt() / 2f
        viewModelScope.launch {
            prefsRepo.savePostEqSettings(cur.postEqEnabled, cur.postEqGainDb, snapped, cur.postEqBandsDb)
        }
    }

    fun applyPostEqPreset(preset: EqPreset) {
        viewModelScope.launch {
            prefsRepo.savePostEqSettings(
                enabled = true,
                gainDb = preset.gainDb,
                volumeDb = preset.volumeDb,
                bandsDb = preset.bandsDb
            )
        }
    }

    fun resetPostEq() {
        applyPostEqPreset(EqPreset.FLAT)
    }

    fun newEqPair() {
        viewModelScope.launch {
            prefsRepo.createNewEqPair()
            localControls.value = localControls.value.copy(
                eqPairFileStatusMessage = "New blank Pre + Post EQ pair"
            )
        }
    }

    fun saveCurrentEqPair() {
        val activeName = uiState.value.activeEqPairFileName ?: return
        saveEqPairAs(activeName)
    }

    fun saveEqPairAs(fileName: String) {
        val clean = EqPairFileManager.sanitizeFileName(fileName)
        if (clean.isBlank()) return
        val cur = uiState.value
        val preEq = EqStageSettings(cur.eqEnabled, cur.eqGainDb, cur.eqVolumeDb, cur.eqBandsDb)
        val postEq = EqStageSettings(cur.postEqEnabled, cur.postEqGainDb, cur.postEqVolumeDb, cur.postEqBandsDb)
        viewModelScope.launch {
            val saved = prefsRepo.saveEqPairAsFile(clean, preEq, postEq)
            localControls.value = localControls.value.copy(
                eqPairFileStatusMessage = "Saved \"${saved.fileName}\""
            )
        }
    }

    fun openEqPair(fileName: String) {
        viewModelScope.launch {
            val loaded = prefsRepo.openSavedEqPairFile(fileName)
            if (loaded != null) {
                localControls.value = localControls.value.copy(
                    eqPairFileStatusMessage = "Opened \"${loaded.fileName}\""
                )
            }
        }
    }

    fun deleteSavedEqPair(fileName: String) {
        viewModelScope.launch {
            prefsRepo.deleteSavedEqPairFile(fileName)
            localControls.value = localControls.value.copy(
                eqPairFileStatusMessage = "Deleted \"$fileName\""
            )
        }
    }

    fun clearEqPairFileStatus() {
        localControls.value = localControls.value.copy(eqPairFileStatusMessage = null)
    }

    fun toggleOc5Enabled() {
        val cur = uiState.value.oc5Settings
        viewModelScope.launch { prefsRepo.saveOc5Settings(cur.copy(enabled = !cur.enabled)) }
    }

    fun setOc5Mode(mode: Oc5Mode) {
        val cur = uiState.value.oc5Settings
        if (cur.mode == mode) return
        viewModelScope.launch { prefsRepo.saveOc5Settings(cur.copy(mode = mode)) }
    }

    fun setOc5Instrument(instrument: Oc5Instrument) {
        val cur = uiState.value.oc5Settings
        if (cur.instrument == instrument) return
        viewModelScope.launch { prefsRepo.saveOc5Settings(cur.copy(instrument = instrument)) }
    }

    fun setOc5DirectLevel(level: Float) {
        val cur = uiState.value.oc5Settings
        val snapped = (level.coerceIn(0f, 1f) * 100f).roundToInt() / 100f
        viewModelScope.launch { prefsRepo.saveOc5Settings(cur.copy(directLevel = snapped)) }
    }

    fun setOc5Plus1Level(level: Float) {
        val cur = uiState.value.oc5Settings
        val snapped = (level.coerceIn(0f, 1f) * 100f).roundToInt() / 100f
        viewModelScope.launch { prefsRepo.saveOc5Settings(cur.copy(octPlus1Level = snapped)) }
    }

    fun setOc5Minus1Level(level: Float) {
        val cur = uiState.value.oc5Settings
        val snapped = (level.coerceIn(0f, 1f) * 100f).roundToInt() / 100f
        viewModelScope.launch { prefsRepo.saveOc5Settings(cur.copy(octMinus1Level = snapped)) }
    }

    fun setOc5Minus2Level(level: Float) {
        val cur = uiState.value.oc5Settings
        val snapped = (level.coerceIn(0f, 1f) * 100f).roundToInt() / 100f
        viewModelScope.launch { prefsRepo.saveOc5Settings(cur.copy(octMinus2Level = snapped)) }
    }

    fun setOc5RangeLevel(level: Float) {
        val cur = uiState.value.oc5Settings
        val snapped = (level.coerceIn(0f, 1f) * 100f).roundToInt() / 100f
        viewModelScope.launch { prefsRepo.saveOc5Settings(cur.copy(rangeLevel = snapped)) }
    }

    fun resetOc5ToDefault() {
        viewModelScope.launch { prefsRepo.saveOc5Settings(Oc5Settings.cleanDefault()) }
    }

    fun newOc5Settings() {
        viewModelScope.launch {
            prefsRepo.createNewOc5()
            localControls.value = localControls.value.copy(
                oc5FileStatusMessage = "New blank OC-5 settings"
            )
        }
    }

    fun saveCurrentOc5Settings() {
        val activeName = uiState.value.activeOc5FileName ?: return
        saveOc5SettingsAs(activeName)
    }

    fun saveOc5SettingsAs(fileName: String) {
        val clean = Oc5FileManager.sanitizeFileName(fileName)
        if (clean.isBlank()) return
        val cur = uiState.value.oc5Settings
        viewModelScope.launch {
            val saved = prefsRepo.saveOc5AsFile(clean, cur)
            localControls.value = localControls.value.copy(
                oc5FileStatusMessage = "Saved \"${saved.fileName}\""
            )
        }
    }

    fun openOc5Settings(fileName: String) {
        viewModelScope.launch {
            val loaded = prefsRepo.openSavedOc5File(fileName)
            if (loaded != null) {
                localControls.value = localControls.value.copy(
                    oc5FileStatusMessage = "Opened \"${loaded.fileName}\""
                )
            }
        }
    }

    fun deleteSavedOc5Settings(fileName: String) {
        viewModelScope.launch {
            prefsRepo.deleteSavedOc5File(fileName)
            localControls.value = localControls.value.copy(
                oc5FileStatusMessage = "Deleted \"$fileName\""
            )
        }
    }

    fun clearOc5FileStatus() {
        localControls.value = localControls.value.copy(oc5FileStatusMessage = null)
    }

    fun selectInputDevice(id: Int) {
        deviceMonitor.selectInputDevice(id)
    }

    fun selectOutputDevice(id: Int?) {
        deviceMonitor.selectOutputDevice(id)
    }

    fun refreshAudioDevices() {
        deviceMonitor.refreshDevices()
    }

    fun setBenchTestOverride(enabled: Boolean) {
        localControls.value = localControls.value.copy(isBenchTestOverrideEnabled = enabled)
    }

    fun setBenchSpeed(speed: Float) {
        val max = uiState.value.speedUnit.defaultMaxSpeed * 1.2f
        localControls.value = localControls.value.copy(
            benchOverrideSpeed = speed.coerceIn(0f, max)
        )
    }

    fun setBenchAccelG(accelG: Float) {
        localControls.value = localControls.value.copy(
            benchOverrideAccelG = accelG.coerceIn(
                AccelCurveEvaluator.MIN_ACCEL_G,
                AccelCurveEvaluator.MAX_ACCEL_G
            )
        )
    }

    fun setSpeedUnit(targetUnit: SpeedUnit) {
        val current = uiState.value
        if (current.speedUnit == targetUnit) return
        val convertedPoints = CurveInterpolator.convertUnit(current.curvePoints, current.speedUnit, targetUnit)
        val convertedBench = (current.benchOverrideSpeed * (targetUnit.mpsMultiplier / current.speedUnit.mpsMultiplier))
        localControls.value = localControls.value.copy(benchOverrideSpeed = convertedBench)
        viewModelScope.launch {
            prefsRepo.saveCurve(convertedPoints, targetUnit)
        }
    }

    fun newSpeedCurve() {
        val unit = uiState.value.speedUnit
        viewModelScope.launch {
            prefsRepo.createNewCurve(unit)
            localControls.value = localControls.value.copy(curveFileStatusMessage = "New blank mapping table")
        }
    }

    fun saveCurrentSpeedCurve() {
        val cur = uiState.value
        val activeName = cur.activeCurveFileName ?: return
        saveSpeedCurveAs(activeName)
    }

    fun saveSpeedCurveAs(fileName: String) {
        val clean = SpeedCurveFileManager.sanitizeFileName(fileName)
        if (clean.isBlank()) return
        val cur = uiState.value
        viewModelScope.launch {
            val saved = prefsRepo.saveCurveAsFile(clean, cur.curvePoints, cur.speedUnit)
            localControls.value = localControls.value.copy(
                curveFileStatusMessage = "Saved \"${saved.fileName}\""
            )
        }
    }

    fun openSpeedCurve(fileName: String) {
        viewModelScope.launch {
            val loaded = prefsRepo.openSavedCurveFile(fileName)
            if (loaded != null) {
                localControls.value = localControls.value.copy(
                    curveFileStatusMessage = "Opened \"${loaded.fileName}\""
                )
            }
        }
    }

    fun deleteSavedSpeedCurve(fileName: String) {
        viewModelScope.launch {
            prefsRepo.deleteSavedCurveFile(fileName)
            localControls.value = localControls.value.copy(
                curveFileStatusMessage = "Deleted \"$fileName\""
            )
        }
    }

    fun clearCurveFileStatus() {
        localControls.value = localControls.value.copy(curveFileStatusMessage = null)
    }

    fun addCurvePoint(
        speed: Float,
        octaveShift: Float,
        volumePercent: Float = CurveInterpolator.MAX_VOLUME_PERCENT
    ) {
        val current = uiState.value
        val roundedSpeed = ((speed.coerceAtLeast(0f)) * 10f).roundToInt() / 10f
        val roundedOct = ((octaveShift.coerceIn(CurveInterpolator.MIN_OCTAVE, CurveInterpolator.MAX_OCTAVE)) * 100f).roundToInt() / 100f
        val roundedVol = ((volumePercent.coerceIn(
            CurveInterpolator.MIN_VOLUME_PERCENT,
            CurveInterpolator.MAX_VOLUME_PERCENT
        )) * 10f).roundToInt() / 10f
        val updated = (current.curvePoints + CurvePoint(
            id = UUID.randomUUID().toString(),
            speed = roundedSpeed,
            octaveShift = roundedOct,
            volumePercent = roundedVol
        )).sortedBy { it.speed }
        viewModelScope.launch { prefsRepo.saveCurve(updated, current.speedUnit) }
    }

    fun updateCurvePoint(
        id: String,
        speed: Float,
        octaveShift: Float,
        volumePercent: Float? = null
    ) {
        val current = uiState.value
        val roundedSpeed = ((speed.coerceAtLeast(0f)) * 10f).roundToInt() / 10f
        val roundedOct = ((octaveShift.coerceIn(CurveInterpolator.MIN_OCTAVE, CurveInterpolator.MAX_OCTAVE)) * 100f).roundToInt() / 100f
        val roundedVol = volumePercent?.let { v ->
            ((v.coerceIn(CurveInterpolator.MIN_VOLUME_PERCENT, CurveInterpolator.MAX_VOLUME_PERCENT)) * 10f).roundToInt() / 10f
        }
        val updated = current.curvePoints.map { pt ->
            if (pt.id == id) {
                pt.copy(
                    speed = roundedSpeed,
                    octaveShift = roundedOct,
                    volumePercent = roundedVol ?: pt.volumePercent
                )
            } else {
                pt
            }
        }.sortedBy { it.speed }
        viewModelScope.launch { prefsRepo.saveCurve(updated, current.speedUnit) }
    }

    fun deleteCurvePoint(id: String) {
        val current = uiState.value
        if (current.curvePoints.size <= 2) return
        val updated = current.curvePoints.filterNot { it.id == id }
        viewModelScope.launch { prefsRepo.saveCurve(updated, current.speedUnit) }
    }

    fun addAccelLevel(accelG: Float, semitones: Float) {
        val current = uiState.value
        val roundedG = ((accelG.coerceIn(AccelCurveEvaluator.MIN_ACCEL_G, AccelCurveEvaluator.MAX_ACCEL_G)) * 100f).roundToInt() / 100f
        val roundedSemi = ((semitones.coerceIn(AccelCurveEvaluator.MIN_SEMITONES, AccelCurveEvaluator.MAX_SEMITONES)) * 10f).roundToInt() / 10f
        val updated = (current.accelLevels + AccelThresholdPoint(
            id = UUID.randomUUID().toString(),
            accelG = roundedG,
            semitones = roundedSemi
        )).sortedBy { it.accelG }
        viewModelScope.launch { prefsRepo.saveAccelLevels(updated) }
    }

    fun updateAccelLevel(id: String, accelG: Float, semitones: Float) {
        val current = uiState.value
        val roundedG = ((accelG.coerceIn(AccelCurveEvaluator.MIN_ACCEL_G, AccelCurveEvaluator.MAX_ACCEL_G)) * 100f).roundToInt() / 100f
        val roundedSemi = ((semitones.coerceIn(AccelCurveEvaluator.MIN_SEMITONES, AccelCurveEvaluator.MAX_SEMITONES)) * 10f).roundToInt() / 10f
        val updated = current.accelLevels.map { lvl ->
            if (lvl.id == id) lvl.copy(accelG = roundedG, semitones = roundedSemi) else lvl
        }.sortedBy { it.accelG }
        viewModelScope.launch { prefsRepo.saveAccelLevels(updated) }
    }

    fun deleteAccelLevel(id: String) {
        val current = uiState.value
        if (current.accelLevels.size <= 1) return
        val updated = current.accelLevels.filterNot { it.id == id }
        viewModelScope.launch { prefsRepo.saveAccelLevels(updated) }
    }

    fun newAccelCurve() {
        viewModelScope.launch {
            prefsRepo.createNewAccelCurve()
            localControls.value = localControls.value.copy(
                accelFileStatusMessage = "New blank trim table"
            )
        }
    }

    fun saveCurrentAccelCurve() {
        val activeName = uiState.value.activeAccelFileName ?: return
        saveAccelCurveAs(activeName)
    }

    fun saveAccelCurveAs(fileName: String) {
        val clean = AccelCurveFileManager.sanitizeFileName(fileName)
        if (clean.isBlank()) return
        val cur = uiState.value
        viewModelScope.launch {
            val saved = prefsRepo.saveAccelAsFile(clean, cur.accelLevels)
            localControls.value = localControls.value.copy(
                accelFileStatusMessage = "Saved \"${saved.fileName}\""
            )
        }
    }

    fun openAccelCurve(fileName: String) {
        viewModelScope.launch {
            val loaded = prefsRepo.openSavedAccelFile(fileName)
            if (loaded != null) {
                localControls.value = localControls.value.copy(
                    accelFileStatusMessage = "Opened \"${loaded.fileName}\""
                )
            }
        }
    }

    fun deleteSavedAccelCurve(fileName: String) {
        viewModelScope.launch {
            prefsRepo.deleteSavedAccelFile(fileName)
            localControls.value = localControls.value.copy(
                accelFileStatusMessage = "Deleted \"$fileName\""
            )
        }
    }

    fun clearAccelFileStatus() {
        localControls.value = localControls.value.copy(accelFileStatusMessage = null)
    }

    fun resetAccelLevels() {
        viewModelScope.launch {
            prefsRepo.saveAccelLevels(AccelCurveEvaluator.defaultLevels())
        }
    }

    override fun onCleared() {
        super.onCleared()
        dspEngine.stop()
        gpsTracker.stop()
        deviceMonitor.release()
    }
}
