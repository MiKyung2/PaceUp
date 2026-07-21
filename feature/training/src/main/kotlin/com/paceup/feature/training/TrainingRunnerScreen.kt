package com.paceup.feature.training

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paceup.core.database.settings.TimeDisplay
import com.paceup.core.model.formatClock
import com.paceup.core.model.formatPace
import com.paceup.core.service.RunSegment
import com.paceup.core.service.RunStatus
import com.paceup.core.service.TrainingRunState

const val RunnerRoute = "training_runner"

@Composable
fun TrainingRunnerScreen(
    onBack: () -> Unit,
    viewModel: TrainingRunnerViewModel = hiltViewModel(),
) {
    val run by viewModel.runState.collectAsStateWithLifecycle()
    val setup by viewModel.setup.collectAsStateWithLifecycle()
    val metronome by viewModel.metronomeState.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()

    // 실행 중 상태(엔진)가 준비 화면(setup)보다 우선한다. 미니 바로 복귀할 때
    // 빈 인자로 들어와도(setup.notFound) 진행 중인 실행 화면이 그려지도록 한다.
    when {
        run.status == RunStatus.COUNTDOWN -> CountdownContent(run.countdownRemainingSec)
        run.status == RunStatus.RUNNING || run.status == RunStatus.PAUSED -> RunningContent(
            run = run,
            segmentDisplay = prefs.segmentTimeDisplay,
            overallDisplay = prefs.overallTimeDisplay,
            metronomeSpm = metronome.spm,
            metronomeOn = metronome.isPlaying,
            isPractice = run.planDate.isBlank(),
            onMinimize = onBack,
            onPauseResume = viewModel::pauseResume,
            onSkip = viewModel::skip,
            onStop = {
                viewModel.stop()
                onBack()
            },
            onToggleMetronome = viewModel::toggleMetronome,
            onNudgeMetronome = viewModel::nudgeMetronome,
        )
        run.status == RunStatus.FINISHED -> FinishedContent(
            name = run.trainingName,
            totalSec = run.totalSec,
            // 스킵으로 건너뛴 시간을 뺀 실제 수행 시간(성공률과 스킵 표기가 어긋나지 않게).
            elapsedSec = run.performedSec,
            segmentCount = run.segments.size,
            skippedSegmentNumbers = run.skippedSegmentNumbers,
            onDone = {
                viewModel.stop()
                onBack()
            },
        )
        setup.notFound -> CenteredMessage("트레이닝을 찾을 수 없습니다", onBack)
        !setup.loaded -> CenteredMessage("불러오는 중…", onBack)
        else -> SetupContent(
            name = setup.name,
            segmentCount = setup.segments.size,
            totalSec = setup.totalSec,
            onStart = viewModel::start,
            onBack = onBack,
        )
    }
}

@Composable
private fun SetupContent(
    name: String,
    segmentCount: Int,
    totalSec: Int,
    onStart: () -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
    ) {
        Text(name, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("총 ${formatClock(totalSec)} · 구간 ${segmentCount}개")
        Button(onClick = onStart) { Text("시작") }
        OutlinedButton(onClick = onBack) { Text("뒤로") }
    }
}

