package com.example.data.analytics

import com.example.data.model.ExerciseRecord
import com.example.data.model.WorkoutExerciseLog

enum class AnatomyMuscle(
    val id: String,
    val label: String,
    val showFront: Boolean,
    val showBack: Boolean
) {
    CHEST("CHEST", "Chest", showFront = true, showBack = false),
    FRONT_SHOULDERS("FRONT_SHOULDERS", "Front Delts", showFront = true, showBack = false),
    SIDE_SHOULDERS("SIDE_SHOULDERS", "Side Delts", showFront = true, showBack = true),
    REAR_SHOULDERS("REAR_SHOULDERS", "Rear Delts", showFront = false, showBack = true),
    BICEPS("BICEPS", "Biceps", showFront = true, showBack = false),
    TRICEPS("TRICEPS", "Triceps", showFront = false, showBack = true),
    FOREARMS("FOREARMS", "Forearms", showFront = true, showBack = true),
    ABS("ABS", "Abs", showFront = true, showBack = false),
    OBLIQUES("OBLIQUES", "Obliques", showFront = true, showBack = false),
    TRAPS("TRAPS", "Traps", showFront = true, showBack = true),
    LATS("LATS", "Lats", showFront = false, showBack = true),
    UPPER_BACK("UPPER_BACK", "Upper Back", showFront = false, showBack = true),
    LOWER_BACK("LOWER_BACK", "Lower Back", showFront = false, showBack = true),
    GLUTES("GLUTES", "Glutes", showFront = false, showBack = true),
    QUADS("QUADS", "Quads", showFront = true, showBack = false),
    HAMSTRINGS("HAMSTRINGS", "Hamstrings", showFront = false, showBack = true),
    CALVES("CALVES", "Calves", showFront = true, showBack = true);

    companion object {
        fun fromId(id: String?): AnatomyMuscle? {
            if (id.isNullOrBlank()) return null
            return entries.firstOrNull { it.id.equals(id.trim(), ignoreCase = true) }
        }
    }
}

data class ExerciseMuscleMapping(
    val primary: Set<AnatomyMuscle>,
    val secondary: Set<AnatomyMuscle>
)

data class WorkoutMuscleProfile(
    val primaryMuscles: Set<AnatomyMuscle>,
    val secondaryMuscles: Set<AnatomyMuscle>,
    val primaryExerciseCounts: Map<AnatomyMuscle, Int> = emptyMap(),
    val secondaryExerciseCounts: Map<AnatomyMuscle, Int> = emptyMap()
) {
    val isEmpty: Boolean
        get() = primaryMuscles.isEmpty() && secondaryMuscles.isEmpty()
}

object MuscleAnatomyHelper {

    fun resolveExerciseMuscles(
        exerciseName: String,
        category: String,
        catalogRecord: ExerciseRecord? = null
    ): ExerciseMuscleMapping {
        val explicitPrimary = catalogRecord?.primaryMuscles
            ?.mapNotNull { AnatomyMuscle.fromId(it) }
            ?.toSet()
            .orEmpty()
        val explicitSecondary = catalogRecord?.secondaryMuscles
            ?.mapNotNull { AnatomyMuscle.fromId(it) }
            ?.toSet()
            .orEmpty()

        if (explicitPrimary.isNotEmpty()) {
            val inferred = inferFromNameAndCategory(exerciseName, category)
            val secondary = (explicitSecondary.ifEmpty { inferred.secondary }) - explicitPrimary
            return ExerciseMuscleMapping(primary = explicitPrimary, secondary = secondary)
        }

        val inferred = inferFromNameAndCategory(exerciseName, category)
        if (explicitSecondary.isNotEmpty()) {
            return ExerciseMuscleMapping(
                primary = inferred.primary,
                secondary = explicitSecondary - inferred.primary
            )
        }
        return inferred
    }

