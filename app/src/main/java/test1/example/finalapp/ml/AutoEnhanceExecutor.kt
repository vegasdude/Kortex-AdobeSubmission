package test1.example.finalapp.ml

import android.content.Context
import android.graphics.Bitmap
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.FloatBuffer
import java.util.Collections
import kotlin.math.exp

data class AnalysisResult(
    val params: EnhancedParams,
    val rationale: String,
    val rationaleConfidence: Float
)

data class EnhancedParams(
    val exposure: Float,
    val contrast: Float,
    val saturation: Float,
    val brightness: Float,
    val highlights: Float,
    val shadows: Float,
    val temperature: Float,
    val sharpness: Float
)

class AutoEnhanceExecutor(context: Context) {

    private val ortEnvironment = OrtEnvironment.getEnvironment()

    // Load these only when needed to save memory
    private val analyzerSession: OrtSession by lazy {
        ortEnvironment.createSession(
            readModelBytes(context, "analyzer_8param_v2.onnx"),
            OrtSession.SessionOptions()
        )
    }

    private val fixerSession: OrtSession by lazy {
        ortEnvironment.createSession(
            readModelBytes(context, "hdrnet_fixer_safe.onnx"),
            OrtSession.SessionOptions()
        )
    }

    // Step 1: Figure out what adjustments the image needs
    // Takes any size image, we'll resize it to 256x256 for analysis
    suspend fun analyzeImage(bitmap: Bitmap): AnalysisResult = withContext(Dispatchers.Default) {
        // First resize to what the analyzer expects
        val scaledBitmap = Bitmap.createScaledBitmap(bitmap, 256, 256, true)
        val floatBuffer = bitmapToFloatBuffer(scaledBitmap)

        // Package it up for the model
        val inputName = analyzerSession.inputNames.iterator().next()
        val shape = longArrayOf(1, 3, 256, 256)
        val inputTensor = OnnxTensor.createTensor(ortEnvironment, floatBuffer, shape)

        // 3. Run Inference
        val results = analyzerSession.run(Collections.singletonMap(inputName, inputTensor))

        // 4. Parse Results
        // Output 0: edit_params (1, 8)
        // Output 1: rationale_logits (1, 4)
        val paramsArray = (results[0].value as Array<FloatArray>)[0] // 8 floats
        val logitsArray = (results[1].value as Array<FloatArray>)[0] // 4 floats

        inputTensor.close()

        // Map float array to data class
        val params = EnhancedParams(
            exposure = paramsArray[0],
            contrast = paramsArray[1],
            saturation = paramsArray[2],
            brightness = paramsArray[3],
            highlights = paramsArray[4],
            shadows = paramsArray[5],
            temperature = paramsArray[6],
            sharpness = paramsArray[7]
        )

        // Parse Classification (Softmax manually)
        val (rationale, confidence) = parseRationale(logitsArray)

        AnalysisResult(params, rationale, confidence)
    }

