package com.paceup.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paceup.core.database.settings.TimeDisplay

const val SettingsRoute = "settings"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("설정") },
                navigationIcon = { TextButton(onClick = onBack) { Text("뒤로") } },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            SettingSection("카운트다운 길이") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(3, 5, 10).forEach { sec ->
                        FilterChip(
                            selected = prefs.countdownSec == sec,
                            onClick = { viewModel.setCountdown(sec) },
                            label = { Text("${sec}초") },
                        )
                    }
                }
            }

            SettingSection("현재 구간 시간 표시") {
                TimeDisplayChips(
                    selected = prefs.segmentTimeDisplay,
                    onSelect = viewModel::setSegmentDisplay,
                )
            }

            SettingSection("전체 시간 표시") {
                TimeDisplayChips(
                    selected = prefs.overallTimeDisplay,
                    onSelect = viewModel::setOverallDisplay,
                )
            }

            SettingSection("소리 볼륨") {
                VolumeRow(
                    label = "메트로놈",
                    volume = prefs.metronomeVolume,
                    onVolume = viewModel::setMetronomeVolume,
                    onPreview = viewModel::previewClick,
                )
                VolumeRow(
                    label = "페이스 알림음",
                    volume = prefs.paceCueVolume,
                    onVolume = viewModel::setPaceCueVolume,
                    onPreview = viewModel::previewPaceCue,
                )
            }

            Text(
                text = "덕킹(음악 볼륨 자동 낮춤)은 알림음이 울리는 순간 자동 적용됩니다.\n" +
                    "팔레트(페이스↔색) 관리는 라이브러리 ⋮ 메뉴 또는 트레이닝 편집 화면에 있습니다.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun VolumeRow(
    label: String,
    volume: Float,
    onVolume: (Float) -> Unit,
    onPreview: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, modifier = Modifier.weight(1f))
            Text("${(volume * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = onPreview) { Text("미리듣기") }
        }
        Slider(
            value = volume,
            onValueChange = onVolume,
            valueRange = 0f..1f,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun TimeDisplayChips(
    selected: TimeDisplay,
    onSelect: (TimeDisplay) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = selected == TimeDisplay.REMAINING,
            onClick = { onSelect(TimeDisplay.REMAINING) },
            label = { Text("남음") },
        )
        FilterChip(
            selected = selected == TimeDisplay.ELAPSED,
            onClick = { onSelect(TimeDisplay.ELAPSED) },
            label = { Text("경과") },
        )
    }
}

@Composable
private fun SettingSection(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        content()
    }
}
