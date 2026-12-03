package de.fitnesscoach.feature.settings

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.work.WorkInfo
import androidx.work.WorkManager
import de.fitnesscoach.BuildConfig
import de.fitnesscoach.R
import de.fitnesscoach.core.designsystem.Dim
import de.fitnesscoach.core.designsystem.Fc
import de.fitnesscoach.core.designsystem.SecondaryButton
import de.fitnesscoach.core.designsystem.SectionTitle
import de.fitnesscoach.core.designsystem.SegmentTabs
import de.fitnesscoach.core.settings.Feature
import de.fitnesscoach.core.settings.Level
import de.fitnesscoach.core.settings.SettingCategory
import de.fitnesscoach.core.settings.ThemeMode
import de.fitnesscoach.core.ui.LockedLazyColumn
import de.fitnesscoach.data.exercisedb.ImageDownloadWorker
import de.fitnesscoach.data.github.RepoCheck
import de.fitnesscoach.feature.nav.LocalContainer
import de.fitnesscoach.feature.nav.LocalSettings
import de.fitnesscoach.feature.nav.Routes
import de.fitnesscoach.feature.update.UpdateState
import kotlinx.coroutines.launch

/** Optionen-Reiter – Schalter werden aus der Feature-Registry erzeugt (AI_RULES §5). */
@Composable
fun SettingsScreen(nav: NavHostController) {
    val c = Fc.colors
    val container = LocalContainer.current
    val settings = LocalSettings.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var repoDialog by remember { mutableStateOf(false) }
    var updateMsg by remember { mutableStateOf<String?>(null) }
    val noUpdate = stringResource(R.string.no_update)
    val updateDisabled = stringResource(R.string.update_disabled)

    LockedLazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(Dim.pad), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text(stringResource(R.string.tab_settings), style = androidx.compose.material3.MaterialTheme.typography.headlineMedium, color = c.text) }

        item { SectionTitle(stringResource(R.string.language)) }
        item {
            SegmentTabs(listOf("Deutsch", "English"), if (settings.language == "de") 0 else 1) { i ->
                val lang = if (i == 0) "de" else "en"
                scope.launch {
                    container.settings.setLanguage(lang)
                    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(lang))
                }
            }
        }
        item { SectionTitle(stringResource(R.string.appearance)) }
        item {
            val modes = listOf(ThemeMode.SYSTEM, ThemeMode.DARK, ThemeMode.LIGHT)
            SegmentTabs(
                listOf(stringResource(R.string.theme_system), stringResource(R.string.theme_dark), stringResource(R.string.theme_light)),
                modes.indexOf(settings.theme),
            ) { i -> scope.launch { container.settings.setTheme(modes[i]) } }
        }

        SettingCategory.entries.filter { !it.ownScreen }.forEach { cat ->
            item { SectionTitle(stringResource(cat.title)) }
            item {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(Dim.cardRadius)).background(c.card)) {
                    Feature.entries.filter { it.category == cat }.forEach { f ->
                        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(f.title), color = c.text, fontSize = 18.sp)
                                f.desc?.let { Text(stringResource(it), color = c.textDim, fontSize = 14.sp) }
                            }
                            Switch(
                                checked = settings.on(f), onCheckedChange = { v ->
                                    scope.launch {
                                        container.settings.setFeature(f, v)
                                        val now = container.settings.current()
                                        container.sync.applySettings()
                                        de.fitnesscoach.feature.reminder.ReminderWorker.schedule(context, now)
                                    }
                                },
                                colors = SwitchDefaults.colors(checkedTrackColor = c.accent),
                            )
                        }
                    }
                    Level.entries.filter { it.category == cat }.forEach { l ->
                        var v by remember(settings.level(l)) { mutableFloatStateOf(settings.level(l).toFloat()) }
                        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                            Row {
                                Text(stringResource(l.title), color = c.text, fontSize = 18.sp, modifier = Modifier.weight(1f))
                                Text("${v.toInt()}${l.suffix}", color = c.textDim)
                            }
                            Slider(
                                value = v, onValueChange = { v = it }, valueRange = l.min.toFloat()..l.max.toFloat(),
                                onValueChangeFinished = {
                                    scope.launch {
                                        container.settings.setLevel(l, v.toInt())
                                        de.fitnesscoach.feature.reminder.ReminderWorker.schedule(context, container.settings.current())
                                    }
                                },
                                colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent),
                            )
                        }
                    }
                }
            }
        }

        item { SectionTitle(stringResource(R.string.background)) }
        item {
            androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                de.fitnesscoach.core.settings.Background.entries.forEach { b ->
                    val sel = settings.background == b
                    androidx.compose.foundation.layout.Box(
                        Modifier.weight(1f).heightIn(min = 72.dp).clip(RoundedCornerShape(Dim.fieldRadius)).background(c.background)
                            .then(if (sel) Modifier.border(3.dp, c.accent, RoundedCornerShape(Dim.fieldRadius)) else Modifier)
                            .clickable { scope.launch { container.settings.setBackground(b) } },
                        contentAlignment = Alignment.Center,
                    ) {
                        de.fitnesscoach.core.designsystem.FitnessBackground(b, Modifier.matchParentSize())
                        Text(stringResource(backgroundRes(b)), color = c.text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        item { SectionTitle(stringResource(R.string.github_repo)) }
        item {
            NavRow(
                stringResource(R.string.github_repo),
                if (settings.dataRepo.isBlank()) stringResource(R.string.local_only) else settings.dataRepo + "  " + container.tokens.masked(),
            ) { repoDialog = true }
        }
        if (settings.dataRepo.isNotBlank()) item {
            val sync by container.sync.ui.collectAsStateWithLifecycle()
            NavRow(
                stringResource(R.string.sync_now),
                when {
                    sync.state == de.fitnesscoach.core.designsystem.SyncState.SYNCING -> stringResource(R.string.syncing)
                    sync.message.isNotBlank() && sync.state != de.fitnesscoach.core.designsystem.SyncState.OK -> sync.message
                    sync.lastOk > 0 -> stringResource(R.string.last_sync, java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT).format(java.util.Date(sync.lastOk)))
                    else -> stringResource(R.string.never_synced)
                },
            ) { container.sync.schedule(0) }
        }
        item { BackupSection() }
        item { NavRow(stringResource(R.string.health_connect), stringResource(R.string.hc_row_sub)) { nav.navigate(Routes.HEALTH) } }
        item {
            val infos by remember { WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow(ImageDownloadWorker.WORK_NAME) }
                .collectAsStateWithLifecycle(initialValue = emptyList())
            val running = infos.any { it.state == WorkInfo.State.RUNNING || it.state == WorkInfo.State.ENQUEUED }
            val p = infos.firstOrNull()?.progress
            val done = p?.getInt(ImageDownloadWorker.KEY_DONE, 0) ?: 0
            val total = p?.getInt(ImageDownloadWorker.KEY_TOTAL, 0) ?: 0
            NavRow(
                stringResource(R.string.exercise_images),
                when {
                    running && total > 0 -> stringResource(R.string.downloading_n_of, done, total)
                    running -> stringResource(R.string.downloading)
                    container.catalog.imagesComplete() -> stringResource(R.string.images_complete)
                    else -> stringResource(R.string.images_missing)
                },
            ) { ImageDownloadWorker.start(context) }
        }

        item { SectionTitle(stringResource(R.string.settings_cat_updates)) }
        item {
            SecondaryButton(stringResource(R.string.check_updates), Modifier.fillMaxWidth()) {
                scope.launch {
                    if (!container.updates.enabled) { updateMsg = updateDisabled; return@launch }
                    val info = container.updates.check()
                    if (info == null) updateMsg = noUpdate else UpdateState.offer(info)
                }
            }
        }
        updateMsg?.let { m -> item { Text(m, color = c.textDim) } }
        item { NavRow(stringResource(R.string.changelog), null) { nav.navigate(Routes.CHANGELOG) } }
        item {
            Text(
                stringResource(R.string.version_x, BuildConfig.VERSION_NAME), color = c.textDim, fontSize = 13.sp,
                modifier = Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 8.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }

    if (repoDialog) RepoDialog(onDismiss = { repoDialog = false })
}

@Composable
private fun NavRow(title: String, subtitle: String?, onClick: () -> Unit) {
    val c = Fc.colors
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(Dim.cardRadius)).background(c.card).clickable(onClick = onClick)
            .heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = c.text, fontSize = 18.sp)
            if (subtitle != null) Text(subtitle, color = c.textDim, fontSize = 14.sp)
        }
        Icon(Icons.Filled.ChevronRight, null, tint = c.textDim)
    }
}

