package org.visionmachine.agriclinic

import kotlin.math.exp
import kotlin.math.ln

/**
 * Post-hoc temperature scaling for display scores (report p.145).
 *
 * Raw decision ALWAYS uses rawAbnormal >= 0.50 (T=1). Temperature scaling (T=4.0, selected on
 * validation 1,898 images by minimum NLL) is strictly monotonic around 0.50, so 0/1,884 binary
 * decisions change while extreme overconfident display probabilities are softened.
 * Raw outputs (local ONNX or remote server) and T=4 display outputs are always stored and
 * presented separately.
 */
object ScoreCalibration {
    const val RAW_DECISION_THRESHOLD: Float = 0.5f
    const val DEFAULT_DISPLAY_TEMPERATURE: Double = 4.0
    const val PROBABILITY_CLAMP_EPS: Double = 1e-7

    data class DisplayScore(
        val rawNormal: Float,
        val rawAbnormal: Float,
        val rawDecisionAbnormal: Boolean,
        val temperature: Double,
        val calibratedNormal: Double,
        val calibratedAbnormal: Double,
        val rawSourceLabel: String,
    )

    fun rawDecisionAbnormal(rawAbnormal: Float, threshold: Float = RAW_DECISION_THRESHOLD): Boolean {
        require(rawAbnormal.isFinite() && rawAbnormal in 0f..1f) { "Raw abnormal score must be in [0, 1]" }
        return rawAbnormal >= threshold
    }

    fun calibrateAbnormal(rawAbnormal: Double, temperature: Double = DEFAULT_DISPLAY_TEMPERATURE): Double {
        require(rawAbnormal.isFinite() && rawAbnormal in 0.0..1.0) { "Raw abnormal probability out of bounds" }
        require(temperature.isFinite() && temperature > 0.0) { "Temperature must be positive" }
        val clamped = rawAbnormal.coerceIn(PROBABILITY_CLAMP_EPS, 1.0 - PROBABILITY_CLAMP_EPS)
        val logit = ln(clamped / (1.0 - clamped))
        val scaled = logit / temperature
        return 1.0 / (1.0 + exp(-scaled))
    }

    fun calibratePair(rawAbnormal: Double, temperature: Double = DEFAULT_DISPLAY_TEMPERATURE): Pair<Double, Double> {
        val calAbn = calibrateAbnormal(rawAbnormal, temperature)
        return (1.0 - calAbn) to calAbn
    }

    fun fromRecord(
        rawNormal: Float,
        rawAbnormal: Float,
        executionProvider: String? = null,
        temperature: Double = DEFAULT_DISPLAY_TEMPERATURE,
    ): DisplayScore {
        val (calNormal, calAbnormal) = calibratePair(rawAbnormal.toDouble(), temperature)
        val sourceLabel = when (executionProvider) {
            "CUDAExecutionProvider" -> "서버 원시 출력 (T=1)"
            else -> "기기 모델 원시 출력 (T=1)"
        }
        return DisplayScore(
            rawNormal = rawNormal,
            rawAbnormal = rawAbnormal,
            rawDecisionAbnormal = rawDecisionAbnormal(rawAbnormal),
            temperature = temperature,
            calibratedNormal = calNormal,
            calibratedAbnormal = calAbnormal,
            rawSourceLabel = sourceLabel,
        )
    }
}
