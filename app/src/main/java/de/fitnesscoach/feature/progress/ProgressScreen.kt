package de.fitnesscoach.feature.progress

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import de.fitnesscoach.R
import de.fitnesscoach.core.designsystem.BarChart
import de.fitnesscoach.core.designsystem.ChartPoint
import de.fitnesscoach.core.designsystem.Dim
import de.fitnesscoach.core.designsystem.Fc
import de.fitnesscoach.core.designsystem.FcCard
import de.fitnesscoach.core.designsystem.HBar
import de.fitnesscoach.core.designsystem.Labels
import de.fitnesscoach.core.designsystem.LineChart
import de.fitnesscoach.core.designsystem.PrimaryButton
import de.fitnesscoach.core.designsystem.ScreenHeader
import de.fitnesscoach.core.designsystem.SectionTitle
import de.fitnesscoach.core.designsystem.SegmentTabs
import de.fitnesscoach.core.designsystem.StreakFlame
import de.fitnesscoach.core.designsystem.TextInputDialog
import de.fitnesscoach.core.settings.Feature
import de.fitnesscoach.core.ui.LockedLazyColumn
import de.fitnesscoach.core.ui.SwipeRow
import de.fitnesscoach.core.util.Fmt
import de.fitnesscoach.core.util.NumberParser
import de.fitnesscoach.core.util.now
import de.fitnesscoach.data.db.StatSet
import de.fitnesscoach.domain.Streak
import de.fitnesscoach.domain.TrainingMath
import de.fitnesscoach.feature.nav.LocalContainer
import de.fitnesscoach.feature.nav.LocalSettings
import de.fitnesscoach.feature.nav.Routes
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.concurrent.TimeUnit

/** Kennzahlen eines Trainings für eine Übung. */
data class ExPoint(val sessionId: String, val t: Long, val maxKg: Double, val e1rm: Double, val volume: Double, val bestReps: Int, val comeback: Boolean)

fun exercisePoints(sets: List<StatSet>, exerciseId: String, includeComeback: Boolean): List<ExPoint> =
    sets.filter { it.exerciseId == exerciseId && (includeComeback || it.comeback == 0) }
        .groupBy { it.sessionId }.values.map { g ->
            ExPoint(
                g.first().sessionId, g.first().startedAt, g.maxOf { it.weightKg },
                g.mapNotNull { TrainingMath.e1rm(it.weightKg, it.reps, it.rir) }.maxOrNull() ?: 0.0,
                g.sumOf { it.reps * it.weightKg }, g.maxOf { it.reps }, g.first().comeback > 0,
            )
        }.sortedBy { it.t }

enum class Metric(val label: Int) { MAX(R.string.metric_max), E1RM(R.string.metric_e1rm), VOLUME(R.string.metric_volume), REPS(R.string.metric_reps) }

private val RANGES = listOf(30, 90, 180, 365, 0)

/** Reiter Fortschritt (SPEC 7): Übungen · Übersicht · Historie · Körper. */
@Composable
fun ProgressScreen(nav: NavHostController) {
    val c = Fc.colors
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        Text(stringResource(R.string.tab_progress), style = androidx.compose.material3.MaterialTheme.typography.headlineMedium, color = c.text,
            modifier = Modifier.padding(horizontal = Dim.pad, vertical = 10.dp))
        SegmentTabs(
            listOf(stringResource(R.string.tab_exercises), stringResource(R.string.overview), stringResource(R.string.history), stringResource(R.string.body)),
            tab, Modifier.padding(horizontal = Dim.pad),
        ) { tab = it }
        Spacer(Modifier.padding(4.dp))
        when (tab) {
            0 -> ExerciseProgressContent(nav, null, Modifier.weight(1f))
            1 -> OverviewContent(nav, Modifier.weight(1f))
            2 -> HistoryContent(nav, Modifier.weight(1f))
            else -> BodyContent(Modifier.weight(1f))
        }
    }
}

