package com.vitalwatch.app.inference

/*
 * NOTE: NormalizationParams is temporarily commented out to keep the app lightweight
 * and independent of ML/DL assets during the Login/Register/Auth phase.
 * Uncomment this file whenever you wish to re-enable on-device inference.
 */

/*
import com.google.gson.annotations.SerializedName

data class FeatureNorm(
    val min: Float = 0f,
    val max: Float = 1f,
)

data class GlucoseThresholds(
    @SerializedName("normal_max") val normalMax: Float = 100.0f,
    @SerializedName("warning_max") val warningMax: Float = 126.0f,
)

data class NormalizationParams(
    @SerializedName("input_shape") val inputShape: List<Long> = listOf(1L, 18L),
    @SerializedName("input_name") val inputName: String? = null,
    @SerializedName("output_name") val outputName: String? = null,
    @SerializedName("sample_rate_hz") val sampleRateHz: Int = 100,
    @SerializedName("window_samples") val windowSamples: Int = 100,
    @SerializedName("normalization") val normalizationType: String = "min_max",
    @SerializedName("glucose_thresholds") val glucoseThresholds: GlucoseThresholds = GlucoseThresholds(),
    @SerializedName("risk_classes") val riskClasses: List<String> = listOf("Normal", "Warning", "Alert"),
    @SerializedName("features") val features: Map<String, FeatureNorm> = emptyMap(),
) {
    fun normalize(featureValues: FloatArray): FloatArray {
        if (normalizationType == "per_window_zscore") {
            val mean = featureValues.average().toFloat()
            val variance = featureValues.fold(0f) { acc, v -> acc + (v - mean) * (v - mean) } / featureValues.size
            val std = kotlin.math.sqrt(variance.toDouble()).toFloat().coerceAtLeast(1e-6f)
            return FloatArray(featureValues.size) { i -> (featureValues[i] - mean) / std }
        }

        // Default min-max feature normalization
        val keys = listOf(
            "ppg_rate_sd", "sd1d", "sdrmssd", "mean_nn", "fuzzy_en",
            "sdsd", "cvnn", "tp", "cvi", "min_nn", "mad_nn", "mcvnn",
            "pi", "si", "max_nn", "shan_en", "prc20nn", "mfdfa_alpha1_mean"
        )
        return FloatArray(featureValues.size) { i ->
            val key = keys.getOrNull(i)
            val norm = if (key != null) features[key] ?: FeatureNorm(0f, 1f) else FeatureNorm(0f, 1f)
            val range = norm.max - norm.min
            if (range == 0f) 0f else (featureValues[i] - norm.min) / range
        }
    }
}
*/
