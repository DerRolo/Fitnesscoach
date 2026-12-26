package de.fitnesscoach.feature.recap

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsBike
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Luggage
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Sailing
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import de.fitnesscoach.R
import de.fitnesscoach.core.designsystem.BarChart
import de.fitnesscoach.core.designsystem.Fc
import de.fitnesscoach.core.designsystem.FcCard
import de.fitnesscoach.core.designsystem.Labels
import de.fitnesscoach.core.designsystem.MuscleMap
import de.fitnesscoach.core.designsystem.PrimaryButton
import de.fitnesscoach.core.designsystem.SegmentTabs
import de.fitnesscoach.core.settings.Feature
import de.fitnesscoach.data.exercisedb.ExerciseCatalog
import de.fitnesscoach.domain.Comparison
import de.fitnesscoach.domain.Recap
import de.fitnesscoach.domain.RecapPeriod
import de.fitnesscoach.domain.RecapResult
import de.fitnesscoach.domain.RecapSession
import de.fitnesscoach.domain.RecapSet
import de.fitnesscoach.feature.nav.LocalContainer
import de.fitnesscoach.feature.nav.LocalSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/**
 * Rückblick als Folien: Monat, Quartal, Halbjahr oder Jahr.
 * Route: recap/{period}/{anchor}, anchor = ISO-Datum (ein Tag im Zeitraum).
 */
@Composable
fun RecapScreen(nav: NavHostController, periodKey: String, anchorIso: String) {
    val c = Fc.colors
    val container = LocalContainer.current
    val settings = LocalSettings.current
    val lang = settings.language
    val locale = if (lang == "de") Locale.GERMANY else Locale.US
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var period by remember { mutableStateOf(RecapPeriod.valueOf(periodKey)) }
    var range by remember { mutableStateOf(Recap.range(period, LocalDate.parse(anchorIso))) }

    val sessions by container.repo.dao.finishedSessions().collectAsStateWithLifecycle(initialValue = emptyList())
    val sets by container.repo.dao.statSets().collectAsStateWithLifecycle(initialValue = emptyList())
    val inputSessions = remember(sessions) { sessions.map { RecapSession(it.id, it.startedAt, it.activeMillis) } }
    val inputSets = remember(sets, settings) {
        sets.filter { settings.on(Feature.COMEBACK_IN_STATS) || it.comeback == 0 }
            .map { RecapSet(it.sessionId, it.startedAt, it.exerciseId, it.reps, it.weightKg) }
    }
    val catalog = container.catalog
    val muscles: (String) -> Pair<List<String>, List<String>> = { id ->
        catalog.get(id)?.let { it.primary to it.secondary } ?: (emptyList<String>() to emptyList())
    }
    val result = remember(range, inputSessions, inputSets) { Recap.compute(range, inputSessions, inputSets, muscles) }
    val previous = remember(range, inputSessions, inputSets) {
        Recap.compute(Recap.shift(period, range, -1), inputSessions, inputSets, muscles)
    }

    val pages = if (result.isEmpty) 1 else 7
    val pagerState = rememberPagerState(pageCount = { pages })
    LaunchedEffect(range) { pagerState.scrollToPage(0) }

    val title = recapTitle(context, period, range, lang)

    Column(Modifier.fillMaxSize().background(c.background).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(pages) { i ->
                    Box(
                        Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp))
                            .background(if (i <= pagerState.currentPage) c.accent else c.card),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.Filled.Close, stringResource(R.string.close), tint = c.text) }
        }

        HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { page ->
            Column(
                Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                when (page) {
                    0 -> IntroSlide(
                        title = title,
                        period = period,
                        empty = result.isEmpty,
                        onPeriod = { p -> period = p; range = Recap.range(p, range.start) },
                        onShift = { dir -> range = Recap.shift(period, range, dir) },
                    )
                    1 -> TrainingsSlide(result, previous, locale)
                    2 -> ThreeNumbersSlide(result, locale)
                    3 -> WeightSlide(result, locale)
                    4 -> TimeSlide(result, locale)
                    5 -> MuscleSlide(result)
                    6 -> TopExercisesSlide(result, catalog, lang)
                }
            }
        }

        if (!result.isEmpty) {
            val card = buildCard(title, result, catalog, lang, locale)
            PrimaryButton(stringResource(R.string.share), Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp), icon = Icons.Filled.Share) {
                scope.launch {
                    val uri = withContext(Dispatchers.IO) { runCatching { RecapImage.save(context, card) }.getOrNull() }
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        putExtra(Intent.EXTRA_TEXT, card.lines.joinToString("\n").ifBlank { card.title })
                        if (uri != null) {
                            type = "image/png"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        } else {
                            type = "text/plain"
                        }
                    }
                    context.startActivity(Intent.createChooser(intent, null))
                }
            }
        }
    }
}

