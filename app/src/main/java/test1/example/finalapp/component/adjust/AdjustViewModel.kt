package test1.example.finalapp.component.adjust

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import test1.example.finalapp.utils.ImageUtils

// Handles all the adjust/filter logic
// Does live preview updates with debouncing so sliders feel smooth
// Also has undo/redo and before/after comparison
@OptIn(FlowPreview::class)
class AdjustViewModel(private val context: Context) : ViewModel() {

    private val adjustEngine = AdjustEngine(context)

    // Keep the original untouched so we can always reset
    private var _originalBitmap: Bitmap? = null
    val originalBitmap: Bitmap? get() = _originalBitmap

    // Optional mask for only adjusting part of the image
    private var _maskBitmap: Bitmap? = null

    // All the current slider values
    private val _adjustParams = MutableStateFlow(AdjustParams.default())
    val adjustParams: StateFlow<AdjustParams> = _adjustParams.asStateFlow()

    // The preview image that updates as you adjust
    private val _previewBitmap = MutableStateFlow<Bitmap?>(null)
    val previewBitmap: StateFlow<Bitmap?> = _previewBitmap.asStateFlow()

    // Is the engine currently processing?
    private val _isProcessing = MutableStateFlow(false)
    val isProcessing: StateFlow<Boolean> = _isProcessing.asStateFlow()

    // For before/after comparison toggle
    private val _showOriginal = MutableStateFlow(false)
    val showOriginal: StateFlow<Boolean> = _showOriginal.asStateFlow()

    // Remember which slider the user was last touching
    private val _selectedParameter = MutableStateFlow("Exposure")
    val selectedParameter: StateFlow<String> = _selectedParameter.asStateFlow()

    // Is the adjust panel visible?
    private val _showAdjustSheet = MutableStateFlow(true)
    val showAdjustSheet: StateFlow<Boolean> = _showAdjustSheet.asStateFlow()

    // History for undo/redo
    private val undoStack = mutableListOf<AdjustParams>()
    private val redoStack = mutableListOf<AdjustParams>()
    private val maxHistorySize = 20

    // Track the current processing job so we can cancel it
    private var processingJob: Job? = null

    // Sometimes we need to skip a preview update (when bitmap already adjusted)
    private var skipNextPreviewUpdate = false

    init {
        // Watch for parameter changes and update preview
        viewModelScope.launch {
            _adjustParams
                .debounce(10) // tiny 10ms delay makes sliders feel buttery smooth
                .collectLatest { params ->
                    // Skip if we already processed this adjustment
                    if (skipNextPreviewUpdate) {
                        android.util.Log.d("AdjustViewModel", "Skipping preview update - bitmap already adjusted")
                        skipNextPreviewUpdate = false
                        return@collectLatest
                    }

                    // Only update preview if we have an original bitmap
                    if (_originalBitmap != null) {
                        updatePreview(params)
                    }
                }
        }
    }

    /**
     * Set the image to adjust
     */
    fun setImage(uri: Uri) {
        viewModelScope.launch {
            val bitmap = ImageUtils.uriToBitmap(context, uri)
            bitmap?.let {
                _originalBitmap = it
                _previewBitmap.value = it.copy(it.config ?: Bitmap.Config.ARGB_8888, true)
                resetParams()
            }
        }
    }

    /**
     * Set the image to adjust from Bitmap
     */
    fun setImage(bitmap: Bitmap) {
        android.util.Log.d("AdjustViewModel", "setImage called with bitmap: ${bitmap.width}x${bitmap.height}, config: ${bitmap.config}")

        // Validate bitmap
        if (bitmap.width == 0 || bitmap.height == 0) {
            android.util.Log.e("AdjustViewModel", "Invalid bitmap dimensions: ${bitmap.width}x${bitmap.height}")
            return
        }

        _originalBitmap = bitmap
        val copyBitmap = try {
            bitmap.copy(bitmap.config ?: Bitmap.Config.ARGB_8888, true)
        } catch (e: Exception) {
            android.util.Log.e("AdjustViewModel", "Failed to copy bitmap", e)
            // If copy fails, try with ARGB_8888
            bitmap.copy(Bitmap.Config.ARGB_8888, true)
        }

        _previewBitmap.value = copyBitmap
        android.util.Log.d("AdjustViewModel", "Preview bitmap set: ${copyBitmap.width}x${copyBitmap.height}, config: ${copyBitmap.config}")

        // Don't reset params if they were already set (e.g., from API)
        if (_adjustParams.value == AdjustParams.default()) {
            resetParams()
        }
    }

