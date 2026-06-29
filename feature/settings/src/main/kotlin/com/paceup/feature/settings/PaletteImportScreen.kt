package com.paceup.feature.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paceup.core.model.PaceColor
import com.paceup.core.model.formatPace

const val PaletteImportRoute = "palette_import"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaletteImportScreen(
    onDone: () -> Unit,
    viewModel: PaletteImportViewModel = hiltViewModel(),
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
                title = { Text("팔레트 가져오기") },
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
            val result = state.result
            when {
                state.applied -> {
                    Text("팔레트를 교체했습니다.", fontWeight = FontWeight.Bold)
                    Button(onClick = onDone) { Text("완료") }
                }
                result != null -> {
                    Text(
                        "기존 팔레트를 아래 ${result.colors.size}개로 교체합니다.",
                        fontWeight = FontWeight.Bold,
                    )
                    result.colors.forEach { SlotRow(it) }
                    if (result.errors.isNotEmpty()) {
                        Text(
                            "오류 ${result.errors.size}건 (해당 줄 제외):",
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold,
                        )
                        result.errors.forEach {
                            Text("· ${it.line}행: ${it.reason}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = viewModel::apply, enabled = result.colors.isNotEmpty()) {
                            Text("교체 (${result.colors.size}개)")
                        }
                        OutlinedButton(onClick = { picker.launch(arrayOf("*/*")) }) { Text("다른 파일") }
                    }
                }
                else -> {
                    Text(
                        "한 줄 = 한 슬롯. 열: 라벨, 페이스(mm:ss), 색(#RRGGBB).\n" +
                            "예: 조깅, 7:30, #43A047 / 쉼은 페이스 칸 비우기.",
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
private fun SlotRow(color: PaceColor) {
    Card {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Color(color.colorArgb)),
            )
            Text(color.label, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(
                text = if (color.paceSecPerKm == null) "쉼" else "${formatPace(color.paceSecPerKm)} /km",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
