package com.example.data

import com.example.model.Oc5Instrument
import com.example.model.Oc5Mode
import com.example.model.Oc5Settings
import com.example.model.SavedOc5File
import java.io.File
import java.net.URLDecoder
import java.net.URLEncoder
import kotlin.math.abs

/**
 * Pure JVM file-backed store for persisting user-named Boss OC-5 Octave pedal settings
 * inside app-private storage (`filesDir/oc5_presets`) with zero storage permissions required.
 */
class Oc5FileManager(private val directory: File) {

    companion object {
        private const val HEADER = "ODOC5_V1"
        private const val EXTENSION = ".odoc5"

        fun sanitizeFileName(rawName: String): String = SpeedCurveFileManager.sanitizeFileName(rawName)

        fun compareNaturalNames(a: String, b: String): Int = SpeedCurveFileManager.compareNaturalNames(a, b)

        fun settingsMatch(a: Oc5Settings, b: Oc5Settings): Boolean {
            if (a.enabled != b.enabled) return false
            if (a.mode != b.mode) return false
            if (a.instrument != b.instrument) return false
            if (abs(a.directLevel - b.directLevel) > 1e-3f) return false
            if (abs(a.octPlus1Level - b.octPlus1Level) > 1e-3f) return false
            if (abs(a.octMinus1Level - b.octMinus1Level) > 1e-3f) return false
            if (abs(a.octMinus2Level - b.octMinus2Level) > 1e-3f) return false
            if (abs(a.rangeLevel - b.rangeLevel) > 1e-3f) return false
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

    fun saveOc5File(
        rawFileName: String,
        settings: Oc5Settings,
        nowMs: Long = System.currentTimeMillis()
    ): SavedOc5File {
        val cleanName = sanitizeFileName(rawFileName).ifBlank { "OC5 $nowMs" }
        val norm = settings.normalized()
        val payload = buildString {
            appendLine(HEADER)
            appendLine("name=$cleanName")
            appendLine("updatedAtMs=$nowMs")
            appendLine("enabled=${norm.enabled}")
            appendLine("mode=${norm.mode.name}")
            appendLine("instrument=${norm.instrument.name}")
            appendLine("directLevel=${norm.directLevel}")
            appendLine("octPlus1Level=${norm.octPlus1Level}")
            appendLine("octMinus1Level=${norm.octMinus1Level}")
            appendLine("octMinus2Level=${norm.octMinus2Level}")
            appendLine("rangeLevel=${norm.rangeLevel}")
        }
        val target = fileFor(cleanName)
        target.writeText(payload, Charsets.UTF_8)
        return SavedOc5File(
            fileName = cleanName,
            settings = norm,
            updatedAtMs = nowMs
        )
    }

    fun loadOc5File(rawFileName: String): SavedOc5File? {
        val cleanName = sanitizeFileName(rawFileName)
        if (cleanName.isBlank()) return null
        val target = fileFor(cleanName)
        if (!target.exists() || !target.isFile) return null
        return parseFile(target, fallbackName = cleanName)
    }

    fun listOc5Files(): List<SavedOc5File> {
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

    fun deleteOc5File(rawFileName: String): Boolean {
        val cleanName = sanitizeFileName(rawFileName)
        if (cleanName.isBlank()) return false
        val target = fileFor(cleanName)
        return target.exists() && target.delete()
    }

    private fun parseFile(file: File, fallbackName: String): SavedOc5File? {
        val lines = runCatching { file.readLines(Charsets.UTF_8) }.getOrNull() ?: return null
        if (lines.firstOrNull()?.trim() != HEADER) return null

        var name = fallbackName
        var updatedAtMs = file.lastModified()
        var enabled = true
        var mode = Oc5Mode.POLY
        var instrument = Oc5Instrument.GUITAR
        var direct = 1.0f
        var plus1 = 0.0f
        var minus1 = 0.0f
        var minus2 = 0.0f
        var range = 0.50f

        for (line in lines.drop(1)) {
            val eqIdx = line.indexOf('=')
            if (eqIdx <= 0) continue
            val key = line.substring(0, eqIdx)
            val value = line.substring(eqIdx + 1)
            when (key) {
                "name" -> if (value.isNotBlank()) name = value
                "updatedAtMs" -> updatedAtMs = value.toLongOrNull() ?: updatedAtMs
                "enabled" -> enabled = value.toBooleanStrictOrNull() ?: true
                "mode" -> mode = Oc5Mode.entries.firstOrNull { it.name == value } ?: Oc5Mode.POLY
                "instrument" -> instrument = Oc5Instrument.entries.firstOrNull { it.name == value } ?: Oc5Instrument.GUITAR
                "directLevel" -> direct = value.toFloatOrNull() ?: 1.0f
                "octPlus1Level" -> plus1 = value.toFloatOrNull() ?: 0.0f
                "octMinus1Level" -> minus1 = value.toFloatOrNull() ?: 0.0f
                "octMinus2Level" -> minus2 = value.toFloatOrNull() ?: 0.0f
                "rangeLevel" -> range = value.toFloatOrNull() ?: 0.50f
            }
        }
        return SavedOc5File(
            fileName = name,
            settings = Oc5Settings(
                enabled = enabled,
                mode = mode,
                instrument = instrument,
                directLevel = direct,
                octPlus1Level = plus1,
                octMinus1Level = minus1,
                octMinus2Level = minus2,
                rangeLevel = range
            ).normalized(),
            updatedAtMs = updatedAtMs
        )
    }
}
