package com.paceup.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.paceup.core.database.entity.BlockEntity
import com.paceup.core.database.entity.PaceColorEntity
import com.paceup.core.database.entity.PlanDayEntity
import com.paceup.core.database.entity.SegmentEntity
import com.paceup.core.database.entity.TrainingBundleEntity
import com.paceup.core.database.entity.TrainingBundleItemEntity
import com.paceup.core.database.entity.TrainingEntity
import com.paceup.core.database.entity.TrainingRunHistoryEntity

@Database(
    entities = [
        PaceColorEntity::class,
        TrainingEntity::class,
        BlockEntity::class,
        SegmentEntity::class,
        PlanDayEntity::class,
        TrainingBundleEntity::class,
        TrainingBundleItemEntity::class,
        TrainingRunHistoryEntity::class,
    ],
    version = 3,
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

/** v2→v3: 트레이닝 묶음과 실행 이력 추가. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS training_bundle (
                id TEXT NOT NULL PRIMARY KEY,
                name TEXT NOT NULL,
                createdAt INTEGER NOT NULL,
                updatedAt INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS training_bundle_item (
                bundleId TEXT NOT NULL,
                trainingId TEXT NOT NULL,
                position INTEGER NOT NULL,
                PRIMARY KEY(bundleId, trainingId),
                FOREIGN KEY(bundleId) REFERENCES training_bundle(id) ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_training_bundle_item_bundleId ON training_bundle_item(bundleId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_training_bundle_item_trainingId ON training_bundle_item(trainingId)")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS training_run_history (
                id TEXT NOT NULL PRIMARY KEY,
                trainingId TEXT NOT NULL,
                trainingName TEXT NOT NULL,
                completedAt INTEGER NOT NULL,
                totalSec INTEGER NOT NULL,
                elapsedSec INTEGER NOT NULL,
                completedPercent INTEGER NOT NULL,
                skippedSegmentNumbers TEXT NOT NULL
            )
            """.trimIndent(),
        )
    }
}