    /**
     * STAGE 2: Apply the extracted parameters to the image with negligible values
     * This applies MobileViT parameters with minimal impact (scaled down to be negligible)
     */
    suspend fun applyParameters(bitmap: Bitmap, params: EnhancedParams): Bitmap = withContext(Dispatchers.Default) {
        // Create a mutable copy of the bitmap
        val resultBitmap = bitmap.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = android.graphics.Canvas(resultBitmap)
        val paint = android.graphics.Paint()

        // Scale down ALL parameters to be negligible (0.01x = 1% of original)
        val negligibleScale = 0.01f

        android.util.Log.d("AutoEnhance", "Applying parameters with negligible scale factor: $negligibleScale")
        android.util.Log.d("AutoEnhance", "Original -> Negligible: Exposure ${params.exposure} -> ${params.exposure * negligibleScale}")
        android.util.Log.d("AutoEnhance", "Original -> Negligible: Contrast ${params.contrast} -> ${1.0f + (params.contrast - 1.0f) * negligibleScale}")
        android.util.Log.d("AutoEnhance", "Original -> Negligible: Saturation ${params.saturation} -> ${1.0f + (params.saturation - 1.0f) * negligibleScale}")
        android.util.Log.d("AutoEnhance", "Original -> Negligible: Brightness ${params.brightness} -> ${params.brightness * negligibleScale}")

        // Build color matrix with negligible parameters
        val matrix = android.graphics.ColorMatrix()

        // Apply brightness (negligible)
        val brightnessMatrix = android.graphics.ColorMatrix(floatArrayOf(
            1f, 0f, 0f, 0f, params.brightness * 255f * negligibleScale,
            0f, 1f, 0f, 0f, params.brightness * 255f * negligibleScale,
            0f, 0f, 1f, 0f, params.brightness * 255f * negligibleScale,
            0f, 0f, 0f, 1f, 0f
        ))
        matrix.postConcat(brightnessMatrix)

        // Apply contrast (negligible - very close to 1.0)
        val scale = 1.0f + (params.contrast - 1.0f) * negligibleScale
        val translate = (1f - scale) * 0.5f * 255f
        val contrastMatrix = android.graphics.ColorMatrix(floatArrayOf(
            scale, 0f, 0f, 0f, translate,
            0f, scale, 0f, 0f, translate,
            0f, 0f, scale, 0f, translate,
            0f, 0f, 0f, 1f, 0f
        ))
        matrix.postConcat(contrastMatrix)

        // Apply saturation (negligible - very close to 1.0)
        val satMatrix = android.graphics.ColorMatrix()
        satMatrix.setSaturation(1.0f + (params.saturation - 1.0f) * negligibleScale)
        matrix.postConcat(satMatrix)

        // Apply exposure (negligible - exponential scaling minimal)
        val expScale = Math.pow(2.0, (params.exposure * negligibleScale).toDouble()).toFloat()
        val exposureMatrix = android.graphics.ColorMatrix(floatArrayOf(
            expScale, 0f, 0f, 0f, 0f,
            0f, expScale, 0f, 0f, 0f,
            0f, 0f, expScale, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        ))
        matrix.postConcat(exposureMatrix)

        // Apply temperature (negligible - color shift minimal)
        val tempShift = params.temperature * 0.2f * negligibleScale
        val temperatureMatrix = android.graphics.ColorMatrix(floatArrayOf(
            1f + tempShift, 0f, 0f, 0f, 0f,
            0f, 1f, 0f, 0f, 0f,
            0f, 0f, 1f - tempShift, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        ))
        matrix.postConcat(temperatureMatrix)

        // Apply the combined matrix
        paint.colorFilter = android.graphics.ColorMatrixColorFilter(matrix)
        canvas.drawBitmap(bitmap, 0f, 0f, paint)

        // Apply highlights and shadows with negligible values
        val highlightsNegligible = params.highlights * negligibleScale
        val shadowsNegligible = params.shadows * negligibleScale

        if (highlightsNegligible != 0f || shadowsNegligible != 0f) {
            val pixels = IntArray(resultBitmap.width * resultBitmap.height)
            resultBitmap.getPixels(pixels, 0, resultBitmap.width, 0, 0, resultBitmap.width, resultBitmap.height)

            for (i in pixels.indices) {
                val pixel = pixels[i]
                val r = android.graphics.Color.red(pixel)
                val g = android.graphics.Color.green(pixel)
                val b = android.graphics.Color.blue(pixel)

                // Calculate luminance to determine if it's highlight or shadow
                val luminance = (0.299f * r + 0.587f * g + 0.114f * b) / 255f

                // Apply highlights (affects bright areas) - negligible
                var newR = r
                var newG = g
                var newB = b

                if (luminance > 0.5f && highlightsNegligible != 0f) {
                    val weight = (luminance - 0.5f) * 2f // 0 to 1 for highlights
                    val adjust = highlightsNegligible * 255f * weight
                    newR = (newR + adjust).coerceIn(0f, 255f).toInt()
                    newG = (newG + adjust).coerceIn(0f, 255f).toInt()
                    newB = (newB + adjust).coerceIn(0f, 255f).toInt()
                }

                // Apply shadows (affects dark areas) - negligible
                if (luminance < 0.5f && shadowsNegligible != 0f) {
                    val weight = (0.5f - luminance) * 2f // 0 to 1 for shadows
                    val adjust = shadowsNegligible * 255f * weight
                    newR = (newR + adjust).coerceIn(0f, 255f).toInt()
                    newG = (newG + adjust).coerceIn(0f, 255f).toInt()
                    newB = (newB + adjust).coerceIn(0f, 255f).toInt()
                }

                pixels[i] = android.graphics.Color.rgb(newR, newG, newB)
            }

            resultBitmap.setPixels(pixels, 0, resultBitmap.width, 0, 0, resultBitmap.width, resultBitmap.height)
        }

        // Apply sharpness with negligible value
        val sharpnessNegligible = params.sharpness * negligibleScale
        if (sharpnessNegligible > 0.0005f) {
            applySharpen(resultBitmap, sharpnessNegligible)
        } else {
            resultBitmap
        }
    }

    /**
     * Apply sharpening filter
     */
    private fun applySharpen(bitmap: Bitmap, amount: Float): Bitmap {
        val kernel = floatArrayOf(
            0f, -amount, 0f,
            -amount, 1f + 4f * amount, -amount,
            0f, -amount, 0f
        )

        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        val result = IntArray(width * height)

        for (y in 1 until height - 1) {
            for (x in 1 until width - 1) {
                var r = 0f
                var g = 0f
                var b = 0f

                for (ky in -1..1) {
                    for (kx in -1..1) {
                        val pixel = pixels[(y + ky) * width + (x + kx)]
                        val k = kernel[(ky + 1) * 3 + (kx + 1)]
                        r += android.graphics.Color.red(pixel) * k
                        g += android.graphics.Color.green(pixel) * k
                        b += android.graphics.Color.blue(pixel) * k
                    }
                }

                result[y * width + x] = android.graphics.Color.rgb(
                    r.coerceIn(0f, 255f).toInt(),
                    g.coerceIn(0f, 255f).toInt(),
                    b.coerceIn(0f, 255f).toInt()
                )
            }
        }

        bitmap.setPixels(result, 0, width, 0, 0, width, height)
        return bitmap
    }

