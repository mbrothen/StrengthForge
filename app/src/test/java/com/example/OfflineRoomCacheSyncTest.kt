package com.example

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.analytics.WeightUnit
import com.example.data.local.ConnectivityObserver
import com.example.data.local.StrengthForgeDatabase
import com.example.data.model.BodyweightEntry
import com.example.data.model.DailyNutrition
import com.example.data.model.ExerciseRecord
import com.example.data.model.ExerciseSet
import com.example.data.model.MealEntry
import com.example.data.model.MealPreset
import com.example.data.model.UserProfile
import com.example.data.model.WorkoutExerciseLog
import com.example.data.model.WorkoutRoutine
import com.example.data.model.WorkoutSession
import com.example.data.onboarding.FitnessGoal
import com.example.data.onboarding.TrainingSplit
import com.example.data.repository.LoggedExerciseData
import com.example.data.repository.OfflineFirstWorkoutRepository
import com.example.data.repository.RemoteWorkoutSyncTarget
import com.example.data.schedule.Weekday
import com.example.viewmodel.UiState
import com.example.viewmodel.WorkoutViewModel
import com.google.firebase.Timestamp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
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

private class FakeConnectivityObserver(initialOnline: Boolean) : ConnectivityObserver {
    override val isOnline = MutableStateFlow(initialOnline)
}

private class FakeRemoteFirestoreTarget : RemoteWorkoutSyncTarget {
    val profileFlow = MutableStateFlow(UserProfile(id = "u_offline", userId = "u_offline"))
    val workoutsFlow = MutableStateFlow<List<WorkoutSession>>(emptyList())
    val exercisesFlow = MutableStateFlow<List<ExerciseRecord>>(emptyList())
    val routinesFlow = MutableStateFlow<List<WorkoutRoutine>>(emptyList())
    val logsFlow = MutableStateFlow<List<WorkoutExerciseLog>>(emptyList())
    val nutritionFlow = MutableStateFlow<DailyNutrition?>(null)
    val nutritionHistoryFlow = MutableStateFlow<List<DailyNutrition>>(emptyList())
    val bodyweightFlow = MutableStateFlow<List<BodyweightEntry>>(emptyList())

    val syncedWorkoutIds = mutableListOf<String>()
    val deletedWorkoutIds = mutableListOf<String>()
    val syncedBodyweightDates = mutableListOf<String>()
    var failNextSync = false

    override fun observeUserProfile(userId: String): Flow<UserProfile> = profileFlow
    override fun observeWorkouts(userId: String): Flow<List<WorkoutSession>> = workoutsFlow
    override fun observeExerciseRecords(userId: String): Flow<List<ExerciseRecord>> = exercisesFlow
    override fun observeRoutines(userId: String): Flow<List<WorkoutRoutine>> = routinesFlow
    override fun observeLogs(userId: String): Flow<List<WorkoutExerciseLog>> = logsFlow
    override fun observeNutrition(userId: String, dateString: String): Flow<DailyNutrition?> = nutritionFlow
    override fun observeNutritionHistory(userId: String): Flow<List<DailyNutrition>> = nutritionHistoryFlow
    override fun observeBodyweightLogs(userId: String): Flow<List<BodyweightEntry>> = bodyweightFlow

    override suspend fun logBodyweight(
        userId: String,
        dateString: String,
        weightLbs: Double,
        bodyFatPercent: Double?,
        notes: String
    ) {
        if (failNextSync) throw RuntimeException("Simulated network error")
        syncedBodyweightDates.add(dateString)
        val entry = BodyweightEntry(id = dateString, userId = userId, dateString = dateString, weightLbs = weightLbs)
        bodyweightFlow.value = (bodyweightFlow.value.filterNot { it.dateString == dateString } + entry)
    }

    override suspend fun deleteBodyweightEntry(userId: String, dateString: String) {
        bodyweightFlow.value = bodyweightFlow.value.filterNot { it.dateString == dateString }
    }

    override suspend fun saveExercise(userId: String, exercise: ExerciseRecord): String {
        exercisesFlow.value = exercisesFlow.value.filterNot { it.id == exercise.id } + exercise
        return exercise.id
    }

    override suspend fun deleteExercise(userId: String, exerciseId: String) {
        exercisesFlow.value = exercisesFlow.value.filterNot { it.id == exerciseId }
    }

    override suspend fun saveRoutine(userId: String, routine: WorkoutRoutine): String {
        routinesFlow.value = routinesFlow.value.filterNot { it.id == routine.id } + routine
        return routine.id
    }

    override suspend fun deleteRoutine(userId: String, routineId: String) {
        routinesFlow.value = routinesFlow.value.filterNot { it.id == routineId }
    }

