package test1.example.finalapp.View.components

import android.graphics.Bitmap
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.min

// Which corner handle the user is dragging
enum class CropHandle {
    TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT, NONE
}

// Crop calculation utilities
object CropEngine {

    fun createDefaultRect(imageSize: Size, aspectRatio: AspectRatioOption): RectF {
        val centerX = imageSize.width / 2f
        val centerY = imageSize.height / 2f

        // Start with 70% of the smaller dimension
        val baseSize = min(imageSize.width, imageSize.height) * 0.7f

        val (width, height) = when (aspectRatio.ratio) {
            null -> baseSize to baseSize // Freeform defaults to square
            else -> {
                val ratio = aspectRatio.ratio
                if (ratio >= 1f) {
                    // Landscape/Square (wider than tall)
                    val height = baseSize
                    val width = height * ratio
                    if (width > imageSize.width * 0.9f) {
                        val adjustedWidth = imageSize.width * 0.9f
                        adjustedWidth to (adjustedWidth / ratio)
                    } else {
                        width to height
                    }
                } else {
                    // Portrait: height > width
                    val width = baseSize
                    val height = width / ratio
                    if (height > imageSize.height * 0.9f) {
                        val adjustedHeight = imageSize.height * 0.9f
                        (adjustedHeight * ratio) to adjustedHeight
                    } else {
                        width to height
                    }
                }
            }
        }

        return RectF(
            centerX - width / 2f,
            centerY - height / 2f,
            centerX + width / 2f,
            centerY + height / 2f
        )
    }

    fun recalcRectForAspectRatio(currentRect: RectF, newRatio: Float?, imageSize: Size): RectF {
        if (newRatio == null) return currentRect

        val centerX = currentRect.centerX()
        val centerY = currentRect.centerY()
        val currentArea = currentRect.width() * currentRect.height()

        // Calculate new dimensions maintaining approximate area
        val newHeight = kotlin.math.sqrt(currentArea / newRatio)
        val newWidth = newHeight * newRatio

        val newRect = RectF(
            centerX - newWidth / 2f,
            centerY - newHeight / 2f,
            centerX + newWidth / 2f,
            centerY + newHeight / 2f
        )

        return constrainToBounds(newRect, imageSize)
    }

    fun enforceAspectRatio(rect: RectF, targetRatio: Float, handle: CropHandle): RectF {
        val newRect = RectF(rect)
        val currentRatio = rect.width() / rect.height()

        // Only adjust if ratio is off
        if (abs(currentRatio - targetRatio) < 0.01f) {
            return newRect
        }

        when (handle) {
            CropHandle.TOP_LEFT -> {
                // Adjust width based on new height, keep bottom-right fixed
                val newHeight = newRect.height()
                val newWidth = newHeight * targetRatio
                newRect.left = newRect.right - newWidth
            }
            CropHandle.TOP_RIGHT -> {
                // Adjust width based on new height, keep bottom-left fixed
                val newHeight = newRect.height()
                val newWidth = newHeight * targetRatio
                newRect.right = newRect.left + newWidth
            }
            CropHandle.BOTTOM_LEFT -> {
                // Adjust width based on new height, keep top-right fixed
                val newHeight = newRect.height()
                val newWidth = newHeight * targetRatio
                newRect.left = newRect.right - newWidth
            }
            CropHandle.BOTTOM_RIGHT -> {
                // Adjust width based on new height, keep top-left fixed
                val newHeight = newRect.height()
                val newWidth = newHeight * targetRatio
                newRect.right = newRect.left + newWidth
            }
            CropHandle.NONE -> { /* Do nothing */ }
        }

        return newRect
    }

    fun constrainToBounds(rect: RectF, imageSize: Size): RectF {
        val minSize = 60f
        val newRect = RectF(rect)

        // Ensure minimum size
        if (newRect.width() < minSize) {
            val center = newRect.centerX()
            newRect.left = center - minSize / 2f
            newRect.right = center + minSize / 2f
        }

        if (newRect.height() < minSize) {
            val center = newRect.centerY()
            newRect.top = center - minSize / 2f
            newRect.bottom = center + minSize / 2f
        }

        // Constrain to image bounds
        if (newRect.left < 0) {
            val width = newRect.width()
            newRect.left = 0f
            newRect.right = width.coerceAtMost(imageSize.width)
        }

        if (newRect.top < 0) {
            val height = newRect.height()
            newRect.top = 0f
            newRect.bottom = height.coerceAtMost(imageSize.height)
        }

        if (newRect.right > imageSize.width) {
            val width = newRect.width()
            newRect.right = imageSize.width
            newRect.left = (imageSize.width - width).coerceAtLeast(0f)
        }

        if (newRect.bottom > imageSize.height) {
            val height = newRect.height()
            newRect.bottom = imageSize.height
            newRect.top = (imageSize.height - height).coerceAtLeast(0f)
        }

        return newRect
    }

