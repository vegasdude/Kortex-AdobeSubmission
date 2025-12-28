package test1.example.finalapp.View.components

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import test1.example.finalapp.utils.LSBWatermarkUtil

// LSB (invisible) watermark screen - toolbar style like text watermark
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LSBWatermarkScreen(
    sourceBitmap: Bitmap?,
    onBack: () -> Unit,
    onSave: (Bitmap) -> Unit,
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()

    // All the state we need to track
    var currentBitmap by remember { mutableStateOf(sourceBitmap) }
    var watermarkMode by remember { mutableStateOf<WatermarkMode>(WatermarkMode.EncodeText) }
    var textWatermark by remember { mutableStateOf("") }
    var decodedText by remember { mutableStateOf("") }
    var isProcessing by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf("") }

    Box(modifier = modifier.fillMaxSize()) {
        // Dark overlay
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.5f))
        )

        // Preview overlay when encoding
        if (watermarkMode == WatermarkMode.EncodeText) {
            LSBWatermarkPreviewOverlay(
                text = textWatermark,
                onTextChange = { textWatermark = it },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Status message overlay
        if (statusMessage.isNotEmpty()) {
            Card(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 16.dp)
                    .fillMaxWidth(0.9f),
                colors = CardDefaults.cardColors(
                    containerColor = if (statusMessage.startsWith("✓"))
                        Color(0xFF10B981).copy(alpha = 0.9f)
                    else if (statusMessage.startsWith("Error"))
                        Color(0xFFEF4444).copy(alpha = 0.9f)
                    else
                        Color(0xFF2A2A2A).copy(alpha = 0.9f)
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = statusMessage,
                    modifier = Modifier.padding(16.dp),
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        // Bottom toolbar - similar to text watermark toolbar
        LSBWatermarkToolbar(
            watermarkMode = watermarkMode,
            textWatermark = textWatermark,
            decodedText = decodedText,
            isProcessing = isProcessing,
            onModeChange = {
                watermarkMode = it
                statusMessage = ""
                decodedText = ""
            },
            onEncode = {
                currentBitmap?.let { bitmap ->
                    coroutineScope.launch {
                        isProcessing = true
                        statusMessage = "Encoding..."

                        val result = withContext(Dispatchers.Default) {
                            LSBWatermarkUtil.encodeTextWatermark(bitmap, textWatermark)
                        }

                        when (result) {
                            is LSBWatermarkUtil.WatermarkResult.Success -> {
                                currentBitmap = result.bitmap
                                statusMessage = "✓ Watermark encoded successfully"
                            }
                            is LSBWatermarkUtil.WatermarkResult.Error -> {
                                statusMessage = "Error: ${result.message}"
                            }
                            else -> {}
                        }

                        isProcessing = false
                    }
                }
            },
            onDecode = {
                currentBitmap?.let { bitmap ->
                    coroutineScope.launch {
                        isProcessing = true
                        statusMessage = "Decoding..."

                        val result = withContext(Dispatchers.Default) {
                            LSBWatermarkUtil.decodeTextWatermark(bitmap)
                        }

                        when (result) {
                            is LSBWatermarkUtil.WatermarkResult.TextSuccess -> {
                                decodedText = result.text
                                statusMessage = "✓ Watermark decoded successfully"
                            }
                            is LSBWatermarkUtil.WatermarkResult.Error -> {
                                statusMessage = "Error: ${result.message}"
                                decodedText = ""
                            }
                            else -> {}
                        }

                        isProcessing = false
                    }
                }
            },
            onApply = {
                currentBitmap?.let { onSave(it) }
            },
            onCancel = onBack,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}
/**
 * Watermark mode enum - Only text encoding/decoding
 */
enum class WatermarkMode {
    EncodeText,
    DecodeText
}

/**
 * LSB Watermark Preview Overlay - Shows "Click to add watermark" text input
 */
@Composable
private fun LSBWatermarkPreviewOverlay(
    text: String,
    onTextChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.foundation.text.BasicTextField(
            value = text,
            onValueChange = onTextChange,
            modifier = Modifier
                .wrapContentSize()
                .padding(16.dp),
            textStyle = androidx.compose.ui.text.TextStyle(
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 18.sp,
                fontFamily = androidx.compose.ui.text.font.FontFamily.Default,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            ),
            singleLine = false,
            decorationBox = { innerTextField ->
                Box(
                    modifier = Modifier.wrapContentSize(),
                    contentAlignment = Alignment.Center
                ) {
                    if (text.isEmpty()) {
                        Text(
                            "Click to add watermark",
                            color = Color.White.copy(alpha = 0.5f),
                            fontSize = 18.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                    innerTextField()
                }
            },
            cursorBrush = androidx.compose.ui.graphics.SolidColor(Color.White)
        )
    }
}

/**
 * LSB Watermark Toolbar - Simplified toolbar matching text watermark UI style
 */
@Composable
private fun LSBWatermarkToolbar(
    watermarkMode: WatermarkMode,
    textWatermark: String,
    decodedText: String,
    isProcessing: Boolean,
    onModeChange: (WatermarkMode) -> Unit,
    onEncode: () -> Unit,
    onDecode: () -> Unit,
    onApply: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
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
            // Header - Centered circular buttons (matching text watermark)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Cancel button
                IconButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .size(36.dp)
                        .background(
                            Color.White.copy(alpha = 0.2f),
                            shape = androidx.compose.foundation.shape.CircleShape
                        )
                ) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Cancel",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(24.dp))

                // Apply button
                IconButton(
                    onClick = onApply,
                    modifier = Modifier
                        .size(36.dp)
                        .background(
                            Color.White.copy(alpha = 0.2f),
                            shape = androidx.compose.foundation.shape.CircleShape
                        )
                ) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = "Apply",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Mode selector tabs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = watermarkMode == WatermarkMode.EncodeText,
                    onClick = { onModeChange(WatermarkMode.EncodeText) },
                    label = { Text("Encode", fontSize = 13.sp) },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Color(0xFF4A4A4A),
                        selectedLabelColor = Color.White,
                        labelColor = Color.White
                    ),
                    modifier = Modifier.weight(1f)
                )

                FilterChip(
                    selected = watermarkMode == WatermarkMode.DecodeText,
                    onClick = { onModeChange(WatermarkMode.DecodeText) },
                    label = { Text("Decode", fontSize = 13.sp) },
                    leadingIcon = {
                        Icon(
                            Icons.Default.LockOpen,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Color(0xFF4A4A4A),
                        selectedLabelColor = Color.White,
                        labelColor = Color.White
                    ),
                    modifier = Modifier.weight(1f)
                )
            }

            // Mode-specific content
            when (watermarkMode) {
                WatermarkMode.EncodeText -> {

                    // Encode button
                    Button(
                        onClick = onEncode,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = textWatermark.isNotEmpty() && !isProcessing,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF4A4A4A)
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (isProcessing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text("Hide Text in Image")
                    }
                }

                WatermarkMode.DecodeText -> {
                    // Decode button
                    Button(
                        onClick = onDecode,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isProcessing,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF4A4A4A)
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (isProcessing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text("Extract Hidden Text")
                    }

                    // Show decoded text
                    if (decodedText.isNotEmpty()) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = Color(0xFF1A1A1A)
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    "Decoded Text:",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.7f)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    decodedText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }

            // Info text
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.Info,
                    contentDescription = null,
                    tint = Color(0xFFFF9800),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    "Export as PNG to preserve LSB watermark",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 11.sp
                )
            }
        }
    }
}