@Composable
private fun CountdownContent(remaining: Int) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("시작까지", fontSize = 20.sp)
            Text("$remaining", fontSize = 96.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RunningContent(
    run: TrainingRunState,
    segmentDisplay: TimeDisplay,
    overallDisplay: TimeDisplay,
    metronomeSpm: Int,
    metronomeOn: Boolean,
    isPractice: Boolean,
    onMinimize: () -> Unit,
    onPauseResume: () -> Unit,
    onSkip: () -> Unit,
    onStop: () -> Unit,
    onToggleMetronome: () -> Unit,
    onNudgeMetronome: (Int) -> Unit,
) {
    val current = run.currentSegment
    val paused = run.status == RunStatus.PAUSED
    val fraction = if (run.totalSec > 0) run.elapsedTotalSec.toFloat() / run.totalSec else 0f

    val segmentDuration = current?.durationSec ?: 0
    val segmentBigSec = when (segmentDisplay) {
        TimeDisplay.REMAINING -> run.remainingInSegmentSec
        TimeDisplay.ELAPSED -> (segmentDuration - run.remainingInSegmentSec).coerceAtLeast(0)
    }
    val overallLabel = when (overallDisplay) {
        TimeDisplay.ELAPSED -> "경과 ${formatClock(run.elapsedTotalSec)} / ${formatClock(run.totalSec)}"
        TimeDisplay.REMAINING ->
            "남음 ${formatClock((run.totalSec - run.elapsedTotalSec).coerceAtLeast(0))} / ${formatClock(run.totalSec)}"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // 상단: 연습(기록 안 됨) 표시 + 최소화(실행은 계속, 미니 바로 복귀 가능).
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isPractice) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "연습 · 기록 안 됨",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onMinimize) { Text("최소화") }
        }

        // 현재 구간(가장 큰 정보): 색 배경 + 남은시간.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(current?.colorArgb ?: 0xFF9E9E9E.toInt()))
                .padding(24.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "${run.currentIndex + 1}/${run.segments.size} · ${current?.label ?: "구간"}",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(12.dp))
                // 현재 페이스(큰 숫자) — 달리는 중 가장 자주 보는 정보.
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = formatPace(current?.paceSecPerKm),
                        color = Color.White,
                        fontSize = 60.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = " /km",
                        color = Color.White,
                        fontSize = 22.sp,
                        modifier = Modifier.padding(bottom = 10.dp),
                    )
                }
                Spacer(Modifier.height(12.dp))
                // 남은/경과 시간(큰 숫자) — 구간 전환 타이밍.
                Text(
                    text = formatClock(segmentBigSec),
                    color = Color.White,
                    fontSize = 72.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (segmentDisplay == TimeDisplay.REMAINING) "남음" else "경과",
                    color = Color.White,
                    style = MaterialTheme.typography.bodySmall,
                )
                if (paused) Text("일시정지", color = Color.White)
            }
        }

        // 전체 진행: 경과↔남음 / 총시간 + 진행 바.
        Column {
            Text(overallLabel)
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
            )
        }

        // 다음 구간 미리보기.
        val next: RunSegment? = run.nextSegment
        Text(
            text = if (next != null) "다음: ${next.label} · ${formatClock(next.durationSec)}" else "마지막 구간",
            style = MaterialTheme.typography.bodyMedium,
        )

        // 제어: 일시정지/재개 · 다음 구간.
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onPauseResume, modifier = Modifier.weight(1f)) {
                Text(if (paused) "재개" else "일시정지")
            }
            OutlinedButton(onClick = onSkip, modifier = Modifier.weight(1f)) {
                Text("다음 구간")
            }
        }

        // 종료(길게 누르기).
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.errorContainer)
                .combinedClickable(onClick = {}, onLongClick = onStop)
                .padding(vertical = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text("종료 (길게 누르기)", color = MaterialTheme.colorScheme.onErrorContainer)
        }

        Spacer(Modifier.height(8.dp))

        // 메트로놈 동시 실행.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("메트로놈 ${metronomeSpm} spm", modifier = Modifier.weight(1f))
            if (metronomeOn) {
                OutlinedButton(onClick = { onNudgeMetronome(-1) }) { Text("−") }
                OutlinedButton(onClick = { onNudgeMetronome(+1) }) { Text("+") }
            }
            FilledTonalButton(onClick = onToggleMetronome) {
                Text(if (metronomeOn) "끄기" else "켜기")
            }
        }
    }
}

@Composable
private fun FinishedContent(
    name: String,
    totalSec: Int,
    elapsedSec: Int,
    segmentCount: Int,
    skippedSegmentNumbers: List<Int>,
    onDone: () -> Unit,
) {
    val completedPercent = if (totalSec > 0) elapsedSec * 100 / totalSec else 0
    val skippedText = if (skippedSegmentNumbers.isEmpty()) {
        "없음"
    } else {
        skippedSegmentNumbers.joinToString(", ") { "${it}번" }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
    ) {
        Text("완료", fontSize = 36.sp, fontWeight = FontWeight.Bold)
        Text(name, fontWeight = FontWeight.Bold)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ResultRow("성공률", "$completedPercent%")
            HorizontalDivider()
            ResultRow("진행 시간", "${formatClock(elapsedSec)} / ${formatClock(totalSec)}")
            HorizontalDivider()
            ResultRow("구간", "${segmentCount - skippedSegmentNumbers.size}/${segmentCount}개 완료")
            HorizontalDivider()
            ResultRow("스킵", skippedText)
        }
        Button(onClick = onDone) { Text("확인") }
    }
}

@Composable
private fun ResultRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(value, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun CenteredMessage(message: String, onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Text(message, textAlign = TextAlign.Center)
        OutlinedButton(onClick = onBack) { Text("뒤로") }
    }
}
