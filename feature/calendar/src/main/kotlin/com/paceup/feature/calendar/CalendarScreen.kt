package com.paceup.feature.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.paceup.core.model.PlanStatus
import com.paceup.core.model.Training
import com.paceup.core.model.formatClock
import java.time.LocalDate
import java.time.YearMonth

const val CalendarRoute = "calendar"

private val WEEKDAYS = listOf("일", "월", "화", "수", "목", "금", "토")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(
    onOpenSettings: () -> Unit,
    onCreateTraining: () -> Unit,
    onRunPlan: (date: LocalDate, trainingId: String) -> Unit,
    viewModel: CalendarViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showAssign by remember { mutableStateOf(false) }
    val detailDate = state.selected ?: state.today

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("PaceUp") },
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
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MonthHeader(state.yearMonth, viewModel::prevMonth, viewModel::nextMonth)
            WeekdayHeader()
            MonthGrid(state = state, onDayClick = viewModel::select)
            HorizontalDivider()
            DayDetail(
                date = detailDate,
                state = state,
                onRun = onRunPlan,
                onAssign = { showAssign = true },
                onToggleDone = { viewModel.toggleDone(detailDate) },
                onClear = { viewModel.clearDay(detailDate) },
            )
        }
    }

    if (showAssign) {
        AssignDialog(
            trainings = state.trainings,
            onPick = { trainingId ->
                viewModel.assign(detailDate, trainingId)
                viewModel.select(detailDate)
                showAssign = false
            },
            onCreate = {
                showAssign = false
                onCreateTraining()
            },
            onDismiss = { showAssign = false },
        )
    }
}

@Composable
private fun MonthHeader(yearMonth: YearMonth, onPrev: () -> Unit, onNext: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedButton(onClick = onPrev) { Text("◀") }
        Text(
            text = "%d.%02d".format(yearMonth.year, yearMonth.monthValue),
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
        )
        OutlinedButton(onClick = onNext) { Text("▶") }
    }
}

@Composable
private fun WeekdayHeader() {
    Row(modifier = Modifier.fillMaxWidth()) {
        WEEKDAYS.forEach { day ->
            Text(
                text = day,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun MonthGrid(state: CalendarUiState, onDayClick: (LocalDate) -> Unit) {
    val ym = state.yearMonth
    val firstOfMonth = ym.atDay(1)
    val leadingBlanks = firstOfMonth.dayOfWeek.value % 7 // 일요일 시작 보정(SUN=0)
    val cells = buildList {
        repeat(leadingBlanks) { add(null) }
        for (d in 1..ym.lengthOfMonth()) add(ym.atDay(d))
        while (size % 7 != 0) add(null)
    }

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        cells.chunked(7).forEach { week ->
            Row(modifier = Modifier.fillMaxWidth()) {
                week.forEach { date ->
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        if (date != null) {
                            DayCell(
                                date = date,
                                state = state,
                                onClick = { onDayClick(date) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(date: LocalDate, state: CalendarUiState, onClick: () -> Unit) {
    val plan = state.planByDate[date.toString()]
    val dotColor = plan?.let { state.colorByTrainingId[it.trainingId] }
    val isToday = date == state.today
    val isSelected = date == state.selected
    val done = plan?.status == PlanStatus.DONE
    val partial = plan?.status == PlanStatus.PARTIAL

    Column(
        modifier = Modifier
            .padding(2.dp)
            .clip(RoundedCornerShape(8.dp))
            .then(
                if (isSelected) {
                    Modifier.background(MaterialTheme.colorScheme.secondaryContainer)
                } else {
                    Modifier
                },
            )
            .then(
                if (isToday) {
                    Modifier.border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp))
                } else {
                    Modifier
                },
            )
            .clickable(onClick = onClick)
            .fillMaxWidth()
            .height(48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(text = "${date.dayOfMonth}", fontSize = 14.sp)
        Spacer(Modifier.height(2.dp))
        Box(
            modifier = Modifier.size(8.dp).clip(CircleShape).then(
                if (dotColor != null) {
                    Modifier.background(Color(dotColor))
                } else {
                    Modifier
                },
            ),
        )
        if (done) {
            Text("✓", fontSize = 10.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        } else if (partial) {
            Text("◐", fontSize = 10.sp, color = MaterialTheme.colorScheme.tertiary)
        }
    }
}

@Composable
private fun DayDetail(
    date: LocalDate,
    state: CalendarUiState,
    onRun: (LocalDate, String) -> Unit,
    onAssign: () -> Unit,
    onToggleDone: () -> Unit,
    onClear: () -> Unit,
) {
    val plan = state.planByDate[date.toString()]
    val training = plan?.let { state.trainingsById[it.trainingId] }

    Card {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "%d월 %d일".format(date.monthValue, date.dayOfMonth),
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
            )

            when {
                plan == null -> {
                    Text("배정된 훈련이 없습니다.", style = MaterialTheme.typography.bodyMedium)
                    OutlinedButton(onClick = onAssign) { Text("훈련 배정") }
                }
                training == null -> {
                    Text("배정된 훈련이 삭제되었습니다.", style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onAssign) { Text("다시 배정") }
                        TextButton(onClick = onClear) { Text("비우기") }
                    }
                }
                else -> {
                    val total = training.flatten().sumOf { it.durationSec }
                    Text(training.name, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = buildString {
                            append("총 ${formatClock(total)}")
                            when (plan.status) {
                                PlanStatus.DONE -> append(" · 완주 ✓")
                                PlanStatus.PARTIAL -> append(" · 부분 ${plan.completedPercent}%")
                                PlanStatus.PLANNED -> {}
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = { onRun(date, training.id) }) { Text("실행") }
                        OutlinedButton(onClick = onToggleDone) {
                            Text(if (plan.status == PlanStatus.DONE) "완료 해제" else "완료 표시")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = onAssign) { Text("변경") }
                        TextButton(onClick = onClear) { Text("비우기") }
                    }
                }
            }
        }
    }
}

@Composable
private fun AssignDialog(
    trainings: List<Training>,
    onPick: (String) -> Unit,
    onCreate: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("훈련 배정") },
        text = {
            if (trainings.isEmpty()) {
                Text("저장된 트레이닝이 없습니다. 먼저 만들어 주세요.")
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(trainings, key = { it.id }) { training ->
                        Text(
                            text = training.name,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPick(training.id) }
                                .padding(vertical = 10.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (trainings.isEmpty()) {
                TextButton(onClick = onCreate) { Text("트레이닝 만들기") }
            } else {
                TextButton(onClick = onDismiss) { Text("닫기") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소") } },
    )
}
