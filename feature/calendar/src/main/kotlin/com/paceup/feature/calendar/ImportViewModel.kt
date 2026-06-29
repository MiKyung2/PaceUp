package com.paceup.feature.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paceup.core.database.repository.ImportPlanPreview
import com.paceup.core.database.repository.PlanImportRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ImportUiState(
    val loading: Boolean = false,
    val preview: ImportPlanPreview? = null,
    val applied: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class ImportViewModel @Inject constructor(
    private val importRepository: PlanImportRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(ImportUiState())
    val state: StateFlow<ImportUiState> = _state.asStateFlow()

    fun loadPreview(bytes: ByteArray) {
        _state.value = ImportUiState(loading = true)
        viewModelScope.launch {
            runCatching { importRepository.preview(bytes) }
                .onSuccess { _state.value = ImportUiState(preview = it) }
                .onFailure { _state.value = ImportUiState(error = it.message ?: "파일을 읽지 못했습니다") }
        }
    }

    fun apply() {
        val preview = _state.value.preview ?: return
        _state.value = _state.value.copy(loading = true)
        viewModelScope.launch {
            runCatching { importRepository.apply(preview.toApply) }
                .onSuccess { _state.value = _state.value.copy(loading = false, applied = true) }
                .onFailure { _state.value = _state.value.copy(loading = false, error = it.message ?: "적용 실패") }
        }
    }
}
