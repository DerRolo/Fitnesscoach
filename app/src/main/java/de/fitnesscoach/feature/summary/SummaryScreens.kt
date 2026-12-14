package de.fitnesscoach.feature.summary

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Delete
import kotlinx.coroutines.launch
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import de.fitnesscoach.R
import de.fitnesscoach.core.designsystem.Dim
import de.fitnesscoach.core.designsystem.Fc
import de.fitnesscoach.core.designsystem.PrimaryButton
import de.fitnesscoach.core.designsystem.ScreenHeader
import de.fitnesscoach.core.designsystem.SectionTitle
import de.fitnesscoach.core.ui.LockedLazyColumn
import de.fitnesscoach.core.util.Fmt
import de.fitnesscoach.data.TrainingRepository
import de.fitnesscoach.data.db.SessionEntity
import de.fitnesscoach.domain.RecordHit
import de.fitnesscoach.domain.RecordType
import de.fitnesscoach.domain.SessionStats
import de.fitnesscoach.domain.Streak
import de.fitnesscoach.feature.nav.LocalContainer
import de.fitnesscoach.feature.nav.LocalSettings
import de.fitnesscoach.feature.nav.Routes
import java.text.DateFormat
import java.util.Date

/** Zusammenfassung nach dem Training (SPEC 5.6). fresh = direkt nach dem Beenden. */
@Composable
fun SummaryScreen(nav: NavHostController, sessionId: String, fresh: Boolean) {
    val c = Fc.colors
    val container = LocalContainer.current
    val lang = LocalSettings.current.language
    var stats by remember { mutableStateOf<SessionStats?>(null) }
    // live, damit die Herzfrequenz aus Health Connect nachträglich erscheint
    val session by container.repo.dao.session(sessionId).collectAsStateWithLifecycle(initialValue = null)
    LaunchedEffect(sessionId) {
        stats = container.repo.sessionStats(sessionId)
        // Puls aus Health Connect: direkt und nach kurzer Wartezeit (Uhr synchronisiert verzögert)
        if (!container.health.attachHeartRate(sessionId) && fresh) {
            kotlinx.coroutines.delay(30_000)
            container.health.attachHeartRate(sessionId)
        }
    }
    val times by container.repo.dao.finishedSessionTimes().collectAsStateWithLifecycle(initialValue = emptyList())
    val streak = Streak.compute(times)
    val cheers = stringArrayResource(R.array.cheers)
    val cheer = remember(sessionId) { cheers.random() }

    var askDelete by remember { mutableStateOf(false) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val exportDone = stringResource(R.string.export_done)
    val exportFailed = stringResource(R.string.export_failed)
    val snackbar = de.fitnesscoach.feature.nav.LocalSnackbar.current
    val exportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/xml"),
    ) { uri ->
        if (uri != null) scope.launch {
            val ok = runCatching { container.sessionExport.writeTcx(sessionId, uri) }.getOrDefault(false)
            snackbar.showSnackbar(if (ok) exportDone else exportFailed)
        }
    }
    Column(Modifier.fillMaxSize()) {
        if (!fresh) ScreenHeader(session?.planName ?: "", onBack = { nav.popBackStack() }) {
            androidx.compose.material3.IconButton(onClick = {
                scope.launch {
                    container.repo.dao.sessionExercisesOnce(sessionId).firstOrNull()?.let { nav.navigate(Routes.exercise(sessionId, it.id)) }
                }
            }) { Icon(Icons.Filled.Edit, stringResource(R.string.edit), tint = c.accent) }
            androidx.compose.material3.IconButton(onClick = { askDelete = true }) { Icon(Icons.Filled.Delete, stringResource(R.string.delete), tint = c.danger) }
        }
        val s = stats ?: return@Column
        LockedLazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(Dim.pad), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (fresh) item {
                Column(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(120.dp).clip(CircleShape).background(c.accent), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.EmojiEvents, null, tint = c.onAccent, modifier = Modifier.size(72.dp))
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(cheer, style = androidx.compose.material3.MaterialTheme.typography.headlineLarge, color = c.text, textAlign = TextAlign.Center)
                    Text(session?.planName ?: "", color = c.textDim, fontSize = 18.sp)
                }
            } else item {
                session?.let { Text(DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(it.startedAt)), color = c.accent, fontWeight = FontWeight.Bold) }
            }
            if (session?.isDeload == true) item {
                Text("🌿 " + stringResource(R.string.deload_label), color = c.accent, fontWeight = FontWeight.Bold)
            } else if ((session?.comeback ?: 0) > 0) item {
                Text("↺ " + stringResource(R.string.comeback_label), color = c.accent, fontWeight = FontWeight.Bold)
            }
            item { StatsGrid(s, lang) }
            session?.avgHr?.let { avg ->
                item {
                    BigTile(
                        Icons.Filled.Favorite,
                        stringResource(R.string.hr_value, avg, session?.maxHr ?: avg),
                        stringResource(R.string.heart_rate), Color(0xFFE53935),
                    )
                }
            }
            if (fresh) item {
                BigTile(Icons.Filled.LocalFireDepartment, stringResource(R.string.streak_weeks, streak.weeks), stringResource(R.string.week_secured), Color(0xFFFF8A00))
            }
            item { RecordList(s.records, lang) }
            item {
                de.fitnesscoach.core.designsystem.SecondaryButton(stringResource(R.string.export_session), Modifier.fillMaxWidth()) {
                    val stamp = java.text.SimpleDateFormat("yyyyMMdd_HHmm", java.util.Locale.US)
                        .format(Date(session?.startedAt ?: System.currentTimeMillis()))
                    runCatching { exportLauncher.launch("fitnesscoach_$stamp.tcx") }
                }
            }
            if (fresh) item {
                Spacer(Modifier.height(8.dp))
                PrimaryButton(stringResource(R.string.next)) { nav.popBackStack(Routes.MAIN, false) }
            }
        }
    }
    if (askDelete) DeleteSessionDialog(
        onConfirm = { askDelete = false; scope.launch { container.repo.deleteSession(sessionId); nav.popBackStack() } },
        onDismiss = { askDelete = false },
    )
}

