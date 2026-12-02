package de.fitnesscoach.feature.generator

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import de.fitnesscoach.R
import de.fitnesscoach.core.designsystem.Dim
import de.fitnesscoach.core.designsystem.ExerciseRow
import de.fitnesscoach.core.designsystem.Fc
import de.fitnesscoach.core.designsystem.InfoTile
import de.fitnesscoach.core.designsystem.Labels
import de.fitnesscoach.core.designsystem.PrimaryButton
import de.fitnesscoach.core.designsystem.ScreenHeader
import de.fitnesscoach.core.designsystem.SecondaryButton
import de.fitnesscoach.core.designsystem.SectionTitle
import de.fitnesscoach.core.designsystem.SegmentTabs
import de.fitnesscoach.core.designsystem.TextInputDialog
import de.fitnesscoach.core.ui.LockedLazyColumn
import de.fitnesscoach.core.ui.SwipeRow
import de.fitnesscoach.data.db.StatSet
import de.fitnesscoach.data.exercisedb.Exercise
import de.fitnesscoach.domain.ExerciseFacts
import de.fitnesscoach.domain.GenInput
import de.fitnesscoach.domain.GenItem
import de.fitnesscoach.domain.Generator
import de.fitnesscoach.domain.Goal
import de.fitnesscoach.domain.PlanType
import de.fitnesscoach.domain.TrainingMath
import de.fitnesscoach.feature.home.HomeViewModel
import de.fitnesscoach.feature.nav.LocalContainer
import de.fitnesscoach.feature.nav.LocalSettings
import de.fitnesscoach.feature.nav.Routes
import de.fitnesscoach.feature.workout.WorkoutService
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private fun Exercise.facts() = ExerciseFacts(id, nameEn, mechanic, equipment, primary, category, level, images.isNotEmpty() || customImage != null)

fun typeRes(t: PlanType): Int = when (t) {
    PlanType.PUSH -> R.string.type_push; PlanType.PULL -> R.string.type_pull; PlanType.LEGS -> R.string.type_legs
    PlanType.FULL -> R.string.type_full; PlanType.UPPER -> R.string.type_upper; PlanType.LOWER -> R.string.type_lower
}

