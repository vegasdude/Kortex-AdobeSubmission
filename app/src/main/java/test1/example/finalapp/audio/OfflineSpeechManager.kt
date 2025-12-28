package test1.example.finalapp.audio

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import org.json.JSONObject
import java.io.File
import java.io.IOException

class OfflineSpeechManager(
    private val context: Context,
    private val listener: Listener
) {

    interface Listener {
        fun onPartialResult(text: String)
        fun onFinalResult(text: String)
        fun onError(error: String)
        fun onReadyForSpeech()
    }

    private var model: Model? = null
    private var speechService: SpeechService? = null
    private var recognizer: Recognizer? = null
    private val scope = CoroutineScope(Dispatchers.Main + Job())
    private var isCurrentlyListening = false
    private var autoStopJob: Job? = null
    private var latestRecognizedText = ""

    companion object {
        private const val TAG = "OfflineSpeechManager"
        private const val MODEL_NAME = "vosk-model-small-en-us-0.15"
        private const val SAMPLE_RATE = 16000.0f
        private const val AUTO_STOP_DELAY_MS = 5000L // 5 seconds
    }

    fun initialize(onComplete: (Boolean) -> Unit) {
        scope.launch {
            try {
                val modelDir = withContext(Dispatchers.IO) {
                    setupModel()
                }

                if (modelDir != null && modelDir.exists()) {
                    model = Model(modelDir.absolutePath)
                    Log.d(TAG, "Model loaded successfully")
                    onComplete(true)
                } else {
                    Log.e(TAG, "Model directory not found")
                    listener.onError("Speech model not available. Please download the model.")
                    onComplete(false)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to initialize model", e)
                listener.onError("Failed to initialize speech recognition: ${e.message}")
                onComplete(false)
            }
        }
    }

    private fun setupModel(): File? {
        val modelDir = File(context.filesDir, MODEL_NAME)

        // Check if model already exists
        if (modelDir.exists() && modelDir.isDirectory) {
            val files = modelDir.listFiles()
            if (files != null && files.isNotEmpty()) {
                Log.d(TAG, "Model already exists")
                return modelDir
            }
        }

        // Try to extract from assets
        try {
            val assetManager = context.assets
            val assetFiles = assetManager.list(MODEL_NAME)

            if (assetFiles != null && assetFiles.isNotEmpty()) {
                Log.d(TAG, "Extracting model from assets...")
                modelDir.mkdirs()
                copyAssetFolder(assetManager, MODEL_NAME, modelDir)
                return modelDir
            } else {
                Log.w(TAG, "Model not found in assets")
                return null
            }
        } catch (e: IOException) {
            Log.e(TAG, "Error extracting model from assets", e)
            return null
        }
    }

    private fun copyAssetFolder(
        assetManager: android.content.res.AssetManager,
        assetPath: String,
        destinationDir: File
    ) {
        try {
            val files = assetManager.list(assetPath) ?: return

            if (files.isEmpty()) {
                // It's a file
                copyAssetFile(assetManager, assetPath, destinationDir)
            } else {
                // It's a folder
                destinationDir.mkdirs()
                for (filename in files) {
                    val newAssetPath = "$assetPath/$filename"
                    val newDestination = File(destinationDir, filename)
                    copyAssetFolder(assetManager, newAssetPath, newDestination)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error copying asset folder: $assetPath", e)
        }
    }

    private fun copyAssetFile(
        assetManager: android.content.res.AssetManager,
        assetPath: String,
        destination: File
    ) {
        try {
            assetManager.open(assetPath).use { input ->
                destination.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error copying asset file: $assetPath", e)
        }
    }

    fun startListening() {
        try {
            val currentModel = model
            if (currentModel == null) {
                listener.onError("Model not initialized. Please wait for initialization.")
                return
            }

            // Clean up any existing instances first
            if (isCurrentlyListening) {
                stopListening()
            }

            // Reset latest text
            latestRecognizedText = ""

            // Create fresh recognizer and service
            Log.d(TAG, "Creating new recognizer and starting listening")
            isCurrentlyListening = true
            recognizer = Recognizer(currentModel, SAMPLE_RATE)

            speechService = SpeechService(recognizer, SAMPLE_RATE)

            speechService?.startListening(object : RecognitionListener {
                override fun onPartialResult(hypothesis: String?) {
                    if (!isCurrentlyListening) {
                        Log.d(TAG, "onPartialResult called but not listening - ignoring")
                        return
                    }
                    hypothesis?.let {
                        val text = extractTextFromJson(it)
                        if (text.isNotEmpty()) {
                            latestRecognizedText = text // Store the latest text
                            listener.onPartialResult(text)
                        }
                    }
                }

                override fun onResult(hypothesis: String?) {
                    if (!isCurrentlyListening) {
                        Log.d(TAG, "onResult called but not listening - ignoring")
                        return
                    }
                    hypothesis?.let {
                        val text = extractTextFromJson(it)
                        if (text.isNotEmpty()) {
                            latestRecognizedText = text // Store the latest text
                            listener.onFinalResult(text)
                        }
                    }
                }

                override fun onFinalResult(hypothesis: String?) {
                    if (!isCurrentlyListening) {
                        Log.d(TAG, "onFinalResult called but not listening - ignoring")
                        return
                    }
                    hypothesis?.let {
                        val text = extractTextFromJson(it)
                        if (text.isNotEmpty()) {
                            latestRecognizedText = text // Store the latest text
                            listener.onFinalResult(text)
                        }
                    }
                }

                override fun onError(exception: Exception?) {
                    if (!isCurrentlyListening) {
                        Log.d(TAG, "onError called but not listening - ignoring")
                        return
                    }
                    listener.onError(exception?.message ?: "Unknown error occurred")
                }

                override fun onTimeout() {
                    if (!isCurrentlyListening) {
                        Log.d(TAG, "onTimeout called but not listening - ignoring")
                        return
                    }
                    listener.onError("Speech recognition timeout")
                }
            })

            listener.onReadyForSpeech()
            Log.d(TAG, "Started listening - flag set to true")

            // Start 5-second auto-stop timer
            startAutoStopTimer()

        } catch (e: Exception) {
            isCurrentlyListening = false
            Log.e(TAG, "Error starting speech recognition", e)
            listener.onError("Failed to start listening: ${e.message}")
        }
    }

    private fun startAutoStopTimer() {
        // Cancel any existing timer
        autoStopJob?.cancel()

        // Start new 5-second timer
        autoStopJob = scope.launch {
            delay(AUTO_STOP_DELAY_MS)
            if (isCurrentlyListening) {
                Log.d(TAG, "Auto-stop timer triggered after 5 seconds")
                // Stop listening and send final result
                stopListeningAndFinalize()
            }
        }
    }

    private fun stopListeningAndFinalize() {
        if (!isCurrentlyListening) return

        Log.d(TAG, "Finalizing speech recognition with text: $latestRecognizedText")

        // Stop the service first
        stopListening()

        // Send the final result if we have any text
        if (latestRecognizedText.isNotEmpty()) {
            listener.onFinalResult(latestRecognizedText)
        }
    }

    fun stopListening() {
        Log.d(TAG, "Stop listening called - setting flag to false")
        isCurrentlyListening = false

        // Cancel the auto-stop timer
        autoStopJob?.cancel()
        autoStopJob = null

        // Stop and destroy speech service immediately
        try {
            speechService?.stop()
            speechService?.cancel()
            speechService?.shutdown()
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping speech service", e)
        }

        // Clear references immediately
        speechService = null
        recognizer = null

        Log.d(TAG, "Stopped listening - all services cleared")
    }

    fun shutdown() {
        stopListening()
        // Set to null, will be garbage collected
        // Avoid calling close() to prevent PointerType classpath issues
        model = null
        Log.d(TAG, "Shutdown complete")
    }

    private fun extractTextFromJson(json: String): String {
        return try {
            val jsonObject = JSONObject(json)
            jsonObject.optString("text", "").trim()
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing JSON: $json", e)
            ""
        }
    }
}

