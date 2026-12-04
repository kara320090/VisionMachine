package org.visionmachine.agriclinic

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.round

/**
 * Evidence-preserving conditional 4-channel branching engine (Kotlin port of r32 four_channel.py).
 *
 * Plain beginner-friendly Korean copy is used for default main-screen display (zero ML/hardware
 * jargon), while exact branch codes, statuses, deviation scores, and legacy-average contrast remain
 * preserved in JSON for technical detail inspection and verification.
 */
object FourChannelBranching {
    const val VERSION = "four-channel-branching-v1"
    val CHANNELS = listOf("soil", "air", "optical", "surface")
    val TIE_BREAK_PRIORITY = mapOf("soil" to 0, "surface" to 1, "air" to 2, "optical" to 3)

    data class PhotoChannelResult(
        val present: Boolean,
        val valid: Boolean,
        val rawScore: Double?,
        val threshold: Double,
        val alert: Boolean,
        val status: String,
    ) {
        fun json(): JSONObject = JSONObject()
            .put("present", present)
            .put("valid", valid)
            .put("score", rawScore?.let { roundTo(it, 6) } ?: JSONObject.NULL)
            .put("threshold", threshold)
            .put("alert", alert)
            .put("status", status)
    }

    data class ChannelResult(
        val channel: String,
        val status: String,
        val evaluable: Boolean,
        val deviated: Boolean,
        val deviationScore: Double?,
        val direction: String?,
        val abstainReason: String?,
        val partialSubchannelHold: Boolean = false,
        val missingSubchannels: List<String> = emptyList(),
        val summaryKo: String,
    ) {
        fun json(): JSONObject = JSONObject()
            .put("channel", channel)
            .put("status", status)
            .put("evaluable", evaluable)
            .put("deviated", deviated)
            .put("deviation_score", deviationScore?.let { roundTo(it, 4) } ?: JSONObject.NULL)
            .put("direction", direction ?: JSONObject.NULL)
            .put("abstain_reason", abstainReason ?: JSONObject.NULL)
            .put("partial_subchannel_hold", partialSubchannelHold)
            .put("missing_subchannels", JSONArray(missingSubchannels))
            .put("summary_ko", summaryKo)
    }

    data class BranchingResult(
        val decisionBranch: String,
        val branchTitleKo: String,
        val photoChannel: PhotoChannelResult,
        val photoAlert: Boolean,
        val sensorChannels: Map<String, ChannelResult>,
        val evaluableChannels: List<String>,
        val deviatedChannels: List<String>,
        val unverifiedOrInvalidChannels: List<String>,
        val partialHoldFlag: Boolean,
        val firstCheckTarget: String?,
        val firstCheckQueue: List<String>,
        val legacyCompositeScore: Double?,
        val legacyWouldAlertAt50: Boolean?,
        val actionGuidanceKo: String,
        val nextActionsKo: List<String>,
    ) {
        fun json(): JSONObject {
            val chObj = JSONObject()
            CHANNELS.forEach { c -> chObj.put(c, sensorChannels.getValue(c).json()) }
            return JSONObject()
                .put("method", VERSION)
                .put("decision_branch", decisionBranch)
                .put("branch_title_ko", branchTitleKo)
                .put("photo_channel", photoChannel.json())
                .put("photo_alert", photoAlert)
                .put("sensor_channels", chObj)
                .put("evaluable_channels", JSONArray(evaluableChannels))
                .put("deviated_channels", JSONArray(deviatedChannels))
                .put("unverified_or_invalid_channels", JSONArray(unverifiedOrInvalidChannels))
                .put("partial_hold_flag", partialHoldFlag)
                .put("first_check_target", firstCheckTarget ?: JSONObject.NULL)
                .put("first_check_queue", JSONArray(firstCheckQueue))
                .put(
                    "legacy_app_comparison",
                    JSONObject()
                        .put("composite_score_0_100", legacyCompositeScore?.let { roundTo(it, 4) } ?: JSONObject.NULL)
                        .put("would_alert_at_50", legacyWouldAlertAt50 ?: JSONObject.NULL),
                )
                .put("action_guidance_ko", actionGuidanceKo)
                .put("next_actions_ko", JSONArray(nextActionsKo))
        }
    }

    private fun roundTo(value: Double, decimals: Int): Double {
        var factor = 1.0
        repeat(decimals) { factor *= 10.0 }
        return round(value * factor) / factor
    }

    fun rangeDeviation(value: Double, lo: Double, hi: Double, tolerance: Double = 0.0): Pair<Double, String> {
        val width = hi - lo
        require(width > 0.0 && tolerance >= 0.0) { "Invalid reference range [$lo, $hi]" }
        if (value < lo - tolerance) {
            return min(100.0, ((lo - value) - tolerance) / width * 100.0) to "LOW"
        }
        if (value > hi + tolerance) {
            return min(100.0, ((value - hi) - tolerance) / width * 100.0) to "HIGH"
        }
        return 0.0 to "IN_RANGE"
    }

    fun channelLabelKo(channel: String): String = when (channel) {
        "soil" -> "흙(토양)"
        "air" -> "공기 온습도"
        "optical" -> "빛"
        "surface" -> "잎 표면온도"
        "visual_non_environmental_inspection" -> "잎·열매 외관 직접 살펴보기"
        "visual_inspection_and_unverified_sensors" -> "잎·열매 외관 + 확인 안 된 환경 직접 살펴보기"
        else -> channel
    }

