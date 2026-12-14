package de.fitnesscoach.feature.home

import de.fitnesscoach.core.designsystem.fadingEdges
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Accessibility
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.LocalFireDepartment
import de.fitnesscoach.domain.Goal
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import de.fitnesscoach.R
import de.fitnesscoach.core.designsystem.ActionSheet
import de.fitnesscoach.core.designsystem.ChipTone
import de.fitnesscoach.core.designsystem.ConfirmDialog
import de.fitnesscoach.core.designsystem.Dim
import de.fitnesscoach.core.designsystem.ExerciseRow
import de.fitnesscoach.core.designsystem.Fc
import de.fitnesscoach.core.designsystem.FcCard
import de.fitnesscoach.core.designsystem.InfoTile
import de.fitnesscoach.core.designsystem.MoreButton
import de.fitnesscoach.core.designsystem.MuscleHeatMap
import de.fitnesscoach.core.designsystem.muscleLoad
import de.fitnesscoach.core.designsystem.PrimaryButton
import de.fitnesscoach.core.designsystem.SheetAction
import de.fitnesscoach.core.designsystem.StatusChip
import de.fitnesscoach.core.designsystem.StreakFlame
import de.fitnesscoach.core.designsystem.SyncDot
import de.fitnesscoach.core.designsystem.SyncState
import de.fitnesscoach.core.designsystem.TextInputDialog
import de.fitnesscoach.core.ui.LockedLazyColumn
import de.fitnesscoach.core.ui.SwipeRow
import de.fitnesscoach.core.ui.guarded
import de.fitnesscoach.core.util.Fmt
import de.fitnesscoach.data.db.PlanExerciseEntity
import de.fitnesscoach.data.db.StudioEntity
import de.fitnesscoach.domain.TrainingMath
import de.fitnesscoach.feature.common.StepperDialog
import de.fitnesscoach.feature.common.StepperSpec
import de.fitnesscoach.feature.common.ticker
import de.fitnesscoach.feature.exercises.PickerMode
import de.fitnesscoach.feature.nav.LocalContainer
import de.fitnesscoach.feature.nav.LocalSettings
import de.fitnesscoach.feature.nav.LocalSnackbar
import de.fitnesscoach.feature.nav.Routes
import de.fitnesscoach.feature.workout.WorkoutService
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import java.text.DateFormat
import java.util.Date

