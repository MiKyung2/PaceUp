package com.paceup.feature.training

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paceup.core.model.Training
import com.paceup.core.model.TrainingBundle
import com.paceup.core.model.TrainingRunHistory
import com.paceup.core.model.formatClock
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

const val TrainingRoute = "training"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrainingLibraryScreen(
    onCreate: () -> Unit,
    onEdit: (String) -> Unit,
    onRun: (String) -> Unit,
    onEditPalette: () -> Unit,
    onOpenPattern: () -> Unit,
    onOpenImport: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: TrainingLibraryViewModel = hiltViewModel(),
) {
    val trainings by viewModel.trainings.collectAsStateWithLifecycle()
    val bundles by viewModel.bundles.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val selectedIds by viewModel.selectedIds.collectAsStateWithLifecycle()
    var menuOpen by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableStateOf(0) }
    var confirmDeleteAll by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("라이브러리") },
                actions = {
                    TextButton(onClick = onOpenSettings) { Text("⚙") }
                    Box {
                        TextButton(onClick = { menuOpen = true }) { Text("⋮") }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("주간 패턴 만들기") },
                                onClick = { menuOpen = false; onOpenPattern() },
                            )
                            DropdownMenuItem(
                                text = { Text("엑셀·CSV 가져오기") },
                                onClick = { menuOpen = false; onOpenImport() },
                            )
                            DropdownMenuItem(
                                text = { Text("팔레트 관리") },
                                onClick = { menuOpen = false; onEditPalette() },
                            )
                            DropdownMenuItem(
                                text = { Text("선택 삭제") },
                                onClick = { menuOpen = false; viewModel.deleteSelected() },
                                enabled = selectedIds.isNotEmpty(),
                            )
                            DropdownMenuItem(
                                text = { Text("전체 삭제") },
                                onClick = { menuOpen = false; confirmDeleteAll = true },
                            )
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = onCreate) { Text("+ 새 트레이닝") }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("트레이닝") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("묶음") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("이력") })
            }
            when (selectedTab) {
                0 -> TrainingList(
                    trainings = trainings,
                    selectedIds = selectedIds,
                    onRun = onRun,
                    onEdit = onEdit,
                    onDuplicate = viewModel::duplicate,
                    onDelete = viewModel::delete,
                    onToggleSelection = viewModel::toggleSelection,
                )
                1 -> BundleList(
                    bundles = bundles,
                    onRun = onRun,
                    onDelete = viewModel::deleteBundle,
                )
                2 -> HistoryList(history)
            }
        }
    }

    if (confirmDeleteAll) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAll = false },
            title = { Text("전체 삭제") },
            text = { Text("저장된 개별 트레이닝을 모두 삭제합니다.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteAll()
                        confirmDeleteAll = false
                    },
                ) { Text("삭제") }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteAll = false }) { Text("취소") } },
        )
    }
}

@Composable
private fun TrainingList(
    trainings: List<Training>,
    selectedIds: Set<String>,
    onRun: (String) -> Unit,
    onEdit: (String) -> Unit,
    onDuplicate: (String) -> Unit,
    onDelete: (String) -> Unit,
    onToggleSelection: (String) -> Unit,
) {
    if (trainings.isEmpty()) {
        EmptyMessage("저장된 트레이닝이 없습니다.\n‘+ 새 트레이닝’으로 만들어 보세요.")
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (selectedIds.isNotEmpty()) {
            item { Text("선택 ${selectedIds.size}개", style = MaterialTheme.typography.bodySmall) }
        }
        items(trainings, key = { it.id }) { training ->
            TrainingCard(
                training = training,
                selected = training.id in selectedIds,
                onToggleSelection = { onToggleSelection(training.id) },
                onRun = { onRun(training.id) },
                onEdit = { onEdit(training.id) },
                onDuplicate = { onDuplicate(training.id) },
                onDelete = { onDelete(training.id) },
            )
        }
    }
}

@Composable
private fun BundleList(
    bundles: List<TrainingBundle>,
    onRun: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    if (bundles.isEmpty()) {
        EmptyMessage("저장된 트레이닝 묶음이 없습니다.\n가져오기를 하면 묶음으로 저장됩니다.")
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(bundles, key = { it.id }) { bundle ->
            BundleCard(bundle = bundle, onRun = onRun, onDelete = { onDelete(bundle.id) })
        }
    }
}

@Composable
private fun HistoryList(history: List<TrainingRunHistory>) {
    if (history.isEmpty()) {
        EmptyMessage("훈련 이력이 없습니다.")
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(history, key = { it.id }) { item -> HistoryCard(item) }
    }
}

@Composable
private fun TrainingCard(
    training: Training,
    selected: Boolean,
    onToggleSelection: () -> Unit,
    onRun: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    val flat = training.flatten()
    val totalSec = flat.sumOf { it.durationSec }

    Card {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = selected, onCheckedChange = { onToggleSelection() })
                Text(training.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            }
            Text(
                text = "총 ${formatClock(totalSec)} · 구간 ${flat.size}개",
                style = MaterialTheme.typography.bodySmall,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onRun) { Text("연습 실행") }
                TextButton(onClick = onEdit) { Text("편집") }
                TextButton(onClick = onDuplicate) { Text("복제") }
                TextButton(onClick = onDelete) { Text("삭제") }
            }
        }
    }
}

@Composable
private fun BundleCard(bundle: TrainingBundle, onRun: (String) -> Unit, onDelete: () -> Unit) {
    val totalSec = bundle.trainings.sumOf { training ->
        training.flatten().sumOf { it.durationSec }
    }
    Card {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(bundle.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            Text(
                text = "${bundle.trainings.size}일짜리 · 총 ${formatClock(totalSec)}",
                style = MaterialTheme.typography.bodySmall,
            )
            bundle.trainings.forEachIndexed { index, training ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${index + 1}일차. ${training.name}", modifier = Modifier.weight(1f))
                    TextButton(onClick = { onRun(training.id) }) { Text("실행") }
                }
            }
            TextButton(onClick = onDelete) { Text("묶음 삭제") }
        }
    }
}

@Composable
private fun HistoryCard(history: TrainingRunHistory) {
    val formatter = remember {
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault())
    }
    Card {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(history.trainingName, fontWeight = FontWeight.Bold)
            Text(formatter.format(Instant.ofEpochMilli(history.completedAt)), style = MaterialTheme.typography.bodySmall)
            Text(
                text = "성공 ${history.completedPercent}% · ${formatClock(history.elapsedSec)} / ${formatClock(history.totalSec)}",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = if (history.skippedSegmentNumbers.isEmpty()) {
                    "스킵 없음"
                } else {
                    "스킵: ${history.skippedSegmentNumbers.joinToString(", ")}번 구간"
                },
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun EmptyMessage(message: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(message)
    }
}
