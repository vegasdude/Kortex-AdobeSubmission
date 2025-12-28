package test1.example.finalapp

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import test1.example.finalapp.utils.AIWatermarkHelper
import test1.example.finalapp.utils.ImageUtils
import test1.example.finalapp.View.components.RotationState
import test1.example.finalapp.ml.AutoEnhanceExecutor
import test1.example.finalapp.data.model.AdjustState
import test1.example.finalapp.data.model.RetouchResult
import test1.example.finalapp.data.repository.RetouchRepository
import test1.example.finalapp.component.adjust.AdjustParams
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.FileOutputStream

class PhotoEditorViewModel : ViewModel() {
    var currentImageUri by mutableStateOf<Uri?>(null)
        private set

    var isSidePanelExpanded by mutableStateOf(false)
        private set

    var aiPrompt by mutableStateOf("")

    // For the AI chat feature - keeping track of the conversation
    data class ChatMessage(
        val text: String,
        val isUser: Boolean,
        val timestamp: Long = System.currentTimeMillis()
    )

    // We keep separate chat histories for instruction mode vs reference mode
    private var instructionChatMessages by mutableStateOf<List<ChatMessage>>(emptyList())
    private var referenceChatMessages by mutableStateOf<List<ChatMessage>>(emptyList())

    // Returns whichever chat is currently active based on the mode
    val chatMessages: List<ChatMessage>
        get() = if (_retouchMode == "instruction") instructionChatMessages else referenceChatMessages

    // Is the mic actively listening?
    var isListening by mutableStateOf(false)
        private set

    // When user picks a reference image for style transfer
    var referenceImageUri by mutableStateOf<Uri?>(null)
        private set

    // --- API stuff for the retouch features ---
    private var retouchRepository: RetouchRepository? = null

    // State for the adjust sliders
    private val _adjustState = MutableStateFlow(AdjustState())
    val adjustState: StateFlow<AdjustState> = _adjustState.asStateFlow()

    // Which retouch mode we're in: "reference", "instruction", or empty string for none
    private var _retouchMode by mutableStateOf("")
    val retouchMode: String
        get() = _retouchMode

    // Is the AI Retouch panel expanded?
    var isInstructionExpanded by mutableStateOf(false)
        private set

    // N and T sliders for AI Retouch (between 1 and 3)
    var instructionN by mutableStateOf(2)
        private set

    var instructionT by mutableStateOf(2)
        private set

    // Holds the result from the retouch API
    var retouchResult by mutableStateOf<RetouchResult>(RetouchResult.Loading)
        private set

    // Is the retouch operation currently running?
    var isRetouchingInProgress by mutableStateOf(false)
        private set

    // Which parameter changed the most from the API response
    var mostAlteredParameter by mutableStateOf<String?>(null)
        private set

    // Which adjust parameters to actually show (filtered by impact)
    var visibleAdjustParameters by mutableStateOf<List<String>>(emptyList())
        private set

    // Everything related to cropping
    private var _isCropMode by mutableStateOf(false)

    private var _cropRect by mutableStateOf<RectF?>(null)

    // Rotation stuff
    var rotationState by mutableStateOf(RotationState())
        private set

    var isRotationMode by mutableStateOf(false)
        private set

    // For visible watermarks
    var isWatermarkMode by mutableStateOf(false)
        private set

    // For hidden LSB watermarks
    var isLSBWatermarkMode by mutableStateOf(false)
        private set

    // Need to remember if we added an LSB watermark (PNG export only)
    var hasLSBWatermark by mutableStateOf(false)
        private set

    var watermarkText by mutableStateOf("")

    var watermarkOpacity by mutableFloatStateOf(0.7f)

    // Are we in the adjust screen?
    var isAdjustMode by mutableStateOf(false)
        private set

    var watermarkFontSize by mutableFloatStateOf(24f)

    var selectedFont by mutableStateOf("Default")

    // Keep the clean version before watermark was added
    var originalImageWithoutWatermark by mutableStateOf<Uri?>(null)
        private set

    // Does this image currently have a watermark on it?
    var hasWatermark by mutableStateOf(false)
        private set

    // Text sticker editing
    var isTextEditingMode by mutableStateOf(false)
        private set

    var textStickers by mutableStateOf<List<test1.example.finalapp.View.components.TextSticker>>(emptyList())
        private set

    var selectedTextSticker by mutableStateOf<test1.example.finalapp.View.components.TextSticker?>(null)
        private set

    // Remember the canvas size when text was added (for scaling later)
    var textCanvasViewWidth by mutableFloatStateOf(800f)
        private set

    var textCanvasViewHeight by mutableFloatStateOf(600f)
        private set

    // Object selection with EdgeSAM
    var isObjectSelectionMode by mutableStateOf(false)
        private set

    var isProcessingImage by mutableStateOf(false)
        private set

    var statusMessage by mutableStateOf("")
        private set

    var segmentedMaskBitmap by mutableStateOf<Bitmap?>(null)
        private set

    // Manual mask refinement with brush
    var isManualMaskPaintMode by mutableStateOf(false)
        private set

    var manualPaintedMask by mutableStateOf<Bitmap?>(null)
        private set

    // Keep a backup in case user wants to cancel their brush strokes
    private var originalMaskBackup: Bitmap? = null

    var paintBrushSize by mutableStateOf(50f)
        private set

    // Apply adjustments only to selected area?
    var isSelectiveAdjustMode by mutableStateOf(false)
        private set

    var selectiveAdjustMask by mutableStateOf<Bitmap?>(null)
        private set

    // Inpainting/object removal mode
    var isInpaintingMode by mutableStateOf(false)
        private set

    // Show loading spinner in the inpainting toolbar?
    var isInitialInpaintingLoad by mutableStateOf(false)
        private set

    // Selection Type: Point or Box or None
    var inpaintingSelectionMode by mutableStateOf(InpaintingSelectionMode.POINT)

    // Background Removal State (matching inpainting pattern)
    var isBgRemovalMode by mutableStateOf(false)
        private set

    // Track if we're in initial BG removal load (for loading indicator)
    var isInitialBgRemovalLoad by mutableStateOf(false)
        private set

    // Selection Mode for Background Removal (matches inpainting)
    enum class BgRemovalSelectionMode { POINT, BOX, NONE }

    var bgRemovalSelectionMode by mutableStateOf(BgRemovalSelectionMode.POINT)

    // Mask for background removal (will be displayed as green overlay)
    var bgRemovalMaskBitmap by mutableStateOf<Bitmap?>(null)
        private set

    // Manual mask painting state for background removal
    var isBgRemovalManualPaintMode by mutableStateOf(false)
        private set

    var bgRemovalManualPaintedMask by mutableStateOf<Bitmap?>(null)
        private set

    // Backup of original BG removal mask before manual painting (for discarding changes)
    private var bgRemovalMaskBackup: Bitmap? = null

    // For background merging later
    var transparentSubjectBitmap by mutableStateOf<Bitmap?>(null)
        private set

    var previewBackgroundBitmap by mutableStateOf<Bitmap?>(null)
        private set

    var currentBackgroundUri by mutableStateOf<Uri?>(null)

    // Move Object Mode State
    var isMoveObjectMode by mutableStateOf(false)
        private set

    // Selection Mode for Move Object (matches background removal)
    enum class MoveObjectSelectionMode { POINT, BOX, NONE }

    var moveObjectSelectionMode by mutableStateOf(MoveObjectSelectionMode.POINT)
        private set

    var extractedObjectBitmap by mutableStateOf<Bitmap?>(null)
        private set
    var backgroundForMoveMode by mutableStateOf<Bitmap?>(null) // The clean background (after LaMa)
        private set

    // Manual mask painting state for move object
    var isMoveObjectManualPaintMode by mutableStateOf(false)
        private set

    var moveObjectManualPaintedMask by mutableStateOf<Bitmap?>(null)
        private set

    // Backup of original Move Object mask before manual painting (for discarding changes)
    private var moveObjectMaskBackup: Bitmap? = null

    // ZIM Executor and encoder result
    private var zimExecutor: ZimExecutor? = null
    private var encoderResult: ZimExecutor.EncoderResult? = null

    // LaMa Executor for inpainting
    private var lamaExecutor: LamaExecutor? = null

    // Auto Enhance Executor for AI-powered enhancement
    private var autoEnhanceExecutor: AutoEnhanceExecutor? = null

    // Cloud Edit Repository for generative AI features
    private var cloudEditRepository: test1.example.finalapp.data.repository.CloudEditRepository? = null

    // Store original image dimensions
    var originalImageWidth: Int = 0
        private set
    var originalImageHeight: Int = 0
        private set

    // History for undo/redo functionality
    private val imageHistory = mutableListOf<Uri?>()
    private var currentHistoryIndex = -1

    // Job to clear status messages after a delay
    private var clearStatusJob: Job? = null

    // Stored context for operations that need it
    private var storedContext: Context? = null

    enum class InpaintingSelectionMode { NONE, POINT, BOX }

    fun initializeZimExecutor(context: Context) {
        if (zimExecutor == null) {
            zimExecutor = ZimExecutor(context)
        }
    }

    fun setImage(uri: Uri) {
        currentImageUri = uri
        addToHistory(uri)

        // If this is a fresh image (not from watermark application), store as original
        if (!hasWatermark) {
            originalImageWithoutWatermark = uri
        }

        // Reset states
        statusMessage = ""

        // Clear all mask-related states when loading a new image
        clearAllMaskStates()
    }

    fun startObjectSelection(context: Context) {
        if (currentImageUri == null) {
            statusMessage = "Please upload an image first"
            return
        }

        if (zimExecutor == null) {
            initializeZimExecutor(context)
        }

        // Close other modes
        setCropMode(false)
        isRotationMode = false
        isWatermarkMode = false
        isTextEditingMode = false
        isAdjustMode = false

        isObjectSelectionMode = true
        isProcessingImage = true
        statusMessage = "Processing image..."

        // Run encoder in background immediately
        viewModelScope.launch {
            runEncoderForCurrentImage(context)
        }
    }

