package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.RealTimeFftAnalyzer
import com.example.audio.SpectrumSnapshot
import com.example.model.AnalyzerDisplayMode
import com.example.model.FrequencyRangeMode
import com.example.model.NotePitchHelper
import com.example.ui.theme.GridHairline
import com.example.ui.theme.GridSubtle
import com.example.ui.theme.MonoTelemetryStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.TelemetryGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.ln

@Composable
fun SpectrumAnalyzerPanel(
    title: String,
    subtitleTag: String,
    snapshot: SpectrumSnapshot,
    accentColor: Color,
    peakHoldColor: Color,
    displayMode: AnalyzerDisplayMode,
    freqRangeMode: FrequencyRangeMode,
    peakHoldEnabled: Boolean,
    isEngineRunning: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    aWeightingEnabled: Boolean = false
) {
    val activeAWeight = aWeightingEnabled || snapshot.isAWeighted
    val dbUnit = if (activeAWeight) "dBA" else "dB"
    val hasSignal = isEngineRunning && snapshot.peakFreqHz > 0f && snapshot.peakLevelDb > -78f
    val peakFreqText = if (hasSignal) NotePitchHelper.formatFrequency(snapshot.peakFreqHz) else "-- Hz"
    val peakNoteText = if (hasSignal) NotePitchHelper.formatNote(snapshot.peakFreqHz) else "--"
    val peakDbText = if (hasSignal) String.format(java.util.Locale.US, "%.1f %s", snapshot.peakLevelDb, dbUnit) else "-∞ $dbUnit"
    val rmsText = if (isEngineRunning) String.format(java.util.Locale.US, "RMS %.0f %s", snapshot.rmsDb, dbUnit) else if (activeAWeight) "IDLE · dBA" else "IDLE"

    Column(
        modifier = modifier
            .testTag(testTag)
            .clip(RoundedCornerShape(14.dp))
            .background(StudioSurface)
            .border(1.dp, GridHairline, RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        // Instrument Header Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (isEngineRunning) accentColor else TextMuted)
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.7.sp
                    ),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(accentColor.copy(alpha = 0.14f))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = subtitleTag,
                        style = MonoTelemetryStyle.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                        color = accentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (activeAWeight) {
                    Spacer(Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(TelemetryGreen.copy(alpha = 0.16f))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "A-WT",
                            style = MonoTelemetryStyle.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
                            color = TelemetryGreen,
                            maxLines = 1
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "$peakFreqText · $peakNoteText · $peakDbText",
                    style = MonoTelemetryStyle.copy(fontSize = 10.sp),
                    color = if (hasSignal) accentColor else TextSecondary,
                    maxLines = 1
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = rmsText,
                    style = MonoTelemetryStyle.copy(fontSize = 10.sp),
                    color = TextMuted,
                    maxLines = 1
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        // Oscilloscope / Spectrum Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF06080C))
                .border(1.dp, GridSubtle, RoundedCornerShape(8.dp))
        ) {
            SpectrumPlotCanvas(
                snapshot = snapshot,
                accentColor = accentColor,
                peakHoldColor = peakHoldColor,
                displayMode = displayMode,
                freqRangeMode = freqRangeMode,
                peakHoldEnabled = peakHoldEnabled,
                aWeightingEnabled = activeAWeight,
                isEngineRunning = isEngineRunning,
                modifier = Modifier.fillMaxSize()
            )

            if (!isEngineRunning) {
                Text(
                    text = "Tap Start DSP to stream live audio spectrum",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }
    }
}

@Composable
private fun SpectrumPlotCanvas(
    snapshot: SpectrumSnapshot,
    accentColor: Color,
    peakHoldColor: Color,
    displayMode: AnalyzerDisplayMode,
    freqRangeMode: FrequencyRangeMode,
    peakHoldEnabled: Boolean,
    aWeightingEnabled: Boolean,
    isEngineRunning: Boolean,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val labelTextSizePx = with(density) { 9.5.sp.toPx() }
    val axisLabelPaint = remember(labelTextSizePx) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TextMuted.toArgb()
            textSize = labelTextSizePx
            typeface = Typeface.MONOSPACE
        }
    }
    val peakTagPaint = remember(labelTextSizePx, accentColor) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor.toArgb()
            textSize = labelTextSizePx
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
    }

    val minHz = freqRangeMode.effectiveMinHz(aWeightingEnabled)
    val maxHz = freqRangeMode.effectiveMaxHz(aWeightingEnabled)

    val freqTicks = remember(freqRangeMode, aWeightingEnabled) {
        when {
            freqRangeMode == FrequencyRangeMode.FULL_20_20K -> listOf(
                20f to "20",
                50f to "50",
                100f to "100",
                200f to "200",
                500f to "500",
                1000f to "1k",
                2000f to "2k",
                5000f to "5k",
                10000f to "10k",
                20000f to "20k"
            )
            aWeightingEnabled -> listOf(
                20f to "20",
                50f to "50",
                100f to "100",
                200f to "200",
                500f to "500",
                1000f to "1k",
                2000f to "2k",
                5000f to "5k"
            )
            else -> listOf(
                60f to "60",
                100f to "100",
                200f to "200",
                500f to "500",
                1000f to "1k",
                2000f to "2k",
                5000f to "5k"
            )
        }
    }
    val dbTicks = remember { listOf(0, -15, -30, -45, -60, -75, -90) }

    Canvas(modifier = modifier) {
        val leftPad = with(density) { 28.dp.toPx() }
        val rightPad = with(density) { 10.dp.toPx() }
        val topPad = with(density) { 8.dp.toPx() }
        val bottomPad = with(density) { 18.dp.toPx() }

        val plotW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
        val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

        val minDb = RealTimeFftAnalyzer.MIN_DB
        val maxDb = RealTimeFftAnalyzer.MAX_DB
        val minLog = ln(minHz.toDouble())
        val maxLog = ln(maxHz.toDouble())

        fun dbToY(db: Float): Float {
            val norm = ((db - minDb) / (maxDb - minDb)).coerceIn(0f, 1f)
            return topPad + plotH * (1f - norm)
        }

        fun freqToX(hz: Float): Float {
            val clamped = hz.coerceIn(minHz, maxHz)
            val norm = ((ln(clamped.toDouble()) - minLog) / (maxLog - minLog)).toFloat()
            return leftPad + norm * plotW
        }

        // 1. Horizontal dB Grid Lines + Labels
        axisLabelPaint.textAlign = Paint.Align.RIGHT
        for (db in dbTicks) {
            val y = dbToY(db.toFloat())
            drawLine(
                color = if (db == 0 || db == -90) GridHairline else GridSubtle,
                start = Offset(leftPad, y),
                end = Offset(leftPad + plotW, y),
                strokeWidth = 1f
            )
            drawContext.canvas.nativeCanvas.drawText(
                "$db",
                leftPad - 4f,
                y + labelTextSizePx * 0.35f,
                axisLabelPaint
            )
        }

        // 2. Vertical Log-Frequency Grid Lines + Labels
        axisLabelPaint.textAlign = Paint.Align.CENTER
        for ((hz, label) in freqTicks) {
            val x = freqToX(hz)
            drawLine(
                color = GridSubtle,
                start = Offset(x, topPad),
                end = Offset(x, topPad + plotH),
                strokeWidth = 1f
            )
            drawContext.canvas.nativeCanvas.drawText(
                label,
                x,
                topPad + plotH + labelTextSizePx + 4f,
                axisLabelPaint
            )
        }

        if (!isEngineRunning) return@Canvas

        // 3. 1/3-Octave Bars (Bars or Hybrid Mode)
        if (displayMode == AnalyzerDisplayMode.BARS || displayMode == AnalyzerDisplayMode.HYBRID) {
            val bars = snapshot.bandDb
            val barCount = bars.size
            val slotW = plotW / barCount
            val barW = (slotW * 0.72f).coerceAtLeast(2f)
            val barAlpha = if (displayMode == AnalyzerDisplayMode.HYBRID) 0.34f else 0.85f
            val barBrush = Brush.verticalGradient(
                colors = listOf(
                    accentColor.copy(alpha = barAlpha),
                    accentColor.copy(alpha = barAlpha * 0.25f)
                ),
                startY = topPad,
                endY = topPad + plotH
            )
            for (i in 0 until barCount) {
                val barY = dbToY(bars[i])
                val barH = (topPad + plotH - barY).coerceAtLeast(1f)
                val x = leftPad + i * slotW + (slotW - barW) * 0.5f
                drawRoundRect(
                    brush = barBrush,
                    topLeft = Offset(x, barY),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(2f, 2f)
                )
            }
        }

        // 4. Smooth High-Res Trace + Area Fill (Trace or Hybrid Mode)
        val trace = snapshot.traceDb
        if ((displayMode == AnalyzerDisplayMode.TRACE || displayMode == AnalyzerDisplayMode.HYBRID) && trace.size >= 2) {
            val linePath = Path()
            val fillPath = Path()
            val stepX = plotW / (trace.size - 1)

            for (i in trace.indices) {
                val x = leftPad + i * stepX
                val y = dbToY(trace[i])
                if (i == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, topPad + plotH)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }
            fillPath.lineTo(leftPad + plotW, topPad + plotH)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.28f),
                        accentColor.copy(alpha = 0.02f)
                    ),
                    startY = topPad,
                    endY = topPad + plotH
                )
            )
            drawPath(
                path = linePath,
                color = accentColor,
                style = Stroke(
                    width = with(density) { 1.8.dp.toPx() },
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }

        // 5. Peak Hold Trace
        val peaks = snapshot.peakHoldDb
        if (peakHoldEnabled && peaks.size >= 2) {
            val peakPath = Path()
            val stepX = plotW / (peaks.size - 1)
            for (i in peaks.indices) {
                val x = leftPad + i * stepX
                val y = dbToY(peaks[i])
                if (i == 0) peakPath.moveTo(x, y) else peakPath.lineTo(x, y)
            }
            drawPath(
                path = peakPath,
                color = peakHoldColor.copy(alpha = 0.78f),
                style = Stroke(
                    width = with(density) { 1.1.dp.toPx() },
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }

        // 6. Live Peak Crosshair Dot
        if (snapshot.peakFreqHz >= minHz &&
            snapshot.peakFreqHz <= maxHz &&
            snapshot.peakLevelDb > -78f
        ) {
            val px = freqToX(snapshot.peakFreqHz)
            val py = dbToY(snapshot.peakLevelDb)
            drawCircle(
                color = ObsidianBg,
                radius = with(density) { 4.5.dp.toPx() },
                center = Offset(px, py)
            )
            drawCircle(
                color = peakHoldColor,
                radius = with(density) { 3.dp.toPx() },
                center = Offset(px, py)
            )
            peakTagPaint.textAlign = if (px > leftPad + plotW * 0.72f) Paint.Align.RIGHT else Paint.Align.LEFT
            val labelX = if (px > leftPad + plotW * 0.72f) px - 8f else px + 8f
            drawContext.canvas.nativeCanvas.drawText(
                NotePitchHelper.formatFrequency(snapshot.peakFreqHz),
                labelX,
                (py - 6f).coerceAtLeast(topPad + labelTextSizePx),
                peakTagPaint
            )
        }
    }
}
