package test1.example.finalapp.component.adjust

import android.content.Context
import android.graphics.Bitmap
import jp.co.cyberagent.android.gpuimage.GPUImage
import jp.co.cyberagent.android.gpuimage.filter.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// GPU-accelerated adjustment engine using GPUImage
// Two modes: fast preview for real-time sliders, and full quality for export
// Chains a bunch of GPU filters together for professional results without killing the CPU
class AdjustEngine(private val context: Context) {

    private var gpuImage: GPUImage = GPUImage(context)
    private var lastParams: AdjustParams? = null
    private var cachedFilterGroup: GPUImageFilterGroup? = null

    // Fast preview mode for real-time slider updates
    // Downsamples huge images to keep things snappy
    suspend fun applyPreview(bitmap: Bitmap, params: AdjustParams): Bitmap = withContext(Dispatchers.Default) {
        // Shrink it down if it's massive (helps performance)
        val previewBitmap = if (bitmap.width > 1920 || bitmap.height > 1920) {
            val scale = 1920f / maxOf(bitmap.width, bitmap.height)
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).toInt(),
                (bitmap.height * scale).toInt(),
                true
            )
        } else {
            bitmap
        }

        applyFilters(previewBitmap, params)
    }

    // Full quality export mode - no downsampling, processes at original resolution
    suspend fun applyExport(bitmap: Bitmap, params: AdjustParams): Bitmap = withContext(Dispatchers.Default) {
        applyFilters(bitmap, params)
    }

    // The meat of the operation - chains all the GPU filters together
    private fun applyFilters(bitmap: Bitmap, params: AdjustParams): Bitmap {
        // Nothing to do? Just return a copy
        if (!params.hasAdjustments()) {
            return bitmap.copy(bitmap.config ?: Bitmap.Config.ARGB_8888, true)
        }

        // Build the filter chain
        val filters = mutableListOf<GPUImageFilter>()

        // 1. Exposure first (works better this way)
        if (params.exposure != 0f) {
            filters.add(GPUImageExposureFilter(params.exposure))
        }

        // 2. Temperature (white balance adjustment)
        if (params.temperature != 0f) {
            val kelvin = AdjustParams.temperatureToKelvin(params.temperature)
            // Convert to tint value - 5000K is neutral
            val tint = (kelvin - 5000f) / 2000f
            filters.add(GPUImageWhiteBalanceFilter(kelvin, tint * 0.1f))
        }

        // 3. Brightness
        if (params.brightness != 0f) {
            filters.add(GPUImageBrightnessFilter(params.brightness))
        }

        // 4. Contrast
        if (params.contrast != 1f) {
            filters.add(GPUImageContrastFilter(params.contrast))
        }

        // 5. Highlights and Shadows
        if (params.highlights != 0f || params.shadows != 0f) {
            filters.add(GPUImageHighlightShadowFilter(
                params.shadows, // shadows: -1 to 1
                params.highlights // highlights: -1 to 1
            ))
        }

        // 6. Saturation (0 to 2, where 1 = no change)
        // Both params and GPUImage use the same range, nice and easy
        if (params.saturation != 1f) {
            filters.add(GPUImageSaturationFilter(params.saturation.coerceIn(0f, 2f)))
        }

        // 7. Vibrance (smart saturation that targets muted colors)
        // Our range is -1 to 1, GPUImage wants 0 to 2, so just add 1
        if (params.vibrance != 0f) {
            val gpuVibrance = (1f + params.vibrance).coerceIn(0f, 2f) // -1→0, 0→1, 1→2
            filters.add(GPUImageVibranceFilter(gpuVibrance))
        }

        // 8. Hue shift (-180 to +180 degrees)
        // Both use degrees directly, so no conversion needed
        if (params.hue != 0f) {
            filters.add(GPUImageHueFilter(params.hue))
        }

        // 9. Texture / Clarity (brings out fine details)
        if (params.texture > 0f) {
            // Use selective sharpening to enhance texture
            val sharpenAmount = params.texture
            filters.add(GPUImageSharpenFilter(sharpenAmount))
            // Bump contrast a tiny bit to enhance the texture effect
            val textureContrast = 1f + (params.texture * 0.1f)
            filters.add(GPUImageContrastFilter(textureContrast.coerceIn(0.5f, 2f)))
        }

        // 10. Sharpness (makes edges crisp)
        if (params.sharpness > 0f) {
            filters.add(GPUImageSharpenFilter(params.sharpness.coerceIn(0f, 4f)))
        }

        // 11. Tone Curve (apply last for best color results)
        if (params.toneCurve.hasCustomCurve()) {
            filters.add(createToneCurveFilter(params.toneCurve))
        }

        // Group all filters and apply them
        val filterGroup = if (filters.isNotEmpty()) {
            GPUImageFilterGroup(filters)
        } else {
            null
        }

        return if (filterGroup != null) {
            gpuImage.setFilter(filterGroup)
            gpuImage.getBitmapWithFilterApplied(bitmap)
        } else {
            bitmap.copy(bitmap.config ?: Bitmap.Config.ARGB_8888, true)
        }
    }

    // Converts our tone curve data into GPUImage's format
    private fun createToneCurveFilter(toneCurve: ToneCurveData): GPUImageToneCurveFilter {
        val filter = GPUImageToneCurveFilter()

        // Convert curve points to the format GPUImage expects (0-1 range)
        if (toneCurve.masterCurve != ToneCurveData.defaultCurve()) {
            val points = toneCurve.masterCurve.map { android.graphics.PointF(it.x / 255f, it.y / 255f) }.toTypedArray()
            filter.setRgbCompositeControlPoints(points)
        }

        if (toneCurve.redCurve != ToneCurveData.defaultCurve()) {
            val points = toneCurve.redCurve.map { android.graphics.PointF(it.x / 255f, it.y / 255f) }.toTypedArray()
            filter.setRedControlPoints(points)
        }

        if (toneCurve.greenCurve != ToneCurveData.defaultCurve()) {
            val points = toneCurve.greenCurve.map { android.graphics.PointF(it.x / 255f, it.y / 255f) }.toTypedArray()
            filter.setGreenControlPoints(points)
        }

        if (toneCurve.blueCurve != ToneCurveData.defaultCurve()) {
            val points = toneCurve.blueCurve.map { android.graphics.PointF(it.x / 255f, it.y / 255f) }.toTypedArray()
            filter.setBlueControlPoints(points)
        }

        return filter
    }

    // Quick check to see if we actually need to reprocess
    fun hasParamsChanged(params: AdjustParams): Boolean {
        return lastParams != params
    }

    // Apply just one adjustment at a time (for incremental tweaking)
    suspend fun applySingleAdjustment(
        bitmap: Bitmap,
        adjustment: SingleAdjustment
    ): Bitmap = withContext(Dispatchers.Default) {
        val filter = when (adjustment) {
            is SingleAdjustment.Brightness -> GPUImageBrightnessFilter(adjustment.value)
            is SingleAdjustment.Exposure -> GPUImageExposureFilter(adjustment.value)
            is SingleAdjustment.Contrast -> GPUImageContrastFilter(adjustment.value)
            is SingleAdjustment.Saturation -> GPUImageSaturationFilter(adjustment.value)
            is SingleAdjustment.Sharpen -> GPUImageSharpenFilter(adjustment.value)
        }

        gpuImage.setFilter(filter)
        gpuImage.getBitmapWithFilterApplied(bitmap)
    }

    // Clean up GPU resources when we're done
    fun release() {
        gpuImage.deleteImage()
        cachedFilterGroup = null
        lastParams = null
    }
}

// Single adjustment types for when you just want to tweak one thing
sealed class SingleAdjustment {
    data class Brightness(val value: Float) : SingleAdjustment()
    data class Exposure(val value: Float) : SingleAdjustment()
    data class Contrast(val value: Float) : SingleAdjustment()
    data class Saturation(val value: Float) : SingleAdjustment()
    data class Sharpen(val value: Float) : SingleAdjustment()
}

// Vibrance filter - GPUImage doesn't have one built-in, so we just use saturation
private class GPUImageVibranceFilter(vibrance: Float) : GPUImageSaturationFilter(vibrance)
