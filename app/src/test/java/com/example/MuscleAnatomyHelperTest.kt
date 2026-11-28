package com.example

import com.example.data.analytics.AnatomyMuscle
import com.example.data.analytics.MuscleAnatomyHelper
import com.example.data.model.ExerciseRecord
import com.example.data.model.WorkoutExerciseLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MuscleAnatomyHelperTest {

    @Test
    fun `bench press resolves chest as primary and front delts and triceps as secondary`() {
        val mapping = MuscleAnatomyHelper.resolveExerciseMuscles(
            exerciseName = "Barbell Bench Press",
            category = "Chest"
        )
        assertEquals(setOf(AnatomyMuscle.CHEST), mapping.primary)
        assertEquals(
            setOf(AnatomyMuscle.FRONT_SHOULDERS, AnatomyMuscle.TRICEPS),
            mapping.secondary
        )
    }

    @Test
    fun `user added custom exercises resolve accurately from movement name or category fallback`() {
        val bulgarian = MuscleAnatomyHelper.resolveExerciseMuscles(
            exerciseName = "Bulgarian Split Squat",
            category = "Legs"
        )
        assertTrue(AnatomyMuscle.QUADS in bulgarian.primary)
        assertTrue(AnatomyMuscle.GLUTES in bulgarian.primary)
        assertTrue(AnatomyMuscle.HAMSTRINGS in bulgarian.secondary)

        val rdl = MuscleAnatomyHelper.resolveExerciseMuscles(
            exerciseName = "Dumbbell Romanian Deadlift",
            category = "Back"
        )
        assertEquals(setOf(AnatomyMuscle.HAMSTRINGS, AnatomyMuscle.GLUTES), rdl.primary)
        assertTrue(AnatomyMuscle.LOWER_BACK in rdl.secondary)

        val customMachine = MuscleAnatomyHelper.resolveExerciseMuscles(
            exerciseName = "Zeta Selectorized Hammer Isolator",
            category = "Back"
        )
        assertEquals(setOf(AnatomyMuscle.LATS, AnatomyMuscle.UPPER_BACK), customMachine.primary)
        assertTrue(AnatomyMuscle.BICEPS in customMachine.secondary)
    }

    @Test
    fun `explicit user customized muscles on ExerciseRecord override inferred muscles`() {
        val customRecord = ExerciseRecord(
            id = "custom_1",
            name = "My Sled Push",
            category = "Legs",
            primaryMuscles = listOf(AnatomyMuscle.QUADS.id, AnatomyMuscle.CALVES.id),
            secondaryMuscles = listOf(AnatomyMuscle.GLUTES.id, AnatomyMuscle.ABS.id)
        )

        val mapping = MuscleAnatomyHelper.resolveExerciseMuscles(
            exerciseName = customRecord.name,
            category = customRecord.category,
            catalogRecord = customRecord
        )
        assertEquals(setOf(AnatomyMuscle.QUADS, AnatomyMuscle.CALVES), mapping.primary)
        assertEquals(setOf(AnatomyMuscle.GLUTES, AnatomyMuscle.ABS), mapping.secondary)
    }

    @Test
    fun `workout aggregation promotes any primary muscle and keeps primary and secondary disjoint`() {
        // Bench Press hits Chest (primary) and Triceps (secondary).
        // Tricep Rope Pushdown hits Triceps (primary).
        // Therefore in the full workout, Triceps MUST be Primary (not duplicated in Secondary).
        val logs = listOf(
            WorkoutExerciseLog(
                id = "l1",
                exerciseId = "bench_press",
                exerciseName = "Barbell Bench Press",
                category = "Chest"
            ),
            WorkoutExerciseLog(
                id = "l2",
                exerciseId = "tricep_pushdown",
                exerciseName = "Tricep Rope Pushdown",
                category = "Arms"
            )
        )

        val profile = MuscleAnatomyHelper.computeWorkoutMuscleProfile(logs)
        assertTrue(AnatomyMuscle.CHEST in profile.primaryMuscles)
        assertTrue(AnatomyMuscle.TRICEPS in profile.primaryMuscles)
        assertFalse(AnatomyMuscle.TRICEPS in profile.secondaryMuscles)
        assertTrue(AnatomyMuscle.FRONT_SHOULDERS in profile.secondaryMuscles)
        assertTrue(profile.primaryMuscles.intersect(profile.secondaryMuscles).isEmpty())
    }

    @Test
    fun `empty log session infers muscles from fallback workout name`() {
        val pushProfile = MuscleAnatomyHelper.computeWorkoutMuscleProfile(
            logs = emptyList(),
            fallbackWorkoutName = "Push Day A"
        )
        assertFalse(pushProfile.isEmpty)
        assertTrue(AnatomyMuscle.CHEST in pushProfile.primaryMuscles)
        assertTrue(AnatomyMuscle.TRICEPS in pushProfile.secondaryMuscles)
    }
}
