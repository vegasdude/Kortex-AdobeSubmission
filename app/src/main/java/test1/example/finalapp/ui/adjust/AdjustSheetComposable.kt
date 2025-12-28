package test1.example.finalapp.ui.adjust

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import test1.example.finalapp.component.adjust.*
import java.util.Locale

// Bottom carousel for picking adjustment parameters
// Gallery-style horizontal scrolling with icons at the bottom
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdjustSheetComposable(
    adjustParams: AdjustParams,
    onParamsChanged: (AdjustParams) -> Unit,
    onDismiss: () -> Unit,
    selectedParam: String,
    onSelectedParamChange: (String) -> Unit,
    visibleParameters: List<String>? = null,  // filter which params to show (if provided)
    modifier: Modifier = Modifier
) {
    // Carousel scroll state
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    // All available parameters with their icons
    data class ParameterInfo(val name: String, val icon: ImageVector)
    val allParameters = remember {
        listOf(
            ParameterInfo("Exposure", Icons.Default.WbSunny),
            ParameterInfo("Brightness", Icons.Default.Brightness6),
            ParameterInfo("Contrast", Icons.Default.Contrast),
            ParameterInfo("Highlights", Icons.Default.Highlight),
            ParameterInfo("Shadows", Icons.Default.Nightlight),
            ParameterInfo("Texture", Icons.Default.Texture),
            ParameterInfo("Sharpness", Icons.Default.Details),
            ParameterInfo("Temperature", Icons.Default.Thermostat),
            ParameterInfo("Saturation", Icons.Default.Animation),
            ParameterInfo("Vibrance", Icons.Default.Brush),
            ParameterInfo("Hue", Icons.Default.Palette)
        )
    }

    // Filter to only show certain params if specified
    val parameters = remember(visibleParameters) {
        if (visibleParameters != null && visibleParameters.isNotEmpty()) {
            allParameters.filter { it.name in visibleParameters }
        } else {
            allParameters
        }
    }

    // Jump to selected parameter when opening the sheet
    LaunchedEffect(selectedParam, parameters) {
        val index = parameters.indexOfFirst { it.name == selectedParam }
        if (index >= 0) {
            listState.scrollToItem(index)
        }
    }

    // Auto-select the centered item when user stops scrolling
    LaunchedEffect(Unit) {
        snapshotFlow { listState.isScrollInProgress }.collect { isScrolling ->
            if (!isScrolling && listState.layoutInfo.visibleItemsInfo.isNotEmpty()) {
                // Find the center of the viewport
                val viewportStartOffset = listState.layoutInfo.viewportStartOffset
                val viewportEndOffset = listState.layoutInfo.viewportEndOffset
                val viewportCenter = (viewportStartOffset + viewportEndOffset) / 2

                val centerItem = listState.layoutInfo.visibleItemsInfo.minByOrNull { item ->
                    // Which item is closest to center?
                    val itemCenter = item.offset + (item.size / 2)
                    kotlin.math.abs(itemCenter - viewportCenter)
                }

                centerItem?.let {
                    if (it.index in parameters.indices) {
                        onSelectedParamChange(parameters[it.index].name)
                    }
                }
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .wrapContentHeight()
    ) {
        // Grab actual screen width for proper centering calculations
        val actualScreenWidth = maxWidth

        // Horizontal carousel at bottom with parameter icons
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomStart)
                .padding(bottom = 10.dp), // pushed down closer to bottom
            color = Color.Black.copy(alpha = 0.7f),
            shadowElevation = 0.dp
        ) {
            val density = LocalDensity.current
            val itemWidth = 70.dp
            val itemWidthPx = with(density) { itemWidth.toPx() }
            // Calculate padding to center the selected item
            val screenWidthPx = with(density) { actualScreenWidth.toPx() }
            val sidePadding = (screenWidthPx - itemWidthPx) / 2

            LazyRow(
                state = listState,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(
                    horizontal = with(density) { (sidePadding / density.density).dp },
                    vertical = 10.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(parameters.size) { index ->
                    val param = parameters[index]
                    ParameterCard(
                        icon = param.icon,
                        label = param.name,
                        isSelected = selectedParam == param.name,
                        onClick = {
                            onSelectedParamChange(param.name)
                            coroutineScope.launch {
                                listState.animateScrollToItem(index)
                            }
                        }
                    )
                }
            }
        }
    }
}

// Slim vertical slider column on the left side
// Minimal transparent design with +/- buttons and reset
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdjustSliderColumn(
    selectedParam: String,
    adjustParams: AdjustParams,
    onParamsChanged: (AdjustParams) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .width(60.dp)
            .fillMaxHeight()
            .padding(8.dp)
            .background(
                Color.Black.copy(alpha = 0.15f), // super transparent
                shape = RoundedCornerShape(30.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight(0.95f)
                .width(40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Grab current value and settings for the selected parameter
            val (currentValue, valueRange, defaultValue, stepSize) = when (selectedParam) {
                "Exposure" -> Tuple4(adjustParams.exposure, -2f..2f, 0f, 0.1f)
                "Brightness" -> Tuple4(adjustParams.brightness, -1f..1f, 0f, 0.05f)
                "Contrast" -> Tuple4(adjustParams.contrast, 0f..2f, 1f, 0.05f)
                "Highlights" -> Tuple4(adjustParams.highlights, -1f..1f, 0f, 0.05f)
                "Shadows" -> Tuple4(adjustParams.shadows, -1f..1f, 0f, 0.05f)
                "Texture" -> Tuple4(adjustParams.texture, 0f..2f, 0f, 0.05f)
                "Sharpness" -> Tuple4(adjustParams.sharpness, 0f..4f, 0f, 0.1f)
                "Temperature" -> Tuple4(adjustParams.temperature, -1f..1f, 0f, 0.05f)
                "Saturation" -> Tuple4(adjustParams.saturation, 0f..2f, 1f, 0.05f)
                "Vibrance" -> Tuple4(adjustParams.vibrance, -1f..1f, 0f, 0.05f)
                "Hue" -> Tuple4(adjustParams.hue, -180f..180f, 0f, 5f)
                else -> Tuple4(0f, -1f..1f, 0f, 0.05f)
            }

            // Plus button
            IconButton(
                onClick = {
                    val newValue = (currentValue + stepSize).coerceIn(valueRange.start, valueRange.endInclusive)
                    updateParameter(selectedParam, newValue, adjustParams, onParamsChanged)
                },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    Icons.Default.Add,
                    contentDescription = "Increase",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }

            // Vertical slider - slim version with weight to take remaining space
            Box(
                modifier = Modifier
                    .weight(1f)
                    .width(40.dp)
            ) {
                when (selectedParam) {
                "Exposure" -> VerticalSlider(
                    value = adjustParams.exposure,
                    onValueChange = { onParamsChanged(adjustParams.copy(exposure = it)) },
                    valueRange = -2f..2f,
                    defaultValue = 0f
                )
                "Brightness" -> VerticalSlider(
                    value = adjustParams.brightness,
                    onValueChange = { onParamsChanged(adjustParams.copy(brightness = it)) },
                    valueRange = -1f..1f,
                    defaultValue = 0f
                )
                "Contrast" -> VerticalSlider(
                    value = adjustParams.contrast,
                    onValueChange = { onParamsChanged(adjustParams.copy(contrast = it)) },
                    valueRange = 0f..2f,
                    defaultValue = 1f
                )
                "Highlights" -> VerticalSlider(
                    value = adjustParams.highlights,
                    onValueChange = { onParamsChanged(adjustParams.copy(highlights = it)) },
                    valueRange = -1f..1f,
                    defaultValue = 0f
                )
                "Shadows" -> VerticalSlider(
                    value = adjustParams.shadows,
                    onValueChange = { onParamsChanged(adjustParams.copy(shadows = it)) },
                    valueRange = -1f..1f,
                    defaultValue = 0f
                )
                "Texture" -> VerticalSlider(
                    value = adjustParams.texture,
                    onValueChange = { onParamsChanged(adjustParams.copy(texture = it)) },
                    valueRange = 0f..2f,
                    defaultValue = 0f
                )
                "Sharpness" -> VerticalSlider(
                    value = adjustParams.sharpness,
                    onValueChange = { onParamsChanged(adjustParams.copy(sharpness = it)) },
                    valueRange = 0f..4f,
                    defaultValue = 0f
                )
                "Temperature" -> VerticalSlider(
                    value = adjustParams.temperature,
                    onValueChange = { onParamsChanged(adjustParams.copy(temperature = it)) },
                    valueRange = -1f..1f,
                    defaultValue = 0f
                )
                "Saturation" -> VerticalSlider(
                    value = adjustParams.saturation,
                    onValueChange = { onParamsChanged(adjustParams.copy(saturation = it)) },
                    valueRange = 0f..2f,
                    defaultValue = 1f
                )
                "Vibrance" -> VerticalSlider(
                    value = adjustParams.vibrance,
                    onValueChange = { onParamsChanged(adjustParams.copy(vibrance = it)) },
                    valueRange = -1f..1f,
                    defaultValue = 0f
                )
                "Hue" -> VerticalSlider(
                    value = adjustParams.hue,
                    onValueChange = { onParamsChanged(adjustParams.copy(hue = it)) },
                    valueRange = -180f..180f,
                    defaultValue = 0f
                )
                }
            }

            // Minus button
            IconButton(
                onClick = {
                    val newValue = (currentValue - stepSize).coerceIn(valueRange.start, valueRange.endInclusive)
                    updateParameter(selectedParam, newValue, adjustParams, onParamsChanged)
                },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    Icons.Default.Remove,
                    contentDescription = "Decrease",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }

            // Reset button
            IconButton(
                onClick = {
                    updateParameter(selectedParam, defaultValue, adjustParams, onParamsChanged)
                },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    Icons.Default.RestartAlt,
                    contentDescription = "Reset to default",
                    tint = Color.White.copy(alpha = 0.8f),
                    modifier = Modifier.size(18.dp)
                )
            }

            // Display current value
            Text(
                text = String.format(Locale.US, "%.2f", currentValue),
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.sp
            )
        }
    }
}

// Helper to update the right parameter based on what's selected
private fun updateParameter(
    paramName: String,
    value: Float,
    currentParams: AdjustParams,
    onParamsChanged: (AdjustParams) -> Unit
) {
    val newParams = when (paramName) {
        "Exposure" -> currentParams.copy(exposure = value)
        "Brightness" -> currentParams.copy(brightness = value)
        "Contrast" -> currentParams.copy(contrast = value)
        "Highlights" -> currentParams.copy(highlights = value)
        "Shadows" -> currentParams.copy(shadows = value)
        "Texture" -> currentParams.copy(texture = value)
        "Sharpness" -> currentParams.copy(sharpness = value)
        "Temperature" -> currentParams.copy(temperature = value)
        "Saturation" -> currentParams.copy(saturation = value)
        "Vibrance" -> currentParams.copy(vibrance = value)
        "Hue" -> currentParams.copy(hue = value)
        else -> currentParams
    }
    onParamsChanged(newParams)
}

/**
 * Helper data class for parameter info
 */
private data class Tuple4(
    val value: Float,
    val range: ClosedFloatingPointRange<Float>,
    val default: Float,
    val step: Float
)

/**
 * Vertical slider component - Slim minimal design with thin line and circle point
 * Provides live real-time updates during dragging via onValueChange callback
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VerticalSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    defaultValue: Float,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .width(40.dp),
        contentAlignment = Alignment.Center
    ) {
        // Vertical slider - thin line track with small circle point thumb
        // onValueChange is called continuously during drag for live preview updates
        Slider(
            value = value,
            onValueChange = onValueChange, // Live updates during dragging
            valueRange = valueRange,
            modifier = Modifier
                .fillMaxHeight()
                .graphicsLayer {
                    rotationZ = 270f
                    transformOrigin = TransformOrigin(0f, 0f)
                }
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(
                        Constraints(
                            minWidth = constraints.minHeight,
                            maxWidth = constraints.maxHeight,
                            minHeight = constraints.minWidth,
                            maxHeight = constraints.maxWidth,
                        )
                    )
                    layout(placeable.height, placeable.width) {
                        placeable.place(-placeable.width, 0)
                    }
                },
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = Color.White.copy(alpha = 0.5f),
                inactiveTrackColor = Color.White.copy(alpha = 0.15f)
            ),
            thumb = {
                // Small circle point thumb - shifted by 5dp
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .offset(y = (+3).dp)
                        .background(Color.White, shape = CircleShape)
                )
            },
            track = { sliderState ->
                SliderDefaults.Track(
                    sliderState = sliderState,
                    modifier = Modifier.height(2.dp), // Thin line
                    colors = SliderDefaults.colors(
                        activeTrackColor = Color.White.copy(alpha = 0.5f),
                        inactiveTrackColor = Color.White.copy(alpha = 0.15f)
                    ),
                    drawStopIndicator = null
                )
            }
        )
    }
}

// Individual parameter card in the carousel - scales up when selected
@Composable
private fun ParameterCard(
    icon: ImageVector,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scale by animateDpAsState(
        targetValue = if (isSelected) 56.dp else 46.dp, // Reduced from 64dp/52dp
        animationSpec = tween(durationMillis = 200),
        label = "scale"
    )
    val alpha = if (isSelected) 1f else 0.6f

    Column(
        modifier = modifier
            .width(70.dp) // Reduced from 80dp
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp) // Reduced from 6dp
    ) {
        // Circular icon
        Box(
            modifier = Modifier
                .size(scale)
                .background(
                    color = if (isSelected)
                        Color.White.copy(alpha = 0.3f)
                    else
                        Color.White.copy(alpha = 0.1f),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White.copy(alpha = alpha),
                modifier = Modifier.size(if (isSelected) 28.dp else 24.dp) // Reduced from 32dp/28dp
            )
        }

        // Full name below icon
        Text(
            text = label,
            color = Color.White.copy(alpha = alpha),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            softWrap = false,
            overflow = androidx.compose.ui.text.style.TextOverflow.Visible,
            fontSize = 10.sp // Smaller font to fit longer words like "Temperature"
        )
    }
}

// Reusable horizontal slider with modern white/gray styling
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdjustmentSlider(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    defaultValue: Float,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = Color.White
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Value display
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.White.copy(alpha = 0.1f),
                    modifier = Modifier.padding(end = 4.dp)
                ) {
                    Text(
                        text = String.format(Locale.US, "%.0f", value),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                // Reset button
                IconButton(
                    onClick = { onValueChange(defaultValue) },
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        Icons.Default.RestartAlt,
                        contentDescription = "Reset",
                        tint = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Modern styled slider with white/gray theme
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp),
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = Color.White,
                inactiveTrackColor = Color.Gray.copy(alpha = 0.3f)
            ),
            thumb = {
                // Small circle point thumb - shifted by 5dp horizontally
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .offset(y = 5.dp) // Use y offset for horizontal shift on rotated slider
                        .background(Color.White, shape = CircleShape)
                )
            },
            track = { sliderState ->
                SliderDefaults.Track(
                    sliderState = sliderState,
                    modifier = Modifier.height(3.dp),
                    colors = SliderDefaults.colors(
                        activeTrackColor = Color.White,
                        inactiveTrackColor = Color.Gray.copy(alpha = 0.3f)
                    ),
                    drawStopIndicator = null
                )
            }
        )
    }
}


