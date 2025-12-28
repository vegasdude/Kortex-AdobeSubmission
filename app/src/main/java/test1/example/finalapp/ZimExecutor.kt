package test1.example.finalapp

import android.content.Context
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import ai.onnxruntime.OnnxTensor
import android.graphics.Bitmap
import test1.example.finalapp.utils.ImageUtils
import java.nio.FloatBuffer
import java.util.Collections

class ZimExecutor(context: Context) {

    private val env = OrtEnvironment.getEnvironment()
    private val encoderSession: OrtSession
    private val decoderSession: OrtSession

    init {
        // Load the SAM model files from assets
        val encoderBytes = context.assets.open("sam_encoder.onnx").readBytes()
        val decoderBytes = context.assets.open("sam_decoder.onnx").readBytes()
        encoderSession = env.createSession(encoderBytes)
        decoderSession = env.createSession(decoderBytes)
    }

    // Stores the heavy encoder output so we don't have to recompute it
    // SAM spits out image_embeddings (1x256x64x64)
    data class EncoderResult(
        val imageEmbeddings: OnnxTensor,
        val originalWidth: Int,
        val originalHeight: Int,
        val modelInputSize: Int = 1024  // SAM wants 1024x1024
    )

    // Step 1: Run the encoder (this is the slow part)
    // Only do this ONCE when you first load the image, then reuse the embeddings
    fun runEncoder(bitmap: Bitmap): EncoderResult {
        // Remember the original size before we resize
        val originalWidth = bitmap.width
        val originalHeight = bitmap.height

        val floatBuffer = ImageUtils.bitmapToFloatBuffer(bitmap)

        // Input Shape: [1, 3, 1024, 1024] - SAM model expects 1024x1024
        val modelInputSize = 1024
        val inputShape = longArrayOf(1, 3, modelInputSize.toLong(), modelInputSize.toLong())
        val inputTensor = OnnxTensor.createTensor(env, floatBuffer, inputShape)

        // Run Inference
        val results = encoderSession.run(Collections.singletonMap("image", inputTensor))

        // SAM only gives us image_embeddings (simpler than ZIM)
        val embeddings = results.get("image_embeddings").get() as OnnxTensor

        return EncoderResult(
            imageEmbeddings = embeddings,
            originalWidth = originalWidth,
            originalHeight = originalHeight,
            modelInputSize = modelInputSize
        )
    }

    // Step 2: Run the decoder (this is quick)
    // Do this every time the user taps to select something
    fun runDecoder(
        encoderResult: EncoderResult,
        clickX: Float,
        clickY: Float
    ): Bitmap {
        // Convert the tap coordinates from the actual image size to model's 1024x1024 space
        val scaleX = encoderResult.modelInputSize.toFloat() / encoderResult.originalWidth.toFloat()
        val scaleY = encoderResult.modelInputSize.toFloat() / encoderResult.originalHeight.toFloat()

        val transformedClickX = clickX * scaleX
        val transformedClickY = clickY * scaleY

        android.util.Log.d("ZimExecutor", "Original image: ${encoderResult.originalWidth}x${encoderResult.originalHeight}")
        android.util.Log.d("ZimExecutor", "Model size: ${encoderResult.modelInputSize}x${encoderResult.modelInputSize}")
        android.util.Log.d("ZimExecutor", "Scale factors: scaleX=$scaleX, scaleY=$scaleY")
        android.util.Log.d("ZimExecutor", "Input click: ($clickX, $clickY) -> Model click: ($transformedClickX, $transformedClickY)")

        // --- Prepare Point Coords ---
        // SAM expects a batch of points. We usually send [Click, Padding].
        // Shape: [1, 2, 2] (Batch=1, Points=2, Coords=2)
        val pointsBuffer = FloatBuffer.allocate(4) // 2 points * 2 coords
        pointsBuffer.put(transformedClickX)
        pointsBuffer.put(transformedClickY)
        pointsBuffer.put(2.0f) // Padding point X
        pointsBuffer.put(2.0f) // Padding point Y
        pointsBuffer.rewind()
        val pointCoords = OnnxTensor.createTensor(env, pointsBuffer, longArrayOf(1, 2, 2))

        // --- Prepare Point Labels ---
        // 1 = Foreground, -1 = Padding
        // Shape: [1, 2]
        val labelsBuffer = FloatBuffer.allocate(2)
        labelsBuffer.put(1.0f)  // 1.0 = Foreground (The click)
        labelsBuffer.put(-1.0f) // -1.0 = Padding point label
        labelsBuffer.rewind()
        val pointLabels = OnnxTensor.createTensor(env, labelsBuffer, longArrayOf(1, 2))

        // --- Run Inference ---
        // SAM decoder only needs: image_embeddings, point_coords, point_labels
        val inputs = mapOf(
            "image_embeddings" to encoderResult.imageEmbeddings,
            "point_coords" to pointCoords,
            "point_labels" to pointLabels
        )

        val output = decoderSession.run(inputs)

        // Process the output and return resized mask
        val resizedMask = processMaskOutput(output, pointCoords, pointLabels, encoderResult, useBestMaskSelection = true)

        return resizedMask
    }