/** Plan-Generator (SPEC 9.8): Typ, Dauer, Ziel → Vorschau → speichern oder direkt starten. */
@Composable
fun GeneratorScreen(nav: NavHostController, studioId: String) {
    val c = Fc.colors
    val container = LocalContainer.current
    val lang = LocalSettings.current.language
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var type by rememberSaveable { mutableIntStateOf(0) }
    var minutesIdx by rememberSaveable { mutableIntStateOf(2) }
    var goalIdx by rememberSaveable { mutableIntStateOf(0) }
    val minuteOptions = listOf(30, 45, 60, 75, 90)
    val goals = listOf(Goal.HYPERTROPHY, Goal.STRENGTH, Goal.ENDURANCE)
    val result = remember { mutableStateListOf<GenItem>() }
    var learned by remember { mutableStateOf<Map<String, Double>>(emptyMap()) }
    var askName by remember { mutableStateOf<Boolean?>(null) } // false = speichern, true = speichern + starten
    var shuffle by remember { mutableIntStateOf(0) }

    LaunchedEffect(type, minutesIdx, goalIdx, shuffle) {
        val all = container.catalog.all.value
        val usage = container.repo.dao.exerciseUsage().first().associate { it.exerciseId to it.cnt }
        val favs = container.repo.dao.favorites().first().toSet()
        val studio = container.repo.dao.studio(studioId)
        val eq = studio?.equipment.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        learned = container.repo.learnedSecPerSet()
        // „Neu mischen“: zuletzt gewählte Übungen abwerten
        val penalty = if (shuffle > 0) result.map { it.exerciseId }.toSet() else emptySet()
        val facts = all.map { it.facts() }.filter { it.id !in penalty || shuffle == 0 }
        val gen = Generator.generate(GenInput(PlanType.entries[type], minuteOptions[minutesIdx], goals[goalIdx], eq, usage, learned, favs), facts)
        result.clear(); result.addAll(gen)
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.generate_plan), onBack = { nav.popBackStack() })
        LockedLazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(Dim.pad), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { SectionTitle(stringResource(R.string.plan_type)) }
            item { SegmentTabs(PlanType.entries.take(3).map { stringResource(typeRes(it)) }, if (type < 3) type else -1) { type = it } }
            item { SegmentTabs(PlanType.entries.drop(3).map { stringResource(typeRes(it)) }, if (type >= 3) type - 3 else -1) { type = it + 3 } }
            item { SectionTitle(stringResource(R.string.duration)) }
            item { SegmentTabs(minuteOptions.map { "$it'" }, minutesIdx) { minutesIdx = it } }
            item { SectionTitle(stringResource(R.string.goal)) }
            item { SegmentTabs(goals.map { stringResource(de.fitnesscoach.feature.home.goalRes(it.name)) }, goalIdx) { goalIdx = it } }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val min = TrainingMath.estimateMinutesLearned(result.map { Triple(it.exerciseId, it.sets, it.restSec) }, learned)
                    InfoTile(Icons.Filled.Timer, stringResource(R.string.minutes_short, min), Modifier.weight(1f))
                    Spacer(Modifier.width(10.dp))
                    SecondaryButton(stringResource(R.string.reshuffle), icon = Icons.Filled.AutoAwesome) { shuffle++ }
                }
            }
            if (result.isEmpty()) item { Text(stringResource(R.string.generator_empty), color = c.textDim) }
            items(result.toList(), key = { it.exerciseId }) { g ->
                SwipeRow(onRemove = { result.remove(g) }) {
                    ExerciseRow(
                        container.catalog.get(g.exerciseId), container.catalog, lang, imageSize = 72.dp,
                        detail = stringResource(R.string.n_sets, g.sets) + " • " + stringResource(R.string.rep_range, g.repMin, g.repMax),
                        onClick = { nav.navigate(Routes.info(g.exerciseId)) },
                    )
                }
            }
            item {
                Spacer(Modifier.height(6.dp))
                PrimaryButton(stringResource(R.string.save_as_plan), enabled = result.isNotEmpty()) { askName = false }
                Spacer(Modifier.height(10.dp))
                SecondaryButton(stringResource(R.string.start_directly), Modifier.fillMaxWidth(), icon = Icons.Filled.PlayArrow) { askName = true }
            }
        }
    }
    val defaultName = stringResource(typeRes(PlanType.entries[type]))
    askName?.let { start ->
        TextInputDialog(stringResource(R.string.plan_name), defaultName, stringResource(R.string.save),
            onConfirm = { name ->
                askName = null
                scope.launch {
                    val planId = container.repo.createPlanFrom(studioId, name, goals[goalIdx], result.toList())
                    if (start) {
                        container.settings.setActiveStudio(studioId)
                        val sid = container.repo.startSession(planId, null)
                        WorkoutService.start(context)
                        nav.navigate(Routes.workout(sid)) { popUpTo(Routes.MAIN) }
                    } else nav.popBackStack()
                }
            },
            onDismiss = { askName = null })
    }
}

/** Empfehlung nach der Trainingswoche (SPEC 4.3). */
private data class Recommendation(val key: String, val text: String, val apply: suspend () -> Unit)

