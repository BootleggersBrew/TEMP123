package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.audio.TenBandGraphicEq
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

private val Context.curveDataStore: DataStore<Preferences> by preferencesDataStore(name = "octave_drive_prefs")

data class StoredRigPreferences(
    val curvePoints: List<CurvePoint>,
    val accelLevels: List<AccelThresholdPoint>,
    val speedUnit: SpeedUnit,
    val displayMode: AnalyzerDisplayMode,
    val freqRangeMode: FrequencyRangeMode,
    val peakHoldEnabled: Boolean,
    val aWeightingEnabled: Boolean,
    val wetMix: Float,
    val inputGain: Float,
    val monitorOutputEnabled: Boolean,
    val eqEnabled: Boolean,
    val eqGainDb: Float,
    val eqVolumeDb: Float,
    val eqBandsDb: List<Float>,
    val postEqEnabled: Boolean,
    val postEqGainDb: Float,
    val postEqVolumeDb: Float,
    val postEqBandsDb: List<Float>,
    val activeCurveFileName: String?,
    val activeAccelFileName: String?,
    val activeEqPairFileName: String?,
    val oc5Settings: Oc5Settings,
    val activeOc5FileName: String?
)

class CurvePreferencesRepository(private val context: Context) {

    private val curveFileManager = SpeedCurveFileManager(File(context.filesDir, "speed_curves"))
    private val _savedCurveFiles = MutableStateFlow(curveFileManager.listCurveFiles())
    val savedCurveFilesFlow: StateFlow<List<SavedSpeedCurveFile>> = _savedCurveFiles.asStateFlow()

    private val accelFileManager = AccelCurveFileManager(File(context.filesDir, "accel_curves"))
    private val _savedAccelFiles = MutableStateFlow(accelFileManager.listAccelFiles())
    val savedAccelFilesFlow: StateFlow<List<SavedAccelCurveFile>> = _savedAccelFiles.asStateFlow()

    private val eqPairFileManager = EqPairFileManager(File(context.filesDir, "eq_pairs"))
    private val _savedEqPairFiles = MutableStateFlow(eqPairFileManager.listEqPairFiles())
    val savedEqPairFilesFlow: StateFlow<List<SavedEqPairFile>> = _savedEqPairFiles.asStateFlow()

    private val oc5FileManager = Oc5FileManager(File(context.filesDir, "oc5_presets"))
    private val _savedOc5Files = MutableStateFlow(oc5FileManager.listOc5Files())
    val savedOc5FilesFlow: StateFlow<List<SavedOc5File>> = _savedOc5Files.asStateFlow()

    private object Keys {
        val CURVE_POINTS = stringPreferencesKey("curve_points_serialized")
        val ACCEL_LEVELS = stringPreferencesKey("accel_levels_serialized")
        val SPEED_UNIT = stringPreferencesKey("speed_unit")
        val DISPLAY_MODE = stringPreferencesKey("analyzer_display_mode")
        val FREQ_RANGE = stringPreferencesKey("analyzer_freq_range")
        val PEAK_HOLD = booleanPreferencesKey("peak_hold_enabled")
        val A_WEIGHTING = booleanPreferencesKey("a_weighting_enabled")
        val WET_MIX = floatPreferencesKey("wet_mix")
        val INPUT_GAIN = floatPreferencesKey("input_gain")
        val MONITOR_OUTPUT = booleanPreferencesKey("monitor_output_enabled")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_GAIN_DB = floatPreferencesKey("eq_gain_db")
        val EQ_VOLUME_DB = floatPreferencesKey("eq_volume_db")
        val EQ_BANDS_DB = stringPreferencesKey("eq_bands_db_serialized")
        val POST_EQ_ENABLED = booleanPreferencesKey("post_eq_enabled")
        val POST_EQ_GAIN_DB = floatPreferencesKey("post_eq_gain_db")
        val POST_EQ_VOLUME_DB = floatPreferencesKey("post_eq_volume_db")
        val POST_EQ_BANDS_DB = stringPreferencesKey("post_eq_bands_db_serialized")
        val ACTIVE_CURVE_FILE_NAME = stringPreferencesKey("active_curve_file_name")
        val ACTIVE_ACCEL_FILE_NAME = stringPreferencesKey("active_accel_file_name")
        val ACTIVE_EQ_PAIR_FILE_NAME = stringPreferencesKey("active_eq_pair_file_name")
        val OC5_ENABLED = booleanPreferencesKey("oc5_enabled")
        val OC5_MODE = stringPreferencesKey("oc5_mode")
        val OC5_INSTRUMENT = stringPreferencesKey("oc5_instrument")
        val OC5_DIRECT_LEVEL = floatPreferencesKey("oc5_direct_level")
        val OC5_PLUS1_LEVEL = floatPreferencesKey("oc5_plus1_level")
        val OC5_MINUS1_LEVEL = floatPreferencesKey("oc5_minus1_level")
        val OC5_MINUS2_LEVEL = floatPreferencesKey("oc5_minus2_level")
        val OC5_RANGE_LEVEL = floatPreferencesKey("oc5_range_level")
        val ACTIVE_OC5_FILE_NAME = stringPreferencesKey("active_oc5_file_name")
    }

