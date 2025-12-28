package test1.example.finalapp.View.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint as AndroidPaint
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import test1.example.finalapp.utils.FontManager

// Full-screen editor for adding and modifying text stickers
@Composable
fun TextEditingScreen(
    backgroundBitmap: Bitmap?,
    onApply: (Bitmap) -> Unit,
    onApplyWithStickers: (List<TextSticker>, Float, Float) -> Unit = { _, _, _ -> },
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    initialTextStickers: List<TextSticker> = emptyList(),
    initialCanvasWidth: Float = 800f,
    initialCanvasHeight: Float = 600f,
    preSelectedSticker: TextSticker? = null
) {
    val context = LocalContext.current
    var canvasView by remember { mutableStateOf<StickerCanvasView?>(null) }
    var selectedSticker by remember { mutableStateOf<TextSticker?>(null) }
    var showTextEditDialog by remember { mutableStateOf(false) }
    var editingSticker by remember { mutableStateOf<TextSticker?>(null) }
    var canvasViewSize by remember { mutableStateOf<androidx.compose.ui.geometry.Size>(androidx.compose.ui.geometry.Size.Zero) }
    var hasRestoredStickers by remember { mutableStateOf(false) }
    var hasAutoSelectedSticker by remember { mutableStateOf(false) }

    // Restore existing text stickers when canvas is ready
    LaunchedEffect(canvasView, canvasViewSize, initialTextStickers) {
        canvasView?.let { canvas ->
            if (!hasRestoredStickers && initialTextStickers.isNotEmpty() &&
                canvasViewSize.width > 0 && canvasViewSize.height > 0) {
                // Scale them to fit the current canvas size
                canvas.restoreTextStickers(initialTextStickers, initialCanvasWidth, initialCanvasHeight)
                hasRestoredStickers = true
                selectedSticker = null
            }
        }
    }

    // Auto-open edit dialog if user long-pressed a text sticker
    LaunchedEffect(hasRestoredStickers, preSelectedSticker, canvasView) {
        if (hasRestoredStickers && preSelectedSticker != null && !hasAutoSelectedSticker) {
            val canvas = canvasView
            if (canvas != null) {
                // Find the matching sticker
                val matchingSticker = canvas.getTextStickers().firstOrNull { sticker ->
                    sticker.text == preSelectedSticker.text &&
                    kotlin.math.abs(sticker.x - preSelectedSticker.x) < 1f &&
                    kotlin.math.abs(sticker.y - preSelectedSticker.y) < 1f
                }

                matchingSticker?.let { sticker ->
                    // Select it and open edit dialog
                    selectedSticker = sticker
                    editingSticker = sticker
                    showTextEditDialog = true
                    hasAutoSelectedSticker = true
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // Canvas area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                if (backgroundBitmap != null) {
                    StickerCanvas(
                        backgroundBitmap = backgroundBitmap,
                        selectedSticker = selectedSticker,
                        onStickerSelected = { sticker ->
                            selectedSticker = sticker
                        },
                        onTextEdit = { sticker ->
                            editingSticker = sticker
                            showTextEditDialog = true
                        },
                        onStickerChanged = {
                            // Update selectedSticker to sync with canvas changes
                            selectedSticker = canvasView?.getSelectedSticker()
                        },
                        modifier = Modifier
                            .fillMaxSize(),
                        onCanvasCreated = { canvas ->
                            canvasView = canvas
                        },
                        onSizeChanged = { width, height ->
                            canvasViewSize = androidx.compose.ui.geometry.Size(width.toFloat(), height.toFloat())
                        }
                    )
                }
            }

            // Bottom toolbar
            TextEditingToolbar(
                selectedSticker = selectedSticker,
                onAddText = {
                    canvasView?.addTextSticker("Double tap to add text")
                    selectedSticker = canvasView?.getSelectedSticker()
                },
                onColorChange = { color ->
                    selectedSticker?.let { sticker ->
                        // Preserve all properties including rotation and scale
                        val updated = sticker.copy(color = color)
                        canvasView?.updateSelectedSticker(updated)
                        selectedSticker = updated
                    }
                },
                onFontChange = { font ->
                    selectedSticker?.let { sticker ->
                        // Preserve all properties including rotation and scale
                        val updated = sticker.copy(fontName = font)
                        canvasView?.updateSelectedSticker(updated)
                        selectedSticker = updated
                    }
                },
                onAlignmentChange = { alignment ->
                    selectedSticker?.let { sticker ->
                        // Preserve all properties including rotation and scale
                        val updated = sticker.copy(align = alignment)
                        canvasView?.updateSelectedSticker(updated)
                        selectedSticker = updated
                    }
                },
                onFontSizeChange = { size ->
                    selectedSticker?.let { sticker ->
                        // Preserve all properties including rotation and scale
                        val updated = sticker.copy(fontSize = size)
                        canvasView?.updateSelectedSticker(updated)
                        selectedSticker = updated
                    }
                },
                onApply = {
                    // Save text stickers as layers (not embedded into bitmap)
                    val textStickers = canvasView?.getTextStickers() ?: emptyList()
                    onApplyWithStickers(textStickers, canvasViewSize.width, canvasViewSize.height)
                },
                onCancel = {
                    // Cancel without saving
                    onCancel()
                }
            )
        }

        // Text edit dialog
        if (showTextEditDialog && editingSticker != null) {
            TextEditDialog(
                initialText = editingSticker!!.text,
                onDismiss = {
                    showTextEditDialog = false
                    editingSticker = null
                },
                onConfirm = { newText ->
                    editingSticker?.let { sticker ->
                        val updated = sticker.copy(text = newText)
                        canvasView?.updateSelectedSticker(updated)
                        selectedSticker = updated
                    }
                    showTextEditDialog = false
                    editingSticker = null
                }
            )
        }
    }
}

/**
 * Render all text stickers onto the background bitmap
 */
private fun renderFinalBitmap(
    backgroundBitmap: Bitmap,
    textStickers: List<TextSticker>,
    canvasViewSize: androidx.compose.ui.geometry.Size,
    context: android.content.Context
): Bitmap {
    // Create a mutable copy of the background
    val finalBitmap = backgroundBitmap.copy(Bitmap.Config.ARGB_8888, true)
    val canvas = Canvas(finalBitmap)

    val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG)

    // Calculate scale factors between canvas view and actual bitmap
    val scaleX = if (canvasViewSize.width > 0) backgroundBitmap.width.toFloat() / canvasViewSize.width else 1f
    val scaleY = if (canvasViewSize.height > 0) backgroundBitmap.height.toFloat() / canvasViewSize.height else 1f

    // Use average scale to maintain aspect ratio
    val scale = (scaleX + scaleY) / 2f

    textStickers.forEach { sticker ->
        canvas.save()

        // Apply transformations with proper scaling
        canvas.translate(sticker.x * scaleX, sticker.y * scaleY)
        canvas.rotate(sticker.rotation)
        canvas.scale(sticker.scale * scale, sticker.scale * scale)

        // Configure text paint
        paint.textSize = sticker.fontSize
        paint.color = sticker.color
        paint.textAlign = sticker.align
        paint.typeface = FontManager.getTypeface(context, sticker.fontName)

        // Draw text
        val lines = sticker.text.split("\n")
        val lineHeight = paint.descent() - paint.ascent()
        val totalHeight = lineHeight * lines.size
        var y = -totalHeight / 2f + lineHeight / 2f

        lines.forEach { line ->
            canvas.drawText(line, 0f, y, paint)
            y += lineHeight
        }

        canvas.restore()
    }

    return finalBitmap
}

