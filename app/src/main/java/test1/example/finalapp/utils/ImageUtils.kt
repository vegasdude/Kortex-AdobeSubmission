package test1.example.finalapp.utils

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import test1.example.finalapp.ImageFormat
import java.io.File
import java.io.FileOutputStream
import java.nio.FloatBuffer

object ImageUtils {

    fun saveImageToGallery(
        context: Context,
        bitmap: Bitmap,
        format: ImageFormat,
        displayName: String = "PhotoEditor_${System.currentTimeMillis()}"
    ): Boolean {
        return try {
            val mimeType = when (format) {
                ImageFormat.JPG -> "image/jpeg"
                ImageFormat.PNG -> "image/png"
                ImageFormat.WEBP -> "image/webp"
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val contentValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, "$displayName.${format.extension}")
                    put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/PhotoEditor")
                }

                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)

                uri?.let { imageUri ->
                    resolver.openOutputStream(imageUri)?.use { outputStream ->
                        // PNG needs 100% quality so we don't mess up the LSB watermarks
                        val quality = if (format == ImageFormat.PNG) 100 else 95
                        bitmap.compress(format.compressFormat, quality, outputStream)
                    }
                }
                true
            } else {
                val picturesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
                val photoEditorDir = File(picturesDir, "PhotoEditor")
                if (!photoEditorDir.exists()) {
                    photoEditorDir.mkdirs()
                }

                val imageFile = File(photoEditorDir, "$displayName.${format.extension}")
                FileOutputStream(imageFile).use { outputStream ->
                    // PNG at 100% quality to keep the hidden watermark data intact
                    val quality = if (format == ImageFormat.PNG) 100 else 95
                    bitmap.compress(format.compressFormat, quality, outputStream)
                }

                // Let the gallery know about our new image
                MediaStore.Images.Media.insertImage(
                    context.contentResolver,
                    imageFile.absolutePath,
                    displayName,
                    "Edited with PhotoEditor"
                )
                true
            }
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun uriToBitmap(context: Context, uri: Uri): Bitmap? {
        return try {
            val inputStream = context.contentResolver.openInputStream(uri)
            val bitmap = android.graphics.BitmapFactory.decodeStream(inputStream)
            inputStream?.close()

            // Handle EXIF orientation for Samsung and other devices
            if (bitmap != null) {
                correctBitmapOrientation(context, uri, bitmap)
            } else {
                null
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * Corrects bitmap orientation based on EXIF data
     * This fixes the issue with Samsung and other devices that store rotation in EXIF metadata
     */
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
                    android.util.Log.d("ImageUtils", "EXIF: Rotating image 90 degrees")
                }
                androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_180 -> {
                    matrix.postRotate(180f)
                    android.util.Log.d("ImageUtils", "EXIF: Rotating image 180 degrees")
                }
                androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_270 -> {
                    matrix.postRotate(270f)
                    android.util.Log.d("ImageUtils", "EXIF: Rotating image 270 degrees")
                }
                androidx.exifinterface.media.ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> {
                    matrix.postScale(-1f, 1f)
                    android.util.Log.d("ImageUtils", "EXIF: Flipping image horizontally")
                }
                androidx.exifinterface.media.ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                    matrix.postScale(1f, -1f)
                    android.util.Log.d("ImageUtils", "EXIF: Flipping image vertically")
                }
                androidx.exifinterface.media.ExifInterface.ORIENTATION_TRANSPOSE -> {
                    matrix.postRotate(90f)
                    matrix.postScale(-1f, 1f)
                    android.util.Log.d("ImageUtils", "EXIF: Transpose")
                }
                androidx.exifinterface.media.ExifInterface.ORIENTATION_TRANSVERSE -> {
                    matrix.postRotate(270f)
                    matrix.postScale(-1f, 1f)
                    android.util.Log.d("ImageUtils", "EXIF: Transverse")
                }
                else -> {
                    android.util.Log.d("ImageUtils", "EXIF: No rotation needed (orientation=$orientation)")
                    return bitmap
                }
            }

            val rotatedBitmap = Bitmap.createBitmap(
                bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true
            )

            // Recycle old bitmap if it's different from the new one
            if (rotatedBitmap != bitmap) {
                bitmap.recycle()
            }

            rotatedBitmap
        } catch (e: Exception) {
            android.util.Log.e("ImageUtils", "Error correcting orientation: ${e.message}", e)
            e.printStackTrace()
            bitmap // Return original bitmap if orientation correction fails
        }
    }

    fun bitmapToFloatBuffer(bitmap: Bitmap): FloatBuffer {
        val modelSize = 1024
        val resized = if (bitmap.width != modelSize || bitmap.height != modelSize) {
            Bitmap.createScaledBitmap(bitmap, modelSize, modelSize, true)
        } else {
            bitmap
        }

        val width = resized.width
        val height = resized.height
        val floatBuffer = FloatBuffer.allocate(3 * width * height)

        val pixels = IntArray(width * height)
        resized.getPixels(pixels, 0, width, 0, 0, width, height)

        for (c in 0 until 3) {
            for (y in 0 until height) {
                for (x in 0 until width) {
                    val pixel = pixels[y * width + x]
                    val value = when (c) {
                        0 -> Color.red(pixel) / 255.0f
                        1 -> Color.green(pixel) / 255.0f
                        2 -> Color.blue(pixel) / 255.0f
                        else -> 0.0f
                    }
                    floatBuffer.put(value)
                }
            }
        }

        floatBuffer.rewind()
        return floatBuffer
    }

    fun bitmapToFloatBuffer(bitmap: Bitmap, targetWidth: Int, targetHeight: Int): FloatBuffer {
        val resized = if (bitmap.width != targetWidth || bitmap.height != targetHeight) {
            Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
        } else {
            bitmap
        }

        val width = resized.width
        val height = resized.height
        val floatBuffer = FloatBuffer.allocate(3 * width * height)

        val pixels = IntArray(width * height)
        resized.getPixels(pixels, 0, width, 0, 0, width, height)

        for (c in 0 until 3) {
            for (y in 0 until height) {
                for (x in 0 until width) {
                    val pixel = pixels[y * width + x]
                    val value = when (c) {
                        0 -> Color.red(pixel) / 255.0f
                        1 -> Color.green(pixel) / 255.0f
                        2 -> Color.blue(pixel) / 255.0f
                        else -> 0.0f
                    }
                    floatBuffer.put(value)
                }
            }
        }

        floatBuffer.rewind()
        return floatBuffer
    }

    fun maskToBitmap(maskArray: FloatArray, width: Int, height: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)

        for (y in 0 until height) {
            for (x in 0 until width) {
                val value = maskArray[y * width + x]
                // Threshold at 0: positive values are foreground
                val color = if (value > 0.0f) {
                    Color.WHITE // Foreground
                } else {
                    Color.TRANSPARENT // Background
                }
                bitmap.setPixel(x, y, color)
            }
        }

        return bitmap
    }

    fun applyRotationAndFlips(
        bitmap: Bitmap,
        rotationDegrees: Float,
        flipHorizontal: Boolean,
        flipVertical: Boolean
    ): Bitmap {
        val matrix = android.graphics.Matrix()

        if (rotationDegrees != 0f) {
            matrix.postRotate(rotationDegrees, bitmap.width / 2f, bitmap.height / 2f)
        }

        // Apply flips
        if (flipHorizontal || flipVertical) {
            val scaleX = if (flipHorizontal) -1f else 1f
            val scaleY = if (flipVertical) -1f else 1f
            matrix.postScale(scaleX, scaleY, bitmap.width / 2f, bitmap.height / 2f)
        }

        return try {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        } catch (e: Exception) {
            e.printStackTrace()
            bitmap
        }
    }

    fun addWatermark(
        bitmap: Bitmap,
        text: String,
        opacity: Float,
        fontSize: Float,
        fontFamily: String
    ): Bitmap {
        return try {
            val result = bitmap.copy(Bitmap.Config.ARGB_8888, true)
            val canvas = android.graphics.Canvas(result)

            val paint = android.graphics.Paint().apply {
                color = Color.WHITE
                alpha = (opacity * 255).toInt()
                textSize = fontSize * (bitmap.width / 500f)
                isAntiAlias = true

                typeface = when (fontFamily) {
                    "Serif" -> android.graphics.Typeface.SERIF
                    "Monospace" -> android.graphics.Typeface.MONOSPACE
                    "Cursive" -> android.graphics.Typeface.create("cursive", android.graphics.Typeface.NORMAL)
                    "Fantasy" -> android.graphics.Typeface.create("fantasy", android.graphics.Typeface.NORMAL)
                    else -> android.graphics.Typeface.DEFAULT
                }

                setShadowLayer(4f, 2f, 2f, Color.BLACK)
            }

            val textBounds = android.graphics.Rect()
            paint.getTextBounds(text, 0, text.length, textBounds)

            val padding = 20f * (bitmap.width / 500f)
            val x = bitmap.width - textBounds.width() - padding
            val y = bitmap.height - padding

            canvas.drawText(text, x, y, paint)

            result
        } catch (e: Exception) {
            e.printStackTrace()
            bitmap
        }
    }

    fun applyMaskToBitmap(original: Bitmap, mask: Bitmap): Bitmap {
        val width = original.width
        val height = original.height

        val scaledMask = if (mask.width != width || mask.height != height) {
            Bitmap.createScaledBitmap(mask, width, height, true)
        } else {
            mask
        }

        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(result)

        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)

        canvas.drawBitmap(original, 0f, 0f, paint)

        val pixels = IntArray(width * height)
        val maskPixels = IntArray(width * height)

        original.getPixels(pixels, 0, width, 0, 0, width, height)
        scaledMask.getPixels(maskPixels, 0, width, 0, 0, width, height)

        for (i in pixels.indices) {
            // Check red channel of mask (assuming grayscale/bw mask)
            // If mask is black (0), set pixel alpha to 0
            if ((maskPixels[i] and 0xFF) < 128) {
                pixels[i] = 0 // Transparent
            }
        }

        result.setPixels(pixels, 0, width, 0, 0, width, height)
        return result
    }

    fun compositeBitmaps(background: Bitmap, foreground: Bitmap): Bitmap {
        // Resize background to match foreground size (or vice versa, depending on use case)
        // Here we fit the background to the foreground's dimensions
        val scaledBackground = Bitmap.createScaledBitmap(background, foreground.width, foreground.height, true)

        val result = Bitmap.createBitmap(foreground.width, foreground.height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(result)

        canvas.drawBitmap(scaledBackground, 0f, 0f, null)
        canvas.drawBitmap(foreground, 0f, 0f, null)

        return result
    }

    /**
     * Apply mask to create transparent background (for background removal).
     * White pixels in mask = keep, Black pixels in mask = make transparent.
     */
    fun applyMask(image: Bitmap, mask: Bitmap): Bitmap {
        val width = image.width
        val height = image.height

        // Resize mask to match image if needed
        val scaledMask = if (mask.width != width || mask.height != height) {
            Bitmap.createScaledBitmap(mask, width, height, true)
        } else {
            mask
        }

        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(result)

        // 1. Draw the image first
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        canvas.drawBitmap(image, 0f, 0f, paint)

        // 2. Iterate pixels to apply alpha based on mask brightness
        val pixels = IntArray(width * height)
        val maskPixels = IntArray(width * height)

        result.getPixels(pixels, 0, width, 0, 0, width, height)
        scaledMask.getPixels(maskPixels, 0, width, 0, 0, width, height)

        for (i in pixels.indices) {
            val maskVal = maskPixels[i] and 0xFF // Get brightness (grayscale is same on all channels)
            // If mask is dark (black), make pixel transparent
            if (maskVal < 128) {
                pixels[i] = 0 // Fully transparent
            } else {
                // Optional: Smooth edges by using mask value as alpha
                // pixels[i] = (pixels[i] and 0x00FFFFFF) or (maskVal shl 24)
                // For now, keep fully opaque if mask is bright
            }
        }

        result.setPixels(pixels, 0, width, 0, 0, width, height)
        return result
    }

    /**
     * Merge background and foreground (with transparency) bitmaps.
     * Background is scaled using center crop approach to fill the frame.
     */
    fun mergeBitmaps(background: Bitmap, foreground: Bitmap): Bitmap {
        // Resize background to fill foreground bounds (Center Crop approach)
        val scale = maxOf(
            foreground.width.toFloat() / background.width,
            foreground.height.toFloat() / background.height
        )
        val scaledWidth = (background.width * scale).toInt()
        val scaledHeight = (background.height * scale).toInt()

        val scaledBg = Bitmap.createScaledBitmap(background, scaledWidth, scaledHeight, true)

        // Center the background
        val x = (foreground.width - scaledWidth) / 2f
        val y = (foreground.height - scaledHeight) / 2f

        val result = Bitmap.createBitmap(foreground.width, foreground.height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(result)

        // Draw background first (centered)
        canvas.drawBitmap(scaledBg, x, y, null)

        // Draw foreground (with transparency) on top
        canvas.drawBitmap(foreground, 0f, 0f, null)

        return result
    }

    /**
     * Merge background and foreground with custom offset for positioning.
     * Allows dragging/positioning the subject on the background.
     */
    fun mergeBitmaps(background: Bitmap, foreground: Bitmap, offset: androidx.compose.ui.geometry.Offset): Bitmap {
        // Resize background to fill foreground bounds (Center Crop approach)
        val scale = maxOf(
            foreground.width.toFloat() / background.width,
            foreground.height.toFloat() / background.height
        )
        val scaledWidth = (background.width * scale).toInt()
        val scaledHeight = (background.height * scale).toInt()

        val scaledBg = Bitmap.createScaledBitmap(background, scaledWidth, scaledHeight, true)

        // Center the background
        val bgX = (foreground.width - scaledWidth) / 2f
        val bgY = (foreground.height - scaledHeight) / 2f

        val result = Bitmap.createBitmap(foreground.width, foreground.height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(result)

        // Draw background first (centered)
        canvas.drawBitmap(scaledBg, bgX, bgY, null)

        // Draw foreground (with transparency) at the specified offset
        canvas.drawBitmap(foreground, offset.x, offset.y, null)

        return result
    }

    /**
     * Merges background and foreground with Offset, Scale, and Rotation.
     * Uses Matrix for proper transformations around center point.
     */
    fun mergeBitmaps(
        background: Bitmap,
        foreground: Bitmap,
        offset: androidx.compose.ui.geometry.Offset,
        scale: Float,
        rotation: Float = 0f
    ): Bitmap {
        // Create canvas matching the FOREGROUND dimensions (original image size)
        val result = Bitmap.createBitmap(foreground.width, foreground.height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(result)

        // 1. Draw Background (Center Cropped to fill)
        val bgScale = maxOf(
            foreground.width.toFloat() / background.width,
            foreground.height.toFloat() / background.height
        )
        val bgW = (background.width * bgScale).toInt()
        val bgH = (background.height * bgScale).toInt()

        // Center the background
        val bgX = (foreground.width - bgW) / 2f
        val bgY = (foreground.height - bgH) / 2f

        val scaledBg = Bitmap.createScaledBitmap(background, bgW, bgH, true)
        canvas.drawBitmap(scaledBg, bgX, bgY, null)

        // 2. Draw Foreground with Scale, Rotation & Offset
        // Apply transformations around the center point for proper rotation
        val matrix = android.graphics.Matrix()

        // Calculate center point
        val centerX = foreground.width / 2f
        val centerY = foreground.height / 2f

        // Translate to origin (for rotation around center)
        matrix.postTranslate(-centerX, -centerY)

        // Apply scale
        matrix.postScale(scale, scale)

        // Apply rotation (in degrees)
        matrix.postRotate(rotation)

        // Translate back and apply offset
        matrix.postTranslate(centerX + offset.x, centerY + offset.y)

        canvas.drawBitmap(foreground, matrix, null)

        return result
    }

    /**
     * Creates a checkerboard bitmap to visualize transparency.
     * Useful for previewing transparent images.
     */
    fun createCheckerboardBitmap(width: Int, height: Int, tileSize: Int = 40): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        val paintGray = android.graphics.Paint().apply { color = 0xFFCCCCCC.toInt() }
        val paintWhite = android.graphics.Paint().apply { color = 0xFFFFFFFF.toInt() }

        for (y in 0 until height step tileSize) {
            for (x in 0 until width step tileSize) {
                val isWhite = ((x / tileSize) + (y / tileSize)) % 2 == 0
                val paint = if (isWhite) paintWhite else paintGray
                canvas.drawRect(
                    x.toFloat(), y.toFloat(),
                    (x + tileSize).toFloat(), (y + tileSize).toFloat(),
                    paint
                )
            }
        }
        return bitmap
    }

    /**
     * Apply adjustments selectively using a mask.
     * Blends the adjusted bitmap with the original bitmap based on the mask.
     * White areas in mask = use adjusted pixels, Black areas = use original pixels.
     *
     * @param originalBitmap The original unmodified image
     * @param adjustedBitmap The image with adjustments applied
     * @param mask The binary mask (white = apply adjustments, black = keep original)
     * @return Bitmap with adjustments applied only to masked regions
     */
    fun applySelectiveAdjustments(
        originalBitmap: Bitmap,
        adjustedBitmap: Bitmap,
        mask: Bitmap
    ): Bitmap {
        val width = originalBitmap.width
        val height = originalBitmap.height

        // Ensure all bitmaps are the same size
        val scaledAdjusted = if (adjustedBitmap.width != width || adjustedBitmap.height != height) {
            Bitmap.createScaledBitmap(adjustedBitmap, width, height, true)
        } else {
            adjustedBitmap
        }

        val scaledMask = if (mask.width != width || mask.height != height) {
            Bitmap.createScaledBitmap(mask, width, height, true)
        } else {
            mask
        }

        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)

        // Get pixel arrays
        val originalPixels = IntArray(width * height)
        val adjustedPixels = IntArray(width * height)
        val maskPixels = IntArray(width * height)

        originalBitmap.getPixels(originalPixels, 0, width, 0, 0, width, height)
        scaledAdjusted.getPixels(adjustedPixels, 0, width, 0, 0, width, height)
        scaledMask.getPixels(maskPixels, 0, width, 0, 0, width, height)

        val resultPixels = IntArray(width * height)

        // Blend pixels based on mask
        for (i in resultPixels.indices) {
            // Get mask brightness (assuming grayscale mask)
            val maskValue = (maskPixels[i] and 0xFF) / 255.0f

            if (maskValue > 0.5f) {
                // Mask is white/bright - use adjusted pixel
                resultPixels[i] = adjustedPixels[i]
            } else {
                // Mask is black/dark - use original pixel
                resultPixels[i] = originalPixels[i]
            }
        }

        result.setPixels(resultPixels, 0, width, 0, 0, width, height)
        return result
    }

    /**
     * Inverts a binary mask (White <-> Black).
     * Essential for switching between "Select Object" and "Select Background".
     */
    fun invertMask(src: Bitmap): Bitmap {
        val width = src.width
        val height = src.height
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        val paint = android.graphics.Paint()

        // Color matrix to invert RGB but keep Alpha
        val matrix = floatArrayOf(
            -1f, 0f, 0f, 0f, 255f, // Red
            0f, -1f, 0f, 0f, 255f, // Green
            0f, 0f, -1f, 0f, 255f, // Blue
            0f, 0f, 0f, 1f, 0f     // Alpha
        )
        paint.colorFilter = android.graphics.ColorMatrixColorFilter(matrix)
        canvas.drawBitmap(src, 0f, 0f, paint)
        return bitmap
    }

    /**
     * Dilates a binary mask by expanding white regions outward by the specified radius.
     * Used to expand mask boundaries for better edge blending in inpainting and harmonization.
     *
     * @param source The source mask bitmap (white = mask, black = background)
     * @param radius The dilation radius in pixels (default 10)
     * @return Dilated mask bitmap
     */
    fun dilateMask(source: Bitmap, radius: Int = 10): Bitmap {
        val width = source.width
        val height = source.height
        val pixels = IntArray(width * height)
        source.getPixels(pixels, 0, width, 0, 0, width, height)
        val tempPixels = IntArray(width * height)
        val finalPixels = IntArray(width * height)

        // Horizontal dilation pass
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

        // Vertical dilation pass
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

    /**
     * Helper function to check if a pixel is part of the mask (white region).
     */
    private fun isMaskPixel(color: Int): Boolean {
        return Color.red(color) > 128
    }

    /**
     * Crops a bitmap to only include the masked region (white areas in mask).
     * Creates a cutout of the object with transparent background.
     *
     * @param bitmap The source bitmap to crop
     * @param mask The mask bitmap (white = keep, black = remove)
     * @return Cropped bitmap with transparent background
     */
    fun cropBitmapWithMask(bitmap: Bitmap, mask: Bitmap): Bitmap {
        val width = bitmap.width
        val height = bitmap.height

        // Ensure mask is same size as bitmap
        val scaledMask = if (mask.width != width || mask.height != height) {
            Bitmap.createScaledBitmap(mask, width, height, true)
        } else {
            mask
        }

        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(width * height)
        val maskPixels = IntArray(width * height)

        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        scaledMask.getPixels(maskPixels, 0, width, 0, 0, width, height)

        // Apply mask: white areas keep pixel, black areas make transparent
        for (i in pixels.indices) {
            val maskValue = maskPixels[i] and 0xFF
            if (maskValue < 128) {
                pixels[i] = 0 // Transparent
            }
        }

        result.setPixels(pixels, 0, width, 0, 0, width, height)
        return result
    }

    /**
     * Overlays a bitmap on top of a background with transformations.
     * Returns both the composite image and a mask showing where the overlay is positioned.
     *
     * @param background The background bitmap
     * @param overlay The overlay bitmap to place on top
     * @param offset Translation offset from center
     * @param scale Scale factor for the overlay
     * @param rotation Rotation angle in degrees
     * @return Pair of (composite image, mask showing overlay position)
     */
    fun overlayBitmap(
        background: Bitmap,
        overlay: Bitmap,
        offset: androidx.compose.ui.geometry.Offset,
        scale: Float,
        rotation: Float
    ): Pair<Bitmap, Bitmap> {
        val width = background.width
        val height = background.height

        // Create composite and mask canvases
        val composite = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val cloudMask = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)

        val canvas = android.graphics.Canvas(composite)
        val maskCanvas = android.graphics.Canvas(cloudMask)

        // Draw background
        canvas.drawBitmap(background, 0f, 0f, null)

        // Fill mask with black initially
        maskCanvas.drawColor(Color.BLACK)

        // Setup transformation matrix for overlay
        val matrix = android.graphics.Matrix()

        val bgCenterX = width / 2f
        val bgCenterY = height / 2f
        val px = overlay.width / 2f
        val py = overlay.height / 2f

        // Apply transformations in correct order
        matrix.postTranslate(-px, -py) // Move overlay center to origin
        matrix.postScale(scale, scale) // Scale around origin
        matrix.postRotate(rotation) // Rotate around origin
        matrix.postTranslate(bgCenterX, bgCenterY) // Move to center of background (default position)
        matrix.postTranslate(offset.x, offset.y) // Apply user's translation offset from center

        // Draw overlay on composite
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        canvas.drawBitmap(overlay, matrix, paint)

        // Draw WHITE overlay on mask
        // We need a solid white version of the overlay for the mask
        val whitePaint = android.graphics.Paint()
        whitePaint.colorFilter = android.graphics.PorterDuffColorFilter(Color.WHITE, android.graphics.PorterDuff.Mode.SRC_IN)
        maskCanvas.drawBitmap(overlay, matrix, whitePaint)

        return Pair(composite, cloudMask)
    }
}