    /**
     * Set mask for selective adjustments
     */
    fun setMask(mask: Bitmap) {
        android.util.Log.d("AdjustViewModel", "setMask called: ${mask.width}x${mask.height}")
        _maskBitmap = mask
        // Trigger preview update with mask
        _adjustParams.value.let { params ->
            if (_originalBitmap != null) {
                updatePreview(params)
            }
        }
    }

    /**
     * Clear mask for selective adjustments (apply adjustments to full image)
     */
    fun clearMask() {
        android.util.Log.d("AdjustViewModel", "clearMask called - adjustments will apply to full image")
        _maskBitmap = null
        // Trigger preview update without mask
        _adjustParams.value.let { params ->
            if (_originalBitmap != null) {
                updatePreview(params)
            }
        }
    }

    /**
     * Set initial parameters (e.g., from API response or saved state)
     * This is used when loading parameters from external source like Retouch API
     * @param skipPreview If true, doesn't trigger preview update (used when bitmap already has adjustments)
     */
    fun setInitialParams(params: AdjustParams, skipPreview: Boolean = false) {
        android.util.Log.d("AdjustViewModel", "setInitialParams called: exposure=${params.exposure}, contrast=${params.contrast}, skipPreview=$skipPreview")

        // Set flag to skip next preview update if bitmap already has adjustments
        if (skipPreview) {
            skipNextPreviewUpdate = true
        }

        _adjustParams.value = params

        // Don't clear undo/redo when setting initial params from API
        // This allows the user to undo back to API suggestions
    }

    /**
     * Update a specific parameter
     */
    fun updateBrightness(value: Float) {
        updateParam { it.copy(brightness = value) }
    }

    fun updateExposure(value: Float) {
        updateParam { it.copy(exposure = value) }
    }

    fun updateContrast(value: Float) {
        updateParam { it.copy(contrast = value) }
    }

    fun updateHighlights(value: Float) {
        updateParam { it.copy(highlights = value) }
    }

    fun updateShadows(value: Float) {
        updateParam { it.copy(shadows = value) }
    }

    fun updateTexture(value: Float) {
        updateParam { it.copy(texture = value) }
    }

    fun updateTemperature(value: Float) {
        updateParam { it.copy(temperature = value) }
    }

    fun updateSaturation(value: Float) {
        updateParam { it.copy(saturation = value) }
    }

    fun updateVibrance(value: Float) {
        updateParam { it.copy(vibrance = value) }
    }

    fun updateHue(value: Float) {
        updateParam { it.copy(hue = value) }
    }

    fun updateSharpness(value: Float) {
        updateParam { it.copy(sharpness = value) }
    }

    fun updateToneCurve(curve: ToneCurveData) {
        updateParam { it.copy(toneCurve = curve) }
    }

    /**
     * Generic parameter update with history tracking
     */
    private fun updateParam(update: (AdjustParams) -> AdjustParams) {
        val oldParams = _adjustParams.value
        val newParams = update(oldParams)

        // Add to undo stack if params changed
        if (oldParams != newParams && oldParams != AdjustParams.default()) {
            addToUndoStack(oldParams)
        }

        _adjustParams.value = newParams
    }

    /**
     * Update preview with current parameters
     * Optimized for smooth real-time updates without loading indicators
     */
    private fun updatePreview(params: AdjustParams) {
        val bitmap = _originalBitmap ?: return

        // Cancel previous job
        processingJob?.cancel()

        processingJob = viewModelScope.launch(kotlinx.coroutines.Dispatchers.Default) {
            // No loading indicator for live preview updates - smoother UX
            try {
                val adjustedBitmap = adjustEngine.applyPreview(bitmap, params)

                if (adjustedBitmap != null) {
                    // If we have a mask, apply selective adjustments
                    val finalBitmap = if (_maskBitmap != null) {
                        android.util.Log.d("AdjustViewModel", "Applying selective preview with mask")
                        ImageUtils.applySelectiveAdjustments(
                            originalBitmap = bitmap,
                            adjustedBitmap = adjustedBitmap,
                            mask = _maskBitmap!!
                        )
                    } else {
                        adjustedBitmap
                    }
                    _previewBitmap.value = finalBitmap
                } else {
                    // Fallback to original if adjustment fails
                    android.util.Log.w("AdjustViewModel", "Adjusted bitmap was null, using original")
                    _previewBitmap.value = bitmap.copy(bitmap.config ?: Bitmap.Config.ARGB_8888, true)
                }
            } catch (e: Exception) {
                android.util.Log.e("AdjustViewModel", "Error in updatePreview", e)
                e.printStackTrace()
                // Fallback to original on error
                _previewBitmap.value = bitmap.copy(bitmap.config ?: Bitmap.Config.ARGB_8888, true)
            }
        }
    }

    /**
     * Reset all parameters to defaults
     */
    fun resetParams() {
        addToUndoStack(_adjustParams.value)
        _adjustParams.value = AdjustParams.default()
        redoStack.clear()
    }

