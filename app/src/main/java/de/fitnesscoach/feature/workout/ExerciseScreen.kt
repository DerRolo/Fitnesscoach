package de.fitnesscoach.feature.workout

import de.fitnesscoach.core.designsystem.IconSwap
import de.fitnesscoach.core.designsystem.fadingEdges
import de.fitnesscoach.core.designsystem.dialogEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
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
import de.fitnesscoach.core.ui.guarded
import de.fitnesscoach.core.util.Fmt
import de.fitnesscoach.core.util.NumberParser
import de.fitnesscoach.core.util.Units
import de.fitnesscoach.data.TrainingRepository
import de.fitnesscoach.data.db.HistorySet
import de.fitnesscoach.data.db.SessionStatus
import de.fitnesscoach.data.db.SetEntity
import de.fitnesscoach.domain.TrainingMath
import de.fitnesscoach.feature.common.RestPill
import de.fitnesscoach.feature.common.StepperDialog
import de.fitnesscoach.feature.common.StepperSpec
import de.fitnesscoach.feature.common.ticker
import de.fitnesscoach.feature.exercises.PickerMode
import de.fitnesscoach.feature.nav.LocalContainer
import de.fitnesscoach.feature.nav.LocalSettings
import de.fitnesscoach.feature.nav.LocalSnackbar
import de.fitnesscoach.feature.nav.Routes
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