@Composable
private fun StatsGrid(s: SessionStats, lang: String) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BigTile(Icons.Filled.FitnessCenter, "${s.setsDone} / ${s.setsPlanned}", stringResource(R.string.sets_done), modifier = Modifier.weight(1f))
            BigTile(Icons.Filled.Timer, Fmt.duration(s.durationMs), stringResource(R.string.duration), modifier = Modifier.weight(1f))
        }
        BigTile(Icons.Filled.Scale, "${Fmt.big(s.volumeKg, lang)} kg", stringResource(R.string.moved_weight))
    }
}

@Composable
private fun RecordList(records: List<RecordHit>, lang: String) {
    val c = Fc.colors
    val catalog = LocalContainer.current.catalog
    if (records.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(stringResource(R.string.records) + " 🏆")
        records.forEach { r ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(Dim.fieldRadius)).background(c.card).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.TrendingUp, null, tint = c.positive)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(catalog.get(r.exerciseId)?.name(lang) ?: r.exerciseId, color = c.text, fontWeight = FontWeight.Bold)
                    Text(
                        stringResource(when (r.type) {
                            RecordType.WEIGHT -> R.string.record_weight; RecordType.E1RM -> R.string.record_e1rm
                            RecordType.VOLUME -> R.string.record_volume; RecordType.REPS -> R.string.record_reps
                        }),
                        color = c.textDim,
                    )
                }
                Text(if (r.type == RecordType.REPS) "${r.value.toInt()} ×" else "${Fmt.num(r.value, lang)} kg", color = c.positive, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        }
    }
}

