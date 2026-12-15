package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.location.GpsSignalStatus
import com.example.model.AnalyzerDisplayMode
import com.example.model.FrequencyRangeMode
import com.example.ui.components.SpectrumAnalyzerPanel
import com.example.ui.theme.ClipRed
import com.example.ui.theme.ClipRedContainer
import com.example.ui.theme.GridHairline
import com.example.ui.theme.MonoTelemetryStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ResultantAmber
import com.example.ui.theme.ResultantAmberGlow
import com.example.ui.theme.ResultantAmberMuted
import com.example.ui.theme.SourceCyan
import com.example.ui.theme.SourceCyanGlow
import com.example.ui.theme.SourceCyanMuted
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TelemetryGreen
import com.example.ui.theme.TelemetryGreenContainer
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.OctaveDriveUiState

@Composable
fun AnalyzerScreen(
    state: OctaveDriveUiState,
    onToggleDsp: () -> Unit,
    onRequestPermissions: () -> Unit,
    onDisplayModeChange: (AnalyzerDisplayMode) -> Unit,
    onFrequencyRangeChange: (FrequencyRangeMode) -> Unit,
    onTogglePeakHold: () -> Unit,
    onToggleAWeighting: () -> Unit,
    onResetPeaks: () -> Unit,
    onToggleBenchOverride: (Boolean) -> Unit,
    onBenchSpeedChange: (Float) -> Unit,
    onBenchAccelChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 1. Live Telemetry & DSP Control Header
        TelemetryHeaderCard(
            state = state,
            onToggleDsp = onToggleDsp,
            onRequestPermissions = onRequestPermissions
        )

        // 2. Bench Test Speed & Acceleration Override Banner
        AnimatedVisibility(visible = state.isBenchTestOverrideEnabled) {
            val minBenchG = kotlin.math.min(
                -1.0f,
                (state.accelLevels.minOfOrNull { it.accelG } ?: -1.0f) * 1.15f
            ).coerceAtLeast(com.example.model.AccelCurveEvaluator.MIN_ACCEL_G)
            val maxBenchG = kotlin.math.max(
                1.0f,
                (state.accelLevels.maxOfOrNull { it.accelG } ?: 1.0f) * 1.15f
            ).coerceAtMost(com.example.model.AccelCurveEvaluator.MAX_ACCEL_G)
            BenchOverrideBar(
                speed = state.benchOverrideSpeed,
                maxSpeed = state.speedUnit.defaultMaxSpeed * 1.2f,
                unitLabel = state.speedUnit.label,
                accelG = state.benchOverrideAccelG,
                minAccelG = minBenchG,
                maxAccelG = maxBenchG,
                onSpeedChange = onBenchSpeedChange,
                onAccelChange = onBenchAccelChange,
                onDisable = { onToggleBenchOverride(false) }
            )
        }

        // 3. Error / Permission / Clipping Alert Strip
        if (!state.hasAudioPermission || !state.hasLocationPermission) {
            PermissionBanner(
                audioGranted = state.hasAudioPermission,
                locationGranted = state.hasLocationPermission,
                onGrantClick = onRequestPermissions
            )
        } else if (state.dsp.errorMessage != null) {
            ErrorBanner(message = state.dsp.errorMessage)
        }

        // 4. Spectrum Display Toolbar (Trace / Bars / Both, Range, A-Weight, Peak Hold, Bench Toggle)
        AnalyzerToolbar(
            displayMode = state.displayMode,
            freqRangeMode = state.freqRangeMode,
            peakHoldEnabled = state.peakHoldEnabled,
            aWeightingEnabled = state.aWeightingEnabled,
            benchModeEnabled = state.isBenchTestOverrideEnabled,
            onDisplayModeChange = onDisplayModeChange,
            onFrequencyRangeChange = onFrequencyRangeChange,
            onTogglePeakHold = onTogglePeakHold,
            onToggleAWeighting = onToggleAWeighting,
            onResetPeaks = onResetPeaks,
            onToggleBenchOverride = onToggleBenchOverride
        )

        // 5. Dual Real-Time Spectrum Analyzers (Source + Resultant)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val sideBySide = maxWidth >= 700.dp
            val sourceTag = if (state.eqEnabled) "PRE-EQ → OCT" else "BYPASS → OCT"
            val resultantTag = if (state.postEqEnabled) "POST-EQ → OUT" else "OCT → OUT"

            if (sideBySide) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SpectrumAnalyzerPanel(
                        title = "SOURCE AUDIO",
                        subtitleTag = sourceTag,
                        snapshot = state.dsp.sourceSpectrum,
                        accentColor = SourceCyan,
                        peakHoldColor = SourceCyanGlow,
                        displayMode = state.displayMode,
                        freqRangeMode = state.freqRangeMode,
                        peakHoldEnabled = state.peakHoldEnabled,
                        aWeightingEnabled = state.aWeightingEnabled,
                        isEngineRunning = state.dsp.isRunning,
                        testTag = "source_spectrum_analyzer",
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                    )
                    SpectrumAnalyzerPanel(
                        title = "RESULTANT AUDIO",
                        subtitleTag = resultantTag,
                        snapshot = state.dsp.resultantSpectrum,
                        accentColor = ResultantAmber,
                        peakHoldColor = ResultantAmberGlow,
                        displayMode = state.displayMode,
                        freqRangeMode = state.freqRangeMode,
                        peakHoldEnabled = state.peakHoldEnabled,
                        aWeightingEnabled = state.aWeightingEnabled,
                        isEngineRunning = state.dsp.isRunning,
                        testTag = "resultant_spectrum_analyzer",
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SpectrumAnalyzerPanel(
                        title = "SOURCE AUDIO",
                        subtitleTag = sourceTag,
                        snapshot = state.dsp.sourceSpectrum,
                        accentColor = SourceCyan,
                        peakHoldColor = SourceCyanGlow,
                        displayMode = state.displayMode,
                        freqRangeMode = state.freqRangeMode,
                        peakHoldEnabled = state.peakHoldEnabled,
                        aWeightingEnabled = state.aWeightingEnabled,
                        isEngineRunning = state.dsp.isRunning,
                        testTag = "source_spectrum_analyzer",
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                    SpectrumAnalyzerPanel(
                        title = "RESULTANT AUDIO",
                        subtitleTag = resultantTag,
                        snapshot = state.dsp.resultantSpectrum,
                        accentColor = ResultantAmber,
                        peakHoldColor = ResultantAmberGlow,
                        displayMode = state.displayMode,
                        freqRangeMode = state.freqRangeMode,
                        peakHoldEnabled = state.peakHoldEnabled,
                        aWeightingEnabled = state.aWeightingEnabled,
                        isEngineRunning = state.dsp.isRunning,
                        testTag = "resultant_spectrum_analyzer",
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun TelemetryHeaderCard(
    state: OctaveDriveUiState,
    onToggleDsp: () -> Unit,
    onRequestPermissions: () -> Unit
) {
    val activeInput = state.hardware.activeInput
    val usbReady = state.hardware.hasMustangOrUsbInput
    val gpsColor = when {
        state.isBenchTestOverrideEnabled -> ResultantAmber
        state.gps.status == GpsSignalStatus.LOCKED -> TelemetryGreen
        state.gps.status == GpsSignalStatus.SEARCHING -> SourceCyan
        else -> ClipRed
    }
    val octaveText = String.format(
        java.util.Locale.US,
        "%s%.2f OCT",
        if (state.activeOctaveShift >= 0f) "+" else "",
        state.activeOctaveShift
    )
    val speedText = String.format(java.util.Locale.US, "%.1f", state.effectiveSpeed)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(StudioSurfaceElevated)
            .border(1.dp, GridHairline, RoundedCornerShape(14.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Live Speed & Acceleration Telemetry Block
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (state.isBenchTestOverrideEnabled) Icons.Default.Speed else Icons.Default.LocationOn,
                        contentDescription = "Speed source",
                        tint = gpsColor,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = if (state.isBenchTestOverrideEnabled) "BENCH TELEMETRY" else "GPS TELEMETRY",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = gpsColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = speedText,
                        style = MonoTelemetryStyle.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                        color = TextPrimary,
                        modifier = Modifier.testTag("telemetry_speed_text")
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = state.speedUnit.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = TextSecondary,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }

                val accelColor = when {
                    state.isAccelOverrideActive -> TelemetryGreen
                    state.effectiveAccelG < -0.02f -> SourceCyan
                    else -> TextPrimary
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "ACCEL",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                        color = TextSecondary
                    )
                    Text(
                        text = String.format(java.util.Locale.US, "%+.2f g", state.effectiveAccelG),
                        style = MonoTelemetryStyle.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                        color = accelColor,
                        maxLines = 1,
                        modifier = Modifier.testTag("telemetry_accel_text")
                    )
                }
            }

            Spacer(Modifier.width(6.dp))

            // Active Octave Output Metric (shows accel boost when crossed)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (state.isAccelOverrideActive) TelemetryGreenContainer.copy(alpha = 0.7f)
                        else ResultantAmberMuted.copy(alpha = 0.55f)
                    )
                    .border(
                        1.dp,
                        if (state.isAccelOverrideActive) TelemetryGreen.copy(alpha = 0.55f)
                        else ResultantAmber.copy(alpha = 0.35f),
                        RoundedCornerShape(10.dp)
                    )
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Text(
                    text = if (state.isAccelOverrideActive) {
                        String.format(
                            java.util.Locale.US,
                            "ACCEL %+.1f st",
                            state.accelSemitoneOffset
                        )
                    } else {
                        "OCTAVE SHIFT"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = if (state.isAccelOverrideActive) TelemetryGreen else ResultantAmberGlow
                )
                Text(
                    text = octaveText,
                    style = MonoTelemetryStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                    color = if (state.isAccelOverrideActive) TelemetryGreen else ResultantAmber
                )
            }

            Spacer(Modifier.width(8.dp))

            // Primary Start/Stop DSP Engine Button
            Button(
                onClick = {
                    if (state.hasAudioPermission) onToggleDsp() else onRequestPermissions()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (state.dsp.isRunning) ClipRed else TelemetryGreen,
                    contentColor = if (state.dsp.isRunning) TextPrimary else ObsidianBg
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .testTag("toggle_dsp_button")
                    .minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = if (state.dsp.isRunning) Icons.Default.Stop else Icons.Default.PlayArrow,
                    contentDescription = if (state.dsp.isRunning) "Stop DSP" else "Start DSP",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (state.dsp.isRunning) "STOP" else "START",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
            }
        }

        // USB-C Fender Mustang Micro Plus Hardware Status Line
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(ObsidianBg.copy(alpha = 0.65f))
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.Usb,
                    contentDescription = "USB-C audio interface status",
                    tint = if (usbReady) TelemetryGreen else SourceCyan,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = when {
                        usbReady && activeInput != null -> "USB-C: ${activeInput.productName}"
                        activeInput != null -> "Waiting for Mustang USB-C · Using ${activeInput.productName}"
                        else -> stringResource(R.string.usb_waiting_label)
                    },
                    style = MonoTelemetryStyle.copy(fontSize = 11.sp),
                    color = if (usbReady) TelemetryGreen else TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (state.dsp.isClipping) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(ClipRedContainer)
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = "CLIP",
                        style = MonoTelemetryStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                        color = ClipRed
                    )
                }
            } else if (state.dsp.isRunning) {
                Text(
                    text = "${state.dsp.sampleRateHz / 1000}kHz DSP",
                    style = MonoTelemetryStyle.copy(fontSize = 10.sp),
                    color = SourceCyan
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnalyzerToolbar(
    displayMode: AnalyzerDisplayMode,
    freqRangeMode: FrequencyRangeMode,
    peakHoldEnabled: Boolean,
    aWeightingEnabled: Boolean,
    benchModeEnabled: Boolean,
    onDisplayModeChange: (AnalyzerDisplayMode) -> Unit,
    onFrequencyRangeChange: (FrequencyRangeMode) -> Unit,
    onTogglePeakHold: () -> Unit,
    onToggleAWeighting: () -> Unit,
    onResetPeaks: () -> Unit,
    onToggleBenchOverride: (Boolean) -> Unit
) {
    val aWeightDesc = stringResource(R.string.a_weighting_desc)
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(StudioSurface)
            .border(1.dp, GridHairline, RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Display Mode Switcher (Both / Trace / Bars)
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnalyzerDisplayMode.entries.forEach { mode ->
                val selected = mode == displayMode
                Box(
                    modifier = Modifier
                        .testTag("mode_${mode.name.lowercase()}")
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (selected) SourceCyanMuted else Color.Transparent)
                        .border(
                            1.dp,
                            if (selected) SourceCyan.copy(alpha = 0.6f) else Color.Transparent,
                            RoundedCornerShape(6.dp)
                        )
                        .clickable { onDisplayModeChange(mode) }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = mode.label,
                        style = MonoTelemetryStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                        color = if (selected) SourceCyan else TextSecondary
                    )
                }
            }
        }

        // Frequency Span Switcher
        Box(
            modifier = Modifier
                .testTag("freq_range_toggle")
                .clip(RoundedCornerShape(6.dp))
                .background(StudioSurfaceElevated)
                .border(1.dp, GridHairline, RoundedCornerShape(6.dp))
                .clickable {
                    val next = if (freqRangeMode == FrequencyRangeMode.FULL_20_20K) {
                        FrequencyRangeMode.GUITAR_60_5K
                    } else {
                        FrequencyRangeMode.FULL_20_20K
                    }
                    onFrequencyRangeChange(next)
                }
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Text(
                text = freqRangeMode.effectiveLabel(aWeightingEnabled),
                style = MonoTelemetryStyle.copy(fontSize = 10.sp),
                color = TextPrimary
            )
        }

        // A-Weighting Toggle (applies IEC A-weighting to both Source & Resultant spectrums)
        Box(
            modifier = Modifier
                .testTag("a_weighting_toggle")
                .semantics {
                    contentDescription = aWeightDesc
                    role = Role.Switch
                    selected = aWeightingEnabled
                }
                .clip(RoundedCornerShape(6.dp))
                .background(if (aWeightingEnabled) TelemetryGreenContainer else StudioSurfaceElevated)
                .border(
                    1.dp,
                    if (aWeightingEnabled) TelemetryGreen else GridHairline,
                    RoundedCornerShape(6.dp)
                )
                .clickable { onToggleAWeighting() }
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Text(
                text = if (aWeightingEnabled) "A-WT · dBA" else "A-WT",
                style = MonoTelemetryStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = if (aWeightingEnabled) TelemetryGreen else TextSecondary
            )
        }

        // Peak Hold, Clear Peaks & Bench Test Toggle
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Box(
                modifier = Modifier
                    .testTag("peak_hold_toggle")
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (peakHoldEnabled) ResultantAmberMuted else Color.Transparent)
                    .clickable { onTogglePeakHold() }
                    .padding(horizontal = 7.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "PK",
                    style = MonoTelemetryStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                    color = if (peakHoldEnabled) ResultantAmber else TextMuted
                )
            }
            IconButton(
                onClick = onResetPeaks,
                modifier = Modifier
                    .testTag("reset_peaks_button")
                    .size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = stringResource(R.string.clear_peaks),
                    tint = TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
            Box(
                modifier = Modifier
                    .testTag("bench_override_chip")
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (benchModeEnabled) ResultantAmber.copy(alpha = 0.22f) else StudioSurfaceElevated)
                    .border(
                        1.dp,
                        if (benchModeEnabled) ResultantAmber else GridHairline,
                        RoundedCornerShape(6.dp)
                    )
                    .clickable { onToggleBenchOverride(!benchModeEnabled) }
                    .padding(horizontal = 7.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "BENCH",
                    style = MonoTelemetryStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                    color = if (benchModeEnabled) ResultantAmber else TextSecondary
                )
            }
        }
    }
}

