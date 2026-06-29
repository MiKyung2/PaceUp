package com.paceup.feature.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paceup.core.database.repository.PlanRepository
import com.paceup.core.database.repository.TrainingRepository
import com.paceup.core.model.Training
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import javax.inject.Inject

data class PatternUiState(
    val startDate: LocalDate,
    val weeks: Int = 4,
    /** 요일 → 배정 트레이닝 id(없으면 쉼/미배정). */
    val weekdayTraining: Map<DayOfWeek, String> = emptyMap(),
    val trainings: List<Training> = emptyList(),
    val generated: Boolean = false,
) {
    val assignedDayCount: Int
        get() = (0 until weeks * 7).count { i ->
            weekdayTraining.containsKey(startDate.plusDays(i.toLong()).dayOfWeek)
        }
}

@HiltViewModel
class PatternBuilderViewModel @Inject constructor(
    private val planRepository: PlanRepository,
    private val trainingRepository: TrainingRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(PatternUiState(startDate = LocalDate.now()))
    val state: StateFlow<PatternUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            trainingRepository.observeLibrary().collect { trainings ->
                _state.update { it.copy(trainings = trainings) }
            }
        }
    }

    fun shiftStart(days: Long) = _state.update { it.copy(startDate = it.startDate.plusDays(days)) }

    fun setWeeks(weeks: Int) = _state.update { it.copy(weeks = weeks.coerceIn(1, 12)) }

    fun setWeekday(day: DayOfWeek, trainingId: String?) = _state.update {
        val map = it.weekdayTraining.toMutableMap()
        if (trainingId == null) map.remove(day) else map[day] = trainingId
        it.copy(weekdayTraining = map)
    }

    fun generate() {
        val s = _state.value
        val assignments = buildList {
            for (i in 0 until s.weeks * 7) {
                val date = s.startDate.plusDays(i.toLong())
                s.weekdayTraining[date.dayOfWeek]?.let { tid -> add(date.toString() to tid) }
            }
        }
        if (assignments.isEmpty()) return
        viewModelScope.launch {
            planRepository.assignAll(assignments)
            _state.update { it.copy(generated = true) }
        }
    }
}
