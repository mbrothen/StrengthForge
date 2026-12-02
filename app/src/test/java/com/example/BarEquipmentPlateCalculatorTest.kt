package com.example

import com.example.data.analytics.BarEquipment
import com.example.data.analytics.BarEquipmentCatalog
import com.example.data.analytics.EquipmentCategory
import com.example.data.analytics.PlateCalculator
import com.example.data.analytics.WeightUnit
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
import com.example.viewmodel.UiState
import com.example.viewmodel.WorkoutViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Date

private class EquipmentFakeRepository : WorkoutDataRepository {
    val profileFlow = MutableStateFlow(UserProfile(id = "u_eq", userId = "u_eq"))
    val workoutsFlow = MutableStateFlow<List<WorkoutSession>>(emptyList())
    val exercisesFlow = MutableStateFlow(
        listOf(
            ExerciseRecord(
                id = "bench_press",
                userId = "u_eq",
                name = "Barbell Bench Press",
                category = "Chest",
                equipmentId = BarEquipmentCatalog.ID_STANDARD_BAR,
                barWeightLbs = 45.0
            ),
            ExerciseRecord(
                id = "ez_curl",
                userId = "u_eq",
                name = "EZ Bar Curl",
                category = "Arms",
                startingWeightLbs = 65.0,
                currentMaxWeightLbs = 65.0
            ),
            ExerciseRecord(
                id = "db_curl",
                userId = "u_eq",
                name = "Dumbbell Bicep Curl",
                category = "Arms",
                startingWeightLbs = 30.0,
                currentMaxWeightLbs = 30.0
            )
        )
    )
    val routinesFlow = MutableStateFlow<List<WorkoutRoutine>>(emptyList())
    val logsFlow = MutableStateFlow<List<WorkoutExerciseLog>>(emptyList())
    val nutritionMap = MutableStateFlow<Map<String, DailyNutrition>>(emptyMap())
    val bodyweightFlow = MutableStateFlow<List<BodyweightEntry>>(emptyList())

    override fun observeUserProfile(userId: String): Flow<UserProfile> = profileFlow
    override fun observeWorkouts(userId: String): Flow<List<WorkoutSession>> = workoutsFlow
    override fun observeExerciseRecords(userId: String): Flow<List<ExerciseRecord>> = exercisesFlow
    override fun observeRoutines(userId: String): Flow<List<WorkoutRoutine>> = routinesFlow
    override fun observeLogs(userId: String): Flow<List<WorkoutExerciseLog>> = logsFlow
    override fun observeNutrition(userId: String, dateString: String): Flow<DailyNutrition?> =
        nutritionMap.map { it[dateString] }
    override fun observeNutritionHistory(userId: String): Flow<List<DailyNutrition>> =
        nutritionMap.map { it.values.toList() }
    override fun observeBodyweightLogs(userId: String): Flow<List<BodyweightEntry>> = bodyweightFlow
    override suspend fun logBodyweight(userId: String, dateString: String, weightLbs: Double, bodyFatPercent: Double?, notes: String) {}
    override suspend fun deleteBodyweightEntry(userId: String, dateString: String) {}

    override suspend fun saveExercise(userId: String, exercise: ExerciseRecord): String {
        val id = exercise.id.ifBlank { "ex_${exercisesFlow.value.size + 1}" }
        val updated = exercise.copy(id = id, userId = userId)
        exercisesFlow.value = exercisesFlow.value.filterNot { it.id == id } + updated
        return id
    }

    override suspend fun deleteExercise(userId: String, exerciseId: String) {}
    override suspend fun saveRoutine(userId: String, routine: WorkoutRoutine): String = ""
    override suspend fun deleteRoutine(userId: String, routineId: String) {}
    override suspend fun seedInitialDataIfNeeded(userId: String) {}
    override suspend fun saveWorkout(userId: String, workoutName: String, durationMinutes: Int, notes: String, exerciseEntries: List<LoggedExerciseData>, customDate: Date?, restSeconds: Int): String = ""
    override suspend fun updateWorkoutWithExercises(userId: String, workoutId: String, workoutName: String, durationMinutes: Int, notes: String, exerciseEntries: List<LoggedExerciseData>, customDate: Date?, restSeconds: Int) {}
    override suspend fun updateWorkoutMetadata(userId: String, workout: WorkoutSession, newName: String, newDate: Date, newDurationMinutes: Int, newNotes: String, newTotalVolumeLbs: Double) {}
    override suspend fun deleteWorkout(userId: String, workout: WorkoutSession) {}
    override suspend fun updateNutrition(userId: String, dateString: String, calories: Int, protein: Int, carbs: Int, fats: Int, meals: List<MealEntry>) {}
    override suspend fun saveMealPresets(userId: String, presets: List<MealPreset>) {}