    fun computeWorkoutMuscleProfile(
        logs: List<WorkoutExerciseLog>,
        catalog: List<ExerciseRecord> = emptyList(),
        fallbackWorkoutName: String = ""
    ): WorkoutMuscleProfile {
        if (logs.isEmpty()) {
            val fallback = inferFromWorkoutName(fallbackWorkoutName)
            return WorkoutMuscleProfile(
                primaryMuscles = fallback.primary,
                secondaryMuscles = fallback.secondary - fallback.primary
            )
        }

        val primaryCounts = linkedMapOf<AnatomyMuscle, Int>()
        val secondaryCounts = linkedMapOf<AnatomyMuscle, Int>()

        for (log in logs) {
            val catalogMatch = catalog.firstOrNull {
                (log.exerciseId.isNotBlank() && it.id == log.exerciseId) ||
                    (log.exerciseName.isNotBlank() && it.name.equals(log.exerciseName, ignoreCase = true))
            }
            val resolvedCategory = log.category.ifBlank { catalogMatch?.category ?: "General" }
            val resolvedName = log.exerciseName.ifBlank { catalogMatch?.name ?: "" }
            val mapping = resolveExerciseMuscles(
                exerciseName = resolvedName,
                category = resolvedCategory,
                catalogRecord = catalogMatch
            )
            mapping.primary.forEach { muscle ->
                primaryCounts[muscle] = (primaryCounts[muscle] ?: 0) + 1
            }
            mapping.secondary.forEach { muscle ->
                secondaryCounts[muscle] = (secondaryCounts[muscle] ?: 0) + 1
            }
        }

        val primarySet = primaryCounts.keys.toSet()
        val secondarySet = secondaryCounts.keys.toSet() - primarySet

        return WorkoutMuscleProfile(
            primaryMuscles = primarySet,
            secondaryMuscles = secondarySet,
            primaryExerciseCounts = primaryCounts,
            secondaryExerciseCounts = secondaryCounts.filterKeys { it in secondarySet }
        )
    }

