package com.example

import com.example.data.analytics.AnatomyMuscle
import com.example.data.analytics.WeightUnit
import com.example.data.analytics.WorkoutCompletionSummaryHelper
import com.example.data.model.BodyweightEntry
import com.example.data.model.DailyNutrition
import com.example.data.model.ExerciseRecord
import com.example.data.model.ExerciseTrackingType
import com.example.data.model.MealEntry
import com.example.data.model.MealPreset
import com.example.data.model.UserProfile
import com.example.data.model.WorkoutExerciseLog
import com.example.data.model.WorkoutRoutine
import com.example.data.model.WorkoutSession
import com.example.data.onboarding.FitnessGoal
import com.example.data.onboarding.TrainingSplit
import com.example.data.repository.LoggedExerciseData
import com.example.data.repository.WorkoutDataRepository
import com.example.data.schedule.Weekday
import com.example.viewmodel.WorkoutViewModel
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Date

private class SummaryFakeRepository : WorkoutDataRepository {
    val profileFlow = MutableStateFlow(
        UserProfile(
            id = "u_summary",
            userId = "u_summary",
            onboardingCompleted = true
        )
    )
    val workoutsFlow = MutableStateFlow<List<WorkoutSession>>(emptyList())
    val exercisesFlow = MutableStateFlow<List<ExerciseRecord>>(emptyList())
    val routinesFlow = MutableStateFlow<List<WorkoutRoutine>>(emptyList())
    val logsFlow = MutableStateFlow<List<WorkoutExerciseLog>>(emptyList())
    val nutritionFlow = MutableStateFlow<DailyNutrition?>(null)
    val nutritionHistoryFlow = MutableStateFlow<List<DailyNutrition>>(emptyList())
    val bodyweightFlow = MutableStateFlow<List<BodyweightEntry>>(emptyList())

    override fun observeUserProfile(userId: String): Flow<UserProfile> = profileFlow
    override fun observeWorkouts(userId: String): Flow<List<WorkoutSession>> = workoutsFlow
    override fun observeExerciseRecords(userId: String): Flow<List<ExerciseRecord>> = exercisesFlow
    override fun observeRoutines(userId: String): Flow<List<WorkoutRoutine>> = routinesFlow
    override fun observeLogs(userId: String): Flow<List<WorkoutExerciseLog>> = logsFlow
    override fun observeNutrition(userId: String, dateString: String): Flow<DailyNutrition?> = nutritionFlow
    override fun observeNutritionHistory(userId: String): Flow<List<DailyNutrition>> = nutritionHistoryFlow
    override fun observeBodyweightLogs(userId: String): Flow<List<BodyweightEntry>> = bodyweightFlow

    override suspend fun logBodyweight(userId: String, dateString: String, weightLbs: Double, bodyFatPercent: Double?, notes: String) {}
    override suspend fun deleteBodyweightEntry(userId: String, dateString: String) {}
    override suspend fun saveExercise(userId: String, exercise: ExerciseRecord): String = exercise.id
    override suspend fun deleteExercise(userId: String, exerciseId: String) {}
    override suspend fun saveRoutine(userId: String, routine: WorkoutRoutine): String = routine.id
    override suspend fun deleteRoutine(userId: String, routineId: String) {}
    override suspend fun seedInitialDataIfNeeded(userId: String) {}

    override suspend fun saveWorkout(
        userId: String,
        workoutName: String,
        durationMinutes: Int,
        notes: String,
        exerciseEntries: List<LoggedExerciseData>,
        customDate: Date?,
        restSeconds: Int
    ): String = "workout_new_1"

    override suspend fun updateWorkoutWithExercises(
        userId: String,
        workoutId: String,
        workoutName: String,
        durationMinutes: Int,
        notes: String,
        exerciseEntries: List<LoggedExerciseData>,
        customDate: Date?,
        restSeconds: Int
    ) {}

    override suspend fun updateWorkoutMetadata(
        userId: String,
        workout: WorkoutSession,
        newName: String,
        newDate: Date,
        newDurationMinutes: Int,
        newNotes: String,
        newTotalVolumeLbs: Double
    ) {}

    override suspend fun deleteWorkout(userId: String, workout: WorkoutSession) {}
    override suspend fun updateNutrition(userId: String, dateString: String, calories: Int, protein: Int, carbs: Int, fats: Int, meals: List<MealEntry>) {}
    override suspend fun saveMealPresets(userId: String, presets: List<MealPreset>) {}
    override suspend fun updateMacroTargets(userId: String, targetCalories: Int, targetMin: Int, targetMax: Int, proteinG: Int, carbsG: Int, fatsG: Int) {}
    override suspend fun updateGoogleSheetMetadata(userId: String, sheetId: String, sheetUrl: String, lastSyncAt: String) {}
    override suspend fun updateAutoSyncSheets(userId: String, enabled: Boolean) {}

    override suspend fun updateUserPreferences(
        userId: String,
        weightUnit: WeightUnit?,
        defaultRestSeconds: Int?,
        restNotificationsEnabled: Boolean?,
        onboardingCompleted: Boolean?,
        firstDayOfWeek: Weekday?,
        workoutRemindersEnabled: Boolean?,
        workoutReminderHour: Int?,
        workoutReminderMinute: Int?
    ) {}

