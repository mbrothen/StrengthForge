package com.example.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.example.data.analytics.BarEquipment
import com.example.data.analytics.BarEquipmentCatalog
import com.example.data.analytics.WeightUnit
import com.example.data.analytics.WorkoutAnalyticsHelper
import com.example.data.local.AndroidConnectivityObserver
import com.example.data.local.CachedBodyweightEntity
import com.example.data.local.CachedExerciseRecordEntity
import com.example.data.local.CachedNutritionEntity
import com.example.data.local.CachedRoutineEntity
import com.example.data.local.CachedUserProfileEntity
import com.example.data.local.CachedWorkoutLogEntity
import com.example.data.local.CachedWorkoutSessionEntity
import com.example.data.local.ConnectivityObserver
import com.example.data.local.LocalCacheJsonCodec
import com.example.data.local.LocalSyncStatus
import com.example.data.local.PendingSyncOpEntity
import com.example.data.local.StrengthForgeDatabase
import com.example.data.local.SyncOpType
import com.example.data.local.toDomain
import com.example.data.local.toEntity
import com.example.data.model.BodyGender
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
import com.example.data.onboarding.GoalOnboardingHelper
import com.example.data.onboarding.TrainingSplit
import com.example.data.schedule.Weekday
import com.google.firebase.Timestamp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class OfflineFirstWorkoutRepository(
    private val db: StrengthForgeDatabase,
    private val remote: RemoteWorkoutSyncTarget,
    private val connectivity: ConnectivityObserver,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) : WorkoutDataRepository {

    companion object {
        private const val REMOTE_SYNC_TIMEOUT_MS = 12_000L

        fun create(context: Context): OfflineFirstWorkoutRepository {
            val appCtx = context.applicationContext
            return OfflineFirstWorkoutRepository(
                db = StrengthForgeDatabase.getInstance(appCtx),
                remote = WorkoutRepository(appCtx),
                connectivity = AndroidConnectivityObserver(appCtx)
            )
        }
    }

    private val dao = db.localCacheDao()
    private val syncMutex = Mutex()
    private val attachedUsers = ConcurrentHashMap.newKeySet<String>()
    private val trackedUsers = ConcurrentHashMap.newKeySet<String>()

    private val isSyncingFlow = MutableStateFlow(false)
    private val lastSyncedAtMsFlow = MutableStateFlow<Long?>(null)
    private val lastSyncErrorFlow = MutableStateFlow<String?>(null)

    init {
        scope.launch {
            var previouslyOnline = connectivity.isOnline.value
            connectivity.isOnline.collect { online ->
                if (online) {
                    val users = trackedUsers.toList()
                    users.forEach { uid ->
                        ensureRemoteSyncAttached(uid)
                        launch {
                            if (!previouslyOnline) {
                                checkDeferredSeedIfNeeded(uid)
                            }
                            syncPendingChangesNow(uid)
                        }
                    }
                }
                previouslyOnline = online
            }
        }
    }

    private fun registerUser(userId: String) {
        if (userId.isBlank()) return
        trackedUsers.add(userId)
        ensureRemoteSyncAttached(userId)
    }

    private fun ensureRemoteSyncAttached(userId: String) {
        if (userId.isBlank() || !attachedUsers.add(userId)) return

        scope.launch {
            remote.observeUserProfile(userId)
                .catch { /* keep local Room stream active when offline */ }
                .collect { profile ->
                    dao.reconcileRemoteProfile(userId, profile.toEntity(overrideUserId = userId))
                }
        }

        scope.launch {
            remote.observeWorkouts(userId)
                .catch { }
                .collect { workouts ->
                    dao.reconcileRemoteWorkouts(
                        userId,
                        workouts.map { it.toEntity(overrideUserId = userId, pendingSync = false) }
                    )
                }
        }

        scope.launch {
            remote.observeExerciseRecords(userId)
                .catch { }
                .collect { exercises ->
                    dao.reconcileRemoteExercises(
                        userId,
                        exercises.map { it.toEntity(overrideUserId = userId, pendingSync = false) }
                    )
                }
        }

        scope.launch {
            remote.observeRoutines(userId)
                .catch { }
                .collect { routines ->
                    dao.reconcileRemoteRoutines(
                        userId,
                        routines.map { it.toEntity(overrideUserId = userId, pendingSync = false) }
                    )
                }
        }

        scope.launch {
            remote.observeLogs(userId)
                .catch { }
                .collect { logs ->
                    dao.reconcileRemoteLogs(
                        userId,
                        logs.map { it.toEntity(overrideUserId = userId, pendingSync = false) }
                    )
                }
        }

        scope.launch {
            remote.observeNutritionHistory(userId)
                .catch { }
                .collect { nutritionList ->
                    dao.reconcileRemoteNutritionHistory(
                        userId,
                        nutritionList.map { it.toEntity(overrideUserId = userId, pendingSync = false) }
                    )
                }
        }

        scope.launch {
            remote.observeBodyweightLogs(userId)
                .catch { }
                .collect { bodyweightList ->
                    dao.reconcileRemoteBodyweight(
                        userId,
                        bodyweightList.map { it.toEntity(overrideUserId = userId, pendingSync = false) }
                    )
                }
        }
    }

    // --- Reactive Observations Backed by Room ---

    override fun observeUserProfile(userId: String): Flow<UserProfile> =
        dao.observeUserProfile(userId)
            .onStart { registerUser(userId) }
            .map { it?.toDomain() ?: UserProfile(id = userId, userId = userId) }
            .distinctUntilChanged()

    override fun observeWorkouts(userId: String): Flow<List<WorkoutSession>> =
        dao.observeWorkouts(userId)
            .onStart { registerUser(userId) }
            .map { list -> list.map { it.toDomain() } }

    override fun observeExerciseRecords(userId: String): Flow<List<ExerciseRecord>> =
        dao.observeExercises(userId)
            .onStart { registerUser(userId) }
            .map { list -> list.map { it.toDomain() } }

    override fun observeRoutines(userId: String): Flow<List<WorkoutRoutine>> =
        dao.observeRoutines(userId)
            .onStart { registerUser(userId) }
            .map { list -> list.map { it.toDomain() } }

    override fun observeLogs(userId: String): Flow<List<WorkoutExerciseLog>> =
        dao.observeLogs(userId)
            .onStart { registerUser(userId) }
            .map { list -> list.map { it.toDomain() } }

    override fun observeNutrition(userId: String, dateString: String): Flow<DailyNutrition?> =
        dao.observeNutrition(userId, dateString)
            .onStart { registerUser(userId) }
            .map { it?.toDomain() }

    override fun observeNutritionHistory(userId: String): Flow<List<DailyNutrition>> =
        dao.observeNutritionHistory(userId)
            .onStart { registerUser(userId) }
            .map { list -> list.map { it.toDomain() } }

    override fun observeBodyweightLogs(userId: String): Flow<List<BodyweightEntry>> =
        dao.observeBodyweightLogs(userId)
            .onStart { registerUser(userId) }
            .map { list -> list.map { it.toDomain() } }

    override fun observeSyncStatus(userId: String): Flow<LocalSyncStatus> =
        combine(
            connectivity.isOnline,
            dao.observePendingSyncCount(userId),
            isSyncingFlow,
            lastSyncedAtMsFlow,
            lastSyncErrorFlow
        ) { online, pendingCount, syncing, lastSyncedAt, lastError ->
            LocalSyncStatus(
                isOnline = online,
                pendingCount = pendingCount,
                isSyncing = syncing,
                lastSyncedAtMs = lastSyncedAt,
                lastError = lastError
            )
        }.onStart { registerUser(userId) }

    // --- Seeding ---

    override suspend fun seedInitialDataIfNeeded(userId: String) {
        registerUser(userId)
        val cachedProfile = dao.getUserProfileSync(userId)
        if (cachedProfile != null) {
            if (connectivity.isOnline.value) {
                scope.launch {
                    checkDeferredSeedIfNeeded(userId)
                    syncPendingChangesNow(userId)
                }
            }
            return
        }

        if (connectivity.isOnline.value) {
            val remoteResult = runCatching {
                withTimeout(REMOTE_SYNC_TIMEOUT_MS) {
                    remote.seedInitialDataIfNeeded(userId)
                }
            }
            if (remoteResult.isSuccess) {
                return
            }
        }

        // Offline or unreachable on initial launch: seed lightweight local starter catalog so user can log offline
        seedLocalOfflineFallbackIfEmpty(userId)
    }

    private suspend fun checkDeferredSeedIfNeeded(userId: String) {
        val profile = dao.getUserProfileSync(userId)
        if (profile == null || profile.needsRemoteSeedCheck) {
            runCatching {
                withTimeout(REMOTE_SYNC_TIMEOUT_MS) {
                    remote.seedInitialDataIfNeeded(userId)
                }
            }.onSuccess {
                val refreshed = dao.getUserProfileSync(userId)
                if (refreshed != null && refreshed.needsRemoteSeedCheck) {
                    dao.upsertUserProfile(refreshed.copy(needsRemoteSeedCheck = false))
                }
            }
        }
    }

    private suspend fun seedLocalOfflineFallbackIfEmpty(userId: String) {
        db.withTransaction {
            if (dao.getUserProfileSync(userId) != null) return@withTransaction

            val starterProfile = UserProfile(
                id = userId,
                userId = userId,
                displayName = "Strength Athlete",
                onboardingCompleted = true
            ).toEntity(overrideUserId = userId, needsRemoteSeedCheck = true)
            dao.upsertUserProfile(starterProfile)

            if (dao.getExercisesSync(userId).isEmpty()) {
                val starterExercises = listOf(
                    ExerciseRecord(id = "bench_press", userId = userId, name = "Barbell Bench Press", category = "Chest", startingWeightLbs = 135.0, currentMaxWeightLbs = 135.0, historyCount = 0, isPrimary = true, equipmentId = BarEquipmentCatalog.ID_STANDARD_BAR, barWeightLbs = 45.0),
                    ExerciseRecord(id = "overhead_press", userId = userId, name = "Overhead Press", category = "Shoulders", startingWeightLbs = 85.0, currentMaxWeightLbs = 85.0, historyCount = 0, equipmentId = BarEquipmentCatalog.ID_STANDARD_BAR, barWeightLbs = 45.0),
                    ExerciseRecord(id = "barbell_squat", userId = userId, name = "Barbell Back Squat", category = "Legs", startingWeightLbs = 185.0, currentMaxWeightLbs = 185.0, historyCount = 0, isPrimary = true, equipmentId = BarEquipmentCatalog.ID_STANDARD_BAR, barWeightLbs = 45.0),
                    ExerciseRecord(id = "barbell_deadlift", userId = userId, name = "Barbell Deadlift", category = "Back", startingWeightLbs = 205.0, currentMaxWeightLbs = 205.0, historyCount = 0, isPrimary = true, equipmentId = BarEquipmentCatalog.ID_STANDARD_BAR, barWeightLbs = 45.0),
                    ExerciseRecord(id = "cable_row", userId = userId, name = "Seated Cable Row", category = "Back", startingWeightLbs = 110.0, currentMaxWeightLbs = 110.0, historyCount = 0, equipmentId = BarEquipmentCatalog.ID_NO_BAR, barWeightLbs = 0.0),
                    ExerciseRecord(id = "bicep_curl", userId = userId, name = "Dumbbell Bicep Curl", category = "Arms", startingWeightLbs = 25.0, currentMaxWeightLbs = 25.0, historyCount = 0, equipmentId = BarEquipmentCatalog.ID_DUMBBELL_HANDLE, barWeightLbs = 5.0),
                    ExerciseRecord(id = "tricep_pushdown", userId = userId, name = "Tricep Rope Pushdown", category = "Arms", startingWeightLbs = 40.0, currentMaxWeightLbs = 40.0, historyCount = 0, equipmentId = BarEquipmentCatalog.ID_NO_BAR, barWeightLbs = 0.0),
                    ExerciseRecord(id = "plank", userId = userId, name = "Plank", category = "Core", trackingType = ExerciseTrackingType.TIMED_HOLD.id, startingWeightLbs = 0.0, currentMaxWeightLbs = 0.0, defaultDurationSeconds = 60, startingDurationSeconds = 60, currentBestDurationSeconds = 60, historyCount = 0)
                ).map { it.toEntity(overrideUserId = userId, pendingSync = false) }
                dao.upsertExercises(starterExercises)
            }
        }
    }

    // --- Local-First Mutations + Sync Queue ---

    override suspend fun saveWorkout(
        userId: String,
        workoutName: String,
        durationMinutes: Int,
        notes: String,
        exerciseEntries: List<LoggedExerciseData>,
        customDate: Date?,
        restSeconds: Int
    ): String {
        registerUser(userId)
        val workoutId = "w_${UUID.randomUUID()}"
        val targetDate = customDate ?: Date()
        val dateSdf = SimpleDateFormat("MMM d, yyyy", Locale.US)
        val dateString = dateSdf.format(targetDate)
        val timestampMs = targetDate.time
        val totalVolume = exerciseEntries.sumOf { it.totalVolume }
        val completedSetsCount = exerciseEntries.sumOf { it.sets.count { s -> s.completed } }

        val workoutEntity = CachedWorkoutSessionEntity(
            userId = userId,
            id = workoutId,
            name = workoutName,
            totalVolumeLbs = totalVolume,
            durationMinutes = durationMinutes,
            notes = notes,
            exerciseCount = exerciseEntries.size,
            completedSetsCount = completedSetsCount,
            restSeconds = restSeconds.coerceAtLeast(5),
            dateString = dateString,
            createdAtMs = timestampMs,
            pendingSync = true
        )

        val logEntities = exerciseEntries.mapIndexed { idx, entry ->
            CachedWorkoutLogEntity(
                userId = userId,
                id = "${workoutId}_$idx",
                workoutId = workoutId,
                exerciseId = entry.exerciseId,
                exerciseName = entry.exerciseName,
                category = entry.category,
                trackingType = entry.trackingType.id,
                setsJson = LocalCacheJsonCodec.encodeExerciseSets(entry.sets),
                maxWeightLbs = entry.maxWeight,
                totalVolumeLbs = entry.totalVolume,
                estimatedOneRepMaxLbs = entry.estimated1RM,
                bestDurationSeconds = entry.bestDurationSeconds,
                totalDurationSeconds = entry.totalDurationSeconds,
                totalReps = entry.totalReps,
                dateString = dateString,
                dateMs = timestampMs,
                pendingSync = true
            )
        }

        val payload = JSONObject().apply {
            put("workoutId", workoutId)
            put("workoutName", workoutName)
            put("durationMinutes", durationMinutes)
            put("notes", notes)
            put("exerciseEntriesJson", LocalCacheJsonCodec.encodeLoggedExerciseData(exerciseEntries))
            put("customDateMs", timestampMs)
            put("restSeconds", restSeconds.coerceAtLeast(5))
        }.toString()

        db.withTransaction {
            dao.upsertWorkout(workoutEntity)
            dao.upsertLogs(logEntities)

            val affectedExerciseIds = exerciseEntries.mapNotNull { it.exerciseId.takeIf(String::isNotBlank) }.toSet()
            recalculateCachedExercisesLocked(userId, affectedExerciseIds)

            val profile = dao.getUserProfileSync(userId) ?: UserProfile(id = userId, userId = userId).toEntity(userId)
            dao.upsertUserProfile(
                profile.copy(
                    totalWorkoutsLogged = profile.totalWorkoutsLogged + 1,
                    totalLifetimeVolumeLbs = profile.totalLifetimeVolumeLbs + totalVolume,
                    updatedAtMs = System.currentTimeMillis()
                )
            )

            dao.enqueueSyncOp(
                PendingSyncOpEntity(
                    userId = userId,
                    opType = SyncOpType.SAVE_WORKOUT.name,
                    entityId = workoutId,
                    payloadJson = payload
                )
            )
        }

        triggerAsyncSyncIfOnline(userId)
        return workoutId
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
    ) {
        registerUser(userId)
        val existingWorkout = dao.getWorkoutSync(userId, workoutId)
        val targetDate = customDate ?: existingWorkout?.createdAtMs?.takeIf { it > 0L }?.let { Date(it) } ?: Date()
        val dateSdf = SimpleDateFormat("MMM d, yyyy", Locale.US)
        val dateString = dateSdf.format(targetDate)
        val timestampMs = targetDate.time
        val oldVolume = existingWorkout?.totalVolumeLbs ?: 0.0
        val newVolume = exerciseEntries.sumOf { it.totalVolume }
        val completedSetsCount = exerciseEntries.sumOf { it.sets.count { s -> s.completed } }

        val updatedWorkout = CachedWorkoutSessionEntity(
            userId = userId,
            id = workoutId,
            name = workoutName.trim(),
            totalVolumeLbs = newVolume,
            durationMinutes = durationMinutes,
            notes = notes,
            exerciseCount = exerciseEntries.size,
            completedSetsCount = completedSetsCount,
            restSeconds = restSeconds.coerceAtLeast(5),
            dateString = dateString,
            createdAtMs = timestampMs,
            pendingSync = true
        )

        val logEntities = exerciseEntries.mapIndexed { idx, entry ->
            CachedWorkoutLogEntity(
                userId = userId,
                id = "${workoutId}_$idx",
                workoutId = workoutId,
                exerciseId = entry.exerciseId,
                exerciseName = entry.exerciseName,
                category = entry.category,
                trackingType = entry.trackingType.id,
                setsJson = LocalCacheJsonCodec.encodeExerciseSets(entry.sets),
                maxWeightLbs = entry.maxWeight,
                totalVolumeLbs = entry.totalVolume,
                estimatedOneRepMaxLbs = entry.estimated1RM,
                bestDurationSeconds = entry.bestDurationSeconds,
                totalDurationSeconds = entry.totalDurationSeconds,
                totalReps = entry.totalReps,
                dateString = dateString,
                dateMs = timestampMs,
                pendingSync = true
            )
        }

        val payload = JSONObject().apply {
            put("workoutId", workoutId)
            put("workoutName", workoutName)
            put("durationMinutes", durationMinutes)
            put("notes", notes)
            put("exerciseEntriesJson", LocalCacheJsonCodec.encodeLoggedExerciseData(exerciseEntries))
            put("customDateMs", timestampMs)
            put("restSeconds", restSeconds.coerceAtLeast(5))
        }.toString()

        db.withTransaction {
            val oldLogs = dao.getLogsForWorkoutSync(userId, workoutId)
            val affectedIds = (oldLogs.map { it.exerciseId } + exerciseEntries.map { it.exerciseId })
                .filter { it.isNotBlank() }
                .toSet()

            dao.upsertWorkout(updatedWorkout)
            dao.deleteLogsForWorkout(userId, workoutId)
            dao.upsertLogs(logEntities)
            recalculateCachedExercisesLocked(userId, affectedIds)

            val volumeDelta = newVolume - oldVolume
            if (volumeDelta != 0.0) {
                val profile = dao.getUserProfileSync(userId)
                if (profile != null) {
                    dao.upsertUserProfile(
                        profile.copy(
                            totalLifetimeVolumeLbs = maxOf(0.0, profile.totalLifetimeVolumeLbs + volumeDelta),
                            updatedAtMs = System.currentTimeMillis()
                        )
                    )
                }
            }

            dao.enqueueSyncOp(
                PendingSyncOpEntity(
                    userId = userId,
                    opType = SyncOpType.UPDATE_WORKOUT.name,
                    entityId = workoutId,
                    payloadJson = payload
                )
            )
        }

        triggerAsyncSyncIfOnline(userId)
    }

    override suspend fun updateWorkoutMetadata(
        userId: String,
        workout: WorkoutSession,
        newName: String,
        newDate: Date,
        newDurationMinutes: Int,
        newNotes: String,
        newTotalVolumeLbs: Double
    ) {
        registerUser(userId)
        val dateSdf = SimpleDateFormat("MMM d, yyyy", Locale.US)
        val dateString = dateSdf.format(newDate)
        val timestampMs = newDate.time

        val payload = JSONObject().apply {
            put("workoutId", workout.id)
            put("workoutName", workout.name)
            put("oldTotalVolumeLbs", workout.totalVolumeLbs)
            put("newName", newName)
            put("newDateMs", timestampMs)
            put("newDurationMinutes", newDurationMinutes)
            put("newNotes", newNotes)
            put("newTotalVolumeLbs", newTotalVolumeLbs)
        }.toString()

        db.withTransaction {
            val existing = dao.getWorkoutSync(userId, workout.id) ?: workout.toEntity(userId)
            dao.upsertWorkout(
                existing.copy(
                    name = newName.trim(),
                    dateString = dateString,
                    createdAtMs = timestampMs,
                    durationMinutes = newDurationMinutes,
                    notes = newNotes,
                    totalVolumeLbs = newTotalVolumeLbs,
                    pendingSync = true
                )
            )
            val assocLogs = dao.getLogsForWorkoutSync(userId, workout.id)
            if (assocLogs.isNotEmpty()) {
                dao.upsertLogs(assocLogs.map { it.copy(dateString = dateString, dateMs = timestampMs, pendingSync = true) })
            }

            val volumeDelta = newTotalVolumeLbs - workout.totalVolumeLbs
            if (volumeDelta != 0.0) {
                val profile = dao.getUserProfileSync(userId)
                if (profile != null) {
                    dao.upsertUserProfile(
                        profile.copy(
                            totalLifetimeVolumeLbs = maxOf(0.0, profile.totalLifetimeVolumeLbs + volumeDelta),
                            updatedAtMs = System.currentTimeMillis()
                        )
                    )
                }
            }

            dao.enqueueSyncOp(
                PendingSyncOpEntity(
                    userId = userId,
                    opType = SyncOpType.UPDATE_WORKOUT_METADATA.name,
                    entityId = workout.id,
                    payloadJson = payload
                )
            )
        }

        triggerAsyncSyncIfOnline(userId)
    }

    override suspend fun deleteWorkout(userId: String, workout: WorkoutSession) {
        registerUser(userId)
        val payload = JSONObject().apply {
            put("workoutId", workout.id)
            put("workoutName", workout.name)
            put("totalVolumeLbs", workout.totalVolumeLbs)
            put("durationMinutes", workout.durationMinutes)
            put("notes", workout.notes)
            put("dateString", workout.dateString)
        }.toString()

        db.withTransaction {
            val assocLogs = dao.getLogsForWorkoutSync(userId, workout.id)
            val affectedIds = assocLogs.mapNotNull { it.exerciseId.takeIf(String::isNotBlank) }.toSet()

            dao.deleteWorkout(userId, workout.id)
            dao.deleteLogsForWorkout(userId, workout.id)
            recalculateCachedExercisesLocked(userId, affectedIds)

            val profile = dao.getUserProfileSync(userId)
            if (profile != null) {
                dao.upsertUserProfile(
                    profile.copy(
                        totalWorkoutsLogged = maxOf(0, profile.totalWorkoutsLogged - 1),
                        totalLifetimeVolumeLbs = maxOf(0.0, profile.totalLifetimeVolumeLbs - workout.totalVolumeLbs),
                        updatedAtMs = System.currentTimeMillis()
                    )
                )
            }

            dao.enqueueSyncOp(
                PendingSyncOpEntity(
                    userId = userId,
                    opType = SyncOpType.DELETE_WORKOUT.name,
                    entityId = workout.id,
                    payloadJson = payload
                )
            )
        }

        triggerAsyncSyncIfOnline(userId)
    }

    override suspend fun saveExercise(userId: String, exercise: ExerciseRecord): String {
        registerUser(userId)
        val exId = if (exercise.id.isNotBlank()) exercise.id else "ex_${UUID.randomUUID()}"
        val resolved = exercise.copy(id = exId, userId = userId, name = exercise.name.trim())

        val payload = JSONObject().apply {
            put("id", resolved.id)
            put("name", resolved.name)
            put("category", resolved.category)
            put("trackingType", resolved.resolvedTrackingType().id)
            put("startingWeightLbs", resolved.startingWeightLbs)
            put("currentMaxWeightLbs", resolved.currentMaxWeightLbs)
            put("personalRecord1RMLbs", resolved.personalRecord1RMLbs)
            put("percentIncrease", resolved.percentIncrease)
            put("historyCount", resolved.historyCount)
            put("defaultSets", resolved.defaultSets.coerceAtLeast(1))
            put("defaultReps", resolved.defaultReps.coerceAtLeast(1))
            put("defaultDurationSeconds", resolved.defaultDurationSeconds.coerceAtLeast(5))
            put("startingDurationSeconds", resolved.startingDurationSeconds.coerceAtLeast(5))
            put("currentBestDurationSeconds", resolved.currentBestDurationSeconds.coerceAtLeast(0))
            put("bestReps", resolved.bestReps.coerceAtLeast(0))
            put("isPrimary", resolved.isPrimary)
            put("primaryMusclesJson", LocalCacheJsonCodec.encodeStringList(resolved.primaryMuscles))
            put("secondaryMusclesJson", LocalCacheJsonCodec.encodeStringList(resolved.secondaryMuscles))
            put("notes", resolved.notes)
            put("equipmentId", resolved.equipmentId)
            resolved.barWeightLbs?.let { put("barWeightLbs", it) }
            put("lastLoggedDateMs", resolved.lastLoggedDate?.toDate()?.time ?: System.currentTimeMillis())
        }.toString()

        db.withTransaction {
            dao.upsertExercise(resolved.toEntity(overrideUserId = userId, pendingSync = true))
            dao.enqueueSyncOp(
                PendingSyncOpEntity(
                    userId = userId,
                    opType = SyncOpType.SAVE_EXERCISE.name,
                    entityId = exId,
                    payloadJson = payload
                )
            )
        }

        triggerAsyncSyncIfOnline(userId)
        return exId
    }

    override suspend fun deleteExercise(userId: String, exerciseId: String) {
        registerUser(userId)
        db.withTransaction {
            dao.deleteExercise(userId, exerciseId)
            dao.enqueueSyncOp(
                PendingSyncOpEntity(
                    userId = userId,
                    opType = SyncOpType.DELETE_EXERCISE.name,
                    entityId = exerciseId,
                    payloadJson = JSONObject().put("exerciseId", exerciseId).toString()
                )
            )
        }
        triggerAsyncSyncIfOnline(userId)
    }

    override suspend fun saveRoutine(userId: String, routine: WorkoutRoutine): String {
        registerUser(userId)
        val routineId = if (routine.id.isNotBlank()) routine.id else "routine_${UUID.randomUUID()}"
        val resolved = routine.copy(
            id = routineId,
            userId = userId,
            name = routine.name.trim(),
            description = routine.description.trim(),
            scheduledDays = routine.scheduledDays.filter { it in 1..7 }.distinct().sorted()
        )

        val payload = JSONObject().apply {
            put("id", resolved.id)
            put("name", resolved.name)
            put("description", resolved.description)
            put("targetMuscle", resolved.targetMuscle)
            put("exerciseIdsJson", LocalCacheJsonCodec.encodeStringList(resolved.exerciseIds))
            put("defaultSets", resolved.defaultSets.coerceAtLeast(1))
            put("restSeconds", resolved.restSeconds.coerceAtLeast(5))
            put("scheduledDaysJson", LocalCacheJsonCodec.encodeIntList(resolved.scheduledDays))
            put("createdAtMs", resolved.createdAt?.toDate()?.time ?: System.currentTimeMillis())
        }.toString()

        db.withTransaction {
            dao.upsertRoutine(resolved.toEntity(overrideUserId = userId, pendingSync = true))
            dao.enqueueSyncOp(
                PendingSyncOpEntity(
                    userId = userId,
                    opType = SyncOpType.SAVE_ROUTINE.name,
                    entityId = routineId,
                    payloadJson = payload
                )
            )
        }
        triggerAsyncSyncIfOnline(userId)
        return routineId
    }

    override suspend fun deleteRoutine(userId: String, routineId: String) {
        registerUser(userId)
        db.withTransaction {
            dao.deleteRoutine(userId, routineId)
            dao.enqueueSyncOp(
                PendingSyncOpEntity(
                    userId = userId,
                    opType = SyncOpType.DELETE_ROUTINE.name,
                    entityId = routineId,
                    payloadJson = JSONObject().put("routineId", routineId).toString()
                )
            )
        }
        triggerAsyncSyncIfOnline(userId)
    }

    override suspend fun logBodyweight(
        userId: String,
        dateString: String,
        weightLbs: Double,
        bodyFatPercent: Double?,
        notes: String
    ) {
        registerUser(userId)
        val key = dateString.trim().ifBlank { return }
        if (weightLbs <= 0.0) return

        val roundedWeight = Math.round(weightLbs * 10.0) / 10.0
        val roundedBf = bodyFatPercent?.takeIf { it in 2.0..70.0 }?.let { Math.round(it * 10.0) / 10.0 }
        val cleanNotes = notes.trim()

        val payload = JSONObject().apply {
            put("dateString", key)
            put("weightLbs", roundedWeight)
            if (roundedBf != null) put("bodyFatPercent", roundedBf)
            put("notes", cleanNotes)
        }.toString()

        db.withTransaction {
            dao.upsertBodyweight(
                CachedBodyweightEntity(
                    userId = userId,
                    dateString = key,
                    id = key,
                    weightLbs = roundedWeight,
                    bodyFatPercent = roundedBf,
                    notes = cleanNotes,
                    updatedAtMs = System.currentTimeMillis(),
                    pendingSync = true
                )
            )
            dao.enqueueSyncOp(
                PendingSyncOpEntity(
                    userId = userId,
                    opType = SyncOpType.LOG_BODYWEIGHT.name,
                    entityId = key,
                    payloadJson = payload
                )
            )
        }
        triggerAsyncSyncIfOnline(userId)
    }

    override suspend fun deleteBodyweightEntry(userId: String, dateString: String) {
        registerUser(userId)
        val key = dateString.trim().ifBlank { return }
        db.withTransaction {
            dao.deleteBodyweight(userId, key)
            dao.enqueueSyncOp(
                PendingSyncOpEntity(
                    userId = userId,
                    opType = SyncOpType.DELETE_BODYWEIGHT.name,
                    entityId = key,
                    payloadJson = JSONObject().put("dateString", key).toString()
                )
            )
        }
        triggerAsyncSyncIfOnline(userId)
    }

    override suspend fun updateNutrition(
        userId: String,
        dateString: String,
        calories: Int,
        protein: Int,
        carbs: Int,
        fats: Int,
        meals: List<MealEntry>
    ) {
        registerUser(userId)
        val cleanCal = calories.coerceAtLeast(0)
        val cleanProt = protein.coerceAtLeast(0)
        val cleanCarbs = carbs.coerceAtLeast(0)
        val cleanFats = fats.coerceAtLeast(0)
        val mealsJson = LocalCacheJsonCodec.encodeMealEntries(meals)

        val payload = JSONObject().apply {
            put("dateString", dateString)
            put("calories", cleanCal)
            put("protein", cleanProt)
            put("carbs", cleanCarbs)
            put("fats", cleanFats)
            put("mealsJson", mealsJson)
        }.toString()

        db.withTransaction {
            dao.upsertNutrition(
                CachedNutritionEntity(
                    userId = userId,
                    dateString = dateString,
                    id = dateString,
                    calories = cleanCal,
                    proteinG = cleanProt,
                    carbsG = cleanCarbs,
                    fatsG = cleanFats,
                    mealsJson = mealsJson,
                    updatedAtMs = System.currentTimeMillis(),
                    pendingSync = true
                )
            )
            dao.enqueueSyncOp(
                PendingSyncOpEntity(
                    userId = userId,
                    opType = SyncOpType.UPDATE_NUTRITION.name,
                    entityId = dateString,
                    payloadJson = payload
                )
            )
        }
        triggerAsyncSyncIfOnline(userId)
    }

    override suspend fun saveMealPresets(userId: String, presets: List<MealPreset>) {
        registerUser(userId)
        val presetsJson = LocalCacheJsonCodec.encodeMealPresets(presets)
        db.withTransaction {
            val profile = dao.getUserProfileSync(userId) ?: UserProfile(id = userId, userId = userId).toEntity(userId)
            dao.upsertUserProfile(
                profile.copy(
                    mealPresetsJson = presetsJson,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
            dao.enqueueSyncOp(
                PendingSyncOpEntity(
                    userId = userId,
                    opType = SyncOpType.SAVE_MEAL_PRESETS.name,
                    entityId = userId,
                    payloadJson = JSONObject().put("presetsJson", presetsJson).toString()
                )
            )
        }
        triggerAsyncSyncIfOnline(userId)
    }

    override suspend fun saveEquipmentPresets(userId: String, equipment: List<BarEquipment>) {
        registerUser(userId)
        val equipmentJson = LocalCacheJsonCodec.encodeEquipmentPresets(equipment)
        db.withTransaction {
            val profile = dao.getUserProfileSync(userId) ?: UserProfile(id = userId, userId = userId).toEntity(userId)
            dao.upsertUserProfile(
                profile.copy(
                    equipmentPresetsJson = equipmentJson,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
            dao.enqueueSyncOp(
                PendingSyncOpEntity(
                    userId = userId,
                    opType = SyncOpType.SAVE_EQUIPMENT_PRESETS.name,
                    entityId = userId,
                    payloadJson = JSONObject().put("equipmentJson", equipmentJson).toString()
                )
            )
        }
        triggerAsyncSyncIfOnline(userId)
    }

    override suspend fun updateMacroTargets(
        userId: String,
        targetCalories: Int,
        targetMin: Int,
        targetMax: Int,
        proteinG: Int,
        carbsG: Int,
        fatsG: Int
    ) {
        registerUser(userId)
        val payload = JSONObject().apply {
            put("targetCalories", targetCalories)
            put("targetMin", targetMin)
            put("targetMax", targetMax)
            put("proteinG", proteinG)
            put("carbsG", carbsG)
            put("fatsG", fatsG)
        }.toString()

        db.withTransaction {
            val profile = dao.getUserProfileSync(userId) ?: UserProfile(id = userId, userId = userId).toEntity(userId)
            dao.upsertUserProfile(
                profile.copy(
                    targetCalories = targetCalories,
                    targetCaloriesMin = targetMin,
                    targetCaloriesMax = targetMax,
                    proteinGrams = proteinG,
                    carbsGrams = carbsG,
                    fatsGrams = fatsG,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
            dao.enqueueSyncOp(
                PendingSyncOpEntity(
                    userId = userId,
                    opType = SyncOpType.UPDATE_MACRO_TARGETS.name,
                    entityId = userId,
                    payloadJson = payload
                )
            )
        }
        triggerAsyncSyncIfOnline(userId)
    }

    override suspend fun updateGoogleSheetMetadata(
        userId: String,
        sheetId: String,
        sheetUrl: String,
        lastSyncAt: String
    ) {
        registerUser(userId)
        val payload = JSONObject().apply {
            put("sheetId", sheetId)
            put("sheetUrl", sheetUrl)
            put("lastSyncAt", lastSyncAt)
        }.toString()

        db.withTransaction {
            val profile = dao.getUserProfileSync(userId) ?: UserProfile(id = userId, userId = userId).toEntity(userId)
            dao.upsertUserProfile(
                profile.copy(
                    googleSheetId = sheetId,
                    googleSheetUrl = sheetUrl,
                    lastSheetSyncAt = lastSyncAt,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
            dao.enqueueSyncOp(
                PendingSyncOpEntity(
                    userId = userId,
                    opType = SyncOpType.UPDATE_GOOGLE_SHEET_META.name,
                    entityId = userId,
                    payloadJson = payload
                )
            )
        }
        triggerAsyncSyncIfOnline(userId)
    }

    override suspend fun updateAutoSyncSheets(userId: String, enabled: Boolean) {
        registerUser(userId)
        db.withTransaction {
            val profile = dao.getUserProfileSync(userId) ?: UserProfile(id = userId, userId = userId).toEntity(userId)
            dao.upsertUserProfile(
                profile.copy(
                    autoSyncSheets = enabled,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
            dao.enqueueSyncOp(
                PendingSyncOpEntity(
                    userId = userId,
                    opType = SyncOpType.UPDATE_AUTO_SYNC_SHEETS.name,
                    entityId = userId,
                    payloadJson = JSONObject().put("enabled", enabled).toString()
                )
            )
        }
        triggerAsyncSyncIfOnline(userId)
    }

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
    ) {
        registerUser(userId)
        val payload = JSONObject().apply {
            weightUnit?.let { put("weightUnit", it.id) }
            defaultRestSeconds?.let { put("defaultRestSeconds", it.coerceIn(15, 300)) }
            restNotificationsEnabled?.let { put("restNotificationsEnabled", it) }
            onboardingCompleted?.let { put("onboardingCompleted", it) }
            firstDayOfWeek?.let { put("firstDayOfWeek", it.isoDay) }
            workoutRemindersEnabled?.let { put("workoutRemindersEnabled", it) }
            workoutReminderHour?.let { put("workoutReminderHour", it.coerceIn(0, 23)) }
            workoutReminderMinute?.let { put("workoutReminderMinute", it.coerceIn(0, 59)) }
        }.toString()

        db.withTransaction {
            val profile = dao.getUserProfileSync(userId) ?: UserProfile(id = userId, userId = userId).toEntity(userId)
            dao.upsertUserProfile(
                profile.copy(
                    weightUnit = weightUnit?.id ?: profile.weightUnit,
                    defaultRestSeconds = defaultRestSeconds?.coerceIn(15, 300) ?: profile.defaultRestSeconds,
                    restNotificationsEnabled = restNotificationsEnabled ?: profile.restNotificationsEnabled,
                    onboardingCompleted = onboardingCompleted ?: profile.onboardingCompleted,
                    firstDayOfWeek = firstDayOfWeek?.isoDay ?: profile.firstDayOfWeek,
                    workoutRemindersEnabled = workoutRemindersEnabled ?: profile.workoutRemindersEnabled,
                    workoutReminderHour = workoutReminderHour?.coerceIn(0, 23) ?: profile.workoutReminderHour,
                    workoutReminderMinute = workoutReminderMinute?.coerceIn(0, 59) ?: profile.workoutReminderMinute,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
            dao.enqueueSyncOp(
                PendingSyncOpEntity(
                    userId = userId,
                    opType = SyncOpType.UPDATE_USER_PREFERENCES.name,
                    entityId = userId,
                    payloadJson = payload
                )
            )
        }
        triggerAsyncSyncIfOnline(userId)
    }

    override suspend fun updateBodyProfile(
        userId: String,
        bodyWeightLbs: Double?,
        heightCm: Double?,
        ageYears: Int?,
        bodyGender: BodyGender?
    ) {
        registerUser(userId)
        val cleanWeight = bodyWeightLbs?.takeIf { it > 0.0 }?.coerceIn(70.0, 500.0)
        val cleanHeight = heightCm?.takeIf { it > 0.0 }?.coerceIn(120.0, 230.0)
        val cleanAge = ageYears?.takeIf { it > 0 }?.coerceIn(13, 100)
        val cleanGenderId = bodyGender?.id ?: ""

        val payload = JSONObject().apply {
            if (cleanWeight != null) put("bodyWeightLbs", cleanWeight)
            if (cleanHeight != null) put("heightCm", cleanHeight)
            if (cleanAge != null) put("ageYears", cleanAge)
            put("bodyGender", cleanGenderId)
        }.toString()

        db.withTransaction {
            val profile = dao.getUserProfileSync(userId) ?: UserProfile(id = userId, userId = userId).toEntity(userId)
            dao.upsertUserProfile(
                profile.copy(
                    bodyWeightLbs = cleanWeight,
                    heightCm = cleanHeight,
                    ageYears = cleanAge,
                    bodyGender = cleanGenderId,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
            dao.enqueueSyncOp(
                PendingSyncOpEntity(
                    userId = userId,
                    opType = SyncOpType.UPDATE_BODY_PROFILE.name,
                    entityId = userId,
                    payloadJson = payload
                )
            )
        }
        triggerAsyncSyncIfOnline(userId)
    }

    override suspend fun completeOnboarding(
        userId: String,
        goal: FitnessGoal,
        split: TrainingSplit,
        weightUnit: WeightUnit
    ) {
        registerUser(userId)
        val payload = JSONObject().apply {
            put("goalId", goal.id)
            put("splitId", split.id)
            put("weightUnitId", weightUnit.id)
        }.toString()

        db.withTransaction {
            val profile = dao.getUserProfileSync(userId) ?: UserProfile(id = userId, userId = userId).toEntity(userId)
            val restSecs = profile.defaultRestSeconds.coerceIn(15, 300)
            dao.upsertUserProfile(
                profile.copy(
                    targetCalories = goal.targetCalories,
                    targetCaloriesMin = goal.minCalories,
                    targetCaloriesMax = goal.maxCalories,
                    proteinGrams = goal.proteinG,
                    carbsGrams = goal.carbsG,
                    fatsGrams = goal.fatsG,
                    fitnessGoal = goal.id,
                    trainingSplit = split.id,
                    weightUnit = weightUnit.id,
                    onboardingCompleted = true,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
            dao.clearRoutinesForUser(userId)
            val starterRoutines = GoalOnboardingHelper.buildStarterRoutines(
                userId = userId,
                split = split,
                defaultRestSeconds = restSecs
            ).map { it.toEntity(overrideUserId = userId, pendingSync = true) }
            dao.upsertRoutines(starterRoutines)

            dao.enqueueSyncOp(
                PendingSyncOpEntity(
                    userId = userId,
                    opType = SyncOpType.COMPLETE_ONBOARDING.name,
                    entityId = userId,
                    payloadJson = payload
                )
            )
        }
        triggerAsyncSyncIfOnline(userId)
    }

    override suspend fun deleteAllUserData(userId: String) {
        registerUser(userId)
        db.withTransaction {
            dao.clearSyncOpsForUser(userId)
            dao.clearAllUserDataExceptQueue(userId)
        }
        if (connectivity.isOnline.value) {
            runCatching {
                withTimeout(REMOTE_SYNC_TIMEOUT_MS) {
                    remote.deleteAllUserData(userId)
                }
            }
        } else {
            dao.enqueueSyncOp(
                PendingSyncOpEntity(
                    userId = userId,
                    opType = SyncOpType.DELETE_ALL_USER_DATA.name,
                    entityId = userId,
                    payloadJson = "{}"
                )
            )
        }
    }

    // --- Local PR Recalculation Helper ---

    private suspend fun recalculateCachedExercisesLocked(userId: String, exerciseIds: Set<String>) {
        if (exerciseIds.isEmpty()) return
        for (exId in exerciseIds) {
            val cachedEx = dao.getExerciseSync(userId, exId) ?: continue
            val exDomain = cachedEx.toDomain()
            val logsList = dao.getLogsForExerciseSync(userId, exId)
                .map { it.toDomain() }
                .sortedBy { WorkoutAnalyticsHelper.resolveLogDate(it)?.time ?: 0L }

            if (logsList.isNotEmpty()) {
                val prStats = WorkoutAnalyticsHelper.computePerformedExercisePrFor(exDomain, logsList)
                val latestMs = logsList.mapNotNull { it.date?.toDate()?.time }.maxOrNull() ?: cachedEx.lastLoggedDateMs
                dao.upsertExercise(
                    cachedEx.copy(
                        startingWeightLbs = prStats?.startingWeightLbs?.takeIf { it > 0.0 } ?: cachedEx.startingWeightLbs,
                        currentMaxWeightLbs = prStats?.maxWeightLbs ?: 0.0,
                        personalRecord1RMLbs = prStats?.best1RM ?: 0.0,
                        currentBestDurationSeconds = prStats?.bestDurationSeconds ?: 0,
                        bestReps = prStats?.bestReps ?: 0,
                        percentIncrease = prStats?.percentIncrease ?: 0.0,
                        historyCount = logsList.size,
                        startingDurationSeconds = prStats?.startingDurationSeconds?.takeIf { it > 0 }
                            ?: cachedEx.startingDurationSeconds,
                        lastLoggedDateMs = latestMs,
                        pendingSync = true
                    )
                )
            } else {
                dao.upsertExercise(
                    cachedEx.copy(
                        currentMaxWeightLbs = cachedEx.startingWeightLbs,
                        personalRecord1RMLbs = 0.0,
                        currentBestDurationSeconds = cachedEx.defaultDurationSeconds,
                        bestReps = 0,
                        percentIncrease = 0.0,
                        historyCount = 0,
                        pendingSync = true
                    )
                )
            }
        }
    }

    // --- Background FIFO Sync Queue Processor ---

    private fun triggerAsyncSyncIfOnline(userId: String) {
        if (!connectivity.isOnline.value) return
        scope.launch {
            syncPendingChangesNow(userId)
        }
    }

    override suspend fun syncPendingChangesNow(userId: String) {
        if (userId.isBlank() || !connectivity.isOnline.value) return

        syncMutex.withLock {
            if (!connectivity.isOnline.value) return
            val ops = dao.getPendingOpsForUser(userId)
            if (ops.isEmpty()) {
                lastSyncErrorFlow.value = null
                return
            }

            isSyncingFlow.value = true
            lastSyncErrorFlow.value = null
            try {
                for (op in ops) {
                    if (!connectivity.isOnline.value) break

                    val result = runCatching {
                        withTimeout(REMOTE_SYNC_TIMEOUT_MS) {
                            executeSyncOp(op)
                        }
                    }

                    if (result.isSuccess) {
                        dao.deleteSyncOp(op.opId)
                        markEntitySynced(op)
                    } else {
                        val errMsg = result.exceptionOrNull()?.message ?: "Sync failed"
                        dao.updateSyncOpFailure(op.opId, op.retryCount + 1, errMsg)
                        lastSyncErrorFlow.value = errMsg
                        break // Preserve FIFO ordering on failure
                    }
                }
                if (dao.getPendingOpCountSync(userId) == 0) {
                    lastSyncedAtMsFlow.value = System.currentTimeMillis()
                    lastSyncErrorFlow.value = null
                }
            } finally {
                isSyncingFlow.value = false
            }
        }
    }

    private suspend fun executeSyncOp(op: PendingSyncOpEntity) {
        val json = runCatching { JSONObject(op.payloadJson) }.getOrElse { JSONObject() }
        val opType = SyncOpType.valueOf(op.opType)
        when (opType) {
            SyncOpType.SAVE_WORKOUT -> {
                val entries = LocalCacheJsonCodec.decodeLoggedExerciseData(json.optString("exerciseEntriesJson"))
                val dateMs = json.optLong("customDateMs", 0L)
                remote.saveWorkoutWithId(
                    userId = op.userId,
                    workoutId = json.optString("workoutId").ifBlank { op.entityId },
                    workoutName = json.optString("workoutName"),
                    durationMinutes = json.optInt("durationMinutes", 45),
                    notes = json.optString("notes"),
                    exerciseEntries = entries,
                    customDate = if (dateMs > 0L) Date(dateMs) else null,
                    restSeconds = json.optInt("restSeconds", 90)
                )
            }
            SyncOpType.UPDATE_WORKOUT -> {
                val entries = LocalCacheJsonCodec.decodeLoggedExerciseData(json.optString("exerciseEntriesJson"))
                val dateMs = json.optLong("customDateMs", 0L)
                remote.updateWorkoutWithExercises(
                    userId = op.userId,
                    workoutId = json.optString("workoutId").ifBlank { op.entityId },
                    workoutName = json.optString("workoutName"),
                    durationMinutes = json.optInt("durationMinutes", 45),
                    notes = json.optString("notes"),
                    exerciseEntries = entries,
                    customDate = if (dateMs > 0L) Date(dateMs) else null,
                    restSeconds = json.optInt("restSeconds", 90)
                )
            }
            SyncOpType.UPDATE_WORKOUT_METADATA -> {
                val session = WorkoutSession(
                    id = json.optString("workoutId").ifBlank { op.entityId },
                    userId = op.userId,
                    name = json.optString("workoutName"),
                    totalVolumeLbs = json.optDouble("oldTotalVolumeLbs", 0.0)
                )
                remote.updateWorkoutMetadata(
                    userId = op.userId,
                    workout = session,
                    newName = json.optString("newName"),
                    newDate = Date(json.optLong("newDateMs", System.currentTimeMillis())),
                    newDurationMinutes = json.optInt("newDurationMinutes", 45),
                    newNotes = json.optString("newNotes"),
                    newTotalVolumeLbs = json.optDouble("newTotalVolumeLbs", 0.0)
                )
            }
            SyncOpType.DELETE_WORKOUT -> {
                val session = WorkoutSession(
                    id = json.optString("workoutId").ifBlank { op.entityId },
                    userId = op.userId,
                    name = json.optString("workoutName"),
                    totalVolumeLbs = json.optDouble("totalVolumeLbs", 0.0),
                    durationMinutes = json.optInt("durationMinutes", 45),
                    notes = json.optString("notes"),
                    dateString = json.optString("dateString")
                )
                remote.deleteWorkout(op.userId, session)
            }
            SyncOpType.SAVE_EXERCISE -> {
                val lastMs = json.optLong("lastLoggedDateMs", System.currentTimeMillis())
                val record = ExerciseRecord(
                    id = json.optString("id").ifBlank { op.entityId },
                    userId = op.userId,
                    name = json.optString("name"),
                    category = json.optString("category", "Chest"),
                    trackingType = json.optString("trackingType", ExerciseTrackingType.WEIGHTED.id),
                    startingWeightLbs = json.optDouble("startingWeightLbs", 0.0),
                    currentMaxWeightLbs = json.optDouble("currentMaxWeightLbs", 0.0),
                    personalRecord1RMLbs = json.optDouble("personalRecord1RMLbs", 0.0),
                    percentIncrease = json.optDouble("percentIncrease", 0.0),
                    historyCount = json.optInt("historyCount", 0),
                    defaultSets = json.optInt("defaultSets", 3),
                    defaultReps = json.optInt("defaultReps", 8),
                    defaultDurationSeconds = json.optInt("defaultDurationSeconds", 60),
                    startingDurationSeconds = json.optInt("startingDurationSeconds", 60),
                    currentBestDurationSeconds = json.optInt("currentBestDurationSeconds", 0),
                    bestReps = json.optInt("bestReps", 0),
                    isPrimary = json.optBoolean("isPrimary", false),
                    primaryMuscles = LocalCacheJsonCodec.decodeStringList(json.optString("primaryMusclesJson")),
                    secondaryMuscles = LocalCacheJsonCodec.decodeStringList(json.optString("secondaryMusclesJson")),
                    notes = json.optString("notes"),
                    equipmentId = json.optString("equipmentId"),
                    barWeightLbs = if (json.has("barWeightLbs")) json.optDouble("barWeightLbs") else null,
                    lastLoggedDate = Timestamp(Date(lastMs))
                )
                remote.saveExercise(op.userId, record)
            }
            SyncOpType.DELETE_EXERCISE -> {
                remote.deleteExercise(op.userId, json.optString("exerciseId").ifBlank { op.entityId })
            }
            SyncOpType.SAVE_ROUTINE -> {
                val createdMs = json.optLong("createdAtMs", System.currentTimeMillis())
                val routine = WorkoutRoutine(
                    id = json.optString("id").ifBlank { op.entityId },
                    userId = op.userId,
                    name = json.optString("name"),
                    description = json.optString("description"),
                    targetMuscle = json.optString("targetMuscle", "Push"),
                    exerciseIds = LocalCacheJsonCodec.decodeStringList(json.optString("exerciseIdsJson")),
                    defaultSets = json.optInt("defaultSets", 3),
                    restSeconds = json.optInt("restSeconds", 90),
                    scheduledDays = LocalCacheJsonCodec.decodeIntList(json.optString("scheduledDaysJson")),
                    createdAt = Timestamp(Date(createdMs))
                )
                remote.saveRoutine(op.userId, routine)
            }
            SyncOpType.DELETE_ROUTINE -> {
                remote.deleteRoutine(op.userId, json.optString("routineId").ifBlank { op.entityId })
            }
            SyncOpType.LOG_BODYWEIGHT -> {
                val bf = if (json.has("bodyFatPercent")) json.optDouble("bodyFatPercent") else null
                remote.logBodyweight(
                    userId = op.userId,
                    dateString = json.optString("dateString").ifBlank { op.entityId },
                    weightLbs = json.optDouble("weightLbs", 0.0),
                    bodyFatPercent = bf,
                    notes = json.optString("notes")
                )
            }
            SyncOpType.DELETE_BODYWEIGHT -> {
                remote.deleteBodyweightEntry(op.userId, json.optString("dateString").ifBlank { op.entityId })
            }
            SyncOpType.UPDATE_NUTRITION -> {
                remote.updateNutrition(
                    userId = op.userId,
                    dateString = json.optString("dateString").ifBlank { op.entityId },
                    calories = json.optInt("calories", 0),
                    protein = json.optInt("protein", 0),
                    carbs = json.optInt("carbs", 0),
                    fats = json.optInt("fats", 0),
                    meals = LocalCacheJsonCodec.decodeMealEntries(json.optString("mealsJson"))
                )
            }
            SyncOpType.SAVE_MEAL_PRESETS -> {
                remote.saveMealPresets(
                    userId = op.userId,
                    presets = LocalCacheJsonCodec.decodeMealPresets(json.optString("presetsJson"))
                )
            }
            SyncOpType.SAVE_EQUIPMENT_PRESETS -> {
                remote.saveEquipmentPresets(
                    userId = op.userId,
                    equipment = LocalCacheJsonCodec.decodeEquipmentPresets(json.optString("equipmentJson"))
                )
            }
            SyncOpType.UPDATE_MACRO_TARGETS -> {
                remote.updateMacroTargets(
                    userId = op.userId,
                    targetCalories = json.optInt("targetCalories", 2500),
                    targetMin = json.optInt("targetMin", 2400),
                    targetMax = json.optInt("targetMax", 2600),
                    proteinG = json.optInt("proteinG", 180),
                    carbsG = json.optInt("carbsG", 240),
                    fatsG = json.optInt("fatsG", 75)
                )
            }
            SyncOpType.UPDATE_GOOGLE_SHEET_META -> {
                remote.updateGoogleSheetMetadata(
                    userId = op.userId,
                    sheetId = json.optString("sheetId"),
                    sheetUrl = json.optString("sheetUrl"),
                    lastSyncAt = json.optString("lastSyncAt")
                )
            }
            SyncOpType.UPDATE_AUTO_SYNC_SHEETS -> {
                remote.updateAutoSyncSheets(op.userId, json.optBoolean("enabled", true))
            }
            SyncOpType.UPDATE_USER_PREFERENCES -> {
                remote.updateUserPreferences(
                    userId = op.userId,
                    weightUnit = if (json.has("weightUnit")) WeightUnit.fromString(json.optString("weightUnit")) else null,
                    defaultRestSeconds = if (json.has("defaultRestSeconds")) json.optInt("defaultRestSeconds") else null,
                    restNotificationsEnabled = if (json.has("restNotificationsEnabled")) json.optBoolean("restNotificationsEnabled") else null,
                    onboardingCompleted = if (json.has("onboardingCompleted")) json.optBoolean("onboardingCompleted") else null,
                    firstDayOfWeek = if (json.has("firstDayOfWeek")) Weekday.fromIsoDay(json.optInt("firstDayOfWeek")) else null,
                    workoutRemindersEnabled = if (json.has("workoutRemindersEnabled")) json.optBoolean("workoutRemindersEnabled") else null,
                    workoutReminderHour = if (json.has("workoutReminderHour")) json.optInt("workoutReminderHour") else null,
                    workoutReminderMinute = if (json.has("workoutReminderMinute")) json.optInt("workoutReminderMinute") else null
                )
            }
            SyncOpType.UPDATE_BODY_PROFILE -> {
                remote.updateBodyProfile(
                    userId = op.userId,
                    bodyWeightLbs = if (json.has("bodyWeightLbs")) json.optDouble("bodyWeightLbs") else null,
                    heightCm = if (json.has("heightCm")) json.optDouble("heightCm") else null,
                    ageYears = if (json.has("ageYears")) json.optInt("ageYears") else null,
                    bodyGender = BodyGender.fromString(json.optString("bodyGender"))
                )
            }
            SyncOpType.COMPLETE_ONBOARDING -> {
                remote.completeOnboarding(
                    userId = op.userId,
                    goal = FitnessGoal.fromString(json.optString("goalId")),
                    split = TrainingSplit.fromString(json.optString("splitId")),
                    weightUnit = WeightUnit.fromString(json.optString("weightUnitId"))
                )
            }
            SyncOpType.DELETE_ALL_USER_DATA -> {
                remote.deleteAllUserData(op.userId)
            }
        }
    }

    private suspend fun markEntitySynced(op: PendingSyncOpEntity) {
        val opType = SyncOpType.valueOf(op.opType)
        when (opType) {
            SyncOpType.SAVE_WORKOUT,
            SyncOpType.UPDATE_WORKOUT,
            SyncOpType.UPDATE_WORKOUT_METADATA -> {
                dao.getWorkoutSync(op.userId, op.entityId)?.let {
                    dao.upsertWorkout(it.copy(pendingSync = false))
                }
                val logs = dao.getLogsForWorkoutSync(op.userId, op.entityId)
                if (logs.isNotEmpty()) {
                    dao.upsertLogs(logs.map { it.copy(pendingSync = false) })
                }
            }
            SyncOpType.SAVE_EXERCISE -> {
                dao.getExerciseSync(op.userId, op.entityId)?.let {
                    dao.upsertExercise(it.copy(pendingSync = false))
                }
            }
            SyncOpType.SAVE_ROUTINE -> {
                dao.getRoutinesSync(op.userId).firstOrNull { it.id == op.entityId }?.let {
                    dao.upsertRoutine(it.copy(pendingSync = false))
                }
            }
            SyncOpType.LOG_BODYWEIGHT -> {
                dao.getBodyweightLogsSync(op.userId).firstOrNull { it.dateString == op.entityId }?.let {
                    dao.upsertBodyweight(it.copy(pendingSync = false))
                }
            }
            SyncOpType.UPDATE_NUTRITION -> {
                dao.getNutritionHistorySync(op.userId).firstOrNull { it.dateString == op.entityId }?.let {
                    dao.upsertNutrition(it.copy(pendingSync = false))
                }
            }
            SyncOpType.COMPLETE_ONBOARDING -> {
                val routines = dao.getRoutinesSync(op.userId)
                if (routines.isNotEmpty()) {
                    dao.upsertRoutines(routines.map { it.copy(pendingSync = false) })
                }
            }
            else -> Unit
        }
    }
}
