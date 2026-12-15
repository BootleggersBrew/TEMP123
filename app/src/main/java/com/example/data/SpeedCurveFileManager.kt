package com.example.data

import com.example.model.CurveInterpolator
import com.example.model.CurvePoint
import com.example.model.SavedSpeedCurveFile
import com.example.model.SpeedUnit
import java.io.File
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.UUID
import kotlin.math.abs

/**
 * Pure JVM file-backed store for persisting user-named Speed Curve Editable Mapping Tables
 * inside app-private storage (`filesDir/speed_curves`) with zero storage permissions required.
 */
class SpeedCurveFileManager(private val directory: File) {

    companion object {
        private const val HEADER = "ODCURVE_V1"
        private const val EXTENSION = ".odcurve"

        fun sanitizeFileName(rawName: String): String {
            return rawName.trim()
                .replace(Regex("[\\\\/:*?\"<>|]"), "_")
                .replace(Regex("\\s+"), " ")
                .trim('.')
                .take(48)
        }

        fun compareNaturalNames(a: String, b: String): Int {
            var ia = 0
            var ib = 0
            while (ia < a.length && ib < b.length) {
                val ca = a[ia]
                val cb = b[ib]
                if (ca in '0'..'9' && cb in '0'..'9') {
                    val startA = ia
                    while (ia < a.length && a[ia] in '0'..'9') ia++
                    val startB = ib
                    while (ib < b.length && b[ib] in '0'..'9') ib++

                    val rawA = a.substring(startA, ia)
                    val rawB = b.substring(startB, ib)
                    val sigA = rawA.trimStart('0')
                    val sigB = rawB.trimStart('0')

                    if (sigA.length != sigB.length) return sigA.length.compareTo(sigB.length)
                    val numCmp = sigA.compareTo(sigB)
                    if (numCmp != 0) return numCmp
                    if (rawA.length != rawB.length) return rawA.length.compareTo(rawB.length)
                } else {
                    val cmp = ca.lowercaseChar().compareTo(cb.lowercaseChar())
                    if (cmp != 0) return cmp
                    ia++
                    ib++
                }
            }
            val lenCmp = a.length.compareTo(b.length)
            return if (lenCmp != 0) lenCmp else a.compareTo(b)
        }

        fun pointsMatch(
            aPoints: List<CurvePoint>,
            aUnit: SpeedUnit,
            bPoints: List<CurvePoint>,
            bUnit: SpeedUnit
        ): Boolean {
            if (aUnit != bUnit) return false
            val sortedA = aPoints.sortedBy { it.speed }
            val sortedB = bPoints.sortedBy { it.speed }
            if (sortedA.size != sortedB.size) return false
            for (i in sortedA.indices) {
                if (abs(sortedA[i].speed - sortedB[i].speed) > 1e-3f) return false
                if (abs(sortedA[i].octaveShift - sortedB[i].octaveShift) > 1e-3f) return false
                if (abs(sortedA[i].volumePercent - sortedB[i].volumePercent) > 1e-2f) return false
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

    fun saveCurveFile(
        rawFileName: String,
        points: List<CurvePoint>,
        unit: SpeedUnit,
        nowMs: Long = System.currentTimeMillis()
    ): SavedSpeedCurveFile {
        val cleanName = sanitizeFileName(rawFileName).ifBlank { "Curve $nowMs" }
        val sortedPoints = points.sortedBy { it.speed }
        val serializedPts = sortedPoints.joinToString(";") { p ->
            "${p.id},${p.speed},${p.octaveShift},${p.volumePercent}"
        }
        val payload = buildString {
            appendLine(HEADER)
            appendLine("name=$cleanName")
            appendLine("unit=${unit.name}")
            appendLine("updatedAtMs=$nowMs")
            appendLine("points=$serializedPts")
        }
        val target = fileFor(cleanName)
        target.writeText(payload, Charsets.UTF_8)
        return SavedSpeedCurveFile(
            fileName = cleanName,
            speedUnit = unit,
            points = sortedPoints,
            updatedAtMs = nowMs
        )
    }

    fun loadCurveFile(rawFileName: String): SavedSpeedCurveFile? {
        val cleanName = sanitizeFileName(rawFileName)
        if (cleanName.isBlank()) return null
        val target = fileFor(cleanName)
        if (!target.exists() || !target.isFile) return null
        return parseFile(target, fallbackName = cleanName)
    }

    fun listCurveFiles(): List<SavedSpeedCurveFile> {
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

    fun deleteCurveFile(rawFileName: String): Boolean {
        val cleanName = sanitizeFileName(rawFileName)
        if (cleanName.isBlank()) return false
        val target = fileFor(cleanName)
        return target.exists() && target.delete()
    }

    private fun parseFile(file: File, fallbackName: String): SavedSpeedCurveFile? {
        val lines = runCatching { file.readLines(Charsets.UTF_8) }.getOrNull() ?: return null
        if (lines.firstOrNull()?.trim() != HEADER) return null

        var name = fallbackName
        var unit = SpeedUnit.MPH
        var updatedAtMs = file.lastModified()
        var points = emptyList<CurvePoint>()

        for (line in lines.drop(1)) {
            val eqIdx = line.indexOf('=')
            if (eqIdx <= 0) continue
            val key = line.substring(0, eqIdx)
            val value = line.substring(eqIdx + 1)
            when (key) {
                "name" -> if (value.isNotBlank()) name = value
                "unit" -> unit = SpeedUnit.entries.firstOrNull { it.name == value } ?: SpeedUnit.MPH
                "updatedAtMs" -> updatedAtMs = value.toLongOrNull() ?: updatedAtMs
                "points" -> points = deserializePoints(value)
            }
        }
        if (points.size < 2) return null
        return SavedSpeedCurveFile(
            fileName = name,
            speedUnit = unit,
            points = points.sortedBy { it.speed },
            updatedAtMs = updatedAtMs
        )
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
                id = parts[0].ifBlank { UUID.randomUUID().toString() },
                speed = speed.coerceAtLeast(0f),
                octaveShift = oct.coerceIn(CurveInterpolator.MIN_OCTAVE, CurveInterpolator.MAX_OCTAVE),
                volumePercent = vol.coerceIn(
                    CurveInterpolator.MIN_VOLUME_PERCENT,
                    CurveInterpolator.MAX_VOLUME_PERCENT
                )
            )
        }
    }
}
