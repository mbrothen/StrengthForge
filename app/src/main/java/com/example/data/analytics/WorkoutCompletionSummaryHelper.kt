package com.example.data.analytics

import com.example.data.model.BodyGender
import com.example.data.model.ExerciseRecord
import com.example.data.model.ExerciseTrackingType
import com.example.data.model.WorkoutExerciseLog
import com.example.data.model.WorkoutSession
import com.example.ui.components.WorkoutBreakdownFormatter
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

data class ExerciseLiftDelta(
    val exerciseId: String,
    val exerciseName: String,
    val category: String,
    val trackingType: ExerciseTrackingType,
    val primaryMuscles: Set<AnatomyMuscle>,
    val secondaryMuscles: Set<AnatomyMuscle>,
    val bestWeightLbs: Double,
    val weightDeltaLbs: Double?,
    val percentDelta: Double?,
    val bestDurationSeconds: Int,
    val durationDeltaSeconds: Int?,
    val bestReps: Int,
    val repsDelta: Int?,
    val totalVolumeLbs: Double,
    val completedSetsCount: Int,
    val isNewPr: Boolean,
    val isFirstBaseline: Boolean
)

data class WorkoutCompletionSummary(
    val workoutSession: WorkoutSession,
    val logs: List<WorkoutExerciseLog>,
    val exercisesCatalog: List<ExerciseRecord>,
    val muscleProfile: WorkoutMuscleProfile,
    val totalVolumeLbs: Double,
    val previousWorkoutVolumeLbs: Double?,
    val volumeDeltaLbs: Double?,
    val volumePercentDelta: Double?,
    val estimatedCaloriesBurned: Int,
    val bodyweightUsedLbs: Double?,
    val heightCmUsed: Double? = null,
    val ageYearsUsed: Int? = null,
    val bodyGenderUsed: BodyGender? = null,
    val missingBodyProfileFields: List<String> = emptyList(),
    val durationMinutes: Int,
    val totalCompletedSets: Int,
    val totalReps: Int,
    val liftDeltas: List<ExerciseLiftDelta>,
    val prCount: Int,
    val isEditMode: Boolean = false
) {
    val hasCompleteBodyProfile: Boolean
        get() = missingBodyProfileFields.isEmpty()
}

object WorkoutCompletionSummaryHelper {

    private const val DEFAULT_BODYWEIGHT_LBS = 172.0 // ~78 kg fallback when no weigh-in logged
    private const val DEFAULT_HEIGHT_CM_MALE = 175.0
    private const val DEFAULT_HEIGHT_CM_FEMALE = 163.0
    private const val DEFAULT_AGE_YEARS = 30

    fun missingBodyProfileFields(
        bodyweightLbs: Double?,
        heightCm: Double?,
        ageYears: Int?,
        bodyGender: BodyGender?
    ): List<String> {
        return buildList {
            if (bodyweightLbs == null || bodyweightLbs <= 0.0) add("Weight")
            if (heightCm == null || heightCm <= 0.0) add("Height")
            if (ageYears == null || ageYears <= 0) add("Age")
            if (bodyGender == null) add("Gender")
        }
    }

    fun estimateCaloriesBurned(
        durationMinutes: Int,
        completedSets: Int,
        totalVolumeLbs: Double,
        bodyweightLbs: Double?,
        heightCm: Double? = null,
        ageYears: Int? = null,
        bodyGender: BodyGender? = null
    ): Int {
        val mins = maxOf(1, durationMinutes)
        val effectiveWeightKg = WeightUnitHelper.fromLbs(
            (bodyweightLbs?.takeIf { it > 0.0 } ?: DEFAULT_BODYWEIGHT_LBS).coerceIn(70.0, 500.0),
            WeightUnit.KG
        )
        val defaultHeight = if (bodyGender == BodyGender.FEMALE) DEFAULT_HEIGHT_CM_FEMALE else DEFAULT_HEIGHT_CM_MALE
        val effectiveHeightCm = (heightCm?.takeIf { it > 0.0 } ?: defaultHeight).coerceIn(120.0, 230.0)
        val effectiveAge = (ageYears?.takeIf { it > 0 } ?: DEFAULT_AGE_YEARS).coerceIn(13, 100)
        val genderOffset = bodyGender?.mifflinOffset ?: BodyGender.OTHER.mifflinOffset

        // Individualized Mifflin-St Jeor RMR (kcal/min) scaled by resistance-training MET intensity
        val bmrKcalPerDay = (10.0 * effectiveWeightKg + 6.25 * effectiveHeightCm - 5.0 * effectiveAge + genderOffset)
            .coerceAtLeast(800.0)
        val rmrPerMin = bmrKcalPerDay / 1440.0

        val setsPerMin = completedSets.toDouble() / mins.toDouble()
        val volumePerMin = totalVolumeLbs / mins.toDouble()
        val met = when {
            setsPerMin >= 0.55 || volumePerMin >= 350.0 -> 6.0
            setsPerMin >= 0.35 || volumePerMin >= 180.0 -> 5.2
            else -> 4.5
        }
        val kcal = met * rmrPerMin * mins
        return kcal.roundToInt().coerceAtLeast(10)
    }