    fun inferFromNameAndCategory(
        exerciseName: String,
        category: String
    ): ExerciseMuscleMapping {
        val name = exerciseName.lowercase()
        val cat = category.lowercase()

        // 1. Compound & Isolation Name Patterns (works for built-in and custom user exercises)
        when {
            // Chest movements
            "incline" in name && ("bench" in name || "press" in name || "chest" in name || "fly" in name || "dumbbell" in name) -> {
                return ExerciseMuscleMapping(
                    primary = setOf(AnatomyMuscle.CHEST, AnatomyMuscle.FRONT_SHOULDERS),
                    secondary = setOf(AnatomyMuscle.TRICEPS)
                )
            }
            ("fly" in name || "flye" in name || "pec deck" in name || "crossover" in name || "cable cross" in name) && "reverse" !in name && "rear" !in name -> {
                return ExerciseMuscleMapping(
                    primary = setOf(AnatomyMuscle.CHEST),
                    secondary = setOf(AnatomyMuscle.FRONT_SHOULDERS)
                )
            }
            "dip" in name -> {
                return if ("tricep" in name || "arms" in cat) {
                    ExerciseMuscleMapping(
                        primary = setOf(AnatomyMuscle.TRICEPS),
                        secondary = setOf(AnatomyMuscle.CHEST, AnatomyMuscle.FRONT_SHOULDERS)
                    )
                } else {
                    ExerciseMuscleMapping(
                        primary = setOf(AnatomyMuscle.CHEST, AnatomyMuscle.TRICEPS),
                        secondary = setOf(AnatomyMuscle.FRONT_SHOULDERS)
                    )
                }
            }
            "bench" in name || "chest press" in name || "push-up" in name || "pushup" in name || "push up" in name || "floor press" in name -> {
                return ExerciseMuscleMapping(
                    primary = setOf(AnatomyMuscle.CHEST),
                    secondary = setOf(AnatomyMuscle.FRONT_SHOULDERS, AnatomyMuscle.TRICEPS)
                )
            }

            // Shoulder movements
            "face pull" in name || "rear delt" in name || "reverse fly" in name || "reverse pec" in name -> {
                return ExerciseMuscleMapping(
                    primary = setOf(AnatomyMuscle.REAR_SHOULDERS, AnatomyMuscle.UPPER_BACK),
                    secondary = setOf(AnatomyMuscle.TRAPS, AnatomyMuscle.FOREARMS)
                )
            }
            "lateral raise" in name || "side raise" in name || "lu raise" in name || "upright row" in name -> {
                return ExerciseMuscleMapping(
                    primary = setOf(AnatomyMuscle.SIDE_SHOULDERS),
                    secondary = setOf(AnatomyMuscle.TRAPS, AnatomyMuscle.FRONT_SHOULDERS)
                )
            }
            "front raise" in name -> {
                return ExerciseMuscleMapping(
                    primary = setOf(AnatomyMuscle.FRONT_SHOULDERS),
                    secondary = setOf(AnatomyMuscle.SIDE_SHOULDERS, AnatomyMuscle.CHEST)
                )
            }
            "overhead" in name || "ohp" in name || "military press" in name || "shoulder press" in name || "arnold" in name || "push press" in name -> {
                return ExerciseMuscleMapping(
                    primary = setOf(AnatomyMuscle.FRONT_SHOULDERS, AnatomyMuscle.SIDE_SHOULDERS),
                    secondary = setOf(AnatomyMuscle.TRICEPS, AnatomyMuscle.TRAPS, AnatomyMuscle.ABS)
                )
            }
            "shrug" in name -> {
                return ExerciseMuscleMapping(
                    primary = setOf(AnatomyMuscle.TRAPS),
                    secondary = setOf(AnatomyMuscle.FOREARMS, AnatomyMuscle.UPPER_BACK)
                )
            }

            // Hinge / Deadlift / Posterior Chain
            "romanian" in name || "rdl" in name || "stiff leg" in name || "straight leg" in name || "good morning" in name -> {
                return ExerciseMuscleMapping(
                    primary = setOf(AnatomyMuscle.HAMSTRINGS, AnatomyMuscle.GLUTES),
                    secondary = setOf(AnatomyMuscle.LOWER_BACK, AnatomyMuscle.FOREARMS)
                )
            }
            "sumo" in name && "deadlift" in name -> {
                return ExerciseMuscleMapping(
                    primary = setOf(AnatomyMuscle.GLUTES, AnatomyMuscle.QUADS, AnatomyMuscle.HAMSTRINGS),
                    secondary = setOf(AnatomyMuscle.LOWER_BACK, AnatomyMuscle.TRAPS, AnatomyMuscle.FOREARMS)
                )
            }
            "deadlift" in name || "rack pull" in name -> {
                return ExerciseMuscleMapping(
                    primary = setOf(AnatomyMuscle.LOWER_BACK, AnatomyMuscle.GLUTES, AnatomyMuscle.HAMSTRINGS),
                    secondary = setOf(AnatomyMuscle.UPPER_BACK, AnatomyMuscle.TRAPS, AnatomyMuscle.FOREARMS, AnatomyMuscle.QUADS)
                )
            }
            "hip thrust" in name || "glute bridge" in name || "glute" in name -> {
                return ExerciseMuscleMapping(
                    primary = setOf(AnatomyMuscle.GLUTES),
                    secondary = setOf(AnatomyMuscle.HAMSTRINGS, AnatomyMuscle.QUADS, AnatomyMuscle.ABS)
                )
            }
            "kettlebell swing" in name || "kb swing" in name -> {
                return ExerciseMuscleMapping(
                    primary = setOf(AnatomyMuscle.GLUTES, AnatomyMuscle.HAMSTRINGS),
                    secondary = setOf(AnatomyMuscle.LOWER_BACK, AnatomyMuscle.FRONT_SHOULDERS, AnatomyMuscle.ABS)
                )
            }

            // Squat / Quads / Legs
            "leg extension" in name || "quad" in name || "sissy squat" in name -> {
                return ExerciseMuscleMapping(
                    primary = setOf(AnatomyMuscle.QUADS),
                    secondary = emptySet()
                )
            }
            "leg curl" in name || "hamstring" in name || "nordic" in name -> {
                return ExerciseMuscleMapping(
                    primary = setOf(AnatomyMuscle.HAMSTRINGS),
                    secondary = setOf(AnatomyMuscle.GLUTES, AnatomyMuscle.CALVES)
                )
            }
            "calf" in name || "calves" in name -> {
                return ExerciseMuscleMapping(
                    primary = setOf(AnatomyMuscle.CALVES),
                    secondary = emptySet()
                )
            }
            "front squat" in name || "goblet" in name || "hack squat" in name || "leg press" in name -> {
                return ExerciseMuscleMapping(
                    primary = setOf(AnatomyMuscle.QUADS),
                    secondary = setOf(AnatomyMuscle.GLUTES, AnatomyMuscle.ABS)
                )
            }
            "squat" in name || "lunge" in name || "split squat" in name || "step up" in name || "step-up" in name -> {
                return ExerciseMuscleMapping(
                    primary = setOf(AnatomyMuscle.QUADS, AnatomyMuscle.GLUTES),
                    secondary = setOf(AnatomyMuscle.HAMSTRINGS, AnatomyMuscle.LOWER_BACK, AnatomyMuscle.ABS)
                )
            }

            // Back / Pull
            "chin-up" in name || "chin up" in name || "chinup" in name -> {
                return ExerciseMuscleMapping(
                    primary = setOf(AnatomyMuscle.LATS, AnatomyMuscle.BICEPS),
                    secondary = setOf(AnatomyMuscle.UPPER_BACK, AnatomyMuscle.REAR_SHOULDERS, AnatomyMuscle.FOREARMS)
                )
            }
            "pull-up" in name || "pull up" in name || "pullup" in name || "pulldown" in name || "pullover" in name -> {
                return ExerciseMuscleMapping(
                    primary = setOf(AnatomyMuscle.LATS),
                    secondary = setOf(AnatomyMuscle.UPPER_BACK, AnatomyMuscle.BICEPS, AnatomyMuscle.REAR_SHOULDERS, AnatomyMuscle.FOREARMS)
                )
            }
            "row" in name -> {
                return ExerciseMuscleMapping(
                    primary = setOf(AnatomyMuscle.UPPER_BACK, AnatomyMuscle.LATS),
                    secondary = setOf(AnatomyMuscle.REAR_SHOULDERS, AnatomyMuscle.BICEPS, AnatomyMuscle.LOWER_BACK, AnatomyMuscle.FOREARMS)
                )
            }
            "back extension" in name || "hyperextension" in name -> {
                return ExerciseMuscleMapping(
                    primary = setOf(AnatomyMuscle.LOWER_BACK),
                    secondary = setOf(AnatomyMuscle.GLUTES, AnatomyMuscle.HAMSTRINGS)
                )
            }

            // Arms
            "wrist" in name || "farmer" in name || "grip" in name || "forearm" in name -> {
                return ExerciseMuscleMapping(
                    primary = setOf(AnatomyMuscle.FOREARMS),
                    secondary = setOf(AnatomyMuscle.TRAPS, AnatomyMuscle.BICEPS)
                )
            }
            "hammer curl" in name -> {
                return ExerciseMuscleMapping(
                    primary = setOf(AnatomyMuscle.BICEPS, AnatomyMuscle.FOREARMS),
                    secondary = emptySet()
                )
            }
            "curl" in name || "bicep" in name -> {
                return ExerciseMuscleMapping(
                    primary = setOf(AnatomyMuscle.BICEPS),
                    secondary = setOf(AnatomyMuscle.FOREARMS)
                )
            }
            "tricep" in name || "skull" in name || "pushdown" in name || "kickback" in name || "close grip" in name || "close-grip" in name -> {
                return ExerciseMuscleMapping(
                    primary = setOf(AnatomyMuscle.TRICEPS),
                    secondary = if ("close" in name) setOf(AnatomyMuscle.CHEST, AnatomyMuscle.FRONT_SHOULDERS) else setOf(AnatomyMuscle.FRONT_SHOULDERS)
                )
            }

            // Core
            "side plank" in name || "russian twist" in name || "woodchop" in name || "oblique" in name || "pallof" in name || "windmill" in name -> {
                return ExerciseMuscleMapping(
                    primary = setOf(AnatomyMuscle.OBLIQUES, AnatomyMuscle.ABS),
                    secondary = setOf(AnatomyMuscle.LOWER_BACK)
                )
            }
            "plank" in name || "leg raise" in name || "crunch" in name || "sit-up" in name || "situp" in name || "rollout" in name || "ab " in name || "abs" in name || "dead bug" in name || "hollow" in name -> {
                return ExerciseMuscleMapping(
                    primary = setOf(AnatomyMuscle.ABS),
                    secondary = setOf(AnatomyMuscle.OBLIQUES, AnatomyMuscle.LOWER_BACK)
                )
            }

            // Olympic / Full Body
            "clean" in name || "snatch" in name || "thruster" in name || "burpee" in name -> {
                return ExerciseMuscleMapping(
                    primary = setOf(AnatomyMuscle.QUADS, AnatomyMuscle.GLUTES, AnatomyMuscle.FRONT_SHOULDERS),
                    secondary = setOf(AnatomyMuscle.TRAPS, AnatomyMuscle.HAMSTRINGS, AnatomyMuscle.ABS, AnatomyMuscle.LOWER_BACK)
                )
            }
        }

        // 2. Category fallback for any unrecognized custom exercise added by user
        return when {
            "chest" in cat -> ExerciseMuscleMapping(
                primary = setOf(AnatomyMuscle.CHEST),
                secondary = setOf(AnatomyMuscle.FRONT_SHOULDERS, AnatomyMuscle.TRICEPS)
            )
            "back" in cat -> ExerciseMuscleMapping(
                primary = setOf(AnatomyMuscle.LATS, AnatomyMuscle.UPPER_BACK),
                secondary = setOf(AnatomyMuscle.BICEPS, AnatomyMuscle.REAR_SHOULDERS, AnatomyMuscle.LOWER_BACK)
            )
            "leg" in cat -> ExerciseMuscleMapping(
                primary = setOf(AnatomyMuscle.QUADS, AnatomyMuscle.GLUTES),
                secondary = setOf(AnatomyMuscle.HAMSTRINGS, AnatomyMuscle.CALVES)
            )
            "shoulder" in cat -> ExerciseMuscleMapping(
                primary = setOf(AnatomyMuscle.FRONT_SHOULDERS, AnatomyMuscle.SIDE_SHOULDERS),
                secondary = setOf(AnatomyMuscle.REAR_SHOULDERS, AnatomyMuscle.TRAPS, AnatomyMuscle.TRICEPS)
            )
            "arm" in cat -> ExerciseMuscleMapping(
                primary = setOf(AnatomyMuscle.BICEPS, AnatomyMuscle.TRICEPS),
                secondary = setOf(AnatomyMuscle.FOREARMS)
            )
            "core" in cat || "ab" in cat -> ExerciseMuscleMapping(
                primary = setOf(AnatomyMuscle.ABS, AnatomyMuscle.OBLIQUES),
                secondary = setOf(AnatomyMuscle.LOWER_BACK)
            )
            else -> ExerciseMuscleMapping(
                primary = setOf(AnatomyMuscle.CHEST, AnatomyMuscle.QUADS),
                secondary = setOf(AnatomyMuscle.ABS, AnatomyMuscle.UPPER_BACK)
            )
        }
    }

