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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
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
import com.example.model.Oc5Instrument
import com.example.model.Oc5Mode
import com.example.model.Oc5Settings
import com.example.model.SavedOc5File
import com.example.ui.theme.ClipRed
import com.example.ui.theme.GridHairline
import com.example.ui.theme.MonoTelemetryStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ResultantAmber
import com.example.ui.theme.ResultantAmberGlow
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TelemetryGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val BossBronzeLight = Color(0xFF3A251D)
private val BossBronzeMid = Color(0xFF281913)
private val BossBronzeDark = Color(0xFF19100C)
private val BossCopperAccent = Color(0xFFD9822B)
private val BossCreamInk = Color(0xFFF3E6D3)

/**
 * Interactive octave stompbox modeled after the Boss OC-5 Octave guitar pedal:
 * - Signature espresso-bronze metal chassis with glowing CHECK LED and hinged footswitch pad
 * - VINTAGE / POLY voicing switch and GUITAR / BASS instrument range selector
 * - Rotary knobs for DIRECT, +1 OCT, -1 OCT, -2 OCT, and RANGE (LOWEST .. FULL)
 * - Persistent file toolbar for New, Save, Save As, and Open (rising numeric/alphabetical sort)
 */
@Composable
fun BossOc5Pedal(
    settings: Oc5Settings,
    activeFileName: String?,
    hasUnsavedChanges: Boolean,
    savedFiles: List<SavedOc5File>,
    statusMessage: String?,
    onToggleEnabled: () -> Unit,
    onModeChange: (Oc5Mode) -> Unit,
    onInstrumentChange: (Oc5Instrument) -> Unit,
    onDirectLevelChange: (Float) -> Unit,
    onPlus1LevelChange: (Float) -> Unit,
    onMinus1LevelChange: (Float) -> Unit,
    onMinus2LevelChange: (Float) -> Unit,
    onRangeLevelChange: (Float) -> Unit,
    onResetOc5: () -> Unit,
    onNewOc5: () -> Unit,
    onSaveOc5: () -> Unit,
    onSaveOc5As: (String) -> Unit,
    onOpenOc5: (String) -> Unit,
    onDeleteSavedOc5: (String) -> Unit,
    onClearStatus: () -> Unit,
    modifier: Modifier = Modifier
) {
    val chassisBrush = Brush.verticalGradient(
        colors = listOf(BossBronzeLight, BossBronzeMid, BossBronzeDark)
    )
    val isPoly = settings.mode == Oc5Mode.POLY

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("boss_oc5_octave_pedal")
            .clip(RoundedCornerShape(14.dp))
            .background(chassisBrush)
            .border(
                width = 1.5.dp,
                color = if (settings.enabled) BossCopperAccent else GridHairline,
                shape = RoundedCornerShape(14.dp)
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Top Plate: Pedal Name, CHECK LED, Reset & Stomp Indicator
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
                        text = "OC-5 · OCTAVE",
                        style = MonoTelemetryStyle.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.0.sp
                        ),
                        color = BossCreamInk
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                if (settings.enabled) BossCopperAccent.copy(alpha = 0.22f)
                                else Color(0xFF2D2522)
                            )
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = if (settings.enabled) settings.mode.label else "BYPASS",
                            style = MonoTelemetryStyle.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                            color = if (settings.enabled) ResultantAmberGlow else TextMuted
                        )
                    }
                }
                Text(
                    text = "OctaveDrive → OC-5 Octave → Post-EQ · Drag knobs vertically, double-tap to reset",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = onResetOc5,
                    modifier = Modifier.testTag("oc5_reset_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Reset OC-5 knobs to default",
                        tint = ResultantAmber
                    )
                }

                // CHECK LED Jewel
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(11.dp)
                            .clip(CircleShape)
                            .background(if (settings.enabled) ClipRed else Color(0xFF3E1C1E))
                            .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                    )
                    Text(
                        text = "CHECK",
                        style = MonoTelemetryStyle.copy(fontSize = 7.5.sp, fontWeight = FontWeight.Bold),
                        color = if (settings.enabled) BossCreamInk else TextMuted
                    )
                }
            }
        }

        // Persistent File Toolbar: New, Save, Save As, Open (sorted rising numeric/alphabetical)
        Oc5FileToolbar(
            activeFileName = activeFileName,
            hasUnsavedChanges = hasUnsavedChanges,
            savedFiles = savedFiles,
            statusMessage = statusMessage,
            onNewOc5 = onNewOc5,
            onSaveOc5 = onSaveOc5,
            onSaveOc5As = onSaveOc5As,
            onOpenOc5 = onOpenOc5,
            onDeleteSavedOc5 = onDeleteSavedOc5,
            onClearStatus = onClearStatus
        )

        // Mode (VINTAGE / POLY) & Instrument (GUITAR / BASS) Switches
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Oc5SegmentedToggle(
                label = "MODE",
                options = Oc5Mode.entries,
                selected = settings.mode,
                optionLabel = { it.label },
                accentColor = ResultantAmber,
                tagPrefix = "oc5_mode",
                onSelect = onModeChange,
                modifier = Modifier.weight(1f)
            )
            Oc5SegmentedToggle(
                label = "INPUT",
                options = Oc5Instrument.entries,
                selected = settings.instrument,
                optionLabel = { it.label },
                accentColor = TelemetryGreen,
                tagPrefix = "oc5_inst",
                onSelect = onInstrumentChange,
                modifier = Modifier.weight(1f)
            )
        }

        // Recessed Knob Deck: DIRECT | +1 OCT | -1 OCT | -2 OCT | RANGE
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF100B09))
                .border(1.dp, BossCopperAccent.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                .padding(horizontal = 8.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Oc5RotaryKnob(
                    label = "DIRECT",
                    valueText = "${(settings.directLevel * 100).roundToInt()}%",
                    value = settings.directLevel,
                    defaultValue = 1.0f,
                    enabled = settings.enabled,
                    accentColor = BossCreamInk,
                    onValueChange = onDirectLevelChange,
                    testTag = "oc5_knob_direct"
                )
                Oc5RotaryKnob(
                    label = "+1 OCT",
                    valueText = if (isPoly) "${(settings.octPlus1Level * 100).roundToInt()}%" else "POLY",
                    value = settings.octPlus1Level,
                    defaultValue = 0.0f,
                    enabled = settings.enabled && isPoly,
                    accentColor = ResultantAmberGlow,
                    onValueChange = onPlus1LevelChange,
                    testTag = "oc5_knob_plus1"
                )
                Oc5RotaryKnob(
                    label = "-1 OCT",
                    valueText = "${(settings.octMinus1Level * 100).roundToInt()}%",
                    value = settings.octMinus1Level,
                    defaultValue = 0.0f,
                    enabled = settings.enabled,
                    accentColor = BossCopperAccent,
                    onValueChange = onMinus1LevelChange,
                    testTag = "oc5_knob_minus1"
                )
                Oc5RotaryKnob(
                    label = "-2 OCT",
                    valueText = "${(settings.octMinus2Level * 100).roundToInt()}%",
                    value = settings.octMinus2Level,
                    defaultValue = 0.0f,
                    enabled = settings.enabled,
                    accentColor = Color(0xFFE06D53),
                    onValueChange = onMinus2LevelChange,
                    testTag = "oc5_knob_minus2"
                )
                Oc5RotaryKnob(
                    label = "RANGE",
                    valueText = when {
                        !isPoly -> "VINT"
                        settings.rangeLevel < 0.08f -> "LOWEST"
                        settings.rangeLevel > 0.92f -> "FULL"
                        else -> "${(settings.rangeLevel * 100).roundToInt()}%"
                    },
                    value = settings.rangeLevel,
                    defaultValue = 0.50f,
                    enabled = settings.enabled && isPoly,
                    accentColor = TelemetryGreen,
                    onValueChange = onRangeLevelChange,
                    testTag = "oc5_knob_range"
                )
            }
        }

        // Classic Boss Hinged Rubber Footswitch Pad
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("oc5_bypass_footswitch")
                .semantics {
                    contentDescription = "Toggle Boss OC-5 Octave pedal bypass"
                    role = Role.Switch
                    selected = settings.enabled
                }
                .clip(RoundedCornerShape(10.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF1F1C1B), Color(0xFF121010))
                    )
                )
                .border(
                    1.5.dp,
                    if (settings.enabled) BossCopperAccent else GridHairline,
                    RoundedCornerShape(10.dp)
                )
                .clickable(onClick = onToggleEnabled)
                .minimumInteractiveComponentSize()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.PowerSettingsNew,
                    contentDescription = null,
                    tint = if (settings.enabled) ResultantAmberGlow else TextMuted,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (settings.enabled) "OCTAVE PEDAL ACTIVE (TAP TO BYPASS)" else "OCTAVE PEDAL BYPASSED (TAP TO ENGAGE)",
                    style = MonoTelemetryStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                    color = if (settings.enabled) BossCreamInk else TextMuted
                )
            }
        }
    }
}

