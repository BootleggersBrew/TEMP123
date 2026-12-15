package com.example.ui.components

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SaveAs
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.SpeedCurveFileManager
import com.example.model.SavedAccelCurveFile
import com.example.model.SavedEqPairFile
import com.example.model.SavedOc5File
import com.example.model.SavedSpeedCurveFile
import com.example.ui.theme.ClipRed
import com.example.ui.theme.GridHairline
import com.example.ui.theme.GridSubtle
import com.example.ui.theme.MonoTelemetryStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ResultantAmber
import com.example.ui.theme.SourceCyan
import com.example.ui.theme.SourceCyanMuted
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TelemetryGreen
import com.example.ui.theme.TelemetryGreenContainer
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private data class MappingFileEntry(
    val fileName: String,
    val detailText: String,
    val updatedAtMs: Long
)

@Composable
fun SpeedCurveFileToolbar(
    activeFileName: String?,
    hasUnsavedChanges: Boolean,
    savedFiles: List<SavedSpeedCurveFile>,
    statusMessage: String?,
    onNewCurve: () -> Unit,
    onSaveCurve: () -> Unit,
    onSaveCurveAs: (String) -> Unit,
    onOpenCurve: (String) -> Unit,
    onDeleteSavedCurve: (String) -> Unit,
    onClearStatus: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dateFormatter = remember { SimpleDateFormat("MMM d, HH:mm", Locale.US) }
    val entries = remember(savedFiles) {
        savedFiles.map { file ->
            val minVol = file.points.minOfOrNull { it.volumePercent.roundToInt() } ?: 100
            val maxVol = file.points.maxOfOrNull { it.volumePercent.roundToInt() } ?: 100
            val volText = if (minVol == maxVol) "$minVol%" else "$minVol–$maxVol%"
            MappingFileEntry(
                fileName = file.fileName,
                detailText = "${file.points.size} rows · ${file.speedUnit.label} · Vol $volText · ${dateFormatter.format(Date(file.updatedAtMs))}",
                updatedAtMs = file.updatedAtMs
            )
        }
    }

    MappingFileToolbar(
        tagKey = "curve",
        activeContentDescription = "Active speed curve file",
        untitledLabel = "Untitled Table",
        newDialogTitle = "Start New Mapping Table?",
        saveDialogTitle = "Save Speed Curve Table",
        saveDialogPrompt = "Enter a file name to save the current Editable Mapping Table to memory:",
        saveDialogPlaceholder = "e.g. Track Day, Canyon Run",
        openDialogTitle = "Open Saved Mapping Table",
        emptyListMessage = "No mapping tables have been saved to memory yet. Edit your table and tap Save As to store one.",
        accentColor = SourceCyan,
        activeRowFill = SourceCyanMuted.copy(alpha = 0.45f),
        activeFileName = activeFileName,
        hasUnsavedChanges = hasUnsavedChanges,
        savedEntries = entries,
        statusMessage = statusMessage,
        onNewFile = onNewCurve,
        onSaveFile = onSaveCurve,
        onSaveFileAs = onSaveCurveAs,
        onOpenFile = onOpenCurve,
        onDeleteSavedFile = onDeleteSavedCurve,
        onClearStatus = onClearStatus,
        modifier = modifier
    )
}

@Composable
fun AccelCurveFileToolbar(
    activeFileName: String?,
    hasUnsavedChanges: Boolean,
    savedFiles: List<SavedAccelCurveFile>,
    statusMessage: String?,
    onNewAccel: () -> Unit,
    onSaveAccel: () -> Unit,
    onSaveAccelAs: (String) -> Unit,
    onOpenAccel: (String) -> Unit,
    onDeleteSavedAccel: (String) -> Unit,
    onClearStatus: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dateFormatter = remember { SimpleDateFormat("MMM d, HH:mm", Locale.US) }
    val entries = remember(savedFiles) {
        savedFiles.map { file ->
            MappingFileEntry(
                fileName = file.fileName,
                detailText = "${file.levels.size} levels · ${dateFormatter.format(Date(file.updatedAtMs))}",
                updatedAtMs = file.updatedAtMs
            )
        }
    }

    MappingFileToolbar(
        tagKey = "accel",
        activeContentDescription = "Active acceleration trim file",
        untitledLabel = "Untitled Trim Table",
        newDialogTitle = "Start New Trim Table?",
        saveDialogTitle = "Save Acceleration Trim Table",
        saveDialogPrompt = "Enter a file name to save the current Acceleration Trim Table to memory:",
        saveDialogPlaceholder = "e.g. Launch +g, Street Brake",
        openDialogTitle = "Open Saved Trim Table",
        emptyListMessage = "No acceleration trim tables have been saved to memory yet. Edit your table and tap Save As to store one.",
        accentColor = TelemetryGreen,
        activeRowFill = TelemetryGreenContainer.copy(alpha = 0.45f),
        activeFileName = activeFileName,
        hasUnsavedChanges = hasUnsavedChanges,
        savedEntries = entries,
        statusMessage = statusMessage,
        onNewFile = onNewAccel,
        onSaveFile = onSaveAccel,
        onSaveFileAs = onSaveAccelAs,
        onOpenFile = onOpenAccel,
        onDeleteSavedFile = onDeleteSavedAccel,
        onClearStatus = onClearStatus,
        modifier = modifier
    )
}