    fun directionLabelKo(direction: String?): String = when (direction) {
        "DRY" -> "마른 편"
        "WET" -> "젖은 편"
        "COLD" -> "낮은 온도"
        "HOT" -> "높은 온도"
        "DRY_AIR" -> "건조한 공기"
        "HUMID_AIR" -> "습한 공기"
        "LOW_LIGHT" -> "빛이 부족한 편"
        "HIGH_LIGHT" -> "빛이 강한 편"
        "COLD_CANOPY" -> "잎이 공기보다 차가움"
        "WARM_CANOPY" -> "잎이 공기보다 따뜻함"
        "LOW" -> "낮은 편"
        "HIGH" -> "높은 편"
        "IN_RANGE" -> "설정한 범위 안"
        else -> "기준 필요"
    }

    fun branchTitleKo(branch: String): String = when (branch) {
        "SINGLE_SENSOR_PRIORITY_CHECK" -> "한 가지 환경 먼저 확인"
        "MULTI_SENSOR_PRIORITY_CHECK" -> "여러 환경 순서대로 확인"
        "PHOTO_ALERT_SENSORS_IN_RANGE" -> "잎·열매 먼저 직접 살펴보기"
        "PHOTO_ALERT_SENSOR_HOLD" -> "사진 변화 먼저 · 환경 기준 필요"
        "INSUFFICIENT_EVIDENCE_HOLD" -> "이 화분의 기준 먼저 기록"
        "PARTIAL_IN_RANGE_WITH_HOLD" -> "일부 확인 · 나머지 기준 필요"
        "ALL_VALID_IN_RANGE_NO_ALERT" -> "확인한 4가지 환경 모두 안정"
        else -> branch
    }

    fun evalPhoto(present: Boolean, valid: Boolean, score: Double?, threshold: Double = 0.50): PhotoChannelResult {
        if (!present || score == null) {
            return PhotoChannelResult(false, false, null, threshold, false, "MISSING_PHOTO")
        }
        if (!valid || !score.isFinite() || score !in 0.0..1.0) {
            return PhotoChannelResult(true, false, score, threshold, false, "INVALID_PHOTO_SCORE")
        }
        val alert = score >= threshold
        return PhotoChannelResult(true, true, roundTo(score, 6), threshold, alert, if (alert) "PHOTO_ALERT" else "PHOTO_NO_ALERT")
    }

    /** Evaluates the contract JSON schema used by r32/gemini_fresh/four_plan.json and board_five.json. */
    fun evaluateContract(photoJson: JSONObject, sensorsJson: JSONObject): BranchingResult {
        val photo = evalPhoto(
            present = photoJson.optBoolean("present", false),
            valid = photoJson.optBoolean("valid", false),
            score = if (photoJson.isNull("score")) null else photoJson.optDouble("score").takeIf { it.isFinite() },
            threshold = photoJson.optDouble("threshold", 0.50),
        )
        val soil = evalSoilContract(sensorsJson.optJSONObject("soil") ?: JSONObject())
        val air = evalAirContract(sensorsJson.optJSONObject("air") ?: JSONObject())
        val optical = evalOpticalContract(sensorsJson.optJSONObject("optical") ?: JSONObject())
        val surface = evalSurfaceContract(sensorsJson.optJSONObject("surface") ?: JSONObject())
        return assemble(photo, mapOf("soil" to soil, "air" to air, "optical" to optical, "surface" to surface))
    }

    private fun evalSoilContract(cfg: JSONObject): ChannelResult {
        if (!cfg.optBoolean("present", false) || cfg.isNull("soil_raw")) {
            return ChannelResult("soil", "MISSING_SENSOR", false, false, null, null, "soil_sensor_not_connected_or_missing", summaryKo = "흙 센서 연결 안 됨")
        }
        val raw = cfg.getDouble("soil_raw")
        val adcBits = cfg.optInt("adc_bits", 12)
        val maxAdc = (1 shl adcBits) - 1
        if (raw < 0 || raw > maxAdc) {
            return ChannelResult("soil", "INVALID_READING", false, false, null, null, "soil_raw_out_of_${adcBits}bit_range", summaryKo = "흙 센서 읽기 오류 · 다시 확인")
        }
        val dryRaw = cfg.optNullableDouble("cal_dry_raw")
        val wetRaw = cfg.optNullableDouble("cal_wet_raw")
        val targetRange = cfg.optRange("target_moisture_range")
        if (dryRaw == null || wetRaw == null || targetRange == null || dryRaw == wetRaw) {
            return ChannelResult("soil", "MISSING_CALIBRATION", false, false, null, null, "pot_specific_dry_wet_calibration_or_target_missing", summaryKo = "이 화분의 마른/젖은 흙 기준 먼저 기록")
        }
        val moisturePct = ((dryRaw - raw) / (dryRaw - wetRaw) * 100.0).coerceIn(0.0, 100.0)
        val (dev, rawDir) = rangeDeviation(moisturePct, targetRange.first, targetRange.second)
        val dir = when (rawDir) {
            "LOW" -> "DRY"
            "HIGH" -> "WET"
            else -> "IN_RANGE"
        }
        val deviated = dev > 0.0
        val roundedPct = roundTo(moisturePct, 1)
        return ChannelResult(
            channel = "soil",
            status = if (deviated) "VALID_DEVIATED" else "VALID_IN_RANGE",
            evaluable = true,
            deviated = deviated,
            deviationScore = roundTo(dev, 4),
            direction = dir,
            abstainReason = null,
            summaryKo = String.format(Locale.KOREA, "화분 흙 수분 %.1f%% · %s", roundedPct, directionLabelKo(dir)),
        )
    }

