package com.paceup.feature.training

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paceup.core.model.PaceColor
import com.paceup.core.model.formatClock
import com.paceup.core.model.formatPace

/** 어떤 구간의 시간을 편집 중인지(블록키, 구간키, 현재 초). */
private data class DurationEdit(val blockKey: String, val segmentKey: String, val seconds: Int)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrainingBuilderScreen(
    onDone: () -> Unit,
    onEditPalette: () -> Unit,
    viewModel: TrainingBuilderViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var durationEdit by remember { mutableStateOf<DurationEdit?>(null) }

    // 저장 완료 → 라이브러리로 복귀.
    LaunchedEffect(state.saved) {
        if (state.saved) onDone()
    }
    // 일반 메시지 스낵바.
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeMessage()
        }
    }
    // 삭제 되돌리기 스낵바.
    LaunchedEffect(state.pendingUndo) {
        if (state.pendingUndo != null) {
            val result = snackbarHostState.showSnackbar(
                message = "블록을 삭제했습니다",
                actionLabel = "되돌리기",
            )
            if (result == SnackbarResult.ActionPerformed) viewModel.undoRemove() else viewModel.consumeUndo()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("빌더") },
                navigationIcon = { TextButton(onClick = onDone) { Text("뒤로") } },
                actions = {
                    TextButton(onClick = onEditPalette) { Text("팔레트") }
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
            item {
                OutlinedTextField(
                    value = state.name,
                    onValueChange = viewModel::setName,
                    label = { Text("이름") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                TrainingTimeline(slices = state.blocks.toTimelineSlices(state.palette))
            }
            item {
                Text(
                    text = "총 ${formatClock(state.blocks.totalDurationSec())}",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            itemsIndexed(state.blocks, key = { _, block -> block.key }) { index, block ->
                BlockCard(
                    block = block,
                    palette = state.palette,
                    isFirst = index == 0,
                    isLast = index == state.blocks.lastIndex,
                    onMoveUp = { viewModel.moveBlock(block.key, -1) },
                    onMoveDown = { viewModel.moveBlock(block.key, +1) },
                    onDeleteBlock = { viewModel.removeBlock(block.key) },
                    onColor = { segKey, colorId -> viewModel.setSegmentColor(block.key, segKey, colorId) },
                    onAdjust = { segKey, delta -> viewModel.adjustDuration(block.key, segKey, delta) },
                    onEditDuration = { segKey, current ->
                        durationEdit = DurationEdit(block.key, segKey, current)
                    },
                    onNudgeTimes = { delta -> viewModel.nudgeTimes(block.key, delta) },
                    onAddSegment = { viewModel.addSegmentToRepeat(block.key) },
                    onRemoveSegment = { segKey -> viewModel.removeSegmentFromRepeat(block.key, segKey) },
                )
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = viewModel::addSingleBlock, modifier = Modifier.weight(1f)) {
                        Text("+ 단일 블록")
                    }
                    OutlinedButton(onClick = viewModel::addRepeatBlock, modifier = Modifier.weight(1f)) {
                        Text("+ 반복 블록")
                    }
                }
            }
        }
    }

    durationEdit?.let { edit ->
        DurationWheelDialog(
            initialSec = edit.seconds,
            onConfirm = { seconds ->
                viewModel.setDurationSeconds(edit.blockKey, edit.segmentKey, seconds)
                durationEdit = null
            },
            onDismiss = { durationEdit = null },
        )
    }
}

@Composable
private fun BlockCard(
    block: BlockDraft,
    palette: List<PaceColor>,
    isFirst: Boolean,
    isLast: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDeleteBlock: () -> Unit,
    onColor: (segmentKey: String, colorId: String) -> Unit,
    onAdjust: (segmentKey: String, deltaSec: Int) -> Unit,
    onEditDuration: (segmentKey: String, currentSec: Int) -> Unit,
    onNudgeTimes: (delta: Int) -> Unit,
    onAddSegment: () -> Unit,
    onRemoveSegment: (segmentKey: String) -> Unit,
) {
    Card {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // 헤더: 종류 + 블록 이동/삭제
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = if (block is BlockDraft.Repeat) "반복 ×${block.times}" else "단일",
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onMoveUp, enabled = !isFirst) { Text("▲") }
                TextButton(onClick = onMoveDown, enabled = !isLast) { Text("▼") }
                TextButton(onClick = onDeleteBlock) { Text("삭제") }
            }

            when (block) {
                is BlockDraft.Single -> {
                    SegmentRow(
                        segment = block.segment,
                        palette = palette,
                        canRemove = false,
                        onColor = { onColor(block.segment.key, it) },
                        onAdjust = { onAdjust(block.segment.key, it) },
                        onEditDuration = { onEditDuration(block.segment.key, block.segment.durationSec) },
                        onRemove = {},
                    )
                }

                is BlockDraft.Repeat -> {
                    // 반복 횟수 조정
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("반복 횟수")
                        OutlinedButton(onClick = { onNudgeTimes(-1) }) { Text("−") }
                        Text("${block.times}", fontWeight = FontWeight.Bold)
                        OutlinedButton(onClick = { onNudgeTimes(+1) }) { Text("+") }
                    }
                    block.segments.forEachIndexed { i, segment ->
                        if (i > 0) HorizontalDivider()
                        SegmentRow(
                            segment = segment,
                            palette = palette,
                            canRemove = block.segments.size > 1,
                            onColor = { onColor(segment.key, it) },
                            onAdjust = { onAdjust(segment.key, it) },
                            onEditDuration = { onEditDuration(segment.key, segment.durationSec) },
                            onRemove = { onRemoveSegment(segment.key) },
                        )
                    }
                    TextButton(onClick = onAddSegment) { Text("+ 구간 추가") }
                }
            }
        }
    }
}