@Composable
fun AdjustPlanScreen(nav: NavHostController, studioId: String, cycleId: String) {
    val c = Fc.colors
    val container = LocalContainer.current
    val lang = LocalSettings.current.language
    val scope = rememberCoroutineScope()
    val recs = remember { mutableStateListOf<Recommendation>() }
    var loaded by remember { mutableStateOf(false) }
    val txtStagnation = stringResource(R.string.rec_stagnation)
    val txtMissing = stringResource(R.string.rec_missing)
    val txtSets = stringResource(R.string.rec_more_sets)

    LaunchedEffect(studioId) {
        val dao = container.repo.dao
        val plans = dao.plansOnce(studioId)
        val pes = plans.flatMap { dao.planExercisesOnce(it.id) }
        val sets: List<StatSet> = dao.statSets().first().filter { it.comeback == 0 }
        val usage = dao.exerciseUsage().first().associate { it.exerciseId to it.cnt }
        val all = container.catalog.all.value
        val inPlans = pes.map { it.exerciseId }.toSet()
        fun name(id: String) = container.catalog.get(id)?.name(lang) ?: id
        fun bestFor(muscle: String, exclude: Set<String>, equipment: String? = null) = all.filter {
            muscle in it.primary && it.id !in exclude && (it.category == "strength" || it.category == "powerlifting")
        }.maxByOrNull { e ->
            (usage[e.id] ?: 0) * 3 + (if (e.id in Generator.STANDARD) 12 else 0) + (if (e.equipment == equipment) 4 else 0) + (if (e.images.isNotEmpty()) 2 else 0)
        }
        // 1) stagnierende Übungen → ähnliche Variante
        pes.forEach { pe ->
            val e1 = sets.filter { it.exerciseId == pe.exerciseId }.groupBy { it.sessionId }.values.sortedBy { it.first().startedAt }
                .map { g -> g.mapNotNull { TrainingMath.e1rm(it.weightKg, it.reps, it.rir) }.maxOrNull() ?: 0.0 }
            if (TrainingMath.stagnates(e1)) {
                val ex = container.catalog.get(pe.exerciseId)
                val alt = ex?.primary?.firstOrNull()?.let { bestFor(it, inPlans, ex.equipment) }
                if (alt != null) recs += Recommendation("stag_${pe.id}", txtStagnation.format(name(pe.exerciseId), name(alt.id))) {
                    container.repo.replacePlanExercise(pe.id, alt.id)
                }
            }
        }
        // 2) große Muskelgruppe fehlt in allen Plänen → Übung im kleinsten Plan ergänzen
        val covered = pes.flatMap { container.catalog.get(it.exerciseId)?.primary.orEmpty() }.toSet()
        val smallest = plans.minByOrNull { p -> pes.count { it.planId == p.id } }
        if (smallest != null) HomeViewModel.MAJOR.filter { it !in covered }.take(3).forEach { m ->
            val best = bestFor(m, inPlans) ?: return@forEach
            recs += Recommendation("miss_$m", txtMissing.format(Labels.muscleRes(m)?.let { context(container, it) } ?: m, name(best.id), smallest.name)) {
                container.repo.addExerciseToPlan(smallest.id, best.id)
            }
        }
        // 3) alle Sätze mit viel Reserve geschafft → ein Satz mehr
        pes.forEach { pe ->
            val last = sets.filter { it.exerciseId == pe.exerciseId }.groupBy { it.sessionId }.values.maxByOrNull { it.first().startedAt }
            if (last != null && last.size >= pe.sets && pe.sets < 5 && last.all { (it.rir ?: 0) >= 3 && it.reps >= pe.repMax }) {
                recs += Recommendation("sets_${pe.id}", txtSets.format(name(pe.exerciseId), pe.sets + 1)) {
                    container.repo.updatePlanExercise(pe.id) { it.copy(sets = it.sets + 1) }
                }
            }
        }
        loaded = true
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.adjust_plan), onBack = { nav.popBackStack(Routes.MAIN, false) })
        LockedLazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(Dim.pad), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (loaded && recs.isEmpty()) item { Text(stringResource(R.string.rec_none), color = c.textDim, fontSize = 17.sp) }
            items(recs.toList(), key = { it.key }) { r ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(Dim.cardRadius)).background(c.card).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(r.text, color = c.text, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    IconButton(onClick = { recs.remove(r) }) { Icon(Icons.Filled.Close, stringResource(R.string.decline), tint = c.danger) }
                    IconButton(onClick = { scope.launch { r.apply(); recs.remove(r) } }) { Icon(Icons.Filled.Check, stringResource(R.string.accept), tint = c.positive) }
                }
            }
            item {
                Spacer(Modifier.height(8.dp))
                PrimaryButton(stringResource(R.string.done)) { nav.popBackStack(Routes.MAIN, false) }
            }
        }
    }
    @Suppress("UNUSED_VARIABLE") val unused = cycleId
}

private fun context(container: de.fitnesscoach.AppContainer, res: Int): String = container.appContext.getString(res)
