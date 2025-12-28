package test1.example.finalapp.component.adjust

import android.graphics.PointF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

// Interactive tone curve editor - lets you adjust RGB curves with touch
// Drag points around, tap to add new ones, double-tap to remove
@Composable
fun CurveEditorComposable(
    currentCurve: ToneCurveData,
    selectedChannel: CurveChannel,
    onCurveChanged: (ToneCurveData) -> Unit,
    modifier: Modifier = Modifier
) {
    var draggedPointIndex by remember { mutableStateOf<Int?>(null) }
    var isDragging by remember { mutableStateOf(false) }

    // Keep local copy so dragging feels smooth (don't wait for parent updates)
    var localPoints by remember { mutableStateOf<List<PointF>>(emptyList()) }

    // Sync with parent when we're not actively dragging
    LaunchedEffect(currentCurve, selectedChannel, isDragging) {
        if (!isDragging) {
            localPoints = when (selectedChannel) {
                CurveChannel.MASTER -> currentCurve.masterCurve
                CurveChannel.RED -> currentCurve.redCurve
                CurveChannel.GREEN -> currentCurve.greenCurve
                CurveChannel.BLUE -> currentCurve.blueCurve
            }
        }
    }

    val channelColor = when (selectedChannel) {
        CurveChannel.MASTER -> Color.White
        CurveChannel.RED -> Color.Red
        CurveChannel.GREEN -> Color.Green
        CurveChannel.BLUE -> Color.Blue
    }

    val currentPoints = localPoints

    Column(modifier = modifier) {
        // Buttons for picking which channel to edit (Master/Red/Green/Blue)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            CurveChannel.entries.forEach { channel ->
                FilterChip(
                    selected = selectedChannel == channel,
                    onClick = { /* Handle channel change in parent */ },
                    label = {
                        Text(
                            text = when (channel) {
                                CurveChannel.MASTER -> "Master"
                                CurveChannel.RED -> "Red"
                                CurveChannel.GREEN -> "Green"
                                CurveChannel.BLUE -> "Blue"
                            },
                            color = if (selectedChannel == channel) Color.White else Color.Gray
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = when (channel) {
                            CurveChannel.MASTER -> Color.DarkGray
                            CurveChannel.RED -> Color.Red.copy(alpha = 0.5f)
                            CurveChannel.GREEN -> Color.Green.copy(alpha = 0.5f)
                            CurveChannel.BLUE -> Color.Blue.copy(alpha = 0.5f)
                        }
                    )
                )
            }
        }

        // The actual curve drawing canvas
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp)
                .background(Color(0xFF1E1E1E))
                .pointerInput(currentPoints, selectedChannel) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val canvasWidth = size.width.toFloat()
                        val canvasHeight = size.height.toFloat()

                        // Figure out which point they're trying to drag
                        var draggedIndex = findClosestPoint(
                            currentPoints,
                            down.position,
                            canvasWidth,
                            canvasHeight
                        )

                        if (draggedIndex != null && draggedIndex!! > 0 && draggedIndex!! < currentPoints.size - 1) {
                            draggedPointIndex = draggedIndex
                            isDragging = true // stop parent from messing with our points while dragging

                            // Handle the drag - update locally for smooth visuals
                            drag(down.id) { change ->
                                change.consume()

                                val newX = (change.position.x / canvasWidth * 255f)
                                    .coerceIn(
                                        currentPoints[draggedIndex!! - 1].x + 1f,
                                        currentPoints[draggedIndex!! + 1].x - 1f
                                    )
                                val newY = ((1f - change.position.y / canvasHeight) * 255f)
                                    .coerceIn(0f, 255f)

                                // Update immediately for smooth dragging feel
                                val newPoints = currentPoints.toMutableList()
                                newPoints[draggedIndex!!] = PointF(newX, newY)
                                localPoints = newPoints
                            }

                            // Finished dragging - now tell the parent the final position
                            draggedPointIndex = null
                            isDragging = false

                            // Send the complete curve back to parent
                            val updatedCurve = currentCurve.updatePoint(
                                selectedChannel,
                                draggedIndex!!,
                                localPoints[draggedIndex!!]
                            )
                            onCurveChanged(updatedCurve)
                        }
                    }
                }
                .pointerInput(currentPoints) {
                    detectTapGestures(
                        onTap = { offset ->
                            // Tap to add a new control point
                            val canvasWidth = size.width.toFloat()
                            val canvasHeight = size.height.toFloat()

                            val x = (offset.x / canvasWidth * 255f).coerceIn(1f, 254f)
                            val y = ((1f - offset.y / canvasHeight) * 255f).coerceIn(0f, 255f)

                            val updatedCurve = currentCurve.addPoint(
                                selectedChannel,
                                PointF(x, y)
                            )
                            onCurveChanged(updatedCurve)
                        },
                        onDoubleTap = { offset ->
                            // Double-tap to remove a point
                            val canvasWidth = size.width.toFloat()
                            val canvasHeight = size.height.toFloat()

                            val pointIndex = findClosestPoint(
                                currentPoints,
                                offset,
                                canvasWidth,
                                canvasHeight
                            )

                            pointIndex?.let { index ->
                                if (index > 0 && index < currentPoints.size - 1) {
                                    val updatedCurve = currentCurve.removePoint(
                                        selectedChannel,
                                        index
                                    )
                                    onCurveChanged(updatedCurve)
                                }
                            }
                        }
                    )
                }
        ) {
            val canvasWidth = size.width
            val canvasHeight = size.height

            // Draw grid
            val gridColor = Color.Gray.copy(alpha = 0.3f)
            val gridLines = 4

            for (i in 1 until gridLines) {
                val x = canvasWidth * i / gridLines
                val y = canvasHeight * i / gridLines

                // Vertical lines
                drawLine(
                    color = gridColor,
                    start = Offset(x, 0f),
                    end = Offset(x, canvasHeight),
                    strokeWidth = 1f
                )

                // Horizontal lines
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(canvasWidth, y),
                    strokeWidth = 1f
                )
            }

            // Draw diagonal reference line (linear curve)
            drawLine(
                color = Color.Gray.copy(alpha = 0.5f),
                start = Offset(0f, canvasHeight),
                end = Offset(canvasWidth, 0f),
                strokeWidth = 1.5f
            )

            // Draw smooth curve using Catmull-Rom spline (fancy math for smooth interpolation)
            val path = Path()
            if (currentPoints.size >= 2) {
                // Generate tons of points between control points for smooth curve
                val smoothPoints = generateSmoothCurve(currentPoints, canvasWidth, canvasHeight)

                smoothPoints.forEachIndexed { index, offset ->
                    if (index == 0) {
                        path.moveTo(offset.x, offset.y)
                    } else {
                        path.lineTo(offset.x, offset.y)
                    }
                }
            }

            drawPath(
                path = path,
                color = channelColor,
                style = Stroke(width = 3f)
            )

            // Draw control points
            currentPoints.forEachIndexed { index, point ->
                val x = point.x / 255f * canvasWidth
                val y = (1f - point.y / 255f) * canvasHeight

                val pointColor = if (index == draggedPointIndex) {
                    Color.Yellow
                } else {
                    channelColor
                }

                val pointRadius = if (index == 0 || index == currentPoints.size - 1) {
                    6f // Smaller for endpoints
                } else {
                    8f
                }

                // Outer circle (stroke)
                drawCircle(
                    color = Color.Black,
                    radius = pointRadius + 2f,
                    center = Offset(x, y)
                )

                // Inner circle (fill)
                drawCircle(
                    color = pointColor,
                    radius = pointRadius,
                    center = Offset(x, y)
                )
            }
        }

        // Instructions
        Text(
            text = "Tap to add • Drag to move • Double-tap to remove",
            style = MaterialTheme.typography.bodySmall,
            color = Color.Gray,
            modifier = Modifier.padding(8.dp)
        )
    }
}

