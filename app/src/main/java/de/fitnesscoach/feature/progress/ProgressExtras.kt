package de.fitnesscoach.feature.progress

import de.fitnesscoach.core.designsystem.dialogEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import de.fitnesscoach.R
import de.fitnesscoach.core.designsystem.Dim
import de.fitnesscoach.core.designsystem.Fc
import de.fitnesscoach.core.designsystem.FcCard
import de.fitnesscoach.core.designsystem.HBar
import de.fitnesscoach.core.designsystem.Labels
import de.fitnesscoach.core.designsystem.MuscleHeatMap
import de.fitnesscoach.core.designsystem.MuscleRegions
import de.fitnesscoach.core.designsystem.SecondaryButton
import de.fitnesscoach.core.designsystem.SectionTitle
import de.fitnesscoach.core.designsystem.SegmentTabs
import de.fitnesscoach.core.util.Fmt
import de.fitnesscoach.core.util.NumberParser
import de.fitnesscoach.core.util.now
import de.fitnesscoach.data.GoalMetric
import de.fitnesscoach.data.db.GoalEntity
import de.fitnesscoach.data.db.SessionEntity
import de.fitnesscoach.data.db.StatSet
import de.fitnesscoach.domain.Prognosis
import de.fitnesscoach.feature.nav.LocalContainer
import de.fitnesscoach.feature.nav.LocalSettings
import de.fitnesscoach.feature.nav.Routes
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

// =====================================================================
// A1 · Muskel-Belastung pro Woche (SPEC 7.3)
// =====================================================================

/** Empfohlener Korridor: Arbeitssätze je Muskel und Woche. */
const val SETS_LOW = 10.0
const val SETS_HIGH = 20.0

/** Sätze je Muskel und Woche: Hauptmuskel zählt 1, Hilfsmuskel ½. */
fun weeklyMuscleSets(sets: List<StatSet>, days: Int, primary: (String) -> List<String>, secondary: (String) -> List<String>): Map<String, Double> {
    val since = now() - TimeUnit.DAYS.toMillis(days.toLong())
    val weeks = days / 7.0
    val out = mutableMapOf<String, Double>()
    sets.filter { it.startedAt >= since }.forEach { s ->
        primary(s.exerciseId).forEach { m -> out[m] = (out[m] ?: 0.0) + 1.0 }
        secondary(s.exerciseId).forEach { m -> out[m] = (out[m] ?: 0.0) + 0.5 }
    }
    return out.mapValues { it.value / weeks }
}

@Composable
fun MuscleLoadCard(use: List<StatSet>) {
    val c = Fc.colors
    val container = LocalContainer.current
    val lang = LocalSettings.current.language
    var range by rememberSaveable { mutableIntStateOf(0) }
    var region by remember { mutableStateOf<String?>(null) }
    val days = if (range == 0) 7 else 28
    val perWeek = remember(use, days) {
        weeklyMuscleSets(use, days, { container.catalog.get(it)?.primary.orEmpty() }, { container.catalog.get(it)?.secondary.orEmpty() })
    }
    // alle Muskeln der Figur, damit auch nicht trainierte sichtbar werden
    val allMuscles = remember { MuscleRegions.selectable.flatMap { MuscleRegions.muscles(it) }.distinct() }
    val intensity = perWeek.mapValues { (it.value / SETS_HIGH).toFloat().coerceIn(0.15f, 1f) }
    val shown = (region?.let { MuscleRegions.muscles(it) } ?: allMuscles).sortedByDescending { perWeek[it] ?: 0.0 }

    FcCard(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SegmentTabs(listOf(stringResource(R.string.last_7_days), stringResource(R.string.avg_4_weeks)), range) { range = it }
            MuscleHeatMap(
                intensity, Modifier.fillMaxWidth().height(300.dp), zoomable = true, selectedRegion = region,
                onTapRegion = { r -> region = if (region == r) null else r },
            )
            Text(stringResource(if (region == null) R.string.muscle_load_hint else R.string.muscle_load_hint_reset), color = c.textDim, fontSize = 14.sp)
            shown.forEach { m ->
                val v = perWeek[m] ?: 0.0
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(Labels.muscle(m), color = c.text, modifier = Modifier.weight(1f))
                        Text(stringResource(R.string.sets_per_week, Fmt.num1(v, lang)), color = corridorColor(v), fontWeight = FontWeight.Bold)
                    }
                    CorridorBar(v)
                }
            }
            Text(stringResource(R.string.muscle_load_note, SETS_LOW.toInt(), SETS_HIGH.toInt()), color = c.textDim, fontSize = 13.sp)
        }
    }
}

