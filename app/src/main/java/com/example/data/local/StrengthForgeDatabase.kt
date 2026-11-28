package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CachedUserProfileEntity::class,
        CachedWorkoutSessionEntity::class,
        CachedWorkoutLogEntity::class,
        CachedExerciseRecordEntity::class,
        CachedRoutineEntity::class,
        CachedNutritionEntity::class,
        CachedBodyweightEntity::class,
        PendingSyncOpEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class StrengthForgeDatabase : RoomDatabase() {
    abstract fun localCacheDao(): LocalCacheDao

    companion object {
        private const val DATABASE_NAME = "strengthforge_offline_cache.db"

        @Volatile
        private var INSTANCE: StrengthForgeDatabase? = null

        fun getInstance(context: Context): StrengthForgeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    StrengthForgeDatabase::class.java,
                    DATABASE_NAME
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
