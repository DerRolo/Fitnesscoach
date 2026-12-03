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
    val secondary: List<String> = emptyList(),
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
    /** Muskel-Auswahl (Muskel → 1 wenig, 2 mittel, 3 viel). Leer = nach [type] planen. */
    val focus: Map<String, Int> = emptyMap(),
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

    /** Reihenfolge der Muskeln bei eigener Auswahl: wichtige Muskeln kommen öfter dran. */
    fun focusOrder(focus: Map<String, Int>): List<String> {
        val sorted = focus.entries.filter { it.value > 0 }.sortedByDescending { it.value }
        return buildList { for (level in 1..3) sorted.forEach { if (it.value >= level) add(it.key) } }
    }

    fun generate(input: GenInput, all: List<ExerciseFacts>): List<GenItem> {
        val focus = input.focus.filterValues { it > 0 }
        val order = if (focus.isNotEmpty()) focusOrder(focus) else ORDER.getValue(input.type)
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
                if (focus.isNotEmpty()) {
                    // Übungen, die mehrere gewählte Muskeln abdecken, bevorzugen; ungewählte Zielmuskeln abwerten
                    e.primary.forEach { m -> score += focus[m]?.let { if (m != muscle) it * 6 else 0 } ?: -5 }
                    e.secondary.forEach { m -> score += (focus[m] ?: 0) * 3 }
                }
                score
            }
            slot++
            if (best == null) { if (slot > order.size * 3) break else continue }
            used += best.id
            val rest = TrainingMath.defaultRest(input.goal, best.mechanic, best.equipment, best.category, best.primary)
            val heavy = (input.goal == Goal.STRENGTH && best.mechanic == "compound" && chosen.size < 2) || (focus[muscle] ?: 0) >= 3 && best.mechanic == "compound"
            val sets = if (heavy) 4 else 3
            chosen += GenItem(best.id, sets, repMin, repMax, rest)
        }
        val byId = pool.associateBy { it.id }
        return arrange(chosen, byId, alternate = focus.isEmpty() && input.type == PlanType.FULL)
    }

    /**
     * Sinnvolle Reihenfolge: Grundübungen zuerst, dann Isolation. Innerhalb davon am selben Gerät bleiben
     * (z. B. Kabelzug → Kabelzug), damit man nicht ständig wechselt. Beim Ganzkörper-Training dagegen
     * Muskelgruppen abwechseln (oben/unten), das Gerät zählt dort nur als Gleichstand-Regel.
     */
    fun arrange(items: List<GenItem>, facts: Map<String, ExerciseFacts>, alternate: Boolean): List<GenItem> {
        if (items.size < 3) return items
        val lower = setOf("quadriceps", "hamstrings", "glutes", "calves", "adductors", "abductors", "lower back")
        fun f(g: GenItem) = facts[g.exerciseId]
        fun phase(g: GenItem) = if (f(g)?.mechanic == "compound") 0 else 1
        fun isLower(g: GenItem) = f(g)?.primary?.any { it in lower } == true
        val rest = items.toMutableList()
        val out = mutableListOf<GenItem>()
        var cur = rest.minByOrNull { phase(it) * 100 + items.indexOf(it) }!!
        while (true) {
            out += cur; rest -= cur
            if (rest.isEmpty()) break
            val prev = cur
            cur = rest.minByOrNull { g ->
                var cost = phase(g) * 100 + items.indexOf(g)
                val sameEq = f(g)?.equipment != null && f(g)?.equipment == f(prev)?.equipment
                if (alternate) {
                    if (isLower(g) == isLower(prev)) cost += 30
                    if (sameEq) cost -= 2
                } else if (sameEq) cost -= 40
                cost
            }!!
        }
        return out
    }
}