    private suspend fun runEncoderForCurrentImage(context: Context, isInpaintingFlow: Boolean = false) {
        withContext(Dispatchers.IO) {
            try {
                // Use original image without watermark if available, otherwise use current image
                val imageUri = if (hasWatermark && originalImageWithoutWatermark != null) {
                    originalImageWithoutWatermark
                } else {
                    currentImageUri
                }

                imageUri?.let { uri ->
                    val bitmap = ImageUtils.uriToBitmap(context, uri)
                    bitmap?.let {
                        // Store original dimensions before processing
                        originalImageWidth = it.width
                        originalImageHeight = it.height

                        encoderResult = zimExecutor?.runEncoder(it)
                        withContext(Dispatchers.Main) {
                            // Show different message based on context
                            statusMessage = if (isInpaintingFlow) {
                                "Tap on object to select"
                            } else {
                                "Ready! Click on the object to segment it"
                            }
                            isProcessingImage = false
                        }
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    statusMessage = "Error processing image: ${e.message}"
                    isProcessingImage = false
                    isObjectSelectionMode = false
                    if (isInpaintingFlow) {
                        isInpaintingMode = false
                    }
                }
                e.printStackTrace()
            }
        }
    }

    fun onImageClick(clickX: Float, clickY: Float, imageWidth: Float, imageHeight: Float, context: Context) {
        if (!isObjectSelectionMode || encoderResult == null) {
            return
        }

        storedContext = context
        viewModelScope.launch {
            runDecoderWithClick(clickX, clickY, imageWidth, imageHeight)
        }
    }

    private suspend fun runDecoderWithClick(clickX: Float, clickY: Float, imageWidth: Float, imageHeight: Float) {
        withContext(Dispatchers.IO) {
            try {
                isProcessingImage = true
                statusMessage = "Segmenting object..."

                encoderResult?.let { encResult ->
                    // Transform from display coordinates to original image coordinates
                    // imageWidth/imageHeight = displayed image size on screen
                    // encResult.originalWidth/originalHeight = actual image dimensions
                    val scaleX = encResult.originalWidth.toFloat() / imageWidth
                    val scaleY = encResult.originalHeight.toFloat() / imageHeight

                    val originalImageClickX = clickX * scaleX
                    val originalImageClickY = clickY * scaleY

                    android.util.Log.d("PhotoEditor", "Display click: ($clickX, $clickY) in ${imageWidth}x${imageHeight}")
                    android.util.Log.d("PhotoEditor", "Original click: ($originalImageClickX, $originalImageClickY) in ${encResult.originalWidth}x${encResult.originalHeight}")

                    // Pass coordinates in original image space - runDecoder handles model transformation
                    val maskBitmap = zimExecutor?.runDecoder(
                        encResult,
                        originalImageClickX,
                        originalImageClickY
                    )

                    withContext(Dispatchers.Main) {
                        segmentedMaskBitmap = maskBitmap

                        // Show completion message
                        if (isMoveObjectMode) {
                            showTemporaryStatus("Object selected! Click Extract Object to continue")
                        } else {
                            showTemporaryStatus("Object segmented! Click again to segment another object")
                        }

                        isProcessingImage = false
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("PhotoEditorViewModel", "Error in runDecoderWithClick", e)
                withContext(Dispatchers.Main) {
                    val errorMsg = when {
                        e.message != null -> e.message
                        e.cause?.message != null -> e.cause?.message
                        else -> "${e.javaClass.simpleName}: ${e.toString()}"
                    }
                    statusMessage = "Error: $errorMsg"
                    isProcessingImage = false
                }
                e.printStackTrace()
            }
        }
    }

    fun cancelObjectSelection() {
        isObjectSelectionMode = false
        statusMessage = ""
        // Cancel any pending status clear job
        clearStatusJob?.cancel()
        segmentedMaskBitmap = null
    }

    // Initialize Inpainting (Starts EdgeSAM Encoder)
    fun startInpaintingMode(context: Context) {
        if (currentImageUri == null) return

        // 1. Set status immediately and start processing
        isInpaintingMode = true
        isProcessingImage = true
        isInitialInpaintingLoad = true  // Flag initial loading phase
        statusMessage = "Loading AI Model..."

        // 2. Clear other modes and previous state
        setCropMode(false)
        exitRotationMode()
        cancelObjectSelection()
        exitWatermarkMode()
        exitTextEditingMode()
        isAdjustMode = false

        // Clear any previous manual painting state
        isManualMaskPaintMode = false
        manualPaintedMask = null

        // 3. Start processing immediately in background
        viewModelScope.launch(Dispatchers.IO) {
            try {
                // Load LaMa model
                if (lamaExecutor == null) {
                    // This heavy lifting (File Copy + Model Load) now happens in background
                    lamaExecutor = LamaExecutor(context)
                }

                // Update status
                withContext(Dispatchers.Main) {
                    statusMessage = "Processing image..."
                }

                // Initialize ZimExecutor if needed
                if (zimExecutor == null) {
                    withContext(Dispatchers.Main) {
                        initializeZimExecutor(context)
                    }
                }

                // Use original image without watermark if available
                val imageUri = if (hasWatermark && originalImageWithoutWatermark != null) {
                    originalImageWithoutWatermark
                } else {
                    currentImageUri
                }

                // Process the image with EdgeSAM encoder
                imageUri?.let { uri ->
                    val bitmap = ImageUtils.uriToBitmap(context, uri)
                    bitmap?.let {
                        // Store original dimensions
                        originalImageWidth = it.width
                        originalImageHeight = it.height

                        // Run encoder
                        encoderResult = zimExecutor?.runEncoder(it)

                        // Processing complete - NOW enable object selection mode and ready for user input
                        withContext(Dispatchers.Main) {
                            isObjectSelectionMode = true  // Enable AFTER encoder completes
                            isProcessingImage = false
                            isInitialInpaintingLoad = false  // Initial loading complete
                            statusMessage = "Tap on object to select"
                            inpaintingSelectionMode = InpaintingSelectionMode.POINT
                        }
                    }
                }

            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    isProcessingImage = false
                    isInitialInpaintingLoad = false
                    isInpaintingMode = false
                    statusMessage = "Error loading model: ${e.message}"
                }
            }
        }
    }


    fun setSelectionMode(mode: InpaintingSelectionMode) {
        inpaintingSelectionMode = mode
        segmentedMaskBitmap = null // Clear previous mask

        // Clear manual mask painting state when starting new selection
        isManualMaskPaintMode = false
        manualPaintedMask = null

        statusMessage = when (mode) {
            InpaintingSelectionMode.POINT -> "Tap on object to select"
            InpaintingSelectionMode.BOX -> "Drag box around object"
            InpaintingSelectionMode.NONE -> "Select a mode to begin"
        }
    }

    // Handle Box Selection
    fun onImageBox(rect: RectF, imageWidth: Float, imageHeight: Float) {
        if (!isInpaintingMode || encoderResult == null) return

        viewModelScope.launch(Dispatchers.IO) {
            try {
                isProcessingImage = true
                statusMessage = "Generating mask..."

                encoderResult?.let { encResult ->
                    // Scale screen rect to original image coords
                    val scaleX = encResult.originalWidth.toFloat() / imageWidth
                    val scaleY = encResult.originalHeight.toFloat() / imageHeight

                    val originalRect = RectF(
                        rect.left * scaleX,
                        rect.top * scaleY,
                        rect.right * scaleX,
                        rect.bottom * scaleY
                    )

                    android.util.Log.d("PhotoEditor", "Box selection: screen rect=$rect, original rect=$originalRect")

                    val maskBitmap = zimExecutor?.runDecoder(encResult, originalRect)

                    withContext(Dispatchers.Main) {
                        segmentedMaskBitmap = maskBitmap
                        isProcessingImage = false
                        statusMessage = "Mask generated. Click Apply to remove object."
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("PhotoEditorViewModel", "Error in onImageBox", e)
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    statusMessage = "Error generating mask: ${e.message}"
                    isProcessingImage = false
                }
            }
        }
    }

    // Execute LaMa Inpainting
    fun applyInpainting(context: Context) {
        val mask = segmentedMaskBitmap ?: run {
            statusMessage = "Please select an object first"
            return
        }
        val uri = currentImageUri ?: return

        isProcessingImage = true
        statusMessage = "Object removal (this may take a moment)..."

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val originalBitmap = ImageUtils.uriToBitmap(context, uri)
                if (originalBitmap != null) {
                    val result = lamaExecutor?.runInpainting(originalBitmap, mask)

                    if (result != null) {
                        // Save Result as PNG to preserve LSB watermark
                        val fileName = "inpainted_${System.currentTimeMillis()}.png"
                        val file = File(context.cacheDir, fileName)
                        FileOutputStream(file).use { out ->
                            result.compress(Bitmap.CompressFormat.PNG, 100, out)
                        }

                        // Verify watermark persisted
                        android.util.Log.d("AIWatermark", "Inpainting - Watermark check: ${AIWatermarkHelper.hasAIWatermark(result)}")

                        val newUri = Uri.fromFile(file)

                        withContext(Dispatchers.Main) {
                            // Update Current Image
                            // Handle watermark preservation if needed
                            if (hasWatermark && originalImageWithoutWatermark != null) {
                                originalImageWithoutWatermark = newUri
                                // Re-apply watermark logic here if strictly needed,
                                // for now just showing the inpainted result
                            }
                            setImage(newUri)

                            // Exit Mode
                            isInpaintingMode = false
                            segmentedMaskBitmap = null
                            isProcessingImage = false

                            // Clear manual mask painting state
                            isManualMaskPaintMode = false
                            manualPaintedMask = null

                            // Clear status after delay
                            showTemporaryStatus("Object removed successfully!")
                        }
                    } else {
                        withContext(Dispatchers.Main) {
                            statusMessage = "Inpainting failed: no result returned"
                            isProcessingImage = false
                        }
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        statusMessage = "Failed to load image"
                        isProcessingImage = false
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("PhotoEditorViewModel", "Error in applyInpainting", e)
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    isProcessingImage = false
                    statusMessage = "Error: ${e.message}"
                }
            }
        }
    }

    fun exitInpaintingMode() {
        isInpaintingMode = false
        isInitialInpaintingLoad = false
        segmentedMaskBitmap = null
        isManualMaskPaintMode = false
        manualPaintedMask = null
        cancelObjectSelection()
    }

    // Manual Mask Painting Functions
    fun startManualMaskPainting() {
        isManualMaskPaintMode = true
        // Save backup of original mask for cancel operation
        originalMaskBackup = segmentedMaskBitmap?.copy(Bitmap.Config.ARGB_8888, true)
        // Initialize manual mask if not exists - create a copy of the current mask or blank
        if (manualPaintedMask == null && segmentedMaskBitmap != null) {
            manualPaintedMask = segmentedMaskBitmap!!.copy(Bitmap.Config.ARGB_8888, true)
        } else if (manualPaintedMask == null && originalImageWidth > 0 && originalImageHeight > 0) {
            // Create blank mask if no SAM mask exists
            manualPaintedMask = Bitmap.createBitmap(originalImageWidth, originalImageHeight, Bitmap.Config.ARGB_8888)
        }
        statusMessage = "Paint on the mask to refine it"
    }

    fun exitManualMaskPainting() {
        isManualMaskPaintMode = false
        originalMaskBackup = null // Clear backup since changes are being kept
        statusMessage = "Mask refined. Click Apply to remove object."
    }

    fun cancelManualMaskPainting() {
        isManualMaskPaintMode = false
        // Restore original mask from backup to discard changes
        segmentedMaskBitmap = originalMaskBackup?.copy(Bitmap.Config.ARGB_8888, true)
        manualPaintedMask = null
        originalMaskBackup = null // Clear backup
        statusMessage = if (segmentedMaskBitmap != null) {
            "Mask generated. Click Apply to remove object."
        } else {
            "Select a mode to begin"
        }
    }

    fun updatePaintBrushSize(size: Float) {
        paintBrushSize = size.coerceIn(10f, 200f)
    }

    fun applyManualMask(paintedMask: Bitmap) {
        // Merge the painted mask with the original SAM mask
        manualPaintedMask = paintedMask
        segmentedMaskBitmap = paintedMask
    }

    fun clearManualMask() {
        if (originalImageWidth > 0 && originalImageHeight > 0) {
            manualPaintedMask = Bitmap.createBitmap(originalImageWidth, originalImageHeight, Bitmap.Config.ARGB_8888)
        }
    }

    // Background Removal Manual Mask Painting Functions
    fun startBgRemovalManualMaskPainting() {
        isBgRemovalManualPaintMode = true
        // Save backup of original mask for cancel operation
        bgRemovalMaskBackup = bgRemovalMaskBitmap?.copy(Bitmap.Config.ARGB_8888, true)
        // Initialize manual mask if not exists - create a copy of the current mask or blank
        if (bgRemovalManualPaintedMask == null && bgRemovalMaskBitmap != null) {
            bgRemovalManualPaintedMask = bgRemovalMaskBitmap!!.copy(Bitmap.Config.ARGB_8888, true)
        } else if (bgRemovalManualPaintedMask == null && originalImageWidth > 0 && originalImageHeight > 0) {
            // Create blank mask if no SAM mask exists
            bgRemovalManualPaintedMask = Bitmap.createBitmap(originalImageWidth, originalImageHeight, Bitmap.Config.ARGB_8888)
        }
        statusMessage = "Paint on the mask to refine it"
    }

    fun exitBgRemovalManualMaskPainting() {
        isBgRemovalManualPaintMode = false
        bgRemovalMaskBackup = null // Clear backup since changes are being kept
        statusMessage = "Mask refined. Click Apply to remove background."
    }

    fun cancelBgRemovalManualMaskPainting() {
        isBgRemovalManualPaintMode = false
        // Restore original mask from backup to discard changes
        bgRemovalMaskBitmap = bgRemovalMaskBackup?.copy(Bitmap.Config.ARGB_8888, true)
        bgRemovalManualPaintedMask = null
        bgRemovalMaskBackup = null // Clear backup
        statusMessage = if (bgRemovalMaskBitmap != null) {
            "Mask generated. Click Apply to remove background."
        } else {
            "Select a mode to begin"
        }
    }

    fun applyBgRemovalManualMask(paintedMask: Bitmap) {
        // Merge the painted mask with the original SAM mask
        bgRemovalManualPaintedMask = paintedMask
        bgRemovalMaskBitmap = paintedMask
    }

    fun toggleSidePanel() {
        isSidePanelExpanded = !isSidePanelExpanded
    }

    private fun addToHistory(uri: Uri?) {
        // Remove any history after current index
        while (imageHistory.size > currentHistoryIndex + 1) {
            imageHistory.removeAt(imageHistory.lastIndex)
        }

        imageHistory.add(uri)
        currentHistoryIndex = imageHistory.lastIndex
    }

    fun canUndo(): Boolean = currentHistoryIndex > 0

    fun canRedo(): Boolean = currentHistoryIndex < imageHistory.lastIndex

    fun undo() {
        if (canUndo()) {
            currentHistoryIndex--
            currentImageUri = imageHistory[currentHistoryIndex]

            // Clear all mask-related states when undoing to prevent mask persistence
            clearAllMaskStates()
        }
    }

    fun redo() {
        if (canRedo()) {
            currentHistoryIndex++
            currentImageUri = imageHistory[currentHistoryIndex]

            // Clear all mask-related states when redoing to prevent mask persistence
            clearAllMaskStates()
        }
    }

    /**
     * Clear all mask-related states to prevent mask persistence across images
     */
    private fun clearAllMaskStates() {
        // Sectional edits masks
        selectiveAdjustMask = null
        isSelectiveAdjustMode = false
        manualPaintedMask = null
        originalMaskBackup = null
        isManualMaskPaintMode = false

        // Background removal masks
        bgRemovalMaskBitmap = null
        bgRemovalManualPaintedMask = null
        isBgRemovalManualPaintMode = false
        bgRemovalMaskBackup = null

        // Move object masks
        moveObjectManualPaintedMask = null
        isMoveObjectManualPaintMode = false
        moveObjectMaskBackup = null

        // Object selection states
        segmentedMaskBitmap = null
        encoderResult = null
        isObjectSelectionMode = false
    }

    fun setCropMode(enabled: Boolean) {
        _isCropMode = enabled
        if (!enabled) {
            _cropRect = null
        }
    }

    // Rotation management functions
    fun startRotationMode() {
        isRotationMode = true
        // Close other modes
        setCropMode(false)
        cancelObjectSelection()
        isAdjustMode = false
        isWatermarkMode = false
        isTextEditingMode = false
    }

    // Adjust mode management functions
    fun startAdjustMode() {
        isAdjustMode = true
        // Clear any previous selective adjust state when entering normal adjust mode
        isSelectiveAdjustMode = false
        selectiveAdjustMask = null
        // Close other modes
        setCropMode(false)
        cancelObjectSelection()
        isRotationMode = false
        isWatermarkMode = false
        isTextEditingMode = false
    }

    fun startSelectiveAdjustMode() {
        // Copy the current segmented mask for selective adjustments
        selectiveAdjustMask = segmentedMaskBitmap?.copy(Bitmap.Config.ARGB_8888, false)
        isSelectiveAdjustMode = true

        // Now start adjust mode (which will clear object selection)
        isAdjustMode = true
        setCropMode(false)
        cancelObjectSelection()
        isRotationMode = false
        isWatermarkMode = false
        isTextEditingMode = false
    }

    fun exitAdjustMode(shouldResetState: Boolean = true) {
        isAdjustMode = false
        // Clear selective adjust state when exiting (e.g., when cancelling)
        isSelectiveAdjustMode = false
        selectiveAdjustMask = null
        // Only reset adjust state when canceling, not when saving
        if (shouldResetState) {
            resetAdjustState()
        }
        // Clear visible parameters filter
        visibleAdjustParameters = emptyList()
    }

    /**
     * Helper function to preserve AI watermark through manual edits.
     * Checks if the original image has AI watermark and adds it to the edited bitmap.
     */
    private fun preserveAIWatermark(context: Context, editedBitmap: Bitmap): Bitmap {
        // Check if the current image has AI watermark
        val currentBitmap = currentImageUri?.let { ImageUtils.uriToBitmap(context, it) }
        if (currentBitmap != null && AIWatermarkHelper.hasAIWatermark(currentBitmap)) {
            android.util.Log.d("AIWatermark", "Preserving AI watermark through manual edit")
            return AIWatermarkHelper.addAIWatermark(editedBitmap)
        }
        return editedBitmap
    }

    fun applyAdjust(context: Context, adjustedBitmap: Bitmap): Uri? {
        return try {
            // If we're in selective adjust mode, blend the adjusted bitmap with the original using the mask
            val tempBitmap = if (isSelectiveAdjustMode && selectiveAdjustMask != null) {
                // Get the original bitmap
                val originalBitmap = currentImageUri?.let { ImageUtils.uriToBitmap(context, it) }
                if (originalBitmap != null) {
                    // Apply selective adjustments using the mask
                    ImageUtils.applySelectiveAdjustments(
                        originalBitmap = originalBitmap,
                        adjustedBitmap = adjustedBitmap,
                        mask = selectiveAdjustMask!!
                    )
                } else {
                    adjustedBitmap
                }
            } else {
                adjustedBitmap
            }

            // Preserve AI watermark through manual edit
            val finalBitmap = preserveAIWatermark(context, tempBitmap)

            val fileName = "adjusted_image_${System.currentTimeMillis()}.png"
            val file = File(context.cacheDir, fileName)

            FileOutputStream(file).use { out ->
                finalBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }

            val newUri = Uri.fromFile(file)
            currentImageUri = newUri
            addToHistory(newUri)

            // If we previously had a watermark, update the base image to include these adjustments
            // This ensures adjustments are preserved when re-applying watermarks
            if (hasWatermark) {
                originalImageWithoutWatermark = newUri
            }

            // Clear selective adjust state after applying
            isSelectiveAdjustMode = false
            selectiveAdjustMask = null

            // Reset adjust state to defaults since bitmap now has adjustments baked in
            // The bitmap is the new baseline, so parameters should reset to "no change"
            android.util.Log.d("PhotoEditorViewModel", "Resetting adjust state to defaults after applying adjustments")
            resetAdjustState()
            android.util.Log.d("PhotoEditorViewModel", "State after reset: exposure=${_adjustState.value.exposure}, brightness=${_adjustState.value.brightness}")

            // Exit adjust mode
            exitAdjustMode(shouldResetState = false) // State already reset above

            newUri
        } catch (e: Exception) {
            e.printStackTrace()
            // On error, reset state since we're canceling
            exitAdjustMode(shouldResetState = true)
            null
        }
    }

    fun exitRotationMode() {
        isRotationMode = false
    }

    fun updateRotationState(newState: RotationState) {
        rotationState = newState
    }

    fun applyRotation(context: Context): Uri? {
        return currentImageUri?.let { uri ->
            try {
                val originalBitmap = ImageUtils.uriToBitmap(context, uri)
                originalBitmap?.let { bitmap ->
                    val rotatedBitmap = ImageUtils.applyRotationAndFlips(
                        bitmap,
                        rotationState.rotation,
                        rotationState.flipHorizontal,
                        rotationState.flipVertical
                    )

                    // Preserve AI watermark through rotation
                    val watermarkPreservedBitmap = preserveAIWatermark(context, rotatedBitmap)

                    val fileName = "rotated_image_${System.currentTimeMillis()}.png"
                    val file = File(context.cacheDir, fileName)

                    FileOutputStream(file).use { out ->
                        watermarkPreservedBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                    }

                    val newUri = Uri.fromFile(file)

                    // Handle watermark repositioning after rotation
                    if (hasWatermark && originalImageWithoutWatermark != null) {
                        // Also rotate the original image without watermark
                        val originalBitmapNoWatermark = ImageUtils.uriToBitmap(context, originalImageWithoutWatermark!!)
                        originalBitmapNoWatermark?.let { originalBitmap ->
                            val rotatedOriginalBitmap = ImageUtils.applyRotationAndFlips(
                                originalBitmap,
                                rotationState.rotation,
                                rotationState.flipHorizontal,
                                rotationState.flipVertical
                            )

                            // Save the rotated original without watermark
                            val originalFileName = "rotated_original_${System.currentTimeMillis()}.jpg"
                            val originalFile = File(context.cacheDir, originalFileName)

                            FileOutputStream(originalFile).use { out ->
                                rotatedOriginalBitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
                            }

                            originalImageWithoutWatermark = Uri.fromFile(originalFile)

                            // Re-apply watermark to the rotated image with bottom-right positioning
                            val watermarkedBitmap = ImageUtils.addWatermark(
                                rotatedOriginalBitmap,
                                watermarkText,
                                watermarkOpacity,
                                watermarkFontSize,
                                selectedFont
                            )

                            val watermarkedFileName = "rotated_watermarked_image_${System.currentTimeMillis()}.jpg"
                            val watermarkedFile = File(context.cacheDir, watermarkedFileName)

                            FileOutputStream(watermarkedFile).use { out ->
                                watermarkedBitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
                            }

                            val watermarkedUri = Uri.fromFile(watermarkedFile)
                            currentImageUri = watermarkedUri
                            addToHistory(watermarkedUri)
                        }
                    } else {
                        // No watermark, just use the rotated image
                        setImage(newUri) // This will add to history automatically
                    }

                    // Reset rotation state after applying
                    rotationState = RotationState()
                    exitRotationMode()

                    // Return the appropriate URI
                    if (hasWatermark) {
                        currentImageUri // Return the watermarked version
                    } else {
                        newUri
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }
        }
    }

    fun applyCrop(context: Context, croppedBitmap: Bitmap): Uri? {
        return try {
            // Validate bitmap
            if (croppedBitmap.width <= 0 || croppedBitmap.height <= 0) {
                println("Error: Invalid bitmap dimensions")
                return null
            }

            // Preserve AI watermark through crop
            val watermarkPreservedBitmap = preserveAIWatermark(context, croppedBitmap)

            val fileName = "cropped_image_${System.currentTimeMillis()}.png"
            val file = File(context.cacheDir, fileName)

            // Ensure cache directory exists
            if (!context.cacheDir.exists()) {
                context.cacheDir.mkdirs()
            }

            FileOutputStream(file).use { out ->
                val compressed = watermarkPreservedBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                if (!compressed) {
                    println("Error: Failed to compress bitmap")
                    return null
                }
                out.flush()
            }

            if (!file.exists() || file.length() == 0L) {
                println("Error: File was not created or is empty")
                return null
            }

            val newUri = Uri.fromFile(file)
            println("Crop successful: ${file.absolutePath}, size: ${file.length()} bytes")

            // Handle watermark repositioning after crop
            if (hasWatermark && originalImageWithoutWatermark != null) {
                // The croppedBitmap is already the cropped version
                // Set it as the new original without watermark
                originalImageWithoutWatermark = newUri

                // Re-apply watermark to the cropped image with bottom-right positioning
                val watermarkedBitmap = ImageUtils.addWatermark(
                    croppedBitmap,
                    watermarkText,
                    watermarkOpacity,
                    watermarkFontSize,
                    selectedFont
                )

                val watermarkedFileName = "cropped_watermarked_image_${System.currentTimeMillis()}.jpg"
                val watermarkedFile = File(context.cacheDir, watermarkedFileName)

                FileOutputStream(watermarkedFile).use { out ->
                    watermarkedBitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
                }

                val watermarkedUri = Uri.fromFile(watermarkedFile)
                currentImageUri = watermarkedUri
                addToHistory(watermarkedUri)
            } else {
                // No watermark, just use the cropped image
                setImage(newUri) // This will add to history automatically
            }

            setCropMode(false)

            // Return the appropriate URI
            if (hasWatermark) {
                currentImageUri // Return the watermarked version
            } else {
                newUri
            }
        } catch (e: Exception) {
            e.printStackTrace()
            println("Error in applyCrop: ${e.message}")
            null
        }
    }

    // Watermark management functions
    fun startWatermarkMode() {
        isWatermarkMode = true

        // If starting watermark mode and we have a watermark, restore original image for editing
        if (hasWatermark && originalImageWithoutWatermark != null) {
            currentImageUri = originalImageWithoutWatermark
        }

        // Close other modes
        setCropMode(false)
        exitRotationMode()
        cancelObjectSelection()
        isAdjustMode = false  // Close adjust mode
        isTextEditingMode = false  // Close text editing mode
    }

    fun exitWatermarkMode() {
        isWatermarkMode = false
    }

    // LSB Watermark management functions
    fun startLSBWatermarkMode() {
        isLSBWatermarkMode = true
        // Close other modes
        setCropMode(false)
        exitRotationMode()
        exitWatermarkMode()
        cancelObjectSelection()
        isAdjustMode = false
        isTextEditingMode = false
    }

    fun exitLSBWatermarkMode() {
        isLSBWatermarkMode = false
    }

    // Update image URI (for LSB watermark and other operations)
    fun updateImageUri(uri: Uri) {
        currentImageUri = uri
        hasLSBWatermark = true // Mark that image has LSB watermark
    }

    fun updateWatermarkText(text: String) {
        watermarkText = text
    }

    fun updateWatermarkOpacity(opacity: Float) {
        watermarkOpacity = opacity.coerceIn(0f, 1f)
    }

    fun updateWatermarkFontSize(size: Float) {
        watermarkFontSize = size.coerceIn(10f, 100f)
    }

    fun applyWatermark(context: Context): Uri? {
        // Use currentImageUri as the base (which includes all adjustments)
        // Save the current image (without watermark) before applying watermark
        return currentImageUri?.let { uri ->
            try {
                // Before applying watermark, save current image as the original without watermark
                // This allows us to re-edit the watermark later while preserving adjustments
                if (!hasWatermark) {
                    originalImageWithoutWatermark = uri
                }

                val originalBitmap = ImageUtils.uriToBitmap(context, uri)
                originalBitmap?.let { bitmap ->
                    val watermarkedBitmap = ImageUtils.addWatermark(
                        bitmap,
                        watermarkText,
                        watermarkOpacity,
                        watermarkFontSize,
                        selectedFont
                    )

                    val fileName = "watermarked_image_${System.currentTimeMillis()}.jpg"
                    val file = File(context.cacheDir, fileName)

                    FileOutputStream(file).use { out ->
                        watermarkedBitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
                    }

                    val newUri = Uri.fromFile(file)
                    hasWatermark = true // Mark that current image has watermark
                    currentImageUri = newUri
                    addToHistory(newUri) // Add to history manually since setImage won't do it
                    exitWatermarkMode()

                    newUri
                }
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }
        }
    }

    // Text editing management functions
    fun startTextEditingMode(preSelectedSticker: test1.example.finalapp.View.components.TextSticker? = null) {
        isTextEditingMode = true
        selectedTextSticker = preSelectedSticker
        // Close other modes
        setCropMode(false)
        exitRotationMode()
        exitWatermarkMode()
        cancelObjectSelection()
        isAdjustMode = false
    }

    fun exitTextEditingMode() {
        isTextEditingMode = false
        // Don't clear textStickers - keep them as layers
        selectedTextSticker = null
    }

    fun applyTextEdits(stickers: List<test1.example.finalapp.View.components.TextSticker>, canvasWidth: Float, canvasHeight: Float) {
        // Save text stickers as layers (not embedded into the image)
        val hadTextBefore = textStickers.isNotEmpty()
        textStickers = stickers
        textCanvasViewWidth = canvasWidth
        textCanvasViewHeight = canvasHeight
        exitTextEditingMode()

        // Show helpful tip if user just added or edited text
        if (stickers.isNotEmpty() && !hadTextBefore) {
            showTemporaryStatus("💡 Tip: Long press on text to edit it anytime!", durationMs = 4000L)
        }
    }

    // Helper to show a temporary status message which clears after durationMs
    fun showTemporaryStatus(message: String, durationMs: Long = 3000L) {
        // Cancel any previous scheduled clear
        clearStatusJob?.cancel()
        // Set the status immediately
        statusMessage = message
        // Schedule clear after delay
        clearStatusJob = viewModelScope.launch {
            delay(durationMs)
            // Only clear if the message hasn't been changed to something else
            if (statusMessage == message) {
                statusMessage = ""
            }
        }
    }

    // Speech recognition functions
    fun startListening() {
        isListening = true
    }

    fun stopListening() {
        isListening = false
    }

    fun onSpeechResult(text: String) {
        aiPrompt = text
        isListening = false
    }

    fun onSpeechError(error: String) {
        isListening = false
        showTemporaryStatus("Speech recognition error: $error")
    }

    // Reference image functions
    fun setReferenceImage(uri: Uri) {
        referenceImageUri = uri
    }

    fun clearReferenceImage() {
        referenceImageUri = null
    }

    /**
     * Step 1: User clicks "Background Removal" -> Show Selection Dialog
     * (We don't start processing yet, just enter the mode to ask for input)
     */
    fun enterBackgroundRemovalMode(context: Context) {
        if (currentImageUri == null) {
            statusMessage = "Please upload an image first"
            return
        }

        // 1. Set status immediately and start processing
        isBgRemovalMode = true
        isProcessingImage = true
        isInitialBgRemovalLoad = true  // Flag initial loading phase
        statusMessage = "Loading AI Model..."

        // 2. Clear other modes
        setCropMode(false)
        exitRotationMode()
        exitWatermarkMode()
        exitTextEditingMode()
        exitInpaintingMode()
        isAdjustMode = false
        isSidePanelExpanded = false
        transparentSubjectBitmap = null
        previewBackgroundBitmap = null
        currentBackgroundUri = null

        // Clear any previous manual painting state
        isBgRemovalManualPaintMode = false
        bgRemovalManualPaintedMask = null

        // 3. Start processing immediately in background
        viewModelScope.launch(Dispatchers.IO) {
            try {
                // Update status
                withContext(Dispatchers.Main) {
                    statusMessage = "Processing image..."
                }

                // Initialize ZimExecutor if needed
                if (zimExecutor == null) {
                    withContext(Dispatchers.Main) {
                        initializeZimExecutor(context)
                    }
                }

                // Use original image without watermark if available
                val imageUri = if (hasWatermark && originalImageWithoutWatermark != null) {
                    originalImageWithoutWatermark
                } else {
                    currentImageUri
                }

                // Process the image with EdgeSAM encoder
                imageUri?.let { uri ->
                    val bitmap = ImageUtils.uriToBitmap(context, uri)
                    bitmap?.let {
                        // Store original dimensions
                        originalImageWidth = it.width
                        originalImageHeight = it.height

                        // Run encoder
                        encoderResult = zimExecutor?.runEncoder(it)

                        // Processing complete - NOW enable object selection mode and ready for user input
                        withContext(Dispatchers.Main) {
                            isObjectSelectionMode = true  // Enable AFTER encoder completes
                            isProcessingImage = false
                            isInitialBgRemovalLoad = false  // Initial loading complete
                            statusMessage = "Tap on subject to select"
                            bgRemovalSelectionMode = BgRemovalSelectionMode.POINT
                        }
                    }
                }

            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    isProcessingImage = false
                    isInitialBgRemovalLoad = false
                    isBgRemovalMode = false
                    statusMessage = "Error loading model: ${e.message}"
                }
            }
        }
    }

    // Set selection mode for background removal (matches inpainting)
    fun setBackgroundRemovalMode(mode: BgRemovalSelectionMode) {
        bgRemovalSelectionMode = mode
        bgRemovalMaskBitmap = null // Clear previous mask

        // Clear manual mask painting state when starting new selection
        isBgRemovalManualPaintMode = false
        bgRemovalManualPaintedMask = null

        statusMessage = when (mode) {
            BgRemovalSelectionMode.POINT -> "Tap on subject to select"
            BgRemovalSelectionMode.BOX -> "Drag box around subject"
            BgRemovalSelectionMode.NONE -> "Select a mode to begin"
        }
    }

    // Handle box selection for background removal (matches inpainting)
    fun onBgRemovalImageBox(rect: RectF, imageWidth: Float, imageHeight: Float) {
        if (!isBgRemovalMode || encoderResult == null) return

        viewModelScope.launch(Dispatchers.IO) {
            try {
                isProcessingImage = true
                statusMessage = "Generating mask..."

                encoderResult?.let { encResult ->
                    // Scale screen rect to original image coords
                    val scaleX = encResult.originalWidth.toFloat() / imageWidth
                    val scaleY = encResult.originalHeight.toFloat() / imageHeight

                    val originalRect = RectF(
                        rect.left * scaleX,
                        rect.top * scaleY,
                        rect.right * scaleX,
                        rect.bottom * scaleY
                    )

                    val maskBitmap = zimExecutor?.runDecoder(encResult, originalRect)

                    withContext(Dispatchers.Main) {
                        bgRemovalMaskBitmap = maskBitmap
                        isProcessingImage = false
                        statusMessage = "Mask generated. Click Apply to extract subject."
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("PhotoEditorViewModel", "Error in onBgRemovalImageBox", e)
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    statusMessage = "Error generating mask: ${e.message}"
                    isProcessingImage = false
                }
            }
        }
    }

    // Handle point click for background removal - matches inpainting but generates mask for BG removal
    fun onBgRemovalImageClick(
        clickX: Float,
        clickY: Float,
        displayWidth: Float,
        displayHeight: Float
    ) {
        if (!isBgRemovalMode || encoderResult == null) return

        viewModelScope.launch(Dispatchers.IO) {
            try {
                isProcessingImage = true
                statusMessage = "Generating mask..."

                encoderResult?.let { encResult ->
                    // Scale screen coords to original image coords
                    val scaleX = encResult.originalWidth.toFloat() / displayWidth
                    val scaleY = encResult.originalHeight.toFloat() / displayHeight

                    val originalX = clickX * scaleX
                    val originalY = clickY * scaleY

                    val maskBitmap = zimExecutor?.runDecoder(encResult, originalX, originalY)

                    withContext(Dispatchers.Main) {
                        bgRemovalMaskBitmap = maskBitmap
                        isProcessingImage = false
                        statusMessage = "Mask generated. Click Apply to extract subject."
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("PhotoEditorViewModel", "Error in onBgRemovalImageClick", e)
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    statusMessage = "Error generating mask: ${e.message}"
                    isProcessingImage = false
                }
            }
        }
    }

    // Apply background removal - extract subject with transparent background (matches inpainting's apply pattern)
    fun applyBackgroundRemoval(context: Context) {
        val mask = bgRemovalMaskBitmap ?: run {
            statusMessage = "Please select a subject first"
            return
        }
        val uri = currentImageUri ?: return

        isProcessingImage = true
        statusMessage = "Extracting subject..."

        viewModelScope.launch(Dispatchers.IO) {
            try {
                // Use original image without watermark if available
                val imageUri = if (hasWatermark && originalImageWithoutWatermark != null) {
                    originalImageWithoutWatermark
                } else {
                    uri
                }

                val originalBitmap = ImageUtils.uriToBitmap(context, imageUri!!)
                if (originalBitmap != null) {
                    // Apply mask to create transparent subject
                    val transparent = ImageUtils.applyMask(originalBitmap, mask)

                    withContext(Dispatchers.Main) {
                        transparentSubjectBitmap = transparent
                        isProcessingImage = false
                        statusMessage = "Subject extracted! Add background or save."

                        // Clear manual mask painting state
                        isBgRemovalManualPaintMode = false
                        bgRemovalManualPaintedMask = null

                        // Show the background removal result screen
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        statusMessage = "Failed to load image"
                        isProcessingImage = false
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("PhotoEditorViewModel", "Error in applyBackgroundRemoval", e)
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    isProcessingImage = false
                    statusMessage = "Error: ${e.message}"
                }
            }
        }
    }

    /**
     * NEW: Just load the background for preview (Do NOT merge yet)
     */
    fun loadBackgroundForPreview(context: Context, bgUri: Uri) {
        currentBackgroundUri = bgUri
        viewModelScope.launch(Dispatchers.IO) {
            val bmp = ImageUtils.uriToBitmap(context, bgUri)
            withContext(Dispatchers.Main) {
                previewBackgroundBitmap = bmp
                statusMessage = "Background loaded. Adjust position and scale, then save."
            }
        }
    }

    /**
     * Set a solid color background
     */
    fun setSolidColorBackground(color: androidx.compose.ui.graphics.Color) {
        viewModelScope.launch(Dispatchers.IO) {
            transparentSubjectBitmap?.let { subject ->
                // Create a bitmap with the solid color matching the subject dimensions
                val colorBitmap = Bitmap.createBitmap(subject.width, subject.height, Bitmap.Config.ARGB_8888)
                val canvas = android.graphics.Canvas(colorBitmap)
                val paint = android.graphics.Paint().apply {
                    this.color = android.graphics.Color.argb(
                        (color.alpha * 255).toInt(),
                        (color.red * 255).toInt(),
                        (color.green * 255).toInt(),
                        (color.blue * 255).toInt()
                    )
                }
                canvas.drawRect(0f, 0f, subject.width.toFloat(), subject.height.toFloat(), paint)

                withContext(Dispatchers.Main) {
                    previewBackgroundBitmap = colorBitmap
                    statusMessage = "Color background applied. Adjust and save."
                }
            }
        }
    }

    /**
     * Set a new background image from Gallery (Legacy - for backward compatibility)
     */
    fun setCustomBackground(context: Context, bgUri: Uri) {
        // Use the new preview approach
        loadBackgroundForPreview(context, bgUri)
    }

    /**
     * Final Step: Merge Layers and Save
     */
    fun saveBackgroundResult(
        context: Context,
        offset: androidx.compose.ui.geometry.Offset = androidx.compose.ui.geometry.Offset(0f, 0f),
        scale: Float = 1.0f,
        rotation: Float = 0f,
        displayWidth: Float = 0f,
        displayHeight: Float = 0f
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                isProcessingImage = true
                withContext(Dispatchers.Main) {
                    statusMessage = "Saving result..."
                }

                val subject = transparentSubjectBitmap ?: run {
                    withContext(Dispatchers.Main) {
                        statusMessage = "No subject to save"
                        isProcessingImage = false
                    }
                    return@launch
                }

                val bg = previewBackgroundBitmap

                // If we have a background, merge them. If not, maybe save transparent (PNG)?
                // For now, let's assume if no bg is picked, we keep transparent.
                val finalBitmap = if (bg != null) {
                    // Convert display coordinates to bitmap coordinates
                    val bitmapWidth = subject.width.toFloat()
                    val bitmapHeight = subject.height.toFloat()

                    // Calculate the scale factor between display and bitmap
                    // The subject is displayed with ContentScale.Fit, so we need to account for that
                    val displayAspect = if (displayWidth > 0f && displayHeight > 0f) {
                        displayWidth / displayHeight
                    } else {
                        bitmapWidth / bitmapHeight
                    }
                    val bitmapAspect = bitmapWidth / bitmapHeight

                    val (actualDisplayWidth, actualDisplayHeight) = if (displayAspect > bitmapAspect) {
                        // Display is wider, height fills
                        val w = displayHeight * bitmapAspect
                        w to displayHeight
                    } else {
                        // Display is taller, width fills
                        val h = displayWidth / bitmapAspect
                        displayWidth to h
                    }

                    // Scale factor from display to bitmap
                    val coordinateScale = if (actualDisplayWidth > 0f) {
                        bitmapWidth / actualDisplayWidth
                    } else {
                        1f
                    }

                    // Convert offset from display space to bitmap space
                    val bitmapOffset = androidx.compose.ui.geometry.Offset(
                        offset.x * coordinateScale,
                        offset.y * coordinateScale
                    )

                    // Scale remains the same as it's a ratio, rotation is in degrees
                    ImageUtils.mergeBitmaps(bg, subject, bitmapOffset, scale, rotation)
                } else {
                    // If just saving transparent subject, we might want to trim or keep size
                    subject
                }

                // Add AI watermark for background removal
                val watermarkedBitmap = AIWatermarkHelper.addAIWatermark(finalBitmap)

                val newUri = saveBitmapToCache(context, watermarkedBitmap)

                withContext(Dispatchers.Main) {
                    setImage(newUri)
                    exitBgRemovalMode()
                    showTemporaryStatus("Background applied successfully!")
                }
            } catch (e: Exception) {
                android.util.Log.e("PhotoEditorViewModel", "Error in saveBackgroundResult", e)
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    isProcessingImage = false
                    statusMessage = "Error saving result: ${e.message}"
                }
            }
        }
    }

    /**
     * Helper function to save bitmap to cache
     */
    private fun saveBitmapToCache(context: Context, bitmap: Bitmap): Uri {
        val fileName = "bg_result_${System.currentTimeMillis()}.png"
        val file = File(context.cacheDir, fileName)
        FileOutputStream(file).use<FileOutputStream, Unit> { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        return Uri.fromFile(file)
    }



    fun backToSelectionFromBgRemoval() {
        // Go back to mask selection step (keep the mode active)
        transparentSubjectBitmap = null
        previewBackgroundBitmap = null
        currentBackgroundUri = null
        bgRemovalMaskBitmap = null
        isObjectSelectionMode = true // Re-enable selection mode
        statusMessage = when (bgRemovalSelectionMode) {
            BgRemovalSelectionMode.POINT -> "Tap on subject to select"
            BgRemovalSelectionMode.BOX -> "Drag box around subject"
            BgRemovalSelectionMode.NONE -> "Select a mode to begin"
        }
    }

    fun exitBgRemovalMode() {
        isBgRemovalMode = false
        isInitialBgRemovalLoad = false
        bgRemovalMaskBitmap = null
        isBgRemovalManualPaintMode = false
        bgRemovalManualPaintedMask = null
        transparentSubjectBitmap = null
        previewBackgroundBitmap = null
        currentBackgroundUri = null
        cancelObjectSelection()
    }

    // ============ Auto Enhance Functions ============

    /**
     * Initialize Auto Enhance Executor
     */
    private fun initializeAutoEnhanceExecutor(context: Context) {
        if (autoEnhanceExecutor == null) {
            autoEnhanceExecutor = AutoEnhanceExecutor(context)
        }
    }

    /**
     * Apply AI-powered Auto Enhance to the current image
     * This uses neural networks to analyze and enhance the image automatically
     */
    fun onAutoEnhanceClicked(context: Context) {
        if (currentImageUri == null) {
            showTemporaryStatus("Please upload an image first")
            return
        }


        isProcessingImage = true
        statusMessage = "Analyzing image with AI..."

        viewModelScope.launch(Dispatchers.IO) {
            try {
                // Initialize executor if needed
                if (autoEnhanceExecutor == null) {
                    withContext(Dispatchers.Main) {
                        initializeAutoEnhanceExecutor(context)
                    }
                }

                // Use original image without watermark if available
                val imageUri = if (hasWatermark && originalImageWithoutWatermark != null) {
                    originalImageWithoutWatermark!!
                } else {
                    currentImageUri!!
                }

                // Load bitmap
                val currentBitmap = withContext(Dispatchers.Main) {
                    ImageUtils.uriToBitmap(context, imageUri)
                } ?: throw Exception("Failed to load image")

                // Optimize for large images to avoid OOM
                val optimizedBitmap = if (currentBitmap.width > 2048 || currentBitmap.height > 2048) {
                    val maxDimension = 2048f
                    val scale = maxDimension / maxOf(currentBitmap.width, currentBitmap.height)
                    val newWidth = (currentBitmap.width * scale).toInt()
                    val newHeight = (currentBitmap.height * scale).toInt()

                    android.util.Log.d("AutoEnhance", "Resizing ${currentBitmap.width}x${currentBitmap.height} to ${newWidth}x${newHeight}")
                    Bitmap.createScaledBitmap(currentBitmap, newWidth, newHeight, true).also {
                        if (it != currentBitmap) currentBitmap.recycle()
                    }
                } else {
                    currentBitmap
                }

                // Step 1: Analyze the image
                withContext(Dispatchers.Main) {
                    statusMessage = "Analyzing image..."
                }

                val analysis = autoEnhanceExecutor!!.analyzeImage(optimizedBitmap)
                android.util.Log.d("AutoEnhance", "Analysis: ${analysis.rationale} (confidence: ${analysis.rationaleConfidence})")
                android.util.Log.d("AutoEnhance", "Extracted Parameters - Exposure: ${analysis.params.exposure}, Contrast: ${analysis.params.contrast}, Saturation: ${analysis.params.saturation}, Brightness: ${analysis.params.brightness}")
                android.util.Log.d("AutoEnhance", "Highlights: ${analysis.params.highlights}, Shadows: ${analysis.params.shadows}, Temperature: ${analysis.params.temperature}, Sharpness: ${analysis.params.sharpness}")

                // Step 2: Processing
                withContext(Dispatchers.Main) {
                    statusMessage = "Processing..."
                }

                val minimallyAdjusted = autoEnhanceExecutor!!.applyParameters(
                    optimizedBitmap,
                    analysis.params
                )
                android.util.Log.d("AutoEnhance", "Parameters applied")

                // Step 3: Enhancing
                withContext(Dispatchers.Main) {
                    statusMessage = "Enhancing..."
                }

                val enhancedBitmap = autoEnhanceExecutor!!.applyNeuralFix(minimallyAdjusted)
                android.util.Log.d("AutoEnhance", "Enhancement complete")

                // Add AI watermark for auto-enhance
                val watermarkedEnhanced = AIWatermarkHelper.addAIWatermark(enhancedBitmap)

                // Save the enhanced image as PNG to preserve watermark
                val fileName = "auto_enhanced_${System.currentTimeMillis()}.png"
                val file = File(context.cacheDir, fileName)

                FileOutputStream(file).use { out ->
                    watermarkedEnhanced.compress(Bitmap.CompressFormat.PNG, 100, out)
                }

                val enhancedUri = androidx.core.content.FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )

                // Update the image
                withContext(Dispatchers.Main) {
                    // Store original if not watermarked
                    if (!hasWatermark) {
                        originalImageWithoutWatermark = currentImageUri
                    }

                    // Update current image
                    addToHistory(enhancedUri)
                    currentImageUri = enhancedUri

                    isProcessingImage = false

                    // Show success message
                    showTemporaryStatus("✨ Image enhanced successfully", 3000L)
                }

            } catch (e: OutOfMemoryError) {
                android.util.Log.e("AutoEnhance", "Out of memory", e)
                withContext(Dispatchers.Main) {
                    isProcessingImage = false
                    showTemporaryStatus("Image too large for enhancement. Try a smaller image.")
                }
            } catch (e: Exception) {
                android.util.Log.e("AutoEnhance", "Error in auto enhance", e)
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    isProcessingImage = false
                    showTemporaryStatus("Enhancement failed: ${e.message}")
                }
            }
        }
    }

    // ============ End Auto Enhance Functions ============

    // Send AI prompt function (placeholder for future AI model integration)
    fun sendAIPrompt() {
        if (aiPrompt.isNotEmpty()) {
            // TODO: Integrate with AI model here
            // For now, just show a temporary message
            showTemporaryStatus("AI prompt sent: \"$aiPrompt\"")

            // Clear the prompt after sending
            aiPrompt = ""
        }
    }

    // ============ Retouch API Functions ============

    /**
     * Initialize the Retouch repository (call once with context)
     */
    fun initializeRetouchRepository(context: Context) {
        if (retouchRepository == null) {
            retouchRepository = RetouchRepository(context)
        }
    }

    /**
     * Set retouch mode - supports toggling reference on/off
     */
    fun setRetouchMode(mode: String) {
        // If clicking the same mode (reference), toggle it off
        if (_retouchMode == mode && mode == "reference") {
            _retouchMode = ""
            return
        }

        _retouchMode = mode
        if (mode == "instruction") {
            clearReferenceImage()
        } else if (mode == "reference") {
            // Reference mode selected
            // Collapse AI Retouch section when switching to reference
            isInstructionExpanded = false

            // Add welcome message for reference mode if first time
            if (referenceChatMessages.isEmpty()) {
                addAiResponse("👋 Hi! Upload a reference image, and I'll apply its style to your photo. The reference image will guide the overall look and feel of the adjustments.")
            }
        }
    }

    /**
     * Close AI Retouch/reference sections
     */
    fun closeRetouchSections() {
        _retouchMode = ""
        isInstructionExpanded = false
    }

    /**
     * Add a message to the chat (adds to current mode's chat)
     */
    private fun addChatMessage(text: String, isUser: Boolean) {
        val newMessage = ChatMessage(text, isUser)
        if (_retouchMode == "instruction") {
            instructionChatMessages = instructionChatMessages + newMessage
        } else {
            referenceChatMessages = referenceChatMessages + newMessage
        }
    }

    /**
     * Add AI response to chat
     */
    private fun addAiResponse(text: String) {
        addChatMessage(text, isUser = false)
    }

    /**
     * Add user message to chat
     */
    private fun addUserMessage(text: String) {
        addChatMessage(text, isUser = true)
    }

    /**
     * Clear chat messages for current mode
     */
    fun clearChatMessages() {
        if (_retouchMode == "instruction") {
            instructionChatMessages = emptyList()
        } else {
            referenceChatMessages = emptyList()
        }
    }

    /**
     * Clear all chat messages (both modes)
     */
    fun clearAllChatMessages() {
        instructionChatMessages = emptyList()
        referenceChatMessages = emptyList()
    }

    /**
     * Toggle instruction section expansion
     */
    fun toggleInstructionExpansion() {
        isInstructionExpanded = !isInstructionExpanded

        // Add welcome message when first expanding (check AI Retouch mode chat specifically)
        if (isInstructionExpanded && instructionChatMessages.isEmpty()) {
            addAiResponse("👋 Hi! I'm your AI photo assistant. Tell me how you'd like to enhance your image! For example: 'Make it brighter', 'Increase contrast', or 'Make colors more vibrant'.")
        }
    }

    /**
     * Update AI Retouch N parameter (1-3)
     */
    fun updateInstructionN(value: Int) {
        instructionN = value.coerceIn(1, 3)
    }

    /**
     * Update AI Retouch T parameter (1-3)
     */
    fun updateInstructionT(value: Int) {
        instructionT = value.coerceIn(1, 3)
    }

    /**
     * Analyze parameter impacts from API response
     * Returns map of parameter names to their impact category (High, Medium, Low)
     */
    fun analyzeParameterImpacts(apiResponse: test1.example.finalapp.data.model.RetouchApiResponse): Map<String, String> {
        // Calculate absolute changes for each parameter
        val impacts = mapOf(
            "exposure" to kotlin.math.abs(apiResponse.exposure),
            "brightness" to kotlin.math.abs(apiResponse.brightness),
            "contrast" to kotlin.math.abs(apiResponse.contrast),
            "highlights" to kotlin.math.abs(apiResponse.highlights),
            "shadows" to kotlin.math.abs(apiResponse.shadows),
            "saturation" to kotlin.math.abs(apiResponse.saturation),
            "temperature" to kotlin.math.abs(apiResponse.temperature),
            "texture" to kotlin.math.abs(apiResponse.texture),
            "sharpness" to kotlin.math.abs(apiResponse.sharpness),
            "vibrance" to kotlin.math.abs(apiResponse.vibrance),
            "hue" to kotlin.math.abs(apiResponse.hue)
        )

        // Sort by impact magnitude
        val sortedImpacts = impacts.entries.sortedByDescending { it.value }

        // Categorize into High, Medium, Low (top 2-3, middle 2-3, bottom 2)
        val result = mutableMapOf<String, String>()
        sortedImpacts.forEachIndexed { index, entry ->
            result[entry.key] = when (index) {
                0, 1 -> "High"  // Top 2
                2, 3, 4 -> "Medium"  // Middle 3
                else -> "Low"  // Bottom 2
            }
        }

        return result
    }


    /**
     * Upload and retouch image with reference image
     */
    fun uploadWithReference(context: Context) {
        val source = currentImageUri
        val reference = referenceImageUri

        if (source == null) {
            addAiResponse("⚠️ Please select an image first before I can help you retouch it.")
            return
        }

        if (reference == null) {
            addAiResponse("⚠️ Please select a reference image first. I'll use it as a style guide for your retouch.")
            return
        }

        if (retouchRepository == null) {
            initializeRetouchRepository(context)
        }

        isRetouchingInProgress = true
        retouchResult = RetouchResult.Loading

        // Add user action message
        addUserMessage("Apply reference image style")

        // Add AI processing message
        addAiResponse("🎨 Processing your image with the reference style...")

        viewModelScope.launch {
            try {
                android.util.Log.d("PhotoEditorViewModel", "Calling uploadWithReference")
                val result = retouchRepository!!.uploadWithReference(source, reference)

                withContext(Dispatchers.Main) {
                    isRetouchingInProgress = false
                    retouchResult = result

                    when (result) {
                        is RetouchResult.Success -> {
                            // Update adjust state from API response
                            updateAdjustStateFromApi(result.parameters)

                            // Apply the adjustments to the image
                            applyAdjustmentsFromApi(context, result.parameters)

                            // Add success message to chat
                            addAiResponse("✅ Perfect! I've successfully retouched your image using the reference style. The parameters have been applied!")
                        }
                        is RetouchResult.Error -> {
                            // Check for contrast-related server error
                            val errorMsg = if (result.message.contains("contrast", ignoreCase = true) ||
                                              result.message.contains("AttributeError", ignoreCase = true)) {
                                "❌ Server error: The reference mode feature is currently unavailable due to a server-side issue. Please try using AI Retouch mode instead, or contact support."
                            } else {
                                "❌ ${result.message}"
                            }
                            addAiResponse(errorMsg)
                        }
                        else -> {}
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    isRetouchingInProgress = false
                    retouchResult = RetouchResult.Error("Error: ${e.message ?: "Unknown error"}")
                    addAiResponse("❌ Oops! Something went wrong: ${e.message ?: "Unknown error"}")
                }
            }
        }
    }

    /**
     * Upload and retouch image with AI Retouch text
     */
    fun uploadWithInstruction(context: Context) {
        val source = currentImageUri
        val instruction = aiPrompt.trim()
        val n = instructionN
        val t = instructionT

        if (source == null) {
            addAiResponse("⚠️ Please select an image first before I can help you retouch it.")
            return
        }

        if (instruction.isEmpty()) {
            addAiResponse("⚠️ Please tell me what you'd like me to do with your image. For example: 'Make it brighter' or 'Increase saturation'")
            return
        }

        // Clear the prompt immediately after capturing its value
        aiPrompt = ""

        if (retouchRepository == null) {
            initializeRetouchRepository(context)
        }

        isRetouchingInProgress = true
        retouchResult = RetouchResult.Loading

        // Add user message to chat
        addUserMessage(instruction)

        // Add AI processing message
        addAiResponse("🔄 Processing your request...")

        viewModelScope.launch {
            try {
                android.util.Log.d("PhotoEditorViewModel", "Calling uploadWithInstruction with instruction='$instruction'")
                val result = retouchRepository!!.uploadWithInstruction(source, instruction)

                withContext(Dispatchers.Main) {
                    isRetouchingInProgress = false
                    retouchResult = result

                    when (result) {
                        is RetouchResult.Success -> {
                            // Update adjust state from API response
                            updateAdjustStateFromApi(result.parameters)

                            // Instantly apply the adjustments to the bitmap
                            applyAdjustmentsFromApi(context, result.parameters)

                            // Generate and show AI analysis message (chatbot style)
                            val analysisMessage = generateImpactAnalysisMessage()
                            addAiResponse(analysisMessage)
                        }
                        is RetouchResult.Error -> {
                            addAiResponse("❌ ${result.message}")
                        }
                        else -> {}
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    isRetouchingInProgress = false
                    retouchResult = RetouchResult.Error("Error: ${e.message ?: "Unknown error"}")
                    addAiResponse("❌ Oops! Something went wrong: ${e.message ?: "Unknown error"}")
                }
            }
        }
    }

    /**
     * Update adjust state from API raw parameters
     */
    private fun updateAdjustStateFromApi(params: test1.example.finalapp.data.model.RetouchApiResponse) {
        // Log API values for debugging
        android.util.Log.d("PhotoEditorViewModel", "API Parameters (exact slider values):")
        android.util.Log.d("PhotoEditorViewModel", "  exposure: ${params.exposure}")
        android.util.Log.d("PhotoEditorViewModel", "  brightness: ${params.brightness}")
        android.util.Log.d("PhotoEditorViewModel", "  contrast: ${params.contrast}")
        android.util.Log.d("PhotoEditorViewModel", "  highlights: ${params.highlights}")
        android.util.Log.d("PhotoEditorViewModel", "  shadows: ${params.shadows}")
        android.util.Log.d("PhotoEditorViewModel", "  saturation: ${params.saturation}")
        android.util.Log.d("PhotoEditorViewModel", "  temperature: ${params.temperature}")
        android.util.Log.d("PhotoEditorViewModel", "  texture: ${params.texture}")
        android.util.Log.d("PhotoEditorViewModel", "  sharpness: ${params.sharpness}")
        android.util.Log.d("PhotoEditorViewModel", "  vibrance: ${params.vibrance}")
        android.util.Log.d("PhotoEditorViewModel", "  hue: ${params.hue}")

        // Fine-tune parameters based on testing
        val fineTunedExposure = params.exposure / 4.0       // Reduce exposure intensity
        val fineTunedBrightness = params.brightness / 5.0   // Reduce brightness intensity
        val fineTunedSharpness = params.sharpness / 15.0    // Reduce sharpness intensity
        val fineTunedTexture = params.texture / 8.0         // Reduce texture intensity
        val fineTunedTemperature = params.temperature / 2.0 // Reduce temperature intensity
        val neutralContrast = 1.0f                          // Keep contrast neutral

        android.util.Log.d("PhotoEditorViewModel", "Fine-tuned Parameters:")
        android.util.Log.d("PhotoEditorViewModel", "  exposure: ${params.exposure} -> $fineTunedExposure (÷4)")
        android.util.Log.d("PhotoEditorViewModel", "  brightness: ${params.brightness} -> $fineTunedBrightness (÷5)")
        android.util.Log.d("PhotoEditorViewModel", "  contrast: ${params.contrast} -> $neutralContrast (neutral)")
        android.util.Log.d("PhotoEditorViewModel", "  sharpness: ${params.sharpness} -> $fineTunedSharpness (÷15)")
        android.util.Log.d("PhotoEditorViewModel", "  texture: ${params.texture} -> $fineTunedTexture (÷8)")
        android.util.Log.d("PhotoEditorViewModel", "  temperature: ${params.temperature} -> $fineTunedTemperature (÷2)")

        // Set exact slider values from API response with fine-tuning
        _adjustState.value = AdjustState(
            exposure = fineTunedExposure.toFloat(),  // Divided by 4
            contrast = neutralContrast,  // Keep contrast neutral
            highlight = params.highlights.toFloat(),
            shadow = params.shadows.toFloat(),
            saturation = params.saturation.toFloat(),
            temperature = fineTunedTemperature.toFloat(),  // Divided by 2
            texture = fineTunedTexture.toFloat(),  // Divided by 8
            brightness = fineTunedBrightness.toFloat(),  // Divided by 5
            sharpness = fineTunedSharpness.toFloat(),  // Divided by 15
            vibrance = params.vibrance.toFloat(),
            hue = params.hue.toFloat()
        )

        // Find the parameter with the largest absolute change
        mostAlteredParameter = findMostAlteredParameter(params)
    }

    /**
     * Find which parameter changed the most (by absolute value)
     */
    private fun findMostAlteredParameter(params: test1.example.finalapp.data.model.RetouchApiResponse): String {
        // Exclude Contrast and Saturation from being shown as "most altered"
        val changes = mapOf(
            "Exposure" to kotlin.math.abs((params.exposure / 4.0) - 0.0),
            "Brightness" to kotlin.math.abs((params.brightness / 5.0) - 0.0),
            // Contrast excluded
            "Highlights" to kotlin.math.abs((params.highlights / 3.0) - 0.0),
            "Shadows" to kotlin.math.abs((params.shadows / 3.0) - 0.0),
            // Saturation excluded
            "Temperature" to kotlin.math.abs((params.temperature / 2.0) - 0.0),
            "Texture" to kotlin.math.abs((params.texture / 8.0) - 0.0),
            "Sharpness" to kotlin.math.abs((params.sharpness / 15.0) - 0.0),
            "Vibrance" to kotlin.math.abs((params.vibrance / 3.0) - 0.0),
            "Hue" to kotlin.math.abs((params.hue / 5.0) - 0.0)
        )

        // Return the parameter with max absolute change, default to "Exposure" if all are 0
        return changes.maxByOrNull { it.value }?.key ?: "Exposure"
    }

    /**
     * Categorize parameters by impact level (High, Medium, Low)
     * Shows divided values, excludes parameters with 0 change (including Contrast and Saturation if at default)
     */
    private fun categorizeParametersByImpact(params: test1.example.finalapp.data.model.RetouchApiResponse): Map<String, List<Pair<String, Double>>> {
        // Calculate divided changes from defaults for display
        // Contrast and Saturation completely excluded from user messages
        val changes = mapOf(
            "Exposure" to kotlin.math.abs((params.exposure / 4.0) - 0.0),
            "Brightness" to kotlin.math.abs((params.brightness / 5.0) - 0.0),
            "Highlights" to kotlin.math.abs((params.highlights / 3.0) - 0.0),
            "Shadows" to kotlin.math.abs((params.shadows / 3.0) - 0.0),
            // Saturation excluded - never shown to user
            "Temperature" to kotlin.math.abs((params.temperature / 2.0) - 0.0),
            "Texture" to kotlin.math.abs((params.texture / 8.0) - 0.0),
            "Sharpness" to kotlin.math.abs((params.sharpness / 15.0) - 0.0),
            "Vibrance" to kotlin.math.abs((params.vibrance / 3.0) - 0.0),
            "Hue" to kotlin.math.abs((params.hue / 5.0) - 0.0)
        )

        // Filter out parameters with 0 change
        val nonZeroChanges = changes.filter { it.value > 0.01 }.toList().sortedByDescending { it.second }

        if (nonZeroChanges.isEmpty()) {
            return mapOf("High" to emptyList(), "Medium" to emptyList(), "Low" to emptyList())
        }

        // Split into three categories based on size
        val third = kotlin.math.max(1, nonZeroChanges.size / 3)
        val high = nonZeroChanges.take(third)
        val medium = nonZeroChanges.drop(third).take(third)
        val low = nonZeroChanges.drop(third * 2)

        return mapOf(
            "High" to high,
            "Medium" to medium,
            "Low" to low
        )
    }

    /**
     * Generate chatbot-style message analyzing parameter impacts
     */
    private fun generateImpactAnalysisMessage(): String {
        val result = retouchResult
        if (result !is RetouchResult.Success) {
            return "✅ Image retouched successfully!"
        }

        val params = result.parameters
        val categories = categorizeParametersByImpact(params)

        val high = categories["High"] ?: emptyList()
        val medium = categories["Medium"] ?: emptyList()
        val low = categories["Low"] ?: emptyList()

        val message = buildString {
            append("✅ Done! Here's what I adjusted for you:\n\n")

            if (high.isNotEmpty()) {
                append("🎯 Main Changes:\n")
                high.forEach { (param, value) ->
                    val actualValue = getParamValue(params, param)
                    val sign = if (actualValue > 0) "+" else ""
                    val description = when {
                        actualValue > 0.5 -> "significantly increased"
                        actualValue > 0.2 -> "increased"
                        actualValue < -0.5 -> "significantly decreased"
                        actualValue < -0.2 -> "decreased"
                        else -> "slightly adjusted"
                    }
                    append("  • $param: ${sign}${String.format("%.2f", actualValue)} ($description)\n")
                }
                append("\n")
            }

            if (medium.isNotEmpty()) {
                append("🔧 Supporting Adjustments:\n")
                medium.forEach { (param, value) ->
                    val actualValue = getParamValue(params, param)
                    val sign = if (actualValue > 0) "+" else ""
                    append("  • $param: ${sign}${String.format("%.2f", actualValue)}\n")
                }
                append("\n")
            }

            if (low.isNotEmpty()) {
                append("✨ Fine-Tuning:\n")
                low.forEach { (param, value) ->
                    val actualValue = getParamValue(params, param)
                    val sign = if (actualValue > 0) "+" else ""
                    append("  • $param: ${sign}${String.format("%.2f", actualValue)}\n")
                }
                append("\n")
            }

            if (high.isEmpty() && medium.isEmpty() && low.isEmpty()) {
                append("I've applied subtle enhancements to your image!")
            } else {
                append("\n💡 Tip: You can further adjust these in the Adjust panel!")
            }
        }

        return message.trim()
    }

    /**
     * Get actual parameter value (with sign) from RetouchApiResponse
     */
    private fun getParamValue(params: test1.example.finalapp.data.model.RetouchApiResponse, paramName: String): Double {
        // Return divided values for display, exclude Contrast and Saturation
        return when (paramName) {
            "Exposure" -> (params.exposure / 4.0) - 0.0
            "Brightness" -> (params.brightness / 5.0) - 0.0
            "Contrast" -> 0.0  // Never shown
            "Highlights" -> (params.highlights / 3.0) - 0.0
            "Shadows" -> (params.shadows / 3.0) - 0.0
            "Saturation" -> 0.0  // Never shown
            "Temperature" -> (params.temperature / 2.0) - 0.0
            "Texture" -> (params.texture / 8.0) - 0.0
            "Sharpness" -> (params.sharpness / 15.0) - 0.0
            "Vibrance" -> (params.vibrance / 3.0) - 0.0
            "Hue" -> (params.hue / 5.0) - 0.0
            else -> 0.0
        }
    }

    /**
     * Get parameters by impact category for High/Medium/Low buttons
     */
    fun getParametersByImpact(impactLevel: String): Map<String, Float> {
        val result = retouchResult
        if (result !is RetouchResult.Success) return emptyMap()

        val apiParams = result.parameters
        val categories = categorizeParametersByImpact(apiParams)
        val params = categories[impactLevel] ?: return emptyMap()

        return params.associate { (paramName, _) ->
            paramName.lowercase() to getParamValue(apiParams, paramName).toFloat()
        }
    }

    /**
     * Update individual slider value
     */
    fun updateAdjustSlider(name: String, value: Float) {
        _adjustState.value = when (name.lowercase()) {
            "exposure" -> _adjustState.value.copy(exposure = value)
            "contrast" -> _adjustState.value.copy(contrast = value)
            "highlight", "highlights" -> _adjustState.value.copy(highlight = value)
            "shadow", "shadows" -> _adjustState.value.copy(shadow = value)
            "saturation" -> _adjustState.value.copy(saturation = value)
            "temperature" -> _adjustState.value.copy(temperature = value)
            "texture" -> _adjustState.value.copy(texture = value)
            "brightness" -> _adjustState.value.copy(brightness = value)
            "sharpness" -> _adjustState.value.copy(sharpness = value)
            "vibrance" -> _adjustState.value.copy(vibrance = value)
            "hue" -> _adjustState.value.copy(hue = value)
            else -> _adjustState.value
        }
    }

    /**
     * Reset adjust state to defaults
     */
    fun resetAdjustState() {
        _adjustState.value = AdjustState()
    }

    /**
     * Save adjust parameters from AdjustScreen to preserve slider positions
     */
    fun saveAdjustParameters(params: test1.example.finalapp.component.adjust.AdjustParams) {
        _adjustState.value = AdjustState(
            exposure = params.exposure,
            brightness = params.brightness,
            contrast = params.contrast,
            highlight = params.highlights,
            shadow = params.shadows,
            saturation = params.saturation,
            temperature = params.temperature,
            texture = params.texture,
            sharpness = params.sharpness,
            vibrance = params.vibrance,
            hue = params.hue
        )
        android.util.Log.d("PhotoEditorViewModel", "Saved adjust parameters: exposure=${params.exposure}, brightness=${params.brightness}, contrast=${params.contrast}")
    }

    /**
     * Apply parameters by impact level (High/Medium/Low) and start adjust mode
     * This only filters which parameters to show in UI - parameters were already applied from API response
     */
    fun applyParametersByImpact(impactLevel: String) {
        val result = retouchResult
        if (result !is RetouchResult.Success) return

        // NOTE: Do NOT call updateAdjustStateFromApi here - parameters were already applied
        // when the API response was received. Calling it again would apply them twice!

        // Get the filtered parameters for the selected impact level
        val filteredParams = getParametersByImpact(impactLevel)

        // Convert parameter names to display format and store for Adjust screen filtering
        visibleAdjustParameters = filteredParams.keys.map { paramName ->
            // Convert to proper display names (e.g., "exposure" -> "Exposure")
            paramName.replaceFirstChar { it.uppercase() }
        }

        // Set the most altered parameter from the filtered list for auto-selection
        if (visibleAdjustParameters.isNotEmpty()) {
            mostAlteredParameter = visibleAdjustParameters.first()
        }

        // Start adjust mode to show the Adjust screen with filtered parameters
        startAdjustMode()
    }

    /**
     * Get AdjustParams from the current API AdjustState
     * Converts API parameters to Adjust screen format with proper range mapping
     */
    fun getAdjustParamsFromApiState(): AdjustParams {
        val state = _adjustState.value

        // Log raw values for debugging
        android.util.Log.d("PhotoEditorViewModel", "API State - exposure: ${state.exposure}, saturation: ${state.saturation}")

        val contrast = when {
            state.contrast == 0f -> 1f // API 0.0 means "no change"
            state.contrast > 0f && state.contrast <= 2f -> state.contrast // Absolute range
            else -> (1f + state.contrast).coerceIn(0.5f, 2f) // Relative range, add base
        }

        val saturation = when {
            state.saturation == 0f -> 1f // API 0.0 means "no change"
            state.saturation > 0f && state.saturation <= 2f -> state.saturation // Absolute range
            else -> (1f + state.saturation).coerceIn(0.5f, 2f) // Relative range, add base
        }

        val texture = when {
            state.texture == 0f -> 0f // Texture default is 0
            state.texture > 0f -> state.texture.coerceIn(0f, 2f) // Already positive
            else -> (1f + state.texture).coerceIn(0f, 2f) // Convert from relative
        }

        val params = AdjustParams(
            brightness = state.brightness.coerceIn(-1f, 1f),
            exposure = state.exposure.coerceIn(-2f, 2f),
            contrast = contrast,
            highlights = state.highlight.coerceIn(-1f, 1f),
            shadows = state.shadow.coerceIn(-1f, 1f),
            saturation = saturation,
            temperature = state.temperature.coerceIn(-1f, 1f),
            texture = texture,
            sharpness = state.sharpness.coerceIn(0f, 4f),
            vibrance = state.vibrance.coerceIn(-1f, 1f),
            hue = state.hue.coerceIn(-180f, 180f)
        )

        android.util.Log.d("PhotoEditorViewModel", "Converted Params - exposure: ${params.exposure}, saturation: ${params.saturation}, texture: ${params.texture}, brightness: ${params.brightness}, sharpness: ${params.sharpness}, vibrance: ${params.vibrance}, hue: ${params.hue}")
        return params
    }

    /**
     * Apply adjustments from API response instantly to the main bitmap
     */
    private fun applyAdjustmentsFromApi(context: Context, params: test1.example.finalapp.data.model.RetouchApiResponse) {
        viewModelScope.launch {
            try {
                // Get current bitmap
                val currentBitmap = currentImageUri?.let { ImageUtils.uriToBitmap(context, it) } ?: return@launch

                // Convert API params to AdjustParams
                val adjustParams = getAdjustParamsFromApiState()

                // Apply adjustments using AdjustEngine
                val adjustEngine = test1.example.finalapp.component.adjust.AdjustEngine(context)
                val adjustedBitmap = adjustEngine.applyExport(currentBitmap, adjustParams)

                // Preserve AI watermark through adjustments
                val watermarkPreservedBitmap = preserveAIWatermark(context, adjustedBitmap)

                withContext(Dispatchers.Main) {
                    // Save the adjusted bitmap
                    val fileName = "api_adjusted_${System.currentTimeMillis()}.png"
                    val file = File(context.cacheDir, fileName)

                    FileOutputStream(file).use { out ->
                        watermarkPreservedBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                    }

                    val newUri = Uri.fromFile(file)
                    setImage(newUri)

                    android.util.Log.d("PhotoEditorViewModel", "✅ Adjustments applied instantly to bitmap")
                }
            } catch (e: Exception) {
                android.util.Log.e("PhotoEditorViewModel", "Error applying adjustments: ${e.message}", e)
            }
        }
    }

    // ============ Cloud Edit API Functions ============

    /**
     * Initialize the CloudEdit repository
     */
    private fun initializeCloudRepository(context: Context) {
        if (cloudEditRepository == null) {
            cloudEditRepository = test1.example.finalapp.data.repository.CloudEditRepository(context)
        }
    }

    /**
     * Call this when user clicks "Generate" for Add Object or Replace Background
     */
    fun performGenerativeFill(context: Context, prompt: String, isBackgroundReplace: Boolean) {
        val currentBmp = currentImageUri?.let { ImageUtils.uriToBitmap(context, it) }
        // For BG replace, we invert the object mask. For Add Object, we use the mask as is.
        var maskBmp = segmentedMaskBitmap ?: return

        if (isBackgroundReplace) {
            maskBmp = ImageUtils.invertMask(maskBmp)
        }

        if (currentBmp == null) return

        initializeCloudRepository(context)
        isProcessingImage = true
        statusMessage = "Generating AI edit..."

        viewModelScope.launch {
            val result = cloudEditRepository!!.performSmartFill(
                currentBmp,
                maskBmp,
                prompt,
                vibeStrength = 0f,
                isBackgroundReplacement = isBackgroundReplace
            )

            withContext(Dispatchers.Main) {
                isProcessingImage = false
                result.fold(
                    onSuccess = { bitmap ->
                        val path = cloudEditRepository!!.saveBitmapToCache(bitmap)
                        val uri = Uri.fromFile(File(path))
                        setImage(uri)
                        statusMessage = "Generation complete!"
                        // Reset masks
                        segmentedMaskBitmap = null
                        cancelObjectSelection()
                    },
                    onFailure = { e ->
                        statusMessage = "Error: ${e.message}"
                    }
                )
            }
        }
    }

    /**
     * Call this after the user moves a sticker and clicks "Apply"
     */
    fun performHarmonization(context: Context, compositeBitmap: Bitmap, stickerLocationMask: Bitmap) {
        initializeCloudRepository(context)
        isProcessingImage = true
        statusMessage = "Processing... This may take 15-30 seconds"

        viewModelScope.launch {
            val result = cloudEditRepository!!.performHarmonization(compositeBitmap, stickerLocationMask)

            withContext(Dispatchers.Main) {
                isProcessingImage = false
                result.fold(
                    onSuccess = { bitmap ->
                        val path = cloudEditRepository!!.saveBitmapToCache(bitmap)
                        setImage(Uri.fromFile(File(path)))
                        statusMessage = "Object blended successfully!"
                    },
                    onFailure = { e ->
                        statusMessage = "Error: ${e.message}"
                    }
                )
            }
        }
    }

    // ============ Move Object Functions ============

    /**
     * Step 1: User clicks "Move Object" -> Enter selection mode
     * Matches background removal flow exactly
     */
    fun enterMoveObjectMode(context: Context) {
        if (currentImageUri == null) {
            statusMessage = "Please upload an image first"
            return
        }

        // Clear other modes first
        setCropMode(false)
        exitRotationMode()
        exitWatermarkMode()
        exitTextEditingMode()
        exitInpaintingMode()
        exitBgRemovalMode()
        isAdjustMode = false
        isSidePanelExpanded = false

        // Clear previous move object state
        extractedObjectBitmap = null
        backgroundForMoveMode = null
        segmentedMaskBitmap = null
        moveObjectSelectionMode = MoveObjectSelectionMode.POINT
        isMoveObjectManualPaintMode = false
        moveObjectManualPaintedMask = null

        // Store context for later use in click handlers
        storedContext = context

        // Initialize ZimExecutor if needed
        if (zimExecutor == null) {
            initializeZimExecutor(context)
        }

        // Set mode flags
        isMoveObjectMode = true
        isObjectSelectionMode = true
        isProcessingImage = true
        statusMessage = "Processing image..."

        // Run encoder in background
        viewModelScope.launch {
            runEncoderForCurrentImage(context, isInpaintingFlow = false)
            withContext(Dispatchers.Main) {
                isProcessingImage = false
                statusMessage = "Tap on object to select"
            }
        }
    }

    /**
     * Step 2: Extract object and clean background (Apply button click)
     * Matches applyBackgroundRemoval pattern
     */
    fun applyMoveObjectExtraction(context: Context) {
        val mask = segmentedMaskBitmap ?: run {
            statusMessage = "No mask selected"
            return
        }

        val uri = currentImageUri ?: return

        isProcessingImage = true
        statusMessage = "Extracting object & cleaning background..."

        viewModelScope.launch(Dispatchers.IO) {
            try {
                // Use original image without watermark if available
                val imageUri = if (hasWatermark && originalImageWithoutWatermark != null) {
                    originalImageWithoutWatermark
                } else {
                    uri
                }

                val originalBitmap = ImageUtils.uriToBitmap(context, imageUri!!)
                if (originalBitmap != null) {
                    // A. Extract the Object (Cutout)
                    val cutout = ImageUtils.cropBitmapWithMask(originalBitmap, mask)

                    // B. Remove Object from Background (Local LaMa)
                    if (lamaExecutor == null) lamaExecutor = LamaExecutor(context)
                    val cleanBackground = lamaExecutor?.runInpainting(originalBitmap, mask)

                    withContext(Dispatchers.Main) {
                        extractedObjectBitmap = cutout
                        backgroundForMoveMode = cleanBackground
                        isProcessingImage = false
                        isObjectSelectionMode = false // Done selecting
                        statusMessage = "Drag to move. Pinch to scale."

                        // Clear mask display
                        segmentedMaskBitmap = null
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        statusMessage = "Failed to load image"
                        isProcessingImage = false
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    isProcessingImage = false
                    statusMessage = "Error: ${e.message}"
                }
            }
        }
    }

    /**
     * Step 3: Save final result with harmonization
     * Matches saveBackgroundResult pattern
     */
    fun saveMoveObjectResult(
        context: Context,
        offset: androidx.compose.ui.geometry.Offset = androidx.compose.ui.geometry.Offset(0f, 0f),
        scale: Float = 1.0f,
        rotation: Float = 0f,
        displayWidth: Float = 0f,
        displayHeight: Float = 0f
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                isProcessingImage = true
                withContext(Dispatchers.Main) {
                    statusMessage = "Processing... This may take 15-30 seconds"
                }

                val bg = backgroundForMoveMode ?: run {
                    withContext(Dispatchers.Main) {
                        statusMessage = "No background available"
                        isProcessingImage = false
                    }
                    return@launch
                }

                val obj = extractedObjectBitmap ?: run {
                    withContext(Dispatchers.Main) {
                        statusMessage = "No object to save"
                        isProcessingImage = false
                    }
                    return@launch
                }

                // Convert display coordinates to bitmap coordinates (same as background removal)
                val bitmapWidth = bg.width.toFloat()
                val bitmapHeight = bg.height.toFloat()

                val displayAspect = if (displayWidth > 0f && displayHeight > 0f) {
                    displayWidth / displayHeight
                } else {
                    bitmapWidth / bitmapHeight
                }
                val bitmapAspect = bitmapWidth / bitmapHeight

                val (actualDisplayWidth, actualDisplayHeight) = if (displayAspect > bitmapAspect) {
                    val w = displayHeight * bitmapAspect
                    w to displayHeight
                } else {
                    val h = displayWidth / bitmapAspect
                    displayWidth to h
                }

                val coordinateScale = if (actualDisplayWidth > 0f) {
                    bitmapWidth / actualDisplayWidth
                } else {
                    1f
                }

                val bitmapOffset = androidx.compose.ui.geometry.Offset(
                    x = offset.x * coordinateScale,
                    y = offset.y * coordinateScale
                )

                // Compose the final flattened image
                val (finalComposite, stickerMask) = ImageUtils.overlayBitmap(
                    background = bg,
                    overlay = obj,
                    offset = bitmapOffset,
                    scale = scale,
                    rotation = rotation
                )

                // Send to Cloud for Harmonization
                initializeCloudRepository(context)
                val result = cloudEditRepository!!.performHarmonization(finalComposite, stickerMask)

                withContext(Dispatchers.Main) {
                    result.fold(
                        onSuccess = { harmonizedBitmap ->
                            // harmonizedBitmap already has watermark from CloudEditRepository
                            val file = File(context.cacheDir, "moved_result_${System.currentTimeMillis()}.png")
                            FileOutputStream(file).use { out ->
                                harmonizedBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                            }

                            setImage(Uri.fromFile(file))
                            exitMoveObjectMode()
                            showTemporaryStatus("Object moved and harmonized!")
                        },
                        onFailure = { e ->
                            // Fallback: Save without harmonization but still watermark
                            val watermarkedFallback = AIWatermarkHelper.addAIWatermark(finalComposite)

                            val file = File(context.cacheDir, "moved_result_${System.currentTimeMillis()}.png")
                            FileOutputStream(file).use { out ->
                                watermarkedFallback.compress(Bitmap.CompressFormat.PNG, 100, out)
                            }

                            setImage(Uri.fromFile(file))
                            exitMoveObjectMode()
                            showTemporaryStatus("Object moved! (Harmonization failed: ${e.message})")
                        }
                    )
                }
            } catch (e: Exception) {
                android.util.Log.e("PhotoEditorViewModel", "Error in saveMoveObjectResult", e)
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    isProcessingImage = false
                    statusMessage = "Error: ${e.message}"
                }
            }
        }
    }

    /**
     * Exit Move Object mode (matches exitBgRemovalMode)
     */
    fun exitMoveObjectMode() {
        isMoveObjectMode = false
        isObjectSelectionMode = false
        extractedObjectBitmap = null
        backgroundForMoveMode = null
        segmentedMaskBitmap = null
        moveObjectSelectionMode = MoveObjectSelectionMode.NONE
        isMoveObjectManualPaintMode = false
        moveObjectManualPaintedMask = null
        statusMessage = ""
        isProcessingImage = false
    }

    /**
     * Go back to selection step from placement (matches background removal)
     */
    fun backToSelectionFromMoveObject() {
        extractedObjectBitmap = null
        backgroundForMoveMode = null
        segmentedMaskBitmap = null
        isObjectSelectionMode = true
        statusMessage = "Click on object to move"
    }

    /**
     * Set selection mode for move object (matches background removal)
     */
    /**
     * Update selection mode for move object (matches background removal)
     */
    fun updateMoveObjectSelectionMode(mode: MoveObjectSelectionMode) {
        android.util.Log.d("MoveObject", "updateMoveObjectSelectionMode called with mode: $mode")
        moveObjectSelectionMode = mode
        segmentedMaskBitmap = null // Clear previous mask

        // Clear manual mask painting state when starting new selection
        isMoveObjectManualPaintMode = false
        moveObjectManualPaintedMask = null

        statusMessage = when (mode) {
            MoveObjectSelectionMode.POINT -> "Tap on object to select"
            MoveObjectSelectionMode.BOX -> "Drag to draw box around object"
            MoveObjectSelectionMode.NONE -> "Select a mode to begin"
        }
        android.util.Log.d("MoveObject", "Selection mode updated. Status: $statusMessage")
    }

    /**
     * Handle point click for move object (matches background removal)
     */
    fun onMoveObjectImageClick(clickX: Float, clickY: Float, displayWidth: Float, displayHeight: Float) {
        android.util.Log.d("MoveObject", "onMoveObjectImageClick called: ($clickX, $clickY)")
        android.util.Log.d("MoveObject", "encoderResult: ${encoderResult != null}, isMoveObjectMode: $isMoveObjectMode, isObjectSelectionMode: $isObjectSelectionMode")

        if (encoderResult == null || !isMoveObjectMode) {
            android.util.Log.w("MoveObject", "Early return: encoderResult or isMoveObjectMode check failed")
            return
        }

        if (!isObjectSelectionMode) {
            android.util.Log.w("MoveObject", "Early return: not in object selection mode")
            return
        }

        // Store context if not already stored
        if (storedContext == null) {
            android.util.Log.w("MoveObject", "storedContext is null in onMoveObjectImageClick")
            return
        }

        android.util.Log.d("MoveObject", "Calling onImageClick with context")
        // Use the same logic as regular object selection
        onImageClick(clickX, clickY, displayWidth, displayHeight, storedContext!!)
    }

    /**
     * Handle box selection for move object (matches background removal)
     */
    fun onMoveObjectImageBox(boxRect: RectF, displayWidth: Float, displayHeight: Float) {
        android.util.Log.d("MoveObject", "onMoveObjectImageBox called")
        android.util.Log.d("MoveObject", "encoderResult: ${encoderResult != null}, isMoveObjectMode: $isMoveObjectMode, isObjectSelectionMode: $isObjectSelectionMode")

        if (encoderResult == null || !isMoveObjectMode) {
            android.util.Log.w("MoveObject", "Early return: encoderResult or isMoveObjectMode check failed")
            return
        }

        if (!isObjectSelectionMode) {
            android.util.Log.w("MoveObject", "Early return: not in object selection mode")
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            try {
                isProcessingImage = true
                statusMessage = "Generating mask..."

                encoderResult?.let { encResult ->
                    // Scale screen rect to original image coords
                    val scaleX = encResult.originalWidth.toFloat() / displayWidth
                    val scaleY = encResult.originalHeight.toFloat() / displayHeight

                    val originalRect = RectF(
                        boxRect.left * scaleX,
                        boxRect.top * scaleY,
                        boxRect.right * scaleX,
                        boxRect.bottom * scaleY
                    )

                    android.util.Log.d("MoveObject", "Box selection: screen rect=$boxRect, original rect=$originalRect")

                    val maskBitmap = zimExecutor?.runDecoder(encResult, originalRect)

                    withContext(Dispatchers.Main) {
                        segmentedMaskBitmap = maskBitmap
                        isProcessingImage = false
                        statusMessage = "Mask generated. Click Apply to move object."
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("MoveObject", "Error in onMoveObjectImageBox", e)
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    statusMessage = "Error generating mask: ${e.message}"
                    isProcessingImage = false
                }
            }
        }
    }

    /**
     * Start manual mask painting for move object
     */
    fun startMoveObjectManualMaskPainting() {
        if (segmentedMaskBitmap == null) {
            statusMessage = "Please select an object first"
            return
        }

        // Copy current mask to manual paint mask
        moveObjectManualPaintedMask = segmentedMaskBitmap?.copy(Bitmap.Config.ARGB_8888, true)
            ?: Bitmap.createBitmap(originalImageWidth, originalImageHeight, Bitmap.Config.ARGB_8888)

        isMoveObjectManualPaintMode = true
        statusMessage = "Paint on the mask to refine it"
    }

    /**
     * Exit manual mask painting for move object
     */
    fun exitMoveObjectManualMaskPainting() {
        isMoveObjectManualPaintMode = false
        moveObjectMaskBackup = null // Clear backup since changes are being kept
        statusMessage = if (segmentedMaskBitmap != null) {
            "Mask refined! Click Extract Object to continue"
        } else {
            "Click on object to move"
        }
    }

    /**
     * Cancel manual mask painting for move object (discard changes)
     */
    fun cancelMoveObjectManualMaskPainting() {
        isMoveObjectManualPaintMode = false
        // Restore original mask from backup to discard changes
        segmentedMaskBitmap = moveObjectMaskBackup?.copy(Bitmap.Config.ARGB_8888, true)
        moveObjectManualPaintedMask = null
        moveObjectMaskBackup = null // Clear backup
        statusMessage = if (segmentedMaskBitmap != null) {
            "Mask generated. Click Extract Object to continue"
        } else {
            "Click on object to move"
        }
    }

    /**
     * Apply manually painted mask for move object
     */
    fun applyMoveObjectManualMask(updatedMask: Bitmap) {
        moveObjectManualPaintedMask = updatedMask
        segmentedMaskBitmap = updatedMask.copy(Bitmap.Config.ARGB_8888, true)
    }
}

enum class ImageFormat(val extension: String, val compressFormat: Bitmap.CompressFormat) {
    JPG("jpg", Bitmap.CompressFormat.JPEG),
    PNG("png", Bitmap.CompressFormat.PNG),
    WEBP("webp", Bitmap.CompressFormat.WEBP)
}
