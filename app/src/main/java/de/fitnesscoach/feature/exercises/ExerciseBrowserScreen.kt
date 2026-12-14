package de.fitnesscoach.feature.exercises

import de.fitnesscoach.core.designsystem.dialogEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import de.fitnesscoach.R
import de.fitnesscoach.core.designsystem.DashedBox
import de.fitnesscoach.core.designsystem.Dim
import de.fitnesscoach.core.designsystem.ExerciseRow
import de.fitnesscoach.core.designsystem.Fc
import de.fitnesscoach.core.designsystem.Labels
import de.fitnesscoach.core.designsystem.MuscleMap
import de.fitnesscoach.core.designsystem.PrimaryButton
import de.fitnesscoach.core.designsystem.ScreenHeader
import de.fitnesscoach.core.designsystem.SecondaryButton
import de.fitnesscoach.core.designsystem.SegmentTabs
import de.fitnesscoach.core.designsystem.bestSide
import de.fitnesscoach.core.ui.LockedLazyColumn
import de.fitnesscoach.data.exercisedb.Exercise
import de.fitnesscoach.data.exercisedb.ExerciseCatalog
import de.fitnesscoach.feature.nav.LocalContainer
import de.fitnesscoach.feature.nav.LocalSettings
import de.fitnesscoach.feature.nav.Routes
import kotlinx.coroutines.launch
import java.text.Normalizer

/** BROWSE = Reiter Übungen; die anderen = Auswahl für Plan/Training (SPEC 5.4). */
enum class PickerMode { BROWSE, PLAN_ADD, PLAN_REPLACE, SESSION_ADD, SESSION_REPLACE, PICK_COMPARE }

private fun norm(s: String): String = Normalizer.normalize(
    s.lowercase().replace("ä", "ae").replace("ö", "oe").replace("ü", "ue").replace("ß", "ss"), Normalizer.Form.NFD,
).replace(Regex("[^a-z0-9 ]"), " ").replace(Regex("\\s+"), " ").trim()

private sealed interface Row2 {
    data class Header(val letter: String) : Row2
    data class Item(val ex: Exercise) : Row2
}

