package com.paceup.feature.metronome

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paceup.core.service.MetronomeState

const val MetronomeRoute = "metronome"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MetronomeScreen(
    onOpenSettings: () -> Unit,
    viewModel: MetronomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val volume by viewModel.volume.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("메트로놈") },
                actions = {
                    TextButton(onClick = onOpenSettings) { Text("⚙") }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
        ) {
            BeatPulse(pulseCount = state.pulseCount, isPlaying = state.isPlaying)

            Text(
                text = "${state.spm} spm",
                fontSize = 40.sp,
                fontWeight = FontWeight.Bold,
            )

            // +/− 미세 조정
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(onClick = { viewModel.nudgeSpm(-1) }) { Text("−") }
                OutlinedButton(onClick = { viewModel.nudgeSpm(+1) }) { Text("+") }
            }

            Slider(
                value = state.spm.toFloat(),
                onValueChange = { viewModel.setSpm(it.toInt()) },
                valueRange = MetronomeState.MIN_SPM.toFloat()..MetronomeState.MAX_SPM.toFloat(),
                modifier = Modifier.fillMaxWidth(),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FilledTonalButton(onClick = viewModel::tapTempo) { Text("탭 템포") }
                Button(onClick = viewModel::togglePlay) {
                    Text(if (state.isPlaying) "정지" else "시작")
                }
            }

            // 빠른 볼륨 조절(다른 영상/음악과 같이 들을 때).
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("볼륨", modifier = Modifier.weight(1f))
                    Text("${(volume * 100).toInt()}%")
                }
                Slider(
                    value = volume,
                    onValueChange = viewModel::setVolume,
                    valueRange = 0f..1f,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** 매 비트마다 살짝 커졌다 작아지는 원형 펄스. */
@Composable
private fun BeatPulse(pulseCount: Long, isPlaying: Boolean) {
    // pulseCount 가 바뀔 때마다 1.0 → (애니메이션) 펄스. 짝수/홀수로 목표값을 토글.
    val target = if (isPlaying && pulseCount % 2 == 0L) 1.15f else 1.0f
    val scale by animateFloatAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = 80),
        label = "beatPulse",
    )
    Spacer(
        modifier = Modifier
            .size(96.dp)
            .scale(scale)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary),
    )
}