    override suspend fun saveEquipmentPresets(userId: String, equipment: List<BarEquipment>) {
        profileFlow.value = profileFlow.value.copy(
            equipmentPresets = equipment.map { it.toMap() }
        )
    }

    override suspend fun updateMacroTargets(userId: String, targetCalories: Int, targetMin: Int, targetMax: Int, proteinG: Int, carbsG: Int, fatsG: Int) {}
    override suspend fun updateGoogleSheetMetadata(userId: String, sheetId: String, sheetUrl: String, lastSyncAt: String) {}
    override suspend fun updateAutoSyncSheets(userId: String, enabled: Boolean) {}
    override suspend fun updateUserPreferences(userId: String, weightUnit: WeightUnit?, defaultRestSeconds: Int?, restNotificationsEnabled: Boolean?, onboardingCompleted: Boolean?, firstDayOfWeek: Weekday?, workoutRemindersEnabled: Boolean?, workoutReminderHour: Int?, workoutReminderMinute: Int?) {}
    override suspend fun completeOnboarding(userId: String, goal: FitnessGoal, split: TrainingSplit, weightUnit: WeightUnit) {}
    override suspend fun deleteAllUserData(userId: String) {}
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BarEquipmentPlateCalculatorTest {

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
    fun `plate calculator accounts for curl bar, dumbbell handle, and trap bar accurately`() {
        val ezBar = BarEquipmentCatalog.DEFAULT_EQUIPMENT.first { it.id == BarEquipmentCatalog.ID_EZ_CURL_BAR }
        val ezResult = PlateCalculator.calculatePlatesForUnit(
            targetDisplayWeight = 75.0,
            barDisplayWeight = ezBar.weightForUnit(WeightUnit.LBS),
            unit = WeightUnit.LBS
        )
        assertEquals(25.0, ezResult.barWeightLbs, 0.01)
        assertEquals("25 per side", ezResult.formatSummaryForEquipment(ezBar))

        val dbHandle = BarEquipmentCatalog.DEFAULT_EQUIPMENT.first { it.id == BarEquipmentCatalog.ID_DUMBBELL_HANDLE }
        val dbResult = PlateCalculator.calculatePlatesForUnit(
            targetDisplayWeight = 35.0,
            barDisplayWeight = dbHandle.weightForUnit(WeightUnit.LBS),
            unit = WeightUnit.LBS
        )
        assertEquals(5.0, dbResult.barWeightLbs, 0.01)
        assertEquals("10 + 5 per side", dbResult.formatSummaryForEquipment(dbHandle))

        val dbEmpty = PlateCalculator.calculatePlatesForUnit(
            targetDisplayWeight = 5.0,
            barDisplayWeight = dbHandle.weightForUnit(WeightUnit.LBS),
            unit = WeightUnit.LBS
        )
        assertEquals("Empty handle (5 lbs)", dbEmpty.formatSummaryForEquipment(dbHandle))

        val trapBar = BarEquipmentCatalog.DEFAULT_EQUIPMENT.first { it.id == BarEquipmentCatalog.ID_TRAP_BAR }
        val trapKg = PlateCalculator.calculatePlatesForUnit(
            targetDisplayWeight = 105.0,
            barDisplayWeight = trapBar.weightForUnit(WeightUnit.KG),
            unit = WeightUnit.KG
        )
        assertEquals(25.0, trapKg.barWeightLbs, 0.01)
        assertEquals("25 + 15 per side", trapKg.formatSummaryForEquipment(trapBar))
    }

    @Test
    fun `smart default equipment inference matches curl bars, dumbbells, smith, and cables`() {
        val ez = BarEquipmentCatalog.inferDefaultEquipment("EZ Bar Preacher Curl")
        assertEquals(BarEquipmentCatalog.ID_EZ_CURL_BAR, ez.id)
        assertEquals(25.0, ez.weightLbs, 0.01)

        val db = BarEquipmentCatalog.inferDefaultEquipment("Incline Dumbbell Press")
        assertEquals(BarEquipmentCatalog.ID_DUMBBELL_HANDLE, db.id)
        assertEquals(5.0, db.weightLbs, 0.01)

        val smith = BarEquipmentCatalog.inferDefaultEquipment("Smith Machine Squat")
        assertEquals(BarEquipmentCatalog.ID_SMITH_BAR, smith.id)

        val cable = BarEquipmentCatalog.inferDefaultEquipment("Seated Cable Row")
        assertEquals(BarEquipmentCatalog.ID_NO_BAR, cable.id)

        val bw = BarEquipmentCatalog.inferDefaultEquipment("Plank", trackingType = ExerciseTrackingType.TIMED_HOLD)
        assertEquals(BarEquipmentCatalog.ID_NO_BAR, bw.id)
    }

    @Test
    fun `viewmodel equipment database CRUD and per-exercise bar assignment persist cleanly`() = runTest(testDispatcher) {
        val repo = EquipmentFakeRepository()
        val vm = WorkoutViewModel(repository = repo, currentUserId = "u_eq")
        val jobs = listOf(
            launch { vm.userProfile.collect {} },
            launch { vm.exercises.collect {} },
            launch { vm.equipmentCatalog.collect {} },
            launch { vm.activeExercises.collect {} }
        )
        advanceUntilIdle()

        // 1. Add a custom gym curl bar (20 lbs)
        val customCurlBar = BarEquipment.createFromDisplayWeight(
            id = "",
            name = "Home Gym Curl Bar",
            shortLabel = "Home Curl",
            displayWeight = 20.0,
            unit = WeightUnit.LBS,
            category = EquipmentCategory.CURL_BAR
        )
        vm.saveEquipmentItem(customCurlBar)
        advanceUntilIdle()

        val savedEq = vm.equipmentCatalog.value.firstOrNull { it.name == "Home Gym Curl Bar" }
        assertTrue(savedEq != null)
        assertEquals(20.0, savedEq!!.weightLbs, 0.01)

        // 2. Start workout with EZ Bar Curl and assign the custom 20 lb curl bar, saving as exercise default
        val exercisesList = (vm.exercises.value as UiState.Success).data
        vm.startCustomWorkout("Arm Day", exercisesList)
        advanceUntilIdle()

        val ezIndex = vm.activeExercises.value.indexOfFirst { it.exerciseId == "ez_curl" }
        assertTrue(ezIndex >= 0)

        vm.setActiveExerciseEquipment(
            exerciseIndex = ezIndex,
            equipment = savedEq,
            saveAsExerciseDefault = true
        )
        advanceUntilIdle()

        assertEquals(savedEq.id, vm.activeExercises.value[ezIndex].equipmentId)
        assertEquals(20.0, vm.activeExercises.value[ezIndex].barWeightLbs ?: -1.0, 0.01)

        val updatedExercise = repo.exercisesFlow.value.first { it.id == "ez_curl" }
        assertEquals(savedEq.id, updatedExercise.equipmentId)
        assertEquals(20.0, updatedExercise.barWeightLbs ?: -1.0, 0.01)

        // 3. Edit a built-in default (EZ Curl Bar -> 30 lbs) and then reset back to 25 lbs
        val builtInEz = vm.equipmentCatalog.value.first { it.id == BarEquipmentCatalog.ID_EZ_CURL_BAR }
        vm.saveEquipmentItem(builtInEz.copy(weightLbs = 30.0))
        advanceUntilIdle()
        assertEquals(30.0, vm.equipmentCatalog.value.first { it.id == BarEquipmentCatalog.ID_EZ_CURL_BAR }.weightLbs, 0.01)

        vm.deleteOrResetEquipmentItem(BarEquipmentCatalog.ID_EZ_CURL_BAR)
        advanceUntilIdle()
        assertEquals(25.0, vm.equipmentCatalog.value.first { it.id == BarEquipmentCatalog.ID_EZ_CURL_BAR }.weightLbs, 0.01)

        // 4. Delete custom bar
        vm.deleteOrResetEquipmentItem(savedEq.id)
        advanceUntilIdle()
        assertTrue(vm.equipmentCatalog.value.none { it.id == savedEq.id })

        jobs.forEach { it.cancel() }
    }
}