@Composable
fun HomeScreen(nav: NavHostController) {
    val container = LocalContainer.current
    val vm: HomeViewModel = viewModel { HomeViewModel(container) }
    val st by vm.state.collectAsStateWithLifecycle()
    val c = Fc.colors
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val settings = LocalSettings.current

    var studioSheet by remember { mutableStateOf<StudioEntity?>(null) }
    var newStudio by remember { mutableStateOf(false) }
    var confirmEndWeek by remember { mutableStateOf(false) }
    // gemeinsame Woche: Antippen eines Studios springt im Pager zu dessen erstem Plan
    var jumpToStudio by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var comebackAsk by remember { mutableStateOf<Pair<String, StartDecision.Ask>?>(null) }
    var deloadAsk by remember { mutableStateOf<Int?>(null) }
    // neues Studio: nach dem Namen gleich die Ausrüstung abfragen
    var newStudioEq by remember { mutableStateOf<String?>(null) }
    var weekTarget by remember { mutableStateOf(false) }
    val archivedPlans by container.repo.dao.archivedPlans().collectAsStateWithLifecycle(initialValue = emptyList())
    var deloadEnd by remember { mutableStateOf(false) }
    // Plan importieren (A8)
    var importTarget by remember { mutableStateOf<String?>(null) }
    val importedText = stringResource(R.string.plan_imported)
    val importFailed = stringResource(R.string.plan_import_failed)
    val importLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
    ) { uri ->
        val sid = importTarget
        if (uri != null && sid != null) scope.launch {
            val name = runCatching { container.share.import(uri, sid) }.getOrNull()
            snackbar.showSnackbar(if (name != null) importedText.format(name) else importFailed)
        }
    }
    val startPlan: (String) -> Unit = { planId ->
        scope.launch {
            when (val d = vm.decideStart()) {
                is StartDecision.Ask -> comebackAsk = planId to d
                is StartDecision.Go -> {
                    val sid = vm.startSession(planId, d.comeback)
                    WorkoutService.start(context)
                    nav.navigate(Routes.workout(sid))
                }
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        // ---------- Kopf: Streak · Sync ----------
        Row(Modifier.fillMaxWidth().padding(horizontal = Dim.pad, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            StreakFlame(st.streak.weeks, st.streak.currentWeekDone)
            Spacer(Modifier.weight(1f))
            Text(stringResource(R.string.app_name), style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = c.text)
            Spacer(Modifier.weight(1f))
            val sync by container.sync.ui.collectAsStateWithLifecycle()
            val msgLocal = stringResource(R.string.sync_local_only)
            val msgOk = stringResource(R.string.sync_ok)
            val msgPending = stringResource(R.string.sync_pending)
            SyncDot(sync.state) {
                scope.launch {
                    when (sync.state) {
                        SyncState.LOCAL -> snackbar.showSnackbar(msgLocal)
                        SyncState.SYNCING -> Unit
                        else -> {
                            container.sync.schedule(0)
                            snackbar.showSnackbar(if (sync.state == SyncState.OK) msgOk else msgPending + (sync.message.takeIf { it.isNotBlank() }?.let { "\n$it" } ?: ""))
                        }
                    }
                }
            }
        }
        if (!st.loaded) return@Column

        // ---------- Studios ----------
        StudioBar(
            studios = st.studios, selected = st.studio?.id,
            onSelect = { s ->
                vm.selectStudio(s.id)
                if (st.shared) jumpToStudio = s.id to ((jumpToStudio?.second ?: 0) + 1)
            },
            onLong = { studioSheet = it }, onAdd = { newStudio = true },
        )

        // ---------- Laufendes Training ----------
        st.active?.let { a ->
            val t = ticker(1000)
            FcCard(Modifier.fillMaxWidth().padding(horizontal = Dim.pad, vertical = 6.dp), onClick = {
                if (a.status != de.fitnesscoach.data.db.SessionStatus.RUNNING) scope.launch {
                    container.repo.resume(a.id); WorkoutService.start(context)
                }
                nav.navigate(Routes.workout(a.id))
            }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.PlayArrow, null, tint = c.accent, modifier = Modifier.size(36.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.continue_training), color = c.accent, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text("${a.planName} · ${Fmt.duration(a.elapsed(t))}", color = c.textDim, fontSize = 16.sp)
                    }
                }
            }
        }

        val studio = st.studio
        if (studio == null) {
            PrimaryButton(stringResource(R.string.create_studio), Modifier.padding(Dim.pad)) { newStudio = true }
            return@Column
        }

        // ---------- Trainingswoche ----------
        // Antippen → Trainings pro Woche einstellen
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Dim.pad, vertical = 6.dp).clip(RoundedCornerShape(Dim.fieldRadius))
                .clickable { weekTarget = true },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.training_week_n, st.cycle?.number ?: 1),
                style = androidx.compose.material3.MaterialTheme.typography.headlineMedium, color = c.text, modifier = Modifier.weight(1f),
            )
            WeekDots(st.target, st.doneCount)
        }
        // Umschalter: Woche je Studio oder gemeinsam für alle Studios
        if (st.studios.size > 1) Row(Modifier.padding(horizontal = Dim.pad), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(false to stringResource(R.string.week_per_studio), true to stringResource(R.string.week_all_studios)).forEach { (v, label) ->
                val sel = st.shared == v
                Text(
                    label, color = if (sel) c.onAccent else c.textDim, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(if (sel) c.accent else c.card)
                        .clickable { if (!sel) vm.setShared(v) }.padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
        }
        if (st.cycleComplete) {
            PrimaryButton(stringResource(R.string.end_training_week), Modifier.padding(horizontal = Dim.pad, vertical = 4.dp), icon = Icons.Filled.Flag) {
                confirmEndWeek = true
            }
        }

        // ---------- Pläne ----------
        key(if (st.shared) "all" else studio.id) {
            val pageCount = st.plans.size + 1
            val pager = rememberPagerState(initialPage = st.nextIndex.coerceIn(0, pageCount - 1)) { pageCount }
            if (st.shared) {
                // beim Wischen wählt sich das Studio des sichtbaren Plans automatisch (Leiste oben folgt)
                val plansNow by rememberUpdatedState(st.plans)
                val studioNow by rememberUpdatedState(studio.id)
                LaunchedEffect(pager) {
                    snapshotFlow { pager.settledPage }.collect { page ->
                        plansNow.getOrNull(page)?.plan?.studioId?.let { sid -> if (sid != studioNow) vm.selectStudio(sid) }
                    }
                }
                LaunchedEffect(jumpToStudio) {
                    val (sid, _) = jumpToStudio ?: return@LaunchedEffect
                    val idx = st.plans.indexOfFirst { it.plan.studioId == sid }.let { if (it < 0) pageCount - 1 else it }
                    pager.animateScrollToPage(idx)
                }
            }
            // ---------- Vorschlagskarten ----------
            val cards by vm.cards.collectAsStateWithLifecycle()
            cards.forEach { card ->
                SuggestionCardView(card, onDismiss = { vm.dismissCard(card.key) }) {
                    if (card.kind == CardKind.DELOAD) deloadAsk = card.number
                    if (card.kind == CardKind.DELOAD_ACTIVE) deloadEnd = true
                    card.planIndex?.let { idx -> scope.launch { pager.animateScrollToPage(idx.coerceIn(0, pageCount - 1)) } }
                }
            }
            HorizontalPager(
                state = pager, modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp), pageSpacing = 8.dp,
            ) { page ->
                if (page < st.plans.size) {
                    val ui = st.plans[page]
                    PlanPage(nav, vm, st, ui, st.studios.firstOrNull { it.id == ui.plan.studioId } ?: studio, startPlan)
                } else {
                    AddPlanPage(
                        onCreate = { name -> vm.createPlan(studio.id, name) }, onGenerate = { nav.navigate(Routes.generator(studio.id)) },
                        onImport = { importTarget = studio.id; runCatching { importLauncher.launch(arrayOf("application/json", "application/octet-stream", "text/plain", "*/*")) } },
                        archived = archivedPlans.size, onArchive = { nav.navigate(Routes.ARCHIVE) },
                    )
                }
            }
        }
    }

    // ---------- Dialoge ----------
    if (newStudio) {
        TextInputDialog(stringResource(R.string.new_studio), stringResource(R.string.default_studio_name), stringResource(R.string.create),
            onConfirm = { vm.createStudio(it) { id -> newStudioEq = id }; newStudio = false }, onDismiss = { newStudio = false })
    }
    newStudioEq?.let { id ->
        de.fitnesscoach.feature.common.EquipmentDialog(
            title = stringResource(R.string.studio_equipment_q), initial = emptySet(),
            onSave = { eq -> vm.setStudioEquipmentOnly(id, eq); newStudioEq = null }, onDismiss = { newStudioEq = null },
        )
    }
    if (weekTarget) st.studio?.let { s -> WeekTargetDialog(vm, s, st.plans.size, onDone = { weekTarget = false }) }
    studioSheet?.let { s -> StudioActions(vm, nav, s, st.plans.size, onDone = { studioSheet = null }, onEndWeek = { confirmEndWeek = true }) }
    deloadAsk?.let { weeks ->
        ConfirmDialog(
            title = stringResource(R.string.deload_q),
            text = stringResource(R.string.deload_text, weeks),
            confirm = stringResource(R.string.deload_start), dismiss = stringResource(R.string.later),
            onConfirm = { deloadAsk = null; vm.startDeload() },
            onDismiss = { deloadAsk = null },
        )
    }
    if (deloadEnd) ConfirmDialog(
        title = stringResource(R.string.deload_end_q), text = stringResource(R.string.deload_end_text),
        confirm = stringResource(R.string.deload_end), dismiss = stringResource(R.string.cancel),
        onConfirm = { deloadEnd = false; vm.endDeload() }, onDismiss = { deloadEnd = false },
    )
    comebackAsk?.let { (planId, decision) ->
        ConfirmDialog(
            title = stringResource(R.string.comeback_q, decision.daysOff),
            text = stringResource(R.string.comeback_text, decision.factors.joinToString(" → ") { "${(it * 100).toInt()} %" }),
            confirm = stringResource(R.string.comeback_yes), dismiss = stringResource(R.string.cancel),
            onConfirm = {
                comebackAsk = null
                scope.launch {
                    val sid = vm.startSession(planId, de.fitnesscoach.data.Comeback(1, decision.factors.first(), decision.daysOff))
                    WorkoutService.start(context); nav.navigate(Routes.workout(sid))
                }
            },
            onDismiss = { comebackAsk = null },
            extra = stringResource(R.string.comeback_no) to {
                comebackAsk = null
                vm.declineComeback()
                scope.launch { val sid = vm.startSession(planId, null); WorkoutService.start(context); nav.navigate(Routes.workout(sid)) }
            },
        )
    }
    if (confirmEndWeek) {
        val studio = st.studio
        ConfirmDialog(
            title = stringResource(R.string.end_training_week_q), text = stringResource(R.string.end_training_week_text),
            confirm = stringResource(R.string.end_training_week), dismiss = stringResource(R.string.cancel),
            onConfirm = {
                confirmEndWeek = false
                if (studio != null) scope.launch {
                    vm.endCycle(if (st.shared) de.fitnesscoach.data.ALL_STUDIOS else studio.id)?.let { nav.navigate(Routes.cycle(it.id)) }
                }
            },
            onDismiss = { confirmEndWeek = false },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StudioBar(studios: List<StudioEntity>, selected: String?, onSelect: (StudioEntity) -> Unit, onLong: (StudioEntity) -> Unit, onAdd: () -> Unit) {
    val c = Fc.colors
    val rowState = rememberLazyListState()
    LazyRow(state = rowState, modifier = Modifier.fadingEdges(rowState), contentPadding = PaddingValues(horizontal = Dim.pad), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(studios, key = { it.id }) { s ->
            val sel = s.id == selected
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(if (sel) c.accent else c.card)
                    .combinedClickable(onClick = { if (sel) onLong(s) else onSelect(s) }, onLongClick = { onLong(s) })
                    .heightIn(min = 48.dp).padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.FitnessCenter, null, tint = if (sel) c.onAccent else c.textDim, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(s.name, color = if (sel) c.onAccent else c.text, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            }
        }
        item {
            Box(Modifier.size(48.dp).clip(CircleShape).background(c.card).clickable(onClick = onAdd), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Add, stringResource(R.string.new_studio), tint = c.text)
            }
        }
    }
}

@Composable
private fun WeekDots(target: Int, done: Int) {
    val c = Fc.colors
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(target.coerceAtMost(10)) { i ->
            val isDone = i < done
            Box(Modifier.size(30.dp).clip(CircleShape).background(if (isDone) c.accent else c.field), contentAlignment = Alignment.Center) {
                if (isDone) Icon(Icons.Filled.Check, null, tint = c.onAccent, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun PlanPage(nav: NavHostController, vm: HomeViewModel, st: HomeState, ui: PlanUi, studio: StudioEntity, startPlan: (String) -> Unit) {
    val c = Fc.colors
    val container = LocalContainer.current
    val catalog = container.catalog
    val lang = LocalSettings.current.language
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val snackbar = LocalSnackbar.current
    val removedText = stringResource(R.string.exercise_removed)
    val undoText = stringResource(R.string.undo)

    var order by remember(ui.exercises) { mutableStateOf(ui.exercises) }
    var planSheet by remember { mutableStateOf(false) }
    var peSheet by remember { mutableStateOf<PlanExerciseEntity?>(null) }
    val favorites by container.repo.dao.favorites().collectAsStateWithLifecycle(initialValue = emptyList())
    var peSettings by remember { mutableStateOf<PlanExerciseEntity?>(null) }
    var notePe by remember { mutableStateOf<PlanExerciseEntity?>(null) }
    var noteText by remember { mutableStateOf("") }

    val listState = rememberLazyListState()
    val reorder = rememberReorderableLazyListState(listState) { from, to ->
        val fromIdx = order.indexOfFirst { it.id == from.key }
        val toIdx = order.indexOfFirst { it.id == to.key }
        if (fromIdx >= 0 && toIdx >= 0) order = order.toMutableList().apply { add(toIdx, removeAt(fromIdx)) }
    }

    fun removeWithUndo(pe: PlanExerciseEntity) {
        scope.launch {
            val removed = vm.removePlanExercise(pe.id) ?: return@launch
            val r = snackbar.showSnackbar(removedText, undoText, duration = SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) vm.restorePlanExercise(removed)
        }
    }

    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(Dim.cardRadius)).background(c.card)) {
        LockedLazyColumn(
            state = listState, modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 16.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "header") {
                Column {
                    val (chipText, tone) = when (ui.status) {
                        PlanStatus.NEXT -> stringResource(R.string.status_next) to ChipTone.POSITIVE
                        PlanStatus.DONE -> stringResource(R.string.status_done) to ChipTone.ACCENT
                        PlanStatus.RUNNING -> stringResource(R.string.status_running) to ChipTone.POSITIVE
                        PlanStatus.PAUSED -> stringResource(R.string.status_paused) to ChipTone.ACCENT
                        PlanStatus.FUTURE -> stringResource(R.string.status_future) to ChipTone.NEUTRAL
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusChip(chipText, tone)
                        Spacer(Modifier.width(8.dp))
                        StatusChip(stringResource(goalRes(ui.plan.goal)), ChipTone.NEUTRAL)
                    }
                    ui.doneSession?.let {
                        Text(DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(it.startedAt)), color = c.accent, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(ui.plan.name, style = androidx.compose.material3.MaterialTheme.typography.headlineLarge, color = c.text, modifier = Modifier.weight(1f))
                        IconButton(onClick = guarded { planSheet = true }, modifier = Modifier.size(52.dp)) {
                            Icon(Icons.Filled.Edit, stringResource(R.string.edit_plan), tint = c.accent)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            val learned by vm.learnedPlanMinutes.collectAsStateWithLifecycle()
                            val minutes = learned[ui.plan.id] ?: vm.estimateMinutes(ui.copy(exercises = order))
                            val dur = ui.doneSession?.let { Fmt.duration(it.activeMillis) } ?: stringResource(R.string.minutes_short, minutes)
                            InfoTile(Icons.Filled.Timer, dur)
                            InfoTile(Icons.Filled.FitnessCenter, stringResource(R.string.n_sets, order.sumOf { it.sets }))
                        }
                        Spacer(Modifier.width(10.dp))
                        // Färbung nach Belastung: Sätze je Muskel, Zielmuskel voll, Hilfsmuskel halb
                        val load = remember(order) {
                            muscleLoad(order.mapNotNull { pe -> catalog.get(pe.exerciseId)?.let { Triple(it.primary, it.secondary, pe.sets) } })
                        }
                        MuscleHeatMap(load, Modifier.weight(1f).height(170.dp))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "+ " + stringResource(R.string.add_exercise), color = c.accent, fontWeight = FontWeight.Bold, fontSize = 18.sp,
                            modifier = Modifier.clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = guarded { nav.navigate(Routes.picker(PickerMode.PLAN_ADD, ui.plan.id)) })
                                .padding(vertical = 12.dp, horizontal = 4.dp),
                        )
                        Spacer(Modifier.weight(1f))
                        Text(stringResource(R.string.n_exercises, order.size), color = c.textDim, fontSize = 17.sp)
                    }
                }
            }
            items(order, key = { it.id }) { pe ->
                ReorderableItem(reorder, key = pe.id) { dragging ->
                    val ex = catalog.get(pe.exerciseId)
                    val kg = st.lastWeights[pe.exerciseId]
                    val detail = buildString {
                        append(stringResource(R.string.n_sets, pe.sets)); append(" • ")
                        append(stringResource(R.string.rep_range, pe.repMin, pe.repMax))
                        if (kg != null) { append(" • "); append(Fmt.num1(kg, lang)); append(" kg") }
                    }
                    SwipeRow(
                        modifier = Modifier.longPressDraggableHandle(onDragStopped = { vm.reorderPlanExercises(order.map { it.id }) }),
                        onRemove = { removeWithUndo(pe) },
                        onMenu = { peSheet = pe },
                    ) {
                        ExerciseRow(
                            exercise = ex, catalog = catalog, lang = lang, detail = detail,
                            modifier = if (dragging) Modifier.background(c.field, RoundedCornerShape(Dim.cardRadius)) else Modifier,
                            trailing = { MoreButton { peSheet = pe } },
                            onClick = { nav.navigate(Routes.info(pe.exerciseId)) },
                        )
                    }
                }
            }
        }
        // Haupt-Knopf
        val active = st.active
        Box(Modifier.align(Alignment.BottomCenter).padding(14.dp)) {
            when {
                active != null && active.planId == ui.plan.id -> PrimaryButton(stringResource(R.string.continue_training), icon = Icons.Filled.PlayArrow) {
                    scope.launch {
                        container.repo.resume(active.id); WorkoutService.start(context)
                        nav.navigate(Routes.workout(active.id))
                    }
                }
                active != null -> PrimaryButton(stringResource(R.string.continue_other, active.planName), icon = Icons.Filled.PlayArrow) {
                    nav.navigate(Routes.workout(active.id))
                }
                else -> PrimaryButton(stringResource(R.string.start_training), enabled = order.isNotEmpty(), icon = Icons.Filled.PlayArrow) {
                    startPlan(ui.plan.id)
                }
            }
        }
    }

    if (planSheet) PlanActions(vm, ui, st.studios, studio, onDone = { planSheet = false })
    peSheet?.let { pe ->
        ActionSheet(
            title = catalog.get(pe.exerciseId)?.name(lang) ?: "",
            actions = listOf(
                SheetAction(stringResource(R.string.info), Icons.Filled.Info) { nav.navigate(Routes.info(pe.exerciseId)) },
                if (pe.exerciseId in favorites) SheetAction(stringResource(R.string.favorite_remove), Icons.Filled.StarBorder) {
                    scope.launch { container.repo.toggleFavorite(pe.exerciseId, false) }
                } else SheetAction(stringResource(R.string.favorite_add), Icons.Filled.Star) {
                    scope.launch { container.repo.toggleFavorite(pe.exerciseId, true) }
                },
                SheetAction(stringResource(R.string.swap), Icons.Filled.SwapHoriz) { nav.navigate(Routes.picker(PickerMode.PLAN_REPLACE, pe.id)) },
                SheetAction(stringResource(R.string.sets_reps_rest), Icons.Filled.Tune) { peSettings = pe },
                SheetAction(stringResource(R.string.note), Icons.Filled.StickyNote2) {
                    scope.launch { noteText = container.repo.note(studio.id, pe.exerciseId); notePe = pe }
                },
                SheetAction(stringResource(R.string.remove), Icons.Filled.Delete, danger = true) { removeWithUndo(pe) },
            ),
            onDismiss = { peSheet = null },
        )
    }
    peSettings?.let { pe ->
        StepperDialog(
            title = stringResource(R.string.sets_reps_rest),
            specs = listOf(
                StepperSpec(stringResource(R.string.sets), pe.sets, 1, 12),
                StepperSpec(stringResource(R.string.reps_min), pe.repMin, 1, 50),
                StepperSpec(stringResource(R.string.reps_max), pe.repMax, 1, 50),
                StepperSpec(stringResource(R.string.rest), pe.restSec, 0, 600, 15) { Fmt.mmss(it.toLong()) },
            ),
            onConfirm = { v -> vm.updatePlanExercise(pe.id, v[0], v[1], v[2], v[3]); peSettings = null },
            onDismiss = { peSettings = null },
        )
    }
    notePe?.let { pe ->
        TextInputDialog(stringResource(R.string.note_for_studio, studio.name), noteText, stringResource(R.string.save), singleLine = false,
            onConfirm = { t -> scope.launch { container.repo.saveNote(studio.id, pe.exerciseId, t) }; notePe = null },
            onDismiss = { notePe = null })
    }
}