@Composable
fun ExerciseBrowserScreen(nav: NavHostController, mode: PickerMode, target: String) {
    val c = Fc.colors
    val container = LocalContainer.current
    val catalog = container.catalog
    val lang = LocalSettings.current.language
    val all by catalog.all.collectAsStateWithLifecycle()
    val usage by container.repo.dao.exerciseUsage().collectAsStateWithLifecycle(initialValue = emptyList())
    val usageMap = remember(usage) { usage.associate { it.exerciseId to it.cnt } }
    val scope = rememberCoroutineScope()

    var query by rememberSaveable { mutableStateOf("") }
    var muscles by remember { mutableStateOf(setOf<String>()) }
    var equipment by remember { mutableStateOf(setOf<String>()) }
    var filterSheet by remember { mutableStateOf<String?>(null) } // "muscle" | "equipment" | "more"
    var more by remember { mutableStateOf(setOf<String>()) }
    val favorites by container.repo.dao.favorites().collectAsStateWithLifecycle(initialValue = emptyList())
    val favSet = remember(favorites) { favorites.toSet() }
    val settingsNow = LocalSettings.current
    // Ausrüstung von Studio bzw. Plan → als erster Filter gesetzt (SPEC 4.1)
    var ctxStudio by remember { mutableStateOf<de.fitnesscoach.data.db.StudioEntity?>(null) }
    var ctxPlanId by remember { mutableStateOf<String?>(null) }
    var ctxEq by remember { mutableStateOf<Set<String>>(emptySet()) }
    var eqPreset by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(mode, target, settingsNow.activeStudioId) {
        val dao = container.repo.dao
        val planId = when (mode) {
            PickerMode.PLAN_ADD -> target
            PickerMode.PLAN_REPLACE -> dao.planExercise(target)?.planId
            PickerMode.SESSION_ADD -> dao.sessionOnce(target)?.planId
            PickerMode.SESSION_REPLACE -> dao.sessionExercise(target)?.sessionId?.let { dao.sessionOnce(it) }?.planId
            else -> null
        }
        val plan = planId?.let { dao.plan(it) }
        val studio = plan?.let { dao.studio(it.studioId) }
            ?: settingsNow.activeStudioId?.let { dao.studio(it) } ?: dao.studiosOnce().firstOrNull()
        ctxStudio = studio; ctxPlanId = plan?.id
        ctxEq = if (plan != null) container.repo.planEquipment(plan.id) else de.fitnesscoach.data.parseEquipment(studio?.equipment.orEmpty())
        if (!eqPreset) {
            eqPreset = true
            if (ctxEq.isNotEmpty()) equipment = ctxEq + "body only"
        }
    }
    // Übung passt nicht zur Ausrüstung → kurz nachfragen
    var mismatch by remember { mutableStateOf<Exercise?>(null) }
    var showStudioEq by remember { mutableStateOf<Exercise?>(null) }
    val isReplace = mode == PickerMode.PLAN_REPLACE || mode == PickerMode.SESSION_REPLACE
    var similarTab by rememberSaveable { mutableStateOf(if (isReplace) 0 else 1) }

    // aktuelle Übung beim Tauschen
    var currentId by remember { mutableStateOf<String?>(null) }
    androidx.compose.runtime.LaunchedEffect(mode, target) {
        currentId = when (mode) {
            PickerMode.PLAN_REPLACE -> container.repo.dao.planExercise(target)?.exerciseId
            PickerMode.SESSION_REPLACE -> container.repo.dao.sessionExercise(target)?.exerciseId
            else -> null
        }
    }
    val current = currentId?.let { catalog.get(it) }

    val filtered = remember(all, query, muscles, equipment, more, favSet, similarTab, current, lang, usageMap) {
        val q = norm(query)
        var list = all.filter { e ->
            (q.isEmpty() || norm(e.nameDe).contains(q) || norm(e.nameEn).contains(q)) &&
                (muscles.isEmpty() || e.primary.any { it in muscles }) &&
                (equipment.isEmpty() || (e.equipment ?: "other") in equipment) &&
                ("fav" !in more || e.id in favSet) &&
                ("custom" !in more || e.custom) &&
                ("compound" !in more || e.mechanic == "compound") &&
                ("isolation" !in more || e.mechanic == "isolation") &&
                ("beginner" !in more || e.level == "beginner") &&
                ("strength" !in more || e.category == "strength" || e.category == "powerlifting") &&
                ("stretching" !in more || e.category == "stretching")
        }
        if ("fav_first" in more) list = list.sortedByDescending { it.id in favSet }
        if (isReplace && similarTab == 0 && current != null) {
            val target1 = current.primary.toSet()
            list = list.filter { it.id != current.id && it.primary.any { p -> p in target1 } }
                .sortedWith(compareByDescending<Exercise> { e -> e.primary.count { it in target1 } }
                    .thenByDescending { usageMap[it.id] ?: 0 }
                    .thenBy { it.name(lang) })
        } else {
            list = list.sortedBy { norm(it.name(lang)) }
        }
        list
    }
    val rows: List<Row2> = remember(filtered, similarTab) {
        if (isReplace && similarTab == 0) filtered.map { Row2.Item(it) }
        else buildList {
            var last = ""
            filtered.forEach { e ->
                val l = e.name(lang).firstOrNull()?.uppercaseChar()?.toString() ?: "#"
                val letter = if (l.first().isLetter()) l else "#"
                if (letter != last) { add(Row2.Header(letter)); last = letter }
                add(Row2.Item(e))
            }
        }
    }

    fun pick(e: Exercise, checked: Boolean = false) {
        val forPlan = mode == PickerMode.PLAN_ADD || mode == PickerMode.PLAN_REPLACE
        if (forPlan && !checked && !de.fitnesscoach.data.fitsEquipment(e.equipment, ctxEq)) { mismatch = e; return }
        scope.launch {
            val repo = container.repo
            when (mode) {
                PickerMode.BROWSE -> { nav.navigate(Routes.info(e.id)); return@launch }
                PickerMode.PLAN_ADD -> repo.addExerciseToPlan(target, e.id)
                PickerMode.PLAN_REPLACE -> repo.replacePlanExercise(target, e.id)
                PickerMode.SESSION_ADD -> repo.addExerciseToSession(target, e.id)
                PickerMode.SESSION_REPLACE -> repo.replaceSessionExercise(target, e.id)
                PickerMode.PICK_COMPARE -> nav.previousBackStackEntry?.savedStateHandle?.set("compareId", e.id)
            }
            nav.popBackStack()
        }
    }

    Column(Modifier.fillMaxSize()) {
        val title = when (mode) {
            PickerMode.BROWSE -> stringResource(R.string.tab_exercises)
            PickerMode.PLAN_ADD, PickerMode.SESSION_ADD -> stringResource(R.string.add_exercise)
            PickerMode.PICK_COMPARE -> stringResource(R.string.compare_exercise)
            else -> stringResource(R.string.swap_exercise)
        }
        val createBtn: @Composable () -> Unit = {
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(c.card).clickable { nav.navigate(Routes.CUSTOM) }
                    .heightIn(min = 52.dp).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Add, null, tint = c.text)
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.create), color = c.text, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
            }
        }
        if (mode == PickerMode.BROWSE) {
            Row(Modifier.fillMaxWidth().padding(horizontal = Dim.pad, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = androidx.compose.material3.MaterialTheme.typography.headlineMedium, color = c.text, modifier = Modifier.weight(1f))
                createBtn()
            }
        } else {
            ScreenHeader(title, onBack = { nav.popBackStack() }) { createBtn() }
        }
        val listState = rememberLazyListState()
        // Beim Runterscrollen klappt der Kopf (Suche, Filter, aktuelle Übung) zu einer schmalen Leiste zusammen.
        val compact by remember { derivedStateOf { listState.firstVisibleItemIndex > 1 } }
        AnimatedVisibility(visible = !compact, enter = expandVertically(), exit = shrinkVertically()) {
            Column {
            if (isReplace) {
                SegmentTabs(
                    listOf(stringResource(R.string.similar_exercises), stringResource(R.string.all_exercises)), similarTab,
                    Modifier.padding(horizontal = Dim.pad),
                ) { similarTab = it }
                Spacer(Modifier.height(8.dp))
            }
            OutlinedTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                placeholder = { Text(stringResource(R.string.search)) },
                shape = RoundedCornerShape(50),
                colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = c.card, focusedContainerColor = c.card, unfocusedBorderColor = c.card),
                modifier = Modifier.fillMaxWidth().padding(horizontal = Dim.pad),
            )
            Row(Modifier.padding(horizontal = Dim.pad, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterPill(stringResource(R.string.muscle) + if (muscles.isNotEmpty()) " (${muscles.size})" else "", muscles.isNotEmpty()) { filterSheet = "muscle" }
                FilterPill(stringResource(R.string.equipment) + if (equipment.isNotEmpty()) " (${equipment.size})" else "", equipment.isNotEmpty()) { filterSheet = "equipment" }
                FilterPill(stringResource(R.string.more_filters) + if (more.isNotEmpty()) " (${more.size})" else "", more.isNotEmpty()) { filterSheet = "more" }
            }
            if (current != null) {
                DashedBox(Modifier.padding(horizontal = Dim.pad)) {
                    ExerciseRow(current, catalog, lang, imageSize = 64.dp)
                }
                Spacer(Modifier.height(6.dp))
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = Dim.pad, vertical = 4.dp)) {
                if (current != null) Text(stringResource(R.string.swap_with), color = c.text, fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.weight(1f))
                else Spacer(Modifier.weight(1f))
                Text(stringResource(R.string.n_exercises_total, filtered.size), color = c.textDim, fontWeight = FontWeight.SemiBold)
            }
            }
        }
        AnimatedVisibility(visible = compact, enter = expandVertically(), exit = shrinkVertically()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = Dim.pad, vertical = 6.dp).clip(RoundedCornerShape(50)).background(c.card)
                    .clickable { scope.launch { listState.animateScrollToItem(0) } }.heightIn(min = 48.dp).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Search, null, tint = c.textDim)
                Spacer(Modifier.width(10.dp))
                Text(
                    query.ifBlank { current?.name(lang) ?: stringResource(R.string.search) }, color = c.text, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                val n = muscles.size + equipment.size + more.size
                if (n > 0) Text("⚙ $n", color = c.accent, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.n_exercises_total, filtered.size), color = c.textDim, fontSize = 14.sp)
            }
        }
        LockedLazyColumn(
            state = listState, modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = Dim.pad, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
            bubble = { idx ->
                when (val r = rows.getOrNull(idx)) {
                    is Row2.Header -> r.letter
                    is Row2.Item -> r.ex.name(lang).take(1).uppercase()
                    null -> null
                }
            },
        ) {
            items(rows, key = { r -> when (r) { is Row2.Header -> "h_" + r.letter; is Row2.Item -> r.ex.id } }) { r ->
                when (r) {
                    is Row2.Header -> Text(r.letter, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = c.text, modifier = Modifier.padding(start = 8.dp, top = 8.dp))
                    is Row2.Item -> ExerciseRow(
                        r.ex, catalog, lang, imageSize = 72.dp,
                        trailing = {
                            if (r.ex.id in favSet) Text("★", color = c.accent, fontSize = 20.sp, modifier = Modifier.padding(end = 6.dp))
                            usageMap[r.ex.id]?.let { Text("$it", color = c.textDim, fontSize = 18.sp, modifier = Modifier.padding(end = 8.dp)) }
                        },
                        onClick = { pick(r.ex) },
                    )
                }
            }
        }
    }

    mismatch?.let { e ->
        EquipmentMismatch(
            e, ctxStudio,
            onAdopt = {
                mismatch = null
                scope.launch {
                    ctxStudio?.let { container.repo.addEquipment(it.id, ctxPlanId, e.equipment ?: "other") }
                    pick(e, checked = true)
                }
            },
            onView = { mismatch = null; showStudioEq = e },
            onContinue = { mismatch = null; pick(e, checked = true) },
            onDismiss = { mismatch = null },
        )
    }
    showStudioEq?.let { e ->
        val st = ctxStudio
        if (st != null) de.fitnesscoach.feature.home.StudioEquipmentDialog(
            st,
            onSave = { eq, steps ->
                showStudioEq = null
                scope.launch {
                    container.repo.updateStudio(st.id) { it.copy(equipment = eq.sorted().joinToString(","), steps = de.fitnesscoach.domain.TrainingMath.formatSteps(steps)) }
                    ctxEq = ctxPlanId?.let { container.repo.planEquipment(it) } ?: eq
                    if (de.fitnesscoach.data.fitsEquipment(e.equipment, ctxEq)) pick(e, checked = true)
                }
            },
            onDismiss = { showStudioEq = null },
        ) else showStudioEq = null
    }
    when (filterSheet) {
        "muscle" -> FilterGridSheet(
            title = stringResource(R.string.muscle), keys = ExerciseCatalog.MUSCLES, selected = muscles,
            label = { Labels.muscle(it) },
            icon = { k -> MuscleMap(listOf(k), emptyList(), Modifier.size(44.dp, 64.dp), sides = listOf(bestSide(listOf(k)))) },
            onApply = { muscles = it; filterSheet = null }, onDismiss = { filterSheet = null },
        )
        "equipment" -> FilterGridSheet(
            title = stringResource(R.string.equipment), keys = ExerciseCatalog.EQUIPMENT, selected = equipment,
            label = { Labels.equipment(it) }, icon = { k -> EquipmentIcon(k) },
            onApply = { equipment = it; filterSheet = null }, onDismiss = { filterSheet = null },
        )
        "more" -> FilterGridSheet(
            title = stringResource(R.string.more_filters),
            keys = listOf("fav", "custom", "compound", "isolation", "beginner", "strength", "stretching"),
            selected = more,
            label = { k ->
                stringResource(when (k) {
                    "fav" -> R.string.favorites; "custom" -> R.string.custom_exercises; "studio" -> R.string.in_my_studio
                    "compound" -> R.string.compound; "isolation" -> R.string.isolation; "beginner" -> R.string.level_beginner
                    "strength" -> R.string.cat_strength; else -> R.string.cat_stretching
                })
            },
            icon = { k -> Text(when (k) { "fav" -> "★"; "custom" -> "✎"; "studio" -> "⌂"; "compound" -> "⧉"; "isolation" -> "◎"; "beginner" -> "①"; "strength" -> "▲"; else -> "∿" }, fontSize = 30.sp, color = c.accent) },
            onApply = { more = it; filterSheet = null }, onDismiss = { filterSheet = null },
        )
    }
}

