package test1.example.finalapp.View.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

data class RotationState(
    val rotation: Float = 0f,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RotationEngine(
    imageUri: String?,
    rotationState: RotationState,
    onRotationChange: (RotationState) -> Unit,
    onClose: () -> Unit,
    onApply: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var customRotation by remember { mutableStateOf(rotationState.rotation) }
    val animatedRotation = remember { Animatable(rotationState.rotation) }
    val coroutineScope = rememberCoroutineScope()

    // Smooth rotation animation
    LaunchedEffect(rotationState.rotation) {
        if (kotlin.math.abs(animatedRotation.value - rotationState.rotation) > 0.1f) {
            animatedRotation.animateTo(
                rotationState.rotation,
                animationSpec = tween(durationMillis = 300)
            )
            // Reset to 0° once we've gone all the way around
            if (rotationState.rotation >= 360f) {
                val normalizedRotation = rotationState.rotation % 360f
                customRotation = normalizedRotation
                animatedRotation.snapTo(normalizedRotation)
                onRotationChange(rotationState.copy(rotation = normalizedRotation))
            }
        }
    }

     Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // Show the image with current rotation applied
        Box(
            modifier = Modifier
                .fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            if (imageUri != null) {
                AsyncImage(
                    model = imageUri,
                    contentDescription = "Image to rotate",
                    modifier = Modifier
                        .fillMaxSize()
                        .rotate(animatedRotation.value)
                        .let { mod ->
                            if (rotationState.flipHorizontal && rotationState.flipVertical) {
                                mod.graphicsLayer {
                                    scaleX = -1f
                                    scaleY = -1f
                                }
                            } else if (rotationState.flipHorizontal) {
                                mod.graphicsLayer { scaleX = -1f }
                            } else if (rotationState.flipVertical) {
                                mod.graphicsLayer { scaleY = -1f }
                            } else {
                                mod
                            }
                        },
                    contentScale = ContentScale.Fit
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(200.dp)
                        .background(
                            Color.Gray.copy(alpha = 0.3f),
                            RoundedCornerShape(8.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "No Image",
                        color = Color.Gray,
                        fontSize = 16.sp
                    )
                }
            }
        }

        // Floating control panel at the bottom
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
                .align(Alignment.BottomCenter)
                .padding(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = Color.Black.copy(alpha = 0.7f)
            ),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                // Action buttons row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    // Cancel button
                    Button(
                        onClick = onClose,
                        modifier = Modifier.size(42.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White.copy(alpha = 0.2f)
                        ),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Cancel",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    // Apply button
                    Button(
                        onClick = onApply,
                        modifier = Modifier.size(42.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White.copy(alpha = 0.2f)
                        ),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = "Apply",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    // Reset button
                    Button(
                        onClick = {
                            customRotation = 0f
                            onRotationChange(
                                RotationState(
                                    rotation = 0f,
                                    flipHorizontal = false,
                                    flipVertical = false
                                )
                            )
                        },
                        modifier = Modifier.size(42.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White.copy(alpha = 0.2f)
                        ),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = "Reset",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                // Custom rotation slider
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${customRotation.toInt()}°",
                        color = Color.White,
                        fontSize = 12.sp,
                        modifier = Modifier.width(32.dp)
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    Slider(
                        value = customRotation,
                        onValueChange = { value ->
                            customRotation = value
                            onRotationChange(rotationState.copy(rotation = value))

                            // Update animated rotation for live preview
                            coroutineScope.launch {
                                animatedRotation.snapTo(value)
                            }
                        },
                        valueRange = 0f..360f,
                        modifier = Modifier.weight(1f).height(20.dp),
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = Color.White,
                            inactiveTrackColor = Color.Gray
                        ),
                        track = { sliderState ->
                            SliderDefaults.Track(
                                sliderState = sliderState,
                                modifier = Modifier.height(2.dp),
                                colors = SliderDefaults.colors(
                                    activeTrackColor = Color.White,
                                    inactiveTrackColor = Color.Gray
                                ),
                                drawStopIndicator = null
                            )
                        },
                        thumb = {
                            SliderDefaults.Thumb(
                                interactionSource = remember { MutableInteractionSource() },
                                modifier = Modifier.size(16.dp),
                                colors = SliderDefaults.colors(
                                    thumbColor = Color.White
                                )
                            )
                        }
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Quick rotate buttons
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 24.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    RotateButton(
                        icon = Icons.AutoMirrored.Filled.RotateRight,
                        label = "90°",
                        onClick = {
                            val newRotation = rotationState.rotation + 90f
                            customRotation = newRotation
                            onRotationChange(rotationState.copy(rotation = newRotation))
                        }
                    )

                    FlipButton(
                        icon = Icons.Default.Flip,
                        label = "Flip H",
                        isActive = rotationState.flipHorizontal,
                        onClick = {
                            onRotationChange(
                                rotationState.copy(
                                    flipHorizontal = !rotationState.flipHorizontal
                                )
                            )
                        }
                    )

                    FlipButton(
                        icon = Icons.Default.Flip,
                        label = "Flip V",
                        isActive = rotationState.flipVertical,
                        isRotated = true,
                        onClick = {
                            onRotationChange(
                                rotationState.copy(
                                    flipVertical = !rotationState.flipVertical
                                )
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun RotateButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .background(
                    Color.White.copy(alpha = 0.2f),
                    CircleShape
                )
                .clip(CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            label,
            color = Color.White,
            fontSize = 12.sp
        )
    }
}

@Composable
private fun FlipButton(
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isRotated: Boolean = false
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .background(
                    if (isActive) Color.White.copy(alpha = 0.4f)
                    else Color.White.copy(alpha = 0.2f),
                    CircleShape
                )
                .clip(CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (isActive) Color.White else Color.White.copy(alpha = 0.7f),
                modifier = Modifier
                    .size(24.dp)
                    .let { mod ->
                        if (isRotated) {
                            mod.graphicsLayer { rotationZ = 90f }
                        } else {
                            mod
                        }
                    }
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            label,
            color = if (isActive) Color.White else Color.White.copy(alpha = 0.7f),
            fontSize = 12.sp
        )
    }
}

@Preview(showBackground = true)
@Composable
fun PreviewRotationEngine() {
    RotationEngine(
        imageUri = null,
        rotationState = RotationState(),
        onRotationChange = { },
        onClose = { }
    )
}
