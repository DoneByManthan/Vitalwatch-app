package com.vitalwatch.app.inference

/*
 * NOTE: OnnxInferenceEngine is temporarily commented out to keep the app lightweight
 * and independent of ML/DL ONNX models during the Login/Register/Auth phase.
 * Uncomment this file whenever you wish to re-enable on-device inference.
 */

/*
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.util.Log
import com.google.gson.Gson
import com.vitalwatch.app.domain.model.HRVFeatures
import com.vitalwatch.app.domain.model.InferenceResult
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.FileNotFoundException
import java.nio.FloatBuffer
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.collections.toLongArray

sealed class InferenceEngineState {
    object Loading : InferenceEngineState()
    object Ready : InferenceEngineState()
    data class Unavailable(val message: String) : InferenceEngineState()
}

@Singleton
class OnnxInferenceEngine @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    private val tag = "OnnxInferenceEngine"
    private val _state = MutableStateFlow<InferenceEngineState>(InferenceEngineState.Loading)
    val state: StateFlow<InferenceEngineState> = _state.asStateFlow()
    private var ortEnv: OrtEnvironment? = null
    private var ortSession: OrtSession? = null
    private var normParams: NormalizationParams? = null

    init {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                initEngine()
            } catch (e: Exception) {
                ortSession?.close()
                ortSession = null
                ortEnv?.close()
                ortEnv = null
                val message = if (e is FileNotFoundException) {
                    "Required inference asset is missing: ${e.message}"
                } else {
                    "Unable to initialize the glucose inference model: ${e.message ?: "unknown error"}"
                }
                _state.value = InferenceEngineState.Unavailable(message)
                Log.e(tag, "Failed to initialize ONNX engine", e)
            }
        }
    }

    private fun initEngine() {
        ortEnv = OrtEnvironment.getEnvironment()

        // Load model from assets
        val modelBytes = context.assets.open("glucose_model.onnx").readBytes()
        ortSession = ortEnv?.createSession(modelBytes, OrtSession.SessionOptions())

        // Load normalization params — deserialize the full NormalizationParams object.
        val paramsJson = context.assets.open("normalization_params.json")
            .bufferedReader().readText()
        val type = object : com.google.gson.reflect.TypeToken<NormalizationParams>() {}.type
        normParams = Gson().fromJson(paramsJson, type)

        _state.value = InferenceEngineState.Ready
        Log.d(tag, "ONNX inference engine initialized")
    }

    fun predict(features: HRVFeatures, signalQuality: Int): InferenceResult? {
        if (_state.value !is InferenceEngineState.Ready) {
            Log.w(tag, "Engine not initialized")
            return null
        }
        return try {
            val env = ortEnv ?: return null
            val session = ortSession ?: return null

            val rawFeatures = features.toFloatArray()
            val normalized = normParams?.normalize(rawFeatures) ?: rawFeatures

            // Determine input name and shape dynamically from session or config
            val inputName = normParams?.inputName ?: session.inputNames.first()
            val inputInfo = session.inputInfo[inputName]?.info as? ai.onnxruntime.TensorInfo
            val modelShape = inputInfo?.shape

            val shape = if (modelShape != null && modelShape.isNotEmpty()) {
                LongArray(modelShape.size) { i ->
                    val dim = modelShape[i]
                    if (dim <= 0) 1L else dim
                }
            } else {
                normParams?.inputShape?.toLongArray() ?: longArrayOf(1L, normalized.size.toLong())
            }

            val requiredElements = shape.fold(1L) { acc, d -> acc * d }.toInt()
            val bufferArray = FloatArray(requiredElements)
            val copySize = minOf(normalized.size, requiredElements)
            System.arraycopy(normalized, 0, bufferArray, 0, copySize)

            val floatBuffer = FloatBuffer.wrap(bufferArray)
            val tensor = OnnxTensor.createTensor(env, floatBuffer, shape)

            // Run inference
            val result = session.run(mapOf(inputName to tensor))

            // Extract outputs safely
            val glucoseMgdl = if (result.size() > 0) {
                when (val outputValue = result[0].value) {
                    is Array<*> -> extractFloatFromNestedArray(outputValue)
                    is FloatArray -> outputValue.firstOrNull() ?: 100f
                    is Float -> outputValue
                    is Double -> outputValue.toFloat()
                    is Number -> outputValue.toFloat()
                    else -> 100f
                }
            } else {
                100f
            }

            // Derive supplementary estimates from HRV
            val heartRateBpm = if (features.meanNn > 0) 60000f / features.meanNn else 75f
            val systolicMmhg = estimateSystolic(features)
            val diastolicMmhg = estimateDiastolic(features)

            val isReliable = signalQuality > 60
            val confidenceScore = calculateConfidence(normalized, signalQuality)

            tensor.close()
            result.close()

            InferenceResult(
                glucoseMgdl = glucoseMgdl.coerceIn(40f, 400f),
                systolicMmhg = systolicMmhg.coerceIn(70f, 200f),
                diastolicMmhg = diastolicMmhg.coerceIn(40f, 130f),
                heartRateBpm = heartRateBpm.coerceIn(30f, 220f),
                isReliable = isReliable,
                confidenceScore = confidenceScore,
                timestamp = System.currentTimeMillis()
            )
        } catch (e: Exception) {
            Log.e(tag, "Inference failed", e)
            null
        }
    }

    private fun extractFloatFromNestedArray(array: Array<*>): Float {
        val first = array.firstOrNull() ?: return 100f
        return when (first) {
            is FloatArray -> first.firstOrNull() ?: 100f
            is Array<*> -> extractFloatFromNestedArray(first)
            is Float -> first
            is Double -> first.toFloat()
            is Number -> first.toFloat()
            else -> 100f
        }
    }

    private fun estimateSystolic(f: HRVFeatures): Float {
        val base = 120f
        val stressComponent = (f.si - 100f) * 0.05f
        val hrvComponent = -(f.sdsd - 30f) * 0.1f
        return base + stressComponent + hrvComponent
    }

    private fun estimateDiastolic(f: HRVFeatures): Float {
        val base = 80f
        val stressComponent = (f.si - 100f) * 0.03f
        return base + stressComponent
    }

    private fun calculateConfidence(normalized: FloatArray, signalQuality: Int): Float {
        val featureVariance = normalized.asSequence().map { (it - 0.5f) * (it - 0.5f) }.average().toFloat()
        val qualityFactor = signalQuality / 100f
        val variance = (1f - (featureVariance * 2f)).coerceIn(0f, 1f)
        return ((qualityFactor * 0.6f) + (variance * 0.4f)).coerceIn(0f, 1f)
    }

    fun close() {
        ortSession?.close()
        ortEnv?.close()
        ortSession = null
        ortEnv = null
        _state.value = InferenceEngineState.Unavailable("Inference engine is closed.")
    }
}
*/
