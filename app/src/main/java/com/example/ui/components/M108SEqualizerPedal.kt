package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.EqPreset
import com.example.audio.TenBandGraphicEq
import com.example.ui.theme.ClipRed
import com.example.ui.theme.GridHairline
import com.example.ui.theme.MonoTelemetryStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ResultantAmber
import com.example.ui.theme.SourceCyan
import com.example.ui.theme.SourceCyanGlow
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TelemetryGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

/**
 * Interactive 10-band graphic equalizer modeled after the MXR M108S Ten Band EQ guitar pedal:
 * - Brushed gunmetal/silver chassis with corner screws and glowing bypass LED
 * - Input GAIN (-12..+12 dB), 10 ISO bands (31.25 Hz..16 kHz), Output VOL (-12..+12 dB)
 * - Illuminated fader caps with vertical drag and double-tap-to-zero detent
 */
@Composable
fun M108SEqualizerPedal(
    enabled: Boolean,
    gainDb: Float,
    volumeDb: Float,
    bandsDb: List<Float>,
    onToggleEnabled: () -> Unit,
    onGainChange: (Float) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onBandChange: (Int, Float) -> Unit,
    onApplyPreset: (EqPreset) -> Unit,
    onResetEq: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = "M108S · 10-BAND GRAPHIC EQ",
    placementSubtitle: String = "Mustang Micro+ → Pre-EQ → OctaveDrive · Double-tap fader to zero",
    accentColor: Color = SourceCyan,
    accentGlowColor: Color = SourceCyanGlow,
    pedalTestTag: String = "mxr_m108s_eq_pedal",
    testTagPrefix: String = "eq",
    fileToolbar: @Composable () -> Unit = {}
) {
    val chassisBrush = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF28303D),
            Color(0xFF1D232E),
            Color(0xFF232A36),
            Color(0xFF181D27)
        )
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag(pedalTestTag)
            .clip(RoundedCornerShape(14.dp))
            .background(chassisBrush)
            .border(
                width = 1.5.dp,
                color = if (enabled) accentColor.copy(alpha = 0.65f) else GridHairline,
                shape = RoundedCornerShape(14.dp)
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Top Chassis Plate: Model Name, Signal Placement Badge, Reset & Bypass LED
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = title,
                        style = MonoTelemetryStyle.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        ),
                        color = TextPrimary
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                if (enabled) accentColor.copy(alpha = 0.18f)
                                else Color(0xFF2D3340)
                            )
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = if (enabled) "ACTIVE" else "BYPASS",
                            style = MonoTelemetryStyle.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                            color = if (enabled) accentGlowColor else TextMuted
                        )
                    }
                }
                Text(
                    text = placementSubtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = onResetEq,
                    modifier = Modifier.testTag("${testTagPrefix}_flatten_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Flatten 10-band EQ to 0 dB",
                        tint = accentColor
                    )
                }

                // Stomp Footswitch + LED Jewel
                Box(
                    modifier = Modifier
                        .testTag("${testTagPrefix}_bypass_footswitch")
                        .semantics {
                            contentDescription = "Toggle 10-band graphic EQ bypass"
                            role = Role.Switch
                            selected = enabled
                        }
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF10141B))
                        .border(
                            1.5.dp,
                            if (enabled) accentColor else GridHairline,
                            RoundedCornerShape(10.dp)
                        )
                        .clickable { onToggleEnabled() }
                        .minimumInteractiveComponentSize()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(if (enabled) accentGlowColor else ClipRed.copy(alpha = 0.35f))
                                .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                        )
                        Icon(
                            imageVector = Icons.Default.PowerSettingsNew,
                            contentDescription = null,
                            tint = if (enabled) TextPrimary else TextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        fileToolbar()

        // Preset Tone Chips Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            EqPreset.entries.forEach { preset ->
                Box(
                    modifier = Modifier
                        .testTag("${testTagPrefix}_preset_${preset.name.lowercase()}")
                        .clip(RoundedCornerShape(7.dp))
                        .background(StudioSurfaceElevated)
                        .border(1.dp, GridHairline, RoundedCornerShape(7.dp))
                        .clickable { onApplyPreset(preset) }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = preset.title,
                        style = MonoTelemetryStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                        color = TextPrimary
                    )
                }
            }
        }

        // 12-Slider Bank: GAIN + 10 ISO Bands + VOL
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF0E1219))
                .border(1.dp, GridHairline, RoundedCornerShape(10.dp))
                .padding(horizontal = 8.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Left dB Reference Scale
                Column(
                    modifier = Modifier
                        .width(30.dp)
                        .height(176.dp)
                        .padding(vertical = 18.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                ) {
                    Text("+12", style = MonoTelemetryStyle.copy(fontSize = 8.5.sp), color = TextMuted)
                    Text("+6", style = MonoTelemetryStyle.copy(fontSize = 8.5.sp), color = TextMuted)
                    Text("0", style = MonoTelemetryStyle.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold), color = TextSecondary)
                    Text("-6", style = MonoTelemetryStyle.copy(fontSize = 8.5.sp), color = TextMuted)
                    Text("-12", style = MonoTelemetryStyle.copy(fontSize = 8.5.sp), color = TextMuted)
                }

                // Input GAIN Slider (M108S left master)
                M108SVerticalFader(
                    label = "GAIN",
                    valueDb = gainDb,
                    ledColor = ResultantAmber,
                    enabled = enabled,
                    onValueChange = onGainChange,
                    testTag = "${testTagPrefix}_fader_gain"
                )

                Spacer(
                    modifier = Modifier
                        .width(1.dp)
                        .height(145.dp)
                        .background(GridHairline)
                )

                // 10 ISO Center Frequency Sliders
                TenBandGraphicEq.BAND_LABELS.forEachIndexed { idx, freqLabel ->
                    val bandDb = bandsDb.getOrElse(idx) { 0f }
                    M108SVerticalFader(
                        label = freqLabel,
                        valueDb = bandDb,
                        ledColor = accentGlowColor,
                        enabled = enabled,
                        onValueChange = { next -> onBandChange(idx, next) },
                        testTag = "${testTagPrefix}_fader_band_$idx"
                    )
                }

                Spacer(
                    modifier = Modifier
                        .width(1.dp)
                        .height(145.dp)
                        .background(GridHairline)
                )

                // Output VOLUME Slider (M108S right master)
                M108SVerticalFader(
                    label = "VOL",
                    valueDb = volumeDb,
                    ledColor = TelemetryGreen,
                    enabled = enabled,
                    onValueChange = onVolumeChange,
                    testTag = "${testTagPrefix}_fader_volume"
                )
            }
        }
    }
}

