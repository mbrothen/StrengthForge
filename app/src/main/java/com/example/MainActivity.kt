package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.analytics.WeightUnit
import com.example.data.billing.PlayBillingManager
import com.example.data.billing.ProBillingClient
import com.example.data.billing.ProFeature
import com.example.data.local.LocalSyncStatus
import com.example.data.model.UserProfile
import com.example.data.onboarding.FitnessGoal
import com.example.data.onboarding.TrainingSplit
import com.example.data.repository.OfflineFirstWorkoutRepository
import com.example.data.repository.WorkoutDataRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.billing.LifetimeProPaywallSheet
import com.example.ui.charts.GainsChartScreen
import com.example.ui.components.WorkoutSocialShareHostDialog
import com.example.ui.dashboard.DashboardScreen
import com.example.ui.history.WorkoutHistoryScreen
import com.example.ui.nutrition.NutritionScreen
import com.example.ui.onboarding.GoalOnboardingModal
import com.example.ui.theme.AmberGold
import com.example.ui.theme.BackgroundDark
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.tracker.ActiveWorkoutScreen
import com.example.ui.tracker.WorkoutCompletionSummaryScreen
import com.example.ui.tracker.WorkoutHubScreen
import com.example.ui.tracker.triggerRestEndAlert
import com.example.viewmodel.UiState
import com.example.viewmodel.WorkoutViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                AppRootNavigation()
            }
        }
    }
}

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

@Composable
fun AppRootNavigation(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(auth = auth)
    } else {
        StrengthForgeApp(currentUserId = user.uid)
    }
}

enum class NavDestination(val label: String, val icon: ImageVector) {
    DASHBOARD("Dashboard", Icons.Default.FitnessCenter),
    GAINS("Gains Chart", Icons.Default.TrendingUp),
    WORKOUT("Workout", Icons.Default.PlayArrow),
    NUTRITION("Macros", Icons.Default.Restaurant),
    HISTORY("History", Icons.Default.History)
}

class WorkoutViewModelFactory(
    private val repository: WorkoutDataRepository,
    private val userId: String,
    private val appContext: android.content.Context,
    private val billingClient: ProBillingClient
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
        return WorkoutViewModel(
            repository = repository,
            currentUserId = userId,
            appContext = appContext,
            billingClient = billingClient
        ) as T
    }
}

internal fun pushNavDestination(backStack: MutableList<Int>, targetOrdinal: Int) {
    if (backStack.lastOrNull() != targetOrdinal) {
        backStack.add(targetOrdinal)
        if (backStack.size > 32) {
            backStack.removeAt(0)
        }
    }
}

internal fun popNavDestination(backStack: MutableList<Int>): Boolean {
    return if (backStack.size > 1) {
        backStack.removeAt(backStack.lastIndex)
        true
    } else {
        false
    }
}