@Composable
private fun EquipmentMismatch(
    e: Exercise, studio: de.fitnesscoach.data.db.StudioEntity?, onAdopt: () -> Unit, onView: () -> Unit, onContinue: () -> Unit, onDismiss: () -> Unit,
) {
    val c = Fc.colors
    // Antippen daneben / Zurück = abbrechen (nichts hinzufügen)
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss, containerColor = c.raised, modifier = Modifier.dialogEdge(),
        title = { Text(stringResource(R.string.eq_mismatch_title), fontWeight = FontWeight.Bold) },
        text = { Text(stringResource(R.string.eq_mismatch_text, Labels.equipment(e.equipment), studio?.name ?: "")) },
        confirmButton = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                androidx.compose.material3.Button(
                    onClick = onAdopt, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                ) { Text(stringResource(R.string.eq_adopt), fontSize = 17.sp, fontWeight = FontWeight.Bold) }
                androidx.compose.material3.Button(
                    onClick = onView, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = c.field, contentColor = c.text),
                ) { Text(stringResource(R.string.eq_view), fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
                androidx.compose.material3.TextButton(onClick = onContinue, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Text(stringResource(R.string.eq_continue), fontSize = 17.sp)
                }
            }
        },
    )
}

@Composable
private fun FilterPill(text: String, active: Boolean, onClick: () -> Unit) {
    val c = Fc.colors
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(if (active) c.accent else c.card)
            .border(1.dp, c.hairline, RoundedCornerShape(50)).clickable(onClick = onClick).heightIn(min = 48.dp).padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, color = if (active) c.onAccent else c.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
        Icon(Icons.Filled.ArrowDropDown, null, tint = if (active) c.onAccent else c.text)
    }
}

