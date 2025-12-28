package test1.example.finalapp.View.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import test1.example.finalapp.utils.ImageUtils.createCheckerboardBitmap

@Composable
fun BackgroundRemovalScreen(
    subjectBitmap: Bitmap,
    backgroundBitmap: Bitmap?,
    onPickBackground: () -> Unit,
    onColorSelected: (Color) -> Unit,
    onSave: (Offset, Float, Float, Float, Float) -> Unit, // offset, scale, rotation, displayWidth, displayHeight
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Track subject transformations (drag, zoom, rotate)
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var scale by remember { mutableFloatStateOf(1f) }
    var rotation by remember { mutableFloatStateOf(0f) }

    // Canvas dimensions for coordinate conversion
    var displayWidth by remember { mutableFloatStateOf(0f) }
    var displayHeight by remember { mutableFloatStateOf(0f) }

    // Solid color background option
    var selectedSolidColor by remember { mutableStateOf<Color?>(null) }
    var showColorPicker by remember { mutableStateOf(false) }

    // Checkerboard pattern to show transparency
    val checkerboard = remember { createCheckerboardBitmap(400, 400, 20) }

    // Clear solid color when they pick an image
    LaunchedEffect(backgroundBitmap) {
        if (backgroundBitmap != null) {
            selectedSolidColor = null
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF1E1E1E))
            .zIndex(20f)
    ) {
        // 1. Canvas Area
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .aspectRatio(subjectBitmap.width.toFloat() / subjectBitmap.height.toFloat())
                .clipToBounds()
                .onGloballyPositioned { coordinates ->
                    displayWidth = coordinates.size.width.toFloat()
                    displayHeight = coordinates.size.height.toFloat()
                }
                // Apply gestures to the entire Container so we can drag anywhere
                .pointerInput(Unit) {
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
        ) {
            // Background layer - solid color, image, or checkerboard
            if (selectedSolidColor != null) {
                // User picked a solid color
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(selectedSolidColor!!)
                )
            } else if (backgroundBitmap != null) {
                // User picked a background image
                Image(
                    bitmap = backgroundBitmap.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                // Default checkerboard to show transparency
                Image(
                    bitmap = checkerboard.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.FillBounds
                )
            }

            // Subject layer on top with transformations applied
            Image(
                bitmap = subjectBitmap.asImageBitmap(),
                contentDescription = "Subject",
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
            IconButton(onClick = onCancel) {
                Icon(Icons.Default.Close, contentDescription = "Cancel", tint = Color.White)
            }
            IconButton(onClick = {
                onSave(Offset(offsetX, offsetY), scale, rotation, displayWidth, displayHeight)
            }) {
                Icon(Icons.Default.Check, contentDescription = "Save", tint = Color.Green)
            }
        }

        // 3. Bottom Bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .background(Color(0xFF1E1E1E))
                .padding(24.dp)
                .zIndex(21f)
        ) {

            Text("Pinch to Zoom, Drag to Move, Rotate with 2 Fingers", color = Color.Gray, modifier = Modifier.padding(bottom = 12.dp))

            // Color Picker (when shown)
            if (showColorPicker) {
                ColorPickerRow(
                    onColorSelected = { color ->
                        selectedSolidColor = color
                        onColorSelected(color) // Call ViewModel to set the background
                        showColorPicker = false
                    },
                    onDismiss = { showColorPicker = false },
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }

            // Background Options Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Image Background Button
                Button(
                    onClick = onPickBackground,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF333333))
                ) {
                    Icon(Icons.Default.Image, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Image", color = Color.White)
                }

                // Solid Color Button
                Button(
                    onClick = { showColorPicker = !showColorPicker },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selectedSolidColor != null)
                            Color(0xFF4CAF50)
                        else
                            Color(0xFF333333)
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Palette,
                        contentDescription = null,
                        tint = Color.White
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Color", color = Color.White)
                }
            }
        }
    }
}


@Composable
fun ColorPickerRow(
    onColorSelected: (Color) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Nice selection of common background colors
    val presetColors = listOf(
        Color.White,
        Color.Black,
        Color(0xFFE3F2FD), // Light Blue
        Color(0xFF2196F3), // Blue
        Color(0xFF1976D2), // Dark Blue
        Color(0xFFE8F5E9), // Light Green
        Color(0xFF4CAF50), // Green
        Color(0xFFFFF9C4), // Light Yellow
        Color(0xFFFFEB3B), // Yellow
        Color(0xFFFFE0B2), // Light Orange
        Color(0xFFFF9800), // Orange
        Color(0xFFFFCDD2), // Light Pink
        Color(0xFFE91E63), // Pink
        Color(0xFFF3E5F5), // Light Purple
        Color(0xFF9C27B0), // Purple
        Color(0xFFBDBDBD), // Gray
    )

    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Choose Background Color",
                color = Color.White,
                style = MaterialTheme.typography.titleSmall
            )

            TextButton(onClick = onDismiss) {
                Text("Cancel", color = Color.Gray)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Color Grid
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            presetColors.chunked(8).forEach { rowColors ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowColors.forEach { color ->
                        ColorButton(
                            color = color,
                            onClick = { onColorSelected(color) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ColorButton(
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Add border for very light colors so they're visible
    val brightness = (color.red + color.green + color.blue) / 3f
    val needsBorder = brightness > 0.9f

    Box(
        modifier = modifier
            .size(48.dp)
            .background(color, shape = MaterialTheme.shapes.medium)
            .then(
                if (needsBorder) {
                    Modifier.border(1.dp, Color.Gray, MaterialTheme.shapes.medium)
                } else {
                    Modifier
                }
            )
            .clickable { onClick() }
    )
}

