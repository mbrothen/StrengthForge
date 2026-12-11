package com.example

import android.app.Activity
import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.data.analytics.WeightUnit
import com.example.data.billing.BillingUiState
import com.example.data.billing.FreemiumEntitlementPolicy
import com.example.data.billing.ProBillingClient
import com.example.data.billing.ProEntitlementStore
import com.example.data.billing.ProFeature
import com.example.data.model.BodyweightEntry
import com.example.data.model.DailyNutrition
import com.example.data.model.ExerciseRecord
import com.example.data.model.MealEntry
import com.example.data.model.MealPreset
import com.example.data.model.UserProfile
import com.example.data.model.WorkoutExerciseLog
import com.example.data.model.WorkoutRoutine
import com.example.data.model.WorkoutSession
import com.example.data.onboarding.FitnessGoal
import com.example.data.onboarding.GoalOnboardingHelper
import com.example.data.onboarding.TrainingSplit
import com.example.data.repository.LoggedExerciseData
import com.example.data.repository.WorkoutDataRepository
import com.example.data.schedule.Weekday
import com.example.viewmodel.WorkoutViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Date

private class FakeBillingClient(initialPro: Boolean = false) : ProBillingClient {
    private val _state = MutableStateFlow(BillingUiState(isPro = initialPro, formattedPrice = "$14.99"))
    override val billingState: StateFlow<BillingUiState> = _state.asStateFlow()

    var restoreCalled = 0
    var refreshCalled = 0

    override fun refreshPurchases() {
        refreshCalled++
    }

    override fun restorePurchases() {
        restoreCalled++
    }

    override fun launchLifetimePurchase(activity: Activity) {}

    fun setProForTest(isPro: Boolean) {
        _state.value = _state.value.copy(isPro = isPro)
    }
}

private class BillingTestFakeRepository : WorkoutDataRepository {
    val profileFlow = MutableStateFlow(UserProfile(id = "u_free", userId = "u_free", onboardingCompleted = true))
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
    override suspend fun saveWorkout(userId: String, workoutName: String, durationMinutes: Int, notes: String, exerciseEntries: List<LoggedExerciseData>, customDate: Date?, restSeconds: Int): String = "w1"
    override suspend fun updateWorkoutWithExercises(userId: String, workoutId: String, workoutName: String, durationMinutes: Int, notes: String, exerciseEntries: List<LoggedExerciseData>, customDate: Date?, restSeconds: Int) {}
    override suspend fun updateWorkoutMetadata(userId: String, workout: WorkoutSession, newName: String, newDate: Date, newDurationMinutes: Int, newNotes: String, newTotalVolumeLbs: Double) {}
    override suspend fun deleteWorkout(userId: String, workout: WorkoutSession) {}
    override suspend fun updateNutrition(userId: String, dateString: String, calories: Int, protein: Int, carbs: Int, fats: Int, meals: List<MealEntry>) {}
    override suspend fun saveMealPresets(userId: String, presets: List<MealPreset>) {}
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
class FreemiumEntitlementTest {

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
    fun `starter onboarding routines do not consume free custom routine allowance`() {
        val pplStarters = GoalOnboardingHelper.buildStarterRoutines("u1", TrainingSplit.PPL)
        val upperLowerStarters = GoalOnboardingHelper.buildStarterRoutines("u1", TrainingSplit.UPPER_LOWER)
        val fullBodyStarters = GoalOnboardingHelper.buildStarterRoutines("u1", TrainingSplit.FULL_BODY)

        assertEquals(0, FreemiumEntitlementPolicy.countCustomRoutines(pplStarters))
        assertEquals(0, FreemiumEntitlementPolicy.countCustomRoutines(upperLowerStarters))
        assertEquals(0, FreemiumEntitlementPolicy.countCustomRoutines(fullBodyStarters))
        assertTrue(FreemiumEntitlementPolicy.canCreateCustomRoutine(isPro = false, routines = pplStarters))
        assertEquals(3, FreemiumEntitlementPolicy.remainingFreeCustomRoutines(pplStarters))
    }