@Composable
private fun SegmentRow(
    segment: SegmentDraft,
    palette: List<PaceColor>,
    canRemove: Boolean,
    onColor: (colorId: String) -> Unit,
    onAdjust: (deltaSec: Int) -> Unit,
    onEditDuration: () -> Unit,
    onRemove: () -> Unit,
) {
    val color = palette.firstOrNull { it.id == segment.paceColorId }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // 시간(탭하면 mm:ss 입력) + 색 이름/페이스 + 구간 삭제
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = formatClock(segment.durationSec),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable { onEditDuration() },
            )
            Text(
                text = "${color?.label ?: "?"} · ${formatPace(color?.paceSecPerKm)}",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
            )
            if (canRemove) {
                TextButton(onClick = onRemove) { Text("구간 삭제") }
            }
        }
        // 빠른 시간 조정(가로 스크롤 — ±5/15/30초). 정밀 지정은 시간 숫자 탭 → 휠 피커.
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(listOf(-30, -15, -5, +5, +15, +30)) { delta ->
                OutlinedButton(
                    onClick = { onAdjust(delta) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(if (delta > 0) "+$delta" else "$delta")
                }
            }
        }
        // 색 선택(팔레트)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(palette, key = { it.id }) { paceColor ->
                val selected = paceColor.id == segment.paceColorId
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color(paceColor.colorArgb))
                        .then(
                            if (selected) {
                                Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                            } else {
                                Modifier
                            },
                        )
                        .clickable { onColor(paceColor.id) },
                )
            }
        }
    }
}

@Composable
private fun DurationWheelDialog(
    initialSec: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var minutes by remember { mutableStateOf(initialSec / 60) }
    var seconds by remember { mutableStateOf(initialSec % 60) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("시간 설정") },
        text = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                WheelColumn(unit = "분", value = minutes, onValueChange = { minutes = it })
                Text(":", fontWeight = FontWeight.Bold, fontSize = 28.sp, modifier = Modifier.padding(horizontal = 12.dp))
                WheelColumn(unit = "초", value = seconds, onValueChange = { seconds = it })
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(minutes * 60 + seconds) }) { Text("확인") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소") } },
    )
}

@Composable
private fun WheelColumn(unit: String, value: Int, onValueChange: (Int) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(unit, style = MaterialTheme.typography.bodySmall)
        WheelPicker(range = 0..59, value = value, onValueChange = onValueChange, modifier = Modifier.width(72.dp))
    }
}

/**
 * 세로 스크롤 휠 피커. 가운데 슬롯에 온 값이 선택되며 스냅으로 멈춘다.
 * 정밀한 분/초 지정에 쓴다.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WheelPicker(
    range: IntRange,
    value: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val values = remember(range) { range.toList() }
    val itemHeight = 40.dp
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = (value - range.first).coerceIn(0, values.lastIndex),
    )
    val fling = rememberSnapFlingBehavior(lazyListState = listState)

    val centeredIndex by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val visible = info.visibleItemsInfo
            if (visible.isEmpty()) return@derivedStateOf (value - range.first).coerceIn(0, values.lastIndex)
            val center = (info.viewportStartOffset + info.viewportEndOffset) / 2f
            visible.minByOrNull { kotlin.math.abs((it.offset + it.size / 2f) - center) }!!.index
        }
    }
    LaunchedEffect(centeredIndex) {
        values.getOrNull(centeredIndex)?.let { if (it != value) onValueChange(it) }
    }

    Box(
        modifier = modifier.height(itemHeight * 3),
        contentAlignment = Alignment.Center,
    ) {
        // 가운데 선택 슬롯 강조 밴드.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(itemHeight)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        )
        LazyColumn(
            state = listState,
            flingBehavior = fling,
            contentPadding = PaddingValues(vertical = itemHeight),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            items(values) { v ->
                val selected = v == values.getOrNull(centeredIndex)
                Box(modifier = Modifier.height(itemHeight), contentAlignment = Alignment.Center) {
                    Text(
                        text = "%02d".format(v),
                        fontSize = if (selected) 24.sp else 18.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        }
    }
}
