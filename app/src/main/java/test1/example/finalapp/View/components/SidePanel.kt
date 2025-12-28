package test1.example.finalapp.View.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class EditingTool(
    val name: String,
    val icon: ImageVector,
    val onClick: () -> Unit
)

@Composable
fun SidePanel(
    isExpanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    hasImage: Boolean = false,
    onCropClick: () -> Unit = {},
    onAspectRatioClick: () -> Unit = {},
    onCornerCropClick: () -> Unit = {},
    onObjectSelectionClick: () -> Unit = {},
    onRotateClick: () -> Unit = {},
    onAdjustClick: () -> Unit = {},
    onWatermarkClick: () -> Unit = {},
    onTextClick: () -> Unit = {},
    onInpaintingClick: () -> Unit = {},
    onRemoveBackgroundClick: () -> Unit = {},
    onMoveObjectClick: () -> Unit = {},
    onAutoEnhanceClick: () -> Unit = {}
) {
    var panelWidthPx by remember { mutableStateOf(0) }

    // Position for smooth slide-in/out animation
    val targetOffsetX = if (isExpanded) 0 else panelWidthPx
    val offsetX by animateIntOffsetAsState(
        targetValue = IntOffset(targetOffsetX, 0),
        label = "panel_offset",
        animationSpec = tween(durationMillis = 300)
    )

    var showCropMenu by remember { mutableStateOf(false) }
    var showAiEditsMenu by remember { mutableStateOf(false) }

    // Swipe gesture tracking
    var dragOffsetX by remember { mutableStateOf(0f) }
    val swipeThreshold = 100f // gotta swipe at least 100px to open/close

    val tools = listOf(
        EditingTool("AI Edits", Icons.Default.AutoAwesome) {
            if (!hasImage) return@EditingTool
            showAiEditsMenu = true
        },
        EditingTool("Crop", Icons.Default.Crop) {
            if (!hasImage) return@EditingTool
            showCropMenu = true
        },
        EditingTool("Rotate", Icons.AutoMirrored.Filled.RotateRight) {
            if (!hasImage) return@EditingTool
            onRotateClick()
            onToggle() // Close the side panel after selection
        },
        EditingTool("Adjust", Icons.Default.Tune) {
            onAdjustClick()
            onToggle() // Close the side panel after selection
            if (!hasImage) return@EditingTool
        },
        EditingTool("Text", Icons.Default.Title) {
            if (!hasImage) return@EditingTool
            onTextClick()
            onToggle() // Close the side panel after selection
        },
        EditingTool("Watermark", Icons.Default.Copyright) {
            onWatermarkClick()
            onToggle() // Close the side panel after selection
            if (!hasImage) return@EditingTool
        }
    )

    Box(modifier = modifier.fillMaxSize()) {
        // Dark overlay when panel is open - tap it to close
        if (isExpanded) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.3f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        onToggle()
                    }
            )
        }

        // The little toggle button that shows when panel is closed
        if (!isExpanded) {
            // Wait 5 seconds before starting the attention-grabbing animation
            var shouldAnimate by remember { mutableStateOf(false) }

            LaunchedEffect(Unit) {
                kotlinx.coroutines.delay(5000)
                shouldAnimate = true
            }

            // Stop animating when user interacts with it
            val resetAnimation = {
                shouldAnimate = false
            }

            // Pulse animation (only kicks in after idle time)
            val infiniteTransition = rememberInfiniteTransition(label = "togglePulse")
            val pulseScale by infiniteTransition.animateFloat(
                initialValue = 1f,
                targetValue = if (shouldAnimate) 1.15f else 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(1200, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "pulseScale"
            )

            val glowAlpha by infiniteTransition.animateFloat(
                initialValue = 0.3f,
                targetValue = if (shouldAnimate) 0.8f else 0.3f,
                animationSpec = infiniteRepeatable(
                    animation = tween(1500, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "glowAlpha"
            )

            // Shimmer that slides down when animating
            val shimmerOffset by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = if (shouldAnimate) 1f else 0f,
                animationSpec = infiniteRepeatable(
                    animation = tween(2000, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "shimmer"
            )

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 0.dp, y = 25.dp) // Position at screen edge
                    .width(36.dp)
                    .height(120.dp)
                    .scale(pulseScale)
                    .shadow(
                        elevation = 10.dp,
                        shape = RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp),
                        ambientColor = Color.White.copy(alpha = glowAlpha * 0.5f),
                        spotColor = Color.White.copy(alpha = glowAlpha * 0.5f)
                    )
                    .clip(RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp))
                    .background(
                        if (shouldAnimate) {
                            // Darker gradient with shimmer when trying to get attention
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFF505050).copy(alpha = 0.95f),
                                    Color(0xFF6A6A6A).copy(alpha = 0.95f),
                                    Color(0xFF808080).copy(alpha = 0.95f),
                                    Color(0xFF9A9A9A).copy(alpha = 0.9f)
                                ),
                                startY = shimmerOffset * 500f,
                                endY = shimmerOffset * 500f + 300f
                            )
                        } else {
                            // Just a simple light gray when not animating
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFFB0B0B0).copy(alpha = 0.85f),
                                    Color(0xFFC0C0C0).copy(alpha = 0.85f),
                                    Color(0xFFD0D0D0).copy(alpha = 0.85f)
                                )
                            )
                        }
                    )
                    .clickable {
                        resetAnimation()
                        onToggle()
                    }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragStart = { resetAnimation() },
                            onDragEnd = {
                                if (dragOffsetX < -swipeThreshold) {
                                    onToggle()
                                }
                                dragOffsetX = 0f
                            },
                            onDragCancel = {
                                dragOffsetX = 0f
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                dragOffsetX += dragAmount
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                // Arrow pointing left to hint that panel opens from here
                Icon(
                    Icons.Default.ChevronLeft,
                    contentDescription = "Open panel",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        // Show the AI Edits submenu when user taps that option
        if (showAiEditsMenu && isExpanded) {
            AiEditsExpandedPanel(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 25.dp), // No end padding - flush to edge
                hasImage = hasImage,
                onClose = {
                    showAiEditsMenu = false
                },
                onBackgroundRemovalClick = {
                    showAiEditsMenu = false
                    onRemoveBackgroundClick()
                    onToggle()
                },
                onObjectSelectionClick = {
                    showAiEditsMenu = false
                    onObjectSelectionClick()
                    onToggle()
                },
                onInpaintingClick = {
                    showAiEditsMenu = false
                    onInpaintingClick()
                    onToggle()
                },
                onMoveObjectClick = {
                    showAiEditsMenu = false
                    onMoveObjectClick()
                    onToggle()
                },
                onAutoEnhanceClick = {
                    showAiEditsMenu = false
                    onAutoEnhanceClick()
                    onToggle()
                }
            )
        } else if (showCropMenu && isExpanded) {
            // Show crop expanded panel
            CropExpandedPanel(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 25.dp), // No end padding - flush to edge
                hasImage = hasImage,
                onClose = {
                    showCropMenu = false
                },
                onCropClick = {
                    showCropMenu = false
                    onCropClick()
                },
                onAspectRatioClick = {
                    showCropMenu = false
                    onAspectRatioClick()
                },
                onCornerCropClick = {
                    showCropMenu = false
                    onCornerCropClick()
                }
            )
        } else if (isExpanded) {
            // Main expanded panel with tools - only shown when expanded
            Card(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .width(200.dp)
                    .wrapContentHeight()
                    .padding(top = 25.dp) // No end padding - flush to edge
                    .onGloballyPositioned { coordinates ->
                        panelWidthPx = coordinates.size.width
                    }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (dragOffsetX > swipeThreshold) {
                                    onToggle()
                                }
                                dragOffsetX = 0f
                            },
                            onDragCancel = {
                                dragOffsetX = 0f
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                if (dragAmount > 0) { // Only track right swipes
                                    dragOffsetX += dragAmount
                                }
                            }
                        )
                    },
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFF1A1A1A).copy(alpha = 0.85f)
                ),
                shape = RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .wrapContentHeight()
                        .padding(8.dp)
                ) {
                        // Toggle button
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggle() }
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Tools",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            Icon(
                                Icons.Default.ChevronRight,
                                contentDescription = "Collapse Panel",
                                tint = Color.White
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Tools grid
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(tools.chunked(2)) { rowTools ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        rowTools.forEach { tool ->
                                            ToolItem(
                                                tool = tool,
                                                isExpanded = true,
                                                hasImage = hasImage,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        if (rowTools.size == 1) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }

                            // Message overlay when no image is present
                            if (!hasImage) {
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .align(Alignment.Center)
                                        .padding(16.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = Color(0xFF1A1A1A).copy(alpha = 0.95f)
                                    ),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(20.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            Icons.Default.PhotoLibrary,
                                            contentDescription = "Add Photo",
                                            tint = Color.White,
                                            modifier = Modifier.size(48.dp)
                                        )
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Text(
                                            text = "Add a Photo",
                                            color = Color.White,
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "Upload an image to access editing features",
                                            color = Color.Gray,
                                            fontSize = 14.sp,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

@Composable
private fun ToolItem(
    tool: EditingTool,
    isExpanded: Boolean,
    hasImage: Boolean,
    modifier: Modifier = Modifier
) {
    if (isExpanded) {
        // Grid item for expanded view
        Column(
            modifier = modifier
                .aspectRatio(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    if (hasImage) Color(0xFF3A3A3A).copy(alpha = 0.9f)
                    else Color(0xFF2A2A2A).copy(alpha = 0.6f)
                )
                .clickable(enabled = hasImage) {
                    if (hasImage) tool.onClick()
                }
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                tool.icon,
                contentDescription = tool.name,
                tint = if (hasImage) Color.White else Color.Gray,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                tool.name,
                color = if (hasImage) Color.White else Color.Gray,
                fontSize = 10.sp,
                textAlign = TextAlign.Center,
                lineHeight = 10.sp
            )
        }
    } else {
        // Icon-only for collapsed view
        Box(
            modifier = modifier
                .size(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(
                    if (hasImage) Color(0xFF3A3A3A).copy(alpha = 0.9f)
                    else Color(0xFF2A2A2A).copy(alpha = 0.6f)
                )
                .clickable(enabled = hasImage) {
                    if (hasImage) tool.onClick()
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                tool.icon,
                contentDescription = tool.name,
                tint = if (hasImage) Color.White else Color.Gray,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
fun AiEditsExpandedPanel(
    modifier: Modifier = Modifier,
    hasImage: Boolean = true,
    onClose: () -> Unit,
    onBackgroundRemovalClick: () -> Unit,
    onObjectSelectionClick: () -> Unit,
    onInpaintingClick: () -> Unit,
    onMoveObjectClick: () -> Unit,
    onAutoEnhanceClick: () -> Unit
) {
    Card(
        modifier = modifier
            .width(200.dp)
            .wrapContentHeight(),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF1A1A1A).copy(alpha = 0.85f)
        ),
        shape = RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 16.dp)
    ) {
        Column(
            modifier = Modifier
                .wrapContentHeight()
                .padding(10.dp)
        ) {
            // Back button header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onClose() }
                    .padding(8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "AI Edits",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Top section - AI Editing options
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AiEditOptionItem(
                    text = "Auto Enhance",
                    description = "AI-powered enhancement",
                    icon = Icons.Default.AutoAwesome,
                    onClick = onAutoEnhanceClick
                )
                AiEditOptionItem(
                    text = "Background Removal",
                    description = "Remove or replace background",
                    icon = Icons.Default.AutoFixHigh,
                    onClick = onBackgroundRemovalClick
                )
                AiEditOptionItem(
                    text = "Sectional Edits",
                    description = "Select and adjust sections",
                    icon = Icons.Default.CropFree,
                    onClick = onObjectSelectionClick
                )
                AiEditOptionItem(
                    text = "Object Removal",
                    description = "Remove unwanted objects",
                    icon = Icons.Default.Brush,
                    onClick = onInpaintingClick
                )
                AiEditOptionItem(
                    text = "Move Object",
                    description = "Reposition objects in image",
                    icon = Icons.Default.OpenWith,
                    onClick = onMoveObjectClick
                )
            }
        }
    }
}

@Composable
private fun AiEditOptionItem(
    text: String,
    description: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showInfoDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF3A3A3A).copy(alpha = 0.9f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onClick() }
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                icon,
                contentDescription = text,
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = text,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                if (description.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = description,
                        color = Color.Gray,
                        fontSize = 12.sp,
                        lineHeight = 14.sp
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
        }

        // Info icon button on top right
        IconButton(
            onClick = { showInfoDialog = true },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(32.dp)
                .padding(4.dp)
        ) {
            Icon(
                Icons.Default.Info,
                contentDescription = "Info",
                tint = Color.White.copy(alpha = 0.7f),
                modifier = Modifier.size(16.dp)
            )
        }
    }

    // Info dialog with carousel for multi-step features
    if (showInfoDialog) {
        AIFeatureStepsCarousel(
            featureName = text,
            onDismiss = { showInfoDialog = false }
        )
    }
}

/**
 * Get detailed information text for each AI feature
 */
private fun getInfoText(featureName: String): String {
    return when (featureName) {
        "Auto Enhance" -> "Detects lighting, color balance, and overall quality issues, and automatically improves the image in one tap."

        "Background Removal" -> "Uses AI to intelligently detect and remove the background from your image. You can keep just the subject or replace the background with a new one.\n\nThis feature has 5 guided steps to help you achieve the perfect result."

        "Sectional Edits" -> "Select specific areas or objects in your image to apply targeted adjustments. Great for editing only parts of your photo while keeping the rest unchanged.\n\nThis feature has 4 guided steps to help you achieve the perfect result."

        "Object Removal" -> "Remove unwanted objects, people, or blemishes from your photos. The AI automatically fills in the removed area to make it look natural.\n\nThis feature has 5 guided steps to help you achieve the perfect result."

        "Move Object" -> "Reposition objects within your image. The AI helps seamlessly blend the moved object into its new location for a natural look.\n\nThis feature has 6 guided steps to help you achieve the perfect result."

        else -> "This AI-powered feature helps you edit your images intelligently."
    }
}

@Composable
fun CropExpandedPanel(modifier: Modifier = Modifier,
    hasImage: Boolean = true,
    onClose: () -> Unit,
    onCropClick: () -> Unit,
    onAspectRatioClick: () -> Unit,
    onCornerCropClick: () -> Unit
) {
    Card(
        modifier = modifier
            .width(200.dp)
            .wrapContentHeight(),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF1A1A1A).copy(alpha = 0.85f)
        ),
        shape = RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 16.dp)
    ) {
        Column(
            modifier = Modifier
                .wrapContentHeight()
                .padding(10.dp)
        ) {
            // Back button header (replacing the toggle)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onClose() }
                    .padding(8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Crop",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Top section - Crop options
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CropOptionItem(
                    text = "Aspect Ratio",
                    description = "Preset aspect ratios for cropping",
                    icon = Icons.Default.AspectRatio,
                    onClick = onAspectRatioClick
                )
                CropOptionItem(
                    text = "Corner Crop",
                    description = "Resize using corners flat edges",
                    icon = Icons.Default.CropRotate,
                    onClick = onCornerCropClick
                )
            }

        }
    }
}

