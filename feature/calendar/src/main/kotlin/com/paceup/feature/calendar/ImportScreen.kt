package com.paceup.feature.calendar

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

const val ImportRoute = "import"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportScreen(
    onDone: () -> Unit,
    viewModel: ImportViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            if (bytes != null) viewModel.loadPreview(bytes)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("엑셀/CSV 가져오기") },
                navigationIcon = { TextButton(onClick = onDone) { Text("닫기") } },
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
            when {
                state.applied -> {
                    Text("반영 완료!", fontWeight = FontWeight.Bold)
                    Button(onClick = onDone) { Text("캘린더로") }
                }
                state.loading -> CircularProgressIndicator()
                state.preview != null -> PreviewContent(
                    preview = state.preview!!,
                    onConfirm = viewModel::apply,
                    onPickAgain = { picker.launch(arrayOf("*/*")) },
                )
                else -> {
                    Text(
                        "한 줄 = 하루. 열: 날짜, 트레이닝이름, 워크아웃.\n" +
                            "예: 2026-07-01, 인터벌8, 이지 10:00; (인터벌 1:00 + 쉼 2:00) x8",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Button(onClick = { picker.launch(arrayOf("*/*")) }) {
                        Text("파일 선택 (.xlsx / .csv)")
                    }
                }
            }
            state.error?.let {
                Text("오류: $it", color = MaterialTheme.colorScheme.error)
                OutlinedButton(onClick = { picker.launch(arrayOf("*/*")) }) { Text("다시 선택") }
            }
        }
    }
}

@Composable
private fun PreviewContent(
    preview: com.paceup.core.database.repository.ImportPlanPreview,
    onConfirm: () -> Unit,
    onPickAgain: () -> Unit,
) {
    Card {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("미리보기", fontWeight = FontWeight.Bold)
            Text("적용할 날: ${preview.toApply.size}일 (신규 ${preview.newDates.size} · 덮어쓰기 ${preview.overwriteDates.size})")
            Text("새로 만들 트레이닝: ${preview.newTrainingNames.size}개")
            if (preview.newTrainingNames.isNotEmpty()) {
                Text(
                    preview.newTrainingNames.joinToString(", "),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (preview.overwriteDates.isNotEmpty()) {
                Text(
                    "덮어쓸 날짜: ${preview.overwriteDates.joinToString(", ")}",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (preview.errors.isNotEmpty()) {
                Text(
                    "오류 ${preview.errors.size}건 (해당 행은 제외):",
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Bold,
                )
                preview.errors.forEach { err ->
                    Text("· ${err.line}행: ${err.reason}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = onConfirm, enabled = preview.toApply.isNotEmpty()) {
            Text("반영 (${preview.toApply.size}일)")
        }
        OutlinedButton(onClick = onPickAgain) { Text("다른 파일") }
    }
}
