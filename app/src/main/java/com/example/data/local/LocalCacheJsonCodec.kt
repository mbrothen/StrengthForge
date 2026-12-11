package com.example.data.local

import com.example.data.model.BodyweightEntry
import com.example.data.model.DailyNutrition
import com.example.data.model.ExerciseRecord
import com.example.data.model.ExerciseSet
import com.example.data.model.ExerciseTrackingType
import com.example.data.model.MealEntry
import com.example.data.model.MealPreset
import com.example.data.model.UserProfile
import com.example.data.model.WorkoutExerciseLog
import com.example.data.model.WorkoutRoutine
import com.example.data.model.WorkoutSession
import com.example.data.repository.LoggedExerciseData
import com.google.firebase.Timestamp
import org.json.JSONArray
import org.json.JSONObject
import java.util.Date

object LocalCacheJsonCodec {

    fun encodeStringList(list: List<String>): String {
        val arr = JSONArray()
        list.forEach { arr.put(it) }
        return arr.toString()
    }

    fun decodeStringList(json: String?): List<String> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    add(arr.optString(i))
                }
            }
        }.getOrDefault(emptyList())
    }

    fun encodeIntList(list: List<Int>): String {
        val arr = JSONArray()
        list.forEach { arr.put(it) }
        return arr.toString()
    }

    fun decodeIntList(json: String?): List<Int> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    add(arr.optInt(i))
                }
            }
        }.getOrDefault(emptyList())
    }

    fun encodeMapList(list: List<Map<String, Any>>): String {
        val arr = JSONArray()
        list.forEach { map ->
            val obj = JSONObject()
            map.forEach { (k, v) ->
                obj.put(k, v)
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    fun decodeMapList(json: String?): List<Map<String, Any>> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val map = mutableMapOf<String, Any>()
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        val value = obj.opt(key)
                        if (value != null && value != JSONObject.NULL) {
                            map[key] = value
                        }
                    }
                    add(map)
                }
            }
        }.getOrDefault(emptyList())
    }

    fun encodeExerciseSets(sets: List<ExerciseSet>): String {
        return encodeMapList(sets.map { it.toMap() })
    }

    fun decodeExerciseSets(json: String?): List<ExerciseSet> {
        return decodeMapList(json).map { ExerciseSet.fromMap(it) }
    }

    fun encodeLoggedExerciseData(entries: List<LoggedExerciseData>): String {
        val arr = JSONArray()
        entries.forEach { entry ->
            val obj = JSONObject().apply {
                put("exerciseId", entry.exerciseId)
                put("exerciseName", entry.exerciseName)
                put("category", entry.category)
                put("maxWeight", entry.maxWeight)
                put("totalVolume", entry.totalVolume)
                put("estimated1RM", entry.estimated1RM)
                put("trackingType", entry.trackingType.id)
                put("bestDurationSeconds", entry.bestDurationSeconds)
                put("totalDurationSeconds", entry.totalDurationSeconds)
                put("totalReps", entry.totalReps)
                put("setsJson", encodeExerciseSets(entry.sets))
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    fun decodeLoggedExerciseData(json: String?): List<LoggedExerciseData> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        LoggedExerciseData(
                            exerciseId = obj.optString("exerciseId"),
                            exerciseName = obj.optString("exerciseName"),
                            category = obj.optString("category", "Chest"),
                            sets = decodeExerciseSets(obj.optString("setsJson")),
                            maxWeight = obj.optDouble("maxWeight", 0.0),
                            totalVolume = obj.optDouble("totalVolume", 0.0),
                            estimated1RM = obj.optDouble("estimated1RM", 0.0),
                            trackingType = ExerciseTrackingType.fromString(obj.optString("trackingType")),
                            bestDurationSeconds = obj.optInt("bestDurationSeconds", 0),
                            totalDurationSeconds = obj.optInt("totalDurationSeconds", 0),
                            totalReps = obj.optInt("totalReps", 0)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun encodeMealEntries(meals: List<MealEntry>): String {
        return encodeMapList(meals.map { it.toMap() })
    }

    fun decodeMealEntries(json: String?): List<MealEntry> {
        return decodeMapList(json).map { MealEntry.fromMap(it) }
    }

    fun encodeMealPresets(presets: List<MealPreset>): String {
        return encodeMapList(presets.map { it.toMap() })
    }

    fun decodeMealPresets(json: String?): List<MealPreset> {
        return decodeMapList(json).mapNotNull { MealPreset.fromMap(it) }
    }

    fun encodeEquipmentPresets(presets: List<com.example.data.analytics.BarEquipment>): String {
        return encodeMapList(presets.map { it.toMap() })
    }

    fun decodeEquipmentPresets(json: String?): List<com.example.data.analytics.BarEquipment> {
        return decodeMapList(json).mapNotNull { com.example.data.analytics.BarEquipment.fromMap(it) }
    }
}

fun UserProfile.toEntity(
    overrideUserId: String = userId.ifBlank { id },
    needsRemoteSeedCheck: Boolean = false
): CachedUserProfileEntity {
    val resolvedUserId = overrideUserId.ifBlank { userId.ifBlank { id } }
    return CachedUserProfileEntity(
        userId = resolvedUserId,
        id = id.ifBlank { resolvedUserId },
        displayName = displayName,
        targetCalories = targetCalories,
        targetCaloriesMin = targetCaloriesMin,
        targetCaloriesMax = targetCaloriesMax,
        proteinGrams = proteinGrams,
        carbsGrams = carbsGrams,
        fatsGrams = fatsGrams,
        totalWorkoutsLogged = totalWorkoutsLogged,
        totalLifetimeVolumeLbs = totalLifetimeVolumeLbs,
        currentWeeklyStreak = currentWeeklyStreak,
        googleSheetId = googleSheetId,
        googleSheetUrl = googleSheetUrl,
        lastSheetSyncAt = lastSheetSyncAt,
        autoSyncSheets = autoSyncSheets,
        weightUnit = weightUnit,
        defaultRestSeconds = defaultRestSeconds,
        restNotificationsEnabled = restNotificationsEnabled,
        onboardingCompleted = onboardingCompleted,
        fitnessGoal = fitnessGoal,
        trainingSplit = trainingSplit,
        firstDayOfWeek = firstDayOfWeek,
        workoutRemindersEnabled = workoutRemindersEnabled,
        workoutReminderHour = workoutReminderHour,
        workoutReminderMinute = workoutReminderMinute,
        bodyWeightLbs = bodyWeightLbs,
        heightCm = heightCm,
        ageYears = ageYears,
        bodyGender = bodyGender,
        mealPresetsJson = LocalCacheJsonCodec.encodeMapList(mealPresets),
        equipmentPresetsJson = LocalCacheJsonCodec.encodeMapList(equipmentPresets),
        updatedAtMs = updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
        needsRemoteSeedCheck = needsRemoteSeedCheck
    )
}

fun CachedUserProfileEntity.toDomain(): UserProfile = UserProfile(
    id = id.ifBlank { userId },
    userId = userId,
    displayName = displayName,
    targetCalories = targetCalories,
    targetCaloriesMin = targetCaloriesMin,
    targetCaloriesMax = targetCaloriesMax,
    proteinGrams = proteinGrams,
    carbsGrams = carbsGrams,
    fatsGrams = fatsGrams,
    totalWorkoutsLogged = totalWorkoutsLogged,
    totalLifetimeVolumeLbs = totalLifetimeVolumeLbs,
    currentWeeklyStreak = currentWeeklyStreak,
    googleSheetId = googleSheetId,
    googleSheetUrl = googleSheetUrl,
    lastSheetSyncAt = lastSheetSyncAt,
    autoSyncSheets = autoSyncSheets,
    weightUnit = weightUnit,
    defaultRestSeconds = defaultRestSeconds,
    restNotificationsEnabled = restNotificationsEnabled,
    onboardingCompleted = onboardingCompleted,
    fitnessGoal = fitnessGoal,
    trainingSplit = trainingSplit,
    firstDayOfWeek = firstDayOfWeek,
    workoutRemindersEnabled = workoutRemindersEnabled,
    workoutReminderHour = workoutReminderHour,
    workoutReminderMinute = workoutReminderMinute,
    bodyWeightLbs = bodyWeightLbs,
    heightCm = heightCm,
    ageYears = ageYears,
    bodyGender = bodyGender,
    mealPresets = LocalCacheJsonCodec.decodeMapList(mealPresetsJson),
    equipmentPresets = LocalCacheJsonCodec.decodeMapList(equipmentPresetsJson),
    updatedAt = if (updatedAtMs > 0L) Timestamp(Date(updatedAtMs)) else null
)

fun WorkoutSession.toEntity(
    overrideUserId: String = userId,
    pendingSync: Boolean = false
): CachedWorkoutSessionEntity = CachedWorkoutSessionEntity(
    userId = overrideUserId.ifBlank { userId },
    id = id,
    name = name,
    totalVolumeLbs = totalVolumeLbs,
    durationMinutes = durationMinutes,
    notes = notes,
    exerciseCount = exerciseCount,
    completedSetsCount = completedSetsCount,
    restSeconds = restSeconds,
    dateString = dateString,
    createdAtMs = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
    pendingSync = pendingSync
)

fun CachedWorkoutSessionEntity.toDomain(): WorkoutSession = WorkoutSession(
    id = id,
    userId = userId,
    name = name,
    totalVolumeLbs = totalVolumeLbs,
    durationMinutes = durationMinutes,
    notes = notes,
    exerciseCount = exerciseCount,
    completedSetsCount = completedSetsCount,
    restSeconds = restSeconds,
    dateString = dateString,
    createdAt = if (createdAtMs > 0L) Timestamp(Date(createdAtMs)) else null
)

fun WorkoutExerciseLog.toEntity(
    overrideUserId: String = userId,
    pendingSync: Boolean = false
): CachedWorkoutLogEntity = CachedWorkoutLogEntity(
    userId = overrideUserId.ifBlank { userId },
    id = id,
    workoutId = workoutId,
    exerciseId = exerciseId,
    exerciseName = exerciseName,
    category = category,
    trackingType = trackingType,
    setsJson = LocalCacheJsonCodec.encodeMapList(sets),
    maxWeightLbs = maxWeightLbs,
    totalVolumeLbs = totalVolumeLbs,
    estimatedOneRepMaxLbs = estimatedOneRepMaxLbs,
    bestDurationSeconds = bestDurationSeconds,
    totalDurationSeconds = totalDurationSeconds,
    totalReps = totalReps,
    dateString = dateString,
    dateMs = date?.toDate()?.time ?: System.currentTimeMillis(),
    pendingSync = pendingSync
)

fun CachedWorkoutLogEntity.toDomain(): WorkoutExerciseLog = WorkoutExerciseLog(
    id = id,
    workoutId = workoutId,
    userId = userId,
    exerciseId = exerciseId,
    exerciseName = exerciseName,
    category = category,
    trackingType = trackingType,
    sets = LocalCacheJsonCodec.decodeMapList(setsJson),
    maxWeightLbs = maxWeightLbs,
    totalVolumeLbs = totalVolumeLbs,
    estimatedOneRepMaxLbs = estimatedOneRepMaxLbs,
    bestDurationSeconds = bestDurationSeconds,
    totalDurationSeconds = totalDurationSeconds,
    totalReps = totalReps,
    dateString = dateString,
    date = if (dateMs > 0L) Timestamp(Date(dateMs)) else null
)

fun ExerciseRecord.toEntity(
    overrideUserId: String = userId,
    pendingSync: Boolean = false
): CachedExerciseRecordEntity = CachedExerciseRecordEntity(
    userId = overrideUserId.ifBlank { userId },
    id = id,
    name = name,
    category = category,
    trackingType = trackingType,
    startingWeightLbs = startingWeightLbs,
    currentMaxWeightLbs = currentMaxWeightLbs,
    personalRecord1RMLbs = personalRecord1RMLbs,
    percentIncrease = percentIncrease,
    historyCount = historyCount,
    defaultSets = defaultSets,
    defaultReps = defaultReps,
    defaultDurationSeconds = defaultDurationSeconds,
    startingDurationSeconds = startingDurationSeconds,
    currentBestDurationSeconds = currentBestDurationSeconds,
    bestReps = bestReps,
    isPrimary = isPrimary,
    primaryMusclesJson = LocalCacheJsonCodec.encodeStringList(primaryMuscles),
    secondaryMusclesJson = LocalCacheJsonCodec.encodeStringList(secondaryMuscles),
    notes = notes,
    equipmentId = equipmentId,
    barWeightLbs = barWeightLbs,
    lastLoggedDateMs = lastLoggedDate?.toDate()?.time ?: System.currentTimeMillis(),
    pendingSync = pendingSync
)

fun CachedExerciseRecordEntity.toDomain(): ExerciseRecord = ExerciseRecord(
    id = id,
    userId = userId,
    name = name,
    category = category,
    trackingType = trackingType,
    startingWeightLbs = startingWeightLbs,
    currentMaxWeightLbs = currentMaxWeightLbs,
    personalRecord1RMLbs = personalRecord1RMLbs,
    percentIncrease = percentIncrease,
    historyCount = historyCount,
    defaultSets = defaultSets,
    defaultReps = defaultReps,
    defaultDurationSeconds = defaultDurationSeconds,
    startingDurationSeconds = startingDurationSeconds,
    currentBestDurationSeconds = currentBestDurationSeconds,
    bestReps = bestReps,
    isPrimary = isPrimary,
    primaryMuscles = LocalCacheJsonCodec.decodeStringList(primaryMusclesJson),
    secondaryMuscles = LocalCacheJsonCodec.decodeStringList(secondaryMusclesJson),
    notes = notes,
    equipmentId = equipmentId,
    barWeightLbs = barWeightLbs,
    lastLoggedDate = if (lastLoggedDateMs > 0L) Timestamp(Date(lastLoggedDateMs)) else null
)

fun WorkoutRoutine.toEntity(
    overrideUserId: String = userId,
    pendingSync: Boolean = false
): CachedRoutineEntity = CachedRoutineEntity(
    userId = overrideUserId.ifBlank { userId },
    id = id,
    name = name,
    description = description,
    targetMuscle = targetMuscle,
    exerciseIdsJson = LocalCacheJsonCodec.encodeStringList(exerciseIds),
    defaultSets = defaultSets,
    restSeconds = restSeconds,
    scheduledDaysJson = LocalCacheJsonCodec.encodeIntList(scheduledDays),
    createdAtMs = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
    pendingSync = pendingSync
)

fun CachedRoutineEntity.toDomain(): WorkoutRoutine = WorkoutRoutine(
    id = id,
    userId = userId,
    name = name,
    description = description,
    targetMuscle = targetMuscle,
    exerciseIds = LocalCacheJsonCodec.decodeStringList(exerciseIdsJson),
    defaultSets = defaultSets,
    restSeconds = restSeconds,
    scheduledDays = LocalCacheJsonCodec.decodeIntList(scheduledDaysJson),
    createdAt = if (createdAtMs > 0L) Timestamp(Date(createdAtMs)) else null
)

fun DailyNutrition.toEntity(
    overrideUserId: String = userId,
    pendingSync: Boolean = false
): CachedNutritionEntity {
    val resolvedDate = dateString.ifBlank { id }
    return CachedNutritionEntity(
        userId = overrideUserId.ifBlank { userId },
        dateString = resolvedDate,
        id = id.ifBlank { resolvedDate },
        calories = calories,
        proteinG = proteinG,
        carbsG = carbsG,
        fatsG = fatsG,
        mealsJson = LocalCacheJsonCodec.encodeMapList(meals),
        updatedAtMs = updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
        pendingSync = pendingSync
    )
}

fun CachedNutritionEntity.toDomain(): DailyNutrition = DailyNutrition(
    id = id.ifBlank { dateString },
    userId = userId,
    dateString = dateString,
    calories = calories,
    proteinG = proteinG,
    carbsG = carbsG,
    fatsG = fatsG,
    meals = LocalCacheJsonCodec.decodeMapList(mealsJson),
    updatedAt = if (updatedAtMs > 0L) Timestamp(Date(updatedAtMs)) else null
)

fun BodyweightEntry.toEntity(
    overrideUserId: String = userId,
    pendingSync: Boolean = false
): CachedBodyweightEntity {
    val resolvedDate = dateString.ifBlank { id }
    return CachedBodyweightEntity(
        userId = overrideUserId.ifBlank { userId },
        dateString = resolvedDate,
        id = id.ifBlank { resolvedDate },
        weightLbs = weightLbs,
        bodyFatPercent = bodyFatPercent,
        notes = notes,
        updatedAtMs = updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
        pendingSync = pendingSync
    )
}

fun CachedBodyweightEntity.toDomain(): BodyweightEntry = BodyweightEntry(
    id = id.ifBlank { dateString },
    userId = userId,
    dateString = dateString,
    weightLbs = weightLbs,
    bodyFatPercent = bodyFatPercent,
    notes = notes,
    updatedAt = if (updatedAtMs > 0L) Timestamp(Date(updatedAtMs)) else null
)