@Composable
private fun corridorColor(v: Double): Color {
    val c = Fc.colors
    return when {
        v < SETS_LOW -> c.textDim
        v <= SETS_HIGH -> c.positive
        else -> c.danger
    }
}

/** Balken 0 … 30 Sätze mit markiertem Zielbereich 10–20. */
@Composable
private fun CorridorBar(v: Double) {
    val c = Fc.colors
    val color = corridorColor(v)
    val scaleMax = 30.0
    Canvas(Modifier.fillMaxWidth().height(14.dp).padding(top = 2.dp)) {
        val r = CornerRadius(size.height / 2, size.height / 2)
        drawRoundRect(c.field, Offset.Zero, size, r)
        val x0 = (SETS_LOW / scaleMax * size.width).toFloat()
        val x1 = (SETS_HIGH / scaleMax * size.width).toFloat()
        drawRect(c.positive.copy(alpha = 0.18f), Offset(x0, 0f), Size(x1 - x0, size.height))
        drawRoundRect(color, Offset.Zero, Size((v / scaleMax).toFloat().coerceIn(0f, 1f) * size.width, size.height), r)
    }
}

// =====================================================================
// A9 · Studio-Statistik
// =====================================================================

@Composable
fun StudioStatsCard(sessions: List<SessionEntity>) {
    val c = Fc.colors
    val container = LocalContainer.current
    val locale = Locale.getDefault()
    var names by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    androidx.compose.runtime.LaunchedEffect(Unit) { names = container.repo.dao.allStudios().associate { it.id to it.name } }
    if (sessions.isEmpty()) {
        Text(stringResource(R.string.no_trainings_yet), color = c.textDim)
        return
    }
    val zone = ZoneId.systemDefault()
    val since30 = now() - TimeUnit.DAYS.toMillis(30)
    val slotNames = listOf(R.string.slot_morning, R.string.slot_noon, R.string.slot_afternoon, R.string.slot_evening)
    fun slot(t: Long): Int {
        val h = Instant.ofEpochMilli(t).atZone(zone).hour
        return when { h < 11 -> 0; h < 15 -> 1; h < 18 -> 2; else -> 3 }
    }
    val groups = sessions.groupBy { it.studioId }.entries.sortedByDescending { it.value.size }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        groups.forEach { (sid, list) ->
            val avg = list.map { it.activeMillis }.average().toLong()
            val bestSlot = list.groupBy { slot(it.startedAt) }.maxByOrNull { it.value.size }?.key ?: 0
            val bestDay: DayOfWeek? = list.groupBy { Instant.ofEpochMilli(it.startedAt).atZone(zone).dayOfWeek }.maxByOrNull { it.value.size }?.key
            val hr = list.mapNotNull { it.avgHr }.takeIf { it.isNotEmpty() }?.average()?.toInt()
            FcCard(Modifier.fillMaxWidth(), padding = 14.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(names[sid] ?: "–", color = c.text, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    StatLine(stringResource(R.string.studio_trainings), stringResource(R.string.studio_trainings_value, list.size, list.count { it.startedAt >= since30 }))
                    StatLine(stringResource(R.string.avg_duration), Fmt.duration(avg))
                    StatLine(
                        stringResource(R.string.usual_time),
                        listOfNotNull(bestDay?.getDisplayName(TextStyle.FULL, locale), stringResource(slotNames[bestSlot])).joinToString(" · "),
                    )
                    if (hr != null) StatLine(stringResource(R.string.avg_heart_rate), "$hr bpm")
                    HBar(list.size.toFloat() / groups.first().value.size)
                }
            }
        }
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    val c = Fc.colors
    Row {
        Text(label, color = c.textDim, modifier = Modifier.weight(1f))
        Text(value, color = c.text, fontWeight = FontWeight.Bold)
    }
}

