package de.fitnesscoach.feature.workout

import de.fitnesscoach.core.designsystem.IconSwap
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.runtime.saveable.rememberSaveable
import de.fitnesscoach.core.designsystem.SecondaryButton
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import de.fitnesscoach.R
import de.fitnesscoach.core.designsystem.ActionSheet
import de.fitnesscoach.core.designsystem.ConfirmDialog
import de.fitnesscoach.core.designsystem.Dim
import de.fitnesscoach.core.designsystem.ExerciseRow
import de.fitnesscoach.core.designsystem.Fc
import de.fitnesscoach.core.designsystem.InfoTile
import de.fitnesscoach.core.designsystem.MoreButton
import de.fitnesscoach.core.designsystem.PrimaryButton
import de.fitnesscoach.core.designsystem.ScreenHeader
import de.fitnesscoach.core.designsystem.SheetAction
import de.fitnesscoach.core.designsystem.SmallBadge
import de.fitnesscoach.core.settings.Feature
import de.fitnesscoach.core.ui.LockedLazyColumn
import de.fitnesscoach.core.ui.SwipeRow
import de.fitnesscoach.core.ui.guarded
import de.fitnesscoach.core.util.Fmt
import de.fitnesscoach.feature.common.RestPill
import de.fitnesscoach.feature.common.ticker
import de.fitnesscoach.feature.exercises.PickerMode
import de.fitnesscoach.feature.nav.LocalContainer
import de.fitnesscoach.feature.nav.LocalSettings
import de.fitnesscoach.feature.nav.LocalSnackbar
import de.fitnesscoach.feature.nav.Routes
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/** Ebene 1 des Trainings: alle Übungen, sortierbar; unten die hochziehbare Leiste Pausieren/Beenden (SPEC 5.1, 5.5). */
@Composable
fun WorkoutOverviewScreen(nav: NavHostController, sessionId: String) {
    val container = LocalContainer.current
    val vm: WorkoutViewModel = viewModel(key = "w_$sessionId") { WorkoutViewModel(container, sessionId) }
    val st by vm.state.collectAsStateWithLifecycle()
    val c = Fc.colors
    val lang = LocalSettings.current.language
    val settings = LocalSettings.current
    val scope = rememberCoroutineScope()
    val snackbar = LocalSnackbar.current
    val removedText = stringResource(R.string.exercise_removed)
    val undoText = stringResource(R.string.undo)
    KeepScreenOn(settings.on(Feature.KEEP_SCREEN_ON))

    var order by remember(st.items) { mutableStateOf(st.items) }
    val favorites by container.repo.dao.favorites().collectAsStateWithLifecycle(initialValue = emptyList())
    var sheetFor by remember { mutableStateOf<SeUi?>(null) }
    var askFinish by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var askDiscard by remember { mutableStateOf(false) }

    val session = st.session
    if (st.loaded && session == null) {
        // Training wurde verworfen
        androidx.compose.runtime.LaunchedEffect(Unit) { nav.popBackStack(Routes.MAIN, false) }
        return
    }

    val listState = rememberLazyListState()
    val reorder = rememberReorderableLazyListState(listState) { from, to ->
        val a = order.indexOfFirst { it.se.id == from.key }
        val b = order.indexOfFirst { it.se.id == to.key }
        if (a >= 0 && b >= 0) order = order.toMutableList().apply { add(b, removeAt(a)) }
    }

    fun removeWithUndo(item: SeUi) {
        scope.launch {
            val r = vm.remove(item.se.id) ?: return@launch
            if (snackbar.showSnackbar(removedText, undoText, duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) vm.restore(r)
        }
    }

    fun goHome() { nav.popBackStack(Routes.MAIN, false) }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(session?.planName ?: "", onBack = { goHome() }) {
            // läuft irgendwo eine Pause, zeigt die Pille die nächste ablaufende; sonst die erste offene Übung
            val rest by container.restTimer.state.collectAsStateWithLifecycle()
            val soon = rest.soonest
            val first = order.firstOrNull { !it.done } ?: order.firstOrNull()
            if (soon != null) RestPill(soon.key, soon.label, soon.totalSec)
            else if (first != null) RestPill(first.se.id, first.exercise?.name(lang) ?: "", first.se.restSec)
            MoreButton { menu = true }
        }
        val t = ticker(1000)
        Row(Modifier.fillMaxWidth().padding(horizontal = Dim.pad), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            InfoTile(Icons.Filled.Timer, Fmt.duration(session?.elapsed(t) ?: 0), Modifier.weight(1f))
            InfoTile(Icons.Filled.FitnessCenter, stringResource(R.string.sets_progress, st.setsDone, st.setsTotal), Modifier.weight(1f))
        }
        LockedLazyColumn(
            state = listState, modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(Dim.pad), verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(order, key = { it.se.id }) { item ->
                ReorderableItem(reorder, key = item.se.id) { _ ->
                    SwipeRow(
                        modifier = Modifier.longPressDraggableHandle(onDragStopped = { vm.reorder(order.map { it.se.id }) }),
                        onRemove = { removeWithUndo(item) },
                        onMenu = { sheetFor = item },
                    ) {
                        ExerciseRow(
                            exercise = item.exercise, catalog = container.catalog, lang = lang, done = item.done,
                            detail = stringResource(R.string.sets_progress, item.doneCount, item.work.size) + " • " +
                                stringResource(R.string.rep_range, item.se.repMin, item.se.repMax),
                            badge = if (item.se.isTest) stringResource(R.string.test_sets) else null,
                            trailing = { MoreButton { sheetFor = item } },
                            onClick = { nav.navigate(Routes.exercise(sessionId, item.se.id)) },
                        )
                    }
                }
            }
            item(key = "add") {
                Text(
                    "+ " + stringResource(R.string.add_exercise), color = c.accent, fontWeight = FontWeight.Bold, fontSize = 18.sp,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = guarded { nav.navigate(Routes.picker(PickerMode.SESSION_ADD, sessionId)) })
                        .padding(vertical = 14.dp, horizontal = 4.dp),
                )
            }
            item(key = "end") { Spacer(Modifier.height(16.dp)) }
        }
        if (session != null) TrainingControlBar(vm, nav, sessionId, st.allDone)
    }

    sheetFor?.let { item ->
        ActionSheet(
            title = item.exercise?.name(lang) ?: "",
            actions = listOf(
                SheetAction(stringResource(R.string.info), Icons.Filled.Info) { nav.navigate(Routes.info(item.se.exerciseId)) },
                if (item.se.exerciseId in favorites) SheetAction(stringResource(R.string.favorite_remove), Icons.Filled.StarBorder) {
                    scope.launch { container.repo.toggleFavorite(item.se.exerciseId, false) }
                } else SheetAction(stringResource(R.string.favorite_add), Icons.Filled.Star) {
                    scope.launch { container.repo.toggleFavorite(item.se.exerciseId, true) }
                },
                SheetAction(stringResource(R.string.swap), Icons.Filled.SwapHoriz) { nav.navigate(Routes.picker(PickerMode.SESSION_REPLACE, item.se.id)) },
                SheetAction(stringResource(R.string.remove), Icons.Filled.Delete, danger = true) { removeWithUndo(item) },
            ),
            onDismiss = { sheetFor = null },
        )
    }
    if (menu) {
        ActionSheet(
            title = session?.planName ?: "",
            actions = listOf(
                SheetAction(stringResource(R.string.pause_training), Icons.Filled.Pause) { scope.launch { vm.pause(); goHome() } },
                SheetAction(stringResource(R.string.finish_training), Icons.Filled.Flag) { askFinish = true },
                SheetAction(stringResource(R.string.discard_training), Icons.Filled.Delete, danger = true) { askDiscard = true },
            ),
            onDismiss = { menu = false },
        )
    }
    fun finishNow() {
        scope.launch {
            vm.finish()
            nav.navigate(Routes.summary(sessionId, fresh = true)) { popUpTo(Routes.MAIN) }
        }
    }
    if (askFinish) ConfirmDialog(
        title = stringResource(R.string.finish_training_q), text = null,
        confirm = stringResource(R.string.finish_training), dismiss = stringResource(R.string.cancel),
        onConfirm = { askFinish = false; finishNow() }, onDismiss = { askFinish = false },
    )
    if (askDiscard) ConfirmDialog(
        title = stringResource(R.string.discard_training_q), text = stringResource(R.string.discard_training_text),
        confirm = stringResource(R.string.discard_training), dismiss = stringResource(R.string.cancel), danger = true,
        onConfirm = { askDiscard = false; scope.launch { vm.discard(); goHome() } },
        onDismiss = { askDiscard = false },
    )
}