    private fun evalAirContract(cfg: JSONObject): ChannelResult {
        val temp = cfg.optNullableDouble("air_temp_c")
        val rh = cfg.optNullableDouble("air_rh_pct")
        if (!cfg.optBoolean("present", false) || (temp == null && rh == null)) {
            return ChannelResult("air", "MISSING_SENSOR", false, false, null, null, "air_sensor_missing", summaryKo = "공기 온습도 센서 연결 안 됨")
        }
        val readingText = buildString {
            if (temp != null) append(String.format(Locale.KOREA, "%.1f°C", temp))
            if (temp != null && rh != null) append(" · ")
            if (rh != null) append(String.format(Locale.KOREA, "습도 %.1f%%", rh))
        }
        if (!cfg.optBoolean("reference_applied", false)) {
            return ChannelResult("air", "MISSING_REFERENCE", false, false, null, null, "air_reference_not_confirmed_or_missing", summaryKo = "$readingText · 기준 먼저 기록")
        }
        val tempRange = cfg.optRange("temp_range")
        val rhRange = cfg.optRange("rh_range")
        if (tempRange == null && rhRange == null) {
            return ChannelResult("air", "MISSING_REFERENCE", false, false, null, null, "both_temp_and_rh_ranges_missing", summaryKo = "$readingText · 온도·습도 기준 먼저 기록")
        }
        val subDevs = mutableListOf<Triple<String, Double, String>>()
        val missingSubs = mutableListOf<String>()
        if (temp != null && tempRange != null) {
            val (d, dr) = rangeDeviation(temp, tempRange.first, tempRange.second)
            val lbl = when (dr) {
                "LOW" -> "COLD"
                "HIGH" -> "HOT"
                else -> "IN_RANGE"
            }
            subDevs.add(Triple("air_temp", d, lbl))
        } else {
            missingSubs.add("air_temp")
        }
        if (rh != null && rhRange != null) {
            val (d, dr) = rangeDeviation(rh, rhRange.first, rhRange.second)
            val lbl = when (dr) {
                "LOW" -> "DRY_AIR"
                "HIGH" -> "HUMID_AIR"
                else -> "IN_RANGE"
            }
            subDevs.add(Triple("air_rh", d, lbl))
        } else {
            missingSubs.add("air_rh")
        }
        if (subDevs.isEmpty()) {
            return ChannelResult("air", "MISSING_REFERENCE", false, false, null, null, "no_evaluable_air_subchannel", summaryKo = "$readingText · 기준 먼저 기록")
        }
        val worst = subDevs.maxBy { it.second }
        val deviated = worst.second > 0.0
        val partial = missingSubs.isNotEmpty()
        val status = if (partial) {
            if (deviated) "PARTIAL_VALID_DEVIATED" else "PARTIAL_VALID_IN_RANGE"
        } else {
            if (deviated) "VALID_DEVIATED" else "VALID_IN_RANGE"
        }
        val dir = if (deviated) worst.third else "IN_RANGE"
        val partialNote = if (partial) " (나머지 기준 필요)" else ""
        return ChannelResult(
            channel = "air",
            status = status,
            evaluable = true,
            deviated = deviated,
            deviationScore = roundTo(worst.second, 4),
            direction = dir,
            abstainReason = if (partial) "missing_subchannel_reference:${missingSubs.joinToString(",")}" else null,
            partialSubchannelHold = partial,
            missingSubchannels = missingSubs,
            summaryKo = "$readingText · ${directionLabelKo(dir)}$partialNote",
        )
    }

    private fun evalOpticalContract(cfg: JSONObject): ChannelResult {
        val counts = cfg.optJSONArray("optical")
        if (!cfg.optBoolean("present", false) || counts == null) {
            return ChannelResult("optical", "MISSING_SENSOR", false, false, null, null, "optical_sensor_missing", summaryKo = "빛 센서 연결 안 됨")
        }
        if (cfg.optBoolean("light_saturated", false)) {
            return ChannelResult("optical", "INVALID_SATURATED", false, false, null, null, "as7341_saturated_recheck_exposure", summaryKo = "빛이 너무 강해 다시 측정 필요")
        }
        if (counts.length() != 12) {
            return ChannelResult("optical", "INVALID_READING", false, false, null, null, "optical_channel_count_not_12", summaryKo = "빛 센서 읽기 오류 · 다시 확인")
        }
        val gain = cfg.optNullableDouble("gain")
        val integMs = cfg.optNullableDouble("integration_ms")
        val refGain = cfg.optNullableDouble("ref_gain")
        val refInteg = cfg.optNullableDouble("ref_integration_ms")
        val clearRange = cfg.optRange("clear_range")
        if (clearRange == null || refGain == null || refInteg == null) {
            return ChannelResult("optical", "MISSING_REFERENCE", false, false, null, null, "optical_reference_or_exposure_baseline_missing", summaryKo = "창가 빛 기준 먼저 기록")
        }
        if (gain == null || integMs == null || abs(gain - refGain) > 1e-6 || abs(integMs - refInteg) > 1e-6) {
            return ChannelResult("optical", "INVALID_EXPOSURE_MISMATCH", false, false, null, null, "exposure_mismatch(gain=$gain vs $refGain, ms=$integMs vs $refInteg)", summaryKo = "측정 조건이 달라 다시 확인 필요")
        }
        val clearMean = 0.5 * (counts.getDouble(4) + counts.getDouble(10))
        val (dev, rawDir) = rangeDeviation(clearMean, clearRange.first, clearRange.second)
        val dir = when (rawDir) {
            "LOW" -> "LOW_LIGHT"
            "HIGH" -> "HIGH_LIGHT"
            else -> "IN_RANGE"
        }
        val deviated = dev > 0.0
        return ChannelResult(
            channel = "optical",
            status = if (deviated) "VALID_DEVIATED" else "VALID_IN_RANGE",
            evaluable = true,
            deviated = deviated,
            deviationScore = roundTo(dev, 4),
            direction = dir,
            abstainReason = null,
            summaryKo = "빛 비교 완료 · ${directionLabelKo(dir)}",
        )
    }

