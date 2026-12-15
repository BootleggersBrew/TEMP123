package com.example.ui.components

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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AccelCurveEvaluator
import com.example.model.AccelThresholdPoint
import com.example.model.CurveInterpolator
import com.example.model.SavedAccelCurveFile
import com.example.ui.theme.ClipRed
import com.example.ui.theme.GridHairline
import com.example.ui.theme.GridSubtle
import com.example.ui.theme.MonoTelemetryStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ResultantAmber
import com.example.ui.theme.ResultantAmberGlow
import com.example.ui.theme.SourceCyan
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioSurfaceHighest
import com.example.ui.theme.TelemetryGreen
import com.example.ui.theme.TelemetryGreenContainer
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun AccelCurveSection(
    levels: List<AccelThresholdPoint>,
    liveAccelG: Float,
    baseSpeedOctave: Float,
    activeOctaveShift: Float,
    activeSemitoneOffset: Float,
    isAccelOverrideActive: Boolean,
    activeAccelFileName: String?,
    hasUnsavedAccelChanges: Boolean,
    savedAccelFiles: List<SavedAccelCurveFile>,
    accelFileStatusMessage: String?,
    onAddLevel: (accelG: Float, semitones: Float) -> Unit,
    onUpdateLevel: (id: String, accelG: Float, semitones: Float) -> Unit,
    onDeleteLevel: (id: String) -> Unit,
    onNewAccel: () -> Unit,
    onSaveAccel: () -> Unit,
    onSaveAccelAs: (String) -> Unit,
    onOpenAccel: (String) -> Unit,
    onDeleteSavedAccel: (String) -> Unit,
    onClearAccelStatus: () -> Unit,
    onResetLevels: () -> Unit,
    modifier: Modifier = Modifier
) {
    var editingLevel by remember { mutableStateOf<Pair<Int, AccelThresholdPoint>?>(null) }
    var isAddingNew by remember { mutableStateOf(false) }

    val sortedLevels = remember(levels) { levels.sortedBy { it.accelG } }
    val maxChartG = remember(sortedLevels, liveAccelG) {
        val topG = sortedLevels.maxOfOrNull { it.accelG } ?: 0.50f
        max(0.55f, max(topG * 1.22f, liveAccelG * 1.15f))
    }
    val minChartG = remember(sortedLevels, liveAccelG) {
        val botG = sortedLevels.minOfOrNull { it.accelG } ?: 0f
        min(-0.55f, min(botG * 1.22f, liveAccelG * 1.15f))
    }
    val semiSpan = remember(sortedLevels) {
        val maxAbs = sortedLevels.maxOfOrNull { abs(it.semitones) } ?: 12f
        when {
            maxAbs > 24f -> 48f
            maxAbs > 12f -> 24f
            else -> 16f
        }
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Memory Persistence Bar: New, Save, Save As, Open for Acceleration Trim Table
        AccelCurveFileToolbar(
            activeFileName = activeAccelFileName,
            hasUnsavedChanges = hasUnsavedAccelChanges,
            savedFiles = savedAccelFiles,
            statusMessage = accelFileStatusMessage,
            onNewAccel = onNewAccel,
            onSaveAccel = onSaveAccel,
            onSaveAccelAs = onSaveAccelAs,
            onOpenAccel = onOpenAccel,
            onDeleteSavedAccel = onDeleteSavedAccel,
            onClearStatus = onClearAccelStatus
        )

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
                    AccelGraphCard(
                        levels = sortedLevels,
                        minChartG = minChartG,
                        maxChartG = maxChartG,
                        semiSpan = semiSpan,
                        liveAccelG = liveAccelG,
                        activeSemitoneOffset = activeSemitoneOffset,
                        isAccelOverrideActive = isAccelOverrideActive,
                        onDragLevel = onUpdateLevel,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                    AccelTableCard(
                        levels = sortedLevels,
                        liveAccelG = liveAccelG,
                        baseSpeedOctave = baseSpeedOctave,
                        activeOctaveShift = activeOctaveShift,
                        activeSemitoneOffset = activeSemitoneOffset,
                        isAccelOverrideActive = isAccelOverrideActive,
                        onAddClick = { isAddingNew = true },
                        onEditClick = { idx, lvl -> editingLevel = idx to lvl },
                        onDeleteClick = onDeleteLevel,
                        onResetClick = onResetLevels,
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
                    AccelGraphCard(
                        levels = sortedLevels,
                        minChartG = minChartG,
                        maxChartG = maxChartG,
                        semiSpan = semiSpan,
                        liveAccelG = liveAccelG,
                        activeSemitoneOffset = activeSemitoneOffset,
                        isAccelOverrideActive = isAccelOverrideActive,
                        onDragLevel = onUpdateLevel,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(215.dp)
                    )
                    AccelTableCard(
                        levels = sortedLevels,
                        liveAccelG = liveAccelG,
                        baseSpeedOctave = baseSpeedOctave,
                        activeOctaveShift = activeOctaveShift,
                        activeSemitoneOffset = activeSemitoneOffset,
                        isAccelOverrideActive = isAccelOverrideActive,
                        onAddClick = { isAddingNew = true },
                        onEditClick = { idx, lvl -> editingLevel = idx to lvl },
                        onDeleteClick = onDeleteLevel,
                        onResetClick = onResetLevels,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
            }
        }
    }

    if (isAddingNew) {
        val suggestedG = ((sortedLevels.maxOfOrNull { it.accelG } ?: 0f) + 0.15f)
            .coerceIn(AccelCurveEvaluator.MIN_ACCEL_G, AccelCurveEvaluator.MAX_ACCEL_G)
        AccelLevelEditorDialog(
            title = "Add Acceleration Level",
            initialAccelG = suggestedG,
            initialSemitones = 0f,
            onDismiss = { isAddingNew = false },
            onSave = { g, semi ->
                onAddLevel(g, semi)
                isAddingNew = false
            }
        )
    }

    editingLevel?.let { (idx, target) ->
        AccelLevelEditorDialog(
            title = "Edit Acceleration Level L${idx + 1}",
            initialAccelG = target.accelG,
            initialSemitones = target.semitones,
            onDismiss = { editingLevel = null },
            onSave = { g, semi ->
                onUpdateLevel(target.id, g, semi)
                editingLevel = null
            }
        )
    }
}

@Composable
private fun AccelGraphCard(
    levels: List<AccelThresholdPoint>,
    minChartG: Float,
    maxChartG: Float,
    semiSpan: Float,
    liveAccelG: Float,
    activeSemitoneOffset: Float,
    isAccelOverrideActive: Boolean,
    onDragLevel: (String, Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val latestLevels by rememberUpdatedState(levels)
    val latestMinG by rememberUpdatedState(minChartG)
    val latestMaxG by rememberUpdatedState(maxChartG)
    val latestSemiSpan by rememberUpdatedState(semiSpan)
    val latestOnDrag by rememberUpdatedState(onDragLevel)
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
            .testTag("accel_semitone_graph")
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
                text = "X: SEMITONES (REL) · Y: ACCEL (±g)",
                style = MonoTelemetryStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = TelemetryGreen
            )
            Text(
                text = "Drag nodes to shape",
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
                        val leftPad = with(density) { 40.dp.toPx() }
                        val rightPad = with(density) { 12.dp.toPx() }
                        val topPad = with(density) { 12.dp.toPx() }
                        val bottomPad = with(density) { 22.dp.toPx() }
                        val hitRadius = with(density) { 28.dp.toPx() }

                        detectDragGestures(
                            onDragStart = { offset ->
                                val plotW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                                val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                                val gSpan = (latestMaxG - latestMinG).coerceAtLeast(0.1f)
                                var bestId: String? = null
                                var bestDist = hitRadius
                                for (lvl in latestLevels) {
                                    val xNorm = ((lvl.semitones + latestSemiSpan) / (2f * latestSemiSpan)).coerceIn(0f, 1f)
                                    val yNorm = ((lvl.accelG - latestMinG) / gSpan).coerceIn(0f, 1f)
                                    val px = leftPad + xNorm * plotW
                                    val py = topPad + (1f - yNorm) * plotH
                                    val d = hypot(offset.x - px, offset.y - py)
                                    if (d < bestDist) {
                                        bestDist = d
                                        bestId = lvl.id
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
                                val gSpan = (latestMaxG - latestMinG).coerceAtLeast(0.1f)
                                val xNorm = ((change.position.x - leftPad) / plotW).coerceIn(0f, 1f)
                                val yNorm = (1f - ((change.position.y - topPad) / plotH)).coerceIn(0f, 1f)
                                val rawSemi = -latestSemiSpan + xNorm * (2f * latestSemiSpan)
                                val snappedSemi = (rawSemi * 2f).roundToInt() / 2f // 0.5 st steps
                                val rawG = (latestMinG + yNorm * gSpan).coerceIn(
                                    AccelCurveEvaluator.MIN_ACCEL_G,
                                    AccelCurveEvaluator.MAX_ACCEL_G
                                )
                                val snappedG = (rawG * 100f).roundToInt() / 100f
                                latestOnDrag(dragId, snappedG, snappedSemi)
                            }
                        )
                    }
            ) {
                val leftPad = with(density) { 40.dp.toPx() }
                val rightPad = with(density) { 12.dp.toPx() }
                val topPad = with(density) { 12.dp.toPx() }
                val bottomPad = with(density) { 22.dp.toPx() }
                val plotW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                val gSpan = (maxChartG - minChartG).coerceAtLeast(0.1f)

                fun xOf(semi: Float): Float =
                    leftPad + ((semi + semiSpan) / (2f * semiSpan)).coerceIn(0f, 1f) * plotW

                fun yOf(g: Float): Float =
                    topPad + (1f - ((g - minChartG) / gSpan).coerceIn(0f, 1f)) * plotH

                // Y-axis grid (negative to positive g's)
                labelPaint.textAlign = Paint.Align.RIGHT
                val gSteps = 4
                for (i in 0..gSteps) {
                    val gVal = minChartG + (gSpan / gSteps) * i
                    val y = yOf(gVal)
                    drawLine(
                        color = GridSubtle,
                        start = Offset(leftPad, y),
                        end = Offset(leftPad + plotW, y),
                        strokeWidth = 1f
                    )
                    drawContext.canvas.nativeCanvas.drawText(
                        String.format(java.util.Locale.US, "%+.2f", gVal),
                        leftPad - 5f,
                        y + labelPaint.textSize * 0.35f,
                        labelPaint
                    )
                }

                // Highlight 0.00 g horizon line
                if (0f in minChartG..maxChartG) {
                    val zeroGY = yOf(0f)
                    drawLine(
                        color = GridHairline,
                        start = Offset(leftPad, zeroGY),
                        end = Offset(leftPad + plotW, zeroGY),
                        strokeWidth = 1.6f
                    )
                }

                // X-axis grid (semitones)
                labelPaint.textAlign = Paint.Align.CENTER
                val xTicks = listOf(-semiSpan, -semiSpan / 2f, 0f, semiSpan / 2f, semiSpan)
                for (st in xTicks) {
                    val x = xOf(st)
                    drawLine(
                        color = if (st == 0f) GridHairline else GridSubtle,
                        start = Offset(x, topPad),
                        end = Offset(x, topPad + plotH),
                        strokeWidth = if (st == 0f) 1.5f else 1f
                    )
                    val label = if (st > 0f) "+${st.roundToInt()}" else "${st.roundToInt()}"
                    drawContext.canvas.nativeCanvas.drawText(
                        label,
                        x,
                        topPad + plotH + labelPaint.textSize + 5f,
                        labelPaint
                    )
                }

                val sorted = levels.sortedBy { it.accelG }
                if (sorted.isNotEmpty()) {
                    val zeroX = xOf(0f)
                    val zeroLevel = sorted.lastOrNull { abs(it.accelG) < 1e-4f }
                    val negLevels = sorted.filter { it.accelG <= -1e-4f }
                    val posLevels = sorted.filter { it.accelG >= 1e-4f }
                    val deadBandX = xOf(zeroLevel?.semitones ?: 0f)

                    // Deadband (or explicit 0g) vertical segment
                    val deadBottomG = negLevels.lastOrNull()?.accelG ?: minChartG
                    val deadTopG = posLevels.firstOrNull()?.accelG ?: maxChartG
                    val hasActiveZero = zeroLevel != null && abs(zeroLevel.semitones) > 1e-3f
                    drawLine(
                        color = if (hasActiveZero) TelemetryGreen else TextMuted.copy(alpha = 0.65f),
                        start = Offset(deadBandX, yOf(deadBottomG)),
                        end = Offset(deadBandX, yOf(deadTopG)),
                        strokeWidth = with(density) { (if (hasActiveZero) 2.2f else 1.5f).dp.toPx() },
                        pathEffect = if (hasActiveZero) null else PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    )

                    // Positive acceleration stepped staircase
                    if (posLevels.isNotEmpty()) {
                        val posPath = Path()
                        val posFill = Path()
                        val firstY = yOf(posLevels.first().accelG)
                        posPath.moveTo(deadBandX, firstY)
                        posFill.moveTo(zeroX, firstY)
                        posFill.lineTo(deadBandX, firstY)

                        for (i in posLevels.indices) {
                            val cur = posLevels[i]
                            val curX = xOf(cur.semitones)
                            val curY = yOf(cur.accelG)
                            val nextY = if (i < posLevels.lastIndex) {
                                yOf(posLevels[i + 1].accelG)
                            } else {
                                yOf(maxChartG)
                            }
                            posPath.lineTo(curX, curY)
                            posPath.lineTo(curX, nextY)
                            posFill.lineTo(curX, curY)
                            posFill.lineTo(curX, nextY)
                        }
                        posFill.lineTo(zeroX, yOf(maxChartG))
                        posFill.close()

                        drawPath(
                            path = posFill,
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    TelemetryGreen.copy(alpha = 0.08f),
                                    TelemetryGreen.copy(alpha = 0.22f)
                                )
                            )
                        )
                        drawPath(
                            path = posPath,
                            color = TelemetryGreen,
                            style = Stroke(
                                width = with(density) { 2.2.dp.toPx() },
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }

                    // Negative acceleration (braking) stepped staircase
                    if (negLevels.isNotEmpty()) {
                        val negDesc = negLevels.asReversed()
                        val negPath = Path()
                        val negFill = Path()
                        val firstY = yOf(negDesc.first().accelG)
                        negPath.moveTo(deadBandX, firstY)
                        negFill.moveTo(zeroX, firstY)
                        negFill.lineTo(deadBandX, firstY)

                        for (i in negDesc.indices) {
                            val cur = negDesc[i]
                            val curX = xOf(cur.semitones)
                            val curY = yOf(cur.accelG)
                            val nextY = if (i < negDesc.lastIndex) {
                                yOf(negDesc[i + 1].accelG)
                            } else {
                                yOf(minChartG)
                            }
                            negPath.lineTo(curX, curY)
                            negPath.lineTo(curX, nextY)
                            negFill.lineTo(curX, curY)
                            negFill.lineTo(curX, nextY)
                        }
                        negFill.lineTo(zeroX, yOf(minChartG))
                        negFill.close()

                        drawPath(
                            path = negFill,
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    SourceCyan.copy(alpha = 0.20f),
                                    SourceCyan.copy(alpha = 0.06f)
                                )
                            )
                        )
                        drawPath(
                            path = negPath,
                            color = SourceCyan,
                            style = Stroke(
                                width = with(density) { 2.2.dp.toPx() },
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }

                    // Draw breakpoint nodes
                    for ((index, lvl) in sorted.withIndex()) {
                        val px = xOf(lvl.semitones)
                        val py = yOf(lvl.accelG)
                        val crossed = if (abs(lvl.accelG) < 1e-4f) {
                            abs(lvl.semitones) > 1e-3f && isAccelOverrideActive
                        } else if (lvl.accelG > 0f) {
                            liveAccelG >= lvl.accelG
                        } else {
                            liveAccelG <= lvl.accelG
                        }
                        val isDragged = lvl.id == activeDragId

                        drawLine(
                            color = (if (crossed) TelemetryGreen else GridHairline).copy(alpha = 0.45f),
                            start = Offset(leftPad, py),
                            end = Offset(px, py),
                            strokeWidth = 1f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f), 0f)
                        )
                        drawCircle(
                            color = ObsidianBg,
                            radius = with(density) { (if (isDragged) 9.dp else 7.dp).toPx() },
                            center = Offset(px, py)
                        )
                        drawCircle(
                            color = when {
                                isDragged -> ResultantAmber
                                crossed -> TelemetryGreen
                                lvl.accelG < 0f -> SourceCyan
                                else -> TelemetryGreen.copy(alpha = 0.7f)
                            },
                            radius = with(density) { (if (isDragged) 6.5.dp else 4.5.dp).toPx() },
                            center = Offset(px, py)
                        )
                        labelPaint.textAlign = Paint.Align.LEFT
                        drawContext.canvas.nativeCanvas.drawText(
                            "L${index + 1}",
                            (px + 10f).coerceAtMost(leftPad + plotW - 22f),
                            (py + 4f).coerceAtLeast(topPad + labelPaint.textSize),
                            labelPaint
                        )
                    }
                }

                // Live GPS / Bench Acceleration Crosshair
                val clampedLiveG = liveAccelG.coerceIn(minChartG, maxChartG)
                val ly = yOf(clampedLiveG)
                val lx = xOf(activeSemitoneOffset)
                val crosshairColor = if (isAccelOverrideActive) ResultantAmber else TextMuted

                drawLine(
                    color = crosshairColor.copy(alpha = 0.75f),
                    start = Offset(leftPad, ly),
                    end = Offset(leftPad + plotW, ly),
                    strokeWidth = 1.5f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                )
                drawCircle(
                    color = crosshairColor.copy(alpha = 0.25f),
                    radius = with(density) { 10.dp.toPx() },
                    center = Offset(lx, ly)
                )
                drawCircle(
                    color = if (isAccelOverrideActive) ResultantAmberGlow else TextSecondary,
                    radius = with(density) { 4.dp.toPx() },
                    center = Offset(lx, ly)
                )
            }
        }
    }
}

