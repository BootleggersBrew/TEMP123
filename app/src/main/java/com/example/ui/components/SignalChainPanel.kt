package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.EqPreset
import com.example.audio.TenBandGraphicEq
import com.example.model.Oc5Instrument
import com.example.model.Oc5Mode
import com.example.model.Oc5Settings
import com.example.model.SavedOc5File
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
import com.example.viewmodel.OctaveDriveUiState
import kotlin.math.roundToInt

enum class SignalChainNode {
    MUSTANG_INPUT,
    GRAPHIC_EQ,
    OCTAVE_ENGINE,
    OC5_OCTAVE,
    POST_GRAPHIC_EQ,
    AUDIO_OUTPUT
}

/**
 * Fender Tone-inspired interactive Signal Chain & Effects card:
 * Shows live audio flow from Fender Mustang Micro Plus -> Pre-Octave MXR M108S ->
 * OctaveDrive DSP Engine -> Post-Octave MXR M108S -> Audio Output, with interactive pedal inspection below.
 */
@Composable
fun SignalChainAndEffectsCard(
    state: OctaveDriveUiState,
    selectedNode: SignalChainNode,
    onSelectNode: (SignalChainNode) -> Unit,
    onToggleEq: () -> Unit,
    onEqGainChange: (Float) -> Unit,
    onEqVolumeChange: (Float) -> Unit,
    onEqBandChange: (Int, Float) -> Unit,
    onApplyEqPreset: (EqPreset) -> Unit,
    onResetEq: () -> Unit,
    onTogglePostEq: () -> Unit,
    onPostEqGainChange: (Float) -> Unit,
    onPostEqVolumeChange: (Float) -> Unit,
    onPostEqBandChange: (Int, Float) -> Unit,
    onApplyPostEqPreset: (EqPreset) -> Unit,
    onResetPostEq: () -> Unit,
    onNewEqPair: () -> Unit,
    onSaveEqPair: () -> Unit,
    onSaveEqPairAs: (String) -> Unit,
    onOpenEqPair: (String) -> Unit,
    onDeleteSavedEqPair: (String) -> Unit,
    onClearEqPairStatus: () -> Unit,
    onToggleOc5Enabled: () -> Unit,
    onOc5ModeChange: (Oc5Mode) -> Unit,
    onOc5InstrumentChange: (Oc5Instrument) -> Unit,
    onOc5DirectChange: (Float) -> Unit,
    onOc5Plus1Change: (Float) -> Unit,
    onOc5Minus1Change: (Float) -> Unit,
    onOc5Minus2Change: (Float) -> Unit,
    onOc5RangeChange: (Float) -> Unit,
    onResetOc5: () -> Unit,
    onNewOc5: () -> Unit,
    onSaveOc5: () -> Unit,
    onSaveOc5As: (String) -> Unit,
    onOpenOc5: (String) -> Unit,
    onDeleteSavedOc5: (String) -> Unit,
    onClearOc5Status: () -> Unit,
    onInputGainChange: (Float) -> Unit,
    onWetMixChange: (Float) -> Unit,
    onMonitorOutputChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val pulseTransition = rememberInfiniteTransition(label = "signal_pulse")
    val pulsePhase by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "cable_pulse_phase"
    )

    val activeInputName = state.hardware.activeInput?.productName ?: "Mustang Micro Plus"
    val activeOutputName = state.hardware.outputDevices.firstOrNull {
        it.id == state.hardware.selectedOutputId
    }?.productName ?: "System Output"

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("signal_chain_effects_card")
            .clip(RoundedCornerShape(14.dp))
            .background(StudioSurfaceElevated)
            .border(1.dp, GridHairline, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Section Header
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
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(SourceCyan.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Equalizer,
                        contentDescription = "Signal Chain & Effects",
                        tint = SourceCyan,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Signal Chain & Effects",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = if (state.dsp.isRunning) {
                            "LIVE SIGNAL PATH · Tap any block to inspect or edit"
                        } else {
                            "SIGNAL ROUTING · Tap any block to inspect or edit"
                        },
                        style = MonoTelemetryStyle.copy(fontSize = 10.sp),
                        color = if (state.dsp.isRunning) TelemetryGreen else TextSecondary
                    )
                }
            }
        }

        // Fender Tone-style Interactive Pedalboard Signal Path
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF0A0D13), Color(0xFF111621))
                    )
                )
                .border(1.dp, GridHairline, RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 1. Fender Mustang Micro Plus Input Block
                ChainHardwareBlock(
                    title = "MUSTANG",
                    subtitle = "MICRO+",
                    statusText = if (state.hardware.hasMustangOrUsbInput) "USB-C" else "INPUT",
                    accentColor = if (state.hardware.hasMustangOrUsbInput) TelemetryGreen else SourceCyan,
                    selected = selectedNode == SignalChainNode.MUSTANG_INPUT,
                    active = true,
                    onClick = { onSelectNode(SignalChainNode.MUSTANG_INPUT) },
                    testTag = "chain_node_mustang"
                ) {
                    Icon(
                        imageVector = Icons.Default.Usb,
                        contentDescription = "Fender Mustang Micro Plus USB-C",
                        tint = if (state.hardware.hasMustangOrUsbInput) TelemetryGreen else SourceCyan,
                        modifier = Modifier.size(20.dp)
                    )
                }

                PatchCableConnector(
                    color = SourceCyan,
                    isStreaming = state.dsp.isRunning,
                    pulsePhase = pulsePhase
                )

                // 2. Pre-Octave MXR M108S 10-Band Graphic Equalizer Pedal Block
                ChainHardwareBlock(
                    title = "PRE EQ",
                    subtitle = "M108S #1",
                    statusText = if (state.eqEnabled) "ON" else "BYPASS",
                    accentColor = if (state.eqEnabled) SourceCyanGlow else TextMuted,
                    selected = selectedNode == SignalChainNode.GRAPHIC_EQ,
                    active = state.eqEnabled,
                    onClick = { onSelectNode(SignalChainNode.GRAPHIC_EQ) },
                    testTag = "chain_node_eq"
                ) {
                    MiniEqCurvePreview(
                        bandsDb = state.eqBandsDb,
                        enabled = state.eqEnabled,
                        barColor = SourceCyanGlow,
                        modifier = Modifier
                            .width(46.dp)
                            .height(22.dp)
                    )
                }

                PatchCableConnector(
                    color = if (state.eqEnabled) SourceCyanGlow else TextMuted,
                    isStreaming = state.dsp.isRunning,
                    pulsePhase = pulsePhase
                )

                // 3. OctaveDrive Processing Engine Block
                ChainHardwareBlock(
                    title = "OCTAVEDRIVE",
                    subtitle = String.format(
                        java.util.Locale.US,
                        "%s%.2f OCT",
                        if (state.activeOctaveShift >= 0f) "+" else "",
                        state.activeOctaveShift
                    ),
                    statusText = if (state.isAccelOverrideActive) "ACCEL" else "SPEED",
                    accentColor = if (state.isAccelOverrideActive) TelemetryGreen else ResultantAmber,
                    selected = selectedNode == SignalChainNode.OCTAVE_ENGINE,
                    active = true,
                    onClick = { onSelectNode(SignalChainNode.OCTAVE_ENGINE) },
                    testTag = "chain_node_octave"
                ) {
                    Icon(
                        imageVector = if (state.isAccelOverrideActive) Icons.Default.Speed else Icons.Default.Tune,
                        contentDescription = "OctaveDrive octave engine",
                        tint = if (state.isAccelOverrideActive) TelemetryGreen else ResultantAmber,
                        modifier = Modifier.size(20.dp)
                    )
                }

                PatchCableConnector(
                    color = ResultantAmber,
                    isStreaming = state.dsp.isRunning,
                    pulsePhase = pulsePhase
                )

                // 4. Boss OC-5 Octave Pedal Block (between OctaveDrive Engine and Post-EQ)
                val oc5 = state.oc5Settings
                val oc5Accent = if (oc5.enabled) Color(0xFFD9822B) else TextMuted
                ChainHardwareBlock(
                    title = "OC-5",
                    subtitle = "OCTAVE",
                    statusText = if (oc5.enabled) oc5.mode.label else "BYPASS",
                    accentColor = oc5Accent,
                    selected = selectedNode == SignalChainNode.OC5_OCTAVE,
                    active = oc5.enabled,
                    onClick = { onSelectNode(SignalChainNode.OC5_OCTAVE) },
                    testTag = "chain_node_oc5"
                ) {
                    MiniOc5Preview(
                        settings = oc5,
                        accentColor = oc5Accent,
                        modifier = Modifier
                            .width(46.dp)
                            .height(22.dp)
                    )
                }

                PatchCableConnector(
                    color = oc5Accent,
                    isStreaming = state.dsp.isRunning,
                    pulsePhase = pulsePhase
                )

                // 5. Post-Octave MXR M108S 10-Band Graphic Equalizer Pedal Block
                ChainHardwareBlock(
                    title = "POST EQ",
                    subtitle = "M108S #2",
                    statusText = if (state.postEqEnabled) "ON" else "BYPASS",
                    accentColor = if (state.postEqEnabled) ResultantAmber else TextMuted,
                    selected = selectedNode == SignalChainNode.POST_GRAPHIC_EQ,
                    active = state.postEqEnabled,
                    onClick = { onSelectNode(SignalChainNode.POST_GRAPHIC_EQ) },
                    testTag = "chain_node_post_eq"
                ) {
                    MiniEqCurvePreview(
                        bandsDb = state.postEqBandsDb,
                        enabled = state.postEqEnabled,
                        barColor = ResultantAmber,
                        modifier = Modifier
                            .width(46.dp)
                            .height(22.dp)
                    )
                }

                PatchCableConnector(
                    color = if (state.postEqEnabled) ResultantAmber else TelemetryGreen,
                    isStreaming = state.dsp.isRunning && state.monitorOutputEnabled,
                    pulsePhase = pulsePhase
                )

                // 6. Audio Output Stage Block
                ChainHardwareBlock(
                    title = "AUDIO OUT",
                    subtitle = if (state.monitorOutputEnabled) "VOL ${state.activeOutputVolumePercent.roundToInt()}%" else "MUTED",
                    statusText = if (state.monitorOutputEnabled) "LIVE" else "OFF",
                    accentColor = if (state.monitorOutputEnabled) TelemetryGreen else ClipRed,
                    selected = selectedNode == SignalChainNode.AUDIO_OUTPUT,
                    active = state.monitorOutputEnabled,
                    onClick = { onSelectNode(SignalChainNode.AUDIO_OUTPUT) },
                    testTag = "chain_node_output"
                ) {
                    Icon(
                        imageVector = Icons.Default.Headphones,
                        contentDescription = "Audio output stage",
                        tint = if (state.monitorOutputEnabled) TelemetryGreen else ClipRed,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Interactive Node Stage (Pre-EQ M108S, Post-EQ M108S, or Selected Node Inspector)
        when (selectedNode) {
            SignalChainNode.GRAPHIC_EQ -> {
                M108SEqualizerPedal(
                    enabled = state.eqEnabled,
                    gainDb = state.eqGainDb,
                    volumeDb = state.eqVolumeDb,
                    bandsDb = state.eqBandsDb,
                    onToggleEnabled = onToggleEq,
                    onGainChange = onEqGainChange,
                    onVolumeChange = onEqVolumeChange,
                    onBandChange = onEqBandChange,
                    onApplyPreset = onApplyEqPreset,
                    onResetEq = onResetEq,
                    title = "M108S #1 · PRE-OCTAVE 10-BAND EQ",
                    placementSubtitle = "Mustang Micro+ → Pre-EQ → OctaveDrive (Source FFT)",
                    accentColor = SourceCyan,
                    accentGlowColor = SourceCyanGlow,
                    pedalTestTag = "mxr_m108s_eq_pedal",
                    testTagPrefix = "eq",
                    fileToolbar = {
                        EqPairFileToolbar(
                            tagKey = "eq_pair",
                            accentColor = SourceCyan,
                            activeFileName = state.activeEqPairFileName,
                            hasUnsavedChanges = state.hasUnsavedEqPairChanges,
                            savedFiles = state.savedEqPairFiles,
                            statusMessage = state.eqPairFileStatusMessage,
                            onNewEqPair = onNewEqPair,
                            onSaveEqPair = onSaveEqPair,
                            onSaveEqPairAs = onSaveEqPairAs,
                            onOpenEqPair = onOpenEqPair,
                            onDeleteSavedEqPair = onDeleteSavedEqPair,
                            onClearStatus = onClearEqPairStatus
                        )
                    }
                )
            }

            SignalChainNode.OC5_OCTAVE -> {
                BossOc5Pedal(
                    settings = state.oc5Settings,
                    activeFileName = state.activeOc5FileName,
                    hasUnsavedChanges = state.hasUnsavedOc5Changes,
                    savedFiles = state.savedOc5Files,
                    statusMessage = state.oc5FileStatusMessage,
                    onToggleEnabled = onToggleOc5Enabled,
                    onModeChange = onOc5ModeChange,
                    onInstrumentChange = onOc5InstrumentChange,
                    onDirectLevelChange = onOc5DirectChange,
                    onPlus1LevelChange = onOc5Plus1Change,
                    onMinus1LevelChange = onOc5Minus1Change,
                    onMinus2LevelChange = onOc5Minus2Change,
                    onRangeLevelChange = onOc5RangeChange,
                    onResetOc5 = onResetOc5,
                    onNewOc5 = onNewOc5,
                    onSaveOc5 = onSaveOc5,
                    onSaveOc5As = onSaveOc5As,
                    onOpenOc5 = onOpenOc5,
                    onDeleteSavedOc5 = onDeleteSavedOc5,
                    onClearStatus = onClearOc5Status
                )
            }

            SignalChainNode.POST_GRAPHIC_EQ -> {
                M108SEqualizerPedal(
                    enabled = state.postEqEnabled,
                    gainDb = state.postEqGainDb,
                    volumeDb = state.postEqVolumeDb,
                    bandsDb = state.postEqBandsDb,
                    onToggleEnabled = onTogglePostEq,
                    onGainChange = onPostEqGainChange,
                    onVolumeChange = onPostEqVolumeChange,
                    onBandChange = onPostEqBandChange,
                    onApplyPreset = onApplyPostEqPreset,
                    onResetEq = onResetPostEq,
                    title = "M108S #2 · POST-OCTAVE 10-BAND EQ",
                    placementSubtitle = "OctaveDrive → Post-EQ → Audio Out (Resultant FFT)",
                    accentColor = ResultantAmber,
                    accentGlowColor = ResultantAmber,
                    pedalTestTag = "mxr_m108s_post_eq_pedal",
                    testTagPrefix = "post_eq",
                    fileToolbar = {
                        EqPairFileToolbar(
                            tagKey = "post_eq_pair",
                            accentColor = ResultantAmber,
                            activeFileName = state.activeEqPairFileName,
                            hasUnsavedChanges = state.hasUnsavedEqPairChanges,
                            savedFiles = state.savedEqPairFiles,
                            statusMessage = state.eqPairFileStatusMessage,
                            onNewEqPair = onNewEqPair,
                            onSaveEqPair = onSaveEqPair,
                            onSaveEqPairAs = onSaveEqPairAs,
                            onOpenEqPair = onOpenEqPair,
                            onDeleteSavedEqPair = onDeleteSavedEqPair,
                            onClearStatus = onClearEqPairStatus
                        )
                    }
                )
            }

            SignalChainNode.MUSTANG_INPUT -> {
                ChainNodeInspectorCard(
                    title = "Fender Mustang Micro Plus (Input Stage)",
                    badge = if (state.hardware.hasMustangOrUsbInput) "USB-C LOCKED" else "FALLBACK INPUT",
                    accentColor = if (state.hardware.hasMustangOrUsbInput) TelemetryGreen else SourceCyan
                ) {
                    Text(
                        text = "Active Interface: $activeInputName",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Feeds raw guitar audio into Pre-EQ M108S #1 before OctaveDrive.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Pre-EQ Input Trim", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Text(
                            String.format(java.util.Locale.US, "%.2fx", state.inputGain),
                            style = MonoTelemetryStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                            color = SourceCyan
                        )
                    }
                    Slider(
                        value = state.inputGain,
                        onValueChange = onInputGainChange,
                        valueRange = 0.25f..3.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = SourceCyan,
                            activeTrackColor = SourceCyan,
                            inactiveTrackColor = ObsidianBg
                        )
                    )
                }
            }

            SignalChainNode.OCTAVE_ENGINE -> {
                ChainNodeInspectorCard(
                    title = "OctaveDrive Pitch Engine",
                    badge = String.format(java.util.Locale.US, "%.2fx RATIO", state.pitchRatio),
                    accentColor = if (state.isAccelOverrideActive) TelemetryGreen else ResultantAmber
                ) {
                    Text(
                        text = String.format(
                            java.util.Locale.US,
                            "Speed Curve: %+.2f Oct · Accel Trim: %+.1f st → Output: %+.2f Oct",
                            state.baseSpeedOctaveShift,
                            state.accelSemitoneOffset,
                            state.activeOctaveShift
                        ),
                        style = MonoTelemetryStyle.copy(fontSize = 11.sp),
                        color = TextPrimary
                    )
                }
            }

            SignalChainNode.AUDIO_OUTPUT -> {
                ChainNodeInspectorCard(
                    title = "Audio Output Stage",
                    badge = if (state.monitorOutputEnabled) "MONITOR ON" else "MUTED",
                    accentColor = if (state.monitorOutputEnabled) TelemetryGreen else ClipRed
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeOutputName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = String.format(
                                    java.util.Locale.US,
                                    "Speed Curve Z-Axis Volume: %d%% · Streams Post-EQ audio to output.",
                                    state.activeOutputVolumePercent.roundToInt()
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = state.monitorOutputEnabled,
                            onCheckedChange = onMonitorOutputChange,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ObsidianBg,
                                checkedTrackColor = TelemetryGreen
                            ),
                            modifier = Modifier.testTag("audio_output_stage_switch")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChainHardwareBlock(
    title: String,
    subtitle: String,
    statusText: String,
    accentColor: Color,
    selected: Boolean,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String,
    centerGraphic: @Composable () -> Unit
) {
    val blockBrush = Brush.verticalGradient(
        colors = if (selected) {
            listOf(Color(0xFF283244), Color(0xFF1A202C))
        } else {
            listOf(Color(0xFF1B212D), Color(0xFF131720))
        }
    )

    Column(
        modifier = Modifier
            .width(96.dp)
            .testTag(testTag)
            .clip(RoundedCornerShape(12.dp))
            .background(blockBrush)
            .border(
                width = if (selected) 1.8.dp else 1.dp,
                color = if (selected) accentColor else GridHairline,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (active) accentColor else TextMuted.copy(alpha = 0.4f))
            )
            Text(
                text = statusText,
                style = MonoTelemetryStyle.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
                color = if (active) accentColor else TextMuted
            )
        }

        Box(
            modifier = Modifier.height(26.dp),
            contentAlignment = Alignment.Center
        ) {
            centerGraphic()
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = title,
                style = MonoTelemetryStyle.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MonoTelemetryStyle.copy(fontSize = 8.5.sp),
                color = if (selected) accentColor else TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PatchCableConnector(
    color: Color,
    isStreaming: Boolean,
    pulsePhase: Float
) {
    Canvas(
        modifier = Modifier
            .width(26.dp)
            .height(24.dp)
    ) {
        val cy = size.height * 0.5f
        // Patch cable jacket
        drawLine(
            color = color.copy(alpha = if (isStreaming) 0.55f else 0.3f),
            start = Offset(0f, cy),
            end = Offset(size.width, cy),
            strokeWidth = 4f,
            cap = StrokeCap.Round,
            pathEffect = if (isStreaming) null else PathEffect.dashPathEffect(floatArrayOf(5f, 4f), 0f)
        )
        // Plug collars at both ends
        drawLine(
            color = Color(0xFF7B8598),
            start = Offset(0f, cy),
            end = Offset(4f, cy),
            strokeWidth = 7f
        )
        drawLine(
            color = Color(0xFF7B8598),
            start = Offset(size.width - 4f, cy),
            end = Offset(size.width, cy),
            strokeWidth = 7f
        )
        // Animated live signal dot when DSP is active
        if (isStreaming) {
            val dotX = 4f + pulsePhase * (size.width - 8f)
            drawCircle(
                color = color,
                radius = 4f,
                center = Offset(dotX, cy)
            )
        }
    }
}

@Composable
private fun MiniEqCurvePreview(
    bandsDb: List<Float>,
    enabled: Boolean,
    barColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val count = TenBandGraphicEq.BAND_COUNT
        val slotW = size.width / count
        val barW = (slotW * 0.65f).coerceAtLeast(2f)
        val cy = size.height * 0.5f

        drawLine(
            color = GridHairline,
            start = Offset(0f, cy),
            end = Offset(size.width, cy),
            strokeWidth = 1f
        )

        for (i in 0 until count) {
            val db = bandsDb.getOrElse(i) { 0f }
            val norm = (db / TenBandGraphicEq.MAX_DB).coerceIn(-1f, 1f)
            val x = i * slotW + (slotW - barW) * 0.5f
            val h = (kotlin.math.abs(norm) * (size.height * 0.45f)).coerceAtLeast(2f)
            val topY = if (norm >= 0f) cy - h else cy
            drawRect(
                color = if (enabled) barColor else TextMuted.copy(alpha = 0.45f),
                topLeft = Offset(x, topY),
                size = androidx.compose.ui.geometry.Size(barW, h)
            )
        }
    }
}

@Composable
private fun MiniOc5Preview(
    settings: Oc5Settings,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val levels = listOf(
            settings.directLevel,
            if (settings.mode == Oc5Mode.POLY) settings.octPlus1Level else 0f,
            settings.octMinus1Level,
            settings.octMinus2Level
        )
        val slotW = size.width / levels.size
        val barW = (slotW * 0.55f).coerceAtLeast(3f)
        for (i in levels.indices) {
            val lvl = levels[i].coerceIn(0f, 1f)
            val x = i * slotW + (slotW - barW) * 0.5f
            val h = (lvl * size.height * 0.85f).coerceAtLeast(2.5f)
            val topY = size.height - h
            drawRect(
                color = if (settings.enabled) accentColor else TextMuted.copy(alpha = 0.45f),
                topLeft = Offset(x, topY),
                size = androidx.compose.ui.geometry.Size(barW, h)
            )
        }
    }
}

@Composable
private fun ChainNodeInspectorCard(
    title: String,
    badge: String,
    accentColor: Color,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(StudioSurface)
            .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(accentColor.copy(alpha = 0.16f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = badge,
                    style = MonoTelemetryStyle.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                    color = accentColor
                )
            }
        }
        content()
    }
}