    private fun evalSurfaceContract(cfg: JSONObject): ChannelResult {
        val leafC = cfg.optNullableDouble("leaf_temp_c")
        if (!cfg.optBoolean("present", false) || leafC == null) {
            return ChannelResult("surface", "MISSING_SENSOR", false, false, null, null, "surface_ir_sensor_missing", summaryKo = "잎 온도 센서 연결 안 됨")
        }
        val airC = cfg.optNullableDouble("air_temp_c")
        val deltaT = if (airC == null) null else roundTo(leafC - airC, 4)
        val deltaText = if (deltaT != null) String.format(Locale.KOREA, "잎 %.1f°C (공기 차 %+.1f°C)", leafC, deltaT) else String.format(Locale.KOREA, "잎 %.1f°C", leafC)
        if (!cfg.optBoolean("ir_pec", false)) {
            return ChannelResult("surface", "INVALID_PEC_FAIL", false, false, null, null, "mlx90614_pec_checksum_failed", summaryKo = "$deltaText · 센서 확인 실패로 다시 측정 필요")
        }
        val deltaRange = cfg.optRange("delta_t_range")
        if (!cfg.optBoolean("reference_applied", false) || deltaRange == null || deltaT == null) {
            return ChannelResult("surface", "MISSING_REFERENCE", false, false, null, null, "surface_delta_t_reference_or_air_temp_missing", summaryKo = "$deltaText · 기준 먼저 기록")
        }
        val (dev, rawDir) = rangeDeviation(deltaT, deltaRange.first, deltaRange.second)
        val dir = when (rawDir) {
            "LOW" -> "COLD_CANOPY"
            "HIGH" -> "WARM_CANOPY"
            else -> "IN_RANGE"
        }
        val deviated = dev > 0.0
        return ChannelResult(
            channel = "surface",
            status = if (deviated) "VALID_DEVIATED" else "VALID_IN_RANGE",
            evaluable = true,
            deviated = deviated,
            deviationScore = roundTo(dev, 4),
            direction = dir,
            abstainReason = null,
            summaryKo = "$deltaText · ${directionLabelKo(dir)}",
        )
    }

