package test1.example.finalapp.View.components

import android.graphics.Bitmap
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sqrt

// Aspect ratio presets for cropping
sealed class AspectRatioOption(val name: String, val ratio: Float?) {
    object Free : AspectRatioOption("Free", null)
    object Original : AspectRatioOption("Original", null)
    object Square : AspectRatioOption("1:1", 1f)
    object Portrait4_5 : AspectRatioOption("4:5", 0.8f)
    object Portrait9_16 : AspectRatioOption("9:16", 0.5625f)
    object Landscape16_9 : AspectRatioOption("16:9", 1.777f)
    object FacebookAd : AspectRatioOption("Facebook Ad", 1.91f)
    object InstagramStory : AspectRatioOption("Instagram Story", 0.5625f)
    object TwitterPost : AspectRatioOption("Twitter Post", 1.91f)
}

enum class CornerHandle {
    TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT, CENTER, NONE
}

// Helper functions for crop calculations

fun createDefaultCropRect(
    imageSize: Size,
    aspectRatio: AspectRatioOption,
    savedRect: RectF? = null
): RectF {
    return savedRect ?: run {
        val centerX = imageSize.width / 2f
        val centerY = imageSize.height / 2f

        // Start with 70% of the smaller side so it looks good by default
        val maxSize = min(imageSize.width, imageSize.height) * 0.7f

        val (width, height) = when (aspectRatio.ratio) {
            null -> {
                // No aspect ratio set, just make it square
                maxSize to maxSize
            }
            else -> {
                val ratio = aspectRatio.ratio
                if (ratio >= 1f) {
                    // Landscape or square - try to fit by width first
                    val targetWidth = min(maxSize * 1.2f, imageSize.width * 0.8f)
                    val targetHeight = targetWidth / ratio

                    if (targetHeight > imageSize.height * 0.8f) {
                        // Oops, too tall - switch to fitting by height instead
                        val adjustedHeight = imageSize.height * 0.8f
                        val adjustedWidth = adjustedHeight * ratio
                        adjustedWidth to adjustedHeight
                    } else {
                        targetWidth to targetHeight
                    }
                } else {
                    // Portrait orientation - fit by height first
                    val targetHeight = min(maxSize * 1.2f, imageSize.height * 0.8f)
                    val targetWidth = targetHeight * ratio

                    if (targetWidth > imageSize.width * 0.8f) {
                        // Too wide - fit by width instead
                        val adjustedWidth = imageSize.width * 0.8f
                        val adjustedHeight = adjustedWidth / ratio
                        adjustedWidth to adjustedHeight
                    } else {
                        targetWidth to targetHeight
                    }
                }
            }
        }

        RectF(
            centerX - width / 2f,
            centerY - height / 2f,
            centerX + width / 2f,
            centerY + height / 2f
        )
    }
}

fun adjustRectForAspectRatio(
    currentRect: RectF,
    aspectRatio: AspectRatioOption,
    imageSize: Size
): RectF {
    if (aspectRatio.ratio == null) return currentRect

    val centerX = currentRect.centerX()
    val centerY = currentRect.centerY()
    val currentWidth = currentRect.width()
    val currentHeight = currentRect.height()

    // Try to keep roughly the same crop area when changing aspect ratios
    val targetRatio = aspectRatio.ratio
    val currentArea = currentWidth * currentHeight

    val (newWidth, newHeight) = if (targetRatio >= 1f) {
        // Landscape or square - make width the priority
        val width = kotlin.math.sqrt(currentArea * targetRatio)
        val height = width / targetRatio
        width to height
    } else {
        // Portrait - height is more important
        val height = kotlin.math.sqrt(currentArea / targetRatio)
        val width = height * targetRatio
        width to height
    }

    val newRect = RectF(
        centerX - newWidth / 2f,
        centerY - newHeight / 2f,
        centerX + newWidth / 2f,
        centerY + newHeight / 2f
    )

    return constrainRectToImage(newRect, imageSize)
}