@Composable
private fun AddPlanPage(onCreate: (String) -> Unit, onGenerate: () -> Unit, onImport: () -> Unit, archived: Int, onArchive: () -> Unit) {
    val c = Fc.colors
    var ask by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(Dim.cardRadius)).background(c.card).padding(24.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Filled.Add, null, tint = c.accent, modifier = Modifier.size(72.dp))
            Spacer(Modifier.height(16.dp))
            PrimaryButton(stringResource(R.string.create_plan)) { ask = true }
            Spacer(Modifier.height(12.dp))
            de.fitnesscoach.core.designsystem.SecondaryButton(stringResource(R.string.generate_plan), Modifier.fillMaxWidth(), icon = Icons.Filled.AutoAwesome) { onGenerate() }
            Spacer(Modifier.height(12.dp))
            de.fitnesscoach.core.designsystem.SecondaryButton(stringResource(R.string.import_plan), Modifier.fillMaxWidth(), icon = Icons.Filled.FileOpen) { onImport() }
            if (archived > 0) {
                Spacer(Modifier.height(12.dp))
                de.fitnesscoach.core.designsystem.SecondaryButton(stringResource(R.string.from_archive, archived), Modifier.fillMaxWidth(), icon = Icons.Filled.Inventory2) { onArchive() }
            }
        }
    }
    if (ask) {
        TextInputDialog(stringResource(R.string.create_plan), "", stringResource(R.string.create),
            onConfirm = { onCreate(it); ask = false }, onDismiss = { ask = false })
    }
}