    /** Evaluates an actual Android USB / archived board sensor packet (schema 0.1.0). */
    fun evaluateAndroidPacket(
        packet: JSONObject?,
        profile: SensorProfile?,
        photoPresent: Boolean = false,
        photoValid: Boolean = false,
        rawPhotoAbnormal: Double? = null,
        photoThreshold: Double = 0.50,
    ): BranchingResult {
        val photo = evalPhoto(photoPresent, photoValid, rawPhotoAbnormal, photoThreshold)
        if (packet == null) {
            val missing = CHANNELS.associateWith { ch ->
                ChannelResult(ch, "MISSING_SENSOR", false, false, null, null, "${ch}_sensor_not_connected_or_missing", summaryKo = "${channelLabelKo(ch)} 연결 안 됨")
            }
            return assemble(photo, missing)
        }
        val mode = packet.optString("mode", "real")
        if (mode != "real") {
            val mockHold = CHANNELS.associateWith { ch ->
                ChannelResult(ch, "INVALID_READING", false, false, null, null, "mock_packet_excluded_from_scoring", summaryKo = "${channelLabelKo(ch)} 모의 자료 · 판정 제외")
            }
            return assemble(photo, mockHold)
        }

        val readings = packet.optJSONObject("readings") ?: JSONObject()
        val extensions = packet.optJSONObject("extensions")
        val opticalObj = extensions?.optJSONObject("optical")
        val surfaceObj = extensions?.optJSONObject("surface_temperature")
        val errorsArr = packet.optJSONArray("errors")
        val errorCodes = if (errorsArr != null) (0 until errorsArr.length()).map { errorsArr.getString(it) } else emptyList()
        val applied = profile?.applied == true

        // 1. Soil channel
        val soilRaw = readings.optNullableDouble("soil_raw")
        val adcBits = readings.optInt("soil_adc_bits", 12)
        val maxAdc = (1 shl adcBits) - 1
        val soilChannel = when {
            soilRaw == null -> ChannelResult("soil", "MISSING_SENSOR", false, false, null, null, "soil_sensor_not_connected_or_missing", summaryKo = "흙 센서 연결 안 됨")
            errorCodes.any { it.startsWith("soil_") } || soilRaw < 0 || soilRaw > maxAdc ->
                ChannelResult("soil", "INVALID_READING", false, false, null, null, "soil_sensor_error_or_out_of_range", summaryKo = "흙 센서 읽기 오류 · 다시 확인")
            !applied -> ChannelResult("soil", "MISSING_CALIBRATION", false, false, null, null, "pot_specific_dry_wet_calibration_or_target_missing", summaryKo = "이 화분의 마른/젖은 흙 기준 먼저 기록")
            profile?.soilCalibration != null && profile.soilAdcBits == adcBits -> {
                val cal = profile.soilCalibration
                val moisturePct = ((cal.dryRaw - soilRaw) / (cal.dryRaw - cal.wetRaw) * 100.0).coerceIn(0.0, 100.0)
                val (dev, rawDir) = rangeDeviation(moisturePct, cal.targetLowPct, cal.targetHighPct)
                val dir = when (rawDir) {
                    "LOW" -> "DRY"
                    "HIGH" -> "WET"
                    else -> "IN_RANGE"
                }
                val deviated = dev > 0.0
                ChannelResult(
                    "soil",
                    if (deviated) "VALID_DEVIATED" else "VALID_IN_RANGE",
                    true,
                    deviated,
                    roundTo(dev, 4),
                    dir,
                    null,
                    summaryKo = String.format(Locale.KOREA, "화분 흙 수분 %.1f%% · %s", roundTo(moisturePct, 1), directionLabelKo(dir)),
                )
            }
            profile?.bands?.get("soil_raw") != null && profile.soilAdcBits == adcBits -> {
                val band = profile.bands.getValue("soil_raw")
                val (dev, rawDir) = rangeDeviation(soilRaw, band.low, band.high, band.tolerance)
                val deviated = dev > 0.0
                ChannelResult(
                    "soil",
                    if (deviated) "VALID_DEVIATED" else "VALID_IN_RANGE",
                    true,
                    deviated,
                    roundTo(dev, 4),
                    rawDir,
                    null,
                    summaryKo = "같은 화분 기준 대조 · ${directionLabelKo(rawDir)}",
                )
            }
            else -> ChannelResult("soil", "MISSING_CALIBRATION", false, false, null, null, "pot_specific_dry_wet_calibration_or_target_missing", summaryKo = "이 화분의 마른/젖은 흙 기준 먼저 기록")
        }

        // 2. Air channel
        val airTemp = readings.optNullableDouble("air_temp_c")
        val airRh = readings.optNullableDouble("air_rh_pct")
        val airText = buildString {
            if (airTemp != null) append(String.format(Locale.KOREA, "%.1f°C", airTemp))
            if (airTemp != null && airRh != null) append(" · ")
            if (airRh != null) append(String.format(Locale.KOREA, "습도 %.1f%%", airRh))
        }
        val airChannel = when {
            airTemp == null && airRh == null -> ChannelResult("air", "MISSING_SENSOR", false, false, null, null, "air_sensor_missing", summaryKo = "공기 온습도 센서 연결 안 됨")
            errorCodes.any { it.startsWith("sht31_") } -> ChannelResult("air", "INVALID_READING", false, false, null, null, "sht31_read_error", summaryKo = "공기 센서 읽기 오류 · 다시 확인")
            !applied -> ChannelResult("air", "MISSING_REFERENCE", false, false, null, null, "air_reference_not_confirmed_or_missing", summaryKo = "$airText · 기준 먼저 기록")
            else -> {
                val tBand = profile?.bands?.get("air_temp_c")
                val hBand = profile?.bands?.get("air_rh_pct")
                if (tBand == null && hBand == null) {
                    ChannelResult("air", "MISSING_REFERENCE", false, false, null, null, "both_temp_and_rh_ranges_missing", summaryKo = "$airText · 온도·습도 기준 먼저 기록")
                } else {
                    val subs = mutableListOf<Triple<String, Double, String>>()
                    val missingSubs = mutableListOf<String>()
                    if (airTemp != null && tBand != null) {
                        val (d, dr) = rangeDeviation(airTemp, tBand.low, tBand.high, tBand.tolerance)
                        subs.add(Triple("air_temp", d, when (dr) { "LOW" -> "COLD"; "HIGH" -> "HOT"; else -> "IN_RANGE" }))
                    } else missingSubs.add("air_temp")
                    if (airRh != null && hBand != null) {
                        val (d, dr) = rangeDeviation(airRh, hBand.low, hBand.high, hBand.tolerance)
                        subs.add(Triple("air_rh", d, when (dr) { "LOW" -> "DRY_AIR"; "HIGH" -> "HUMID_AIR"; else -> "IN_RANGE" }))
                    } else missingSubs.add("air_rh")
                    if (subs.isEmpty()) {
                        ChannelResult("air", "MISSING_REFERENCE", false, false, null, null, "no_evaluable_air_subchannel", summaryKo = "$airText · 기준 먼저 기록")
                    } else {
                        val worst = subs.maxBy { it.second }
                        val deviated = worst.second > 0.0
                        val partial = missingSubs.isNotEmpty()
                        val st = if (partial) (if (deviated) "PARTIAL_VALID_DEVIATED" else "PARTIAL_VALID_IN_RANGE") else (if (deviated) "VALID_DEVIATED" else "VALID_IN_RANGE")
                        val dir = if (deviated) worst.third else "IN_RANGE"
                        ChannelResult(
                            "air",
                            st,
                            true,
                            deviated,
                            roundTo(worst.second, 4),
                            dir,
                            if (partial) "missing_subchannel_reference:${missingSubs.joinToString(",")}" else null,
                            partialSubchannelHold = partial,
                            missingSubchannels = missingSubs,
                            summaryKo = "$airText · ${directionLabelKo(dir)}" + if (partial) " (나머지 기준 필요)" else "",
                        )
                    }
                }
            }
        }

        // 3. Optical channel
        val opticalCounts = opticalObj?.optJSONArray("raw_counts")
        val saturated = opticalObj?.optBoolean("saturated", false) == true || errorCodes.contains("as7341_saturated")
        val currentOptCond = SensorScoring.opticalConditions(packet)
        val opticalChannel = when {
            opticalObj == null || opticalCounts == null -> ChannelResult("optical", "MISSING_SENSOR", false, false, null, null, "optical_sensor_missing", summaryKo = "빛 센서 연결 안 됨")
            saturated -> ChannelResult("optical", "INVALID_SATURATED", false, false, null, null, "as7341_saturated_recheck_exposure", summaryKo = "빛이 너무 강해 다시 측정 필요")
            errorCodes.any { it.startsWith("as7341_") } || opticalCounts.length() != 12 ->
                ChannelResult("optical", "INVALID_READING", false, false, null, null, "as7341_read_error_or_invalid_channels", summaryKo = "빛 센서 읽기 오류 · 다시 확인")
            !applied || profile?.opticalConditions == null || (profile.bands["optical_sum"] == null && profile.opticalClearBand == null) ->
                ChannelResult("optical", "MISSING_REFERENCE", false, false, null, null, "optical_reference_or_exposure_baseline_missing", summaryKo = "창가 빛 기준 먼저 기록")
            profile.opticalConditions != currentOptCond ->
                ChannelResult("optical", "INVALID_EXPOSURE_MISMATCH", false, false, null, null, "exposure_conditions_mismatch", summaryKo = "측정 조건이 달라 다시 확인 필요")
            profile.opticalClearBand != null -> {
                val clearMean = 0.5 * (opticalCounts.getDouble(4) + opticalCounts.getDouble(10))
                val (dev, rawDir) = rangeDeviation(clearMean, profile.opticalClearBand.low, profile.opticalClearBand.high, profile.opticalClearBand.tolerance)
                val dir = when (rawDir) { "LOW" -> "LOW_LIGHT"; "HIGH" -> "HIGH_LIGHT"; else -> "IN_RANGE" }
                val deviated = dev > 0.0
                ChannelResult("optical", if (deviated) "VALID_DEVIATED" else "VALID_IN_RANGE", true, deviated, roundTo(dev, 4), dir, null, summaryKo = "빛 비교 완료 · ${directionLabelKo(dir)}")
            }
            else -> {
                val band = profile.bands.getValue("optical_sum")
                val sumF1F8 = listOf(0, 1, 2, 3, 6, 7, 8, 9).sumOf { opticalCounts.getDouble(it) }
                val (dev, rawDir) = rangeDeviation(sumF1F8, band.low, band.high, band.tolerance)
                val dir = when (rawDir) { "LOW" -> "LOW_LIGHT"; "HIGH" -> "HIGH_LIGHT"; else -> "IN_RANGE" }
                val deviated = dev > 0.0
                ChannelResult("optical", if (deviated) "VALID_DEVIATED" else "VALID_IN_RANGE", true, deviated, roundTo(dev, 4), dir, null, summaryKo = "빛 비교 완료 · ${directionLabelKo(dir)}")
            }
        }

        // 4. Surface temperature channel
        val leafTemp = surfaceObj?.optNullableDouble("object_temp_c")
        val pecOk = surfaceObj?.optBoolean("pec_checked", false) == true
        val deltaT = if (leafTemp != null && airTemp != null) roundTo(leafTemp - airTemp, 4) else null
        val surfaceText = when {
            leafTemp == null -> "잎 온도 센서 연결 안 됨"
            deltaT != null -> String.format(Locale.KOREA, "잎 %.1f°C (공기 차 %+.1f°C)", leafTemp, deltaT)
            else -> String.format(Locale.KOREA, "잎 %.1f°C", leafTemp)
        }
        val surfaceChannel = when {
            surfaceObj == null || leafTemp == null -> ChannelResult("surface", "MISSING_SENSOR", false, false, null, null, "surface_ir_sensor_missing", summaryKo = "잎 온도 센서 연결 안 됨")
            !pecOk || errorCodes.any { it.startsWith("mlx90614_") } ->
                ChannelResult("surface", "INVALID_PEC_FAIL", false, false, null, null, "mlx90614_pec_checksum_failed", summaryKo = "$surfaceText · 센서 확인 실패로 다시 측정 필요")
            !applied || profile?.bands?.get("surface_air_delta_c") == null || deltaT == null ->
                ChannelResult("surface", "MISSING_REFERENCE", false, false, null, null, "surface_delta_t_reference_or_air_temp_missing", summaryKo = "$surfaceText · 기준 먼저 기록")
            else -> {
                val band = profile.bands.getValue("surface_air_delta_c")
                val (dev, rawDir) = rangeDeviation(deltaT, band.low, band.high, band.tolerance)
                val dir = when (rawDir) { "LOW" -> "COLD_CANOPY"; "HIGH" -> "WARM_CANOPY"; else -> "IN_RANGE" }
                val deviated = dev > 0.0
                ChannelResult("surface", if (deviated) "VALID_DEVIATED" else "VALID_IN_RANGE", true, deviated, roundTo(dev, 4), dir, null, summaryKo = "$surfaceText · ${directionLabelKo(dir)}")
            }
        }

        return assemble(
            photo,
            mapOf("soil" to soilChannel, "air" to airChannel, "optical" to opticalChannel, "surface" to surfaceChannel),
        )
    }

