package de.fitnesscoach.feature.workout

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import de.fitnesscoach.domain.TrainingMath
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import de.fitnesscoach.R
import de.fitnesscoach.core.designsystem.ActionChip
import de.fitnesscoach.core.designsystem.ActionSheet
import de.fitnesscoach.core.designsystem.ChipBar
import de.fitnesscoach.core.designsystem.Dim
import de.fitnesscoach.core.designsystem.ExerciseImage
import de.fitnesscoach.core.designsystem.Fc
import de.fitnesscoach.core.designsystem.Labels
import de.fitnesscoach.core.designsystem.SheetAction
import de.fitnesscoach.core.designsystem.SmallBadge
import de.fitnesscoach.core.designsystem.TextInputDialog
import de.fitnesscoach.core.settings.Feature
import de.fitnesscoach.core.settings.SettingCategory
import de.fitnesscoach.core.ui.LockedLazyColumn
import de.fitnesscoach.core.ui.SwipeRow
import de.fitnesscoach.core.ui.guarded
import de.fitnesscoach.core.util.Fmt
import de.fitnesscoach.core.util.NumberParser
import de.fitnesscoach.core.util.Units
import de.fitnesscoach.data.db.HistorySet
import de.fitnesscoach.data.db.SetEntity
import de.fitnesscoach.feature.common.RestPill
import de.fitnesscoach.feature.common.StepperDialog
import de.fitnesscoach.feature.common.StepperSpec
import de.fitnesscoach.feature.common.ticker
import de.fitnesscoach.feature.exercises.PickerMode
import de.fitnesscoach.feature.nav.LocalContainer
import de.fitnesscoach.feature.nav.LocalSettings
import de.fitnesscoach.feature.nav.Routes
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

