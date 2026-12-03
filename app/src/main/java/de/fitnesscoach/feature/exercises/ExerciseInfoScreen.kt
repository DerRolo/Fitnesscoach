package de.fitnesscoach.feature.exercises

import androidx.compose.foundation.background
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import de.fitnesscoach.R
import de.fitnesscoach.core.designsystem.ChipTone
import de.fitnesscoach.core.designsystem.Dim
import de.fitnesscoach.core.designsystem.ExerciseImage
import de.fitnesscoach.core.designsystem.ExerciseRow
import de.fitnesscoach.core.designsystem.Fc
import de.fitnesscoach.core.designsystem.Labels
import de.fitnesscoach.core.designsystem.MuscleMap
import de.fitnesscoach.core.designsystem.ScreenHeader
import de.fitnesscoach.core.designsystem.SectionTitle
import de.fitnesscoach.core.designsystem.SegmentTabs
import de.fitnesscoach.core.designsystem.StatusChip
import de.fitnesscoach.core.designsystem.bestSide
import de.fitnesscoach.core.ui.LockedLazyColumn
import de.fitnesscoach.feature.nav.LocalContainer
import de.fitnesscoach.feature.nav.LocalSettings

/** Übungsinfo mit Reitern Info / Ausführung / Muskulatur (SPEC 6). */
@Composable
fun ExerciseInfoScreen(nav: NavHostController, exerciseId: String, startTab: Int) {
    val c = Fc.colors
    val container = LocalContainer.current
    val lang = LocalSettings.current.language
    val all by container.catalog.all.collectAsStateWithLifecycle()
    val ex = all.firstOrNull { it.id == exerciseId }
    var tab by rememberSaveable { mutableIntStateOf(startTab.coerceIn(0, 2)) }

    Column(Modifier.fillMaxSize()) {
        val favs by container.repo.dao.favorites().collectAsStateWithLifecycle(initialValue = emptyList())
        val isFav = exerciseId in favs
        val scope = androidx.compose.runtime.rememberCoroutineScope()
        ScreenHeader(stringResource(R.string.exercise_info), onBack = { nav.popBackStack() }) {
            if (ex?.custom == true) androidx.compose.material3.IconButton(onClick = { nav.navigate(de.fitnesscoach.feature.nav.Routes.customEdit(exerciseId)) }) {
                androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Filled.Edit, stringResource(R.string.edit), tint = c.text)
            }
            androidx.compose.material3.IconButton(onClick = { nav.navigate(de.fitnesscoach.feature.nav.Routes.progressExercise(exerciseId)) }) {
                androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Filled.ShowChart, stringResource(R.string.progress_chart), tint = c.text)
            }
            androidx.compose.material3.IconButton(onClick = { scope.launch { container.repo.toggleFavorite(exerciseId, !isFav) } }) {
                androidx.compose.material3.Icon(
                    if (isFav) androidx.compose.material.icons.Icons.Filled.Star else androidx.compose.material.icons.Icons.Filled.StarBorder,
                    stringResource(R.string.favorites), tint = if (isFav) c.accent else c.text,
                )
            }
        }
        if (ex == null) return@Column
        ExerciseRow(ex, container.catalog, lang, Modifier.padding(horizontal = Dim.pad), imageSize = 80.dp)
        Spacer(Modifier.height(10.dp))
        SegmentTabs(
            listOf(stringResource(R.string.info), stringResource(R.string.execution), stringResource(R.string.musculature)), tab,
            Modifier.padding(horizontal = Dim.pad),
        ) { tab = it }
        Spacer(Modifier.height(10.dp))
        when (tab) {
            0 -> LockedLazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(Dim.pad), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(Dim.cardRadius)).background(c.card).padding(Dim.pad), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        InfoLine(stringResource(R.string.difficulty)) { StatusChip(stringResource(Labels.levelRes(ex.level)), ChipTone.ACCENT) }
                        InfoLine(stringResource(R.string.mechanic)) {
                            StatusChip(stringResource(when (ex.mechanic) { "compound" -> R.string.compound; "isolation" -> R.string.isolation; else -> R.string.unknown }), ChipTone.NEUTRAL)
                        }
                        InfoLine(stringResource(R.string.force)) {
                            StatusChip(stringResource(when (ex.force) { "push" -> R.string.force_push; "pull" -> R.string.force_pull; "static" -> R.string.force_static; else -> R.string.unknown }), ChipTone.NEUTRAL)
                        }
                        InfoLine(stringResource(R.string.category)) { StatusChip(stringResource(Labels.categoryRes(ex.category)), ChipTone.NEUTRAL) }
                    }
                }
                item {
                    SectionTitle(stringResource(R.string.equipment))
                    Row(
                        Modifier.clip(RoundedCornerShape(Dim.fieldRadius)).background(c.card).padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(64.dp)) { EquipmentIcon(ex.equipment ?: "other") }
                        Spacer(Modifier.width(14.dp))
                        Text(Labels.equipment(ex.equipment), color = c.text, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                    }
                }
            }
            1 -> LockedLazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(Dim.pad), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    ExerciseImage(ex, container.catalog, Modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(Dim.cardRadius)), animate = true, contentScale = ContentScale.Fit, forcePhoto = true)
                }
                val steps = ex.instructions(lang)
                if (lang == "de" && ex.instructionsDe.isEmpty() && steps.isNotEmpty()) item {
                    Text(stringResource(R.string.instructions_english_only), color = c.textDim, fontSize = 14.sp)
                }
                itemsIndexed(steps) { i, s ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(Dim.fieldRadius)).background(c.card).padding(14.dp)) {
                        Box(Modifier.size(32.dp).clip(CircleShape).background(c.accent), contentAlignment = Alignment.Center) {
                            Text("${i + 1}", color = c.onAccent, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(s, color = c.text, fontSize = 17.sp)
                    }
                }
            }
            else -> LockedLazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(Dim.pad), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item { MuscleMap(ex.primary, ex.secondary, Modifier.fillMaxWidth().heightIn(max = 380.dp)) }
                item { SectionTitle(stringResource(R.string.target_muscles)) }
                item { MuscleChips(ex.primary, true) }
                if (ex.secondary.isNotEmpty()) {
                    item { SectionTitle(stringResource(R.string.helper_muscles)) }
                    item { MuscleChips(ex.secondary, false) }
                }
            }
        }
    }
}

@Composable
private fun InfoLine(label: String, value: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Fc.colors.text, fontSize = 18.sp, modifier = Modifier.weight(1f))
        value()
    }
}

@Composable
private fun MuscleChips(keys: List<String>, target: Boolean) {
    val c = Fc.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        keys.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { k ->
                    Row(
                        Modifier.clip(RoundedCornerShape(50)).background(c.card).padding(end = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(52.dp).clip(CircleShape).background(c.field).padding(4.dp)) {
                            MuscleMap(if (target) listOf(k) else emptyList(), if (target) emptyList() else listOf(k), Modifier.fillMaxSize(), sides = listOf(bestSide(listOf(k))))
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(Labels.muscle(k), color = c.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
