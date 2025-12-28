package test1.example.finalapp.utils

import android.graphics.Bitmap

// Helper for adding invisible "Edited by AI" watermarks using LSB encoding
// Pretty straightforward - whenever we do AI stuff, we stamp it once
object AIWatermarkHelper {

    private const val AI_WATERMARK_MESSAGE = "Edited by AI"

    // Adds the AI watermark if it's not there already
    // Returns the watermarked version, or just the original if something goes wrong
    fun addAIWatermark(bitmap: Bitmap): Bitmap {
        // Don't double-stamp images that already have our mark
        if (hasAIWatermark(bitmap)) {
            android.util.Log.d("AIWatermark", "Image already has AI watermark, skipping")
            return bitmap
        }

        android.util.Log.d("AIWatermark", "Adding 'Edited by AI' watermark")

        // Try to embed the watermark
        return when (val result = LSBWatermarkUtil.encodeTextWatermark(bitmap, AI_WATERMARK_MESSAGE)) {
            is LSBWatermarkUtil.WatermarkResult.Success -> {
                android.util.Log.d("AIWatermark", "Watermark added successfully")
                result.bitmap
            }
            is LSBWatermarkUtil.WatermarkResult.Error -> {
                android.util.Log.e("AIWatermark", "Failed to embed watermark: ${result.message}")
                bitmap // just return the original if it fails
            }
            else -> bitmap
        }
    }

    // Quick check to see if this image has been AI-processed
    fun hasAIWatermark(bitmap: Bitmap): Boolean {
        val result = LSBWatermarkUtil.decodeTextWatermark(bitmap)

        return when (result) {
            is LSBWatermarkUtil.WatermarkResult.TextSuccess -> {
                val hasWatermark = result.text == AI_WATERMARK_MESSAGE
                android.util.Log.d("AIWatermark", "Watermark check - Found: '${result.text}', Match: $hasWatermark")
                hasWatermark
            }
            is LSBWatermarkUtil.WatermarkResult.Error -> {
                android.util.Log.d("AIWatermark", "No watermark found: ${result.message}")
                false
            }
            else -> false
        }
    }

    // Reads whatever watermark text is hidden in the image
    // Returns null if there's nothing there
    fun getWatermarkText(bitmap: Bitmap): String? {
        return when (val result = LSBWatermarkUtil.decodeTextWatermark(bitmap)) {
            is LSBWatermarkUtil.WatermarkResult.TextSuccess -> result.text
            else -> null
        }
    }
}

