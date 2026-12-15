package com.example.data

import com.example.model.AccelCurveEvaluator
import com.example.model.AccelThresholdPoint
import com.example.model.SavedAccelCurveFile
import java.io.File
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.UUID
import kotlin.math.abs

/**
 * Pure JVM file-backed store for persisting user-named Acceleration Trim Tables
 * inside app-private storage (`filesDir/accel_curves`) with zero storage permissions required.
 */
class AccelCurveFileManager(private val directory: File) {

    companion object {
        private const val HEADER = "ODACCEL_V1"
        private const val EXTENSION = ".odaccel"

        fun sanitizeFileName(rawName: String): String = SpeedCurveFileManager.sanitizeFileName(rawName)

        fun compareNaturalNames(a: String, b: String): Int = SpeedCurveFileManager.compareNaturalNames(a, b)

        fun levelsMatch(
            aLevels: List<AccelThresholdPoint>,
            bLevels: List<AccelThresholdPoint>
        ): Boolean {
            val sortedA = aLevels.sortedBy { it.accelG }
            val sortedB = bLevels.sortedBy { it.accelG }
            if (sortedA.size != sortedB.size) return false
            for (i in sortedA.indices) {
                if (abs(sortedA[i].accelG - sortedB[i].accelG) > 1e-3f) return false
                if (abs(sortedA[i].semitones - sortedB[i].semitones) > 1e-3f) return false
            }
            return true
        }
    }

    private fun fileFor(cleanName: String): File {
        if (!directory.exists()) {
            directory.mkdirs()
        }
        val encoded = URLEncoder.encode(cleanName, "UTF-8")
        return File(directory, "$encoded$EXTENSION")
    }

    fun saveAccelFile(
        rawFileName: String,
        levels: List<AccelThresholdPoint>,
        nowMs: Long = System.currentTimeMillis()
    ): SavedAccelCurveFile {
        val cleanName = sanitizeFileName(rawFileName).ifBlank { "Accel $nowMs" }
        val sortedLevels = levels.sortedBy { it.accelG }
        val serializedLevels = sortedLevels.joinToString(";") { lvl ->
            "${lvl.id},${lvl.accelG},${lvl.semitones}"
        }
        val payload = buildString {
            appendLine(HEADER)
            appendLine("name=$cleanName")
            appendLine("updatedAtMs=$nowMs")
            appendLine("levels=$serializedLevels")
        }
        val target = fileFor(cleanName)
        target.writeText(payload, Charsets.UTF_8)
        return SavedAccelCurveFile(
            fileName = cleanName,
            levels = sortedLevels,
            updatedAtMs = nowMs
        )
    }

    fun loadAccelFile(rawFileName: String): SavedAccelCurveFile? {
        val cleanName = sanitizeFileName(rawFileName)
        if (cleanName.isBlank()) return null
        val target = fileFor(cleanName)
        if (!target.exists() || !target.isFile) return null
        return parseFile(target, fallbackName = cleanName)
    }

    fun listAccelFiles(): List<SavedAccelCurveFile> {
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

    fun deleteAccelFile(rawFileName: String): Boolean {
        val cleanName = sanitizeFileName(rawFileName)
        if (cleanName.isBlank()) return false
        val target = fileFor(cleanName)
        return target.exists() && target.delete()
    }

    private fun parseFile(file: File, fallbackName: String): SavedAccelCurveFile? {
        val lines = runCatching { file.readLines(Charsets.UTF_8) }.getOrNull() ?: return null
        if (lines.firstOrNull()?.trim() != HEADER) return null

        var name = fallbackName
        var updatedAtMs = file.lastModified()
        var levels = emptyList<AccelThresholdPoint>()

        for (line in lines.drop(1)) {
            val eqIdx = line.indexOf('=')
            if (eqIdx <= 0) continue
            val key = line.substring(0, eqIdx)
            val value = line.substring(eqIdx + 1)
            when (key) {
                "name" -> if (value.isNotBlank()) name = value
                "updatedAtMs" -> updatedAtMs = value.toLongOrNull() ?: updatedAtMs
                "levels" -> levels = deserializeLevels(value)
            }
        }
        if (levels.isEmpty()) return null
        return SavedAccelCurveFile(
            fileName = name,
            levels = levels.sortedBy { it.accelG },
            updatedAtMs = updatedAtMs
        )
    }

    private fun deserializeLevels(raw: String): List<AccelThresholdPoint> {
        if (raw.isBlank()) return emptyList()
        return raw.split(";").mapNotNull { entry ->
            val parts = entry.split(",")
            if (parts.size != 3) return@mapNotNull null
            val accelG = parts[1].toFloatOrNull() ?: return@mapNotNull null
            val semitones = parts[2].toFloatOrNull() ?: return@mapNotNull null
            AccelThresholdPoint(
                id = parts[0].ifBlank { UUID.randomUUID().toString() },
                accelG = accelG.coerceIn(AccelCurveEvaluator.MIN_ACCEL_G, AccelCurveEvaluator.MAX_ACCEL_G),
                semitones = semitones.coerceIn(AccelCurveEvaluator.MIN_SEMITONES, AccelCurveEvaluator.MAX_SEMITONES)
            )
        }
    }
}