    /**
     * Run Decoder with Box Prompt.
     * This is fast. Run this when the user draws a bounding box.
     * Inputs: Top-Left (Label 2) and Bottom-Right (Label 3) coordinates.
     *
     * @param encoderResult The cached encoder output containing original dimensions
     * @param box RectF containing the bounding box in original image coordinates
     * @return Bitmap of the segmentation mask, resized to original dimensions
     */
    fun runDecoder(
        encoderResult: EncoderResult,
        box: android.graphics.RectF
    ): Bitmap {
        // --- Transform coordinates from original image space to model input space ---
        val scaleX = encoderResult.modelInputSize.toFloat() / encoderResult.originalWidth.toFloat()
        val scaleY = encoderResult.modelInputSize.toFloat() / encoderResult.originalHeight.toFloat()

        val tlX = box.left * scaleX
        val tlY = box.top * scaleY
        val brX = box.right * scaleX
        val brY = box.bottom * scaleY

        android.util.Log.d("ZimExecutor", "Box prompt: TL($tlX, $tlY) BR($brX, $brY)")

        // --- Prepare Point Coords (2 points) ---
        // Shape: [1, 2, 2]
        val pointsBuffer = FloatBuffer.allocate(4)
        pointsBuffer.put(tlX)
        pointsBuffer.put(tlY) // Top Left
        pointsBuffer.put(brX)
        pointsBuffer.put(brY) // Bottom Right
        pointsBuffer.rewind()
        val pointCoords = OnnxTensor.createTensor(env, pointsBuffer, longArrayOf(1, 2, 2))

        // --- Prepare Point Labels ---
        // 2.0 = Top-Left, 3.0 = Bottom-Right
        val labelsBuffer = FloatBuffer.allocate(2)
        labelsBuffer.put(2.0f)
        labelsBuffer.put(3.0f)
        labelsBuffer.rewind()
        val pointLabels = OnnxTensor.createTensor(env, labelsBuffer, longArrayOf(1, 2))

        // --- Run Inference ---
        val inputs = mapOf(
            "image_embeddings" to encoderResult.imageEmbeddings,
            "point_coords" to pointCoords,
            "point_labels" to pointLabels
        )

        val output = decoderSession.run(inputs)

        // Process the output and return resized mask
        // For box prompts, usually the first mask is good, so we don't need complex selection
        val resizedMask = processMaskOutput(output, pointCoords, pointLabels, encoderResult, useBestMaskSelection = false)

        return resizedMask
    }

