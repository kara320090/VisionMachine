package org.visionmachine.agriclinic

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp

internal data class UniversitySourceLink(val label: String, val url: String)

/**
 * Verified 8-crop university reference guide (report p.168 & r33/references/verified_sources.json).
 * Reference reading ONLY: NEVER used as automatic alarm thresholds or pot-specific soil calibration.
 */
internal data class CropReferenceGuide(
    val cropCode: String,
    val cropNameKo: String,
    val temperatureAndStage: String,
    val soilAndWaterNote: String,
    val lightAndWindowNote: String,
    val beginnerCheckNote: String,
    val sources: List<UniversitySourceLink>,
)

internal object CropReferenceCatalog {
    val supportedEightCropCodes: List<String> = listOf(
        "basil", "bok_choy", "cucumber", "kale", "lettuce", "pepper", "rosemary", "tomato",
    )

    private val guides: Map<String, CropReferenceGuide> = listOf(
        CropReferenceGuide(
            cropCode = "basil",
            cropNameKo = "바질",
            temperatureAndStage = "온실 허브 일반 주간 21.1~23.9°C (야간 15.6°C 참고)",
            soilAndWaterNote = "흙이 고르게 촉촉한지 확인하세요. 로즈마리와 달리 건조에 약합니다.",
            lightAndWindowNote = "창가의 실제 직사광 시간(하루 6시간 이상 권장, 반그늘 2~6시간 허용)을 확인하세요.",
            beginnerCheckNote = "창가의 실제 직사광 시간과 흙이 고르게 촉촉한지 함께 확인합니다.",
            sources = listOf(
                UniversitySourceLink("UConn 온실 허브 지침", "https://ipm.cahnr.uconn.edu/herbs-greenhouse/"),
                UniversitySourceLink("NC State 바질 원문", "https://plants.ces.ncsu.edu/plants/ocimum-basilicum/"),
            ),
        ),
        CropReferenceGuide(
            cropCode = "bok_choy",
            cropNameKo = "청경채",
            temperatureAndStage = "발아 10.0~26.7°C · 유묘가 장기간 찬 밤(10°C 미만)에 노출되면 추대 위험",
            soilAndWaterNote = "물 주는 간격이 들쭉날쭉하지 않게 고르게 촉촉한 흙과 배수를 확인하세요.",
            lightAndWindowNote = "한여름 오후의 강한 볕은 가볍게 가려 주고(반그늘 2~6시간 허용) 추대를 줄이세요.",
            beginnerCheckNote = "물 주는 간격과 한여름 오후의 강한 볕을 함께 확인합니다.",
            sources = listOf(
                UniversitySourceLink("Cornell 청경채 재배 지침", "https://www.gardening.cornell.edu/homegardening/scene0bdf.html"),
                UniversitySourceLink("NC State 청경채 원문", "https://plants.ces.ncsu.edu/plants/brassica-rapa-chinensis-group/"),
            ),
        ),
        CropReferenceGuide(
            cropCode = "cucumber",
            cropNameKo = "오이",
            temperatureAndStage = "온실 생육 주간 26.7~29.4°C, 야간 18.3~23.9°C",
            soilAndWaterNote = "착과·열매 비대기에 흙이 바짝 마르지 않도록 고르게 물주기를 확인하세요.",
            lightAndWindowNote = "충분한 햇볕을 확보하되 한낮 과열과 고온 노출을 함께 살피세요.",
            beginnerCheckNote = "어린 열매가 누레지면 흙 상태와 고온 노출을 함께 살핍니다.",
            sources = listOf(
                UniversitySourceLink("NMSU 온실 채소 지침", "https://pubs.nmsu.edu/_circulars/CR556/index.html"),
                UniversitySourceLink("Utah State 오이 원문", "https://extension.usu.edu/yardandgarden/research/cucumber-in-the-garden"),
            ),
        ),
        CropReferenceGuide(
            cropCode = "kale",
            cropNameKo = "케일",
            temperatureAndStage = "발아 7.2~29.4°C (이 범위는 발아 조건 · 서늘한 생육 선호)",
            soilAndWaterNote = "흙 수분 변동이 심하면 잎이 질겨질 수 있어 배수와 일정한 습기를 확인하세요.",
            lightAndWindowNote = "서늘한 계절에는 볕을 확보하고 더운 시기에는 가벼운 그늘을 고려하세요.",
            beginnerCheckNote = "서늘한 계절에는 볕을 확보하고 더운 시기에는 가벼운 그늘을 고려합니다.",
            sources = listOf(
                UniversitySourceLink("Cornell 케일 재배 지침", "https://www.gardening.cornell.edu/homegardening/scene57dc.html"),
                UniversitySourceLink("Utah State 케일 원문", "https://extension.usu.edu/yardandgarden/research/kale-in-the-garden"),
            ),
        ),
        CropReferenceGuide(
            cropCode = "lettuce",
            cropNameKo = "상추",
            temperatureAndStage = "온실 생육 주간 15.6~18.3°C, 야간 10.0~12.8°C",
            soilAndWaterNote = "뿌리가 얕아 더운 날 흙이 계속 마르는지 자주 확인하세요.",
            lightAndWindowNote = "발아·육묘·본생육의 광량 기준은 서로 다르며, 더운 날엔 가벼운 그늘이 유리합니다.",
            beginnerCheckNote = "더운 날 흙이 계속 마르는지 확인하고 생육 단계별 빛 조건을 구별합니다.",
            sources = listOf(
                UniversitySourceLink("NMSU 온실 채소 지침", "https://pubs.nmsu.edu/_circulars/CR556/index.html"),
                UniversitySourceLink("Cornell 상추 재배 지침", "https://www.gardening.cornell.edu/homegardening/scene9aa6.html"),
            ),
        ),
        CropReferenceGuide(
            cropCode = "pepper",
            cropNameKo = "고추",
            temperatureAndStage = "실내 육묘 주간 약 21.1°C, 야간 약 18.3°C",
            soilAndWaterNote = "꽃·열매 단계에는 과습·건조 변동이 커지지 않도록 물주기 간격을 기록하세요.",
            lightAndWindowNote = "충분한 직사광이 필요하며 빛이 약하면 웃자람과 착과 저하가 생길 수 있습니다.",
            beginnerCheckNote = "꽃·열매 단계에는 야간 온도와 물주기 변동도 함께 기록합니다.",
            sources = listOf(
                UniversitySourceLink("Cornell 고추 재배 지침", "https://www.gardening.cornell.edu/homegardening/scene9c8a.html"),
                UniversitySourceLink("Utah State 고추 원문", "https://extension.usu.edu/yardandgarden/research/peppers-in-the-garden"),
            ),
        ),
        CropReferenceGuide(
            cropCode = "rosemary",
            cropNameKo = "로즈마리",
            temperatureAndStage = "온실 허브 일반 주간 21.1~23.9°C (야간 15.6°C 참고)",
            soilAndWaterNote = "화분 배수를 먼저 확인하고 약간 건조하게 관리하세요. 바질과 같은 물주기 기준을 적용하지 않습니다.",
            lightAndWindowNote = "하루 6시간 이상 볕이 드는 자리와 실내 통풍을 함께 확인하세요.",
            beginnerCheckNote = "볕이 드는 시간과 화분의 배수를 확인하며, 바질과 같은 물주기 기준을 쓰지 않습니다.",
            sources = listOf(
                UniversitySourceLink("UConn 온실 허브 지침", "https://ipm.cahnr.uconn.edu/herbs-greenhouse/"),
                UniversitySourceLink("NC State 로즈마리 원문", "https://plants.ces.ncsu.edu/plants/salvia-rosmarinus/"),
            ),
        ),
        CropReferenceGuide(
            cropCode = "tomato",
            cropNameKo = "토마토",
            temperatureAndStage = "온실 초기 저온 처리 이후 주간 21.1~23.9°C, 야간 15.6~16.7°C",
            soilAndWaterNote = "화분이 마르는 양상과 물주기 간격을 함께 기록해 급격한 건조·과습을 피하세요.",
            lightAndWindowNote = "창가의 직사광 시간을 기록하세요. 실내 창가는 빛이 부족할 수 있어 자리·보조등을 점검합니다.",
            beginnerCheckNote = "창가의 빛과 화분이 마르는 양상을 함께 기록합니다.",
            sources = listOf(
                UniversitySourceLink("NMSU 온실 채소 지침", "https://pubs.nmsu.edu/_circulars/CR556/index.html"),
                UniversitySourceLink("Utah State 토마토 원문", "https://extension.usu.edu/yardandgarden/research/tomatoes-in-the-garden"),
            ),
        ),
    ).associateBy { it.cropCode }

