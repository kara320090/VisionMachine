package org.visionmachine.agriclinic

import android.content.Context
import android.net.Uri
import org.json.JSONObject
import java.io.FileNotFoundException
import java.util.UUID

/** No credentials, local results or URIs are copied into the browser link. */
data class HistoryWebLink(val baseUrl: String, val id: String, val sourceId: String,
    val remoteAbnormal: Double? = null, val createdAt: String? = null) {
    val confirmed get() = remoteAbnormal != null
    fun webUrl() = checkedServerUrl(baseUrl) + "/recheck#inspection=" + UUID.fromString(id)
    fun json() = JSONObject().put("base", baseUrl).put("id", id).put("source", sourceId)
        .put("abnormal", remoteAbnormal ?: JSONObject.NULL).put("created", createdAt ?: JSONObject.NULL)
    companion object {
        fun read(o: JSONObject) = HistoryWebLink(checkedServerUrl(o.getString("base")),
            UUID.fromString(o.getString("id")).toString(), UUID.fromString(o.getString("source")).toString(),
            o.optDouble("abnormal").takeIf { it.isFinite() && it in 0.0..1.0 },
            o.optString("created").takeUnless { o.isNull("created") || it.isBlank() })
    }
}

internal class HistoryActionError(message: String) : Exception(message)

internal class HistoryPublisher(private val context: Context) {
    private val history = RgbHistory(context)

    fun publish(record: RgbRecord, config: ServerConfig, picked: Uri? = null): List<RgbRecord> {
        val crop = record.cropCode?.takeIf { code -> CropChoices.any { it.first == code && code != "eggplant" } }
            ?: throw HistoryActionError("이전 기록에 지원 작물이 없습니다. 사진 분석에서 작물을 확인해 새 기록을 만드세요.")
        if (!Regex("[a-f0-9]{64}").matches(record.sha256))
            throw HistoryActionError("이전 기록의 원본 해시를 확인할 수 없습니다.")
        val base = checkedServerUrl(config.baseUrl)
        val saved = history.read().firstOrNull(record::sameAnalysis)
            ?: throw HistoryActionError("기기에서 이 기록을 찾을 수 없습니다.")
        val previous = saved.webLink
        if (previous != null && previous.baseUrl != base)
            throw HistoryActionError("처음 연결한 서버 설정으로 돌아가서 확인하세요.")
        val stable = UUID.nameUUIDFromBytes(("history-v1|" + saved.timestamp + "|" + saved.sha256 +
            "|" + crop + "|" + saved.sourceCaptureId.orEmpty()).toByteArray(Charsets.UTF_8))
        val source = saved.sourceCaptureId ?: UUID.nameUUIDFromBytes(("source|" + stable).toByteArray()).toString()
        val link = previous ?: HistoryWebLink(base, saved.serverInspectionId ?: stable.toString(), source)
        // Persist before any POST and recheck under the shared lock in case two screens race.
        fun remember(value: HistoryWebLink) = history.update { rows ->
            if (rows.none(record::sameAnalysis)) throw HistoryActionError("기기에서 이 기록을 찾을 수 없습니다.")
            rows.map { row -> if (!record.sameAnalysis(row)) row else {
                if (row.webLink?.let { it.baseUrl != base || it.id != link.id } == true)
                    throw HistoryActionError("기록이 다른 서버에 연결되었습니다. 다시 여세요.")
                if (row.webLink?.confirmed == true && !value.confirmed) row else row.copy(webLink = value)
            } }
        }
        val client = ServerRgbClient(context, config)
        val prior = lookupServerRgbResponse(config, link.id)
        val remote = if (prior != null) {
            val card = JSONObject(context.assets.open("vision_rgb_model.json").bufferedReader().use { it.readText() })
            parseServerRgbResponse(prior, link.id, link.sourceId, crop, record.sha256, card)
        } else {
            if (link.confirmed || record.serverInspectionId != null)
                throw HistoryActionError("인증한 서버에 이 검사 ID가 없습니다. 서버 주소와 본인 기기 자격을 확인하세요.")
            val original = picked ?: PhotoReferenceStore(context).all().find { it.inspectionId == link.sourceId }
                ?.photoUri?.let(Uri::parse) ?: throw HistoryActionError("원본 위치가 없습니다. 같은 원본을 다시 선택하세요.")
            val reference = CaptureRecord(link.sourceId, "unassigned", "unassigned", crop, original.toString(), "")
            try {
                client.publishHistoryOriginal(original, reference, record.sha256, link.id) { remember(link) }
            } catch (_: FileNotFoundException) {
                throw HistoryActionError("원본을 열 수 없습니다. 같은 원본을 다시 선택하세요.")
            } catch (_: SecurityException) {
                throw HistoryActionError("사진 접근 권한이 없습니다. 같은 원본을 다시 선택하세요.")
            }
        }
        return remember(link.copy(remoteAbnormal = remote.abnormal.toDouble(), createdAt = remote.createdAt))
    }
}
