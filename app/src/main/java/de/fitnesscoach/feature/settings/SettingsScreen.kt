package de.fitnesscoach.feature.settings

import de.fitnesscoach.core.designsystem.dialogEdge
import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Timer
import androidx.compose.ui.graphics.vector.ImageVector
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
import de.fitnesscoach.core.designsystem.ScreenHeader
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

/** Bereiche der Optionen – jeder eine eigene Unterseite (AI_RULES §5). */
enum class SettingsSection(val key: String, @androidx.annotation.StringRes val title: Int, @androidx.annotation.StringRes val sub: Int, val icon: ImageVector) {
    GENERAL("general", R.string.settings_general, R.string.settings_general_sub, Icons.Filled.Palette),
    TRAINING("training", R.string.settings_cat_training, R.string.settings_training_sub, Icons.Filled.FitnessCenter),
    SOUND("sound", R.string.settings_cat_sound, R.string.settings_sound_sub, Icons.Filled.Timer),
    SUGGESTIONS("suggestions", R.string.settings_cat_suggestions, R.string.settings_suggestions_sub, Icons.Filled.Lightbulb),
    DATA("data", R.string.settings_data, R.string.settings_data_sub, Icons.Filled.CloudSync),
    UPDATES("updates", R.string.settings_updates_info, R.string.settings_updates_sub, Icons.Filled.SystemUpdate),
}

