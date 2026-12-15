package com.example.data

import com.example.audio.TenBandGraphicEq
import com.example.model.EqStageSettings
import com.example.model.SavedEqPairFile
import java.io.File
import java.net.URLDecoder
import java.net.URLEncoder
import kotlin.math.abs

/**
 * Pure JVM file-backed store for persisting paired Pre-EQ and Post-EQ M108S configurations
 * inside app-private storage (`filesDir/eq_pairs`) with zero storage permissions required.
 */
class EqPairFileManager(private val directory: File) {

    companion object {
        private const val HEADER = "ODEQPAIR_V1"
        private const val EXTENSION = ".odeq"

        fun sanitizeFileName(rawName: String): String = SpeedCurveFileManager.sanitizeFileName(rawName)

        fun compareNaturalNames(a: String, b: String): Int = SpeedCurveFileManager.compareNaturalNames(a, b)

        fun stagesMatch(a: EqStageSettings, b: EqStageSettings): Boolean {
            if (a.enabled != b.enabled) return false
            if (abs(a.gainDb - b.gainDb) > 1e-2f) return false
            if (abs(a.volumeDb - b.volumeDb) > 1e-2f) return false
            for (i in 0 until TenBandGraphicEq.BAND_COUNT) {
                val bandA = a.bandsDb.getOrElse(i) { 0f }
                val bandB = b.bandsDb.getOrElse(i) { 0f }
                if (abs(bandA - bandB) > 1e-2f) return false
            }
            return true
        }

        fun pairsMatch(
            aPre: EqStageSettings,
            aPost: EqStageSettings,
            bPre: EqStageSettings,
            bPost: EqStageSettings
        ): Boolean = stagesMatch(aPre, bPre) && stagesMatch(aPost, bPost)
    }

    private fun fileFor(cleanName: String): File {
        if (!directory.exists()) {
            directory.mkdirs()
        }
        val encoded = URLEncoder.encode(cleanName, "UTF-8")
        return File(directory, "$encoded$EXTENSION")
    }

    fun saveEqPairFile(
        rawFileName: String,
        preEq: EqStageSettings,
        postEq: EqStageSettings,
        nowMs: Long = System.currentTimeMillis()
    ): SavedEqPairFile {
        val cleanName = sanitizeFileName(rawFileName).ifBlank { "EQ Pair $nowMs" }
        val normPre = preEq.normalized()
        val normPost = postEq.normalized()

        val payload = buildString {
            appendLine(HEADER)
            appendLine("name=$cleanName")
            appendLine("updatedAtMs=$nowMs")
            appendLine("preEnabled=${normPre.enabled}")
            appendLine("preGainDb=${normPre.gainDb}")
            appendLine("preVolumeDb=${normPre.volumeDb}")
            appendLine("preBands=${normPre.bandsDb.joinToString(",")}")
            appendLine("postEnabled=${normPost.enabled}")
            appendLine("postGainDb=${normPost.gainDb}")
            appendLine("postVolumeDb=${normPost.volumeDb}")
            appendLine("postBands=${normPost.bandsDb.joinToString(",")}")
        }
        val target = fileFor(cleanName)
        target.writeText(payload, Charsets.UTF_8)
        return SavedEqPairFile(
            fileName = cleanName,
            preEq = normPre,
            postEq = normPost,
            updatedAtMs = nowMs
        )
    }

    fun loadEqPairFile(rawFileName: String): SavedEqPairFile? {
        val cleanName = sanitizeFileName(rawFileName)
        if (cleanName.isBlank()) return null
        val target = fileFor(cleanName)
        if (!target.exists() || !target.isFile) return null
        return parseFile(target, fallbackName = cleanName)
    }

    fun listEqPairFiles(): List<SavedEqPairFile> {
        if (!directory.exists() || !directory.isDirectory) return emptyList()
        val files = directory.listFiles { f -> f.isFile && f.name.endsWith(EXTENSION) }
            ?: return emptyList()
        return files.mapNotNull { file ->
            val rawStem = file.name.removeSuffix(EXTENSION)
            val decoded = runCatching { URLDecoder.decode(rawStem, "UTF-8") }.getOrDefault(rawStem)
            parseFile(file, fallbackName = decoded)
        }.sortedWith { a, b ->
            compareNaturalNames(a.fileName, b.fileName)
        }
    }

    fun deleteEqPairFile(rawFileName: String): Boolean {
        val cleanName = sanitizeFileName(rawFileName)
        if (cleanName.isBlank()) return false
        val target = fileFor(cleanName)
        return target.exists() && target.delete()
    }

    private fun parseFile(file: File, fallbackName: String): SavedEqPairFile? {
        val lines = runCatching { file.readLines(Charsets.UTF_8) }.getOrNull() ?: return null
        if (lines.firstOrNull()?.trim() != HEADER) return null

        var name = fallbackName
        var updatedAtMs = file.lastModified()
        var preEnabled = true
        var preGainDb = 0f
        var preVolumeDb = 0f
        var preBands: List<Float>? = null
        var postEnabled = true
        var postGainDb = 0f
        var postVolumeDb = 0f
        var postBands: List<Float>? = null

        for (line in lines.drop(1)) {
            val eqIdx = line.indexOf('=')
            if (eqIdx <= 0) continue
            val key = line.substring(0, eqIdx)
            val value = line.substring(eqIdx + 1)
            when (key) {
                "name" -> if (value.isNotBlank()) name = value
                "updatedAtMs" -> updatedAtMs = value.toLongOrNull() ?: updatedAtMs
                "preEnabled" -> preEnabled = value.toBooleanStrictOrNull() ?: true
                "preGainDb" -> preGainDb = value.toFloatOrNull() ?: 0f
                "preVolumeDb" -> preVolumeDb = value.toFloatOrNull() ?: 0f
                "preBands" -> preBands = deserializeBands(value)
                "postEnabled" -> postEnabled = value.toBooleanStrictOrNull() ?: true
                "postGainDb" -> postGainDb = value.toFloatOrNull() ?: 0f
                "postVolumeDb" -> postVolumeDb = value.toFloatOrNull() ?: 0f
                "postBands" -> postBands = deserializeBands(value)
            }
        }
        val validPreBands = preBands ?: return null
        val validPostBands = postBands ?: return null
        return SavedEqPairFile(
            fileName = name,
            preEq = EqStageSettings(preEnabled, preGainDb, preVolumeDb, validPreBands).normalized(),
            postEq = EqStageSettings(postEnabled, postGainDb, postVolumeDb, validPostBands).normalized(),
            updatedAtMs = updatedAtMs
        )
    }

    private fun deserializeBands(raw: String): List<Float>? {
        if (raw.isBlank()) return null
        val parsed = raw.split(",").mapNotNull { token ->
            token.toFloatOrNull()?.coerceIn(TenBandGraphicEq.MIN_DB, TenBandGraphicEq.MAX_DB)
        }
        return if (parsed.size == TenBandGraphicEq.BAND_COUNT) parsed else null
    }
}
