package com.paceup.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.paceup.core.database.entity.BlockEntity
import com.paceup.core.database.entity.PaceColorEntity
import com.paceup.core.database.entity.PlanDayEntity
import com.paceup.core.database.entity.SegmentEntity
import com.paceup.core.database.entity.TrainingEntity

@Database(
    entities = [
        PaceColorEntity::class,
        TrainingEntity::class,
        BlockEntity::class,
        SegmentEntity::class,
        PlanDayEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class PaceUpDatabase : RoomDatabase() {
    abstract fun paletteDao(): PaletteDao
    abstract fun trainingDao(): TrainingDao
    abstract fun planDao(): PlanDao
}

/** v1→v2: 캘린더 플랜 테이블 추가(가산 — 기존 트레이닝/팔레트 보존). */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS plan_day (
                date TEXT NOT NULL PRIMARY KEY,
                trainingId TEXT NOT NULL,
                status TEXT NOT NULL,
                completedPercent INTEGER NOT NULL,
                actualSec INTEGER NOT NULL,
                completedAt INTEGER
            )
            """.trimIndent(),
        )
    }
}
