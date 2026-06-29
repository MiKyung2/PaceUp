package com.paceup.feature.training

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paceup.core.database.repository.TrainingRepository
import com.paceup.core.model.Training
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class TrainingLibraryViewModel @Inject constructor(
    private val trainingRepository: TrainingRepository,
) : ViewModel() {

    val trainings: StateFlow<List<Training>> =
        trainingRepository.observeLibrary()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun duplicate(id: String) = viewModelScope.launch { trainingRepository.duplicate(id) }

    fun delete(id: String) = viewModelScope.launch { trainingRepository.delete(id) }
}