    private fun assemble(photo: PhotoChannelResult, channels: Map<String, ChannelResult>): BranchingResult {
        val evaluable = CHANNELS.filter { channels.getValue(it).evaluable }
        val unverifiedOrInvalid = CHANNELS.filter { ch ->
            val r = channels.getValue(ch)
            !r.evaluable || r.partialSubchannelHold
        }
        var partialHold = unverifiedOrInvalid.isNotEmpty()
        val deviatedObjs = evaluable
            .map { channels.getValue(it) }
            .filter { it.deviated }
            .sortedWith(compareByDescending<ChannelResult> { it.deviationScore ?: 0.0 }.thenBy { TIE_BREAK_PRIORITY.getValue(it.channel) })
        val deviatedChannels = deviatedObjs.map { it.channel }

        val legacyComposite: Double?
        val legacyAlert: Boolean?
        if (photo.valid && photo.rawScore != null && evaluable.size == 4 && !partialHold) {
            val meanSensorDev = CHANNELS.sumOf { channels.getValue(it).deviationScore ?: 0.0 } / 4.0
            legacyComposite = roundTo(0.5 * (photo.rawScore * 100.0) + 0.5 * meanSensorDev, 4)
            legacyAlert = legacyComposite >= 50.0
        } else {
            legacyComposite = null
            legacyAlert = null
        }

        val photoAlert = photo.alert
        val branch: String
        val firstTarget: String?
        val queue: List<String>
        val guidance: String

        when {
            deviatedChannels.size == 1 -> {
                branch = "SINGLE_SENSOR_PRIORITY_CHECK"
                firstTarget = deviatedChannels.first()
                queue = deviatedChannels
                val chRes = channels.getValue(firstTarget)
                guidance = buildString {
                    if (firstTarget == "soil" && chRes.direction == "DRY") {
                        append("흙이 마른 편인지 먼저 확인해 보세요.")
                    } else {
                        append("${channelLabelKo(firstTarget)} 상태(${directionLabelKo(chRes.direction)})를 먼저 확인해 보세요.")
                    }
                    if (photoAlert) append(" 사진에도 변화가 보이므로 잎·열매 외관을 함께 살펴보세요.")
                    if (partialHold) append(" 기준이 없는 항목(${unverifiedOrInvalid.joinToString(", ") { channelLabelKo(it) }})은 괜찮다고 단정하지 않고 보류합니다.")
                }
            }
            deviatedChannels.size >= 2 -> {
                branch = "MULTI_SENSOR_PRIORITY_CHECK"
                firstTarget = deviatedChannels.first()
                queue = deviatedChannels
                guidance = buildString {
                    append("여러 환경이 기준을 벗어났어요. ${queue.joinToString(" → ") { channelLabelKo(it) }} 순서로 확인해 보세요.")
                    if (photoAlert) append(" 사진에 보인 변화도 함께 살펴보세요.")
                    if (partialHold) append(" 기준이 없는 항목(${unverifiedOrInvalid.joinToString(", ") { channelLabelKo(it) }})은 보류합니다.")
                }
            }
            photoAlert -> {
                if (evaluable.size == 4 && !partialHold) {
                    branch = "PHOTO_ALERT_SENSORS_IN_RANGE"
                    firstTarget = "visual_non_environmental_inspection"
                    queue = listOf(firstTarget)
                    guidance = "사진에 변화가 보이지만 확인한 4가지 환경은 모두 범위 안이에요. 잎 뒷면의 벌레나 상처 등 다른 원인을 가까이 살펴보세요."
                } else {
                    branch = "PHOTO_ALERT_SENSOR_HOLD"
                    firstTarget = "visual_inspection_and_unverified_sensors"
                    queue = listOf(firstTarget)
                    guidance = "사진에 변화가 보여요. 아직 기준이 없는 환경(${unverifiedOrInvalid.joinToString(", ") { channelLabelKo(it) }})은 보류하고, 잎·열매와 흙·빛을 직접 확인해 보세요."
                }
            }
            evaluable.isEmpty() -> {
                branch = "INSUFFICIENT_EVIDENCE_HOLD"
                firstTarget = null
                queue = emptyList()
                guidance = "이 화분의 기준이 아직 없어 바로 단정하지 않고 보류합니다. 먼저 손으로 흙을 만져보고, 이 화분의 기준을 기록해 주세요."
            }
            evaluable.size < 4 || partialHold -> {
                branch = "PARTIAL_IN_RANGE_WITH_HOLD"
                firstTarget = null
                queue = emptyList()
                guidance = "확인한 항목(${evaluable.joinToString(", ") { channelLabelKo(it) }})은 범위 안이지만, 기준이 없는 항목(${unverifiedOrInvalid.joinToString(", ") { channelLabelKo(it) }})이 있어 전체 판단은 보류합니다."
            }
            !photo.valid -> {
                branch = "PARTIAL_IN_RANGE_WITH_HOLD"
                firstTarget = null
                queue = emptyList()
                partialHold = true
                guidance = "4가지 환경은 범위 안이지만 확인할 사진이 없어 전체 판단은 보류합니다."
            }
            else -> {
                branch = "ALL_VALID_IN_RANGE_NO_ALERT"
                firstTarget = null
                queue = emptyList()
                guidance = "사진 변화가 크지 않고 확인한 4가지 환경도 모두 범위 안이에요. 실제로 눈에 띄는 변화가 보이면 사진과 함께 기록해 두세요."
            }
        }

        val actions = buildNextActions(branch, photoAlert, deviatedObjs, channels, unverifiedOrInvalid)
        return BranchingResult(
            decisionBranch = branch,
            branchTitleKo = branchTitleKo(branch),
            photoChannel = photo,
            photoAlert = photoAlert,
            sensorChannels = channels,
            evaluableChannels = evaluable,
            deviatedChannels = deviatedChannels,
            unverifiedOrInvalidChannels = unverifiedOrInvalid,
            partialHoldFlag = partialHold,
            firstCheckTarget = firstTarget,
            firstCheckQueue = queue,
            legacyCompositeScore = legacyComposite,
            legacyWouldAlertAt50 = legacyAlert,
            actionGuidanceKo = guidance,
            nextActionsKo = actions,
        )
    }

