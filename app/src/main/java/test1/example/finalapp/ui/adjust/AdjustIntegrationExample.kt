package test1.example.finalapp.ui.adjust

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import test1.example.finalapp.component.adjust.AdjustParams
import test1.example.finalapp.component.adjust.AdjustViewModel

// Full adjust screen - combines ViewModel, UI components, and live preview
// Supports selective adjustments with masks, filtered parameters, and auto-selection
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdjustScreen(
    modifier: Modifier = Modifier,
    initialBitmap: Bitmap? = null,
    initialParams: AdjustParams? = null,
    initialSelectedParam: String? = null,  // auto-select this param in the carousel
    visibleParameters: List<String>? = null,  // filter which params show up (null = show all)
    maskBitmap: Bitmap? = null,  // optional mask for selective adjustments
    onBack: () -> Unit = {},
    onSave: (Bitmap, AdjustParams) -> Unit = { _, _ -> }  // gives back both bitmap and params
) {
    val context = LocalContext.current
    val viewModel: AdjustViewModel = viewModel(
        factory = remember {
            object : androidx.lifecycle.ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
                    return AdjustViewModel(context) as T
                }
            }
        }
    )

    // Load the image if we got one
    LaunchedEffect(initialBitmap) {
        android.util.Log.d("AdjustScreen", "LaunchedEffect initialBitmap: ${initialBitmap?.width}x${initialBitmap?.height}")
        initialBitmap?.let {
            viewModel.setImage(it)
        }
    }

    // Set up mask for selective adjustments (or clear it)
    LaunchedEffect(maskBitmap) {
        if (maskBitmap != null) {
            android.util.Log.d("AdjustScreen", "Setting mask: ${maskBitmap.width}x${maskBitmap.height}")
            viewModel.setMask(maskBitmap)
        } else {
            android.util.Log.d("AdjustScreen", "Clearing mask - adjustments will apply to full image")
            viewModel.clearMask()
        }
    }

    // Apply initial params if we have them (from API or saved state)
    LaunchedEffect(initialParams) {
        android.util.Log.d("AdjustScreen", "LaunchedEffect initialParams: $initialParams")
        initialParams?.let {
            // Skip preview if params aren't default (bitmap already adjusted)
            val skipPreview = it != AdjustParams.default()
            viewModel.setInitialParams(it, skipPreview)
        }
    }

    // Grab state from ViewModel
    val adjustParams by viewModel.adjustParams.collectAsState()
    val previewBitmap by viewModel.previewBitmap.collectAsState()
    val showOriginal by viewModel.showOriginal.collectAsState()
    val selectedParam by viewModel.selectedParameter.collectAsState()
    val showAdjustSheet by viewModel.showAdjustSheet.collectAsState()

    // Debug logging
    LaunchedEffect(previewBitmap) {
        android.util.Log.d("AdjustScreen", "previewBitmap changed: ${previewBitmap?.width}x${previewBitmap?.height}")
    }

    var isSaving by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()

    // Auto-select a parameter if specified
    LaunchedEffect(initialSelectedParam) {
        if (initialSelectedParam != null) {
            android.util.Log.d("AdjustScreen", "Setting initial selected param: $initialSelectedParam")
            viewModel.setSelectedParameter(initialSelectedParam)
            viewModel.setShowAdjustSheet(true)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Adjust") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    // Undo button
                    IconButton(
                        onClick = { viewModel.undo() },
                        enabled = viewModel.canUndo()
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
                    }

                    // Redo button
                    IconButton(
                        onClick = { viewModel.redo() },
                        enabled = viewModel.canRedo()
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo")
                    }

                    // Save - exports full quality version
                    IconButton(
                        onClick = {
                            coroutineScope.launch {
                                isSaving = true
                                try {
                                    val exportedBitmap = viewModel.exportAdjusted()
                                    exportedBitmap?.let {
                                        // Pass both bitmap and final params to preserve state
                                        onSave(it, adjustParams)
                                    }
                                } finally {
                                    isSaving = false
                                }
                            }
                        },
                        enabled = previewBitmap != null && !isSaving
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        } else {
                            Icon(Icons.Default.Check, contentDescription = "Save")
                        }
                    }
                }
            )
        }
    ) { paddingValues ->
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(Color.Black)
        ) {
            // Preview image
            val displayBitmap = if (showOriginal) {
                viewModel.originalBitmap
            } else {
                previewBitmap ?: viewModel.originalBitmap // Fallback to original if preview is null
            }

            if (displayBitmap != null) {
                android.util.Log.d("AdjustScreen", "Displaying bitmap: ${displayBitmap.width}x${displayBitmap.height}")
                Image(
                    bitmap = displayBitmap.asImageBitmap(),
                    contentDescription = "Preview",
                    modifier = Modifier
                        .fillMaxSize()
                        .align(Alignment.Center)
                        .graphicsLayer {
                            // Enable hardware acceleration for smoother rendering
                            compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen
                        },
                    contentScale = ContentScale.Fit
                )
            } else {
                // Show message when bitmap is null
                android.util.Log.w("AdjustScreen", "displayBitmap is null!")
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(color = Color.White)
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            "Loading image...",
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            // Clickable background to close adjust sheet when clicking outside
            if (showAdjustSheet) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(5f) // Below slider/carousel but above image
                        .clickable(
                            indication = null,
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                        ) {
                            viewModel.setShowAdjustSheet(false) // Close on outside click
                        }
                )
            }

            // Vertical slider column and bottom carousel - both at same z-level
            if (showAdjustSheet) {
                // Slider column on left
                AdjustSliderColumn(
                    selectedParam = selectedParam,
                    adjustParams = adjustParams,
                    onParamsChanged = { params: AdjustParams ->
                        // Update individual parameters
                        if (params.exposure != adjustParams.exposure) {
                            viewModel.updateExposure(params.exposure)
                        }
                        if (params.brightness != adjustParams.brightness) {
                            viewModel.updateBrightness(params.brightness)
                        }
                        if (params.contrast != adjustParams.contrast) {
                            viewModel.updateContrast(params.contrast)
                        }
                        if (params.highlights != adjustParams.highlights) {
                            viewModel.updateHighlights(params.highlights)
                        }
                        if (params.shadows != adjustParams.shadows) {
                            viewModel.updateShadows(params.shadows)
                        }
                        if (params.texture != adjustParams.texture) {
                            viewModel.updateTexture(params.texture)
                        }
                        if (params.temperature != adjustParams.temperature) {
                            viewModel.updateTemperature(params.temperature)
                        }
                        if (params.saturation != adjustParams.saturation) {
                            viewModel.updateSaturation(params.saturation)
                        }
                        if (params.vibrance != adjustParams.vibrance) {
                            viewModel.updateVibrance(params.vibrance)
                        }
                        if (params.hue != adjustParams.hue) {
                            viewModel.updateHue(params.hue)
                        }
                        if (params.sharpness != adjustParams.sharpness) {
                            viewModel.updateSharpness(params.sharpness)
                        }
                        if (params.toneCurve != adjustParams.toneCurve) {
                            viewModel.updateToneCurve(params.toneCurve)
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxHeight()
                        .padding(bottom = 100.dp) // Push above bottom bar
                        .zIndex(100f) // Higher z-index than bottom bar
                )

                // Horizontal carousel at bottom/left
                AdjustSheetComposable(
                    adjustParams = adjustParams,
                    selectedParam = selectedParam,
                    visibleParameters = visibleParameters,  // Pass filtered parameters
                    onSelectedParamChange = { viewModel.setSelectedParameter(it) },
                    onParamsChanged = { params: AdjustParams ->
                        if (params.exposure != adjustParams.exposure) {
                            viewModel.updateExposure(params.exposure)
                        }
                        if (params.brightness != adjustParams.brightness) {
                            viewModel.updateBrightness(params.brightness)
                        }
                        if (params.contrast != adjustParams.contrast) {
                            viewModel.updateContrast(params.contrast)
                        }
                        if (params.highlights != adjustParams.highlights) {
                            viewModel.updateHighlights(params.highlights)
                        }
                        if (params.shadows != adjustParams.shadows) {
                            viewModel.updateShadows(params.shadows)
                        }
                        if (params.texture != adjustParams.texture) {
                            viewModel.updateTexture(params.texture)
                        }
                        if (params.temperature != adjustParams.temperature) {
                            viewModel.updateTemperature(params.temperature)
                        }
                        if (params.saturation != adjustParams.saturation) {
                            viewModel.updateSaturation(params.saturation)
                        }
                        if (params.vibrance != adjustParams.vibrance) {
                            viewModel.updateVibrance(params.vibrance)
                        }
                        if (params.hue != adjustParams.hue) {
                            viewModel.updateHue(params.hue)
                        }
                        if (params.sharpness != adjustParams.sharpness) {
                            viewModel.updateSharpness(params.sharpness)
                        }
                        if (params.toneCurve != adjustParams.toneCurve) {
                            viewModel.updateToneCurve(params.toneCurve)
                        }
                    },
                    onDismiss = { viewModel.setShowAdjustSheet(false) },
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .zIndex(100f) // Higher z-index than bottom bar
                )
            }

            // Processing indicator - only show when saving, not during live preview
            if (isSaving) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(48.dp)
                )

                // Show "Saving..." text
                Surface(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(top = 80.dp),
                    color = Color.Black.copy(alpha = 0.7f),
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = "Saving...",
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            // Show original indicator
            if (showOriginal) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(16.dp),
                    color = Color.Black.copy(alpha = 0.7f),
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = "Original",
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            // Right side bar with Adjust, Compare, Reset buttons
            AdjustBottomBar(
                onAdjustClick = { viewModel.toggleAdjustSheet() }, // Toggle adjust sheet
                onResetClick = { viewModel.resetParams() },
                onComparePressed = { viewModel.setShowOriginal(true) },
                onCompareReleased = { viewModel.setShowOriginal(false) },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .wrapContentHeight()
                    .zIndex(50f) // Below carousel (100f) but above image
            )
        }
    }
}