    /**
     * Private helper to process mask output from decoder.
     * Extracts common logic for both point and box prompts.
     *
     * @param output The output from decoderSession.run()
     * @param pointCoords The point coordinates tensor (to be closed)
     * @param pointLabels The point labels tensor (to be closed)
     * @param encoderResult The encoder result containing original dimensions
     * @param useBestMaskSelection If true, uses sophisticated mask selection; if false, uses first mask
     * @return Bitmap of the segmentation mask, resized to original dimensions
     */
    private fun processMaskOutput(
        output: OrtSession.Result,
        pointCoords: OnnxTensor,
        pointLabels: OnnxTensor,
        encoderResult: EncoderResult,
        useBestMaskSelection: Boolean
    ): Bitmap {
        // Get Output Mask - Shape: [1, 4, 1024, 1024] (4 masks)
        android.util.Log.d("ZimExecutor", "Decoder output size: ${output?.size()}")

        // Add comprehensive null checking
        if (output == null) {
            throw IllegalStateException("Decoder output is null")
        }

        val masksResult = output.get("masks")
        android.util.Log.d("ZimExecutor", "Masks result: ${masksResult != null}")

        if (masksResult == null) {
            throw IllegalStateException("Could not get 'masks' from decoder output")
        }

        val masksValue = masksResult.get()
        android.util.Log.d("ZimExecutor", "Masks value: ${true}")

        val maskTensor = masksValue as? OnnxTensor
        android.util.Log.d("ZimExecutor", "Mask tensor: ${maskTensor != null}")

        if (maskTensor == null) {
            throw IllegalStateException("Could not cast masks to OnnxTensor")
        }

        val tensorShape = maskTensor.info.shape
        android.util.Log.d("ZimExecutor", "Tensor shape: ${tensorShape.contentToString()}")

        // Get the actual shape from tensor
        // Expected: [1, 4, 1024, 1024] or [1, 1, 1024, 1024]
        val batch = tensorShape[0].toInt()
        val numMasks = tensorShape[1].toInt()
        val maskHeight = tensorShape[2].toInt()
        val maskWidth = tensorShape[3].toInt()

        android.util.Log.d("ZimExecutor", "Actual masks: batch=$batch, numMasks=$numMasks, height=$maskHeight, width=$maskWidth")

        val allMasksBuffer = maskTensor.floatBuffer
        val maskSize = maskHeight * maskWidth
        val totalSize = batch * numMasks * maskSize

        // Read all mask data
        val allMasks = FloatArray(totalSize)
        allMasksBuffer.rewind()
        allMasksBuffer.get(allMasks, 0, totalSize)

        // Select the best mask
        val bestMaskIndex = if (useBestMaskSelection) {
            // Find the best mask among all available masks
            // We want a mask that is:
            // 1. Has the highest confidence near the click point
            // 2. Compact (not scattered)
            // 3. Reasonable size (not too big, not too small)
            var bestIdx = 0
            var bestScore = Float.NEGATIVE_INFINITY

            for (maskIdx in 0 until numMasks) {
                val startIdx = maskIdx * maskSize
                val endIdx = startIdx + maskSize

                // Calculate statistics for this mask
                var positiveSum = 0f
                var positiveCount = 0
                var maxValue = Float.NEGATIVE_INFINITY
                var minX = maskWidth
                var maxX = 0
                var minY = maskHeight
                var maxY = 0

                for (i in startIdx until endIdx) {
                    val value = allMasks[i]
                    if (value > 0) {
                        positiveSum += value
                        positiveCount++
                        if (value > maxValue) maxValue = value

                        // Track bounding box
                        val localIdx = i - startIdx
                        val x = localIdx % maskWidth
                        val y = localIdx / maskWidth
                        if (x < minX) minX = x
                        if (x > maxX) maxX = x
                        if (y < minY) minY = y
                        if (y > maxY) maxY = y
                    }
                }

                if (positiveCount == 0) continue

                // Calculate quality metrics
                val avgConfidence = positiveSum / positiveCount

                // Calculate compactness: ratio of positive pixels to bounding box area
                val bboxWidth = (maxX - minX + 1).coerceAtLeast(1)
                val bboxHeight = (maxY - minY + 1).coerceAtLeast(1)
                val bboxArea = bboxWidth * bboxHeight
                val compactness = positiveCount.toFloat() / bboxArea.toFloat()

                // Penalize masks that are too large (likely multiple objects)
                val sizePenalty = if (positiveCount > maskSize * 0.3f) {
                    // More than 30% of image is segmented - likely too much
                    0.5f
                } else {
                    1.0f
                }

                // Combined score: balance confidence, compactness, and size
                // Higher score = better mask
                val score = (avgConfidence * 0.4f + compactness * 0.4f + maxValue * 0.2f) * sizePenalty

                android.util.Log.d("ZimExecutor", "Mask $maskIdx: score=$score, avgConf=$avgConfidence, compact=$compactness, pixels=$positiveCount, size=${bboxWidth}x${bboxHeight}")

                if (score > bestScore) {
                    bestScore = score
                    bestIdx = maskIdx
                }
            }

            android.util.Log.d("ZimExecutor", "Selected mask $bestIdx with score $bestScore")
            bestIdx
        } else {
            // For box prompts, the first mask is usually the best
            android.util.Log.d("ZimExecutor", "Using first mask (box prompt mode)")
            0
        }

        // Extract ONLY the best mask
        val bestMaskArray = FloatArray(maskSize)
        val startIndex = bestMaskIndex * maskSize
        System.arraycopy(allMasks, startIndex, bestMaskArray, 0, maskSize)

        // Convert mask to bitmap at model output size
        val maskBitmap = ImageUtils.maskToBitmap(bestMaskArray, maskWidth, maskHeight)

        // Resize mask to ORIGINAL image dimensions (not 1024x1024)
        val resizedMask = Bitmap.createScaledBitmap(maskBitmap, encoderResult.originalWidth, encoderResult.originalHeight, true)

        // Clean up tensors (Important for memory!)
        // Note: Do NOT close encoderResult.imageEmbeddings - it's reused for multiple clicks
        pointCoords.close()
        pointLabels.close()
        output.close()

        return resizedMask
    }
}
