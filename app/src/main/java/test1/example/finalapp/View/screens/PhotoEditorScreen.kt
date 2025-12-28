package test1.example.finalapp.View.screens

import android.Manifest
import android.graphics.Bitmap
import android.graphics.RectF
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import coil.compose.AsyncImagePainter
import coil.compose.AsyncImage
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import kotlinx.coroutines.launch
import test1.example.finalapp.PhotoEditorViewModel
import test1.example.finalapp.ImageFormat
import test1.example.finalapp.View.components.SidePanel
import test1.example.finalapp.View.components.PhotoEditorTopBar
import test1.example.finalapp.View.components.GenerativeFillDialog
import test1.example.finalapp.data.model.RetouchResult
import test1.example.finalapp.View.components.CropBoundingBox
import test1.example.finalapp.View.components.AspectRatioToolbar
import test1.example.finalapp.View.components.AspectRatioOption
import test1.example.finalapp.View.components.CornerCropOverlay
import test1.example.finalapp.View.components.CornerCropToolbar
import test1.example.finalapp.View.components.CornerPoints
import test1.example.finalapp.View.components.PerspectiveTransform
import test1.example.finalapp.View.components.CropEngine
import test1.example.finalapp.View.components.RotationEngine
import test1.example.finalapp.View.components.WatermarkToolbar
import test1.example.finalapp.View.components.WatermarkPreviewOverlay
import test1.example.finalapp.View.components.WatermarkTypeSelector
import test1.example.finalapp.View.components.LSBWatermarkScreen
import test1.example.finalapp.View.components.TextEditingScreen
import test1.example.finalapp.View.components.TextStickerOverlay
import test1.example.finalapp.View.components.TextSticker
import test1.example.finalapp.View.components.BackgroundRemovalScreen
import test1.example.finalapp.View.components.ManualMaskPainter
import test1.example.finalapp.View.components.MoveObjectPlacementScreen
import test1.example.finalapp.ui.adjust.AdjustScreen
import test1.example.finalapp.audio.OfflineSpeechManager
import test1.example.finalapp.utils.ImageUtils
import test1.example.finalapp.utils.FontManager
import android.graphics.Canvas
import android.graphics.Paint as AndroidPaint