    val preferencesFlow: Flow<StoredRigPreferences> = context.curveDataStore.data.map { prefs ->
        val unit = prefs[Keys.SPEED_UNIT]?.let { name ->
            SpeedUnit.entries.firstOrNull { it.name == name }
        } ?: SpeedUnit.MPH

        val points = prefs[Keys.CURVE_POINTS]?.let(::deserializePoints)
            ?.takeIf { it.size >= 2 }
            ?: CurveInterpolator.defaultPoints(unit)

        val accelLevels = prefs[Keys.ACCEL_LEVELS]?.let(::deserializeAccelLevels)
            ?.takeIf { it.isNotEmpty() }
            ?: AccelCurveEvaluator.defaultLevels()

        val displayMode = prefs[Keys.DISPLAY_MODE]?.let { name ->
            AnalyzerDisplayMode.entries.firstOrNull { it.name == name }
        } ?: AnalyzerDisplayMode.HYBRID

        val freqRange = prefs[Keys.FREQ_RANGE]?.let { name ->
            FrequencyRangeMode.entries.firstOrNull { it.name == name }
        } ?: FrequencyRangeMode.FULL_20_20K

        val eqBands = prefs[Keys.EQ_BANDS_DB]?.let(::deserializeEqBands)
            ?.takeIf { it.size == TenBandGraphicEq.BAND_COUNT }
            ?: List(TenBandGraphicEq.BAND_COUNT) { 0f }

        val postEqBands = prefs[Keys.POST_EQ_BANDS_DB]?.let(::deserializeEqBands)
            ?.takeIf { it.size == TenBandGraphicEq.BAND_COUNT }
            ?: List(TenBandGraphicEq.BAND_COUNT) { 0f }

        StoredRigPreferences(
            curvePoints = points.sortedBy { it.speed },
            accelLevels = accelLevels.sortedBy { it.accelG },
            speedUnit = unit,
            displayMode = displayMode,
            freqRangeMode = freqRange,
            peakHoldEnabled = prefs[Keys.PEAK_HOLD] ?: true,
            aWeightingEnabled = prefs[Keys.A_WEIGHTING] ?: false,
            wetMix = prefs[Keys.WET_MIX] ?: 1.0f,
            inputGain = prefs[Keys.INPUT_GAIN] ?: 1.0f,
            monitorOutputEnabled = prefs[Keys.MONITOR_OUTPUT] ?: true,
            eqEnabled = prefs[Keys.EQ_ENABLED] ?: true,
            eqGainDb = (prefs[Keys.EQ_GAIN_DB] ?: 0f).coerceIn(TenBandGraphicEq.MIN_DB, TenBandGraphicEq.MAX_DB),
            eqVolumeDb = (prefs[Keys.EQ_VOLUME_DB] ?: 0f).coerceIn(TenBandGraphicEq.MIN_DB, TenBandGraphicEq.MAX_DB),
            eqBandsDb = eqBands,
            postEqEnabled = prefs[Keys.POST_EQ_ENABLED] ?: true,
            postEqGainDb = (prefs[Keys.POST_EQ_GAIN_DB] ?: 0f).coerceIn(TenBandGraphicEq.MIN_DB, TenBandGraphicEq.MAX_DB),
            postEqVolumeDb = (prefs[Keys.POST_EQ_VOLUME_DB] ?: 0f).coerceIn(TenBandGraphicEq.MIN_DB, TenBandGraphicEq.MAX_DB),
            postEqBandsDb = postEqBands,
            activeCurveFileName = prefs[Keys.ACTIVE_CURVE_FILE_NAME]?.takeIf { it.isNotBlank() },
            activeAccelFileName = prefs[Keys.ACTIVE_ACCEL_FILE_NAME]?.takeIf { it.isNotBlank() },
            activeEqPairFileName = prefs[Keys.ACTIVE_EQ_PAIR_FILE_NAME]?.takeIf { it.isNotBlank() },
            oc5Settings = Oc5Settings(
                enabled = prefs[Keys.OC5_ENABLED] ?: true,
                mode = prefs[Keys.OC5_MODE]?.let { name ->
                    Oc5Mode.entries.firstOrNull { it.name == name }
                } ?: Oc5Mode.POLY,
                instrument = prefs[Keys.OC5_INSTRUMENT]?.let { name ->
                    Oc5Instrument.entries.firstOrNull { it.name == name }
                } ?: Oc5Instrument.GUITAR,
                directLevel = prefs[Keys.OC5_DIRECT_LEVEL] ?: 1.0f,
                octPlus1Level = prefs[Keys.OC5_PLUS1_LEVEL] ?: 0.0f,
                octMinus1Level = prefs[Keys.OC5_MINUS1_LEVEL] ?: 0.0f,
                octMinus2Level = prefs[Keys.OC5_MINUS2_LEVEL] ?: 0.0f,
                rangeLevel = prefs[Keys.OC5_RANGE_LEVEL] ?: 0.50f
            ).normalized(),
            activeOc5FileName = prefs[Keys.ACTIVE_OC5_FILE_NAME]?.takeIf { it.isNotBlank() }
        )
    }