/**
 * Right side bar with adjust controls - Classy transparent design
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdjustBottomBar(
    onAdjustClick: () -> Unit,
    onResetClick: () -> Unit,
    onComparePressed: () -> Unit,
    onCompareReleased: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .wrapContentHeight()
            .padding(8.dp)
            .background(
                Color.Black.copy(alpha = 0.15f), // Grey background for the container
                shape = RoundedCornerShape(20.dp)
            )
            .padding(vertical = 12.dp, horizontal = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp), // Close spacing between buttons
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
            // Adjust button
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.width(60.dp) // Consistent width
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .background(
                            Color.White.copy(alpha = 0.2f),
                            shape = CircleShape
                        )
                        .clickable { onAdjustClick() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Tune,
                        contentDescription = "Adjust",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp) // Same size as Compare
                    )
                }
                Text(
                    text = "Adjust",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 9.sp,
                    maxLines = 1
                )
            }

            // Compare button (hold to show original)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.width(60.dp) // Match width with others
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .background(
                            Color.White.copy(alpha = 0.2f),
                            shape = CircleShape
                        )
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = {
                                    onComparePressed()
                                    tryAwaitRelease()
                                    onCompareReleased()
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Compare,
                        contentDescription = "Compare",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp) // Slightly larger to match IconButton appearance
                    )
                }
                Text(
                    text = "Compare",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 9.sp,
                    maxLines = 1
                )
            }

            // Reset button
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.width(60.dp) // Consistent width
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .background(
                            Color.White.copy(alpha = 0.2f),
                            shape = CircleShape
                        )
                        .clickable { onResetClick() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.RestartAlt,
                        contentDescription = "Reset",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp) // Same size as Compare
                    )
                }
                Text(
                    text = "Reset",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 9.sp,
                    maxLines = 1
                )
            }
        }
}