@Composable
fun EqPairFileToolbar(
    tagKey: String,
    accentColor: Color,
    activeFileName: String?,
    hasUnsavedChanges: Boolean,
    savedFiles: List<SavedEqPairFile>,
    statusMessage: String?,
    onNewEqPair: () -> Unit,
    onSaveEqPair: () -> Unit,
    onSaveEqPairAs: (String) -> Unit,
    onOpenEqPair: (String) -> Unit,
    onDeleteSavedEqPair: (String) -> Unit,
    onClearStatus: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dateFormatter = remember { SimpleDateFormat("MMM d, HH:mm", Locale.US) }
    val entries = remember(savedFiles) {
        savedFiles.map { file ->
            val preTag = if (file.preEq.enabled) "ON" else "BYP"
            val postTag = if (file.postEq.enabled) "ON" else "BYP"
            MappingFileEntry(
                fileName = file.fileName,
                detailText = "Pre $preTag · Post $postTag · ${dateFormatter.format(Date(file.updatedAtMs))}",
                updatedAtMs = file.updatedAtMs
            )
        }
    }

    MappingFileToolbar(
        tagKey = tagKey,
        activeContentDescription = "Active Pre and Post EQ pair file",
        untitledLabel = "Untitled EQ Pair",
        newDialogTitle = "Start New Pre + Post EQ Pair?",
        saveDialogTitle = "Save Pre + Post EQ Pair",
        saveDialogPrompt = "Enter a file name to save both PRE EQ and POST EQ settings to memory as a pair:",
        saveDialogPlaceholder = "e.g. Track Tight, Sub Octave",
        openDialogTitle = "Open Saved Pre + Post EQ Pair",
        emptyListMessage = "No EQ pairs have been saved to memory yet. Adjust PRE EQ and POST EQ and tap Save As to store them together.",
        accentColor = accentColor,
        activeRowFill = accentColor.copy(alpha = 0.16f),
        activeFileName = activeFileName,
        hasUnsavedChanges = hasUnsavedChanges,
        savedEntries = entries,
        statusMessage = statusMessage,
        onNewFile = onNewEqPair,
        onSaveFile = onSaveEqPair,
        onSaveFileAs = onSaveEqPairAs,
        onOpenFile = onOpenEqPair,
        onDeleteSavedFile = onDeleteSavedEqPair,
        onClearStatus = onClearStatus,
        modifier = modifier
    )
}

@Composable
fun Oc5FileToolbar(
    activeFileName: String?,
    hasUnsavedChanges: Boolean,
    savedFiles: List<SavedOc5File>,
    statusMessage: String?,
    onNewOc5: () -> Unit,
    onSaveOc5: () -> Unit,
    onSaveOc5As: (String) -> Unit,
    onOpenOc5: (String) -> Unit,
    onDeleteSavedOc5: (String) -> Unit,
    onClearStatus: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dateFormatter = remember { SimpleDateFormat("MMM d, HH:mm", Locale.US) }
    val entries = remember(savedFiles) {
        savedFiles.map { file ->
            val stateTag = if (file.settings.enabled) "ON" else "BYP"
            val modeTag = file.settings.mode.label
            MappingFileEntry(
                fileName = file.fileName,
                detailText = "$modeTag · ${file.settings.instrument.label} · $stateTag · ${dateFormatter.format(Date(file.updatedAtMs))}",
                updatedAtMs = file.updatedAtMs
            )
        }
    }

    MappingFileToolbar(
        tagKey = "oc5",
        activeContentDescription = "Active Boss OC-5 settings file",
        untitledLabel = "Untitled OC-5 Patch",
        newDialogTitle = "Start New OC-5 Patch?",
        saveDialogTitle = "Save Boss OC-5 Settings",
        saveDialogPrompt = "Enter a file name to save the OC-5 Octave pedal settings to memory:",
        saveDialogPlaceholder = "e.g. Sub Synth, Bass Drop 1",
        openDialogTitle = "Open Saved OC-5 Settings",
        emptyListMessage = "No OC-5 pedal settings have been saved to memory yet. Dial in your octave knobs and tap Save As to store them.",
        accentColor = ResultantAmber,
        activeRowFill = ResultantAmber.copy(alpha = 0.16f),
        activeFileName = activeFileName,
        hasUnsavedChanges = hasUnsavedChanges,
        savedEntries = entries,
        statusMessage = statusMessage,
        onNewFile = onNewOc5,
        onSaveFile = onSaveOc5,
        onSaveFileAs = onSaveOc5As,
        onOpenFile = onOpenOc5,
        onDeleteSavedFile = onDeleteSavedOc5,
        onClearStatus = onClearStatus,
        modifier = modifier
    )
}