    suspend fun saveCurve(points: List<CurvePoint>, unit: SpeedUnit) {
        context.curveDataStore.edit { prefs ->
            prefs[Keys.CURVE_POINTS] = serializePoints(points)
            prefs[Keys.SPEED_UNIT] = unit.name
        }
    }

    suspend fun createNewCurve(unit: SpeedUnit) {
        val blankPoints = CurveInterpolator.newBlankPoints(unit)
        context.curveDataStore.edit { prefs ->
            prefs[Keys.CURVE_POINTS] = serializePoints(blankPoints)
            prefs[Keys.SPEED_UNIT] = unit.name
            prefs.remove(Keys.ACTIVE_CURVE_FILE_NAME)
        }
    }

    suspend fun saveCurveAsFile(
        rawFileName: String,
        points: List<CurvePoint>,
        unit: SpeedUnit
    ): SavedSpeedCurveFile {
        val saved = withContext(Dispatchers.IO) {
            val record = curveFileManager.saveCurveFile(rawFileName, points, unit)
            _savedCurveFiles.value = curveFileManager.listCurveFiles()
            record
        }
        context.curveDataStore.edit { prefs ->
            prefs[Keys.CURVE_POINTS] = serializePoints(saved.points)
            prefs[Keys.SPEED_UNIT] = saved.speedUnit.name
            prefs[Keys.ACTIVE_CURVE_FILE_NAME] = saved.fileName
        }
        return saved
    }

    suspend fun openSavedCurveFile(fileName: String): SavedSpeedCurveFile? {
        val loaded = withContext(Dispatchers.IO) {
            curveFileManager.loadCurveFile(fileName)
        } ?: return null
        context.curveDataStore.edit { prefs ->
            prefs[Keys.CURVE_POINTS] = serializePoints(loaded.points)
            prefs[Keys.SPEED_UNIT] = loaded.speedUnit.name
            prefs[Keys.ACTIVE_CURVE_FILE_NAME] = loaded.fileName
        }
        return loaded
    }

    suspend fun deleteSavedCurveFile(fileName: String) {
        val cleanName = SpeedCurveFileManager.sanitizeFileName(fileName)
        withContext(Dispatchers.IO) {
            curveFileManager.deleteCurveFile(cleanName)
            _savedCurveFiles.value = curveFileManager.listCurveFiles()
        }
        context.curveDataStore.edit { prefs ->
            if (prefs[Keys.ACTIVE_CURVE_FILE_NAME] == cleanName) {
                prefs.remove(Keys.ACTIVE_CURVE_FILE_NAME)
            }
        }
    }

