package com.example.model

import androidx.compose.runtime.Immutable
import com.example.audio.TenBandGraphicEq

@Immutable
data class EqStageSettings(
    val enabled: Boolean = true,
    val gainDb: Float = 0f,
    val volumeDb: Float = 0f,
    val bandsDb: List<Float> = List(TenBandGraphicEq.BAND_COUNT) { 0f }
) {
    fun normalized(): EqStageSettings = EqStageSettings(
        enabled = enabled,
        gainDb = gainDb.coerceIn(TenBandGraphicEq.MIN_DB, TenBandGraphicEq.MAX_DB),
        volumeDb = volumeDb.coerceIn(TenBandGraphicEq.MIN_DB, TenBandGraphicEq.MAX_DB),
        bandsDb = List(TenBandGraphicEq.BAND_COUNT) { idx ->
            bandsDb.getOrElse(idx) { 0f }.coerceIn(TenBandGraphicEq.MIN_DB, TenBandGraphicEq.MAX_DB)
        }
    )

    companion object {
        fun flat(): EqStageSettings = EqStageSettings()
    }
}

@Immutable
data class SavedEqPairFile(
    val fileName: String,
    val preEq: EqStageSettings,
    val postEq: EqStageSettings,
    val updatedAtMs: Long
)
