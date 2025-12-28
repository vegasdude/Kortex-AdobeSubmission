package test1.example.finalapp.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import test1.example.finalapp.data.api.RetrofitClient
import test1.example.finalapp.data.model.RawParameters
import test1.example.finalapp.data.model.RetouchResult
import test1.example.finalapp.utils.RetouchUtils

// Handles all the API calls for the AI retouch feature
class RetouchRepository(private val context: Context) {

    private val apiService = RetrofitClient.apiService

    // Sends both source image and reference image to get matching adjustments
    suspend fun uploadWithReference(
        sourceUri: Uri,
        referenceUri: Uri
    ): RetouchResult = withContext(Dispatchers.IO) {
        try {
            android.util.Log.d("RetouchRepository", "Starting reference upload")
            android.util.Log.d("RetouchRepository", "Source URI: $sourceUri")
            android.util.Log.d("RetouchRepository", "Reference URI: $referenceUri")

            // Convert URIs to MultipartBody.Part with correct parameter names
            val sourcePart = RetouchUtils.uriToMultipartBody(context, sourceUri, "source_image")
            val referencePart = RetouchUtils.uriToMultipartBody(context, referenceUri, "reference_image")

            if (sourcePart == null || referencePart == null) {
                android.util.Log.e("RetouchRepository", "Failed to create multipart: source=${sourcePart != null}, ref=${referencePart != null}")
                return@withContext RetouchResult.Error("Failed to prepare images for upload")
            }

            android.util.Log.d("RetouchRepository", "Multipart bodies created successfully")

            // Hit the API with both images
            val response = apiService.retouchWithReference(sourcePart, referencePart)

            android.util.Log.d("RetouchRepository", "API Response Code: ${response.code()}")
            android.util.Log.d("RetouchRepository", "API Response Message: ${response.message()}")

            if (response.isSuccessful && response.body() != null) {
                val apiResponse = response.body()!!
                android.util.Log.d("RetouchRepository", "=== NEW API RESPONSE ===")
                android.util.Log.d("RetouchRepository", "Parameters:")
                android.util.Log.d("RetouchRepository", "  exposure: ${apiResponse.exposure}")
                android.util.Log.d("RetouchRepository", "  brightness: ${apiResponse.brightness}")
                android.util.Log.d("RetouchRepository", "  contrast: ${apiResponse.contrast}")
                android.util.Log.d("RetouchRepository", "  highlights: ${apiResponse.highlights}")
                android.util.Log.d("RetouchRepository", "  shadows: ${apiResponse.shadows}")
                android.util.Log.d("RetouchRepository", "  texture: ${apiResponse.texture}")
                android.util.Log.d("RetouchRepository", "  sharpness: ${apiResponse.sharpness}")
                android.util.Log.d("RetouchRepository", "  temperature: ${apiResponse.temperature}")
                android.util.Log.d("RetouchRepository", "  saturation: ${apiResponse.saturation}")
                android.util.Log.d("RetouchRepository", "  vibrance: ${apiResponse.vibrance}")
                android.util.Log.d("RetouchRepository", "  hue: ${apiResponse.hue}")
                android.util.Log.d("RetouchRepository", "========================")

                // Load original image as bitmap
                val bitmap = RetouchUtils.uriToBitmap(context, sourceUri)

                if (bitmap != null) {
                    // Save bitmap to cache
                    val filePath = RetouchUtils.saveBitmapToCache(context, bitmap)

                    if (filePath != null) {
                        RetouchResult.Success(
                            bitmap = bitmap,
                            imagePath = filePath,
                            parameters = apiResponse
                        )
                    } else {
                        RetouchResult.Error("Failed to save image")
                    }
                } else {
                    RetouchResult.Error("Failed to load source image")
                }
            } else {
                // Grab the error details for debugging
                val errorBody = response.errorBody()?.string() ?: "No error body"
                android.util.Log.e("RetouchRepository", "API Error Body: $errorBody")
                RetouchResult.Error("API call failed: ${response.code()} - $errorBody")
            }
        } catch (e: java.net.SocketTimeoutException) {
            android.util.Log.e("RetouchRepository", "Request timed out", e)
            e.printStackTrace()
            RetouchResult.Error("Request timed out. The server is taking too long to process. Please try again.")
        } catch (e: Exception) {
            android.util.Log.e("RetouchRepository", "Exception in uploadWithReference", e)
            e.printStackTrace()
            RetouchResult.Error("Error: ${e.message ?: "Unknown error"}")
        }
    }

