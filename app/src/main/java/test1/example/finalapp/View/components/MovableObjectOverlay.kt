package test1.example.finalapp.View.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
fun MovableObjectOverlay(
    bitmap: Bitmap,
    backgroundBitmap: Bitmap?, // optional background image
    onDismiss: () -> Unit,
    onApply: (scale: Float, rotation: Float, offset: androidx.compose.ui.geometry.Offset, displayWidth: Float, displayHeight: Float) -> Unit
) {
    // Transformation state
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var scale by remember { mutableFloatStateOf(1f) }
    var rotation by remember { mutableFloatStateOf(0f) }

    // Canvas dimensions for coordinate conversion
    var displayWidth by remember { mutableFloatStateOf(0f) }
    var displayHeight by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(androidx.compose.ui.graphics.Color(0xFF1E1E1E))
    ) {
        // Canvas matches the background image aspect ratio
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .aspectRatio(
                    if (backgroundBitmap != null) {
                        backgroundBitmap.width.toFloat() / backgroundBitmap.height.toFloat()
                    } else {
                        bitmap.width.toFloat() / bitmap.height.toFloat()
                    }
                )
                .onGloballyPositioned { coordinates ->
                    displayWidth = coordinates.size.width.toFloat()
                    displayHeight = coordinates.size.height.toFloat()
                }
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, rotate ->
                        // Zoom
                        scale = (scale * zoom).coerceIn(0.1f, 5f)

                        // Rotate
                        rotation += rotate

                        // Pan/drag
                        offsetX += pan.x
                        offsetY += pan.y
                    }
                }
        ) {
            // Background layer (if provided)
            if (backgroundBitmap != null) {
                Image(
                    bitmap = backgroundBitmap.asImageBitmap(),
                    contentDescription = "Background",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = androidx.compose.ui.layout.ContentScale.Fit
                )
            }

            // The draggable object on top
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Moved Object",
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offsetX,
                        translationY = offsetY,
                        rotationZ = rotation
                    ),
                contentScale = androidx.compose.ui.layout.ContentScale.Fit
            )
        }

        // Action buttons at bottom
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 32.dp),
            horizontalArrangement = Arrangement.spacedBy(32.dp)
        ) {
            // Cancel
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = androidx.compose.ui.graphics.Color.Red)
            ) {
                Icon(Icons.Default.Close, "Cancel")
                Text("Cancel")
            }

            // Apply and harmonize
            Button(
                onClick = {
                    onApply(scale, rotation, androidx.compose.ui.geometry.Offset(offsetX, offsetY), displayWidth, displayHeight)
                },
                colors = ButtonDefaults.buttonColors(containerColor = androidx.compose.ui.graphics.Color.Green)
            ) {
                Icon(Icons.Default.Check, "Apply")
                Text("Harmonize")
            }
        }

        // Help text
        Text(
            "Pinch to Zoom, Drag to Move, Rotate with 2 Fingers",
            color = androidx.compose.ui.graphics.Color.Gray,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 60.dp)
        )
    }
}