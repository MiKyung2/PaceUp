package com.paceup.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paceup.core.database.repository.PaletteRepository
import com.paceup.core.model.PaceColor
import com.paceup.core.model.formatPace
import com.paceup.core.model.parseMmSs
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

/** 편집 중인 팔레트 슬롯(페이스는 사용자가 타이핑하는 `m:ss` 문자열로 보관). */
data class PaceColorDraft(
    val id: String,
    val colorArgb: Int,
    val paceText: String,
    val isRest: Boolean,
    val label: String,
)

data class PaletteUiState(
    val drafts: List<PaceColorDraft> = emptyList(),
    val loaded: Boolean = false,
    val saved: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class PaletteViewModel @Inject constructor(
    private val paletteRepository: PaletteRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PaletteUiState())
    val uiState: StateFlow<PaletteUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            paletteRepository.ensureSeeded()
            val drafts = paletteRepository.getPalette().map { it.toDraft() }
            _uiState.value = PaletteUiState(drafts = drafts, loaded = true)
        }
    }

    fun updateLabel(index: Int, value: String) = mutate(index) { it.copy(label = value) }
    fun updatePace(index: Int, value: String) = mutate(index) { it.copy(paceText = value) }
    fun updateColor(index: Int, argb: Int) = mutate(index) { it.copy(colorArgb = argb) }
    fun toggleRest(index: Int, isRest: Boolean) = mutate(index) { it.copy(isRest = isRest) }

    fun addSlot() {
        val newDraft = PaceColorDraft(
            id = UUID.randomUUID().toString(),
            colorArgb = 0xFF607D8B.toInt(),
            paceText = "5:00",
            isRest = false,
            label = "새 색",
        )
        _uiState.value = _uiState.value.copy(drafts = _uiState.value.drafts + newDraft, saved = false)
    }

    fun removeSlot(index: Int) {
        val list = _uiState.value.drafts.toMutableList()
        if (index in list.indices) list.removeAt(index)
        _uiState.value = _uiState.value.copy(drafts = list, saved = false)
    }

    fun save() {
        val drafts = _uiState.value.drafts
        // 쉼이 아닌 슬롯은 페이스 형식이 유효해야 한다.
        val invalid = drafts.firstOrNull { !it.isRest && parseMmSs(it.paceText) == null }
        if (invalid != null) {
            _uiState.value = _uiState.value.copy(
                error = "'${invalid.label}' 페이스 형식이 잘못됐습니다 (예: 5:30)",
            )
            return
        }
        val colors = drafts.map { it.toDomain() }
        viewModelScope.launch {
            paletteRepository.savePalette(colors)
            _uiState.value = _uiState.value.copy(saved = true, error = null)
        }
    }

    fun consumeSavedFlag() {
        _uiState.value = _uiState.value.copy(saved = false)
    }

    fun consumeError() {
        _uiState.value = _uiState.value.copy(error = null)
    }

    private inline fun mutate(index: Int, transform: (PaceColorDraft) -> PaceColorDraft) {
        val list = _uiState.value.drafts.toMutableList()
        if (index in list.indices) {
            list[index] = transform(list[index])
            _uiState.value = _uiState.value.copy(drafts = list, saved = false, error = null)
        }
    }
}

private fun PaceColor.toDraft() = PaceColorDraft(
    id = id,
    colorArgb = colorArgb,
    paceText = if (paceSecPerKm == null) "" else formatPace(paceSecPerKm),
    isRest = paceSecPerKm == null,
    label = label,
)

private fun PaceColorDraft.toDomain() = PaceColor(
    id = id,
    colorArgb = colorArgb,
    paceSecPerKm = if (isRest) null else parseMmSs(paceText),
    label = label,
)
