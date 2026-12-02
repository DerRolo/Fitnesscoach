package de.fitnesscoach.domain

/** Plan-Generator (SPEC 9.8) – reine Logik. */
enum class PlanType { PUSH, PULL, LEGS, FULL, UPPER, LOWER }

data class ExerciseFacts(
    val id: String,
    val name: String,
    val mechanic: String?,
    val equipment: String?,
    val primary: List<String>,
    val category: String,
    val level: String?,
    val hasImages: Boolean,
)

data class GenInput(
    val type: PlanType,
    val minutes: Int,
    val goal: Goal,
    /** verfügbare Ausrüstung im Studio, leer = alles */
    val available: Set<String>,
    /** wie oft eine Übung schon trainiert wurde */
    val usage: Map<String, Int>,
    val learnedSecPerSet: Map<String, Double>,
    val favorites: Set<String> = emptySet(),
)

data class GenItem(val exerciseId: String, val sets: Int, val repMin: Int, val repMax: Int, val restSec: Int)

object Generator {
    private val ORDER: Map<PlanType, List<String>> = mapOf(
        PlanType.PUSH to listOf("chest", "shoulders", "chest", "triceps", "shoulders", "triceps", "chest"),
        PlanType.PULL to listOf("lats", "middle back", "lats", "biceps", "traps", "biceps", "forearms"),
        PlanType.LEGS to listOf("quadriceps", "hamstrings", "glutes", "quadriceps", "calves", "hamstrings", "adductors", "abductors"),
        PlanType.FULL to listOf("quadriceps", "chest", "lats", "shoulders", "hamstrings", "middle back", "biceps", "triceps", "abdominals", "calves"),
        PlanType.UPPER to listOf("chest", "lats", "shoulders", "middle back", "biceps", "triceps", "chest", "lats"),
        PlanType.LOWER to listOf("quadriceps", "hamstrings", "glutes", "calves", "abdominals", "lower back", "quadriceps"),
    )

    /** Bekannte Standardübungen werden bevorzugt. */
    val STANDARD = setOf(
        "Barbell_Bench_Press_-_Medium_Grip", "Barbell_Squat", "Barbell_Deadlift", "Wide-Grip_Lat_Pulldown", "Seated_Cable_Rows",
        "Dumbbell_Shoulder_Press", "Pullups", "Leg_Press", "Lying_Leg_Curls", "Seated_Leg_Curl", "Leg_Extensions",
        "Dumbbell_Bicep_Curl", "Triceps_Pushdown", "Triceps_Pushdown_-_Rope_Attachment", "Incline_Dumbbell_Press",
        "Side_Lateral_Raise", "Bent_Over_Barbell_Row", "Romanian_Deadlift", "Standing_Calf_Raises", "Seated_Calf_Raise",
        "Face_Pull", "Hammer_Curls", "Cable_Crossover", "Dips_-_Triceps_Version", "Dips_-_Chest_Version", "Hanging_Leg_Raise",
        "Plank", "Barbell_Hip_Thrust", "Machine_Bench_Press", "Dumbbell_Bench_Press", "Barbell_Curl", "One-Arm_Dumbbell_Row",
        "Goblet_Squat", "Dumbbell_Lunges", "Cable_Crunch", "Butterfly", "Reverse_Machine_Flyes", "Thigh_Adductor",
        "Thigh_Abductor", "Hyperextensions_Back_Extensions", "Barbell_Shrug", "Preacher_Curl", "Standing_Military_Press",
        "Hack_Squat", "Close-Grip_Front_Lat_Pulldown", "Leverage_High_Row", "Leverage_Shoulder_Press", "Leverage_Chest_Press",
    )

    fun generate(input: GenInput, all: List<ExerciseFacts>): List<GenItem> {
        val order = ORDER.getValue(input.type)
        val (repMin, repMax) = TrainingMath.repRange(input.goal)
        val pool = all.filter { e ->
            e.category in setOf("strength", "powerlifting") &&
                (input.available.isEmpty() || (e.equipment ?: "other") in input.available || e.equipment == "body only")
        }
        val chosen = mutableListOf<GenItem>()
        val used = mutableSetOf<String>()
        var slot = 0
        var guard = 0
        fun minutes() = TrainingMath.estimateMinutesLearned(chosen.map { Triple(it.exerciseId, it.sets, it.restSec) }, input.learnedSecPerSet)
        while (minutes() < input.minutes && guard++ < 40) {
            val muscle = order[slot % order.size]
            val early = chosen.size < 2
            val best = pool.filter { it.id !in used && muscle in it.primary }.maxByOrNull { e ->
                var score = 0
                score += (input.usage[e.id] ?: 0).coerceAtMost(20) * 3
                if (e.id in input.favorites) score += 15
                if (e.id in STANDARD) score += 12
                if (e.hasImages) score += 3
                if (e.mechanic == "compound") score += if (early || slot < order.size / 2) 8 else 0
                if (e.mechanic == "isolation") score += if (slot >= order.size / 2) 6 else 0
                if (e.level == "expert") score -= 8
                score
            }
            slot++
            if (best == null) { if (slot > order.size * 3) break else continue }
            used += best.id
            val rest = TrainingMath.defaultRest(input.goal, best.mechanic, best.equipment, best.category, best.primary)
            val sets = if (input.goal == Goal.STRENGTH && best.mechanic == "compound" && chosen.size < 2) 4 else 3
            chosen += GenItem(best.id, sets, repMin, repMax, rest)
        }
        return chosen
    }
}