// Little badge in the corner that shows which feature is active
@Composable
fun AiFeatureIndicator(viewModel: PhotoEditorViewModel) {
    val currentFeature = remember(
        viewModel.isInpaintingMode,
        viewModel.isBgRemovalMode,
        viewModel.isMoveObjectMode,
        viewModel.isRetouchingInProgress,
        viewModel.isAdjustMode,
        viewModel.isRotationMode,
        viewModel.isWatermarkMode,
        viewModel.isLSBWatermarkMode,
        viewModel.isTextEditingMode,
        viewModel.isSelectiveAdjustMode,
        viewModel.isManualMaskPaintMode,
        viewModel.isBgRemovalManualPaintMode,
        viewModel.isMoveObjectManualPaintMode
    ) {
        when {
            viewModel.isRetouchingInProgress -> "AI Retouch"
            viewModel.isInpaintingMode -> "Object Removal"
            viewModel.isBgRemovalMode -> "Background Removal"
            viewModel.isMoveObjectMode -> "Move Object"
            viewModel.isSelectiveAdjustMode -> "Selective Adjust"
            viewModel.isManualMaskPaintMode -> "Manual Mask"
            viewModel.isBgRemovalManualPaintMode -> "Background Mask"
            viewModel.isMoveObjectManualPaintMode -> "Object Mask"
            viewModel.isAdjustMode -> "Adjust"
            viewModel.isRotationMode -> "Rotate"
            viewModel.isWatermarkMode -> "Watermark"
            viewModel.isLSBWatermarkMode -> "LSB Watermark"
            viewModel.isTextEditingMode -> "Text Editor"
            else -> null
        }
    }

    if (currentFeature != null) {
        Card(
            modifier = Modifier
                .padding(8.dp),
            colors = CardDefaults.cardColors(
                containerColor = Color.Black.copy(alpha = 0.75f)
            ),
            shape = RoundedCornerShape(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Icon based on feature
                Icon(
                    imageVector = when {
                        viewModel.isRetouchingInProgress -> Icons.Default.AutoAwesome
                        viewModel.isInpaintingMode -> Icons.Default.AutoFixHigh
                        viewModel.isBgRemovalMode || viewModel.isBgRemovalManualPaintMode -> Icons.Default.Layers
                        viewModel.isMoveObjectMode || viewModel.isMoveObjectManualPaintMode -> Icons.Default.OpenWith
                        viewModel.isSelectiveAdjustMode || viewModel.isManualMaskPaintMode -> Icons.Default.Edit
                        viewModel.isAdjustMode -> Icons.Default.Tune
                        viewModel.isRotationMode -> Icons.Default.RotateRight
                        viewModel.isWatermarkMode || viewModel.isLSBWatermarkMode -> Icons.Default.Copyright
                        viewModel.isTextEditingMode -> Icons.Default.TextFields
                        else -> Icons.Default.AutoAwesome
                    },
                    contentDescription = null,
                    tint = Color(0xFF4CAF50),
                    modifier = Modifier.size(16.dp)
                )

                Text(
                    text = currentFeature,
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalPermissionsApi::class)
@Composable
fun PhotoEditorScreen(
    viewModel: PhotoEditorViewModel
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    var showCornerCrop by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var savedCornerPoints by remember { mutableStateOf<CornerPoints?>(null) }
    var showAspectMode by remember { mutableStateOf(false) }
    var savedCropRect by remember { mutableStateOf<RectF?>(null) }
    var imageSize by remember { mutableStateOf(Size(800f, 600f)) }
    var imageBitmap by remember { mutableStateOf<Bitmap?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var showImageSourceDialog by remember { mutableStateOf(false) }

    // Add state for drag box
    var dragBoxStart by remember { mutableStateOf<androidx.compose.ui.geometry.Offset?>(null) }
    var dragBoxCurrent by remember { mutableStateOf<androidx.compose.ui.geometry.Offset?>(null) }

    // State for manual mask painting
    var isEraseMode by remember { mutableStateOf(false) }

    // State for AI Generative Fill Dialog
    var showAiDialog by remember { mutableStateOf(false) }

    // Image picker launcher
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { viewModel.setImage(it) }
    }

    // Reference image picker launcher
    val referenceImagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { viewModel.setReferenceImage(it) }
    }

    // Background image picker launcher (for background removal feature)
    // Launcher now loads preview instead of merging immediately
    val bgPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { viewModel.loadBackgroundForPreview(context, it) }
    }

    // Camera URI state for temporary file
    var tempCameraUri by remember { mutableStateOf<Uri?>(null) }

    // Camera launcher
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success: Boolean ->
        if (success && tempCameraUri != null) {
            viewModel.setImage(tempCameraUri!!)
            tempCameraUri = null
        }
    }

    // Camera permission state
    val cameraPermissionState = rememberPermissionState(Manifest.permission.CAMERA)

    // Microphone permission state
    val microphonePermissionState = rememberPermissionState(Manifest.permission.RECORD_AUDIO)

    // Offline speech recognition setup
    val offlineSpeechManager = remember {
        OfflineSpeechManager(
            context = context,
            listener = object : OfflineSpeechManager.Listener {
                override fun onPartialResult(text: String) {
                    // Only update if we're actually listening
                    if (viewModel.isListening) {
                        viewModel.onSpeechResult(text)
                    }
                }

                override fun onFinalResult(text: String) {
                    // Final result received (either from user stop or auto-stop)
                    if (viewModel.isListening) {
                        viewModel.onSpeechResult(text)
                        viewModel.stopListening() // Update UI state
                    }
                }

                override fun onError(error: String) {
                    viewModel.onSpeechError(error)
                    viewModel.stopListening()
                }

                override fun onReadyForSpeech() {
                    viewModel.startListening()
                }
            }
        )
    }

    // Initialize the speech model when screen loads
    LaunchedEffect(Unit) {
        offlineSpeechManager.initialize { success ->
            if (!success) {
                // Model initialization failed - handled by error callback
            }
        }
    }

    // Function to start speech recognition
    fun startSpeechRecognition() {
        if (microphonePermissionState.status.isGranted) {
            offlineSpeechManager.startListening()
        } else {
            microphonePermissionState.launchPermissionRequest()
        }
    }

    // Cleanup speech recognizer
    DisposableEffect(Unit) {
        onDispose {
            offlineSpeechManager.shutdown()
        }
    }

    // Function to create temporary file for camera
    fun createTempImageFile(): Uri {
        val tempFile = java.io.File.createTempFile(
            "camera_image_${System.currentTimeMillis()}",
            ".jpg",
            context.cacheDir
        )
        return androidx.core.content.FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            tempFile
        )
    }

    // Function to handle camera capture
    fun captureFromCamera() {
        if (cameraPermissionState.status.isGranted) {
            val uri = createTempImageFile()
            tempCameraUri = uri
            cameraLauncher.launch(uri)
        } else {
            cameraPermissionState.launchPermissionRequest()
        }
    }

    // Calculate actual image size when image URI changes
    LaunchedEffect(viewModel.currentImageUri) {
        viewModel.currentImageUri?.let { uri ->
            val bitmap = ImageUtils.uriToBitmap(context, uri)
            bitmap?.let {
                imageBitmap = it
                // Use screen-friendly dimensions that represent the display area
                val maxDisplaySize = 800f // Reasonable display size
                val aspectRatio = it.width.toFloat() / it.height.toFloat()

                if (aspectRatio > 1) {
                    // Landscape
                    imageSize = Size(maxDisplaySize, maxDisplaySize / aspectRatio)
                } else {
                    // Portrait or square
                    imageSize = Size(maxDisplaySize * aspectRatio, maxDisplaySize)
                }

                // Log for debugging
                println("Original bitmap: ${it.width}x${it.height}")
                println("Display size: ${imageSize.width}x${imageSize.height}")
            }
        }
    }

    // Export dialog composable with filename and format selection
    @Composable
    fun ExportDialog(
        onDismiss: () -> Unit,
        onExport: (String, String) -> Unit // Takes filename and format
    ) {
        var filename by remember { mutableStateOf("edited_${System.currentTimeMillis()}") }
        // Default to PNG if image has LSB watermark, otherwise JPG
        var selectedFormat by remember { mutableStateOf(if (viewModel.hasLSBWatermark) "PNG" else "JPG") }

        AlertDialog(
            onDismissRequest = onDismiss,
            title = {
                Text(
                    "Export Image",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column {
                    // LSB Watermark Warning
                    if (viewModel.hasLSBWatermark) {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = Color(0xFFFF9800).copy(alpha = 0.3f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Warning,
                                    contentDescription = "Warning",
                                    tint = Color(0xFFFF9800),
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "This image has LSB watermark. Use PNG format to preserve it!",
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }

                    // Filename input
                    Text(
                        "Filename:",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )

                    OutlinedTextField(
                        value = filename,
                        onValueChange = { filename = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color.Gray,
                            unfocusedBorderColor = Color.DarkGray,
                            cursorColor = Color.White
                        )
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Format selection
                    Text(
                        "Select format:",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )

                    listOf("JPG", "PNG", "WEBP").forEach { format ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clickable { selectedFormat = format },
                            colors = CardDefaults.cardColors(
                                containerColor = if (selectedFormat == format)
                                    Color.Gray
                                else
                                    Color(0xFF3A3A3A)
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(format, color = Color.White)
                                if (selectedFormat == format) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = "Selected",
                                        tint = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { onExport(filename, selectedFormat) }
                ) {
                    Text("Save", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = Color.Gray)
                }
            },
            containerColor = Color(0xFF2A2A2A)
        )
    }

    // Image Source Selection Dialog
    @Composable
    fun ImageSourceDialog(
        onDismiss: () -> Unit,
        onGallerySelected: () -> Unit,
        onCameraSelected: () -> Unit
    ) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = {
                Text(
                    "Select Image Source",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column {
                    // Gallery option
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clickable {
                                onGallerySelected()
                                onDismiss()
                            },
                        colors = CardDefaults.cardColors(
                            containerColor = Color(0xFF3A3A3A)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.PhotoLibrary,
                                contentDescription = "Gallery",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Text(
                                "Choose from Gallery",
                                color = Color.White,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Camera option
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clickable {
                                onCameraSelected()
                                onDismiss()
                            },
                        colors = CardDefaults.cardColors(
                            containerColor = Color(0xFF3A3A3A)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.PhotoCamera,
                                contentDescription = "Camera",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Text(
                                "Take Photo",
                                color = Color.White,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = Color.Gray)
                }
            },
            containerColor = Color(0xFF2A2A2A)
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            // Hide top bar when in adjust mode (AdjustScreen has its own TopAppBar)
            if (!viewModel.isAdjustMode) {
                PhotoEditorTopBar(
                    canUndo = viewModel.canUndo(),
                    canRedo = viewModel.canRedo(),
                    onUndo = { viewModel.undo() },
                    onRedo = { viewModel.redo() },
                    onExport = { showExportDialog = true },
                    onUploadFromGallery = {
                        imagePickerLauncher.launch("image/*")
                    },
                    onUploadFromCamera = {
                        if (cameraPermissionState.status.isGranted) {
                            // Create temporary file for camera
                            val photoFile = java.io.File(
                                context.cacheDir,
                                "temp_camera_${System.currentTimeMillis()}.jpg"
                            )
                            tempCameraUri = androidx.core.content.FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.fileprovider",
                                photoFile
                            )
                            cameraLauncher.launch(tempCameraUri!!)
                        } else {
                            cameraPermissionState.launchPermissionRequest()
                        }
                    }
                )
            }
        },
        containerColor = Color(0xFF121212)
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    // In adjust mode, don't apply top padding since there's no topBar
                    if (viewModel.isAdjustMode) {
                        PaddingValues(
                            start = paddingValues.calculateStartPadding(androidx.compose.ui.unit.LayoutDirection.Ltr),
                            end = paddingValues.calculateEndPadding(androidx.compose.ui.unit.LayoutDirection.Ltr),
                            bottom = paddingValues.calculateBottomPadding()
                        )
                    } else {
                        paddingValues
                    }
                )
        ) {
            if (showAspectMode && viewModel.currentImageUri != null) {
                // ASPECT RATIO CROP MODE
                var selectedAspectRatio by remember { mutableStateOf<AspectRatioOption>(AspectRatioOption.Square) }
                var actualDisplaySize by remember { mutableStateOf(imageSize) }
                var activeCropRect by remember(savedCropRect, selectedAspectRatio) {
                    mutableStateOf(
                        savedCropRect ?: CropEngine.createDefaultRect(imageSize, selectedAspectRatio)
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                ) {
                    // Image area with crop overlay (no toolbar)
                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        val density = androidx.compose.ui.platform.LocalDensity.current
                        val displayWidth = maxWidth
                        val displayHeight = maxHeight

                        // Calculate actual image display size based on ContentScale.Fit
                        val calculatedDisplaySize = imageBitmap?.let { bitmap ->
                            val bitmapAspect = bitmap.width.toFloat() / bitmap.height.toFloat()
                            val screenAspect = with(density) { displayWidth.toPx() / displayHeight.toPx() }

                            if (bitmapAspect > screenAspect) {
                                // Image is wider - constrained by width
                                val displayWidthPx = with(density) { displayWidth.toPx() }
                                val displayHeightPx = displayWidthPx / bitmapAspect
                                Size(displayWidthPx, displayHeightPx)
                            } else {
                                // Image is taller - constrained by height
                                val displayHeightPx = with(density) { displayHeight.toPx() }
                                val displayWidthPx = displayHeightPx * bitmapAspect
                                Size(displayWidthPx, displayHeightPx)
                            }
                        } ?: imageSize

                        // Update actualDisplaySize when calculated size changes
                        LaunchedEffect(calculatedDisplaySize) {
                            if (actualDisplaySize != calculatedDisplaySize) {
                                actualDisplaySize = calculatedDisplaySize
                                // Recalculate crop rect for new display size
                                activeCropRect = CropEngine.createDefaultRect(calculatedDisplaySize, selectedAspectRatio)
                            }
                        }

                        // Handle aspect ratio changes
                        LaunchedEffect(selectedAspectRatio) {
                            if (savedCropRect == null) {
                                activeCropRect = if (selectedAspectRatio.ratio != null) {
                                    CropEngine.recalcRectForAspectRatio(activeCropRect, selectedAspectRatio.ratio, actualDisplaySize)
                                } else {
                                    activeCropRect
                                }
                            }
                        }

                        // Center the crop overlay on the actual image
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            // Show the image
                            Image(
                                painter = rememberAsyncImagePainter(viewModel.currentImageUri),
                                contentDescription = "Image to crop",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Fit
                            )

                            // Crop overlay positioned over actual image (NO toolbar inside)
                            Box(
                                modifier = Modifier
                                    .width(with(density) { calculatedDisplaySize.width.toDp() })
                                    .height(with(density) { calculatedDisplaySize.height.toDp() })
                            ) {
                                CropBoundingBox(
                                    activeCropRect = activeCropRect,
                                    onCropRectChange = { newRect ->
                                        activeCropRect = newRect
                                    },
                                    selectedAspectRatio = selectedAspectRatio,
                                    imageSize = calculatedDisplaySize,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }

                    // Toolbar at the bottom of the screen (OUTSIDE image area)
                    AspectRatioToolbar(
                        selectedRatio = selectedAspectRatio,
                        onRatioSelect = { ratio ->
                            selectedAspectRatio = ratio
                            activeCropRect = if (ratio.ratio != null) {
                                CropEngine.recalcRectForAspectRatio(activeCropRect, ratio.ratio, actualDisplaySize)
                            } else {
                                activeCropRect
                            }
                        },
                        onApply = {
                            imageBitmap?.let { bitmap ->
                                val croppedBitmap = CropEngine.cropBitmap(bitmap, activeCropRect, actualDisplaySize)
                                croppedBitmap?.let { cropped ->
                                    try {
                                        val croppedUri = viewModel.applyCrop(context, cropped)
                                        if (croppedUri != null) {
                                            imageBitmap = cropped
                                            savedCropRect = null
                                            showAspectMode = false
                                            viewModel.toggleSidePanel()
                                        } else {
                                            println("Error: Failed to apply crop")
                                            showAspectMode = false
                                            viewModel.toggleSidePanel()
                                        }
                                    } catch (e: Exception) {
                                        e.printStackTrace()
                                        println("Error applying crop: ${e.message}")
                                        showAspectMode = false
                                        viewModel.toggleSidePanel()
                                    }
                                }
                            }
                        },
                        onCancel = {
                            showAspectMode = false
                            viewModel.toggleSidePanel()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else if (showCornerCrop && viewModel.currentImageUri != null) {
                // CORNER CROP MODE (PERSPECTIVE TRANSFORM)
                var actualDisplaySize by remember { mutableStateOf(imageSize) }
                var cornerPoints by remember(savedCornerPoints) {
                    mutableStateOf(
                        savedCornerPoints ?: CornerPoints.createDefault(imageSize)
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                ) {
                    // Image area with corner crop overlay (no toolbar)
                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        val density = androidx.compose.ui.platform.LocalDensity.current
                        val displayWidth = maxWidth
                        val displayHeight = maxHeight

                        // Calculate actual image display size based on ContentScale.Fit
                        val calculatedDisplaySize = imageBitmap?.let { bitmap ->
                            val bitmapAspect = bitmap.width.toFloat() / bitmap.height.toFloat()
                            val screenAspect = with(density) { displayWidth.toPx() / displayHeight.toPx() }

                            if (bitmapAspect > screenAspect) {
                                // Image is wider - constrained by width
                                val displayWidthPx = with(density) { displayWidth.toPx() }
                                val displayHeightPx = displayWidthPx / bitmapAspect
                                Size(displayWidthPx, displayHeightPx)
                            } else {
                                // Image is taller - constrained by height
                                val displayHeightPx = with(density) { displayHeight.toPx() }
                                val displayWidthPx = displayHeightPx * bitmapAspect
                                Size(displayWidthPx, displayHeightPx)
                            }
                        } ?: imageSize

                        // Update actualDisplaySize when calculated size changes
                        LaunchedEffect(calculatedDisplaySize) {
                            if (actualDisplaySize != calculatedDisplaySize) {
                                actualDisplaySize = calculatedDisplaySize
                                // Recalculate corner points for new display size
                                cornerPoints = CornerPoints.createDefault(calculatedDisplaySize)
                            }
                        }

                        // Center the corner crop overlay on the actual image
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            // Show the image
                            Image(
                                painter = rememberAsyncImagePainter(viewModel.currentImageUri),
                                contentDescription = "Image to corner crop",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Fit
                            )

                            // Corner crop overlay positioned over actual image (NO toolbar inside)
                            Box(
                                modifier = Modifier
                                    .width(with(density) { calculatedDisplaySize.width.toDp() })
                                    .height(with(density) { calculatedDisplaySize.height.toDp() })
                            ) {
                                CornerCropOverlay(
                                    cornerPoints = cornerPoints,
                                    imageSize = calculatedDisplaySize,
                                    onCornersChange = { newCorners ->
                                        cornerPoints = newCorners
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }

                    // Toolbar at the bottom of the screen (OUTSIDE image area)
                    CornerCropToolbar(
                        onCancel = {
                            showCornerCrop = false
                            viewModel.toggleSidePanel()
                        },
                        onReset = {
                            cornerPoints = CornerPoints.createDefault(actualDisplaySize)
                        },
                        onApply = {
                            imageBitmap?.let { bmp ->
                                val croppedBitmap = PerspectiveTransform.warpPerspective(
                                    bitmap = bmp,
                                    corners = cornerPoints,
                                    displaySize = actualDisplaySize,
                                    bitmapSize = Size(bmp.width.toFloat(), bmp.height.toFloat())
                                )

                                croppedBitmap?.let { cropped ->
                                    try {
                                        val croppedUri = viewModel.applyCrop(context, cropped)
                                        if (croppedUri != null) {
                                            imageBitmap = cropped
                                            savedCornerPoints = null
                                            showCornerCrop = false
                                            viewModel.toggleSidePanel()
                                        } else {
                                            println("Error: Failed to apply corner crop")
                                            showCornerCrop = false
                                            viewModel.toggleSidePanel()
                                        }
                                    } catch (e: Exception) {
                                        e.printStackTrace()
                                        println("Error applying corner crop: ${e.message}")
                                        showCornerCrop = false
                                        viewModel.toggleSidePanel()
                                    }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                // NORMAL EDITING VIEW
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Image display area with dynamic bottom padding to keep it above toolbar
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(
                                bottom = when {
                                    viewModel.isInpaintingMode -> 200.dp // Inpainting toolbar is tall
                                    viewModel.isBgRemovalMode -> 200.dp // BG removal toolbar is tall
                                    viewModel.isMoveObjectMode -> 160.dp // Move object toolbar
                                    else -> 0.dp
                                }
                            )
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF1E1E1E))
                            .border(
                                2.dp,
                                if (viewModel.isObjectSelectionMode) Color(0xFF4CAF50) else Color(0xFF3A3A3A),
                                RoundedCornerShape(12.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (viewModel.currentImageUri != null) {
                            // Main image with click detection
                            var containerSize by remember { mutableStateOf(IntSize(0, 0)) }
                            var actualImageBounds by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }

                            // Get the image bitmap to calculate actual display bounds
                            val imagePainter = rememberAsyncImagePainter(viewModel.currentImageUri)
                            val displayImageBitmap = (imagePainter.state as? AsyncImagePainter.State.Success)?.result?.drawable?.toBitmap()?.asImageBitmap()

                            // Calculate actual image display bounds based on ContentScale.Fit
                            LaunchedEffect(displayImageBitmap, containerSize) {
                                if (displayImageBitmap != null && containerSize.width > 0 && containerSize.height > 0) {
                                    val imageAspect = displayImageBitmap.width.toFloat() / displayImageBitmap.height.toFloat()
                                    val containerAspect = containerSize.width.toFloat() / containerSize.height.toFloat()

                                    val (displayWidth, displayHeight) = if (imageAspect > containerAspect) {
                                        // Image is wider - constrained by width
                                        val width = containerSize.width.toFloat()
                                        val height = width / imageAspect
                                        Pair(width, height)
                                    } else {
                                        // Image is taller - constrained by height
                                        val height = containerSize.height.toFloat()
                                        val width = height * imageAspect
                                        Pair(width, height)
                                    }

                                    // Center the image within the container
                                    val offsetX = (containerSize.width - displayWidth) / 2f
                                    val offsetY = (containerSize.height - displayHeight) / 2f

                                    actualImageBounds = androidx.compose.ui.geometry.Rect(
                                        offsetX,
                                        offsetY,
                                        offsetX + displayWidth,
                                        offsetY + displayHeight
                                    )
                                }
                            }

                            // Only show the Image component if NOT in any manual paint mode
                            // (ManualMaskPainter will render both image and mask)
                            if (!viewModel.isManualMaskPaintMode &&
                                !viewModel.isMoveObjectManualPaintMode &&
                                !viewModel.isBgRemovalManualPaintMode) {
                                Image(
                                    painter = imagePainter,
                                    contentDescription = "Selected Image",
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .pointerInput(viewModel.retouchMode, viewModel.isInstructionExpanded) {
                                            // Always check for clicks to close AI Retouch/Reference sections
                                            detectTapGestures { offset ->
                                                if ((viewModel.retouchMode.isNotEmpty() || viewModel.isInstructionExpanded) &&
                                                    !viewModel.isInpaintingMode &&
                                                    !viewModel.isBgRemovalMode &&
                                                    !viewModel.isMoveObjectMode &&
                                                    !viewModel.isObjectSelectionMode) {
                                                    viewModel.closeRetouchSections()
                                                }
                                            }
                                        }
                                        .then(
                                        // CUSTOM INPUT HANDLER
                                        if (viewModel.isInpaintingMode && !viewModel.isProcessingImage) {
                                            if (viewModel.inpaintingSelectionMode == PhotoEditorViewModel.InpaintingSelectionMode.POINT) {
                                                // POINT MODE (Tap)
                                                Modifier.pointerInput(Unit) {
                                                    detectTapGestures { offset ->
                                                        if (actualImageBounds.contains(offset)) {
                                                            val relX = offset.x - actualImageBounds.left
                                                            val relY = offset.y - actualImageBounds.top
                                                            viewModel.onImageClick(relX, relY, actualImageBounds.width, actualImageBounds.height, context)
                                                        }
                                                    }
                                                }
                                            } else {
                                                // BOX MODE (Drag)
                                                Modifier.pointerInput(Unit) {
                                                    detectDragGestures(
                                                        onDragStart = { offset ->
                                                            if (actualImageBounds.contains(offset)) {
                                                                dragBoxStart = offset
                                                                dragBoxCurrent = offset
                                                            }
                                                        },
                                                        onDrag = { change, _ ->
                                                            dragBoxCurrent = change.position
                                                        },
                                                        onDragEnd = {
                                                            if (dragBoxStart != null && dragBoxCurrent != null) {
                                                                // Create Rect relative to image
                                                                val start = dragBoxStart!!
                                                                val end = dragBoxCurrent!!

                                                                // Clamp to image bounds
                                                                val left = minOf(start.x, end.x).coerceIn(actualImageBounds.left, actualImageBounds.right)
                                                                val top = minOf(start.y, end.y).coerceIn(actualImageBounds.top, actualImageBounds.bottom)
                                                                val right = maxOf(start.x, end.x).coerceIn(actualImageBounds.left, actualImageBounds.right)
                                                                val bottom = maxOf(start.y, end.y).coerceIn(actualImageBounds.top, actualImageBounds.bottom)

                                                                if (right > left && bottom > top) {
                                                                    val relRect = RectF(
                                                                        left - actualImageBounds.left,
                                                                        top - actualImageBounds.top,
                                                                        right - actualImageBounds.left,
                                                                        bottom - actualImageBounds.top
                                                                    )
                                                                    viewModel.onImageBox(relRect, actualImageBounds.width, actualImageBounds.height)
                                                                }
                                                            }
                                                            dragBoxStart = null
                                                            dragBoxCurrent = null
                                                        }
                                                    )
                                                }
                                            }
                                        } else if (viewModel.isBgRemovalMode && !viewModel.isProcessingImage) {
                                            // BACKGROUND REMOVAL MODE (matching inpainting exactly)
                                            if (viewModel.bgRemovalSelectionMode == PhotoEditorViewModel.BgRemovalSelectionMode.POINT) {
                                                // POINT MODE (Tap)
                                                Modifier.pointerInput(Unit) {
                                                    detectTapGestures { offset ->
                                                        if (actualImageBounds.contains(offset)) {
                                                            val relX = offset.x - actualImageBounds.left
                                                            val relY = offset.y - actualImageBounds.top
                                                            viewModel.onBgRemovalImageClick(relX, relY, actualImageBounds.width, actualImageBounds.height)
                                                        }
                                                    }
                                                }
                                            } else if (viewModel.bgRemovalSelectionMode == PhotoEditorViewModel.BgRemovalSelectionMode.BOX) {
                                                // BOX MODE (Drag)
                                                Modifier.pointerInput(Unit) {
                                                    detectDragGestures(
                                                        onDragStart = { offset ->
                                                            if (actualImageBounds.contains(offset)) {
                                                                dragBoxStart = offset
                                                                dragBoxCurrent = offset
                                                            }
                                                        },
                                                        onDrag = { change, _ ->
                                                            dragBoxCurrent = change.position
                                                        },
                                                        onDragEnd = {
                                                            if (dragBoxStart != null && dragBoxCurrent != null) {
                                                                // Create Rect relative to image
                                                                val start = dragBoxStart!!
                                                                val end = dragBoxCurrent!!

                                                                // Clamp to image bounds
                                                                val left = minOf(start.x, end.x).coerceIn(actualImageBounds.left, actualImageBounds.right)
                                                                val top = minOf(start.y, end.y).coerceIn(actualImageBounds.top, actualImageBounds.bottom)
                                                                val right = maxOf(start.x, end.x).coerceIn(actualImageBounds.left, actualImageBounds.right)
                                                                val bottom = maxOf(start.y, end.y).coerceIn(actualImageBounds.top, actualImageBounds.bottom)

                                                                if (right > left && bottom > top) {
                                                                    val relRect = RectF(
                                                                        left - actualImageBounds.left,
                                                                        top - actualImageBounds.top,
                                                                        right - actualImageBounds.left,
                                                                        bottom - actualImageBounds.top
                                                                    )
                                                                    viewModel.onBgRemovalImageBox(relRect, actualImageBounds.width, actualImageBounds.height)
                                                                }
                                                            }
                                                            dragBoxStart = null
                                                            dragBoxCurrent = null
                                                        }
                                                    )
                                                }
                                            } else {
                                                Modifier
                                            }
                                        } else if (viewModel.isMoveObjectMode && !viewModel.isProcessingImage) {
                                            // MOVE OBJECT MODE (matching background removal exactly)
                                            android.util.Log.d("MoveObject", "Setting up input handlers. Mode: ${viewModel.moveObjectSelectionMode}")
                                            if (viewModel.moveObjectSelectionMode == PhotoEditorViewModel.MoveObjectSelectionMode.POINT) {
                                                // POINT MODE (Tap)
                                                Modifier.pointerInput(Unit) {
                                                    detectTapGestures { offset ->
                                                        android.util.Log.d("MoveObject", "Tap detected at: $offset")
                                                        if (actualImageBounds.contains(offset)) {
                                                            val relX = offset.x - actualImageBounds.left
                                                            val relY = offset.y - actualImageBounds.top
                                                            android.util.Log.d("MoveObject", "Calling onMoveObjectImageClick: ($relX, $relY)")
                                                            viewModel.onMoveObjectImageClick(relX, relY, actualImageBounds.width, actualImageBounds.height)
                                                        } else {
                                                            android.util.Log.d("MoveObject", "Tap outside image bounds")
                                                        }
                                                    }
                                                }
                                            } else if (viewModel.moveObjectSelectionMode == PhotoEditorViewModel.MoveObjectSelectionMode.BOX) {
                                                // BOX MODE (Drag)
                                                Modifier.pointerInput(Unit) {
                                                    detectDragGestures(
                                                        onDragStart = { offset ->
                                                            if (actualImageBounds.contains(offset)) {
                                                                dragBoxStart = offset
                                                                dragBoxCurrent = offset
                                                            }
                                                        },
                                                        onDrag = { change, _ ->
                                                            dragBoxCurrent = change.position
                                                        },
                                                        onDragEnd = {
                                                            if (dragBoxStart != null && dragBoxCurrent != null) {
                                                                // Create Rect relative to image
                                                                val start = dragBoxStart!!
                                                                val end = dragBoxCurrent!!

                                                                // Clamp to image bounds
                                                                val left = minOf(start.x, end.x).coerceIn(actualImageBounds.left, actualImageBounds.right)
                                                                val top = minOf(start.y, end.y).coerceIn(actualImageBounds.top, actualImageBounds.bottom)
                                                                val right = maxOf(start.x, end.x).coerceIn(actualImageBounds.left, actualImageBounds.right)
                                                                val bottom = maxOf(start.y, end.y).coerceIn(actualImageBounds.top, actualImageBounds.bottom)

                                                                if (right > left && bottom > top) {
                                                                    val relRect = RectF(
                                                                        left - actualImageBounds.left,
                                                                        top - actualImageBounds.top,
                                                                        right - actualImageBounds.left,
                                                                        bottom - actualImageBounds.top
                                                                    )
                                                                    viewModel.onMoveObjectImageBox(relRect, actualImageBounds.width, actualImageBounds.height)
                                                                }
                                                            }
                                                            dragBoxStart = null
                                                            dragBoxCurrent = null
                                                        }
                                                    )
                                                }
                                            } else {
                                                Modifier
                                            }
                                        } else if (viewModel.isObjectSelectionMode && !viewModel.isProcessingImage) {
                                            Modifier.pointerInput(Unit) {
                                                detectTapGestures { offset ->
                                                    // Only process clicks that are within the actual image bounds
                                                    if (actualImageBounds != androidx.compose.ui.geometry.Rect.Zero &&
                                                        actualImageBounds.contains(offset)) {

                                                        // Convert click coordinates from container space to image space
                                                        val relativeX = offset.x - actualImageBounds.left
                                                        val relativeY = offset.y - actualImageBounds.top

                                                        android.util.Log.d("PhotoEditor", "Container size: ${containerSize.width}x${containerSize.height}")
                                                        android.util.Log.d("PhotoEditor", "Image bounds: ${actualImageBounds}")
                                                        android.util.Log.d("PhotoEditor", "Raw click: (${"%.1f".format(offset.x)}, ${"%.1f".format(offset.y)})")
                                                        android.util.Log.d("PhotoEditor", "Relative click: (${"%.1f".format(relativeX)}, ${"%.1f".format(relativeY)}) in ${"%.1f".format(actualImageBounds.width)}x${"%.1f".format(actualImageBounds.height)}")

                                                        // Check if in Background Removal Point Mode
                                                        if (viewModel.isBgRemovalMode &&
                                                            viewModel.bgRemovalSelectionMode == PhotoEditorViewModel.BgRemovalSelectionMode.POINT) {
                                                            // Call background removal click handler
                                                            viewModel.onBgRemovalImageClick(
                                                                clickX = relativeX,
                                                                clickY = relativeY,
                                                                displayWidth = actualImageBounds.width,
                                                                displayHeight = actualImageBounds.height
                                                            )
                                                        } else if (viewModel.isMoveObjectMode &&
                                                            viewModel.moveObjectSelectionMode == PhotoEditorViewModel.MoveObjectSelectionMode.POINT) {
                                                            // Call move object click handler
                                                            viewModel.onMoveObjectImageClick(
                                                                clickX = relativeX,
                                                                clickY = relativeY,
                                                                displayWidth = actualImageBounds.width,
                                                                displayHeight = actualImageBounds.height
                                                            )
                                                        } else {
                                                            // Regular object selection (inpainting)
                                                            viewModel.onImageClick(
                                                                relativeX,
                                                                relativeY,
                                                                actualImageBounds.width,
                                                                actualImageBounds.height,
                                                                context
                                                            )
                                                        }
                                                    } else {
                                                        android.util.Log.d("PhotoEditor", "Click outside image bounds: (${"%.1f".format(offset.x)}, ${"%.1f".format(offset.y)}) bounds: ${actualImageBounds}")
                                                    }
                                                }
                                            }
                                        } else {
                                            // Default state - add click handler to close AI Retouch/reference sections
                                            Modifier.pointerInput(Unit) {
                                                detectTapGestures {
                                                    // Close AI Retouch/reference sections when clicking image
                                                    if (viewModel.retouchMode.isNotEmpty() || viewModel.isInstructionExpanded) {
                                                        viewModel.closeRetouchSections()
                                                    }
                                                }
                                            }
                                        }
                                    )
                                    .onGloballyPositioned { coordinates ->
                                        containerSize = coordinates.size
                                    },
                                contentScale = ContentScale.Fit
                                )
                            }

                            // Get the Android Bitmap from the painter for ManualMaskPainter
                            // This is the most efficient way as it's already an Android Bitmap
                            val androidBitmap = remember(imagePainter.state) {
                                (imagePainter.state as? AsyncImagePainter.State.Success)?.result?.drawable?.toBitmap()
                            }

                            // Draw Drag Box Overlay
                            if (dragBoxStart != null && dragBoxCurrent != null) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val start = dragBoxStart!!
                                    val end = dragBoxCurrent!!
                                    drawRect(
                                        color = Color.Green,
                                        topLeft = androidx.compose.ui.geometry.Offset(minOf(start.x, end.x), minOf(start.y, end.y)),
                                        size = Size(kotlin.math.abs(end.x - start.x), kotlin.math.abs(end.y - start.y)),
                                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 4f)
                                    )
                                }
                            }

                            // Display segmentation mask overlay (for inpainting and move object)
                            // If in manual paint mode, show the manual mask painter instead
                            if (viewModel.isManualMaskPaintMode && viewModel.manualPaintedMask != null) {
                                ManualMaskPainter(
                                    imageBitmap = androidBitmap,
                                    initialMask = viewModel.manualPaintedMask!!,
                                    brushSize = viewModel.paintBrushSize,
                                    isEraseMode = isEraseMode,
                                    imageBounds = actualImageBounds,
                                    originalWidth = viewModel.originalImageWidth,
                                    originalHeight = viewModel.originalImageHeight,
                                    onMaskUpdated = { updatedMask ->
                                        viewModel.applyManualMask(updatedMask)
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else if (viewModel.isMoveObjectManualPaintMode && viewModel.moveObjectManualPaintedMask != null) {
                                // Move Object manual mask painting
                                ManualMaskPainter(
                                    imageBitmap = androidBitmap,
                                    initialMask = viewModel.moveObjectManualPaintedMask!!,
                                    brushSize = viewModel.paintBrushSize,
                                    isEraseMode = isEraseMode,
                                    imageBounds = actualImageBounds,
                                    originalWidth = viewModel.originalImageWidth,
                                    originalHeight = viewModel.originalImageHeight,
                                    onMaskUpdated = { updatedMask ->
                                        viewModel.applyMoveObjectManualMask(updatedMask)
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                // Show regular mask overlay when not in paint mode
                                viewModel.segmentedMaskBitmap?.let { maskBitmap ->
                                    Image(
                                        bitmap = maskBitmap.asImageBitmap(),
                                        contentDescription = "Segmentation Mask",
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .alpha(0.5f),
                                        contentScale = ContentScale.Fit
                                    )
                                }
                            }

                            // Display background removal mask overlay (matching inpainting)
                            // If in manual paint mode, show the manual mask painter instead
                            if (viewModel.isBgRemovalManualPaintMode && viewModel.bgRemovalManualPaintedMask != null) {
                                ManualMaskPainter(
                                    imageBitmap = androidBitmap,
                                    initialMask = viewModel.bgRemovalManualPaintedMask!!,
                                    brushSize = viewModel.paintBrushSize,
                                    isEraseMode = isEraseMode,
                                    imageBounds = actualImageBounds,
                                    originalWidth = viewModel.originalImageWidth,
                                    originalHeight = viewModel.originalImageHeight,
                                    onMaskUpdated = { updatedMask ->
                                        viewModel.applyBgRemovalManualMask(updatedMask)
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                // Show regular mask overlay when not in paint mode
                                viewModel.bgRemovalMaskBitmap?.let { maskBitmap ->
                                    Image(
                                        bitmap = maskBitmap.asImageBitmap(),
                                        contentDescription = "Background Removal Mask",
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .alpha(0.5f), // Same as inpainting
                                        contentScale = ContentScale.Fit
                                    )
                                }
                            }

                            // Display text stickers as overlay (not embedded in image)
                            // Hide when in object selection mode to allow EdgeSAM segmentation to work
                            if (viewModel.textStickers.isNotEmpty() &&
                                !viewModel.isTextEditingMode &&
                                !viewModel.isObjectSelectionMode) {
                                TextStickerOverlay(
                                    textStickers = viewModel.textStickers,
                                    imageBitmap = imageBitmap,  // Use the outer imageBitmap (Android Bitmap)
                                    imageDisplayBounds = actualImageBounds,
                                    canvasViewWidth = viewModel.textCanvasViewWidth,
                                    canvasViewHeight = viewModel.textCanvasViewHeight,
                                    onLongPress = { sticker ->
                                        // Open text editing mode with the selected sticker
                                        viewModel.startTextEditingMode(sticker)
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            // Display dimmer overlay and watermark preview when in watermark mode
                            if (viewModel.isWatermarkMode) {
                                // Dimmer overlay
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.5f))
                                )

                                // Watermark preview on top of dimmer
                                WatermarkPreviewOverlay(
                                    text = viewModel.watermarkText,
                                    opacity = viewModel.watermarkOpacity,
                                    fontSize = viewModel.watermarkFontSize,
                                    fontFamily = viewModel.selectedFont,
                                    onTextChange = { text -> viewModel.updateWatermarkText(text) },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            // AI Feature Indicator in top right corner
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                            ) {
                                AiFeatureIndicator(viewModel = viewModel)
                            }

                            // Status message overlay
                            if (viewModel.statusMessage.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .padding(16.dp)
                                ) {
                                    Card(
                                        colors = CardDefaults.cardColors(
                                            containerColor = Color(0xFF2A2A2A).copy(alpha = 0.9f)
                                        ),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (viewModel.isProcessingImage) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(20.dp),
                                                    strokeWidth = 2.dp,
                                                    color = Color(0xFF4CAF50)
                                                )
                                                Spacer(modifier = Modifier.width(12.dp))
                                            }
                                            Text(
                                                text = viewModel.statusMessage,
                                                color = Color.White,
                                                fontSize = 14.sp
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    Icons.Default.PhotoCamera,
                                    contentDescription = "Upload Image",
                                    tint = Color.Gray,
                                    modifier = Modifier
                                        .size(80.dp)
                                        .clickable { showImageSourceDialog = true }
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    "Click to upload an image",
                                    color = Color.Gray,
                                    fontSize = 16.sp
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Button(
                                    onClick = { showImageSourceDialog = true },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFFDBDBDB)
                                    )
                                ) {
                                    Icon(
                                        Icons.Default.Upload,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = Color.Black,
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Upload Image", color = Color.Black)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Object Selection Button

                    Spacer(modifier = Modifier.height(16.dp))

                    // Hide text bar and mode toggle when inpainting, background removal, or object selection is active
                    if (!viewModel.isInpaintingMode && !viewModel.isBgRemovalMode && !viewModel.isObjectSelectionMode && !viewModel.isMoveObjectMode) {
                        // State for info dialogs
                        var showAIRetouchInfoDialog by remember { mutableStateOf(false) }
                        var showReferenceInfoDialog by remember { mutableStateOf(false) }

                        // Mode toggle for Retouch API
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // AI Retouch mode button with info icon
                            Button(
                                onClick = {
                                    if (viewModel.retouchMode == "instruction") {
                                        // If already in AI Retouch mode, toggle expansion
                                        viewModel.toggleInstructionExpansion()
                                    } else {
                                        // If switching from reference mode, set to AI Retouch and expand
                                        viewModel.setRetouchMode("instruction")
                                        if (!viewModel.isInstructionExpanded) {
                                            viewModel.toggleInstructionExpansion()
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (viewModel.retouchMode == "instruction" && viewModel.isInstructionExpanded)
                                        Color(0xFF4A4A4A) else Color(0xFF2A2A2A)
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "AI Retouch",
                                        color = Color.White,
                                        fontSize = 12.sp
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Icon(
                                        Icons.Default.Info,
                                        contentDescription = "AI Retouch Info",
                                        tint = Color.White.copy(alpha = 0.6f),
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clickable(
                                                onClick = { showAIRetouchInfoDialog = true },
                                                indication = null,
                                                interactionSource = remember { MutableInteractionSource() }
                                            )
                                    )
                                }
                            }

                            // Reference mode button with info icon
                            Button(
                                onClick = { viewModel.setRetouchMode("reference") },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (viewModel.retouchMode == "reference")
                                        Color(0xFF4A4A4A) else Color(0xFF2A2A2A)
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "Reference",
                                        color = Color.White,
                                        fontSize = 12.sp
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Icon(
                                        Icons.Default.Info,
                                        contentDescription = "Reference Info",
                                        tint = Color.White.copy(alpha = 0.6f),
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clickable(
                                                onClick = { showReferenceInfoDialog = true },
                                                indication = null,
                                                interactionSource = remember { MutableInteractionSource() }
                                            )
                                    )
                                }
                            }
                        }

                        // AI Retouch Info Dialog
                        if (showAIRetouchInfoDialog) {
                            AlertDialog(
                                onDismissRequest = { showAIRetouchInfoDialog = false },
                                title = {
                                    Text(
                                        "AI Retouch",
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                text = {
                                    Text(
                                        "Use natural language to describe edits you want. Simply type or speak what changes you'd like to make to your image, and AI will process your request.\n\n" +
                                        "Examples:\n" +
                                        "• \"Make the image cinematic!\"\n" +
                                        "• \"Brighten the image\"\n" +
                                        "• \"Increase contrast\"",
                                        fontSize = 14.sp,
                                        lineHeight = 20.sp
                                    )
                                },
                                confirmButton = {
                                    TextButton(onClick = { showAIRetouchInfoDialog = false }) {
                                        Text("Got it", color = Color.White)
                                    }
                                },
                                containerColor = Color(0xFF2A2A2A),
                                titleContentColor = Color.White,
                                textContentColor = Color.White
                            )
                        }

                        // Reference Info Dialog
                        if (showReferenceInfoDialog) {
                            AlertDialog(
                                onDismissRequest = { showReferenceInfoDialog = false },
                                title = {
                                    Text(
                                        "Reference Mode",
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                text = {
                                    Text(
                                        "Upload a reference image to match its style, tone, or color grading. The AI will analyze the reference and apply similar characteristics to your current image.\n\n" +
                                        "Best for:\n" +
                                        "• Color matching\n" +
                                        "• Style transfer\n" +
                                        "• Mood replication",
                                        fontSize = 14.sp,
                                        lineHeight = 20.sp
                                    )
                                },
                                confirmButton = {
                                    TextButton(onClick = { showReferenceInfoDialog = false }) {
                                        Text("Got it", color = Color.White)
                                    }
                                },
                                containerColor = Color(0xFF2A2A2A),
                                titleContentColor = Color.White,
                                textContentColor = Color.White
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Show content only when AI Retouch is expanded or reference is selected
                        if ((viewModel.retouchMode == "instruction" && viewModel.isInstructionExpanded) ||
                            viewModel.retouchMode == "reference") {

                            // Chat messages area
                            if (viewModel.chatMessages.isNotEmpty()) {
                                androidx.compose.foundation.lazy.LazyColumn(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 200.dp)
                                        .background(
                                            Color(0xFF1E1E1E).copy(alpha = 0.4f),
                                            RoundedCornerShape(16.dp)
                                        )
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    reverseLayout = true // Show latest messages at bottom
                                ) {
                                    items(viewModel.chatMessages.reversed()) { message ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .widthIn(max = 280.dp)
                                                    .background(
                                                        if (message.isUser)
                                                            Color(0xFF4A90E2).copy(alpha = 0.7f)
                                                        else
                                                            Color(0xFF3A3A3A).copy(alpha = 0.7f),
                                                        RoundedCornerShape(12.dp)
                                                    )
                                                    .padding(12.dp)
                                            ) {
                                                Text(
                                                    text = message.text,
                                                    color = Color.White,
                                                    fontSize = 13.sp,
                                                    lineHeight = 18.sp
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                            }

                            // AI interaction text box - only show in AI Retouch mode
                            if (viewModel.retouchMode == "instruction") {
                                // State for prompt tips dialog
                                var showPromptTipsDialog by remember { mutableStateOf(false) }

                                // Tips section above prompt field
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "AI Prompt",
                                        color = Color.White.copy(alpha = 0.7f),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    IconButton(
                                        onClick = { showPromptTipsDialog = true },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Info,
                                            contentDescription = "Prompt Tips",
                                            tint = Color.White.copy(alpha = 0.6f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                // Prompt Tips Dialog
                                if (showPromptTipsDialog) {
                                    AlertDialog(
                                        onDismissRequest = { showPromptTipsDialog = false },
                                        title = {
                                            Text(
                                                "AI Prompt Tips",
                                                fontWeight = FontWeight.Bold
                                            )
                                        },
                                        text = {
                                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                                Text(
                                                    "Write clear, specific instructions for best results:",
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )

                                                Text(
                                                    "✓ Good Examples:",
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = Color(0xFF4CAF50)
                                                )
                                                Text(
                                                    "• \"Increase brightness by 20%\"\n" +
                                                    "• \"Make the sky more vibrant\"\n" +
                                                    "• \"Add warmth to the colors\"\n" +
                                                    "• \"Sharpen the details\"",
                                                    fontSize = 13.sp,
                                                    lineHeight = 18.sp
                                                )

                                                Text(
                                                    "✗ Less Effective:",
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = Color(0xFFFF5252)
                                                )
                                                Text(
                                                    "• \"Make it better\"\n" +
                                                    "• \"Fix this\"\n" +
                                                    "• \"Enhance\"",
                                                    fontSize = 13.sp,
                                                    lineHeight = 18.sp
                                                )

                                                Text(
                                                    "💡 Tip: You can also use voice input for hands-free editing!",
                                                    fontSize = 12.sp,
                                                    color = Color(0xFF64B5F6),
                                                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                                                )
                                            }
                                        },
                                        confirmButton = {
                                            TextButton(onClick = { showPromptTipsDialog = false }) {
                                                Text("Got it", color = Color.White)
                                            }
                                        },
                                        containerColor = Color(0xFF2A2A2A),
                                        titleContentColor = Color.White,
                                        textContentColor = Color.White
                                    )
                                }

                                OutlinedTextField(
                                    value = viewModel.aiPrompt,
                                    onValueChange = { newValue ->
                                        if (newValue.length <= 48) {
                                            viewModel.aiPrompt = newValue
                                        }
                                    },
                                    enabled = !viewModel.isRetouchingInProgress, // Disable during API request
                                    placeholder = {
                                        Text(
                                            if (viewModel.isListening) "Listening..."
                                            else if (viewModel.isRetouchingInProgress) "Processing..."
                                            else "Describe the retouch you want...",
                                            color = if (viewModel.isListening || viewModel.isRetouchingInProgress) Color.White else Color.Gray,
                                            maxLines = 1
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(60.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = Color(0xFFFFFFFF).copy(alpha = 0.6f),
                                        unfocusedBorderColor = Color(0xFF3A3A3A).copy(alpha = 0.4f),
                                        disabledBorderColor = Color(0xFF3A3A3A).copy(alpha = 0.3f),
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White,
                                        disabledTextColor = Color.White.copy(alpha = 0.5f),
                                        cursorColor = Color.White,
                                        focusedContainerColor = Color(0xFF1E1E1E).copy(alpha = 0.6f),
                                        unfocusedContainerColor = Color(0xFF1E1E1E).copy(alpha = 0.4f),
                                        disabledContainerColor = Color(0xFF1E1E1E).copy(alpha = 0.3f)
                                    ),
                                    shape = RoundedCornerShape(32.dp),
                                    singleLine = true,
                                    maxLines = 1,
                                    trailingIcon = {
                                        Row {
                                            // Mic button
                                            IconButton(
                                                onClick = {
                                                    if (viewModel.isListening) {
                                                        offlineSpeechManager.stopListening()
                                                        viewModel.stopListening()
                                                    } else {
                                                        startSpeechRecognition()
                                                    }
                                                },
                                                enabled = !viewModel.isRetouchingInProgress // Disable during API request
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Mic,
                                                    contentDescription = if (viewModel.isListening) "Stop listening" else "Start voice input",
                                                    tint = if (viewModel.isRetouchingInProgress) Color.Gray.copy(alpha = 0.3f) else Color.Gray
                                                )
                                            }

                                            // Send button
                                            IconButton(
                                                onClick = {
                                                    focusManager.clearFocus()
                                                    if (viewModel.aiPrompt.trim().isNotEmpty()) {
                                                        viewModel.initializeRetouchRepository(context)
                                                        viewModel.uploadWithInstruction(context)
                                                    }
                                                },
                                                enabled = !viewModel.isRetouchingInProgress
                                            ) {
                                                if (viewModel.isRetouchingInProgress) {
                                                    androidx.compose.material3.CircularProgressIndicator(
                                                        modifier = Modifier.size(20.dp),
                                                        color = Color.Gray,
                                                        strokeWidth = 2.dp
                                                    )
                                                } else {
                                                    Icon(
                                                        Icons.AutoMirrored.Filled.Send,
                                                        contentDescription = "Process Image",
                                                        tint = Color(0xFFDBDBDB)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                )
                            }

                            // Reference mode - show upload button and preview only
                            if (viewModel.retouchMode == "reference") {
                                // State for reference tips dialog
                                var showReferenceTipsDialog by remember { mutableStateOf(false) }

                                // Tips section above reference upload
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "Reference Image",
                                        color = Color.White.copy(alpha = 0.7f),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    IconButton(
                                        onClick = { showReferenceTipsDialog = true },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Info,
                                            contentDescription = "Reference Tips",
                                            tint = Color.White.copy(alpha = 0.6f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                // Reference Tips Dialog
                                if (showReferenceTipsDialog) {
                                    AlertDialog(
                                        onDismissRequest = { showReferenceTipsDialog = false },
                                        title = {
                                            Text(
                                                "Reference Image Tips",
                                                fontWeight = FontWeight.Bold
                                            )
                                        },
                                        text = {
                                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                                Text(
                                                    "Choose a reference image that demonstrates the style or look you want:",
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )

                                                Text(
                                                    "🎨 What to Use:",
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = Color(0xFF4CAF50)
                                                )
                                                Text(
                                                    "• Images with similar color tones\n" +
                                                    "• Photos with desired lighting mood\n" +
                                                    "• Examples of artistic styles\n" +
                                                    "• Images with target color grading",
                                                    fontSize = 13.sp,
                                                    lineHeight = 18.sp
                                                )

                                                Text(
                                                    "💡 Best Results:",
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = Color(0xFF64B5F6)
                                                )
                                                Text(
                                                    "• Use high-quality reference images\n" +
                                                    "• Choose images with similar subject matter\n" +
                                                    "• Match the reference image composition to your photo",
                                                    fontSize = 13.sp,
                                                    lineHeight = 18.sp
                                                )
                                            }
                                        },
                                        confirmButton = {
                                            TextButton(onClick = { showReferenceTipsDialog = false }) {
                                                Text("Got it", color = Color.White)
                                            }
                                        },
                                        containerColor = Color(0xFF2A2A2A),
                                        titleContentColor = Color.White,
                                        textContentColor = Color.White
                                    )
                                }

                                // Upload reference button if no image selected yet
                                if (viewModel.referenceImageUri == null) {
                                    Button(
                                        onClick = {
                                            referenceImagePickerLauncher.launch("image/*")
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(60.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFF1E1E1E).copy(alpha = 0.6f)
                                        ),
                                        shape = RoundedCornerShape(32.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Add,
                                            contentDescription = "Upload Reference Image",
                                            tint = Color.Gray
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            "Upload Reference Image",
                                            color = Color.White,
                                            fontSize = 14.sp
                                        )
                                    }
                                }
                            }
                        } // Close collapsible if statement

                        // Send button for reference mode
                        if (viewModel.retouchMode == "reference" && viewModel.referenceImageUri != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    viewModel.initializeRetouchRepository(context)
                                    viewModel.uploadWithReference(context)
                                },
                                enabled = !viewModel.isRetouchingInProgress,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF4CAF50).copy(alpha = 0.8f),
                                    disabledContainerColor = Color.Gray.copy(alpha = 0.3f)
                                ),
                                shape = RoundedCornerShape(24.dp)
                            ) {
                                if (viewModel.isRetouchingInProgress) {
                                    androidx.compose.material3.CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Send,
                                        contentDescription = "Process with Reference",
                                        tint = Color.White
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        "Apply Style",
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }

                        // Show High/Medium/Low buttons only after successful API response
                        if (viewModel.retouchMode == "instruction" && viewModel.retouchResult is RetouchResult.Success) {
                                Spacer(modifier = Modifier.height(12.dp))

                                // Info dialog state
                                var showImpactInfoDialog by remember { mutableStateOf(false) }

                                // Label with info icon
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "Adjustment Impact:",
                                        color = Color.White.copy(alpha = 0.8f),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    IconButton(
                                        onClick = { showImpactInfoDialog = true },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Info,
                                            contentDescription = "Info about adjustment impacts",
                                            tint = Color.White.copy(alpha = 0.6f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(4.dp))

                                // High, Medium, Low buttons (grayscale, no emojis)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            viewModel.applyParametersByImpact("High")
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFF5A5A5A)
                                        ),
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text("High", fontSize = 11.sp, color = Color.White)
                                    }

                                    Button(
                                        onClick = {
                                            viewModel.applyParametersByImpact("Medium")
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFF4A4A4A)
                                        ),
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text("Medium", fontSize = 11.sp, color = Color.White)
                                    }

                                    Button(
                                        onClick = {
                                            viewModel.applyParametersByImpact("Low")
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFF3A3A3A)
                                        ),
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text("Low", fontSize = 11.sp, color = Color.White)
                                    }
                                }

                                // Info Dialog
                                if (showImpactInfoDialog) {
                                    AlertDialog(
                                        onDismissRequest = { showImpactInfoDialog = false },
                                        title = {
                                            Text(
                                                "Adjustment Impact Levels",
                                                fontWeight = FontWeight.Bold
                                            )
                                        },
                                        text = {
                                            Column(
                                                verticalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                Text(
                                                    "Choose how strong you want the adjustments to be applied:",
                                                    fontSize = 14.sp
                                                )

                                                // High impact
                                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Text(
                                                        "High Impact",
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontSize = 14.sp
                                                    )
                                                    Text(
                                                        "Suggests bold, high-impact adjustment values that strongly follow your prompt.",
                                                        fontSize = 13.sp,
                                                        color = Color.Gray
                                                    )
                                                }

                                                // Medium impact
                                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Text(
                                                        "Medium Impact",
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontSize = 14.sp
                                                    )
                                                    Text(
                                                        "Suggests balanced, moderate values that mix your prompt with natural image preservation.",
                                                        fontSize = 13.sp,
                                                        color = Color.Gray
                                                    )
                                                }

                                                // Low impact
                                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Text(
                                                        "Low Impact",
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontSize = 14.sp
                                                    )
                                                    Text(
                                                        "Suggests gentle, minimal values that keep most of the original image intact.",
                                                        fontSize = 13.sp,
                                                        color = Color.Gray
                                                    )
                                                }
                                            }
                                        },
                                        confirmButton = {
                                            TextButton(onClick = { showImpactInfoDialog = false }) {
                                                Text("Got it", color = Color.White)
                                            }
                                        },
                                        containerColor = Color(0xFF2A2A2A),
                                        titleContentColor = Color.White,
                                        textContentColor = Color.White
                                    )
                                }
                        }
                        } // Close collapsible if statement

                        // Reference image preview - show when reference exists (except when in expanded reference mode)
                        if (viewModel.referenceImageUri != null &&
                            !(viewModel.retouchMode == "reference" && viewModel.isInstructionExpanded)) {
                            viewModel.referenceImageUri?.let { refImageUri ->
                                Spacer(modifier = Modifier.height(8.dp))
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(60.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = Color(0xFF2A2A2A).copy(alpha = 0.8f)
                                    ),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Reference image thumbnail
                                        coil.compose.AsyncImage(
                                            model = refImageUri,
                                            contentDescription = "Reference Image",
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(RoundedCornerShape(8.dp)),
                                            contentScale = ContentScale.Crop
                                        )

                                        Spacer(modifier = Modifier.width(12.dp))

                                        Column(
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(
                                                "Reference Image",
                                                color = Color.White,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Medium
                                            )
                                            Text(
                                                if (viewModel.retouchResult is RetouchResult.Success) "Style Applied" else "Ready for processing",
                                                color = if (viewModel.retouchResult is RetouchResult.Success) Color(0xFF4CAF50) else Color.Gray,
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }

                                        // Remove button
                                        IconButton(
                                            onClick = { viewModel.clearReferenceImage() }
                                        ) {
                                            Icon(
                                                Icons.Default.Close,
                                                contentDescription = "Remove Reference Image",
                                                tint = Color.Gray,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Rotation Engine overlay - show when rotation mode is active
                if (viewModel.isRotationMode) {
                    RotationEngine(
                        imageUri = viewModel.currentImageUri?.toString(),
                        rotationState = viewModel.rotationState,
                        onRotationChange = { newState ->
                            viewModel.updateRotationState(newState)
                        },
                        onClose = {
                            viewModel.exitRotationMode()
                        },
                        onApply = {
                            viewModel.applyRotation(context)
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Text watermark toolbar state - declare at top level
                var showTextWatermarkToolbar by remember { mutableStateOf(false) }

                // Watermark type selector overlay - show when watermark mode is active AND toolbar not shown
                if (viewModel.isWatermarkMode && !showTextWatermarkToolbar) {
                    WatermarkTypeSelector(
                        onBack = { viewModel.exitWatermarkMode() },
                        onTextWatermarkSelected = {
                            // Keep watermark mode active and show toolbar
                            // DON'T exit watermark mode - we need it for the text input overlay
                            showTextWatermarkToolbar = true
                        },
                        onLSBWatermarkSelected = {
                            viewModel.exitWatermarkMode()
                            viewModel.startLSBWatermarkMode()
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Text watermark toolbar - show when text watermark is selected
                if (showTextWatermarkToolbar) {
                    WatermarkToolbar(
                        watermarkOpacity = viewModel.watermarkOpacity,
                        watermarkFontSize = viewModel.watermarkFontSize,
                        onOpacityChange = { opacity -> viewModel.updateWatermarkOpacity(opacity) },
                        onFontSizeChange = { size -> viewModel.updateWatermarkFontSize(size) },
                        onApply = {
                            viewModel.applyWatermark(context)
                            showTextWatermarkToolbar = false
                            viewModel.exitWatermarkMode()
                        },
                        onCancel = {
                            showTextWatermarkToolbar = false
                            viewModel.exitWatermarkMode()
                        },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }

                // LSB Watermark screen overlay - show when LSB watermark mode is active
                if (viewModel.isLSBWatermarkMode) {
                    var lsbWatermarkBitmap by remember { mutableStateOf<Bitmap?>(null) }

                    // Load current image
                    LaunchedEffect(viewModel.currentImageUri) {
                        viewModel.currentImageUri?.let { uri: Uri ->
                            lsbWatermarkBitmap = ImageUtils.uriToBitmap(context, uri)
                        }
                    }

                    if (lsbWatermarkBitmap != null) {
                        LSBWatermarkScreen(
                            sourceBitmap = lsbWatermarkBitmap,
                            onBack = { viewModel.exitLSBWatermarkMode() },
                            onSave = { resultBitmap: Bitmap ->
                                // Save the watermarked image back to cache
                                coroutineScope.launch {
                                    try {
                                        val fileName = "lsb_watermarked_${System.currentTimeMillis()}.png"
                                        val file = java.io.File(context.cacheDir, fileName)

                                        // IMPORTANT: Use PNG format with 100% quality to preserve LSB data
                                        // JPEG compression will destroy the hidden watermark
                                        java.io.FileOutputStream(file).use { out ->
                                            resultBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                                        }

                                        val newUri = Uri.fromFile(file)
                                        viewModel.updateImageUri(newUri)
                                        viewModel.exitLSBWatermarkMode()
                                    } catch (e: Exception) {
                                        e.printStackTrace()
                                    }
                                }
                            }
                        )
                    }
                }

                // Text editing overlay - show when text editing mode is active
                if (viewModel.isTextEditingMode) {
                    TextEditingScreen(
                        backgroundBitmap = imageBitmap,
                        onApply = { },  // Not used anymore
                        onApplyWithStickers = { stickers, canvasWidth, canvasHeight ->
                            viewModel.applyTextEdits(stickers, canvasWidth, canvasHeight)
                        },
                        onCancel = {
                            viewModel.exitTextEditingMode()
                        },
                        initialTextStickers = viewModel.textStickers,
                        initialCanvasWidth = viewModel.textCanvasViewWidth,
                        initialCanvasHeight = viewModel.textCanvasViewHeight,
                        preSelectedSticker = viewModel.selectedTextSticker,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // INPAINTING TOOLBAR (Shown when in Inpainting Mode)
                if (viewModel.isInpaintingMode) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(Color(0xFF1A1A1A).copy(alpha = 0.85f))
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Loading indicator - ONLY during initial startup (loading models + encoding)
                        if (viewModel.isInitialInpaintingLoad) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(48.dp),
                                    color = Color.White,
                                    strokeWidth = 4.dp
                                )

                                Spacer(modifier = Modifier.height(16.dp))

                                Text(
                                    text = viewModel.statusMessage,
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }

                        // Selection Mode Toggles (hide when in manual paint mode)
                        if (!viewModel.isManualMaskPaintMode) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 16.dp),
                                horizontalArrangement = Arrangement.Center
                            ) {
                                FilterChip(
                                    selected = viewModel.inpaintingSelectionMode == PhotoEditorViewModel.InpaintingSelectionMode.POINT,
                                onClick = {
                                    if (!viewModel.isProcessingImage) {
                                        viewModel.setSelectionMode(PhotoEditorViewModel.InpaintingSelectionMode.POINT)
                                    }
                                },
                                enabled = !viewModel.isProcessingImage,
                                label = { Text("Point Select") },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.TouchApp,
                                        null,
                                        tint = if (viewModel.isProcessingImage) {
                                            Color.Gray
                                        } else if (viewModel.inpaintingSelectionMode == PhotoEditorViewModel.InpaintingSelectionMode.POINT) {
                                            Color.White
                                        } else {
                                            Color.White.copy(alpha = 0.2f)
                                        }
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color.White.copy(alpha = 0.2f),
                                    selectedLabelColor = Color.White,
                                    containerColor = Color.Transparent,
                                    labelColor = Color.White.copy(alpha = 0.5f),
                                    disabledContainerColor = Color.Transparent,
                                    disabledLabelColor = Color.Gray
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = !viewModel.isProcessingImage,
                                    selected = viewModel.inpaintingSelectionMode == PhotoEditorViewModel.InpaintingSelectionMode.POINT,
                                    borderColor = Color.White.copy(alpha = 0.3f),
                                    selectedBorderColor = Color.White.copy(alpha = 0.6f),
                                    disabledBorderColor = Color.Gray.copy(alpha = 0.2f),
                                    disabledSelectedBorderColor = Color.Gray.copy(alpha = 0.2f),
                                    borderWidth = 1.dp,
                                    selectedBorderWidth = 1.dp
                                ),
                                modifier = Modifier.padding(end = 8.dp)
                            )

                            FilterChip(
                                selected = viewModel.inpaintingSelectionMode == PhotoEditorViewModel.InpaintingSelectionMode.BOX,
                                onClick = {
                                    if (!viewModel.isProcessingImage) {
                                        viewModel.setSelectionMode(PhotoEditorViewModel.InpaintingSelectionMode.BOX)
                                    }
                                },
                                enabled = !viewModel.isProcessingImage,
                                label = { Text("Box Select") },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.CropLandscape,
                                        null,
                                        tint = if (viewModel.isProcessingImage) {
                                            Color.Gray
                                        } else if (viewModel.inpaintingSelectionMode == PhotoEditorViewModel.InpaintingSelectionMode.BOX) {
                                            Color.White
                                        } else {
                                            Color.White.copy(alpha = 0.2f)
                                        }
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color.White.copy(alpha = 0.2f),
                                    selectedLabelColor = Color.White,
                                    containerColor = Color.Transparent,
                                    labelColor = Color.White.copy(alpha = 0.5f),
                                    disabledContainerColor = Color.Transparent,
                                    disabledLabelColor = Color.Gray
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = !viewModel.isProcessingImage,
                                    selected = viewModel.inpaintingSelectionMode == PhotoEditorViewModel.InpaintingSelectionMode.BOX,
                                    borderColor = Color.White.copy(alpha = 0.3f),
                                    selectedBorderColor = Color.White.copy(alpha = 0.6f),
                                    disabledBorderColor = Color.Gray.copy(alpha = 0.2f),
                                    disabledSelectedBorderColor = Color.Gray.copy(alpha = 0.2f),
                                    borderWidth = 1.dp,
                                    selectedBorderWidth = 1.dp
                                )
                            )
                            }
                        }

                        // Manual Paint Mode Toggle (only show if mask exists)
                        if (viewModel.segmentedMaskBitmap != null && !viewModel.isManualMaskPaintMode) {
                            Button(
                                onClick = {
                                    viewModel.startManualMaskPainting()
                                    isEraseMode = false // Reset to paint mode
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF343434).copy(alpha = 0.8f)
                                ),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(
                                    Icons.Default.Brush,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Refine Mask Manually",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        // Manual Paint Controls (when in paint mode)
                        if (viewModel.isManualMaskPaintMode) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp)
                            ) {
                                // Paint/Erase toggle
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 8.dp),
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    FilterChip(
                                        selected = !isEraseMode,
                                        onClick = { isEraseMode = false },
                                        label = { Text("Paint") },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Default.Brush,
                                                null,
                                                tint = if (!isEraseMode) Color.White else Color.White.copy(alpha = 0.4f)
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Color(0xFF4CAF50),
                                            selectedLabelColor = Color.White,
                                            containerColor = Color.Transparent,
                                            labelColor = Color.White.copy(alpha = 0.5f)
                                        ),
                                        modifier = Modifier.padding(end = 8.dp)
                                    )

                                    FilterChip(
                                        selected = isEraseMode,
                                        onClick = { isEraseMode = true },
                                        label = { Text("Erase") },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Default.Clear,
                                                null,
                                                tint = if (isEraseMode) Color.White else Color.White.copy(alpha = 0.4f)
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Color(0xFFF44336),
                                            selectedLabelColor = Color.White,
                                            containerColor = Color.Transparent,
                                            labelColor = Color.White.copy(alpha = 0.5f)
                                        )
                                    )
                                }

                                // Brush size slider
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "${viewModel.paintBrushSize.toInt()}",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        modifier = Modifier.width(32.dp)
                                    )

                                    Spacer(modifier = Modifier.width(12.dp))

                                    Slider(
                                        value = viewModel.paintBrushSize,
                                        onValueChange = { viewModel.updatePaintBrushSize(it) },
                                        valueRange = 10f..200f,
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

                                // Done painting button
                                Button(
                                    onClick = { viewModel.exitManualMaskPainting() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF4CAF50)
                                    ),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Done,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Done Painting",
                                        color = Color.White,
                                        fontSize = 14.sp
                                    )
                                }
                            }
                        }

                        // Action Buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            // Cancel Button - White/Grey circular icon button
                            IconButton(
                                onClick = {
                                    if (viewModel.isManualMaskPaintMode) {
                                        viewModel.cancelManualMaskPainting()
                                    } else {
                                        viewModel.exitInpaintingMode()
                                    }
                                },
                                modifier = Modifier
                                    .size(56.dp)
                                    .background(Color.White.copy(alpha = 0.15f), CircleShape)
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Cancel",
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }

                            // Apply Button - White/Grey circular icon button (only enabled if we have a mask)
                            IconButton(
                                onClick = { viewModel.applyInpainting(context) },
                                enabled = viewModel.segmentedMaskBitmap != null && !viewModel.isManualMaskPaintMode,
                                modifier = Modifier
                                    .size(56.dp)
                                    .background(
                                        if (viewModel.segmentedMaskBitmap != null && !viewModel.isManualMaskPaintMode)
                                            Color.White.copy(alpha = 0.15f)
                                        else
                                            Color.Gray.copy(alpha = 0.1f),
                                        CircleShape
                                    )
                            ) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = "Apply",
                                    tint = if (viewModel.segmentedMaskBitmap != null && !viewModel.isManualMaskPaintMode)
                                        Color.White
                                    else
                                        Color.Gray,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }
                }

                // Floating Side Panel - only show when not in any crop mode, rotation mode, watermark mode, text editing mode, or adjust mode
                // Adjust screen overlay - show when adjust mode is active
                if (viewModel.isAdjustMode) {
                    // Load current image as bitmap for adjust screen
                    var adjustBitmap by remember { mutableStateOf<Bitmap?>(null) }

                    // Load bitmap asynchronously
                    LaunchedEffect(viewModel.currentImageUri) {
                        viewModel.currentImageUri?.let { uri ->
                            adjustBitmap = ImageUtils.uriToBitmap(context, uri)
                        }
                    }

                    // Only show AdjustScreen when bitmap is loaded
                    if (adjustBitmap != null) {
                        // Pass the current adjust state parameters
                        // These will be the saved params when returning after save,
                        // and AdjustViewModel will skip preview update to avoid double-application
                        val paramsToPass = viewModel.getAdjustParamsFromApiState()

                        AdjustScreen(
                            modifier = Modifier.fillMaxSize(),
                            initialBitmap = adjustBitmap,
                            initialParams = paramsToPass,
                            initialSelectedParam = viewModel.mostAlteredParameter,  // Auto-select most changed param
                            visibleParameters = viewModel.visibleAdjustParameters.takeIf { it.isNotEmpty() },  // Filter parameters based on impact level
                            maskBitmap = viewModel.selectiveAdjustMask,  // Pass the mask for selective adjustments
                            onBack = {
                                viewModel.exitAdjustMode()
                            },
                            onSave = { adjustedBitmap, finalParams ->
                                // Save the adjusted bitmap using ViewModel method
                                // Parameters will be reset to defaults since bitmap is now the baseline
                                viewModel.applyAdjust(context, adjustedBitmap)
                            }
                        )
                    } else {
                        // Show loading indicator while bitmap loads
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = Color.White)
                        }
                    }
                }

                // OBJECT SELECTION MANUAL PAINTING TOOLBAR (Floating, only when mask exists)
                if (viewModel.isObjectSelectionMode && !viewModel.isInpaintingMode && !viewModel.isBgRemovalMode && viewModel.segmentedMaskBitmap != null) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(Color(0xFF1A1A1A).copy(alpha = 0.85f))
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // MOVE OBJECT MODE: Show Apply button to extract and clean background
                        if (viewModel.isMoveObjectMode && !viewModel.isMoveObjectManualPaintMode) {
                            // Row of circular action buttons
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                // Refine Mask button
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    IconButton(
                                        onClick = {
                                            viewModel.startMoveObjectManualMaskPainting()
                                            isEraseMode = false // Reset to paint mode
                                        },
                                        modifier = Modifier
                                            .size(56.dp)
                                            .background(Color.White.copy(alpha = 0.15f), CircleShape)
                                    ) {
                                        Icon(
                                            Icons.Default.Brush,
                                            contentDescription = "Refine Mask",
                                            tint = Color.White,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Refine Mask",
                                        color = Color.White,
                                        fontSize = 12.sp
                                    )
                                }

                                // Extract Object button
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    IconButton(
                                        onClick = {
                                            viewModel.applyMoveObjectExtraction(context)
                                        },
                                        enabled = !viewModel.isProcessingImage,
                                        modifier = Modifier
                                            .size(56.dp)
                                            .background(
                                                if (!viewModel.isProcessingImage)
                                                    Color.White.copy(alpha = 0.15f)
                                                else
                                                    Color.Gray.copy(alpha = 0.1f),
                                                CircleShape
                                            )
                                    ) {
                                        Icon(
                                            Icons.Default.Check,
                                            contentDescription = "Extract",
                                            tint = if (!viewModel.isProcessingImage) Color.White else Color.Gray,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Extract",
                                        color = Color.White,
                                        fontSize = 12.sp
                                    )
                                }

                                // Cancel button
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    IconButton(
                                        onClick = {
                                            if (viewModel.isMoveObjectManualPaintMode) {
                                                viewModel.cancelMoveObjectManualMaskPainting()
                                            } else {
                                                viewModel.exitMoveObjectMode()
                                            }
                                        },
                                        modifier = Modifier
                                            .size(56.dp)
                                            .background(Color.White.copy(alpha = 0.15f), CircleShape)
                                    ) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Cancel",
                                            tint = Color.White,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Cancel",
                                        color = Color.White,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }

                        // Manual Paint Controls for Move Object (when in paint mode)
                        if (viewModel.isMoveObjectMode && viewModel.isMoveObjectManualPaintMode) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp)
                            ) {
                                // Paint/Erase toggle
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 8.dp),
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    FilterChip(
                                        selected = !isEraseMode,
                                        onClick = { isEraseMode = false },
                                        label = { Text("Paint") },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Default.Brush,
                                                null,
                                                tint = if (!isEraseMode) Color.White else Color.White.copy(alpha = 0.4f)
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Color(0xFF4CAF50),
                                            selectedLabelColor = Color.White,
                                            containerColor = Color.Transparent,
                                            labelColor = Color.White.copy(alpha = 0.5f)
                                        ),
                                        modifier = Modifier.padding(end = 8.dp)
                                    )

                                    FilterChip(
                                        selected = isEraseMode,
                                        onClick = { isEraseMode = true },
                                        label = { Text("Erase") },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Default.Clear,
                                                null,
                                                tint = if (isEraseMode) Color.White else Color.White.copy(alpha = 0.4f)
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Color(0xFFF44336),
                                            selectedLabelColor = Color.White,
                                            containerColor = Color.Transparent,
                                            labelColor = Color.White.copy(alpha = 0.5f)
                                        )
                                    )
                                }

                                // Brush size slider
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "${viewModel.paintBrushSize.toInt()}",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        modifier = Modifier.width(32.dp)
                                    )

                                    Spacer(modifier = Modifier.width(12.dp))

                                    Slider(
                                        value = viewModel.paintBrushSize,
                                        onValueChange = { viewModel.updatePaintBrushSize(it) },
                                        valueRange = 10f..200f,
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

                                // Done painting button
                                Button(
                                    onClick = { viewModel.exitMoveObjectManualMaskPainting() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF4CAF50)
                                    ),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Done,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Done Painting",
                                        color = Color.White,
                                        fontSize = 14.sp
                                    )
                                }
                            }
                        }

                        // REGULAR OBJECT SELECTION: Manual paint and other options
                        if (!viewModel.isMoveObjectMode) {
                        if (!viewModel.isManualMaskPaintMode) {
                            // Row of all circular action buttons on single line
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                // Refine Mask button
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    IconButton(
                                        onClick = {
                                            viewModel.startManualMaskPainting()
                                            isEraseMode = false // Reset to paint mode
                                        },
                                        modifier = Modifier
                                            .size(56.dp)
                                            .background(Color.White.copy(alpha = 0.15f), CircleShape)
                                    ) {
                                        Icon(
                                            Icons.Default.Brush,
                                            contentDescription = "Refine Mask",
                                            tint = Color.White,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Refine",
                                        color = Color.White,
                                        fontSize = 12.sp
                                    )
                                }

                                // AI Generate button
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    IconButton(
                                        onClick = { showAiDialog = true },
                                        modifier = Modifier
                                            .size(56.dp)
                                            .background(Color.White.copy(alpha = 0.15f), CircleShape)
                                    ) {
                                        Icon(
                                            Icons.Default.AutoAwesome,
                                            contentDescription = "AI Generate",
                                            tint = Color.White,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "AI Gen",
                                        color = Color.White,
                                        fontSize = 12.sp
                                    )
                                }

                                // Apply Adjustments button
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    IconButton(
                                        onClick = {
                                            // Start selective adjust mode with the current mask
                                            viewModel.startSelectiveAdjustMode()
                                        },
                                        modifier = Modifier
                                            .size(56.dp)
                                            .background(Color.White.copy(alpha = 0.15f), CircleShape)
                                    ) {
                                        Icon(
                                            Icons.Default.Tune,
                                            contentDescription = "Apply Adjustments",
                                            tint = Color.White,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Adjust",
                                        color = Color.White,
                                        fontSize = 12.sp
                                    )
                                }

                                // Exit button
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    IconButton(
                                        onClick = { viewModel.cancelObjectSelection() },
                                        modifier = Modifier
                                            .size(56.dp)
                                            .background(Color.White.copy(alpha = 0.15f), CircleShape)
                                    ) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Exit",
                                            tint = Color.White,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Exit",
                                        color = Color.White,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }

                        // Manual Paint Controls (when in paint mode)
                        if (viewModel.isManualMaskPaintMode) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp)
                            ) {
                                // Paint/Erase toggle
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 8.dp),
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    FilterChip(
                                        selected = !isEraseMode,
                                        onClick = { isEraseMode = false },
                                        label = { Text("Paint") },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Default.Brush,
                                                null,
                                                tint = if (!isEraseMode) Color.White else Color.White.copy(alpha = 0.4f)
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Color(0xFF4CAF50),
                                            selectedLabelColor = Color.White,
                                            containerColor = Color.Transparent,
                                            labelColor = Color.White.copy(alpha = 0.5f)
                                        ),
                                        modifier = Modifier.padding(end = 8.dp)
                                    )

                                    FilterChip(
                                        selected = isEraseMode,
                                        onClick = { isEraseMode = true },
                                        label = { Text("Erase") },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Default.Clear,
                                                null,
                                                tint = if (isEraseMode) Color.White else Color.White.copy(alpha = 0.4f)
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Color(0xFFF44336),
                                            selectedLabelColor = Color.White,
                                            containerColor = Color.Transparent,
                                            labelColor = Color.White.copy(alpha = 0.5f)
                                        )
                                    )
                                }

                                // Brush size slider
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "${viewModel.paintBrushSize.toInt()}",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        modifier = Modifier.width(32.dp)
                                    )

                                    Spacer(modifier = Modifier.width(12.dp))

                                    Slider(
                                        value = viewModel.paintBrushSize,
                                        onValueChange = { viewModel.updatePaintBrushSize(it) },
                                        valueRange = 10f..200f,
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

                                // Done painting button
                                Button(
                                    onClick = { viewModel.exitManualMaskPainting() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF4CAF50)
                                    ),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Done,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Done Painting",
                                        color = Color.White,
                                        fontSize = 14.sp
                                    )
                                }
                            }
                        }
                        } // End of !viewModel.isMoveObjectMode block
                    }
                }

                // MOVE OBJECT MODE TOOLBAR (Selection phase - when no mask exists yet)
                if (viewModel.isMoveObjectMode && viewModel.isObjectSelectionMode && viewModel.segmentedMaskBitmap == null) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(Color(0xFF1A1A1A).copy(alpha = 0.85f))
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Selection Mode Toggles (hide when in manual paint mode)
                        if (!viewModel.isMoveObjectManualPaintMode) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 16.dp),
                                horizontalArrangement = Arrangement.Center
                            ) {
                                FilterChip(
                                    selected = viewModel.moveObjectSelectionMode == PhotoEditorViewModel.MoveObjectSelectionMode.POINT,
                                    onClick = {
                                        if (!viewModel.isProcessingImage) {
                                            viewModel.updateMoveObjectSelectionMode(PhotoEditorViewModel.MoveObjectSelectionMode.POINT)
                                        }
                                    },
                                    enabled = !viewModel.isProcessingImage,
                                    label = { Text("Point Select") },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.TouchApp,
                                            null,
                                            tint = if (viewModel.isProcessingImage) {
                                                Color.Gray
                                            } else if (viewModel.moveObjectSelectionMode == PhotoEditorViewModel.MoveObjectSelectionMode.POINT) {
                                                Color.White
                                            } else {
                                                Color.White.copy(alpha = 0.2f)
                                            }
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Color.White.copy(alpha = 0.2f),
                                        selectedLabelColor = Color.White,
                                        containerColor = Color.Transparent,
                                        labelColor = Color.White.copy(alpha = 0.5f),
                                        disabledContainerColor = Color.Transparent,
                                        disabledLabelColor = Color.Gray
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = !viewModel.isProcessingImage,
                                        selected = viewModel.moveObjectSelectionMode == PhotoEditorViewModel.MoveObjectSelectionMode.POINT,
                                        borderColor = Color.White.copy(alpha = 0.3f),
                                        selectedBorderColor = Color.White.copy(alpha = 0.6f),
                                        disabledBorderColor = Color.Gray.copy(alpha = 0.2f),
                                        disabledSelectedBorderColor = Color.Gray.copy(alpha = 0.2f),
                                        borderWidth = 1.dp,
                                        selectedBorderWidth = 1.dp
                                    ),
                                    modifier = Modifier.padding(end = 8.dp)
                                )

                                FilterChip(
                                    selected = viewModel.moveObjectSelectionMode == PhotoEditorViewModel.MoveObjectSelectionMode.BOX,
                                    onClick = {
                                        if (!viewModel.isProcessingImage) {
                                            viewModel.updateMoveObjectSelectionMode(PhotoEditorViewModel.MoveObjectSelectionMode.BOX)
                                        }
                                    },
                                    enabled = !viewModel.isProcessingImage,
                                    label = { Text("Box Select") },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.CropLandscape,
                                            null,
                                            tint = if (viewModel.isProcessingImage) {
                                                Color.Gray
                                            } else if (viewModel.moveObjectSelectionMode == PhotoEditorViewModel.MoveObjectSelectionMode.BOX) {
                                                Color.White
                                            } else {
                                                Color.White.copy(alpha = 0.2f)
                                            }
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Color.White.copy(alpha = 0.2f),
                                        selectedLabelColor = Color.White,
                                        containerColor = Color.Transparent,
                                        labelColor = Color.White.copy(alpha = 0.5f),
                                        disabledContainerColor = Color.Transparent,
                                        disabledLabelColor = Color.Gray
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = !viewModel.isProcessingImage,
                                        selected = viewModel.moveObjectSelectionMode == PhotoEditorViewModel.MoveObjectSelectionMode.BOX,
                                        borderColor = Color.White.copy(alpha = 0.3f),
                                        selectedBorderColor = Color.White.copy(alpha = 0.6f),
                                        disabledBorderColor = Color.Gray.copy(alpha = 0.2f),
                                        disabledSelectedBorderColor = Color.Gray.copy(alpha = 0.2f),
                                        borderWidth = 1.dp,
                                        selectedBorderWidth = 1.dp
                                    )
                                )
                            }
                        }

                        // Cancel button
                        if (!viewModel.isMoveObjectManualPaintMode) {
                            Button(
                                onClick = { viewModel.exitMoveObjectMode() },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.Red.copy(alpha = 0.8f)
                                ),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Cancel",
                                    color = Color.White,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }

                // BACKGROUND REMOVAL TOOLBAR (Matching Inpainting UI exactly)
                if (viewModel.isBgRemovalMode && viewModel.transparentSubjectBitmap == null) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(Color(0xFF1A1A1A).copy(alpha = 0.85f))
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Loading indicator - ONLY during initial startup (loading models + encoding)
                        if (viewModel.isInitialBgRemovalLoad) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(48.dp),
                                    color = Color.White,
                                    strokeWidth = 4.dp
                                )

                                Spacer(modifier = Modifier.height(16.dp))

                                Text(
                                    text = viewModel.statusMessage,
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }

                        // Selection Mode Toggles (hide when in manual paint mode)
                        if (!viewModel.isBgRemovalManualPaintMode) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 16.dp),
                                horizontalArrangement = Arrangement.Center
                            ) {
                                FilterChip(
                                    selected = viewModel.bgRemovalSelectionMode == PhotoEditorViewModel.BgRemovalSelectionMode.POINT,
                                onClick = {
                                    if (!viewModel.isProcessingImage) {
                                        viewModel.setBackgroundRemovalMode(PhotoEditorViewModel.BgRemovalSelectionMode.POINT)
                                    }
                                },
                                enabled = !viewModel.isProcessingImage,
                                label = { Text("Point Select") },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.TouchApp,
                                        null,
                                        tint = if (viewModel.isProcessingImage) {
                                            Color.Gray
                                        } else if (viewModel.bgRemovalSelectionMode == PhotoEditorViewModel.BgRemovalSelectionMode.POINT) {
                                            Color.White
                                        } else {
                                            Color.White.copy(alpha = 0.2f)
                                        }
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color.White.copy(alpha = 0.2f),
                                    selectedLabelColor = Color.White,
                                    containerColor = Color.Transparent,
                                    labelColor = Color.White.copy(alpha = 0.5f),
                                    disabledContainerColor = Color.Transparent,
                                    disabledLabelColor = Color.Gray
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = !viewModel.isProcessingImage,
                                    selected = viewModel.bgRemovalSelectionMode == PhotoEditorViewModel.BgRemovalSelectionMode.POINT,
                                    borderColor = Color.White.copy(alpha = 0.3f),
                                    selectedBorderColor = Color.White.copy(alpha = 0.6f),
                                    disabledBorderColor = Color.Gray.copy(alpha = 0.2f),
                                    disabledSelectedBorderColor = Color.Gray.copy(alpha = 0.2f),
                                    borderWidth = 1.dp,
                                    selectedBorderWidth = 1.dp
                                ),
                                modifier = Modifier.padding(end = 8.dp)
                            )

                            FilterChip(
                                selected = viewModel.bgRemovalSelectionMode == PhotoEditorViewModel.BgRemovalSelectionMode.BOX,
                                onClick = {
                                    if (!viewModel.isProcessingImage) {
                                        viewModel.setBackgroundRemovalMode(PhotoEditorViewModel.BgRemovalSelectionMode.BOX)
                                    }
                                },
                                enabled = !viewModel.isProcessingImage,
                                label = { Text("Box Select") },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.CropLandscape,
                                        null,
                                        tint = if (viewModel.isProcessingImage) {
                                            Color.Gray
                                        } else if (viewModel.bgRemovalSelectionMode == PhotoEditorViewModel.BgRemovalSelectionMode.BOX) {
                                            Color.White
                                        } else {
                                            Color.White.copy(alpha = 0.2f)
                                        }
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color.White.copy(alpha = 0.2f),
                                    selectedLabelColor = Color.White,
                                    containerColor = Color.Transparent,
                                    labelColor = Color.White.copy(alpha = 0.5f),
                                    disabledContainerColor = Color.Transparent,
                                    disabledLabelColor = Color.Gray
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = !viewModel.isProcessingImage,
                                    selected = viewModel.bgRemovalSelectionMode == PhotoEditorViewModel.BgRemovalSelectionMode.BOX,
                                    borderColor = Color.White.copy(alpha = 0.3f),
                                    selectedBorderColor = Color.White.copy(alpha = 0.6f),
                                    disabledBorderColor = Color.Gray.copy(alpha = 0.2f),
                                    disabledSelectedBorderColor = Color.Gray.copy(alpha = 0.2f),
                                    borderWidth = 1.dp,
                                    selectedBorderWidth = 1.dp
                                )
                            )
                            }
                        }

                        // Manual Paint Mode Toggle (only show if mask exists)
                        if (viewModel.bgRemovalMaskBitmap != null && !viewModel.isBgRemovalManualPaintMode) {
                            Button(
                                onClick = {
                                    viewModel.startBgRemovalManualMaskPainting()
                                    isEraseMode = false // Reset to paint mode
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF343434).copy(alpha = 0.8f)
                                ),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(
                                    Icons.Default.Brush,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Refine Mask Manually",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        // Manual Paint Controls (when in paint mode)
                        if (viewModel.isBgRemovalManualPaintMode) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp)
                            ) {
                                // Paint/Erase toggle
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 8.dp),
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    FilterChip(
                                        selected = !isEraseMode,
                                        onClick = { isEraseMode = false },
                                        label = { Text("Paint") },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Default.Brush,
                                                null,
                                                tint = if (!isEraseMode) Color.White else Color.White.copy(alpha = 0.4f)
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Color(0xFF4CAF50),
                                            selectedLabelColor = Color.White,
                                            containerColor = Color.Transparent,
                                            labelColor = Color.White.copy(alpha = 0.5f)
                                        ),
                                        modifier = Modifier.padding(end = 8.dp)
                                    )

                                    FilterChip(
                                        selected = isEraseMode,
                                        onClick = { isEraseMode = true },
                                        label = { Text("Erase") },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Default.Clear,
                                                null,
                                                tint = if (isEraseMode) Color.White else Color.White.copy(alpha = 0.4f)
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Color(0xFFF44336),
                                            selectedLabelColor = Color.White,
                                            containerColor = Color.Transparent,
                                            labelColor = Color.White.copy(alpha = 0.5f)
                                        )
                                    )
                                }

                                // Brush size slider
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "${viewModel.paintBrushSize.toInt()}",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        modifier = Modifier.width(32.dp)
                                    )

                                    Spacer(modifier = Modifier.width(12.dp))

                                    Slider(
                                        value = viewModel.paintBrushSize,
                                        onValueChange = { viewModel.updatePaintBrushSize(it) },
                                        valueRange = 10f..200f,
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

                                // Done painting button
                                Button(
                                    onClick = { viewModel.exitBgRemovalManualMaskPainting() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF4CAF50)
                                    ),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Done,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Done Painting",
                                        color = Color.White,
                                        fontSize = 14.sp
                                    )
                                }
                            }
                        }

                        // Action Buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            // Cancel Button - White/Grey circular icon button
                            IconButton(
                                onClick = {
                                    if (viewModel.isBgRemovalManualPaintMode) {
                                        viewModel.cancelBgRemovalManualMaskPainting()
                                    } else {
                                        viewModel.exitBgRemovalMode()
                                    }
                                },
                                modifier = Modifier
                                    .size(56.dp)
                                    .background(Color.White.copy(alpha = 0.15f), CircleShape)
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Cancel",
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }

                            // Apply Button - White/Grey circular icon button (only enabled if we have a mask)
                            IconButton(
                                onClick = { viewModel.applyBackgroundRemoval(context) },
                                enabled = viewModel.bgRemovalMaskBitmap != null && !viewModel.isBgRemovalManualPaintMode,
                                modifier = Modifier
                                    .size(56.dp)
                                    .background(
                                        if (viewModel.bgRemovalMaskBitmap != null && !viewModel.isBgRemovalManualPaintMode)
                                            Color.White.copy(alpha = 0.15f)
                                        else
                                            Color.Gray.copy(alpha = 0.1f),
                                        CircleShape
                                    )
                            ) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = "Apply",
                                    tint = if (viewModel.bgRemovalMaskBitmap != null && !viewModel.isBgRemovalManualPaintMode)
                                        Color.White
                                    else
                                        Color.Gray,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }
                }

                // Result Screen (Move/Zoom/Background Swap) - only shown after applying
                if (viewModel.isBgRemovalMode && viewModel.transparentSubjectBitmap != null) {
                    BackgroundRemovalScreen(
                        subjectBitmap = viewModel.transparentSubjectBitmap!!,
                        backgroundBitmap = viewModel.previewBackgroundBitmap,
                        onPickBackground = {
                            bgPickerLauncher.launch("image/*")
                        },
                        onColorSelected = { color ->
                            viewModel.setSolidColorBackground(color)
                        },
                        onSave = { offset, scale, rotation, displayWidth, displayHeight ->
                            viewModel.saveBackgroundResult(context, offset, scale, rotation, displayWidth, displayHeight)
                        },
                        onCancel = {
                            // Go back to selection step instead of exiting completely
                            viewModel.backToSelectionFromBgRemoval()
                        }
                    )
                }

                // Move Object Placement Screen - shown when object is extracted and ready to move
                // Matches BackgroundRemovalScreen pattern exactly
                if (viewModel.isMoveObjectMode && viewModel.extractedObjectBitmap != null && viewModel.backgroundForMoveMode != null) {
                    MoveObjectPlacementScreen(
                        objectBitmap = viewModel.extractedObjectBitmap!!,
                        backgroundBitmap = viewModel.backgroundForMoveMode!!,
                        onSave = { offset, scale, rotation, displayWidth, displayHeight ->
                            viewModel.saveMoveObjectResult(context, offset, scale, rotation, displayWidth, displayHeight)
                        },
                        onCancel = {
                            // Go back to selection step instead of exiting completely
                            viewModel.backToSelectionFromMoveObject()
                        },
                        isProcessing = viewModel.isProcessingImage,
                        statusMessage = viewModel.statusMessage
                    )
                }

                // Floating Side Panel - only show when not in any crop mode, rotation mode, watermark mode, text editing mode, adjust mode, inpainting mode, LSB watermark mode, background removal mode, or move object mode
                if (!showAspectMode && !showCornerCrop && !viewModel.isRotationMode && !viewModel.isWatermarkMode && !viewModel.isTextEditingMode && !viewModel.isAdjustMode && !viewModel.isInpaintingMode && !viewModel.isLSBWatermarkMode && !viewModel.isBgRemovalMode && !viewModel.isMoveObjectMode) {
                    SidePanel(
                        isExpanded = viewModel.isSidePanelExpanded,
                        onToggle = { viewModel.toggleSidePanel() },
                        modifier = Modifier.align(Alignment.TopEnd),
                        hasImage = viewModel.currentImageUri != null,
                        onCropClick = {
                            // Handle regular crop
                            viewModel.toggleSidePanel()
                            showAspectMode = true
                            viewModel.setCropMode(true)
                        },
                        onAspectRatioClick = {
                            // Handle aspect ratio crop
                            viewModel.toggleSidePanel()
                            showAspectMode = true
                            viewModel.setCropMode(true)
                        },
                        onCornerCropClick = {
                            // Handle corner/perspective crop - NEW FEATURE
                            viewModel.toggleSidePanel()
                            showCornerCrop = true
                            viewModel.setCropMode(true)
                        },
                        onRotateClick = {
                            // Handle rotation mode
                            viewModel.startRotationMode()
                        },
                        onObjectSelectionClick = {
                            // Handle object selection - starts SAM processing
                            viewModel.startObjectSelection(context)
                        },
                        onAdjustClick = {
                            // Handle adjust mode - start adjust screen
                            viewModel.startAdjustMode()
                        },
                        onWatermarkClick = {
                            // Handle watermark mode
                            viewModel.startWatermarkMode()
                        },
                        onTextClick = {
                            // Handle text editing mode
                            viewModel.startTextEditingMode()
                        },
                        onInpaintingClick = {
                            // Handle inpainting mode - starts EdgeSAM and LaMa
                            viewModel.startInpaintingMode(context)
                        },
                        onRemoveBackgroundClick = {
                            // Handle background removal - triggers selection dialog
                            viewModel.enterBackgroundRemovalMode(context)
                        },
                        onMoveObjectClick = {
                            // Handle Move Object mode - matches background removal pattern
                            viewModel.enterMoveObjectMode(context)
                        },
                        onAutoEnhanceClick = {
                            // Handle Auto Enhance - AI-powered image enhancement
                            viewModel.onAutoEnhanceClicked(context)
                        }
                    )
                }
            }

            // Export Dialog - Shows filename input and format selection
            if (showExportDialog) {
                ExportDialog(
                    onDismiss = {
                        showExportDialog = false
                    },
                    onExport = { filename: String, formatString: String ->
                        viewModel.currentImageUri?.let { uri ->
                            val bitmap = ImageUtils.uriToBitmap(context, uri)
                            bitmap?.let { originalBitmap ->
                                // Render text stickers onto the bitmap if any exist
                                val finalBitmap = if (viewModel.textStickers.isNotEmpty()) {
                                    renderTextStickersOnBitmap(
                                        originalBitmap,
                                        viewModel.textStickers,
                                        context,
                                        viewModel.textCanvasViewWidth,
                                        viewModel.textCanvasViewHeight
                                    )
                                } else {
                                    originalBitmap
                                }

                                val format = when (formatString) {
                                    "JPG" -> ImageFormat.JPG
                                    "PNG" -> ImageFormat.PNG
                                    "WEBP" -> ImageFormat.WEBP
                                    else -> ImageFormat.JPG
                                }

                                // Remove extension from filename as saveImageToGallery adds it
                                val displayName = filename.substringBeforeLast(".")

                                ImageUtils.saveImageToGallery(context, finalBitmap, format, displayName)

                                // Show success message
                                coroutineScope.launch {
                                    val extension = when (format) {
                                        ImageFormat.JPG -> "jpg"
                                        ImageFormat.PNG -> "png"
                                        ImageFormat.WEBP -> "webp"
                                    }
                                    snackbarHostState.showSnackbar("Image saved as $displayName.$extension")
                                }
                            }
                        }
                        showExportDialog = false
                    }
                )
            }

            // Image Source Selection Dialog - Shows camera and gallery options
            if (showImageSourceDialog) {
                ImageSourceDialog(
                    onDismiss = {
                        showImageSourceDialog = false
                    },
                    onGallerySelected = {
                        imagePickerLauncher.launch("image/*")
                    },
                    onCameraSelected = {
                        captureFromCamera()
                    }
                )
            }

            // AI Generative Fill Dialog
            if (showAiDialog) {
                GenerativeFillDialog(
                    onDismiss = { showAiDialog = false },
                    onGenerate = { prompt ->
                        showAiDialog = false
                        // Call the ViewModel function!
                        viewModel.performGenerativeFill(
                            context = context,
                            prompt = prompt,
                            isBackgroundReplace = false // Pass true if replacing BG, false for adding object
                        )
                    }
                )
            }
        }
    }

