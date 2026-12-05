package com.example

import com.example.data.analytics.WorkoutAnalyticsHelper
import com.example.data.model.WorkoutSession
import com.example.data.schedule.Weekday
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class WeeklyStreakDetailsTest {

    @Test
    fun `weekly streak details computes current, longest, at-risk status, and 8-week timeline`() {
        val nowCal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 2, 12, 0, 0) // Wednesday
            set(Calendar.MILLISECOND, 0)
        }
        val now = nowCal.time

        fun weeksAgoSession(weeksAgo: Int, dayOffset: Int = 0, id: String, vol: Double = 5000.0): WorkoutSession {
            val cal = (nowCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, -(weeksAgo * 7) + dayOffset)
            }
            return WorkoutSession(
                id = id,
                name = "Session $id",
                totalVolumeLbs = vol,
                createdAt = Timestamp(cal.time)
            )
        }

        // Historical 3-week streak (weeks 10, 9, 8 ago), gap at week 7, then active 2-week streak (weeks 2, 1 ago), none yet this week
        val sessions = listOf(
            weeksAgoSession(weeksAgo = 10, id = "h1"),
            weeksAgoSession(weeksAgo = 9, id = "h2"),
            weeksAgoSession(weeksAgo = 8, id = "h3"),
            weeksAgoSession(weeksAgo = 2, id = "c1"),
            weeksAgoSession(weeksAgo = 1, dayOffset = 0, id = "c2a"),
            weeksAgoSession(weeksAgo = 1, dayOffset = 1, id = "c2b")
        )

        val atRiskDetails = WorkoutAnalyticsHelper.computeWeeklyStreakDetails(
            workouts = sessions,
            now = now,
            firstDayOfWeek = Weekday.MONDAY
        )
        assertEquals(2, atRiskDetails.currentStreakWeeks)
        assertEquals(3, atRiskDetails.longestStreakWeeks)
        assertEquals(0, atRiskDetails.thisWeekWorkoutsCount)
        assertFalse(atRiskDetails.isCurrentWeekCompleted)
        assertTrue(atRiskDetails.isStreakAtRisk)
        assertEquals(5, atRiskDetails.daysRemainingInWeek)
        assertEquals(5, atRiskDetails.totalActiveWeeks)
        assertEquals(6, atRiskDetails.totalWorkoutsCount)
        assertEquals(8, atRiskDetails.recentWeeks.size)
        assertTrue(atRiskDetails.recentWeeks.last().isCurrentWeek)
        assertEquals(0, atRiskDetails.recentWeeks.last().workoutCount)
        assertEquals(2, atRiskDetails.recentWeeks[6].workoutCount)
        assertTrue(atRiskDetails.recentWeeks[6].isActiveInStreak)

        // Logging a workout today locks in this week and extends streak to 3
        val lockedInDetails = WorkoutAnalyticsHelper.computeWeeklyStreakDetails(
            workouts = sessions + weeksAgoSession(weeksAgo = 0, id = "today"),
            now = now,
            firstDayOfWeek = Weekday.MONDAY
        )
        assertEquals(3, lockedInDetails.currentStreakWeeks)
        assertEquals(3, lockedInDetails.longestStreakWeeks)
        assertEquals(1, lockedInDetails.thisWeekWorkoutsCount)
        assertTrue(lockedInDetails.isCurrentWeekCompleted)
        assertFalse(lockedInDetails.isStreakAtRisk)
        assertTrue(lockedInDetails.recentWeeks.last().isActiveInStreak)
    }

    @Test
    fun `active workout PR detection stays off until a PR set is marked complete`() {
        val benchBest = com.example.data.analytics.ExerciseHistoricalBest(
            exerciseId = "bench",
            maxWeightLbs = 185.0,
            best1RM = 215.8,
            bestDurationSeconds = 0,
            bestReps = 5
        )
        val plankBest = com.example.data.analytics.ExerciseHistoricalBest(
            exerciseId = "plank",
            maxWeightLbs = 0.0,
            best1RM = 0.0,
            bestDurationSeconds = 60,
            bestReps = 1
        )

        // Heavier weight entered, but set NOT completed yet -> must NOT trigger NEW PR
        val uncompletedPrSet = listOf(
            com.example.data.model.ExerciseSet(1, 185.0, 5, completed = true),
            com.example.data.model.ExerciseSet(2, 195.0, 5, completed = false)
        )
        assertFalse(
            WorkoutAnalyticsHelper.isNewPersonalRecord(
                sets = uncompletedPrSet,
                trackingType = com.example.data.model.ExerciseTrackingType.WEIGHTED,
                historicalBest = benchBest,
                requireCompletedSets = true
            )
        )

        // Once that set is marked complete -> triggers NEW PR
        val completedPrSet = listOf(
            com.example.data.model.ExerciseSet(1, 185.0, 5, completed = true),
            com.example.data.model.ExerciseSet(2, 195.0, 5, completed = true)
        )
        assertTrue(
            WorkoutAnalyticsHelper.isNewPersonalRecord(
                sets = completedPrSet,
                trackingType = com.example.data.model.ExerciseTrackingType.WEIGHTED,
                historicalBest = benchBest,
                requireCompletedSets = true
            )
        )

        // Timed hold longer duration entered, not completed yet -> false; once completed -> true
        assertFalse(
            WorkoutAnalyticsHelper.isNewPersonalRecord(
                sets = listOf(com.example.data.model.ExerciseSet(1, 0.0, 1, completed = false, durationSeconds = 90)),
                trackingType = com.example.data.model.ExerciseTrackingType.TIMED_HOLD,
                historicalBest = plankBest,
                requireCompletedSets = true
            )
        )
        assertTrue(
            WorkoutAnalyticsHelper.isNewPersonalRecord(
                sets = listOf(com.example.data.model.ExerciseSet(1, 0.0, 1, completed = true, durationSeconds = 90)),
                trackingType = com.example.data.model.ExerciseTrackingType.TIMED_HOLD,
                historicalBest = plankBest,
                requireCompletedSets = true
            )
        )
    }

    @Test
    fun `share captions use live computed weekly streak instead of stale profile default`() {
        val nowCal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 3, 9, 4, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val now = nowCal.time
        val sessions = (0..4).map { weeksAgo ->
            val cal = (nowCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, -(weeksAgo * 7))
            }
            WorkoutSession(
                id = "wk_$weeksAgo",
                name = if (weeksAgo == 0) "Day C" else "Session $weeksAgo",
                totalVolumeLbs = 10450.0,
                durationMinutes = 39,
                completedSetsCount = 20,
                exerciseCount = 7,
                dateString = "2026-12-03",
                createdAt = Timestamp(cal.time)
            )
        }
        val staleProfile = com.example.data.model.UserProfile(
            displayName = "Strength Athlete",
            currentWeeklyStreak = 1,
            totalWorkoutsLogged = 1
        )

        val liveProfile = WorkoutAnalyticsHelper.resolveProfileWithLiveStats(
            profile = staleProfile,
            workouts = sessions,
            now = now
        )
        assertEquals(5, liveProfile.currentWeeklyStreak)
        assertEquals(5, liveProfile.totalWorkoutsLogged)

        val workoutCaption = com.example.data.share.WorkoutShareCardGenerator.buildShareCaption(
            workout = sessions.first(),
            logs = emptyList(),
            profile = liveProfile
        )
        assertTrue(workoutCaption.contains("5-Week Consistency Streak"))
        assertFalse(workoutCaption.contains("1-Week Consistency Streak"))

        val metrics = WorkoutAnalyticsHelper.computeDashboardMetrics(
            allWorkouts = sessions,
            timeframe = com.example.data.analytics.DashboardTimeframe.ALL_TIME,
            profile = liveProfile,
            completedExercises = emptyList(),
            routines = emptyList(),
            now = now
        )
        val summaryCaption = com.example.data.share.WorkoutShareCardGenerator.buildSummaryShareCaption(
            timeframe = com.example.data.analytics.DashboardTimeframe.ALL_TIME,
            metrics = metrics,
            performedPrs = emptyList(),
            profile = liveProfile
        )
        assertTrue(summaryCaption.contains("5-Week Consistency Streak"))

        val prsCaption = com.example.data.share.WorkoutShareCardGenerator.buildPrsShareCaption(
            performedPrs = emptyList(),
            workoutsCount = sessions.size,
            profile = liveProfile
        )
        assertTrue(prsCaption.contains("5-Week Streak"))
    }

    @Test
    fun `new account defaults have zero workout history volume streak and PRs`() {
        val defaultProfile = com.example.data.model.UserProfile()
        assertEquals(0, defaultProfile.totalWorkoutsLogged)
        assertEquals(0.0, defaultProfile.totalLifetimeVolumeLbs, 0.001)
        assertEquals(0, defaultProfile.currentWeeklyStreak)

        val defaultExercise = com.example.data.model.ExerciseRecord(
            id = "bench_press",
            name = "Barbell Bench Press"
        )
        assertEquals(0, defaultExercise.historyCount)
        assertEquals(0.0, defaultExercise.personalRecord1RMLbs, 0.001)
        assertEquals(0.0, defaultExercise.percentIncrease, 0.001)
        assertEquals(defaultExercise.startingWeightLbs, defaultExercise.currentMaxWeightLbs, 0.001)

        val emptyMetrics = WorkoutAnalyticsHelper.computeDashboardMetrics(
            allWorkouts = emptyList(),
            timeframe = com.example.data.analytics.DashboardTimeframe.ALL_TIME,
            profile = defaultProfile,
            completedExercises = emptyList(),
            routines = emptyList()
        )
        assertEquals(0, emptyMetrics.sessionCount)
        assertEquals(0.0, emptyMetrics.totalVolumeLbs, 0.001)
        assertEquals(0, emptyMetrics.completedSets)
        assertEquals(0, emptyMetrics.avgDurationMinutes)
        assertTrue(emptyMetrics.sparklinePoints.isEmpty())

        val streakDetails = WorkoutAnalyticsHelper.computeWeeklyStreakDetails(
            workouts = emptyList(),
            firstDayOfWeek = Weekday.MONDAY
        )
        assertEquals(0, streakDetails.currentStreakWeeks)
        assertEquals(0, streakDetails.longestStreakWeeks)
        assertEquals(0, streakDetails.totalWorkoutsCount)
        assertEquals(0, streakDetails.totalActiveWeeks)

        val liveProfile = WorkoutAnalyticsHelper.resolveProfileWithLiveStats(
            profile = defaultProfile,
            workouts = emptyList()
        )
        assertEquals(0, liveProfile.currentWeeklyStreak)
        assertEquals(0, liveProfile.totalWorkoutsLogged)
        assertEquals(0.0, liveProfile.totalLifetimeVolumeLbs, 0.001)
    }
}