    suspend fun saveAccelLevels(levels: List<AccelThresholdPoint>) {
        context.curveDataStore.edit { prefs ->
            prefs[Keys.ACCEL_LEVELS] = serializeAccelLevels(levels)
        }
    }

    suspend fun createNewAccelCurve() {
        val blankLevels = AccelCurveEvaluator.newBlankLevels()
        context.curveDataStore.edit { prefs ->
            prefs[Keys.ACCEL_LEVELS] = serializeAccelLevels(blankLevels)
            prefs.remove(Keys.ACTIVE_ACCEL_FILE_NAME)
        }
    }

    suspend fun saveAccelAsFile(
        rawFileName: String,
        levels: List<AccelThresholdPoint>
    ): SavedAccelCurveFile {
        val saved = withContext(Dispatchers.IO) {
            val record = accelFileManager.saveAccelFile(rawFileName, levels)
            _savedAccelFiles.value = accelFileManager.listAccelFiles()
            record
        }
        context.curveDataStore.edit { prefs ->
            prefs[Keys.ACCEL_LEVELS] = serializeAccelLevels(saved.levels)
            prefs[Keys.ACTIVE_ACCEL_FILE_NAME] = saved.fileName
        }
        return saved
    }

    suspend fun openSavedAccelFile(fileName: String): SavedAccelCurveFile? {
        val loaded = withContext(Dispatchers.IO) {
            accelFileManager.loadAccelFile(fileName)
        } ?: return null
        context.curveDataStore.edit { prefs ->
            prefs[Keys.ACCEL_LEVELS] = serializeAccelLevels(loaded.levels)
            prefs[Keys.ACTIVE_ACCEL_FILE_NAME] = loaded.fileName
        }
        return loaded
    }

    suspend fun deleteSavedAccelFile(fileName: String) {
        val cleanName = AccelCurveFileManager.sanitizeFileName(fileName)
        withContext(Dispatchers.IO) {
            accelFileManager.deleteAccelFile(cleanName)
            _savedAccelFiles.value = accelFileManager.listAccelFiles()
        }
        context.curveDataStore.edit { prefs ->
            if (prefs[Keys.ACTIVE_ACCEL_FILE_NAME] == cleanName) {
                prefs.remove(Keys.ACTIVE_ACCEL_FILE_NAME)
            }
        }
    }

    suspend fun saveDisplayMode(mode: AnalyzerDisplayMode) {
        context.curveDataStore.edit { it[Keys.DISPLAY_MODE] = mode.name }
    }

    suspend fun saveFrequencyRange(range: FrequencyRangeMode) {
        context.curveDataStore.edit { it[Keys.FREQ_RANGE] = range.name }
    }

    suspend fun savePeakHold(enabled: Boolean) {
        context.curveDataStore.edit { it[Keys.PEAK_HOLD] = enabled }
    }

    suspend fun saveAWeighting(enabled: Boolean) {
        context.curveDataStore.edit { it[Keys.A_WEIGHTING] = enabled }
    }

    suspend fun saveAudioMix(wetMix: Float, inputGain: Float, monitorEnabled: Boolean) {
        context.curveDataStore.edit { prefs ->
            prefs[Keys.WET_MIX] = wetMix
            prefs[Keys.INPUT_GAIN] = inputGain
            prefs[Keys.MONITOR_OUTPUT] = monitorEnabled
        }
    }

    suspend fun saveEqSettings(
        enabled: Boolean,
        gainDb: Float,
        volumeDb: Float,
        bandsDb: List<Float>
    ) {
        context.curveDataStore.edit { prefs ->
            prefs[Keys.EQ_ENABLED] = enabled
            prefs[Keys.EQ_GAIN_DB] = gainDb.coerceIn(TenBandGraphicEq.MIN_DB, TenBandGraphicEq.MAX_DB)
            prefs[Keys.EQ_VOLUME_DB] = volumeDb.coerceIn(TenBandGraphicEq.MIN_DB, TenBandGraphicEq.MAX_DB)
            prefs[Keys.EQ_BANDS_DB] = bandsDb
                .take(TenBandGraphicEq.BAND_COUNT)
                .joinToString(",") { it.coerceIn(TenBandGraphicEq.MIN_DB, TenBandGraphicEq.MAX_DB).toString() }
        }
    }

