package test1.example.finalapp.data.model

import android.graphics.Bitmap
import com.google.gson.annotations.SerializedName

// --- Data models for the AI retouch feature ---

// Current state of all adjustment sliders
data class AdjustState(
    val exposure: Float = 0f,
    val contrast: Float = 0f,
    val highlight: Float = 0f,
    val shadow: Float = 0f,
    val saturation: Float = 0f,
    val temperature: Float = 0f,
    val texture: Float = 0f,
    val brightness: Float = 0f,
    val sharpness: Float = 0f,
    val vibrance: Float = 0f,
    val hue: Float = 0f
)

// New simplified API response - just gives us the slider values directly
// No need to process images on the server, we apply adjustments locally
data class RetouchApiResponse(
    @SerializedName("exposure")
    val exposure: Double = 0.0,
    @SerializedName("brightness")
    val brightness: Double = 0.0,
    @SerializedName("contrast")
    val contrast: Double = 0.0,
    @SerializedName("highlights")
    val highlights: Double = 0.0,
    @SerializedName("shadows")
    val shadows: Double = 0.0,
    @SerializedName("texture")
    val texture: Double = 0.0,
    @SerializedName("sharpness")
    val sharpness: Double = 0.0,
    @SerializedName("temperature")
    val temperature: Double = 0.0,
    @SerializedName("saturation")
    val saturation: Double = 0.0,
    @SerializedName("vibrance")
    val vibrance: Double = 0.0,
    @SerializedName("hue")
    val hue: Double = 0.0
)

// Old API format - keeping this around in case we need it for backwards compatibility
data class RetouchApiResponseOld(
    @SerializedName("success")
    val success: Boolean,
    @SerializedName("image")
    val image: ImageData,
    @SerializedName("parameters")
    val parameters: Parameters,
    @SerializedName("raw_parameters")
    val rawParameters: RawParameters,
    @SerializedName("per_iteration_candidates")
    val perIterationCandidates: List<IterationData>? = null,
    @SerializedName("generation")
    val generation: GenerationData? = null,
    @SerializedName("metadata")
    val metadata: MetadataInfo? = null
)

data class ImageData(
    @SerializedName("format")
    val format: String,
    @SerializedName("data")
    val data: String, // Base64 encoded
    @SerializedName("size_bytes")
    val sizeBytes: Int
)

data class Parameters(
    @SerializedName("exposure")
    val exposure: String,
    @SerializedName("contrast")
    val contrast: String,
    @SerializedName("highlight")
    val highlight: String,
    @SerializedName("shadow")
    val shadow: String,
    @SerializedName("saturation")
    val saturation: String,
    @SerializedName("temperature")
    val temperature: String,
    @SerializedName("texture")
    val texture: String,
    @SerializedName("brightness")
    val brightness: String? = null,
    @SerializedName("sharpness")
    val sharpness: String? = null,
    @SerializedName("vibrance")
    val vibrance: String? = null,
    @SerializedName("hue")
    val hue: String? = null
)

// Raw parameter values from the server (-1.0 to 1.0 range, matching OpenCV)
// Note: Contrast isn't here cause it's not part of OpenCV's filter set
data class RawParameters(
    @SerializedName("temperature")
    val temperature: Double = 0.0,
    @SerializedName("saturation")
    val saturation: Double = 0.0,
    @SerializedName("exposure")
    val exposure: Double = 0.0,
    @SerializedName("highlight")
    val highlight: Double = 0.0,
    @SerializedName("shadow")
    val shadow: Double = 0.0,
    @SerializedName("brightness")
    val brightness: Double = 0.0,
    @SerializedName("vibrance")
    val vibrance: Double = 0.0,
    @SerializedName("hue")
    val hue: Double = 0.0,
    @SerializedName("sharpness")
    val sharpness: Double = 0.0,
    @SerializedName("texture")
    val texture: Double = 0.0
)

data class IterationData(
    @SerializedName("iteration")
    val iteration: Int,
    @SerializedName("candidates")
    val candidates: List<CandidateData>
)

data class CandidateData(
    @SerializedName("candidate_index")
    val candidateIndex: Int,
    @SerializedName("iteration")
    val iteration: Int,
    @SerializedName("score")
    val score: Double,
    @SerializedName("params_relative_original")
    val paramsRelativeOriginal: RawParameters,
    @SerializedName("raw_params")
    val rawParams: RawParameters,
    @SerializedName("code")
    val code: String?
)

data class GenerationData(
    @SerializedName("code")
    val code: String,
    @SerializedName("instruction")
    val instruction: String,
    @SerializedName("candidates_per_iteration")
    val candidatesPerIteration: Int,
    @SerializedName("max_iterations")
    val maxIterations: Int,
    @SerializedName("device")
    val device: String,
    @SerializedName("seed")
    val seed: Int?,
    @SerializedName("parameter_log")
    val parameterLog: String?,
    @SerializedName("candidate_log")
    val candidateLog: String?
)

data class MetadataInfo(
    @SerializedName("timestamp")
    val timestamp: String,
    @SerializedName("mode")
    val mode: String
)

// Wrapper for API call results - success, error, or loading
sealed class RetouchResult {
    data class Success(
        val bitmap: Bitmap,
        val imagePath: String, // where we saved the image
        val parameters: RetouchApiResponse // the slider values from the API
    ) : RetouchResult()

    data class Error(val message: String) : RetouchResult()
    object Loading : RetouchResult()
}

