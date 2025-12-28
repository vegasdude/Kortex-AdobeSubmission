package test1.example.finalapp.View.components

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.sqrt

// The 4 corner points that define the perspective crop area
data class CornerPoints(
    val topLeft: Offset,
    val topRight: Offset,
    val bottomLeft: Offset,
    val bottomRight: Offset
) {
    companion object {
        // Default corners with 10% margin from edges
        fun createDefault(imageSize: Size): CornerPoints {
            val margin = 0.1f
            return CornerPoints(
                topLeft = Offset(imageSize.width * margin, imageSize.height * margin),
                topRight = Offset(imageSize.width * (1 - margin), imageSize.height * margin),
                bottomLeft = Offset(imageSize.width * margin, imageSize.height * (1 - margin)),
                bottomRight = Offset(imageSize.width * (1 - margin), imageSize.height * (1 - margin))
            )
        }
    }

    // Reset corners to match image bounds
    fun reset(imageSize: Size): CornerPoints {
        return CornerPoints(
            topLeft = Offset(0f, 0f),
            topRight = Offset(imageSize.width, 0f),
            bottomLeft = Offset(0f, imageSize.height),
            bottomRight = Offset(imageSize.width, imageSize.height)
        )
    }
}

enum class CornerType {
    TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT, NONE
}

// Perspective transformation math
object PerspectiveTransform {

    // Warps the quadrilateral crop area into a rectangle
    // Classic perspective transform from source to destination