/** Inhalt der Teilen-Karte aus den Zahlen des Zeitraums. */
@Composable
private fun buildCard(title: String, r: RecapResult, catalog: ExerciseCatalog, lang: String, locale: Locale): RecapCard {
    val nf = NumberFormat.getIntegerInstance(locale)
    val lines = mutableListOf<String>()
    r.muscles.firstOrNull()?.let { lines += stringResource(R.string.recap_top_muscle) + " " + Labels.muscle(it.first) }
    r.topExercises.forEach { (id, count) ->
        lines += (catalog.get(id)?.name(lang) ?: id) + " · " + stringResource(R.string.recap_times, count)
    }
    Comparison.best(r.kg)?.let { (cmp, n) -> lines += comparisonText(cmp, n) }
    return RecapCard(
        title = title,
        stats = listOf(
            nf.format(r.trainings.toLong()) to stringResource(R.string.recap_trainings),
            nf.format(r.sets.toLong()) to stringResource(R.string.recap_sets),
            nf.format(r.reps) to stringResource(R.string.recap_reps),
            nf.format(r.kg.toLong()) + " " + stringResource(R.string.unit_kg) to stringResource(R.string.recap_moved),
        ),
        lines = lines,
        footer = stringResource(R.string.recap_footer),
    )
}

@Composable
private fun IntroSlide(
    title: String,
    period: RecapPeriod,
    empty: Boolean,
    onPeriod: (RecapPeriod) -> Unit,
    onShift: (Int) -> Unit,
) {
    val c = Fc.colors
    Text(stringResource(R.string.recap_title), color = c.accent, fontWeight = FontWeight.Bold, fontSize = 20.sp)
    Spacer(Modifier.height(12.dp))
    Text(title, color = c.text, fontWeight = FontWeight.Black, fontSize = 44.sp, textAlign = TextAlign.Center)
    Spacer(Modifier.height(24.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onShift(-1) }) { Icon(Icons.Filled.ChevronLeft, null, tint = c.text) }
        Text(stringResource(R.string.recap_pick_period), color = c.textDim, fontSize = 14.sp)
        IconButton(onClick = { onShift(1) }) { Icon(Icons.Filled.ChevronRight, null, tint = c.text) }
    }
    val labels = listOf(
        stringResource(R.string.period_month), stringResource(R.string.period_quarter),
        stringResource(R.string.period_half), stringResource(R.string.period_year),
    )
    SegmentTabs(labels, RecapPeriod.entries.indexOf(period)) { onPeriod(RecapPeriod.entries[it]) }
    if (empty) {
        Spacer(Modifier.height(32.dp))
        Text(stringResource(R.string.recap_empty), color = c.textDim, textAlign = TextAlign.Center, fontSize = 16.sp)
    }
}

@Composable
private fun TrainingsSlide(r: RecapResult, previous: RecapResult, locale: Locale) {
    val c = Fc.colors
    Text(stringResource(R.string.recap_done), color = c.textDim, fontSize = 22.sp)
    Spacer(Modifier.height(16.dp))
    Text(fmt(r.trainings.toLong(), locale), color = c.text, fontWeight = FontWeight.Black, fontSize = 88.sp, textAlign = TextAlign.Center)
    Text(stringResource(R.string.recap_trainings), color = c.textDim, fontSize = 26.sp)
    Spacer(Modifier.height(24.dp))
    Text(stringResource(R.string.recap_previous, previous.trainings), color = c.textDim, fontSize = 18.sp)
    val delta = r.trainings - previous.trainings
    Text(
        stringResource(R.string.recap_delta, delta),
        color = if (delta >= 0) c.accent else c.danger, fontWeight = FontWeight.Bold, fontSize = 18.sp,
    )
}

@Composable
private fun ThreeNumbersSlide(r: RecapResult, locale: Locale) {
    val c = Fc.colors
    Text(stringResource(R.string.recap_done), color = c.textDim, fontSize = 22.sp)
    Spacer(Modifier.height(24.dp))
    StatLine(fmt(r.exercises.toLong(), locale), stringResource(R.string.recap_exercises), c.text)
    StatLine(fmt(r.sets.toLong(), locale), stringResource(R.string.recap_sets), c.text)
    StatLine(fmt(r.reps, locale), stringResource(R.string.recap_reps), c.accent)
}