fun constrainRectToImage(rect: RectF, imageSize: Size, aspectRatio: Float? = null): RectF {
    val minSize = 60f // don't let it get too tiny
    val newRect = RectF(rect)

    // Make sure the crop isn't ridiculously small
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

    // If we're locked to an aspect ratio, gotta keep it exact
    if (aspectRatio != null) {
        var width = newRect.width()
        var height = newRect.height()

        // Check if the ratio got messed up somehow and fix it
        val currentRatio = width / height
        if (abs(currentRatio - aspectRatio) > 0.01f) {
            // Adjust whichever dimension makes more sense
            if (width > height) {
                height = width / aspectRatio
            } else {
                width = height * aspectRatio
            }
        }

        // Scale down if we're trying to go outside the image bounds
        if (width > imageSize.width || height > imageSize.height) {
            val scaleX = if (width > imageSize.width) imageSize.width / width else 1f
            val scaleY = if (height > imageSize.height) imageSize.height / height else 1f
            val scale = minOf(scaleX, scaleY)

            width *= scale
            height *= scale
        }

        // Now position it so it stays inside the image
        var left = newRect.left
        var top = newRect.top

        // Fix horizontal position if needed
        if (left < 0) {
            left = 0f
        } else if (left + width > imageSize.width) {
            left = imageSize.width - width
            if (left < 0) {
                // crop is wider than the image - shrink it
                left = 0f
                width = imageSize.width
                height = width / aspectRatio
            }
        }

        // Fix vertical position if needed
        if (top < 0) {
            top = 0f
        } else if (top + height > imageSize.height) {
            top = imageSize.height - height
            if (top < 0) {
                // crop is taller than the image - shrink it
                top = 0f
                height = imageSize.height
                width = height * aspectRatio
                // might need to check width again after this
                if (width > imageSize.width) {
                    width = imageSize.width
                    height = width / aspectRatio
                    left = 0f
                }
            }
        }

        newRect.left = left
        newRect.top = top
        newRect.right = left + width
        newRect.bottom = top + height

    } else {
        // Freeform crop (no aspect ratio lock) - just keep it in bounds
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

        // One last check to make sure everything is good
        newRect.left = newRect.left.coerceAtLeast(0f).coerceAtMost(imageSize.width - minSize)
        newRect.top = newRect.top.coerceAtLeast(0f).coerceAtMost(imageSize.height - minSize)
        newRect.right = newRect.right.coerceAtLeast(newRect.left + minSize).coerceAtMost(imageSize.width)
        newRect.bottom = newRect.bottom.coerceAtLeast(newRect.top + minSize).coerceAtMost(imageSize.height)
    }

    return newRect
}

private fun constrainToAspectRatio(
    rect: RectF,
    targetRatio: Float,
    dragHandle: CornerHandle
): RectF {
    val newRect = RectF(rect)

    // Don't mess with aspect ratio when moving the whole crop or when nothing's selected
    if (dragHandle == CornerHandle.CENTER || dragHandle == CornerHandle.NONE) {
        return newRect
    }

    val currentRatio = rect.width() / rect.height()

    // Debug logging
    println("AspectRatio Debug - Target: $targetRatio, Current: $currentRatio, Handle: $dragHandle")

    // Only fix it if the ratio is noticeably off
    if (abs(currentRatio - targetRatio) > 0.01f) {
        when (dragHandle) {
            CornerHandle.TOP_LEFT -> {
                // Dragging top-left corner - adjust width to match height
                val newHeight = newRect.height()
                val newWidth = newHeight * targetRatio
                newRect.left = newRect.right - newWidth
                println("TOP_LEFT: New dimensions ${newWidth}x${newHeight}")
            }
            CornerHandle.TOP_RIGHT -> {
                // Dragging top-right corner - adjust width to match height
                val newHeight = newRect.height()
                val newWidth = newHeight * targetRatio
                newRect.right = newRect.left + newWidth
                println("TOP_RIGHT: New dimensions ${newWidth}x${newHeight}")
            }
            CornerHandle.BOTTOM_LEFT -> {
                // Dragging bottom-left corner - adjust width to match height
                val newHeight = newRect.height()
                val newWidth = newHeight * targetRatio
                newRect.left = newRect.right - newWidth
                println("BOTTOM_LEFT: New dimensions ${newWidth}x${newHeight}")
            }
            CornerHandle.BOTTOM_RIGHT -> {
                // Dragging bottom-right corner - adjust width to match height
                val newHeight = newRect.height()
                val newWidth = newHeight * targetRatio
                newRect.right = newRect.left + newWidth
                println("BOTTOM_RIGHT: New dimensions ${newWidth}x${newHeight}")
            }
            else -> {
                // nothing to do for other handles
            }
        }
    }

    return newRect
}

// --- The draggable crop box overlay ---