    fun recalculateCalories(
        summary: WorkoutCompletionSummary,
        bodyweightLbs: Double?,
        heightCm: Double?,
        ageYears: Int?,
        bodyGender: BodyGender?
    ): WorkoutCompletionSummary {
        val effectiveWeight = bodyweightLbs?.takeIf { it > 0.0 }
        val effectiveHeight = heightCm?.takeIf { it > 0.0 }
        val effectiveAge = ageYears?.takeIf { it > 0 }
        val updatedCalories = estimateCaloriesBurned(
            durationMinutes = summary.durationMinutes,
            completedSets = summary.totalCompletedSets,
            totalVolumeLbs = summary.totalVolumeLbs,
            bodyweightLbs = effectiveWeight,
            heightCm = effectiveHeight,
            ageYears = effectiveAge,
            bodyGender = bodyGender
        )
        return summary.copy(
            estimatedCaloriesBurned = updatedCalories,
            bodyweightUsedLbs = effectiveWeight,
            heightCmUsed = effectiveHeight,
            ageYearsUsed = effectiveAge,
            bodyGenderUsed = bodyGender,
            missingBodyProfileFields = missingBodyProfileFields(
                bodyweightLbs = effectiveWeight,
                heightCm = effectiveHeight,
                ageYears = effectiveAge,
                bodyGender = bodyGender
            )
        )
    }

    fun buildSummary(
        workoutId: String,
        workoutName: String,
        durationMinutes: Int,
        notes: String,
        restSeconds: Int,
        workoutDate: Date,
        currentLogs: List<WorkoutExerciseLog>,
        priorLogs: List<WorkoutExerciseLog>,
        priorWorkouts: List<WorkoutSession>,
        exercisesCatalog: List<ExerciseRecord>,
        latestBodyweightLbs: Double?,
        heightCm: Double? = null,
        ageYears: Int? = null,
        bodyGender: BodyGender? = null,
        isEditMode: Boolean = false
    ): WorkoutCompletionSummary {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val dateString = sdf.format(workoutDate)

        val totalVolumeLbs = currentLogs.sumOf { it.totalVolumeLbs }
        val totalCompletedSets = currentLogs.sumOf { log ->
            val parsedCount = log.sets.count { (it["completed"] as? Boolean) ?: true }
            if (parsedCount > 0) parsedCount else log.sets.size.coerceAtLeast(1)
        }
        val totalReps = currentLogs.sumOf { it.totalReps }

        val session = WorkoutSession(
            id = workoutId,
            userId = currentLogs.firstOrNull()?.userId.orEmpty(),
            name = workoutName.ifBlank { "Strength Session" },
            totalVolumeLbs = totalVolumeLbs,
            durationMinutes = maxOf(1, durationMinutes),
            notes = notes,
            exerciseCount = currentLogs.size,
            completedSetsCount = totalCompletedSets,
            restSeconds = restSeconds,
            dateString = dateString,
            createdAt = Timestamp(workoutDate)
        )

        val comparablePriorWorkouts = priorWorkouts.filter { it.id != workoutId && it.totalVolumeLbs > 0.0 }
        val sameNamePrior = comparablePriorWorkouts.firstOrNull {
            it.name.equals(workoutName, ignoreCase = true)
        } ?: comparablePriorWorkouts.firstOrNull()

        val previousVol = sameNamePrior?.totalVolumeLbs
        val volumeDelta = previousVol?.let { Math.round((totalVolumeLbs - it) * 10.0) / 10.0 }
        val volumePctDelta = if (previousVol != null && previousVol > 0.0) {
            Math.round(((totalVolumeLbs - previousVol) / previousVol) * 1000.0) / 10.0
        } else {
            null
        }

        val effectiveWeight = latestBodyweightLbs?.takeIf { it > 0.0 }
        val effectiveHeight = heightCm?.takeIf { it > 0.0 }
        val effectiveAge = ageYears?.takeIf { it > 0 }
        val missingFields = missingBodyProfileFields(
            bodyweightLbs = effectiveWeight,
            heightCm = effectiveHeight,
            ageYears = effectiveAge,
            bodyGender = bodyGender
        )

        val calories = estimateCaloriesBurned(
            durationMinutes = durationMinutes,
            completedSets = totalCompletedSets,
            totalVolumeLbs = totalVolumeLbs,
            bodyweightLbs = effectiveWeight,
            heightCm = effectiveHeight,
            ageYears = effectiveAge,
            bodyGender = bodyGender
        )

        val muscleProfile = MuscleAnatomyHelper.computeWorkoutMuscleProfile(
            logs = currentLogs,
            catalog = exercisesCatalog,
            fallbackWorkoutName = workoutName
        )

        val liftDeltas = currentLogs.map { log ->
            computeExerciseDelta(
                currentLog = log,
                priorLogs = priorLogs.filter { it.workoutId != workoutId },
                catalog = exercisesCatalog
            )
        }

        return WorkoutCompletionSummary(
            workoutSession = session,
            logs = currentLogs,
            exercisesCatalog = exercisesCatalog,
            muscleProfile = muscleProfile,
            totalVolumeLbs = totalVolumeLbs,
            previousWorkoutVolumeLbs = previousVol,
            volumeDeltaLbs = volumeDelta,
            volumePercentDelta = volumePctDelta,
            estimatedCaloriesBurned = calories,
            bodyweightUsedLbs = effectiveWeight,
            heightCmUsed = effectiveHeight,
            ageYearsUsed = effectiveAge,
            bodyGenderUsed = bodyGender,
            missingBodyProfileFields = missingFields,
            durationMinutes = maxOf(1, durationMinutes),
            totalCompletedSets = totalCompletedSets,
            totalReps = totalReps,
            liftDeltas = liftDeltas,
            prCount = liftDeltas.count { it.isNewPr },
            isEditMode = isEditMode
        )
    }