/** GitHub-Daten-Repo verbinden (Fine-grained Token). Sync selbst folgt mit 1.1. */
@Composable
fun RepoDialog(onDismiss: () -> Unit) {
    val c = Fc.colors
    val container = LocalContainer.current
    val settings = LocalSettings.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var repo by remember { mutableStateOf(settings.dataRepo) }
    var token by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<RepoCheck?>(null) }
    var busy by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = c.card,
        title = { Text(stringResource(R.string.github_repo), fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.github_repo_explain), color = c.textDim, fontSize = 14.sp)
                OutlinedTextField(repo, { repo = it.trim() }, label = { Text(stringResource(R.string.repo_hint)) }, singleLine = true)
                OutlinedTextField(
                    token, { token = it.trim() }, label = { Text(stringResource(R.string.token_hint, container.tokens.masked())) },
                    singleLine = true, visualTransformation = PasswordVisualTransformation(),
                )
                result?.let { r -> Text(repoCheckText(context, r), color = if (r == RepoCheck.OK) c.positive else c.danger, fontWeight = FontWeight.Bold) }
                Row {
                    TextButton(enabled = !busy && repo.contains('/'), onClick = {
                        busy = true
                        scope.launch {
                            val t = token.ifBlank { container.tokens.token.orEmpty() }
                            result = container.github.checkRepo(repo, t)
                            busy = false
                        }
                    }) { Text(stringResource(R.string.test_connection)) }
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = {
                        scope.launch { container.settings.setDataRepo(""); container.tokens.token = null; container.sync.setRepo(""); onDismiss() }
                    }) { Text(stringResource(R.string.disconnect), color = c.danger) }
                }
            }
        },
        confirmButton = {
            Button(enabled = repo.contains('/'), onClick = {
                scope.launch {
                    container.settings.setDataRepo(repo)
                    if (token.isNotBlank()) container.tokens.token = token
                    container.sync.setRepo(repo)
                    onDismiss()
                }
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

fun repoCheckText(context: Context, r: RepoCheck): String = context.getString(
    when (r) {
        RepoCheck.OK -> R.string.repo_ok
        RepoCheck.NOT_PRIVATE -> R.string.repo_not_private
        RepoCheck.NOT_FOUND -> R.string.repo_not_found
        RepoCheck.UNAUTHORIZED -> R.string.repo_unauthorized
        RepoCheck.NETWORK -> R.string.repo_network
    }
)

fun backgroundRes(b: de.fitnesscoach.core.settings.Background): Int = when (b) {
    de.fitnesscoach.core.settings.Background.NONE -> R.string.bg_none
    de.fitnesscoach.core.settings.Background.PULSE -> R.string.bg_pulse
    de.fitnesscoach.core.settings.Background.STEEL -> R.string.bg_steel
    de.fitnesscoach.core.settings.Background.SUNRISE -> R.string.bg_sunrise
    de.fitnesscoach.core.settings.Background.FOREST -> R.string.bg_forest
}

/** Sicherungen (max. 5): Liste, Wiederherstellen, Jetzt sichern, Export/Import als Datei. */
@Composable
private fun BackupSection() {
    val c = Fc.colors
    val container = LocalContainer.current
    val scope = rememberCoroutineScope()
    var refresh by remember { mutableStateOf(0) }
    val list = remember(refresh) { container.backups.list() }
    var restore by remember { mutableStateOf<de.fitnesscoach.data.backup.BackupInfo?>(null) }
    var importUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var msg by remember { mutableStateOf<String?>(null) }
    val doneMsg = stringResource(R.string.done)
    val exportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) scope.launch { container.backups.exportTo(uri); msg = doneMsg } }
    val importLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri -> importUri = uri }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(stringResource(R.string.backups))
        Text(stringResource(R.string.backups_explain), color = c.textDim, fontSize = 14.sp)
        list.forEach { b ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(Dim.fieldRadius)).background(c.card).clickable { restore = b }
                    .heightIn(min = 56.dp).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT).format(java.util.Date(b.time)), color = c.text, modifier = Modifier.weight(1f))
                Text("${b.sizeKb} KB", color = c.textDim)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryButton(stringResource(R.string.backup_now), Modifier.weight(1f)) { scope.launch { container.backups.create(); refresh++ } }
            SecondaryButton(stringResource(R.string.export), Modifier.weight(1f)) { exportLauncher.launch("fitnesscoach_backup.json") }
            SecondaryButton(stringResource(R.string.import_file), Modifier.weight(1f)) { importLauncher.launch(arrayOf("application/json", "*/*")) }
        }
        msg?.let { Text(it, color = c.positive) }
    }
    restore?.let { b ->
        de.fitnesscoach.core.designsystem.ConfirmDialog(
            title = stringResource(R.string.restore_q), text = stringResource(R.string.restore_text),
            confirm = stringResource(R.string.restore), dismiss = stringResource(R.string.cancel), danger = true,
            onConfirm = { restore = null; scope.launch { container.backups.restore(b.file); refresh++; msg = doneMsg } },
            onDismiss = { restore = null },
        )
    }
    importUri?.let { u ->
        de.fitnesscoach.core.designsystem.ConfirmDialog(
            title = stringResource(R.string.restore_q), text = stringResource(R.string.restore_text),
            confirm = stringResource(R.string.restore), dismiss = stringResource(R.string.cancel), danger = true,
            onConfirm = { importUri = null; scope.launch { runCatching { container.backups.importFrom(u) }; refresh++; msg = doneMsg } },
            onDismiss = { importUri = null },
        )
    }
}

