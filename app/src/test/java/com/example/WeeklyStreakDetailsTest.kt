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
}
