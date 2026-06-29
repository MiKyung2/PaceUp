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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.MaterialTheme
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
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paceup.core.model.Training
import com.paceup.core.model.formatClock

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
    var menuOpen by remember { mutableStateOf(false) }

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
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = onCreate) { Text("+ 새 트레이닝") }
        },
    ) { padding ->
        if (trainings.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                Text("저장된 트레이닝이 없습니다.\n‘+ 새 트레이닝’으로 만들어 보세요.")
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(trainings, key = { it.id }) { training ->
                TrainingCard(
                    training = training,
                    onRun = { onRun(training.id) },
                    onEdit = { onEdit(training.id) },
                    onDuplicate = { viewModel.duplicate(training.id) },
                    onDelete = { viewModel.delete(training.id) },
                )
            }
        }
    }
}

@Composable
private fun TrainingCard(
    training: Training,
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
            Text(training.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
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
