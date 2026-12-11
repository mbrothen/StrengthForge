package com.example.data.analytics

import com.example.data.model.ExerciseTrackingType

/**
 * Curated pre-populated exercise catalog entry with verified primary/secondary
 * muscle targeting and the most common default bar/equipment type.
 */
data class ExerciseTemplate(
    val id: String,
    val name: String,
    val category: String,
    val trackingType: ExerciseTrackingType = ExerciseTrackingType.WEIGHTED,
    val equipmentId: String = BarEquipmentCatalog.ID_STANDARD_BAR,
    val primaryMuscles: List<AnatomyMuscle>,
    val secondaryMuscles: List<AnatomyMuscle> = emptyList(),
    val defaultSets: Int = 3,
    val defaultReps: Int = 8,
    val defaultDurationSeconds: Int = 60,
    val suggestedStartingWeightLbs: Double = 135.0,
    val notes: String = "",
    val aliases: List<String> = emptyList()
) {
    fun equipmentShortLabel(
        catalog: List<BarEquipment> = BarEquipmentCatalog.DEFAULT_EQUIPMENT
    ): String {
        return when (trackingType) {
            ExerciseTrackingType.TIMED_HOLD -> "Timed Hold"
            ExerciseTrackingType.BODYWEIGHT_REPS -> "Bodyweight"
            ExerciseTrackingType.WEIGHTED -> {
                catalog.firstOrNull { it.id == equipmentId }?.shortLabel
                    ?: BarEquipmentCatalog.DEFAULT_EQUIPMENT.firstOrNull { it.id == equipmentId }?.shortLabel
                    ?: "Standard Bar"
            }
        }
    }

    fun primaryMusclesSummary(): String {
        return primaryMuscles.joinToString(", ") { it.label }
    }
}

object ExerciseTemplateCatalog {