    fun forCrop(cropCode: String?): CropReferenceGuide? = when (cropCode) {
        "cherry_tomato" -> guides["tomato"]
        else -> guides[cropCode]
    }
}

@Composable
internal fun CropReferenceHelpCard(
    cropCode: String?,
    modifier: Modifier = Modifier,
    defaultExpanded: Boolean = true,
) {
    val guide = remember(cropCode) { CropReferenceCatalog.forCrop(cropCode) } ?: return
    var expanded by rememberSaveable(guide.cropCode) { mutableStateOf(defaultExpanded) }

    Surface(
        modifier.fillMaxWidth().testTag("crop_help_card_${guide.cropCode}"),
        shape = RoundedCornerShape(16.dp),
        color = VisionColors.Mint,
        border = BorderStroke(1.dp, VisionColors.Line),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${guide.cropNameKo} 재배 참고 도움말", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = VisionColors.Forest)
                    Text("생육 단계·창가 환경 참고 (자동 경보 아님)", style = MaterialTheme.typography.bodySmall, color = VisionColors.Muted)
                }
                TextButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("crop_help_toggle_${guide.cropCode}"),
                ) {
                    Text(if (expanded) "접기" else "펼치기")
                }
            }
            if (expanded) {
                Text("• 참고 온도·단계: ${guide.temperatureAndStage}", style = MaterialTheme.typography.bodySmall, color = VisionColors.Ink)
                Text("• 흙·물주기: ${guide.soilAndWaterNote}", style = MaterialTheme.typography.bodySmall, color = VisionColors.Ink)
                Text("• 빛·창가 환경: ${guide.lightAndWindowNote}", style = MaterialTheme.typography.bodySmall, color = VisionColors.Ink)
                Text("• 함께 살필 점: ${guide.beginnerCheckNote}", style = MaterialTheme.typography.bodySmall, color = VisionColors.Forest, fontWeight = FontWeight.Medium)
                HorizontalDivider(color = VisionColors.Line)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    guide.sources.forEach { src ->
                        Text(
                            buildAnnotatedString {
                                withLink(LinkAnnotation.Url(src.url)) {
                                    append("대학 원문 보기 · ${src.label}")
                                }
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = VisionColors.Forest,
                            textDecoration = TextDecoration.Underline,
                        )
                    }
                }
                Text(
                    "대학 재배 지침 참고 정보입니다. 이 숫자를 내 화분의 토양 교정값이나 빛·잎 온도 자동 경보 기준으로 그대로 적용하지 않습니다.",
                    style = MaterialTheme.typography.bodySmall,
                    color = VisionColors.Muted,
                )
            }
        }
    }
}
