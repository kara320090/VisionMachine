package org.visionmachine.agriclinic

import android.content.Context
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class RgbRecord(
    val name: String,
    val normal: Float,
    val abnormal: Float,
    val millis: Long,
    val sha256: String,
    val timestamp: String,
    val model: String,
    val cropCode: String? = null,
    val sourceCaptureId: String? = null,
    val sensorRecordId: String? = null,
    val sensorAssessmentJson: String? = null,
    val compositeJson: String? = null,
    val executionProvider: String? = null,
    val serverInspectionId: String? = null,
    val focusScore: Double? = null,
    val webLink: HistoryWebLink? = null,
    val displayTemperature: Double = ScoreCalibration.DEFAULT_DISPLAY_TEMPERATURE,
    val fourChannelJson: String? = null,
    val modelMode: String? = null,
    val modelSha256: String? = null,
    val decoderUsed: String? = null,
    val conditionalReviewJson: String? = null,
    val organType: String? = null,
    val tomatoLeafReviewJson: String? = null,
) {
    fun sameAnalysis(other: RgbRecord) =
        timestamp == other.timestamp &&
            sha256 == other.sha256 &&
            sourceCaptureId == other.sourceCaptureId &&
            cropCode == other.cropCode &&
            modelMode == other.modelMode &&
            modelSha256 == other.modelSha256

    /** Raw 0.50 decision is ALWAYS preserved on uncalibrated model/server output. */
    val rawDecisionAbnormal: Boolean get() = ScoreCalibration.rawDecisionAbnormal(abnormal)
    val label: String get() = if (rawDecisionAbnormal) "이상 의심" else "정상 쪽"

    /** Plain-language Korean badge describing which analysis mode produced this record. */
    val plainModeBadgeKo: String
        get() = when {
            executionProvider == "CUDAExecutionProvider" -> "서버 분석"
            modelMode == LocalModelMode.TOMATO_LEAF_SEED2026.id -> LocalModelMode.TOMATO_LEAF_SEED2026.recordBadgeKo
            modelMode == LocalModelMode.LIGHTWEIGHT_QAT.id -> LocalModelMode.LIGHTWEIGHT_QAT.recordBadgeKo
            else -> LocalModelMode.DEFAULT_SCHOOL_BALANCED.recordBadgeKo
        }

    /** Display-only T=4 calibrated scores, strictly separated from raw T=1 model/server output. */
    fun displayScore(): ScoreCalibration.DisplayScore =
        ScoreCalibration.fromRecord(normal, abnormal, executionProvider, displayTemperature)

    fun json(): JSONObject {
        val cal = displayScore()
        return JSONObject()
            .put("name", name)
            .put("normal", normal.toDouble())
            .put("abnormal", abnormal.toDouble())
            .put("raw_threshold", ScoreCalibration.RAW_DECISION_THRESHOLD.toDouble())
            .put("display_temperature", displayTemperature)
            .put("display_normal_t4", cal.calibratedNormal)
            .put("display_abnormal_t4", cal.calibratedAbnormal)
            .put("millis", millis)
            .put("sha256", sha256)
            .put("timestamp", timestamp)
            .put("model", model)
            .put("model_mode", modelMode ?: JSONObject.NULL)
            .put("model_sha256", modelSha256 ?: JSONObject.NULL)
            .put("decoder_used", decoderUsed ?: JSONObject.NULL)
            .put("conditional_review_json", conditionalReviewJson ?: JSONObject.NULL)
            .put("organ_type", organType ?: JSONObject.NULL)
            .put("tomato_leaf_review_json", tomatoLeafReviewJson ?: JSONObject.NULL)
            .put("crop_code", cropCode ?: JSONObject.NULL)
            .put("source_photo_id", sourceCaptureId ?: JSONObject.NULL)
            .put("sensor_record_id", sensorRecordId ?: JSONObject.NULL)
            .put("sensor_assessment_json", sensorAssessmentJson ?: JSONObject.NULL)
            .put("composite_json", compositeJson ?: JSONObject.NULL)
            .put("four_channel_json", fourChannelJson ?: JSONObject.NULL)
            .put("execution_provider", executionProvider ?: JSONObject.NULL)
            .put("server_inspection_id", serverInspectionId ?: JSONObject.NULL)
            .put("focus_score", focusScore ?: JSONObject.NULL)
            .put("history_web_link", webLink?.json() ?: JSONObject.NULL)
    }
}

