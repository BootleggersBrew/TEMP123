package com.example.ui.screens

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.CurveInterpolator
import com.example.model.CurvePoint
import com.example.model.SpeedUnit
import com.example.ui.components.SpeedCurveFileToolbar
import com.example.ui.theme.ClipRed
import com.example.ui.theme.GridHairline
import com.example.ui.theme.GridSubtle
import com.example.ui.theme.MonoTelemetryStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ResultantAmber
import com.example.ui.theme.ResultantAmberGlow
import com.example.ui.theme.ResultantAmberMuted
import com.example.ui.theme.SourceCyan
import com.example.ui.theme.SourceCyanMuted
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioSurfaceHighest
import com.example.ui.theme.TelemetryGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VolumeViolet
import com.example.viewmodel.OctaveDriveUiState
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

import androidx.compose.runtime.saveable.rememberSaveable
import com.example.ui.components.AccelCurveSection

private enum class CurveEditorTab(val label: String) {
    SPEED_CURVE("Speed Curve (Ref)"),
    ACCEL_TRIM("Accel Trim (±g)")
}

@Composable
fun CurveEditorScreen(
    state: OctaveDriveUiState,
    onAddPoint: (Float, Float, Float) -> Unit,
    onUpdatePoint: (String, Float, Float, Float?) -> Unit,
    onDeletePoint: (String) -> Unit,
    onNewCurve: () -> Unit,
    onSaveCurve: () -> Unit,
    onSaveCurveAs: (String) -> Unit,
    onOpenCurve: (String) -> Unit,
    onDeleteSavedCurve: (String) -> Unit,
    onClearCurveStatus: () -> Unit,
    onSpeedUnitChange: (SpeedUnit) -> Unit,
    onAddAccelLevel: (Float, Float) -> Unit,
    onUpdateAccelLevel: (String, Float, Float) -> Unit,
    onDeleteAccelLevel: (String) -> Unit,
    onNewAccel: () -> Unit,
    onSaveAccel: () -> Unit,
    onSaveAccelAs: (String) -> Unit,
    onOpenAccel: (String) -> Unit,
    onDeleteSavedAccel: (String) -> Unit,
    onClearAccelStatus: () -> Unit,
    onResetAccelLevels: () -> Unit,
    modifier: Modifier = Modifier
) {
    var editingPoint by remember { mutableStateOf<CurvePoint?>(null) }
    var isAddingNew by remember { mutableStateOf(false) }
    var selectedTab by rememberSaveable { mutableStateOf(CurveEditorTab.SPEED_CURVE) }

    val maxChartSpeed = remember(state.curvePoints, state.speedUnit, state.effectiveSpeed) {
        val maxPt = state.curvePoints.maxOfOrNull { it.speed } ?: state.speedUnit.defaultMaxSpeed
        max(state.speedUnit.defaultMaxSpeed, max(maxPt * 1.15f, state.effectiveSpeed * 1.1f))
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header Row: Title + Speed Unit Toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.curve_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary
                )
                Text(
                    text = if (state.isAccelOverrideActive) {
                        String.format(
                            java.util.Locale.US,
                            "%.1f %s · %+.2f g (%+.1f st) → %s%.2f Oct · Vol %d%%",
                            state.effectiveSpeed,
                            state.speedUnit.label,
                            state.effectiveAccelG,
                            state.accelSemitoneOffset,
                            if (state.activeOctaveShift >= 0f) "+" else "",
                            state.activeOctaveShift,
                            state.activeOutputVolumePercent.roundToInt()
                        )
                    } else {
                        String.format(
                            java.util.Locale.US,
                            "Live: %.1f %s · %.2f g → %s%.2f Oct (%.2fx) · Vol %d%%",
                            state.effectiveSpeed,
                            state.speedUnit.label,
                            state.effectiveAccelG,
                            if (state.activeOctaveShift >= 0f) "+" else "",
                            state.activeOctaveShift,
                            state.pitchRatio,
                            state.activeOutputVolumePercent.roundToInt()
                        )
                    },
                    style = MonoTelemetryStyle.copy(fontSize = 11.sp),
                    color = if (state.isAccelOverrideActive) TelemetryGreen else ResultantAmber
                )
            }

            // Speed Unit Switcher (MPH / KM/H)
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(StudioSurfaceElevated)
                    .border(1.dp, GridHairline, RoundedCornerShape(8.dp))
                    .padding(2.dp)
            ) {
                SpeedUnit.entries.forEach { unit ->
                    val selected = unit == state.speedUnit
                    Box(
                        modifier = Modifier
                            .testTag("unit_${unit.name.lowercase()}")
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (selected) SourceCyan else Color.Transparent)
                            .clickable { onSpeedUnitChange(unit) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = unit.label,
                            style = MonoTelemetryStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                            color = if (selected) ObsidianBg else TextSecondary
                        )
                    }
                }
            }
        }

        // Sub-tab Switcher: Speed Curve (Ref) vs Accel Trim (3 Levels)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(StudioSurfaceElevated)
                .border(1.dp, GridHairline, RoundedCornerShape(10.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            CurveEditorTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                val isAccelTab = tab == CurveEditorTab.ACCEL_TRIM
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .testTag(if (isAccelTab) "curve_subtab_accel" else "curve_subtab_speed")
                        .clip(RoundedCornerShape(7.dp))
                        .background(
                            when {
                                selected && isAccelTab -> TelemetryGreen.copy(alpha = 0.22f)
                                selected -> SourceCyanMuted
                                else -> Color.Transparent
                            }
                        )
                        .border(
                            1.dp,
                            when {
                                selected && isAccelTab -> TelemetryGreen.copy(alpha = 0.7f)
                                selected -> SourceCyan.copy(alpha = 0.7f)
                                else -> Color.Transparent
                            },
                            RoundedCornerShape(7.dp)
                        )
                        .clickable { selectedTab = tab }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tab.label,
                        style = MonoTelemetryStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                        color = when {
                            selected && isAccelTab -> TelemetryGreen
                            selected -> SourceCyan
                            else -> TextSecondary
                        }
                    )
                }
            }
        }

        if (selectedTab == CurveEditorTab.SPEED_CURVE) {
            // Memory Persistence Bar: New, Save, Save As, Open for Editable Mapping Table
            SpeedCurveFileToolbar(
                activeFileName = state.activeCurveFileName,
                hasUnsavedChanges = state.hasUnsavedCurveChanges,
                savedFiles = state.savedCurveFiles,
                statusMessage = state.curveFileStatusMessage,
                onNewCurve = onNewCurve,
                onSaveCurve = onSaveCurve,
                onSaveCurveAs = onSaveCurveAs,
                onOpenCurve = onOpenCurve,
                onDeleteSavedCurve = onDeleteSavedCurve,
                onClearStatus = onClearCurveStatus
            )

            // Responsive Split: Interactive X-Y Curve Graph + Editable Table
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                val sideBySide = maxWidth >= 720.dp
                if (sideBySide) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CurveGraphCard(
                            points = state.curvePoints,
                            speedUnit = state.speedUnit,
                            maxSpeed = maxChartSpeed,
                            liveSpeed = state.effectiveSpeed,
                            liveOctave = state.activeOctaveShift,
                            liveVolumePercent = state.activeOutputVolumePercent,
                            isAccelOverrideActive = state.isAccelOverrideActive,
                            accelSemitoneOffset = state.accelSemitoneOffset,
                            onDragPoint = { id, newSpeed, newOct -> onUpdatePoint(id, newSpeed, newOct, null) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        EditableCurveTableCard(
                            points = state.curvePoints,
                            speedUnit = state.speedUnit,
                            liveSpeed = state.effectiveSpeed,
                            isAccelOverrideActive = state.isAccelOverrideActive,
                            accelSemitoneOffset = state.accelSemitoneOffset,
                            onAddClick = { isAddingNew = true },
                            onEditClick = { editingPoint = it },
                            onDeleteClick = onDeletePoint,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CurveGraphCard(
                            points = state.curvePoints,
                            speedUnit = state.speedUnit,
                            maxSpeed = maxChartSpeed,
                            liveSpeed = state.effectiveSpeed,
                            liveOctave = state.activeOctaveShift,
                            liveVolumePercent = state.activeOutputVolumePercent,
                            isAccelOverrideActive = state.isAccelOverrideActive,
                            accelSemitoneOffset = state.accelSemitoneOffset,
                            onDragPoint = { id, newSpeed, newOct -> onUpdatePoint(id, newSpeed, newOct, null) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(215.dp)
                        )
                        EditableCurveTableCard(
                            points = state.curvePoints,
                            speedUnit = state.speedUnit,
                            liveSpeed = state.effectiveSpeed,
                            isAccelOverrideActive = state.isAccelOverrideActive,
                            accelSemitoneOffset = state.accelSemitoneOffset,
                            onAddClick = { isAddingNew = true },
                            onEditClick = { editingPoint = it },
                            onDeleteClick = onDeletePoint,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                    }
                }
            }
        } else {
            AccelCurveSection(
                levels = state.accelLevels,
                liveAccelG = state.effectiveAccelG,
                baseSpeedOctave = state.baseSpeedOctaveShift,
                activeOctaveShift = state.activeOctaveShift,
                activeSemitoneOffset = state.accelSemitoneOffset,
                isAccelOverrideActive = state.isAccelOverrideActive,
                activeAccelFileName = state.activeAccelFileName,
                hasUnsavedAccelChanges = state.hasUnsavedAccelChanges,
                savedAccelFiles = state.savedAccelFiles,
                accelFileStatusMessage = state.accelFileStatusMessage,
                onAddLevel = onAddAccelLevel,
                onUpdateLevel = onUpdateAccelLevel,
                onDeleteLevel = onDeleteAccelLevel,
                onNewAccel = onNewAccel,
                onSaveAccel = onSaveAccel,
                onSaveAccelAs = onSaveAccelAs,
                onOpenAccel = onOpenAccel,
                onDeleteSavedAccel = onDeleteSavedAccel,
                onClearAccelStatus = onClearAccelStatus,
                onResetLevels = onResetAccelLevels,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        }
    }

    // Add / Edit Breakpoint Modal
    if (isAddingNew) {
        val suggestedSpeed = ((state.curvePoints.maxOfOrNull { it.speed } ?: 0f) + state.speedUnit.stepSize * 2)
        BreakpointEditorDialog(
            title = "Add Speed-Octave-Vol Point",
            initialSpeed = suggestedSpeed,
            initialOctave = 0f,
            initialVolumePercent = CurveInterpolator.MAX_VOLUME_PERCENT,
            speedUnit = state.speedUnit,
            onDismiss = { isAddingNew = false },
            onSave = { s, o, z ->
                onAddPoint(s, o, z)
                isAddingNew = false
            }
        )
    }

    editingPoint?.let { target ->
        BreakpointEditorDialog(
            title = "Edit Breakpoint",
            initialSpeed = target.speed,
            initialOctave = target.octaveShift,
            initialVolumePercent = target.volumePercent,
            speedUnit = state.speedUnit,
            onDismiss = { editingPoint = null },
            onSave = { s, o, z ->
                onUpdatePoint(target.id, s, o, z)
                editingPoint = null
            }
        )
    }
}

@Composable
private fun CurveGraphCard(
    points: List<CurvePoint>,
    speedUnit: SpeedUnit,
    maxSpeed: Float,
    liveSpeed: Float,
    liveOctave: Float,
    liveVolumePercent: Float,
    isAccelOverrideActive: Boolean,
    accelSemitoneOffset: Float,
    onDragPoint: (String, Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val latestPoints by rememberUpdatedState(points)
    val latestMaxSpeed by rememberUpdatedState(maxSpeed)
    val latestOnDrag by rememberUpdatedState(onDragPoint)
    var activeDragId by remember { mutableStateOf<String?>(null) }

    val labelPaint = remember(density) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TextMuted.toArgb()
            textSize = with(density) { 10.sp.toPx() }
            typeface = Typeface.MONOSPACE
        }
    }

    Column(
        modifier = modifier
            .testTag("speed_octave_graph")
            .clip(RoundedCornerShape(14.dp))
            .background(StudioSurface)
            .border(1.dp, GridHairline, RoundedCornerShape(14.dp))
            .padding(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "X: SPEED (${speedUnit.label}) · Y: OCT · Z: VOL%",
                style = MonoTelemetryStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = SourceCyan
            )
            Text(
                text = "Drag X/Y nodes",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }

        Spacer(Modifier.height(6.dp))

        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF06080C))
                .border(1.dp, GridSubtle, RoundedCornerShape(8.dp))
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        val leftPad = with(density) { 32.dp.toPx() }
                        val rightPad = with(density) { 30.dp.toPx() }
                        val topPad = with(density) { 12.dp.toPx() }
                        val bottomPad = with(density) { 22.dp.toPx() }
                        val hitRadius = with(density) { 28.dp.toPx() }

                        detectDragGestures(
                            onDragStart = { offset ->
                                val plotW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                                val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                                var bestId: String? = null
                                var bestDist = hitRadius
                                for (pt in latestPoints) {
                                    val px = leftPad + (pt.speed / latestMaxSpeed).coerceIn(0f, 1f) * plotW
                                    val py = topPad + (1f - ((pt.octaveShift - (-4f)) / 8f).coerceIn(0f, 1f)) * plotH
                                    val d = hypot(offset.x - px, offset.y - py)
                                    if (d < bestDist) {
                                        bestDist = d
                                        bestId = pt.id
                                    }
                                }
                                activeDragId = bestId
                            },
                            onDragEnd = { activeDragId = null },
                            onDragCancel = { activeDragId = null },
                            onDrag = { change, _ ->
                                val dragId = activeDragId ?: return@detectDragGestures
                                change.consume()
                                val plotW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                                val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                                val xNorm = ((change.position.x - leftPad) / plotW).coerceIn(0f, 1f)
                                val yNorm = (1f - ((change.position.y - topPad) / plotH)).coerceIn(0f, 1f)
                                val newSpeed = ((xNorm * latestMaxSpeed) * 2f).roundToInt() / 2f
                                val rawOct = -4f + yNorm * 8f
                                val snappedOct = (rawOct * 20f).roundToInt() / 20f // 0.05 octave steps
                                latestOnDrag(dragId, newSpeed, snappedOct)
                            }
                        )
                    }
            ) {
                val leftPad = with(density) { 32.dp.toPx() }
                val rightPad = with(density) { 30.dp.toPx() }
                val topPad = with(density) { 12.dp.toPx() }
                val bottomPad = with(density) { 22.dp.toPx() }
                val plotW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

                fun xOf(speed: Float): Float = leftPad + (speed / maxSpeed).coerceIn(0f, 1f) * plotW
                fun yOf(oct: Float): Float = topPad + (1f - ((oct + 4f) / 8f).coerceIn(0f, 1f)) * plotH
                fun zOf(volPct: Float): Float = topPad + (1f - (volPct / 100f).coerceIn(0f, 1f)) * plotH

                // Y-axis grid (-4 to +4 octaves)
                labelPaint.textAlign = Paint.Align.RIGHT
                for (oct in listOf(-4f, -3f, -2f, -1f, 0f, 1f, 2f, 3f, 4f)) {
                    val y = yOf(oct)
                    drawLine(
                        color = if (oct == 0f) GridHairline else GridSubtle,
                        start = Offset(leftPad, y),
                        end = Offset(leftPad + plotW, y),
                        strokeWidth = if (oct == 0f) 1.5f else 1f
                    )
                    if (oct.toInt() % 2 == 0) {
                        val label = if (oct > 0f) "+${oct.toInt()}" else "${oct.toInt()}"
                        drawContext.canvas.nativeCanvas.drawText(
                            label,
                            leftPad - 5f,
                            y + labelPaint.textSize * 0.35f,
                            labelPaint
                        )
                    }
                }

                // Right-side Z-axis Volume % scale (100%, 50%, 0%)
                val zAxisPaint = Paint(labelPaint).apply {
                    color = VolumeViolet.toArgb()
                    textAlign = Paint.Align.LEFT
                }
                for (volTick in listOf(0f, 50f, 100f)) {
                    val zy = zOf(volTick)
                    drawContext.canvas.nativeCanvas.drawText(
                        "${volTick.toInt()}%",
                        leftPad + plotW + 4f,
                        zy + zAxisPaint.textSize * 0.35f,
                        zAxisPaint
                    )
                }

                // X-axis grid (5 divisions)
                labelPaint.textAlign = Paint.Align.CENTER
                val steps = 4
                for (i in 0..steps) {
                    val s = (maxSpeed / steps) * i
                    val x = xOf(s)
                    drawLine(
                        color = GridSubtle,
                        start = Offset(x, topPad),
                        end = Offset(x, topPad + plotH),
                        strokeWidth = 1f
                    )
                    drawContext.canvas.nativeCanvas.drawText(
                        "${s.roundToInt()}",
                        x,
                        topPad + plotH + labelPaint.textSize + 5f,
                        labelPaint
                    )
                }

                val sorted = points.sortedBy { it.speed }
                if (sorted.isNotEmpty()) {
                    val linePath = Path()
                    val fillPath = Path()
                    val zeroY = yOf(0f)

                    // Left clamp extension from speed=0
                    val firstX = xOf(0f)
                    val firstY = yOf(sorted.first().octaveShift)
                    linePath.moveTo(firstX, firstY)
                    fillPath.moveTo(firstX, zeroY)
                    fillPath.lineTo(firstX, firstY)

                    for (pt in sorted) {
                        val px = xOf(pt.speed)
                        val py = yOf(pt.octaveShift)
                        linePath.lineTo(px, py)
                        fillPath.lineTo(px, py)
                    }

                    // Right clamp extension to maxSpeed
                    val lastX = xOf(maxSpeed)
                    val lastY = yOf(sorted.last().octaveShift)
                    linePath.lineTo(lastX, lastY)
                    fillPath.lineTo(lastX, lastY)
                    fillPath.lineTo(lastX, zeroY)
                    fillPath.close()

                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                SourceCyan.copy(alpha = 0.18f),
                                ResultantAmber.copy(alpha = 0.08f)
                            ),
                            startY = topPad,
                            endY = topPad + plotH
                        )
                    )
                    drawPath(
                        path = linePath,
                        color = SourceCyan,
                        style = Stroke(
                            width = with(density) { 2.2.dp.toPx() },
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )

                    // Breakpoint nodes
                    for (pt in sorted) {
                        val px = xOf(pt.speed)
                        val py = yOf(pt.octaveShift)
                        val isDragged = pt.id == activeDragId
                        drawCircle(
                            color = ObsidianBg,
                            radius = with(density) { (if (isDragged) 9.dp else 7.dp).toPx() },
                            center = Offset(px, py)
                        )
                        drawCircle(
                            color = if (isDragged) ResultantAmber else SourceCyan,
                            radius = with(density) { (if (isDragged) 6.5.dp else 4.5.dp).toPx() },
                            center = Offset(px, py)
                        )
                    }

                    // Z-axis Audio Out volume curve overlay (0%..100%)
                    val volPath = Path()
                    volPath.moveTo(xOf(0f), zOf(sorted.first().volumePercent))
                    for (pt in sorted) {
                        volPath.lineTo(xOf(pt.speed), zOf(pt.volumePercent))
                    }
                    volPath.lineTo(xOf(maxSpeed), zOf(sorted.last().volumePercent))
                    drawPath(
                        path = volPath,
                        color = VolumeViolet.copy(alpha = 0.85f),
                        style = Stroke(
                            width = with(density) { 1.7.dp.toPx() },
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f)
                        )
                    )
                    for (pt in sorted) {
                        drawCircle(
                            color = VolumeViolet,
                            radius = with(density) { 3.dp.toPx() },
                            center = Offset(xOf(pt.speed), zOf(pt.volumePercent))
                        )
                    }

                    // Revised octave-vs-speed curve overlay when acceleration override is active
                    if (isAccelOverrideActive) {
                        val octOffset = accelSemitoneOffset / 12f
                        val revisedPath = Path()
                        fun clampedY(baseOct: Float): Float = yOf(
                            (baseOct + octOffset).coerceIn(
                                CurveInterpolator.MIN_OCTAVE,
                                CurveInterpolator.MAX_OCTAVE
                            )
                        )
                        revisedPath.moveTo(xOf(0f), clampedY(sorted.first().octaveShift))
                        for (pt in sorted) {
                            revisedPath.lineTo(xOf(pt.speed), clampedY(pt.octaveShift))
                        }
                        revisedPath.lineTo(xOf(maxSpeed), clampedY(sorted.last().octaveShift))

                        drawPath(
                            path = revisedPath,
                            color = TelemetryGreen,
                            style = Stroke(
                                width = with(density) { 2.0.dp.toPx() },
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
                            )
                        )
                    }
                }

                // Live GPS/Bench Speed Crosshair + Live Y/Z indicators
                val lx = xOf(liveSpeed)
                val ly = yOf(liveOctave)
                val lz = zOf(liveVolumePercent)
                drawLine(
                    color = ResultantAmber.copy(alpha = 0.7f),
                    start = Offset(lx, topPad),
                    end = Offset(lx, topPad + plotH),
                    strokeWidth = 1.5f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                )
                drawCircle(
                    color = VolumeViolet.copy(alpha = 0.25f),
                    radius = with(density) { 7.5.dp.toPx() },
                    center = Offset(lx, lz)
                )
                drawCircle(
                    color = VolumeViolet,
                    radius = with(density) { 3.5.dp.toPx() },
                    center = Offset(lx, lz)
                )
                drawCircle(
                    color = ResultantAmber.copy(alpha = 0.25f),
                    radius = with(density) { 10.dp.toPx() },
                    center = Offset(lx, ly)
                )
                drawCircle(
                    color = ResultantAmberGlow,
                    radius = with(density) { 4.dp.toPx() },
                    center = Offset(lx, ly)
                )
            }
        }
    }
}

