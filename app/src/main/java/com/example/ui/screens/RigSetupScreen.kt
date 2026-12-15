package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.EqPreset
import com.example.location.GpsSignalStatus
import com.example.model.Oc5Instrument
import com.example.model.Oc5Mode
import com.example.ui.components.SignalChainAndEffectsCard
import com.example.ui.components.SignalChainNode
import com.example.ui.theme.ClipRed
import com.example.ui.theme.GridHairline
import com.example.ui.theme.MonoTelemetryStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ResultantAmber
import com.example.ui.theme.SourceCyan
import com.example.ui.theme.SourceCyanMuted
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TelemetryGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.OctaveDriveUiState
import kotlin.math.roundToInt

@Composable
fun RigSetupScreen(
    state: OctaveDriveUiState,
    selectedNode: SignalChainNode,
    onSelectNode: (SignalChainNode) -> Unit,
    onSelectInput: (Int) -> Unit,
    onSelectOutput: (Int?) -> Unit,
    onRefreshDevices: () -> Unit,
    onWetMixChange: (Float) -> Unit,
    onInputGainChange: (Float) -> Unit,
    onMonitorOutputChange: (Boolean) -> Unit,
    onToggleBenchOverride: (Boolean) -> Unit,
    onBenchSpeedChange: (Float) -> Unit,
    onBenchAccelChange: (Float) -> Unit,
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
    onRequestPermissions: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "FX & Setup",
            style = MaterialTheme.typography.headlineSmall,
            color = TextPrimary
        )

        // 0. Fender Tone-inspired Signal Chain & Effects (Mustang Micro+ -> Pre-EQ M108S -> OctaveDrive -> Boss OC-5 -> Post-EQ M108S -> Out)
        SignalChainAndEffectsCard(
            state = state,
            selectedNode = selectedNode,
            onSelectNode = onSelectNode,
            onToggleEq = onToggleEq,
            onEqGainChange = onEqGainChange,
            onEqVolumeChange = onEqVolumeChange,
            onEqBandChange = onEqBandChange,
            onApplyEqPreset = onApplyEqPreset,
            onResetEq = onResetEq,
            onTogglePostEq = onTogglePostEq,
            onPostEqGainChange = onPostEqGainChange,
            onPostEqVolumeChange = onPostEqVolumeChange,
            onPostEqBandChange = onPostEqBandChange,
            onApplyPostEqPreset = onApplyPostEqPreset,
            onResetPostEq = onResetPostEq,
            onNewEqPair = onNewEqPair,
            onSaveEqPair = onSaveEqPair,
            onSaveEqPairAs = onSaveEqPairAs,
            onOpenEqPair = onOpenEqPair,
            onDeleteSavedEqPair = onDeleteSavedEqPair,
            onClearEqPairStatus = onClearEqPairStatus,
            onToggleOc5Enabled = onToggleOc5Enabled,
            onOc5ModeChange = onOc5ModeChange,
            onOc5InstrumentChange = onOc5InstrumentChange,
            onOc5DirectChange = onOc5DirectChange,
            onOc5Plus1Change = onOc5Plus1Change,
            onOc5Minus1Change = onOc5Minus1Change,
            onOc5Minus2Change = onOc5Minus2Change,
            onOc5RangeChange = onOc5RangeChange,
            onResetOc5 = onResetOc5,
            onNewOc5 = onNewOc5,
            onSaveOc5 = onSaveOc5,
            onSaveOc5As = onSaveOc5As,
            onOpenOc5 = onOpenOc5,
            onDeleteSavedOc5 = onDeleteSavedOc5,
            onClearOc5Status = onClearOc5Status,
            onInputGainChange = onInputGainChange,
            onWetMixChange = onWetMixChange,
            onMonitorOutputChange = onMonitorOutputChange
        )

        when (selectedNode) {
            SignalChainNode.MUSTANG_INPUT -> {
                // 1. Fender Mustang Micro Plus USB-C Input Card + Input Trim Gain
                SetupSectionCard(
                    title = "Audio Input (Fender Mustang Micro Plus)",
                    icon = Icons.Default.Usb,
                    accent = if (state.hardware.hasMustangOrUsbInput) TelemetryGreen else SourceCyan,
                    trailingAction = {
                        IconButton(
                            onClick = onRefreshDevices,
                            modifier = Modifier.testTag("refresh_usb_devices")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Rescan USB audio devices",
                                tint = SourceCyan
                            )
                        }
                    }
                ) {
                    if (!state.hardware.hasMustangOrUsbInput) {
                        Text(
                            text = "No USB-C audio interface detected yet. Plug your Fender Mustang Micro Plus into your phone's USB-C port (OTG) for direct digital guitar capture.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Spacer(Modifier.height(6.dp))
                    }

                    state.hardware.allInputDevices.forEach { dev ->
                        val selected = state.hardware.activeInput?.id == dev.id
                        DeviceSelectorRow(
                            name = dev.productName,
                            detail = "${dev.typeLabel} · ${dev.sampleRates.firstOrNull()?.let { "${it / 1000} kHz" } ?: "48 kHz"}",
                            badge = when {
                                dev.isFenderMustang -> "MUSTANG"
                                dev.isUsb -> "USB-C"
                                else -> "FALLBACK"
                            },
                            selected = selected,
                            accentColor = if (dev.isUsb) TelemetryGreen else SourceCyan,
                            onClick = { onSelectInput(dev.id) }
                        )
                    }
                }

                // GPS Location Services & Bench Speed Override Card
                SetupSectionCard(
                    title = "GPS Location Speed Services",
                    icon = Icons.Default.LocationOn,
                    accent = if (state.gps.status == GpsSignalStatus.LOCKED) TelemetryGreen else SourceCyan
                ) {
                    val statusLabel = when (state.gps.status) {
                        GpsSignalStatus.PERMISSION_REQUIRED -> "Location permission required"
                        GpsSignalStatus.PROVIDER_DISABLED -> "Device GPS is disabled in Android Settings"
                        GpsSignalStatus.SEARCHING -> "Acquiring GPS satellite speed fix..."
                        GpsSignalStatus.LOCKED -> "GPS Locked"
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextPrimary
                            )
                            val accText = state.gps.horizontalAccuracyMeters?.let {
                                String.format(
                                    java.util.Locale.US,
                                    "Accuracy ±%.1f m · Accel %+.2f g",
                                    it,
                                    state.gps.accelerationG
                                )
                            } ?: "Waiting for location fix"
                            Text(
                                text = accText,
                                style = MonoTelemetryStyle.copy(fontSize = 11.sp),
                                color = TextSecondary
                            )
                        }

                        if (!state.hasLocationPermission || !state.hasAudioPermission) {
                            Button(
                                onClick = onRequestPermissions,
                                colors = ButtonDefaults.buttonColors(containerColor = SourceCyan, contentColor = ObsidianBg)
                            ) {
                                Text("Grant")
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(StudioSurface)
                            .border(
                                1.dp,
                                if (state.isBenchTestOverrideEnabled) ResultantAmber else GridHairline,
                                RoundedCornerShape(10.dp)
                            )
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Speed,
                                contentDescription = "Bench test speed override",
                                tint = ResultantAmber,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Bench Test Speed Override",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Safely audition octave shifts indoors without driving",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextMuted
                                )
                            }
                        }
                        Switch(
                            checked = state.isBenchTestOverrideEnabled,
                            onCheckedChange = onToggleBenchOverride,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ObsidianBg,
                                checkedTrackColor = ResultantAmber
                            ),
                            modifier = Modifier.testTag("setup_bench_switch")
                        )
                    }

                    if (state.isBenchTestOverrideEnabled) {
                        Spacer(Modifier.height(6.dp))
                        SliderRow(
                            label = "Bench Speed",
                            valueText = String.format(java.util.Locale.US, "%.1f %s", state.benchOverrideSpeed, state.speedUnit.label),
                            value = state.benchOverrideSpeed,
                            range = 0f..(state.speedUnit.defaultMaxSpeed * 1.2f),
                            accentColor = ResultantAmber,
                            onValueChange = onBenchSpeedChange
                        )
                        val minBenchG = kotlin.math.min(
                            -1.0f,
                            (state.accelLevels.minOfOrNull { it.accelG } ?: -1.0f) * 1.15f
                        ).coerceAtLeast(com.example.model.AccelCurveEvaluator.MIN_ACCEL_G)
                        val maxBenchG = kotlin.math.max(
                            1.0f,
                            (state.accelLevels.maxOfOrNull { it.accelG } ?: 1.0f) * 1.15f
                        ).coerceAtMost(com.example.model.AccelCurveEvaluator.MAX_ACCEL_G)
                        SliderRow(
                            label = "Bench Acceleration",
                            valueText = String.format(java.util.Locale.US, "%+.2f g", state.benchOverrideAccelG),
                            value = state.benchOverrideAccelG.coerceIn(minBenchG, maxBenchG),
                            range = minBenchG..maxBenchG,
                            accentColor = if (state.benchOverrideAccelG < 0f) SourceCyan else TelemetryGreen,
                            onValueChange = onBenchAccelChange
                        )
                    }
                }
            }

            SignalChainNode.OCTAVE_ENGINE -> {
                // 3. Octave DSP & Output Monitoring Card (Monitor Toggle + Octave Dry/Wet Mix)
                SetupSectionCard(
                    title = "Octave DSP & Output Monitoring",
                    icon = Icons.Default.Tune,
                    accent = ResultantAmber
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Monitor Shifted Audio Output",
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextPrimary
                            )
                            Text(
                                text = "Mute if using built-in mic near speaker to prevent feedback",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextMuted
                            )
                        }
                        Switch(
                            checked = state.monitorOutputEnabled,
                            onCheckedChange = onMonitorOutputChange,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ObsidianBg,
                                checkedTrackColor = TelemetryGreen
                            ),
                            modifier = Modifier.testTag("monitor_output_switch")
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    SliderRow(
                        label = "Octave Dry / Wet Mix",
                        valueText = "${(state.wetMix * 100).roundToInt()}% Wet",
                        value = state.wetMix,
                        range = 0f..1f,
                        accentColor = ResultantAmber,
                        onValueChange = onWetMixChange
                    )
                }
            }

            SignalChainNode.AUDIO_OUTPUT -> {
                // 6. Output Routing Card (shown alongside Audio Output Stage System Output toggle)
                SetupSectionCard(
                    title = "Output Routing",
                    icon = Icons.Default.Headphones,
                    accent = TelemetryGreen,
                    trailingAction = {
                        IconButton(
                            onClick = onRefreshDevices,
                            modifier = Modifier.testTag("refresh_output_devices")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Rescan audio output devices",
                                tint = TelemetryGreen
                            )
                        }
                    }
                ) {
                    DeviceSelectorRow(
                        name = "System Default Output",
                        detail = "Automatic Android audio route",
                        badge = "AUTO",
                        selected = state.hardware.selectedOutputId == null,
                        accentColor = SourceCyan,
                        onClick = { onSelectOutput(null) }
                    )
                    state.hardware.outputDevices.forEach { out ->
                        DeviceSelectorRow(
                            name = out.productName,
                            detail = out.typeLabel,
                            badge = if (out.isUsb) "USB-C" else "OUT",
                            selected = state.hardware.selectedOutputId == out.id,
                            accentColor = ResultantAmber,
                            onClick = { onSelectOutput(out.id) }
                        )
                    }
                }
            }

            SignalChainNode.GRAPHIC_EQ,
            SignalChainNode.OC5_OCTAVE,
            SignalChainNode.POST_GRAPHIC_EQ -> {
                // Pedal simulators (M108S #1, Boss OC-5, M108S #2) are displayed self-contained above.
            }
        }
    }
}

@Composable
private fun SetupSectionCard(
    title: String,
    icon: ImageVector,
    accent: Color,
    trailingAction: @Composable (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(StudioSurfaceElevated)
            .border(1.dp, GridHairline, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
            }
            trailingAction?.invoke()
        }
        content()
    }
}

@Composable
private fun DeviceSelectorRow(
    name: String,
    detail: String,
    badge: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) SourceCyanMuted.copy(alpha = 0.35f) else StudioSurface)
            .border(
                1.dp,
                if (selected) accentColor.copy(alpha = 0.7f) else GridHairline,
                RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (selected) accentColor else TextMuted)
            )
            Spacer(Modifier.width(8.dp))
            Column {
                Text(
                    text = name,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = TextPrimary
                )
                Text(
                    text = detail,
                    style = MonoTelemetryStyle.copy(fontSize = 10.sp),
                    color = TextSecondary
                )
            }
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(accentColor.copy(alpha = 0.15f))
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Text(
                text = badge,
                style = MonoTelemetryStyle.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                color = accentColor
            )
        }
    }
}

@Composable
private fun SliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accentColor: Color,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            Text(
                text = valueText,
                style = MonoTelemetryStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                color = accentColor
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = ObsidianBg
            )
        )
    }
}