    val TEMPLATES: List<ExerciseTemplate> = listOf(
        // ==================== CHEST ====================
        ExerciseTemplate(
            id = "tpl_barbell_bench_press",
            name = "Barbell Bench Press",
            category = "Chest",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_STANDARD_BAR,
            primaryMuscles = listOf(AnatomyMuscle.CHEST),
            secondaryMuscles = listOf(AnatomyMuscle.FRONT_SHOULDERS, AnatomyMuscle.TRICEPS),
            defaultSets = 3,
            defaultReps = 8,
            suggestedStartingWeightLbs = 135.0,
            notes = "Retract shoulder blades, control bar to mid-chest",
            aliases = listOf("flat bench", "bench", "bb bench")
        ),
        ExerciseTemplate(
            id = "tpl_incline_barbell_bench",
            name = "Incline Barbell Bench Press",
            category = "Chest",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_STANDARD_BAR,
            primaryMuscles = listOf(AnatomyMuscle.CHEST, AnatomyMuscle.FRONT_SHOULDERS),
            secondaryMuscles = listOf(AnatomyMuscle.TRICEPS),
            defaultSets = 3,
            defaultReps = 8,
            suggestedStartingWeightLbs = 115.0,
            notes = "30-45 degree bench angle, touch upper chest",
            aliases = listOf("incline bench", "upper chest press")
        ),
        ExerciseTemplate(
            id = "tpl_decline_barbell_bench",
            name = "Decline Barbell Bench Press",
            category = "Chest",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_STANDARD_BAR,
            primaryMuscles = listOf(AnatomyMuscle.CHEST),
            secondaryMuscles = listOf(AnatomyMuscle.TRICEPS, AnatomyMuscle.FRONT_SHOULDERS),
            defaultSets = 3,
            defaultReps = 8,
            suggestedStartingWeightLbs = 135.0,
            notes = "Controlled descent to lower chest",
            aliases = listOf("decline bench")
        ),
        ExerciseTemplate(
            id = "tpl_dumbbell_bench_press",
            name = "Dumbbell Bench Press",
            category = "Chest",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_DUMBBELL_HANDLE,
            primaryMuscles = listOf(AnatomyMuscle.CHEST),
            secondaryMuscles = listOf(AnatomyMuscle.FRONT_SHOULDERS, AnatomyMuscle.TRICEPS),
            defaultSets = 3,
            defaultReps = 10,
            suggestedStartingWeightLbs = 50.0,
            notes = "Full stretch at bottom, press cleanly over chest",
            aliases = listOf("db bench", "flat dumbbell press")
        ),
        ExerciseTemplate(
            id = "tpl_incline_dumbbell_press",
            name = "Incline Dumbbell Press",
            category = "Chest",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_DUMBBELL_HANDLE,
            primaryMuscles = listOf(AnatomyMuscle.CHEST, AnatomyMuscle.FRONT_SHOULDERS),
            secondaryMuscles = listOf(AnatomyMuscle.TRICEPS),
            defaultSets = 3,
            defaultReps = 10,
            suggestedStartingWeightLbs = 45.0,
            notes = "30 degree incline, tuck elbows slightly",
            aliases = listOf("incline db press", "incline press")
        ),
        ExerciseTemplate(
            id = "tpl_smith_bench_press",
            name = "Smith Machine Bench Press",
            category = "Chest",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_SMITH_BAR,
            primaryMuscles = listOf(AnatomyMuscle.CHEST),
            secondaryMuscles = listOf(AnatomyMuscle.FRONT_SHOULDERS, AnatomyMuscle.TRICEPS),
            defaultSets = 3,
            defaultReps = 10,
            suggestedStartingWeightLbs = 115.0,
            notes = "Align bar over mid-chest",
            aliases = listOf("smith bench")
        ),
        ExerciseTemplate(
            id = "tpl_dumbbell_chest_fly",
            name = "Dumbbell Chest Fly",
            category = "Chest",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_DUMBBELL_HANDLE,
            primaryMuscles = listOf(AnatomyMuscle.CHEST),
            secondaryMuscles = listOf(AnatomyMuscle.FRONT_SHOULDERS),
            defaultSets = 3,
            defaultReps = 12,
            suggestedStartingWeightLbs = 25.0,
            notes = "Soft elbow bend, wide chest stretch",
            aliases = listOf("db fly", "pec fly", "chest flye")
        ),
        ExerciseTemplate(
            id = "tpl_cable_crossover_fly",
            name = "Cable Chest Fly",
            category = "Chest",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_NO_BAR,
            primaryMuscles = listOf(AnatomyMuscle.CHEST),
            secondaryMuscles = listOf(AnatomyMuscle.FRONT_SHOULDERS),
            defaultSets = 3,
            defaultReps = 12,
            suggestedStartingWeightLbs = 30.0,
            notes = "Keep chest tall and squeeze handles together",
            aliases = listOf("cable crossover", "cable fly")
        ),
        ExerciseTemplate(
            id = "tpl_pec_deck_fly",
            name = "Pec Deck Machine Fly",
            category = "Chest",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_NO_BAR,
            primaryMuscles = listOf(AnatomyMuscle.CHEST),
            secondaryMuscles = listOf(AnatomyMuscle.FRONT_SHOULDERS),
            defaultSets = 3,
            defaultReps = 12,
            suggestedStartingWeightLbs = 90.0,
            notes = "Control eccentric stretch without rolling shoulders forward",
            aliases = listOf("pec deck", "chest fly machine")
        ),
        ExerciseTemplate(
            id = "tpl_machine_chest_press",
            name = "Machine Chest Press",
            category = "Chest",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_NO_BAR,
            primaryMuscles = listOf(AnatomyMuscle.CHEST),
            secondaryMuscles = listOf(AnatomyMuscle.FRONT_SHOULDERS, AnatomyMuscle.TRICEPS),
            defaultSets = 3,
            defaultReps = 10,
            suggestedStartingWeightLbs = 100.0,
            notes = "Adjust seat so handles align with mid-chest",
            aliases = listOf("chest press machine", "seated chest press")
        ),
        ExerciseTemplate(
            id = "tpl_push_ups",
            name = "Push-Ups",
            category = "Chest",
            trackingType = ExerciseTrackingType.BODYWEIGHT_REPS,
            equipmentId = BarEquipmentCatalog.ID_NO_BAR,
            primaryMuscles = listOf(AnatomyMuscle.CHEST),
            secondaryMuscles = listOf(AnatomyMuscle.FRONT_SHOULDERS, AnatomyMuscle.TRICEPS, AnatomyMuscle.ABS),
            defaultSets = 3,
            defaultReps = 15,
            suggestedStartingWeightLbs = 0.0,
            notes = "Rigid plank line, chest touches near floor",
            aliases = listOf("pushups", "push up")
        ),
        ExerciseTemplate(
            id = "tpl_chest_dips",
            name = "Chest Dips",
            category = "Chest",
            trackingType = ExerciseTrackingType.BODYWEIGHT_REPS,
            equipmentId = BarEquipmentCatalog.ID_NO_BAR,
            primaryMuscles = listOf(AnatomyMuscle.CHEST, AnatomyMuscle.TRICEPS),
            secondaryMuscles = listOf(AnatomyMuscle.FRONT_SHOULDERS),
            defaultSets = 3,
            defaultReps = 10,
            suggestedStartingWeightLbs = 0.0,
            notes = "Slight forward torso lean to emphasize lower chest",
            aliases = listOf("parallel bar dips", "weighted dips")
        ),

        // ==================== BACK ====================
        ExerciseTemplate(
            id = "tpl_barbell_deadlift",
            name = "Barbell Deadlift",
            category = "Back",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_STANDARD_BAR,
            primaryMuscles = listOf(AnatomyMuscle.LOWER_BACK, AnatomyMuscle.GLUTES, AnatomyMuscle.HAMSTRINGS),
            secondaryMuscles = listOf(AnatomyMuscle.UPPER_BACK, AnatomyMuscle.TRAPS, AnatomyMuscle.FOREARMS, AnatomyMuscle.QUADS),
            defaultSets = 3,
            defaultReps = 5,
            suggestedStartingWeightLbs = 185.0,
            notes = "Pull slack out of the bar, keep bar over mid-foot",
            aliases = listOf("conventional deadlift", "deadlift")
        ),
        ExerciseTemplate(
            id = "tpl_trap_bar_deadlift",
            name = "Trap Bar Deadlift",
            category = "Back",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_TRAP_BAR,
            primaryMuscles = listOf(AnatomyMuscle.GLUTES, AnatomyMuscle.QUADS, AnatomyMuscle.LOWER_BACK),
            secondaryMuscles = listOf(AnatomyMuscle.HAMSTRINGS, AnatomyMuscle.TRAPS, AnatomyMuscle.FOREARMS),
            defaultSets = 3,
            defaultReps = 6,
            suggestedStartingWeightLbs = 185.0,
            notes = "Neutral grip handles, push the floor away",
            aliases = listOf("hex bar deadlift", "trap deadlift")
        ),
        ExerciseTemplate(
            id = "tpl_barbell_row",
            name = "Barbell Bent-Over Row",
            category = "Back",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_STANDARD_BAR,
            primaryMuscles = listOf(AnatomyMuscle.UPPER_BACK, AnatomyMuscle.LATS),
            secondaryMuscles = listOf(AnatomyMuscle.REAR_SHOULDERS, AnatomyMuscle.BICEPS, AnatomyMuscle.LOWER_BACK, AnatomyMuscle.FOREARMS),
            defaultSets = 3,
            defaultReps = 8,
            suggestedStartingWeightLbs = 135.0,
            notes = "Hinge at hips, pull bar toward lower ribs",
            aliases = listOf("bent over row", "barbell row", "bb row")
        ),
        ExerciseTemplate(
            id = "tpl_pendlay_row",
            name = "Pendlay Row",
            category = "Back",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_STANDARD_BAR,
            primaryMuscles = listOf(AnatomyMuscle.UPPER_BACK, AnatomyMuscle.LATS),
            secondaryMuscles = listOf(AnatomyMuscle.REAR_SHOULDERS, AnatomyMuscle.BICEPS, AnatomyMuscle.LOWER_BACK),
            defaultSets = 3,
            defaultReps = 6,
            suggestedStartingWeightLbs = 135.0,
            notes = "Explosive pull from a dead stop on the floor each rep",
            aliases = listOf("dead stop row")
        ),
        ExerciseTemplate(
            id = "tpl_t_bar_row",
            name = "T-Bar Row",
            category = "Back",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_STANDARD_BAR,
            primaryMuscles = listOf(AnatomyMuscle.UPPER_BACK, AnatomyMuscle.LATS),
            secondaryMuscles = listOf(AnatomyMuscle.REAR_SHOULDERS, AnatomyMuscle.BICEPS, AnatomyMuscle.LOWER_BACK),
            defaultSets = 3,
            defaultReps = 10,
            suggestedStartingWeightLbs = 90.0,
            notes = "Squeeze shoulder blades together at the top",
            aliases = listOf("t bar row", "landmine row")
        ),
        ExerciseTemplate(
            id = "tpl_lat_pulldown",
            name = "Lat Pulldown",
            category = "Back",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_NO_BAR,
            primaryMuscles = listOf(AnatomyMuscle.LATS),
            secondaryMuscles = listOf(AnatomyMuscle.UPPER_BACK, AnatomyMuscle.BICEPS, AnatomyMuscle.REAR_SHOULDERS, AnatomyMuscle.FOREARMS),
            defaultSets = 3,
            defaultReps = 10,
            suggestedStartingWeightLbs = 100.0,
            notes = "Drive elbows down toward hips to upper chest",
            aliases = listOf("wide grip lat pulldown", "cable pulldown")
        ),
        ExerciseTemplate(
            id = "tpl_close_grip_pulldown",
            name = "Close-Grip Lat Pulldown",
            category = "Back",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_NO_BAR,
            primaryMuscles = listOf(AnatomyMuscle.LATS),
            secondaryMuscles = listOf(AnatomyMuscle.BICEPS, AnatomyMuscle.UPPER_BACK, AnatomyMuscle.FOREARMS),
            defaultSets = 3,
            defaultReps = 10,
            suggestedStartingWeightLbs = 100.0,
            notes = "V-bar or neutral grip, full overhead stretch",
            aliases = listOf("neutral grip pulldown", "v bar pulldown")
        ),
        ExerciseTemplate(
            id = "tpl_seated_cable_row",
            name = "Seated Cable Row",
            category = "Back",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_NO_BAR,
            primaryMuscles = listOf(AnatomyMuscle.UPPER_BACK, AnatomyMuscle.LATS),
            secondaryMuscles = listOf(AnatomyMuscle.REAR_SHOULDERS, AnatomyMuscle.BICEPS, AnatomyMuscle.FOREARMS),
            defaultSets = 3,
            defaultReps = 10,
            suggestedStartingWeightLbs = 110.0,
            notes = "Keep chest upright and pull elbows past torso",
            aliases = listOf("cable row", "low row")
        ),
        ExerciseTemplate(
            id = "tpl_single_arm_db_row",
            name = "Single-Arm Dumbbell Row",
            category = "Back",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_DUMBBELL_HANDLE,
            primaryMuscles = listOf(AnatomyMuscle.LATS, AnatomyMuscle.UPPER_BACK),
            secondaryMuscles = listOf(AnatomyMuscle.REAR_SHOULDERS, AnatomyMuscle.BICEPS, AnatomyMuscle.FOREARMS),
            defaultSets = 3,
            defaultReps = 10,
            suggestedStartingWeightLbs = 50.0,
            notes = "Pull dumbbell back toward hip pocket",
            aliases = listOf("one arm dumbbell row", "db row", "dumbbell row")
        ),
        ExerciseTemplate(
            id = "tpl_chest_supported_row",
            name = "Chest-Supported Row",
            category = "Back",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_DUMBBELL_HANDLE,
            primaryMuscles = listOf(AnatomyMuscle.UPPER_BACK, AnatomyMuscle.LATS),
            secondaryMuscles = listOf(AnatomyMuscle.REAR_SHOULDERS, AnatomyMuscle.BICEPS),
            defaultSets = 3,
            defaultReps = 10,
            suggestedStartingWeightLbs = 45.0,
            notes = "Keep chest planted against pad to eliminate momentum",
            aliases = listOf("incline dumbbell row", "machine row")
        ),
        ExerciseTemplate(
            id = "tpl_pull_ups",
            name = "Pull-Ups",
            category = "Back",
            trackingType = ExerciseTrackingType.BODYWEIGHT_REPS,
            equipmentId = BarEquipmentCatalog.ID_NO_BAR,
            primaryMuscles = listOf(AnatomyMuscle.LATS),
            secondaryMuscles = listOf(AnatomyMuscle.UPPER_BACK, AnatomyMuscle.BICEPS, AnatomyMuscle.REAR_SHOULDERS, AnatomyMuscle.FOREARMS),
            defaultSets = 3,
            defaultReps = 8,
            suggestedStartingWeightLbs = 0.0,
            notes = "Pronated grip slightly wider than shoulders",
            aliases = listOf("pullups", "pull up", "weighted pull-ups")
        ),
        ExerciseTemplate(
            id = "tpl_chin_ups",
            name = "Chin-Ups",
            category = "Back",
            trackingType = ExerciseTrackingType.BODYWEIGHT_REPS,
            equipmentId = BarEquipmentCatalog.ID_NO_BAR,
            primaryMuscles = listOf(AnatomyMuscle.LATS, AnatomyMuscle.BICEPS),
            secondaryMuscles = listOf(AnatomyMuscle.UPPER_BACK, AnatomyMuscle.FOREARMS),
            defaultSets = 3,
            defaultReps = 8,
            suggestedStartingWeightLbs = 0.0,
            notes = "Underhand shoulder-width grip, full dead hang at bottom",
            aliases = listOf("chinups", "chin up")
        ),
        ExerciseTemplate(
            id = "tpl_straight_arm_pulldown",
            name = "Straight-Arm Cable Pulldown",
            category = "Back",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_NO_BAR,
            primaryMuscles = listOf(AnatomyMuscle.LATS),
            secondaryMuscles = listOf(AnatomyMuscle.TRICEPS, AnatomyMuscle.ABS),
            defaultSets = 3,
            defaultReps = 12,
            suggestedStartingWeightLbs = 45.0,
            notes = "Slight elbow lock, sweep bar down to thighs",
            aliases = listOf("lat pullover", "rope pullover")
        ),
        ExerciseTemplate(
            id = "tpl_back_extension",
            name = "Back Extension",
            category = "Back",
            trackingType = ExerciseTrackingType.BODYWEIGHT_REPS,
            equipmentId = BarEquipmentCatalog.ID_NO_BAR,
            primaryMuscles = listOf(AnatomyMuscle.LOWER_BACK),
            secondaryMuscles = listOf(AnatomyMuscle.GLUTES, AnatomyMuscle.HAMSTRINGS),
            defaultSets = 3,
            defaultReps = 12,
            suggestedStartingWeightLbs = 0.0,
            notes = "Hinge smoothly at hips without hyperextending spine",
            aliases = listOf("hyperextension", "45 degree back extension")
        ),

        // ==================== LEGS ====================
        ExerciseTemplate(
            id = "tpl_barbell_back_squat",
            name = "Barbell Back Squat",
            category = "Legs",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_STANDARD_BAR,
            primaryMuscles = listOf(AnatomyMuscle.QUADS, AnatomyMuscle.GLUTES),
            secondaryMuscles = listOf(AnatomyMuscle.HAMSTRINGS, AnatomyMuscle.LOWER_BACK, AnatomyMuscle.ABS),
            defaultSets = 3,
            defaultReps = 8,
            suggestedStartingWeightLbs = 155.0,
            notes = "Brace core, break at hips and knees to parallel or below",
            aliases = listOf("squat", "back squat", "barbell squat")
        ),
        ExerciseTemplate(
            id = "tpl_front_squat",
            name = "Barbell Front Squat",
            category = "Legs",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_STANDARD_BAR,
            primaryMuscles = listOf(AnatomyMuscle.QUADS),
            secondaryMuscles = listOf(AnatomyMuscle.GLUTES, AnatomyMuscle.ABS, AnatomyMuscle.UPPER_BACK),
            defaultSets = 3,
            defaultReps = 6,
            suggestedStartingWeightLbs = 115.0,
            notes = "High elbows in front rack, upright torso",
            aliases = listOf("front squat")
        ),
        ExerciseTemplate(
            id = "tpl_safety_squat_bar_squat",
            name = "Safety Squat Bar Squat",
            category = "Legs",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_SAFETY_SQUAT_BAR,
            primaryMuscles = listOf(AnatomyMuscle.QUADS, AnatomyMuscle.GLUTES),
            secondaryMuscles = listOf(AnatomyMuscle.UPPER_BACK, AnatomyMuscle.LOWER_BACK, AnatomyMuscle.ABS),
            defaultSets = 3,
            defaultReps = 8,
            suggestedStartingWeightLbs = 155.0,
            notes = "Keep hands steady on handles, drive upper back into pad",
            aliases = listOf("ssb squat")
        ),
        ExerciseTemplate(
            id = "tpl_smith_machine_squat",
            name = "Smith Machine Squat",
            category = "Legs",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_SMITH_BAR,
            primaryMuscles = listOf(AnatomyMuscle.QUADS, AnatomyMuscle.GLUTES),
            secondaryMuscles = listOf(AnatomyMuscle.HAMSTRINGS, AnatomyMuscle.ABS),
            defaultSets = 3,
            defaultReps = 10,
            suggestedStartingWeightLbs = 135.0,
            notes = "Set feet slightly forward for comfortable knee travel",
            aliases = listOf("smith squat")
        ),
        ExerciseTemplate(
            id = "tpl_goblet_squat",
            name = "Goblet Squat",
            category = "Legs",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_DUMBBELL_HANDLE,
            primaryMuscles = listOf(AnatomyMuscle.QUADS),
            secondaryMuscles = listOf(AnatomyMuscle.GLUTES, AnatomyMuscle.ABS),
            defaultSets = 3,
            defaultReps = 12,
            suggestedStartingWeightLbs = 45.0,
            notes = "Hold dumbbell vertically at chest, sink elbows inside knees",
            aliases = listOf("db goblet squat")
        ),
        ExerciseTemplate(
            id = "tpl_hack_squat",
            name = "Hack Squat",
            category = "Legs",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_NO_BAR,
            primaryMuscles = listOf(AnatomyMuscle.QUADS),
            secondaryMuscles = listOf(AnatomyMuscle.GLUTES),
            defaultSets = 3,
            defaultReps = 10,
            suggestedStartingWeightLbs = 180.0,
            notes = "Full knee flexion, keep lower back pressed to pad",
            aliases = listOf("machine hack squat")
        ),
        ExerciseTemplate(
            id = "tpl_leg_press",
            name = "Leg Press",
            category = "Legs",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_NO_BAR,
            primaryMuscles = listOf(AnatomyMuscle.QUADS),
            secondaryMuscles = listOf(AnatomyMuscle.GLUTES, AnatomyMuscle.HAMSTRINGS),
            defaultSets = 3,
            defaultReps = 10,
            suggestedStartingWeightLbs = 225.0,
            notes = "Lower sled under control without lifting hips off seat",
            aliases = listOf("45 degree leg press", "sled leg press")
        ),
        ExerciseTemplate(
            id = "tpl_bulgarian_split_squat",
            name = "Bulgarian Split Squat",
            category = "Legs",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_DUMBBELL_HANDLE,
            primaryMuscles = listOf(AnatomyMuscle.QUADS, AnatomyMuscle.GLUTES),
            secondaryMuscles = listOf(AnatomyMuscle.HAMSTRINGS, AnatomyMuscle.ABS),
            defaultSets = 3,
            defaultReps = 10,
            suggestedStartingWeightLbs = 35.0,
            notes = "Rear foot elevated on bench, drive through front heel",
            aliases = listOf("split squat", "rear foot elevated split squat")
        ),
        ExerciseTemplate(
            id = "tpl_dumbbell_lunges",
            name = "Dumbbell Walking Lunges",
            category = "Legs",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_DUMBBELL_HANDLE,
            primaryMuscles = listOf(AnatomyMuscle.QUADS, AnatomyMuscle.GLUTES),
            secondaryMuscles = listOf(AnatomyMuscle.HAMSTRINGS, AnatomyMuscle.CALVES, AnatomyMuscle.ABS),
            defaultSets = 3,
            defaultReps = 12,
            suggestedStartingWeightLbs = 30.0,
            notes = "Controlled stride, lightly tap trailing knee toward floor",
            aliases = listOf("walking lunges", "lunges", "reverse lunges")
        ),
        ExerciseTemplate(
            id = "tpl_romanian_deadlift",
            name = "Romanian Deadlift",
            category = "Legs",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_STANDARD_BAR,
            primaryMuscles = listOf(AnatomyMuscle.HAMSTRINGS, AnatomyMuscle.GLUTES),
            secondaryMuscles = listOf(AnatomyMuscle.LOWER_BACK, AnatomyMuscle.FOREARMS),
            defaultSets = 3,
            defaultReps = 8,
            suggestedStartingWeightLbs = 135.0,
            notes = "Soft knees, push hips straight back until deep hamstring stretch",
            aliases = listOf("rdl", "barbell rdl", "dumbbell rdl")
        ),
        ExerciseTemplate(
            id = "tpl_sumo_deadlift",
            name = "Sumo Deadlift",
            category = "Legs",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_STANDARD_BAR,
            primaryMuscles = listOf(AnatomyMuscle.GLUTES, AnatomyMuscle.QUADS, AnatomyMuscle.HAMSTRINGS),
            secondaryMuscles = listOf(AnatomyMuscle.LOWER_BACK, AnatomyMuscle.TRAPS, AnatomyMuscle.FOREARMS),
            defaultSets = 3,
            defaultReps = 5,
            suggestedStartingWeightLbs = 185.0,
            notes = "Wide stance, push knees out over toes",
            aliases = listOf("sumo pull")
        ),
        ExerciseTemplate(
            id = "tpl_barbell_hip_thrust",
            name = "Barbell Hip Thrust",
            category = "Legs",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_STANDARD_BAR,
            primaryMuscles = listOf(AnatomyMuscle.GLUTES),
            secondaryMuscles = listOf(AnatomyMuscle.HAMSTRINGS, AnatomyMuscle.QUADS, AnatomyMuscle.ABS),
            defaultSets = 3,
            defaultReps = 10,
            suggestedStartingWeightLbs = 135.0,
            notes = "Chin tucked, pause at full glute lockout",
            aliases = listOf("hip thrust", "glute bridge")
        ),
        ExerciseTemplate(
            id = "tpl_leg_extension",
            name = "Leg Extension",
            category = "Legs",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_NO_BAR,
            primaryMuscles = listOf(AnatomyMuscle.QUADS),
            secondaryMuscles = emptyList(),
            defaultSets = 3,
            defaultReps = 12,
            suggestedStartingWeightLbs = 110.0,
            notes = "Pause briefly at top contraction",
            aliases = listOf("quad extension", "machine leg extension")
        ),
        ExerciseTemplate(
            id = "tpl_seated_leg_curl",
            name = "Seated Leg Curl",
            category = "Legs",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_NO_BAR,
            primaryMuscles = listOf(AnatomyMuscle.HAMSTRINGS),
            secondaryMuscles = listOf(AnatomyMuscle.CALVES),
            defaultSets = 3,
            defaultReps = 12,
            suggestedStartingWeightLbs = 100.0,
            notes = "Keep hips planted and curl smoothly under control",
            aliases = listOf("hamstring curl", "leg curl")
        ),
        ExerciseTemplate(
            id = "tpl_lying_leg_curl",
            name = "Lying Leg Curl",
            category = "Legs",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_NO_BAR,
            primaryMuscles = listOf(AnatomyMuscle.HAMSTRINGS),
            secondaryMuscles = listOf(AnatomyMuscle.CALVES, AnatomyMuscle.GLUTES),
            defaultSets = 3,
            defaultReps = 12,
            suggestedStartingWeightLbs = 90.0,
            notes = "Keep hips down against bench throughout movement",
            aliases = listOf("prone leg curl")
        ),
        ExerciseTemplate(
            id = "tpl_standing_calf_raise",
            name = "Standing Calf Raise",
            category = "Legs",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_NO_BAR,
            primaryMuscles = listOf(AnatomyMuscle.CALVES),
            secondaryMuscles = emptyList(),
            defaultSets = 4,
            defaultReps = 15,
            suggestedStartingWeightLbs = 120.0,
            notes = "Full pause in bottom stretch and top peak",
            aliases = listOf("calf raise", "seated calf raise", "calves")
        ),

        // ==================== SHOULDERS ====================
        ExerciseTemplate(
            id = "tpl_overhead_press",
            name = "Barbell Overhead Press",
            category = "Shoulders",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_STANDARD_BAR,
            primaryMuscles = listOf(AnatomyMuscle.FRONT_SHOULDERS, AnatomyMuscle.SIDE_SHOULDERS),
            secondaryMuscles = listOf(AnatomyMuscle.TRICEPS, AnatomyMuscle.TRAPS, AnatomyMuscle.ABS),
            defaultSets = 3,
            defaultReps = 6,
            suggestedStartingWeightLbs = 95.0,
            notes = "Squeeze glutes & brace core, press straight overhead",
            aliases = listOf("ohp", "military press", "barbell shoulder press")
        ),
        ExerciseTemplate(
            id = "tpl_seated_db_shoulder_press",
            name = "Seated Dumbbell Shoulder Press",
            category = "Shoulders",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_DUMBBELL_HANDLE,
            primaryMuscles = listOf(AnatomyMuscle.FRONT_SHOULDERS, AnatomyMuscle.SIDE_SHOULDERS),
            secondaryMuscles = listOf(AnatomyMuscle.TRICEPS, AnatomyMuscle.TRAPS),
            defaultSets = 3,
            defaultReps = 10,
            suggestedStartingWeightLbs = 40.0,
            notes = "Keep elbows slightly ahead of torso line",
            aliases = listOf("dumbbell shoulder press", "db shoulder press")
        ),
        ExerciseTemplate(
            id = "tpl_arnold_press",
            name = "Arnold Press",
            category = "Shoulders",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_DUMBBELL_HANDLE,
            primaryMuscles = listOf(AnatomyMuscle.FRONT_SHOULDERS, AnatomyMuscle.SIDE_SHOULDERS),
            secondaryMuscles = listOf(AnatomyMuscle.TRICEPS),
            defaultSets = 3,
            defaultReps = 10,
            suggestedStartingWeightLbs = 35.0,
            notes = "Smooth rotation from palms-in at chest to overhead",
            aliases = listOf("dumbbell arnold press")
        ),
        ExerciseTemplate(
            id = "tpl_smith_shoulder_press",
            name = "Smith Machine Shoulder Press",
            category = "Shoulders",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_SMITH_BAR,
            primaryMuscles = listOf(AnatomyMuscle.FRONT_SHOULDERS, AnatomyMuscle.SIDE_SHOULDERS),
            secondaryMuscles = listOf(AnatomyMuscle.TRICEPS, AnatomyMuscle.TRAPS),
            defaultSets = 3,
            defaultReps = 10,
            suggestedStartingWeightLbs = 85.0,
            notes = "High incline seat, lower bar to chin level",
            aliases = listOf("smith ohp")
        ),
        ExerciseTemplate(
            id = "tpl_db_lateral_raise",
            name = "Dumbbell Lateral Raise",
            category = "Shoulders",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_DUMBBELL_HANDLE,
            primaryMuscles = listOf(AnatomyMuscle.SIDE_SHOULDERS),
            secondaryMuscles = listOf(AnatomyMuscle.TRAPS, AnatomyMuscle.FRONT_SHOULDERS),
            defaultSets = 3,
            defaultReps = 15,
            suggestedStartingWeightLbs = 15.0,
            notes = "Lead with elbows out to the sides, avoid shrugging",
            aliases = listOf("lateral raise", "side raise", "side delt raise")
        ),
        ExerciseTemplate(
            id = "tpl_cable_lateral_raise",
            name = "Cable Lateral Raise",
            category = "Shoulders",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_NO_BAR,
            primaryMuscles = listOf(AnatomyMuscle.SIDE_SHOULDERS),
            secondaryMuscles = listOf(AnatomyMuscle.TRAPS),
            defaultSets = 3,
            defaultReps = 15,
            suggestedStartingWeightLbs = 15.0,
            notes = "Constant tension across full abduction arc",
            aliases = listOf("single arm cable lateral raise")
        ),
        ExerciseTemplate(
            id = "tpl_db_front_raise",
            name = "Dumbbell Front Raise",
            category = "Shoulders",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_DUMBBELL_HANDLE,
            primaryMuscles = listOf(AnatomyMuscle.FRONT_SHOULDERS),
            secondaryMuscles = listOf(AnatomyMuscle.SIDE_SHOULDERS, AnatomyMuscle.CHEST),
            defaultSets = 3,
            defaultReps = 12,
            suggestedStartingWeightLbs = 20.0,
            notes = "Raise smoothly to eye level without swinging torso",
            aliases = listOf("front raise")
        ),
        ExerciseTemplate(
            id = "tpl_rear_delt_reverse_fly",
            name = "Rear Delt Reverse Fly",
            category = "Shoulders",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_DUMBBELL_HANDLE,
            primaryMuscles = listOf(AnatomyMuscle.REAR_SHOULDERS, AnatomyMuscle.UPPER_BACK),
            secondaryMuscles = listOf(AnatomyMuscle.TRAPS),
            defaultSets = 3,
            defaultReps = 15,
            suggestedStartingWeightLbs = 15.0,
            notes = "Sweep elbows wide while keeping shoulders relaxed",
            aliases = listOf("reverse fly", "reverse pec deck", "rear delt fly")
        ),
        ExerciseTemplate(
            id = "tpl_cable_face_pull",
            name = "Cable Face Pull",
            category = "Shoulders",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_NO_BAR,
            primaryMuscles = listOf(AnatomyMuscle.REAR_SHOULDERS, AnatomyMuscle.UPPER_BACK),
            secondaryMuscles = listOf(AnatomyMuscle.TRAPS, AnatomyMuscle.FOREARMS),
            defaultSets = 3,
            defaultReps = 15,
            suggestedStartingWeightLbs = 40.0,
            notes = "Pull rope toward forehead with external rotation",
            aliases = listOf("face pull", "rope face pull")
        ),
        ExerciseTemplate(
            id = "tpl_barbell_upright_row",
            name = "Barbell Upright Row",
            category = "Shoulders",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_EZ_CURL_BAR,
            primaryMuscles = listOf(AnatomyMuscle.SIDE_SHOULDERS, AnatomyMuscle.TRAPS),
            secondaryMuscles = listOf(AnatomyMuscle.FRONT_SHOULDERS, AnatomyMuscle.BICEPS),
            defaultSets = 3,
            defaultReps = 10,
            suggestedStartingWeightLbs = 65.0,
            notes = "Shoulder-width grip, pull elbows up to shoulder height",
            aliases = listOf("upright row", "ez upright row")
        ),
        ExerciseTemplate(
            id = "tpl_barbell_shrugs",
            name = "Barbell Shrugs",
            category = "Shoulders",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_STANDARD_BAR,
            primaryMuscles = listOf(AnatomyMuscle.TRAPS),
            secondaryMuscles = listOf(AnatomyMuscle.FOREARMS, AnatomyMuscle.UPPER_BACK),
            defaultSets = 3,
            defaultReps = 12,
            suggestedStartingWeightLbs = 185.0,
            notes = "Shrug straight up toward ears and pause",
            aliases = listOf("shrugs", "dumbbell shrugs", "trap shrugs")
        ),

        // ==================== ARMS ====================
        ExerciseTemplate(
            id = "tpl_dumbbell_bicep_curl",
            name = "Dumbbell Bicep Curl",
            category = "Arms",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_DUMBBELL_HANDLE,
            primaryMuscles = listOf(AnatomyMuscle.BICEPS),
            secondaryMuscles = listOf(AnatomyMuscle.FOREARMS),
            defaultSets = 3,
            defaultReps = 10,
            suggestedStartingWeightLbs = 25.0,
            notes = "Keep elbows pinned at sides, controlled eccentric",
            aliases = listOf("db curl", "bicep curl", "alternating dumbbell curl")
        ),
        ExerciseTemplate(
            id = "tpl_ez_bar_bicep_curl",
            name = "EZ Bar Bicep Curl",
            category = "Arms",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_EZ_CURL_BAR,
            primaryMuscles = listOf(AnatomyMuscle.BICEPS),
            secondaryMuscles = listOf(AnatomyMuscle.FOREARMS),
            defaultSets = 3,
            defaultReps = 10,
            suggestedStartingWeightLbs = 65.0,
            notes = "Semi-supinated grip reduces wrist strain",
            aliases = listOf("ez curl", "ez bar curl", "curl bar curl")
        ),
        ExerciseTemplate(
            id = "tpl_barbell_bicep_curl",
            name = "Barbell Bicep Curl",
            category = "Arms",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_STANDARD_BAR,
            primaryMuscles = listOf(AnatomyMuscle.BICEPS),
            secondaryMuscles = listOf(AnatomyMuscle.FOREARMS),
            defaultSets = 3,
            defaultReps = 8,
            suggestedStartingWeightLbs = 75.0,
            notes = "Avoid swinging hips; full extension at bottom",
            aliases = listOf("straight bar curl", "bb curl")
        ),
        ExerciseTemplate(
            id = "tpl_hammer_curl",
            name = "Dumbbell Hammer Curl",
            category = "Arms",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_DUMBBELL_HANDLE,
            primaryMuscles = listOf(AnatomyMuscle.BICEPS, AnatomyMuscle.FOREARMS),
            secondaryMuscles = emptyList(),
            defaultSets = 3,
            defaultReps = 10,
            suggestedStartingWeightLbs = 30.0,
            notes = "Neutral thumbs-up grip builds brachialis & forearms",
            aliases = listOf("hammer curl")
        ),
        ExerciseTemplate(
            id = "tpl_incline_db_curl",
            name = "Incline Dumbbell Curl",
            category = "Arms",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_DUMBBELL_HANDLE,
            primaryMuscles = listOf(AnatomyMuscle.BICEPS),
            secondaryMuscles = listOf(AnatomyMuscle.FOREARMS),
            defaultSets = 3,
            defaultReps = 10,
            suggestedStartingWeightLbs = 20.0,
            notes = "45-degree incline bench for deep biceps stretch",
            aliases = listOf("incline curl")
        ),
        ExerciseTemplate(
            id = "tpl_preacher_curl",
            name = "EZ Bar Preacher Curl",
            category = "Arms",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_EZ_CURL_BAR,
            primaryMuscles = listOf(AnatomyMuscle.BICEPS),
            secondaryMuscles = listOf(AnatomyMuscle.FOREARMS),
            defaultSets = 3,
            defaultReps = 10,
            suggestedStartingWeightLbs = 55.0,
            notes = "Upper arms braced flat against preacher pad",
            aliases = listOf("preacher curl")
        ),
        ExerciseTemplate(
            id = "tpl_cable_bicep_curl",
            name = "Cable Bicep Curl",
            category = "Arms",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_NO_BAR,
            primaryMuscles = listOf(AnatomyMuscle.BICEPS),
            secondaryMuscles = listOf(AnatomyMuscle.FOREARMS),
            defaultSets = 3,
            defaultReps = 12,
            suggestedStartingWeightLbs = 45.0,
            notes = "Continuous cable tension through peak squeeze",
            aliases = listOf("rope hammer curl", "cable curl")
        ),
        ExerciseTemplate(
            id = "tpl_tricep_rope_pushdown",
            name = "Tricep Rope Pushdown",
            category = "Arms",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_NO_BAR,
            primaryMuscles = listOf(AnatomyMuscle.TRICEPS),
            secondaryMuscles = listOf(AnatomyMuscle.FRONT_SHOULDERS),
            defaultSets = 3,
            defaultReps = 12,
            suggestedStartingWeightLbs = 45.0,
            notes = "Flare rope ends apart at full lockout",
            aliases = listOf("tricep pushdown", "cable pushdown", "rope pushdown")
        ),
        ExerciseTemplate(
            id = "tpl_ez_skull_crushers",
            name = "EZ Bar Skull Crushers",
            category = "Arms",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_EZ_CURL_BAR,
            primaryMuscles = listOf(AnatomyMuscle.TRICEPS),
            secondaryMuscles = listOf(AnatomyMuscle.FRONT_SHOULDERS),
            defaultSets = 3,
            defaultReps = 10,
            suggestedStartingWeightLbs = 55.0,
            notes = "Lower bar smoothly behind forehead, keep elbows tucked",
            aliases = listOf("skull crusher", "skullcrusher", "lying tricep extension")
        ),
        ExerciseTemplate(
            id = "tpl_overhead_tricep_ext",
            name = "Overhead Dumbbell Tricep Extension",
            category = "Arms",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_DUMBBELL_HANDLE,
            primaryMuscles = listOf(AnatomyMuscle.TRICEPS),
            secondaryMuscles = listOf(AnatomyMuscle.FRONT_SHOULDERS),
            defaultSets = 3,
            defaultReps = 12,
            suggestedStartingWeightLbs = 40.0,
            notes = "Deep stretch behind head for triceps long head",
            aliases = listOf("overhead tricep extension", "cable overhead tricep")
        ),
        ExerciseTemplate(
            id = "tpl_close_grip_bench",
            name = "Close-Grip Bench Press",
            category = "Arms",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_STANDARD_BAR,
            primaryMuscles = listOf(AnatomyMuscle.TRICEPS),
            secondaryMuscles = listOf(AnatomyMuscle.CHEST, AnatomyMuscle.FRONT_SHOULDERS),
            defaultSets = 3,
            defaultReps = 8,
            suggestedStartingWeightLbs = 115.0,
            notes = "Shoulder-width grip, tuck elbows close to ribs",
            aliases = listOf("cgbp", "close grip bench")
        ),
        ExerciseTemplate(
            id = "tpl_tricep_dips",
            name = "Tricep Dips",
            category = "Arms",
            trackingType = ExerciseTrackingType.BODYWEIGHT_REPS,
            equipmentId = BarEquipmentCatalog.ID_NO_BAR,
            primaryMuscles = listOf(AnatomyMuscle.TRICEPS),
            secondaryMuscles = listOf(AnatomyMuscle.CHEST, AnatomyMuscle.FRONT_SHOULDERS),
            defaultSets = 3,
            defaultReps = 12,
            suggestedStartingWeightLbs = 0.0,
            notes = "Keep torso upright to maximize tricep load",
            aliases = listOf("bench dips", "upright dips")
        ),
        ExerciseTemplate(
            id = "tpl_tricep_kickback",
            name = "Dumbbell Tricep Kickback",
            category = "Arms",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_DUMBBELL_HANDLE,
            primaryMuscles = listOf(AnatomyMuscle.TRICEPS),
            secondaryMuscles = emptyList(),
            defaultSets = 3,
            defaultReps = 12,
            suggestedStartingWeightLbs = 20.0,
            notes = "Keep upper arm parallel to floor throughout",
            aliases = listOf("kickback", "cable kickback")
        ),
        ExerciseTemplate(
            id = "tpl_farmers_walk",
            name = "Farmer's Walk",
            category = "Arms",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_DUMBBELL_HANDLE,
            primaryMuscles = listOf(AnatomyMuscle.FOREARMS),
            secondaryMuscles = listOf(AnatomyMuscle.TRAPS, AnatomyMuscle.ABS),
            defaultSets = 3,
            defaultReps = 1,
            suggestedStartingWeightLbs = 65.0,
            notes = "Tall posture, crush grip handles",
            aliases = listOf("farmers carry", "wrist curl", "forearm carry")
        ),

        // ==================== CORE ====================
        ExerciseTemplate(
            id = "tpl_plank",
            name = "Plank",
            category = "Core",
            trackingType = ExerciseTrackingType.TIMED_HOLD,
            equipmentId = BarEquipmentCatalog.ID_NO_BAR,
            primaryMuscles = listOf(AnatomyMuscle.ABS),
            secondaryMuscles = listOf(AnatomyMuscle.OBLIQUES, AnatomyMuscle.LOWER_BACK),
            defaultSets = 3,
            defaultReps = 1,
            defaultDurationSeconds = 60,
            suggestedStartingWeightLbs = 0.0,
            notes = "Brace abs and glutes; keep hips level",
            aliases = listOf("forearm plank", "front plank")
        ),
        ExerciseTemplate(
            id = "tpl_side_plank",
            name = "Side Plank",
            category = "Core",
            trackingType = ExerciseTrackingType.TIMED_HOLD,
            equipmentId = BarEquipmentCatalog.ID_NO_BAR,
            primaryMuscles = listOf(AnatomyMuscle.OBLIQUES, AnatomyMuscle.ABS),
            secondaryMuscles = listOf(AnatomyMuscle.LOWER_BACK),
            defaultSets = 3,
            defaultReps = 1,
            defaultDurationSeconds = 45,
            suggestedStartingWeightLbs = 0.0,
            notes = "Stack hips and keep elbow under shoulder",
            aliases = listOf("oblique plank")
        ),
        ExerciseTemplate(
            id = "tpl_hanging_leg_raise",
            name = "Hanging Leg Raise",
            category = "Core",
            trackingType = ExerciseTrackingType.BODYWEIGHT_REPS,
            equipmentId = BarEquipmentCatalog.ID_NO_BAR,
            primaryMuscles = listOf(AnatomyMuscle.ABS),
            secondaryMuscles = listOf(AnatomyMuscle.OBLIQUES, AnatomyMuscle.FOREARMS),
            defaultSets = 3,
            defaultReps = 12,
            suggestedStartingWeightLbs = 0.0,
            notes = "Curl pelvis upward at top instead of swinging legs",
            aliases = listOf("leg raises", "hanging knee raise")
        ),
        ExerciseTemplate(
            id = "tpl_weighted_crunches",
            name = "Weighted Crunches",
            category = "Core",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_NO_BAR,
            primaryMuscles = listOf(AnatomyMuscle.ABS),
            secondaryMuscles = listOf(AnatomyMuscle.OBLIQUES),
            defaultSets = 3,
            defaultReps = 15,
            suggestedStartingWeightLbs = 25.0,
            notes = "Flex spine cleanly, exhale at peak contraction",
            aliases = listOf("crunches", "cable crunch")
        ),
        ExerciseTemplate(
            id = "tpl_cable_crunch",
            name = "Cable Rope Crunch",
            category = "Core",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_NO_BAR,
            primaryMuscles = listOf(AnatomyMuscle.ABS),
            secondaryMuscles = listOf(AnatomyMuscle.OBLIQUES),
            defaultSets = 3,
            defaultReps = 15,
            suggestedStartingWeightLbs = 60.0,
            notes = "Keep hips stationary and curl ribs toward pelvis",
            aliases = listOf("kneeling cable crunch")
        ),
        ExerciseTemplate(
            id = "tpl_ab_wheel_rollout",
            name = "Ab Wheel Rollout",
            category = "Core",
            trackingType = ExerciseTrackingType.BODYWEIGHT_REPS,
            equipmentId = BarEquipmentCatalog.ID_NO_BAR,
            primaryMuscles = listOf(AnatomyMuscle.ABS),
            secondaryMuscles = listOf(AnatomyMuscle.OBLIQUES, AnatomyMuscle.LATS, AnatomyMuscle.LOWER_BACK),
            defaultSets = 3,
            defaultReps = 10,
            suggestedStartingWeightLbs = 0.0,
            notes = "Posterior pelvic tilt throughout rollout; don't sag lower back",
            aliases = listOf("ab rollout", "ab wheel")
        ),
        ExerciseTemplate(
            id = "tpl_russian_twist",
            name = "Russian Twist",
            category = "Core",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_NO_BAR,
            primaryMuscles = listOf(AnatomyMuscle.OBLIQUES, AnatomyMuscle.ABS),
            secondaryMuscles = listOf(AnatomyMuscle.LOWER_BACK),
            defaultSets = 3,
            defaultReps = 20,
            suggestedStartingWeightLbs = 20.0,
            notes = "Rotate ribcage side-to-side under control",
            aliases = listOf("weighted twist")
        ),
        ExerciseTemplate(
            id = "tpl_cable_woodchopper",
            name = "Cable Woodchopper",
            category = "Core",
            trackingType = ExerciseTrackingType.WEIGHTED,
            equipmentId = BarEquipmentCatalog.ID_NO_BAR,
            primaryMuscles = listOf(AnatomyMuscle.OBLIQUES, AnatomyMuscle.ABS),
            secondaryMuscles = listOf(AnatomyMuscle.FRONT_SHOULDERS),
            defaultSets = 3,
            defaultReps = 12,
            suggestedStartingWeightLbs = 35.0,
            notes = "Rotate through torso with arms extended",
            aliases = listOf("woodchop", "pallof press")
        ),
        ExerciseTemplate(
            id = "tpl_hollow_body_hold",
            name = "Hollow Body Hold",
            category = "Core",
            trackingType = ExerciseTrackingType.TIMED_HOLD,
            equipmentId = BarEquipmentCatalog.ID_NO_BAR,
            primaryMuscles = listOf(AnatomyMuscle.ABS),
            secondaryMuscles = listOf(AnatomyMuscle.OBLIQUES),
            defaultSets = 3,
            defaultReps = 1,
            defaultDurationSeconds = 40,
            suggestedStartingWeightLbs = 0.0,
            notes = "Press lower back firmly into floor",
            aliases = listOf("hollow hold", "dead bug")
        )
    )