@Composable
private fun BenchOverrideBar(
    speed: Float,
    maxSpeed: Float,
    unitLabel: String,
    accelG: Float,
    minAccelG: Float,
    maxAccelG: Float,
    onSpeedChange: (Float) -> Unit,
    onAccelChange: (Float) -> Unit,
    onDisable: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(ResultantAmberMuted.copy(alpha = 0.6f))
            .border(1.dp, ResultantAmber.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = "Bench test mode indicator",
                    tint = ResultantAmber,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.bench_mode_banner),
                    style = MonoTelemetryStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                    color = ResultantAmberGlow,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Switch(
                checked = true,
                onCheckedChange = { onDisable() },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = ObsidianBg,
                    checkedTrackColor = ResultantAmber
                ),
                modifier = Modifier.testTag("bench_banner_switch")
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = String.format(java.util.Locale.US, "%.1f %s", speed, unitLabel),
                style = MonoTelemetryStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                color = ResultantAmber,
                modifier = Modifier.width(84.dp)
            )
            Slider(
                value = speed,
                onValueChange = onSpeedChange,
                valueRange = 0f..maxSpeed,
                colors = SliderDefaults.colors(
                    thumbColor = ResultantAmber,
                    activeTrackColor = ResultantAmber,
                    inactiveTrackColor = ObsidianBg
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("bench_speed_slider")
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = String.format(java.util.Locale.US, "%+.2f g", accelG),
                style = MonoTelemetryStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                color = if (accelG < 0f) SourceCyan else TelemetryGreen,
                modifier = Modifier.width(84.dp)
            )
            Slider(
                value = accelG.coerceIn(minAccelG, maxAccelG),
                onValueChange = onAccelChange,
                valueRange = minAccelG..maxAccelG,
                colors = SliderDefaults.colors(
                    thumbColor = if (accelG < 0f) SourceCyan else TelemetryGreen,
                    activeTrackColor = if (accelG < 0f) SourceCyan else TelemetryGreen,
                    inactiveTrackColor = ObsidianBg
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("bench_accel_slider")
            )
        }
    }
}

@Composable
private fun PermissionBanner(
    audioGranted: Boolean,
    locationGranted: Boolean,
    onGrantClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(SourceCyanMuted.copy(alpha = 0.55f))
            .border(1.dp, SourceCyan.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = Icons.Default.GraphicEq,
                contentDescription = "Permissions needed",
                tint = SourceCyan,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = buildString {
                    append("Needed: ")
                    if (!audioGranted) append("USB-C Audio Input")
                    if (!audioGranted && !locationGranted) append(" & ")
                    if (!locationGranted) append("GPS Speed")
                },
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary
            )
        }
        Spacer(Modifier.width(8.dp))
        Button(
            onClick = onGrantClick,
            colors = ButtonDefaults.buttonColors(containerColor = SourceCyan, contentColor = ObsidianBg),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .testTag("grant_permissions_button")
                .minimumInteractiveComponentSize()
        ) {
            Text(
                text = "Allow",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
        }
    }
}

@Composable
private fun ErrorBanner(message: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(ClipRedContainer)
            .border(1.dp, ClipRed.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Warning,
            contentDescription = "Error",
            tint = ClipRed,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary
        )
    }
}
