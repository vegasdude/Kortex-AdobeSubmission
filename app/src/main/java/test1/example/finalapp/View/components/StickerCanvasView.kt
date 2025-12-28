package test1.example.finalapp.View.components

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import test1.example.finalapp.utils.FontManager
import kotlin.math.atan2
import kotlin.math.sqrt


class StickerCanvasView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    // Background image
    private var backgroundBitmap: Bitmap? = null
    private val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    // Text stickers
    private val textStickers = mutableListOf<TextSticker>()
    private var selectedSticker: TextSticker? = null

    // Paint objects
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 48f
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
    }

    private val selectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#2196F3")  // Changed from green to blue
        style = Paint.Style.STROKE
        strokeWidth = 4f
        pathEffect = DashPathEffect(floatArrayOf(10f, 10f), 0f)
    }

    private val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    private val handleBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#2196F3")  // Changed from green to blue
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }

    // Gesture detection
    private var activePointerId = MotionEvent.INVALID_POINTER_ID
    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private var initialRotation = 0f
    private var initialAngle = 0f
    private var initialScale = 1f
    private var initialDistance = 0f

    private enum class TouchMode {
        NONE, DRAG, ROTATE, DELETE, SCALE
    }
    private var touchMode = TouchMode.NONE

    // Gesture detectors
    private val gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
            handleTap(e.x, e.y)
            return true
        }

        override fun onDoubleTap(e: MotionEvent): Boolean {
            selectedSticker?.let { sticker ->
                onTextEditListener?.invoke(sticker)
            }
            return true
        }
    })

    private val scaleGestureDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(detector: ScaleGestureDetector): Boolean {
            selectedSticker?.let { sticker ->
                val scaleFactor = detector.scaleFactor
                val newScale = (sticker.scale * scaleFactor).coerceIn(0.3f, 3.0f)
                val updated = sticker.copy(scale = newScale)
                updateSelectedSticker(updated)
                invalidate()
            }
            return true
        }
    })

    // Callbacks
    var onTextEditListener: ((TextSticker) -> Unit)? = null
    var onStickerSelectedListener: ((TextSticker?) -> Unit)? = null
    var onStickerChangedListener: (() -> Unit)? = null

    init {
        setLayerType(LAYER_TYPE_SOFTWARE, null)
    }

    /**
     * Set the background image for the canvas
     */
    fun setBackgroundImage(bitmap: Bitmap?) {
        backgroundBitmap = bitmap
        invalidate()
    }

    /**
     * Add a new text sticker to the canvas
     */
    fun addTextSticker(text: String = "Text") {
        val centerX = width / 2f
        val centerY = height / 2f

        val sticker = TextSticker(
            text = text,
            x = centerX,
            y = centerY,
            fontSize = 48f,
            color = Color.WHITE
        )

        textStickers.add(sticker)
        selectSticker(sticker)
        onStickerChangedListener?.invoke()
    }

    fun removeSelectedSticker() {
        selectedSticker?.let { sticker ->
            textStickers.remove(sticker)
            selectedSticker = null
            onStickerSelectedListener?.invoke(null)
            invalidate()
            onStickerChangedListener?.invoke()
        }
    }

    //get the currently selected sticker
    fun getSelectedSticker(): TextSticker? = selectedSticker

    //update the selected sticker
    fun updateSelectedSticker(sticker: TextSticker) {
        val index = textStickers.indexOfFirst { it.id == sticker.id }
        if (index != -1) {
            textStickers[index] = sticker
            selectedSticker = sticker
            invalidate()
            onStickerChangedListener?.invoke()
        }
    }

    //get all text stickers
    fun getTextStickers(): List<TextSticker> = textStickers.toList()

    //restore text stickers with coordinate transformation
    fun restoreTextStickers(stickers: List<TextSticker>, originalCanvasWidth: Float, originalCanvasHeight: Float) {
        textStickers.clear()

        // Calculate scale factors to convert from original canvas to current canvas
        val scaleX = if (originalCanvasWidth > 0) width.toFloat() / originalCanvasWidth else 1f
        val scaleY = if (originalCanvasHeight > 0) height.toFloat() / originalCanvasHeight else 1f
        val avgScale = (scaleX + scaleY) / 2f

        // Scale each sticker's coordinates and font size to match current canvas
        stickers.forEach { sticker ->
            val scaledSticker = sticker.copy(
                x = sticker.x * scaleX,
                y = sticker.y * scaleY,
                fontSize = sticker.fontSize * avgScale,
                isSelected = false  // Ensure stickers start unselected
                // Note: rotation and scale (user's pinch-zoom) are NOT scaled - they're preserved as-is
            )
            textStickers.add(scaledSticker)
        }

        selectedSticker = null
        onStickerSelectedListener?.invoke(null)
        onStickerChangedListener?.invoke()  // Notify that stickers have changed
        invalidate()
    }


    fun clearStickers() {
        textStickers.clear()
        selectedSticker = null
        onStickerSelectedListener?.invoke(null)
        invalidate()
        onStickerChangedListener?.invoke()
    }

    //deselect the currently selected sticker
    fun deselectSticker() {
        selectedSticker?.let { sticker ->
            val index = textStickers.indexOfFirst { it.id == sticker.id }
            if (index != -1) {
                textStickers[index] = sticker.copy(isSelected = false)
            }
            selectedSticker = null
            onStickerSelectedListener?.invoke(null)
            invalidate()
        }
    }

    private fun selectSticker(sticker: TextSticker?) {
        // Deselect previous
        selectedSticker?.let { oldSelected ->
            val index = textStickers.indexOfFirst { it.id == oldSelected.id }
            if (index != -1) {
                textStickers[index] = oldSelected.copy(isSelected = false)
            }
        }

        // Select new
        sticker?.let { newSelected ->
            val index = textStickers.indexOfFirst { it.id == newSelected.id }
            if (index != -1) {
                textStickers[index] = newSelected.copy(isSelected = true)
                selectedSticker = textStickers[index]
            }
        } ?: run {
            selectedSticker = null
        }

        onStickerSelectedListener?.invoke(selectedSticker)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        // Draw background image
        backgroundBitmap?.let { bitmap ->
            val srcRect = Rect(0, 0, bitmap.width, bitmap.height)
            val dstRect = Rect(0, 0, width, height)
            canvas.drawBitmap(bitmap, srcRect, dstRect, backgroundPaint)
        }

        // Draw all text stickers
        textStickers.forEach { sticker ->
            drawTextSticker(canvas, sticker)
        }

        // Draw selection handles for selected sticker
        selectedSticker?.let { sticker ->
            drawSelectionHandles(canvas, sticker)
        }
    }

    private fun drawTextSticker(canvas: Canvas, sticker: TextSticker) {
        canvas.save()

        // Apply transformations
        canvas.translate(sticker.x, sticker.y)
        canvas.rotate(sticker.rotation)
        canvas.scale(sticker.scale, sticker.scale)

        // Configure text paint
        textPaint.textSize = sticker.fontSize
        textPaint.color = sticker.color
        textPaint.textAlign = sticker.align
        textPaint.typeface = FontManager.getTypeface(context, sticker.fontName)

        // Draw text with proper alignment
        val lines = sticker.text.split("\n")
        val lineHeight = textPaint.descent() - textPaint.ascent()
        val totalHeight = lineHeight * lines.size
        var y = -totalHeight / 2f + lineHeight / 2f + 10f  // Lowered by 10dp

        // Calculate max width for alignment
        val maxWidth = lines.maxOfOrNull { textPaint.measureText(it) } ?: 0f

        lines.forEach { line ->
            // Calculate x offset based on alignment
            val xOffset = when (sticker.align) {
                Paint.Align.LEFT -> -maxWidth / 2f
                Paint.Align.RIGHT -> maxWidth / 2f
                else -> 0f  // CENTER
            }
            canvas.drawText(line, xOffset, y, textPaint)
            y += lineHeight
        }

        canvas.restore()
    }

    private fun drawSelectionHandles(canvas: Canvas, sticker: TextSticker) {
        // Measure text dimensions
        textPaint.textSize = sticker.fontSize
        textPaint.typeface = FontManager.getTypeface(context, sticker.fontName)

        val lines = sticker.text.split("\n")
        val maxWidth = lines.maxOfOrNull { textPaint.measureText(it) } ?: 0f
        val lineHeight = textPaint.descent() - textPaint.ascent()
        val totalHeight = lineHeight * lines.size

        canvas.save()
        canvas.translate(sticker.x, sticker.y)
        canvas.rotate(sticker.rotation)

        val scaledWidth = maxWidth * sticker.scale
        val scaledHeight = totalHeight * sticker.scale
        val halfWidth = scaledWidth / 2f
        val halfHeight = scaledHeight / 2f

        // Draw selection rectangle
        val rect = RectF(-halfWidth, -halfHeight, halfWidth, halfHeight)
        canvas.drawRect(rect, selectionPaint)

        // Draw corner handles
        val handleRadius = 12f
        val handleOffset = 20f

        // Top-left - Delete handle
        val deleteX = -halfWidth - handleOffset
        val deleteY = -halfHeight - handleOffset
        canvas.drawCircle(deleteX, deleteY, handleRadius, handlePaint)
        canvas.drawCircle(deleteX, deleteY, handleRadius, handleBorderPaint)

        // Draw X symbol
        val xSize = 8f
        canvas.drawLine(deleteX - xSize, deleteY - xSize, deleteX + xSize, deleteY + xSize, handleBorderPaint)
        canvas.drawLine(deleteX - xSize, deleteY + xSize, deleteX + xSize, deleteY - xSize, handleBorderPaint)

        // Bottom-right - Rotate/Scale handle
        val rotateX = halfWidth + handleOffset
        val rotateY = halfHeight + handleOffset
        canvas.drawCircle(rotateX, rotateY, handleRadius, handlePaint)
        canvas.drawCircle(rotateX, rotateY, handleRadius, handleBorderPaint)

        // Draw rotate symbol (circular arrow)
        val path = Path()
        val arcRadius = 6f
        path.addArc(
            RectF(rotateX - arcRadius, rotateY - arcRadius, rotateX + arcRadius, rotateY + arcRadius),
            -90f, 270f
        )
        canvas.drawPath(path, handleBorderPaint)

        canvas.restore()
    }

    private fun handleTap(x: Float, y: Float) {
        // Check if any sticker was tapped (in reverse order to prioritize top stickers)
        for (i in textStickers.indices.reversed()) {
            val sticker = textStickers[i]
            textPaint.textSize = sticker.fontSize
            textPaint.typeface = FontManager.getTypeface(context, sticker.fontName)

            val lines = sticker.text.split("\n")
            val maxWidth = lines.maxOfOrNull { textPaint.measureText(it) } ?: 0f
            val lineHeight = textPaint.descent() - textPaint.ascent()
            val totalHeight = lineHeight * lines.size

            if (sticker.containsPoint(x, y, maxWidth, totalHeight)) {
                selectSticker(sticker)
                return
            }
        }

        // No sticker tapped, deselect
        deselectSticker()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        // Let gesture detectors see all events for proper double tap detection
        val gestureResult = gestureDetector.onTouchEvent(event)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val x = event.x
                val y = event.y

                selectedSticker?.let { sticker ->
                    // Check if handle was touched FIRST before other processing
                    textPaint.textSize = sticker.fontSize
                    textPaint.typeface = FontManager.getTypeface(context, sticker.fontName)

                    val lines = sticker.text.split("\n")
                    val maxWidth = lines.maxOfOrNull { textPaint.measureText(it) } ?: 0f
                    val lineHeight = textPaint.descent() - textPaint.ascent()
                    val totalHeight = lineHeight * lines.size

                    val scaledWidth = maxWidth * sticker.scale
                    val scaledHeight = totalHeight * sticker.scale

                    // Calculate handle positions in screen space
                    val angleRad = Math.toRadians(sticker.rotation.toDouble())
                    val cos = Math.cos(angleRad).toFloat()
                    val sin = Math.sin(angleRad).toFloat()

                    val halfWidth = scaledWidth / 2f
                    val halfHeight = scaledHeight / 2f
                    val handleOffset = 20f

                    // Delete handle (top-left)
                    val deleteLocalX = -halfWidth - handleOffset
                    val deleteLocalY = -halfHeight - handleOffset
                    val deleteX = sticker.x + deleteLocalX * cos - deleteLocalY * sin
                    val deleteY = sticker.y + deleteLocalX * sin + deleteLocalY * cos

                    // Rotate handle (bottom-right)
                    val rotateLocalX = halfWidth + handleOffset
                    val rotateLocalY = halfHeight + handleOffset
                    val rotateX = sticker.x + rotateLocalX * cos - rotateLocalY * sin
                    val rotateY = sticker.y + rotateLocalX * sin + rotateLocalY * cos

                    val handleTouchRadius = 40f

                    when {
                        distance(x, y, deleteX, deleteY) < handleTouchRadius -> {
                            touchMode = TouchMode.DELETE
                            lastTouchX = x
                            lastTouchY = y
                            activePointerId = event.getPointerId(0)
                            return true
                        }
                        distance(x, y, rotateX, rotateY) < handleTouchRadius -> {
                            touchMode = TouchMode.ROTATE
                            initialRotation = sticker.rotation
                            initialAngle = Math.toDegrees(
                                atan2((y - sticker.y).toDouble(), (x - sticker.x).toDouble())
                            ).toFloat()
                            initialScale = sticker.scale
                            initialDistance = distance(x, y, sticker.x, sticker.y)
                            lastTouchX = x
                            lastTouchY = y
                            activePointerId = event.getPointerId(0)
                            return true
                        }
                        sticker.containsPoint(x, y, maxWidth, totalHeight) -> {
                            touchMode = TouchMode.DRAG
                        }
                    }
                }

                lastTouchX = x
                lastTouchY = y
                activePointerId = event.getPointerId(0)

                // Let scale gesture detector handle if we're not in a special touch mode
                if (touchMode == TouchMode.NONE) {
                    scaleGestureDetector.onTouchEvent(event)
                }
            }

            MotionEvent.ACTION_MOVE -> {
                // Don't let gesture detectors interfere with rotation/delete/drag operations
                if (touchMode == TouchMode.ROTATE || touchMode == TouchMode.DELETE || touchMode == TouchMode.DRAG) {
                    val pointerIndex = event.findPointerIndex(activePointerId)
                    if (pointerIndex == -1) return true

                    val x = event.getX(pointerIndex)
                    val y = event.getY(pointerIndex)

                    selectedSticker?.let { sticker ->
                        when (touchMode) {
                            TouchMode.DRAG -> {
                                val dx = x - lastTouchX
                                val dy = y - lastTouchY
                                val updated = sticker.copy(
                                    x = sticker.x + dx,
                                    y = sticker.y + dy
                                )
                                updateSelectedSticker(updated)
                                invalidate()
                                onStickerChangedListener?.invoke()
                            }
                            TouchMode.ROTATE -> {
                                // Calculate rotation
                                val currentAngle = Math.toDegrees(
                                    atan2((y - sticker.y).toDouble(), (x - sticker.x).toDouble())
                                ).toFloat()
                                val newRotation = initialRotation + (currentAngle - initialAngle)

                                // Calculate scale
                                val currentDistance = distance(x, y, sticker.x, sticker.y)
                                val scaleFactor = currentDistance / initialDistance
                                val newScale = (initialScale * scaleFactor).coerceIn(0.3f, 3.0f)

                                val updated = sticker.copy(
                                    rotation = newRotation,
                                    scale = newScale
                                )
                                updateSelectedSticker(updated)
                                invalidate()
                                onStickerChangedListener?.invoke()
                            }
                            else -> {}
                        }
                    }

                    lastTouchX = x
                    lastTouchY = y
                } else {
                    // Let scale gesture detector handle when not in a special touch mode
                    scaleGestureDetector.onTouchEvent(event)
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (touchMode == TouchMode.DELETE) {
                    removeSelectedSticker()
                }
                touchMode = TouchMode.NONE
                activePointerId = MotionEvent.INVALID_POINTER_ID
            }
        }

        return gestureResult || true
    }

    private fun distance(x1: Float, y1: Float, x2: Float, y2: Float): Float {
        val dx = x2 - x1
        val dy = y2 - y1
        return sqrt(dx * dx + dy * dy)
    }
}
