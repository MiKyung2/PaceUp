package com.paceup.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paceup.core.database.repository.PaletteRepository
import com.paceup.core.model.PaletteImport
import com.paceup.core.model.PaletteImportResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PaletteImportUiState(
    val result: PaletteImportResult? = null,
    val applied: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class PaletteImportViewModel @Inject constructor(
    private val paletteRepository: PaletteRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(PaletteImportUiState())
    val state: StateFlow<PaletteImportUiState> = _state.asStateFlow()

    fun loadPreview(bytes: ByteArray) {
        _state.value = runCatching { PaletteImport.parse(bytes) }
            .fold(
                onSuccess = { PaletteImportUiState(result = it) },
                onFailure = { PaletteImportUiState(error = it.message ?: "파일을 읽지 못했습니다") },
            )
    }

    /** 팔레트 전체를 가져온 슬롯으로 교체한다. */
    fun apply() {
        val colors = _state.value.result?.colors ?: return
        if (colors.isEmpty()) return
        viewModelScope.launch {
            paletteRepository.savePalette(colors)
            _state.value = _state.value.copy(applied = true)
        }
    }
}