/** Ebene 2: eine Übung pro Seite, wischen = nächste/vorige Übung (SPEC 5.1). */
@Composable
fun ExerciseScreen(nav: NavHostController, sessionId: String, startSeId: String) {
    val container = LocalContainer.current
    val vm: WorkoutViewModel = viewModel(key = "w_$sessionId") { WorkoutViewModel(container, sessionId) }
    val st by vm.state.collectAsStateWithLifecycle()
    val c = Fc.colors
    val settings = LocalSettings.current
    KeepScreenOn(settings.on(Feature.KEEP_SCREEN_ON))
    if (!st.loaded) return
    val items = st.items
    if (items.isEmpty()) { LaunchedEffect(Unit) { nav.popBackStack() }; return }
    val session = st.session ?: return

    val startIdx = items.indexOfFirst { it.se.id == startSeId }.coerceAtLeast(0)
    val pager = rememberPagerState(initialPage = startIdx) { items.size }
    val scope = rememberCoroutineScope()
    var quickSettings by remember { mutableStateOf(false) }
    val current = items.getOrNull(pager.currentPage)

    Column(Modifier.fillMaxSize()) {
        // ---------- Kopf ----------
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp).clip(CircleShape).background(c.card).clickable { nav.popBackStack() }, contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), tint = c.text)
            }
            Spacer(Modifier.width(12.dp))
            val finished = session.status == de.fitnesscoach.data.db.SessionStatus.FINISHED
            val t = ticker(1000)
            Text(
                if (finished) DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(session.startedAt)) else Fmt.duration(session.elapsed(t)),
                fontSize = 22.sp, color = c.textDim, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f),
            )
            if (!finished) RestPill(current?.se?.restSec ?: 90)
            IconButton(onClick = { quickSettings = true }, modifier = Modifier.size(52.dp)) {
                Icon(Icons.Filled.Settings, stringResource(R.string.training_settings), tint = c.text)
            }
        }
        // ---------- Miniaturleiste ----------
        val thumbState = rememberLazyListState()
        LaunchedEffect(pager.currentPage) { thumbState.animateScrollToItem((pager.currentPage - 1).coerceAtLeast(0)) }
        LazyRow(state = thumbState, contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            itemsIndexed(items, key = { _, it -> it.se.id }) { i, it ->
                val sel = i == pager.currentPage
                Box(
                    Modifier.size(76.dp).clip(RoundedCornerShape(16.dp))
                        .border(if (sel) 3.dp else 1.dp, if (sel) c.text else c.field, RoundedCornerShape(16.dp))
                        .clickable { scope.launch { pager.animateScrollToPage(i) } }
                ) {
                    ExerciseImage(it.exercise, container.catalog, Modifier.fillMaxSize())
                    if (it.done) Box(Modifier.fillMaxSize().background(c.accent.copy(alpha = 0.7f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Check, null, tint = Color.White)
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        HorizontalPager(state = pager, modifier = Modifier.weight(1f), beyondViewportPageCount = 1) { page ->
            items.getOrNull(page)?.let { ExercisePage(nav, vm, it, sessionId) }
        }
    }

    if (quickSettings) QuickTrainingSettings { quickSettings = false }
}

@Composable
private fun ExercisePage(nav: NavHostController, vm: WorkoutViewModel, item: SeUi, sessionId: String) {
    val c = Fc.colors
    val container = LocalContainer.current
    val settings = LocalSettings.current
    val lang = settings.language
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val ex = item.exercise
    val se = item.se
    var collapsed by rememberSaveable(se.id) { mutableStateOf(false) }
    var rirFor by remember { mutableStateOf<SetEntity?>(null) }
    var repDialog by remember { mutableStateOf(false) }
    var restDialog by remember { mutableStateOf(false) }
    var unitSheet by remember { mutableStateOf(false) }
    var hintSheet by remember { mutableStateOf(false) }
    var scaleDialog by remember { mutableStateOf(false) }
    var history by remember { mutableStateOf<List<HistorySet>?>(null) }
    var noteOpen by remember { mutableStateOf(false) }
    var note by remember(se.exerciseId) { mutableStateOf("") }
    var removeAsk by remember { mutableStateOf(false) }
    val studioId = remember { mutableStateOf<String?>(null) }
    LaunchedEffect(se.exerciseId) {
        val s = container.repo.dao.sessionOnce(sessionId)
        studioId.value = s?.studioId
        if (s != null) note = container.repo.note(s.studioId, se.exerciseId)
    }
    val bodyweight = ex?.isBodyweight == true

    LockedLazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Bild
        if (settings.on(Feature.SHOW_IMAGES)) item(key = "img") {
            Box(Modifier.fillMaxWidth().padding(horizontal = Dim.pad)) {
                if (!collapsed) {
                    ExerciseImage(ex, container.catalog, Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(Dim.cardRadius)), animate = true,
                        contentScale = androidx.compose.ui.layout.ContentScale.Fit)
                }
                Box(
                    Modifier.align(if (collapsed) Alignment.CenterEnd else Alignment.TopEnd).padding(8.dp).size(48.dp).clip(CircleShape)
                        .background(c.field).clickable { collapsed = !collapsed },
                    contentAlignment = Alignment.Center,
                ) { Icon(if (collapsed) Icons.Filled.ExpandMore else Icons.Filled.ExpandLess, null, tint = c.text) }
            }
        }
        // Name
        item(key = "name") {
            Row(Modifier.fillMaxWidth().padding(horizontal = Dim.pad), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    if (se.isTest) SmallBadge(stringResource(R.string.test_sets_hint))
                    Text(ex?.name(lang) ?: "?", style = androidx.compose.material3.MaterialTheme.typography.headlineMedium, color = c.text)
                    Text(Labels.equipment(ex?.equipment), fontSize = 20.sp, color = c.textDim, fontWeight = FontWeight.SemiBold)
                }
                Row(
                    Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = guarded { nav.navigate(Routes.info(se.exerciseId, 1)) }).padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.PlayArrow, null, tint = c.accent)
                    Text(stringResource(R.string.how_to), color = c.accent, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
            }
        }
        // Aktions-Chips (feste Reihenfolge, gleich wie Aktionsmenü)
        item(key = "chips") {
            ChipBar {
                ActionChip(null, Icons.Filled.StickyNote2, if (note.isNotBlank()) c.accent else null) { noteOpen = true }
                ActionChip(null, Icons.Filled.Info) { nav.navigate(Routes.info(se.exerciseId)) }
                ActionChip(stringResource(R.string.swap), Icons.Filled.SwapHoriz) { nav.navigate(Routes.picker(PickerMode.SESSION_REPLACE, se.id)) }
                ActionChip(stringResource(R.string.history), Icons.Filled.BarChart) {
                    scope.launch { history = container.repo.dao.historySets(se.exerciseId, sessionId) }
                }
                ActionChip(stringResource(R.string.progress_chart), Icons.Filled.ShowChart) { nav.navigate(Routes.progressExercise(se.exerciseId)) }
                ActionChip(unitLabel(se.inputUnit), Icons.Filled.Scale) { unitSheet = true }
                ActionChip(se.weightHint.ifBlank { stringResource(R.string.weight_hint) }, Icons.Filled.Info, if (se.weightHint.isNotBlank()) c.accent else null) { hintSheet = true }
                ActionChip(stringResource(R.string.rep_range_short), Icons.Filled.Repeat) { repDialog = true }
                ActionChip(Fmt.mmss(se.restSec.toLong()), Icons.Filled.Timer) { restDialog = true }
                ActionChip(stringResource(R.string.warmup), Icons.Filled.LocalFireDepartment) { vm.addWarmup(se.id) }
                ActionChip(stringResource(R.string.remove), Icons.Filled.Delete, c.danger) { removeAsk = true }
            }
        }
        if (note.isNotBlank()) item(key = "note") {
            Text("📝 $note", color = c.textDim, fontSize = 16.sp, modifier = Modifier.padding(horizontal = Dim.pad))
        }
        // Satz-Tabelle
        item(key = "table") {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = Dim.pad).clip(RoundedCornerShape(Dim.cardRadius)).background(c.card).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    HeaderCell("#", Modifier.width(36.dp))
                    HeaderCell(stringResource(R.string.reps_short), Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    HeaderCell(
                        unitLabel(se.inputUnit) + if (bodyweight && se.inputUnit != "LEVEL") "+" else "",
                        Modifier.weight(1.25f),
                        sub = listOfNotNull(
                            if (bodyweight && se.inputUnit != "LEVEL") stringResource(R.string.extra_weight) else null,
                            se.weightHint.takeIf { it.isNotBlank() }?.let { "($it)" },
                        ).joinToString(" ").ifBlank { null },
                    )
                    if (settings.on(Feature.RIR_COLUMN)) HeaderCell(stringResource(R.string.rir), Modifier.width(56.dp))
                    Spacer(Modifier.width(56.dp))
                }
                var workNo = 0
                var warmNo = 0
                item.sets.forEach { s ->
                    val label = if (s.isWarmup) "A${++warmNo}" else "${++workNo}"
                    SwipeRow(onRemove = { vm.removeSet(s.id) }) {
                        SetRow(
                            set = s, label = label, unit = se.inputUnit, lang = lang,
                            showLbs = settings.on(Feature.SHOW_LBS), showRir = settings.on(Feature.RIR_COLUMN),
                            suggested = !s.userEdited && !s.done && !se.isTest && settings.on(Feature.SUGGESTIONS),
                            onReps = { vm.reps(s.id, it) },
                            onWeight = { vm.weight(s.id, it, se.inputUnit) },
                            onRir = { rirFor = s },
                            onToggle = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                vm.toggleDone(s) { if (settings.on(Feature.RIR_AUTO_ASK) && settings.on(Feature.RIR_COLUMN)) rirFor = s }
                            },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    WideButton(Icons.Filled.Remove, Modifier.weight(1f)) { vm.removeLastSet(se.id) }
                    WideButton(Icons.Filled.Add, Modifier.weight(1f)) { vm.addSet(se.id) }
                }
            }
        }
    }

    // ---------- Dialoge ----------
    rirFor?.let { s ->
        RirDialog(current = s.rir, onPick = { vm.rir(s.id, it); rirFor = null }, onDismiss = { rirFor = null })
    }
    if (repDialog) StepperDialog(
        stringResource(R.string.rep_range_short),
        listOf(StepperSpec(stringResource(R.string.reps_min), se.repMin, 1, 50), StepperSpec(stringResource(R.string.reps_max), se.repMax, 1, 50)),
        onConfirm = { vm.repRange(se.id, it[0], it[1]); repDialog = false }, onDismiss = { repDialog = false },
    )
    if (restDialog) StepperDialog(
        stringResource(R.string.rest),
        listOf(StepperSpec(stringResource(R.string.rest), se.restSec, 0, 600, 15) { Fmt.mmss(it.toLong()) }),
        onConfirm = { vm.rest(se.id, it[0]); restDialog = false }, onDismiss = { restDialog = false },
    )
    if (unitSheet) ActionSheet(
        title = stringResource(R.string.unit),
        actions = listOf(
            SheetAction("kg", Icons.Filled.Scale) { vm.unit(se.id, "KG") },
            SheetAction("lbs", Icons.Filled.Scale) { vm.unit(se.id, "LBS") },
            SheetAction(stringResource(R.string.level_unit), Icons.Filled.Tune) { vm.unit(se.id, "LEVEL") },
            SheetAction(stringResource(R.string.edit_levels), Icons.Filled.Tune) { scaleDialog = true },
        ),
        onDismiss = { unitSheet = false },
    )
    if (hintSheet) {
        val presets = listOf(
            "" to stringResource(R.string.hint_none), stringResource(R.string.hint_with_bar) to stringResource(R.string.hint_with_bar),
            stringResource(R.string.hint_without_bar) to stringResource(R.string.hint_without_bar),
            stringResource(R.string.hint_per_side) to stringResource(R.string.hint_per_side),
            stringResource(R.string.hint_per_hand) to stringResource(R.string.hint_per_hand),
        )
        var custom by remember { mutableStateOf(false) }
        if (!custom) ActionSheet(
            title = stringResource(R.string.weight_hint),
            actions = presets.map { (v, l) -> SheetAction(l, Icons.Filled.Info) { vm.weightHint(se.id, v); hintSheet = false } } +
                SheetAction(stringResource(R.string.hint_custom), Icons.Filled.Edit) { custom = true },
            onDismiss = { if (!custom) hintSheet = false },
        ) else TextInputDialog(stringResource(R.string.weight_hint), se.weightHint, stringResource(R.string.save),
            onConfirm = { vm.weightHint(se.id, it); hintSheet = false }, onDismiss = { hintSheet = false })
    }
    if (scaleDialog) studioId.value?.let { sid ->
        LevelScaleDialog(vm, sid, se.exerciseId, se.id, lang) { scaleDialog = false }
    }
    history?.let { h -> HistoryDialog(h, lang, onChart = { history = null; nav.navigate(Routes.progressExercise(se.exerciseId)) }) { history = null } }
    if (noteOpen) TextInputDialog(stringResource(R.string.note), note, stringResource(R.string.save), singleLine = false,
        onConfirm = { t -> note = t; noteOpen = false; studioId.value?.let { sid -> scope.launch { container.repo.saveNote(sid, se.exerciseId, t) } } },
        onDismiss = { noteOpen = false })
    if (removeAsk) de.fitnesscoach.core.designsystem.ConfirmDialog(
        title = stringResource(R.string.remove_exercise_q), text = stringResource(R.string.remove_exercise_text),
        confirm = stringResource(R.string.remove), dismiss = stringResource(R.string.cancel), danger = true,
        onConfirm = { removeAsk = false; scope.launch { vm.remove(se.id) } }, onDismiss = { removeAsk = false },
    )
}

