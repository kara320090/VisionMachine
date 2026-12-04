package org.visionmachine.agriclinic

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun AnalysisScreen(
    vm: RgbAnalysisViewModel,
    open: () -> Unit,
    save: () -> Unit,
    camera: () -> Unit,
    sensors: (String?) -> Unit,
    takePicture: (String, String) -> Unit,
    files: () -> Unit,
) {
    var page by rememberSaveable { mutableStateOf("photos") }
    var sheet by rememberSaveable { mutableStateOf<String?>(null) }
    var subject by rememberSaveable { mutableStateOf("") }
    var batch by rememberSaveable { mutableStateOf("") }
    var recordDetail by remember { mutableStateOf<RgbRecord?>(null) }
    BackHandler(page != "photos") { page = "photos" }

    Scaffold(
        Modifier.fillMaxSize().systemBarsPadding(),
        containerColor = VisionColors.Cream,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            Column {
                if (page == "photos" && vm.items.isNotEmpty()) {
                    Surface(color = Color.White, shadowElevation = 8.dp) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
                            Button(
                                { vm.analyze(true) },
                                enabled = vm.ready && !vm.busy && !vm.cameraPending,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                                shape = RoundedCornerShape(18.dp),
                            ) {
                                if (vm.busy && !vm.serverMode) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                                else Icon(VisionIcons.Spark, null, Modifier.size(20.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(if (vm.busy) "사진 확인 중…" else "선택 ${vm.items.size}장 모두 확인", Modifier.weight(1f))
                                Icon(VisionIcons.Arrow, null, Modifier.size(20.dp))
                            }
                        }
                    }
                }
                NavigationBar(containerColor = Color.White, tonalElevation = 0.dp, windowInsets = WindowInsets(0, 0, 0, 0)) {
                    NavigationBarItem(
                        selected = page == "photos",
                        onClick = { page = "photos" },
                        icon = { Icon(VisionIcons.Leaf, null) },
                        label = { Text("사진 확인") },
                    )
                    NavigationBarItem(
                        selected = false,
                        onClick = { sensors(null) },
                        icon = { Icon(VisionIcons.Sensor, null) },
                        label = { Text("환경 센서") },
                    )
                    NavigationBarItem(
                        selected = page == "history",
                        onClick = { page = "history" },
                        icon = { Icon(VisionIcons.History, null) },
                        label = { Text("점검 기록") },
                    )
                }
            }
        },
    ) { padding ->
        if (page == "photos") PhotoScreen(vm, Modifier.padding(padding), open, { takePicture(subject, batch) }, files, sensors, { sheet = it })
        else HistoryScreen(vm, Modifier.padding(padding), save, { vm.openHistory(it); recordDetail = it }, { page = "photos" })
    }
    if (sheet != null) {
        ModalBottomSheet(onDismissRequest = { sheet = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Color.White) {
            Column(
                Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState())
                    .padding(start = 24.dp, end = 24.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                when (sheet) {
                    "connection" -> {
                        Text("분석 연결", style = MaterialTheme.typography.titleLarge)
                        ServerSettingsCard(vm)
                        Text(vm.message, style = MaterialTheme.typography.bodySmall, color = VisionColors.Muted)
                    }
                    "options" -> {
                        Text("촬영·분석 옵션", style = MaterialTheme.typography.titleLarge)
                        Text("개체·묶음 ID", style = MaterialTheme.typography.titleMedium)
                        Text("새로 촬영하는 사진에 기록합니다. 비워 두면 미지정으로 저장합니다.", style = MaterialTheme.typography.bodySmall, color = VisionColors.Muted)
                        OutlinedTextField(
                            subject,
                            { subject = it },
                            enabled = !vm.busy && !vm.cameraPending,
                            label = { Text("개체 ID (선택)") },
                            supportingText = { Text("영문·숫자·_·- / 최대 80자") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            batch,
                            { batch = it },
                            enabled = !vm.busy && !vm.cameraPending,
                            label = { Text("묶음 ID (선택)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        HorizontalDivider(color = VisionColors.Line)
                        Text("보조 참고 지수 가중치", style = MaterialTheme.typography.titleMedium)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            StatusPill("사진 ${100 - (vm.sensorWeight * 100).roundToInt()}%")
                            StatusPill("센서 ${(vm.sensorWeight * 100).roundToInt()}%")
                        }
                        Slider(vm.sensorWeight, vm::changeSensorWeight, enabled = !vm.busy, onValueChangeFinished = vm::saveSensorWeight, steps = 9)
                        Text("우선 점검 대상은 4가지 환경 항목을 따로 살피는 안내에서 결정합니다.", style = MaterialTheme.typography.bodySmall, color = VisionColors.Muted)
                    }
                    else -> {
                        Text("비공개 연구 검증본 0.7.8 범위와 안내", style = MaterialTheme.typography.titleLarge)
                        Text("바질 · 청경채 · 오이 · 케일 · 상추 · 고추 · 로즈마리 · 토마토", style = MaterialTheme.typography.titleMedium)
                        Text("이 앱은 외부 공개·인터넷 배포용이 아닌 보고서 검증용 비공개 연구본 0.7.8입니다. 촬영 조건을 맞춘 8종 기본(균형) 방식과, 사용자가 토마토 잎을 직접 선택했을 때만 여는 토마토 잎 전용 경로, 오프라인 사진 전체 다시 확인, 4센서 우선 점검 안내를 함께 제공합니다.")
                        Text("가상기기 확인용 연구본이며 실물 스마트폰 속도·전력 측정이나 상용 배포가 아닙니다. 병명이나 섭취 안전을 확정하지 않으며, 대학 참고 지침은 자동 경보 기준으로 적용되지 않습니다.")
                        OutlinedButton(camera, enabled = !vm.busy, modifier = Modifier.fillMaxWidth()) { Text("기존 촬영·기록 화면 열기") }
                    }
                }
                FilledTonalButton({ sheet = null }, modifier = Modifier.fillMaxWidth()) { Text("확인") }
            }
        }
    }
    recordDetail?.let { selected ->
        val record = vm.records.find(selected::sameAnalysis) ?: selected
        ModalBottomSheet(onDismissRequest = { recordDetail = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Color.White) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("저장된 점검 결과", style = MaterialTheme.typography.titleLarge)
                Text("${record.cropCode?.let(::cropLabel) ?: "작물 미지정"} · ${displayRecordTime(record.timestamp)}", color = VisionColors.Muted)
                Text(record.name, style = MaterialTheme.typography.bodySmall)
                HistoryWebCard(record, vm) { recordDetail = null; sheet = "connection" }
                val historyUri = remember(record.sourceCaptureId, record.sha256, vm.items) { vm.resolvePhotoUri(record) }
                val historyOrgan = remember(record.organType, vm.selectedOrgan) {
                    record.organType?.let(PhotoOrgan::fromId) ?: vm.selectedOrgan
                }
                RgbResultContent(
                    record = record,
                    onRunFullViewRecheck = historyUri?.let { resolved -> { vm.runOfflineTwoViewRecheck(record, resolved) } },
                    rechecking = vm.reviewingFullView,
                    activeRecheckMode = vm.localModelMode,
                    selectedOrgan = historyOrgan,
                    onRunTomatoLeafSpecialist = historyUri?.let { resolved -> { vm.runTomatoLeafSpecialist(record, resolved, historyOrgan) } },
                    onRunTomatoFruitSpecialist = historyUri?.let { resolved -> { vm.runTomatoFruitSpecialist(record, resolved, historyOrgan) } },
                    reviewingTomatoLeaf = vm.reviewingTomatoLeaf,
                )
                FilledTonalButton({ recordDetail = null }, modifier = Modifier.fillMaxWidth()) { Text("닫기") }
            }
        }
    }
}

@Composable private fun PhotoScreen(
    vm: RgbAnalysisViewModel,
    modifier: Modifier,
    open: () -> Unit,
    takePicture: () -> Unit,
    files: () -> Unit,
    sensors: (String?) -> Unit,
    showSheet: (String) -> Unit,
) {
    val canAdd = !vm.busy && !vm.cameraPending && vm.items.size < 8
    val configuration = LocalConfiguration.current
    val showIllustration = configuration.screenWidthDp >= 360 && configuration.fontScale <= 1.15f
    val listState = rememberLazyListState()
    LaunchedEffect(vm.current?.timestamp) {
        if (vm.current != null) listState.animateScrollToItem(4)
    }
    LazyColumn(modifier.fillMaxSize().testTag("photo_screen_list"), state = listState, contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(VisionIcons.Leaf, null, Modifier.size(25.dp), tint = VisionColors.Forest)
                Column(Modifier.weight(1f).padding(start = 9.dp)) {
                    Text("비전머신", style = MaterialTheme.typography.titleMedium)
                    Text("우리 집 화분 점검", style = MaterialTheme.typography.bodySmall, color = VisionColors.Muted)
                }
                Surface(onClick = { showSheet("connection") }, shape = RoundedCornerShape(50), color = Color.White, modifier = Modifier.testTag("connection_status_pill")) {
                    Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.size(7.dp).background(if ((vm.serverMode && !vm.serverConnected) || (!vm.serverMode && !vm.ready)) VisionColors.Terra else VisionColors.Forest, CircleShape))
                        Text(if (!vm.serverMode) { if (vm.ready) "기기 분석" else "준비 중" } else if (vm.serverConnected) "서버 연결됨" else "서버 확인 필요", style = MaterialTheme.typography.labelMedium)
                        Icon(VisionIcons.Down, null, Modifier.size(14.dp))
                    }
                }
            }
        }
        if (vm.items.isEmpty()) item {
            Surface(shape = RoundedCornerShape(26.dp), color = VisionColors.Forest) {
                Row(Modifier.fillMaxWidth().padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("오늘의 작물 점검", color = Color.White, style = MaterialTheme.typography.headlineMedium)
                        Text("사진 변화와 4가지 환경 단서를 따로 보고 다음 행동을 안내해요.", color = Color(0xFFD7E5D7), style = MaterialTheme.typography.bodySmall)
                    }
                    if (showIllustration) Icon(VisionIcons.Leaf, null, Modifier.padding(start = 10.dp).size(68.dp), tint = VisionColors.Sage)
                }
            }
        }
        item {
            VisionCard {
                if (vm.items.isEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("작물과 사진 준비", style = MaterialTheme.typography.titleLarge)
                            Text("먼저 기르는 작물을 골라 주세요", color = VisionColors.Muted, style = MaterialTheme.typography.bodySmall)
                        }
                        IconButton({ showSheet("options") }) { Icon(VisionIcons.Tune, "촬영·분석 옵션") }
                    }
                    CropChooser(vm.defaultCrop, enabled = !vm.busy && !vm.cameraPending, choose = vm::chooseDefaultCrop)
                    PhotoOrganSelector(
                        cropCode = vm.defaultCrop,
                        selectedOrgan = vm.selectedOrgan,
                        enabled = !vm.busy && !vm.cameraPending,
                        onSelect = vm::chooseOrgan,
                    )
                    // Interactive 8-crop university reference guide card (p.168)
                    CropReferenceHelpCard(vm.defaultCrop, defaultExpanded = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CaptureAction("바로 촬영", "카메라 열기", VisionIcons.Camera, true, canAdd, Modifier.weight(1f), takePicture)
                        CaptureAction("사진 추가", "갤러리 열기", VisionIcons.Gallery, false, canAdd, Modifier.weight(1f), open)
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CropChooser(vm.defaultCrop, enabled = !vm.busy && !vm.cameraPending, modifier = Modifier.weight(1f), choose = vm::chooseDefaultCrop)
                        IconButton(takePicture, enabled = canAdd) { Icon(VisionIcons.Camera, "바로 촬영") }
                        IconButton(open, enabled = canAdd) { Icon(VisionIcons.Gallery, "사진 추가") }
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("한 번에 최대 8장", Modifier.weight(1f), color = VisionColors.Muted, style = MaterialTheme.typography.bodySmall)
                    TextButton(files, enabled = canAdd, contentPadding = PaddingValues(horizontal = 0.dp)) { Text("파일에서 추가", style = MaterialTheme.typography.labelMedium) }
                    if (vm.items.isNotEmpty()) IconButton({ showSheet("options") }) { Icon(VisionIcons.Tune, "촬영·분석 옵션") }
                }
                if (vm.cameraPending) OutlinedButton({ vm.completeCamera(true) }, enabled = !vm.busy, modifier = Modifier.fillMaxWidth()) { Text("미완료 촬영 복구·정리") }
            }
        }
        item {
            Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (vm.busy && !vm.serverMode) LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(vm.message, color = VisionColors.Muted, style = MaterialTheme.typography.bodySmall)
            }
        }
        if (vm.items.isNotEmpty()) {
            item {
                SectionHeading("선택한 사진", "${vm.items.size} / 8장 · 사진별로 결과를 확인하세요") {
                    TextButton(vm::clearSelection, enabled = !vm.busy && !vm.cameraPending) { Text("비우기") }
                }
                Spacer(Modifier.height(12.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(vm.items, key = { _, item -> item.reference.inspectionId }) { index, item ->
                        val active = index == vm.focusIndex
                        Surface(
                            onClick = { vm.focus(index) },
                            enabled = !vm.busy && !vm.cameraPending,
                            modifier = Modifier.semantics { selected = active; stateDescription = item.status },
                            shape = RoundedCornerShape(16.dp),
                            color = if (active) VisionColors.Forest else Color.White,
                            border = if (active) null else BorderStroke(1.dp, VisionColors.Line),
                        ) {
                            Column(Modifier.widthIn(min = 92.dp).padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("사진 ${"%02d".format(index + 1)}", color = if (active) Color.White else VisionColors.Ink, style = MaterialTheme.typography.titleMedium)
                                Text("${cropLabel(item.reference.cropCode)} · ${item.status}", color = if (active) Color(0xFFD7E5D7) else VisionColors.Muted, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
            item(key = "preview") {
                val focused = vm.items.getOrNull(vm.focusIndex)
                VisionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("사진 ${vm.focusIndex + 1}", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        focused?.let { StatusPill(it.status, it.error != null) }
                    }
                    Surface(shape = RoundedCornerShape(16.dp), color = VisionColors.Mint) {
                        Box(Modifier.fillMaxWidth().height(210.dp), contentAlignment = Alignment.Center) {
                            vm.preview?.let { Image(it.asImageBitmap(), "선택한 작물 사진", Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
                                ?: Icon(VisionIcons.Gallery, "사진 미리보기 없음", Modifier.size(36.dp), tint = VisionColors.Muted)
                        }
                    }
                    Text(vm.filename, style = MaterialTheme.typography.bodySmall, color = VisionColors.Muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    focused?.let { item ->
                        CropChooser(item.reference.cropCode, enabled = !vm.busy && !vm.cameraPending) { vm.changeCrop(vm.focusIndex, it) }
                        PhotoOrganSelector(
                            cropCode = item.reference.cropCode,
                            selectedOrgan = vm.selectedOrgan,
                            enabled = !vm.busy && !vm.cameraPending,
                            onSelect = vm::chooseOrgan,
                            tagPrefix = "preview_",
                        )
                        CropReferenceHelpCard(item.reference.cropCode, defaultExpanded = false)
                        if (item.error != null) Text(item.error, color = VisionColors.Terra, style = MaterialTheme.typography.bodyMedium)
                        vm.current?.let { rec ->
                            RgbResultContent(
                                record = rec,
                                onRunFullViewRecheck = { vm.runOfflineTwoViewRecheck(rec, item.uri) },
                                rechecking = vm.reviewingFullView,
                                activeRecheckMode = vm.localModelMode,
                                selectedOrgan = vm.selectedOrgan,
                                onRunTomatoLeafSpecialist = { vm.runTomatoLeafSpecialist(rec, item.uri, vm.selectedOrgan) },
                                onRunTomatoFruitSpecialist = { vm.runTomatoFruitSpecialist(rec, item.uri, vm.selectedOrgan) },
                                reviewingTomatoLeaf = vm.reviewingTomatoLeaf,
                            )
                        }
                        if (vm.current == null && item.error == null) Text("사진을 준비했어요. 아래 확인 버튼을 눌러 주세요.", color = VisionColors.Muted, style = MaterialTheme.typography.bodyMedium)
                        OutlinedButton({ sensors(item.reference.inspectionId) }, enabled = !vm.busy && !vm.cameraPending, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Icon(VisionIcons.Sensor, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("이 사진에 환경 센서 측정")
                        }
                        TextButton({ vm.analyze(false) }, enabled = vm.ready && !vm.busy && !vm.cameraPending, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("이 사진만 확인") }
                    }
                }
            }
        } else {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("작물 선택", "사진 추가", "점검 안내").forEachIndexed { index, text ->
                        if (index > 0) Icon(VisionIcons.Chevron, null, Modifier.size(14.dp), tint = VisionColors.Muted)
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("0${index + 1}", color = VisionColors.Forest, style = MaterialTheme.typography.titleMedium)
                            Text(text, color = VisionColors.Muted, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
        item {
            Text(
                if (vm.serverMode) "확인 시 사진과 연결 센서 기록을 서버로 보냅니다."
                else "사진은 외부로 보내지 않고 이 기기 안에서 바로 확인합니다.",
                color = VisionColors.Muted,
                style = MaterialTheme.typography.bodySmall,
            )
            TextButton({ showSheet("info") }, contentPadding = PaddingValues(horizontal = 0.dp)) { Text("연구 검증본 0.7.8 · 안내와 주의사항", style = MaterialTheme.typography.labelMedium) }
        }
    }
}

@Composable private fun CaptureAction(
    title: String,
    subtitle: String,
    icon: ImageVector,
    primary: Boolean,
    enabled: Boolean,
    modifier: Modifier,
    action: () -> Unit,
) {
    Surface(
        onClick = action,
        enabled = enabled,
        modifier = modifier,
        color = if (!enabled) VisionColors.Mint else if (primary) VisionColors.Forest else VisionColors.Cream,
        contentColor = if (!enabled) VisionColors.Muted else if (primary) Color.White else VisionColors.Forest,
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(Modifier.padding(vertical = 20.dp, horizontal = 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, null, Modifier.size(28.dp))
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable private fun HistoryScreen(
    vm: RgbAnalysisViewModel,
    modifier: Modifier,
    save: () -> Unit,
    details: (RgbRecord) -> Unit,
    start: () -> Unit,
) {
    var filter by rememberSaveable { mutableStateOf(false) }
    val records = vm.records.asReversed().filter { !filter || it.rawDecisionAbnormal }
    LazyColumn(modifier.fillMaxSize().testTag("history_screen_list"), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            SectionHeading("점검 기록", "화분의 변화를 차곡차곡 기록하세요") {
                IconButton(save, enabled = vm.records.isNotEmpty() && !vm.busy) { Icon(VisionIcons.Download, "전체 기록 CSV 저장") }
            }
        }
        item {
            Surface(shape = RoundedCornerShape(24.dp), color = VisionColors.Forest) {
                Row(Modifier.fillMaxWidth().padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("기기에 저장된 점검", color = VisionColors.Sage, style = MaterialTheme.typography.bodyMedium)
                        Text("${vm.records.size}건", color = Color.White, style = MaterialTheme.typography.headlineLarge)
                    }
                    Icon(VisionIcons.History, null, Modifier.size(42.dp), tint = VisionColors.Sage)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!filter, { filter = false }, label = { Text("전체") })
                FilterChip(filter, { filter = true }, label = { Text("이상 의심") })
            }
        }
        if (records.isEmpty()) item {
            VisionCard {
                Icon(VisionIcons.History, null, Modifier.align(Alignment.CenterHorizontally).padding(top = 16.dp).size(40.dp), tint = VisionColors.Muted)
                Text(if (filter) "이상 의심 기록이 없습니다" else "첫 번째 기록을 남겨보세요", Modifier.align(Alignment.CenterHorizontally), style = MaterialTheme.typography.titleMedium)
                Text(if (filter) "전체 탭에서 저장된 기록을 확인할 수 있어요." else "사진을 확인하면 결과가 이곳에 저장됩니다.", style = MaterialTheme.typography.bodySmall, color = VisionColors.Muted)
                OutlinedButton(if (filter) ({ filter = false }) else start, modifier = Modifier.fillMaxWidth()) { Text(if (filter) "전체 기록 보기" else "사진 확인하러 가기") }
            }
        }
        items(records) { record ->
            Surface(onClick = { details(record) }, color = Color.White, shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, VisionColors.Line)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(record.cropCode?.let(::cropLabel) ?: "작물 미지정", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        StatusPill(if (record.rawDecisionAbnormal) "사진 변화 있음" else "변화 적음", record.rawDecisionAbnormal)
                        Icon(VisionIcons.Chevron, null, Modifier.padding(start = 6.dp).size(16.dp), tint = VisionColors.Muted)
                    }
                    Text(record.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = VisionColors.Muted)
                    Text(
                        buildString {
                            append(record.plainModeBadgeKo)
                            if (record.conditionalReviewJson != null) append(" · 전체 다시 확인 완료")
                            if (record.tomatoLeafReviewJson != null) append(" · 토마토 부위 재확인 완료")
                            append(" · ")
                            append(displayRecordTime(record.timestamp))
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = VisionColors.Muted,
                    )
                }
            }
        }
        item { Text("최근 200건을 기기에 보관합니다. 기록을 누르면 사진 안내와 환경 점검 내용을 다시 볼 수 있습니다.", color = VisionColors.Muted, style = MaterialTheme.typography.bodySmall) }
    }
}

@Composable internal fun RgbResultContent(
    record: RgbRecord,
    onRunFullViewRecheck: (() -> Unit)? = null,
    rechecking: Boolean = false,
    activeRecheckMode: LocalModelMode = LocalModelMode.DEFAULT_SCHOOL_BALANCED,
    selectedOrgan: PhotoOrgan = PhotoOrgan.UNSPECIFIED,
    onRunTomatoLeafSpecialist: (() -> Unit)? = null,
    onRunTomatoFruitSpecialist: (() -> Unit)? = null,
    reviewingTomatoLeaf: Boolean = false,
) {
    var technical by rememberSaveable(record.sha256, record.timestamp) { mutableStateOf(false) }
    val display = remember(record.normal, record.abnormal, record.executionProvider, record.displayTemperature) {
        record.displayScore()
    }
    val abnormal = display.rawDecisionAbnormal
    val parsedReview = remember(record.conditionalReviewJson) {
        record.conditionalReviewJson?.let { runCatching { org.json.JSONObject(it) }.getOrNull() }
    }
    val parsedTomatoLeafReview = remember(record.tomatoLeafReviewJson) {
        record.tomatoLeafReviewJson?.let { runCatching { org.json.JSONObject(it) }.getOrNull() }
    }
    val effectiveFourChannelJson = remember(record.fourChannelJson, record.abnormal) {
        record.fourChannelJson ?: FourChannelBranching.evaluateAndroidPacket(
            packet = null,
            profile = null,
            photoPresent = true,
            photoValid = true,
            rawPhotoAbnormal = record.abnormal.toDouble(),
        ).json().toString()
    }

    Column(Modifier.testTag("rgb_result_content"), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        HorizontalDivider(color = VisionColors.Line)
        // Plain beginner photo verdict (ZERO ML jargon on main surface!)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("당시 사진 결과 · ${record.plainModeBadgeKo}", style = MaterialTheme.typography.labelMedium, color = VisionColors.Muted)
                Text(
                    if (abnormal) "사진에 변화가 보여요" else "사진에서는 뚜렷한 변화가 적어요",
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (abnormal) VisionColors.Terra else VisionColors.Forest,
                )
            }
            Icon(if (abnormal) VisionIcons.Leaf else VisionIcons.Check, null, Modifier.size(30.dp), tint = if (abnormal) VisionColors.Terra else VisionColors.Forest)
        }
        if (record.focusScore?.let(PhotoFocus::isLow) == true) {
            Text(PhotoFocus.warning, color = VisionColors.Terra, style = MaterialTheme.typography.titleMedium)
            Text(PhotoFocus.explanation, color = VisionColors.Ink, style = MaterialTheme.typography.bodySmall)
        }

        // Plain signal strength bars (driven by T=4 calibrated display score so extremes are softened, without exposing ML jargon!)
        PlainPercentBar("사진 안정 신호", display.calibratedNormal.toFloat(), VisionColors.Forest)
        PlainPercentBar("사진 변화 신호", display.calibratedAbnormal.toFloat(), VisionColors.Terra)
        Text(
            "사진 신호를 0~100으로 표시한 값이에요. 작물이 병에 걸릴 확률은 이 값으로 알 수 없어요.",
            style = MaterialTheme.typography.bodySmall,
            color = VisionColors.Muted,
        )

        // Offline conditional 2-view full-photo recheck ('사진 전체도 확인') — preserves original saved record intact!
        if (onRunFullViewRecheck != null) {
            FilledTonalButton(
                onClick = onRunFullViewRecheck,
                enabled = !rechecking,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("run_full_view_recheck_button"),
            ) {
                if (rechecking) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("사진 전체 확인 중…")
                } else {
                    Text("사진 전체도 확인 (${activeRecheckMode.shortLabelKo})")
                }
            }
            Text(
                "잎 가장자리나 열매가 잘 보이지 않으면 저장한 원본 전체를 오프라인으로 한 번 더 확인해요. 처음 저장한 기록은 바뀌지 않아요.",
                style = MaterialTheme.typography.bodySmall,
                color = VisionColors.Muted,
            )
        }

        if (parsedReview != null) {
            val triggered = parsedReview.optBoolean("second_view_triggered", false)
            val finalFlagged = parsedReview.optBoolean("final_flagged", abnormal)
            val reviewMode = LocalModelMode.fromId(parsedReview.optString("model_mode", LocalModelMode.DEFAULT_SCHOOL_BALANCED.id))
            val originalText = if (abnormal) "변화 있음" else "변화 적음"
            val changedVerdict = finalFlagged != abnormal
            Surface(
                Modifier.fillMaxWidth().testTag("conditional_review_box"),
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFFEEF5F8),
                border = BorderStroke(1.dp, Color(0xFF9AB9C9)),
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("사진 전체 다시 확인 · ${reviewMode.recordBadgeKo}", style = MaterialTheme.typography.labelMedium, color = Color(0xFF12394D))
                        StatusPill(
                            if (triggered) "가장자리까지 함께 봤어요" else "처음 본 부분에서 확인했어요",
                            warning = triggered,
                        )
                    }
                    Text(
                        if (finalFlagged) "다시 확인 결과: 사진에 변화가 보여요" else "다시 확인 결과: 사진에서는 뚜렷한 변화가 적어요",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (finalFlagged) VisionColors.Terra else VisionColors.Forest,
                    )
                    Text(
                        if (finalFlagged) {
                            "잎 앞뒷면과 흙 상태를 먼저 살펴보세요. 같은 화분의 빛과 온도도 함께 확인해 보세요."
                        } else {
                            "실물에 보이는 변화가 있으면 기록하세요. 흙이 얼마나 말랐는지와 창가의 빛도 확인해 보세요."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = VisionColors.Ink,
                    )
                    Text(
                        "처음 저장한 당시 결과($originalText · ${record.plainModeBadgeKo})와 원본 사진·센서 기록은 그대로 보존했어요." +
                            if (changedVerdict) " 전체 구도까지 함께 보니 안내 방향이 달라졌어요." else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = VisionColors.Muted,
                    )
                }
            }
        }

        // Explicit typed tomato leaf specialist route (ONLY for crop == "tomato" and explicit organ == LEAF)
        if (record.cropCode == "tomato" && onRunTomatoLeafSpecialist != null) {
            val leafAllowed = selectedOrgan == PhotoOrgan.LEAF
            FilledTonalButton(
                onClick = onRunTomatoLeafSpecialist,
                enabled = leafAllowed && !reviewingTomatoLeaf && !rechecking,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("run_tomato_leaf_specialist_button"),
            ) {
                if (reviewingTomatoLeaf) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("토마토 잎 전용 확인 중…")
                } else {
                    Text(if (leafAllowed) "토마토 잎 전용 확인" else "토마토 잎 선택 시 전용 확인 가능")
                }
            }
            Text(
                if (leafAllowed) {
                    "토마토 잎으로 직접 선택한 원본 사진만 전용 경로로 오프라인 확인해요. 처음 저장한 기본 기록과 센서 기록은 바뀌지 않아요."
                } else {
                    "위에서 촬영 부위를 '토마토 잎'으로 직접 고르면 토마토 잎 전용 경로를 따로 열 수 있어요. 열매 사진은 열매를 고른 뒤 전용으로 확인할 수 있어요."
                },
                style = MaterialTheme.typography.bodySmall,
                color = VisionColors.Muted,
            )
        }

        if (record.cropCode == "tomato" && selectedOrgan == PhotoOrgan.FRUIT && onRunTomatoFruitSpecialist != null) {
            FilledTonalButton(
                onClick = onRunTomatoFruitSpecialist,
                enabled = !reviewingTomatoLeaf && !rechecking,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("run_tomato_fruit_specialist_button"),
            ) {
                Text(if (reviewingTomatoLeaf) "토마토 열매 확인 중…" else "토마토 열매 전용 확인")
            }
        }

        if (parsedTomatoLeafReview != null) {
            val part = if (parsedTomatoLeafReview.optString("organ_type") == "fruit") "열매" else "잎"
            val leafTriggered = parsedTomatoLeafReview.optBoolean("second_view_triggered", false)
            val leafFlagged = parsedTomatoLeafReview.optBoolean("final_flagged", abnormal)
            Surface(
                Modifier.fillMaxWidth().testTag("tomato_leaf_review_box"),
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFFF1F7EE),
                border = BorderStroke(1.dp, Color(0xFF7CA77E)),
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("토마토 ${part} 전용 확인 · 별도 기록", style = MaterialTheme.typography.labelMedium, color = VisionColors.Forest)
                        StatusPill(
                            if (leafTriggered) "전체 사진까지 함께 봤어요" else "사진 중앙을 확인했어요",
                            warning = leafTriggered,
                        )
                    }
                    Text(
                        if (leafFlagged) "토마토 ${part}에 변화가 보여요" else "토마토 ${part}에 뚜렷한 변화가 적어요",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (leafFlagged) VisionColors.Terra else VisionColors.Forest,
                    )
                    Text(
                        "실제 ${part}의 표면과 같은 화분의 흙·빛·온습도를 함께 살펴보세요.",
                        style = MaterialTheme.typography.bodySmall,
                        color = VisionColors.Ink,
                    )
                    Text(
                        "처음 저장한 당시 결과(${record.plainModeBadgeKo})와 원본 사진·센서 기록은 그대로 보존했어요.",
                        style = MaterialTheme.typography.bodySmall,
                        color = VisionColors.Muted,
                    )
                }
            }
        }

        // Plain beginner 4-sensor branching & next actions card ("무엇을 먼저 확인하나요?")
        FourChannelBranchingCard(effectiveFourChannelJson)

        // Crop-specific visual symptom reference card
        CropGuidanceCard(record)

        // Technical calibration criteria, raw T=1 vs T=4 scores, 2-view breakdown, decoder/model SHA — COLLAPSED by default!
        OutlinedButton(
            onClick = { technical = !technical },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("score_technical_toggle"),
        ) {
            Text(if (technical) "점수 계산 기준 · 세부 정보 접기" else "점수 계산 기준 · 세부 정보 보기")
        }
        if (technical) {
            Surface(
                Modifier.fillMaxWidth().testTag("score_technical_details"),
                shape = RoundedCornerShape(14.dp),
                color = VisionColors.Cream,
                border = BorderStroke(1.dp, VisionColors.Line),
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("원값(T=1) · 보정표시값(T=4) 구별 기록", style = MaterialTheme.typography.labelLarge, color = VisionColors.Ink)
                    Text(
                        String.format(Locale.US, "%s: 정상 %.6f · 이상 %.6f (0.50 판정 기준)", display.rawSourceLabel, display.rawNormal, display.rawAbnormal),
                        style = MaterialTheme.typography.bodySmall,
                        color = VisionColors.Ink,
                    )
                    Text(
                        String.format(Locale.US, "표시용 보정 (T=%.0f · 검증 1,898장 선택): 정상 %.4f · 이상 %.4f", display.temperature, display.calibratedNormal, display.calibratedAbnormal),
                        style = MaterialTheme.typography.bodySmall,
                        color = VisionColors.Muted,
                    )
                    Text(
                        "0.50 원판정은 원시 모델 출력으로 유지하며, T=4 보정은 극단적 고확신 표시를 완화합니다. 병명 확정 확률이 아닙니다.",
                        style = MaterialTheme.typography.bodySmall,
                        color = VisionColors.Muted,
                    )
                    if (parsedReview != null) {
                        HorizontalDivider(color = VisionColors.Line)
                        val trig = parsedReview.optBoolean("second_view_triggered", false)
                        val s1 = parsedReview.optDouble("single_view_score", Double.NaN)
                        val s2 = if (parsedReview.isNull("second_view_score")) null else parsedReview.optDouble("second_view_score", Double.NaN).takeIf { it.isFinite() }
                        val sFinal = parsedReview.optDouble("final_score", Double.NaN)
                        val passes = parsedReview.optInt("passes", 1)
                        val revMs = parsedReview.optLong("elapsed_ms", 0L)
                        val revModeId = parsedReview.optString("model_mode", "")
                        val revSha = parsedReview.optString("model_sha256", "")
                        val t1Sha = parsedReview.optString("single_tensor_sha256", "")
                        val t2Sha = parsedReview.optString("second_tensor_sha256", "").takeUnless { parsedReview.isNull("second_tensor_sha256") || it.isBlank() }
                        Text("조건부 2시야 다시 확인 기록 (원본 1차 기록 보존)", style = MaterialTheme.typography.labelLarge, color = VisionColors.Ink)
                        Text(
                            String.format(
                                Locale.US,
                                "단일 시야 %.6f | 전체 시야 %s | 최종 점수 %.6f (0.50 기준 · %d회 · %dms)",
                                s1,
                                s2?.let { String.format(Locale.US, "%.6f", it) } ?: "생략됨(1회 유지)",
                                sFinal,
                                passes,
                                revMs,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = VisionColors.Ink,
                        )
                        Text(
                            "재검토 모드 $revModeId · 2시야 실행=${if (trig) "예" else "아니오"} · 정책 ${parsedReview.optString("policy", LocalRgbEngine.CONDITIONAL_2VIEW_POLICY)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = VisionColors.Muted,
                        )
                        if (revSha.isNotBlank()) Text("재검토 모델 SHA-256 $revSha", style = MaterialTheme.typography.bodySmall)
                        if (t1Sha.isNotBlank()) Text("중앙 텐서 SHA-256 $t1Sha", style = MaterialTheme.typography.bodySmall)
                        if (t2Sha != null) Text("전체 텐서 SHA-256 $t2Sha", style = MaterialTheme.typography.bodySmall)
                    }
                    if (parsedTomatoLeafReview != null) {
                        HorizontalDivider(color = VisionColors.Line)
                        val trig = parsedTomatoLeafReview.optBoolean("second_view_triggered", false)
                        val s1 = parsedTomatoLeafReview.optDouble("single_view_score", Double.NaN)
                        val s2 = if (parsedTomatoLeafReview.isNull("second_view_score")) null else parsedTomatoLeafReview.optDouble("second_view_score", Double.NaN).takeIf { it.isFinite() }
                        val sFinal = parsedTomatoLeafReview.optDouble("final_score", Double.NaN)
                        val passes = parsedTomatoLeafReview.optInt("passes", 1)
                        val revMs = parsedTomatoLeafReview.optLong("elapsed_ms", 0L)
                        val revModeId = parsedTomatoLeafReview.optString("model_mode", LocalModelMode.TOMATO_LEAF_SEED2026.id)
                        val revVersion = parsedTomatoLeafReview.optString("model_version", "")
                        val revSha = parsedTomatoLeafReview.optString("model_sha256", "")
                        val t1Sha = parsedTomatoLeafReview.optString("single_tensor_sha256", "")
                        val t2Sha = parsedTomatoLeafReview.optString("second_tensor_sha256", "").takeUnless { parsedTomatoLeafReview.isNull("second_tensor_sha256") || it.isBlank() }
                        Text("토마토 잎 전용 경로 기록 (별도 검증 경로 · 원본 보존)", style = MaterialTheme.typography.labelLarge, color = VisionColors.Ink)
                        Text(
                            String.format(
                                Locale.US,
                                "단일 시야 %.6f | 전체 시야 %s | 최종 점수 %.6f (0.50 기준 · %d회 · %dms)",
                                s1,
                                s2?.let { String.format(Locale.US, "%.6f", it) } ?: "생략됨(1회 유지)",
                                sFinal,
                                passes,
                                revMs,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = VisionColors.Ink,
                        )
                        Text(
                            "경로 모드 $revModeId · 입력 부위 organ=${parsedTomatoLeafReview.optString("organ_type", "leaf")} · 2시야 실행=${if (trig) "예" else "아니오"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = VisionColors.Muted,
                        )
                        if (revVersion.isNotBlank()) Text("잎 전용 모델 $revVersion", style = MaterialTheme.typography.bodySmall)
                        if (revSha.isNotBlank()) Text("잎 전용 모델 SHA-256 $revSha", style = MaterialTheme.typography.bodySmall)
                        if (t1Sha.isNotBlank()) Text("잎 중앙 텐서 SHA-256 $t1Sha", style = MaterialTheme.typography.bodySmall)
                        if (t2Sha != null) Text("잎 전체 텐서 SHA-256 $t2Sha", style = MaterialTheme.typography.bodySmall)
                    }
                    HorizontalDivider(color = VisionColors.Line)
                    Text(
                        when {
                            record.executionProvider == "CUDAExecutionProvider" -> "4090 서버 GPU 원시 출력 (표시만 T=4 보정)"
                            record.modelMode == LocalModelMode.TOMATO_LEAF_SEED2026.id -> "기기 내 토마토 잎 전용 FP32 ONNX (r35 seed2026) + 공통 JPEG 디코더(stb_image JNI)"
                            record.modelMode == LocalModelMode.LIGHTWEIGHT_QAT.id -> "기기 내 경량(시험) QAT INT8 ONNX (64/82 연산) + 공통 JPEG 디코더(stb_image JNI)"
                            else -> "기기 내 기본(균형) FP32 ONNX (r38 school balanced seed42) + 공통 JPEG 디코더(stb_image JNI)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text("처리 ${record.millis}ms · ${displayRecordTime(record.timestamp, "yyyy.MM.dd HH:mm:ss")}", style = MaterialTheme.typography.bodySmall)
                    record.focusScore?.let {
                        Text("선명도 %.2f · 안내 기준 %.2f 미만".format(Locale.US, it, PhotoFocus.threshold), style = MaterialTheme.typography.bodySmall)
                    }
                    Text("모델 ${record.model}", style = MaterialTheme.typography.bodySmall)
                    record.modelSha256?.let { Text("모델 SHA-256 $it", style = MaterialTheme.typography.bodySmall) }
                    record.decoderUsed?.let { Text("디코더 $it", style = MaterialTheme.typography.bodySmall) }
                    record.serverInspectionId?.let { Text("서버 검사 ID $it", style = MaterialTheme.typography.bodySmall) }
                    Text("사진 SHA-256 ${record.sha256}", style = MaterialTheme.typography.bodySmall)
                    SensorAssessmentCard(record.sensorAssessmentJson)
                    CompositeIndexCard(record.compositeJson)
                }
            }
        }
    }
}

@Composable private fun PlainPercentBar(label: String, value: Float, color: Color) {
    val pct = (value.coerceIn(0f, 1f) * 100f).roundToInt()
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text("${pct}/100", style = MaterialTheme.typography.labelMedium, color = color)
        }
        LinearProgressIndicator(progress = { value.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(6.dp), color = color, trackColor = VisionColors.Mint)
    }
}