    fun warpPerspective(
        bitmap: Bitmap,
        corners: CornerPoints,
        displaySize: Size,
        bitmapSize: Size
    ): Bitmap? {
        return try {
            // Scale corners from display coordinates to bitmap coordinates
            val scaleX = bitmapSize.width / displaySize.width
            val scaleY = bitmapSize.height / displaySize.height

            val srcPoints = floatArrayOf(
                corners.topLeft.x * scaleX, corners.topLeft.y * scaleY,
                corners.topRight.x * scaleX, corners.topRight.y * scaleY,
                corners.bottomLeft.x * scaleX, corners.bottomLeft.y * scaleY,
                corners.bottomRight.x * scaleX, corners.bottomRight.y * scaleY
            )

            // Calculate output dimensions based on perspective
            val MAX_DIMENSION = 4096 // Maximum safe dimension to prevent OOM
            val rawWidth = calculateWidth(corners, scaleX)
            val rawHeight = calculateHeight(corners, scaleY)

            println("DEBUG: Raw calculated dimensions: ${rawWidth}x${rawHeight}")
            println("DEBUG: Display size: ${displaySize.width}x${displaySize.height}")
            println("DEBUG: Bitmap size: ${bitmapSize.width}x${bitmapSize.height}")
            println("DEBUG: Scale: ${scaleX}x${scaleY}")

            val width = rawWidth.toInt()
                .coerceAtLeast(100)
                .coerceAtMost(MAX_DIMENSION)
            val height = rawHeight.toInt()
                .coerceAtLeast(100)
                .coerceAtMost(MAX_DIMENSION)

            println("DEBUG: Final dimensions: ${width}x${height}")

            // Additional safety check: validate output bitmap size
            if (width <= 0 || height <= 0 || width > MAX_DIMENSION || height > MAX_DIMENSION) {
                println("ERROR: Invalid output dimensions: ${width}x${height}")
                return null
            }

            val dstPoints = floatArrayOf(
                0f, 0f,
                width.toFloat(), 0f,
                0f, height.toFloat(),
                width.toFloat(), height.toFloat()
            )

            // Create perspective transform matrix
            val matrix = Matrix()
            matrix.setPolyToPoly(srcPoints, 0, dstPoints, 0, 4)

            // Create output bitmap with explicit dimensions
            val outputBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(outputBitmap)

            // Apply the perspective transform
            canvas.drawBitmap(bitmap, matrix, android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))

            outputBitmap
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun calculateWidth(corners: CornerPoints, scale: Float): Float {
        val topWidth = distance(corners.topLeft, corners.topRight)
        val bottomWidth = distance(corners.bottomLeft, corners.bottomRight)
        return ((topWidth + bottomWidth) / 2f) * scale
    }

    private fun calculateHeight(corners: CornerPoints, scale: Float): Float {
        val leftHeight = distance(corners.topLeft, corners.bottomLeft)
        val rightHeight = distance(corners.topRight, corners.bottomRight)
        return ((leftHeight + rightHeight) / 2f) * scale
    }

    private fun distance(p1: Offset, p2: Offset): Float {
        val dx = p2.x - p1.x
        val dy = p2.y - p1.y
        return sqrt(dx * dx + dy * dy)
    }
}

// ============================================================================
// CORNER CROP OVERLAY
// ============================================================================

@Composable
fun CornerCropOverlay(
    cornerPoints: CornerPoints,
    imageSize: Size,
    onCornersChange: (CornerPoints) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeCorner by remember { mutableStateOf(CornerType.NONE) }
    var localCorners by remember { mutableStateOf(cornerPoints) }
    var isDragging by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val handleSize = with(density) { 50.dp.toPx() } // Large touch target

    // Update local corners when prop changes from outside
    LaunchedEffect(cornerPoints) {
        if (!isDragging) {
            localCorners = cornerPoints
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset ->
                        isDragging = true

                        // Detect which corner was touched
                        activeCorner = when {
                            distance(offset, localCorners.topLeft) <= handleSize ->
                                CornerType.TOP_LEFT
                            distance(offset, localCorners.topRight) <= handleSize ->
                                CornerType.TOP_RIGHT
                            distance(offset, localCorners.bottomLeft) <= handleSize ->
                                CornerType.BOTTOM_LEFT
                            distance(offset, localCorners.bottomRight) <= handleSize ->
                                CornerType.BOTTOM_RIGHT
                            else -> CornerType.NONE
                        }
                    },
                    onDrag = { _, dragAmount ->
                        if (activeCorner != CornerType.NONE) {
                            val newCorners = when (activeCorner) {
                                CornerType.TOP_LEFT -> localCorners.copy(
                                    topLeft = constrainPoint(
                                        localCorners.topLeft + dragAmount,
                                        imageSize
                                    )
                                )
                                CornerType.TOP_RIGHT -> localCorners.copy(
                                    topRight = constrainPoint(
                                        localCorners.topRight + dragAmount,
                                        imageSize
                                    )
                                )
                                CornerType.BOTTOM_LEFT -> localCorners.copy(
                                    bottomLeft = constrainPoint(
                                        localCorners.bottomLeft + dragAmount,
                                        imageSize
                                    )
                                )
                                CornerType.BOTTOM_RIGHT -> localCorners.copy(
                                    bottomRight = constrainPoint(
                                        localCorners.bottomRight + dragAmount,
                                        imageSize
                                    )
                                )
                                CornerType.NONE -> localCorners
                            }

                            localCorners = newCorners
                            onCornersChange(newCorners)
                        }
                    },
                    onDragEnd = {
                        activeCorner = CornerType.NONE
                        isDragging = false
                    }
                )
            }
    ) {
        // Draw the perspective crop overlay
        drawPerspectiveOverlay(localCorners, size, activeCorner)
    }
}

private fun distance(p1: Offset, p2: Offset): Float {
    val dx = p2.x - p1.x
    val dy = p2.y - p1.y
    return sqrt(dx * dx + dy * dy)
}

private fun constrainPoint(point: Offset, imageSize: Size): Offset {
    return Offset(
        point.x.coerceIn(0f, imageSize.width),
        point.y.coerceIn(0f, imageSize.height)
    )
}

