package test1.example.finalapp.View.components

import android.graphics.Paint
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.interaction.MutableInteractionSource
import test1.example.finalapp.utils.FontManager

// Bottom toolbar for text editing controls - modern UI
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextEditingToolbar(
    selectedSticker: TextSticker?,
    onAddText: () -> Unit,
    onColorChange: (Int) -> Unit,
    onFontChange: (String) -> Unit,
    onAlignmentChange: (Paint.Align) -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onApply: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val availableFonts = remember { FontManager.getAvailableFonts(context) }

    var showColorPicker by remember { mutableStateOf(false) }
    var showFontPicker by remember { mutableStateOf(false) }

    // Track color changes for preview
    var originalColor by remember { mutableStateOf<Int?>(null) }
    var temporaryColor by remember { mutableStateOf<Int?>(null) }

    // Save original color when picker opens
    LaunchedEffect(showColorPicker) {
        if (showColorPicker && originalColor == null) {
            originalColor = selectedSticker?.color ?: Color.White.toArgb()
        }
    }

    Column(
        modifier = modifier.fillMaxWidth()
    ) {
        // Expanded panels
        AnimatedVisibility(
            visible = showColorPicker,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            ColorPickerPanel(
                selectedColor = temporaryColor ?: selectedSticker?.color ?: Color.White.toArgb(),
                onColorSelect = { color ->
                    temporaryColor = color
                    onColorChange(color) // Apply temporary change for preview
                },
                onConfirm = {
                    // Apply the color change permanently
                    temporaryColor?.let { onColorChange(it) }
                    originalColor = null
                    temporaryColor = null
                    showColorPicker = false
                },
                onCancel = {
                    // Revert to original color
                    originalColor?.let { onColorChange(it) }
                    originalColor = null
                    temporaryColor = null
                    showColorPicker = false
                }
            )
        }

        AnimatedVisibility(
            visible = showFontPicker,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            FontPickerPanel(
                availableFonts = availableFonts,
                selectedFont = selectedSticker?.fontName ?: "Default",
                onFontSelect = { font ->
                    onFontChange(font)
                    showFontPicker = false
                },
                onClose = { showFontPicker = false }
            )
        }

        // Main toolbar card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = Color(0xFF2A2A2A).copy(alpha = 0.95f)
            ),
            shape = RoundedCornerShape(16.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header - Close, Add, and Confirm buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Close button
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFDBDBDB).copy(alpha = 0.3f))
                                .clickable { onCancel() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Close",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "Close",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    // Add Text button
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFDBDBDB).copy(alpha = 0.3f))
                                .clickable { onAddText() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Add,
                                contentDescription = "Add Text",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "Add",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    // Confirm button (tick/check)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFDBDBDB).copy(alpha = 0.3f))
                                .clickable { onApply() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = "Confirm",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "Confirm",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                // Text controls section - only visible when text is selected
                if (selectedSticker != null) {
                    // Font Size Slider
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Font Size",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                "${selectedSticker.fontSize.toInt()}px",
                                color = Color.Gray,
                                fontSize = 12.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Slider(
                            value = selectedSticker.fontSize,
                            onValueChange = onFontSizeChange,
                            valueRange = 12f..120f,
                            modifier = Modifier.fillMaxWidth().height(20.dp),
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

                    // Action buttons row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Color button
                        ModernToolButton(
                            icon = Icons.Default.Palette,
                            label = "Color",
                            onClick = { showColorPicker = !showColorPicker }
                        )

                        // Font button
                        ModernToolButton(
                            icon = Icons.Default.FontDownload,
                            label = "Font",
                            onClick = { showFontPicker = !showFontPicker }
                        )

                        // Alignment button
                        ModernToolButton(
                            icon = when (selectedSticker.align) {
                                Paint.Align.LEFT -> Icons.Default.FormatAlignLeft
                                Paint.Align.RIGHT -> Icons.Default.FormatAlignRight
                                else -> Icons.Default.FormatAlignCenter
                            },
                            label = "Align",
                            onClick = {
                                val newAlign = when (selectedSticker.align) {
                                    Paint.Align.LEFT -> Paint.Align.CENTER
                                    Paint.Align.CENTER -> Paint.Align.RIGHT
                                    Paint.Align.RIGHT -> Paint.Align.LEFT
                                    else -> Paint.Align.CENTER
                                }
                                onAlignmentChange(newAlign)
                            }
                        )
                    }
                } else {
                    // Hint when no text selected
                    Text(
                        "Tap 'Add' to create text or double-tap existing text to edit",
                        color = Color.Gray,
                        fontSize = 12.sp,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        }
    }
}


@Composable
private fun ModernToolButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .background(Color.White.copy(alpha = 0.1f))
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = Color.White,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            label,
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun ColorPickerPanel(
    selectedColor: Int,
    onColorSelect: (Int) -> Unit,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    val colors = listOf(
        Color.White.toArgb(),
        Color.Black.toArgb(),
        Color(0xFFFF0000).toArgb(), // Red
        Color(0xFFFF6B00).toArgb(), // Orange
        Color(0xFFFFD500).toArgb(), // Yellow
        Color(0xFF4CAF50).toArgb(), // Green
        Color(0xFF2196F3).toArgb(), // Blue
        Color(0xFF9C27B0).toArgb(), // Purple
        Color(0xFFE91E63).toArgb(), // Pink
        Color(0xFF00BCD4).toArgb(), // Cyan
        Color(0xFFFFEB3B).toArgb(), // Light Yellow
        Color(0xFF795548).toArgb()  // Brown
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF2A2A2A).copy(alpha = 0.95f)
        ),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Select Color",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Row {
                    // Cancel button
                    IconButton(
                        onClick = onCancel,
                        modifier = Modifier
                            .size(20.dp)
                            .background(Color.Gray.copy(alpha = 0.3f), CircleShape)
                    ) {
                        Icon(
                            Icons.Default.Close,
                            "Cancel",
                            tint = Color.Gray,
                            modifier = Modifier.size(14.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(30.dp))

                    // Confirm button
                    IconButton(
                        onClick = onConfirm,
                        modifier = Modifier
                            .size(20.dp)
                            .background(Color.Gray.copy(alpha = 0.3f), CircleShape)
                    ) {
                        Icon(
                            Icons.Default.Check,
                            "Confirm",
                            tint = Color.Gray,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                colors.forEach { color ->
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(Color(color))
                            .clickable { onColorSelect(color) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (color == selectedColor) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = "Selected",
                                tint = if (color == Color.White.toArgb() || color == Color(0xFFFFD500).toArgb() || color == Color(0xFFFFEB3B).toArgb())
                                    Color.Black else Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FontPickerPanel(
    availableFonts: List<String>,
    selectedFont: String,
    onFontSelect: (String) -> Unit,
    onClose: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF2A2A2A).copy(alpha = 0.95f)
        ),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Select Font",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(32.dp)
                        .background(Color.White.copy(alpha = 0.2f), CircleShape)
                ) {
                    Icon(
                        Icons.Default.Close,
                        "Close",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                availableFonts.forEach { font ->
                    Card(
                        modifier = Modifier
                            .clickable { onFontSelect(font) },
                        colors = CardDefaults.cardColors(
                            containerColor = if (font == selectedFont)
                                Color.White else Color.White.copy(alpha = 0.1f)
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            font,
                            color = if (font == selectedFont) Color.Black else Color.White,
                            fontSize = 14.sp,
                            fontWeight = if (font == selectedFont) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                        )
                    }
                }
            }
        }
    }
}