    suspend fun savePostEqSettings(
        enabled: Boolean,
        gainDb: Float,
        volumeDb: Float,
        bandsDb: List<Float>
    ) {
        context.curveDataStore.edit { prefs ->
            prefs[Keys.POST_EQ_ENABLED] = enabled
            prefs[Keys.POST_EQ_GAIN_DB] = gainDb.coerceIn(TenBandGraphicEq.MIN_DB, TenBandGraphicEq.MAX_DB)
            prefs[Keys.POST_EQ_VOLUME_DB] = volumeDb.coerceIn(TenBandGraphicEq.MIN_DB, TenBandGraphicEq.MAX_DB)
            prefs[Keys.POST_EQ_BANDS_DB] = bandsDb
                .take(TenBandGraphicEq.BAND_COUNT)
                .joinToString(",") { it.coerceIn(TenBandGraphicEq.MIN_DB, TenBandGraphicEq.MAX_DB).toString() }
        }
    }

    suspend fun createNewEqPair() {
        val flat = EqStageSettings.flat()
        val serializedFlat = flat.bandsDb.joinToString(",") { it.toString() }
        context.curveDataStore.edit { prefs ->
            prefs[Keys.EQ_ENABLED] = flat.enabled
            prefs[Keys.EQ_GAIN_DB] = flat.gainDb
            prefs[Keys.EQ_VOLUME_DB] = flat.volumeDb
            prefs[Keys.EQ_BANDS_DB] = serializedFlat
            prefs[Keys.POST_EQ_ENABLED] = flat.enabled
            prefs[Keys.POST_EQ_GAIN_DB] = flat.gainDb
            prefs[Keys.POST_EQ_VOLUME_DB] = flat.volumeDb
            prefs[Keys.POST_EQ_BANDS_DB] = serializedFlat
            prefs.remove(Keys.ACTIVE_EQ_PAIR_FILE_NAME)
        }
    }

    suspend fun saveEqPairAsFile(
        rawFileName: String,
        preEq: EqStageSettings,
        postEq: EqStageSettings
    ): SavedEqPairFile {
        val saved = withContext(Dispatchers.IO) {
            val record = eqPairFileManager.saveEqPairFile(rawFileName, preEq, postEq)
            _savedEqPairFiles.value = eqPairFileManager.listEqPairFiles()
            record
        }
        context.curveDataStore.edit { prefs ->
            prefs[Keys.EQ_ENABLED] = saved.preEq.enabled
            prefs[Keys.EQ_GAIN_DB] = saved.preEq.gainDb
            prefs[Keys.EQ_VOLUME_DB] = saved.preEq.volumeDb
            prefs[Keys.EQ_BANDS_DB] = saved.preEq.bandsDb.joinToString(",") { it.toString() }
            prefs[Keys.POST_EQ_ENABLED] = saved.postEq.enabled
            prefs[Keys.POST_EQ_GAIN_DB] = saved.postEq.gainDb
            prefs[Keys.POST_EQ_VOLUME_DB] = saved.postEq.volumeDb
            prefs[Keys.POST_EQ_BANDS_DB] = saved.postEq.bandsDb.joinToString(",") { it.toString() }
            prefs[Keys.ACTIVE_EQ_PAIR_FILE_NAME] = saved.fileName
        }
        return saved
    }

    suspend fun openSavedEqPairFile(fileName: String): SavedEqPairFile? {
        val loaded = withContext(Dispatchers.IO) {
            eqPairFileManager.loadEqPairFile(fileName)
        } ?: return null
        context.curveDataStore.edit { prefs ->
            prefs[Keys.EQ_ENABLED] = loaded.preEq.enabled
            prefs[Keys.EQ_GAIN_DB] = loaded.preEq.gainDb
            prefs[Keys.EQ_VOLUME_DB] = loaded.preEq.volumeDb
            prefs[Keys.EQ_BANDS_DB] = loaded.preEq.bandsDb.joinToString(",") { it.toString() }
            prefs[Keys.POST_EQ_ENABLED] = loaded.postEq.enabled
            prefs[Keys.POST_EQ_GAIN_DB] = loaded.postEq.gainDb
            prefs[Keys.POST_EQ_VOLUME_DB] = loaded.postEq.volumeDb
            prefs[Keys.POST_EQ_BANDS_DB] = loaded.postEq.bandsDb.joinToString(",") { it.toString() }
            prefs[Keys.ACTIVE_EQ_PAIR_FILE_NAME] = loaded.fileName
        }
        return loaded
    }