@Composable
fun CropBoundingBox(
    modifier: Modifier = Modifier,
    aspectRatio: AspectRatioOption,
    imageSize: Size,
    savedRect: RectF? = null,
    onCropRectChange: (RectF) -> Unit = {}
) {
    var cropRect by remember {
        mutableStateOf(createDefaultCropRect(imageSize, aspectRatio, savedRect))
    }
    var dragHandle by remember { mutableStateOf(CornerHandle.NONE) }
    var initialTouchOffset by remember { mutableStateOf(Offset.Zero) }

    LaunchedEffect(aspectRatio) {
        cropRect = adjustRectForAspectRatio(cropRect, aspectRatio, imageSize)
        onCropRectChange(cropRect)
    }

    LaunchedEffect(cropRect) {
        onCropRectChange(cropRect)
    }

    val density = LocalDensity.current
    val handleSize = with(density) { 24.dp.toPx() } // Larger handle area for better touch
    val minCropSize = 60f // Minimum crop size in pixels

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset ->
                        // Figure out what part of the crop box was touched
                        dragHandle = when {
                            // Check corners first (they get priority)
                            abs(offset.x - cropRect.left) <= handleSize &&
                                    abs(offset.y - cropRect.top) <= handleSize -> {
                                initialTouchOffset = Offset(
                                    offset.x - cropRect.left,
                                    offset.y - cropRect.top
                                )
                                CornerHandle.TOP_LEFT
                            }

                            abs(offset.x - cropRect.right) <= handleSize &&
                                    abs(offset.y - cropRect.top) <= handleSize -> {
                                initialTouchOffset = Offset(
                                    offset.x - cropRect.right,
                                    offset.y - cropRect.top
                                )
                                CornerHandle.TOP_RIGHT
                            }

                            abs(offset.x - cropRect.left) <= handleSize &&
                                    abs(offset.y - cropRect.bottom) <= handleSize -> {
                                initialTouchOffset = Offset(
                                    offset.x - cropRect.left,
                                    offset.y - cropRect.bottom
                                )
                                CornerHandle.BOTTOM_LEFT
                            }

                            abs(offset.x - cropRect.right) <= handleSize &&
                                    abs(offset.y - cropRect.bottom) <= handleSize -> {
                                initialTouchOffset = Offset(
                                    offset.x - cropRect.right,
                                    offset.y - cropRect.bottom
                                )
                                CornerHandle.BOTTOM_RIGHT
                            }

                            // Check if touch is inside crop area for center drag
                            offset.x >= cropRect.left && offset.x <= cropRect.right &&
                                    offset.y >= cropRect.top && offset.y <= cropRect.bottom -> {
                                initialTouchOffset = Offset(
                                    offset.x - cropRect.centerX(),
                                    offset.y - cropRect.centerY()
                                )
                                CornerHandle.CENTER
                            }

                            else -> CornerHandle.NONE
                        }
                    },
                    onDrag = { _, dragAmount ->
                        when (dragHandle) {
                            CornerHandle.CENTER -> {
                                // Move entire crop rect
                                val newRect = RectF(
                                    cropRect.left + dragAmount.x,
                                    cropRect.top + dragAmount.y,
                                    cropRect.right + dragAmount.x,
                                    cropRect.bottom + dragAmount.y
                                )

                                // Constrain to image bounds
                                val constrainedRect = constrainRectToImage(newRect, imageSize)
                                cropRect = constrainedRect
                            }

                            CornerHandle.TOP_LEFT -> {
                                val newRect = RectF(cropRect)
                                newRect.left = cropRect.left + dragAmount.x
                                newRect.top = cropRect.top + dragAmount.y

                                val constrainedRect = if (aspectRatio.ratio != null) {
                                    val aspectAdjusted = constrainToAspectRatio(newRect, aspectRatio.ratio, dragHandle)
                                    constrainRectToImage(aspectAdjusted, imageSize, aspectRatio.ratio)
                                } else {
                                    // For freeform, apply basic size constraints first
                                    newRect.left = newRect.left.coerceAtMost(cropRect.right - minCropSize)
                                    newRect.top = newRect.top.coerceAtMost(cropRect.bottom - minCropSize)
                                    constrainRectToImage(newRect, imageSize)
                                }

                                cropRect = constrainedRect
                            }

                            CornerHandle.TOP_RIGHT -> {
                                val newRect = RectF(cropRect)
                                newRect.right = cropRect.right + dragAmount.x
                                newRect.top = cropRect.top + dragAmount.y

                                val constrainedRect = if (aspectRatio.ratio != null) {
                                    val aspectAdjusted = constrainToAspectRatio(newRect, aspectRatio.ratio, dragHandle)
                                    constrainRectToImage(aspectAdjusted, imageSize, aspectRatio.ratio)
                                } else {
                                    // For freeform, apply basic size constraints first
                                    newRect.right = newRect.right.coerceAtLeast(cropRect.left + minCropSize)
                                    newRect.top = newRect.top.coerceAtMost(cropRect.bottom - minCropSize)
                                    constrainRectToImage(newRect, imageSize)
                                }

                                cropRect = constrainedRect
                            }

                            CornerHandle.BOTTOM_LEFT -> {
                                val newRect = RectF(cropRect)
                                newRect.left = cropRect.left + dragAmount.x
                                newRect.bottom = cropRect.bottom + dragAmount.y

                                val constrainedRect = if (aspectRatio.ratio != null) {
                                    val aspectAdjusted = constrainToAspectRatio(newRect, aspectRatio.ratio, dragHandle)
                                    constrainRectToImage(aspectAdjusted, imageSize, aspectRatio.ratio)
                                } else {
                                    // For freeform, apply basic size constraints first
                                    newRect.left = newRect.left.coerceAtMost(cropRect.right - minCropSize)
                                    newRect.bottom = newRect.bottom.coerceAtLeast(cropRect.top + minCropSize)
                                    constrainRectToImage(newRect, imageSize)
                                }

                                cropRect = constrainedRect
                            }

                            CornerHandle.BOTTOM_RIGHT -> {
                                val newRect = RectF(cropRect)
                                newRect.right = cropRect.right + dragAmount.x
                                newRect.bottom = cropRect.bottom + dragAmount.y

                                val constrainedRect = if (aspectRatio.ratio != null) {
                                    val aspectAdjusted = constrainToAspectRatio(newRect, aspectRatio.ratio, dragHandle)
                                    constrainRectToImage(aspectAdjusted, imageSize, aspectRatio.ratio)
                                } else {
                                    // For freeform, apply basic size constraints first
                                    newRect.right = newRect.right.coerceAtLeast(cropRect.left + minCropSize)
                                    newRect.bottom = newRect.bottom.coerceAtLeast(cropRect.top + minCropSize)
                                    constrainRectToImage(newRect, imageSize)
                                }

                                cropRect = constrainedRect
                            }

                            CornerHandle.NONE -> {
                                // Do nothing
                            }
                        }
                    },
                    onDragEnd = {
                        dragHandle = CornerHandle.NONE
                        initialTouchOffset = Offset.Zero
                    }
                )
            }
    ) {
        drawCropOverlay(cropRect, size, dragHandle)
    }
}