    override suspend fun seedInitialDataIfNeeded(userId: String) {
        if (failNextSync) throw RuntimeException("Simulated offline seed error")
    }

    override suspend fun saveWorkout(
        userId: String,
        workoutName: String,
        durationMinutes: Int,
        notes: String,
        exerciseEntries: List<LoggedExerciseData>,
        customDate: Date?,
        restSeconds: Int
    ): String = saveWorkoutWithId(userId, null, workoutName, durationMinutes, notes, exerciseEntries, customDate, restSeconds)

    override suspend fun saveWorkoutWithId(
        userId: String,
        workoutId: String?,
        workoutName: String,
        durationMinutes: Int,
        notes: String,
        exerciseEntries: List<LoggedExerciseData>,
        customDate: Date?,
        restSeconds: Int
    ): String {
        if (failNextSync) throw RuntimeException("Simulated Firestore unreachable")
        val resolvedId = workoutId ?: "remote_${syncedWorkoutIds.size + 1}"
        syncedWorkoutIds.add(resolvedId)
        val session = WorkoutSession(
            id = resolvedId,
            userId = userId,
            name = workoutName,
            totalVolumeLbs = exerciseEntries.sumOf { it.totalVolume },
            durationMinutes = durationMinutes,
            notes = notes,
            exerciseCount = exerciseEntries.size,
            completedSetsCount = exerciseEntries.sumOf { it.sets.count { s -> s.completed } },
            restSeconds = restSeconds,
            createdAt = Timestamp(customDate ?: Date())
        )
        workoutsFlow.value = listOf(session) + workoutsFlow.value.filterNot { it.id == resolvedId }
        return resolvedId
    }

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

    override suspend fun deleteWorkout(userId: String, workout: WorkoutSession) {
        deletedWorkoutIds.add(workout.id)
        workoutsFlow.value = workoutsFlow.value.filterNot { it.id == workout.id }
    }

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
class OfflineRoomCacheSyncTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var roomDb: StrengthForgeDatabase
    private lateinit var repoScope: CoroutineScope

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        val app = ApplicationProvider.getApplicationContext<Application>()
        roomDb = Room.inMemoryDatabaseBuilder(app, StrengthForgeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repoScope = CoroutineScope(SupervisorJob() + testDispatcher)
    }