    suspend fun deleteSavedEqPairFile(fileName: String) {
        val cleanName = EqPairFileManager.sanitizeFileName(fileName)
        withContext(Dispatchers.IO) {
            eqPairFileManager.deleteEqPairFile(cleanName)
            _savedEqPairFiles.value = eqPairFileManager.listEqPairFiles()
        }
        context.curveDataStore.edit { prefs ->
            if (prefs[Keys.ACTIVE_EQ_PAIR_FILE_NAME] == cleanName) {
                prefs.remove(Keys.ACTIVE_EQ_PAIR_FILE_NAME)
            }
        }
    }

    suspend fun saveOc5Settings(settings: Oc5Settings) {
        val norm = settings.normalized()
        context.curveDataStore.edit { prefs ->
            prefs[Keys.OC5_ENABLED] = norm.enabled
            prefs[Keys.OC5_MODE] = norm.mode.name
            prefs[Keys.OC5_INSTRUMENT] = norm.instrument.name
            prefs[Keys.OC5_DIRECT_LEVEL] = norm.directLevel
            prefs[Keys.OC5_PLUS1_LEVEL] = norm.octPlus1Level
            prefs[Keys.OC5_MINUS1_LEVEL] = norm.octMinus1Level
            prefs[Keys.OC5_MINUS2_LEVEL] = norm.octMinus2Level
            prefs[Keys.OC5_RANGE_LEVEL] = norm.rangeLevel
        }
    }

    suspend fun createNewOc5() {
        val clean = Oc5Settings.cleanDefault()
        context.curveDataStore.edit { prefs ->
            prefs[Keys.OC5_ENABLED] = clean.enabled
            prefs[Keys.OC5_MODE] = clean.mode.name
            prefs[Keys.OC5_INSTRUMENT] = clean.instrument.name
            prefs[Keys.OC5_DIRECT_LEVEL] = clean.directLevel
            prefs[Keys.OC5_PLUS1_LEVEL] = clean.octPlus1Level
            prefs[Keys.OC5_MINUS1_LEVEL] = clean.octMinus1Level
            prefs[Keys.OC5_MINUS2_LEVEL] = clean.octMinus2Level
            prefs[Keys.OC5_RANGE_LEVEL] = clean.rangeLevel
            prefs.remove(Keys.ACTIVE_OC5_FILE_NAME)
        }
    }

    suspend fun saveOc5AsFile(rawFileName: String, settings: Oc5Settings): SavedOc5File {
        val saved = withContext(Dispatchers.IO) {
            val record = oc5FileManager.saveOc5File(rawFileName, settings)
            _savedOc5Files.value = oc5FileManager.listOc5Files()
            record
        }
        context.curveDataStore.edit { prefs ->
            prefs[Keys.OC5_ENABLED] = saved.settings.enabled
            prefs[Keys.OC5_MODE] = saved.settings.mode.name
            prefs[Keys.OC5_INSTRUMENT] = saved.settings.instrument.name
            prefs[Keys.OC5_DIRECT_LEVEL] = saved.settings.directLevel
            prefs[Keys.OC5_PLUS1_LEVEL] = saved.settings.octPlus1Level
            prefs[Keys.OC5_MINUS1_LEVEL] = saved.settings.octMinus1Level
            prefs[Keys.OC5_MINUS2_LEVEL] = saved.settings.octMinus2Level
            prefs[Keys.OC5_RANGE_LEVEL] = saved.settings.rangeLevel
            prefs[Keys.ACTIVE_OC5_FILE_NAME] = saved.fileName
        }
        return saved
    }

