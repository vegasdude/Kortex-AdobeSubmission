package test1.example.finalapp.View.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Matrix
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventType
import kotlin.math.sqrt

// Manual brush painting canvas for masks
// Zoom and pan to get those fine details
@Composable
fun ManualMaskPainter(
    imageBitmap: Bitmap?,
    initialMask: Bitmap,
    brushSize: Float,
    isEraseMode: Boolean,
    imageBounds: androidx.compose.ui.geometry.Rect,
    originalWidth: Int,
    originalHeight: Int,
    onMaskUpdated: (Bitmap) -> Unit,
    modifier: Modifier = Modifier
) {
    // Editable copy of the mask
    val mutableMask = remember(initialMask) {
        initialMask.copy(Bitmap.Config.ARGB_8888, true)
    }

    // Zoom and pan state
    var scale by remember { mutableStateOf(1f) }
    var offsetX by remember { mutableStateOf(0f) }
    var offsetY by remember { mutableStateOf(0f) }

    // Current stroke path
    var currentPath by remember { mutableStateOf<List<Offset>>(emptyList()) }

    // Counter to force recomposition
    var strokeCounter by remember { mutableStateOf(0) }

    // Drawing vs transforming
    var isDrawing by remember { mutableStateOf(false) }

    // Brush paint config
    val maskPaint = remember {
        Paint().apply {
            isAntiAlias = true
            strokeWidth = brushSize
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
    }

    // Update paint when brush settings change
    LaunchedEffect(brushSize, isEraseMode) {
        maskPaint.strokeWidth = brushSize
        if (isEraseMode) {
            maskPaint.color = android.graphics.Color.TRANSPARENT
            maskPaint.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        } else {
            // WHITE like SAM masks
            maskPaint.color = android.graphics.Color.WHITE
            maskPaint.alpha = 255
            maskPaint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_OVER)
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(strokeCounter) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val pointers = event.changes

                        when {
                            // Two or more fingers = zoom and pan
                            pointers.size >= 2 -> {
                                if (isDrawing) {
                                    // Cancel drawing if second finger detected
                                    currentPath = emptyList()
                                    isDrawing = false
                                }

                                val firstPointer = pointers[0]
                                val secondPointer = pointers[1]

                                // Calculate distance for pinch zoom
                                val distance = sqrt(
                                    (firstPointer.position.x - secondPointer.position.x).let { it * it } +
                                    (firstPointer.position.y - secondPointer.position.y).let { it * it }
                                )

                                if (event.type == PointerEventType.Move) {
                                    // Calculate previous distance for zoom
                                    val prevDistance = sqrt(
                                        (firstPointer.previousPosition.x - secondPointer.previousPosition.x).let { it * it } +
                                        (firstPointer.previousPosition.y - secondPointer.previousPosition.y).let { it * it }
                                    )

                                    if (prevDistance > 0) {
                                        val zoomChange = distance / prevDistance
                                        val newScale = (scale * zoomChange).coerceIn(0.5f, 5f)

                                        // Zoom towards the center point between fingers
                                        val centerX = (firstPointer.position.x + secondPointer.position.x) / 2
                                        val centerY = (firstPointer.position.y + secondPointer.position.y) / 2

                                        // Adjust offset to zoom towards the pinch center
                                        offsetX = centerX - (centerX - offsetX) * (newScale / scale)
                                        offsetY = centerY - (centerY - offsetY) * (newScale / scale)

                                        scale = newScale
                                    }

                                    // Calculate pan
                                    val prevCenterX = (firstPointer.previousPosition.x + secondPointer.previousPosition.x) / 2
                                    val prevCenterY = (firstPointer.previousPosition.y + secondPointer.previousPosition.y) / 2
                                    val centerX = (firstPointer.position.x + secondPointer.position.x) / 2
                                    val centerY = (firstPointer.position.y + secondPointer.position.y) / 2

                                    offsetX += (centerX - prevCenterX)
                                    offsetY += (centerY - prevCenterY)
                                }

                                // Consume the event
                                pointers.forEach { it.consume() }
                            }

                            // One finger = drawing
                            pointers.size == 1 -> {
                                val pointer = pointers[0]

                                // Transform screen coordinates to image space
                                // First, apply inverse of zoom/pan transformation
                                val canvasX = (pointer.position.x - offsetX) / scale
                                val canvasY = (pointer.position.y - offsetY) / scale

                                // Then check if it's within the original image bounds
                                val transformedOffset = Offset(canvasX, canvasY)

                                when {
                                    event.type == PointerEventType.Press -> {
                                        if (imageBounds.contains(transformedOffset)) {
                                            isDrawing = true
                                            currentPath = listOf(transformedOffset)
                                        }
                                    }
                                    event.type == PointerEventType.Move && isDrawing -> {
                                        if (imageBounds.contains(transformedOffset)) {
                                            currentPath = currentPath + transformedOffset
                                        }
                                    }
                                    event.type == PointerEventType.Release && isDrawing -> {
                                        // Convert canvas path to image coordinates and draw on mask
                                        if (currentPath.isNotEmpty()) {
                                            val canvas = Canvas(mutableMask)

                                            // Scale factors from display to original image
                                            val scaleX = originalWidth.toFloat() / imageBounds.width
                                            val scaleY = originalHeight.toFloat() / imageBounds.height

                                            // Draw the path on the mask
                                            for (i in 0 until currentPath.size - 1) {
                                                val start = currentPath[i]
                                                val end = currentPath[i + 1]

                                                // Convert to image coordinates
                                                val startX = (start.x - imageBounds.left) * scaleX
                                                val startY = (start.y - imageBounds.top) * scaleY
                                                val endX = (end.x - imageBounds.left) * scaleX
                                                val endY = (end.y - imageBounds.top) * scaleY

                                                canvas.drawLine(startX, startY, endX, endY, maskPaint)
                                            }

                                            // Notify mask updated
                                            onMaskUpdated(mutableMask)

                                            // Force recomposition
                                            strokeCounter++
                                        }
                                        currentPath = emptyList()
                                        isDrawing = false
                                    }
                                }

                                // Consume the event only if drawing
                                if (isDrawing) {
                                    pointer.consume()
                                }
                            }
                        }
                    }
                }
            }
    ) {
        // Apply zoom and pan transformation for drawing
        val canvasWidth = size.width
        val canvasHeight = size.height

        // Draw everything with zoom/pan transformation
        drawIntoCanvas { canvas ->
            canvas.save()

            // Apply transformations
            canvas.translate(offsetX, offsetY)
            canvas.scale(scale, scale)

            // Draw the base image first
            imageBitmap?.let { bitmap ->
                canvas.nativeCanvas.drawBitmap(
                    bitmap,
                    null,
                    imageBounds.let {
                        android.graphics.RectF(it.left, it.top, it.right, it.bottom)
                    },
                    null // No paint = full opacity
                )
            }

            // Draw the mask bitmap on top with transparency
            canvas.nativeCanvas.drawBitmap(
                mutableMask,
                null,
                imageBounds.let {
                    android.graphics.RectF(it.left, it.top, it.right, it.bottom)
                },
                Paint().apply { alpha = 128 }
            )

            canvas.restore()
        }

        // Draw the current path being drawn (also with transformation)
        if (currentPath.size >= 2) {
            drawIntoCanvas { canvas ->
                canvas.save()

                // Apply same transformations
                canvas.translate(offsetX, offsetY)
                canvas.scale(scale, scale)

                for (i in 0 until currentPath.size - 1) {
                    val start = currentPath[i]
                    val end = currentPath[i + 1]

                    val paint = Paint().apply {
                        color = if (isEraseMode)
                            android.graphics.Color.argb(128, 255, 0, 0) // Red with alpha
                        else
                            android.graphics.Color.argb(179, 0, 255, 0) // Green with alpha
                        strokeWidth = brushSize / (originalWidth.toFloat() / imageBounds.width)
                        style = Paint.Style.STROKE
                        strokeCap = Paint.Cap.ROUND
                    }

                    canvas.nativeCanvas.drawLine(
                        start.x, start.y, end.x, end.y, paint
                    )
                }

                canvas.restore()
            }
        }
    }
}