@Composable
private fun HeaderCell(text: String, modifier: Modifier, sub: String? = null) {
    val c = Fc.colors
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text, color = c.textDim, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        if (sub != null) Text(sub, color = c.textDim, fontSize = 12.sp)
    }
}

@Composable
private fun SetRow(
    set: SetEntity, label: String, unit: String, lang: String, showLbs: Boolean, showRir: Boolean, suggested: Boolean,
    onReps: (Int) -> Unit, onWeight: (Double) -> Unit, onRir: () -> Unit, onToggle: () -> Unit,
) {
    val c = Fc.colors
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (set.done) c.accent.copy(alpha = 0.12f) else c.card).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = if (set.isWarmup) c.textDim else c.text, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(36.dp), textAlign = TextAlign.Center)
        NumberCell(set.reps.toString(), decimal = false, highlight = suggested, modifier = Modifier.weight(1f)) { onReps(it.toInt()) }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1.25f), horizontalAlignment = Alignment.CenterHorizontally) {
            NumberCell(Fmt.num(set.rawValue, lang), decimal = unit != "LEVEL", highlight = suggested, modifier = Modifier.fillMaxWidth()) { onWeight(it) }
            val sub = when {
                unit == "LBS" || unit == "LEVEL" -> "= ${Fmt.num(set.weightKg, lang)} kg"
                showLbs && set.weightKg > 0 -> "${Fmt.num(Units.kgToLb(set.weightKg), lang)} lb"
                else -> null
            }
            if (sub != null) Text(sub, color = c.textDim, fontSize = 12.sp)
        }
        if (showRir) {
            Box(Modifier.width(56.dp), contentAlignment = Alignment.Center) {
                val col = rirColor(set.rir)
                Box(
                    Modifier.size(44.dp).clip(CircleShape).background(col ?: c.field).clickable(onClick = guarded(onRir)),
                    contentAlignment = Alignment.Center,
                ) { Text(set.rir?.let { if (it >= 4) "4+" else "$it" } ?: "–", color = if (col != null) Color.Black else c.textDim, fontWeight = FontWeight.Bold, fontSize = 18.sp) }
            }
        }
        Box(Modifier.width(56.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(46.dp).clip(RoundedCornerShape(10.dp))
                    .background(if (set.done) c.accent else Color.Transparent)
                    .border(2.dp, if (set.done) c.accent else c.textDim, RoundedCornerShape(10.dp))
                    .clickable(onClick = guarded(onToggle)),
                contentAlignment = Alignment.Center,
            ) { if (set.done) Icon(Icons.Filled.Check, null, tint = c.onAccent, modifier = Modifier.size(32.dp)) }
        }
    }
}