    suspend fun openSavedOc5File(fileName: String): SavedOc5File? {
        val loaded = withContext(Dispatchers.IO) {
            oc5FileManager.loadOc5File(fileName)
        } ?: return null
        context.curveDataStore.edit { prefs ->
            prefs[Keys.OC5_ENABLED] = loaded.settings.enabled
            prefs[Keys.OC5_MODE] = loaded.settings.mode.name
            prefs[Keys.OC5_INSTRUMENT] = loaded.settings.instrument.name
            prefs[Keys.OC5_DIRECT_LEVEL] = loaded.settings.directLevel
            prefs[Keys.OC5_PLUS1_LEVEL] = loaded.settings.octPlus1Level
            prefs[Keys.OC5_MINUS1_LEVEL] = loaded.settings.octMinus1Level
            prefs[Keys.OC5_MINUS2_LEVEL] = loaded.settings.octMinus2Level
            prefs[Keys.OC5_RANGE_LEVEL] = loaded.settings.rangeLevel
            prefs[Keys.ACTIVE_OC5_FILE_NAME] = loaded.fileName
        }
        return loaded
    }

    suspend fun deleteSavedOc5File(fileName: String) {
        val cleanName = Oc5FileManager.sanitizeFileName(fileName)
        withContext(Dispatchers.IO) {
            oc5FileManager.deleteOc5File(cleanName)
            _savedOc5Files.value = oc5FileManager.listOc5Files()
        }
        context.curveDataStore.edit { prefs ->
            if (prefs[Keys.ACTIVE_OC5_FILE_NAME] == cleanName) {
                prefs.remove(Keys.ACTIVE_OC5_FILE_NAME)
            }
        }
    }

    private fun deserializeEqBands(raw: String): List<Float> {
        if (raw.isBlank()) return emptyList()
        return raw.split(",").mapNotNull { token ->
            token.toFloatOrNull()?.coerceIn(TenBandGraphicEq.MIN_DB, TenBandGraphicEq.MAX_DB)
        }
    }

    private fun serializePoints(points: List<CurvePoint>): String {
        return points.sortedBy { it.speed }.joinToString(";") { p ->
            "${p.id},${p.speed},${p.octaveShift},${p.volumePercent}"
        }
    }

    private fun deserializePoints(raw: String): List<CurvePoint> {
        if (raw.isBlank()) return emptyList()
        return raw.split(";").mapNotNull { entry ->
            val parts = entry.split(",")
            if (parts.size != 3 && parts.size != 4) return@mapNotNull null
            val speed = parts[1].toFloatOrNull() ?: return@mapNotNull null
            val oct = parts[2].toFloatOrNull() ?: return@mapNotNull null
            val vol = if (parts.size == 4) {
                parts[3].toFloatOrNull() ?: CurveInterpolator.MAX_VOLUME_PERCENT
            } else {
                CurveInterpolator.MAX_VOLUME_PERCENT
            }
            CurvePoint(
                id = parts[0].ifBlank { java.util.UUID.randomUUID().toString() },
                speed = speed.coerceAtLeast(0f),
                octaveShift = oct.coerceIn(CurveInterpolator.MIN_OCTAVE, CurveInterpolator.MAX_OCTAVE),
                volumePercent = vol.coerceIn(
                    CurveInterpolator.MIN_VOLUME_PERCENT,
                    CurveInterpolator.MAX_VOLUME_PERCENT
                )
            )
        }
    }

    private fun serializeAccelLevels(levels: List<AccelThresholdPoint>): String {
        return levels.sortedBy { it.accelG }.joinToString(";") { lvl ->
            "${lvl.id},${lvl.accelG},${lvl.semitones}"
        }
    }

    private fun deserializeAccelLevels(raw: String): List<AccelThresholdPoint> {
        if (raw.isBlank()) return emptyList()
        return raw.split(";").mapNotNull { entry ->
            val parts = entry.split(",")
            if (parts.size != 3) return@mapNotNull null
            val accelG = parts[1].toFloatOrNull() ?: return@mapNotNull null
            val semitones = parts[2].toFloatOrNull() ?: return@mapNotNull null
            AccelThresholdPoint(
                id = parts[0].ifBlank { java.util.UUID.randomUUID().toString() },
                accelG = accelG.coerceIn(AccelCurveEvaluator.MIN_ACCEL_G, AccelCurveEvaluator.MAX_ACCEL_G),
                semitones = semitones.coerceIn(AccelCurveEvaluator.MIN_SEMITONES, AccelCurveEvaluator.MAX_SEMITONES)
            )
        }
    }
}
