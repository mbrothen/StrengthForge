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
    version = 3,
    exportSchema = false
)
abstract class StrengthForgeDatabase : RoomDatabase() {
    abstract fun localCacheDao(): LocalCacheDao

    companion object {
        private const val DATABASE_NAME = "strengthforge_offline_cache.db"

        val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cached_user_profiles ADD COLUMN equipmentPresetsJson TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE cached_exercises ADD COLUMN equipmentId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE cached_exercises ADD COLUMN barWeightLbs REAL")
            }
        }

        val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cached_user_profiles ADD COLUMN bodyWeightLbs REAL")
                db.execSQL("ALTER TABLE cached_user_profiles ADD COLUMN heightCm REAL")
                db.execSQL("ALTER TABLE cached_user_profiles ADD COLUMN ageYears INTEGER")
                db.execSQL("ALTER TABLE cached_user_profiles ADD COLUMN bodyGender TEXT NOT NULL DEFAULT ''")
            }
        }

        @Volatile
        private var INSTANCE: StrengthForgeDatabase? = null

        fun getInstance(context: Context): StrengthForgeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    StrengthForgeDatabase::class.java,
                    DATABASE_NAME
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
