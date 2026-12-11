package com.example

import com.example.data.analytics.WeightUnit
import com.example.data.analytics.WorkoutCompletionSummaryHelper
import com.example.data.model.BodyGender
import com.example.data.model.UserProfile
import com.example.data.model.WorkoutExerciseLog
import com.example.ui.components.BodyProfileFormatHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class BodyProfileCalorieTest {

    @Test
    fun `estimateCaloriesBurned reflects gender, height, weight, and age via Mifflin-St Jeor`() {
        val maleKcal = WorkoutCompletionSummaryHelper.estimateCaloriesBurned(
            durationMinutes = 45,
            completedSets = 20,
            totalVolumeLbs = 12000.0,
            bodyweightLbs = 185.0,
            heightCm = 182.0,
            ageYears = 28,
            bodyGender = BodyGender.MALE
        )
        val femaleKcal = WorkoutCompletionSummaryHelper.estimateCaloriesBurned(
            durationMinutes = 45,
            completedSets = 20,
            totalVolumeLbs = 12000.0,
            bodyweightLbs = 185.0,
            heightCm = 182.0,
            ageYears = 28,
            bodyGender = BodyGender.FEMALE
        )
        val olderMaleKcal = WorkoutCompletionSummaryHelper.estimateCaloriesBurned(
            durationMinutes = 45,
            completedSets = 20,
            totalVolumeLbs = 12000.0,
            bodyweightLbs = 185.0,
            heightCm = 182.0,
            ageYears = 58,
            bodyGender = BodyGender.MALE
        )

        assertTrue("Male BMR calorie estimate should exceed Female at identical height/weight/age", maleKcal > femaleKcal)
        assertTrue("Younger lifter calorie estimate should exceed older lifter at identical height/weight/gender", maleKcal > olderMaleKcal)
    }

    @Test
    fun `summary tracks missing body profile fields and recalculates when populated`() {
        val log = WorkoutExerciseLog(
            id = "l1",
            workoutId = "w1",
            exerciseId = "bench",
            exerciseName = "Barbell Bench Press",
            category = "Chest",
            maxWeightLbs = 185.0,
            totalVolumeLbs = 6000.0,
            totalReps = 30,
            sets = List(4) { mapOf("weightLbs" to 150.0, "reps" to 8, "completed" to true) }
        )

        val initialSummary = WorkoutCompletionSummaryHelper.buildSummary(
            workoutId = "w1",
            workoutName = "Push Day",
            durationMinutes = 45,
            notes = "",
            restSeconds = 90,
            workoutDate = Date(),
            currentLogs = listOf(log),
            priorLogs = emptyList(),
            priorWorkouts = emptyList(),
            exercisesCatalog = emptyList(),
            latestBodyweightLbs = null,
            heightCm = null,
            ageYears = null,
            bodyGender = null
        )

        assertFalse(initialSummary.hasCompleteBodyProfile)
        assertEquals(listOf("Weight", "Height", "Age", "Gender"), initialSummary.missingBodyProfileFields)

        val recalculated = WorkoutCompletionSummaryHelper.recalculateCalories(
            summary = initialSummary,
            bodyweightLbs = 210.0,
            heightCm = 185.0,
            ageYears = 27,
            bodyGender = BodyGender.MALE
        )

        assertTrue(recalculated.hasCompleteBodyProfile)
        assertTrue(recalculated.missingBodyProfileFields.isEmpty())
        assertTrue("Heavier taller male should burn more than fallback estimate", recalculated.estimatedCaloriesBurned > initialSummary.estimatedCaloriesBurned)
        assertEquals(210.0, recalculated.bodyweightUsedLbs ?: 0.0, 0.01)
        assertEquals(185.0, recalculated.heightCmUsed ?: 0.0, 0.01)
        assertEquals(27, recalculated.ageYearsUsed)
        assertEquals(BodyGender.MALE, recalculated.bodyGenderUsed)
    }

    @Test
    fun `UserProfile missingCalorieProfileFields uses logged bodyweight fallback when profile weight unset`() {
        val emptyProfile = UserProfile()
        assertEquals(listOf("Weight", "Height", "Age", "Gender"), emptyProfile.missingCalorieProfileFields(null))
        assertEquals(listOf("Height", "Age", "Gender"), emptyProfile.missingCalorieProfileFields(175.0))

        val completeProfile = UserProfile(
            bodyWeightLbs = 175.0,
            heightCm = 178.0,
            ageYears = 31,
            bodyGender = BodyGender.FEMALE.id
        )
        assertTrue(completeProfile.missingCalorieProfileFields(null).isEmpty())
        assertEquals(BodyGender.FEMALE, completeProfile.resolvedBodyGender())
    }

    @Test
    fun `BodyProfileFormatHelper converts feet and inches to cm and back cleanly`() {
        val cm = BodyProfileFormatHelper.feetAndInchesToCm(5, 10)
        assertEquals(177.8, cm, 0.05)
        assertEquals(5 to 10, BodyProfileFormatHelper.cmToFeetAndInches(cm))
        assertEquals("5'10\"", BodyProfileFormatHelper.formatHeightSummary(cm, WeightUnit.LBS))
        assertEquals("178 cm", BodyProfileFormatHelper.formatHeightSummary(cm, WeightUnit.KG))
    }
}
