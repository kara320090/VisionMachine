package org.visionmachine.agriclinic

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

@Composable fun ServerSettingsCard(vm: RgbAnalysisViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        StatusPill(
            if (!vm.serverMode) "기기 내 사진 분석 · ${vm.localModelMode.shortLabelKo}"
            else if (vm.serverConnected) "4090 서버 연결됨"
            else "4090 서버 자동 연결 대기",
            warning = vm.serverMode && !vm.serverConnected,
        )
        if (vm.serverMode) {
            Text("별도 설정 없이 연결합니다. 분석을 누르면 사진과 연결 센서 기록을 서버로 전송합니다.", style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(vm::useAutomaticServer, enabled = !vm.busy, modifier = Modifier.fillMaxWidth()) { Text("서버 연결 다시 확인") }
            TextButton(vm::useLocalModel, enabled = !vm.busy) { Text("기기에서 분석하기") }
        } else {
            Text("앱에 포함된 사진 분석 방식을 이 기기에서 바로 실행합니다.", style = MaterialTheme.typography.bodyMedium)
            LocalModelModeSelector(vm = vm, tagPrefix = "sheet_")
            OutlinedButton(vm::useAutomaticServer, enabled = !vm.busy, modifier = Modifier.fillMaxWidth()) { Text("4090 서버 자동 연결 사용") }
        }
    }
}

@Composable fun LocalModelModeSelector(vm: RgbAnalysisViewModel, tagPrefix: String = "") {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("기기 사진 분석 방식", style = MaterialTheme.typography.titleMedium)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            LocalModelMode.userSelectableGlobalModes().forEach { mode ->
                val selected = vm.localModelMode == mode
                FilterChip(
                    selected = selected,
                    onClick = { vm.selectLocalModelMode(mode) },
                    enabled = !vm.busy && !vm.cameraPending,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("${tagPrefix}mode_chip_${mode.id}"),
                    label = {
                        Text(
                            mode.shortLabelKo,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    },
                )
            }
        }
        Text(
            vm.localModelMode.plainDescriptionKo,
            style = MaterialTheme.typography.bodySmall,
            color = VisionColors.Muted,
        )
    }
}

@Composable fun PhotoOrganSelector(
    cropCode: String,
    selectedOrgan: PhotoOrgan,
    enabled: Boolean,
    onSelect: (PhotoOrgan) -> Unit,
    tagPrefix: String = "",
) {
    if (cropCode != "tomato") return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("토마토 촬영 부위 직접 선택", style = MaterialTheme.typography.titleMedium)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PhotoOrgan.entries.forEach { organ ->
                FilterChip(
                    selected = selectedOrgan == organ,
                    onClick = { onSelect(organ) },
                    enabled = enabled,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("${tagPrefix}organ_chip_${organ.id}"),
                    label = {
                        Text(
                            when (organ) {
                                PhotoOrgan.LEAF -> "잎"
                                PhotoOrgan.FRUIT -> "열매"
                                PhotoOrgan.UNSPECIFIED -> "미지정"
                            },
                            style = MaterialTheme.typography.labelMedium,
                        )
                    },
                )
            }
        }
        Text(
            selectedOrgan.descriptionKo,
            style = MaterialTheme.typography.bodySmall,
            color = VisionColors.Muted,
        )
    }
}