private fun DrawScope.drawPerspectiveOverlay(
    corners: CornerPoints,
    canvasSize: Size,
    activeCorner: CornerType
) {
    // Create path for the quadrilateral
    val quadPath = Path().apply {
        moveTo(corners.topLeft.x, corners.topLeft.y)
        lineTo(corners.topRight.x, corners.topRight.y)
        lineTo(corners.bottomRight.x, corners.bottomRight.y)
        lineTo(corners.bottomLeft.x, corners.bottomLeft.y)
        close()
    }

    // Draw darkened overlay outside the quad
    // Note: This is a simplified version. For perfect masking, you'd need clip operations
    val overlayColor = Color.Black.copy(alpha = 0.6f)

    // Draw semi-transparent overlay over entire canvas
    drawRect(
        color = overlayColor,
        size = canvasSize
    )

    // Draw the quadrilateral border (white lines)
    drawPath(
        path = quadPath,
        color = Color.White,
        style = Stroke(width = 3.dp.toPx())
    )

    // Draw grid lines inside quadrilateral for perspective guidance
    drawGridLines(corners, Color.White.copy(alpha = 0.3f))

    // Draw corner handles
    val handleRadius = 18.dp.toPx()
    val corners_list = listOf(
        Triple(corners.topLeft, CornerType.TOP_LEFT, "TL"),
        Triple(corners.topRight, CornerType.TOP_RIGHT, "TR"),
        Triple(corners.bottomLeft, CornerType.BOTTOM_LEFT, "BL"),
        Triple(corners.bottomRight, CornerType.BOTTOM_RIGHT, "BR")
    )

    corners_list.forEach { (position, corner, _) ->
        val isActive = activeCorner == corner
        val radius = if (isActive) handleRadius * 1.5f else handleRadius
        val color = if (isActive) Color.Cyan else Color.White

        // Draw handle outer circle
        drawCircle(
            color = color,
            radius = radius,
            center = position
        )

        // Draw handle border
        drawCircle(
            color = Color.Black,
            radius = radius,
            center = position,
            style = Stroke(width = 3.dp.toPx())
        )

        // Draw inner dot
        drawCircle(
            color = Color.Black,
            radius = radius * 0.4f,
            center = position
        )
    }
}

private fun DrawScope.drawGridLines(corners: CornerPoints, color: Color) {
    val strokeWidth = 1.dp.toPx()

    // Vertical grid lines (thirds)
    for (i in 1..2) {
        val t = i / 3f
        val topPoint = Offset(
            corners.topLeft.x + (corners.topRight.x - corners.topLeft.x) * t,
            corners.topLeft.y + (corners.topRight.y - corners.topLeft.y) * t
        )
        val bottomPoint = Offset(
            corners.bottomLeft.x + (corners.bottomRight.x - corners.bottomLeft.x) * t,
            corners.bottomLeft.y + (corners.bottomRight.y - corners.bottomLeft.y) * t
        )

        drawLine(
            color = color,
            start = topPoint,
            end = bottomPoint,
            strokeWidth = strokeWidth
        )
    }

    // Horizontal grid lines (thirds)
    for (i in 1..2) {
        val t = i / 3f
        val leftPoint = Offset(
            corners.topLeft.x + (corners.bottomLeft.x - corners.topLeft.x) * t,
            corners.topLeft.y + (corners.bottomLeft.y - corners.topLeft.y) * t
        )
        val rightPoint = Offset(
            corners.topRight.x + (corners.bottomRight.x - corners.topRight.x) * t,
            corners.topRight.y + (corners.bottomRight.y - corners.topRight.y) * t
        )

        drawLine(
            color = color,
            start = leftPoint,
            end = rightPoint,
            strokeWidth = strokeWidth
        )
    }
}

// ============================================================================
// CORNER CROP TOOLBAR
// ============================================================================

@Composable
fun CornerCropToolbar(
    onCancel: () -> Unit,
    onReset: () -> Unit,
    onApply: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.Transparent
        ),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Cancel button
            IconButton(
                onClick = onCancel,
                modifier = Modifier
                    .size(48.dp)
                    .background(
                        Color.White.copy(alpha = 0.2f),
                        shape = CircleShape
                    )
            ) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Cancel",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }

            // Reset button
            IconButton(
                onClick = onReset,
                modifier = Modifier
                    .size(48.dp)
                    .background(
                        Color.White.copy(alpha = 0.2f),
                        shape = CircleShape
                    )
            ) {
                Icon(
                    Icons.Default.Refresh,
                    contentDescription = "Reset",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }

            // Apply button
            IconButton(
                onClick = onApply,
                modifier = Modifier
                    .size(48.dp)
                    .background(
                        Color.White.copy(alpha = 0.3f),
                        shape = CircleShape
                    )
            ) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = "Apply",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}