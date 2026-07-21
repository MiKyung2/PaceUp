package com.paceup.feature.calendar

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.DayOfWeek

const val PatternBuilderRoute = "pattern_builder"

/** 일요일 시작 요일 순서 + 라벨. */
private val WEEKDAY_ORDER = listOf(
    DayOfWeek.SUNDAY to "일요일",
    DayOfWeek.MONDAY to "월요일",
    DayOfWeek.TUESDAY to "화요일",
    DayOfWeek.WEDNESDAY to "수요일",
    DayOfWeek.THURSDAY to "목요일",
    DayOfWeek.FRIDAY to "금요일",
    DayOfWeek.SATURDAY to "토요일",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PatternBuilderScreen(
    onDone: () -> Unit,
    viewModel: PatternBuilderViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var pickFor by remember { mutableStateOf<DayOfWeek?>(null) }

    if (state.generated) {
        Scaffold(
            topBar = { TopAppBar(title = { Text("패턴 만들기") }) },
        ) { padding ->
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            ) {
                Text("생성 완료!", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Button(onClick = onDone) { Text("캘린더로") }
            }
        }
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("주간 패턴 만들기") },
                navigationIcon = { TextButton(onClick = onDone) { Text("뒤로") } },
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
            // 시작일
            Stepper(
                label = "시작일",
                value = state.startDate.toString(),
                onMinus = { viewModel.shiftStart(-7) },
                onPlus = { viewModel.shiftStart(7) },
                minusText = "-7일",
                plusText = "+7일",
                extra = {
                    OutlinedButton(onClick = { viewModel.shiftStart(-1) }) { Text("-1") }
                    OutlinedButton(onClick = { viewModel.shiftStart(1) }) { Text("+1") }
                },
            )
            // 주 수
            Stepper(
                label = "기간",
                value = "${state.weeks}주",
                onMinus = { viewModel.setWeeks(state.weeks - 1) },
                onPlus = { viewModel.setWeeks(state.weeks + 1) },
            )

            Text("요일별 배정", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            WEEKDAY_ORDER.forEach { (day, label) ->
                val trainingId = state.weekdayTraining[day]
                val name = state.trainings.firstOrNull { it.id == trainingId }?.name ?: "없음(쉼)"
                Card {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { pickFor = day }
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(label, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.4f))
                        Text(name, modifier = Modifier.weight(0.6f))
                    }
                }
            }

            Button(
                onClick = viewModel::generate,
                enabled = state.assignedDayCount > 0,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("${state.weeks}주치 생성 (${state.assignedDayCount}일)")
            }
            Text(
                "겹치는 날짜는 이 패턴으로 덮어씁니다.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }

    pickFor?.let { day ->
        WeekdayPickerDialog(
            label = WEEKDAY_ORDER.first { it.first == day }.second,
            trainings = state.trainings,
            onPick = { viewModel.setWeekday(day, it); pickFor = null },
            onRest = { viewModel.setWeekday(day, null); pickFor = null },
            onDismiss = { pickFor = null },
        )
    }
}

@Composable
private fun Stepper(
    label: String,
    value: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    minusText: String = "−",
    plusText: String = "+",
    extra: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(label, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        extra?.invoke()
        OutlinedButton(onClick = onMinus) { Text(minusText) }
        Text(value, fontWeight = FontWeight.Bold)
        OutlinedButton(onClick = onPlus) { Text(plusText) }
    }
}

@Composable
private fun WeekdayPickerDialog(
    label: String,
    trainings: List<com.paceup.core.model.Training>,
    onPick: (String) -> Unit,
    onRest: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("$label 배정") },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                item {
                    Text(
                        text = "쉼(배정 안 함)",
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onRest() }
                            .padding(vertical = 10.dp),
                    )
                }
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
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("닫기") } },
    )
}