    // Sends image with text instructions for AI to process

    suspend fun uploadWithInstruction(
        sourceUri: Uri,
        instruction: String
    ): RetouchResult = withContext(Dispatchers.IO) {
        try {
            android.util.Log.d("RetouchRepository", "Starting instruction upload")
            android.util.Log.d("RetouchRepository", "Source URI: $sourceUri")
            android.util.Log.d("RetouchRepository", "Instruction: $instruction")

            // Convert URI to MultipartBody.Part with correct parameter name
            val sourcePart = RetouchUtils.uriToMultipartBody(context, sourceUri, "source_image")

            if (sourcePart == null) {
                android.util.Log.e("RetouchRepository", "Failed to create multipart body for source")
                return@withContext RetouchResult.Error("Failed to prepare image for upload")
            }

            // Create prompt as text part
            val promptPart = RetouchUtils.createTextPart("prompt", instruction)

            android.util.Log.d("RetouchRepository", "Multipart bodies created successfully")

            // Make API call with both source_image and prompt as form data
            val response = apiService.retouchWithInstruction(sourcePart, promptPart)

            android.util.Log.d("RetouchRepository", "API Response Code: ${response.code()}")
            android.util.Log.d("RetouchRepository", "API Response Message: ${response.message()}")

            if (response.isSuccessful && response.body() != null) {
                val apiResponse = response.body()!!
                android.util.Log.d("RetouchRepository", "=== NEW API RESPONSE ===")
                android.util.Log.d("RetouchRepository", "Parameters:")
                android.util.Log.d("RetouchRepository", "  exposure: ${apiResponse.exposure}")
                android.util.Log.d("RetouchRepository", "  brightness: ${apiResponse.brightness}")
                android.util.Log.d("RetouchRepository", "  contrast: ${apiResponse.contrast}")
                android.util.Log.d("RetouchRepository", "  highlights: ${apiResponse.highlights}")
                android.util.Log.d("RetouchRepository", "  shadows: ${apiResponse.shadows}")
                android.util.Log.d("RetouchRepository", "  texture: ${apiResponse.texture}")
                android.util.Log.d("RetouchRepository", "  sharpness: ${apiResponse.sharpness}")
                android.util.Log.d("RetouchRepository", "  temperature: ${apiResponse.temperature}")
                android.util.Log.d("RetouchRepository", "  saturation: ${apiResponse.saturation}")
                android.util.Log.d("RetouchRepository", "  vibrance: ${apiResponse.vibrance}")
                android.util.Log.d("RetouchRepository", "  hue: ${apiResponse.hue}")
                android.util.Log.d("RetouchRepository", "========================")

                // Load original image as bitmap
                val bitmap = RetouchUtils.uriToBitmap(context, sourceUri)

                if (bitmap != null) {
                    // Save bitmap to cache
                    val filePath = RetouchUtils.saveBitmapToCache(context, bitmap)

                    if (filePath != null) {
                        RetouchResult.Success(
                            bitmap = bitmap,
                            imagePath = filePath,
                            parameters = apiResponse
                        )
                    } else {
                        RetouchResult.Error("Failed to save image")
                    }
                } else {
                    RetouchResult.Error("Failed to load source image")
                }
            } else {
                // Get error body for debugging
                val errorBody = response.errorBody()?.string() ?: "No error body"
                android.util.Log.e("RetouchRepository", "API Error Body: $errorBody")
                RetouchResult.Error("API call failed: ${response.code()} - $errorBody")
            }
        } catch (e: java.net.SocketTimeoutException) {
            android.util.Log.e("RetouchRepository", "Request timed out", e)
            e.printStackTrace()
            RetouchResult.Error("Request timed out. The server is taking too long to process. Please try again.")
        } catch (e: Exception) {
            android.util.Log.e("RetouchRepository", "Exception in uploadWithInstruction", e)
            e.printStackTrace()
            RetouchResult.Error("Error: ${e.message ?: "Unknown error"}")
        }
    }
}

