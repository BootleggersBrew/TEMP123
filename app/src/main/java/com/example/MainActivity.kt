package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material.icons.outlined.Usb
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.components.SignalChainNode
import com.example.ui.screens.AnalyzerScreen
import com.example.ui.screens.CurveEditorScreen
import com.example.ui.screens.RigSetupScreen
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OctaveDriveTheme
import com.example.ui.theme.SourceCyan
import com.example.ui.theme.SourceCyanMuted
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.viewmodel.OctaveDriveViewModel

enum class AppDestination(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    ANALYZERS(R.string.nav_analyzers, Icons.Filled.GraphicEq, Icons.Outlined.GraphicEq, "tab_analyzers"),
    CURVE(R.string.nav_curve, Icons.Filled.Timeline, Icons.Outlined.Timeline, "tab_curve"),
    RIG_SETUP(R.string.nav_rig, Icons.Filled.Usb, Icons.Outlined.Usb, "tab_rig_setup")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            OctaveDriveTheme {
                OctaveDriveApp(
                    onKeepScreenOn = { keepOn ->
                        if (keepOn) {
                            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        } else {
                            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun OctaveDriveApp(
    onKeepScreenOn: (Boolean) -> Unit = {},
    viewModel: OctaveDriveViewModel = viewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var currentTab by rememberSaveable { mutableStateOf(AppDestination.ANALYZERS) }
    var selectedSignalChainNode by rememberSaveable { mutableStateOf(SignalChainNode.MUSTANG_INPUT) }

    fun checkPermissions() {
        val audioOk = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val fineOk = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarseOk = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.updatePermissions(audioGranted = audioOk, locationGranted = fineOk || coarseOk)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        checkPermissions()
    }

    LaunchedEffect(Unit) {
        checkPermissions()
    }

    DisposableEffect(uiState.dsp.isRunning) {
        onKeepScreenOn(uiState.dsp.isRunning)
        onDispose { onKeepScreenOn(false) }
    }

    if (currentTab != AppDestination.ANALYZERS) {
        BackHandler {
            currentTab = AppDestination.ANALYZERS
        }
    }

    val requestAllPermissions = {
        permissionLauncher.launch(
            arrayOf(
                Manifest.permission.RECORD_AUDIO,
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 680.dp

        Scaffold(
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(containerColor = StudioSurface) {
                        AppDestination.entries.forEach { dest ->
                            val selected = currentTab == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = SourceCyan,
                                    selectedTextColor = TextPrimary,
                                    indicatorColor = SourceCyanMuted,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(containerColor = StudioSurface) {
                        AppDestination.entries.forEach { dest ->
                            val selected = currentTab == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = SourceCyan,
                                    selectedTextColor = TextPrimary,
                                    indicatorColor = SourceCyanMuted,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    when (currentTab) {
                        AppDestination.ANALYZERS -> AnalyzerScreen(
                            state = uiState,
                            onToggleDsp = viewModel::toggleDspEngine,
                            onRequestPermissions = requestAllPermissions,
                            onDisplayModeChange = viewModel::setDisplayMode,
                            onFrequencyRangeChange = viewModel::setFrequencyRange,
                            onTogglePeakHold = viewModel::togglePeakHold,
                            onToggleAWeighting = viewModel::toggleAWeighting,
                            onResetPeaks = viewModel::resetSpectrumPeaks,
                            onToggleBenchOverride = viewModel::setBenchTestOverride,
                            onBenchSpeedChange = viewModel::setBenchSpeed,
                            onBenchAccelChange = viewModel::setBenchAccelG
                        )

                        AppDestination.CURVE -> CurveEditorScreen(
                            state = uiState,
                            onAddPoint = viewModel::addCurvePoint,
                            onUpdatePoint = viewModel::updateCurvePoint,
                            onDeletePoint = viewModel::deleteCurvePoint,
                            onNewCurve = viewModel::newSpeedCurve,
                            onSaveCurve = viewModel::saveCurrentSpeedCurve,
                            onSaveCurveAs = viewModel::saveSpeedCurveAs,
                            onOpenCurve = viewModel::openSpeedCurve,
                            onDeleteSavedCurve = viewModel::deleteSavedSpeedCurve,
                            onClearCurveStatus = viewModel::clearCurveFileStatus,
                            onSpeedUnitChange = viewModel::setSpeedUnit,
                            onAddAccelLevel = viewModel::addAccelLevel,
                            onUpdateAccelLevel = viewModel::updateAccelLevel,
                            onDeleteAccelLevel = viewModel::deleteAccelLevel,
                            onNewAccel = viewModel::newAccelCurve,
                            onSaveAccel = viewModel::saveCurrentAccelCurve,
                            onSaveAccelAs = viewModel::saveAccelCurveAs,
                            onOpenAccel = viewModel::openAccelCurve,
                            onDeleteSavedAccel = viewModel::deleteSavedAccelCurve,
                            onClearAccelStatus = viewModel::clearAccelFileStatus,
                            onResetAccelLevels = viewModel::resetAccelLevels
                        )

                        AppDestination.RIG_SETUP -> RigSetupScreen(
                            state = uiState,
                            selectedNode = selectedSignalChainNode,
                            onSelectNode = { selectedSignalChainNode = it },
                            onSelectInput = viewModel::selectInputDevice,
                            onSelectOutput = viewModel::selectOutputDevice,
                            onRefreshDevices = viewModel::refreshAudioDevices,
                            onWetMixChange = viewModel::setWetMix,
                            onInputGainChange = viewModel::setInputGain,
                            onMonitorOutputChange = viewModel::setMonitorOutputEnabled,
                            onToggleBenchOverride = viewModel::setBenchTestOverride,
                            onBenchSpeedChange = viewModel::setBenchSpeed,
                            onBenchAccelChange = viewModel::setBenchAccelG,
                            onToggleEq = viewModel::toggleEqEnabled,
                            onEqGainChange = viewModel::setEqGainDb,
                            onEqVolumeChange = viewModel::setEqVolumeDb,
                            onEqBandChange = viewModel::setEqBandDb,
                            onApplyEqPreset = viewModel::applyEqPreset,
                            onResetEq = viewModel::resetEq,
                            onTogglePostEq = viewModel::togglePostEqEnabled,
                            onPostEqGainChange = viewModel::setPostEqGainDb,
                            onPostEqVolumeChange = viewModel::setPostEqVolumeDb,
                            onPostEqBandChange = viewModel::setPostEqBandDb,
                            onApplyPostEqPreset = viewModel::applyPostEqPreset,
                            onResetPostEq = viewModel::resetPostEq,
                            onNewEqPair = viewModel::newEqPair,
                            onSaveEqPair = viewModel::saveCurrentEqPair,
                            onSaveEqPairAs = viewModel::saveEqPairAs,
                            onOpenEqPair = viewModel::openEqPair,
                            onDeleteSavedEqPair = viewModel::deleteSavedEqPair,
                            onClearEqPairStatus = viewModel::clearEqPairFileStatus,
                            onToggleOc5Enabled = viewModel::toggleOc5Enabled,
                            onOc5ModeChange = viewModel::setOc5Mode,
                            onOc5InstrumentChange = viewModel::setOc5Instrument,
                            onOc5DirectChange = viewModel::setOc5DirectLevel,
                            onOc5Plus1Change = viewModel::setOc5Plus1Level,
                            onOc5Minus1Change = viewModel::setOc5Minus1Level,
                            onOc5Minus2Change = viewModel::setOc5Minus2Level,
                            onOc5RangeChange = viewModel::setOc5RangeLevel,
                            onResetOc5 = viewModel::resetOc5ToDefault,
                            onNewOc5 = viewModel::newOc5Settings,
                            onSaveOc5 = viewModel::saveCurrentOc5Settings,
                            onSaveOc5As = viewModel::saveOc5SettingsAs,
                            onOpenOc5 = viewModel::openOc5Settings,
                            onDeleteSavedOc5 = viewModel::deleteSavedOc5Settings,
                            onClearOc5Status = viewModel::clearOc5FileStatus,
                            onRequestPermissions = requestAllPermissions
                        )
                    }
                }
            }
        }
    }
}
