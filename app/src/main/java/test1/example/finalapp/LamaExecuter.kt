package test1.example.finalapp

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Build
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import test1.example.finalapp.utils.AIWatermarkHelper
import test1.example.finalapp.utils.ImageUtils
import java.io.File
import java.io.FileOutputStream
import java.nio.FloatBuffer
import kotlin.math.min

class LamaExecutor(context: Context) {

    private val env = OrtEnvironment.getEnvironment()
    private val session: OrtSession

    init {
        val modelFileName = "lama_fp32.onnx"
        val modelFile = File(context.cacheDir, modelFileName)

        try {
            if (!modelFile.exists()) {
                context.assets.open(modelFileName).use { inputStream ->
                    FileOutputStream(modelFile).use { outputStream ->
                        inputStream.copyTo(outputStream)
                    }
                }
            }

            // Try to use NNAPI hardware acceleration if the device supports it
            val sessionOptions = OrtSession.SessionOptions()
            sessionOptions.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                try {
                    sessionOptions.addNnapi()
                } catch (_: Exception) {
                    // no big deal, we'll just use CPU instead
                }
            }

            session = env.createSession(modelFile.absolutePath, sessionOptions)
        } catch (e: Exception) {
            e.printStackTrace()
            throw RuntimeException("Failed to load LaMa model", e)
        }
    }

    fun runInpainting(originalBitmap: Bitmap, maskBitmap: Bitmap): Bitmap {
        // Fix for hardware bitmaps on Android O+ - need to convert to software
        val softwareBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                                  originalBitmap.config == Bitmap.Config.HARDWARE) {
            originalBitmap.copy(Bitmap.Config.ARGB_8888, true)
        } else {
            originalBitmap
        }

        // 2. RESIZE: STRICTLY 512x512
        // Your specific ONNX model requires exactly 512x512 inputs.
        // We cannot use dynamic sizes (like 1024) with this model file.
        val modelSize = 512

        val resizedImage = Bitmap.createScaledBitmap(softwareBitmap, modelSize, modelSize, true)
        val rawMask = Bitmap.createScaledBitmap(maskBitmap, modelSize, modelSize, true)

        // 3. DILATE MASK
        val dilatedMask = dilateMask(rawMask, 10)

        // Prepare Tensors (512x512)
        val imageBuffer = ImageUtils.bitmapToFloatBuffer(resizedImage, modelSize, modelSize)
        val imageTensor = OnnxTensor.createTensor(env, imageBuffer, longArrayOf(1, 3, modelSize.toLong(), modelSize.toLong()))

        val maskBuffer = bitmapToSingleChannelBuffer(dilatedMask)
        val maskTensor = OnnxTensor.createTensor(env, maskBuffer, longArrayOf(1, 1, modelSize.toLong(), modelSize.toLong()))

        val inputs = mapOf("image" to imageTensor, "mask" to maskTensor)

        // Run Inference
        val result = session.run(inputs)

        // 4. HANDLING OUTPUT
        val outputValue = result.get(0).value

        val floatArray: FloatArray = if (outputValue is OnnxTensor) {
            val buffer = outputValue.floatBuffer
            val arr = FloatArray(buffer.remaining())
            buffer.get(arr)
            arr
        } else {
            try {
                val rawArray = outputValue as Array<Array<Array<FloatArray>>>
                flatten4DArray(rawArray)
            } catch (e: Exception) {
                throw RuntimeException("Unexpected output type: ${outputValue.javaClass.name}", e)
            }
        }

        imageTensor.close()
        maskTensor.close()
        result.close()

        // 5. CONVERT TO BITMAP (With Auto-Scaling Fix)
        val inpaintedSmall = floatArrayToBitmap(floatArray, modelSize, modelSize)

        // 6. UPSCALING: Resize the 512x512 result back to ORIGINAL dimensions
        val upscaledResult = Bitmap.createScaledBitmap(inpaintedSmall, originalBitmap.width, originalBitmap.height, true)

        // 7. ADD AI WATERMARK
        val watermarkedResult = AIWatermarkHelper.addAIWatermark(upscaledResult)

        return watermarkedResult
    }

    private fun flatten4DArray(data: Array<Array<Array<FloatArray>>>): FloatArray {
        val batch = data.size
        val channels = data[0].size
        val height = data[0][0].size
        val width = data[0][0][0].size

        val flat = FloatArray(batch * channels * height * width)
        var index = 0

        for (b in 0 until batch) {
            for (c in 0 until channels) {
                for (h in 0 until height) {
                    val row = data[b][c][h]
                    System.arraycopy(row, 0, flat, index, width)
                    index += width
                }
            }
        }
        return flat
    }

    private fun floatArrayToBitmap(data: FloatArray, width: Int, height: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(width * height)
        val stride = width * height

        // --- ADAPTIVE SCALING FIX ---
        // Prevents white output if model returns 0..255 instead of 0..1
        var maxVal = 0f
        for (i in 0 until min(data.size, 1000)) {
            if (data[i] > maxVal) maxVal = data[i]
        }
        val multiplier = if (maxVal > 1.0f) 1.0f else 255.0f

        for (i in 0 until stride) {
            val r = (data[i] * multiplier).toInt().coerceIn(0, 255)
            val g = (data[i + stride] * multiplier).toInt().coerceIn(0, 255)
            val b = (data[i + 2 * stride] * multiplier).toInt().coerceIn(0, 255)
            pixels[i] = Color.rgb(r, g, b)
        }
        bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
        return bitmap
    }

    private fun dilateMask(source: Bitmap, radius: Int): Bitmap {
        val width = source.width
        val height = source.height
        val pixels = IntArray(width * height)
        source.getPixels(pixels, 0, width, 0, 0, width, height)
        val tempPixels = IntArray(width * height)
        val finalPixels = IntArray(width * height)

        for (y in 0 until height) {
            for (x in 0 until width) {
                if (isMaskPixel(pixels[y * width + x])) {
                    val start = (x - radius).coerceAtLeast(0)
                    val end = (x + radius).coerceAtMost(width - 1)
                    for (i in start..end) tempPixels[y * width + i] = Color.WHITE
                } else if (tempPixels[y * width + x] != Color.WHITE) {
                    tempPixels[y * width + x] = Color.BLACK
                }
            }
        }
        for (x in 0 until width) {
            for (y in 0 until height) {
                if (tempPixels[y * width + x] == Color.WHITE) {
                    val start = (y - radius).coerceAtLeast(0)
                    val end = (y + radius).coerceAtMost(height - 1)
                    for (i in start..end) finalPixels[i * width + x] = Color.WHITE
                } else if (finalPixels[y * width + x] != Color.WHITE) {
                    finalPixels[y * width + x] = Color.BLACK
                }
            }
        }
        return Bitmap.createBitmap(finalPixels, width, height, Bitmap.Config.ARGB_8888)
    }

    private fun isMaskPixel(color: Int): Boolean {
        return Color.red(color) > 128
    }

    private fun bitmapToSingleChannelBuffer(bitmap: Bitmap): FloatBuffer {
        val width = bitmap.width
        val height = bitmap.height
        val buffer = FloatBuffer.allocate(width * height)
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        for (pixel in pixels) {
            val value = if (Color.red(pixel) > 128) 1.0f else 0.0f
            buffer.put(value)
        }
        buffer.rewind()
        return buffer
    }
}