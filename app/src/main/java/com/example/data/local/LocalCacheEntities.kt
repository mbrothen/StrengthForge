package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "cached_user_profiles")
data class CachedUserProfileEntity(
    @PrimaryKey val userId: String,
    val id: String,
    val displayName: String,
    val targetCalories: Int,
    val targetCaloriesMin: Int,
    val targetCaloriesMax: Int,
    val proteinGrams: Int,
    val carbsGrams: Int,
    val fatsGrams: Int,
    val totalWorkoutsLogged: Int,
    val totalLifetimeVolumeLbs: Double,
    val currentWeeklyStreak: Int,
    val googleSheetId: String,
    val googleSheetUrl: String,
    val lastSheetSyncAt: String,
    val autoSyncSheets: Boolean,
    val weightUnit: String,
    val defaultRestSeconds: Int,
    val restNotificationsEnabled: Boolean,
    val onboardingCompleted: Boolean,
    val fitnessGoal: String,
    val trainingSplit: String,
    val firstDayOfWeek: Int,
    val workoutRemindersEnabled: Boolean,
    val workoutReminderHour: Int,
    val workoutReminderMinute: Int,
    val bodyWeightLbs: Double? = null,
    val heightCm: Double? = null,
    val ageYears: Int? = null,
    val bodyGender: String = "",
    val mealPresetsJson: String,
    val equipmentPresetsJson: String = "[]",
    val updatedAtMs: Long,
    val needsRemoteSeedCheck: Boolean = false
)

@Entity(
    tableName = "cached_workouts",
    primaryKeys = ["userId", "id"],
    indices = [Index("userId")]
)
data class CachedWorkoutSessionEntity(
    val userId: String,
    val id: String,
    val name: String,
    val totalVolumeLbs: Double,
    val durationMinutes: Int,
    val notes: String,
    val exerciseCount: Int,
    val completedSetsCount: Int,
    val restSeconds: Int,
    val dateString: String,
    val createdAtMs: Long,
    val pendingSync: Boolean = false
)

@Entity(
    tableName = "cached_logs",
    primaryKeys = ["userId", "id"],
    indices = [Index("userId"), Index("workoutId"), Index("exerciseId")]
)
data class CachedWorkoutLogEntity(
    val userId: String,
    val id: String,
    val workoutId: String,
    val exerciseId: String,
    val exerciseName: String,
    val category: String,
    val trackingType: String,
    val setsJson: String,
    val maxWeightLbs: Double,
    val totalVolumeLbs: Double,
    val estimatedOneRepMaxLbs: Double,
    val bestDurationSeconds: Int,
    val totalDurationSeconds: Int,
    val totalReps: Int,
    val dateString: String,
    val dateMs: Long,
    val pendingSync: Boolean = false
)

@Entity(
    tableName = "cached_exercises",
    primaryKeys = ["userId", "id"],
    indices = [Index("userId")]
)
data class CachedExerciseRecordEntity(
    val userId: String,
    val id: String,
    val name: String,
    val category: String,
    val trackingType: String,
    val startingWeightLbs: Double,
    val currentMaxWeightLbs: Double,
    val personalRecord1RMLbs: Double,
    val percentIncrease: Double,
    val historyCount: Int,
    val defaultSets: Int,
    val defaultReps: Int,
    val defaultDurationSeconds: Int,
    val startingDurationSeconds: Int,
    val currentBestDurationSeconds: Int,
    val bestReps: Int,
    val isPrimary: Boolean,
    val primaryMusclesJson: String,
    val secondaryMusclesJson: String,
    val notes: String,
    val equipmentId: String = "",
    val barWeightLbs: Double? = null,
    val lastLoggedDateMs: Long,
    val pendingSync: Boolean = false
)

@Entity(
    tableName = "cached_routines",
    primaryKeys = ["userId", "id"],
    indices = [Index("userId")]
)
data class CachedRoutineEntity(
    val userId: String,
    val id: String,
    val name: String,
    val description: String,
    val targetMuscle: String,
    val exerciseIdsJson: String,
    val defaultSets: Int,
    val restSeconds: Int,
    val scheduledDaysJson: String,
    val createdAtMs: Long,
    val pendingSync: Boolean = false
)

@Entity(
    tableName = "cached_nutrition",
    primaryKeys = ["userId", "dateString"],
    indices = [Index("userId")]
)
data class CachedNutritionEntity(
    val userId: String,
    val dateString: String,
    val id: String,
    val calories: Int,
    val proteinG: Int,
    val carbsG: Int,
    val fatsG: Int,
    val mealsJson: String,
    val updatedAtMs: Long,
    val pendingSync: Boolean = false
)

@Entity(
    tableName = "cached_bodyweight",
    primaryKeys = ["userId", "dateString"],
    indices = [Index("userId")]
)
data class CachedBodyweightEntity(
    val userId: String,
    val dateString: String,
    val id: String,
    val weightLbs: Double,
    val bodyFatPercent: Double?,
    val notes: String,
    val updatedAtMs: Long,
    val pendingSync: Boolean = false
)

enum class SyncOpType {
    SAVE_WORKOUT,
    UPDATE_WORKOUT,
    UPDATE_WORKOUT_METADATA,
    DELETE_WORKOUT,
    SAVE_EXERCISE,
    DELETE_EXERCISE,
    SAVE_ROUTINE,
    DELETE_ROUTINE,
    LOG_BODYWEIGHT,
    DELETE_BODYWEIGHT,
    UPDATE_NUTRITION,
    SAVE_MEAL_PRESETS,
    SAVE_EQUIPMENT_PRESETS,
    UPDATE_MACRO_TARGETS,
    UPDATE_GOOGLE_SHEET_META,
    UPDATE_AUTO_SYNC_SHEETS,
    UPDATE_USER_PREFERENCES,
    UPDATE_BODY_PROFILE,
    COMPLETE_ONBOARDING,
    DELETE_ALL_USER_DATA
}

@Entity(
    tableName = "pending_sync_ops",
    indices = [Index("userId"), Index("opType")]
)
data class PendingSyncOpEntity(
    @PrimaryKey(autoGenerate = true) val opId: Long = 0,
    val userId: String,
    val opType: String,
    val entityId: String,
    val payloadJson: String,
    val createdAtMs: Long = System.currentTimeMillis(),
    val retryCount: Int = 0,
    val lastError: String? = null
)