private fun rirColor(rir: Int?): Color? = when (rir) {
    null -> null
    0 -> Color(0xFFE5737F)
    1 -> Color(0xFFFFB347)
    2 -> Color(0xFFE8E26A)
    3 -> Color(0xFF6EDC8C)
    else -> Color(0xFF22C55E)
}

/** Zahlenfeld: Komma und Punkt erlaubt; beim Fokus wird alles markiert (schnelles Überschreiben). */
@Composable
private fun NumberCell(value: String, decimal: Boolean, highlight: Boolean, modifier: Modifier, onValue: (Double) -> Unit) {
    val c = Fc.colors
    var tfv by remember { mutableStateOf(TextFieldValue(value)) }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(value) { if (!focused) tfv = TextFieldValue(value) }
    BasicTextField(
        value = tfv,
        onValueChange = { nv ->
            tfv = nv
            NumberParser.parseDouble(nv.text)?.let(onValue)
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number, imeAction = ImeAction.Done),
        textStyle = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, color = if (highlight) c.accent else c.text, textAlign = TextAlign.Center),
        cursorBrush = SolidColor(c.accent),
        modifier = modifier.heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp)).background(c.field)
            .onFocusChanged { f ->
                focused = f.isFocused
                if (f.isFocused) tfv = tfv.copy(selection = TextRange(0, tfv.text.length))
            },
        decorationBox = { inner -> Box(Modifier.padding(vertical = 12.dp), contentAlignment = Alignment.Center) { inner() } },
    )
}