/**
 * Helper function to render text stickers onto a bitmap
 * Scales text positions from canvas view coordinates to bitmap coordinates
 */
private fun renderTextStickersOnBitmap(
    backgroundBitmap: Bitmap,
    textStickers: List<TextSticker>,
    context: android.content.Context,
    canvasViewWidth: Float,
    canvasViewHeight: Float
): Bitmap {
    // Create a mutable copy of the background
    val finalBitmap = backgroundBitmap.copy(Bitmap.Config.ARGB_8888, true)
    val canvas = Canvas(finalBitmap)

    val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG)

    // Calculate scale factors from canvas view space to bitmap space
    val canvasToBitmapScaleX = backgroundBitmap.width.toFloat() / canvasViewWidth
    val canvasToBitmapScaleY = backgroundBitmap.height.toFloat() / canvasViewHeight

    textStickers.forEach { sticker ->
        canvas.save()

        // Scale position from canvas coordinates to bitmap coordinates
        val bitmapX = sticker.x * canvasToBitmapScaleX
        val bitmapY = sticker.y * canvasToBitmapScaleY

        // Apply transformations
        canvas.translate(bitmapX, bitmapY)
        canvas.rotate(sticker.rotation)
        canvas.scale(sticker.scale, sticker.scale)

        // Configure text paint
        // Scale fontSize to match bitmap dimensions (average of X and Y scale)
        val avgScale = (canvasToBitmapScaleX + canvasToBitmapScaleY) / 2f
        paint.textSize = sticker.fontSize * avgScale
        paint.color = sticker.color
        paint.textAlign = sticker.align
        paint.typeface = FontManager.getTypeface(context, sticker.fontName)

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
            canvas.drawText(line, xOffset, y, paint)
            y += lineHeight
        }

        canvas.restore()
    }

    return finalBitmap
}

