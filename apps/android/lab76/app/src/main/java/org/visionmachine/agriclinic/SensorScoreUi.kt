package org.visionmachine.agriclinic

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import java.util.Locale

@Composable internal fun CropChooser(code: String, enabled: Boolean = true, modifier: Modifier = Modifier, choose: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedButton(
            { expanded = true },
            enabled = enabled,
            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("crop_chooser_button"),
            shape = MaterialTheme.shapes.small,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Icon(VisionIcons.Leaf, null, Modifier.size(18.dp))
            Text(cropLabel(code), Modifier.weight(1f).padding(horizontal = 8.dp))
            Icon(VisionIcons.Down, "작물 선택", Modifier.size(18.dp))
        }
        DropdownMenu(expanded, { expanded = false }) {
            CropChoices.forEach { (key, label) -> DropdownMenuItem(text = { Text(label) }, onClick = { expanded = false; choose(key) }) }
        }
    }
}

@Composable internal fun FourChannelBranchingCard(branchingJson: String?, modifier: Modifier = Modifier) {
    if (branchingJson.isNullOrBlank()) return
    val data = remember(branchingJson) { runCatching { JSONObject(branchingJson) }.getOrNull() } ?: return
    val branch = data.optString("decision_branch", "INSUFFICIENT_EVIDENCE_HOLD")
    val branchTitle = FourChannelBranching.branchTitleKo(branch)
    val photoAlert = data.optBoolean("photo_alert", false)
    val partialHold = data.optBoolean("partial_hold_flag", true)
    val firstTarget = data.optString("first_check_target").takeUnless { data.isNull("first_check_target") || it.isBlank() }
    val deviatedArr = data.optJSONArray("deviated_channels")
    val deviatedCount = deviatedArr?.length() ?: 0
    val guidance = data.optString("action_guidance_ko", "")
    val actionsArr = data.optJSONArray("next_actions_ko")
    val channelsObj = data.optJSONObject("sensor_channels")
    val legacyObj = data.optJSONObject("legacy_app_comparison")
    val legacyWouldAlert = legacyObj?.let { if (it.isNull("would_alert_at_50")) null else it.optBoolean("would_alert_at_50") }

    val isWarning = deviatedCount > 0 || photoAlert || branch == "INSUFFICIENT_EVIDENCE_HOLD"
    val containerColor = when {
        deviatedCount > 0 || photoAlert -> VisionColors.Peach
        branch == "ALL_VALID_IN_RANGE_NO_ALERT" -> VisionColors.Mint
        else -> VisionColors.Cream
    }

    Card(
        modifier.fillMaxWidth().testTag("four_channel_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, if (isWarning) VisionColors.Terra.copy(alpha = 0.35f) else VisionColors.Line),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("첫 점검", style = MaterialTheme.typography.titleMedium)
            StatusPill(branchTitle, warning = isWarning)
            if (firstTarget != null) {
                Text(
                    "가장 먼저 확인할 곳: ${FourChannelBranching.channelLabelKo(firstTarget)}",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isWarning) VisionColors.Terra else VisionColors.Forest,
                    fontWeight = FontWeight.Bold,
                )
            } else {
                Text(
                    if (branch == "ALL_VALID_IN_RANGE_NO_ALERT") "지금 당장 벗어난 환경이 없어요"
                    else "이 화분의 기준을 먼저 기록해 주세요",
                    style = MaterialTheme.typography.titleSmall,
                    color = VisionColors.Ink,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (photoAlert) {
                Surface(shape = RoundedCornerShape(10.dp), color = Color.White) {
                    Text(
                        "사진에 변화가 보여요 · 환경 값이 안정이어도 사진 신호를 지우지 않습니다.",
                        Modifier.fillMaxWidth().padding(10.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = VisionColors.Terra,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            if (guidance.isNotBlank()) {
                Text(guidance, style = MaterialTheme.typography.bodyMedium, color = VisionColors.Ink)
            }
            if (actionsArr != null && actionsArr.length() > 0) {
                HorizontalDivider(color = VisionColors.Line)
                Text("지금 해볼 점검", style = MaterialTheme.typography.labelLarge, color = VisionColors.Forest)
                for (i in 0 until actionsArr.length()) {
                    Text("${i + 1}. ${actionsArr.getString(i)}", style = MaterialTheme.typography.bodySmall, color = VisionColors.Ink)
                }
            }
            if (channelsObj != null) {
                HorizontalDivider(color = VisionColors.Line)
                Text("4가지 환경 항목별 상태", style = MaterialTheme.typography.labelLarge, color = VisionColors.Ink)
                FourChannelBranching.CHANNELS.forEach { ch ->
                    val obj = channelsObj.optJSONObject(ch)
                    if (obj != null) {
                        val st = obj.optString("status")
                        val dev = obj.optBoolean("deviated", false)
                        val evalOk = obj.optBoolean("evaluable", false)
                        val badge = when {
                            dev -> "확인 필요"
                            evalOk && obj.optBoolean("partial_subchannel_hold", false) -> "일부 보류"
                            evalOk -> "범위 안"
                            st == "INVALID_SATURATED" -> "다시 측정"
                            st == "INVALID_PEC_FAIL" -> "다시 측정"
                            st == "MISSING_CALIBRATION" -> "기준 필요"
                            st == "MISSING_REFERENCE" -> "기준 필요"
                            st == "MISSING_SENSOR" -> "연결 안 됨"
                            else -> "보류"
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text(FourChannelBranching.channelLabelKo(ch), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                Text(obj.optString("summary_ko", st), style = MaterialTheme.typography.bodySmall, color = VisionColors.Muted)
                            }
                            StatusPill(badge, warning = dev || !evalOk)
                        }
                    }
                }
            }
            if (legacyWouldAlert == false && (deviatedCount > 0 || photoAlert)) {
                Text(
                    "다른 환경이 괜찮아도 벗어난 한 가지 신호를 평균에 묻지 않고 먼저 알려드립니다.",
                    style = MaterialTheme.typography.bodySmall,
                    color = VisionColors.Terra,
                )
            }
            if (partialHold) {
                Text(
                    "기준이 없거나 다시 재야 하는 항목은 괜찮다고 단정하지 않고 보류로 남깁니다.",
                    style = MaterialTheme.typography.bodySmall,
                    color = VisionColors.Muted,
                )
            }
        }
    }
}

private fun usableSoilReading(packet: JSONObject?): String? {
    if (packet == null || packet.optString("mode") != "real") return null
    val errors = packet.optJSONArray("errors") ?: return null
    if ((0 until errors.length()).any { errors.optString(it).startsWith("soil_") }) return null
    val values = packet.optJSONObject("readings") ?: return null
    val bits = values.optInt("soil_adc_bits", 0)
    if (bits !in 8..16) return null
    val value = values.optInt("soil_raw", -1)
    return value.takeIf { it in 0 until (1 shl bits) }?.toString()
}

@Composable internal fun SensorProfileDialog(profile: SensorProfile, packet: JSONObject?, dismiss: () -> Unit, save: (SensorProfile) -> Boolean, remeasure: (() -> Unit)? = null, measuring: Boolean = false) {
    var context by remember { mutableStateOf(profile.context) }
    var source by remember { mutableStateOf(profile.source) }
    var showSource by remember { mutableStateOf(false) }
    var showRaw by remember { mutableStateOf(false) }
    val initial = SensorMetrics.associate { (key, _) ->
        key to listOf(
            profile.bands[key]?.low?.toString().orEmpty(),
            profile.bands[key]?.high?.toString().orEmpty(),
            profile.bands[key]?.tolerance?.toString() ?: "0",
        )
    }
    var fields by remember { mutableStateOf(initial) }
    var dryRawText by remember { mutableStateOf(profile.soilCalibration?.dryRaw?.toString().orEmpty()) }
    var wetRawText by remember { mutableStateOf(profile.soilCalibration?.wetRaw?.toString().orEmpty()) }
    val measuredRaw = usableSoilReading(packet)
    val soilBits = packet?.optJSONObject("readings")?.optInt("soil_adc_bits", 12)?.takeIf { it in 8..16 } ?: 12
    val soilMaximum = (1 shl soilBits) - 1
    var targetMoistLo by remember { mutableStateOf(profile.soilCalibration?.targetLowPct?.toString().orEmpty()) }
    var targetMoistHi by remember { mutableStateOf(profile.soilCalibration?.targetHighPct?.toString().orEmpty()) }
    var error by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text("${cropLabel(profile.crop)} 화분 기준 설정") },
        text = {
            LazyColumn(Modifier.heightIn(max = 480.dp).testTag("soil_setup_form"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Text("이 화분에서 잰 값을 사용하세요. 기준이 없는 항목은 판단을 보류해요.")
                    OutlinedTextField(context, { context = it }, label = { Text("재배·측정 조건") })
                    TextButton(onClick = { showSource = !showSource }) { Text(if (showSource) "출처 접기" else "기준 출처 보기") }
                    if (showSource) OutlinedTextField(source, { source = it }, label = { Text("출처 또는 측정 메모") })
                }
                item {
                    Text("이 화분의 흙 기준값", fontWeight = FontWeight.Bold)
                    Text("같은 깊이에서 마른 흙과 젖은 흙을 한 번씩 재세요.", style = MaterialTheme.typography.bodySmall)
                    if (remeasure != null) {
                        TextButton(onClick = remeasure, enabled = !measuring) {
                            Text(if (measuring) "흙 재는 중" else "흙 다시 재기")
                        }
                    }
                    Text(if (dryRawText.isBlank()) "마른 흙 아직 안 잼" else "마른 흙 기록됨")
                    Text(if (wetRawText.isBlank()) "젖은 흙 아직 안 잼" else "젖은 흙 기록됨")
                    if (measuredRaw == null) {
                        Text("유효한 값이 없어요. USB 연결과 측정 상태를 확인해 주세요.", style = MaterialTheme.typography.bodySmall)
                    }
                    Column {
                        TextButton(
                            onClick = { dryRawText = measuredRaw.orEmpty() },
                            enabled = measuredRaw != null,
                            modifier = Modifier.fillMaxWidth().testTag("copy_dry_soil"),
                        ) { Text("마른 흙에 넣기") }
                        TextButton(
                            onClick = { wetRawText = measuredRaw.orEmpty() },
                            enabled = measuredRaw != null,
                            modifier = Modifier.fillMaxWidth().testTag("copy_wet_soil"),
                        ) { Text("젖은 흙에 넣기") }
                    }
                    TextButton(onClick = { showRaw = !showRaw }) {
                        Text(if (showRaw) "센서 숫자 접기" else "센서 숫자 직접 입력")
                    }
                    if (showRaw) {
                        Text("센서 숫자 0~$soilMaximum", style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            OutlinedTextField(dryRawText, { dryRawText = it }, label = { Text("마른 흙") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(wetRawText, { wetRawText = it }, label = { Text("젖은 흙") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                    }
                    Text("목표 수분 범위(%)", style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedTextField(targetMoistLo, { targetMoistLo = it }, label = { Text("하한(%)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(targetMoistHi, { targetMoistHi = it }, label = { Text("상한(%)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                }
                SensorMetrics.forEach { (key, label) ->
                    item {
                        Text(label, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf("하한", "상한", "허용편차").forEachIndexed { index, title ->
                                OutlinedTextField(
                                    fields.getValue(key)[index],
                                    { text ->
                                        fields = fields + (key to fields.getValue(key).toMutableList().also { it[index] = text })
                                    },
                                    label = { Text(title) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
                item {
                    Text("토양 원시값은 같은 흙·삽입 조건에서 건조·습윤 교정 후 수분율(%)로 해석합니다. 미교정 시 보류됩니다. 광학은 현재 실측의 게인·노출·채널 조건을 기준과 함께 저장합니다.", style = MaterialTheme.typography.bodySmall)
                    Text("허용편차는 사용자가 정하는 여유 범위입니다. 센서 교정 오차를 자동 측정한 값이 아닙니다.", style = MaterialTheme.typography.bodySmall)
                    if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton({
                try {
                    val bands = fields.mapNotNull { (key, values) ->
                        if (values[0].isBlank() && values[1].isBlank()) null
                        else key to ReferenceBand(values[0].toDouble(), values[1].toDouble(), values[2].ifBlank { "0" }.toDouble())
                    }.toMap()
                    val soilCal = if (listOf(dryRawText, wetRawText, targetMoistLo, targetMoistHi).all { it.isBlank() }) null
                    else SoilCalibration(dryRawText.toDouble(), wetRawText.toDouble(), targetMoistLo.toDouble(), targetMoistHi.toDouble())
                    val needsRaw = soilCal != null || bands.keys.any { it == "soil_raw" || it == "optical_sum" }
                    require(!needsRaw || packet?.optString("mode") == "real")
                    val conditions = if ("optical_sum" in bands) packet?.let { SensorScoring.opticalConditions(it) } else null
                    require("optical_sum" !in bands || packet!!.getJSONObject("extensions").getJSONObject("optical").getBoolean("saturated").not())
                    val edited = profile.copy(
                        bands = bands,
                        context = context,
                        source = source,
                        opticalConditions = conditions,
                        soilAdcBits = if (soilCal != null || "soil_raw" in bands) packet!!.getJSONObject("readings").getInt("soil_adc_bits") else null,
                        soilCalibration = soilCal,
                    )
                    if (save(edited)) dismiss() else error = "기준을 저장하지 못했습니다. 범위·출처·측정 조건을 확인해 주세요."
                } catch (_: Exception) {
                    error = "흙과 빛의 기준을 저장하려면 먼저 실제로 측정해 주세요. 하한은 상한보다 작아야 합니다."
                }
            }) { Text("이 조건으로 기준 적용") }
        },
        dismissButton = { TextButton(dismiss) { Text("닫기") } },
    )
}

@Composable internal fun SensorAssessmentCard(raw: String?, measuredAt: String? = null) {
    if (raw == null) {
        Text("연결된 센서 기준 이탈 기록 없음 · 사진별 USB 실측과 기준 적용 후 표시됩니다.", style = MaterialTheme.typography.bodySmall, color = VisionColors.Muted)
        return
    }
    val assessment = remember(raw) { runCatching { JSONObject(raw) }.getOrNull() }
    if (assessment == null) {
        Text("센서 평가 기록을 읽을 수 없습니다.")
        return
    }
    val profile = assessment.getJSONObject("profile")
    var expanded by rememberSaveable(raw) { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = VisionColors.Mint)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("센서 기준 이탈 · 항목별 참고", fontWeight = FontWeight.Bold)
            Text(
                if (assessment.isNull("deviation_score")) "전체 평균 산정 보류 (기준 미설정·조건 부족)"
                else String.format(Locale.US, "항목 평균 이탈 %.1f / 100점 (참고)", assessment.getDouble("deviation_score")),
            )
            Text("${cropLabel(profile.getString("crop"))} · 평가 ${assessment.getInt("scored_count")} / 설정 ${assessment.getInt("configured_count")} / 전체 5항목")
            Text(profile.getString("context"), style = MaterialTheme.typography.bodySmall)
            if (measuredAt != null) Text("측정 수신: $measuredAt", style = MaterialTheme.typography.bodySmall)
            else if (assessment.has("sensor_received_at")) Text("측정 수신: ${assessment.getString("sensor_received_at")}", style = MaterialTheme.typography.bodySmall)
            TextButton({ expanded = !expanded }, contentPadding = PaddingValues(0.dp), modifier = Modifier.heightIn(min = 48.dp)) {
                Text(if (expanded) "기준·항목별 상세 접기" else "기준·항목별 상세 보기")
            }
            if (expanded) {
                val details = assessment.getJSONArray("details")
                for (index in 0 until details.length()) {
                    val detail = details.getJSONObject(index); val key = detail.getString("metric")
                    val label = SensorMetrics.find { it.first == key }!!.second
                    val status = when (detail.getString("status")) {
                        "SCORED" -> String.format(Locale.US, "값 %.2f · 기준 밖 편차 %.2f · %.1f점", detail.getDouble("value"), detail.getDouble("deviation"), detail.getDouble("score"))
                        "NO_REFERENCE" -> "기준 미설정 (보류)"
                        "REFERENCE_NOT_APPLIED" -> "기준 적용 필요 (보류)"
                        "MISSING" -> "미측정 (보류)"
                        "MOCK" -> "모의 자료 · 실측 점수 제외"
                        else -> "측정 오류·포화 또는 기준 측정조건 불일치 (보류)"
                    }
                    Text("$label: $status", style = MaterialTheme.typography.bodySmall)
                    profile.getJSONObject("bands").optJSONObject(key)?.let { band ->
                        Text(String.format(Locale.US, "기준 %.2f~%.2f · 허용편차 %.2f", band.getDouble("low"), band.getDouble("high"), band.getDouble("tolerance")), style = MaterialTheme.typography.bodySmall)
                    }
                }
                Text("설정된 기준까지의 거리를 계산한 참고 지표입니다. 학습된 센서 AI나 병해 확률이 아닙니다.", style = MaterialTheme.typography.bodySmall)
                Text("근거: ${profile.getString("source")}", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable internal fun CompositeIndexCard(raw: String?) {
    if (raw == null) {
        Text("기존 가중평균 지수 보류 · 단일 환경 이탈과 사진 변화는 위 점검 안내에서 확인하세요.", style = MaterialTheme.typography.bodySmall, color = VisionColors.Muted)
        return
    }
    val value = remember(raw) { JSONObject(raw) }
    var expanded by rememberSaveable(raw) { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = VisionColors.Cream)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("기존 가중평균 참고 지수 (보조)", fontWeight = FontWeight.Bold)
            Text(String.format(Locale.US, "%.1f / 100 · 단일 항목 이탈은 위 독립 분기를 우선 확인", value.getDouble("index")), style = MaterialTheme.typography.titleMedium)
            TextButton({ expanded = !expanded }, contentPadding = PaddingValues(0.dp)) {
                Text(if (expanded) "가중평균 산식 접기" else "가중평균 산식 보기")
            }
            if (expanded) {
                Text(
                    String.format(
                        Locale.US,
                        "사진 원시출력 %.1f × %.0f%% + 센서 이탈 %.1f × %.0f%%",
                        value.getDouble("photo_output") * 100,
                        value.getDouble("photo_weight") * 100,
                        value.getDouble("sensor_deviation"),
                        value.getDouble("sensor_weight") * 100,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text("센서 기준 적용 ${value.getInt("sensor_metrics_used")}/${value.getInt("sensor_metrics_available")}항목", style = MaterialTheme.typography.bodySmall)
                Text("사용자 가중평균 참고값이며 병해 확률·학습된 융합 AI가 아닙니다.", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