@Composable
private fun WideButton(icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier, onClick: () -> Unit) {
    val c = Fc.colors
    Box(
        modifier.heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp)).background(c.accent.copy(alpha = 0.2f)).clickable(onClick = guarded(onClick)),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = c.accent) }
}

@Composable
private fun RirDialog(current: Int?, onPick: (Int?) -> Unit, onDismiss: () -> Unit) {
    val c = Fc.colors
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = c.card,
        title = { Text(stringResource(R.string.rir_question), fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.rir_explain), color = c.textDim)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (0..4).forEach { v ->
                        Box(
                            Modifier.weight(1f).height(60.dp).clip(RoundedCornerShape(14.dp)).background(rirColor(v)!!)
                                .border(if (current == v) 3.dp else 0.dp, c.text, RoundedCornerShape(14.dp))
                                .clickable { onPick(v) },
                            contentAlignment = Alignment.Center,
                        ) { Text(if (v == 4) "4+" else "$v", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 22.sp) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onPick(null) }) { Text(stringResource(R.string.clear)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun HistoryDialog(h: List<HistorySet>, lang: String, onChart: () -> Unit, onDismiss: () -> Unit) {
    val c = Fc.colors
    val groups = h.groupBy { it.sessionId }.values.take(8)
    val e1 = h.groupBy { it.sessionId }.values.reversed().map { g -> g.mapNotNull { TrainingMath.e1rm(it.weightKg, it.reps, it.rir) }.maxOrNull() ?: 0.0 }
    val stagnates = LocalSettings.current.on(Feature.SUG_STAGNATION) && TrainingMath.stagnates(e1)
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = c.card,
        title = { Text(stringResource(R.string.history), fontWeight = FontWeight.Bold) },
        text = {
            if (groups.isEmpty()) Text(stringResource(R.string.no_history), color = c.textDim)
            else Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (stagnates) Text("⚠ " + stringResource(R.string.stagnation_hint), color = c.danger, fontWeight = FontWeight.Bold)
                groups.forEach { g ->
                    Text(DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(g.first().startedAt)), color = c.accent, fontWeight = FontWeight.Bold)
                    Text(g.joinToString("  ·  ") { "${it.reps} × ${Fmt.num(it.weightKg, lang)} kg" }, color = c.text)
                }
            }
        },
        confirmButton = { TextButton(onClick = onChart) { Text(stringResource(R.string.progress_chart)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

@Composable
private fun unitLabel(unit: String): String = when (unit) {
    "LBS" -> "lbs"
    "LEVEL" -> stringResource(R.string.level_unit)
    else -> "kg"
}

/** Gerätestufen einstellen: Tabelle Stufe → kg und/oder lineare Regel (SPEC 9.5). */
@Composable
private fun LevelScaleDialog(vm: WorkoutViewModel, studioId: String, exerciseId: String, seId: String, lang: String, onDismiss: () -> Unit) {
    val c = Fc.colors
    var loaded by remember { mutableStateOf(false) }
    var start by remember { mutableStateOf("0") }
    var step by remember { mutableStateOf("5") }
    val rows = remember { androidx.compose.runtime.mutableStateListOf<Pair<String, String>>() }
    LaunchedEffect(Unit) {
        val sc = vm.scale(studioId, exerciseId)
        start = Fmt.num(sc.startKg, lang); step = Fmt.num(sc.stepKg, lang)
        rows.clear(); rows.addAll(sc.table.toSortedMap().map { it.key.toString() to Fmt.num(it.value, lang) })
        loaded = true
    }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = c.card,
        title = { Text(stringResource(R.string.edit_levels), fontWeight = FontWeight.Bold) },
        text = {
            if (loaded) Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.levels_explain), color = c.textDim, fontSize = 14.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(start, { start = it }, label = { Text(stringResource(R.string.level_start)) }, singleLine = true, modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    OutlinedTextField(step, { step = it }, label = { Text(stringResource(R.string.level_step)) }, singleLine = true, modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                }
                Text(stringResource(R.string.level_table), color = c.text, fontWeight = FontWeight.Bold)
                rows.forEachIndexed { i, (l, kg) ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(l, { rows[i] = it to rows[i].second }, label = { Text(stringResource(R.string.level_unit)) }, singleLine = true,
                            modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                        OutlinedTextField(kg, { rows[i] = rows[i].first to it }, label = { Text("kg") }, singleLine = true,
                            modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                        IconButton(onClick = { rows.removeAt(i) }) { Icon(Icons.Filled.Delete, null, tint = c.danger) }
                    }
                }
                TextButton(onClick = { rows.add(((rows.mapNotNull { it.first.toIntOrNull() }.maxOrNull() ?: 0) + 1).toString() to "") }) {
                    Text("+ " + stringResource(R.string.add_row))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val table = rows.mapNotNull { (l, kg) -> val li = l.trim().toIntOrNull(); val k = NumberParser.parseDouble(kg); if (li != null && k != null) li to k else null }.toMap()
                vm.saveScale(studioId, exerciseId, seId, NumberParser.parseDouble(start) ?: 0.0, NumberParser.parseDouble(step) ?: 5.0, table)
                onDismiss()
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Schnell-Einstellungen im Training (Zahnrad): die Trainings-Schalter aus der Registry. */
@Composable
private fun QuickTrainingSettings(onDismiss: () -> Unit) {
    val c = Fc.colors
    val container = LocalContainer.current
    val settings = LocalSettings.current
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = c.card,
        title = { Text(stringResource(R.string.training_settings), fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Feature.entries.filter { it.category == SettingCategory.TRAINING || it.category == SettingCategory.SOUND }.forEach { f ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(f.title), color = c.text, modifier = Modifier.weight(1f))
                        Switch(
                            checked = settings.on(f), onCheckedChange = { v -> scope.launch { container.settings.setFeature(f, v) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = c.accent),
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}