@Composable
private fun BigTile(icon: ImageVector, value: String, label: String, tint: Color? = null, modifier: Modifier = Modifier.fillMaxWidth()) {
    val c = Fc.colors
    Row(modifier.clip(RoundedCornerShape(Dim.cardRadius)).background(c.card).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = tint ?: c.accent, modifier = Modifier.size(34.dp))
        Spacer(Modifier.width(14.dp))
        Column {
            Text(value, color = c.text, fontWeight = FontWeight.Bold, fontSize = 24.sp)
            Text(label, color = c.textDim, fontSize = 15.sp)
        }
    }
}

@Composable
private fun DeleteSessionDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    de.fitnesscoach.core.designsystem.ConfirmDialog(
        title = stringResource(R.string.delete_training_q), text = stringResource(R.string.delete_training_text),
        confirm = stringResource(R.string.delete), dismiss = stringResource(R.string.cancel), danger = true,
        onConfirm = onConfirm, onDismiss = onDismiss,
    )
}

/** Wochen-Zusammenfassung nach „Trainingswoche beenden“ (SPEC 4.3). */
@Composable
fun CycleSummaryScreen(nav: NavHostController, cycleId: String) {
    val c = Fc.colors
    val container = LocalContainer.current
    val lang = LocalSettings.current.language
    var data by remember { mutableStateOf<TrainingRepository.CycleStats?>(null) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    LaunchedEffect(cycleId) { data = container.repo.cycleStats(cycleId) }
    Column(Modifier.fillMaxSize()) {
        val d = data ?: return@Column
        LockedLazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(Dim.pad), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Column(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(120.dp).clip(CircleShape).background(c.accent), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.EmojiEvents, null, tint = c.onAccent, modifier = Modifier.size(72.dp))
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(stringResource(R.string.week_done_title), style = androidx.compose.material3.MaterialTheme.typography.headlineLarge, color = c.text, textAlign = TextAlign.Center)
                    Text(stringResource(R.string.n_trainings, d.sessions.size), color = c.textDim, fontSize = 18.sp)
                }
            }
            item { StatsGrid(d.total, lang) }
            d.previousVolume?.takeIf { it > 0 }?.let { prev ->
                item {
                    val diff = (d.total.volumeKg - prev) / prev * 100
                    BigTile(Icons.Filled.TrendingUp, (if (diff >= 0) "+" else "") + Fmt.num(diff, lang) + " %", stringResource(R.string.vs_last_week), if (diff >= 0) c.positive else c.danger)
                }
            }
            item { SectionTitle(stringResource(R.string.trainings)) }
            d.sessions.forEachIndexed { i, s ->
                item {
                    val st = d.perSession[i]
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(Dim.fieldRadius)).background(c.card).padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(s.planName, color = c.text, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            Text(DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(s.startedAt)), color = c.textDim)
                        }
                        Text("${Fmt.big(st.volumeKg, lang)} kg", color = c.accent, fontWeight = FontWeight.Bold)
                    }
                }
            }
            item { RecordList(d.total.records, lang) }
            item {
                Spacer(Modifier.height(8.dp))
                PrimaryButton(stringResource(R.string.start_new_week)) { nav.popBackStack(Routes.MAIN, false) }
                Spacer(Modifier.height(10.dp))
                de.fitnesscoach.core.designsystem.SecondaryButton(stringResource(R.string.adjust_plan), Modifier.fillMaxWidth()) {
                    scope.launch {
                        // gemeinsame Trainingswoche → Empfehlungen für alle Studios
                        val sid = container.repo.dao.cycle(cycleId)?.studioId?.takeIf { it == de.fitnesscoach.data.ALL_STUDIOS }
                            ?: d.sessions.firstOrNull()?.studioId
                        if (sid != null) nav.navigate(Routes.adjust(sid, cycleId)) { popUpTo(Routes.MAIN) } else nav.popBackStack(Routes.MAIN, false)
                    }
                }
            }
        }
    }
}