    override suspend fun completeOnboarding(userId: String, goal: FitnessGoal, split: TrainingSplit, weightUnit: WeightUnit) {}
    override suspend fun deleteAllUserData(userId: String) {}
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WorkoutCompletionSummaryTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `estimateCaloriesBurned scales with bodyweight, duration, and intensity`() {
        val heavyHighIntensity = WorkoutCompletionSummaryHelper.estimateCaloriesBurned(
            durationMinutes = 60,
            completedSets = 36,
            totalVolumeLbs = 22000.0,
            bodyweightLbs = 200.0
        )
        val lighterModerate = WorkoutCompletionSummaryHelper.estimateCaloriesBurned(
            durationMinutes = 30,
            completedSets = 10,
            totalVolumeLbs = 4000.0,
            bodyweightLbs = 150.0
        )
        val fallbackWeight = WorkoutCompletionSummaryHelper.estimateCaloriesBurned(
            durationMinutes = 45,
            completedSets = 20,
            totalVolumeLbs = 10000.0,
            bodyweightLbs = null
        )

        assertTrue("High intensity 60m should exceed moderate 30m", heavyHighIntensity > lighterModerate)
        assertTrue("Fallback calories should be realistic > 150 kcal", fallbackWeight > 150)
    }

    @Test
    fun `buildSummary computes weight delta, percent gain, PRs, calories, and custom muscle map`() {
        val bench = ExerciseRecord(
            id = "bench_1",
            name = "Barbell Bench Press",
            category = "Chest"
        )
        val customFinish = ExerciseRecord(
            id = "custom_landmine",
            name = "Custom Finisher",
            category = "Custom",
            primaryMuscles = listOf("REAR_SHOULDERS"),
            secondaryMuscles = listOf("UPPER_BACK")
        )
        val plank = ExerciseRecord(
            id = "plank_1",
            name = "Weighted Plank",
            category = "Core",
            trackingType = ExerciseTrackingType.TIMED_HOLD.id
        )

        val priorWorkouts = listOf(
            WorkoutSession(
                id = "w_prev",
                name = "Push Day A",
                totalVolumeLbs = 10000.0,
                durationMinutes = 50,
                createdAt = Timestamp(Date(System.currentTimeMillis() - 86_400_000L * 4))
            )
        )
        val priorLogs = listOf(
            WorkoutExerciseLog(
                id = "log_prev_bench",
                workoutId = "w_prev",
                exerciseId = "bench_1",
                exerciseName = "Barbell Bench Press",
                category = "Chest",
                maxWeightLbs = 200.0,
                totalVolumeLbs = 6000.0,
                sets = listOf(mapOf("weightLbs" to 200.0, "reps" to 5, "completed" to true))
            ),
            WorkoutExerciseLog(
                id = "log_prev_plank",
                workoutId = "w_prev",
                exerciseId = "plank_1",
                exerciseName = "Weighted Plank",
                category = "Core",
                trackingType = ExerciseTrackingType.TIMED_HOLD.id,
                bestDurationSeconds = 60,
                sets = listOf(mapOf("durationSeconds" to 60, "weightLbs" to 0.0, "completed" to true))
            )
        )

        val currentLogs = listOf(
            WorkoutExerciseLog(
                id = "log_cur_bench",
                workoutId = "w_cur",
                exerciseId = "bench_1",
                exerciseName = "Barbell Bench Press",
                category = "Chest",
                maxWeightLbs = 210.0,
                totalVolumeLbs = 7500.0,
                totalReps = 20,
                sets = listOf(
                    mapOf("weightLbs" to 210.0, "reps" to 5, "completed" to true),
                    mapOf("weightLbs" to 200.0, "reps" to 8, "completed" to true)
                )
            ),
            WorkoutExerciseLog(
                id = "log_cur_custom",
                workoutId = "w_cur",
                exerciseId = "custom_landmine",
                exerciseName = "Custom Finisher",
                category = "Custom",
                maxWeightLbs = 45.0,
                totalVolumeLbs = 4500.0,
                totalReps = 30,
                sets = listOf(mapOf("weightLbs" to 45.0, "reps" to 15, "completed" to true))
            ),
            WorkoutExerciseLog(
                id = "log_cur_plank",
                workoutId = "w_cur",
                exerciseId = "plank_1",
                exerciseName = "Weighted Plank",
                category = "Core",
                trackingType = ExerciseTrackingType.TIMED_HOLD.id,
                bestDurationSeconds = 75,
                sets = listOf(mapOf("durationSeconds" to 75, "weightLbs" to 0.0, "completed" to true))
            )
        )

        val summary = WorkoutCompletionSummaryHelper.buildSummary(
            workoutId = "w_cur",
            workoutName = "Push Day A",
            durationMinutes = 55,
            notes = "Felt strong",
            restSeconds = 90,
            workoutDate = Date(),
            currentLogs = currentLogs,
            priorLogs = priorLogs,
            priorWorkouts = priorWorkouts,
            exercisesCatalog = listOf(bench, customFinish, plank),
            latestBodyweightLbs = 180.0
        )

        assertEquals(12000.0, summary.totalVolumeLbs, 0.01)
        assertEquals(2000.0, summary.volumeDeltaLbs ?: 0.0, 0.01)
        assertEquals(20.0, summary.volumePercentDelta ?: 0.0, 0.01)
        assertTrue(summary.estimatedCaloriesBurned > 200)
        assertEquals(180.0, summary.bodyweightUsedLbs ?: 0.0, 0.01)
        assertEquals(2, summary.prCount)

        val benchDelta = summary.liftDeltas.first { it.exerciseId == "bench_1" }
        assertEquals(10.0, benchDelta.weightDeltaLbs ?: 0.0, 0.01)
        assertEquals(5.0, benchDelta.percentDelta ?: 0.0, 0.01)
        assertTrue(benchDelta.isNewPr)

        val plankDelta = summary.liftDeltas.first { it.exerciseId == "plank_1" }
        assertEquals(15, plankDelta.durationDeltaSeconds)
        assertEquals(25.0, plankDelta.percentDelta ?: 0.0, 0.01)
        assertTrue(plankDelta.isNewPr)

        val customDelta = summary.liftDeltas.first { it.exerciseId == "custom_landmine" }
        assertTrue(customDelta.isFirstBaseline)
        assertFalse(customDelta.isNewPr)

        // Muscle profile must include Bench primaries + Custom explicit muscles without duplicating primary as secondary
        assertTrue(summary.muscleProfile.primaryMuscles.contains(AnatomyMuscle.CHEST))
        assertTrue(summary.muscleProfile.primaryMuscles.contains(AnatomyMuscle.REAR_SHOULDERS))
        assertTrue(summary.muscleProfile.secondaryMuscles.contains(AnatomyMuscle.UPPER_BACK))
        assertTrue(summary.muscleProfile.secondaryMuscles.contains(AnatomyMuscle.TRICEPS))
    }