    fun search(query: String, limit: Int = 6): List<ExerciseTemplate> {
        val trimmed = query.trim().lowercase()
        if (trimmed.isBlank()) return emptyList()
        val tokens = trimmed.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return emptyList()

        return TEMPLATES.mapNotNull { tpl ->
            val nameLower = tpl.name.lowercase()
            val aliasesLower = tpl.aliases.map { it.lowercase() }
            val muscleLabels = (tpl.primaryMuscles + tpl.secondaryMuscles)
                .joinToString(" ") { it.label.lowercase() }
            val categoryLower = tpl.category.lowercase()
            val haystack = "$nameLower ${aliasesLower.joinToString(" ")} $categoryLower $muscleLabels"

            val allTokensMatch = tokens.all { token -> haystack.contains(token) }
            if (!allTokensMatch) return@mapNotNull null

            val score = when {
                nameLower == trimmed -> 1000
                aliasesLower.any { it == trimmed } -> 950
                nameLower.startsWith(trimmed) -> 900
                nameLower.split(" ").any { it.startsWith(trimmed) } -> 850
                aliasesLower.any { it.startsWith(trimmed) } -> 800
                nameLower.contains(trimmed) -> 750
                aliasesLower.any { it.contains(trimmed) } -> 700
                tokens.all { token -> nameLower.contains(token) } -> 650
                tokens.all { token -> (nameLower + " " + aliasesLower.joinToString(" ")).contains(token) } -> 600
                else -> 500
            }
            tpl to score
        }
            .sortedWith(compareByDescending<Pair<ExerciseTemplate, Int>> { it.second }.thenBy { it.first.name })
            .take(limit)
            .map { it.first }
    }

    fun findExactOrAlias(name: String): ExerciseTemplate? {
        val trimmed = name.trim().lowercase()
        if (trimmed.isBlank()) return null
        return TEMPLATES.firstOrNull { tpl ->
            tpl.name.equals(trimmed, ignoreCase = true) ||
                tpl.aliases.any { it.equals(trimmed, ignoreCase = true) }
        }
    }
}
