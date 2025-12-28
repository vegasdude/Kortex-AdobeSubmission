package test1.example.finalapp.utils

import android.graphics.Bitmap
import android.graphics.Color
import java.nio.charset.StandardCharsets

// LSB Watermarking - hides data in the least significant bits of pixels
// Basically invisible to the eye but the data is there if you know how to look
//
// What it does:
// - Hide text messages in images
// - Hide image logos in images
// - Uses the blue channel (safest visually)
// - Checks if there's enough space before encoding
object LSBWatermarkUtil {

    // Magic numbers to identify what kind of watermark it is
    private const val TEXT_WATERMARK_MARKER = 0x54455854 // spells "TEXT"
    private const val IMAGE_WATERMARK_MARKER = 0x494D4147 // spells "IMAG"

    // Don't let watermarks get too crazy big
    private const val MAX_WATERMARK_SIZE = 1024 * 1024 // 1MB should be plenty

    // Different results we can get back from watermark operations
    sealed class WatermarkResult {
        data class Success(val bitmap: Bitmap) : WatermarkResult()
        data class TextSuccess(val text: String) : WatermarkResult()
        data class Error(val message: String) : WatermarkResult()
    }

    // Hides a text message in an image
    fun encodeTextWatermark(sourceBitmap: Bitmap, message: String): WatermarkResult {
        try {
            if (message.isEmpty()) {
                return WatermarkResult.Error("Message cannot be empty")
            }

            // Turn the text into bytes
            val messageBytes = message.toByteArray(StandardCharsets.UTF_8)

            // Make sure the image is big enough to hold the message
            val requiredBits = 32 + 32 + (messageBytes.size * 8) // marker + length + actual message
            val availableBits = sourceBitmap.width * sourceBitmap.height

            if (requiredBits > availableBits) {
                return WatermarkResult.Error(
                    "Message too large. Available: ${availableBits / 8} bytes, Required: ${requiredBits / 8} bytes"
                )
            }

            // Create mutable copy
            val watermarkedBitmap = sourceBitmap.copy(Bitmap.Config.ARGB_8888, true)

            var bitIndex = 0

            // Write watermark type marker (32 bits)
            bitIndex = writeBitsToImage(watermarkedBitmap, TEXT_WATERMARK_MARKER, bitIndex, 32)

            // Write message length (32 bits)
            bitIndex = writeBitsToImage(watermarkedBitmap, messageBytes.size, bitIndex, 32)

            // Write message bytes
            for (byte in messageBytes) {
                bitIndex = writeBitsToImage(watermarkedBitmap, byte.toInt() and 0xFF, bitIndex, 8)
            }

            return WatermarkResult.Success(watermarkedBitmap)

        } catch (e: Exception) {
            return WatermarkResult.Error("Encoding failed: ${e.message}")
        }
    }

    // Pulls out the hidden text message from an image
    fun decodeTextWatermark(watermarkedBitmap: Bitmap): WatermarkResult {
        try {
            var bitIndex = 0

            // Read watermark type marker
            val marker = readBitsFromImage(watermarkedBitmap, bitIndex, 32)
            bitIndex += 32

            if (marker != TEXT_WATERMARK_MARKER) {
                return WatermarkResult.Error("No text watermark found in this image")
            }

            // Read message length
            val messageLength = readBitsFromImage(watermarkedBitmap, bitIndex, 32)
            bitIndex += 32

            if (messageLength <= 0 || messageLength > MAX_WATERMARK_SIZE) {
                return WatermarkResult.Error("Invalid watermark length: $messageLength")
            }

            // Read message bytes
            val messageBytes = ByteArray(messageLength)
            for (i in messageBytes.indices) {
                messageBytes[i] = readBitsFromImage(watermarkedBitmap, bitIndex, 8).toByte()
                bitIndex += 8
            }

            // Convert to string
            val message = String(messageBytes, StandardCharsets.UTF_8)
            return WatermarkResult.TextSuccess(message)

        } catch (e: Exception) {
            return WatermarkResult.Error("Decoding failed: ${e.message}")
        }
    }

    // Hides a logo/image inside another image
    // Note: watermark should be small or this takes forever
    fun encodeImageWatermark(sourceBitmap: Bitmap, watermarkBitmap: Bitmap): WatermarkResult {
        try {
            val watermarkWidth = watermarkBitmap.width
            val watermarkHeight = watermarkBitmap.height

            // Calculate required bits
            // marker(32) + width(32) + height(32) + pixels(width*height*24 bits for RGB)
            val requiredBits = 32 + 32 + 32 + (watermarkWidth * watermarkHeight * 24)
            val availableBits = sourceBitmap.width * sourceBitmap.height

            if (requiredBits > availableBits) {
                return WatermarkResult.Error(
                    "Watermark image too large. Available: ${availableBits / 8} bytes, Required: ${requiredBits / 8} bytes"
                )
            }

            // Create mutable copy
            val watermarkedBitmap = sourceBitmap.copy(Bitmap.Config.ARGB_8888, true)

            var bitIndex = 0

            // Write watermark type marker
            bitIndex = writeBitsToImage(watermarkedBitmap, IMAGE_WATERMARK_MARKER, bitIndex, 32)

            // Write watermark dimensions
            bitIndex = writeBitsToImage(watermarkedBitmap, watermarkWidth, bitIndex, 32)
            bitIndex = writeBitsToImage(watermarkedBitmap, watermarkHeight, bitIndex, 32)

            // Write pixel data (RGB, 8 bits each)
            for (y in 0 until watermarkHeight) {
                for (x in 0 until watermarkWidth) {
                    val pixel = watermarkBitmap.getPixel(x, y)
                    val r = Color.red(pixel)
                    val g = Color.green(pixel)
                    val b = Color.blue(pixel)

                    bitIndex = writeBitsToImage(watermarkedBitmap, r, bitIndex, 8)
                    bitIndex = writeBitsToImage(watermarkedBitmap, g, bitIndex, 8)
                    bitIndex = writeBitsToImage(watermarkedBitmap, b, bitIndex, 8)
                }
            }

            return WatermarkResult.Success(watermarkedBitmap)

        } catch (e: Exception) {
            return WatermarkResult.Error("Image encoding failed: ${e.message}")
        }
    }

