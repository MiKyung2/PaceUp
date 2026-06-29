package com.paceup.core.database.repository

import com.paceup.core.database.PaletteDao
import com.paceup.core.database.toDomain
import com.paceup.core.database.toEntity
import com.paceup.core.model.DefaultPalette
import com.paceup.core.model.PaceColor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PaletteRepository @Inject constructor(
    private val paletteDao: PaletteDao,
) {
    fun observePalette(): Flow<List<PaceColor>> =
        paletteDao.observeAll().map { rows -> rows.map { it.toDomain() } }

    suspend fun getPalette(): List<PaceColor> = paletteDao.getAll().map { it.toDomain() }

    /** 팔레트 전체를 현재 순서대로 교체 저장한다(순서 = position). */
    suspend fun savePalette(colors: List<PaceColor>) {
        val entities = colors.mapIndexed { index, color -> color.toEntity(position = index) }
        paletteDao.replaceAll(entities)
    }

    /** 첫 실행 시 비어 있으면 기본 팔레트를 시드한다. */
    suspend fun ensureSeeded() {
        if (paletteDao.count() == 0) {
            savePalette(DefaultPalette.slots)
        }
    }
}