@Composable
private fun MappingFileToolbar(
    tagKey: String,
    activeContentDescription: String,
    untitledLabel: String,
    newDialogTitle: String,
    saveDialogTitle: String,
    saveDialogPrompt: String,
    saveDialogPlaceholder: String,
    openDialogTitle: String,
    emptyListMessage: String,
    accentColor: Color,
    activeRowFill: Color,
    activeFileName: String?,
    hasUnsavedChanges: Boolean,
    savedEntries: List<MappingFileEntry>,
    statusMessage: String?,
    onNewFile: () -> Unit,
    onSaveFile: () -> Unit,
    onSaveFileAs: (String) -> Unit,
    onOpenFile: (String) -> Unit,
    onDeleteSavedFile: (String) -> Unit,
    onClearStatus: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showSaveAsDialog by remember { mutableStateOf(false) }
    var showOpenDialog by remember { mutableStateOf(false) }
    var showNewConfirmDialog by remember { mutableStateOf(false) }

    LaunchedEffect(statusMessage) {
        if (statusMessage != null) {
            delay(3000L)
            onClearStatus()
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("${tagKey}_file_toolbar")
            .clip(RoundedCornerShape(10.dp))
            .background(StudioSurfaceElevated)
            .border(1.dp, GridHairline, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Active file readout + unsaved/saved status
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.Description,
                    contentDescription = activeContentDescription,
                    tint = if (activeFileName != null) accentColor else TextSecondary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = activeFileName ?: untitledLabel,
                    style = MonoTelemetryStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("active_${tagKey}_filename")
                )
                Spacer(Modifier.width(6.dp))
                when {
                    hasUnsavedChanges -> {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(ResultantAmber.copy(alpha = 0.16f))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "MODIFIED",
                                style = MonoTelemetryStyle.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
                                color = ResultantAmber
                            )
                        }
                    }
                    activeFileName != null -> {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(TelemetryGreen.copy(alpha = 0.16f))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "SAVED",
                                style = MonoTelemetryStyle.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
                                color = TelemetryGreen
                            )
                        }
                    }
                }
            }

            if (statusMessage != null) {
                Text(
                    text = statusMessage,
                    style = MonoTelemetryStyle.copy(fontSize = 10.sp),
                    color = TelemetryGreen,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Text(
                    text = "${savedEntries.size} saved",
                    style = MonoTelemetryStyle.copy(fontSize = 10.sp),
                    color = TextMuted
                )
            }
        }

        // File Actions Row: New | Save | Save As | Open
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FileActionButton(
                label = "New",
                icon = Icons.AutoMirrored.Filled.NoteAdd,
                accentColor = TextPrimary,
                highlighted = false,
                onClick = {
                    if (hasUnsavedChanges) {
                        showNewConfirmDialog = true
                    } else {
                        onNewFile()
                    }
                },
                testTag = "${tagKey}_file_new_button"
            )
            FileActionButton(
                label = "Save",
                icon = Icons.Default.Save,
                accentColor = if (hasUnsavedChanges) TelemetryGreen else accentColor,
                highlighted = hasUnsavedChanges,
                onClick = {
                    if (activeFileName != null) {
                        onSaveFile()
                    } else {
                        showSaveAsDialog = true
                    }
                },
                testTag = "${tagKey}_file_save_button"
            )
            FileActionButton(
                label = "Save As",
                icon = Icons.Default.SaveAs,
                accentColor = accentColor,
                highlighted = false,
                onClick = { showSaveAsDialog = true },
                testTag = "${tagKey}_file_save_as_button"
            )
            FileActionButton(
                label = "Open",
                icon = Icons.Default.FolderOpen,
                accentColor = ResultantAmber,
                highlighted = false,
                onClick = { showOpenDialog = true },
                testTag = "${tagKey}_file_open_button"
            )
        }
    }

    if (showNewConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showNewConfirmDialog = false },
            containerColor = StudioSurfaceElevated,
            title = {
                Text(
                    text = newDialogTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
            },
            text = {
                Text(
                    text = "You have unsaved changes in \"${activeFileName ?: untitledLabel}\". Discard them and start a blank table?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showNewConfirmDialog = false
                        onNewFile()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = ObsidianBg),
                    modifier = Modifier.testTag("confirm_new_${tagKey}_button")
                ) {
                    Text("New Table", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewConfirmDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }

    if (showSaveAsDialog) {
        SaveMappingAsDialog(
            tagKey = tagKey,
            title = saveDialogTitle,
            prompt = saveDialogPrompt,
            placeholder = saveDialogPlaceholder,
            accentColor = accentColor,
            initialName = activeFileName ?: "",
            existingNames = savedEntries.map { it.fileName },
            onDismiss = { showSaveAsDialog = false },
            onConfirmSave = { chosenName ->
                onSaveFileAs(chosenName)
                showSaveAsDialog = false
            }
        )
    }

    if (showOpenDialog) {
        OpenMappingFileDialog(
            tagKey = tagKey,
            title = openDialogTitle,
            emptyMessage = emptyListMessage,
            accentColor = accentColor,
            activeRowFill = activeRowFill,
            savedEntries = savedEntries,
            activeFileName = activeFileName,
            onDismiss = { showOpenDialog = false },
            onOpenFile = { fileName ->
                onOpenFile(fileName)
                showOpenDialog = false
            },
            onDeleteFile = onDeleteSavedFile
        )
    }
}

@Composable
private fun FileActionButton(
    label: String,
    icon: ImageVector,
    accentColor: Color,
    highlighted: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .testTag(testTag)
            .clip(RoundedCornerShape(8.dp))
            .background(if (highlighted) accentColor.copy(alpha = 0.16f) else StudioSurface)
            .border(
                width = 1.dp,
                color = if (highlighted) accentColor.copy(alpha = 0.7f) else GridHairline,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = accentColor,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = label,
            style = MonoTelemetryStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
            color = if (highlighted) accentColor else TextPrimary
        )
    }
}