@Composable
private fun <T> Oc5SegmentedToggle(
    label: String,
    options: List<T>,
    selected: T,
    optionLabel: (T) -> String,
    accentColor: Color,
    tagPrefix: String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(Color(0xFF130D0B))
            .border(1.dp, GridHairline, RoundedCornerShape(9.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            style = MonoTelemetryStyle.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
            color = TextMuted
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                val lbl = optionLabel(option)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("${tagPrefix}_${lbl.lowercase()}")
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (isSelected) accentColor else StudioSurfaceElevated)
                        .clickable { onSelect(option) }
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = lbl,
                        style = MonoTelemetryStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                        color = if (isSelected) ObsidianBg else TextSecondary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun Oc5RotaryKnob(
    label: String,
    valueText: String,
    value: Float,
    defaultValue: Float,
    enabled: Boolean,
    accentColor: Color,
    onValueChange: (Float) -> Unit,
    testTag: String
) {
    val latestValue by rememberUpdatedState(value)
    val latestOnChange by rememberUpdatedState(onValueChange)
    val activeArcColor = if (enabled) accentColor else TextMuted.copy(alpha = 0.35f)

    Column(
        modifier = Modifier
            .width(62.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            style = MonoTelemetryStyle.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
            color = if (enabled) BossCreamInk else TextMuted,
            maxLines = 1,
            textAlign = TextAlign.Center
        )

        Box(
            modifier = Modifier
                .size(56.dp)
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    detectTapGestures(
                        onDoubleTap = { latestOnChange(defaultValue) }
                    )
                }
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    detectVerticalDragGestures { change, dragAmount ->
                        change.consume()
                        val delta = -dragAmount / 180f
                        latestOnChange((latestValue + delta).coerceIn(0f, 1f))
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val radius = size.minDimension * 0.40f
                val center = Offset(size.width * 0.5f, size.height * 0.5f)
                val arcTopLeft = Offset(center.x - radius, center.y - radius)
                val arcSize = Size(radius * 2f, radius * 2f)

                // Track arc (135° to 405° -> 270° sweep)
                drawArc(
                    color = GridHairline,
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                )

                // Active dial arc
                val norm = latestValue.coerceIn(0f, 1f)
                drawArc(
                    color = activeArcColor,
                    startAngle = 135f,
                    sweepAngle = 270f * norm,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                )

                // Knurled Boss-style knob body
                val bodyR = radius * 0.78f
                drawCircle(
                    color = Color(0xFF1F1D1C),
                    radius = bodyR,
                    center = center
                )
                drawCircle(
                    color = if (enabled) Color(0xFF6B5D54) else Color(0xFF3A3533),
                    radius = bodyR,
                    center = center,
                    style = Stroke(width = 1.5.dp.toPx())
                )

                // Pointer notch line
                val angleRad = Math.toRadians((135.0 + 270.0 * norm))
                val pStart = Offset(
                    center.x + (bodyR * 0.25f) * cos(angleRad).toFloat(),
                    center.y + (bodyR * 0.25f) * sin(angleRad).toFloat()
                )
                val pEnd = Offset(
                    center.x + (bodyR * 0.88f) * cos(angleRad).toFloat(),
                    center.y + (bodyR * 0.88f) * sin(angleRad).toFloat()
                )
                drawLine(
                    color = if (enabled) BossCreamInk else TextMuted,
                    start = pStart,
                    end = pEnd,
                    strokeWidth = 2.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        Text(
            text = valueText,
            style = MonoTelemetryStyle.copy(fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold),
            color = if (enabled) activeArcColor else TextMuted,
            maxLines = 1,
            textAlign = TextAlign.Center
        )
    }
}