@Composable
private fun PlanActions(vm: HomeViewModel, ui: PlanUi, studios: List<StudioEntity>, studio: StudioEntity, onDone: () -> Unit) {
    var rename by remember { mutableStateOf(false) }
    var copy by remember { mutableStateOf(false) }
    var copyTo by remember { mutableStateOf(false) }
    var delete by remember { mutableStateOf(false) }
    var goal by remember { mutableStateOf(false) }
    var equipment by remember { mutableStateOf<Set<String>?>(null) }
    var sheet by remember { mutableStateOf(true) }
    val copySuffix = stringResource(R.string.copy_suffix)
    val container = LocalContainer.current
    val context = LocalContext.current
    // ViewModel-Scope: läuft weiter, auch wenn das Menü schon geschlossen ist
    val scope = vm.viewModelScope
    val snackbar = LocalSnackbar.current
    var eqLoading by remember { mutableStateOf(false) }
    val archivedText = stringResource(R.string.plan_archived, ui.plan.name)
    val undoText = stringResource(R.string.undo)
    // Archivieren ist nicht endgültig → kein Dialog, nur „Rückgängig“
    val archive: () -> Unit = {
        vm.archivePlan(ui.plan.id)
        scope.launch {
            if (snackbar.showSnackbar(archivedText, undoText, duration = androidx.compose.material3.SnackbarDuration.Short) ==
                androidx.compose.material3.SnackbarResult.ActionPerformed
            ) container.repo.restorePlan(ui.plan.id)
        }
    }
    if (sheet) {
        ActionSheet(
            title = ui.plan.name,
            actions = listOf(
                SheetAction(stringResource(R.string.rename), Icons.Filled.Edit) { rename = true },
                SheetAction(stringResource(R.string.goal), Icons.Filled.Flag) { goal = true },
                SheetAction(stringResource(R.string.equipment), Icons.Filled.FitnessCenter) {
                    eqLoading = true
                    scope.launch { eqLoading = false; equipment = container.repo.planEquipment(ui.plan.id).ifEmpty { de.fitnesscoach.data.exercisedb.ExerciseCatalog.EQUIPMENT.toSet() } }
                },
                SheetAction(stringResource(R.string.copy), Icons.Filled.ContentCopy) { copy = true },
                SheetAction(stringResource(R.string.copy_to_studio), Icons.Filled.DriveFileMove) { copyTo = true },
                SheetAction(stringResource(R.string.share_plan), Icons.Filled.Share) {
                    scope.launch { container.share.shareIntent(ui.plan.id)?.let { runCatching { context.startActivity(it) } } }
                },
                SheetAction(stringResource(R.string.archive), Icons.Filled.Inventory2) { archive() },
                SheetAction(stringResource(R.string.delete), Icons.Filled.Delete, danger = true) { delete = true },
            ),
            onDismiss = { sheet = false },
        )
    }
    equipment?.let { eq ->
        de.fitnesscoach.feature.common.EquipmentDialog(
            title = stringResource(R.string.plan_equipment), initial = eq,
            onSave = { v -> scope.launch { container.repo.setPlanEquipment(ui.plan.id, v) }; onDone() }, onDismiss = onDone,
            reset = if (ui.plan.equipment.isNotEmpty()) stringResource(R.string.like_studio) to {
                scope.launch { container.repo.setPlanEquipment(ui.plan.id, emptySet()) }; onDone()
            } else null,
        )
    }
    // Löschen: endgültig oder doch nur archivieren
    if (delete) ConfirmDialog(
        title = stringResource(R.string.delete_plan_q, ui.plan.name), text = stringResource(R.string.delete_or_archive_text),
        confirm = stringResource(R.string.delete_forever), dismiss = stringResource(R.string.cancel), danger = true,
        onConfirm = { scope.launch { container.repo.deletePlan(ui.plan.id) }; onDone() },
        onDismiss = onDone,
        extra = stringResource(R.string.archive_instead) to { archive(); onDone() },
    )
    if (rename) TextInputDialog(stringResource(R.string.rename), ui.plan.name, stringResource(R.string.save),
        onConfirm = { vm.renamePlan(ui.plan.id, it); onDone() }, onDismiss = onDone)
    if (copy) TextInputDialog(stringResource(R.string.copy), ui.plan.name + copySuffix, stringResource(R.string.copy),
        onConfirm = { vm.copyPlan(ui.plan.id, studio.id, it); onDone() }, onDismiss = onDone)
    if (copyTo) {
        ActionSheet(
            title = stringResource(R.string.copy_to_studio),
            actions = studios.filter { it.id != studio.id }.map { s ->
                SheetAction(s.name, Icons.Filled.FitnessCenter) { vm.copyPlan(ui.plan.id, s.id, ui.plan.name); onDone() }
            }.ifEmpty { listOf(SheetAction(stringResource(R.string.no_other_studio), Icons.Filled.Info) { onDone() }) },
            onDismiss = onDone,
        )
    }
    if (goal) ActionSheet(
        title = stringResource(R.string.goal),
        actions = Goal.entries.map { g -> SheetAction(stringResource(goalRes(g.name)), Icons.Filled.Flag) { vm.setPlanGoal(ui.plan.id, g); onDone() } },
        onDismiss = onDone,
    )
    if (!sheet && !rename && !copy && !copyTo && !goal && !delete && equipment == null && !eqLoading) onDone()
}

