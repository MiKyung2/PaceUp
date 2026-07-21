package com.paceup.core.database.di

import android.content.Context
import androidx.room.Room
import com.paceup.core.database.MIGRATION_1_2
import com.paceup.core.database.MIGRATION_2_3
import com.paceup.core.database.PaceUpDatabase
import com.paceup.core.database.PaletteDao
import com.paceup.core.database.PlanDao
import com.paceup.core.database.TrainingDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): PaceUpDatabase =
        Room.databaseBuilder(context, PaceUpDatabase::class.java, "paceup.db")
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
            .build()

    @Provides
    fun providePaletteDao(database: PaceUpDatabase): PaletteDao = database.paletteDao()

    @Provides
    fun provideTrainingDao(database: PaceUpDatabase): TrainingDao = database.trainingDao()

    @Provides
    fun providePlanDao(database: PaceUpDatabase): PlanDao = database.planDao()
}
