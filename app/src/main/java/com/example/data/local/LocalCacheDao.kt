package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface LocalCacheDao {

    // --- Reactive UI Observers ---

    @Query("SELECT * FROM cached_user_profiles WHERE userId = :userId LIMIT 1")
    fun observeUserProfile(userId: String): Flow<CachedUserProfileEntity?>

    @Query("SELECT * FROM cached_workouts WHERE userId = :userId ORDER BY createdAtMs DESC")
    fun observeWorkouts(userId: String): Flow<List<CachedWorkoutSessionEntity>>

    @Query("SELECT * FROM cached_exercises WHERE userId = :userId ORDER BY isPrimary DESC, name ASC")
    fun observeExercises(userId: String): Flow<List<CachedExerciseRecordEntity>>

    @Query("SELECT * FROM cached_routines WHERE userId = :userId ORDER BY name ASC")
    fun observeRoutines(userId: String): Flow<List<CachedRoutineEntity>>

    @Query("SELECT * FROM cached_logs WHERE userId = :userId ORDER BY dateMs ASC")
    fun observeLogs(userId: String): Flow<List<CachedWorkoutLogEntity>>

    @Query("SELECT * FROM cached_nutrition WHERE userId = :userId AND dateString = :dateString LIMIT 1")
    fun observeNutrition(userId: String, dateString: String): Flow<CachedNutritionEntity?>

    @Query("SELECT * FROM cached_nutrition WHERE userId = :userId ORDER BY dateString DESC")
    fun observeNutritionHistory(userId: String): Flow<List<CachedNutritionEntity>>

    @Query("SELECT * FROM cached_bodyweight WHERE userId = :userId ORDER BY dateString DESC")
    fun observeBodyweightLogs(userId: String): Flow<List<CachedBodyweightEntity>>

    @Query("SELECT COUNT(*) FROM pending_sync_ops WHERE userId = :userId")
    fun observePendingSyncCount(userId: String): Flow<Int>

    // --- Synchronous / Transactional Helpers ---

    @Query("SELECT * FROM cached_user_profiles WHERE userId = :userId LIMIT 1")
    suspend fun getUserProfileSync(userId: String): CachedUserProfileEntity?

    @Query("SELECT * FROM cached_workouts WHERE userId = :userId AND id = :workoutId LIMIT 1")
    suspend fun getWorkoutSync(userId: String, workoutId: String): CachedWorkoutSessionEntity?

    @Query("SELECT * FROM cached_workouts WHERE userId = :userId")
    suspend fun getWorkoutsSync(userId: String): List<CachedWorkoutSessionEntity>

    @Query("SELECT * FROM cached_exercises WHERE userId = :userId AND id = :exerciseId LIMIT 1")
    suspend fun getExerciseSync(userId: String, exerciseId: String): CachedExerciseRecordEntity?

    @Query("SELECT * FROM cached_exercises WHERE userId = :userId")
    suspend fun getExercisesSync(userId: String): List<CachedExerciseRecordEntity>

    @Query("SELECT * FROM cached_logs WHERE userId = :userId AND workoutId = :workoutId")
    suspend fun getLogsForWorkoutSync(userId: String, workoutId: String): List<CachedWorkoutLogEntity>

    @Query("SELECT * FROM cached_logs WHERE userId = :userId AND exerciseId = :exerciseId ORDER BY dateMs ASC")
    suspend fun getLogsForExerciseSync(userId: String, exerciseId: String): List<CachedWorkoutLogEntity>

    @Query("SELECT * FROM cached_logs WHERE userId = :userId")
    suspend fun getAllLogsSync(userId: String): List<CachedWorkoutLogEntity>

    @Query("SELECT * FROM cached_routines WHERE userId = :userId")
    suspend fun getRoutinesSync(userId: String): List<CachedRoutineEntity>

    @Query("SELECT * FROM cached_nutrition WHERE userId = :userId")
    suspend fun getNutritionHistorySync(userId: String): List<CachedNutritionEntity>

    @Query("SELECT * FROM cached_bodyweight WHERE userId = :userId")
    suspend fun getBodyweightLogsSync(userId: String): List<CachedBodyweightEntity>

    // --- Direct Upserts & Deletes ---

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUserProfile(profile: CachedUserProfileEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorkout(workout: CachedWorkoutSessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorkouts(workouts: List<CachedWorkoutSessionEntity>)

    @Query("DELETE FROM cached_workouts WHERE userId = :userId AND id = :workoutId")
    suspend fun deleteWorkout(userId: String, workoutId: String)

    @Query("DELETE FROM cached_workouts WHERE userId = :userId AND id IN (:ids)")
    suspend fun deleteWorkoutsByIds(userId: String, ids: List<String>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLog(log: CachedWorkoutLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLogs(logs: List<CachedWorkoutLogEntity>)

    @Query("DELETE FROM cached_logs WHERE userId = :userId AND workoutId = :workoutId")
    suspend fun deleteLogsForWorkout(userId: String, workoutId: String)

    @Query("DELETE FROM cached_logs WHERE userId = :userId AND id IN (:ids)")
    suspend fun deleteLogsByIds(userId: String, ids: List<String>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExercise(exercise: CachedExerciseRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExercises(exercises: List<CachedExerciseRecordEntity>)

    @Query("DELETE FROM cached_exercises WHERE userId = :userId AND id = :exerciseId")
    suspend fun deleteExercise(userId: String, exerciseId: String)

    @Query("DELETE FROM cached_exercises WHERE userId = :userId AND id IN (:ids)")
    suspend fun deleteExercisesByIds(userId: String, ids: List<String>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRoutine(routine: CachedRoutineEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRoutines(routines: List<CachedRoutineEntity>)

    @Query("DELETE FROM cached_routines WHERE userId = :userId AND id = :routineId")
    suspend fun deleteRoutine(userId: String, routineId: String)

    @Query("DELETE FROM cached_routines WHERE userId = :userId AND id IN (:ids)")
    suspend fun deleteRoutinesByIds(userId: String, ids: List<String>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNutrition(nutrition: CachedNutritionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNutritionList(list: List<CachedNutritionEntity>)

    @Query("DELETE FROM cached_nutrition WHERE userId = :userId AND dateString IN (:dates)")
    suspend fun deleteNutritionByDates(userId: String, dates: List<String>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBodyweight(entry: CachedBodyweightEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBodyweightList(list: List<CachedBodyweightEntity>)

    @Query("DELETE FROM cached_bodyweight WHERE userId = :userId AND dateString = :dateString")
    suspend fun deleteBodyweight(userId: String, dateString: String)

    @Query("DELETE FROM cached_bodyweight WHERE userId = :userId AND dateString IN (:dates)")
    suspend fun deleteBodyweightByDates(userId: String, dates: List<String>)

    // --- Pending Sync Queue ---

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueueSyncOp(op: PendingSyncOpEntity): Long

    @Query("SELECT * FROM pending_sync_ops WHERE userId = :userId ORDER BY opId ASC")
    suspend fun getPendingOpsForUser(userId: String): List<PendingSyncOpEntity>

    @Query("SELECT COUNT(*) FROM pending_sync_ops WHERE userId = :userId")
    suspend fun getPendingOpCountSync(userId: String): Int

    @Query("DELETE FROM pending_sync_ops WHERE opId = :opId")
    suspend fun deleteSyncOp(opId: Long)

    @Query("UPDATE pending_sync_ops SET retryCount = :retryCount, lastError = :lastError WHERE opId = :opId")
    suspend fun updateSyncOpFailure(opId: Long, retryCount: Int, lastError: String?)

    @Query("DELETE FROM pending_sync_ops WHERE userId = :userId")
    suspend fun clearSyncOpsForUser(userId: String)

    // --- Full User Wipe ---

    @Query("DELETE FROM cached_user_profiles WHERE userId = :userId")
    suspend fun clearProfileForUser(userId: String)

    @Query("DELETE FROM cached_workouts WHERE userId = :userId")
    suspend fun clearWorkoutsForUser(userId: String)

    @Query("DELETE FROM cached_logs WHERE userId = :userId")
    suspend fun clearLogsForUser(userId: String)

    @Query("DELETE FROM cached_exercises WHERE userId = :userId")
    suspend fun clearExercisesForUser(userId: String)

    @Query("DELETE FROM cached_routines WHERE userId = :userId")
    suspend fun clearRoutinesForUser(userId: String)

    @Query("DELETE FROM cached_nutrition WHERE userId = :userId")
    suspend fun clearNutritionForUser(userId: String)

    @Query("DELETE FROM cached_bodyweight WHERE userId = :userId")
    suspend fun clearBodyweightForUser(userId: String)

    @Transaction
    suspend fun clearAllUserDataExceptQueue(userId: String) {
        clearProfileForUser(userId)
        clearWorkoutsForUser(userId)
        clearLogsForUser(userId)
        clearExercisesForUser(userId)
        clearRoutinesForUser(userId)
        clearNutritionForUser(userId)
        clearBodyweightForUser(userId)
    }

    // --- Offline-Safe Remote Reconciliation ---

    @Transaction
    suspend fun reconcileRemoteProfile(userId: String, remoteProfile: CachedUserProfileEntity) {
        val pendingOps = getPendingOpsForUser(userId)
        val hasDeleteAll = pendingOps.any { it.opType == SyncOpType.DELETE_ALL_USER_DATA.name }
        if (hasDeleteAll) return

        val profileMutatingOps = setOf(
            SyncOpType.COMPLETE_ONBOARDING.name,
            SyncOpType.UPDATE_USER_PREFERENCES.name,
            SyncOpType.UPDATE_BODY_PROFILE.name,
            SyncOpType.UPDATE_MACRO_TARGETS.name,
            SyncOpType.SAVE_MEAL_PRESETS.name,
            SyncOpType.SAVE_EQUIPMENT_PRESETS.name,
            SyncOpType.UPDATE_GOOGLE_SHEET_META.name,
            SyncOpType.UPDATE_AUTO_SYNC_SHEETS.name,
            SyncOpType.SAVE_WORKOUT.name,
            SyncOpType.UPDATE_WORKOUT.name,
            SyncOpType.UPDATE_WORKOUT_METADATA.name,
            SyncOpType.DELETE_WORKOUT.name
        )
        val hasPendingProfileMutation = pendingOps.any { it.opType in profileMutatingOps }
        val existing = getUserProfileSync(userId)
        if (hasPendingProfileMutation && existing != null) {
            upsertUserProfile(existing.copy(needsRemoteSeedCheck = false))
        } else {
            upsertUserProfile(remoteProfile.copy(needsRemoteSeedCheck = false))
        }
    }

    @Transaction
    suspend fun reconcileRemoteWorkouts(userId: String, remoteWorkouts: List<CachedWorkoutSessionEntity>) {
        val pendingOps = getPendingOpsForUser(userId)
        if (pendingOps.any { it.opType == SyncOpType.DELETE_ALL_USER_DATA.name }) return

        val pendingSaveIds = pendingOps
            .filter {
                it.opType == SyncOpType.SAVE_WORKOUT.name ||
                    it.opType == SyncOpType.UPDATE_WORKOUT.name ||
                    it.opType == SyncOpType.UPDATE_WORKOUT_METADATA.name
            }
            .map { it.entityId }
            .toSet()
        val pendingDeleteIds = pendingOps
            .filter { it.opType == SyncOpType.DELETE_WORKOUT.name }
            .map { it.entityId }
            .toSet()

        val filteredRemote = remoteWorkouts.filter {
            it.id !in pendingSaveIds && it.id !in pendingDeleteIds
        }.map { it.copy(pendingSync = false) }

        if (filteredRemote.isNotEmpty()) {
            upsertWorkouts(filteredRemote)
        }

        val remoteIds = remoteWorkouts.map { it.id }.toSet()
        val existing = getWorkoutsSync(userId)
        val staleSyncedIds = existing
            .filter { !it.pendingSync && it.id !in pendingSaveIds && it.id !in remoteIds }
            .map { it.id }
        if (staleSyncedIds.isNotEmpty()) {
            deleteWorkoutsByIds(userId, staleSyncedIds)
        }
    }

    @Transaction
    suspend fun reconcileRemoteLogs(userId: String, remoteLogs: List<CachedWorkoutLogEntity>) {
        val pendingOps = getPendingOpsForUser(userId)
        if (pendingOps.any { it.opType == SyncOpType.DELETE_ALL_USER_DATA.name }) return

        val pendingWorkoutIds = pendingOps
            .filter {
                it.opType == SyncOpType.SAVE_WORKOUT.name ||
                    it.opType == SyncOpType.UPDATE_WORKOUT.name ||
                    it.opType == SyncOpType.UPDATE_WORKOUT_METADATA.name ||
                    it.opType == SyncOpType.DELETE_WORKOUT.name
            }
            .map { it.entityId }
            .toSet()

        val filteredRemote = remoteLogs
            .filter { it.workoutId !in pendingWorkoutIds }
            .map { it.copy(pendingSync = false) }

        if (filteredRemote.isNotEmpty()) {
            upsertLogs(filteredRemote)
        }

        val remoteIds = remoteLogs.map { it.id }.toSet()
        val existing = getAllLogsSync(userId)
        val staleSyncedIds = existing
            .filter { !it.pendingSync && it.workoutId !in pendingWorkoutIds && it.id !in remoteIds }
            .map { it.id }
        if (staleSyncedIds.isNotEmpty()) {
            deleteLogsByIds(userId, staleSyncedIds)
        }
    }

    @Transaction
    suspend fun reconcileRemoteExercises(userId: String, remoteExercises: List<CachedExerciseRecordEntity>) {
        val pendingOps = getPendingOpsForUser(userId)
        if (pendingOps.any { it.opType == SyncOpType.DELETE_ALL_USER_DATA.name }) return

        val pendingSaveIds = pendingOps
            .filter { it.opType == SyncOpType.SAVE_EXERCISE.name }
            .map { it.entityId }
            .toSet()
        val pendingDeleteIds = pendingOps
            .filter { it.opType == SyncOpType.DELETE_EXERCISE.name }
            .map { it.entityId }
            .toSet()
        val hasPendingWorkoutOps = pendingOps.any {
            it.opType == SyncOpType.SAVE_WORKOUT.name ||
                it.opType == SyncOpType.UPDATE_WORKOUT.name ||
                it.opType == SyncOpType.DELETE_WORKOUT.name
        }

        val localExercises = getExercisesSync(userId)
        val localPendingIds = localExercises.filter { it.pendingSync }.map { it.id }.toSet()

        val filteredRemote = remoteExercises.filter {
            it.id !in pendingSaveIds &&
                it.id !in pendingDeleteIds &&
                !(hasPendingWorkoutOps && it.id in localPendingIds)
        }.map { it.copy(pendingSync = false) }

        if (filteredRemote.isNotEmpty()) {
            upsertExercises(filteredRemote)
        }

        val remoteIds = remoteExercises.map { it.id }.toSet()
        val staleSyncedIds = localExercises
            .filter { !it.pendingSync && it.id !in pendingSaveIds && it.id !in remoteIds }
            .map { it.id }
        if (staleSyncedIds.isNotEmpty()) {
            deleteExercisesByIds(userId, staleSyncedIds)
        }
    }

    @Transaction
    suspend fun reconcileRemoteRoutines(userId: String, remoteRoutines: List<CachedRoutineEntity>) {
        val pendingOps = getPendingOpsForUser(userId)
        if (pendingOps.any { it.opType == SyncOpType.DELETE_ALL_USER_DATA.name }) return
        if (pendingOps.any { it.opType == SyncOpType.COMPLETE_ONBOARDING.name }) return

        val pendingSaveIds = pendingOps
            .filter { it.opType == SyncOpType.SAVE_ROUTINE.name }
            .map { it.entityId }
            .toSet()
        val pendingDeleteIds = pendingOps
            .filter { it.opType == SyncOpType.DELETE_ROUTINE.name }
            .map { it.entityId }
            .toSet()

        val filteredRemote = remoteRoutines
            .filter { it.id !in pendingSaveIds && it.id !in pendingDeleteIds }
            .map { it.copy(pendingSync = false) }

        if (filteredRemote.isNotEmpty()) {
            upsertRoutines(filteredRemote)
        }

        val remoteIds = remoteRoutines.map { it.id }.toSet()
        val existing = getRoutinesSync(userId)
        val staleSyncedIds = existing
            .filter { !it.pendingSync && it.id !in pendingSaveIds && it.id !in remoteIds }
            .map { it.id }
        if (staleSyncedIds.isNotEmpty()) {
            deleteRoutinesByIds(userId, staleSyncedIds)
        }
    }

    @Transaction
    suspend fun reconcileRemoteNutritionDay(userId: String, dateString: String, remote: CachedNutritionEntity?) {
        val pendingOps = getPendingOpsForUser(userId)
        if (pendingOps.any { it.opType == SyncOpType.DELETE_ALL_USER_DATA.name }) return

        val hasPendingDayOp = pendingOps.any {
            it.opType == SyncOpType.UPDATE_NUTRITION.name && it.entityId == dateString
        }
        if (hasPendingDayOp) return

        if (remote != null) {
            upsertNutrition(remote.copy(pendingSync = false))
        } else {
            deleteNutritionByDates(userId, listOf(dateString))
        }
    }

    @Transaction
    suspend fun reconcileRemoteNutritionHistory(userId: String, remoteList: List<CachedNutritionEntity>) {
        val pendingOps = getPendingOpsForUser(userId)
        if (pendingOps.any { it.opType == SyncOpType.DELETE_ALL_USER_DATA.name }) return

        val pendingDates = pendingOps
            .filter { it.opType == SyncOpType.UPDATE_NUTRITION.name }
            .map { it.entityId }
            .toSet()

        val filteredRemote = remoteList
            .filter { it.dateString !in pendingDates }
            .map { it.copy(pendingSync = false) }

        if (filteredRemote.isNotEmpty()) {
            upsertNutritionList(filteredRemote)
        }

        val remoteDates = remoteList.map { it.dateString }.toSet()
        val existing = getNutritionHistorySync(userId)
        val staleDates = existing
            .filter { !it.pendingSync && it.dateString !in pendingDates && it.dateString !in remoteDates }
            .map { it.dateString }
        if (staleDates.isNotEmpty()) {
            deleteNutritionByDates(userId, staleDates)
        }
    }

    @Transaction
    suspend fun reconcileRemoteBodyweight(userId: String, remoteList: List<CachedBodyweightEntity>) {
        val pendingOps = getPendingOpsForUser(userId)
        if (pendingOps.any { it.opType == SyncOpType.DELETE_ALL_USER_DATA.name }) return

        val pendingSaveDates = pendingOps
            .filter { it.opType == SyncOpType.LOG_BODYWEIGHT.name }
            .map { it.entityId }
            .toSet()
        val pendingDeleteDates = pendingOps
            .filter { it.opType == SyncOpType.DELETE_BODYWEIGHT.name }
            .map { it.entityId }
            .toSet()

        val filteredRemote = remoteList
            .filter { it.dateString !in pendingSaveDates && it.dateString !in pendingDeleteDates }
            .map { it.copy(pendingSync = false) }

        if (filteredRemote.isNotEmpty()) {
            upsertBodyweightList(filteredRemote)
        }

        val remoteDates = remoteList.map { it.dateString }.toSet()
        val existing = getBodyweightLogsSync(userId)
        val staleDates = existing
            .filter { !it.pendingSync && it.dateString !in pendingSaveDates && it.dateString !in remoteDates }
            .map { it.dateString }
        if (staleDates.isNotEmpty()) {
            deleteBodyweightByDates(userId, staleDates)
        }
    }
}