/**
 * Generate smooth curve points using Catmull-Rom spline interpolation
 */
private fun generateSmoothCurve(
    controlPoints: List<PointF>,
    canvasWidth: Float,
    canvasHeight: Float,
    segments: Int = 50
): List<Offset> {
    if (controlPoints.size < 2) return emptyList()

    val smoothPoints = mutableListOf<Offset>()

    // For each segment between control points
    for (i in 0 until controlPoints.size - 1) {
        val p0 = controlPoints.getOrNull(i - 1) ?: controlPoints[i]
        val p1 = controlPoints[i]
        val p2 = controlPoints[i + 1]
        val p3 = controlPoints.getOrNull(i + 2) ?: controlPoints[i + 1]

        // Generate smooth points between p1 and p2
        val segmentPoints = if (i == controlPoints.size - 2) segments else segments / 2
        for (j in 0..segmentPoints) {
            val t = j.toFloat() / segmentPoints

            // Catmull-Rom spline formula
            val x = catmullRomSpline(p0.x, p1.x, p2.x, p3.x, t)
            val y = catmullRomSpline(p0.y, p1.y, p2.y, p3.y, t)

            // Convert to canvas coordinates
            val canvasX = x / 255f * canvasWidth
            val canvasY = (1f - y / 255f) * canvasHeight

            smoothPoints.add(Offset(canvasX, canvasY))
        }
    }

    return smoothPoints
}