    private fun inferFromWorkoutName(workoutName: String): ExerciseMuscleMapping {
        val name = workoutName.lowercase()
        return when {
            "push" in name -> ExerciseMuscleMapping(
                primary = setOf(AnatomyMuscle.CHEST, AnatomyMuscle.FRONT_SHOULDERS, AnatomyMuscle.SIDE_SHOULDERS),
                secondary = setOf(AnatomyMuscle.TRICEPS)
            )
            "pull" in name -> ExerciseMuscleMapping(
                primary = setOf(AnatomyMuscle.LATS, AnatomyMuscle.UPPER_BACK),
                secondary = setOf(AnatomyMuscle.BICEPS, AnatomyMuscle.REAR_SHOULDERS, AnatomyMuscle.FOREARMS)
            )
            "leg" in name || "lower" in name -> ExerciseMuscleMapping(
                primary = setOf(AnatomyMuscle.QUADS, AnatomyMuscle.GLUTES, AnatomyMuscle.HAMSTRINGS),
                secondary = setOf(AnatomyMuscle.CALVES, AnatomyMuscle.LOWER_BACK, AnatomyMuscle.ABS)
            )
            "upper" in name -> ExerciseMuscleMapping(
                primary = setOf(AnatomyMuscle.CHEST, AnatomyMuscle.LATS, AnatomyMuscle.UPPER_BACK, AnatomyMuscle.FRONT_SHOULDERS),
                secondary = setOf(AnatomyMuscle.BICEPS, AnatomyMuscle.TRICEPS, AnatomyMuscle.REAR_SHOULDERS)
            )
            "arm" in name -> ExerciseMuscleMapping(
                primary = setOf(AnatomyMuscle.BICEPS, AnatomyMuscle.TRICEPS),
                secondary = setOf(AnatomyMuscle.FOREARMS, AnatomyMuscle.FRONT_SHOULDERS)
            )
            "core" in name || "ab" in name -> ExerciseMuscleMapping(
                primary = setOf(AnatomyMuscle.ABS, AnatomyMuscle.OBLIQUES),
                secondary = setOf(AnatomyMuscle.LOWER_BACK)
            )
            "full" in name -> ExerciseMuscleMapping(
                primary = setOf(AnatomyMuscle.CHEST, AnatomyMuscle.LATS, AnatomyMuscle.QUADS),
                secondary = setOf(AnatomyMuscle.GLUTES, AnatomyMuscle.FRONT_SHOULDERS, AnatomyMuscle.ABS)
            )
            else -> ExerciseMuscleMapping(emptySet(), emptySet())
        }
    }
}