@Composable
private fun SaveMappingAsDialog(
    tagKey: String,
    title: String,
    prompt: String,
    placeholder: String,
    accentColor: Color,
    initialName: String,
    existingNames: List<String>,
    onDismiss: () -> Unit,
    onConfirmSave: (String) -> Unit
) {
    var nameInput by remember(initialName) { mutableStateOf(initialName) }
    val sanitized = SpeedCurveFileManager.sanitizeFileName(nameInput)
    val willOverwrite = sanitized.isNotBlank() && existingNames.any { it.equals(sanitized, ignoreCase = false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioSurfaceElevated,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = prompt,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("File Name") },
                    placeholder = { Text(placeholder) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = GridHairline,
                        focusedLabelColor = accentColor,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_${tagKey}_filename_input")
                )
                if (willOverwrite) {
                    Text(
                        text = "A file named \"$sanitized\" already exists and will be updated.",
                        style = MaterialTheme.typography.labelSmall,
                        color = ResultantAmber
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmSave(sanitized) },
                enabled = sanitized.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = ObsidianBg),
                modifier = Modifier.testTag("confirm_save_${tagKey}_button")
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

@Composable
private fun OpenMappingFileDialog(
    tagKey: String,
    title: String,
    emptyMessage: String,
    accentColor: Color,
    activeRowFill: Color,
    savedEntries: List<MappingFileEntry>,
    activeFileName: String?,
    onDismiss: () -> Unit,
    onOpenFile: (String) -> Unit,
    onDeleteFile: (String) -> Unit
) {
    val sortedEntries = remember(savedEntries) {
        savedEntries.sortedWith { a, b ->
            SpeedCurveFileManager.compareNaturalNames(a.fileName, b.fileName)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioSurfaceElevated,
        modifier = Modifier.testTag("open_${tagKey}_dialog"),
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
        },
        text = {
            if (sortedEntries.isEmpty()) {
                Text(
                    text = emptyMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(sortedEntries, key = { _, f -> f.fileName }) { idx, entry ->
                        val isActive = entry.fileName == activeFileName
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("saved_${tagKey}_item_$idx")
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isActive) activeRowFill else StudioSurface)
                                .border(
                                    width = 1.dp,
                                    color = if (isActive) accentColor else GridSubtle,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable { onOpenFile(entry.fileName) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = entry.fileName,
                                        style = MonoTelemetryStyle.copy(
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (isActive) {
                                        Text(
                                            text = "OPEN",
                                            style = MonoTelemetryStyle.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
                                            color = TelemetryGreen
                                        )
                                    }
                                }
                                Text(
                                    text = entry.detailText,
                                    style = MonoTelemetryStyle.copy(fontSize = 10.sp),
                                    color = TextSecondary
                                )
                            }

                            IconButton(
                                onClick = { onDeleteFile(entry.fileName) },
                                modifier = Modifier
                                    .testTag("delete_saved_${tagKey}_$idx")
                                    .size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Delete ${entry.fileName}",
                                    tint = ClipRed,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = accentColor)
            }
        }
    )
}
