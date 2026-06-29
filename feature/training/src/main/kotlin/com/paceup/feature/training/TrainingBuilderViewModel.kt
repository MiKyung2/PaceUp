package com.paceup.feature.training

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paceup.core.database.repository.PaletteRepository
import com.paceup.core.database.repository.TrainingRepository
import com.paceup.core.model.PaceColor
import com.paceup.core.model.Training
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 빌더에서 삭제된 블록(되돌리기용). */
data class RemovedBlock(val block: BlockDraft, val index: Int)

data class BuilderUiState(
    val trainingId: String = "",
    val name: String = "새 트레이닝",
    val blocks: List<BlockDraft> = emptyList(),
    val palette: List<PaceColor> = emptyList(),
    val pendingUndo: RemovedBlock? = null,
    val saved: Boolean = false,
    val message: String? = null,
)

const val BUILDER_ARG_TRAINING_ID = "trainingId"

private const val MIN_SEGMENT_SEC = 5
private const val MAX_TIMES = 50

@HiltViewModel
class TrainingBuilderViewModel @Inject constructor(
    private val trainingRepository: TrainingRepository,
    private val paletteRepository: PaletteRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val editingId: String = savedStateHandle.get<String>(BUILDER_ARG_TRAINING_ID).orEmpty()

    private val _uiState = MutableStateFlow(BuilderUiState(trainingId = editingId))
    val uiState: StateFlow<BuilderUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            paletteRepository.ensureSeeded()
            val existing = editingId.takeIf { it.isNotBlank() }?.let { trainingRepository.load(it) }
            _uiState.update {
                it.copy(
                    name = existing?.name ?: it.name,
                    blocks = existing?.toBlockDrafts() ?: emptyList(),
                )
            }
        }
        // 팔레트를 관찰해 편집 화면에서 색을 바꾸고 돌아와도 즉시 반영되게 한다.
        viewModelScope.launch {
            paletteRepository.observePalette().collect { palette ->
                _uiState.update { it.copy(palette = palette) }
            }
        }
    }

    fun setName(name: String) = _uiState.update { it.copy(name = name, saved = false) }

    fun addSingleBlock() {
        val segment = SegmentDraft(durationSec = 60, paceColorId = defaultColorId())
        _uiState.update { it.copy(blocks = it.blocks + BlockDraft.Single(segment = segment), saved = false) }
    }

    fun addRepeatBlock() {
        val fast = SegmentDraft(durationSec = 60, paceColorId = defaultColorId())
        val recover = SegmentDraft(durationSec = 60, paceColorId = restColorId())
        _uiState.update {
            it.copy(
                blocks = it.blocks + BlockDraft.Repeat(segments = listOf(fast, recover), times = 4),
                saved = false,
            )
        }
    }

    fun removeBlock(key: String) = _uiState.update { st ->
        val index = st.blocks.indexOfFirst { it.key == key }
        if (index < 0) return@update st
        st.copy(
            blocks = st.blocks.filterNot { it.key == key },
            pendingUndo = RemovedBlock(st.blocks[index], index),
            saved = false,
        )
    }

    fun undoRemove() = _uiState.update { st ->
        val undo = st.pendingUndo ?: return@update st
        val list = st.blocks.toMutableList()
        list.add(undo.index.coerceIn(0, list.size), undo.block)
        st.copy(blocks = list, pendingUndo = null)
    }

    fun consumeUndo() = _uiState.update { it.copy(pendingUndo = null) }

    fun moveBlock(key: String, delta: Int) = _uiState.update { st ->
        val list = st.blocks.toMutableList()
        val from = list.indexOfFirst { it.key == key }
        val to = from + delta
        if (from < 0 || to !in list.indices) return@update st
        val tmp = list[from]
        list[from] = list[to]
        list[to] = tmp
        st.copy(blocks = list, saved = false)
    }

    fun adjustDuration(blockKey: String, segmentKey: String, deltaSec: Int) =
        updateSegment(blockKey, segmentKey) {
            it.copy(durationSec = (it.durationSec + deltaSec).coerceAtLeast(MIN_SEGMENT_SEC))
        }

    /** 휠 피커로 정한 절대 시간(초)을 반영한다. */
    fun setDurationSeconds(blockKey: String, segmentKey: String, seconds: Int) =
        updateSegment(blockKey, segmentKey) { it.copy(durationSec = seconds.coerceAtLeast(MIN_SEGMENT_SEC)) }

    fun setSegmentColor(blockKey: String, segmentKey: String, colorId: String) =
        updateSegment(blockKey, segmentKey) { it.copy(paceColorId = colorId) }

    fun nudgeTimes(blockKey: String, delta: Int) = updateBlock(blockKey) { block ->
        if (block is BlockDraft.Repeat) {
            block.copy(times = (block.times + delta).coerceIn(1, MAX_TIMES))
        } else {
            block
        }
    }

    fun addSegmentToRepeat(blockKey: String) = updateBlock(blockKey) { block ->
        if (block is BlockDraft.Repeat) {
            block.copy(segments = block.segments + SegmentDraft(durationSec = 60, paceColorId = defaultColorId()))
        } else {
            block
        }
    }

    fun removeSegmentFromRepeat(blockKey: String, segmentKey: String) = updateBlock(blockKey) { block ->
        if (block is BlockDraft.Repeat && block.segments.size > 1) {
            block.copy(segments = block.segments.filterNot { it.key == segmentKey })
        } else {
            block
        }
    }

    fun save() {
        val st = _uiState.value
        if (st.blocks.isEmpty()) {
            _uiState.update { it.copy(message = "블록을 1개 이상 추가하세요") }
            return
        }
        val training = Training(
            id = st.trainingId,
            name = st.name.ifBlank { "이름 없는 트레이닝" },
            blocks = st.blocks.toDomainBlocks(),
        )
        viewModelScope.launch {
            val id = trainingRepository.save(training)
            _uiState.update { it.copy(trainingId = id, saved = true, message = "저장됨") }
        }
    }

    fun consumeMessage() = _uiState.update { it.copy(message = null) }

    private fun defaultColorId(): String =
        _uiState.value.palette.firstOrNull { it.paceSecPerKm != null }?.id
            ?: _uiState.value.palette.firstOrNull()?.id
            ?: "easy"

    private fun restColorId(): String =
        _uiState.value.palette.firstOrNull { it.paceSecPerKm == null }?.id ?: defaultColorId()

    private fun updateBlock(key: String, transform: (BlockDraft) -> BlockDraft) =
        _uiState.update { st ->
            st.copy(blocks = st.blocks.map { if (it.key == key) transform(it) else it }, saved = false)
        }

    private fun updateSegment(
        blockKey: String,
        segmentKey: String,
        transform: (SegmentDraft) -> SegmentDraft,
    ) = updateBlock(blockKey) { block ->
        when (block) {
            is BlockDraft.Single ->
                if (block.segment.key == segmentKey) block.copy(segment = transform(block.segment)) else block
            is BlockDraft.Repeat ->
                block.copy(segments = block.segments.map { if (it.key == segmentKey) transform(it) else it })
        }
    }
}