/** Wie die Reserve (RIR) erfasst wird. */
private enum class RirMode { OFF, COLUMN, ASK }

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
    val finished = session.status == SessionStatus.FINISHED

    // Alle Sätze der aktuellen Übung abgehakt → automatisch zur nächsten offenen Übung wischen.
    val doneBefore = remember { mutableStateMapOf<String, Boolean>() }
    var advanceTick by remember { mutableIntStateOf(0) }
    val latestItems by rememberUpdatedState(items)
    LaunchedEffect(items) {
        val cur = items.getOrNull(pager.currentPage)
        if (cur != null && cur.done && doneBefore[cur.se.id] == false && !finished) advanceTick++
        items.forEach { doneBefore[it.se.id] = it.done }
    }
    LaunchedEffect(advanceTick) {
        if (advanceTick == 0) return@LaunchedEffect
        delay(700)
        val list = latestItems
        val from = pager.currentPage
        val next = (from + 1 until list.size).firstOrNull { !list[it].done }
            ?: (0 until from).firstOrNull { !list[it].done }
        if (next != null) pager.animateScrollToPage(next)
    }

    Column(Modifier.fillMaxSize()) {
        // ---------- Kopf ----------
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp).clip(CircleShape).background(c.card).clickable { nav.popBackStack() }, contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), tint = c.text)
            }
            Spacer(Modifier.width(12.dp))
            val t = ticker(1000)
            Text(
                if (finished) DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(session.startedAt)) else Fmt.duration(session.elapsed(t)),
                fontSize = 22.sp, color = c.textDim, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f),
            )
            // jede Übung hat ihren eigenen Pausentimer
            if (!finished && current != null) RestPill(current.se.id, current.exercise?.name(settings.language) ?: "", current.se.restSec)
            IconButton(onClick = { quickSettings = true }, modifier = Modifier.size(52.dp)) {
                Icon(Icons.Filled.Settings, stringResource(R.string.training_settings), tint = c.text)
            }
        }
        // ---------- Miniaturleiste ----------
        val thumbState = rememberLazyListState()
        val rest by container.restTimer.state.collectAsStateWithLifecycle()
        LaunchedEffect(pager.currentPage) { thumbState.animateScrollToItem((pager.currentPage - 1).coerceAtLeast(0)) }
        LazyRow(state = thumbState, modifier = Modifier.fadingEdges(thumbState), contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            itemsIndexed(items, key = { _, it -> it.se.id }) { i, it ->
                val sel = i == pager.currentPage
                Box(
                    Modifier.size(76.dp).clip(RoundedCornerShape(16.dp))
                        .border(if (sel) 3.dp else 1.dp, if (sel) c.text else c.hairline, RoundedCornerShape(16.dp))
                        .clickable { scope.launch { pager.animateScrollToPage(i) } }
                ) {
                    ExerciseImage(it.exercise, container.catalog, Modifier.fillMaxSize())
                    if (it.done) Box(Modifier.fillMaxSize().background(c.accent.copy(alpha = 0.7f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Check, null, tint = Color.White)
                    }
                    // läuft für diese Übung gerade eine Pause? → kleiner Timer-Punkt
                    if (rest.of(it.se.id) != null) Box(
                        Modifier.align(Alignment.TopEnd).padding(4.dp).size(22.dp).clip(CircleShape).background(c.accent),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Filled.Timer, null, tint = c.onAccent, modifier = Modifier.size(14.dp)) }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        HorizontalPager(state = pager, modifier = Modifier.weight(1f), beyondViewportPageCount = 1) { page ->
            items.getOrNull(page)?.let { ExercisePage(nav, vm, it, sessionId, finished) }
        }
        if (!finished) TrainingControlBar(vm, nav, sessionId, st.allDone)
    }

    if (quickSettings) QuickTrainingSettings { quickSettings = false }
}

@Composable
private fun ExercisePage(nav: NavHostController, vm: WorkoutViewModel, item: SeUi, sessionId: String, finished: Boolean) {
    val c = Fc.colors
    val container = LocalContainer.current
    val settings = LocalSettings.current
    val snackbar = LocalSnackbar.current
    val focus = LocalFocusManager.current
    val density = LocalDensity.current
    val lang = settings.language
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val ex = item.exercise
    val se = item.se
    val exName = ex?.name(lang) ?: ""
    val listState = rememberLazyListState()
    var collapsed by rememberSaveable(se.id) { mutableStateOf(false) }
    var rirFor by remember { mutableStateOf<SetEntity?>(null) }
    var askRirFor by remember { mutableStateOf<SetEntity?>(null) }
    var repDialog by remember { mutableStateOf(false) }
    var restDialog by remember { mutableStateOf(false) }
    var hintSheet by remember { mutableStateOf(false) }
    var deviceDialog by remember { mutableStateOf(false) }
    var history by remember { mutableStateOf<List<HistorySet>?>(null) }
    var noteOpen by remember { mutableStateOf(false) }
    var note by remember(se.exerciseId) { mutableStateOf("") }
    var removeAsk by remember { mutableStateOf(false) }
    val studioId = remember { mutableStateOf<String?>(null) }
    var device by remember { mutableStateOf<TrainingRepository.DeviceSetup?>(null) }
    var deviceVersion by remember { mutableIntStateOf(0) }
    LaunchedEffect(se.exerciseId, deviceVersion) {
        val s = container.repo.dao.sessionOnce(sessionId)
        studioId.value = s?.studioId
        if (s != null) {
            note = container.repo.note(s.studioId, se.exerciseId)
            device = container.repo.deviceSetup(s.studioId, se.exerciseId)
        }
    }
    val favorites by container.repo.dao.favorites().collectAsStateWithLifecycle(initialValue = emptyList())
    val isFav = se.exerciseId in favorites
    val bodyweight = ex?.isBodyweight == true
    val rirMode = when {
        settings.on(Feature.RIR_AUTO_ASK) -> RirMode.ASK
        settings.on(Feature.RIR_COLUMN) -> RirMode.COLUMN
        else -> RirMode.OFF
    }
    // Fehler-Markierung und Wackeln je Satz
    val errorIds = remember { mutableStateListOf<String>() }
    val shake = remember { mutableStateMapOf<String, Int>() }
    val showSubLine = settings.on(Feature.SHOW_LBS) || se.inputUnit != "KG"
    val lastDoneIdx = item.sets.filter { it.done }.maxOfOrNull { it.idx }
    val unlockMsg = stringResource(R.string.unlock_lower_first)
    val fillMsg = stringResource(R.string.fill_set_first)

    fun missing(s: SetEntity): Set<String> = buildSet {
        if (s.reps <= 0) add("reps")
        if (!bodyweight && s.weightKg <= 0.0) add("weight")
        if (rirMode == RirMode.COLUMN && !s.isWarmup && s.rir == null) add("rir")
    }

    fun toggle(s: SetEntity) {
        if (s.done) {
            // Haken nur von unten nach oben lösen (Berechnungen bauen aufeinander auf)
            if (s.idx != lastDoneIdx) {
                shake[s.id] = (shake[s.id] ?: 0) + 1
                scope.launch { snackbar.showSnackbar(unlockMsg) }
                return
            }
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            vm.toggleDone(s, exName)
            return
        }
        focus.clearFocus()
        if (missing(s).isNotEmpty()) {
            if (s.id !in errorIds) errorIds += s.id
            shake[s.id] = (shake[s.id] ?: 0) + 1
            scope.launch { snackbar.showSnackbar(fillMsg) }
            return
        }
        errorIds -= s.id
        if (rirMode == RirMode.ASK && !s.isWarmup && !finished) { askRirFor = s; return }
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        vm.toggleDone(s, exName)
    }

    /** Einheit im Tabellenkopf durchschalten: kg ⇄ lbs (⇄ Stufe, wenn das Gerät Stufen hat). */
    fun cycleUnit() {
        focus.clearFocus()
        val units = if (device?.usesLevels == true) listOf("KG", "LBS", "LEVEL") else listOf("KG", "LBS")
        val next = units[(units.indexOf(se.inputUnit).coerceAtLeast(0) + 1) % units.size]
        vm.unit(se.id, next)
    }

    val rowStepPx = with(density) { (if (showSubLine) 84.dp else 68.dp).toPx() }

    LockedLazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                ) { IconSwap(collapsed) { Icon(if (it) Icons.Filled.ExpandMore else Icons.Filled.ExpandLess, null, tint = c.text) } }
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
                ActionChip(null, if (isFav) Icons.Filled.Star else Icons.Filled.StarBorder, if (isFav) c.accent else null) {
                    scope.launch { container.repo.toggleFavorite(se.exerciseId, !isFav) }
                }
                ActionChip(null, Icons.Filled.Info) { nav.navigate(Routes.info(se.exerciseId)) }
                ActionChip(stringResource(R.string.swap), Icons.Filled.SwapHoriz) { nav.navigate(Routes.picker(PickerMode.SESSION_REPLACE, se.id)) }
                ActionChip(deviceLabel(device, lang), Icons.Filled.Tune, if (device?.minKg != null || device?.maxKg != null || device?.usesLevels == true) c.accent else null) { deviceDialog = true }
                ActionChip(stringResource(R.string.history), Icons.Filled.BarChart) {
                    scope.launch { history = container.repo.dao.historySets(se.exerciseId, sessionId) }
                }
                ActionChip(stringResource(R.string.progress_chart), Icons.Filled.ShowChart) { nav.navigate(Routes.progressExercise(se.exerciseId)) }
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
        // Satz-Tabelle – kein Wischen auf den Zeilen: Wischen wechselt hier nur die Übung.
        item(key = "table") {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = Dim.pad).clip(RoundedCornerShape(Dim.cardRadius)).background(c.card).padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    HeaderCell("#", Modifier.width(32.dp))
                    HeaderCell(stringResource(R.string.reps_short), Modifier.weight(1f))
                    Spacer(Modifier.width(22.dp))
                    // Einheit antippen = umschalten
                    Column(Modifier.weight(1.25f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(
                            Modifier.clip(RoundedCornerShape(50)).background(c.field).clickable(onClick = guarded { cycleUnit() })
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(unitLabel(se.inputUnit) + if (bodyweight && se.inputUnit != "LEVEL") "+" else "", color = c.text, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.Filled.SwapVert, stringResource(R.string.unit), tint = c.textDim, modifier = Modifier.size(18.dp))
                        }
                        val sub = listOfNotNull(
                            if (bodyweight && se.inputUnit != "LEVEL") stringResource(R.string.extra_weight) else null,
                            se.weightHint.takeIf { it.isNotBlank() }?.let { "($it)" },
                        ).joinToString(" ")
                        if (sub.isNotBlank()) Text(sub, color = c.textDim, fontSize = 12.sp, maxLines = 1)
                    }
                    if (rirMode == RirMode.COLUMN) HeaderCell(stringResource(R.string.rir), Modifier.width(52.dp))
                    Spacer(Modifier.width(54.dp))
                }
                var workNo = 0
                var warmNo = 0
                item.sets.forEach { s ->
                    val label = if (s.isWarmup) "A${++warmNo}" else "${++workNo}"
                    val err = if (s.id in errorIds) missing(s) else emptySet()
                    key(s.id, se.inputUnit) {
                        SetRow(
                            set = s, label = label, unit = se.inputUnit, lang = lang, showSubLine = showSubLine,
                            showRir = rirMode == RirMode.COLUMN, suggested = !s.userEdited && !s.done && !se.isTest && settings.on(Feature.SUGGESTIONS),
                            errors = err, shakeTick = shake[s.id] ?: 0, locked = s.done,
                            canUnlock = s.done && s.idx == lastDoneIdx,
                            onReps = { vm.reps(s.id, it) },
                            onWeight = { vm.weight(s.id, it, se.inputUnit) },
                            onRir = { rirFor = s },
                            onToggle = { toggle(s) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    WideButton(Icons.Filled.Remove, Modifier.weight(1f)) {
                        vm.removeLastSet(se.id)
                        scope.launch { delay(60); listState.animateScrollBy(-rowStepPx) }
                    }
                    WideButton(Icons.Filled.Add, Modifier.weight(1f)) {
                        vm.addSet(se.id)
                        scope.launch { delay(120); listState.animateScrollBy(rowStepPx) }
                    }
                }
            }
        }
    }

    // ---------- Dialoge ----------
    rirFor?.let { s ->
        RirDialog(current = s.rir, allowClear = true, onPick = { vm.rir(s.id, it); rirFor = null }, onDismiss = { rirFor = null })
    }
    askRirFor?.let { s ->
        RirDialog(current = null, allowClear = false, onPick = { v ->
            askRirFor = null
            if (v != null) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                vm.doneWithRir(s, v, exName)
            }
        }, onDismiss = { askRirFor = null })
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
    if (deviceDialog) {
        val sid = studioId.value
        val d = device
        if (sid != null && d != null) DeviceDialog(d, lang, ex?.equipment, onSave = { setup, asDefault ->
            deviceDialog = false
            scope.launch {
                container.repo.saveDeviceSetup(sid, se.exerciseId, se.id, setup, asDefault)
                deviceVersion++
            }
        }, onDismiss = { deviceDialog = false })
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
private fun deviceLabel(d: TrainingRepository.DeviceSetup?, lang: String): String {
    if (d == null) return stringResource(R.string.device)
    val range = when {
        d.minKg != null && d.maxKg != null -> "${Fmt.num(d.minKg, lang)}–${Fmt.num(d.maxKg, lang)}"
        d.maxKg != null -> "≤ ${Fmt.num(d.maxKg, lang)}"
        d.minKg != null -> "≥ ${Fmt.num(d.minKg, lang)}"
        else -> null
    }
    return if (range == null) stringResource(R.string.device) + " · " + Fmt.num(d.stepKg, lang) + " kg"
    else "$range kg · ${Fmt.num(d.stepKg, lang)}"
}

@Composable
private fun HeaderCell(text: String, modifier: Modifier, sub: String? = null) {
    val c = Fc.colors
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text, color = c.textDim, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
        if (sub != null) Text(sub, color = c.textDim, fontSize = 12.sp, maxLines = 1)
    }
}

@Composable
private fun SetRow(
    set: SetEntity, label: String, unit: String, lang: String, showSubLine: Boolean, showRir: Boolean, suggested: Boolean,
    errors: Set<String>, shakeTick: Int, locked: Boolean, canUnlock: Boolean,
    onReps: (Int) -> Unit, onWeight: (Double) -> Unit, onRir: () -> Unit, onToggle: () -> Unit,
) {
    val c = Fc.colors
    val density = LocalDensity.current
    val off = remember { Animatable(0f) }
    LaunchedEffect(shakeTick) {
        if (shakeTick > 0) for (x in listOf(14f, -14f, 10f, -10f, 5f, 0f)) off.animateTo(x, tween(45))
    }
    // offene Sätze farbig hinterlegt, abgehakte grau und gesperrt
    Row(
        Modifier.fillMaxWidth().offset { IntOffset(with(density) { off.value.dp.roundToPx() }, 0) }
            .clip(RoundedCornerShape(16.dp)).background(if (locked) c.field.copy(alpha = 0.35f) else c.accent.copy(alpha = 0.10f))
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = if (set.isWarmup) c.textDim else c.text, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(32.dp), textAlign = TextAlign.Center)
        Box(Modifier.weight(1f).alpha(if (locked) 0.55f else 1f)) {
            NumberCell(set.reps.toString(), decimal = false, highlight = suggested, error = "reps" in errors, enabled = !locked, modifier = Modifier.fillMaxWidth()) { onReps(it.toInt()) }
        }
        Text("×", color = c.textDim, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.width(22.dp))
        Column(Modifier.weight(1.25f).alpha(if (locked) 0.55f else 1f), horizontalAlignment = Alignment.CenterHorizontally) {
            NumberCell(
                Fmt.num(set.rawValue, lang), decimal = unit != "LEVEL", highlight = suggested, error = "weight" in errors, enabled = !locked,
                modifier = Modifier.fillMaxWidth(),
            ) { onWeight(it) }
            if (showSubLine) {
                // feste Höhe: die Zeilen verrutschen nicht, egal ob ein Wert da ist
                val sub = when {
                    set.weightKg <= 0.0 -> ""
                    unit == "LBS" || unit == "LEVEL" -> "= ${Fmt.num(set.weightKg, lang)} kg"
                    else -> "≈ ${Fmt.num(Units.kgToLb(set.weightKg), lang)} lbs"
                }
                Text(sub, color = c.textDim, fontSize = 12.sp, maxLines = 1, modifier = Modifier.height(16.dp))
            }
        }
        if (showRir) {
            Box(Modifier.width(52.dp), contentAlignment = Alignment.Center) {
                val col = rirColor(set.rir)
                Box(
                    Modifier.size(42.dp).alpha(if (locked) 0.55f else 1f).clip(CircleShape).background(col ?: c.field)
                        .border(if ("rir" in errors) 2.dp else 0.dp, if ("rir" in errors) c.danger else Color.Transparent, CircleShape)
                        .then(if (!locked && !set.isWarmup) Modifier.clickable(onClick = guarded(onRir)) else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (set.isWarmup) "" else set.rir?.let { if (it >= 4) "4+" else "$it" } ?: if ("rir" in errors) "!" else "–",
                        color = if (col != null) Color.Black else if ("rir" in errors) c.danger else c.textDim, fontWeight = FontWeight.Bold, fontSize = 18.sp,
                    )
                }
            }
        }
        Box(Modifier.width(54.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(46.dp).clip(RoundedCornerShape(10.dp))
                    .background(if (set.done) c.accent.copy(alpha = if (canUnlock) 1f else 0.5f) else Color.Transparent)
                    .border(2.dp, if (set.done) Color.Transparent else if (errors.isNotEmpty()) c.danger else c.textDim, RoundedCornerShape(10.dp))
                    .clickable(onClick = guarded(onToggle)),
                contentAlignment = Alignment.Center,
            ) {
                IconSwap(if (!set.done) 0 else if (canUnlock) 1 else 2) { st ->
                    if (st > 0) Icon(if (st == 1) Icons.Filled.Check else Icons.Filled.Lock, null, tint = c.onAccent, modifier = Modifier.size(if (st == 1) 32.dp else 22.dp))
                }
            }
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
private fun NumberCell(value: String, decimal: Boolean, highlight: Boolean, error: Boolean, enabled: Boolean, modifier: Modifier, onValue: (Double) -> Unit) {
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
        enabled = enabled,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number, imeAction = ImeAction.Done),
        textStyle = TextStyle(
            fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
            color = when { error -> c.danger; highlight -> c.accent; else -> c.text },
        ),
        cursorBrush = SolidColor(c.accent),
        modifier = modifier.heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp)).background(c.field)
            .border(if (error) 2.dp else 0.dp, if (error) c.danger else Color.Transparent, RoundedCornerShape(14.dp))
            .onFocusChanged { f ->
                focused = f.isFocused
                if (f.isFocused) tfv = tfv.copy(selection = TextRange(0, tfv.text.length))
                else tfv = TextFieldValue(value)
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
private fun RirDialog(current: Int?, allowClear: Boolean, onPick: (Int?) -> Unit, onDismiss: () -> Unit) {
    val c = Fc.colors
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = c.raised, modifier = Modifier.dialogEdge(),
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
        confirmButton = { if (allowClear) TextButton(onClick = { onPick(null) }) { Text(stringResource(R.string.clear)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/**
 * Gerät einrichten (SPEC 9.5): Gewichtsbereich, Schrittweite (auch als Studio-Standard) und optional Stufen.
 * Vorschläge halten sich an diese Werte.
 */
@Composable
private fun DeviceDialog(
    d: TrainingRepository.DeviceSetup, lang: String, equipment: String?,
    onSave: (TrainingRepository.DeviceSetup, Boolean) -> Unit, onDismiss: () -> Unit,
) {
    val c = Fc.colors
    var min by remember { mutableStateOf(d.minKg?.let { Fmt.num(it, lang) } ?: "") }
    var max by remember { mutableStateOf(d.maxKg?.let { Fmt.num(it, lang) } ?: "") }
    var step by remember { mutableStateOf(Fmt.num(d.stepKg, lang)) }
    var asDefault by remember { mutableStateOf(false) }
    var levels by remember { mutableStateOf(d.usesLevels) }
    var start by remember { mutableStateOf(Fmt.num(d.levelStartKg, lang)) }
    var lstep by remember { mutableStateOf(Fmt.num(d.levelStepKg, lang)) }
    val rows = remember { mutableStateListOf<Pair<String, String>>().apply { addAll(d.table.toSortedMap().map { it.key.toString() to Fmt.num(it.value, lang) }) } }
    val dec = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = c.raised, modifier = Modifier.dialogEdge(),
        title = { Text(stringResource(R.string.device), fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.device_explain), color = c.textDim, fontSize = 14.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(min, { min = it }, label = { Text(stringResource(R.string.device_min)) }, singleLine = true, modifier = Modifier.weight(1f), keyboardOptions = dec)
                    OutlinedTextField(max, { max = it }, label = { Text(stringResource(R.string.device_max)) }, singleLine = true, modifier = Modifier.weight(1f), keyboardOptions = dec)
                }
                OutlinedTextField(step, { step = it }, label = { Text(stringResource(R.string.device_step)) }, singleLine = true, modifier = Modifier.fillMaxWidth(), keyboardOptions = dec)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { asDefault = !asDefault }) {
                    Checkbox(asDefault, { asDefault = it }, colors = CheckboxDefaults.colors(checkedColor = c.accent))
                    Text(stringResource(R.string.device_studio_default, Labels.equipment(equipment)), color = c.text, fontSize = 15.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.device_has_levels), color = c.text, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.device_levels_hint), color = c.textDim, fontSize = 13.sp)
                    }
                    Switch(levels, { levels = it }, colors = SwitchDefaults.colors(checkedTrackColor = c.accent))
                }
                if (levels) {
                    Text(stringResource(R.string.levels_explain), color = c.textDim, fontSize = 14.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(start, { start = it }, label = { Text(stringResource(R.string.level_start)) }, singleLine = true, modifier = Modifier.weight(1f), keyboardOptions = dec)
                        OutlinedTextField(lstep, { lstep = it }, label = { Text(stringResource(R.string.level_step)) }, singleLine = true, modifier = Modifier.weight(1f), keyboardOptions = dec)
                    }
                    Text(stringResource(R.string.level_table), color = c.text, fontWeight = FontWeight.Bold)
                    rows.forEachIndexed { i, (l, kg) ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(l, { rows[i] = it to rows[i].second }, label = { Text(stringResource(R.string.level_unit)) }, singleLine = true,
                                modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                            OutlinedTextField(kg, { rows[i] = rows[i].first to it }, label = { Text("kg") }, singleLine = true,
                                modifier = Modifier.weight(1f), keyboardOptions = dec)
                            IconButton(onClick = { rows.removeAt(i) }) { Icon(Icons.Filled.Delete, null, tint = c.danger) }
                        }
                    }
                    TextButton(onClick = { rows.add(((rows.mapNotNull { it.first.toIntOrNull() }.maxOrNull() ?: 0) + 1).toString() to "") }) {
                        Text("+ " + stringResource(R.string.add_row))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val lo = NumberParser.parseDouble(min)
                val hi = NumberParser.parseDouble(max)
                val table = rows.mapNotNull { (l, kg) ->
                    val li = l.trim().toIntOrNull(); val k = NumberParser.parseDouble(kg); if (li != null && k != null) li to k else null
                }.toMap()
                onSave(
                    d.copy(
                        minKg = if (lo != null && hi != null) minOf(lo, hi) else lo,
                        maxKg = if (lo != null && hi != null) maxOf(lo, hi) else hi,
                        stepKg = NumberParser.parseDouble(step)?.takeIf { it > 0 } ?: d.stepKg,
                        usesLevels = levels,
                        levelStartKg = NumberParser.parseDouble(start) ?: 0.0,
                        levelStepKg = NumberParser.parseDouble(lstep) ?: 5.0,
                        table = table,
                    ),
                    asDefault,
                )
            }) { Text(stringResource(R.string.save)) }
        },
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
        onDismissRequest = onDismiss, containerColor = c.raised, modifier = Modifier.dialogEdge(),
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

/** Schnell-Einstellungen im Training (Zahnrad): die Trainings-Schalter aus der Registry. */
@Composable
private fun QuickTrainingSettings(onDismiss: () -> Unit) {
    val c = Fc.colors
    val container = LocalContainer.current
    val settings = LocalSettings.current
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = c.raised, modifier = Modifier.dialogEdge(),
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
