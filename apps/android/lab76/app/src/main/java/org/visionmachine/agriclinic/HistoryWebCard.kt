package org.visionmachine.agriclinic

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.util.Locale

@Composable internal fun HistoryWebCard(record: RgbRecord, vm: RgbAnalysisViewModel, settings: () -> Unit) {
    val context = LocalContext.current
    val link = record.webLink
    var showDetails by remember(record.sha256, record.timestamp) { mutableStateOf(false) }
    val choose = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.publishHistory(record, uri)
    }
    val localOrigin = record.serverInspectionId == null
    val oldSource = if (localOrigin) "당시 기기 분석" else "당시 서버 분석"
    fun score(value: Double) = String.format(Locale.ROOT, "%.6f", value)
    HorizontalDivider()
    Text("검사 서버 연결", style = MaterialTheme.typography.titleMedium)
    if (link?.confirmed == true) {
        Text("서버에 저장된 사진을 다시 볼 수 있어요.")
        OutlinedButton({
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link.webUrl()))) }
                .onFailure { Toast.makeText(context, "브라우저를 열 수 없습니다. 연결 정보를 확인하세요.", Toast.LENGTH_LONG).show() }
        }) { Text("웹에서 열기") }
    }
    TextButton({ showDetails = !showDetails }) { Text(if (showDetails) "연결 정보 닫기" else "연결 정보 보기") }
    if (showDetails) {
        Text("$oldSource · 이상 원점수 " + score(record.abnormal.toDouble()))
        (link?.baseUrl ?: vm.historyDestination.takeIf { it.isNotBlank() })?.let {
            Text("받는 서버 $it", style = MaterialTheme.typography.bodySmall)
        }
        if (link?.confirmed == true) {
            Text("서버 이상 원점수 " + score(requireNotNull(link.remoteAbnormal)) +
                (link.createdAt?.let { "\n서버 저장 " + displayRecordTime(it) } ?: ""))
            Text("검사 ID " + link.id, style = MaterialTheme.typography.bodySmall)
            OutlinedButton({
                val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                manager.setPrimaryClip(ClipData.newPlainText("검사 ID", link.id))
                Toast.makeText(context, "검사 ID를 복사했습니다.", Toast.LENGTH_SHORT).show()
            }) { Text("검사 ID 복사") }
        }
    }
    if (vm.historyDestination.isBlank()) {
        if (link?.confirmed != true) {
            Text("내 검사 서버를 설정하면 이 기록 한 건을 연결할 수 있습니다.")
            OutlinedButton(settings, enabled = !vm.busy) { Text("분석 연결 설정") }
        }
    } else {
        if (link?.confirmed != true && localOrigin) Text("누르면 이 사진 원본 한 장을 보내 서버에서 다시 분석합니다. 기기의 당시 점수와 시간은 보존됩니다.")
        Button({ vm.publishHistory(record) }, enabled = !vm.busy, modifier = Modifier.fillMaxWidth()) {
            Text(if (link?.confirmed == true || !localOrigin) "서버 기록 다시 확인" else "이 원본을 내 서버에 저장")
        }
        if (link?.confirmed != true && localOrigin) {
            TextButton({ choose.launch(arrayOf("image/jpeg", "image/png")) }, enabled = !vm.busy) { Text("같은 원본 다시 선택해 저장") }
        }
    }
    if (vm.historyMessage.isNotBlank()) Text(vm.historyMessage, style = MaterialTheme.typography.bodySmall)
    HorizontalDivider()
}
