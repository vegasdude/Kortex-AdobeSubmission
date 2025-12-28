package test1.example.finalapp.View.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import test1.example.finalapp.utils.FontManager
import android.graphics.Paint as AndroidPaint

// Displays text stickers on top of the image
// Tricky part: text coords are from when they were created,
// so we scale them to match the current display size
@Composable
fun TextStickerOverlay(
    textStickers: List<TextSticker>,
    imageBitmap: Bitmap?,
    imageDisplayBounds: androidx.compose.ui.geometry.Rect,
    modifier: Modifier = Modifier,
    canvasViewWidth: Float = 800f,  // canvas size when text was added
    canvasViewHeight: Float = 600f,
    onLongPress: ((TextSticker) -> Unit)? = null  // callback for long press
) {
    val context = LocalContext.current

    if (textStickers.isEmpty() || imageBitmap == null || imageDisplayBounds == androidx.compose.ui.geometry.Rect.Zero) {
        return
    }

    // Scale from canvas coords to display coords
    val canvasToDisplayScaleX = imageDisplayBounds.width / canvasViewWidth
    val canvasToDisplayScaleY = imageDisplayBounds.height / canvasViewHeight

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(textStickers, imageDisplayBounds) {
                detectTapGestures(
                    onPress = { offset ->
                        // Check if press is on any text sticker for visual feedback
                        val tappedOnText = textStickers.any { sticker ->
                            val displayX = imageDisplayBounds.left + (sticker.x * canvasToDisplayScaleX)
                            val displayY = imageDisplayBounds.top + (sticker.y * canvasToDisplayScaleY)

                            val avgScale = (canvasToDisplayScaleX + canvasToDisplayScaleY) / 2f
                            val scaledFontSize = sticker.fontSize * avgScale * sticker.scale

                            val textWidth = sticker.text.length * scaledFontSize * 0.5f
                            val lines = sticker.text.split("\n")
                            val textHeight = lines.size * scaledFontSize * 1.2f

                            val dx = offset.x - displayX
                            val dy = offset.y - displayY

                            kotlin.math.abs(dx) <= textWidth / 2f && kotlin.math.abs(dy) <= textHeight / 2f
                        }

                        if (tappedOnText) {
                            // Only consume the event if we're actually on text
                            // This allows EdgeSAM segmentation to work when clicking outside text
                            val pressed = tryAwaitRelease()
                            // Event is consumed only for text areas
                        }
                        // If not on text, don't consume the event - let it pass through
                    },
                    onLongPress = { offset ->
                        // Find which text sticker was long-pressed
                        val longPressedSticker = textStickers.firstOrNull { sticker ->
                            // Convert position from canvas view coordinates to display coordinates
                            val displayX = imageDisplayBounds.left + (sticker.x * canvasToDisplayScaleX)
                            val displayY = imageDisplayBounds.top + (sticker.y * canvasToDisplayScaleY)

                            // Create approximate bounds for the text
                            val avgScale = (canvasToDisplayScaleX + canvasToDisplayScaleY) / 2f
                            val scaledFontSize = sticker.fontSize * avgScale * sticker.scale

                            // Approximate text dimensions (rough estimation)
                            val textWidth = sticker.text.length * scaledFontSize * 0.5f
                            val lines = sticker.text.split("\n")
                            val textHeight = lines.size * scaledFontSize * 1.2f

                            // Check if tap is within text bounds
                            val dx = offset.x - displayX
                            val dy = offset.y - displayY

                            kotlin.math.abs(dx) <= textWidth / 2f && kotlin.math.abs(dy) <= textHeight / 2f
                        }

                        // Pass the specific sticker that was long-pressed
                        longPressedSticker?.let { sticker ->
                            onLongPress?.invoke(sticker)
                        }
                        // Only consume long press if it's on text
                    }
                )
            }
    ) {

        // Calculate scale factors from canvas view space to display space
        // Canvas view has aspect ratio matching bitmap, so we can use width or height
        val canvasToDisplayScaleX = imageDisplayBounds.width / canvasViewWidth
        val canvasToDisplayScaleY = imageDisplayBounds.height / canvasViewHeight

        textStickers.forEach { sticker ->
            drawIntoCanvas { canvas ->
                val nativeCanvas = canvas.nativeCanvas

                // Convert position from canvas view coordinates to display coordinates
                val displayX = imageDisplayBounds.left + (sticker.x * canvasToDisplayScaleX)
                val displayY = imageDisplayBounds.top + (sticker.y * canvasToDisplayScaleY)

                nativeCanvas.save()

                // Apply transformations
                nativeCanvas.translate(displayX, displayY)
                nativeCanvas.rotate(sticker.rotation)
                // Apply user's scale only (not affected by display scaling)
                nativeCanvas.scale(sticker.scale, sticker.scale)

                // Create and configure paint
                val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                    // Scale fontSize to match display (average of X and Y scale)
                    val avgScale = (canvasToDisplayScaleX + canvasToDisplayScaleY) / 2f
                    textSize = sticker.fontSize * avgScale
                    color = sticker.color
                    textAlign = sticker.align
                    typeface = FontManager.getTypeface(context, sticker.fontName)
                }

                // Draw text with proper alignment
                val lines = sticker.text.split("\n")
                val lineHeight = paint.descent() - paint.ascent()
                val totalHeight = lineHeight * lines.size
                var y = -totalHeight / 2f + lineHeight / 2f + 10f  // Lowered by 10dp to match editor

                // Calculate max width for alignment
                val maxWidth = lines.maxOfOrNull { paint.measureText(it) } ?: 0f

                lines.forEach { line ->
                    // Calculate x offset based on alignment
                    val xOffset = when (sticker.align) {
                        AndroidPaint.Align.LEFT -> -maxWidth / 2f
                        AndroidPaint.Align.RIGHT -> maxWidth / 2f
                        else -> 0f  // CENTER
                    }
                    nativeCanvas.drawText(line, xOffset, y, paint)
                    y += lineHeight
                }

                nativeCanvas.restore()
            }
        }
    }
}