@Composable
private fun WeightSlide(r: RecapResult, locale: Locale) {
    val c = Fc.colors
    Text(stringResource(R.string.recap_moved), color = c.textDim, fontSize = 22.sp, textAlign = TextAlign.Center)
    Spacer(Modifier.height(16.dp))
    Text(fmt(r.kg.toLong(), locale), color = c.text, fontWeight = FontWeight.Black, fontSize = 60.sp, textAlign = TextAlign.Center)
    Text(stringResource(R.string.unit_kg), color = c.textDim, fontSize = 22.sp)
    Spacer(Modifier.height(28.dp))
    Comparison.best(r.kg)?.let { (cmp, n) ->
        Text(stringResource(R.string.recap_about), color = c.textDim, fontSize = 18.sp, textAlign = TextAlign.Center)
        Icon(comparisonIcon(cmp), null, tint = c.accent, modifier = Modifier.padding(vertical = 8.dp).height(56.dp))
        Text(comparisonText(cmp, n), color = c.accent, fontWeight = FontWeight.Black, fontSize = 34.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun TimeSlide(r: RecapResult, locale: Locale) {
    val c = Fc.colors
    Text(stringResource(R.string.recap_time_intro), color = c.textDim, fontSize = 22.sp, textAlign = TextAlign.Center)
    Spacer(Modifier.height(8.dp))
    Text(fmt(r.activeMinutes, locale), color = c.text, fontWeight = FontWeight.Black, fontSize = 56.sp)
    Text(stringResource(R.string.recap_minutes), color = c.textDim, fontSize = 22.sp)
    Spacer(Modifier.height(20.dp))
    val best = r.trainingsPerWeekday.indices.maxByOrNull { r.trainingsPerWeekday[it] }
    if (best != null && r.trainingsPerWeekday[best] > 0) {
        Text(stringResource(R.string.recap_favourite_day), color = c.textDim, fontSize = 18.sp)
        val name = DayOfWeek.of(best + 1).getDisplayName(TextStyle.FULL, locale)
        Text(name, color = c.accent, fontWeight = FontWeight.Black, fontSize = 30.sp)
    }
    Spacer(Modifier.height(16.dp))
    BarChart(
        values = r.trainingsPerWeekday.map { it.toDouble() },
        labels = DayOfWeek.entries.map { it.getDisplayName(TextStyle.SHORT, locale) },
        valueFormat = { "%.0f".format(it) },
    )
}

@Composable
private fun MuscleSlide(r: RecapResult) {
    val c = Fc.colors
    val top = r.muscles.firstOrNull()?.first
    Text(stringResource(R.string.recap_muscle_count, r.muscles.size), color = c.textDim, fontSize = 22.sp, textAlign = TextAlign.Center)
    Spacer(Modifier.height(12.dp))
    MuscleMap(
        target = listOfNotNull(top),
        helper = r.muscles.drop(1).map { it.first },
        modifier = Modifier.fillMaxWidth().height(260.dp),
    )
    Spacer(Modifier.height(8.dp))
    if (top != null) {
        Text(stringResource(R.string.recap_top_muscle), color = c.textDim, fontSize = 18.sp)
        Text(Labels.muscle(top), color = c.accent, fontWeight = FontWeight.Black, fontSize = 30.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun TopExercisesSlide(r: RecapResult, catalog: ExerciseCatalog, lang: String) {
    val c = Fc.colors
    Text(stringResource(R.string.recap_top_exercises), color = c.textDim, fontSize = 22.sp, textAlign = TextAlign.Center)
    Spacer(Modifier.height(16.dp))
    r.topExercises.forEach { (id, count) ->
        FcCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    catalog.get(id)?.name(lang) ?: id,
                    color = c.text, fontWeight = FontWeight.SemiBold, fontSize = 18.sp,
                    modifier = Modifier.weight(1f),
                )
                Text(stringResource(R.string.recap_times, count), color = c.accent, fontWeight = FontWeight.Black, fontSize = 18.sp)
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun StatLine(number: String, label: String, color: Color) {
    val c = Fc.colors
    Text(number, color = color, fontWeight = FontWeight.Black, fontSize = 56.sp)
    Text(label, color = c.textDim, fontSize = 20.sp)
    Spacer(Modifier.height(16.dp))
}

/** „3 Blauwale“, „19 Hunde“ … passend zum Objekt. */
@Composable
private fun comparisonText(cmp: Comparison, n: Int): String = when (cmp) {
    Comparison.DOG -> stringResource(R.string.cmp_dog, n)
    Comparison.SUITCASE -> stringResource(R.string.cmp_suitcase, n)
    Comparison.BIKE -> stringResource(R.string.cmp_bike, n)
    Comparison.PIANO -> stringResource(R.string.cmp_piano, n)
    Comparison.HORSE -> stringResource(R.string.cmp_horse, n)
    Comparison.CAR -> stringResource(R.string.cmp_car, n)
    Comparison.BUS -> stringResource(R.string.cmp_bus, n)
    Comparison.TRUCK -> stringResource(R.string.cmp_truck, n)
    Comparison.ELEPHANT -> stringResource(R.string.cmp_elephant, n)
    Comparison.PLANE -> stringResource(R.string.cmp_plane, n)
    Comparison.WHALE -> stringResource(R.string.cmp_whale, n)
}

private fun comparisonIcon(cmp: Comparison): ImageVector = when (cmp) {
    Comparison.DOG, Comparison.HORSE, Comparison.ELEPHANT -> Icons.Filled.Pets
    Comparison.SUITCASE -> Icons.Filled.Luggage
    Comparison.BIKE -> Icons.Filled.DirectionsBike
    Comparison.PIANO -> Icons.Filled.MusicNote
    Comparison.CAR -> Icons.Filled.DirectionsCar
    Comparison.BUS -> Icons.Filled.DirectionsBus
    Comparison.TRUCK -> Icons.Filled.LocalShipping
    Comparison.PLANE -> Icons.Filled.Flight
    Comparison.WHALE -> Icons.Filled.Sailing
}

private fun fmt(n: Long, locale: Locale): String = NumberFormat.getIntegerInstance(locale).format(n)
