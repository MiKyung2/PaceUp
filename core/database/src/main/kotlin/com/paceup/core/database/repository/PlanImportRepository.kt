package com.paceup.core.database.repository

import com.paceup.core.model.ImportError
import com.paceup.core.model.ParsedPlanRow
import com.paceup.core.model.Training
import com.paceup.core.model.WorkoutImport
import javax.inject.Inject
import javax.inject.Singleton

/**
 * import 적용 전 미리보기(diff). 사용자 확인용.
 *
 * @param toApply 검증 통과 행(적용 대상).
 * @param errors 행 단위 오류(미지 라벨·형식 등).
 * @param newTrainingNames 라이브러리에 없어 새로 생성될 트레이닝 이름.
 * @param overwriteDates 이미 배정돼 덮어쓸 날짜.
 * @param newDates 새로 배정될 날짜.
 */
data class ImportPlanPreview(
    val toApply: List<ParsedPlanRow>,
    val errors: List<ImportError>,
    val newTrainingNames: List<String>,
    val overwriteDates: List<String>,
    val newDates: List<String>,
)

/**
 * 엑셀/CSV → 훈련 플랜 import. 파싱·검증은 [WorkoutImport](순수), 여기서는
 * 기존 라이브러리/플랜과의 diff 와 실제 적용(트레이닝 자동 생성 + 날짜 배정)을 담당한다.
 *
 * 하이브리드 모델: 같은 이름의 트레이닝이 이미 있으면 **참조**(정의 덮어쓰지 않음),
 * 없으면 현재 팔레트 스냅샷으로 새로 생성한다.
 */
@Singleton
class PlanImportRepository @Inject constructor(
    private val trainingRepository: TrainingRepository,
    private val planRepository: PlanRepository,
    private val paletteRepository: PaletteRepository,
) {
    suspend fun preview(bytes: ByteArray): ImportPlanPreview {
        val palette = paletteRepository.getPalette()
        val rawRows = WorkoutImport.read(bytes)
        val validated = WorkoutImport.validate(rawRows, palette)

        val existingNames = trainingRepository.getAllOnce().map { it.name }.toSet()
        val existingDates = planRepository.existingDates()

        val newTrainingNames = validated.rows.map { it.trainingName }
            .distinct()
            .filter { it !in existingNames }
        val importDates = validated.rows.map { it.date }
        val overwriteDates = importDates.filter { it in existingDates }.distinct()
        val newDates = importDates.filter { it !in existingDates }.distinct()

        return ImportPlanPreview(
            toApply = validated.rows,
            errors = validated.errors,
            newTrainingNames = newTrainingNames,
            overwriteDates = overwriteDates,
            newDates = newDates,
        )
    }

    /** 미리보기에서 확인한 행들을 실제로 반영한다(트레이닝 생성/참조 후 날짜 배정). */
    suspend fun apply(rows: List<ParsedPlanRow>) {
        val nameToId = trainingRepository.getAllOnce()
            .associate { it.name to it.id }
            .toMutableMap()
        val importTrainingIds = mutableListOf<String>()

        for (row in rows) {
            val trainingId = nameToId[row.trainingName] ?: run {
                val id = trainingRepository.save(
                    Training(id = "", name = row.trainingName, blocks = row.blocks),
                )
                nameToId[row.trainingName] = id
                id
            }
            importTrainingIds += trainingId
            planRepository.assign(row.date, trainingId)
        }
        if (importTrainingIds.isNotEmpty()) {
            val firstDate = rows.minOf { it.date }
            val lastDate = rows.maxOf { it.date }
            trainingRepository.saveBundle(
                name = "가져온 트레이닝 $firstDate~$lastDate",
                trainingIds = importTrainingIds,
            )
        }
    }
}