// =====================================================================
// A4 · Ziele mit Prognose (SPEC 7.4)
// =====================================================================

/** Messwerte (Zeit, Wert) einer Übung passend zur Ziel-Messgröße – nur normales Training. */
fun goalSeries(points: List<ExPoint>, metric: String): List<Pair<Long, Double>> =
    points.filter { !it.comeback }.map { it.t to if (metric == GoalMetric.E1RM) it.e1rm else it.maxKg }.filter { it.second > 0 }

/** Ziel-Karte unter dem Übungsdiagramm. */
@Composable
fun GoalCard(exerciseId: String, points: List<ExPoint>, goal: GoalEntity?) {
    val c = Fc.colors
    val container = LocalContainer.current
    val scope = rememberCoroutineScope()
    var edit by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(stringResource(R.string.goal_title) + " 🎯")
        if (goal == null) {
            Text(stringResource(R.string.goal_none), color = c.textDim)
            SecondaryButton(stringResource(R.string.goal_set), Modifier.fillMaxWidth()) { edit = true }
        } else {
            GoalProgress(goal, points, onClick = { edit = true })
        }
    }
    if (edit) GoalDialog(
        goal = goal,
        current = { m -> goalSeries(points, m).maxOfOrNull { it.second } ?: 0.0 },
        onSave = { metric, target, start ->
            edit = false
            scope.launch { container.repo.saveGoal(exerciseId, metric, target, start, goal?.id); container.repo.checkGoals() }
        },
        onDelete = goal?.let { g -> { edit = false; scope.launch { container.repo.deleteGoal(g.id) }; Unit } },
        onDismiss = { edit = false },
    )
}

