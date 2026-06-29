package com.paceup.feature.settings

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

const val PaletteRoute = "palette"

/** 색 선택용 프리셋(머티리얼 톤). */
private val PRESET_COLORS: List<Int> = listOf(
    0xFF4CAF50, 0xFF8BC34A, 0xFFCDDC39, 0xFFFFEB3B, 0xFFFFC107, 0xFFFF9800,
    0xFFFF5722, 0xFFF44336, 0xFFE91E63, 0xFF9C27B0, 0xFF673AB7, 0xFF3F51B5,
    0xFF2196F3, 0xFF03A9F4, 0xFF00BCD4, 0xFF009688, 0xFF795548, 0xFF9E9E9E,
).map { it.toInt() }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaletteScreen(
    onBack: () -> Unit,
    onImport: () -> Unit,
    viewModel: PaletteViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var colorPickerIndex by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(state.saved) {
        if (state.saved) {
            snackbarHostState.showSnackbar("저장됨")
            viewModel.consumeSavedFlag()
        }
    }
    LaunchedEffect(state.error) {
        state.error?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeError()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("팔레트") },
                navigationIcon = { TextButton(onClick = onBack) { Text("뒤로") } },
                actions = {
                    TextButton(onClick = onImport) { Text("가져오기") }
                    TextButton(onClick = viewModel::save) { Text("저장") }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(state.drafts, key = { _, draft -> draft.id }) { index, draft ->
                PaletteSlotCard(
                    draft = draft,
                    onLabel = { viewModel.updateLabel(index, it) },
                    onPace = { viewModel.updatePace(index, it) },
                    onColor = { viewModel.updateColor(index, it) },
                    onPickCustom = { colorPickerIndex = index },
                    onRest = { viewModel.toggleRest(index, it) },
                    onDelete = { viewModel.removeSlot(index) },
                )
            }
            item {
                OutlinedButton(
                    onClick = viewModel::addSlot,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("+ 슬롯 추가")
                }
            }
        }
    }

    colorPickerIndex?.let { index ->
        val current = state.drafts.getOrNull(index)
        if (current == null) {
            colorPickerIndex = null
        } else {
            ColorPickerDialog(
                initialArgb = current.colorArgb,
                onConfirm = { argb ->
                    viewModel.updateColor(index, argb)
                    colorPickerIndex = null
                },
                onDismiss = { colorPickerIndex = null },
            )
        }
    }
}

@Composable
private fun PaletteSlotCard(
    draft: PaceColorDraft,
    onLabel: (String) -> Unit,
    onPace: (String) -> Unit,
    onColor: (Int) -> Unit,
    onPickCustom: () -> Unit,
    onRest: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    Card {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color(draft.colorArgb)),
                )
                OutlinedTextField(
                    value = draft.label,
                    onValueChange = onLabel,
                    label = { Text("이름") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onDelete) { Text("삭제") }
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items(PRESET_COLORS) { argb ->
                    val selected = argb == draft.colorArgb
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(argb))
                            .then(
                                if (selected) {
                                    Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                } else {
                                    Modifier
                                },
                            )
                            .clickable { onColor(argb) },
                    )
                }
                item {
                    // 자유 색상 선택(HSV) 진입.
                    TextButton(onClick = onPickCustom) { Text("직접") }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = draft.paceText,
                    onValueChange = onPace,
                    label = { Text("페이스 /km") },
                    placeholder = { Text("5:30") },
                    enabled = !draft.isRest,
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = draft.isRest, onCheckedChange = onRest)
                    Text("쉼")
                }
            }
        }
    }
}

/** HSV 슬라이더 기반 자유 색상 선택 다이얼로그. 프리셋 18종으로 부족할 때 임의 색 지정. */
@Composable
private fun ColorPickerDialog(
    initialArgb: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val initialHsv = remember(initialArgb) {
        FloatArray(3).also { AndroidColor.colorToHSV(initialArgb, it) }
    }
    var hue by remember { mutableStateOf(initialHsv[0]) }
    var saturation by remember { mutableStateOf(initialHsv[1]) }
    var brightness by remember { mutableStateOf(initialHsv[2]) }
    val color = Color.hsv(hue, saturation, brightness)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("색 직접 선택") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(color),
                )
                Text("색조 ${hue.toInt()}°", style = MaterialTheme.typography.bodySmall)
                Slider(value = hue, onValueChange = { hue = it }, valueRange = 0f..360f)
                Text("채도 ${(saturation * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                Slider(value = saturation, onValueChange = { saturation = it }, valueRange = 0f..1f)
                Text("명도 ${(brightness * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                Slider(value = brightness, onValueChange = { brightness = it }, valueRange = 0f..1f)
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(color.toArgb()) }) { Text("확인") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소") } },
    )
}
