package test1.example.finalapp.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

// Helper functions for Retouch API stuff - uploading images, encoding/decoding, etc.
object RetouchUtils {

    // Converts a Uri to MultipartBody.Part so we can upload it to the API
    fun uriToMultipartBody(context: Context, uri: Uri, partName: String): MultipartBody.Part? {
        return try {
            android.util.Log.d("RetouchUtils", "Converting URI to multipart: $uri, partName: $partName")

            // Load and decode the image from Uri
            val inputStream = context.contentResolver.openInputStream(uri) ?: return null
            val bitmap = BitmapFactory.decodeStream(inputStream)
            inputStream.close()

            if (bitmap == null) {
                android.util.Log.e("RetouchUtils", "Failed to decode bitmap from URI")
                return null
            }

            android.util.Log.d("RetouchUtils", "Original bitmap size: ${bitmap.width}x${bitmap.height}")

            // Resize if it's too big (max 2048px on longest side)
            val maxSize = 2048
            val scale = if (bitmap.width > maxSize || bitmap.height > maxSize) {
                maxSize.toFloat() / Math.max(bitmap.width, bitmap.height)
            } else {
                1f
            }

            val scaledBitmap = if (scale < 1f) {
                val newWidth = (bitmap.width * scale).toInt()
                val newHeight = (bitmap.height * scale).toInt()
                android.util.Log.d("RetouchUtils", "Scaling to: ${newWidth}x${newHeight}")
                Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
            } else {
                bitmap
            }

            // Save to temp file with JPEG compression
            val tempFile = File(context.cacheDir, "upload_${partName}_${System.currentTimeMillis()}.jpg")
            FileOutputStream(tempFile).use { outputStream ->
                scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 90, outputStream)
            }

            android.util.Log.d("RetouchUtils", "Temp file created: ${tempFile.absolutePath}, size: ${tempFile.length()} bytes")

            // Clean up bitmap memory
            if (scaledBitmap != bitmap) {
                scaledBitmap.recycle()
            }
            bitmap.recycle()

            // Build the multipart body with proper MIME type
            val requestBody = tempFile.asRequestBody("image/jpeg".toMediaTypeOrNull())
            val part = MultipartBody.Part.createFormData(partName, tempFile.name, requestBody)

            android.util.Log.d("RetouchUtils", "Multipart body created successfully for $partName")
            part
        } catch (e: Exception) {
            android.util.Log.e("RetouchUtils", "Error creating multipart body", e)
            e.printStackTrace()
            null
        }
    }
    
    // Creates a text multipart part for sending prompts to the AI
    fun createTextPart(partName: String, text: String): MultipartBody.Part {
        return MultipartBody.Part.createFormData(partName, text)
    }

    // Decodes a base64 string back into a Bitmap
    fun decodeBase64ToBitmap(base64String: String): Bitmap? {
        return try {
            val decodedBytes = Base64.decode(base64String, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.size)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    // Saves a bitmap to cache and returns the file path
    fun saveBitmapToCache(context: Context, bitmap: Bitmap, filename: String? = null): String? {
        return try {
            val fileName = filename ?: "retouched_${System.currentTimeMillis()}.jpg"
            val file = File(context.cacheDir, fileName)

            FileOutputStream(file).use { outputStream ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 95, outputStream)
            }

            file.absolutePath
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    // Converts a bitmap to Uri by saving it to cache first
    fun bitmapToUri(context: Context, bitmap: Bitmap): Uri? {
        val filePath = saveBitmapToCache(context, bitmap)
        return filePath?.let { Uri.fromFile(File(it)) }
    }

    // Encodes a bitmap to base64 string
    fun encodeBitmapToBase64(bitmap: Bitmap): String {
        val byteArrayOutputStream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 95, byteArrayOutputStream)
        val byteArray = byteArrayOutputStream.toByteArray()
        return Base64.encodeToString(byteArray, Base64.DEFAULT)
    }

    // Converts URI to Bitmap and fixes EXIF orientation issues
    // (Samsung and other devices store rotation in EXIF metadata)
    fun uriToBitmap(context: Context, uri: Uri): Bitmap? {
        return try {
            val inputStream = context.contentResolver.openInputStream(uri)
            val bitmap = BitmapFactory.decodeStream(inputStream)
            inputStream?.close()

            // Fix orientation if needed
            if (bitmap != null) {
                correctBitmapOrientation(context, uri, bitmap)
            } else {
                null
            }
        } catch (e: Exception) {
            android.util.Log.e("RetouchUtils", "Error converting URI to bitmap", e)
            e.printStackTrace()
            null
        }
    }

    // Fixes bitmap rotation based on EXIF data
    // Solves the sideways photo problem on Samsung and other devices
    private fun correctBitmapOrientation(context: Context, uri: Uri, bitmap: Bitmap): Bitmap {
        return try {
            val inputStream = context.contentResolver.openInputStream(uri)
            val exif = inputStream?.use {
                androidx.exifinterface.media.ExifInterface(it)
            }

            val orientation = exif?.getAttributeInt(
                androidx.exifinterface.media.ExifInterface.TAG_ORIENTATION,
                androidx.exifinterface.media.ExifInterface.ORIENTATION_NORMAL
            ) ?: androidx.exifinterface.media.ExifInterface.ORIENTATION_NORMAL

            val matrix = android.graphics.Matrix()
            when (orientation) {
                androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_90 -> {
                    matrix.postRotate(90f)
                    android.util.Log.d("RetouchUtils", "EXIF: Rotating image 90 degrees")
                }
                androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_180 -> {
                    matrix.postRotate(180f)
                    android.util.Log.d("RetouchUtils", "EXIF: Rotating image 180 degrees")
                }
                androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_270 -> {
                    matrix.postRotate(270f)
                    android.util.Log.d("RetouchUtils", "EXIF: Rotating image 270 degrees")
                }
                androidx.exifinterface.media.ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> {
                    matrix.postScale(-1f, 1f)
                    android.util.Log.d("RetouchUtils", "EXIF: Flipping image horizontally")
                }
                androidx.exifinterface.media.ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                    matrix.postScale(1f, -1f)
                    android.util.Log.d("RetouchUtils", "EXIF: Flipping image vertically")
                }
                androidx.exifinterface.media.ExifInterface.ORIENTATION_TRANSPOSE -> {
                    matrix.postRotate(90f)
                    matrix.postScale(-1f, 1f)
                    android.util.Log.d("RetouchUtils", "EXIF: Transpose")
                }
                androidx.exifinterface.media.ExifInterface.ORIENTATION_TRANSVERSE -> {
                    matrix.postRotate(270f)
                    matrix.postScale(-1f, 1f)
                    android.util.Log.d("RetouchUtils", "EXIF: Transverse")
                }
                else -> {
                    android.util.Log.d("RetouchUtils", "EXIF: No rotation needed (orientation=$orientation)")
                    return bitmap
                }
            }

            val rotatedBitmap = Bitmap.createBitmap(
                bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true
            )

            // Clean up old bitmap if we made a new one
            if (rotatedBitmap != bitmap) {
                bitmap.recycle()
            }

            rotatedBitmap
        } catch (e: Exception) {
            android.util.Log.e("RetouchUtils", "Error correcting orientation: ${e.message}", e)
            e.printStackTrace()
            bitmap // Just return original if something goes wrong
        }
    }
}

