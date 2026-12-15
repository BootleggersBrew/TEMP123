package com.example.model

import androidx.compose.runtime.Immutable

enum class Oc5Mode(val label: String) {
    VINTAGE("VINTAGE"),
    POLY("POLY")
}

enum class Oc5Instrument(val label: String) {
    GUITAR("GUITAR"),
    BASS("BASS")
}

@Immutable
data class Oc5Settings(
    val enabled: Boolean = true,
    val mode: Oc5Mode = Oc5Mode.POLY,
    val instrument: Oc5Instrument = Oc5Instrument.GUITAR,
    val directLevel: Float = 1.0f,
    val octPlus1Level: Float = 0.0f,
    val octMinus1Level: Float = 0.0f,
    val octMinus2Level: Float = 0.0f,
    val rangeLevel: Float = 0.50f
) {
    fun normalized(): Oc5Settings = Oc5Settings(
        enabled = enabled,
        mode = mode,
        instrument = instrument,
        directLevel = directLevel.coerceIn(0f, 1f),
        octPlus1Level = octPlus1Level.coerceIn(0f, 1f),
        octMinus1Level = octMinus1Level.coerceIn(0f, 1f),
        octMinus2Level = octMinus2Level.coerceIn(0f, 1f),
        rangeLevel = rangeLevel.coerceIn(0f, 1f)
    )

    companion object {
        fun cleanDefault(): Oc5Settings = Oc5Settings()
    }
}

@Immutable
data class SavedOc5File(
    val fileName: String,
    val settings: Oc5Settings,
    val updatedAtMs: Long
)