    @After
    fun tearDown() {
        repoScope.cancel()
        roomDb.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `offline workout logging caches in Room, updates progress immediately, and syncs to Firestore when online`() = runTest(testDispatcher) {
        val connectivity = FakeConnectivityObserver(initialOnline = false)
        val remote = FakeRemoteFirestoreTarget()
        val offlineRepo = OfflineFirstWorkoutRepository(
            db = roomDb,
            remote = remote,
            connectivity = connectivity,
            scope = repoScope
        )

        val vm = WorkoutViewModel(repository = offlineRepo, currentUserId = "u_offline")
        val jobs = listOf(
            launch { vm.userProfile.collect {} },
            launch { vm.exercises.collect {} },
            launch { vm.workouts.collect {} },
            launch { vm.logs.collect {} },
            launch { vm.syncStatus.collect {} }
        )
        advanceUntilIdle()

        // Offline starter catalog seeded immediately in Room without network
        val loadedExercises = (vm.exercises.value as? UiState.Success)?.data
        assertNotNull(loadedExercises)
        assertTrue(loadedExercises!!.isNotEmpty())
        val bench = loadedExercises.first { it.id == "bench_press" }

        // Log a workout completely offline with heavier weight (185 lbs)
        vm.startCustomWorkout("Offline Push Session", listOf(bench), restSeconds = 90)
        vm.updateSet(exerciseIndex = 0, setIndex = 0, weight = 185.0, reps = 8, completed = true)
        vm.updateSet(exerciseIndex = 0, setIndex = 1, weight = 185.0, reps = 8, completed = true)
        vm.updateSet(exerciseIndex = 0, setIndex = 2, weight = 185.0, reps = 8, completed = true)
        vm.cancelRestTimer()

        var savedWorkoutId: String? = null
        vm.finishWorkout(notes = "Logged on airplane mode") { savedWorkoutId = it }
        advanceUntilIdle()

        assertNotNull(savedWorkoutId)
        assertFalse(vm.syncStatus.value.isOnline)
        assertTrue("Offline write should queue sync op", vm.syncStatus.value.pendingCount >= 1)
        assertEquals("Remote Firestore must not have received op while offline", 0, remote.syncedWorkoutIds.size)

        // Verify local progress & summary updated immediately in Room while offline
        val cachedWorkouts = (vm.workouts.value as UiState.Success).data
        assertEquals(1, cachedWorkouts.size)
        assertEquals(savedWorkoutId, cachedWorkouts.first().id)

        val updatedBench = (vm.exercises.value as UiState.Success).data.first { it.id == "bench_press" }
        assertEquals(185.0, updatedBench.currentMaxWeightLbs, 0.01)
        assertEquals(1, updatedBench.historyCount)

        assertNotNull("Post-workout summary should still open immediately offline", vm.lastCompletedWorkoutSummary.value)

        // Device comes back online -> automatic sync drains queue to Firestore using matching workoutId
        connectivity.isOnline.value = true
        advanceUntilIdle()

        assertTrue(vm.syncStatus.value.isOnline)
        assertEquals(0, vm.syncStatus.value.pendingCount)
        assertNotNull(vm.syncStatus.value.lastSyncedAtMs)
        assertEquals(listOf(savedWorkoutId), remote.syncedWorkoutIds)

        jobs.forEach { it.cancel() }
    }

    @Test
    fun `offline edits and deletes are protected from stale remote snapshots until queue drains`() = runTest(testDispatcher) {
        val connectivity = FakeConnectivityObserver(initialOnline = true)
        val remote = FakeRemoteFirestoreTarget()
        val oldWorkout = WorkoutSession(id = "w_old_1", userId = "u_offline", name = "Old Session", totalVolumeLbs = 2000.0)
        remote.workoutsFlow.value = listOf(oldWorkout)

        val offlineRepo = OfflineFirstWorkoutRepository(
            db = roomDb,
            remote = remote,
            connectivity = connectivity,
            scope = repoScope
        )
        advanceUntilIdle()

        val initialCollect = launch { offlineRepo.observeWorkouts("u_offline").collect {} }
        advanceUntilIdle()
        assertEquals(1, offlineRepo.observeWorkouts("u_offline").first().size)

        // Go offline, delete old workout & save a new one
        connectivity.isOnline.value = false
        advanceUntilIdle()

        offlineRepo.deleteWorkout("u_offline", oldWorkout)
        val newId = offlineRepo.saveWorkout(
            userId = "u_offline",
            workoutName = "Offline Replacement",
            durationMinutes = 35,
            notes = "",
            exerciseEntries = listOf(
                LoggedExerciseData(
                    exerciseId = "bench_press",
                    exerciseName = "Barbell Bench Press",
                    category = "Chest",
                    sets = listOf(ExerciseSet(1, 155.0, 8, true)),
                    maxWeight = 155.0,
                    totalVolume = 1240.0,
                    estimated1RM = 196.3,
                    totalReps = 8
                )
            )
        )
        advanceUntilIdle()

        // Stale remote snapshot re-emits oldWorkout before queue drains
        remote.workoutsFlow.value = listOf(oldWorkout)
        advanceUntilIdle()

        val localWhileOffline = offlineRepo.observeWorkouts("u_offline").first()
        assertEquals(1, localWhileOffline.size)
        assertEquals(newId, localWhileOffline.first().id)

        // Back online -> both delete and save drain in FIFO order
        connectivity.isOnline.value = true
        advanceUntilIdle()

        assertEquals(listOf("w_old_1"), remote.deletedWorkoutIds)
        assertEquals(listOf(newId), remote.syncedWorkoutIds)
        assertEquals(0, offlineRepo.observeSyncStatus("u_offline").first().pendingCount)

        initialCollect.cancel()
    }

    @Test
    fun `transient sync failure retains pending op and clears error after retry succeeds`() = runTest(testDispatcher) {
        val connectivity = FakeConnectivityObserver(initialOnline = true)
        val remote = FakeRemoteFirestoreTarget()
        val offlineRepo = OfflineFirstWorkoutRepository(
            db = roomDb,
            remote = remote,
            connectivity = connectivity,
            scope = repoScope
        )

        val statusJob = launch { offlineRepo.observeSyncStatus("u_offline").collect {} }
        advanceUntilIdle()

        remote.failNextSync = true
        offlineRepo.logBodyweight("u_offline", "2026-11-28", 174.5, notes = "Morning")
        advanceUntilIdle()

        val failedStatus = offlineRepo.observeSyncStatus("u_offline").first()
        assertEquals(1, failedStatus.pendingCount)
        assertNotNull(failedStatus.lastError)
        assertEquals(0, remote.syncedBodyweightDates.size)

        // Network/server recovers and user triggers manual sync
        remote.failNextSync = false
        offlineRepo.syncPendingChangesNow("u_offline")
        advanceUntilIdle()

        val recoveredStatus = offlineRepo.observeSyncStatus("u_offline").first()
        assertEquals(0, recoveredStatus.pendingCount)
        assertNull(recoveredStatus.lastError)
        assertEquals(listOf("2026-11-28"), remote.syncedBodyweightDates)

        statusJob.cancel()
    }
}