/** Eigenständiger Screen (aus Training / Übungsinfo). */
@Composable
fun ExerciseProgressScreen(nav: NavHostController, exerciseId: String) {
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.progress_chart), onBack = { nav.popBackStack() })
        ExerciseProgressContent(nav, exerciseId, Modifier.weight(1f))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExerciseProgressContent(nav: NavHostController, fixedId: String?, modifier: Modifier) {
    val c = Fc.colors
    val container = LocalContainer.current
    val settings = LocalSettings.current
    val lang = settings.language
    val sets by container.repo.dao.statSets().collectAsStateWithLifecycle(initialValue = emptyList())
    val trained = remember(sets) { sets.groupBy { it.exerciseId }.mapValues { (_, v) -> v.maxOf { it.startedAt } }.entries.sortedByDescending { it.value }.map { it.key } }
    var selected by rememberSaveable { mutableStateOf(fixedId) }
    val exId = selected ?: trained.firstOrNull()
    var metric by rememberSaveable { mutableIntStateOf(0) }
    var range by rememberSaveable { mutableIntStateOf(1) }
    var picker by remember { mutableStateOf(false) }
    val goals by container.repo.dao.goals().collectAsStateWithLifecycle(initialValue = emptyList())

    LockedLazyColumn(modifier, contentPadding = PaddingValues(Dim.pad), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (exId == null) {
            item { Text(stringResource(R.string.no_trainings_yet), color = c.textDim, fontSize = 17.sp) }
            return@LockedLazyColumn
        }
        val ex = container.catalog.get(exId)
        val all = exercisePoints(sets, exId, settings.on(Feature.COMEBACK_IN_STATS))
        val days = RANGES[range]
        val pts = if (days == 0) all else all.filter { it.t >= now() - TimeUnit.DAYS.toMillis(days.toLong()) }
        val m = Metric.entries[metric]
        val goal = goals.firstOrNull { it.exerciseId == exId }
        val goalLine = goal?.takeIf {
            (m == Metric.MAX && it.metric == de.fitnesscoach.data.GoalMetric.WEIGHT) || (m == Metric.E1RM && it.metric == de.fitnesscoach.data.GoalMetric.E1RM)
        }?.targetKg
        item {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(Dim.cardRadius)).background(c.card)
                    .clickable(enabled = fixedId == null) { picker = true }.heightIn(min = 60.dp).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(ex?.name(lang) ?: exId, color = c.text, fontWeight = FontWeight.Bold, fontSize = 19.sp, modifier = Modifier.weight(1f))
                if (fixedId == null) Icon(Icons.Filled.ArrowDropDown, null, tint = c.text)
            }
        }
        item {
            SegmentTabs(Metric.entries.map { stringResource(it.label) }, metric) { metric = it }
        }
        item {
            SegmentTabs(listOf("1M", "3M", "6M", "1J", stringResource(R.string.all)), range) { range = it }
        }
        item {
            FcCard(Modifier.fillMaxWidth()) {
                if (pts.isEmpty()) Text(stringResource(R.string.no_data_range), color = c.textDim)
                else {
                    var best = Double.NEGATIVE_INFINITY
                    val chart = pts.map { p ->
                        val y = when (m) { Metric.MAX -> p.maxKg; Metric.E1RM -> p.e1rm; Metric.VOLUME -> p.volume; Metric.REPS -> p.bestReps.toDouble() }
                        val isBest = y > best + 1e-6 && !p.comeback
                        if (isBest) best = y
                        ChartPoint(p.t, y, highlight = isBest && pts.size > 1, dim = p.comeback)
                    }
                    LineChart(chart, target = goalLine, yFormat = { Fmt.num(it, lang).take(6) }, onTap = { i -> nav.navigate(Routes.summary(pts[i].sessionId, false)) })
                }
            }
        }
        item { GoalCard(exId, exercisePoints(sets, exId, includeComeback = false), goal) }
        item {
            val normal = all.filter { !it.comeback }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionTitle(stringResource(R.string.records) + " 🏆")
                RecordRow(stringResource(R.string.record_weight), normal.maxOfOrNull { it.maxKg }?.let { "${Fmt.num(it, lang)} kg" })
                RecordRow(stringResource(R.string.record_e1rm), normal.maxOfOrNull { it.e1rm }?.let { "${Fmt.num1(it, lang)} kg" })
                RecordRow(stringResource(R.string.record_volume), normal.maxOfOrNull { it.volume }?.let { "${Fmt.big(it, lang)} kg" })
                RecordRow(stringResource(R.string.record_reps), normal.maxOfOrNull { it.bestReps }?.toString())
                if (settings.on(Feature.SUG_STAGNATION) && TrainingMath.stagnates(normal.map { it.e1rm })) {
                    Text("⚠ " + stringResource(R.string.stagnation_hint), color = c.danger, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (picker) {
        var q by remember { mutableStateOf("") }
        ModalBottomSheet(onDismissRequest = { picker = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = c.background) {
            Column(Modifier.padding(horizontal = Dim.pad).heightIn(max = 600.dp)) {
                OutlinedTextField(q, { q = it }, placeholder = { Text(stringResource(R.string.search)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.padding(4.dp))
                LockedLazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(trained.filter { id -> q.isBlank() || (container.catalog.get(id)?.name(lang) ?: id).contains(q, true) }) { id ->
                        Text(
                            container.catalog.get(id)?.name(lang) ?: id, color = c.text, fontSize = 18.sp,
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.card)
                                .clickable { selected = id; picker = false }.padding(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecordRow(label: String, value: String?) {
    val c = Fc.colors
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(Dim.fieldRadius)).background(c.card).padding(14.dp)) {
        Text(label, color = c.text, modifier = Modifier.weight(1f))
        Text(value ?: "–", color = c.positive, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun OverviewContent(nav: NavHostController, modifier: Modifier) {
    val c = Fc.colors
    val container = LocalContainer.current
    val settings = LocalSettings.current
    val lang = settings.language
    val sets by container.repo.dao.statSets().collectAsStateWithLifecycle(initialValue = emptyList())
    val times by container.repo.dao.finishedSessionTimes().collectAsStateWithLifecycle(initialValue = emptyList())
    val zone = ZoneId.systemDefault()
    val thisWeek = Streak.weekStart(LocalDate.now())
    val weeks = (11 downTo 0).map { thisWeek.minusWeeks(it.toLong()) }
    fun weekOf(t: Long) = Streak.weekStart(Instant.ofEpochMilli(t).atZone(zone).toLocalDate())
    val use = sets.filter { settings.on(Feature.COMEBACK_IN_STATS) || it.comeback == 0 }
    val trainingsPerWeek = weeks.map { w -> times.count { weekOf(it) == w }.toDouble() }
    val volumePerWeek = weeks.map { w -> use.filter { weekOf(it.startedAt) == w }.sumOf { it.reps * it.weightKg } / 1000.0 }
    val labels = weeks.map { "%02d.%02d".format(it.dayOfMonth, it.monthValue) }
    val streak = Streak.compute(times)
    val goals by container.repo.dao.goals().collectAsStateWithLifecycle(initialValue = emptyList())
    val sessions by container.repo.dao.finishedSessions().collectAsStateWithLifecycle(initialValue = emptyList())
    val exportCsv = rememberCsvExport()

    LockedLazyColumn(modifier, contentPadding = PaddingValues(Dim.pad), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StreakFlame(streak.weeks, streak.currentWeekDone)
                Spacer(Modifier.width(12.dp))
                Text(stringResource(R.string.streak_weeks, streak.weeks), color = c.text, fontSize = 18.sp)
            }
        }
        if (settings.on(Feature.RECAPS)) item {
            FcCard(Modifier.fillMaxWidth(), onClick = { nav.navigate("recap/MONTH/${LocalDate.now()}") }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.EmojiEvents, null, tint = c.accent)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.recap_title), color = c.text, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text(stringResource(R.string.recap_sub), color = c.textDim, fontSize = 14.sp)
                    }
                    Icon(Icons.Filled.ChevronRight, null, tint = c.textDim)
                }
            }
        }
        item { SectionTitle(stringResource(R.string.trainings_per_week_chart)) }
        item { FcCard(Modifier.fillMaxWidth()) { BarChart(trainingsPerWeek, labels) } }
        item { SectionTitle(stringResource(R.string.volume_per_week_chart)) }
        item { FcCard(Modifier.fillMaxWidth()) { BarChart(volumePerWeek, labels, valueFormat = { Fmt.num(it, lang).take(4) }) } }
        item { SectionTitle(stringResource(R.string.muscle_load)) }
        item { MuscleLoadCard(use) }
        item { SectionTitle(stringResource(R.string.goals) + " 🎯") }
        item { GoalsOverview(nav, sets, goals) }
        item { SectionTitle(stringResource(R.string.studio_stats)) }
        item { StudioStatsCard(sessions) }
        item { SectionTitle(stringResource(R.string.export)) }
        item {
            de.fitnesscoach.core.designsystem.SecondaryButton(stringResource(R.string.export_csv), Modifier.fillMaxWidth()) { exportCsv() }
        }
        item { Text(stringResource(R.string.export_csv_hint), color = c.textDim, fontSize = 14.sp) }
    }
}

@Composable
private fun HistoryContent(nav: NavHostController, modifier: Modifier) {
    val c = Fc.colors
    val container = LocalContainer.current
    val sessions by container.repo.dao.finishedSessions().collectAsStateWithLifecycle(initialValue = emptyList())
    val months = remember(sessions) { sessions.map { DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(it.startedAt)) } }
    LockedLazyColumn(
        modifier, contentPadding = PaddingValues(Dim.pad), verticalArrangement = Arrangement.spacedBy(10.dp),
        bubble = { i -> months.getOrNull(i)?.takeLast(4) },
    ) {
        if (sessions.isEmpty()) item { Text(stringResource(R.string.no_trainings_yet), color = c.textDim, fontSize = 17.sp) }
        items(sessions, key = { it.id }) { s ->
            FcCard(Modifier.fillMaxWidth(), onClick = { nav.navigate(Routes.summary(s.id, fresh = false)) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(s.planName + when { s.isDeload -> " · " + stringResource(R.string.deload_label); s.comeback > 0 -> " · " + stringResource(R.string.comeback_label); else -> "" }, color = c.text, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                        Text(DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(s.startedAt)), color = c.textDim)
                    }
                    Text(Fmt.duration(s.activeMillis), color = c.accent, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/** Reiter Körper: Gewicht · Maße · (Schritte, wenn Health Connect freigegeben). */
@Composable
private fun BodyContent(modifier: Modifier) {
    val settings = LocalSettings.current
    val steps = settings.on(Feature.HC_READ_STEPS)
    var sub by rememberSaveable { mutableIntStateOf(0) }
    val labels = listOfNotNull(stringResource(R.string.weight), stringResource(R.string.measurements), if (steps) stringResource(R.string.steps) else null)
    if (sub >= labels.size) sub = 0
    Column(modifier) {
        SegmentTabs(labels, sub, Modifier.padding(horizontal = Dim.pad)) { sub = it }
        when (sub) {
            0 -> BodyweightContent(Modifier.weight(1f))
            1 -> MeasurementsContent(Modifier.weight(1f))
            else -> LockedLazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(Dim.pad)) { item { StepsCard() } }
        }
    }
}

@Composable
private fun BodyweightContent(modifier: Modifier) {
    val c = Fc.colors
    val container = LocalContainer.current
    val settings = LocalSettings.current
    val lang = settings.language
    val scope = rememberCoroutineScope()
    val entries by container.repo.dao.bodyweight().collectAsStateWithLifecycle(initialValue = emptyList())
    var add by remember { mutableStateOf(false) }
    var targetDlg by remember { mutableStateOf(false) }
    var weekly by rememberSaveable { mutableIntStateOf(0) }
    var range by rememberSaveable { mutableIntStateOf(1) }
    val days = RANGES[range]
    val filtered = if (days == 0) entries else entries.filter { it.dateMs >= now() - TimeUnit.DAYS.toMillis(days.toLong()) }
    val points = if (weekly == 0) filtered.map { ChartPoint(it.dateMs, it.kg) }
    else filtered.groupBy { Streak.weekStart(Instant.ofEpochMilli(it.dateMs).atZone(ZoneId.systemDefault()).toLocalDate()) }
        .map { (_, l) -> ChartPoint(l.first().dateMs, l.map { it.kg }.average()) }.sortedBy { it.x }

    LockedLazyColumn(modifier, contentPadding = PaddingValues(Dim.pad), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            FcCard(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.current_weight), color = c.textDim)
                            Text(entries.lastOrNull()?.let { "${Fmt.num1(it.kg, lang)} kg" } ?: "–", color = c.text, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                        }
                        Column(Modifier.weight(1f).clickable { targetDlg = true }) {
                            Text(stringResource(R.string.target_weight), color = c.accent)
                            Text(settings.targetWeightKg?.let { "${Fmt.num1(it, lang)} kg" } ?: "–", color = c.text, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                        }
                    }
                    if (points.isNotEmpty()) LineChart(points, target = settings.targetWeightKg, yFormat = { Fmt.num1(it, lang) })
                    SegmentTabs(listOf(stringResource(R.string.daily_values), stringResource(R.string.weekly_average)), weekly) { weekly = it }
                    SegmentTabs(listOf("1M", "3M", "6M", "1J", stringResource(R.string.all)), range) { range = it }
                }
            }
        }
        item { PrimaryButton(stringResource(R.string.update_weight)) { add = true } }
        items(entries.reversed(), key = { it.id }) { e ->
            SwipeRow(onRemove = { scope.launch { container.repo.deleteBodyweight(e.id) } }) {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(Dim.fieldRadius)).background(c.card).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(e.dateMs)), color = c.text, modifier = Modifier.weight(1f))
                    Text("${Fmt.num1(e.kg, lang)} kg", color = c.accent, fontWeight = FontWeight.Bold)
                    Icon(Icons.Filled.Delete, null, tint = c.textDim, modifier = Modifier.padding(start = 12.dp).clickable { scope.launch { container.repo.deleteBodyweight(e.id) } })
                }
            }
        }
    }
    if (add) TextInputDialog(stringResource(R.string.update_weight), entries.lastOrNull()?.let { Fmt.num(it.kg, lang) } ?: "", stringResource(R.string.save),
        onConfirm = { t -> NumberParser.parseDouble(t)?.let { kg -> scope.launch { container.repo.addBodyweight(now(), kg) } }; add = false },
        onDismiss = { add = false })
    if (targetDlg) TextInputDialog(stringResource(R.string.target_weight), settings.targetWeightKg?.let { Fmt.num(it, lang) } ?: "", stringResource(R.string.save),
        onConfirm = { t -> scope.launch { container.settings.setTargetWeight(NumberParser.parseDouble(t)) }; targetDlg = false },
        onDismiss = { targetDlg = false })
}
