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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import de.fitnesscoach.domain.Recap
import de.fitnesscoach.domain.RecapPeriod
import de.fitnesscoach.domain.RecapRange
import de.fitnesscoach.domain.RecapResult
import de.fitnesscoach.domain.RecapSession
import de.fitnesscoach.domain.RecapSet
import de.fitnesscoach.feature.nav.LocalContainer
import de.fitnesscoach.feature.nav.LocalSettings
import de.fitnesscoach.data.exercisedb.ExerciseCatalog
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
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

    var period by remember { mutableStateOf(RecapPeriod.valueOf(periodKey)) }
    var range by remember { mutableStateOf(Recap.range(period, LocalDate.parse(anchorIso))) }

    val sessions by container.repo.dao.finishedSessions().collectAsStateWithLifecycle(initialValue = emptyList())
    val sets by container.repo.dao.statSets().collectAsStateWithLifecycle(initialValue = emptyList())
    val result = remember(range, sessions, sets, lang) {
        Recap.compute(
            range = range,
            sessions = sessions.map { RecapSession(it.id, it.startedAt, it.activeMillis) },
            sets = sets
                .filter { settings.on(Feature.COMEBACK_IN_STATS) || it.comeback == 0 }
                .map { RecapSet(it.sessionId, it.startedAt, it.exerciseId, it.reps, it.weightKg) },
            muscles = { id -> container.catalog.get(id)?.let { it.primary to it.secondary } ?: (emptyList<String>() to emptyList()) },
        )
    }

    val pages = if (result.isEmpty) 1 else 7
    val pagerState = rememberPagerState(pageCount = { pages })
    LaunchedEffect(range) { pagerState.scrollToPage(0) }

    val title = periodTitle(period, range, locale)
    val shareText = stringResource(
        R.string.recap_share_text, title, result.trainings, result.sets,
        NumberFormat.getIntegerInstance(locale).format(result.kg.toLong()),
    )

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
                when {
                    page == 0 -> IntroSlide(
                        title = title,
                        period = period,
                        empty = result.isEmpty,
                        onPeriod = { p -> period = p; range = Recap.range(p, range.start) },
                        onShift = { dir -> range = Recap.shift(period, range, dir) },
                    )
                    page == 1 -> BigNumberSlide(
                        label1 = stringResource(R.string.recap_done),
                        number = fmt(result.trainings.toLong(), locale),
                        label2 = stringResource(R.string.recap_trainings),
                    )
                    page == 2 -> ThreeNumbersSlide(result, locale)
                    page == 3 -> WeightSlide(result, locale)
                    page == 4 -> TimeSlide(result, locale)
                    page == 5 -> MuscleSlide(result)
                    page == 6 -> TopExercisesSlide(result, container.catalog, lang)
                }
            }
        }

        if (!result.isEmpty) {
            PrimaryButton(stringResource(R.string.share), Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp), icon = Icons.Filled.Share) {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, shareText)
                }
                context.startActivity(Intent.createChooser(intent, null))
            }
        }
    }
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
private fun BigNumberSlide(label1: String, number: String, label2: String) {
    val c = Fc.colors
    Text(label1, color = c.textDim, fontSize = 22.sp, textAlign = TextAlign.Center)
    Spacer(Modifier.height(16.dp))
    Text(number, color = c.text, fontWeight = FontWeight.Black, fontSize = 88.sp, textAlign = TextAlign.Center)
    Text(label2, color = c.textDim, fontSize = 26.sp, textAlign = TextAlign.Center)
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
    Text(stringResource(R.string.recap_about), color = c.textDim, fontSize = 18.sp, textAlign = TextAlign.Center)
    Text(fmt(r.elephants.toLong(), locale), color = c.accent, fontWeight = FontWeight.Black, fontSize = 60.sp)
    Text(stringResource(R.string.recap_elephants), color = c.textDim, fontSize = 22.sp)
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
private fun StatLine(number: String, label: String, color: androidx.compose.ui.graphics.Color) {
    val c = Fc.colors
    Text(number, color = color, fontWeight = FontWeight.Black, fontSize = 56.sp)
    Text(label, color = c.textDim, fontSize = 20.sp)
    Spacer(Modifier.height(16.dp))
}

private fun fmt(n: Long, locale: Locale): String = NumberFormat.getIntegerInstance(locale).format(n)

@Composable
private fun periodTitle(period: RecapPeriod, r: RecapRange, locale: Locale): String = when (period) {
    RecapPeriod.MONTH -> r.start.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale))
    RecapPeriod.QUARTER -> stringResource(R.string.recap_quarter, (r.start.monthValue - 1) / 3 + 1, r.start.year)
    RecapPeriod.HALF -> stringResource(R.string.recap_half, (r.start.monthValue - 1) / 6 + 1, r.start.year)
    RecapPeriod.YEAR -> r.start.year.toString()
}