class RgbHistory(context: Context) {
    private val file = AtomicFile(File(context.filesDir, "rgb_history.json"))
    fun read(): List<RgbRecord> = synchronized(lock) { readUnlocked() }
    private fun readUnlocked(): List<RgbRecord> {
        if (!file.baseFile.exists()) return emptyList()
        val a = JSONArray(file.openRead().bufferedReader().use { it.readText() })
        return (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            fun optional(key: String) = o.optString(key).takeUnless { o.isNull(key) || it.isBlank() }
            RgbRecord(
                o.getString("name"),
                o.getDouble("normal").toFloat(),
                o.getDouble("abnormal").toFloat(),
                o.getLong("millis"),
                o.getString("sha256"),
                o.getString("timestamp"),
                o.getString("model"),
                optional("crop_code"),
                optional("source_photo_id"),
                optional("sensor_record_id"),
                optional("sensor_assessment_json"),
                optional("composite_json"),
                optional("execution_provider"),
                optional("server_inspection_id"),
                o.optDouble("focus_score").takeIf { it.isFinite() },
                o.optJSONObject("history_web_link")?.let(HistoryWebLink::read),
                o.optDouble("display_temperature", ScoreCalibration.DEFAULT_DISPLAY_TEMPERATURE)
                    .takeIf { it.isFinite() && it > 0.0 } ?: ScoreCalibration.DEFAULT_DISPLAY_TEMPERATURE,
                optional("four_channel_json"),
                optional("model_mode"),
                optional("model_sha256"),
                optional("decoder_used"),
                optional("conditional_review_json"),
                optional("organ_type"),
                optional("tomato_leaf_review_json"),
            )
        }
    }

    fun update(transform: (List<RgbRecord>) -> List<RgbRecord>): List<RgbRecord> = synchronized(lock) {
        val before = readUnlocked()
        val after = transform(before).takeLast(200)
        if (after != before) write(after)
        after
    }

    fun write(rows: List<RgbRecord>): Unit = synchronized(lock) {
        val a = JSONArray(); rows.takeLast(200).forEach { a.put(it.json()) }
        val out = file.startWrite()
        try {
            out.write(a.toString().toByteArray(Charsets.UTF_8)); file.finishWrite(out)
        } catch (e: Exception) {
            file.failWrite(out); throw e
        }
    }

    companion object {
        private val lock = Any()
        private fun cell(s: String): String {
            // Untrusted filenames must remain text when CSV is opened in a spreadsheet.
            val safe = if (s.trimStart().firstOrNull() in listOf('=', '+', '-', '@', '\t', '\r')) "'$s" else s
            return "\"${safe.replace("\"", "\"\"")}\""
        }

        fun csv(rows: List<RgbRecord>): String =
            "\uFEFFfilename,label,raw_normal,raw_abnormal,display_temperature,display_normal_t4,display_abnormal_t4,elapsed_ms,input_sha256,timestamp,model_version,model_mode,model_sha256,decoder_used,conditional_review_json,organ_type,tomato_leaf_review_json,crop_code,source_photo_id,sensor_record_id,sensor_assessment_json,composite_json,four_channel_json,execution_provider,server_inspection_id\r\n" +
                rows.joinToString("") { r ->
                    val cal = r.displayScore()
                    listOf(
                        cell(r.name),
                        cell(r.label),
                        r.normal.toString(),
                        r.abnormal.toString(),
                        r.displayTemperature.toString(),
                        "%.6f".format(java.util.Locale.US, cal.calibratedNormal),
                        "%.6f".format(java.util.Locale.US, cal.calibratedAbnormal),
                        r.millis.toString(),
                        cell(r.sha256),
                        cell(r.timestamp),
                        cell(r.model),
                        cell(r.modelMode.orEmpty()),
                        cell(r.modelSha256.orEmpty()),
                        cell(r.decoderUsed.orEmpty()),
                        cell(r.conditionalReviewJson.orEmpty()),
                        cell(r.organType.orEmpty()),
                        cell(r.tomatoLeafReviewJson.orEmpty()),
                        cell(r.cropCode.orEmpty()),
                        cell(r.sourceCaptureId.orEmpty()),
                        cell(r.sensorRecordId.orEmpty()),
                        cell(r.sensorAssessmentJson.orEmpty()),
                        cell(r.compositeJson.orEmpty()),
                        cell(r.fourChannelJson.orEmpty()),
                        cell(r.executionProvider.orEmpty()),
                        cell(r.serverInspectionId.orEmpty()),
                    ).joinToString(",") + "\r\n"
                }
    }
}
