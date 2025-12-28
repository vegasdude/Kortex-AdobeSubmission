package test1.example.finalapp.component.adjust

/**
 * Data class representing image adjustment parameters
 * @property brightness Controls overall image brightness (-1.0 to +1.0, default: 0.0)
 * @property exposure Controls exposure level (-2.0 to +2.0, default: 0.0)
 * @property contrast Controls contrast level (0.0 to 2.0, default: 1.0)
 * @property highlights Adjusts highlight areas (-1.0 to +1.0, default: 0.0)
 * @property shadows Adjusts shadow areas (-1.0 to +1.0, default: 0.0)
 * @property texture Controls texture/clarity (0.0 to 2.0, default: 0.0)
 * @property temperature Color temperature adjustment (-1.0 to +1.0, default: 0.0, maps to Kelvin internally)
 * @property saturation Controls color saturation (0.0 to 2.0, default: 1.0)
 * @property vibrance Adjusts vibrance for subtle color boost (-1.0 to +1.0, default: 0.0)
 * @property hue Hue rotation in degrees (-180 to +180, default: 0.0)
 * @property sharpness Sharpening amount (0.0 to 4.0, default: 0.0)
 * @property toneCurve RGB tone curve data for fine color control
 */
data class AdjustParams(
    val brightness: Float = 0f,
    val exposure: Float = 0f,
    val contrast: Float = 1f,
    val highlights: Float = 0f,
    val shadows: Float = 0f,
    val texture: Float = 0f,
    val temperature: Float = 0f,
    val saturation: Float = 1f,
    val vibrance: Float = 0f,
    val hue: Float = 0f,
    val sharpness: Float = 0f,
    val toneCurve: ToneCurveData = ToneCurveData()
) {
    companion object {
        /**
         * Returns default parameters with all adjustments at neutral values
         */
        fun default() = AdjustParams()

        /**
         * Converts temperature value (-1 to +1) to Kelvin scale
         * -1.0 = ~3000K (warm/orange), 0.0 = 5000K (neutral), +1.0 = ~7000K (cool/blue)
         */
        fun temperatureToKelvin(temperature: Float): Float {
            return 5000f + (temperature * 2000f)
        }

        /**
         * Clamps all parameters to their valid ranges
         */
        fun AdjustParams.clamp() = copy(
            brightness = brightness.coerceIn(-1f, 1f),
            exposure = exposure.coerceIn(-2f, 2f),
            contrast = contrast.coerceIn(0f, 2f),
            highlights = highlights.coerceIn(-1f, 1f),
            shadows = shadows.coerceIn(-1f, 1f),
            texture = texture.coerceIn(0f, 2f),
            temperature = temperature.coerceIn(-1f, 1f),
            saturation = saturation.coerceIn(0f, 2f),
            vibrance = vibrance.coerceIn(-1f, 1f),
            hue = hue.coerceIn(-180f, 180f),
            sharpness = sharpness.coerceIn(0f, 4f)
        )
    }

    /**
     * Check if any parameters differ from defaults
     */
    fun hasAdjustments(): Boolean {
        return brightness != 0f ||
                exposure != 0f ||
                contrast != 1f ||
                highlights != 0f ||
                shadows != 0f ||
                texture != 0f ||
                temperature != 0f ||
                saturation != 1f ||
                vibrance != 0f ||
                hue != 0f ||
                sharpness != 0f ||
                toneCurve.hasCustomCurve()
    }

    /**
     * Returns a formatted string representation of non-default values
     */
    fun toReadableString(): String {
        val adjustments = mutableListOf<String>()
        if (brightness != 0f) adjustments.add("Brightness: ${String.format("%.2f", brightness)}")
        if (exposure != 0f) adjustments.add("Exposure: ${String.format("%.2f", exposure)}")
        if (contrast != 1f) adjustments.add("Contrast: ${String.format("%.2f", contrast)}")
        if (highlights != 0f) adjustments.add("Highlights: ${String.format("%.2f", highlights)}")
        if (shadows != 0f) adjustments.add("Shadows: ${String.format("%.2f", shadows)}")
        if (texture != 0f) adjustments.add("Texture: ${String.format("%.2f", texture)}")
        if (temperature != 0f) adjustments.add("Temperature: ${String.format("%.2f", temperature)}")
        if (saturation != 1f) adjustments.add("Saturation: ${String.format("%.2f", saturation)}")
        if (vibrance != 0f) adjustments.add("Vibrance: ${String.format("%.2f", vibrance)}")
        if (hue != 0f) adjustments.add("Hue: ${String.format("%.1f", hue)}°")
        if (sharpness != 0f) adjustments.add("Sharpness: ${String.format("%.2f", sharpness)}")

        return if (adjustments.isEmpty()) "No adjustments" else adjustments.joinToString(", ")
    }
}

