package test1.example.finalapp.View.components

import android.graphics.Paint
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import java.util.UUID

// Represents a text sticker on the canvas with all its properties
data class TextSticker(
    val id: String = UUID.randomUUID().toString(),
    val text: String = "Text",
    val x: Float = 0f,
    val y: Float = 0f,
    val scale: Float = 1f,
    val rotation: Float = 0f,
    val color: Int = Color.White.toArgb(),
    val fontSize: Float = 48f,
    val fontName: String? = null,
    val align: Paint.Align = Paint.Align.CENTER,
    val isSelected: Boolean = false
) {
    // Gets the bounding box for hit detection
    fun getBoundingBox(textWidth: Float, textHeight: Float): BoundingBox {
        val scaledWidth = textWidth * scale
        val scaledHeight = textHeight * scale
        return BoundingBox(
            left = x - scaledWidth / 2f,
            top = y - scaledHeight / 2f,
            right = x + scaledWidth / 2f,
            bottom = y + scaledHeight / 2f,
            centerX = x,
            centerY = y
        )
    }

    // Checks if a tap is inside the sticker

    fun containsPoint(pointX: Float, pointY: Float, textWidth: Float, textHeight: Float): Boolean {
        val box = getBoundingBox(textWidth, textHeight)

        // Rotate the point backwards to check in the sticker's local space
        val angleRad = -Math.toRadians(rotation.toDouble())
        val cos = Math.cos(angleRad).toFloat()
        val sin = Math.sin(angleRad).toFloat()

        val dx = pointX - x
        val dy = pointY - y

        val localX = dx * cos - dy * sin + x
        val localY = dx * sin + dy * cos + y

        return localX >= box.left && localX <= box.right &&
               localY >= box.top && localY <= box.bottom
    }
}


data class BoundingBox(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val centerX: Float,
    val centerY: Float
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
}