    // Extracts the hidden logo from an image
    fun decodeImageWatermark(watermarkedBitmap: Bitmap): WatermarkResult {
        try {
            var bitIndex = 0

            // Read watermark type marker
            val marker = readBitsFromImage(watermarkedBitmap, bitIndex, 32)
            bitIndex += 32

            if (marker != IMAGE_WATERMARK_MARKER) {
                return WatermarkResult.Error("No image watermark found in this image")
            }

            // Read watermark dimensions
            val watermarkWidth = readBitsFromImage(watermarkedBitmap, bitIndex, 32)
            bitIndex += 32
            val watermarkHeight = readBitsFromImage(watermarkedBitmap, bitIndex, 32)
            bitIndex += 32

            if (watermarkWidth <= 0 || watermarkHeight <= 0 ||
                watermarkWidth > 2000 || watermarkHeight > 2000) {
                return WatermarkResult.Error("Invalid watermark dimensions: ${watermarkWidth}x${watermarkHeight}")
            }

            // Create bitmap for watermark
            val decodedBitmap = Bitmap.createBitmap(watermarkWidth, watermarkHeight, Bitmap.Config.ARGB_8888)

            // Read pixel data
            for (y in 0 until watermarkHeight) {
                for (x in 0 until watermarkWidth) {
                    val r = readBitsFromImage(watermarkedBitmap, bitIndex, 8)
                    bitIndex += 8
                    val g = readBitsFromImage(watermarkedBitmap, bitIndex, 8)
                    bitIndex += 8
                    val b = readBitsFromImage(watermarkedBitmap, bitIndex, 8)
                    bitIndex += 8

                    val pixel = Color.rgb(r, g, b)
                    decodedBitmap.setPixel(x, y, pixel)
                }
            }

            return WatermarkResult.Success(decodedBitmap)

        } catch (e: Exception) {
            return WatermarkResult.Error("Image decoding failed: ${e.message}")
        }
    }

    // Writes data into the blue channel's least significant bits
    // Returns where we left off so we can continue writing more data
    private fun writeBitsToImage(
        bitmap: Bitmap,
        value: Int,
        startBitIndex: Int,
        numBits: Int
    ): Int {
        val width = bitmap.width
        val height = bitmap.height
        var bitIndex = startBitIndex

        for (i in numBits - 1 downTo 0) {
            val bit = (value shr i) and 1

            val pixelIndex = bitIndex
            val x = pixelIndex % width
            val y = pixelIndex / width

            if (y >= height) {
                throw IllegalStateException("Ran out of pixels to encode data")
            }

            val pixel = bitmap.getPixel(x, y)
            val r = Color.red(pixel)
            val g = Color.green(pixel)
            // Modify blue channel LSB
            val b = (Color.blue(pixel) and 0xFE) or bit
            val a = Color.alpha(pixel)

            bitmap.setPixel(x, y, Color.argb(a, r, g, b))
            bitIndex++
        }

        return bitIndex
    }

    // Reads hidden data from the blue channel's least significant bits
    private fun readBitsFromImage(
        bitmap: Bitmap,
        startBitIndex: Int,
        numBits: Int
    ): Int {
        val width = bitmap.width
        val height = bitmap.height
        var value = 0

        for (i in 0 until numBits) {
            val bitIndex = startBitIndex + i
            val x = bitIndex % width
            val y = bitIndex / width

            if (y >= height) {
                throw IllegalStateException("Attempted to read beyond image bounds")
            }

            val pixel = bitmap.getPixel(x, y)
            val b = Color.blue(pixel)
            val bit = b and 1

            value = (value shl 1) or bit
        }

        return value
    }

    // Quick check to see if image is big enough for the watermark
    fun checkCapacity(bitmap: Bitmap, requiredBytes: Int): Boolean {
        val availableBits = bitmap.width * bitmap.height
        val requiredBits = requiredBytes * 8 + 64 // need extra space for the header
        return availableBits >= requiredBits
    }

    // Figures out how many characters we can hide in this image
    // (Rough estimate, assumes ASCII-ish text)
    fun getMaxTextCapacity(bitmap: Bitmap): Int {
        val availableBits = bitmap.width * bitmap.height
        val usableBits = availableBits - 64 // minus the header
        return usableBits / 8
    }

    // Returns the biggest logo dimensions we can hide in this image
    fun getMaxImageWatermarkSize(bitmap: Bitmap): Pair<Int, Int> {
        val availableBits = bitmap.width * bitmap.height
        val usableBits = availableBits - 96 // minus header overhead
        val maxPixels = usableBits / 24 // each pixel needs 24 bits (RGB)

        // Just assume square for simplicity
        val maxDimension = kotlin.math.sqrt(maxPixels.toDouble()).toInt()
        return Pair(maxDimension, maxDimension)
    }
}

