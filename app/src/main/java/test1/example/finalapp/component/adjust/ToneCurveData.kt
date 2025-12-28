package test1.example.finalapp.component.adjust

import android.graphics.PointF
import kotlin.math.pow

// Holds all the tone curve data for color grading
// Has separate curves for Master and each RGB channel
// Each curve is just a list of control points that map input to output values
// Points gotta be sorted by X and always start at (0,0) and end at (255,255)
data class ToneCurveData(
    val masterCurve: List<PointF> = defaultCurve(),
    val redCurve: List<PointF> = defaultCurve(),
    val greenCurve: List<PointF> = defaultCurve(),
    val blueCurve: List<PointF> = defaultCurve()
) {
    companion object {
        // Default straight line - no adjustment
        fun defaultCurve(): List<PointF> = listOf(
            PointF(0f, 0f),
            PointF(255f, 255f)
        )

        // Creates default curves (all linear)
        fun default(): ToneCurveData = ToneCurveData()

        // Preset: Punchy S-curve for more contrast
        fun highContrastPreset(): ToneCurveData {
            val curve = listOf(
                PointF(0f, 0f),
                PointF(64f, 32f),
                PointF(128f, 128f),
                PointF(192f, 223f),
                PointF(255f, 255f)
            )
            return ToneCurveData(masterCurve = curve)
        }

        // Preset: Old film look with lifted blacks and faded highlights
        fun vintagePreset(): ToneCurveData {
            return ToneCurveData(
                masterCurve = listOf(
                    PointF(0f, 20f),
                    PointF(128f, 140f),
                    PointF(255f, 235f)
                ),
                redCurve = listOf(
                    PointF(0f, 0f),
                    PointF(128f, 150f),
                    PointF(255f, 255f)
                ),
                blueCurve = listOf(
                    PointF(0f, 30f),
                    PointF(128f, 110f),
                    PointF(255f, 240f)
                )
            )
        }

        // Preset: Cool/blue tones (reduce reds, boost blues)
        fun coolTonePreset(): ToneCurveData {
            return ToneCurveData(
                redCurve = listOf(
                    PointF(0f, 0f),
                    PointF(128f, 115f),
                    PointF(255f, 255f)
                ),
                blueCurve = listOf(
                    PointF(0f, 0f),
                    PointF(128f, 140f),
                    PointF(255f, 255f)
                )
            )
        }

        // Preset: Warm/orange tones (boost reds, reduce blues)
        fun warmTonePreset(): ToneCurveData {
            return ToneCurveData(
                redCurve = listOf(
                    PointF(0f, 0f),
                    PointF(128f, 140f),
                    PointF(255f, 255f)
                ),
                blueCurve = listOf(
                    PointF(0f, 0f),
                    PointF(128f, 115f),
                    PointF(255f, 255f)
                )
            )
        }

        // Preset: Dramatic high contrast look
        // Note: doesn't desaturate - if you want true B&W, drop saturation to 0
        fun dramaticContrastPreset(): ToneCurveData {
            return ToneCurveData(
                masterCurve = listOf(
                    PointF(0f, 0f),
                    PointF(64f, 50f),      // crush those shadows
                    PointF(128f, 128f),
                    PointF(192f, 205f),    // pop those highlights
                    PointF(255f, 255f)
                ),
                // keep RGB balanced
                redCurve = defaultCurve(),
                greenCurve = defaultCurve(),
                blueCurve = defaultCurve()
            )
        }

        // Old name still works for compatibility
        fun blackAndWhitePreset(): ToneCurveData = dramaticContrastPreset()

        // Preset: Faded/washed out film look
        fun fadePreset(): ToneCurveData {
            return ToneCurveData(
                masterCurve = listOf(
                    PointF(0f, 30f),     // lift those blacks
                    PointF(128f, 128f),
                    PointF(255f, 225f)   // crush those whites
                ),
                redCurve = listOf(
                    PointF(0f, 25f),
                    PointF(128f, 135f),
                    PointF(255f, 230f)
                ),
                blueCurve = listOf(
                    PointF(0f, 35f),
                    PointF(128f, 125f),
                    PointF(255f, 220f)
                )
            )
        }
    }

    // Check if any curve has been tweaked from default
    fun hasCustomCurve(): Boolean {
        return masterCurve != defaultCurve() ||
                redCurve != defaultCurve() ||
                greenCurve != defaultCurve() ||
                blueCurve != defaultCurve()
    }

    // Converts curve control points to a 256-entry lookup table
    // Uses smooth cubic interpolation between points
    fun toLookupTable(curve: List<PointF>): IntArray {
        val table = IntArray(256)
        val sortedCurve = curve.sortedBy { it.x }

        for (i in 0..255) {
            val input = i.toFloat()

            // Find which control points this input falls between
            var idx = 0
            while (idx < sortedCurve.size - 1 && sortedCurve[idx + 1].x < input) {
                idx++
            }

            val p0 = sortedCurve.getOrNull(idx - 1) ?: sortedCurve[0]
            val p1 = sortedCurve[idx]
            val p2 = sortedCurve.getOrNull(idx + 1) ?: sortedCurve.last()
            val p3 = sortedCurve.getOrNull(idx + 2) ?: sortedCurve.last()

            // Use Catmull-Rom for smooth interpolation
            val t = if (p2.x - p1.x != 0f) {
                (input - p1.x) / (p2.x - p1.x)
            } else {
                0f
            }

            val output = catmullRomInterpolate(p0.y, p1.y, p2.y, p3.y, t)
            table[i] = output.toInt().coerceIn(0, 255)
        }

        return table
    }

    // Catmull-Rom math for smooth curve interpolation
    private fun catmullRomInterpolate(p0: Float, p1: Float, p2: Float, p3: Float, t: Float): Float {
        val t2 = t * t
        val t3 = t2 * t

        return 0.5f * (
                (2f * p1) +
                        (-p0 + p2) * t +
                        (2f * p0 - 5f * p1 + 4f * p2 - p3) * t2 +
                        (-p0 + 3f * p1 - 3f * p2 + p3) * t3
                )
    }

    // Make sure all curves are properly set up
    fun isValid(): Boolean {
        return isCurveValid(masterCurve) &&
                isCurveValid(redCurve) &&
                isCurveValid(greenCurve) &&
                isCurveValid(blueCurve)
    }

    private fun isCurveValid(curve: List<PointF>): Boolean {
        if (curve.size < 2) return false
        if (curve.first().x != 0f || curve.first().y < 0f) return false
        if (curve.last().x != 255f || curve.last().y > 255f) return false

        // X values must always go up (can't go backwards)
        for (i in 1 until curve.size) {
            if (curve[i].x <= curve[i - 1].x) return false
            if (curve[i].y < 0f || curve[i].y > 255f) return false
        }

        return true
    }

    // Move a control point to a new position
    fun updatePoint(
        channel: CurveChannel,
        pointIndex: Int,
        newPoint: PointF
    ): ToneCurveData {
        val updatedPoints = when (channel) {
            CurveChannel.MASTER -> masterCurve.toMutableList()
            CurveChannel.RED -> redCurve.toMutableList()
            CurveChannel.GREEN -> greenCurve.toMutableList()
            CurveChannel.BLUE -> blueCurve.toMutableList()
        }

        if (pointIndex in updatedPoints.indices) {
            updatedPoints[pointIndex] = newPoint
        }

        val sorted = updatedPoints.sortedBy { it.x }

        return when (channel) {
            CurveChannel.MASTER -> copy(masterCurve = sorted)
            CurveChannel.RED -> copy(redCurve = sorted)
            CurveChannel.GREEN -> copy(greenCurve = sorted)
            CurveChannel.BLUE -> copy(blueCurve = sorted)
        }
    }

    // Add a new control point to the curve
    fun addPoint(channel: CurveChannel, point: PointF): ToneCurveData {
        // Can't add points at the very ends (those are fixed)
        if (point.x <= 0f || point.x >= 255f) return this

        val currentCurve = when (channel) {
            CurveChannel.MASTER -> masterCurve
            CurveChannel.RED -> redCurve
            CurveChannel.GREEN -> greenCurve
            CurveChannel.BLUE -> blueCurve
        }

        val updatedCurve = (currentCurve + point).sortedBy { it.x }

        return when (channel) {
            CurveChannel.MASTER -> copy(masterCurve = updatedCurve)
            CurveChannel.RED -> copy(redCurve = updatedCurve)
            CurveChannel.GREEN -> copy(greenCurve = updatedCurve)
            CurveChannel.BLUE -> copy(blueCurve = updatedCurve)
        }
    }

    // Delete a control point (but not the endpoints)
    fun removePoint(channel: CurveChannel, pointIndex: Int): ToneCurveData {
        val currentCurve = when (channel) {
            CurveChannel.MASTER -> masterCurve
            CurveChannel.RED -> redCurve
            CurveChannel.GREEN -> greenCurve
            CurveChannel.BLUE -> blueCurve
        }

        // Can't remove the first or last point (they're locked)
        if (pointIndex <= 0 || pointIndex >= currentCurve.size - 1) return this

        val updatedCurve = currentCurve.filterIndexed { index, _ -> index != pointIndex }

        return when (channel) {
            CurveChannel.MASTER -> copy(masterCurve = updatedCurve)
            CurveChannel.RED -> copy(redCurve = updatedCurve)
            CurveChannel.GREEN -> copy(greenCurve = updatedCurve)
            CurveChannel.BLUE -> copy(blueCurve = updatedCurve)
        }
    }
}

// Which curve channel we're editing
enum class CurveChannel {
    MASTER,
    RED,
    GREEN,
    BLUE
}

