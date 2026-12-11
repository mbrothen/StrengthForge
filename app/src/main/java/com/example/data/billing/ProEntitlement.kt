package com.example.data.billing

import android.app.Activity
import com.example.data.analytics.BarEquipment
import com.example.data.analytics.BarEquipmentCatalog
import com.example.data.model.ExerciseRecord
import com.example.data.model.WorkoutRoutine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object BillingConstants {
    /**
     * One-time managed in-app product (INAPP) configured in Google Play Console.
     * Price is controlled dynamically in Play Console (e.g. $14.99 - $19.99 lifetime unlock).
     */
    const val PRO_LIFETIME_PRODUCT_ID = "strengthforge_pro_lifetime"
}

enum class ProFeature(
    val title: String,
    val subtitle: String,
    val summaryBullet: String
) {
    GOOGLE_SHEETS_SYNC(
        title = "Google Sheets & Live Charts",
        subtitle = "Auto-sync workouts, progression & 4 embedded charts straight to Google Sheets.",
        summaryBullet = "Google Sheets 4-tab live sync & auto-generated charts"
    ),
    GARMIN_FIT_EXPORT(
        title = "Garmin Connect (.FIT) Export",
        subtitle = "Export official Strength .FIT files & batch ZIPs for Garmin Connect import.",
        summaryBullet = "Official Garmin Connect (.FIT) single & batch ZIP export"
    ),
    ALL_TIME_ANALYTICS(
        title = "All-Time Strength Dashboard",
        subtitle = "Analyze your complete multi-month and multi-year volume, PRs & session streaks.",
        summaryBullet = "All-Time dashboard filter & full historical volume insights"
    ),
    FULL_GAINS_CHART(
        title = "Full Progression & Muscle Balance",
        subtitle = "Unlock complete All-Time lift trendlines plus full Muscle Group Focus & Balance.",
        summaryBullet = "All-Time lift progression charts & Muscle Balance breakdown"
    ),
    UNLIMITED_ROUTINES(
        title = "Unlimited Custom Routines",
        subtitle = "Free plan includes up to ${FreemiumEntitlementPolicy.FREE_MAX_CUSTOM_ROUTINES} custom routines. Upgrade once for unlimited.",
        summaryBullet = "Unlimited custom workout routines & training splits"
    ),
    UNLIMITED_EXERCISES(
        title = "Unlimited Custom Exercises",
        subtitle = "Free plan includes up to ${FreemiumEntitlementPolicy.FREE_MAX_CUSTOM_EXERCISES} custom exercises. Upgrade once for unlimited.",
        summaryBullet = "Unlimited custom exercises with bar & tracking configuration"
    ),
    CUSTOM_EQUIPMENT(
        title = "Custom Bars & Gym Equipment",
        subtitle = "Add unlimited custom barbells, specialty handles & custom bar weights for plate math.",
        summaryBullet = "Custom barbells, specialty handles & bar-weight overrides"
    ),
    SOCIAL_SHARE_GRAPHICS(
        title = "Branded Workout Share Cards",
        subtitle = "Generate and share crisp StrengthForge workout, PR & summary graphics.",
        summaryBullet = "Branded shareable workout, PR & progress summary cards"
    ),
    CUSTOM_MEAL_PRESETS(
        title = "Custom Reusable Meal Presets",
        subtitle = "Save your own go-to meals as 1-tap macro presets for fast daily logging.",
        summaryBullet = "Unlimited saved custom meal & macro presets"
    );

    companion object {
        val corePaywallHighlights: List<ProFeature> = listOf(
            GOOGLE_SHEETS_SYNC,
            GARMIN_FIT_EXPORT,
            FULL_GAINS_CHART,
            UNLIMITED_ROUTINES,
            SOCIAL_SHARE_GRAPHICS,
            CUSTOM_MEAL_PRESETS
        )
    }
}

object FreemiumEntitlementPolicy {
    const val FREE_MAX_CUSTOM_ROUTINES = 3
    const val FREE_MAX_CUSTOM_EXERCISES = 5