private fun DrawScope.drawCropOverlay(cropRect: RectF, canvasSize: Size, dragHandle: CornerHandle = CornerHandle.NONE) {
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

    // Draw crop border
    val borderWidth = if (dragHandle == CornerHandle.CENTER) 3.dp.toPx() else 2.dp.toPx()
    val borderColor = if (dragHandle == CornerHandle.CENTER) Color.Cyan else Color.White

    drawRect(
        color = borderColor,
        topLeft = Offset(cropRect.left, cropRect.top),
        size = Size(cropRect.width(), cropRect.height()),
        style = Stroke(width = borderWidth)
    )

    // Draw grid lines (rule of thirds) - more visible
    val gridColor = Color.White.copy(alpha = 0.5f)
    val gridStrokeWidth = 1.5.dp.toPx()

    val gridX1 = cropRect.left + cropRect.width() / 3f
    val gridX2 = cropRect.left + 2 * cropRect.width() / 3f

    drawLine(
        color = gridColor,
        start = Offset(gridX1, cropRect.top),
        end = Offset(gridX1, cropRect.bottom),
        strokeWidth = gridStrokeWidth
    )
    drawLine(
        color = gridColor,
        start = Offset(gridX2, cropRect.top),
        end = Offset(gridX2, cropRect.bottom),
        strokeWidth = gridStrokeWidth
    )

    val gridY1 = cropRect.top + cropRect.height() / 3f
    val gridY2 = cropRect.top + 2 * cropRect.height() / 3f

    drawLine(
        color = gridColor,
        start = Offset(cropRect.left, gridY1),
        end = Offset(cropRect.right, gridY1),
        strokeWidth = gridStrokeWidth
    )
    drawLine(
        color = gridColor,
        start = Offset(cropRect.left, gridY2),
        end = Offset(cropRect.right, gridY2),
        strokeWidth = gridStrokeWidth
    )

    // Draw L-shaped corner handles
    val cornerLength = 30.dp.toPx()
    val cornerThickness = 4.dp.toPx()
    val handleColor = Color.White
    val activeHandleColor = Color.Cyan

    // Top-Left Corner
    val topLeftColor = if (dragHandle == CornerHandle.TOP_LEFT) activeHandleColor else handleColor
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
    val topRightColor = if (dragHandle == CornerHandle.TOP_RIGHT) activeHandleColor else handleColor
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
    val bottomLeftColor = if (dragHandle == CornerHandle.BOTTOM_LEFT) activeHandleColor else handleColor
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
    val bottomRightColor = if (dragHandle == CornerHandle.BOTTOM_RIGHT) activeHandleColor else handleColor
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

    // Show a crosshair when user is moving the whole crop around
    if (dragHandle == CornerHandle.CENTER) {
        val centerX = cropRect.centerX()
        val centerY = cropRect.centerY()
        val crossSize = 20.dp.toPx()

        // Little + symbol to indicate you can move it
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

// --- Toolbar at the bottom for picking aspect ratios and controls ---

@Composable
fun AspectRatioToolbar(
    selected: AspectRatioOption,
    onSelect: (AspectRatioOption) -> Unit,
    onRotate: () -> Unit,
    onFlip: () -> Unit,
    onApply: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val aspectRatioOptions = listOf(
        AspectRatioOption.Free,
        AspectRatioOption.Original,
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
        // Cancel and Apply buttons at the top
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
                        Color.Red.copy(alpha = 0.2f),
                        RoundedCornerShape(12.dp)
                    )
            ) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Cancel",
                    tint = Color.Red,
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
                        Color(0xFF06D6A0).copy(alpha = 0.2f),
                        RoundedCornerShape(12.dp)
                    )
            ) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = "Apply",
                    tint = Color(0xFF06D6A0),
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
                // Control buttons
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onRotate,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.RotateRight,
                            contentDescription = "Rotate",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onFlip,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Icons.Default.Flip,
                            contentDescription = "Flip",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(16.dp))

                // Scrollable aspect ratio options
                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(aspectRatioOptions) { option ->
                        AspectRatioButton(
                            option = option,
                            isSelected = option == selected,
                            onClick = { onSelect(option) }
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
// FULL SCREEN CROP MODE
// ============================================================================

@Composable
fun FullScreenCropMode(
    imageSize: Size,
    savedCropRect: RectF?,
    onApplyCrop: (RectF) -> Unit,
    onCancel: () -> Unit,
    cropModeType: String = "free", // "free", "aspect_ratio", "corner", "shape"
    modifier: Modifier = Modifier
) {
    var selectedAspectRatio by remember {
        mutableStateOf<AspectRatioOption>(
            when (cropModeType) {
                "aspect_ratio" -> AspectRatioOption.Square // Start with square for aspect ratio mode
                else -> AspectRatioOption.Free // Free for other modes
            }
        )
    }
    var activeCropRect by remember { mutableStateOf<RectF?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        // Crop bounding box overlay
        CropBoundingBox(
            modifier = Modifier.fillMaxSize(),
            aspectRatio = selectedAspectRatio,
            imageSize = imageSize,
            savedRect = savedCropRect,
            onCropRectChange = { rect -> activeCropRect = rect }
        )

        // Bottom toolbar
        AspectRatioToolbar(
            selected = selectedAspectRatio,
            onSelect = { selectedAspectRatio = it },
            onRotate = { /* Handle rotation */ },
            onFlip = { /* Handle flip */ },
            onApply = {
                activeCropRect?.let { onApplyCrop(it) }
            },
            onCancel = onCancel,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

// ============================================================================
// PREVIEW
// ============================================================================

@Preview(name = "Full Screen Crop Mode")
@Composable
fun PreviewFullScreenCropMode() {
    MaterialTheme {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Red)
            )

            FullScreenCropMode(
                imageSize = Size(800f, 600f),
                savedCropRect = null,
                onApplyCrop = { },
                onCancel = { }
            )
        }
    }
}

