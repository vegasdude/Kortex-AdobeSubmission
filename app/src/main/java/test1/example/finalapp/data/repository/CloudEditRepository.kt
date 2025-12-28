package test1.example.finalapp.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import test1.example.finalapp.data.api.CloudEditNetwork
import test1.example.finalapp.utils.AIWatermarkHelper
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

class CloudEditRepository(private val context: Context) {

    private val apiService = CloudEditNetwork.apiService

    suspend fun performSmartFill(
        originalBitmap: Bitmap,
        maskBitmap: Bitmap,
        prompt: String,
        vibeStrength: Float = 0f,
        isBackgroundReplacement: Boolean = false
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        try {
            // Dilate mask by 10 pixels for better edge blending
            val dilatedMask = test1.example.finalapp.utils.ImageUtils.dilateMask(maskBitmap, 10)

            val imagePart = bitmapToMultipart(originalBitmap, "image")
            val maskPart = bitmapToMultipart(dilatedMask, "mask")

            val promptBody = prompt.toRequestBody("text/plain".toMediaTypeOrNull())
            // Use provided vibeStrength value
            val strengthVal = vibeStrength.toString()
            val strengthBody = strengthVal.toRequestBody("text/plain".toMediaTypeOrNull())

            val response = apiService.smartFill(imagePart, maskPart, promptBody, strengthBody)

            if (response.isSuccessful && response.body() != null) {
                val bytes = response.body()!!.bytes()
                val resultBitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)

                // Add "Edited by AI" watermark
                val watermarkedBitmap = AIWatermarkHelper.addAIWatermark(resultBitmap)

                Result.success(watermarkedBitmap)
            } else {
                Result.failure(Exception("API Error: ${response.code()} ${response.message()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun performHarmonization(
        compositeBitmap: Bitmap,
        maskBitmap: Bitmap
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        try {
            // Dilate mask by 10 pixels for better edge blending
            val dilatedMask = test1.example.finalapp.utils.ImageUtils.dilateMask(maskBitmap, 10)

            val imagePart = bitmapToMultipart(compositeBitmap, "image")
            val maskPart = bitmapToMultipart(dilatedMask, "mask")

            val response = apiService.harmonize(imagePart, maskPart)

            if (response.isSuccessful && response.body() != null) {
                val bytes = response.body()!!.bytes()
                val resultBitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)

                // Add "Edited by AI" watermark
                val watermarkedBitmap = AIWatermarkHelper.addAIWatermark(resultBitmap)

                Result.success(watermarkedBitmap)
            } else {
                Result.failure(Exception("API Error: ${response.code()} ${response.message()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun bitmapToMultipart(bitmap: Bitmap, paramName: String): MultipartBody.Part {
        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        val byteArray = stream.toByteArray()
        val requestBody = byteArray.toRequestBody("image/png".toMediaTypeOrNull())
        return MultipartBody.Part.createFormData(paramName, "file.png", requestBody)
    }

    // Helper to save result to cache and get Uri (useful for ViewModel)
    fun saveBitmapToCache(bitmap: Bitmap): String {
        val file = File(context.cacheDir, "cloud_edit_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        return file.absolutePath
    }
}