    /**
     * Built-in starter routine IDs seeded by onboarding or initial account creation.
     * These never count against the Free user's custom routine creation allowance.
     */
    val STARTER_ROUTINE_IDS: Set<String> = setOf(
        "routine_push_a",
        "routine_pull_b",
        "routine_leg_c",
        "routine_upper_power",
        "routine_upper_a",
        "routine_lower_b",
        "routine_full_body_a",
        "routine_full_body_b",
        "routine_full_body_c"
    )

    /**
     * Built-in starter exercise IDs seeded at account creation.
     * These never count against the Free user's custom exercise creation allowance.
     */
    val STARTER_EXERCISE_IDS: Set<String> = setOf(
        "bench_press",
        "overhead_press",
        "barbell_squat",
        "barbell_deadlift",
        "incline_dumbbell_press",
        "cable_row",
        "bicep_curl",
        "tricep_pushdown",
        "plank",
        "leg_raises",
        "weighted_crunches"
    )

    fun countCustomRoutines(routines: List<WorkoutRoutine>): Int {
        return routines.count { !STARTER_ROUTINE_IDS.contains(it.id) }
    }

    fun canCreateCustomRoutine(isPro: Boolean, routines: List<WorkoutRoutine>): Boolean {
        return isPro || countCustomRoutines(routines) < FREE_MAX_CUSTOM_ROUTINES
    }

    fun remainingFreeCustomRoutines(routines: List<WorkoutRoutine>): Int {
        return (FREE_MAX_CUSTOM_ROUTINES - countCustomRoutines(routines)).coerceAtLeast(0)
    }

    fun countCustomExercises(exercises: List<ExerciseRecord>): Int {
        return exercises.count { !STARTER_EXERCISE_IDS.contains(it.id) }
    }

    fun canCreateCustomExercise(isPro: Boolean, exercises: List<ExerciseRecord>): Boolean {
        return isPro || countCustomExercises(exercises) < FREE_MAX_CUSTOM_EXERCISES
    }

    fun remainingFreeCustomExercises(exercises: List<ExerciseRecord>): Int {
        return (FREE_MAX_CUSTOM_EXERCISES - countCustomExercises(exercises)).coerceAtLeast(0)
    }

    fun canUseCustomEquipment(isPro: Boolean): Boolean = isPro

    fun countCustomEquipment(catalog: List<BarEquipment>): Int {
        return catalog.count { !BarEquipmentCatalog.DEFAULT_IDS.contains(it.id) && !it.isDefault }
    }

    fun canSaveCustomMealPreset(isPro: Boolean): Boolean = isPro

    fun canUseProFeature(isPro: Boolean, feature: ProFeature): Boolean = when (feature) {
        ProFeature.UNLIMITED_ROUTINES,
        ProFeature.UNLIMITED_EXERCISES -> isPro
        ProFeature.GOOGLE_SHEETS_SYNC,
        ProFeature.GARMIN_FIT_EXPORT,
        ProFeature.ALL_TIME_ANALYTICS,
        ProFeature.FULL_GAINS_CHART,
        ProFeature.CUSTOM_EQUIPMENT,
        ProFeature.SOCIAL_SHARE_GRAPHICS,
        ProFeature.CUSTOM_MEAL_PRESETS -> isPro
    }
}

data class BillingUiState(
    val isPro: Boolean = false,
    val formattedPrice: String = "",
    val productTitle: String = "StrengthForge Pro · Lifetime Unlock",
    val isBillingAvailable: Boolean = false,
    val isConnecting: Boolean = false,
    val isPurchasing: Boolean = false,
    val isRestoring: Boolean = false,
    val purchasedAtMs: Long = 0L,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

interface ProBillingClient {
    val billingState: StateFlow<BillingUiState>
    fun initialize() {}
    fun refreshPurchases() {}
    fun launchLifetimePurchase(activity: Activity) {}
    fun restorePurchases() {}
    fun clearMessages() {}
    fun release() {}
}

object NoOpProBillingClient : ProBillingClient {
    private val _state = MutableStateFlow(BillingUiState())
    override val billingState: StateFlow<BillingUiState> = _state.asStateFlow()
}
