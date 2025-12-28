package test1.example.finalapp.View.components

import android.graphics.Bitmap
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.viewinterop.AndroidView

// Compose wrapper for the custom StickerCanvasView
@Composable
fun StickerCanvas(
    backgroundBitmap: Bitmap?,
    selectedSticker: TextSticker?,
    onStickerSelected: (TextSticker?) -> Unit,
    onTextEdit: (TextSticker) -> Unit,
    onStickerChanged: () -> Unit,
    modifier: Modifier = Modifier,
    onCanvasCreated: (StickerCanvasView) -> Unit = {},
    onSizeChanged: (Int, Int) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current

    val canvasView = remember {
        StickerCanvasView(context).apply {
            onTextEditListener = onTextEdit
            onStickerSelectedListener = onStickerSelected
            onStickerChangedListener = onStickerChanged
        }
    }

    DisposableEffect(backgroundBitmap) {
        canvasView.setBackgroundImage(backgroundBitmap)
        onDispose { }
    }

    DisposableEffect(Unit) {
        onCanvasCreated(canvasView)
        onDispose { }
    }

    // Match aspect ratio to the background image
    val aspectRatio = backgroundBitmap?.let {
        it.width.toFloat() / it.height.toFloat()
    } ?: 1f

    AndroidView(
        factory = { canvasView },
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatio, matchHeightConstraintsFirst = false)
            .onSizeChanged { size: IntSize ->
                onSizeChanged(size.width, size.height)
            }
    )
}