/** Optionen-Reiter: kurze Übersicht, Details auf Unterseiten. */
@Composable
fun SettingsScreen(nav: NavHostController) {
    val c = Fc.colors
    LockedLazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(Dim.pad), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text(stringResource(R.string.tab_settings), style = androidx.compose.material3.MaterialTheme.typography.headlineMedium, color = c.text) }
        item { SectionTitle(stringResource(R.string.settings_group_general)) }
        item { NavRow(stringResource(SettingsSection.GENERAL.title), stringResource(SettingsSection.GENERAL.sub), SettingsSection.GENERAL.icon) { nav.navigate(Routes.settingsSection(SettingsSection.GENERAL.key)) } }
        item { NavRow(stringResource(R.string.health_connect), stringResource(R.string.hc_row_sub), Icons.Filled.MonitorHeart) { nav.navigate(Routes.HEALTH) } }
        item { SectionTitle(stringResource(R.string.settings_group_training)) }
        item { NavRow(stringResource(SettingsSection.TRAINING.title), stringResource(SettingsSection.TRAINING.sub), SettingsSection.TRAINING.icon) { nav.navigate(Routes.settingsSection(SettingsSection.TRAINING.key)) } }
        item { NavRow(stringResource(SettingsSection.SOUND.title), stringResource(SettingsSection.SOUND.sub), SettingsSection.SOUND.icon) { nav.navigate(Routes.settingsSection(SettingsSection.SOUND.key)) } }
        item { NavRow(stringResource(SettingsSection.SUGGESTIONS.title), stringResource(SettingsSection.SUGGESTIONS.sub), SettingsSection.SUGGESTIONS.icon) { nav.navigate(Routes.settingsSection(SettingsSection.SUGGESTIONS.key)) } }
        item { NavRow(stringResource(R.string.archive_title), stringResource(R.string.archive_sub), Icons.Filled.Inventory2) { nav.navigate(Routes.ARCHIVE) } }
        item { SectionTitle(stringResource(R.string.settings_group_data)) }
        item { NavRow(stringResource(SettingsSection.DATA.title), stringResource(SettingsSection.DATA.sub), SettingsSection.DATA.icon) { nav.navigate(Routes.settingsSection(SettingsSection.DATA.key)) } }
        item { SectionTitle(stringResource(R.string.settings_group_info)) }
        item { NavRow(stringResource(SettingsSection.UPDATES.title), stringResource(SettingsSection.UPDATES.sub), SettingsSection.UPDATES.icon) { nav.navigate(Routes.settingsSection(SettingsSection.UPDATES.key)) } }
        item {
            Text(
                stringResource(R.string.version_x, BuildConfig.VERSION_NAME), color = c.textDim, fontSize = 13.sp,
                modifier = Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 8.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

/** Eine Unterseite der Optionen. */
@Composable
fun SettingsSectionScreen(nav: NavHostController, key: String) {
    val sec = SettingsSection.entries.firstOrNull { it.key == key } ?: SettingsSection.GENERAL
    val c = Fc.colors
    val container = LocalContainer.current
    val settings = LocalSettings.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var repoDialog by remember { mutableStateOf(false) }
    var updateMsg by remember { mutableStateOf<String?>(null) }
    val noUpdate = stringResource(R.string.no_update)
    val updateDisabled = stringResource(R.string.update_disabled)

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(sec.title), onBack = { nav.popBackStack() })
        LockedLazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(Dim.pad), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when (sec) {
                SettingsSection.GENERAL -> {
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
                    item { SectionTitle(stringResource(R.string.background)) }
                    item { BackgroundPicker() }
                }
                SettingsSection.TRAINING -> item { FeatureCard(SettingCategory.TRAINING) }
                SettingsSection.SOUND -> item { FeatureCard(SettingCategory.SOUND) }
                SettingsSection.SUGGESTIONS -> item { FeatureCard(SettingCategory.SUGGESTIONS) }
                SettingsSection.DATA -> {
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
                    item { FeatureCard(SettingCategory.DATA) }
                    item { BackupSection() }
                    item { SectionTitle(stringResource(R.string.exercise_images)) }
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
                }
                SettingsSection.UPDATES -> {
                    item { FeatureCard(SettingCategory.UPDATES) }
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
                            modifier = Modifier.fillMaxWidth().padding(top = 16.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
    if (repoDialog) RepoDialog(onDismiss = { repoDialog = false })
}

/** Schalter + Schieberegler einer Kategorie aus der Registry. */
@Composable
private fun FeatureCard(cat: SettingCategory) {
    val c = Fc.colors
    val container = LocalContainer.current
    val settings = LocalSettings.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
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

@Composable
private fun BackgroundPicker() {
    val c = Fc.colors
    val container = LocalContainer.current
    val settings = LocalSettings.current
    val scope = rememberCoroutineScope()
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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

@Composable
private fun NavRow(title: String, subtitle: String?, icon: ImageVector? = null, onClick: () -> Unit) {
    val c = Fc.colors
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(Dim.cardRadius)).background(c.card).clickable(onClick = onClick)
            .heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = c.accent, modifier = Modifier.size(30.dp))
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = c.text, fontSize = 18.sp)
            if (subtitle != null) Text(subtitle, color = c.textDim, fontSize = 14.sp)
        }
        Icon(Icons.Filled.ChevronRight, null, tint = c.textDim)
    }
}

/**
 * GitHub-Daten-Repo verbinden: Benutzername + Repository-Name + Fine-grained Token.
 * „Verbinden“ prüft zuerst und speichert nur, wenn das private Repo erreichbar ist.
 */
@Composable
fun RepoDialog(onDismiss: () -> Unit) {
    val c = Fc.colors
    val container = LocalContainer.current
    val settings = LocalSettings.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val (oldOwner, oldName) = settings.dataRepo.split('/', limit = 2).let { (it.getOrNull(0) ?: "") to (it.getOrNull(1) ?: "") }
    var owner by remember { mutableStateOf(oldOwner) }
    var name by remember { mutableStateOf(oldName.ifBlank { DEFAULT_DATA_REPO }) }
    var token by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<RepoCheck?>(null) }
    var busy by remember { mutableStateOf(false) }
    // „besitzer/name“ ins erste Feld getippt → automatisch aufteilen
    val o = owner.substringBefore('/').trim().removePrefix("@")
    val n = (if (owner.contains('/')) owner.substringAfter('/') else name).trim().removeSuffix(".git")
    val hasToken = token.isNotBlank() || container.tokens.token != null
    val ready = o.isNotEmpty() && n.isNotEmpty() && hasToken && !busy
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = c.raised, modifier = Modifier.dialogEdge(),
        title = { Text(stringResource(R.string.github_repo), fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.github_repo_short), color = c.textDim, fontSize = 14.sp)
                OutlinedTextField(owner, { owner = it.trim(); result = null }, label = { Text(stringResource(R.string.github_user)) }, singleLine = true)
                if (!owner.contains('/')) OutlinedTextField(name, { name = it.trim(); result = null }, label = { Text(stringResource(R.string.github_repo_name)) }, singleLine = true)
                OutlinedTextField(
                    token, { token = it.trim(); result = null }, label = { Text(stringResource(R.string.token_hint, container.tokens.masked())) },
                    singleLine = true, visualTransformation = PasswordVisualTransformation(),
                )
                TextButton(onClick = {
                    runCatching {
                        context.startActivity(
                            android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/settings/personal-access-tokens/new"))
                                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                }) { Text(stringResource(R.string.github_create_token)) }
                // fehlt etwas, steht hier warum „Verbinden“ grau ist
                val missing = when {
                    o.isEmpty() -> R.string.github_need_user
                    n.isEmpty() -> R.string.github_need_repo
                    !hasToken -> R.string.github_need_token
                    else -> null
                }
                if (missing != null && result == null) Text(stringResource(missing), color = c.textDim, fontSize = 14.sp)
                if (busy) Text(stringResource(R.string.github_checking), color = c.textDim)
                result?.let { r -> Text(repoCheckText(context, r), color = if (r == RepoCheck.OK) c.positive else c.danger, fontWeight = FontWeight.Bold) }
                if (settings.dataRepo.isNotBlank()) TextButton(onClick = {
                    scope.launch { container.settings.setDataRepo(""); container.tokens.token = null; container.sync.setRepo(""); onDismiss() }
                }) { Text(stringResource(R.string.disconnect), color = c.danger) }
            }
        },
        confirmButton = {
            Button(enabled = ready, onClick = {
                busy = true; result = null
                scope.launch {
                    val repo = "$o/$n"
                    val t = token.ifBlank { container.tokens.token.orEmpty() }
                    val r = container.github.checkRepo(repo, t)
                    busy = false
                    result = r
                    if (r == RepoCheck.OK) {
                        container.settings.setDataRepo(repo)
                        if (token.isNotBlank()) container.tokens.token = token
                        container.sync.setRepo(repo)
                        onDismiss()
                    }
                }
            }) { Text(stringResource(R.string.connect)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Vorschlag für den Namen des privaten Daten-Repos. */
const val DEFAULT_DATA_REPO = "fitnesscoach-daten"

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