    @Test
    fun `free user allows 3 custom routines and blocks 4th while Pro allows unlimited`() {
        val starters = GoalOnboardingHelper.buildStarterRoutines("u1", TrainingSplit.PPL)
        val twoCustom = starters + listOf(
            WorkoutRoutine(id = "custom_r1", name = "Arms Pump"),
            WorkoutRoutine(id = "custom_r2", name = "Posterior Chain")
        )
        assertEquals(2, FreemiumEntitlementPolicy.countCustomRoutines(twoCustom))
        assertTrue(FreemiumEntitlementPolicy.canCreateCustomRoutine(isPro = false, routines = twoCustom))

        val threeCustom = twoCustom + WorkoutRoutine(id = "custom_r3", name = "Core Blaster")
        assertEquals(3, FreemiumEntitlementPolicy.countCustomRoutines(threeCustom))
        assertFalse(FreemiumEntitlementPolicy.canCreateCustomRoutine(isPro = false, routines = threeCustom))
        assertTrue(FreemiumEntitlementPolicy.canCreateCustomRoutine(isPro = true, routines = threeCustom))
    }

    @Test
    fun `starter exercises do not count toward free limit and 6th custom exercise requires Pro`() {
        val starters = FreemiumEntitlementPolicy.STARTER_EXERCISE_IDS.map { id ->
            ExerciseRecord(id = id, name = id)
        }
        assertEquals(0, FreemiumEntitlementPolicy.countCustomExercises(starters))
        assertTrue(FreemiumEntitlementPolicy.canCreateCustomExercise(isPro = false, exercises = starters))

        val fiveCustom = starters + (1..5).map { idx ->
            ExerciseRecord(id = "custom_ex_$idx", name = "Custom Lift $idx")
        }
        assertEquals(5, FreemiumEntitlementPolicy.countCustomExercises(fiveCustom))
        assertFalse(FreemiumEntitlementPolicy.canCreateCustomExercise(isPro = false, exercises = fiveCustom))
        assertTrue(FreemiumEntitlementPolicy.canCreateCustomExercise(isPro = true, exercises = fiveCustom))
    }

    @Test
    fun `ViewModel requireProFeature opens contextual paywall for Free and runs action for Pro`() = runTest {
        val repo = BillingTestFakeRepository()
        val billing = FakeBillingClient(initialPro = false)
        val vm = WorkoutViewModel(
            repository = repo,
            currentUserId = "u_free",
            billingClient = billing
        )
        val collectJob = launch { vm.routines.collect {} }
        advanceUntilIdle()

        var executedCount = 0
        vm.requireProFeature(ProFeature.GARMIN_FIT_EXPORT) {
            executedCount++
        }

        assertEquals(0, executedCount)
        assertTrue(vm.showPaywall.value)
        assertEquals(ProFeature.GARMIN_FIT_EXPORT, vm.activePaywallFeature.value)

        vm.dismissPaywall()
        assertFalse(vm.showPaywall.value)
        assertNull(vm.activePaywallFeature.value)

        billing.setProForTest(true)
        advanceUntilIdle()
        assertTrue(vm.isProUser.value)

        vm.requireProFeature(ProFeature.GARMIN_FIT_EXPORT) {
            executedCount++
        }
        assertEquals(1, executedCount)
        assertFalse(vm.showPaywall.value)

        vm.restorePurchases()
        vm.refreshBillingOnResume()
        assertEquals(1, billing.restoreCalled)
        assertEquals(1, billing.refreshCalled)

        collectJob.cancel()
    }

    @Test
    fun `ProEntitlementStore caches per-user Pro status and clears cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val storeUserA = ProEntitlementStore(context, "user_a")
        val storeUserB = ProEntitlementStore(context, "user_b")

        storeUserA.setProCached(true, 1730000000000L)
        assertTrue(storeUserA.isProCached())
        assertEquals(1730000000000L, storeUserA.purchasedAtMs())
        assertFalse(storeUserB.isProCached())

        storeUserA.setProCached(false, 0L)
        assertFalse(storeUserA.isProCached())
        assertEquals(0L, storeUserA.purchasedAtMs())
    }
}
