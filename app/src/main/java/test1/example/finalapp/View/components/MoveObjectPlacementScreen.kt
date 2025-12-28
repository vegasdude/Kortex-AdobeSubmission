package test1.example.finalapp.View.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex

// Screen for placing a moved object on the background
// Similar pattern to BackgroundRemovalScreen
@Composable
fun MoveObjectPlacementScreen(
    objectBitmap: Bitmap,
    backgroundBitmap: Bitmap,
    onSave: (Offset, Float, Float, Float, Float) -> Unit, // offset, scale, rotation, displayWidth, displayHeight
    onCancel: () -> Unit,
    isProcessing: Boolean = false,
    statusMessage: String = "",
    modifier: Modifier = Modifier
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
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF1E1E1E))
            .zIndex(20f)
    ) {
        // Canvas area
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .aspectRatio(backgroundBitmap.width.toFloat() / backgroundBitmap.height.toFloat())
                .clipToBounds()
                .onGloballyPositioned { coordinates ->
                    displayWidth = coordinates.size.width.toFloat()
                    displayHeight = coordinates.size.height.toFloat()
                }
                // Apply gestures to the entire Container so we can drag anywhere
                // Disable gestures when processing
                .pointerInput(isProcessing) {
                    if (!isProcessing) {
                        detectTransformGestures { _, pan, zoom, rotationAngle ->
                            // Apply zoom
                            scale *= zoom
                            scale = scale.coerceIn(0.1f, 5f)

                            // Apply rotation
                            rotation += rotationAngle

                            // Apply pan
                            offsetX += pan.x
                            offsetY += pan.y
                        }
                    }
                }
        ) {
            // A. Background Layer - The clean background
            Image(
                bitmap = backgroundBitmap.asImageBitmap(),
                contentDescription = "Background",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit
            )

            // B. Object (Top Layer) - Applies transformations
            Image(
                bitmap = objectBitmap.asImageBitmap(),
                contentDescription = "Object",
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offsetX,
                        translationY = offsetY,
                        rotationZ = rotation
                    ),
                contentScale = ContentScale.Fit
            )
        }

        // 2. Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .zIndex(21f), // Ensure above canvas
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onCancel,
                enabled = !isProcessing
            ) {
                Icon(Icons.Default.Close, contentDescription = "Cancel", tint = Color.White)
            }
            IconButton(
                onClick = {
                    onSave(Offset(offsetX, offsetY), scale, rotation, displayWidth, displayHeight)
                },
                enabled = !isProcessing
            ) {
                Icon(Icons.Default.Check, contentDescription = "Save", tint = Color.Green)
            }
        }

        // 3. Bottom Info Bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .background(Color(0xFF1E1E1E))
                .padding(24.dp)
                .zIndex(21f)
        ) {
            Text(
                "Pinch to Zoom, Drag to Move, Rotate with 2 Fingers",
                color = Color.Gray,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            Button(
                onClick = {
                    onSave(Offset(offsetX, offsetY), scale, rotation, displayWidth, displayHeight)
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50)),
                enabled = !isProcessing
            ) {
                Icon(Icons.Default.Check, contentDescription = null, tint = Color.White)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Harmonize & Save", color = Color.White)
            }
        }

        // Loading overlay when processing
        if (isProcessing) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.7f))
                    .zIndex(30f),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.size(60.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = statusMessage.ifEmpty { "Processing..." },
                        color = Color.White,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        }
    }
}