    private fun computeExerciseDelta(
        currentLog: WorkoutExerciseLog,
        priorLogs: List<WorkoutExerciseLog>,
        catalog: List<ExerciseRecord>
    ): ExerciseLiftDelta {
        val catalogMatch = catalog.firstOrNull {
            (currentLog.exerciseId.isNotBlank() && it.id == currentLog.exerciseId) ||
                (currentLog.exerciseName.isNotBlank() && it.name.equals(currentLog.exerciseName, ignoreCase = true))
        }
        val trackingType = WorkoutBreakdownFormatter.resolveTrackingType(currentLog, catalog)
        val parsedSets = WorkoutBreakdownFormatter.parseSets(currentLog, trackingType)
        val bestReps = parsedSets.maxOfOrNull { it.reps } ?: 0
        val bestWeight = maxOf(currentLog.maxWeightLbs, parsedSets.maxOfOrNull { it.weightLbs } ?: 0.0)
        val bestDuration = maxOf(currentLog.bestDurationSeconds, parsedSets.maxOfOrNull { it.durationSeconds } ?: 0)
        val muscleMapping = MuscleAnatomyHelper.resolveExerciseMuscles(
            exerciseName = currentLog.exerciseName,
            category = currentLog.category.ifBlank { catalogMatch?.category ?: "General" },
            catalogRecord = catalogMatch
        )

        val matchingPriorLogs = priorLogs.filter { prior ->
            (currentLog.exerciseId.isNotBlank() && prior.exerciseId == currentLog.exerciseId) ||
                (currentLog.exerciseName.isNotBlank() && prior.exerciseName.equals(currentLog.exerciseName, ignoreCase = true))
        }

        val isFirstBaseline = matchingPriorLogs.isEmpty()

        return when (trackingType) {
            ExerciseTrackingType.TIMED_HOLD -> {
                val priorBestDur = matchingPriorLogs.maxOfOrNull { it.bestDurationSeconds }
                    ?: catalogMatch?.startingDurationSeconds?.takeIf { it > 0 && it != bestDuration }
                val durDelta = priorBestDur?.let { bestDuration - it }
                val pctDelta = if (priorBestDur != null && priorBestDur > 0) {
                    Math.round(((bestDuration - priorBestDur).toDouble() / priorBestDur) * 1000.0) / 10.0
                } else {
                    null
                }
                val isPr = matchingPriorLogs.isNotEmpty() &&
                    bestDuration > (matchingPriorLogs.maxOfOrNull { it.bestDurationSeconds } ?: 0)

                ExerciseLiftDelta(
                    exerciseId = currentLog.exerciseId,
                    exerciseName = currentLog.exerciseName.ifBlank { "Exercise" },
                    category = currentLog.category.ifBlank { "General" },
                    trackingType = trackingType,
                    primaryMuscles = muscleMapping.primary,
                    secondaryMuscles = muscleMapping.secondary,
                    bestWeightLbs = bestWeight,
                    weightDeltaLbs = null,
                    percentDelta = pctDelta,
                    bestDurationSeconds = bestDuration,
                    durationDeltaSeconds = durDelta,
                    bestReps = bestReps,
                    repsDelta = null,
                    totalVolumeLbs = currentLog.totalVolumeLbs,
                    completedSetsCount = parsedSets.size,
                    isNewPr = isPr,
                    isFirstBaseline = isFirstBaseline
                )
            }
            ExerciseTrackingType.BODYWEIGHT_REPS -> {
                val priorBestWeight = matchingPriorLogs.maxOfOrNull { it.maxWeightLbs }
                val priorBestReps = matchingPriorLogs.maxOfOrNull { prior ->
                    WorkoutBreakdownFormatter.parseSets(prior, trackingType).maxOfOrNull { it.reps } ?: 0
                }
                val weightDelta = priorBestWeight?.let { Math.round((bestWeight - it) * 10.0) / 10.0 }
                val repsDelta = priorBestReps?.let { bestReps - it }
                val pctDelta = when {
                    priorBestWeight != null && priorBestWeight > 0.0 -> {
                        Math.round(((bestWeight - priorBestWeight) / priorBestWeight) * 1000.0) / 10.0
                    }
                    priorBestReps != null && priorBestReps > 0 -> {
                        Math.round(((bestReps - priorBestReps).toDouble() / priorBestReps) * 1000.0) / 10.0
                    }
                    else -> null
                }
                val isPr = matchingPriorLogs.isNotEmpty() && (
                    (bestWeight > (priorBestWeight ?: 0.0)) ||
                        (bestWeight == (priorBestWeight ?: 0.0) && bestReps > (priorBestReps ?: 0))
                    )

                ExerciseLiftDelta(
                    exerciseId = currentLog.exerciseId,
                    exerciseName = currentLog.exerciseName.ifBlank { "Exercise" },
                    category = currentLog.category.ifBlank { "General" },
                    trackingType = trackingType,
                    primaryMuscles = muscleMapping.primary,
                    secondaryMuscles = muscleMapping.secondary,
                    bestWeightLbs = bestWeight,
                    weightDeltaLbs = weightDelta?.takeIf { abs(it) > 0.05 || bestWeight > 0.0 },
                    percentDelta = pctDelta,
                    bestDurationSeconds = bestDuration,
                    durationDeltaSeconds = null,
                    bestReps = bestReps,
                    repsDelta = repsDelta,
                    totalVolumeLbs = currentLog.totalVolumeLbs,
                    completedSetsCount = parsedSets.size,
                    isNewPr = isPr,
                    isFirstBaseline = isFirstBaseline
                )
            }
            ExerciseTrackingType.WEIGHTED -> {
                val priorBestWeight = matchingPriorLogs.maxOfOrNull { it.maxWeightLbs }
                    ?: catalogMatch?.startingWeightLbs?.takeIf { it > 0.0 }
                val weightDelta = priorBestWeight?.let { Math.round((bestWeight - it) * 10.0) / 10.0 }
                val pctDelta = if (priorBestWeight != null && priorBestWeight > 0.0) {
                    Math.round(((bestWeight - priorBestWeight) / priorBestWeight) * 1000.0) / 10.0
                } else {
                    null
                }
                val priorMaxFromLogs = matchingPriorLogs.maxOfOrNull { it.maxWeightLbs }
                val isPr = priorMaxFromLogs != null && bestWeight > priorMaxFromLogs

                ExerciseLiftDelta(
                    exerciseId = currentLog.exerciseId,
                    exerciseName = currentLog.exerciseName.ifBlank { "Exercise" },
                    category = currentLog.category.ifBlank { "General" },
                    trackingType = trackingType,
                    primaryMuscles = muscleMapping.primary,
                    secondaryMuscles = muscleMapping.secondary,
                    bestWeightLbs = bestWeight,
                    weightDeltaLbs = weightDelta,
                    percentDelta = pctDelta,
                    bestDurationSeconds = bestDuration,
                    durationDeltaSeconds = null,
                    bestReps = bestReps,
                    repsDelta = null,
                    totalVolumeLbs = currentLog.totalVolumeLbs,
                    completedSetsCount = parsedSets.size,
                    isNewPr = isPr,
                    isFirstBaseline = isFirstBaseline
                )
            }
        }
    }
}