@Composable
fun GoalProgress(goal: GoalEntity, points: List<ExPoint>, title: String? = null, onClick: () -> Unit) {
    val c = Fc.colors
    val lang = LocalSettings.current.language
    val series = goalSeries(points, goal.metric)
    val current = series.maxOfOrNull { it.second } ?: goal.startKg
    val span = (goal.targetKg - goal.startKg).takeIf { it > 1e-6 } ?: 1.0
    val frac = ((current - goal.startKg) / span).toFloat().coerceIn(0f, 1f)
    val df = DateFormat.getDateInstance(DateFormat.MEDIUM)
    val prognosis = when (val r = if (goal.achievedAt != null) Prognosis.Result.Reached else Prognosis.reach(series, goal.targetKg, now())) {
        Prognosis.Result.Reached -> stringResource(R.string.goal_reached, df.format(Date(goal.achievedAt ?: now())))
        Prognosis.Result.TooFewData -> stringResource(R.string.goal_too_few)
        Prognosis.Result.NoTrend -> stringResource(R.string.goal_no_trend)
        is Prognosis.Result.At -> stringResource(R.string.goal_eta, df.format(Date(r.timeMs)))
    }
    val metricName = stringResource(if (goal.metric == GoalMetric.E1RM) R.string.metric_e1rm else R.string.metric_max)
    FcCard(Modifier.fillMaxWidth(), padding = 14.dp, onClick = onClick) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (title != null) Text(title, color = c.text, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(metricName, color = c.textDim, modifier = Modifier.weight(1f))
                Text("${Fmt.num1(current, lang)} / ${Fmt.num(goal.targetKg, lang)} kg", color = c.text, fontWeight = FontWeight.Bold)
            }
            HBar(frac)
            Text(prognosis, color = if (goal.achievedAt != null || current >= goal.targetKg) c.positive else c.accent, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun GoalDialog(
    goal: GoalEntity?,
    current: (String) -> Double,
    onSave: (metric: String, target: Double, start: Double) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val c = Fc.colors
    val lang = LocalSettings.current.language
    var metric by remember { mutableIntStateOf(if (goal?.metric == GoalMetric.E1RM) 1 else 0) }
    val m = if (metric == 1) GoalMetric.E1RM else GoalMetric.WEIGHT
    val now = current(m)
    var text by remember { mutableStateOf(goal?.targetKg?.let { Fmt.num(it, lang) } ?: "") }
    val target = NumberParser.parseDouble(text)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.raised, modifier = Modifier.dialogEdge(),
        title = { Text(stringResource(R.string.goal_title), color = c.text) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SegmentTabs(listOf(stringResource(R.string.metric_max), stringResource(R.string.metric_e1rm)), metric) { metric = it }
                Text(stringResource(R.string.goal_current, Fmt.num1(now, lang)), color = c.textDim)
                OutlinedTextField(
                    text, { text = it }, singleLine = true, label = { Text(stringResource(R.string.goal_target_kg)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(),
                )
                if (onDelete != null) Text(
                    stringResource(R.string.goal_delete), color = c.danger, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onDelete).padding(vertical = 6.dp),
                )
            }
        },
        confirmButton = {
            TextButton(enabled = target != null && target > 0, onClick = {
                // Ausgangswert: beim Anlegen der aktuelle Stand, beim Bearbeiten der alte Ausgangswert
                target?.let { onSave(m, it, goal?.takeIf { it.metric == m }?.startKg ?: now) }
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Alle aktiven Ziele (Reiter Übersicht). */
@Composable
fun GoalsOverview(nav: NavHostController, sets: List<StatSet>, goals: List<GoalEntity>) {
    val c = Fc.colors
    val container = LocalContainer.current
    val lang = LocalSettings.current.language
    if (goals.isEmpty()) {
        Text(stringResource(R.string.goals_empty), color = c.textDim)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        goals.sortedBy { it.achievedAt != null }.forEach { g ->
            GoalProgress(
                g, exercisePoints(sets, g.exerciseId, includeComeback = false),
                title = container.catalog.get(g.exerciseId)?.name(lang) ?: g.exerciseId,
                onClick = { nav.navigate(Routes.progressExercise(g.exerciseId)) },
            )
        }
    }
}

// =====================================================================
// B2 · Schritte aus Health Connect
// =====================================================================

@Composable
fun StepsCard(modifier: Modifier = Modifier) {
    val c = Fc.colors
    val container = LocalContainer.current
    val lang = LocalSettings.current.language
    var steps by remember { mutableStateOf<Map<java.time.LocalDate, Long>?>(null) }
    var loaded by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(Unit) { steps = container.health.stepsPerDay(14); loaded = true }
    val today = java.time.LocalDate.now()
    val days = (13 downTo 0).map { today.minusDays(it.toLong()) }
    FcCard(modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val s = steps
            when {
                !loaded -> Text("…", color = c.textDim)
                s == null -> Text(stringResource(R.string.steps_no_access), color = c.textDim)
                else -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.steps_today), color = c.textDim)
                            Text(Fmt.big((s[today] ?: 0L).toDouble(), lang), color = c.text, fontWeight = FontWeight.Bold, fontSize = 24.sp)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.steps_avg_7), color = c.textDim)
                            Text(Fmt.big(days.takeLast(7).map { (s[it] ?: 0L).toDouble() }.average(), lang), color = c.text, fontWeight = FontWeight.Bold, fontSize = 24.sp)
                        }
                    }
                    de.fitnesscoach.core.designsystem.BarChart(
                        days.map { (s[it] ?: 0L) / 1000.0 }, days.map { "%02d.".format(it.dayOfMonth) },
                        valueFormat = { Fmt.num1(it, lang) },
                    )
                    Text(stringResource(R.string.steps_unit_note), color = c.textDim, fontSize = 13.sp)
                }
            }
        }
    }
}

// =====================================================================
// A8 · CSV-Export aller Sätze
// =====================================================================

/** Startet „Speichern unter“ und schreibt alle erledigten Sätze als CSV. */
@Composable
fun rememberCsvExport(): () -> Unit {
    val container = LocalContainer.current
    val lang = LocalSettings.current.language
    val scope = rememberCoroutineScope()
    val snackbar = de.fitnesscoach.feature.nav.LocalSnackbar.current
    val done = stringResource(R.string.export_done)
    val failed = stringResource(R.string.export_failed)
    val launcher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri != null) scope.launch {
            val ok = runCatching { container.share.writeCsv(uri, lang) }.isSuccess
            snackbar.showSnackbar(if (ok) done else failed)
        }
    }
    return {
        val day = java.text.SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
        runCatching { launcher.launch("fitnesscoach_$day.csv") }
    }
}
