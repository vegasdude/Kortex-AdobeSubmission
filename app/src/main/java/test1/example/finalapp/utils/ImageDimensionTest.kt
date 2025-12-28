package test1.example.finalapp.utils

import android.graphics.Bitmap
import android.graphics.Color

// Test utility to check that ZimExecutor handles any image size
// Generates test images of various dimensions to verify dynamic handling
object ImageDimensionTest {

    // Creates a bunch of test bitmaps with different dimensions
    fun createTestBitmaps(): List<Pair<String, Bitmap>> {
        return listOf(
            "Square 512x512" to createColoredBitmap(512, 512, Color.BLUE),
            "Square 1024x1024" to createColoredBitmap(1024, 1024, Color.RED),
            "Portrait 600x800" to createColoredBitmap(600, 800, Color.GREEN),
            "Landscape 800x600" to createColoredBitmap(800, 600, Color.YELLOW),
            "Small 256x256" to createColoredBitmap(256, 256, Color.MAGENTA),
            "Large 2048x1536" to createColoredBitmap(2048, 1536, Color.CYAN),
            "Ultra-wide 1920x1080" to createColoredBitmap(1920, 1080, Color.WHITE)
        )
    }

    private fun createColoredBitmap(width: Int, height: Int, color: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(color)

        // Add checkerboard pattern so segmentation has something interesting to work with
        for (y in 0 until height step 50) {
            for (x in 0 until width step 50) {
                if ((x / 50 + y / 50) % 2 == 0) {
                    // Checkerboard pattern with slightly darker squares
                    val darkerColor = Color.argb(
                        Color.alpha(color),
                        (Color.red(color) * 0.8).toInt(),
                        (Color.green(color) * 0.8).toInt(),
                        (Color.blue(color) * 0.8).toInt()
                    )

                    val endX = minOf(x + 25, width)
                    val endY = minOf(y + 25, height)

                    for (py in y until endY) {
                        for (px in x until endX) {
                            bitmap.setPixel(px, py, darkerColor)
                        }
                    }
                }
            }
        }

        return bitmap
    }

    // Test that coordinate transformation works for different image sizes
    fun testCoordinateTransformation(originalWidth: Int, originalHeight: Int, clickX: Float, clickY: Float): Pair<Float, Float> {
        val modelInputSize = 1024
        val scaleX = modelInputSize.toFloat() / originalWidth.toFloat()
        val scaleY = modelInputSize.toFloat() / originalHeight.toFloat()

        val transformedX = clickX * scaleX
        val transformedY = clickY * scaleY

        return Pair(transformedX, transformedY)
    }

    // Print out coordinate transformation test results
    fun printCoordinateTests() {
        val testCases = listOf(
            Triple(512, 512, Pair(256f, 256f)), // Center of 512x512
            Triple(1024, 1024, Pair(512f, 512f)), // Center of 1024x1024 (should be no transformation)
            Triple(2048, 1536, Pair(1024f, 768f)), // Center of 2048x1536
            Triple(800, 600, Pair(400f, 300f)), // Center of 800x600
            Triple(256, 256, Pair(128f, 128f)) // Center of 256x256
        )

        println("=== Coordinate Transformation Tests ===")
        testCases.forEach { (width, height, click) ->
            val (transformedX, transformedY) = testCoordinateTransformation(width, height, click.first, click.second)
            println("Original: ${width}x${height}, Click: (${click.first}, ${click.second}) -> Model: (${transformedX}, ${transformedY})")
        }
    }
}