    @Test
    fun `finishWorkout populates lastCompletedWorkoutSummary and clearCompletedWorkoutSummary resets it`() = runTest(testDispatcher) {
        val repo = SummaryFakeRepository()
        val bench = ExerciseRecord(
            id = "bench_vm",
            name = "Barbell Bench Press",
            category = "Chest",
            startingWeightLbs = 135.0,
            currentMaxWeightLbs = 185.0,
            defaultSets = 3,
            defaultReps = 8
        )
        repo.exercisesFlow.value = listOf(bench)
        repo.workoutsFlow.value = listOf(
            WorkoutSession(
                id = "w_old",
                name = "Chest Focus",
                totalVolumeLbs = 3600.0,
                durationMinutes = 40
            )
        )
        repo.logsFlow.value = listOf(
            WorkoutExerciseLog(
                id = "l_old",
                workoutId = "w_old",
                exerciseId = "bench_vm",
                exerciseName = "Barbell Bench Press",
                category = "Chest",
                maxWeightLbs = 185.0,
                totalVolumeLbs = 3600.0
            )
        )
        repo.bodyweightFlow.value = listOf(
            BodyweightEntry(id = "2026-11-28", userId = "u_summary", dateString = "2026-11-28", weightLbs = 176.0)
        )

        val vm = WorkoutViewModel(repository = repo, currentUserId = "u_summary")
        val jobs = listOf(
            launch { vm.exercises.collect {} },
            launch { vm.workouts.collect {} },
            launch { vm.logs.collect {} },
            launch { vm.bodyweightSummary.collect {} }
        )
        advanceUntilIdle()

        vm.startCustomWorkout(
            workoutName = "Chest Focus",
            selectedExercises = listOf(bench),
            restSeconds = 90
        )
        // Upgrade set 0 weight from 185 -> 205 lbs and complete all 3 sets
        vm.updateSet(exerciseIndex = 0, setIndex = 0, weight = 205.0, reps = 8, completed = true)
        vm.updateSet(exerciseIndex = 0, setIndex = 1, weight = 185.0, reps = 8, completed = true)
        vm.updateSet(exerciseIndex = 0, setIndex = 2, weight = 185.0, reps = 8, completed = true)
        vm.cancelRestTimer()

        var callbackId: String? = null
        vm.finishWorkout(notes = "PR day") { callbackId = it }
        advanceUntilIdle()

        assertEquals("workout_new_1", callbackId)
        assertFalse(vm.isWorkoutActive.value)

        val summary = vm.lastCompletedWorkoutSummary.value
        assertNotNull("Summary should be populated immediately after finishWorkout", summary)
        assertEquals("Chest Focus", summary!!.workoutSession.name)
        assertEquals(1, summary.prCount)
        assertEquals(20.0, summary.liftDeltas.first().weightDeltaLbs ?: 0.0, 0.01)
        assertTrue(summary.muscleProfile.primaryMuscles.contains(AnatomyMuscle.CHEST))
        assertTrue(summary.estimatedCaloriesBurned >= 10)

        vm.clearCompletedWorkoutSummary()
        assertNull(vm.lastCompletedWorkoutSummary.value)

        jobs.forEach { it.cancel() }
    }
}
