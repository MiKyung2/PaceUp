package com.paceup.feature.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paceup.core.database.repository.PaletteRepository
import com.paceup.core.database.repository.PlanRepository
import com.paceup.core.database.repository.TrainingRepository
import com.paceup.core.model.PaceColor
import com.paceup.core.model.PlanDay
import com.paceup.core.model.PlanStatus
import com.paceup.core.model.Training
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

data class CalendarUiState(
    val yearMonth: YearMonth,
    val today: LocalDate,
    val selected: LocalDate? = null,
    val planByDate: Map<String, PlanDay> = emptyMap(),
    val trainingsById: Map<String, Training> = emptyMap(),
    val trainings: List<Training> = emptyList(),
    /** trainingId → 대표 색(첫 비-쉼 구간). 달력 점 색. */
    val colorByTrainingId: Map<String, Int?> = emptyMap(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CalendarViewModel @Inject constructor(
    private val planRepository: PlanRepository,
    private val trainingRepository: TrainingRepository,
    private val paletteRepository: PaletteRepository,
) : ViewModel() {

    private val month = MutableStateFlow(YearMonth.now())
    private val selected = MutableStateFlow<LocalDate?>(null)

    private val plansInMonth = month.flatMapLatest { ym ->
        planRepository.observeBetween(ym.atDay(1).toString(), ym.atEndOfMonth().toString())
    }

    val uiState: StateFlow<CalendarUiState> = combine(
        month,
        plansInMonth,
        trainingRepository.observeLibrary(),
        paletteRepository.observePalette(),
        selected,
    ) { ym, plans, trainings, palette, sel ->
        val paletteById = palette.associateBy { it.id }
        CalendarUiState(
            yearMonth = ym,
            today = LocalDate.now(),
            selected = sel,
            planByDate = plans.associateBy { it.date },
            trainingsById = trainings.associateBy { it.id },
            trainings = trainings,
            colorByTrainingId = trainings.associate { it.id to representativeColor(it, paletteById) },
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        CalendarUiState(YearMonth.now(), LocalDate.now()),
    )

    fun prevMonth() {
        month.value = month.value.minusMonths(1)
    }

    fun nextMonth() {
        month.value = month.value.plusMonths(1)
    }

    fun select(date: LocalDate?) {
        selected.value = date
    }

    fun assign(date: LocalDate, trainingId: String) {
        viewModelScope.launch { planRepository.assign(date.toString(), trainingId) }
    }

    fun clearDay(date: LocalDate) {
        viewModelScope.launch { planRepository.removeDay(date.toString()) }
    }

    /** 수동 완주 토글(DONE ↔ PLANNED). 자동 기록은 러너에서. */
    fun toggleDone(date: LocalDate) {
        val key = date.toString()
        val plan = uiState.value.planByDate[key] ?: return
        viewModelScope.launch {
            if (plan.status == PlanStatus.DONE) {
                planRepository.assign(key, plan.trainingId) // PLANNED 로 리셋
            } else {
                val total = uiState.value.trainingsById[plan.trainingId]
                    ?.flatten()?.sumOf { it.durationSec } ?: 0
                planRepository.recordCompletion(
                    date = key,
                    status = PlanStatus.DONE,
                    completedPercent = 100,
                    actualSec = total,
                    completedAt = System.currentTimeMillis(),
                )
            }
        }
    }

    private fun representativeColor(training: Training, paletteById: Map<String, PaceColor>): Int? {
        val flat = training.flatten()
        val seg = flat.firstOrNull { paletteById[it.paceColorId]?.paceSecPerKm != null }
            ?: flat.firstOrNull()
        return seg?.let { paletteById[it.paceColorId]?.colorArgb }
    }
}