@Composable
fun StrengthForgeApp(currentUserId: String) {
    val context = LocalContext.current
    val offlineRepository = remember(currentUserId) {
        OfflineFirstWorkoutRepository.create(context)
    }
    val billingManager = remember(currentUserId) {
        PlayBillingManager(context.applicationContext, currentUserId)
    }
    val viewModel: WorkoutViewModel = viewModel(
        key = currentUserId,
        factory = WorkoutViewModelFactory(
            offlineRepository,
            currentUserId,
            context.applicationContext,
            billingManager
        )
    )

    val navigationBackStack = remember { mutableStateListOf(NavDestination.DASHBOARD.ordinal) }
    val currentDestination = navigationBackStack.lastOrNull() ?: NavDestination.DASHBOARD.ordinal
    val isWorkoutActive by viewModel.isWorkoutActive.collectAsState()
    val profileState by viewModel.userProfile.collectAsState()
    val completedWorkoutSummary by viewModel.lastCompletedWorkoutSummary.collectAsState()
    val weightUnit by viewModel.weightUnit.collectAsState()
    val weeklyStreak by viewModel.computedWeeklyStreak.collectAsState()
    val syncStatus by viewModel.syncStatus.collectAsState()
    val billingState by viewModel.billingState.collectAsState()
    val isProUser by viewModel.isProUser.collectAsState()
    val showPaywall by viewModel.showPaywall.collectAsState()
    val activePaywallFeature by viewModel.activePaywallFeature.collectAsState()

    var onboardingAutoShown by rememberSaveable(currentUserId) { mutableStateOf(false) }
    var showOnboardingModal by remember { mutableStateOf(false) }
    var onboardingOpenedFromSettings by remember { mutableStateOf(false) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.syncRestTimerOnResume()
        viewModel.refreshBillingOnResume()
    }

    LaunchedEffect(profileState) {
        val profile = (profileState as? UiState.Success)?.data
        if (profile != null && !profile.onboardingCompleted && !onboardingAutoShown) {
            onboardingAutoShown = true
            onboardingOpenedFromSettings = false
            showOnboardingModal = true
        }
    }

    BackHandler(enabled = navigationBackStack.size > 1) {
        popNavDestination(navigationBackStack)
    }

    LaunchedEffect(viewModel) {
        viewModel.restTimerCompletedEvent.collect {
            launch { triggerRestEndAlert(context) }
        }
    }

    val activeSummary = completedWorkoutSummary
    if (activeSummary != null) {
        WorkoutCompletionSummaryScreen(
            summary = activeSummary,
            weightUnit = weightUnit,
            weeklyStreak = weeklyStreak,
            isPro = isProUser,
            onSaveBodyProfile = { weightLbs, heightCm, ageYears, gender ->
                viewModel.updateBodyProfile(
                    bodyWeightLbs = weightLbs,
                    heightCm = heightCm,
                    ageYears = ageYears,
                    bodyGender = gender
                )
            },
            onShareWorkout = { session ->
                viewModel.requireProFeature(ProFeature.SOCIAL_SHARE_GRAPHICS) {
                    viewModel.prepareWorkoutSocialShare(session)
                }
            },
            onDoneToHistory = {
                viewModel.clearCompletedWorkoutSummary()
                pushNavDestination(navigationBackStack, NavDestination.HISTORY.ordinal)
            },
            onDoneToDashboard = {
                viewModel.clearCompletedWorkoutSummary()
                pushNavDestination(navigationBackStack, NavDestination.DASHBOARD.ordinal)
            }
        )
    } else {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = BackgroundDark,
        bottomBar = {
            NavigationBar(
                containerColor = Color(0xFF0F172A),
                contentColor = TextPrimary,
                modifier = Modifier.navigationBarsPadding()
            ) {
                NavDestination.entries.forEach { destination ->
                    val selected = currentDestination == destination.ordinal
                    NavigationBarItem(
                        selected = selected,
                        onClick = { pushNavDestination(navigationBackStack, destination.ordinal) },
                        icon = {
                            Icon(
                                imageVector = destination.icon,
                                contentDescription = destination.label,
                                modifier = Modifier.size(22.dp)
                            )
                        },
                        label = {
                            Text(
                                text = destination.label,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color.Black,
                            selectedTextColor = AmberGold,
                            indicatorColor = AmberGold,
                            unselectedIconColor = TextSecondary,
                            unselectedTextColor = TextSecondary
                        ),
                        modifier = Modifier.testTag("nav_tab_${destination.name.lowercase()}")
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            OfflineSyncStatusBanner(
                syncStatus = syncStatus,
                onSyncNow = { viewModel.syncPendingChangesNow() }
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                Crossfade(targetState = currentDestination, label = "ScreenTransition") { targetScreen ->
                when (NavDestination.entries[targetScreen]) {
                    NavDestination.DASHBOARD -> DashboardScreen(
                        viewModel = viewModel,
                        onNavigateToWorkout = {
                            pushNavDestination(navigationBackStack, NavDestination.WORKOUT.ordinal)
                        },
                        onNavigateToAnalytics = {
                            pushNavDestination(navigationBackStack, NavDestination.GAINS.ordinal)
                        },
                        onNavigateToNutrition = {
                            pushNavDestination(navigationBackStack, NavDestination.NUTRITION.ordinal)
                        },
                        onOpenGoalOnboarding = {
                            onboardingOpenedFromSettings = true
                            showOnboardingModal = true
                        }
                    )
                    NavDestination.GAINS -> GainsChartScreen(viewModel = viewModel)
                    NavDestination.WORKOUT -> {
                        if (isWorkoutActive) {
                            ActiveWorkoutScreen(
                                viewModel = viewModel,
                                onWorkoutFinished = {
                                    pushNavDestination(navigationBackStack, NavDestination.HISTORY.ordinal)
                                },
                                onWorkoutDiscarded = {
                                    pushNavDestination(navigationBackStack, NavDestination.WORKOUT.ordinal)
                                }
                            )
                        } else {
                            WorkoutHubScreen(
                                viewModel = viewModel,
                                onOpenHistoryTab = {
                                    pushNavDestination(navigationBackStack, NavDestination.HISTORY.ordinal)
                                }
                            )
                        }
                    }
                    NavDestination.NUTRITION -> NutritionScreen(viewModel = viewModel)
                    NavDestination.HISTORY -> WorkoutHistoryScreen(
                        viewModel = viewModel,
                        onSelectExerciseForChart = { exerciseId ->
                            viewModel.setSelectedExercise(exerciseId)
                            pushNavDestination(navigationBackStack, NavDestination.GAINS.ordinal)
                        },
                        onStartRoutine = { routine ->
                            viewModel.startWorkoutWithRoutine(routine)
                            pushNavDestination(navigationBackStack, NavDestination.WORKOUT.ordinal)
                        },
                        onOpenWorkoutTab = {
                            pushNavDestination(navigationBackStack, NavDestination.WORKOUT.ordinal)
                        }
                    )
                }
            }
            }
        }
    }
    }

    WorkoutSocialShareHostDialog(viewModel = viewModel)

    if (showPaywall) {
        LifetimeProPaywallSheet(
            billingState = billingState,
            triggeredFeature = activePaywallFeature,
            onUnlockLifetimeClick = { activity -> viewModel.launchLifetimePurchase(activity) },
            onRestorePurchasesClick = { viewModel.restorePurchases() },
            onDismiss = { viewModel.dismissPaywall() }
        )
    }

    if (showOnboardingModal) {
        val profile = (profileState as? UiState.Success)?.data ?: UserProfile()
        GoalOnboardingModal(
            initialGoal = profile.resolvedFitnessGoal(),
            initialSplit = profile.resolvedTrainingSplit(),
            initialWeightUnit = profile.resolvedWeightUnit(),
            isFirstTimeOnboarding = !onboardingOpenedFromSettings,
            onSavePlan = { goal, split, unit ->
                viewModel.completeOnboarding(goal, split, unit) {
                    showOnboardingModal = false
                }
            },
            onSkipOrDismiss = {
                if (!onboardingOpenedFromSettings) {
                    viewModel.dismissOnboarding()
                }
                showOnboardingModal = false
            }
        )
    }
}

@Composable
private fun OfflineSyncStatusBanner(
    syncStatus: LocalSyncStatus,
    onSyncNow: () -> Unit
) {
    val shouldShow = !syncStatus.isOnline || syncStatus.isSyncing || syncStatus.pendingCount > 0
    AnimatedVisibility(visible = shouldShow) {
        val isOffline = !syncStatus.isOnline
        val borderColor = if (isOffline) AmberGold.copy(alpha = 0.55f) else CyanAccent.copy(alpha = 0.55f)
        val bgColor = if (isOffline) Color(0xFF211706) else Color(0xFF0A1E2E)
        val accentColor = if (isOffline) AmberGold else CyanAccent

        Surface(
            color = bgColor,
            border = BorderStroke(1.dp, borderColor),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .testTag("offline_sync_status_banner")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isOffline) Icons.Default.CloudOff else Icons.Default.CloudSync,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when {
                            isOffline && syncStatus.pendingCount > 0 ->
                                "Offline · ${syncStatus.pendingCount} workout/log update(s) cached locally"
                            isOffline ->
                                "Offline Mode · Saving workouts & progress locally"
                            syncStatus.isSyncing ->
                                "Back online · Syncing ${syncStatus.pendingCount} queued update(s)..."
                            else ->
                                "${syncStatus.pendingCount} local update(s) ready to sync"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.Medium
                    )
                }

                if (!isOffline && !syncStatus.isSyncing && syncStatus.pendingCount > 0) {
                    TextButton(
                        onClick = onSyncNow,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("banner_sync_now_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Sync,
                            contentDescription = "Sync now",
                            tint = CyanAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Sync",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = CyanAccent
                        )
                    }
                }
            }
        }
    }
}