@Composable
private fun M108SVerticalFader(
    label: String,
    valueDb: Float,
    ledColor: Color,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    testTag: String
) {
    val density = LocalDensity.current
    val latestOnChange by rememberUpdatedState(onValueChange)
    val latestValue by rememberUpdatedState(valueDb)
    val activeLedColor = if (enabled) ledColor else TextMuted.copy(alpha = 0.35f)

    Column(
        modifier = Modifier
            .width(38.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MonoTelemetryStyle.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
            color = if (enabled) TextPrimary else TextMuted,
            maxLines = 1,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(4.dp))

        Box(
            modifier = Modifier
                .width(36.dp)
                .height(136.dp)
                .pointerInput(Unit) {
                    val vPad = with(density) { 10.dp.toPx() }
                    fun yToDb(y: Float): Float {
                        val trackH = (size.height - 2f * vPad).coerceAtLeast(1f)
                        val norm = (1f - ((y - vPad) / trackH)).coerceIn(0f, 1f)
                        val raw = TenBandGraphicEq.MIN_DB +
                            norm * (TenBandGraphicEq.MAX_DB - TenBandGraphicEq.MIN_DB)
                        return (raw * 2f).roundToInt() / 2f
                    }
                    detectTapGestures(
                        onDoubleTap = { latestOnChange(0f) },
                        onTap = { pos -> latestOnChange(yToDb(pos.y)) }
                    )
                }
                .pointerInput(Unit) {
                    val vPad = with(density) { 10.dp.toPx() }
                    detectVerticalDragGestures { change, _ ->
                        change.consume()
                        val trackH = (size.height - 2f * vPad).coerceAtLeast(1f)
                        val norm = (1f - ((change.position.y - vPad) / trackH)).coerceIn(0f, 1f)
                        val raw = TenBandGraphicEq.MIN_DB +
                            norm * (TenBandGraphicEq.MAX_DB - TenBandGraphicEq.MIN_DB)
                        val snapped = (raw * 2f).roundToInt() / 2f
                        latestOnChange(snapped)
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width * 0.5f
                val vPad = with(density) { 10.dp.toPx() }
                val trackH = (size.height - 2f * vPad).coerceAtLeast(1f)

                // Scale ticks (-12, -6, 0, +6, +12)
                for (step in 0..4) {
                    val y = vPad + (trackH / 4f) * step
                    val isCenter = step == 2
                    val tickHalf = if (isCenter) 11f else 7f
                    drawLine(
                        color = if (isCenter) TextSecondary else GridHairline,
                        start = Offset(cx - tickHalf, y),
                        end = Offset(cx + tickHalf, y),
                        strokeWidth = if (isCenter) 2f else 1f
                    )
                }

                // Recessed fader slot
                val slotW = with(density) { 4.dp.toPx() }
                drawRoundRect(
                    color = ObsidianBg,
                    topLeft = Offset(cx - slotW * 0.5f, vPad),
                    size = Size(slotW, trackH),
                    cornerRadius = CornerRadius(slotW * 0.5f, slotW * 0.5f)
                )

                // Illuminated boost/cut fill from 0 dB center
                val zeroY = vPad + trackH * 0.5f
                val norm = ((latestValue - TenBandGraphicEq.MIN_DB) /
                    (TenBandGraphicEq.MAX_DB - TenBandGraphicEq.MIN_DB)).coerceIn(0f, 1f)
                val thumbY = vPad + (1f - norm) * trackH
                val topFillY = minOf(zeroY, thumbY)
                val fillH = kotlin.math.abs(thumbY - zeroY)
                if (fillH > 1f) {
                    drawRect(
                        color = activeLedColor.copy(alpha = 0.45f),
                        topLeft = Offset(cx - slotW * 0.4f, topFillY),
                        size = Size(slotW * 0.8f, fillH)
                    )
                }

                // Signature M108S slider cap with illuminated LED bar inside
                val capW = with(density) { 22.dp.toPx() }
                val capH = with(density) { 13.dp.toPx() }
                drawRoundRect(
                    color = Color(0xFF141820),
                    topLeft = Offset(cx - capW * 0.5f, thumbY - capH * 0.5f),
                    size = Size(capW, capH),
                    cornerRadius = CornerRadius(4f, 4f)
                )
                drawRoundRect(
                    color = Color(0xFF566074),
                    topLeft = Offset(cx - capW * 0.5f, thumbY - capH * 0.5f),
                    size = Size(capW, capH),
                    cornerRadius = CornerRadius(4f, 4f),
                    style = Stroke(width = 1.5f)
                )

                // Illuminated LED pip in slider center
                val pipW = with(density) { 12.dp.toPx() }
                val pipH = with(density) { 3.dp.toPx() }
                drawRoundRect(
                    color = activeLedColor,
                    topLeft = Offset(cx - pipW * 0.5f, thumbY - pipH * 0.5f),
                    size = Size(pipW, pipH),
                    cornerRadius = CornerRadius(2f, 2f)
                )
            }
        }

        Spacer(Modifier.height(2.dp))

        Text(
            text = if (kotlin.math.abs(valueDb) < 0.05f) "0"
            else String.format(java.util.Locale.US, "%+.1f", valueDb),
            style = MonoTelemetryStyle.copy(fontSize = 9.sp, fontWeight = FontWeight.SemiBold),
            color = when {
                !enabled -> TextMuted
                kotlin.math.abs(valueDb) < 0.05f -> TextSecondary
                else -> activeLedColor
            },
            maxLines = 1,
            textAlign = TextAlign.Center
        )
    }
}