    /**
     * Apply adjustments and export full quality bitmap
     */
    suspend fun exportAdjusted(): Bitmap? {
        val bitmap = _originalBitmap ?: return null
        val params = _adjustParams.value

        _isProcessing.value = true
        return try {
            val adjustedBitmap = adjustEngine.applyExport(bitmap, params)

            // If we have a mask, apply selective adjustments
            if (adjustedBitmap != null && _maskBitmap != null) {
                android.util.Log.d("AdjustViewModel", "Applying selective export with mask")
                ImageUtils.applySelectiveAdjustments(
                    originalBitmap = bitmap,
                    adjustedBitmap = adjustedBitmap,
                    mask = _maskBitmap!!
                )
            } else {
                adjustedBitmap
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        } finally {
            _isProcessing.value = false
        }
    }

    /**
     * Toggle before/after view
     */
    fun setShowOriginal(show: Boolean) {
        _showOriginal.value = show
    }

    /**
     * Set the currently selected parameter (to remember across screen transitions)
     */
    fun setSelectedParameter(parameter: String) {
        _selectedParameter.value = parameter
    }

    /**
     * Toggle adjust sheet visibility
     */
    fun toggleAdjustSheet() {
        _showAdjustSheet.value = !_showAdjustSheet.value
    }

    /**
     * Set adjust sheet visibility
     */
    fun setShowAdjustSheet(show: Boolean) {
        _showAdjustSheet.value = show
    }

    /**
     * Undo last adjustment
     */
    fun undo() {
        if (undoStack.isNotEmpty()) {
            val currentParams = _adjustParams.value
            redoStack.add(currentParams)

            val previousParams = undoStack.removeAt(undoStack.lastIndex)
            _adjustParams.value = previousParams

            // Trim redo stack
            if (redoStack.size > maxHistorySize) {
                redoStack.removeAt(0)
            }
        }
    }

    /**
     * Redo last undone adjustment
     */
    fun redo() {
        if (redoStack.isNotEmpty()) {
            val currentParams = _adjustParams.value
            undoStack.add(currentParams)

            val nextParams = redoStack.removeAt(redoStack.lastIndex)
            _adjustParams.value = nextParams

            // Trim undo stack
            if (undoStack.size > maxHistorySize) {
                undoStack.removeAt(0)
            }
        }
    }

    /**
     * Check if can undo
     */
    fun canUndo(): Boolean = undoStack.isNotEmpty()

    /**
     * Check if can redo
     */
    fun canRedo(): Boolean = redoStack.isNotEmpty()

    /**
     * Add params to undo stack
     */
    private fun addToUndoStack(params: AdjustParams) {
        undoStack.add(params)
        if (undoStack.size > maxHistorySize) {
            undoStack.removeAt(0)
        }
        redoStack.clear()
    }

    /**
     * Apply a preset
     */
    fun applyPreset(preset: AdjustPreset) {
        addToUndoStack(_adjustParams.value)
        _adjustParams.value = when (preset) {
            AdjustPreset.NONE -> AdjustParams.default()
            AdjustPreset.VIVID -> AdjustParams(
                saturation = 1.3f,
                vibrance = 0.2f,
                contrast = 1.1f
            )
            AdjustPreset.DRAMATIC -> AdjustParams(
                contrast = 1.4f,
                shadows = -0.2f,
                highlights = -0.1f,
                saturation = 1.2f
            )
            AdjustPreset.VINTAGE -> AdjustParams(
                temperature = 0.2f,
                saturation = 0.8f,
                contrast = 0.9f,
                toneCurve = ToneCurveData.vintagePreset()
            )
            AdjustPreset.BLACK_WHITE -> AdjustParams(
                saturation = 0f,
                contrast = 1.2f
            )
            AdjustPreset.COOL_TONE -> AdjustParams(
                temperature = -0.3f,
                toneCurve = ToneCurveData.coolTonePreset()
            )
            AdjustPreset.WARM_TONE -> AdjustParams(
                temperature = 0.3f,
                toneCurve = ToneCurveData.warmTonePreset()
            )
        }
    }

    /**
     * Get current adjustment summary
     */
    fun getAdjustmentSummary(): String {
        return _adjustParams.value.toReadableString()
    }

    override fun onCleared() {
        super.onCleared()
        adjustEngine.release()
        _originalBitmap?.recycle()
        _previewBitmap.value?.recycle()
    }
}

/**
 * Preset adjustment configurations
 */
enum class AdjustPreset {
    NONE,
    VIVID,
    DRAMATIC,
    VINTAGE,
    BLACK_WHITE,
    COOL_TONE,
    WARM_TONE
}