    /**
     * STAGE 3: Apply the Neural Fix (HDRNet).
     * Input: Original Bitmap (can be high res)
     * Output: Enhanced Bitmap
     */
    suspend fun applyNeuralFix(originalBitmap: Bitmap): Bitmap = withContext(Dispatchers.Default) {
        val width = originalBitmap.width
        val height = originalBitmap.height

        android.util.Log.d("AutoEnhance", "Starting neural enhancement - Input size: ${width}x${height}")

        // 1. Prepare Low Res Input (256x256) for the Grid Net
        val lowResBitmap = Bitmap.createScaledBitmap(originalBitmap, 256, 256, true)
        val lowResBuffer = bitmapToFloatBuffer(lowResBitmap)
        android.util.Log.d("AutoEnhance", "Created low-res input: 256x256")

        // 2. Prepare Full Res Input (Original Size) for the Guide Net
        // Note: For very large images (4K+), you might want to downscale slightly to avoid OOM
        val fullResBuffer = bitmapToFloatBuffer(originalBitmap)
        android.util.Log.d("AutoEnhance", "Created full-res input: ${width}x${height}")

        // 3. Create Tensors
        val lowResTensor = OnnxTensor.createTensor(ortEnvironment, lowResBuffer, longArrayOf(1, 3, 256, 256))
        val fullResTensor = OnnxTensor.createTensor(ortEnvironment, fullResBuffer, longArrayOf(1, 3, height.toLong(), width.toLong()))

        // 4. Run Inference
        android.util.Log.d("AutoEnhance", "Running neural enhancement inference...")
        val inputs = mapOf(
            "low_res_image" to lowResTensor,
            "full_res_image" to fullResTensor
        )
        val result = fixerSession.run(inputs)
        android.util.Log.d("AutoEnhance", "Neural enhancement inference complete")

        // 5. Post-process
        val outputTensor = result[0].value as Array<Array<Array<FloatArray>>> // (1, 3, H, W)
        // Flatten logic is complex here, handled by helper
        val outputBitmap = floatArrayToBitmap(outputTensor[0], width, height)
        android.util.Log.d("AutoEnhance", "Enhanced output created - Output size: ${outputBitmap.width}x${outputBitmap.height}")

        // Clean up
        lowResTensor.close()
        fullResTensor.close()
        result.close()

        outputBitmap
    }

    // --- Helpers ---

    private fun readModelBytes(context: Context, fileName: String): ByteArray {
        return context.assets.open(fileName).readBytes()
    }

    private fun bitmapToFloatBuffer(bitmap: Bitmap): FloatBuffer {
        val width = bitmap.width
        val height = bitmap.height
        val buffer = FloatBuffer.allocate(3 * width * height)

        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        // Planar structure: RRR...GGG...BBB...
        // Normalize [0, 255] -> [0.0, 1.0]

        // Red Channel
        for (i in pixels.indices) {
            buffer.put(((pixels[i] shr 16) and 0xFF) / 255.0f)
        }
        // Green Channel
        for (i in pixels.indices) {
            buffer.put(((pixels[i] shr 8) and 0xFF) / 255.0f)
        }
        // Blue Channel
        for (i in pixels.indices) {
            buffer.put((pixels[i] and 0xFF) / 255.0f)
        }

        buffer.rewind()
        return buffer
    }

    private fun floatArrayToBitmap(data: Array<Array<FloatArray>>, width: Int, height: Int): Bitmap {
        // data is [3][height][width]
        val pixels = IntArray(width * height)

        for (y in 0 until height) {
            for (x in 0 until width) {
                // Clamp to [0, 1] then convert to [0, 255]
                val r = (data[0][y][x].coerceIn(0f, 1f) * 255).toInt()
                val g = (data[1][y][x].coerceIn(0f, 1f) * 255).toInt()
                val b = (data[2][y][x].coerceIn(0f, 1f) * 255).toInt()

                // Combine to ARGB
                pixels[y * width + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }

        return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
    }

    private fun parseRationale(logits: FloatArray): Pair<String, Float> {
        // Softmax
        val maxLogit = logits.maxOrNull() ?: 0f
        val exp = logits.map { exp(it - maxLogit) }
        val sumExp = exp.sum()
        val probs = exp.map { it / sumExp }

        val maxIdx = probs.indices.maxByOrNull { probs[it] } ?: 0
        val confidence = probs[maxIdx]

        val label = when (maxIdx) {
            1 -> "Underexposed"
            2 -> "Overexposed"
            3 -> "Low Contrast"
            else -> "Balanced"
        }
        return Pair(label, confidence)
    }
}