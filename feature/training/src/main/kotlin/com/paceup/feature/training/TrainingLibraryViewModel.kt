package com.paceup.feature.training

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paceup.core.database.repository.TrainingRepository
import com.paceup.core.model.Training
import com.paceup.core.model.TrainingBundle
import com.paceup.core.model.TrainingRunHistory
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class TrainingLibraryViewModel @Inject constructor(
    private val trainingRepository: TrainingRepository,
) : ViewModel() {

    val trainings: StateFlow<List<Training>> =
        trainingRepository.observeLibrary()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val bundles: StateFlow<List<TrainingBundle>> =
        trainingRepository.observeBundles()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val history: StateFlow<List<TrainingRunHistory>> =
        trainingRepository.observeRunHistory()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _selectedIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedIds: StateFlow<Set<String>> = _selectedIds.asStateFlow()

    fun duplicate(id: String) = viewModelScope.launch { trainingRepository.duplicate(id) }

    fun delete(id: String) = viewModelScope.launch { trainingRepository.delete(id) }

    fun deleteBundle(id: String) = viewModelScope.launch { trainingRepository.deleteBundle(id) }

    fun toggleSelection(id: String) {
        _selectedIds.update { selected ->
            if (id in selected) selected - id else selected + id
        }
    }

    fun clearSelection() {
        _selectedIds.value = emptySet()
    }

    fun deleteSelected() = viewModelScope.launch {
        trainingRepository.deleteSelected(_selectedIds.value)
        clearSelection()
    }

    fun deleteAll() = viewModelScope.launch {
        trainingRepository.deleteAllTrainings()
        clearSelection()
    }
}