/** Bild-Filter-Raster: große Kacheln, Mehrfachauswahl, unten Entfernen/Anwenden. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterGridSheet(
    title: String, keys: List<String>, selected: Set<String>,
    label: @Composable (String) -> String, icon: @Composable (String) -> Unit,
    onApply: (Set<String>) -> Unit, onDismiss: () -> Unit,
) {
    val c = Fc.colors
    var sel by remember { mutableStateOf(selected) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = c.background) {
        Column(Modifier.padding(horizontal = Dim.pad).padding(bottom = 24.dp)) {
            Text(title, style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = c.text)
            Spacer(Modifier.height(12.dp))
            keys.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { k ->
                        val on = k in sel
                        Row(
                            Modifier.weight(1f).heightIn(min = 76.dp).clip(RoundedCornerShape(Dim.fieldRadius))
                                .background(if (on) c.accent.copy(alpha = 0.25f) else c.card)
                                .border(2.dp, if (on) c.accent else c.card, RoundedCornerShape(Dim.fieldRadius))
                                .clickable { sel = if (on) sel - k else sel + k }.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) { icon(k) }
                            Spacer(Modifier.width(10.dp))
                            Text(label(k), color = c.text, fontWeight = FontWeight.Bold, fontSize = 16.sp, textAlign = TextAlign.Start)
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton(stringResource(R.string.remove_filter), Modifier.weight(1f)) { onApply(emptySet()) }
                Box(Modifier.weight(1f)) { PrimaryButton(stringResource(R.string.apply)) { onApply(sel) } }
            }
        }
    }
}