@Composable
fun KeepScreenOn(on: Boolean) {
    val view = LocalView.current
    DisposableEffect(on) {
        view.keepScreenOn = on
        onDispose { view.keepScreenOn = false }
    }
}

/**
 * Hochziehbare Leiste ganz unten im Training: nach oben ziehen (oder antippen) zeigt
 * „Training pausieren“ und „Training beenden“ – ohne erst zur Übersicht scrollen zu müssen.
 */
@Composable
fun TrainingControlBar(vm: WorkoutViewModel, nav: NavHostController, sessionId: String, allDone: Boolean) {
    val c = Fc.colors
    val scope = rememberCoroutineScope()
    var open by rememberSaveable { mutableStateOf(false) }
    var askFinish by remember { mutableStateOf(false) }
    var askNotDone by remember { mutableStateOf(false) }
    val drag = rememberDraggableState { d -> if (d < -4f) open = true else if (d > 4f) open = false }
    fun home() { nav.popBackStack(Routes.MAIN, false) }
    fun finishNow() {
        scope.launch {
            vm.finish()
            nav.navigate(Routes.summary(sessionId, fresh = true)) { popUpTo(Routes.MAIN) }
        }
    }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)).background(c.card)
            .draggable(drag, Orientation.Vertical).animateContentSize().navigationBarsPadding(),
    ) {
        Box(
            Modifier.fillMaxWidth().background(c.accent).clickable { open = !open }.heightIn(min = 34.dp),
            contentAlignment = Alignment.Center,
        ) {
            IconSwap(open) { Icon(if (it) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowUp, stringResource(R.string.training_controls), tint = c.onAccent) }
        }
        if (open) {
            Row(Modifier.fillMaxWidth().padding(Dim.pad), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton(stringResource(R.string.pause_training), Modifier.weight(1f), icon = Icons.Filled.Pause) {
                    scope.launch { vm.pause(); home() }
                }
                PrimaryButton(stringResource(R.string.finish_training), Modifier.weight(1f), icon = Icons.Filled.Flag) {
                    if (allDone) askFinish = true else askNotDone = true
                }
            }
        }
    }
    if (askFinish) ConfirmDialog(
        title = stringResource(R.string.finish_training_q), text = null,
        confirm = stringResource(R.string.finish_training), dismiss = stringResource(R.string.cancel),
        onConfirm = { askFinish = false; finishNow() }, onDismiss = { askFinish = false },
    )
    if (askNotDone) ConfirmDialog(
        title = stringResource(R.string.not_all_done_title), text = stringResource(R.string.not_all_done),
        confirm = stringResource(R.string.pause_training), dismiss = stringResource(R.string.keep_training),
        onConfirm = { askNotDone = false; scope.launch { vm.pause(); home() } },
        onDismiss = { askNotDone = false },
        extra = stringResource(R.string.finish_anyway) to { askNotDone = false; finishNow() },
    )
}