fun goalRes(goal: String): Int = when (goal) {
    "STRENGTH" -> R.string.goal_strength
    "ENDURANCE" -> R.string.goal_endurance
    else -> R.string.goal_hypertrophy
}

@Composable
private fun SuggestionCardView(card: SuggestionCard, onDismiss: () -> Unit, onClick: () -> Unit) {
    val c = Fc.colors
    val (icon, text) = when (card.kind) {
        CardKind.COMEBACK -> Icons.Filled.Healing to stringResource(R.string.card_comeback, card.number)
        CardKind.STREAK -> Icons.Filled.LocalFireDepartment to stringResource(R.string.card_streak, card.number)
        CardKind.MUSCLE -> Icons.Filled.Accessibility to stringResource(R.string.card_muscle, de.fitnesscoach.core.designsystem.Labels.muscle(card.muscle ?: ""), card.number)
        CardKind.DELOAD -> Icons.Filled.Spa to stringResource(R.string.card_deload, card.number)
        CardKind.DELOAD_ACTIVE -> Icons.Filled.Spa to stringResource(R.string.card_deload_active, card.number)
    }
    SwipeRow(Modifier.padding(horizontal = Dim.pad, vertical = 4.dp), onRemove = onDismiss) {
        FcCard(Modifier.fillMaxWidth(), padding = 12.dp, onClick = onClick) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = c.accent, modifier = Modifier.size(30.dp))
                Spacer(Modifier.width(12.dp))
                Text(text, color = c.text, fontSize = 16.sp, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, null, tint = c.textDim) }
            }
        }
    }
}