@Composable
private fun EditableCurveTableCard(
    points: List<CurvePoint>,
    speedUnit: SpeedUnit,
    liveSpeed: Float,
    isAccelOverrideActive: Boolean,
    accelSemitoneOffset: Float,
    onAddClick: () -> Unit,
    onEditClick: (CurvePoint) -> Unit,
    onDeleteClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val sorted = remember(points) { points.sortedBy { it.speed } }

    Column(
        modifier = modifier
            .testTag("editable_curve_table")
            .clip(RoundedCornerShape(14.dp))
            .background(StudioSurface)
            .border(1.dp, GridHairline, RoundedCornerShape(14.dp))
            .padding(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.table_title),
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Button(
                onClick = onAddClick,
                colors = ButtonDefaults.buttonColors(containerColor = SourceCyan, contentColor = ObsidianBg),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .testTag("add_breakpoint_button")
                    .minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = stringResource(R.string.add_point),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Add Row",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        // Table Column Headers
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                .background(StudioSurfaceHighest)
                .padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "X: ${speedUnit.label}",
                style = MonoTelemetryStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = SourceCyan,
                modifier = Modifier.weight(0.9f)
            )
            Text(
                text = "Y: OCT",
                style = MonoTelemetryStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = ResultantAmber,
                modifier = Modifier.weight(0.85f),
                textAlign = TextAlign.Center
            )
            Text(
                text = "Z: VOL",
                style = MonoTelemetryStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = VolumeViolet,
                modifier = Modifier.weight(0.8f),
                textAlign = TextAlign.Center
            )
            Text(
                text = "RATIO",
                style = MonoTelemetryStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = TextSecondary,
                modifier = Modifier.weight(0.75f),
                textAlign = TextAlign.Center
            )
            Text(
                text = "ACTIONS",
                style = MonoTelemetryStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = TextSecondary,
                modifier = Modifier.width(70.dp),
                textAlign = TextAlign.End
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp))
                .background(Color(0xFF0A0D13))
                .border(1.dp, GridSubtle, RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp))
        ) {
            itemsIndexed(sorted, key = { _, pt -> pt.id }) { idx, point ->
                val isNearest = sorted.minByOrNull { kotlin.math.abs(it.speed - liveSpeed) }?.id == point.id
                val revisedOctave = (point.octaveShift + (if (isAccelOverrideActive) accelSemitoneOffset / 12f else 0f))
                    .coerceIn(CurveInterpolator.MIN_OCTAVE, CurveInterpolator.MAX_OCTAVE)
                val ratio = CurveInterpolator.octaveToRatio(revisedOctave)
                val octSign = if (point.octaveShift > 0f) "+" else ""
                val revSign = if (revisedOctave > 0f) "+" else ""

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("curve_row_$idx")
                        .background(
                            if (isNearest) SourceCyanMuted.copy(alpha = 0.25f)
                            else if (idx % 2 == 0) Color.Transparent
                            else StudioSurface.copy(alpha = 0.35f)
                        )
                        .clickable { onEditClick(point) }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(0.9f)
                    ) {
                        if (isNearest) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(TelemetryGreen)
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(
                            text = String.format(java.util.Locale.US, "%.1f", point.speed),
                            style = MonoTelemetryStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                            color = TextPrimary
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(0.85f)
                    ) {
                        Text(
                            text = String.format(java.util.Locale.US, "%s%.2f", octSign, point.octaveShift),
                            style = MonoTelemetryStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                            color = if (point.octaveShift == 0f) TextSecondary else ResultantAmber,
                            textAlign = TextAlign.Center
                        )
                        if (isAccelOverrideActive) {
                            Text(
                                text = String.format(java.util.Locale.US, "→ %s%.2f", revSign, revisedOctave),
                                style = MonoTelemetryStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                color = TelemetryGreen,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    Text(
                        text = "${point.volumePercent.roundToInt()}%",
                        style = MonoTelemetryStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                        color = if (point.volumePercent <= 0.5f) ClipRed else VolumeViolet,
                        modifier = Modifier
                            .weight(0.8f)
                            .testTag("curve_row_z_$idx"),
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = String.format(java.util.Locale.US, "%.2fx", ratio),
                        style = MonoTelemetryStyle.copy(fontSize = 11.sp),
                        color = if (isAccelOverrideActive) TelemetryGreen else TextSecondary,
                        modifier = Modifier.weight(0.75f),
                        textAlign = TextAlign.Center
                    )

                    Row(
                        modifier = Modifier.width(70.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { onEditClick(point) },
                            modifier = Modifier
                                .testTag("edit_point_$idx")
                                .size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = stringResource(R.string.edit_point),
                                tint = SourceCyan,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(
                            onClick = { onDeleteClick(point.id) },
                            enabled = sorted.size > 2,
                            modifier = Modifier
                                .testTag("delete_point_$idx")
                                .size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = stringResource(R.string.delete_point),
                                tint = if (sorted.size > 2) ClipRed else TextMuted.copy(alpha = 0.4f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BreakpointEditorDialog(
    title: String,
    initialSpeed: Float,
    initialOctave: Float,
    initialVolumePercent: Float,
    speedUnit: SpeedUnit,
    onDismiss: () -> Unit,
    onSave: (Float, Float, Float) -> Unit
) {
    var speedText by remember(initialSpeed) {
        mutableStateOf(String.format(java.util.Locale.US, "%.1f", initialSpeed))
    }
    var octaveText by remember(initialOctave) {
        mutableStateOf(String.format(java.util.Locale.US, "%.2f", initialOctave))
    }
    var volumeText by remember(initialVolumePercent) {
        mutableStateOf(String.format(java.util.Locale.US, "%.0f", initialVolumePercent))
    }

    val parsedSpeed = speedText.toFloatOrNull()
    val parsedOctave = octaveText.toFloatOrNull()
    val parsedVolume = volumeText.toFloatOrNull()
    val isValid = parsedSpeed != null && parsedSpeed >= 0f &&
        parsedOctave != null && parsedOctave in CurveInterpolator.MIN_OCTAVE..CurveInterpolator.MAX_OCTAVE &&
        parsedVolume != null && parsedVolume in CurveInterpolator.MIN_VOLUME_PERCENT..CurveInterpolator.MAX_VOLUME_PERCENT

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioSurfaceElevated,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = speedText,
                    onValueChange = { speedText = it },
                    label = { Text("Vehicle Speed X (${speedUnit.label})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SourceCyan,
                        unfocusedBorderColor = GridHairline,
                        focusedLabelColor = SourceCyan,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_speed_input")
                )

                OutlinedTextField(
                    value = octaveText,
                    onValueChange = { octaveText = it },
                    label = { Text("Octave Shift Y (-4.0 to +4.0)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ResultantAmber,
                        unfocusedBorderColor = GridHairline,
                        focusedLabelColor = ResultantAmber,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_octave_input")
                )

                // Quick octave snap buttons
                Text(
                    text = "Quick Octave Snap",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(-4.0f, -3.0f, -2.0f, -1.0f, -0.5f, 0.0f, 0.5f, 1.0f, 2.0f, 3.0f, 4.0f).forEach { snap ->
                        OutlinedButton(
                            onClick = {
                                octaveText = String.format(java.util.Locale.US, "%.2f", snap)
                            },
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = if (snap > 0f) "+$snap" else "$snap",
                                style = MonoTelemetryStyle.copy(fontSize = 11.sp),
                                color = ResultantAmber
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = volumeText,
                    onValueChange = { volumeText = it },
                    label = { Text("Audio Out Volume Z (0% to 100%)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = VolumeViolet,
                        unfocusedBorderColor = GridHairline,
                        focusedLabelColor = VolumeViolet,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_volume_input")
                )

                Slider(
                    value = (parsedVolume ?: initialVolumePercent).coerceIn(0f, 100f),
                    onValueChange = { vol ->
                        volumeText = "${vol.roundToInt()}"
                    },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = VolumeViolet,
                        activeTrackColor = VolumeViolet,
                        inactiveTrackColor = ObsidianBg
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_volume_slider")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(0, 25, 50, 75, 100).forEach { snapPct ->
                        OutlinedButton(
                            onClick = { volumeText = "$snapPct" },
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "$snapPct%",
                                style = MonoTelemetryStyle.copy(fontSize = 11.sp),
                                color = VolumeViolet
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (parsedSpeed != null && parsedOctave != null && parsedVolume != null) {
                        onSave(
                            parsedSpeed.coerceAtLeast(0f),
                            parsedOctave.coerceIn(CurveInterpolator.MIN_OCTAVE, CurveInterpolator.MAX_OCTAVE),
                            parsedVolume.coerceIn(
                                CurveInterpolator.MIN_VOLUME_PERCENT,
                                CurveInterpolator.MAX_VOLUME_PERCENT
                            )
                        )
                    }
                },
                enabled = isValid,
                colors = ButtonDefaults.buttonColors(containerColor = SourceCyan, contentColor = ObsidianBg),
                modifier = Modifier.testTag("dialog_save_point")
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