    fun convertRectDpToPx(dpRect: RectF, displaySize: Size, bitmapSize: Size): RectF {
        val scaleX = bitmapSize.width / displaySize.width
        val scaleY = bitmapSize.height / displaySize.height

        return RectF(
            dpRect.left * scaleX,
            dpRect.top * scaleY,
            dpRect.right * scaleX,
            dpRect.bottom * scaleY
        )
    }

    fun cropBitmap(bitmap: Bitmap, cropRect: RectF, displaySize: Size): Bitmap? {
        return try {
            val pixelRect = convertRectDpToPx(cropRect, displaySize, Size(bitmap.width.toFloat(), bitmap.height.toFloat()))

            val x = pixelRect.left.toInt().coerceAtLeast(0)
            val y = pixelRect.top.toInt().coerceAtLeast(0)
            val width = (pixelRect.width()).toInt().coerceAtMost(bitmap.width - x)
            val height = (pixelRect.height()).toInt().coerceAtMost(bitmap.height - y)

            if (width > 0 && height > 0) {
                Bitmap.createBitmap(bitmap, x, y, width, height)
            } else null
        } catch (e: Exception) {
            null
        }
    }
}

// ============================================================================
// CROP BOUNDING BOX
// ============================================================================

@Composable
fun CropBoundingBox(
    activeCropRect: RectF,
    onCropRectChange: (RectF) -> Unit,
    selectedAspectRatio: AspectRatioOption,
    imageSize: Size,
    modifier: Modifier = Modifier
) {
    var dragHandle by remember { mutableStateOf(CropHandle.NONE) }
    var isDraggingCenter by remember { mutableStateOf(false) }
    var isAnyDragActive by remember { mutableStateOf(false) }
    var localCropRect by remember { mutableStateOf(activeCropRect) }
    val density = LocalDensity.current
    val handleSize = with(density) { 40.dp.toPx() } // Even larger touch area

    // Update local rect when activeCropRect changes from outside
    // BUT only when no drag operation is active
    LaunchedEffect(activeCropRect) {
        if (!isAnyDragActive) {
            localCropRect = activeCropRect
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(selectedAspectRatio) {
                detectDragGestures(
                    onDragStart = { offset ->
                        // Use localCropRect for hit testing
                        isAnyDragActive = true

                        // Check corner handles first (priority)
                        dragHandle = when {
                            abs(offset.x - localCropRect.left) <= handleSize &&
                                    abs(offset.y - localCropRect.top) <= handleSize -> CropHandle.TOP_LEFT

                            abs(offset.x - localCropRect.right) <= handleSize &&
                                    abs(offset.y - localCropRect.top) <= handleSize -> CropHandle.TOP_RIGHT

                            abs(offset.x - localCropRect.left) <= handleSize &&
                                    abs(offset.y - localCropRect.bottom) <= handleSize -> CropHandle.BOTTOM_LEFT

                            abs(offset.x - localCropRect.right) <= handleSize &&
                                    abs(offset.y - localCropRect.bottom) <= handleSize -> CropHandle.BOTTOM_RIGHT

                            // Check if touch is inside crop box for center drag
                            offset.x >= localCropRect.left && offset.x <= localCropRect.right &&
                                    offset.y >= localCropRect.top && offset.y <= localCropRect.bottom -> {
                                isDraggingCenter = true
                                CropHandle.NONE
                            }

                            else -> {
                                isAnyDragActive = false
                                CropHandle.NONE
                            }
                        }
                    },
                    onDrag = { _, dragAmount ->
                        if (isDraggingCenter) {
                            // Move entire crop box smoothly
                            val width = localCropRect.width()
                            val height = localCropRect.height()

                            var newLeft = localCropRect.left + dragAmount.x
                            var newTop = localCropRect.top + dragAmount.y

                            // Keep within bounds
                            newLeft = newLeft.coerceIn(0f, imageSize.width - width)
                            newTop = newTop.coerceIn(0f, imageSize.height - height)

                            localCropRect = RectF(
                                newLeft,
                                newTop,
                                newLeft + width,
                                newTop + height
                            )

                            onCropRectChange(localCropRect)
                        } else if (dragHandle != CropHandle.NONE) {
                            // Resize from corners
                            val minSize = 60f
                            val newRect = RectF(localCropRect)

                            when (dragHandle) {
                                CropHandle.TOP_LEFT -> {
                                    newRect.left = (localCropRect.left + dragAmount.x)
                                        .coerceIn(0f, localCropRect.right - minSize)
                                    newRect.top = (localCropRect.top + dragAmount.y)
                                        .coerceIn(0f, localCropRect.bottom - minSize)
                                }
                                CropHandle.TOP_RIGHT -> {
                                    newRect.right = (localCropRect.right + dragAmount.x)
                                        .coerceIn(localCropRect.left + minSize, imageSize.width)
                                    newRect.top = (localCropRect.top + dragAmount.y)
                                        .coerceIn(0f, localCropRect.bottom - minSize)
                                }
                                CropHandle.BOTTOM_LEFT -> {
                                    newRect.left = (localCropRect.left + dragAmount.x)
                                        .coerceIn(0f, localCropRect.right - minSize)
                                    newRect.bottom = (localCropRect.bottom + dragAmount.y)
                                        .coerceIn(localCropRect.top + minSize, imageSize.height)
                                }
                                CropHandle.BOTTOM_RIGHT -> {
                                    newRect.right = (localCropRect.right + dragAmount.x)
                                        .coerceIn(localCropRect.left + minSize, imageSize.width)
                                    newRect.bottom = (localCropRect.bottom + dragAmount.y)
                                        .coerceIn(localCropRect.top + minSize, imageSize.height)
                                }
                                CropHandle.NONE -> return@detectDragGestures
                            }

                            // Enforce aspect ratio if needed
                            val finalRect = if (selectedAspectRatio.ratio != null) {
                                val aspectRect = CropEngine.enforceAspectRatio(newRect, selectedAspectRatio.ratio, dragHandle)
                                CropEngine.constrainToBounds(aspectRect, imageSize)
                            } else {
                                newRect
                            }

                            localCropRect = finalRect
                            onCropRectChange(finalRect)
                        }
                    },
                    onDragEnd = {
                        // Clear all drag states
                        dragHandle = CropHandle.NONE
                        isDraggingCenter = false
                        isAnyDragActive = false
                    }
                )
            }
    ) {
        // Draw using localCropRect for smoother rendering
        drawCropOverlay(localCropRect, size, dragHandle, isDraggingCenter)
    }
}

private fun DrawScope.drawCropOverlay(cropRect: RectF, canvasSize: Size, activeHandle: CropHandle, isDraggingCenter: Boolean = false) {
    // Draw transparent overlay (darken areas outside crop)
    val overlayColor = Color.Black.copy(alpha = 0.5f)

    // Top overlay
    drawRect(
        color = overlayColor,
        topLeft = Offset(0f, 0f),
        size = Size(canvasSize.width, cropRect.top)
    )

    // Bottom overlay
    drawRect(
        color = overlayColor,
        topLeft = Offset(0f, cropRect.bottom),
        size = Size(canvasSize.width, canvasSize.height - cropRect.bottom)
    )

    // Left overlay
    drawRect(
        color = overlayColor,
        topLeft = Offset(0f, cropRect.top),
        size = Size(cropRect.left, cropRect.height())
    )

    // Right overlay
    drawRect(
        color = overlayColor,
        topLeft = Offset(cropRect.right, cropRect.top),
        size = Size(canvasSize.width - cropRect.right, cropRect.height())
    )

    // Draw white border (or cyan when dragging center)
    val borderColor = if (isDraggingCenter) Color.Cyan else Color.White
    val borderWidth = if (isDraggingCenter) 3.dp.toPx() else 2.dp.toPx()

    drawRect(
        color = borderColor,
        topLeft = Offset(cropRect.left, cropRect.top),
        size = Size(cropRect.width(), cropRect.height()),
        style = Stroke(width = borderWidth)
    )

    // Draw 3x3 grid (rule of thirds) - more visible
    val gridColor = Color.White.copy(alpha = 0.5f)
    val gridStroke = 1.5.dp.toPx()

    // Vertical lines
    val gridX1 = cropRect.left + cropRect.width() / 3f
    val gridX2 = cropRect.left + 2 * cropRect.width() / 3f

    drawLine(
        color = gridColor,
        start = Offset(gridX1, cropRect.top),
        end = Offset(gridX1, cropRect.bottom),
        strokeWidth = gridStroke
    )
    drawLine(
        color = gridColor,
        start = Offset(gridX2, cropRect.top),
        end = Offset(gridX2, cropRect.bottom),
        strokeWidth = gridStroke
    )

    // Horizontal lines
    val gridY1 = cropRect.top + cropRect.height() / 3f
    val gridY2 = cropRect.top + 2 * cropRect.height() / 3f

    drawLine(
        color = gridColor,
        start = Offset(cropRect.left, gridY1),
        end = Offset(cropRect.right, gridY1),
        strokeWidth = gridStroke
    )
    drawLine(
        color = gridColor,
        start = Offset(cropRect.left, gridY2),
        end = Offset(cropRect.right, gridY2),
        strokeWidth = gridStroke
    )

    // Draw L-shaped corner handles
    val cornerLength = 30.dp.toPx()
    val cornerThickness = 5.5.dp.toPx()
    val handleColor = Color.White
    val activeHandleColor = Color.Cyan

    // Top-Left Corner
    val topLeftColor = if (activeHandle == CropHandle.TOP_LEFT) activeHandleColor else handleColor
    drawLine(
        color = topLeftColor,
        start = Offset(cropRect.left, cropRect.top),
        end = Offset(cropRect.left + cornerLength, cropRect.top),
        strokeWidth = cornerThickness
    )
    drawLine(
        color = topLeftColor,
        start = Offset(cropRect.left, cropRect.top),
        end = Offset(cropRect.left, cropRect.top + cornerLength),
        strokeWidth = cornerThickness
    )

    // Top-Right Corner
    val topRightColor = if (activeHandle == CropHandle.TOP_RIGHT) activeHandleColor else handleColor
    drawLine(
        color = topRightColor,
        start = Offset(cropRect.right, cropRect.top),
        end = Offset(cropRect.right - cornerLength, cropRect.top),
        strokeWidth = cornerThickness
    )
    drawLine(
        color = topRightColor,
        start = Offset(cropRect.right, cropRect.top),
        end = Offset(cropRect.right, cropRect.top + cornerLength),
        strokeWidth = cornerThickness
    )

    // Bottom-Left Corner
    val bottomLeftColor = if (activeHandle == CropHandle.BOTTOM_LEFT) activeHandleColor else handleColor
    drawLine(
        color = bottomLeftColor,
        start = Offset(cropRect.left, cropRect.bottom),
        end = Offset(cropRect.left + cornerLength, cropRect.bottom),
        strokeWidth = cornerThickness
    )
    drawLine(
        color = bottomLeftColor,
        start = Offset(cropRect.left, cropRect.bottom),
        end = Offset(cropRect.left, cropRect.bottom - cornerLength),
        strokeWidth = cornerThickness
    )

    // Bottom-Right Corner
    val bottomRightColor = if (activeHandle == CropHandle.BOTTOM_RIGHT) activeHandleColor else handleColor
    drawLine(
        color = bottomRightColor,
        start = Offset(cropRect.right, cropRect.bottom),
        end = Offset(cropRect.right - cornerLength, cropRect.bottom),
        strokeWidth = cornerThickness
    )
    drawLine(
        color = bottomRightColor,
        start = Offset(cropRect.right, cropRect.bottom),
        end = Offset(cropRect.right, cropRect.bottom - cornerLength),
        strokeWidth = cornerThickness
    )

    // Draw center move indicator when dragging
    if (isDraggingCenter) {
        val centerX = cropRect.centerX()
        val centerY = cropRect.centerY()
        val crossSize = 25.dp.toPx()

        // Draw move cross icon
        drawLine(
            color = Color.Cyan,
            start = Offset(centerX - crossSize, centerY),
            end = Offset(centerX + crossSize, centerY),
            strokeWidth = 3.dp.toPx()
        )
        drawLine(
            color = Color.Cyan,
            start = Offset(centerX, centerY - crossSize),
            end = Offset(centerX, centerY + crossSize),
            strokeWidth = 3.dp.toPx()
        )
    }
}

// ============================================================================
// ASPECT RATIO TOOLBAR
// ============================================================================

@Composable
fun AspectRatioToolbar(
    selectedRatio: AspectRatioOption,
    onRatioSelect: (AspectRatioOption) -> Unit,
    onApply: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val aspectRatioOptions = listOf(
        AspectRatioOption.Free,
        AspectRatioOption.Square,
        AspectRatioOption.Portrait4_5,
        AspectRatioOption.Portrait9_16,
        AspectRatioOption.Landscape16_9,
        AspectRatioOption.FacebookAd,
        AspectRatioOption.InstagramStory,
        AspectRatioOption.TwitterPost
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Cancel button above the toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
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

            Spacer(modifier = Modifier.width(16.dp))

            // Apply button
            IconButton(
                onClick = onApply,
                modifier = Modifier
                    .size(48.dp)
                    .background(
                        Color.White.copy(alpha = 0.2f),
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

        // Main toolbar card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            colors = CardDefaults.cardColors(
                containerColor = Color(0xFF121212)
            ),
            shape = RoundedCornerShape(12.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Row(
                modifier = Modifier
                    .padding(12.dp)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Aspect ratio options (center)
                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(aspectRatioOptions) { option ->
                        AspectRatioButton(
                            option = option,
                            isSelected = option == selectedRatio,
                            onClick = { onRatioSelect(option) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AspectRatioButton(
    option: AspectRatioOption,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val backgroundColor = if (isSelected) Color(0xFF06D6A0) else Color(0xFF2A2A2A)
    val textColor = if (isSelected) Color.Black else Color.White

    Button(
        onClick = onClick,
        modifier = modifier
            .height(36.dp)
            .defaultMinSize(minWidth = 60.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = backgroundColor
        ),
        shape = RoundedCornerShape(8.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = option.name,
            color = textColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

// ============================================================================
// CROP BOX LAYOUT (MAIN COMPONENT)
// ============================================================================

@Composable
fun CropBoxLayout(
    imageBitmap: Bitmap?,
    imageSize: Size,
    savedCropRect: RectF?,
    onApplyCrop: (Bitmap) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    showToolbarInline: Boolean = true
) {
    var selectedAspectRatio by remember { mutableStateOf<AspectRatioOption>(AspectRatioOption.Square) }

    var activeCropRect by remember(savedCropRect, selectedAspectRatio) {
        mutableStateOf(
            savedCropRect ?: CropEngine.createDefaultRect(imageSize, selectedAspectRatio)
        )
    }

    // Handle aspect ratio changes
    LaunchedEffect(selectedAspectRatio) {
        if (savedCropRect == null) {
            activeCropRect = if (selectedAspectRatio.ratio != null) {
                CropEngine.recalcRectForAspectRatio(activeCropRect, selectedAspectRatio.ratio, imageSize)
            } else {
                activeCropRect
            }
        }
    }

    if (showToolbarInline) {
        // Original layout with toolbar inside
        Box(modifier = modifier.fillMaxSize()) {
            // Crop bounding box overlay
            CropBoundingBox(
                activeCropRect = activeCropRect,
                onCropRectChange = { newRect ->
                    activeCropRect = newRect
                },
                selectedAspectRatio = selectedAspectRatio,
                imageSize = imageSize,
                modifier = Modifier.fillMaxSize()
            )

            // Bottom toolbar
            AspectRatioToolbar(
                selectedRatio = selectedAspectRatio,
                onRatioSelect = { ratio ->
                    selectedAspectRatio = ratio
                    activeCropRect = if (ratio.ratio != null) {
                        CropEngine.recalcRectForAspectRatio(activeCropRect, ratio.ratio, imageSize)
                    } else {
                        activeCropRect
                    }
                },
                onApply = {
                    imageBitmap?.let { bitmap ->
                        val croppedBitmap = CropEngine.cropBitmap(bitmap, activeCropRect, imageSize)
                        croppedBitmap?.let { cropped ->
                            onApplyCrop(cropped)
                        }
                    }
                },
                onCancel = onCancel,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    } else {
        // New layout with toolbar separated
        Column(modifier = modifier.fillMaxSize()) {
            // Crop bounding box overlay without toolbar
            Box(modifier = Modifier
                .weight(1f)
                .fillMaxWidth()) {
                CropBoundingBox(
                    activeCropRect = activeCropRect,
                    onCropRectChange = { newRect ->
                        activeCropRect = newRect
                    },
                    selectedAspectRatio = selectedAspectRatio,
                    imageSize = imageSize,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Bottom toolbar outside the image area
            AspectRatioToolbar(
                selectedRatio = selectedAspectRatio,
                onRatioSelect = { ratio ->
                    selectedAspectRatio = ratio
                    activeCropRect = if (ratio.ratio != null) {
                        CropEngine.recalcRectForAspectRatio(activeCropRect, ratio.ratio, imageSize)
                    } else {
                        activeCropRect
                    }
                },
                onApply = {
                    imageBitmap?.let { bitmap ->
                        val croppedBitmap = CropEngine.cropBitmap(bitmap, activeCropRect, imageSize)
                        croppedBitmap?.let { cropped ->
                            onApplyCrop(cropped)
                        }
                    }
                },
                onCancel = onCancel,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