/**
 * Catmull-Rom spline interpolation formula
 */
private fun catmullRomSpline(p0: Float, p1: Float, p2: Float, p3: Float, t: Float): Float {
    val t2 = t * t
    val t3 = t2 * t

    return 0.5f * (
        (2f * p1) +
        (-p0 + p2) * t +
        (2f * p0 - 5f * p1 + 4f * p2 - p3) * t2 +
        (-p0 + 3f * p1 - 3f * p2 + p3) * t3
    )
}

/**
 * Find the closest control point to a touch position
 */
private fun findClosestPoint(
    points: List<PointF>,
    touchOffset: Offset,
    canvasWidth: Float,
    canvasHeight: Float
): Int? {
    val threshold = 50f // Touch threshold in pixels

    var closestIndex: Int? = null
    var closestDistance = Float.MAX_VALUE

    points.forEachIndexed { index, point ->
        val x = point.x / 255f * canvasWidth
        val y = (1f - point.y / 255f) * canvasHeight

        val dx = x - touchOffset.x
        val dy = y - touchOffset.y
        val distance = kotlin.math.sqrt(dx * dx + dy * dy)

        if (distance < threshold && distance < closestDistance) {
            closestDistance = distance
            closestIndex = index
        }
    }

    return closestIndex
}

// Row of buttons to switch between Master/Red/Green/Blue channels
@Composable
fun CurveChannelSelector(
    selectedChannel: CurveChannel,
    onChannelSelected: (CurveChannel) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        CurveChannel.entries.forEach { channel ->
            val isSelected = selectedChannel == channel

            Button(
                onClick = { onChannelSelected(channel) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isSelected) {
                        when (channel) {
                            CurveChannel.MASTER -> Color.White
                            CurveChannel.RED -> Color.Red
                            CurveChannel.GREEN -> Color.Green
                            CurveChannel.BLUE -> Color.Blue
                        }
                    } else {
                        Color.DarkGray
                    },
                    contentColor = if (isSelected) Color.Black else Color.White
                ),
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp)
            ) {
                Text(
                    text = when (channel) {
                        CurveChannel.MASTER -> "RGB"
                        CurveChannel.RED -> "R"
                        CurveChannel.GREEN -> "G"
                        CurveChannel.BLUE -> "B"
                    }
                )
            }
        }
    }
}