/** Changelog aus dem App-Paket (CHANGELOG.md). */
@Composable
fun ChangelogScreen(nav: NavHostController) {
    val c = Fc.colors
    val context = LocalContext.current
    val lines = remember { runCatching { context.assets.open("CHANGELOG.md").bufferedReader().readLines() }.getOrDefault(emptyList()) }
    Column(Modifier.fillMaxSize()) {
        de.fitnesscoach.core.designsystem.ScreenHeader(stringResource(R.string.changelog), onBack = { nav.popBackStack() })
        LockedLazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(Dim.pad)) {
            lines.forEach { l ->
                item {
                    when {
                        l.startsWith("## ") -> Text(l.removePrefix("## "), color = c.accent, fontWeight = FontWeight.Bold, fontSize = 22.sp, modifier = Modifier.padding(top = 16.dp))
                        l.startsWith("### ") -> Text(l.removePrefix("### "), color = c.text, fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.padding(top = 8.dp))
                        l.startsWith("# ") -> Text(l.removePrefix("# "), color = c.text, fontWeight = FontWeight.Bold, fontSize = 26.sp)
                        l.isBlank() -> Spacer(Modifier.heightIn(min = 4.dp))
                        else -> Text(l.replace("**", ""), color = c.text, fontSize = 16.sp)
                    }
                }
            }
        }
    }
}