@Composable
private fun CropOptionItem(
    text: String,
    description: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF3A3A3A).copy(alpha = 0.9f))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = text,
            tint = Color.White,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = text,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
            if (description.isNotEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = description,
                    color = Color.Gray,
                    fontSize = 12.sp,
                    lineHeight = 14.sp
                )
            }
        }
    }
}

// Preview functions for Design tab
@Preview(name = "Side Panel - Expanded")
@Composable
fun PreviewSidePanelExpanded() {
    MaterialTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            SidePanel(
                isExpanded = true,
                onToggle = { },
                modifier = Modifier.align(Alignment.CenterEnd),
                hasImage = true
            )
        }
    }
}

@Preview(name = "Side Panel - Collapsed")
@Composable
fun PreviewSidePanelCollapsed() {
    MaterialTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            SidePanel(
                isExpanded = false,
                onToggle = { },
                modifier = Modifier.align(Alignment.CenterEnd),
                hasImage = true
            )
        }
    }
}

@Preview(name = "Crop Panel")
@Composable
fun PreviewCropPanel() {
    MaterialTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            CropExpandedPanel(
                modifier = Modifier.align(Alignment.CenterEnd),
                hasImage = true,
                onClose = { },
                onCropClick = { },
                onAspectRatioClick = { },
                onCornerCropClick = { }
            )
        }
    }
}

@Preview(name = "Tool Item")
@Composable
fun PreviewToolItem() {
    MaterialTheme {
        Box(
            modifier = Modifier
                .size(100.dp)
                .background(Color.Black)
                .padding(8.dp)
        ) {
            ToolItem(
                tool = EditingTool("Crop", Icons.Default.Crop) { },
                isExpanded = true,
                hasImage = true
            )
        }
    }
}

@Preview(name = "Side Panel - No Image")
@Composable
fun PreviewSidePanelNoImage() {
    MaterialTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            SidePanel(
                isExpanded = true,
                onToggle = { },
                modifier = Modifier.align(Alignment.CenterEnd),
                hasImage = false
            )
        }
    }
}