    private fun buildNextActions(
        branch: String,
        photoAlert: Boolean,
        deviatedObjs: List<ChannelResult>,
        channels: Map<String, ChannelResult>,
        unverified: List<String>,
    ): List<String> = buildList {
        for (item in deviatedObjs) {
            when (item.channel) {
                "soil" -> when (item.direction) {
                    "DRY" -> add("흙 먼저 만져보기: 화분 흙 속 2~3cm를 손가락으로 확인한 뒤 물 줄지 결정하세요.")
                    "WET" -> add("배수 먼저 확인: 화분 받침의 고인 물과 배수구를 확인하고 흙이 마를 때까지 물주기를 미루세요.")
                    else -> add("흙 다시 확인: 같은 깊이에서 다시 재보고 실제 흙 습기를 손으로 확인하세요.")
                }
                "air" -> when (item.direction) {
                    "HOT" -> add("공기 온도 낮추기: 직사광선과 창가 열기를 피하고 환기나 가벼운 차광 뒤 다시 재어 보세요.")
                    "COLD" -> add("찬바람 점검: 창가 냉기가 닿지 않는 자리로 옮기고 밤 온도를 확인하세요.")
                    "HUMID_AIR" -> add("통풍 확보: 잎에 물기가 오래 남지 않도록 화분 사이를 띄우고 환기하세요.")
                    "DRY_AIR" -> add("건조한 바람 피하기: 난방기 바람을 피하고 흙 습기도 함께 살피세요.")
                    else -> add("공기 다시 확인: 화분 높이에서 같은 자리로 다시 측정해 보세요.")
                }
                "optical" -> when (item.direction) {
                    "LOW_LIGHT" -> add("빛 자리 점검: 커튼·장애물을 치우고 더 밝은 창가나 보조등 거리를 확인하세요.")
                    "HIGH_LIGHT" -> add("강한 볕 조절: 잎이 타지 않도록 한낮 직사광을 가볍게 가려 주세요.")
                    else -> add("빛 다시 확인: 기준 기록 때와 같은 방향·거리에서 다시 재어 보세요.")
                }
                "surface" -> when (item.direction) {
                    "WARM_CANOPY" -> add("잎 온도 확인: 잎이 공기보다 따뜻하므로 시들음·물 부족·강한 직사광을 먼저 살피세요.")
                    "COLD_CANOPY" -> add("찬바람·물기 확인: 찬바람이나 잎 젖음이 없는지 살피고 같은 거리에서 다시 재어 보세요.")
                    else -> add("잎 온도 다시 확인: 같은 잎과 거리에서 다시 측정해 보세요.")
                }
            }
        }
        if (photoAlert) {
            add("잎·열매 가까이 살펴보기: 잎 앞뒷면과 새순, 열매 끝의 반점·누레짐·벌레·상처를 전체 사진과 확대 사진으로 확인하세요.")
        }
        if (channels.getValue("optical").status == "INVALID_SATURATED") {
            add("빛 다시 측정하기: 빛이 너무 강해 숫자가 꽉 찼어요. 직사광을 살짝 가리거나 각도를 바꿔 다시 재어 주세요.")
        }
        if (channels.getValue("surface").status == "INVALID_PEC_FAIL") {
            add("잎 온도 다시 측정하기: 센서 확인을 통과하지 못했어요. 연결을 확인한 뒤 다시 측정해 주세요.")
        }
        if (channels.getValue("soil").status == "MISSING_CALIBRATION") {
            add("손으로 흙 먼저 확인: 이 화분의 마른 흙·젖은 흙 기준이 없어 숫자만으로 물주기를 정할 수 없어요. 손으로 만져본 뒤 기준을 기록해 주세요.")
        }
        if (branch == "INSUFFICIENT_EVIDENCE_HOLD") {
            add("이 화분의 기준 먼저 기록: '작물별 센서 기준 설정'에서 내 화분 조건을 확인해 저장하면 항목별 안내가 시작됩니다.")
        } else if (unverified.isNotEmpty()) {
            val nonSoilHold = unverified.filterNot { it == "soil" && channels.getValue("soil").status == "MISSING_CALIBRATION" }
            if (nonSoilHold.isNotEmpty()) {
                add("확인 안 된 환경 보류(${nonSoilHold.joinToString(", ") { channelLabelKo(it) }}): 기준이나 유효 측정이 없어 괜찮다고 단정하지 않습니다.")
            }
        }
        if (branch == "ALL_VALID_IN_RANGE_NO_ALERT") {
            add("평소 관찰 이어가기: 눈에 띄는 잎 색 변화나 처짐이 보이면 원본 사진과 함께 기록해 두세요.")
        }
    }

    private fun JSONObject.optNullableDouble(key: String): Double? =
        if (!has(key) || isNull(key)) null else optDouble(key).takeIf { it.isFinite() }

    private fun JSONObject.optRange(key: String): Pair<Double, Double>? {
        val arr = optJSONArray(key) ?: return null
        if (arr.length() != 2) return null
        val lo = arr.optDouble(0); val hi = arr.optDouble(1)
        if (!lo.isFinite() || !hi.isFinite() || lo >= hi) return null
        return lo to hi
    }
}