@Composable
private fun StudioActions(vm: HomeViewModel, nav: NavHostController, s: StudioEntity, planCount: Int, onDone: () -> Unit, onEndWeek: () -> Unit) {
    var rename by remember { mutableStateOf(false) }
    var copy by remember { mutableStateOf(false) }
    var perWeek by remember { mutableStateOf(false) }
    var equipment by remember { mutableStateOf(false) }
    var delete by remember { mutableStateOf(false) }
    var askExport by remember { mutableStateOf(0) } // Anzahl Trainings, > 0 → vor dem Löschen Export anbieten
    var exporting by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf(true) }
    val copySuffix = stringResource(R.string.copy_suffix)
    val lang = LocalSettings.current.language
    val scope = rememberCoroutineScope()
    val snackbar = de.fitnesscoach.feature.nav.LocalSnackbar.current
    val exportFailed = stringResource(R.string.export_failed)
    val csvLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        // abgebrochen → nichts löschen
        if (uri != null) vm.deleteStudio(s.id, uri, lang) { vm.viewModelScope.launch { snackbar.showSnackbar(exportFailed) } }
        exporting = false; onDone()
    }
    if (sheet) {
        ActionSheet(
            title = s.name,
            actions = listOf(
                SheetAction(stringResource(R.string.rename), Icons.Filled.Edit) { rename = true },
                SheetAction(stringResource(R.string.trainings_per_week), Icons.Filled.EventRepeat) { perWeek = true },
                SheetAction(stringResource(R.string.studio_equipment), Icons.Filled.FitnessCenter) { equipment = true },
                SheetAction(stringResource(R.string.copy_studio), Icons.Filled.ContentCopy) { copy = true },
                SheetAction(stringResource(R.string.end_week_early), Icons.Filled.Flag) { onEndWeek(); onDone() },
                SheetAction(stringResource(R.string.archive_open), Icons.Filled.Inventory2) { nav.navigate(Routes.ARCHIVE); onDone() },
                SheetAction(stringResource(R.string.delete_studio), Icons.Filled.Delete, danger = true) { delete = true },
            ),
            onDismiss = { sheet = false },
        )
    }
    if (rename) TextInputDialog(stringResource(R.string.rename), s.name, stringResource(R.string.save),
        onConfirm = { vm.renameStudio(s.id, it); onDone() }, onDismiss = onDone)
    if (copy) TextInputDialog(stringResource(R.string.copy_studio), s.name + copySuffix, stringResource(R.string.copy),
        onConfirm = { vm.copyStudio(s.id, it); onDone() }, onDismiss = onDone)
    if (perWeek) WeekTargetDialog(vm, s, planCount, onDone)
    // Löschen: endgültig (lokal + Daten-Repo) oder doch nur archivieren
    if (delete) ConfirmDialog(
        title = stringResource(R.string.delete_studio_q, s.name), text = stringResource(R.string.delete_studio_text),
        confirm = stringResource(R.string.delete_forever), dismiss = stringResource(R.string.cancel), danger = true,
        onConfirm = {
            scope.launch {
                val n = vm.finishedCount(s.id)
                if (n > 0) askExport = n else { vm.deleteStudio(s.id); onDone() }
                delete = false // erst danach, sonst schließt sich das Menü vorher
            }
        },
        onDismiss = onDone,
        extra = stringResource(R.string.archive_instead) to { vm.archiveStudio(s.id); onDone() },
    )
    if (askExport > 0) ConfirmDialog(
        title = stringResource(R.string.export_before_delete_q), text = stringResource(R.string.export_before_delete_text, askExport),
        confirm = stringResource(R.string.export_and_delete), dismiss = stringResource(R.string.cancel),
        onConfirm = {
            askExport = 0; exporting = true
            val day = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(java.util.Date())
            val name = s.name.replace(Regex("[^\\p{L}\\p{N}_-]"), "_").take(30)
            if (runCatching { csvLauncher.launch("fitnesscoach_${name}_$day.csv") }.isFailure) { exporting = false; onDone() }
        },
        onDismiss = onDone,
        extra = stringResource(R.string.delete_without_export) to { vm.deleteStudio(s.id); onDone() },
    )
    if (equipment) StudioEquipmentDialog(s, onSave = { eq, steps -> vm.setStudioEquipment(s.id, eq, steps); onDone() }, onDismiss = onDone)
    if (!sheet && !rename && !copy && !perWeek && !delete && askExport == 0 && !exporting && !equipment) onDone()
}

/** Trainings pro Woche – im Studio-Menü und per Tipp auf „Trainingswoche“. */
@Composable
private fun WeekTargetDialog(vm: HomeViewModel, s: StudioEntity, planCount: Int, onDone: () -> Unit) {
    val sharedWeek = LocalSettings.current.on(de.fitnesscoach.core.settings.Feature.SHARED_WEEK)
    val sharedTarget = LocalSettings.current.level(de.fitnesscoach.core.settings.Level.SHARED_WEEK_TARGET)
    StepperDialog(
        title = if (sharedWeek) stringResource(R.string.trainings_per_week_all) else stringResource(R.string.trainings_per_week) + " · " + s.name,
        specs = listOf(
            StepperSpec(
                stringResource(R.string.trainings_per_week),
                if (sharedWeek) sharedTarget else s.trainingsPerWeek.takeIf { it > 0 } ?: planCount.coerceAtLeast(1), 1, 14,
            )
        ),
        onConfirm = { if (sharedWeek) vm.setSharedTarget(it[0]) else vm.setTrainingsPerWeek(s.id, it[0]); onDone() }, onDismiss = onDone,
    )
}