@Composable
private fun AccelTableCard(
    levels: List<AccelThresholdPoint>,
    liveAccelG: Float,
    baseSpeedOctave: Float,
    activeOctaveShift: Float,
    activeSemitoneOffset: Float,
    isAccelOverrideActive: Boolean,
    onAddClick: () -> Unit,
    onEditClick: (Int, AccelThresholdPoint) -> Unit,
    onDeleteClick: (String) -> Unit,
    onResetClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lowestPos = levels.firstOrNull { it.accelG > 0f }?.accelG
    val highestNeg = levels.lastOrNull { it.accelG < 0f }?.accelG

    Column(
        modifier = modifier
            .testTag("editable_accel_table")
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
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Acceleration Trim Table",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Text(
                    text = if (isAccelOverrideActive) {
                        String.format(
                            java.util.Locale.US,
                            "ACTIVE (%+.2f g) · Ref %+.2f %+.1f st → %+.2f Oct",
                            liveAccelG,
                            baseSpeedOctave,
                            activeSemitoneOffset,
                            activeOctaveShift
                        )
                    } else {
                        val bandText = when {
                            highestNeg != null && lowestPos != null ->
                                String.format(java.util.Locale.US, "%.2f..+%.2f g", highestNeg, lowestPos)
                            lowestPos != null ->
                                String.format(java.util.Locale.US, "< +%.2f g", lowestPos)
                            highestNeg != null ->
                                String.format(java.util.Locale.US, "> %.2f g", highestNeg)
                            else -> "Idle"
                        }
                        String.format(
                            java.util.Locale.US,
                            "Deadband (%s) · Ref Speed Curve: %+.2f Oct",
                            bandText,
                            baseSpeedOctave
                        )
                    },
                    style = MonoTelemetryStyle.copy(fontSize = 10.sp),
                    color = if (isAccelOverrideActive) TelemetryGreen else TextSecondary
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onResetClick,
                    modifier = Modifier.testTag("reset_accel_levels_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Reset acceleration levels",
                        tint = SourceCyan
                    )
                }
                Button(
                    onClick = onAddClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TelemetryGreen,
                        contentColor = ObsidianBg
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .testTag("add_accel_button")
                        .minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add acceleration level",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Add Row",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // Table Header Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                .background(StudioSurfaceHighest)
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "LVL",
                style = MonoTelemetryStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = TextSecondary,
                modifier = Modifier.width(42.dp)
            )
            Text(
                text = "X: SEMI",
                style = MonoTelemetryStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = ResultantAmber,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center
            )
            Text(
                text = "Y: ACCEL (g)",
                style = MonoTelemetryStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = TelemetryGreen,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center
            )
            Text(
                text = "REV OCT",
                style = MonoTelemetryStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = TelemetryGreen,
                modifier = Modifier.weight(0.8f),
                textAlign = TextAlign.Center
            )
            Text(
                text = "ACTIONS",
                style = MonoTelemetryStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = TextSecondary,
                modifier = Modifier.width(76.dp),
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
            itemsIndexed(levels, key = { _, lvl -> lvl.id }) { idx, level ->
                val crossed = if (abs(level.accelG) < 1e-4f) {
                    abs(level.semitones) > 1e-3f && isAccelOverrideActive
                } else if (level.accelG > 0f) {
                    liveAccelG >= level.accelG
                } else {
                    liveAccelG <= level.accelG
                }
                val revisedOctave = (baseSpeedOctave + level.semitones / 12f)
                    .coerceIn(CurveInterpolator.MIN_OCTAVE, CurveInterpolator.MAX_OCTAVE)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("accel_row_$idx")
                        .background(
                            if (crossed) TelemetryGreenContainer.copy(alpha = 0.45f)
                            else if (idx % 2 == 0) Color.Transparent
                            else StudioSurface.copy(alpha = 0.35f)
                        )
                        .clickable { onEditClick(idx, level) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.width(42.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (crossed) TelemetryGreen else TextMuted)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "L${idx + 1}",
                            style = MonoTelemetryStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                            color = if (crossed) TelemetryGreen else TextPrimary
                        )
                    }

                    Text(
                        text = String.format(java.util.Locale.US, "%+.1f st", level.semitones),
                        style = MonoTelemetryStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        color = ResultantAmber,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = String.format(java.util.Locale.US, "%+.2f g", level.accelG),
                        style = MonoTelemetryStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                        color = when {
                            crossed -> TelemetryGreen
                            level.accelG < 0f -> SourceCyan
                            else -> TextPrimary
                        },
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = String.format(java.util.Locale.US, "%+.2f", revisedOctave),
                        style = MonoTelemetryStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                        color = if (crossed) TelemetryGreen else TextSecondary,
                        modifier = Modifier.weight(0.8f),
                        textAlign = TextAlign.Center
                    )

                    Row(
                        modifier = Modifier.width(76.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { onEditClick(idx, level) },
                            modifier = Modifier
                                .testTag("edit_accel_$idx")
                                .size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit acceleration level ${idx + 1}",
                                tint = SourceCyan,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(
                            onClick = { onDeleteClick(level.id) },
                            enabled = levels.size > 1,
                            modifier = Modifier
                                .testTag("delete_accel_$idx")
                                .size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Delete acceleration level ${idx + 1}",
                                tint = if (levels.size > 1) ClipRed else TextMuted.copy(alpha = 0.4f),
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
private fun AccelLevelEditorDialog(
    title: String,
    initialAccelG: Float,
    initialSemitones: Float,
    onDismiss: () -> Unit,
    onSave: (accelG: Float, semitones: Float) -> Unit
) {
    var semiText by remember(initialSemitones) {
        mutableStateOf(String.format(java.util.Locale.US, "%.1f", initialSemitones))
    }
    var accelText by remember(initialAccelG) {
        mutableStateOf(String.format(java.util.Locale.US, "%.2f", initialAccelG))
    }

    val parsedSemi = semiText.toFloatOrNull()
    val parsedG = accelText.toFloatOrNull()
    val isValid = parsedSemi != null &&
        parsedSemi in AccelCurveEvaluator.MIN_SEMITONES..AccelCurveEvaluator.MAX_SEMITONES &&
        parsedG != null &&
        parsedG in AccelCurveEvaluator.MIN_ACCEL_G..AccelCurveEvaluator.MAX_ACCEL_G

    fun toggleSign(current: String): String {
        val trimmed = current.trim()
        return if (trimmed.startsWith("-")) trimmed.removePrefix("-") else "-$trimmed"
    }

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
                    value = semiText,
                    onValueChange = { semiText = it },
                    label = { Text("X: Semitones Relative to Speed Curve (-48 to +48)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    trailingIcon = {
                        TextButton(onClick = { semiText = toggleSign(semiText) }) {
                            Text("±", style = MonoTelemetryStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold), color = ResultantAmber)
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ResultantAmber,
                        unfocusedBorderColor = GridHairline,
                        focusedLabelColor = ResultantAmber,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_accel_semitones_input")
                )

                OutlinedTextField(
                    value = accelText,
                    onValueChange = { accelText = it },
                    label = { Text("Y: Acceleration (-2.50 to +2.50 g)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    trailingIcon = {
                        TextButton(onClick = { accelText = toggleSign(accelText) }) {
                            Text("±", style = MonoTelemetryStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold), color = TelemetryGreen)
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TelemetryGreen,
                        unfocusedBorderColor = GridHairline,
                        focusedLabelColor = TelemetryGreen,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_accel_g_input")
                )

                Text(
                    text = "Quick Semitone Snap",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(-12f, -7f, -5f, 0f, 2f, 5f, 7f, 12f, 24f).forEach { snap ->
                        OutlinedButton(
                            onClick = {
                                semiText = String.format(java.util.Locale.US, "%.1f", snap)
                            },
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = if (snap > 0f) "+${snap.toInt()}st" else "${snap.toInt()}st",
                                style = MonoTelemetryStyle.copy(fontSize = 11.sp),
                                color = ResultantAmber
                            )
                        }
                    }
                }

                Text(
                    text = "Quick Acceleration Snap (g)",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(-0.50f, -0.25f, -0.10f, 0.10f, 0.25f, 0.50f).forEach { gSnap ->
                        OutlinedButton(
                            onClick = {
                                accelText = String.format(java.util.Locale.US, "%.2f", gSnap)
                            },
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = String.format(java.util.Locale.US, "%+.2fg", gSnap),
                                style = MonoTelemetryStyle.copy(fontSize = 11.sp),
                                color = if (gSnap < 0f) SourceCyan else TelemetryGreen
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (parsedSemi != null && parsedG != null) {
                        onSave(
                            parsedG.coerceIn(AccelCurveEvaluator.MIN_ACCEL_G, AccelCurveEvaluator.MAX_ACCEL_G),
                            parsedSemi.coerceIn(AccelCurveEvaluator.MIN_SEMITONES, AccelCurveEvaluator.MAX_SEMITONES)
                        )
                    }
                },
                enabled = isValid,
                colors = ButtonDefaults.buttonColors(containerColor = TelemetryGreen, contentColor = ObsidianBg),
                modifier = Modifier.testTag("dialog_save_accel")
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
